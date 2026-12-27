package org.percin.dizifilm

import org.percin.dizifilm.data.todayIsoDate
import org.percin.dizifilm.util.currentWeek
import org.percin.dizifilm.util.hasAired
import org.percin.dizifilm.util.isoDateDaysFromToday
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class DateFormatTest {
    @Test
    fun currentWeekHasSevenDaysIncludingToday() {
        val week = currentWeek()
        assertTrue(todayIsoDate() in week)
        assertEquals(7, (-10..10).count { isoDateDaysFromToday(it) in week })
        assertFalse("" in week)
    }

    @Test
    fun hasAiredComparesWithToday() {
        assertTrue(hasAired("2026-01-05", today = "2026-01-05"))
        assertFalse(hasAired("2026-01-06", today = "2026-01-05"))
        assertFalse(hasAired("", today = "2026-01-05"))
    }
}
