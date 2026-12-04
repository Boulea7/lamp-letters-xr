package io.github.boulea7.lampletters.core.state

/**
 * Time-windowed coalescer for envelope open activations.
 *
 * Merges same-burst duplicates (dwell completion and a near-simultaneous
 * pinch / Open-button activation can reach the card before recomposition)
 * while allowing a deliberate re-open after [windowMs] — e.g. tapping a READ
 * card again after the reader window closes. Unlike a one-shot boolean it can
 * never latch for the card's whole composition lifetime (the keyed LazyRow
 * keeps the composition across desk reordering). All calls happen on the main
 * thread; [nowEpochMs] is injected for deterministic tests.
 */
class OpenCoalescer(private val windowMs: Long = DEFAULT_WINDOW_MS) {
    private var lastFireAt: Long = 0L

    /** Returns true when this activation should be dispatched; false for a burst duplicate. */
    fun tryFire(nowEpochMs: Long): Boolean {
        if (lastFireAt != 0L && nowEpochMs - lastFireAt < windowMs) return false
        lastFireAt = nowEpochMs
        return true
    }

    fun reset() {
        lastFireAt = 0L
    }

    companion object {
        /** 600ms covers same-frame / key-repeat / dwell+pinch bursts; far shorter than a human close-and-reclick cycle. */
        const val DEFAULT_WINDOW_MS = 600L
    }
}
