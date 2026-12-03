package io.github.boulea7.lampletters.core.stats

import io.github.boulea7.lampletters.core.model.Letter
import io.github.boulea7.lampletters.core.model.LetterKind
import io.github.boulea7.lampletters.core.model.LetterStatus
import io.github.boulea7.lampletters.core.rules.LetterRules

/**
 * Aggregate statistics over the letter collection for the About/statistics
 * surface and workflow checks. All status counts are time-derived at [nowMs],
 * so a future letter maturing changes the counts without any write.
 */
data class LetterStatistics(
    val totalLetters: Int,
    val seedClassicCount: Int,
    val userOrdinaryCount: Int,
    val userFutureCount: Int,
    val savedCount: Int,
    val sealedLockedCount: Int,
    val dueReadyCount: Int,
    val openedCount: Int,
    val exportedCount: Int,
    val unreadCount: Int,
    /** Body characters excluding whitespace (Chinese "字数" style count). */
    val totalBodyChars: Int,
    val totalParagraphs: Int,
) {
    val userLetterCount: Int get() = userOrdinaryCount + userFutureCount
}

object LetterStatisticsCalculator {
    fun compute(letters: List<Letter>, nowMs: Long): LetterStatistics {
        var seed = 0
        var ordinary = 0
        var future = 0
        var saved = 0
        var sealed = 0
        var due = 0
        var opened = 0
        var exported = 0
        var bodyChars = 0
        var paragraphs = 0

        for (letter in letters) {
            when (letter.kind) {
                LetterKind.SEED_CLASSIC -> seed++
                LetterKind.USER_ORDINARY -> ordinary++
                LetterKind.USER_FUTURE -> future++
            }
            when (letter.statusAt(nowMs)) {
                LetterStatus.SAVED -> saved++
                LetterStatus.SEALED -> sealed++
                LetterStatus.DUE_READY -> due++
                LetterStatus.OPENED -> opened++
            }
            if (letter.exportedAtEpochMs != null) exported++
            bodyChars += letter.body.count { !it.isWhitespace() }
            paragraphs += LetterRules.splitParagraphs(letter.body).size
        }

        return LetterStatistics(
            totalLetters = letters.size,
            seedClassicCount = seed,
            userOrdinaryCount = ordinary,
            userFutureCount = future,
            savedCount = saved,
            sealedLockedCount = sealed,
            dueReadyCount = due,
            openedCount = opened,
            exportedCount = exported,
            unreadCount = letters.size - opened,
            totalBodyChars = bodyChars,
            totalParagraphs = paragraphs,
        )
    }
}
