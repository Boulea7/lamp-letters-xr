package io.github.boulea7.lampletters.core.state

import io.github.boulea7.lampletters.core.rules.RhythmConstants

/**
 * Interaction phase of the gaze-dwell envelope gesture (SPEC 6.2).
 *
 * - [IDLE]: card shows no dwell progress.
 * - [ACTIVE]: gaze is on the card; accumulated dwell time grows toward 1000ms.
 * - [DECAYING]: gaze left before completion; progress animates back to zero
 *   within [DwellTracker.cancelDecayMs] (200ms). Re-entering during decay
 *   resumes the accumulated dwell (pause/resume).
 * - [COMPLETED]: dwell reached full progress or pinch/button triggered the
 *   immediate open; the controller opens the reader and resets the tracker
 *   when the card returns to rest.
 */
enum class DwellPhase { IDLE, ACTIVE, DECAYING, COMPLETED }

/**
 * Pure timing state machine for the ~1 second gaze-open gesture. All time is
 * supplied as epoch-millis arguments so the behavior is fully testable; the
 * Compose layer drives [tick] from a frame/LaunchedEffect loop and calls
 * [hoverEnter]/[hoverExit] from hover events.
 */
class DwellTracker(
    val dwellDurationMs: Long = RhythmConstants.DWELL_DURATION_MS,
    val cancelDecayMs: Long = RhythmConstants.DWELL_CANCEL_DECAY_MS,
) {
    var phase: DwellPhase = DwellPhase.IDLE
        private set

    /** Progress in 0..1 for the progress ring/bar. */
    var progress: Float = 0f
        private set

    /** Accumulated active dwell milliseconds (pauses excluded). */
    var accumulatedMs: Long = 0L
        private set

    private var lastActiveAt: Long? = null
    private var decayStartAt: Long? = null
    private var decayStartProgress: Float = 0f

    /** Gaze ray hit the card (or hover became active). */
    fun hoverEnter(nowMs: Long) {
        when (phase) {
            DwellPhase.IDLE -> {
                phase = DwellPhase.ACTIVE
                accumulatedMs = 0L
                progress = 0f
                lastActiveAt = nowMs
            }

            DwellPhase.ACTIVE -> lastActiveAt = nowMs

            DwellPhase.DECAYING -> {
                // Pause/resume: keep the dwell accumulated before the exit and
                // cancel the decay animation instead of restarting from zero.
                phase = DwellPhase.ACTIVE
                decayStartAt = null
                decayStartProgress = 0f
                lastActiveAt = nowMs
                progress = (accumulatedMs.toFloat() / dwellDurationMs).coerceIn(0f, 1f)
            }

            DwellPhase.COMPLETED -> Unit // terminal until reset()
        }
    }

    /** Gaze ray left the card. Incomplete dwell starts the 200ms decay. */
    fun hoverExit(nowMs: Long) {
        if (phase != DwellPhase.ACTIVE) return
        flushActive(nowMs)
        if (accumulatedMs >= dwellDurationMs) {
            complete()
            return
        }
        phase = DwellPhase.DECAYING
        decayStartAt = nowMs
        decayStartProgress = progress
        lastActiveAt = null
    }

    /**
     * Advances the gesture clock. Returns true on the tick where dwell first
     * reaches completion (the controller uses this to fire open + haptic).
     */
    fun tick(nowMs: Long): Boolean {
        when (phase) {
            DwellPhase.ACTIVE -> {
                flushActive(nowMs)
                progress = (accumulatedMs.toFloat() / dwellDurationMs).coerceIn(0f, 1f)
                if (accumulatedMs >= dwellDurationMs) {
                    complete()
                    return true
                }
            }

            DwellPhase.DECAYING -> {
                val start = decayStartAt ?: return false
                val elapsed = (nowMs - start).coerceAtLeast(0L)
                val decayFactor = 1f - elapsed.toFloat() / cancelDecayMs
                progress = (decayStartProgress * decayFactor).coerceIn(0f, 1f)
                if (elapsed >= cancelDecayMs) {
                    phase = DwellPhase.IDLE
                    progress = 0f
                    accumulatedMs = 0L
                    decayStartAt = null
                    decayStartProgress = 0f
                }
            }

            DwellPhase.IDLE, DwellPhase.COMPLETED -> Unit
        }
        return false
    }

    /**
     * Pinch / controller trigger / explicit "启封" button path: immediate open
     * without waiting the full dwell (SPEC 6.2.4, 6.3). Returns true if this
     * call transitioned a non-completed gesture to completion.
     */
    fun completeImmediately(): Boolean {
        if (phase == DwellPhase.COMPLETED) return false
        complete()
        return true
    }

    /** Returns the tracker to its initial rest state after the reader opens. */
    fun reset() {
        phase = DwellPhase.IDLE
        progress = 0f
        accumulatedMs = 0L
        lastActiveAt = null
        decayStartAt = null
        decayStartProgress = 0f
    }

    private fun flushActive(nowMs: Long) {
        val last = lastActiveAt ?: return
        if (nowMs > last) {
            accumulatedMs = (accumulatedMs + (nowMs - last)).coerceAtMost(dwellDurationMs)
        }
        lastActiveAt = nowMs
    }

    private fun complete() {
        phase = DwellPhase.COMPLETED
        progress = 1f
        accumulatedMs = dwellDurationMs
        lastActiveAt = null
        decayStartAt = null
        decayStartProgress = 0f
    }
}
