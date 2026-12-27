package org.percin.dizifilm.domain

import kotlinx.coroutines.flow.Flow

interface MediaRepository {
    fun getAllMedia(): Flow<List<MediaItem>>

    fun getTrackedMedia(): Flow<List<MediaItem>>
    fun getFavorites(): Flow<List<MediaItem>>
    /** Dizi kimliği -> bölümleri (sezon, sonra bölüm numarası sırasıyla). Bölümü olmayan dizi haritada yer almaz. */
    fun getEpisodesByShow(): Flow<Map<Long, List<Episode>>>

    suspend fun toggleFavorite(id: Long)
    suspend fun toggleTracking(id: Long)
    suspend fun toggleNotifications(id: Long)
    suspend fun setEpisodeWatched(episodeId: Long, isWatched: Boolean)
    /** Birden fazla bölümü tek transaction'da işaretler. */
    suspend fun setEpisodesWatched(episodeIds: List<Long>, isWatched: Boolean)
    suspend fun setMovieWatched(movieId: Long, isWatched: Boolean)

    // Alert System
    fun getActiveAlerts(): Flow<List<NewEpisodeAlert>>
    suspend fun dismissAlert(alertId: Long)

    // Backup & Restore System
    suspend fun exportBackupData(): AppBackupData
    /** Yedeği mevcut verilerle birleştirir. Geçersizse hiçbir şey yazmadan [InvalidBackupException] fırlatır. */
    suspend fun restoreBackupData(backupData: AppBackupData)

    // TMDB Entegrasyonu
    /**
     * TMDB üzerinde film + dizi arar, henüz veritabanına kaydedilmemiş sonuçları döner.
     * API key ayarlanmamışsa MissingApiKeyException fırlatır.
     */
    suspend fun searchTmdb(query: String): List<MediaItem>

    /**
     * Arama sorgusu boşken gösterilecek, TMDB'de o an popüler olan film + dizileri döner.
     * API key ayarlanmamışsa MissingApiKeyException fırlatır.
     */
    suspend fun discoverTmdb(): List<MediaItem>

    /**
     * Arama sonucundaki bir içeriği veritabanına kalıcı olarak ekler.
     * Dizi ise TMDB'den tüm sezon/bölüm bilgilerini de çekip kaydeder — ancak [knownEpisodes]
     * verilmişse (ör. detay ekranında önizleme olarak zaten çekilmişse) TMDB'ye TEKRAR
     * gitmez, doğrudan bu listeyi kullanır. Bu, "takibe eklerken bölümler kaybolup tekrar
     * yükleniyor" gecikmesini önler.
     */
    suspend fun importFromTmdb(item: MediaItem, knownEpisodes: List<Episode>? = null)

    /**
     * Henüz veritabanına eklenmemiş bir dizinin TMDB'deki tüm sezon/bölüm
     * bilgilerini kaydetmeden (sadece görüntülemek için) döner.
     */
    suspend fun getTvShowEpisodesPreview(showId: Long): List<Episode>

    /**
     * Takip edilen dizileri TMDB ile eşitler: yerelde olmayan yeni bölümleri/sezonları ekler ve
     * bilinen bölümlerin yayın tarihi/başlığı değişmişse günceller. Dizi başına sıklık sınırı
     * vardır: devam eden diziler haftada bir, bitmiş/iptal edilmiş diziler 30 günde bir
     * kontrol edilir (sonradan yeni sezonla dönebilirler). [force] bu sınırları yok sayar
     * (kullanıcının manuel yenilemesi için).
     *
     * Takipteki çıkmamış filmlerin yayın tarihini de yeniler.
     *
     * @return tüm kontrol edilen içerikler başarıyla eşitlendiyse true, en az biri hata verdiyse false.
     */
    suspend fun syncNewEpisodesFromTmdb(force: Boolean = false): Boolean

    /**
     * Tamamen yerel: veritabanındaki bölümler arasında yayın tarihi gelmiş ama henüz
     * uyarısı gösterilmemiş olanları bulur, uyarı oluşturur ve "gösterildi" olarak işaretler.
     * TMDB'ye istek atmaz, sık çağrılabilir (ör. saatte bir).
     */
    suspend fun checkLocalEpisodeAlerts(): List<NewEpisodeAlert>

    /**
     * Tamamen yerel: takipteki, bildirimi açık ve izlenmemiş filmlerden hatırlatma zamanı gelenleri
     * (bkz. [isMovieReminderDue]) döner. Her film ve yayın tarihi için yalnızca bir kez döner.
     */
    suspend fun checkMovieReminders(): List<NewEpisodeAlert>

    /**
     * Detay ekranında gösterilecek geniş arka plan görselini, orijinal adı ve alternatif adları tek
     * TMDB isteğiyle (kısa süreli önbellekle) getirir. Veritabanına kaydedilmez; hata olursa boş döner.
     */
    suspend fun getDetailExtras(item: MediaItem): DetailExtras

    /**
     * Benzer dizi ve filmleri karışık (biri dizi biri film) döner (arama sonucu gibi önizleme amaçlı,
     * veritabanına kaydedilmez). API key yoksa veya istek başarısız olursa boş liste döner —
     * bu ikincil/keşif amaçlı bir liste olduğu için detay ekranını hataya düşürmemeli.
     */
    suspend fun getSimilar(item: MediaItem): List<MediaItem>

    /**
     * Veritabanında başlığı Latin harfli olmayan (ör. kanji/Kiril) içerikleri İngilizce ya da
     * romaji adlarıyla değiştirir. Günde en fazla bir kez çalışır; arama sonuçlarındaki
     * ad seçimi eklenmeden önce kaydedilmiş içerikleri düzeltmek içindir.
     */
    suspend fun repairNonLatinTitles()

    /**
     * Favori filmlere göre, TMDB "önerilenler" taramasından elde edilen ve içinde
     * bulunduğumuz hafta yayınlanacak/vizyona girecek filmleri döner. Önbelleklenmiş
     * sonuçtur; [refreshWeeklyMovieSuggestions] çağrılmadan güncellenmez, uygulama
     * yeniden açıldığında da son önbellek geri yüklenir.
     */
    fun getWeeklyMovieSuggestions(): Flow<List<MediaItem>>

    /**
     * Favori filmler üzerinden TMDB önerilerini tarayıp bu hafta çıkan/çıkacak ilgili
     * filmleri bulur ve önbelleğe yazar (zaten izlenmiş olanlar elenir, takip listesinde
     * olup henüz izlenmemiş olanlar korunur). Favori film sayısı kadar TMDB isteği içerir
     * — sık çağrılmamalı, arayan taraf (ör. [org.percin.dizifilm.data.remote.WeeklySuggestionScheduler])
     * bunu sınırlamalıdır.
     */
    suspend fun refreshWeeklyMovieSuggestions()
}
