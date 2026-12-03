package io.github.boulea7.lampletters.core.time

import io.github.boulea7.lampletters.core.TestFixtures
import io.github.boulea7.lampletters.core.model.Season
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test
import java.time.LocalDate

class SeasonCalendarTest {
    @Test
    fun mapsMonthsToSeasonsPerSpecTable() {
        assertEquals(Season.SPRING, SeasonCalendar.seasonForMonth(3))
        assertEquals(Season.SPRING, SeasonCalendar.seasonForMonth(4))
        assertEquals(Season.SPRING, SeasonCalendar.seasonForMonth(5))
        assertEquals(Season.SUMMER, SeasonCalendar.seasonForMonth(6))
        assertEquals(Season.SUMMER, SeasonCalendar.seasonForMonth(7))
        assertEquals(Season.SUMMER, SeasonCalendar.seasonForMonth(8))
        assertEquals(Season.AUTUMN, SeasonCalendar.seasonForMonth(9))
        assertEquals(Season.AUTUMN, SeasonCalendar.seasonForMonth(10))
        assertEquals(Season.AUTUMN, SeasonCalendar.seasonForMonth(11))
        assertEquals(Season.WINTER, SeasonCalendar.seasonForMonth(12))
        assertEquals(Season.WINTER, SeasonCalendar.seasonForMonth(1))
        assertEquals(Season.WINTER, SeasonCalendar.seasonForMonth(2))
    }

    @Test
    fun rejectsOutOfRangeMonth() {
        assertThrows(IllegalArgumentException::class.java) { SeasonCalendar.seasonForMonth(0) }
        assertThrows(IllegalArgumentException::class.java) { SeasonCalendar.seasonForMonth(13) }
    }

    @Test
    fun autoResolvesByDeviceMonthAndManualOverridePassesThrough() {
        val julyNoon = TestFixtures.at(2026, 7, 15, 12, 0)
        assertEquals(Season.SUMMER, SeasonCalendar.resolve(Season.AUTO, julyNoon, TestFixtures.ZONE))
        // Manual winter stays winter even in July.
        assertEquals(Season.WINTER, SeasonCalendar.resolve(Season.WINTER, julyNoon, TestFixtures.ZONE))
        val january = TestFixtures.at(2026, 1, 10, 8, 0)
        assertEquals(Season.WINTER, SeasonCalendar.resolve(Season.AUTO, january, TestFixtures.ZONE))
        assertEquals(Season.AUTUMN, SeasonCalendar.resolve(Season.AUTUMN, january, TestFixtures.ZONE))
    }

    @Test
    fun localDateHelpersUsePinnedZone() {
        // 2026-12-04 12:00 +08:00 is still 2026-12-04 in Shanghai.
        assertEquals(LocalDate.of(2026, 12, 4), LocalDates.localDate(TestFixtures.NOW, TestFixtures.ZONE))
        assertEquals(TestFixtures.dayMidnight(2026, 12, 4),
            LocalDates.startOfTodayEpochMs(TestFixtures.NOW, TestFixtures.ZONE))
        assertEquals(TestFixtures.TOMORROW_MIDNIGHT,
            LocalDates.tomorrowMidnightEpochMs(TestFixtures.NOW, TestFixtures.ZONE))
        assertEquals("2026-12-04", LocalDates.isoDate(TestFixtures.NOW, TestFixtures.ZONE))
        assertEquals("20261204", LocalDates.compactDate(TestFixtures.NOW, TestFixtures.ZONE))
        assertEquals("2026-12-04 12:00", LocalDates.dateTimeMinute(TestFixtures.NOW, TestFixtures.ZONE))
    }

    @Test
    fun defaultFutureDateIsTodayPlus365AtMidnight() {
        val expected = TestFixtures.dayMidnight(2027, 12, 4)
        assertEquals(expected, LocalDates.defaultUnlockEpochMs(TestFixtures.NOW, TestFixtures.ZONE))
    }

    @Test
    fun crossDayMidnightBoundaryChangesLocalDate() {
        val justBeforeMidnight = TestFixtures.at(2026, 12, 4, 23, 59)
        val justAfterMidnight = TestFixtures.at(2026, 12, 5, 0, 1)
        assertEquals(LocalDate.of(2026, 12, 4),
            LocalDates.localDate(justBeforeMidnight, TestFixtures.ZONE))
        assertEquals(LocalDate.of(2026, 12, 5),
            LocalDates.localDate(justAfterMidnight, TestFixtures.ZONE))
        assertEquals(TestFixtures.TOMORROW_MIDNIGHT,
            LocalDates.tomorrowMidnightEpochMs(justBeforeMidnight, TestFixtures.ZONE))
    }
}
