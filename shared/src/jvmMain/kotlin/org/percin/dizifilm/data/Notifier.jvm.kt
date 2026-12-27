package org.percin.dizifilm.data

import java.awt.Color
import java.awt.SystemTray
import java.awt.TrayIcon
import java.awt.Window
import java.awt.event.ActionListener
import java.awt.image.BufferedImage
import org.percin.dizifilm.domain.MediaItem

actual fun requestNotificationPermission() {
    // Masaüstünde ayrı bir izin akışı yok, sistem tepsisi doğrudan kullanılabilir.
}

/**
 * Uygulamanın ana penceresi (Window) burada tutulur ki bildirim balonuna tıklandığında
 * pencereyi öne getirebilelim. main()/uygulama giriş noktanızda bir kez atanmalı:
 *
 *     Window(onCloseRequest = ::exitApplication) {
 *         DesktopWindowHolder.window = this.window
 *         App(...)
 *     }
 *
 * Atanmazsa bildirime tıklamak yine de ilgili diziyi/filmi açar, sadece pencereyi
 * otomatik öne getirmez (kullanıcı zaten görev çubuğundan pencereye geçebilir).
 */
object DesktopWindowHolder {
    var window: Window? = null
}

private var cachedTrayIcon: TrayIcon? = null
private var currentClickListener: ActionListener? = null

private fun getOrCreateTrayIcon(): TrayIcon? {
    cachedTrayIcon?.let { return it }
    if (!SystemTray.isSupported()) return null

    return try {
        val image = BufferedImage(16, 16, BufferedImage.TYPE_INT_ARGB).apply {
            val g = createGraphics()
            g.color = Color(124, 58, 237) // Uygulamanın mor tonuna yakın
            g.fillOval(0, 0, 16, 16)
            g.dispose()
        }
        val icon = TrayIcon(image, "DiziFilm Takip")
        icon.isImageAutoSize = true
        SystemTray.getSystemTray().add(icon)
        cachedTrayIcon = icon
        icon
    } catch (e: Exception) {
        null
    }
}

actual fun showSystemNotification(title: String, message: String, showId: Long) {
    val icon = getOrCreateTrayIcon() ?: return

    // TrayIcon'da tıklama dinleyicisi ikonun kendisine bağlanır (mesaj başına değil),
    // bu yüzden her yeni bildirimde eskisini kaldırıp en son showId'yi taşıyan yenisini
    // takıyoruz — balona tıklandığında hep EN SON gösterilen bildirimin dizisi açılır.
    currentClickListener?.let { icon.removeActionListener(it) }
    val listener = ActionListener {
        PendingNotificationNavigation.open(showId)
        DesktopWindowHolder.window?.let { window ->
            window.isVisible = true
            window.toFront()
            window.requestFocus()
        }
    }
    icon.addActionListener(listener)
    currentClickListener = listener

    try {
        icon.displayMessage(title, message, TrayIcon.MessageType.INFO)
    } catch (e: Exception) {
        // Bazı Linux masaüstü ortamlarında tray balonu desteklenmeyebilir; yut.
    }
}

actual val systemDeliversMovieReminders: Boolean = false

actual fun scheduleMovieReminders(movies: List<MediaItem>) = Unit
