package org.percin.dizifilm

import android.Manifest
import android.content.Intent
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.remember
import org.percin.dizifilm.data.AndroidDatabaseDriverFactory
import org.percin.dizifilm.data.EXTRA_NOTIFICATION_SHOW_ID
import org.percin.dizifilm.data.PendingNotificationNavigation
import org.percin.dizifilm.data.SqlDelightMediaRepository

class MainActivity : ComponentActivity() {

    private val notificationPermissionLauncher =
        registerForActivityResult(ActivityResultContracts.RequestPermission()) { /* sonuç ne olursa olsun devam */ }

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)

        // AppContextHolder.appContext artık DiziFilmApplication.onCreate() içinde set ediliyor
        // (bkz. o dosyadaki not) — EpisodeCheckWorker, MainActivity hiç açılmamışken de çalışabilmeli.
        requestNotificationPermissionIfNeeded()
        handleNotificationIntent(intent)

        setContent {
            val repository = remember {
                SqlDelightMediaRepository(AndroidDatabaseDriverFactory(applicationContext))
            }
            App(repository)
        }
    }

    // Uygulama zaten açıkken (arka planda/ön planda) bir bildirime tıklanırsa buraya düşer;
    // onCreate yeniden çağrılmaz, o yüzden intent'i burada da ayrıca okumamız gerekiyor.
    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        handleNotificationIntent(intent)
    }

    /** Bildirime tıklanarak açıldıysa, taşınan showId'yi okuyup detay ekranının açılması için işaretler. */
    private fun handleNotificationIntent(intent: Intent?) {
        val showId = intent?.getLongExtra(EXTRA_NOTIFICATION_SHOW_ID, -1L) ?: -1L
        if (showId != -1L) {
            PendingNotificationNavigation.open(showId)
        }
    }

    /** Android 13 (TIRAMISU) ve üzeri, bildirim göstermek için çalışma zamanı izni ister. */
    private fun requestNotificationPermissionIfNeeded() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }
}
