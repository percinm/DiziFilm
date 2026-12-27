package org.percin.dizifilm.data

import app.cash.sqldelight.db.SqlDriver
import app.cash.sqldelight.driver.jdbc.sqlite.JdbcSqliteDriver
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.percin.dizifilm.database.AppDatabase
import org.percin.dizifilm.domain.AppBackupData
import org.percin.dizifilm.domain.BackupEpisode
import org.percin.dizifilm.domain.BackupMediaItem
import org.percin.dizifilm.domain.Episode
import org.percin.dizifilm.domain.InvalidBackupException
import org.percin.dizifilm.domain.MediaItem
import org.percin.dizifilm.domain.MediaType
import java.io.File
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertTrue

/**
 * Masaüstündeki gibi dosya tabanlı (iş parçacığı başına bağlantı açan) sürücüyle, geçici bir
 * veritabanında çalışır. Yedeklerde apiKey verilmez: JVM'de gerçek kullanıcı ayarlarına yazılırdı.
 */
class SqlDelightMediaRepositoryTest {
    private val showId = 1_000_000_001L
    private val dbFile = File.createTempFile("dizifilm-test", ".db")
    private lateinit var driver: SqlDriver
    private val repository = SqlDelightMediaRepository(object : DatabaseDriverFactory {
        override suspend fun createDriver(): SqlDriver =
            JdbcSqliteDriver("jdbc:sqlite:${dbFile.absolutePath}").also {
                AppDatabase.Schema.create(it).await()
                driver = it
            }
    })

    @AfterTest
    fun cleanUp() {
        if (::driver.isInitialized) driver.close()
        dbFile.delete()
    }

    private val show = BackupMediaItem(
        id = showId, title = "Dizi", type = "TV_SHOW", posterUrl = "", overview = "", isFavorite = true,
        isTracking = true, muteNotifications = false, rating = 8.0, releaseDate = "", movieWatched = false
    )

    private fun backupEpisodes(count: Int) = (1..count).map {
        BackupEpisode(
            id = it.toLong(), showId = showId, season = 1, number = it, title = "B$it",
            airDate = "2024-01-01", isWatched = false
        )
    }

    @Test
    fun restoreWritesAllRows() = runBlocking {
        repository.restoreBackupData(AppBackupData(mediaItems = listOf(show), episodes = backupEpisodes(500)))

        assertEquals("Dizi", repository.getAllMedia().first().single().title)
        assertEquals(500, repository.getEpisodesByShow().first()[showId].orEmpty().size)
    }

    @Test
    fun invalidBackupWritesNothing() = runBlocking {
        assertFailsWith<InvalidBackupException> {
            repository.restoreBackupData(AppBackupData(mediaItems = listOf(show, show.copy(id = 5, type = "BOOK"))))
        }
        assertTrue(repository.getAllMedia().first().isEmpty())
    }

    @Test
    fun failedRestoreRollsBack() = runBlocking {
        repository.getAllMedia().first() // veritabanını oluştur
        driver.execute(
            null,
            "CREATE TRIGGER boom BEFORE INSERT ON episodeTable WHEN NEW.id = 3 BEGIN SELECT RAISE(ABORT, 'boom'); END",
            0
        ).await()

        assertTrue(
            runCatching {
                repository.restoreBackupData(AppBackupData(mediaItems = listOf(show), episodes = backupEpisodes(5)))
            }.isFailure
        )
        assertTrue(repository.getAllMedia().first().isEmpty())
        assertTrue(repository.getEpisodesByShow().first()[showId].orEmpty().isEmpty())
    }

    @Test
    fun importAndBulkWatch() = runBlocking {
        val item = MediaItem(id = showId, title = "Dizi", type = MediaType.TV_SHOW, posterUrl = "", overview = "")
        val episodes = (1..20).map {
            Episode(
                id = it.toLong(), showId = showId, season = 1, number = it, title = "B$it",
                airDate = "2024-01-01", isWatched = false
            )
        }
        repository.importFromTmdb(item, episodes)
        repository.setEpisodesWatched((1L..10L).toList(), true)

        val stored = repository.getEpisodesByShow().first()[showId].orEmpty()
        assertEquals(20, stored.size)
        assertEquals((1L..10L).toList(), stored.filter { it.isWatched }.map { it.id })
    }

    @Test
    fun episodesAreGroupedByShowAndSorted() = runBlocking {
        val other = show.copy(id = showId + 1, title = "Diğer")
        fun episode(id: Long, show: Long, season: Int, number: Int) =
            BackupEpisode(id = id, showId = show, season = season, number = number, title = "", airDate = "", isWatched = false)
        repository.restoreBackupData(
            AppBackupData(
                mediaItems = listOf(show, other),
                episodes = listOf(
                    episode(1, showId, 2, 1), episode(2, showId, 1, 10),
                    episode(3, showId, 1, 2), episode(4, other.id, 1, 1)
                )
            )
        )

        val byShow = repository.getEpisodesByShow().first().mapValues { (_, list) -> list.map { it.id } }
        assertEquals(mapOf(showId to listOf(3L, 2L, 1L), other.id to listOf(4L)), byShow)
    }
}
