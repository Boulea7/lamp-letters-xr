package io.github.boulea7.lampletters.core.state

import io.github.boulea7.lampletters.core.model.Letter
import io.github.boulea7.lampletters.core.model.LetterStatus
import io.github.boulea7.lampletters.core.time.Countdowns
import io.github.boulea7.lampletters.core.time.RemainingTime

/**
 * Thrown when an open is attempted on a future letter whose time lock is still
 * active. The UI must never catch this and show body content; the rule exists so
 * every open path (dwell, pinch, button, keyboard) goes through one gate.
 */
class LetterLockedException(
    val letterId: String,
    val unlockAtEpochMs: Long?,
) : IllegalStateException("Letter $letterId is sealed until $unlockAtEpochMs")

/**
 * Pure transitions for the letter aggregate lifecycle:
 * SAVED/SEALED -> DUE_READY (derived by time) -> OPENED, plus export marking.
 */
object LetterLifecycle {
    /**
     * Opens a letter for reading and stamps [Letter.openedAtEpochMs].
     *
     * Sealed future letters are rejected with [LetterLockedException]. Opening
     * an already-opened letter is idempotent and keeps the first opened time
     * (scroll/reading memory is keyed by letter id separately).
     */
    fun open(letter: Letter, nowEpochMs: Long): Letter {
        if (letter.statusAt(nowEpochMs) == LetterStatus.SEALED) {
            throw LetterLockedException(letter.id, letter.unlockAtEpochMs)
        }
        if (letter.openedAtEpochMs != null) return letter
        return letter.copy(openedAtEpochMs = nowEpochMs)
    }

    /** Records a successful TXT/PNG export (SPEC 6.7). */
    fun markExported(letter: Letter, nowEpochMs: Long): Letter =
        letter.copy(exportedAtEpochMs = nowEpochMs)

    fun dueLetters(letters: List<Letter>, nowEpochMs: Long): List<Letter> =
        letters.filter { it.statusAt(nowEpochMs) == LetterStatus.DUE_READY }

    fun sealedLetters(letters: List<Letter>, nowEpochMs: Long): List<Letter> =
        letters.filter { it.statusAt(nowEpochMs) == LetterStatus.SEALED }

    fun openedLetters(letters: List<Letter>): List<Letter> =
        letters.filter { it.openedAtEpochMs != null }
}

/**
 * Process-local watcher for the "a future letter is due" soft cue (SPEC 6.6).
 * The desk ticks every 30s while visible and checks immediately on cold start;
 * [check] reports letters that are due but have not been reported in this
 * process. On the first check all currently-due letters count as newly due, so
 * a letter that matured while the app was closed still gets the one soft
 * prompt on launch. No persistence and no background notification.
 */
class DueNotifier {
    private val notifiedDueIds = mutableSetOf<String>()

    /** Number of letter ids currently remembered as reported-due. The set is
     *  bounded by the live letter collection once [forget]/[prune] are wired
     *  to deletion/clear-all; exposed so soak tests can assert the cap. */
    val trackedCount: Int get() = notifiedDueIds.size

    fun check(letters: List<Letter>, nowEpochMs: Long): DueCheck {
        val due = LetterLifecycle.dueLetters(letters, nowEpochMs)
        val newlyDue = due.filter { it.id !in notifiedDueIds }
        notifiedDueIds.addAll(due.map { it.id })
        return DueCheck(due = due, newlyDue = newlyDue)
    }

    /**
     * Drops the report memory for one letter that was deleted. Letter ids are
     * unique (`u-<epochMs>-<rand4>` / stable seed ids), so a forgotten id can
     * never become due again; without this the process-local set would retain
     * stale ids for the whole process lifetime.
     */
    fun forget(letterId: String) {
        notifiedDueIds.remove(letterId)
    }

    /**
     * Reconciles the remembered ids against the live collection (e.g. after a
     * bulk reload). Any id no longer present is pruned, keeping the set bounded
     * by the current number of letters.
     */
    fun prune(activeIds: Collection<String>) {
        notifiedDueIds.retainAll(activeIds.toHashSet())
    }

    fun reset() {
        notifiedDueIds.clear()
    }
}

data class DueCheck(
    val due: List<Letter>,
    val newlyDue: List<Letter>,
)

/** Visual card category projected from the domain status. */
enum class CardVisual {
    /** Sealed future letter: lock icon + countdown, open disabled. */
    LOCKED,

    /** Future letter reached its unlock date: openable with a due cue. */
    DUE,

    /** Ordinary/seed letter not yet read. */
    UNREAD,

    /** Already opened: opened-envelope style with a read check. */
    READ,
}

/**
 * Everything the desk card needs to render and gate interaction for one letter,
 * computed from the letter plus the current time.
 */
data class CardPresentation(
    val letter: Letter,
    val status: LetterStatus,
    val visual: CardVisual,
    val canOpen: Boolean,
    val countdown: RemainingTime?,
)

object DeskCards {
    fun present(letter: Letter, nowEpochMs: Long): CardPresentation {
        val status = letter.statusAt(nowEpochMs)
        return when (status) {
            LetterStatus.SEALED -> CardPresentation(
                letter = letter,
                status = status,
                visual = CardVisual.LOCKED,
                canOpen = false,
                countdown = letter.unlockAtEpochMs?.let { Countdowns.remaining(it, nowEpochMs) },
            )

            LetterStatus.DUE_READY -> CardPresentation(
                letter = letter,
                status = status,
                visual = CardVisual.DUE,
                canOpen = true,
                countdown = RemainingTime(0L),
            )

            LetterStatus.SAVED -> CardPresentation(
                letter = letter,
                status = status,
                visual = CardVisual.UNREAD,
                canOpen = true,
                countdown = null,
            )

            LetterStatus.OPENED -> CardPresentation(
                letter = letter,
                status = status,
                visual = CardVisual.READ,
                canOpen = true,
                countdown = null,
            )
        }
    }
}

/**
 * Desk card ordering (SPEC 6.1): sealed future letters with lock and countdown
 * come first (soonest unlock first), then due-ready letters, then unread
 * ordinary/seed letters and finally read letters; within the last two groups
 * newest creation first.
 */
object DeskOrdering {
    fun order(letters: List<Letter>, nowEpochMs: Long): List<Letter> =
        letters.sortedWith(
            compareBy<Letter> { rank(it.statusAt(nowEpochMs)) }
                .thenBy { unlockSortKey(it) }
                .thenByDescending { it.createdAtEpochMs },
        )

    private fun rank(status: LetterStatus): Int = when (status) {
        LetterStatus.SEALED -> 0
        LetterStatus.DUE_READY -> 1
        LetterStatus.SAVED -> 2
        LetterStatus.OPENED -> 3
    }

    /** Ascending unlock instant for locked/due groups; irrelevant for others. */
    private fun unlockSortKey(letter: Letter): Long = letter.unlockAtEpochMs ?: Long.MAX_VALUE
}
