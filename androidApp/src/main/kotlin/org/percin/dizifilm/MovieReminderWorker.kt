package org.percin.dizifilm

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import kotlinx.coroutines.CancellationException
import org.percin.dizifilm.data.AndroidDatabaseDriverFactory
import org.percin.dizifilm.data.SqlDelightMediaRepository
import org.percin.dizifilm.data.currentMinuteOfDay
import org.percin.dizifilm.data.showAlertNotification
import org.percin.dizifilm.domain.minutesUntilMovieReminder
import java.util.concurrent.TimeUnit

/**
 * Her akşam 20.00'de yarın çıkacak filmleri hatırlatır; internet gerektirmez. Periyodik iş belirli
 * bir saati tutturamadığı için her çalışma bir sonrakini kurar. Android pil tasarrufu nedeniyle
 * çalışmayı geciktirebilir.
 */
class MovieReminderWorker(
    context: Context,
    params: WorkerParameters
) : CoroutineWorker(context, params) {

    override suspend fun doWork(): Result {
        try {
            SqlDelightMediaRepository(AndroidDatabaseDriverFactory(applicationContext))
                .checkMovieReminders()
                .forEach(::showAlertNotification)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            // EpisodeCheckWorker birkaç saat içinde yeniden dener; zincir kopmasın.
        }
        enqueue(applicationContext, ExistingWorkPolicy.APPEND_OR_REPLACE)
        return Result.success()
    }

    companion object {
        private const val WORK_NAME = "movie_reminder_worker"

        /** Uygulama her başladığında çağrılabilir; zaten kuruluysa dokunmaz. */
        fun schedule(context: Context) = enqueue(context, ExistingWorkPolicy.KEEP)

        private fun enqueue(context: Context, policy: ExistingWorkPolicy) {
            val delayMinutes = minutesUntilMovieReminder(currentMinuteOfDay()).toLong()
            val request = OneTimeWorkRequestBuilder<MovieReminderWorker>()
                .setInitialDelay(delayMinutes, TimeUnit.MINUTES)
                .build()
            WorkManager.getInstance(context).enqueueUniqueWork(WORK_NAME, policy, request)
        }
    }
}
