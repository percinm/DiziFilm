package org.percin.dizifilm.data.remote

import org.percin.dizifilm.data.currentTimeMillis
import org.percin.dizifilm.data.getPlatformLocalStorageItem
import org.percin.dizifilm.data.setPlatformLocalStorageItem

/**
 * Dizi başına TMDB senkron sıklığı:
 *  - Devam eden diziler: haftada bir.
 *  - Bitmiş/iptal edilmiş diziler: 30 günde bir (sonradan yeni sezonla geri dönebilirler).
 *  - Bir dizi için senkron hata verirse, bir sonraki denemeye kadar kısa bir bekleme uygulanır;
 *    böylece TMDB'de silinmiş bir dizi her saat başı tekrar tekrar istenmez.
 *
 * Durum, dizi başına tek bir yerel depolama anahtarında "başarıZamanı,bitmişMi,hataZamanı"
 * biçiminde tutulur (şema değişikliği gerektirmez).
 */
object EpisodeSyncPolicy {
    const val ONGOING_INTERVAL_MS = 7L * 24 * 60 * 60 * 1000 // 7 gün
    const val ENDED_INTERVAL_MS = 30L * 24 * 60 * 60 * 1000 // 30 gün
    const val FAILURE_BACKOFF_MS = 6L * 60 * 60 * 1000 // 6 saat

    private data class State(val successAt: Long, val ended: Boolean, val failureAt: Long)

    private fun key(showId: Long) = "episode_sync_state_$showId"

    private fun load(showId: Long): State? {
        val parts = getPlatformLocalStorageItem(key(showId))?.split(",") ?: return null
        if (parts.size != 3) return null
        return State(
            successAt = parts[0].toLongOrNull() ?: return null,
            ended = parts[1] == "1",
            failureAt = parts[2].toLongOrNull() ?: 0L
        )
    }

    private fun save(showId: Long, state: State) {
        setPlatformLocalStorageItem(
            key(showId),
            "${state.successAt},${if (state.ended) "1" else "0"},${state.failureAt}"
        )
    }

    /** Bu dizinin TMDB'den tekrar kontrol edilme sırası geldi mi? [force] tüm kapıları atlar. */
    fun isDue(showId: Long, force: Boolean = false): Boolean {
        if (force) return true
        val state = load(showId) ?: return true // hiç senkronlanmamış
        val now = currentTimeMillis()
        if (state.failureAt > state.successAt && now - state.failureAt < FAILURE_BACKOFF_MS) return false
        val interval = if (state.ended) ENDED_INTERVAL_MS else ONGOING_INTERVAL_MS
        return now - state.successAt >= interval
    }

    fun markSuccess(showId: Long, ended: Boolean) {
        save(showId, State(successAt = currentTimeMillis(), ended = ended, failureAt = 0L))
    }

    fun markFailure(showId: Long) {
        val previous = load(showId)
        save(
            showId,
            State(
                successAt = previous?.successAt ?: 0L,
                ended = previous?.ended ?: false,
                failureAt = currentTimeMillis()
            )
        )
    }

    /** TMDB'nin dizi durumu "bitti" anlamına geliyor mu? */
    fun isEndedStatus(status: String?): Boolean =
        status.equals("Ended", ignoreCase = true) || status.equals("Canceled", ignoreCase = true)
}
