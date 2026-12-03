package io.github.boulea7.lampletters.core.model

/** Which segment of the writing desk the draft belongs to. */
enum class DraftSegment {
    /** Ordinary letter stored directly in the letter box. */
    ORDINARY,

    /** Future-to-self letter with a sealed unlock date. */
    FUTURE,
}

/**
 * In-progress writing-desk content, debounce-persisted to `draft.json` so a
 * process kill or window close restores the text. [unlockAtEpochMs] is the
 * selected date's local midnight for [DraftSegment.FUTURE], null otherwise.
 */
data class Draft(
    val segment: DraftSegment = DraftSegment.ORDINARY,
    val title: String = "",
    val recipient: String = "",
    val body: String = "",
    val unlockAtEpochMs: Long? = null,
    val updatedAtEpochMs: Long = 0L,
) {
    /** A draft with no content and no chosen unlock date is treated as absent. */
    fun isBlank(): Boolean =
        title.isBlank() && recipient.isBlank() && body.isBlank() && unlockAtEpochMs == null
}

/**
 * Per-letter reading memory persisted in `reading_state.json` keyed by letter
 * id. [scrollY] is the remembered scroll offset in pixels (Compose scroll
 * state is restored by the UI layer).
 */
data class ReadingState(
    val openedAtEpochMs: Long? = null,
    val scrollY: Int = 0,
)
