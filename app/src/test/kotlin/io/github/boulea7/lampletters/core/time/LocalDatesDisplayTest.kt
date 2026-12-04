package io.github.boulea7.lampletters.core.time

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.util.Locale

class LocalDatesDisplayTest {

    @Test
    fun mediumDateUsRendersDec72026() {
        assertEquals("Dec 7, 2026", LocalDates.displayDate(LocalDate.of(2026, 12, 7), Locale.US))
    }

    @Test
    fun mediumDateZhContainsYearMonthDayParts() {
        // Do not pin the full localized string: CLDR/JDK locale formatting can
        // vary slightly across JDK builds; the date parts must all be present.
        val zh = LocalDates.displayDate(LocalDate.of(2026, 12, 7), Locale.SIMPLIFIED_CHINESE)
        assertTrue("zh date should contain year: $zh", zh.contains("2026"))
        assertTrue("zh date should contain month: $zh", zh.contains("12"))
        assertTrue("zh date should contain day: $zh", zh.contains("7"))
    }
}
