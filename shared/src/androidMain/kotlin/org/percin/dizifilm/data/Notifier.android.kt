package org.percin.dizifilm.data

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.ActivityCompat
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import org.percin.dizifilm.AppContextHolder
import org.percin.dizifilm.domain.MediaItem

private const val CHANNEL_ID = "new_episode_alerts"

/** MainActivity'nin intent extra'larından okuyacağı, tıklanan bildirimin dizi/film id'si. */
const val EXTRA_NOTIFICATION_SHOW_ID = "org.percin.dizifilm.EXTRA_SHOW_ID"

/**
 * Android 13+ (TIRAMISU) için çalışma zamanı bildirim izni bir Activity üzerinden
 * (permission launcher ile) istenmelidir; bunu MainActivity içinde yapıyoruz.
 * Burada, kütüphane (shared) tarafında Activity'ye erişimimiz olmadığı için ekstra
 * bir şey yapmıyoruz — showSystemNotification zaten izin yoksa sessizce çıkar.
 */
actual fun requestNotificationPermission() {
    // Bkz. androidApp/MainActivity.kt -> requestNotificationPermissionIfNeeded()
}

actual fun showSystemNotification(title: String, message: String, showId: Long) {
    val context = AppContextHolder.appContext
    val manager = context.getSystemService(NotificationManager::class.java) ?: return

    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
        val channel = NotificationChannel(
            CHANNEL_ID,
            "Yeni Bölüm ve Film Bildirimleri",
            NotificationManager.IMPORTANCE_DEFAULT
        ).apply {
            description = "Takip ettiğiniz dizilerde yeni bölüm yayınlandığında, filmlerde yayından bir gün önce bildirir."
        }
        manager.createNotificationChannel(channel)
    }

    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
        ActivityCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS)
        != PackageManager.PERMISSION_GRANTED
    ) {
        return // Bildirim izni yok; sessizce çık.
    }

    // Bildirime tıklanınca uygulamanın (kapalıysa açılıp, açıksa öne gelip) doğru diziyi
    // gösterebilmesi için launcher intent'e showId'yi extra olarak ekliyoruz. Activity sınıf
    // adını bilmemize gerek kalmasın diye paket adından launcher intent'i dinamik alıyoruz.
    val launchIntent = context.packageManager.getLaunchIntentForPackage(context.packageName)?.apply {
        action = Intent.ACTION_MAIN
        addCategory(Intent.CATEGORY_LAUNCHER)
        flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
        putExtra(EXTRA_NOTIFICATION_SHOW_ID, showId)
    }

    val contentIntent = launchIntent?.let {
        PendingIntent.getActivity(
            context,
            showId.toInt(), // her dizi için ayrı bir request code: PendingIntent'ler birbirini ezmesin
            it,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    val notification = NotificationCompat.Builder(context, CHANNEL_ID)
        .setSmallIcon(android.R.drawable.ic_dialog_info)
        .setContentTitle(title)
        .setContentText(message)
        .setStyle(NotificationCompat.BigTextStyle().bigText(message))
        .setAutoCancel(true)
        .setPriority(NotificationCompat.PRIORITY_DEFAULT)
        .apply { contentIntent?.let { setContentIntent(it) } }
        .build()

    try {
        NotificationManagerCompat.from(context).notify(showId.toInt(), notification)
    } catch (e: SecurityException) {
        // İzin son anda geri alınmış olabilir; yut.
    }
}

actual val systemDeliversMovieReminders: Boolean = false

actual fun scheduleMovieReminders(movies: List<MediaItem>) = Unit
