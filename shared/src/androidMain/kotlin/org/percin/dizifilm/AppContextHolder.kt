package org.percin.dizifilm

import android.content.Context

/**
 * SharedPreferences gibi Context gerektiren Android işlemleri için uygulama
 * Context'ini saklar (API key gibi ayarların kalıcı olarak yazılabilmesi için gerekli).
 *
 * ÖNEMLİ: Application veya MainActivity sınıfınızın onCreate() metodunda
 * bir kez ayarlanması gerekir:
 *
 *     class MainActivity : ComponentActivity() {
 *         override fun onCreate(savedInstanceState: Bundle?) {
 *             super.onCreate(savedInstanceState)
 *             AppContextHolder.appContext = applicationContext
 *             ...
 *         }
 *     }
 *
 * Eğer bir Application sınıfınız varsa onun onCreate() metoduna koymak daha güvenlidir.
 */
object AppContextHolder {
    lateinit var appContext: Context
}
