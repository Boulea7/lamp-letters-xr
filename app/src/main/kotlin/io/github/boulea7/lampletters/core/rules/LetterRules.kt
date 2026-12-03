package io.github.boulea7.lampletters.core.rules

import io.github.boulea7.lampletters.core.model.DraftSegment
import io.github.boulea7.lampletters.core.model.Letter
import io.github.boulea7.lampletters.core.model.LetterKind
import io.github.boulea7.lampletters.core.time.Clock
import io.github.boulea7.lampletters.core.time.SystemClock
import java.time.LocalDate
import java.time.ZoneId
import kotlin.random.Random

/** Timing constants shared by the UI controllers and the pure dwell state machine. */
object RhythmConstants {
    /** Gaze dwell required to open an envelope (SPEC 6.2). */
    const val DWELL_DURATION_MS = 1_000L

    /** Progress decays back to zero within this window after gaze leaves. */
    const val DWELL_CANCEL_DECAY_MS = 200L

    /** Main-window countdown tick while the desk is visible (SPEC 6.6). */
    const val DESK_TICK_INTERVAL_MS = 30_000L

    /** Default horizon for a future-to-self letter. */
    const val DEFAULT_FUTURE_DAYS = 365L
}

/** Reasons a writing-desk submission cannot be saved/sealed. */
sealed interface LetterIssue {
    /** Body is empty after trimming / newline normalization. */
    data object BlankBody : LetterIssue

    /** Future segment without a chosen unlock date. */
    data object UnlockDateRequired : LetterIssue

    /** Chosen date is today or earlier; the minimum selectable day is tomorrow. */
    data object UnlockDateNotFuture : LetterIssue
}

data class LetterValidationResult(
    val issues: List<LetterIssue>,
) {
    val isValid: Boolean get() = issues.isEmpty()

    val canSave: Boolean get() = isValid
}

/**
 * Pure rules for creating and validating letters: text normalization, default
 * title, future-date gating and user-letter id generation.
 */
object LetterRules {
    const val DEFAULT_TITLE = "无题"

    /**
     * Normalizes plain-text body: unifies CRLF/CR to LF, trims outer whitespace
     * and collapses runs of three or more newlines to a single paragraph break
     * (`\n\n`). Single blank-line separation is preserved.
     */
    fun normalizeBody(raw: String): String {
        val unified = raw.replace("\r\n", "\n").replace("\r", "\n")
        return unified.trim().replace(Regex("\n{3,}"), "\n\n")
    }

    /** Paragraphs are the non-blank blocks separated by `\n\n`. */
    fun splitParagraphs(body: String): List<String> =
        normalizeBody(body).split("\n\n").map { it.trim() }.filter { it.isNotEmpty() }

    /** Empty/blank titles fall back to the quiet default "无题" (SPEC 6.5). */
    fun displayTitle(rawTitle: String?): String {
        val trimmed = rawTitle?.trim().orEmpty()
        return if (trimmed.isEmpty()) DEFAULT_TITLE else trimmed
    }

    fun normalizeRecipient(raw: String?): String? =
        raw?.trim()?.takeIf { it.isNotEmpty() }

    fun hasUsableBody(rawBody: String): Boolean = normalizeBody(rawBody).isNotEmpty()

    /**
     * Validates a writing-desk submission. [today] is the calendar day in the
     * user's zone so "minimum tomorrow" is a date rule, not an instant rule.
     */
    fun validateDraft(
        segment: DraftSegment,
        rawBody: String,
        unlockDate: LocalDate?,
        today: LocalDate,
    ): LetterValidationResult {
        val issues = mutableListOf<LetterIssue>()
        if (!hasUsableBody(rawBody)) issues += LetterIssue.BlankBody
        if (segment == DraftSegment.FUTURE) {
            when {
                unlockDate == null -> issues += LetterIssue.UnlockDateRequired
                !unlockDate.isAfter(today) -> issues += LetterIssue.UnlockDateNotFuture
            }
        }
        return LetterValidationResult(issues)
    }

    /**
     * Builds a saved ordinary user letter. Throws [IllegalArgumentException] when
     * the body has no content; callers validate via [validateDraft] first.
     */
    fun createOrdinaryLetter(
        id: String,
        rawTitle: String,
        rawRecipient: String?,
        rawBody: String,
        nowEpochMs: Long,
        season: io.github.boulea7.lampletters.core.model.Season? = null,
    ): Letter {
        val body = normalizeBody(rawBody)
        require(body.isNotEmpty()) { "ordinary letter body must not be blank" }
        return Letter(
            id = id,
            kind = LetterKind.USER_ORDINARY,
            title = displayTitle(rawTitle),
            body = body,
            recipient = normalizeRecipient(rawRecipient),
            createdAtEpochMs = nowEpochMs,
            season = season,
        )
    }

    /**
     * Builds a sealed future letter with the unlock instant at the chosen local
     * midnight. The backstop `unlockAtEpochMs > nowEpochMs` guards against
     * callers bypassing the date validation.
     */
    fun createFutureLetter(
        id: String,
        rawTitle: String,
        rawRecipient: String?,
        rawBody: String,
        unlockAtEpochMs: Long,
        nowEpochMs: Long,
        season: io.github.boulea7.lampletters.core.model.Season? = null,
    ): Letter {
        val body = normalizeBody(rawBody)
        require(body.isNotEmpty()) { "future letter body must not be blank" }
        require(unlockAtEpochMs > nowEpochMs) {
            "future letter unlock instant must be after creation: unlock=$unlockAtEpochMs now=$nowEpochMs"
        }
        return Letter(
            id = id,
            kind = LetterKind.USER_FUTURE,
            title = displayTitle(rawTitle),
            body = body,
            recipient = normalizeRecipient(rawRecipient),
            createdAtEpochMs = nowEpochMs,
            unlockAtEpochMs = unlockAtEpochMs,
            season = season,
        )
    }
}

/**
 * Generates user-letter ids of the form `u-<epochMs>-<rand4>` (SPEC 7.1).
 * The random suffix is injectable for deterministic tests.
 */
class LetterIdFactory(
    private val clock: Clock = SystemClock,
    private val randomSuffix: () -> String = { generateRandomSuffix() },
) {
    fun nextId(): String = "u-${clock.nowMillis()}-${randomSuffix()}"

    companion object {
        private const val SUFFIX_CHARS = "abcdefghijklmnopqrstuvwxyz0123456789"

        fun generateRandomSuffix(random: Random = Random.Default): String =
            buildString(4) { repeat(4) { append(SUFFIX_CHARS[random.nextInt(SUFFIX_CHARS.length)]) } }
    }
}

/** Zone convenience for callers that do not carry a zone yet. */
fun systemZone(): ZoneId = ZoneId.systemDefault()
