package org.percin.dizifilm.data

import org.percin.dizifilm.domain.MediaItem
import org.w3c.notifications.Notification
import org.w3c.notifications.NotificationOptions

@OptIn(kotlin.js.ExperimentalWasmJsInterop::class)
actual fun requestNotificationPermission() {
    try {
        Notification.requestPermission()
    } catch (e: Throwable) {
        // Tarayıcı desteklemiyor veya izin isteği reddedildi; yut.
    }
}

@OptIn(kotlin.js.ExperimentalWasmJsInterop::class)
actual fun showSystemNotification(title: String, message: String, showId: Long) {
    try {
        if (Notification.permission.toString() != "granted") return
        val options = NotificationOptions(body = message)
        val notification = Notification(title, options)
        notification.onclick = {
            PendingNotificationNavigation.open(showId)
        }
    } catch (e: Throwable) {
        // Sessizce yut.
    }
}

actual val systemDeliversMovieReminders: Boolean = false

actual fun scheduleMovieReminders(movies: List<MediaItem>) = Unit
