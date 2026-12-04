package io.github.boulea7.lampletters.core.state

import io.github.boulea7.lampletters.core.TestFixtures
import io.github.boulea7.lampletters.core.model.Letter
import io.github.boulea7.lampletters.core.model.LetterKind
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Boundedness regression for [DueNotifier]: the process-local set of
 * already-reported due ids must shrink when letters are deleted or the
 * collection is reconciled/cleared (so a 30-minute soak with many
 * create/delete cycles cannot grow it without bound).
 */
class DueNotifierPruneTest {

    private val now = TestFixtures.NOW

    private fun dueFutureLetter(id: String, unlockAt: Long = now - 60_000L): Letter =
        TestFixtures.letter(
            id = id,
            kind = LetterKind.USER_FUTURE,
            unlockAtEpochMs = unlockAt,
            createdAtEpochMs = unlockAt - 86_400_000L,
        )

    @Test
    fun forgetRemovesDeletedIdAndKeepsSetBoundedByLiveLetters() {
        val notifier = DueNotifier()
        val a = dueFutureLetter("u-due-a")
        val b = dueFutureLetter("u-due-b")

        val first = notifier.check(listOf(a, b), now)
        assertEquals(2, first.newlyDue.size)
        assertEquals(2, notifier.trackedCount)

        // Delete letter a (controller.deleteUserLetter wires this call).
        notifier.forget(a.id)
        assertEquals(1, notifier.trackedCount)

        // Re-checking the surviving letter reports no new cue and does not
        // re-add the forgotten id.
        val second = notifier.check(listOf(b), now + 1_000L)
        assertTrue(second.newlyDue.isEmpty())
        assertEquals(1, notifier.trackedCount)
    }

    @Test
    fun pruneRetainsOnlyActiveIds() {
        val notifier = DueNotifier()
        val letters = (1..5).map { dueFutureLetter("u-due-$it") }
        notifier.check(letters, now)
        assertEquals(5, notifier.trackedCount)

        // Bulk reconciliation after a reload/delete sweep: only ids 2 and 4 live.
        notifier.prune(listOf("u-due-2", "u-due-4"))
        assertEquals(2, notifier.trackedCount)

        // Pruning against an empty collection (clear-all) empties the set.
        notifier.prune(emptyList())
        assertEquals(0, notifier.trackedCount)
    }

    @Test
    fun resetClearsAllReportedIds() {
        val notifier = DueNotifier()
        notifier.check(listOf(dueFutureLetter("u-due-x")), now)
        assertEquals(1, notifier.trackedCount)

        notifier.reset()
        assertEquals(0, notifier.trackedCount)

        // After reset the same due letter is reported as newly due again,
        // matching the cold-start immediate check semantics.
        val again = notifier.check(listOf(dueFutureLetter("u-due-x")), now + 2_000L)
        assertEquals(1, again.newlyDue.size)
    }

    @Test
    fun manyCreateDeleteCyclesNeverGrowSetBeyondCurrentLetters() {
        val notifier = DueNotifier()
        var live: List<Letter> = emptyList()

        // 400 cycles: each cycle adds one due letter, reports it, then deletes it.
        repeat(400) { i ->
            val letter = dueFutureLetter("u-cycle-$i")
            live = live + letter
            notifier.check(live, now + i * 1_000L)
            // The tracked set may hold all reported ids so far; prune to the
            // live collection after deleting the previous cycle's letter.
            if (i > 0) {
                live = live.filterNot { it.id == "u-cycle-${i - 1}" }
                notifier.forget("u-cycle-${i - 1}")
            }
            assertTrue(
                "tracked ${notifier.trackedCount} exceeds live ${live.size} at cycle $i",
                notifier.trackedCount <= live.size,
            )
        }

        // Final sweep removes the last letter.
        live = emptyList()
        notifier.prune(live.map { it.id })
        assertEquals(0, notifier.trackedCount)
    }
}
