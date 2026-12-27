package org.percin.dizifilm.data.remote

import org.percin.dizifilm.data.currentTimeMillis
import org.percin.dizifilm.data.getPlatformLocalStorageItem
import org.percin.dizifilm.data.setPlatformLocalStorageItem

/**
 * TMDB senkron turunun en fazla günde bir başlatılmasını sağlar. Her dizinin kendi sıklığı
 * (devam edenler haftalık, bitmişler 30 günlük) [EpisodeSyncPolicy] tarafından belirlenir;
 * bu sınır sadece "dizilere tek tek bakma turunu" seyrekleştirir. Zaten bilinen bölümlerin
 * yayın tarihi kontrolü tamamen yerel olduğu için bu sınırlamaya tabi değildir.
 */
object EpisodeCheckScheduler {
    private const val STORAGE_KEY = "last_episode_check_at"
    private const val CHECK_INTERVAL_MS = 24L * 60 * 60 * 1000 // 1 gün

    fun isCheckDue(): Boolean {
        val last = getPlatformLocalStorageItem(STORAGE_KEY)?.toLongOrNull() ?: return true
        return currentTimeMillis() - last >= CHECK_INTERVAL_MS
    }

    fun markChecked() {
        setPlatformLocalStorageItem(STORAGE_KEY, currentTimeMillis().toString())
    }
}
