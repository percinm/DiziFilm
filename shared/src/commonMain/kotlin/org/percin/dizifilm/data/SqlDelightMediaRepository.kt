package org.percin.dizifilm.data

import app.cash.sqldelight.Query
import app.cash.sqldelight.async.coroutines.awaitAsList
import app.cash.sqldelight.async.coroutines.awaitAsOneOrNull
import app.cash.sqldelight.coroutines.asFlow
import app.cash.sqldelight.coroutines.mapToList
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlin.coroutines.cancellation.CancellationException
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.json.Json
import org.percin.dizifilm.data.remote.ApiKeyManager
import org.percin.dizifilm.data.remote.DiscoverTopic
import org.percin.dizifilm.data.remote.EpisodeSyncPolicy
import org.percin.dizifilm.data.remote.TmdbApiException
import org.percin.dizifilm.data.remote.counterpartGenres
import org.percin.dizifilm.data.remote.interleave
import org.percin.dizifilm.data.remote.TmdbApiClient
import org.percin.dizifilm.data.remote.model.AlternativeTitleDto
import org.percin.dizifilm.data.remote.model.MovieDto
import org.percin.dizifilm.data.remote.model.TvEpisodeDto
import org.percin.dizifilm.data.remote.model.TvShowDto
import org.percin.dizifilm.database.AppDatabase
import org.percin.dizifilm.database.AppDatabaseQueries
import org.percin.dizifilm.database.MediaItemTable
import org.percin.dizifilm.domain.AlternativeTitlesInfo
import org.percin.dizifilm.domain.AppBackupData
import org.percin.dizifilm.domain.BackupEpisode
import org.percin.dizifilm.domain.BackupMediaItem
import org.percin.dizifilm.domain.DetailExtras
import org.percin.dizifilm.domain.Episode
import org.percin.dizifilm.domain.MediaItem
import org.percin.dizifilm.domain.MediaRepository
import org.percin.dizifilm.domain.MediaType
import org.percin.dizifilm.domain.isMovieReminderDue
import org.percin.dizifilm.domain.NewEpisodeAlert
import org.percin.dizifilm.domain.validate
import org.percin.dizifilm.util.currentWeek
import org.percin.dizifilm.util.daysUntil
import org.percin.dizifilm.util.hasAired
import org.percin.dizifilm.util.hasNonLatinLetters
import org.percin.dizifilm.util.isoDateDaysFromToday
import org.percin.dizifilm.util.isLatinScriptTitle
import org.percin.dizifilm.util.sortLatinFirst

/**
 * TMDB dizi id'leri ile film id'leri ayrı numara uzaylarında olduğundan (TMDB'de bir film ve
 * bir dizi aynı id'yi taşıyabilir), diziler için yerel veritabanında bu ofset eklenerek
 * çakışma engellenir. TMDB id'leri şu ana kadar bu değerin çok altında kaldığından güvenlidir.
 */
private const val TV_ID_OFFSET = 1_000_000_000L

private const val WEEKLY_SUGGESTIONS_STORAGE_KEY = "weekly_movie_suggestions_cache"

/** Orijinal adı Latin dışı yazılan içerikler için tercih edilen başlık dili (özet/poster tr-TR kalır). */
private const val ENGLISH_LANGUAGE = "en-US"

/** İngilizce adı olmayan sonuçlar için en fazla kaç içeriğin alternatif adına bakılacağı (her biri ayrı TMDB isteği). */
private const val MAX_ROMANIZE_LOOKUPS = 8

/** Kayıtlı Latin olmayan başlıkların onarımı: en fazla günde bir kez (yerel depolamada tarih tutulur), bu kadar paralel istekle. */
private const val TITLE_REPAIR_STORAGE_KEY = "last_title_repair_date"
private const val TITLE_REPAIR_CONCURRENCY = 3

/** Keşfet listesi: filmler için son kaç gün, diziler için bölümü son kaç günde yayınlanmış olanlar. */
private const val DISCOVER_MOVIE_WINDOW_DAYS = 180
private const val DISCOVER_TV_WINDOW_DAYS = 30

/** Keşfet listesi: tür başına çekilecek TMDB sayfası (takip edilenler süzüleceği için >1) ve gösterilecek öğe sayısı. */
private const val DISCOVER_PAGES = 2
private const val DISCOVER_PER_TYPE = 20

/** Benzer içeriklerdeki diğer tür: konu eşleşmesi bundan azsa tür eşleşmesiyle tamamlanır; en fazla bu kadar öğe. */
private const val MIN_COUNTERPART_RESULTS = 8
private const val MAX_COUNTERPART_RESULTS = 20

/** Latin ad önbelleği bu kadar girişe ulaşırsa temizlenir (sınırsız büyümesin). */
private const val MAX_LATIN_TITLE_CACHE_SIZE = 500

/** TMDB senkronunda aynı anda en fazla kaç dizi için istek atılsın (rate limit / bağlantı koruması). */
private const val EPISODE_SYNC_CONCURRENCY = 4

/** Tarihi yeni öğrenilen bölüm bu kadar günden eskiyse "yeni bölüm" bildirimi gösterilmez. */
private const val STALE_EPISODE_ALERT_DAYS = 14

/**
 * Tüm platformlarda (Android/iOS/Desktop/Web) AYNI implementasyon kullanılır. Web'de SQLDelight'ın
 * web-worker-driver'ı (sql.js tabanlı) tamamen asenkron çalıştığı için tüm veritabanı katmanı
 * `generateAsync = true` ile derlenmiştir; sorgular `.awaitAsList()` / `.awaitAsOneOrNull()` gibi
 * suspend uzantılarla çalıştırılır. Bu API, senkron sürücülerde (Android/iOS/JVM) de aynı şekilde
 * çalışır — orada suspend çağrılar anında tamamlanır, gerçek bir askıya alma olmaz.
 */
