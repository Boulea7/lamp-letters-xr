package io.github.boulea7.lampletters.core.rules

import io.github.boulea7.lampletters.core.TestFixtures
import io.github.boulea7.lampletters.core.model.DraftSegment
import io.github.boulea7.lampletters.core.model.LetterKind
import io.github.boulea7.lampletters.core.model.LetterStatus
import io.github.boulea7.lampletters.core.time.MutableClock
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class LetterRulesTest {
    private val today = LocalDate.of(2026, 12, 4)

    @Test
    fun normalizesLineEndingsAndCollapsesExtraBlankLines() {
        val raw = "  第一段\r\n\r\n第二段\r\n\r\n\r\n第三段  "
        val normalized = LetterRules.normalizeBody(raw)
        assertEquals("第一段\n\n第二段\n\n第三段", normalized)
        assertEquals(listOf("第一段", "第二段", "第三段"), LetterRules.splitParagraphs(raw))
    }

    @Test
    fun keepsSingleParagraphBreaksAndFiltersEmptyBlocks() {
        val body = "开头\n\n中间\n\n结尾"
        assertEquals(3, LetterRules.splitParagraphs(body).size)
        // Whitespace-only input (including tabs/newlines) is blank; real content survives trimming.
        assertFalse(LetterRules.hasUsableBody("   \n\t  "))
        assertFalse(LetterRules.hasUsableBody("   "))
        assertTrue(LetterRules.hasUsableBody("  \n\t  正文  \n "))
    }

    @Test
    fun blankTitleFallsBackToDefault() {
        assertEquals("无题", LetterRules.displayTitle(null))
        assertEquals("无题", LetterRules.displayTitle("   "))
        assertEquals("给未来的自己", LetterRules.displayTitle("  给未来的自己 "))
        assertEquals("收件人", LetterRules.normalizeRecipient(" 收件人 "))
        assertEquals(null, LetterRules.normalizeRecipient("  "))
    }

    @Test
    fun ordinaryDraftRequiresBodyOnly() {
        val valid = LetterRules.validateDraft(DraftSegment.ORDINARY, "亲爱的……", null, today)
        assertTrue(valid.isValid)
        val blank = LetterRules.validateDraft(DraftSegment.ORDINARY, "  \n ", null, today)
        assertFalse(blank.isValid)
        assertTrue(blank.issues.contains(LetterIssue.BlankBody))
    }

    @Test
    fun futureDraftRequiresDateAndMinimumTomorrow() {
        val noDate = LetterRules.validateDraft(DraftSegment.FUTURE, "正文", null, today)
        assertFalse(noDate.isValid)
        assertTrue(noDate.issues.contains(LetterIssue.UnlockDateRequired))

        val todayDate = LetterRules.validateDraft(DraftSegment.FUTURE, "正文", today, today)
        assertTrue(todayDate.issues.contains(LetterIssue.UnlockDateNotFuture))

        val yesterday = LetterRules.validateDraft(
            DraftSegment.FUTURE, "正文", LocalDate.of(2026, 12, 3), today,
        )
        assertTrue(yesterday.issues.contains(LetterIssue.UnlockDateNotFuture))

        val tomorrow = LetterRules.validateDraft(
            DraftSegment.FUTURE, "正文", LocalDate.of(2026, 12, 5), today,
        )
        assertTrue(tomorrow.isValid)
    }

    @Test
    fun createOrdinaryLetterNormalizesAndDefaults() {
        val letter = LetterRules.createOrdinaryLetter(
            id = "u-1-abcd",
            rawTitle = "   ",
            rawRecipient = "",
            rawBody = "  你好\r\n\r\n世界  ",
            nowEpochMs = TestFixtures.NOW,
        )
        assertEquals(LetterKind.USER_ORDINARY, letter.kind)
        assertEquals("无题", letter.title)
        assertEquals(null, letter.recipient)
        assertEquals("你好\n\n世界", letter.body)
        assertEquals(TestFixtures.NOW, letter.createdAtEpochMs)
        assertEquals(LetterStatus.SAVED, letter.statusAt(TestFixtures.NOW))
    }

    @Test
    fun createOrdinaryLetterRejectsBlankBody() {
        assertThrows(IllegalArgumentException::class.java) {
            LetterRules.createOrdinaryLetter("u-1", "t", null, "   ", TestFixtures.NOW)
        }
    }

    @Test
    fun createFutureLetterRequiresFutureUnlockInstant() {
        val future = LetterRules.createFutureLetter(
            id = "u-2-efgh",
            rawTitle = "给未来",
            rawRecipient = "未来的我",
            rawBody = "等你拆开",
            unlockAtEpochMs = TestFixtures.TOMORROW_MIDNIGHT,
            nowEpochMs = TestFixtures.NOW,
        )
        assertEquals(LetterKind.USER_FUTURE, future.kind)
        assertEquals(TestFixtures.TOMORROW_MIDNIGHT, future.unlockAtEpochMs)
        assertEquals(LetterStatus.SEALED, future.statusAt(TestFixtures.NOW))

        assertThrows(IllegalArgumentException::class.java) {
            LetterRules.createFutureLetter(
                id = "u-3", "t", null, "b",
                unlockAtEpochMs = TestFixtures.NOW - 1,
                nowEpochMs = TestFixtures.NOW,
            )
        }
    }

    @Test
    fun idFactoryProducesSpecShapeAndInjectableSuffix() {
        val clock = MutableClock(1_700_000_000_000L)
        val factory = LetterIdFactory(clock) { "ab12" }
        assertEquals("u-1700000000000-ab12", factory.nextId())

        val randomId = LetterIdFactory(MutableClock(1_700_000_000_000L)).nextId()
        assertTrue("id=$randomId", Regex("^u-\\d{13}-[a-z0-9]{4}$").matches(randomId))
    }
}
