package io.github.boulea7.lampletters.core.model

import io.github.boulea7.lampletters.core.TestFixtures
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class LetterStatusTest {
    private val now = TestFixtures.NOW

    @Test
    fun ordinaryLetterIsSavedUntilOpened() {
        val letter = TestFixtures.letter(kind = LetterKind.USER_ORDINARY)
        assertEquals(LetterStatus.SAVED, letter.statusAt(now))
        assertFalse(letter.isLockedAt(now))
    }

    @Test
    fun seedLetterIsSavedUntilRead() {
        val seed = TestFixtures.compliantSeedLetter()
        assertEquals(LetterStatus.SAVED, seed.statusAt(now))
        val read = seed.copy(openedAtEpochMs = now)
        assertEquals(LetterStatus.OPENED, read.statusAt(now + 1_000))
    }

    @Test
    fun futureLetterBeforeUnlockIsSealed() {
        val future = TestFixtures.letter(
            kind = LetterKind.USER_FUTURE,
            unlockAtEpochMs = TestFixtures.TOMORROW_MIDNIGHT,
        )
        assertEquals(LetterStatus.SEALED, future.statusAt(now))
        assertTrue(future.isLockedAt(now))
    }

    @Test
    fun futureLetterAtAndAfterUnlockIsDueReady() {
        val future = TestFixtures.letter(
            kind = LetterKind.USER_FUTURE,
            unlockAtEpochMs = TestFixtures.TOMORROW_MIDNIGHT,
        )
        // Exactly at local midnight the lock releases (>= comparison).
        assertEquals(LetterStatus.DUE_READY, future.statusAt(TestFixtures.TOMORROW_MIDNIGHT))
        assertEquals(LetterStatus.DUE_READY, future.statusAt(TestFixtures.TOMORROW_MIDNIGHT + 60_000))
        assertFalse(future.isLockedAt(TestFixtures.TOMORROW_MIDNIGHT))
    }

    @Test
    fun openedFutureLetterStaysOpenedEvenBeforeUnlock() {
        // Reading can only be stamped after unlock in production, but the derived
        // rule must treat an existing openedAt as authoritative.
        val opened = TestFixtures.letter(
            kind = LetterKind.USER_FUTURE,
            unlockAtEpochMs = TestFixtures.DAY_AFTER_TOMORROW_MIDNIGHT,
            openedAtEpochMs = now,
        )
        assertEquals(LetterStatus.OPENED, opened.statusAt(now))
    }

    @Test
    fun futureLetterWithoutUnlockInstantFailsClosed() {
        val broken = TestFixtures.letter(kind = LetterKind.USER_FUTURE, unlockAtEpochMs = null)
        assertEquals(LetterStatus.SEALED, broken.statusAt(now))
        assertTrue(broken.isLockedAt(now))
    }
}
