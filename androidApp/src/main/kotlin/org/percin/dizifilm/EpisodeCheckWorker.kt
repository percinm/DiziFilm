package org.percin.dizifilm

import android.content.Context
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.NetworkType
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import org.percin.dizifilm.data.AndroidDatabaseDriverFactory
import org.percin.dizifilm.data.SqlDelightMediaRepository
import org.percin.dizifilm.data.remote.EpisodeCheckScheduler
import org.percin.dizifilm.data.remote.WeeklySuggestionScheduler
import org.percin.dizifilm.data.showAlertNotification
import java.util.concurrent.TimeUnit

/**
 * Uygulama kapalıyken/arka plandayken de yeni bölüm bildirimlerinin düşmesini sağlar.
 *
 * Eskiden bu kontrol yalnızca MainViewModel.startPeriodicEpisodeCheck() içinde,
 * App() açıkken çalışan bir viewModelScope döngüsüyle yapılıyordu — uygulama kapatılınca
 * (veya hiç açılmadıysa) süreç tamamen dururdu, bu yüzden bildirim hiç gelmiyordu.
 * Burada aynı mantığı (yerel tarih kontrolü + gerekirse TMDB senkronu), WorkManager'ın
 * periyodik olarak tetiklediği bağımsız bir işte tekrar ediyoruz.
 */
class EpisodeCheckWorker(
    context: Context,
    params: WorkerParameters
) : CoroutineWorker(context, params) {

    override suspend fun doWork(): Result {
        return try {
            val repository = SqlDelightMediaRepository(AndroidDatabaseDriverFactory(applicationContext))

            repository.checkLocalEpisodeAlerts().forEach(::showAlertNotification)
            // Asıl zamanlama MovieReminderWorker'da; o çalışamadıysa burada yakalanır.
            repository.checkMovieReminders().forEach(::showAlertNotification)

            if (EpisodeCheckScheduler.isCheckDue()) {
                // Her dizi kendi haftalık/30 günlük sınırına uyar; hata veren dizi olursa tur
                // "yapıldı" sayılmaz ve bir sonraki çalışmada (6 saat sonra) yeniden denenir.
                if (repository.syncNewEpisodesFromTmdb()) EpisodeCheckScheduler.markChecked()
            }

            if (WeeklySuggestionScheduler.isCheckDue()) {
                repository.refreshWeeklyMovieSuggestions()
                WeeklySuggestionScheduler.markChecked()
            }

            Result.success()
        } catch (e: Exception) {
            // Ağ yoktur, TMDB anlık hata verir vb. — WorkManager'ın backoff politikasıyla
            // bir süre sonra otomatik tekrar denemesi için retry döndürüyoruz.
            Result.retry()
        }
    }

    companion object {
        private const val WORK_NAME = "episode_check_worker"

        /**
         * Periyodik işi kaydeder. [ExistingPeriodicWorkPolicy.KEEP] sayesinde uygulama her
         * açıldığında (Application.onCreate her seferinde çağrılır) tekrar tekrar çağrılması
         * zararsızdır — zaten kayıtlıysa dokunulmaz, periyot sıfırlanmaz.
         *
         * 6 saatlik aralık: yerel tarih kontrolü ucuz olduğu için sık çalıştırılabilir; TMDB
         * senkronu zaten [EpisodeCheckScheduler] günde bire, dizi başına da [EpisodeSyncPolicy]
         * ile haftalık/30 günlük sınırlanıyor. Android'in
         * Doze/App Standby kısıtlamaları nedeniyle gerçek çalışma zamanı birkaç saat gecikebilir,
         * bu normaldir.
         */
        fun schedule(context: Context) {
            val constraints = Constraints.Builder()
                .setRequiredNetworkType(NetworkType.CONNECTED)
                .build()

            val request = PeriodicWorkRequestBuilder<EpisodeCheckWorker>(6, TimeUnit.HOURS)
                .setConstraints(constraints)
                .build()

            WorkManager.getInstance(context).enqueueUniquePeriodicWork(
                WORK_NAME,
                ExistingPeriodicWorkPolicy.KEEP,
                request
            )
        }
    }
}
