package io.github.boulea7.lampletters.core.state

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class OpenCoalescerTest {

    @Test
    fun firstFireAtZeroIsAccepted() {
        assertTrue(OpenCoalescer().tryFire(0L))
    }

    @Test
    fun burstWithinWindowIsCoalescedAndBoundaryOpens() {
        val coalescer = OpenCoalescer()
        assertTrue(coalescer.tryFire(1_000L))
        assertFalse(coalescer.tryFire(1_100L)) // 100ms later: same burst
        assertFalse(coalescer.tryFire(1_599L)) // 599ms later: still inside 600ms
        assertTrue(coalescer.tryFire(1_600L)) // exactly 600ms: window boundary opens
    }

    @Test
    fun deliberateReopenMinutesLaterIsAccepted() {
        // Regression for the EnvelopeCard one-shot openFired latch: a READ card
        // tapped again after the reader window closes must dispatch again.
        val coalescer = OpenCoalescer()
        assertTrue(coalescer.tryFire(0L))
        assertTrue(coalescer.tryFire(120_000L)) // two minutes later
        assertFalse(coalescer.tryFire(120_100L)) // burst duplicate of the reopen
        assertTrue(coalescer.tryFire(120_700L)) // 600ms after the reopen
    }

    @Test
    fun resetAllowsImmediateFire() {
        val coalescer = OpenCoalescer()
        assertTrue(coalescer.tryFire(0L))
        coalescer.reset()
        assertTrue(coalescer.tryFire(10L))
    }

    @Test
    fun defaultWindowIs600Ms() {
        assertEquals(600L, OpenCoalescer.DEFAULT_WINDOW_MS)
    }
}
