package org.percin.dizifilm.data

private const val STORAGE_KEY = "movie_reminders_sent"

/**
 * Hatırlatması gönderilen filmler, yerel depolamada "filmId:yayınTarihi,..." biçiminde (şema
 * değişikliği gerektirmez). Tarih de tutulduğundan ertelenen film yeni tarihinde yeniden hatırlatılır.
 */
internal object MovieReminderLog {
    /** Kaydeder; daha önce kaydedilmemişse true döner. Yayın tarihi geçen kayıtlar temizlenir. */
    fun markSent(movieId: Long, releaseDate: String): Boolean {
        val today = todayIsoDate()
        val sent = getPlatformLocalStorageItem(STORAGE_KEY).orEmpty().split(",")
            .filter { it.isNotBlank() && it.substringAfter(":") >= today }
        val entry = "$movieId:$releaseDate"
        if (entry in sent) return false
        setPlatformLocalStorageItem(STORAGE_KEY, (sent + entry).joinToString(","))
        return true
    }
}
