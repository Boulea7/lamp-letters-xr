package io.github.boulea7.lampletters.core.time

import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import java.util.Locale

/**
 * Local-date helpers for day-granularity future letters. The unlock instant is
 * the selected calendar date at 00:00 in the device zone (SPEC 7.1); all
 * cross-day rules go through these functions so tests can pin the zone.
 */
object LocalDates {
    /** Default zone for the Chinese product; the Android layer passes the device zone. */
    val DEFAULT_ZONE: ZoneId = ZoneId.of("Asia/Shanghai")

    private val ISO_DATE: DateTimeFormatter = DateTimeFormatter.ISO_LOCAL_DATE
    private val COMPACT_DATE: DateTimeFormatter = DateTimeFormatter.ofPattern("yyyyMMdd", Locale.US)
    private val DATE_TIME_MINUTE: DateTimeFormatter =
        DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm", Locale.CHINA)

    fun zone(id: String): ZoneId = ZoneId.of(id)

    fun localDate(epochMs: Long, zone: ZoneId): LocalDate =
        Instant.ofEpochMilli(epochMs).atZone(zone).toLocalDate()

    fun epochMillis(date: LocalDate, zone: ZoneId): Long =
        date.atStartOfDay(zone).toInstant().toEpochMilli()

    fun startOfTodayEpochMs(nowMs: Long, zone: ZoneId): Long =
        epochMillis(localDate(nowMs, zone), zone)

    /** Midnight of the calendar day after the day containing [nowMs]. */
    fun tomorrowMidnightEpochMs(nowMs: Long, zone: ZoneId): Long =
        epochMillis(localDate(nowMs, zone).plusDays(1), zone)

    /** Default unlock date for a new future letter: today + 365 days at midnight. */
    fun defaultUnlockEpochMs(nowMs: Long, zone: ZoneId, daysAhead: Long = 365L): Long =
        epochMillis(localDate(nowMs, zone).plusDays(daysAhead), zone)

    /**
     * Date-picker quick presets anchored to TODAY (not the currently selected
     * date): +7 days, +1 month, +3 months. Anchoring to today avoids the
     * "one year after the already-shifted date" accumulation bug, and every
     * preset is strictly after tomorrow so the minimum-date rule holds.
     */
    fun quickUnlockDates(today: LocalDate): List<LocalDate> =
        listOf(today.plusDays(7), today.plusMonths(1), today.plusMonths(3))

    fun isoDate(epochMs: Long, zone: ZoneId): String =
        localDate(epochMs, zone).format(ISO_DATE)

    /** `YYYYMMDD` used in export file names. */
    fun compactDate(epochMs: Long, zone: ZoneId): String =
        localDate(epochMs, zone).format(COMPACT_DATE)

    fun dateTimeMinute(epochMs: Long, zone: ZoneId): String =
        Instant.ofEpochMilli(epochMs).atZone(zone).format(DATE_TIME_MINUTE)

    /** Locale-aware medium calendar date, e.g. `Dec 7, 2026` (en-US) / `2026年12月7日` (zh-CN). */
    fun displayDate(date: LocalDate, locale: Locale): String =
        DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM).withLocale(locale).format(date)

    fun displayDate(epochMs: Long, zone: ZoneId, locale: Locale): String =
        displayDate(localDate(epochMs, zone), locale)
}
