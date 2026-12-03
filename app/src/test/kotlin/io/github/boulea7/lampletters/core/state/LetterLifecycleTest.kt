package io.github.boulea7.lampletters.core.state

import io.github.boulea7.lampletters.core.TestFixtures
import io.github.boulea7.lampletters.core.model.LetterKind
import io.github.boulea7.lampletters.core.model.LetterStatus
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

class LetterLifecycleTest {
    private val now = TestFixtures.NOW

    @Test
    fun openOrdinaryLetterStampsOpenedAtAndIsIdempotent() {
        val letter = TestFixtures.letter()
        val opened = LetterLifecycle.open(letter, now)
        assertEquals(now, opened.openedAtEpochMs)
        assertEquals(LetterStatus.OPENED, opened.statusAt(now))

        val reopened = LetterLifecycle.open(opened, now + 10_000)
        assertEquals(now, reopened.openedAtEpochMs) // first opened time is preserved
    }

    @Test
    fun openSealedFutureLetterThrowsAndNeverExposesBody() {
        val sealed = TestFixtures.letter(
            kind = LetterKind.USER_FUTURE,
            unlockAtEpochMs = TestFixtures.TOMORROW_MIDNIGHT,
        )
        val error = assertThrows(LetterLockedException::class.java) {
            LetterLifecycle.open(sealed, now)
        }
        assertEquals(sealed.id, error.letterId)
        assertEquals(TestFixtures.TOMORROW_MIDNIGHT, error.unlockAtEpochMs)
        // The original aggregate is untouched (no openedAt stamp).
        assertEquals(null, sealed.openedAtEpochMs)
    }

    @Test
    fun openDueFutureLetterSucceedsAtUnlockBoundary() {
        val due = TestFixtures.letter(
            kind = LetterKind.USER_FUTURE,
            unlockAtEpochMs = TestFixtures.TOMORROW_MIDNIGHT,
        )
        val opened = LetterLifecycle.open(due, TestFixtures.TOMORROW_MIDNIGHT)
        assertEquals(TestFixtures.TOMORROW_MIDNIGHT, opened.openedAtEpochMs)
    }

    @Test
    fun markExportedRecordsTimestamp() {
        val letter = TestFixtures.letter()
        val exported = LetterLifecycle.markExported(letter, now + 5_000)
        assertEquals(now + 5_000, exported.exportedAtEpochMs)
        assertEquals(null, letter.exportedAtEpochMs)
    }

    @Test
    fun dueNotifierReportsNewlyDueOncePerProcessAndThenNewTransitions() {
        val sealedSoon = TestFixtures.letter(
            id = "future-sealed",
            kind = LetterKind.USER_FUTURE,
            unlockAtEpochMs = TestFixtures.DAY_AFTER_TOMORROW_MIDNIGHT,
        )
        val dueOne = TestFixtures.letter(
            id = "future-due-1",
            kind = LetterKind.USER_FUTURE,
            unlockAtEpochMs = TestFixtures.dayMidnight(2026, 12, 3),
        )
        val dueTwo = TestFixtures.letter(
            id = "future-due-2",
            kind = LetterKind.USER_FUTURE,
            unlockAtEpochMs = TestFixtures.dayMidnight(2026, 12, 2),
        )
        val letters = listOf(sealedSoon, dueOne, dueTwo)
        val notifier = DueNotifier()

        val first = notifier.check(letters, now)
        assertEquals(setOf("future-due-1", "future-due-2"), first.newlyDue.map { it.id }.toSet())
        assertEquals(2, first.due.size)

        // Same tick / repeated 30s tick: no duplicate cue.
        val second = notifier.check(letters, now + 30_000)
        assertTrue(second.newlyDue.isEmpty())

        // Cross-day: the sealed letter matures and is reported once.
        val afterCrossDay = notifier.check(letters, TestFixtures.DAY_AFTER_TOMORROW_MIDNIGHT + 1)
        assertEquals(listOf("future-sealed"), afterCrossDay.newlyDue.map { it.id })
        assertEquals(3, afterCrossDay.due.size)
    }

    @Test
    fun deskCardsProjectLockedDueUnreadAndRead() {
        val locked = DeskCards.present(
            TestFixtures.letter(id = "l", kind = LetterKind.USER_FUTURE, unlockAtEpochMs = TestFixtures.TOMORROW_MIDNIGHT),
            now,
        )
        assertEquals(CardVisual.LOCKED, locked.visual)
        assertFalse(locked.canOpen)
        assertEquals(12L, locked.countdown?.hours)

        val due = DeskCards.present(
            TestFixtures.letter(id = "d", kind = LetterKind.USER_FUTURE, unlockAtEpochMs = TestFixtures.TOMORROW_MIDNIGHT),
            TestFixtures.TOMORROW_MIDNIGHT,
        )
        assertEquals(CardVisual.DUE, due.visual)
        assertTrue(due.canOpen)

        val unread = DeskCards.present(TestFixtures.letter(id = "u"), now)
        assertEquals(CardVisual.UNREAD, unread.visual)
        assertTrue(unread.canOpen)
        assertEquals(null, unread.countdown)

        val read = DeskCards.present(TestFixtures.letter(id = "r", openedAtEpochMs = now), now)
        assertEquals(CardVisual.READ, read.visual)
        assertTrue(read.canOpen)
    }

    @Test
    fun deskOrderingPutsLockedFuturesFirstByUnlockThenNewestOthers() {
        val lockedLater = TestFixtures.letter(
            id = "lock-later", kind = LetterKind.USER_FUTURE,
            unlockAtEpochMs = TestFixtures.dayMidnight(2026, 12, 10), createdAtEpochMs = now,
        )
        val lockedSoon = TestFixtures.letter(
            id = "lock-soon", kind = LetterKind.USER_FUTURE,
            unlockAtEpochMs = TestFixtures.TOMORROW_MIDNIGHT, createdAtEpochMs = now,
        )
        val due = TestFixtures.letter(
            id = "due-1", kind = LetterKind.USER_FUTURE,
            unlockAtEpochMs = TestFixtures.dayMidnight(2026, 12, 3), createdAtEpochMs = now,
        )
        val ordinaryNew = TestFixtures.letter(id = "ord-new", createdAtEpochMs = TestFixtures.at(2026, 12, 3, 9, 0))
        val ordinaryOldRead = TestFixtures.letter(
            id = "ord-read", createdAtEpochMs = TestFixtures.at(2026, 12, 1, 9, 0), openedAtEpochMs = now,
        )
        val seedRead = TestFixtures.compliantSeedLetter(id = "seed-read").copy(openedAtEpochMs = now)

        val ordered = DeskOrdering.order(
            listOf(seedRead, ordinaryOldRead, ordinaryNew, due, lockedLater, lockedSoon),
            now,
        ).map { it.id }

        assertEquals(
            listOf("lock-soon", "lock-later", "due-1", "ord-new", "ord-read", "seed-read"),
            ordered,
        )
    }
}
