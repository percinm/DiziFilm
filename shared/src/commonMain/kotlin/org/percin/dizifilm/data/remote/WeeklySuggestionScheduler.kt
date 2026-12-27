package org.percin.dizifilm.data.remote

import org.percin.dizifilm.data.getPlatformLocalStorageItem
import org.percin.dizifilm.data.setPlatformLocalStorageItem
import org.percin.dizifilm.data.todayIsoDate
import org.percin.dizifilm.util.isWednesday

/**
 * Favori filmlere göre "bu hafta çıkanlar" önerisinin (bkz. [org.percin.dizifilm.domain.MediaRepository.refreshWeeklyMovieSuggestions])
 * en fazla haftada bir, sadece çarşamba günleri yenilenmesini sağlar. [EpisodeCheckScheduler]'dan
 * farklı olarak sabit bir gün aralığı değil, belirli bir haftanın günü kullanır: bugün çarşamba
 * DEĞİLSE hiçbir zaman "sırası geldi" demez; çarşambaysa ve o gün için daha önce çalışmadıysa
 * (aynı çarşamba tekrar tekrar tetiklenmesin diye) sırası gelmiş sayılır.
 */
object WeeklySuggestionScheduler {
    private const val STORAGE_KEY = "last_weekly_movie_suggestion_check_date"

    fun isCheckDue(): Boolean {
        val today = todayIsoDate()
        if (!isWednesday(today)) return false
        return getPlatformLocalStorageItem(STORAGE_KEY) != today
    }

    fun markChecked() {
        setPlatformLocalStorageItem(STORAGE_KEY, todayIsoDate())
    }
}
