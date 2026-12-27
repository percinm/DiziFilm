package org.percin.dizifilm.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.serialization.json.Json
import kotlin.coroutines.cancellation.CancellationException
import org.percin.dizifilm.data.remote.EpisodeCheckScheduler
import org.percin.dizifilm.data.remote.InvalidApiKeyException
import org.percin.dizifilm.data.remote.MissingApiKeyException
import org.percin.dizifilm.data.remote.TmdbRateLimitException
import org.percin.dizifilm.data.remote.WeeklySuggestionScheduler
import org.percin.dizifilm.data.currentMinuteOfDay
import org.percin.dizifilm.data.requestNotificationPermission
import org.percin.dizifilm.data.scheduleMovieReminders
import org.percin.dizifilm.data.showAlertNotification
import org.percin.dizifilm.data.systemDeliversMovieReminders
import org.percin.dizifilm.domain.AppBackupData
import org.percin.dizifilm.domain.DetailExtras
import org.percin.dizifilm.domain.Episode
import org.percin.dizifilm.domain.InvalidBackupException
import org.percin.dizifilm.domain.MediaItem
import org.percin.dizifilm.domain.MediaRepository
import org.percin.dizifilm.domain.minutesUntilMovieReminder
import org.percin.dizifilm.domain.wantsReleaseReminder

import kotlin.time.Duration.Companion.minutes

sealed interface TmdbSearchState {
    data object Idle : TmdbSearchState
    data object Loading : TmdbSearchState
    /** [query] null ise sonuçlar "popüler/yeni" listesidir, doluysa arama sonucudur. */
    data class Success(val results: List<MediaItem>, val query: String? = null) : TmdbSearchState
    data class Error(val message: String) : TmdbSearchState
}

