package io.github.boulea7.lampletters.core.time

/**
 * Structured remaining time for a future-letter countdown. Negative deltas are
 * clamped to zero via [isDue]; the raw delta is kept for callers that want to
 * distinguish "just crossed" from long-expired.
 */
data class RemainingTime(val deltaMillis: Long) {
    val isDue: Boolean get() = deltaMillis <= 0L

    val safeMillis: Long get() = deltaMillis.coerceAtLeast(0L)

    val days: Long get() = safeMillis / DAY_MILLIS

    val hours: Long get() = (safeMillis % DAY_MILLIS) / HOUR_MILLIS

    val minutes: Long get() = (safeMillis % HOUR_MILLIS) / MINUTE_MILLIS

    val seconds: Long get() = (safeMillis % MINUTE_MILLIS) / SECOND_MILLIS

    companion object {
        const val SECOND_MILLIS = 1_000L
        const val MINUTE_MILLIS = 60L * SECOND_MILLIS
        const val HOUR_MILLIS = 60L * MINUTE_MILLIS
        const val DAY_MILLIS = 24L * HOUR_MILLIS
    }
}

/** Countdown rules and the default Chinese card copy (SPEC 6.6). The i18n layer
 *  will reuse the structured fields for English copy. */
object Countdowns {
    fun remaining(unlockAtEpochMs: Long, nowMs: Long): RemainingTime =
        RemainingTime(unlockAtEpochMs - nowMs)

    /**
     * Card text for a sealed future letter:
     * - at/after the unlock instant: "已到启封日"
     * - at least one day left: "还有 X 天 Y 小时" (the SPEC card format)
     * - under a day: hour/minute granularity so the countdown never shows 0 days 0 hours
     */
    fun formatZh(remaining: RemainingTime): String = when {
        remaining.isDue -> "已到启封日"
        remaining.days >= 1L -> "还有 ${remaining.days} 天 ${remaining.hours} 小时"
        remaining.hours >= 1L -> "还有 ${remaining.hours} 小时 ${remaining.minutes} 分"
        else -> "还有 ${remaining.minutes} 分钟"
    }

    fun formatEn(remaining: RemainingTime): String = when {
        remaining.isDue -> "Unlock day has arrived"
        remaining.days >= 1L -> "${remaining.days}d ${remaining.hours}h left"
        remaining.hours >= 1L -> "${remaining.hours}h ${remaining.minutes}m left"
        else -> "${remaining.minutes}m left"
    }
}
