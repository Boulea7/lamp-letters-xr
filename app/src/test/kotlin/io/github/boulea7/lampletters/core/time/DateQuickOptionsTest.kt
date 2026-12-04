package io.github.boulea7.lampletters.core.time

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

/**
 * Guards the writing-desk date quick presets (onboarding 问题5): the three
 * shortcuts must be exactly today + 7 days / +1 month / +3 months and all must
 * satisfy the picker's "earliest is tomorrow" rule. The presets are anchored
 * to today rather than the currently selected date so repeated taps cannot
 * accumulate relative shifts.
 */
class DateQuickOptionsTest {

    @Test
    fun quickUnlockDatesArePlusSevenDaysOneMonthAndThreeMonths() {
        val today = LocalDate.of(2026, 12, 4)

        val dates = LocalDates.quickUnlockDates(today)

        assertEquals(3, dates.size)
        assertEquals(today.plusDays(7), dates[0])
        assertEquals(today.plusMonths(1), dates[1])
        assertEquals(today.plusMonths(3), dates[2])
        assertEquals(LocalDate.of(2026, 12, 11), dates[0])
        assertEquals(LocalDate.of(2027, 1, 4), dates[1])
        assertEquals(LocalDate.of(2027, 3, 4), dates[2])
    }

    @Test
    fun quickUnlockDatesAreAllAfterTomorrow() {
        // Pin a month-end boundary too: plusMonths clamps (e.g. Jan 31 -> Feb 28),
        // but every preset remains well after the minimum selectable tomorrow.
        listOf(LocalDate.of(2026, 12, 4), LocalDate.of(2027, 1, 31), LocalDate.of(2026, 2, 28)).forEach { today ->
            val tomorrow = today.plusDays(1)
            LocalDates.quickUnlockDates(today).forEach { date ->
                assertTrue("quick date $date must be after tomorrow $tomorrow (today=$today)", date.isAfter(tomorrow))
            }
        }
    }
}
