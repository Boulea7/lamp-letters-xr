package io.github.boulea7.lampletters.core.time

import io.github.boulea7.lampletters.core.model.Season
import java.time.ZoneId

/**
 * Maps calendar months to the four season themes (SPEC 4.2):
 * spring 3-5, summer 6-8, autumn 9-11, winter 12-2.
 */
object SeasonCalendar {
    fun seasonForMonth(month: Int): Season {
        require(month in 1..12) { "month must be in 1..12, was $month" }
        return when (month) {
            3, 4, 5 -> Season.SPRING
            6, 7, 8 -> Season.SUMMER
            9, 10, 11 -> Season.AUTUMN
            else -> Season.WINTER // 12, 1, 2
        }
    }

    /** Resolves [Season.AUTO] against the device-month at [nowMs]; manual choices pass through. */
    fun resolve(setting: Season, nowMs: Long, zone: ZoneId): Season =
        if (setting == Season.AUTO) {
            seasonForMonth(LocalDates.localDate(nowMs, zone).monthValue)
        } else {
            setting
        }
}
