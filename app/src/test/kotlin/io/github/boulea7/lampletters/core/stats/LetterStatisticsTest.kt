package io.github.boulea7.lampletters.core.stats

import io.github.boulea7.lampletters.core.TestFixtures
import io.github.boulea7.lampletters.core.model.LetterKind
import org.junit.Assert.assertEquals
import org.junit.Test

class LetterStatisticsTest {
    @Test
    fun computesCountsByKindAndTimeDerivedStatus() {
        val now = TestFixtures.NOW
        val letters = listOf(
            TestFixtures.compliantSeedLetter(id = "seed-1"),
            TestFixtures.compliantSeedLetter(id = "seed-2").copy(openedAtEpochMs = now),
            TestFixtures.letter(id = "ord-1", kind = LetterKind.USER_ORDINARY),
            TestFixtures.letter(
                id = "ord-2", kind = LetterKind.USER_ORDINARY,
                openedAtEpochMs = now, exportedAtEpochMs = now,
            ),
            TestFixtures.letter(
                id = "fut-sealed", kind = LetterKind.USER_FUTURE,
                unlockAtEpochMs = TestFixtures.TOMORROW_MIDNIGHT,
            ),
            TestFixtures.letter(
                id = "fut-due", kind = LetterKind.USER_FUTURE,
                unlockAtEpochMs = TestFixtures.dayMidnight(2026, 12, 3),
            ),
        )

        val stats = LetterStatisticsCalculator.compute(letters, now)
        assertEquals(6, stats.totalLetters)
        assertEquals(2, stats.seedClassicCount)
        assertEquals(2, stats.userOrdinaryCount)
        assertEquals(2, stats.userFutureCount)
        assertEquals(4, stats.userLetterCount)

        assertEquals(2, stats.savedCount) // seed-1, ord-1
        assertEquals(1, stats.sealedLockedCount) // fut-sealed
        assertEquals(1, stats.dueReadyCount) // fut-due
        assertEquals(2, stats.openedCount) // seed-2, ord-2
        assertEquals(1, stats.exportedCount)
        assertEquals(4, stats.unreadCount)

        // Body/paragraph aggregation is non-zero and counts paragraphs.
        assertEquals(letters.sumOf { it.body.count { c -> !c.isWhitespace() } }, stats.totalBodyChars)
        assertEquals(
            letters.sumOf { io.github.boulea7.lampletters.core.rules.LetterRules.splitParagraphs(it.body).size },
            stats.totalParagraphs,
        )
    }

    @Test
    fun statsShiftWhenFutureLetterCrossesUnlockDay() {
        val future = TestFixtures.letter(
            id = "fut", kind = LetterKind.USER_FUTURE,
            unlockAtEpochMs = TestFixtures.TOMORROW_MIDNIGHT,
        )
        val before = LetterStatisticsCalculator.compute(listOf(future), TestFixtures.NOW)
        assertEquals(1, before.sealedLockedCount)
        assertEquals(0, before.dueReadyCount)

        val after = LetterStatisticsCalculator.compute(listOf(future), TestFixtures.TOMORROW_MIDNIGHT)
        assertEquals(0, after.sealedLockedCount)
        assertEquals(1, after.dueReadyCount)
        assertEquals(0, after.openedCount)
    }

    @Test
    fun emptyCollectionProducesZeroStats() {
        val stats = LetterStatisticsCalculator.compute(emptyList(), TestFixtures.NOW)
        assertEquals(0, stats.totalLetters)
        assertEquals(0, stats.totalBodyChars)
        assertEquals(0, stats.totalParagraphs)
    }
}
