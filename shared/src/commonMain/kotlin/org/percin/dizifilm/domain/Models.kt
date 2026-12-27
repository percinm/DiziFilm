package org.percin.dizifilm.domain

import kotlinx.serialization.Serializable

enum class MediaType {
    TV_SHOW,
    MOVIE
}

@Serializable
data class MediaItem(
    val id: Long,
    val title: String,
    val type: MediaType,
    val posterUrl: String,
    val overview: String,
    val isFavorite: Boolean = false,
    val isTracking: Boolean = false,
    val muteNotifications: Boolean = false,
    val rating: Double = 0.0,
    val releaseDate: String = "",
    val movieWatched: Boolean = false // Only for movies
)

@Serializable
data class Episode(
    val id: Long,
    val showId: Long,
    val season: Int,
    val number: Int,
    val title: String,
    val airDate: String,
    val isWatched: Boolean = false
)

/** Yeni bölüm uyarısı; [isMovie] ise film hatırlatmasıdır (sezon/bölüm 0, [title] "Yarın yayında" gibi metin). */
@Serializable
data class NewEpisodeAlert(
    val id: Long,
    val showId: Long,
    val showTitle: String,
    val season: Int,
    val number: Int,
    val title: String,
    val airDate: String,
    val timestamp: Long,
    val isSeasonFinale: Boolean = false,
    val isMovie: Boolean = false
)

/**
 * Detay ekranında gösterilecek orijinal ad ve alternatif (farklı ülke/dilde) adlar.
 * Veritabanına kaydedilmez — backdrop/benzer içerikler gibi, detay ekranı her açıldığında
 * TMDB'den ayrıca çekilir. Japon yapımlarında TMDB'nin "orijinal ad" alanı genelde zaten
 * Latin harfleriyle (romaji) tutulur; ayrıca bir çeviri/transliterasyon yapılmaz.
 */
data class AlternativeTitlesInfo(
    val originalTitle: String?,
    val alternativeTitles: List<String>
)

/** Detay ekranında tek TMDB isteğiyle gelen, veritabanına kaydedilmeyen ek bilgiler. */
data class DetailExtras(
    val backdropUrl: String? = null,
    val titles: AlternativeTitlesInfo = AlternativeTitlesInfo(originalTitle = null, alternativeTitles = emptyList())
)
