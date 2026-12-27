package org.percin.dizifilm

import android.app.Application

/**
 * ÖNEMLİ: AppContextHolder.appContext'i artık burada (MainActivity yerine) set ediyoruz.
 * Sebep: arka planda çalışan [EpisodeCheckWorker], uygulama hiç açılmamış olsa bile
 * (ör. telefon yeniden başladıktan sonra) çalıştırılabilir — bu durumda MainActivity hiç
 * oluşturulmaz. Application.onCreate() ise süreç her başladığında, herhangi bir
 * Activity/Worker/BroadcastReceiver'dan ÖNCE garanti çalışır.
 */
class DiziFilmApplication : Application() {
    override fun onCreate() {
        super.onCreate()
        AppContextHolder.appContext = this
        EpisodeCheckWorker.schedule(this)
        MovieReminderWorker.schedule(this)
    }
}
