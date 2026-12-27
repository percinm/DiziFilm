package org.percin.dizifilm.data

import kotlinx.cinterop.ExperimentalForeignApi
import org.percin.dizifilm.domain.MOVIE_REMINDER_HOUR
import org.percin.dizifilm.domain.MediaItem
import org.percin.dizifilm.util.isoDatePlusDays
import platform.Foundation.NSCalendar
import platform.Foundation.NSCalendarIdentifierGregorian
import platform.Foundation.NSDateComponents
import platform.Foundation.NSUUID
import platform.UserNotifications.UNAuthorizationOptionAlert
import platform.UserNotifications.UNAuthorizationOptionBadge
import platform.UserNotifications.UNAuthorizationOptionSound
import platform.UserNotifications.UNCalendarNotificationTrigger
import platform.UserNotifications.UNMutableNotificationContent
import platform.UserNotifications.UNNotification
import platform.UserNotifications.UNNotificationPresentationOptionAlert
import platform.UserNotifications.UNNotificationPresentationOptionSound
import platform.UserNotifications.UNNotificationPresentationOptions
import platform.UserNotifications.UNNotificationRequest
import platform.UserNotifications.UNNotificationResponse
import platform.UserNotifications.UNNotificationSound
import platform.UserNotifications.UNUserNotificationCenter
import platform.UserNotifications.UNUserNotificationCenterDelegateProtocol
import platform.darwin.NSObject

/** Bildirimin userInfo sözlüğünde showId'yi taşımak için kullanılan anahtar. */
private const val SHOW_ID_USER_INFO_KEY = "showId"

actual fun requestNotificationPermission() {
    UNUserNotificationCenter.currentNotificationCenter().requestAuthorizationWithOptions(
        options = UNAuthorizationOptionAlert or UNAuthorizationOptionSound or UNAuthorizationOptionBadge
    ) { _, _ -> }
}

private fun notificationContent(title: String, message: String, showId: Long) =
    UNMutableNotificationContent().apply {
        setTitle(title)
        setBody(message)
        setSound(UNNotificationSound.defaultSound)
        setUserInfo(mapOf(SHOW_ID_USER_INFO_KEY to showId.toString()))
    }

actual fun showSystemNotification(title: String, message: String, showId: Long) {
    val request = UNNotificationRequest.requestWithIdentifier(
        identifier = NSUUID().UUIDString(),
        content = notificationContent(title, message, showId),
        trigger = null // null = hemen göster
    )

    UNUserNotificationCenter.currentNotificationCenter().addNotificationRequest(request) { }
}

/** iOS uygulama başına en fazla 64 bekleyen bildirim tutar; en yakın tarihliler yeterli. */
private const val MAX_SCHEDULED_REMINDERS = 50
private const val SCHEDULED_REMINDERS_KEY = "scheduled_movie_reminder_ids"

actual val systemDeliversMovieReminders: Boolean = true

actual fun scheduleMovieReminders(movies: List<MediaItem>) {
    val center = UNUserNotificationCenter.currentNotificationCenter()
    val previousIds = getPlatformLocalStorageItem(SCHEDULED_REMINDERS_KEY).orEmpty().split(",").filter { it.isNotBlank() }
    if (previousIds.isNotEmpty()) center.removePendingNotificationRequestsWithIdentifiers(previousIds)

    val scheduledIds = movies.sortedBy { it.releaseDate }.take(MAX_SCHEDULED_REMINDERS).mapNotNull { movie ->
        val (reminderYear, reminderMonth, reminderDay) = isoDatePlusDays(movie.releaseDate, -1).split("-")
            .mapNotNull { it.toLongOrNull() }
            .takeIf { it.size == 3 } ?: return@mapNotNull null
        val fireAt = NSDateComponents().apply {
            calendar = NSCalendar(calendarIdentifier = NSCalendarIdentifierGregorian)
            year = reminderYear
            month = reminderMonth
            day = reminderDay
            hour = MOVIE_REMINDER_HOUR.toLong()
            minute = 0
        }
        val id = "movie_reminder_${movie.id}"
        val request = UNNotificationRequest.requestWithIdentifier(
            identifier = id,
            content = notificationContent(movie.title, "Film yarın yayında", movie.id),
            trigger = UNCalendarNotificationTrigger.triggerWithDateMatchingComponents(fireAt, repeats = false)
        )
        center.addNotificationRequest(request) { }
        id
    }
    setPlatformLocalStorageItem(SCHEDULED_REMINDERS_KEY, scheduledIds.joinToString(","))
}

/**
 * Bildirime dokunulduğunda (uygulama arka plandayken/kapalıyken) çağrılır, userInfo'daki
 * showId'yi okuyup [PendingNotificationNavigation]'a yazar. Uygulama ön plandayken bildirim
 * gelirse de (willPresentNotification) yine de göstermeye devam eder — aksi hâlde iOS'ta
 * uygulama açıkken gelen bildirimler varsayılan olarak sessizce yutulur.
 */
@OptIn(ExperimentalForeignApi::class)
private class NotificationCenterDelegate : NSObject(), UNUserNotificationCenterDelegateProtocol {

    override fun userNotificationCenter(
        center: UNUserNotificationCenter,
        didReceiveNotificationResponse: UNNotificationResponse,
        withCompletionHandler: () -> Unit
    ) {
        val showIdString = didReceiveNotificationResponse.notification.request.content.userInfo[SHOW_ID_USER_INFO_KEY] as? String
        showIdString?.toLongOrNull()?.let { PendingNotificationNavigation.open(it) }
        withCompletionHandler()
    }

    override fun userNotificationCenter(
        center: UNUserNotificationCenter,
        willPresentNotification: UNNotification,
        withCompletionHandler: (UNNotificationPresentationOptions) -> Unit
    ) {
        withCompletionHandler(UNNotificationPresentationOptionAlert or UNNotificationPresentationOptionSound)
    }
}

private val notificationCenterDelegate = NotificationCenterDelegate()

/**
 * Bildirim tıklamalarının yakalanabilmesi için bir kez çağrılması gerekir —
 * [org.percin.dizifilm.MainViewController] içinde uygulama başlatılırken çağrılıyor.
 */
fun installNotificationDelegate() {
    UNUserNotificationCenter.currentNotificationCenter().delegate = notificationCenterDelegate
}
