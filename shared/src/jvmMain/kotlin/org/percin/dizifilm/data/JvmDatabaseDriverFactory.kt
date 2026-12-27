package org.percin.dizifilm.data

import app.cash.sqldelight.db.SqlDriver
import app.cash.sqldelight.driver.jdbc.sqlite.JdbcSqliteDriver
import org.percin.dizifilm.database.AppDatabase
import java.io.File

class JvmDatabaseDriverFactory : DatabaseDriverFactory {
    override suspend fun createDriver(): SqlDriver {
        val databaseFile = File(System.getProperty("user.home"), "dizifilm.db")
        val driver = JdbcSqliteDriver("jdbc:sqlite:${databaseFile.absolutePath}")
        try {
            AppDatabase.Schema.create(driver).await()
        } catch (e: Exception) {
            // Zaten oluşturulmuş
        }
        return driver
    }
}
