package io.github.boulea7.lampletters.core

import io.github.boulea7.lampletters.core.model.Letter
import io.github.boulea7.lampletters.core.model.LetterKind
import io.github.boulea7.lampletters.core.model.LetterSource
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZonedDateTime

/** Fixed clock/zone fixtures so cross-day assertions are deterministic. */
object TestFixtures {
    val ZONE: ZoneId = ZoneId.of("Asia/Shanghai") // UTC+8, no DST

    /** 2026-12-04 12:00:00 +08:00 (a Friday, winter season). */
    val NOW: Long = at(2026, 12, 4, 12, 0)

    /** 2026-12-05 00:00:00 +08:00 — tomorrow midnight relative to [NOW]. */
    val TOMORROW_MIDNIGHT: Long = dayMidnight(2026, 12, 5)

    /** 2026-12-06 00:00:00 +08:00. */
    val DAY_AFTER_TOMORROW_MIDNIGHT: Long = dayMidnight(2026, 12, 6)

    fun at(year: Int, month: Int, day: Int, hour: Int, minute: Int = 0): Long =
        ZonedDateTime.of(LocalDate.of(year, month, day), LocalTime.of(hour, minute), ZONE)
            .toInstant().toEpochMilli()

    fun dayMidnight(year: Int, month: Int, day: Int): Long =
        ZonedDateTime.of(LocalDate.of(year, month, day), LocalTime.MIDNIGHT, ZONE)
            .toInstant().toEpochMilli()

    fun seedSource(): LetterSource = LetterSource(
        work = "《傅雷家书》",
        author = "傅雷",
        letterDate = "1954",
        edition = "通行节选本，1954 年送别后家书片段",
        attributionLine = "傅雷《傅雷家书》（1954），致傅聪",
        pdBasis = "傅雷 1966 年逝世，依《著作权法》第二十三条保护期于 2016-12-31 届满，2017 年起进入公有领域。",
    )

    fun letter(
        id: String = "u-test-0001-ab12",
        kind: LetterKind = LetterKind.USER_ORDINARY,
        title: String = "测试信",
        body: String = "这是一封用于单元测试的信。\n\n第二段内容，包含引号\"引号\"与反斜杠\\。",
        author: String? = null,
        recipient: String? = null,
        createdAtEpochMs: Long = NOW,
        unlockAtEpochMs: Long? = null,
        openedAtEpochMs: Long? = null,
        source: LetterSource? = null,
        exportedAtEpochMs: Long? = null,
    ): Letter = Letter(
        id = id,
        kind = kind,
        title = title,
        body = body,
        author = author,
        recipient = recipient,
        createdAtEpochMs = createdAtEpochMs,
        unlockAtEpochMs = unlockAtEpochMs,
        openedAtEpochMs = openedAtEpochMs,
        source = source,
        exportedAtEpochMs = exportedAtEpochMs,
    )

    /** A seed-classic letter whose body passes the 150-500 char fragment gate. */
    fun compliantSeedLetter(id: String = "seed-fulei-1954"): Letter {
        val fragment = "赤子孤独了，会创造一个世界，创造许多心灵的朋友。" +
            "永远保持赤子之心，到老也不会落伍，永远能够与普天下的赤子之心相接相契相抱。" +
            "你那位朋友说得不错，艺术表现的动人，一定是从心灵的纯洁来的；" +
            "不是纯洁到像明镜一般，怎能体会到前人的心灵？怎能打动听众的心灵？"
        // Pad to a stable length inside the gate range with self-contained sentences.
        val body = fragment + " 。".repeat(6) + "傅雷叮嘱儿子在海外珍重身体、勤勉治学，" +
            "把祖国的文化与艺术带到世界面前，也把真诚与谦卑留在每一封信里。"
        return letter(
            id = id,
            kind = LetterKind.SEED_CLASSIC,
            title = "赤子孤独",
            body = body,
            author = "傅雷",
            recipient = "傅聪",
            createdAtEpochMs = at(1954, 1, 1, 0, 0),
            source = seedSource(),
        )
    }
}
