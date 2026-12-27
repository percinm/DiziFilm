package org.percin.dizifilm.data

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.percin.dizifilm.domain.MediaItem
import org.percin.dizifilm.domain.NewEpisodeAlert

/**
 * Gerekiyorsa (Android 13+, iOS, web tarayıcısı) sistem bildirimi izni ister.
 * Uygulama başlangıcında bir kez çağrılması yeterlidir. Zaten izin varsa
 * veya platform izin gerektirmiyorsa (Desktop) hiçbir şey yapmaz.
 */
expect fun requestNotificationPermission()

/**
 * Platforma özel gerçek bir sistem bildirimi gösterir:
 * - Android/iOS: gerçek push-tarzı yerel bildirim
 * - Desktop: sistem tepsisi (system tray) balonu
 * - Web: tarayıcı Notification API'si
 * İzin verilmemişse veya platform desteklemiyorsa sessizce hiçbir şey yapmaz.
 *
 * [showId] bildirime tıklandığında hangi dizi/filmin detay ekranının açılacağını
 * belirler — her platformun kendi tıklama mekanizması (Android intent, iOS bildirim
 * delegate'i, masaüstü tepsi ikonu tıklaması, web bildirimi onclick'i) bu id'yi
 * [PendingNotificationNavigation]'a yazmalıdır.
 */
expect fun showSystemNotification(title: String, message: String, showId: Long)

/**
 * Film hatırlatmalarını işletim sistemi kendisi mi gösteriyor (iOS)? false ise uygulama içi döngü
 * ve Android'in arka plan işi `checkMovieReminders` ile gösterir.
 */
expect val systemDeliversMovieReminders: Boolean

/**
 * iOS'ta uygulama kapalıyken kod çalışmadığı için hatırlatmaları önceden sisteme kaydeder; her
 * çağrı öncekilerin yerine geçer. Diğer platformlarda bir şey yapmaz.
 */
expect fun scheduleMovieReminders(movies: List<MediaItem>)

/** Yeni bölüm uyarısını ya da film hatırlatmasını sistem bildirimi olarak gösterir (uygulama içi döngü ve Android arka plan işi kullanır). */
fun showAlertNotification(alert: NewEpisodeAlert) {
    showSystemNotification(
        title = if (alert.isSeasonFinale) "🎬 ${alert.showTitle} — Sezon Finali" else alert.showTitle,
        message = when {
            alert.isMovie -> "Film ${alert.title.lowercase()}"
            alert.isSeasonFinale -> "Sezon ${alert.season} finali yayınlandı: ${alert.title}"
            else -> "Sezon ${alert.season}, Bölüm ${alert.number}: ${alert.title} yayınlandı"
        },
        showId = alert.showId
    )
}

/**
 * Bir sistem bildirimine (uygulama kapalıyken veya arka plandayken) tıklandığında hangi
 * dizinin/filmin açılması gerektiğini platformdan bağımsız şekilde taşıyan paylaşılan durum.
 *
 * Akış: platforma özel bildirim tıklama işleyicisi [open] çağırır → [App] composable'ı
 * [pendingShowId]'yi dinler, ilgili öğeyi bulup detay ekranını açar, sonra [consumed] ile
 * temizler (aksi hâlde her recomposition'da tekrar açılmaya çalışılır).
 */
object PendingNotificationNavigation {
    private val _pendingShowId = MutableStateFlow<Long?>(null)
    val pendingShowId: StateFlow<Long?> = _pendingShowId.asStateFlow()

    fun open(showId: Long) {
        _pendingShowId.value = showId
    }

    fun consumed() {
        _pendingShowId.value = null
    }
}
