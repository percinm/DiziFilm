package org.percin.dizifilm.domain

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class MovieReminderTest {
    private val today = "2026-12-31"
    private val movie = MediaItem(
        id = 1, title = "Film", type = MediaType.MOVIE, posterUrl = "", overview = "",
        isTracking = true, releaseDate = "2027-01-01"
    )

    @Test
    fun remindsOnEveningBeforeRelease() {
        assertFalse(isMovieReminderDue("2027-01-01", today, hour = 19))
        assertTrue(isMovieReminderDue("2027-01-01", today, hour = 20))
        assertFalse(isMovieReminderDue("2027-01-02", today, hour = 23))
    }

    @Test
    fun missedReminderIsStillDueOnReleaseDayOnly() {
        assertTrue(isMovieReminderDue(today, today, hour = 0))
        assertFalse(isMovieReminderDue("2026-12-30", today, hour = 21))
        assertFalse(isMovieReminderDue("", today, hour = 21))
    }

    @Test
    fun onlyUpcomingUnmutedMoviesWantReminder() {
        assertTrue(movie.wantsReleaseReminder(today))
        assertFalse(movie.copy(muteNotifications = true).wantsReleaseReminder(today))
        assertFalse(movie.copy(isTracking = false).wantsReleaseReminder(today))
        assertFalse(movie.copy(movieWatched = true).wantsReleaseReminder(today))
    }

    @Test
    fun bellIsShownOnlyForUpcomingMovies() {
        assertTrue(movie.copy(muteNotifications = true).isUpcomingMovie(today))
        assertFalse(movie.copy(releaseDate = today).isUpcomingMovie(today))
        assertFalse(movie.copy(releaseDate = "").isUpcomingMovie(today))
        assertFalse(movie.copy(type = MediaType.TV_SHOW).isUpcomingMovie(today))
    }

    @Test
    fun nextReminderTimeRollsOverToTomorrow() {
        assertEquals(1, minutesUntilMovieReminder(19 * 60 + 59))
        assertEquals(24 * 60, minutesUntilMovieReminder(20 * 60))
        assertEquals(20 * 60, minutesUntilMovieReminder(0))
    }
}
