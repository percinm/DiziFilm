package org.percin.dizifilm.data

import app.cash.sqldelight.db.SqlDriver
import app.cash.sqldelight.driver.worker.WebWorkerDriver
import org.percin.dizifilm.database.AppDatabase
import org.w3c.dom.Worker

/**
 * NOT: Bu dosya en az emin olduğum parça — JsDatabaseDriverFactory'nin wasmJs'e uyarlanmış
 * hâli. Kotlin/JS'teki `js("new URL(...)")` çağrısı `dynamic` döndürüyordu ve Worker'a
 * doğrudan verilebiliyordu; wasmJs'te `dynamic` tipi yok, o yüzden URL'yi düz bir String
 * olarak alıyorum (@JsFun ile). `WebWorkerDriver` ve `@cashapp/sqldelight-sqljs-worker`
 * paketinin sizin SqlDelight sürümünüzde wasmJs hedefini gerçekten desteklediğini
 * derleyicisiz doğrulayamadım — build başarısız olursa `shared/build.gradle.kts`'i
 * paylaşırsanız tam sürüme göre düzeltebilirim.
 */
class WasmJsDatabaseDriverFactory : DatabaseDriverFactory {
    override suspend fun createDriver(): SqlDriver {
        val driver = WebWorkerDriver(Worker(sqlJsWorkerUrl()))
        AppDatabase.Schema.create(driver).await()
        return driver
    }
}

@OptIn(kotlin.js.ExperimentalWasmJsInterop::class)
@JsFun("""() => new URL("@cashapp/sqldelight-sqljs-worker/sqljs.worker.js", import.meta.url).toString()""")
private external fun sqlJsWorkerUrl(): String
