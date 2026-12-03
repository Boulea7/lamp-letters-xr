package io.github.boulea7.lampletters.state

/**
 * Process-local, time-windowed commit deduper for the two writing submissions
 * (ordinary save / future-letter seal).
 *
 * Compose can dispatch two activations of the same confirm control within one
 * frame window (rapid pinch/trigger events, key repeat, dwell + pinch landing
 * together). The UI also guards with a `submitting` flag; this guard is the
 * backstop so **any** input path can never append two identical letters.
 *
 * A key is accepted only once per [windowMs]; the same key after the window
 * is treated as a new legitimate submission (e.g. two identical letters
 * written minutes apart). All calls happen on the main thread, so no locking
 * is needed inside the guard.
 */
class SubmissionGuard(private val windowMs: Long = DEFAULT_WINDOW_MS) {
    private var lastKey: String? = null
    private var lastAcceptedAt: Long = 0L

    /** Returns true when this submission should proceed; false for a duplicate burst. */
    fun tryAcquire(key: String, nowEpochMs: Long): Boolean {
        if (key == lastKey && nowEpochMs - lastAcceptedAt < windowMs) {
            return false
        }
        lastKey = key
        lastAcceptedAt = nowEpochMs
        return true
    }

    companion object {
        /** 2 seconds covers same-frame / key-repeat / near-simultaneous input bursts. */
        const val DEFAULT_WINDOW_MS = 2_000L
    }
}
