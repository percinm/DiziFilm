package org.percin.dizifilm.domain

import kotlinx.serialization.Serializable

@Serializable
data class AppBackupData(
    val version: Int = 1,
    val exportDate: String = "",
    val apiKey: String? = null,
    val mediaItems: List<BackupMediaItem> = emptyList(),
    val episodes: List<BackupEpisode> = emptyList()
)

@Serializable
data class BackupMediaItem(
    val id: Long,
    val title: String,
    val type: String, // "TV_SHOW" or "MOVIE"
    val posterUrl: String,
    val overview: String,
    val isFavorite: Boolean,
    val isTracking: Boolean,
    val muteNotifications: Boolean,
    val rating: Double,
    val releaseDate: String,
    val movieWatched: Boolean
)

@Serializable
data class BackupEpisode(
    val id: Long,
    val showId: Long,
    val season: Int,
    val number: Int,
    val title: String,
    val airDate: String,
    val isWatched: Boolean
)


/** Yedek dosyasının içeriği geçersiz olduğunda, hiçbir veri yazılmadan fırlatılır. */
class InvalidBackupException(message: String) : Exception(message)

/** Bu uygulamanın yazdığı ve okuyabildiği yedek biçimi sürümü. */
private const val SUPPORTED_BACKUP_VERSION = 1

/** Veritabanına yazılması güvenli değilse [InvalidBackupException] fırlatır. */
fun AppBackupData.validate() {
    fun check(valid: Boolean, message: () -> String) {
        if (!valid) throw InvalidBackupException("Yedek geçersiz: ${message()}")
    }

    check(version == SUPPORTED_BACKUP_VERSION) { "desteklenmeyen sürüm ($version)." }

    val validTypes = MediaType.entries.map { it.name }.toSet()
    mediaItems.forEach { item ->
        check(item.id > 0) { "\"${item.title}\" için hatalı kimlik (${item.id})." }
        check(item.type in validTypes) { "\"${item.title}\" için bilinmeyen tür (${item.type})." }
    }
    episodes.forEach { ep ->
        check(ep.id > 0 && ep.showId > 0) { "\"${ep.title}\" bölümü için hatalı kimlik." }
        check(ep.season >= 0 && ep.number >= 0) { "\"${ep.title}\" için hatalı sezon/bölüm numarası." }
    }
}
