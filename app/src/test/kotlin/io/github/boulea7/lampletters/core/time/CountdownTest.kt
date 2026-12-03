package io.github.boulea7.lampletters.core.time

import io.github.boulea7.lampletters.core.TestFixtures
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class CountdownTest {
    @Test
    fun decomposesMillisIntoDaysHoursMinutesSeconds() {
        val remaining = RemainingTime(
            RemainingTime.DAY_MILLIS + 2 * RemainingTime.HOUR_MILLIS +
                3 * RemainingTime.MINUTE_MILLIS + 4 * RemainingTime.SECOND_MILLIS,
        )
        assertEquals(1L, remaining.days)
        assertEquals(2L, remaining.hours)
        assertEquals(3L, remaining.minutes)
        assertEquals(4L, remaining.seconds)
    }

    @Test
    fun negativeDeltaIsDueAndClamped() {
        val remaining = RemainingTime(-5_000L)
        assertTrue(remaining.isDue)
        assertEquals(0L, remaining.safeMillis)
        assertEquals("已到启封日", Countdowns.formatZh(remaining))
        assertEquals("Unlock day has arrived", Countdowns.formatEn(remaining))
    }

    @Test
    fun chineseCardCopyUsesDaysAndHours() {
        val twoDaysTwelveHours = Countdowns.remaining(
            unlockAtEpochMs = 2L * RemainingTime.DAY_MILLIS + 12L * RemainingTime.HOUR_MILLIS,
            nowMs = 0L,
        )
        assertEquals("还有 2 天 12 小时", Countdowns.formatZh(twoDaysTwelveHours))
        assertEquals("2d 12h left", Countdowns.formatEn(twoDaysTwelveHours))
    }

    @Test
    fun subDayCountdownFallsBackToHoursAndMinutes() {
        val oneHourFiveMinutes = RemainingTime(
            1L * RemainingTime.HOUR_MILLIS + 5L * RemainingTime.MINUTE_MILLIS,
        )
        assertEquals("还有 1 小时 5 分", Countdowns.formatZh(oneHourFiveMinutes))

        val fortyTwoMinutes = RemainingTime(42L * RemainingTime.MINUTE_MILLIS)
        assertEquals("还有 42 分钟", Countdowns.formatZh(fortyTwoMinutes))
        assertEquals("42m left", Countdowns.formatEn(fortyTwoMinutes))
    }

    @Test
    fun realCrossDayCountdownFromNoonToNextMidnightIsTwelveHours() {
        // 2026-12-04 12:00 +08 -> 2026-12-05 00:00 +08 is exactly 12 hours.
        val remaining = Countdowns.remaining(TestFixtures.TOMORROW_MIDNIGHT, TestFixtures.NOW)
        assertEquals(0L, remaining.days)
        assertEquals(12L, remaining.hours)
        assertEquals("还有 12 小时 0 分", Countdowns.formatZh(remaining))
    }
}
