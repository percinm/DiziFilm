package org.percin.dizifilm.domain

import org.percin.dizifilm.data.todayIsoDate
import org.percin.dizifilm.util.isoDatePlusDays

/** Film hatırlatması yayından bir gün önce bu saatte (yerel saat) gönderilir. */
const val MOVIE_REMINDER_HOUR = 20

/** Yayın tarihi belli ve henüz gelmemiş film. Tarihi bilinmeyen film sayılmaz. */
fun MediaItem.isUpcomingMovie(today: String = todayIsoDate()): Boolean =
    type == MediaType.MOVIE && releaseDate > today

/** Şu an bu filmin hatırlatması gönderilecek mi (takipte, bildirimi açık, izlenmemiş ve çıkmamış)? */
fun MediaItem.wantsReleaseReminder(today: String = todayIsoDate()): Boolean =
    isUpcomingMovie(today) && isTracking && !muteNotifications && !movieWatched

/**
 * Hatırlatma zamanı geldi mi: yayından bir gün önce [MOVIE_REMINDER_HOUR]'dan sonra. Cihaz o akşam
 * kapalıysa kaçmasın diye yayın günü boyunca da geçerlidir.
 */
fun isMovieReminderDue(releaseDate: String, today: String, hour: Int): Boolean =
    releaseDate.isNotBlank() &&
        (releaseDate == today || (hour >= MOVIE_REMINDER_HOUR && releaseDate == isoDatePlusDays(today, 1)))

/** Günün [minuteOfDay]. dakikasından bir sonraki hatırlatma saatine kalan dakika (1..1440). */
fun minutesUntilMovieReminder(minuteOfDay: Int): Int {
    val remaining = MOVIE_REMINDER_HOUR * 60 - minuteOfDay
    return if (remaining > 0) remaining else remaining + 24 * 60
}
