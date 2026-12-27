package org.percin.dizifilm.data

import android.content.Context
import app.cash.sqldelight.async.coroutines.synchronous
import app.cash.sqldelight.db.SqlDriver
import app.cash.sqldelight.driver.android.AndroidSqliteDriver
import org.percin.dizifilm.database.AppDatabase

class AndroidDatabaseDriverFactory(private val context: Context) : DatabaseDriverFactory {
    override suspend fun createDriver(): SqlDriver {
        // generateAsync=true olduğu için AppDatabase.Schema artık asenkron tipte;
        // AndroidSqliteDriver senkron bir şema beklediği için .synchronous() ile çeviriyoruz.
        return AndroidSqliteDriver(AppDatabase.Schema.synchronous(), context, "dizifilm.db")
    }
}
