package io.github.boulea7.lampletters.state

import io.github.boulea7.lampletters.core.model.LetterKind
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Controller-side contract behind the EnvelopeCard reopen fix (ITEM 2 /
 * candidate 13): the card-level coalescer only dedupes bursts; the controller
 * gate itself must keep accepting repeated opens of an already-read letter and
 * preserve the first `openedAt` stamp (LetterLifecycle.open is idempotent).
 */
class LampLettersReopenGateTest {

    @Test
    fun sameOrdinaryLetterOpensRepeatedlyAndKeepsFirstOpenedAt() {
        val controller = LampLettersController()
        val letter = controller.saveOrdinaryLetter("重读信", "朋友", "今天灯下很好。")
        requireNotNull(letter)
        val id = letter.id
        assertEquals(LetterKind.USER_ORDINARY, controller.letterById(id)?.kind)

        val first = controller.openLetter(id)
        assertTrue(first is OpenLetterResult.Opened)
        val firstOpenedAt = (first as OpenLetterResult.Opened).letter.openedAtEpochMs
        requireNotNull(firstOpenedAt)

        val second = controller.openLetter(id)
        assertTrue(second is OpenLetterResult.Opened)
        val secondLetter = (second as OpenLetterResult.Opened).letter
        assertEquals(firstOpenedAt, secondLetter.openedAtEpochMs)
        assertEquals(id, controller.readingLetterId)
    }
}
