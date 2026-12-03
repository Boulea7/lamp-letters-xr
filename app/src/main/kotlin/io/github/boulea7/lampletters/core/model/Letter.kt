package io.github.boulea7.lampletters.core.model

/**
 * Where a letter came from. Seed classics are bundled read-only assets; user
 * letters are created on the writing desk.
 */
enum class LetterKind {
    SEED_CLASSIC,
    USER_ORDINARY,
    USER_FUTURE,
}

/**
 * Lifecycle status of a letter on the desk.
 *
 * The status is derived from [Letter.openedAtEpochMs] and
 * [Letter.unlockAtEpochMs] via [Letter.statusAt] instead of being persisted, so a
 * future letter that crosses its unlock date while the app is closed can never
 * stay stuck in a stale SEALED state.
 */
enum class LetterStatus {
    /** Ordinary letter (or seed) not opened yet. */
    SAVED,

    /** Future letter whose unlock date is still in the future; body is sealed. */
    SEALED,

    /** Future letter whose unlock instant has arrived; ready to open. */
    DUE_READY,

    /** Letter has been opened at least once. */
    OPENED,
}

/**
 * Public-domain provenance for a bundled classic letter. Every seed letter must
 * carry all fields so the reader and the About panel can show the source and
 * the legal basis (SPEC 7.3 content gate).
 */
data class LetterSource(
    val work: String,
    val author: String,
    val letterDate: String,
    val edition: String,
    val attributionLine: String,
    val pdBasis: String,
    // Optional English / romanized display copy for the EN locale (review F9).
    // Null for user content and for sources without a translation; the UI falls
    // back to the Chinese fields. The long legal basis is translated in full for
    // the bundled public-domain classics.
    val workEn: String? = null,
    val attributionLineEn: String? = null,
    val editionEn: String? = null,
    val pdBasisEn: String? = null,
) {
    fun displayWork(locale: LocaleTag): String =
        if (locale == LocaleTag.EN_US) workEn?.takeIf { it.isNotBlank() } ?: work else work

    fun displayAttributionLine(locale: LocaleTag): String =
        if (locale == LocaleTag.EN_US) attributionLineEn?.takeIf { it.isNotBlank() } ?: attributionLine
        else attributionLine

    fun displayEdition(locale: LocaleTag): String =
        if (locale == LocaleTag.EN_US) editionEn?.takeIf { it.isNotBlank() } ?: edition else edition

    fun displayPdBasis(locale: LocaleTag): String =
        if (locale == LocaleTag.EN_US) pdBasisEn?.takeIf { it.isNotBlank() } ?: pdBasis else pdBasis
}

/**
 * A letter in the lamp-lit desk. [body] is plain text with paragraphs separated
 * by `\n\n`. All timestamps are epoch milliseconds in UTC; date-granularity
 * unlock instants are stored as local-midnight epoch millis (see
 * `LocalDates`).
 */
data class Letter(
    val id: String,
    val kind: LetterKind,
    val title: String,
    val body: String,
    val author: String? = null,
    val recipient: String? = null,
    // Optional English / pinyin display fields for the bundled classics (review
    // F9). User-written letters never carry these and fall back to the original
    // title/author/recipient (the user's own language).
    val titleEn: String? = null,
    val authorEn: String? = null,
    val recipientEn: String? = null,
    val createdAtEpochMs: Long,
    val unlockAtEpochMs: Long? = null,
    val openedAtEpochMs: Long? = null,
    val season: Season? = null,
    val source: LetterSource? = null,
    val exportedAtEpochMs: Long? = null,
) {
    /** Locale-aware card/reader title; English fields only used in EN locale. */
    fun displayTitle(locale: LocaleTag): String =
        if (locale == LocaleTag.EN_US) titleEn?.takeIf { it.isNotBlank() } ?: title else title

    fun displayAuthor(locale: LocaleTag): String? =
        if (locale == LocaleTag.EN_US) authorEn?.takeIf { it.isNotBlank() } ?: author else author

    fun displayRecipient(locale: LocaleTag): String? =
        if (locale == LocaleTag.EN_US) recipientEn?.takeIf { it.isNotBlank() } ?: recipient else recipient

    /**
     * Derives the current lifecycle status at [nowEpochMs].
     *
     * An opened letter stays OPENED even if its unlock time has passed. A future
     * letter without a usable unlock instant is treated as SEALED (fail closed:
     * no path may expose the body).
     */
    fun statusAt(nowEpochMs: Long): LetterStatus = when {
        openedAtEpochMs != null -> LetterStatus.OPENED
        kind == LetterKind.USER_FUTURE &&
            unlockAtEpochMs != null &&
            nowEpochMs >= unlockAtEpochMs -> LetterStatus.DUE_READY
        kind == LetterKind.USER_FUTURE -> LetterStatus.SEALED
        else -> LetterStatus.SAVED
    }

    /** True only while the time lock is active; the body must not be readable. */
    fun isLockedAt(nowEpochMs: Long): Boolean = statusAt(nowEpochMs) == LetterStatus.SEALED
}