class SqlDelightMediaRepository(
    private val databaseDriverFactory: DatabaseDriverFactory,
    private val tmdbApiClient: TmdbApiClient = TmdbApiClient()
) : MediaRepository {

    // Veritabanı bağlantısı ilk kullanımda (bir suspend fonksiyon içinde) tembel olarak kurulur;
    // bu sayede constructor senkron kalır ve tüm platform giriş noktaları değişmeden çalışır.
    private var cachedQueries: AppDatabaseQueries? = null
    private val initMutex = Mutex()

    private suspend fun queries(): AppDatabaseQueries {
        cachedQueries?.let { return it }
        return initMutex.withLock {
            cachedQueries ?: run {
                val driver = databaseDriverFactory.createDriver()
                AppDatabase(driver).appDatabaseQueries.also { cachedQueries = it }
            }
        }
    }

    private val writeMutex = Mutex()

    /**
     * Toplu yazmaları tek transaction'da ve ana iş parçacığı dışında çalıştırır: her satır ayrı
     * ayrı diske yazılmaz, hata olursa hiçbiri uygulanmaz. [block] içinde veritabanı dışında
     * askıya alan bir iş (ağ isteği, delay) YAPILMAMALI: JVM/Android sürücülerinde transaction
     * iş parçacığına bağlıdır.
     */
    private suspend fun writeInTransaction(block: suspend (AppDatabaseQueries) -> Unit) {
        val q = queries()
        writeMutex.withLock {
            withContext(Dispatchers.Default) {
                q.transaction { block(q) }
            }
        }
    }

    // Alert system is maintained in-memory for transient notification alerts
    private val alertsFlow = MutableStateFlow<List<NewEpisodeAlert>>(emptyList())

    // Favori filmlere göre "bu hafta çıkanlar" önerisi: local storage'da JSON olarak
    // önbelleklenir (haftada bir, çarşamba günü [refreshWeeklyMovieSuggestions] ile
    // yenilenir), açılışta önbellekten geri yüklenir.
    private val suggestionsJson = Json { ignoreUnknownKeys = true }
    private val weeklyMovieSuggestionsFlow =
        MutableStateFlow(loadCachedWeeklyMovieSuggestions())

    private fun loadCachedWeeklyMovieSuggestions(): List<MediaItem> {
        val raw = getPlatformLocalStorageItem(WEEKLY_SUGGESTIONS_STORAGE_KEY) ?: return emptyList()
        return try {
            suggestionsJson.decodeFromString(ListSerializer(MediaItem.serializer()), raw)
        } catch (e: Exception) {
            emptyList()
        }
    }

    private fun observeMedia(query: (AppDatabaseQueries) -> Query<MediaItemTable>): Flow<List<MediaItem>> =
        flow { emitAll(query(queries()).asFlow().mapToList(Dispatchers.Default)) }
            .map { rows -> rows.map { it.toMediaItem() } }
            .flowOn(Dispatchers.Default)

    override fun getAllMedia(): Flow<List<MediaItem>> = observeMedia { it.getAllMedia() }

    override fun getTrackedMedia(): Flow<List<MediaItem>> = observeMedia { it.getTrackedMedia() }

    override fun getFavorites(): Flow<List<MediaItem>> = observeMedia { it.getFavorites() }

    override fun getEpisodesByShow(): Flow<Map<Long, List<Episode>>> = flow {
        var previous = emptyMap<Long, List<Episode>>()
        emitAll(
            queries().getAllEpisodes()
                .asFlow()
                .mapToList(Dispatchers.Default)
                .map { rows ->
                    // Değişmeyen dizilerin eski listesi korunur ki ekranda yalnızca değişen kart yenilensin.
                    rows.map { it.toEpisode() }
                        .groupBy { it.showId }
                        .mapValues { (showId, episodes) -> previous[showId]?.takeIf { it == episodes } ?: episodes }
                        .also { previous = it }
                }
        )
    }.flowOn(Dispatchers.Default)

    override suspend fun toggleFavorite(id: Long) {
        val q = queries()
        val current = q.getMediaById(id).awaitAsOneOrNull() ?: return
        q.updateFavorite((current.isFavorite != 1L).toDbFlag(), id)
    }

    override suspend fun toggleTracking(id: Long) {
        val q = queries()
        val current = q.getMediaById(id).awaitAsOneOrNull() ?: return
        q.updateTracking((current.isTracking != 1L).toDbFlag(), id)
    }

    override suspend fun toggleNotifications(id: Long) {
        val q = queries()
        val current = q.getMediaById(id).awaitAsOneOrNull() ?: return
        q.updateNotifications((current.muteNotifications != 1L).toDbFlag(), id)
    }

    override suspend fun setEpisodeWatched(episodeId: Long, isWatched: Boolean) {
        queries().updateEpisodeWatched(isWatched.toDbFlag(), episodeId)
    }

    override suspend fun setEpisodesWatched(episodeIds: List<Long>, isWatched: Boolean) {
        if (episodeIds.isEmpty()) return
        writeInTransaction { q -> episodeIds.forEach { q.updateEpisodeWatched(isWatched.toDbFlag(), it) } }
    }

    override suspend fun setMovieWatched(movieId: Long, isWatched: Boolean) {
        queries().updateMovieWatched(isWatched.toDbFlag(), movieId)
    }

    override fun getActiveAlerts(): Flow<List<NewEpisodeAlert>> = alertsFlow

    override suspend fun dismissAlert(alertId: Long) {
        alertsFlow.value = alertsFlow.value.filter { it.id != alertId }
    }

    override suspend fun exportBackupData(): AppBackupData {
        val q = queries()
        val media = q.getAllMedia().awaitAsList()
        val showIds = media.filter { it.type == MediaType.TV_SHOW.name }.map { it.id }.toSet()

        return AppBackupData(
            version = 1,
            exportDate = todayIsoDate(),
            apiKey = ApiKeyManager.getApiKey(),
            mediaItems = media.map { row ->
                BackupMediaItem(
                    id = row.id,
                    title = row.title,
                    type = row.type,
                    posterUrl = row.posterUrl,
                    overview = row.overview,
                    isFavorite = row.isFavorite == 1L,
                    isTracking = row.isTracking == 1L,
                    muteNotifications = row.muteNotifications == 1L,
                    rating = row.rating,
                    releaseDate = row.releaseDate,
                    movieWatched = row.movieWatched == 1L
                )
            },
            episodes = q.getAllEpisodes().awaitAsList().filter { it.showId in showIds }.map { row ->
                BackupEpisode(
                    id = row.id,
                    showId = row.showId,
                    season = row.season.toInt(),
                    number = row.number.toInt(),
                    title = row.title,
                    airDate = row.airDate,
                    isWatched = row.isWatched == 1L
                )
            }
        )
    }

    override suspend fun restoreBackupData(backupData: AppBackupData) {
        // Hiçbir şey yazılmadan önce denetle: bozuk bir satır veritabanına girerse her okumada hata verir.
        backupData.validate()

        writeInTransaction { q ->
            backupData.mediaItems.forEach { item ->
                q.insertMediaItem(
                    id = item.id,
                    title = item.title,
                    type = item.type,
                    posterUrl = item.posterUrl,
                    overview = item.overview,
                    isFavorite = item.isFavorite.toDbFlag(),
                    isTracking = item.isTracking.toDbFlag(),
                    muteNotifications = item.muteNotifications.toDbFlag(),
                    rating = item.rating,
                    releaseDate = item.releaseDate,
                    movieWatched = item.movieWatched.toDbFlag()
                )
            }

            backupData.episodes.forEach { ep ->
                q.insertEpisode(
                    id = ep.id,
                    showId = ep.showId,
                    season = ep.season.toLong(),
                    number = ep.number.toLong(),
                    title = ep.title,
                    airDate = ep.airDate,
                    isWatched = ep.isWatched.toDbFlag(),
                    alertShown = 1L
                )
            }
        }

        // Anahtar en sonda: veriler yazılamazsa mevcut anahtar değişmesin.
        if (!backupData.apiKey.isNullOrBlank()) {
            ApiKeyManager.setApiKey(backupData.apiKey)
        }
    }

    // --- TMDB Entegrasyonu ---

    override suspend fun searchTmdb(query: String): List<MediaItem> = coroutineScope {
        val moviesTr = async { tmdbApiClient.searchMovies(query).map { it.toSearchHit() } }
        val showsTr = async { tmdbApiClient.searchTvShows(query).map { it.toSearchHit() } }

        // Not: Zaten veritabanında olan (takip edilen veya edilip bırakılan) içerikler
        // artık sonuçlardan çıkarılmıyor; kullanıcı bunları arama üzerinden tekrar
        // bulup detayına gidebilsin veya takibi tekrar başlatabilsin diye gösteriliyor.
        // Ekle butonunun tekrar veri kaybına yol açmaması UI tarafında (SearchScreen) yönetiliyor.
        // Sıralama [mergeSearchHits] ile: ad eşleşmesi katmanı, sonra popülarite. (Eskiden puana
        // göre sıralanıyordu; oy sayısı az ama puanı yüksek alakasız içerikler en üste çıkıyordu.)
        val hits = mergeSearchHits(query, moviesTr.await(), showsTr.await())

        resolveSearchTitles(hits) {
            coroutineScope {
                val moviesEn = async { tmdbApiClient.searchMovies(query, language = ENGLISH_LANGUAGE).map { it.toPreviewMediaItem() } }
                val showsEn = async { tmdbApiClient.searchTvShows(query, language = ENGLISH_LANGUAGE).map { it.toPreviewMediaItem() } }
                moviesEn.await() + showsEn.await()
            }
        }
    }

    /**
     * Film ve dizi arama sonuçlarını tek listede alaka sırasına koyar. Önce katman, sonra
     * popülarite (popularity, yüksek olan önce) kullanılır:
     *  0) Adı aranan metinle birebir aynı olanlar (ör. "dune" -> "Dune").
     *  1) Aranan kelimelerin hepsi addaki/orijinal addaki bir kelimenin başında geçenler
     *     (ör. "Dune: Part Two"). Orijinal adı Latin dışı yazıda olanlar karşılaştırılamayacağı için
     *     bu katmana alınır (ör. İngilizce adla aranan Japonca bir anime).
     *  2) Diğerleri: TMDB bunları bulanık eşleşmeyle getiriyor (ör. "dune" için Fransızca
     *     "Le temps d'une histoire" — "d'une" ≈ "dune"). Elenmez ama en alta iner.
     * Eski sıralama puana (vote_average) göre olduğundan, oy sayısı çok az ama puanı yüksek
     * alakasız içerikler en üste çıkıyordu.
     */
    private fun mergeSearchHits(query: String, movies: List<SearchHit>, shows: List<SearchHit>): List<SearchHit> {
        val queryTokens = searchTokens(query)
        if (queryTokens.isEmpty()) return movies + shows

        fun matchesAll(text: String?): Boolean {
            val tokens = searchTokens(text)
            return tokens.isNotEmpty() && queryTokens.all { q -> tokens.any { it.startsWith(q) } }
        }

        fun tier(hit: SearchHit): Int {
            val title = searchTokens(hit.item.title)
            val original = searchTokens(hit.originalTitle)
            return when {
                title == queryTokens || original == queryTokens -> 0
                matchesAll(hit.item.title) || matchesAll(hit.originalTitle) -> 1
                hit.originalTitle?.let { hasNonLatinLetters(it) } == true -> 1
                else -> 2
            }
        }

        return (movies + shows)
            .map { it to tier(it) }
            // sortedWith kararlıdır: katman ve popülarite eşitse TMDB'nin sırası korunur.
            .sortedWith(compareBy({ it.second }, { -it.first.popularity }))
            .map { it.first }
    }

    /** Küçük harfe çevirip harf/rakam dışındaki her şeyden böler ("d'une" -> ["d", "une"]). */
    private fun searchTokens(text: String?): List<String> {
        val tokens = mutableListOf<String>()
        val current = StringBuilder()
        for (c in text.orEmpty().lowercase()) {
            if (c.isLetterOrDigit()) {
                current.append(c)
            } else if (current.isNotEmpty()) {
                tokens += current.toString()
                current.clear()
            }
        }
        if (current.isNotEmpty()) tokens += current.toString()
        return tokens
    }

    /**
     * Arama sekmesi ilk açıldığında gösterilen "keşfet" listesi: GÜNCEL ve henüz listende
     * OLMAYAN içerikler. Filmler son [DISCOVER_MOVIE_WINDOW_DAYS] günde vizyona girenler, diziler
     * son [DISCOVER_TV_WINDOW_DAYS] günde bölümü yayınlananlar (yani şu sıralar yayında olanlar);
     * ikisi de popülerliğe göre. Takip edilenler çıkarılır; bu yüzden birkaç sayfa çekilip
     * süzüldükten sonra tür başına [DISCOVER_PER_TYPE] öğe alınır.
     */
    override suspend fun discoverTmdb(): List<MediaItem> = coroutineScope {
        val trackedIds = queries().getTrackedMedia().awaitAsList().map { it.id }.toSet()

        val movieFrom = isoDateDaysFromToday(-DISCOVER_MOVIE_WINDOW_DAYS)
        val tvFrom = isoDateDaysFromToday(-DISCOVER_TV_WINDOW_DAYS)
        val today = todayIsoDate()

        // İlk sayfa hata verirse hata yukarı taşınır (arayüz hata gösterebilsin); sonraki sayfalar
        // hata verirse sessizce atlanır.
        suspend fun <T> pages(fetchPage: suspend (Int) -> List<T>): List<T> = coroutineScope {
            (1..DISCOVER_PAGES)
                .map { page -> async { if (page == 1) fetchPage(page) else fetchOrEmpty { fetchPage(page) } } }
                .awaitAll()
                .flatten()
        }

        val moviesTr = async {
            pages { page -> tmdbApiClient.discoverMovies(movieFrom, today, page = page) }
                .map { it.toSearchHit() }
        }
        val showsTr = async {
            pages { page -> tmdbApiClient.discoverTvShows(tvFrom, today, page = page) }
                .map { it.toSearchHit() }
        }
        val movies = moviesTr.await().distinctBy { it.item.id }.filter { it.item.id !in trackedIds }.take(DISCOVER_PER_TYPE)
        val shows = showsTr.await().distinctBy { it.item.id }.filter { it.item.id !in trackedIds }.take(DISCOVER_PER_TYPE)

        // Film ve dizileri iç içe sıralayarak göster (biri film biri dizi)
        resolveSearchTitles(interleave(movies, shows)) {
            coroutineScope {
                val moviesEn = async {
                    pages { page -> tmdbApiClient.discoverMovies(movieFrom, today, language = ENGLISH_LANGUAGE, page = page) }
                        .map { it.toPreviewMediaItem() }
                }
                val showsEn = async {
                    pages { page -> tmdbApiClient.discoverTvShows(tvFrom, today, language = ENGLISH_LANGUAGE, page = page) }
                        .map { it.toPreviewMediaItem() }
                }
                moviesEn.await() + showsEn.await()
            }
        }
    }

    /** Arama/keşif sonucu: tr-TR içerik + TMDB'deki orijinal ad (başlık seçimi için). */
    private data class SearchHit(
        val item: MediaItem,
        val originalTitle: String?,
        val popularity: Double = 0.0,
        val genreIds: List<Int> = emptyList()
    )

    private fun MovieDto.toSearchHit() = SearchHit(toPreviewMediaItem(), originalTitle, popularity ?: 0.0, genreIds)
    private fun TvShowDto.toSearchHit() = SearchHit(toPreviewMediaItem(), originalName, popularity ?: 0.0, genreIds)

    /** İstek hata verirse (ör. ağ) boş liste döner; iptal (CancellationException) ise yutulmaz. */
    private suspend fun <T> fetchOrEmpty(block: suspend () -> List<T>): List<T> =
        try {
            block()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            emptyList()
        }

    /**
     * Arama sonuçlarında gösterilecek başlığı belirler (özet/poster hep tr-TR kalır):
     * - Orijinal ad Latin harfliyse (İngilizce, İspanyolca, Fransızca, Türkçe vb.) orijinal ad.
     * - Orijinal ad Latin dışıysa (Japonca, Korece, Rusça vb.) öncelikle İngilizce başlık;
     *   İngilizce başlık da Latin değilse [romanizeNonLatinTitles] alternatif adlardan Latin
     *   harfli olanı (romaji/İngilizce) arar; hiçbiri yoksa Türkçe başlık kalır.
     * - Orijinal ad bilinmiyorsa Türkçe başlık olduğu gibi kalır.
     * İngilizce liste ([fetchEnglish]) yalnızca orijinali Latin dışı bir sonuç varsa çekilir;
     * hata verirse sessizce atlanır.
     */
    private suspend fun resolveSearchTitles(
        hits: List<SearchHit>,
        fetchEnglish: suspend () -> List<MediaItem>
    ): List<MediaItem> {
        fun original(hit: SearchHit): String? = hit.originalTitle?.trim()?.takeIf { it.isNotBlank() }

        val needsEnglish = hits.any { hit -> original(hit)?.let { hasNonLatinLetters(it) } == true }
        val englishById = if (needsEnglish) fetchOrEmpty(fetchEnglish).associateBy { it.id } else emptyMap()

        val resolved = hits.map { hit ->
            val original = original(hit)
            when {
                original == null -> hit.item
                !hasNonLatinLetters(original) -> hit.item.copy(title = original)
                else -> {
                    val english = englishById[hit.item.id]?.title?.trim()
                    if (!english.isNullOrBlank() && !hasNonLatinLetters(english)) {
                        hit.item.copy(title = english)
                    } else {
                        hit.item
                    }
                }
            }
        }
        return romanizeNonLatinTitles(resolved)
    }

    /**
     * İngilizce çevirisi olmayan içeriklerde TMDB, başlık olarak orijinal adı döner (ör. Japonca
     * kanji). Bu tür başlıklar için alternatif adlardan Latin harfli olanı (romaji/İngilizce)
     * seçer. Her biri ayrı bir TMDB isteği olduğundan en fazla [MAX_ROMANIZE_LOOKUPS] öğe için,
     * paralel yapılır; bulunamazsa ya da hata olursa başlık olduğu gibi kalır.
     */
    private suspend fun romanizeNonLatinTitles(items: List<MediaItem>): List<MediaItem> = coroutineScope {
        val targets = items.filter { hasNonLatinLetters(it.title) }.take(MAX_ROMANIZE_LOOKUPS)
        if (targets.isEmpty()) return@coroutineScope items

        val replacements = targets
            .map { item -> async { latinTitleFor(item)?.let { item.id to it } } }
            .awaitAll()
            .filterNotNull()
            .toMap()

        items.map { item -> replacements[item.id]?.let { item.copy(title = it) } ?: item }
    }

    /**
     * Öğe kimliği -> bulunan Latin harfli ad (bulunamadıysa null). Aynı arama/keşif sonuçları
     * tekrar tekrar listelendiğinde her seferinde TMDB'ye gidilmesin diye bellekte tutulur.
     * Sadece BAŞARILI sorgular (bulunamayan dahil) saklanır; ağ/TMDB hataları saklanmaz,
     * böylece geçici bir hata kalıcı bir "ad yok" sonucuna dönüşmez.
     */
    private val latinTitleCache = mutableMapOf<Long, String?>()
    private val latinTitleCacheMutex = Mutex()

    private suspend fun latinTitleFor(item: MediaItem): String? =
        try {
            lookupLatinTitle(item.id, item.type)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            null
        }

    /**
     * Bir içerik için Latin harfli en iyi adı bulur: önce TMDB'deki İngilizce başlık (Latin ise),
     * değilse alternatif adlardan [pickLatinTitle]. Bulunamazsa null; ağ/TMDB hatasında istisna
     * fırlatır (çağıran, hatayı "ad yok"tan ayırabilsin diye). Başarılı sonuçlar önbelleğe alınır.
     */
    private suspend fun lookupLatinTitle(id: Long, type: MediaType): String? {
        latinTitleCacheMutex.withLock {
            if (latinTitleCache.containsKey(id)) return latinTitleCache[id]
        }
        // Tek istek: İngilizce detay hem İngilizce başlığı hem alternatif adları taşır.
        val detail = fetchDetail(id, type, language = ENGLISH_LANGUAGE)
        val picked = detail.title.trim().takeIf { it.isNotBlank() && isLatinScriptTitle(it) }
            ?: pickLatinTitle(detail.alternativeTitles)
        latinTitleCacheMutex.withLock {
            if (latinTitleCache.size >= MAX_LATIN_TITLE_CACHE_SIZE) latinTitleCache.clear()
            latinTitleCache[id] = picked
        }
        return picked
    }

    /** Film ve dizi detayının ortak alanları. */
    private data class TmdbDetail(
        val title: String,
        val originalTitle: String?,
        val backdropUrl: String?,
        val alternativeTitles: List<AlternativeTitleDto>,
        val genreIds: List<Int>,
        val keywordIds: List<Int>,
        val originalLanguage: String?
    )

    private suspend fun fetchDetail(
        id: Long,
        type: MediaType,
        language: String = TmdbApiClient.DEFAULT_LANGUAGE
    ): TmdbDetail =
        if (type == MediaType.MOVIE) {
            tmdbApiClient.getMovieDetails(id.toInt(), language).let {
                TmdbDetail(
                    it.title, it.originalTitle, it.getFullBackdropUrl(), it.alternativeTitles?.titles.orEmpty(),
                    it.genres.map { genre -> genre.id }, it.keywords?.ids.orEmpty(), it.originalLanguage
                )
            }
        } else {
            tmdbApiClient.getTvDetails(tmdbTvId(id), language).let {
                TmdbDetail(
                    it.name, it.originalName, it.getFullBackdropUrl(), it.alternativeTitles?.results.orEmpty(),
                    it.genres.map { genre -> genre.id }, it.keywords?.ids.orEmpty(), it.originalLanguage
                )
            }
        }

    /** Yerel dizi kimliğini TMDB kimliğine çevirir (bkz. [TV_ID_OFFSET]). */
    private fun tmdbTvId(showId: Long): Int = (showId - TV_ID_OFFSET).toInt()

    /** Latin harfli alternatif adlar arasından önce ABD/İngiltere (İngilizce), sonra Japonya (romaji), yoksa ilk Latin adı seçer. */
    private fun pickLatinTitle(titles: List<AlternativeTitleDto>): String? {
        val latin = titles.mapNotNull { dto ->
            val title = dto.title?.trim()?.takeIf { it.isNotBlank() && isLatinScriptTitle(it) }
            title?.let { dto.country to it }
        }
        for (country in listOf("US", "GB", "JP")) {
            latin.firstOrNull { it.first == country }?.let { return it.second }
        }
        return latin.firstOrNull()?.second
    }

    override suspend fun importFromTmdb(item: MediaItem, knownEpisodes: List<Episode>?) {
        val q = queries()
        // Başlık Latin harfli değilse (kanji vb. — ör. "Benzer İçerikler"den eklenen anime) ekleme
        // anında İngilizce/romaji adı çöz; bulunamaz ya da hata olursa mevcut başlıkla devam et.
        val title = if (hasNonLatinLetters(item.title)) latinTitleFor(item) ?: item.title else item.title
        q.insertMediaItem(
            id = item.id,
            title = title,
            type = item.type.name,
            posterUrl = item.posterUrl,
            overview = item.overview,
            isFavorite = 0L,
            isTracking = 1L, // TMDB'den eklenen içerik otomatik takibe alınır
            muteNotifications = 0L,
            rating = item.rating,
            releaseDate = item.releaseDate,
            movieWatched = 0L
        )

        // Bugün çıkan film eklenirken "bugün yayında" bildirimi gelmesin.
        if (item.type == MediaType.MOVIE && item.releaseDate == todayIsoDate()) {
            MovieReminderLog.markSent(item.id, item.releaseDate)
        }

        if (item.type == MediaType.TV_SHOW) {
            // Bölümler zaten önizleme olarak çekilmişse (ör. detay ekranı açıkken) TMDB'ye
            // tekrar gitmeden doğrudan onları kullan — hem hızlı hem de "bölümler kayboluyor"
            // görüntüsüne yol açan boş aralığı ortadan kaldırır.
            val episodes = knownEpisodes ?: fetchAllEpisodesFromTmdb(item.id)
            val today = todayIsoDate()
            writeInTransaction { tx -> episodes.forEach { tx.insertNewEpisode(it, today) } }
        }
    }

    /**
     * Yeni öğrenilen bir bölümü ekler. Zaten yayınlanmışsa "yeni bölüm" uyarısı üretmez; yalnızca
     * eklendiğinde henüz yayınlanmamış bölümler ileride uyarı üretir.
     */
    private suspend fun AppDatabaseQueries.insertNewEpisode(episode: Episode, today: String) {
        insertEpisode(
            id = episode.id,
            showId = episode.showId,
            season = episode.season.toLong(),
            number = episode.number.toLong(),
            title = episode.title,
            airDate = episode.airDate,
            isWatched = 0L,
            alertShown = hasAired(episode.airDate, today).toDbFlag()
        )
    }

    override suspend fun getTvShowEpisodesPreview(showId: Long): List<Episode> = fetchAllEpisodesFromTmdb(showId)

    /**
     * Takipteki, henüz çıkmamış (ya da tarihi bilinmeyen) filmlerin yayın tarihini TMDB'den yeniler;
     * film ertelenirse hatırlatma da yeni tarihe kayar. Hepsi başarılıysa true.
     */
    private suspend fun refreshUpcomingMovieDates(): Boolean {
        val q = queries()
        val today = todayIsoDate()
        val movies = q.getTrackedMedia().awaitAsList()
            .filter { it.type == MediaType.MOVIE.name && it.movieWatched != 1L && !hasAired(it.releaseDate, today) }
        val limiter = Semaphore(EPISODE_SYNC_CONCURRENCY)
        return coroutineScope {
            movies.map { movie ->
                async {
                    limiter.withPermit {
                        try {
                            val newDate = tmdbApiClient.getMovieDetails(movie.id.toInt()).releaseDate.orEmpty()
                            // TMDB tarihi boşaltırsa eldeki tarihi koru.
                            if (newDate.isNotBlank() && newDate != movie.releaseDate) {
                                q.updateMediaReleaseDate(releaseDate = newDate, id = movie.id)
                            }
                            true
                        } catch (e: CancellationException) {
                            throw e
                        } catch (e: TmdbApiException) {
                            e.statusCode == 404 // TMDB'den silinmiş film her saat yeniden denenmesin
                        } catch (e: Exception) {
                            false
                        }
                    }
                }
            }.awaitAll()
        }.all { it }
    }

    override suspend fun syncNewEpisodesFromTmdb(force: Boolean): Boolean {
        val q = queries()
        val moviesOk = refreshUpcomingMovieDates()
        // Sadece sırası gelen diziler: devam edenler haftalık, bitmişler 30 günde bir (force hariç).
        val dueShows = q.getTrackedMedia().awaitAsList()
            .filter { it.type == MediaType.TV_SHOW.name }
            .filter { EpisodeSyncPolicy.isDue(it.id, force) }
        if (dueShows.isEmpty()) return moviesOk

        val today = todayIsoDate()
        val limiter = Semaphore(EPISODE_SYNC_CONCURRENCY)

        val results = coroutineScope {
            dueShows.map { show ->
                async {
                    limiter.withPermit {
                        try {
                            syncShowEpisodes(q, show.id, today)
                            true
                        } catch (e: CancellationException) {
                            throw e
                        } catch (e: Exception) {
                            // Bu dizi başarısız oldu: durumu "hata" olarak işaretle (kısa bekleme sonrası
                            // tekrar denenir), diğer dizilere devam et.
                            EpisodeSyncPolicy.markFailure(show.id)
                            false
                        }
                    }
                }
            }.awaitAll()
        }
        return moviesOk && results.all { it }
    }

    /**
     * Tek bir dizinin bölümlerini TMDB ile eşitler: son sezondaki ve hâlâ yayın tarihi
     * belirsiz/ileri tarihli bölümü olan sezonlardaki bölümlerde yeni olanları ekler, bilinenlerin
     * yayın tarihi/başlığı değişmişse günceller (izlenme durumuna dokunmaz). Başarılı olursa
     * dizinin senkron durumunu (ve bitmiş olup olmadığını) kaydeder.
     */
    private suspend fun syncShowEpisodes(q: AppDatabaseQueries, showId: Long, today: String) {
        val tmdbId = tmdbTvId(showId)
        val details = tmdbApiClient.getTvDetails(tmdbId)
        val latestSeason = details.seasons
            .map { it.seasonNumber }
            .filter { it > 0 }
            .maxOrNull()

        val localEpisodes = q.getEpisodesForShow(showId).awaitAsList()
        val localById = localEpisodes.associateBy { it.id }

        val seasonsToSync = buildSet {
            latestSeason?.let { add(it) }
            // Henüz tamamlanmamış (tarihi boş ya da ileri tarihli bölümü olan) sezonlar da güncellensin.
            localEpisodes
                .filter { it.airDate.isBlank() || it.airDate > today }
                .forEach { add(it.season.toInt()) }
        }.filter { it > 0 }

        // Önce tüm ağ istekleri, sonra tek transaction'da yazma (transaction içinde ağa gidilmez).
        val remoteEpisodes = seasonsToSync.flatMap { tmdbApiClient.getSeasonEpisodes(tmdbId, it).episodes }
        writeInTransaction { tx ->
            remoteEpisodes.map { it.toEpisode(showId) }.forEach { episode ->
                val existing = localById[episode.id]

                if (existing == null) {
                    tx.insertNewEpisode(episode, today)
                } else {
                    // TMDB tarihi boşaltırsa (geçici bir veri boşluğu olabilir) eldeki tarihi koru.
                    val newAirDate = episode.airDate.ifBlank { existing.airDate }
                    if (existing.title != episode.title || existing.airDate != newAirDate) {
                        val newAlertShown = when {
                            // İleri bir tarihe (yeniden) planlandı: yayınlandığında tekrar haber ver.
                            newAirDate.isNotBlank() && newAirDate > today -> 0L
                            // Tarihi yeni öğrenilen ama çoktan geçmiş bir bölüm için eski haber verme.
                            existing.airDate.isBlank() && newAirDate.isNotBlank() &&
                                (daysUntil(newAirDate) ?: 0) < -STALE_EPISODE_ALERT_DAYS -> 1L
                            else -> existing.alertShown
                        }
                        tx.updateEpisodeDetails(
                            title = episode.title,
                            airDate = newAirDate,
                            alertShown = newAlertShown,
                            id = episode.id
                        )
                    }
                }
            }
        }

        EpisodeSyncPolicy.markSuccess(showId, ended = EpisodeSyncPolicy.isEndedStatus(details.status))
    }

    override suspend fun checkLocalEpisodeAlerts(): List<NewEpisodeAlert> {
        val q = queries()
        val today = todayIsoDate()
        val rows = q.getEpisodesReadyForAlert(today).awaitAsList()
        if (rows.isEmpty()) return emptyList()

        val firstId = (alertsFlow.value.maxOfOrNull { it.id } ?: 0L) + 1
        val now = currentTimeMillis()
        val newAlerts = rows.mapIndexed { index, row ->
            NewEpisodeAlert(
                id = firstId + index,
                showId = row.showId,
                showTitle = row.showTitle,
                season = row.season.toInt(),
                number = row.number.toInt(),
                title = row.title,
                airDate = row.airDate,
                timestamp = now,
                isSeasonFinale = row.isSeasonFinale
            )
        }
        writeInTransaction { tx -> rows.forEach { tx.markEpisodeAlertShown(it.id) } }

        alertsFlow.value += newAlerts
        return newAlerts
    }

    override suspend fun checkMovieReminders(): List<NewEpisodeAlert> {
        val today = todayIsoDate()
        val hour = currentMinuteOfDay() / 60
        val due = queries().getTrackedMedia().awaitAsList()
            .filter {
                it.type == MediaType.MOVIE.name && it.muteNotifications != 1L && it.movieWatched != 1L &&
                    isMovieReminderDue(it.releaseDate, today, hour)
            }
            .filter { MovieReminderLog.markSent(it.id, it.releaseDate) }

        val firstId = (alertsFlow.value.maxOfOrNull { it.id } ?: 0L) + 1
        val newAlerts = due.mapIndexed { index, movie ->
            NewEpisodeAlert(
                id = firstId + index,
                showId = movie.id,
                showTitle = movie.title,
                season = 0,
                number = 0,
                title = if (movie.releaseDate == today) "Bugün yayında" else "Yarın yayında",
                airDate = movie.releaseDate,
                timestamp = currentTimeMillis(),
                isMovie = true
            )
        }
        alertsFlow.value += newAlerts
        return newAlerts
    }

    // Bellek içi önbellek: showId -> Pair(fetchTimestampMs, List<Episode>)
    private val episodePreviewCache = mutableMapOf<Long, Pair<Long, List<Episode>>>()
    private val cacheMutex = Mutex()
    private val CACHE_TTL_MS = 15 * 60 * 1000L // 15 dakika

    // Bellek içi önbellek: mediaId -> Pair(fetchTimestampMs, TmdbDetail)
    private val detailCache = mutableMapOf<Long, Pair<Long, TmdbDetail>>()
    private val detailLocks = mutableMapOf<Long, Mutex>()
    private val detailCacheMutex = Mutex()

    /** Detay ekranı bunu aynı anda iki yerden ister; içerik başına kilit sayesinde tek istek gider. */
    private suspend fun cachedDetail(item: MediaItem): TmdbDetail {
        val itemLock = detailCacheMutex.withLock { detailLocks.getOrPut(item.id) { Mutex() } }
        return itemLock.withLock {
            val now = currentTimeMillis()
            val cached = detailCacheMutex.withLock { detailCache[item.id] }
            if (cached != null && now - cached.first < CACHE_TTL_MS) return@withLock cached.second
            fetchDetail(item.id, item.type).also { detail ->
                detailCacheMutex.withLock { detailCache[item.id] = now to detail }
            }
        }
    }

    override suspend fun getDetailExtras(item: MediaItem): DetailExtras =
        try {
            val detail = cachedDetail(item)
            fun isUsable(title: String) = title.isNotBlank() && !title.equals(item.title, ignoreCase = true)
            DetailExtras(
                backdropUrl = detail.backdropUrl,
                titles = AlternativeTitlesInfo(
                    originalTitle = detail.originalTitle?.trim()?.takeIf(::isUsable),
                    alternativeTitles = sortLatinFirst(
                        detail.alternativeTitles.mapNotNull { it.title?.trim() }.distinct().filter(::isUsable)
                    )
                )
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            DetailExtras()
        }

    /**
     * TMDB'nin önerisi yalnızca aynı türden (filme film, diziye dizi) sonuç verir. Diğer tür, ortak
     * konu/türe göre ayrıca aranır ve ikisi sırayla dizilir. Biri hata verirse diğeri gösterilir.
     */
    override suspend fun getSimilar(item: MediaItem): List<MediaItem> = coroutineScope {
        val sameType = async { fetchOrEmpty { recommendationHits(item) } }
        val otherType = async { fetchOrEmpty { counterpartHits(item) } }
        resolveSearchTitles(interleave(sameType.await(), otherType.await())) {
            coroutineScope {
                val sameTypeEn = async { fetchOrEmpty { recommendationHits(item, ENGLISH_LANGUAGE) } }
                val otherTypeEn = async { fetchOrEmpty { counterpartHits(item, ENGLISH_LANGUAGE) } }
                (sameTypeEn.await() + otherTypeEn.await()).map { it.item }
            }
        }
    }

    /** TMDB'nin [item] ile aynı türden önerileri. */
    private suspend fun recommendationHits(
        item: MediaItem,
        language: String = TmdbApiClient.DEFAULT_LANGUAGE
    ): List<SearchHit> =
        if (item.type == MediaType.MOVIE) {
            tmdbApiClient.getSimilarMovies(item.id.toInt(), language).map { it.toSearchHit() }
        } else {
            tmdbApiClient.getSimilarTvShows(tmdbTvId(item.id), language).map { it.toSearchHit() }
        }

    /**
     * [item] film ise benzer diziler, dizi ise benzer filmler: önce ortak anahtar kelimesi olanlar
     * (tür uyumu yüksek olan önce), yetmezse aynı tür ve dildeki popüler içerikler.
     */
    private suspend fun counterpartHits(
        item: MediaItem,
        language: String = TmdbApiClient.DEFAULT_LANGUAGE
    ): List<SearchHit> {
        val detail = cachedDetail(item)
        val genres = counterpartGenres(detail.genreIds, from = item.type)
        if (genres.isEmpty()) return emptyList()

        suspend fun discover(topic: DiscoverTopic): List<SearchHit> =
            if (item.type == MediaType.MOVIE) {
                tmdbApiClient.discoverTvShowsByTopic(topic, language).map { it.toSearchHit() }
            } else {
                tmdbApiClient.discoverMoviesByTopic(topic, language).map { it.toSearchHit() }
            }

        val anyGenre = genres.joinToString("|")
        val sameTopic = if (detail.keywordIds.isEmpty()) {
            emptyList()
        } else {
            discover(DiscoverTopic(genres = anyGenre, keywords = detail.keywordIds.joinToString("|")))
        }
        val sameGenre = if (sameTopic.size >= MIN_COUNTERPART_RESULTS) {
            emptyList()
        } else {
            discover(DiscoverTopic(genres = anyGenre, originalLanguage = detail.originalLanguage))
        }
        fun List<SearchHit>.byGenreMatch() = sortedByDescending { hit -> hit.genreIds.count { it in genres } }
        return (sameTopic.byGenreMatch() + sameGenre.byGenreMatch()).distinctBy { it.item.id }.take(MAX_COUNTERPART_RESULTS)
    }

    override suspend fun repairNonLatinTitles() {
        val today = todayIsoDate()
        if (getPlatformLocalStorageItem(TITLE_REPAIR_STORAGE_KEY) == today) return

        val q = queries()
        val targets = q.getAllMedia().awaitAsList().filter { hasNonLatinLetters(it.title) }
        val limiter = Semaphore(TITLE_REPAIR_CONCURRENCY)
        val results = coroutineScope {
            targets.map { row ->
                async {
                    limiter.withPermit {
                        try {
                            val latin = lookupLatinTitle(row.id, MediaType.valueOf(row.type))
                            if (latin != null && latin != row.title) {
                                q.updateMediaTitle(title = latin, id = row.id)
                            }
                            true
                        } catch (e: CancellationException) {
                            throw e
                        } catch (e: Exception) {
                            false
                        }
                    }
                }
            }.awaitAll()
        }
        // Hata veren olduysa bugün işaretleme; bir sonraki açılışta yeniden denensin.
        if (results.all { it }) setPlatformLocalStorageItem(TITLE_REPAIR_STORAGE_KEY, today)
    }

    override fun getWeeklyMovieSuggestions(): Flow<List<MediaItem>> = weeklyMovieSuggestionsFlow

    override suspend fun refreshWeeklyMovieSuggestions() {
        val q = queries()
        val favoriteMovies = q.getFavorites().awaitAsList()
            .filter { it.type == MediaType.MOVIE.name }
            .map { it.toMediaItem() }

        val week = currentWeek()
        val suggestions = coroutineScope {
            // Yalnızca film önerileri; [getSimilar] dizileri de karıştırır.
            favoriteMovies.map { movie ->
                async {
                    fetchOrEmpty {
                        resolveSearchTitles(recommendationHits(movie)) {
                            recommendationHits(movie, ENGLISH_LANGUAGE).map { it.item }
                        }
                    }
                }
            }.awaitAll()
        }
            .flatten()
            .distinctBy { it.id }
            .filter { candidate -> candidate.releaseDate in week }
            .filter { candidate ->
                // Zaten izlenmişse gösterme; takip listesinde olup henüz izlenmemişse göster.
                val local = q.getMediaById(candidate.id).awaitAsOneOrNull()
                local == null || local.movieWatched != 1L
            }

        weeklyMovieSuggestionsFlow.value = suggestions
        setPlatformLocalStorageItem(
            WEEKLY_SUGGESTIONS_STORAGE_KEY,
            suggestionsJson.encodeToString(ListSerializer(MediaItem.serializer()), suggestions)
        )
    }

    /** TMDB'den bir dizinin tüm sezon/bölümlerini eşzamanlı (paralel) çeker; sezon ve bölüm sırasıyla döner. */
    private suspend fun fetchAllEpisodesFromTmdb(showId: Long): List<Episode> {
        val now = currentTimeMillis()
        cacheMutex.withLock {
            episodePreviewCache[showId]?.let { (timestamp, cachedEpisodes) ->
                if (now - timestamp < CACHE_TTL_MS) {
                    return cachedEpisodes
                }
            }
        }

        val tmdbId = tmdbTvId(showId)
        val details = tmdbApiClient.getTvDetails(tmdbId)
        val seasonNumbers = details.seasons
            .map { it.seasonNumber }
            .filter { it > 0 } // 0. sezon genelde "özel bölümler" - şimdilik atlanıyor

        val episodes = coroutineScope {
            seasonNumbers.map { seasonNumber ->
                async {
                    try {
                        tmdbApiClient.getSeasonEpisodes(tmdbId, seasonNumber)
                    } catch (e: CancellationException) {
                        throw e
                    } catch (e: Exception) {
                        null
                    }
                }
            }.awaitAll()
                .filterNotNull()
                .flatMap { season -> season.episodes.map { it.toEpisode(showId) } }
                .sortedWith(compareBy({ it.season }, { it.number }))
        }

        cacheMutex.withLock {
            episodePreviewCache[showId] = Pair(now, episodes)
        }

        return episodes
    }

    /** Kimlik formülü değişirse kullanıcıların izlenme kaydı ve yedekleri boşa düşer. */
    private fun TvEpisodeDto.toEpisode(showId: Long) = Episode(
        id = showId * 10000 + seasonNumber * 100 + episodeNumber,
        showId = showId,
        season = seasonNumber,
        number = episodeNumber,
        title = name ?: "Bölüm $episodeNumber",
        airDate = airDate ?: ""
    )

    private fun MovieDto.toPreviewMediaItem(): MediaItem = MediaItem(
        id = id.toLong(),
        title = title,
        type = MediaType.MOVIE,
        posterUrl = getFullPosterUrl() ?: "",
        overview = overview ?: "",
        isFavorite = false,
        isTracking = false,
        muteNotifications = false,
        rating = voteAverage ?: 0.0,
        releaseDate = releaseDate ?: "",
        movieWatched = false
    )

    private fun TvShowDto.toPreviewMediaItem(): MediaItem = MediaItem(
        id = id.toLong() + TV_ID_OFFSET,
        title = name,
        type = MediaType.TV_SHOW,
        posterUrl = getFullPosterUrl() ?: "",
        overview = overview ?: "",
        isFavorite = false,
        isTracking = false,
        muteNotifications = false,
        rating = voteAverage ?: 0.0,
        releaseDate = firstAirDate ?: "",
        movieWatched = false
    )
}
