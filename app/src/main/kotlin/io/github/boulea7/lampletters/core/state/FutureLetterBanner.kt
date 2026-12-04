package io.github.boulea7.lampletters.core.state

import io.github.boulea7.lampletters.core.model.Letter
import io.github.boulea7.lampletters.core.model.LetterKind
import io.github.boulea7.lampletters.core.time.LocalDates
import java.time.LocalDate
import java.time.ZoneId
import java.time.temporal.ChronoUnit

/**
 * Ritual banner facts for a USER_FUTURE letter that has been opened (either
 * after a real unlock or via the process-local demo preview). The banner shows
 * the writing date, the scheduled unlock date and the whole-day distance so
 * the reader can present the "letter from the past" payoff.
 */
data class FutureBannerInfo(
    val writtenDate: LocalDate,
    val unlockDate: LocalDate,
    /** 写信日到约定启封日的整天数（最早明天，通常 1；防御 coerceAtLeast 0）。 */
    val daysBetween: Int,
)

object FutureLetterBanner {
    fun of(letter: Letter, zone: ZoneId = ZoneId.systemDefault()): FutureBannerInfo? {
        if (letter.kind != LetterKind.USER_FUTURE) return null
        val unlockAt = letter.unlockAtEpochMs ?: return null
        val written = LocalDates.localDate(letter.createdAtEpochMs, zone)
        val unlock = LocalDates.localDate(unlockAt, zone)
        return FutureBannerInfo(
            writtenDate = written,
            unlockDate = unlock,
            daysBetween = ChronoUnit.DAYS.between(written, unlock).coerceAtLeast(0).toInt(),
        )
    }
}
