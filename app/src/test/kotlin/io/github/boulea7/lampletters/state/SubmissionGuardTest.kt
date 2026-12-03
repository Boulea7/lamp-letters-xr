package io.github.boulea7.lampletters.state

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SubmissionGuardTest {

    @Test
    fun identicalBurstWithinWindowIsRejectedOnce() {
        val guard = SubmissionGuard(windowMs = 2_000L)
        val key = "future|title|recipient|body|2026-12-10"

        assertTrue(guard.tryAcquire(key, nowEpochMs = 1_000L))
        // Same-frame / key-repeat / dwell+pinch duplicate.
        assertFalse(guard.tryAcquire(key, nowEpochMs = 1_050L))
        assertFalse(guard.tryAcquire(key, nowEpochMs = 1_999L))
    }

    @Test
    fun sameKeyAfterWindowIsAcceptedAsNewSubmission() {
        val guard = SubmissionGuard(windowMs = 2_000L)
        val key = "ordinary|a|b|c"

        assertTrue(guard.tryAcquire(key, nowEpochMs = 0L))
        assertFalse(guard.tryAcquire(key, nowEpochMs = 1_999L))
        assertTrue(guard.tryAcquire(key, nowEpochMs = 2_000L))
    }

    @Test
    fun differentContentKeysAreIndependent() {
        val guard = SubmissionGuard()
        assertTrue(guard.tryAcquire("ordinary|one", nowEpochMs = 0L))
        assertTrue(guard.tryAcquire("ordinary|two", nowEpochMs = 1L))
        // A different key is a different submission even if it matches an
        // earlier key; only an immediate repeat of the last key is a burst.
        assertTrue(guard.tryAcquire("ordinary|one", nowEpochMs = 2L))
        assertFalse(guard.tryAcquire("ordinary|one", nowEpochMs = 3L))
    }
}