class MainViewModel(private val repository: MediaRepository) : ViewModel() {
    val allMedia = repository.getAllMedia().stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())
    val trackedMedia = repository.getTrackedMedia().stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())
    val favorites = repository.getFavorites().stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())
    val alerts = repository.getActiveAlerts().stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())
    val weeklyMovieSuggestions = repository.getWeeklyMovieSuggestions().stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    val episodesCache = repository.getEpisodesByShow().stateIn(viewModelScope, SharingStarted.Eagerly, emptyMap())

    private val _tmdbSearchState = MutableStateFlow<TmdbSearchState>(TmdbSearchState.Idle)
    val tmdbSearchState = _tmdbSearchState.asStateFlow()

    private val _importingIds = MutableStateFlow<Set<Long>>(emptySet())
    val importingIds = _importingIds.asStateFlow()

    init {
        // Eskiden kaydedilmiş, adı kanji/Kiril gibi Latin olmayan içerikleri İngilizce/romaji
        // adlarıyla düzelt (günde en fazla bir kez; hata olursa sessizce atlanır).
        viewModelScope.launch {
            try {
                repository.repairNonLatinTitles()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                // Bir sonraki açılışta yeniden denenir.
            }
        }
    }

    fun toggleFavorite(id: Long) {
        viewModelScope.launch { repository.toggleFavorite(id) }
    }

    fun toggleTracking(id: Long) {
        viewModelScope.launch { repository.toggleTracking(id) }
    }

    fun toggleNotifications(id: Long) {
        viewModelScope.launch { repository.toggleNotifications(id) }
    }

    fun setEpisodeWatched(item: MediaItem, episodeId: Long, isWatched: Boolean, knownEpisodes: List<Episode>? = null) {
        viewModelScope.launch {
            ensureImportedAndTracked(item, knownEpisodes)
            repository.setEpisodeWatched(episodeId, isWatched)
        }
    }

    fun setMovieWatched(item: MediaItem, isWatched: Boolean) {
        viewModelScope.launch {
            ensureImportedAndTracked(item)
            repository.setMovieWatched(item.id, isWatched)
        }
    }

    /** Birden fazla bölümü tek seferde izlendi/izlenmedi olarak işaretler (ör. "önceki bölümleri de işaretle"). */
    fun setEpisodesWatched(item: MediaItem, episodeIds: List<Long>, isWatched: Boolean, knownEpisodes: List<Episode>? = null) {
        viewModelScope.launch {
            ensureImportedAndTracked(item, knownEpisodes)
            repository.setEpisodesWatched(episodeIds, isWatched)
        }
    }

    /**
     * İçerik henüz veritabanında yoksa TMDB'den içe aktarır (otomatik olarak takibe alınır).
     * Zaten varsa ama takipten çıkarılmışsa, izleme geçmişini/favoriyi bozmadan tekrar takibe alır.
     * Zaten takip ediliyorsa hiçbir şey yapmaz. Arama ekranındaki "Ekle" butonu ve "bir bölümü/filmi
     * izledim işaretleme" akışları (otomatik takibe alma kuralı) aynı bu fonksiyonu kullanır.
     * [knownEpisodes] verilmişse (ör. detay ekranında zaten önizlenmişse) TMDB'ye tekrar gidilmez.
     */
    private suspend fun ensureImportedAndTracked(item: MediaItem, knownEpisodes: List<Episode>? = null) {
        if (item.id in _importingIds.value) return // zaten içe aktarılıyor, tekrar tetikleme

        val existing = allMedia.value.firstOrNull { it.id == item.id }
        if (existing != null && existing.isTracking) return // zaten takip ediliyor, yapacak bir şey yok

        _importingIds.update { it + item.id }
        try {
            if (existing == null) {
                repository.importFromTmdb(item, knownEpisodes)
            } else {
                repository.toggleTracking(item.id)
            }
        } catch (e: Exception) {
            // İçe aktarma başarısız olursa sessizce yut; kullanıcı tekrar deneyebilir.
        } finally {
            _importingIds.update { it - item.id }
        }
    }

    /** Henüz takip listesine eklenmemiş bir dizinin bölümlerini, kaydetmeden TMDB'den önizler. */
    suspend fun fetchPreviewEpisodes(item: MediaItem): List<Episode> {
        return try {
            repository.getTvShowEpisodesPreview(item.id)
        } catch (e: Exception) {
            emptyList()
        }
    }

    /** Detay ekranının arka plan görselini, orijinal ve alternatif adlarını çeker (hata olursa boş döner). */
    suspend fun fetchDetailExtras(item: MediaItem): DetailExtras = repository.getDetailExtras(item)

    /** Detay ekranının altında gösterilecek "Benzer İçerikler" listesini TMDB'den çeker. */
    suspend fun fetchSimilar(item: MediaItem): List<MediaItem> = repository.getSimilar(item)

    private val _isRefreshing = MutableStateFlow(false)
    val isRefreshing = _isRefreshing.asStateFlow()

    /**
     * Kullanıcının aşağı çekerek tetiklediği manuel yenileme: günlük/haftalık TMDB senkron sınırlamalarını
     * göz ardı edip anında kontrol eder, sonra yerel bölüm/uyarı kontrolünü de çalıştırır.
     */
    fun manualRefresh() {
        if (_isRefreshing.value) return
        viewModelScope.launch {
            _isRefreshing.value = true
            try {
                // force = true: dizi başına haftalık/30 günlük sınırları atlar.
                val ok = repository.syncNewEpisodesFromTmdb(force = true)
                if (ok) EpisodeCheckScheduler.markChecked()
                repository.checkLocalEpisodeAlerts()
            } catch (e: Exception) {
                // Sessizce yut; kullanıcı tekrar deneyebilir.
            } finally {
                _isRefreshing.value = false
            }
        }
    }

    fun dismissAlert(alertId: Long) {
        viewModelScope.launch { repository.dismissAlert(alertId) }
    }

    private var periodicCheckStarted = false

    /**
     * İki katmanlı periyodik kontrol:
     * 1) Yerel: veritabanındaki bölümlerin yayın tarihi geçmiş mi diye bakar (TMDB'ye gitmez,
     *    ucuzdur), saatte bir çalışır.
     * 2) TMDB senkronu: TMDB'de olup henüz yerelde bilinmeyen yeni sezon/bölüm var mı diye
     *    bakar (ağ isteği içerir), günde bir tur başlatır (her dizi kendi haftalık/30 günlük sınırına uyar).
     * App() içinden bir kez çağrılması yeterlidir (tekrar çağrılırsa görmezden gelinir).
     */
    fun startPeriodicEpisodeCheck() {
        if (periodicCheckStarted) return
        periodicCheckStarted = true

        requestNotificationPermission()

        if (systemDeliversMovieReminders) {
            // Film eklenince, tarihi değişince ya da çana basılınca sistemdeki kayıtlar yenilenir.
            viewModelScope.launch {
                repository.getTrackedMedia()
                    .map { list -> list.filter { it.wantsReleaseReminder() } }
                    .distinctUntilChanged()
                    .collect { scheduleMovieReminders(it) }
            }
        }

        viewModelScope.launch {
            while (true) {
                try {
                    repository.checkLocalEpisodeAlerts().forEach(::showAlertNotification)
                    if (!systemDeliversMovieReminders) {
                        repository.checkMovieReminders().forEach(::showAlertNotification)
                    }
                } catch (e: Exception) {
                    // Sessizce yut; bir sonraki denemede tekrar çalışır.
                }

                if (EpisodeCheckScheduler.isCheckDue()) {
                    try {
                        // Hata veren dizi olursa tur "yapıldı" sayılmaz; saat başı tekrar denenir
                        // (hatalı diziler EpisodeSyncPolicy'deki kısa beklemeyle korunur).
                        if (repository.syncNewEpisodesFromTmdb()) EpisodeCheckScheduler.markChecked()
                    } catch (e: Exception) {
                        // Sessizce yut; bir sonraki denemede tekrar çalışır.
                    }
                }

                if (WeeklySuggestionScheduler.isCheckDue()) {
                    try {
                        repository.refreshWeeklyMovieSuggestions()
                    } catch (e: Exception) {
                        // Sessizce yut; bir sonraki çarşamba tekrar denenir.
                    }
                    WeeklySuggestionScheduler.markChecked()
                }

                // Saatte bir "sırası geldi mi?" diye kontrol et; film hatırlatma saatini kaçırma.
                delay(minOf(60, minutesUntilMovieReminder(currentMinuteOfDay())).minutes)
            }
        }
    }

    fun searchTmdb(query: String) {
        if (query.isBlank()) {
            loadTrending()
            return
        }
        runTmdbFetch(query = query) { repository.searchTmdb(query) }
    }

    /** Arama sorgusu boşken güncel (son dönemde çıkan/yayında olan) ve henüz listende olmayan içerikleri yükler. */
    fun loadTrending() {
        runTmdbFetch(query = null) { repository.discoverTmdb() }
    }

    private var tmdbFetchJob: Job? = null

    /** [searchTmdb] ve [loadTrending] için ortak yükleme/hata akışı — ikisi de aynı hataları aynı şekilde ele alır. */
    private fun runTmdbFetch(query: String?, fetch: suspend () -> List<MediaItem>) {
        // Geç dönen eski arama, yenisinin sonucunu ezmesin.
        tmdbFetchJob?.cancel()
        _tmdbSearchState.value = TmdbSearchState.Loading
        tmdbFetchJob = viewModelScope.launch {
            try {
                _tmdbSearchState.value = TmdbSearchState.Success(fetch(), query = query)
            } catch (e: CancellationException) {
                throw e
            } catch (e: MissingApiKeyException) {
                _tmdbSearchState.value = TmdbSearchState.Error(e.message ?: "API key ayarlanmamış.")
            } catch (e: InvalidApiKeyException) {
                _tmdbSearchState.value = TmdbSearchState.Error(e.message ?: "Geçersiz API key.")
            } catch (e: TmdbRateLimitException) {
                _tmdbSearchState.value = TmdbSearchState.Error(e.message ?: "İstek limiti aşıldı.")
            } catch (e: Exception) {
                _tmdbSearchState.value = TmdbSearchState.Error("TMDB'ye ulaşılamadı: ${e.message ?: "Bilinmeyen hata"}")
            }
        }
    }


    /** Arama ekranındaki "Ekle" butonu: [ensureImportedAndTracked] ile aynı kuralı uygular. */
    fun importFromTmdb(item: MediaItem, knownEpisodes: List<Episode>? = null) {
        viewModelScope.launch { ensureImportedAndTracked(item, knownEpisodes) }
    }

    private val jsonPretty = Json { prettyPrint = true; ignoreUnknownKeys = true }

    suspend fun exportDataJson(): String {
        val backupData = repository.exportBackupData()
        return jsonPretty.encodeToString(AppBackupData.serializer(), backupData)
    }

    suspend fun importDataJson(jsonString: String): Result<String> {
        return try {
            val backupData = jsonPretty.decodeFromString(AppBackupData.serializer(), jsonString.trim())
            if (backupData.mediaItems.isEmpty() && backupData.apiKey.isNullOrBlank()) {
                return Result.failure(Exception("Yedek verisi boş veya geçersiz format."))
            }
            repository.restoreBackupData(backupData)
            Result.success("Yedek başarıyla yüklendi (${backupData.mediaItems.size} içerik, ${backupData.episodes.size} bölüm).")
        } catch (e: CancellationException) {
            throw e
        } catch (e: InvalidBackupException) {
            Result.failure(e)
        } catch (e: Exception) {
            Result.failure(Exception("JSON biçim hatası: ${e.message ?: "Geçersiz veri"}"))
        }
    }
}
