package io.github.boulea7.lampletters.core.state

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class DwellTrackerTest {
    private val tracker = DwellTracker()

    @Test
    fun completesAfterOneSecondOfActiveDwell() {
        tracker.hoverEnter(0L)
        assertEquals(DwellPhase.ACTIVE, tracker.phase)

        assertFalse(tracker.tick(500L))
        assertEquals(0.5f, tracker.progress, 0.001f)

        assertFalse(tracker.tick(999L))
        assertEquals(0.999f, tracker.progress, 0.001f)

        assertTrue(tracker.tick(1_000L))
        assertEquals(DwellPhase.COMPLETED, tracker.phase)
        assertEquals(1f, tracker.progress, 0.0001f)
    }

    @Test
    fun gazeExitStartsTwoHundredMsDecayToIdle() {
        tracker.hoverEnter(0L)
        tracker.tick(600L)
        assertEquals(0.6f, tracker.progress, 0.001f)

        tracker.hoverExit(600L)
        assertEquals(DwellPhase.DECAYING, tracker.phase)

        tracker.tick(700L) // 100ms into the 200ms decay
        assertEquals(0.3f, tracker.progress, 0.001f)

        tracker.tick(799L)
        assertTrue(tracker.phase == DwellPhase.DECAYING)

        tracker.tick(800L) // decay window elapsed
        assertEquals(DwellPhase.IDLE, tracker.phase)
        assertEquals(0f, tracker.progress, 0f)
        assertEquals(0L, tracker.accumulatedMs)
    }

    @Test
    fun reEnterDuringDecayResumesAccumulatedDwellPauseResume() {
        tracker.hoverEnter(0L)
        tracker.tick(600L) // 600ms accumulated
        tracker.hoverExit(600L)
        tracker.tick(650L) // decay partially rewinds visual progress
        assertEquals(0.45f, tracker.progress, 0.001f)

        // Gaze returns: the 600ms already dwelled is kept (pause/resume).
        tracker.hoverEnter(650L)
        assertEquals(DwellPhase.ACTIVE, tracker.phase)
        assertEquals(600L, tracker.accumulatedMs)

        assertFalse(tracker.tick(1_049L)) // +399ms -> 999ms
        assertEquals(0.999f, tracker.progress, 0.001f)
        assertTrue(tracker.tick(1_050L)) // +400ms -> 1000ms
        assertEquals(DwellPhase.COMPLETED, tracker.phase)
    }

    @Test
    fun pinchCompletesImmediatelyAndIsIdempotent() {
        tracker.hoverEnter(0L)
        tracker.tick(120L)
        assertEquals(0.12f, tracker.progress, 0.001f)

        assertTrue(tracker.completeImmediately())
        assertEquals(DwellPhase.COMPLETED, tracker.phase)
        assertEquals(1f, tracker.progress, 0f)
        assertFalse(tracker.completeImmediately())
    }

    @Test
    fun immediateOpenWorksWithoutPriorHover() {
        assertTrue(tracker.completeImmediately())
        assertEquals(DwellPhase.COMPLETED, tracker.phase)
    }

    @Test
    fun exitAtZeroDwellDecaysFromZeroAndResets() {
        tracker.hoverEnter(10L)
        tracker.hoverExit(10L)
        assertEquals(DwellPhase.DECAYING, tracker.phase)
        tracker.tick(210L)
        assertEquals(DwellPhase.IDLE, tracker.phase)
    }

    @Test
    fun resetReturnsToIdleAndAllowsNewGesture() {
        tracker.hoverEnter(0L)
        tracker.tick(900L)
        tracker.completeImmediately()
        tracker.reset()
        assertEquals(DwellPhase.IDLE, tracker.phase)
        assertEquals(0f, tracker.progress, 0f)
        assertEquals(0L, tracker.accumulatedMs)

        tracker.hoverEnter(1_000L)
        assertTrue(tracker.tick(2_000L))
        assertEquals(DwellPhase.COMPLETED, tracker.phase)
    }

    @Test
    fun tickInIdleIsNoOp() {
        assertFalse(tracker.tick(5_000L))
        assertEquals(DwellPhase.IDLE, tracker.phase)
        assertEquals(0f, tracker.progress, 0f)
    }

    @Test
    fun longFrameGapIsClampedToCompletion() {
        // A stalled frame must not produce progress > 1 or overflow accumulation.
        tracker.hoverEnter(0L)
        assertTrue(tracker.tick(60_000L))
        assertEquals(1f, tracker.progress, 0f)
        assertEquals(DwellPhase.COMPLETED, tracker.phase)
    }
}
