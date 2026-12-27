package org.percin.dizifilm.domain

import kotlin.test.Test
import kotlin.test.assertFailsWith

class BackupValidationTest {
    private val item = BackupMediaItem(
        id = 1, title = "Dune", type = "MOVIE", posterUrl = "", overview = "", isFavorite = false,
        isTracking = true, muteNotifications = false, rating = 8.0, releaseDate = "", movieWatched = false
    )
    private val episode = BackupEpisode(
        id = 10, showId = 1, season = 1, number = 1, title = "Pilot", airDate = "", isWatched = false
    )

    private fun assertInvalid(data: AppBackupData) {
        assertFailsWith<InvalidBackupException> { data.validate() }
    }

    @Test
    fun acceptsValidBackup() =
        AppBackupData(mediaItems = listOf(item, item.copy(id = 2, type = "TV_SHOW")), episodes = listOf(episode)).validate()

    @Test
    fun rejectsUnknownType() = assertInvalid(AppBackupData(mediaItems = listOf(item.copy(type = "BOOK"))))

    @Test
    fun rejectsUnsupportedVersion() = assertInvalid(AppBackupData(version = 2, mediaItems = listOf(item)))

    @Test
    fun rejectsBadIds() {
        assertInvalid(AppBackupData(mediaItems = listOf(item.copy(id = 0))))
        assertInvalid(AppBackupData(episodes = listOf(episode.copy(showId = -1))))
        assertInvalid(AppBackupData(episodes = listOf(episode.copy(season = -1))))
    }
}
