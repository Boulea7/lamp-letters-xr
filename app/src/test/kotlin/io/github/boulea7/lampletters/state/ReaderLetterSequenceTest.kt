package io.github.boulea7.lampletters.state

import io.github.boulea7.lampletters.screenshot.StoreScreenFixtures
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Continuous-reading sequence contract (interaction U2): the reader's
 * prev/next controls walk the desk's openable card sequence in desk order.
 * The sequence is built from the same bundled seed letters the store frames
 * use (injected through the controller's private collection setter, matching
 * [StoreScreenFixtures]' reflection pattern); opening the second id must move
 * [LampLettersController.readingLetterId], which is what
 * ReaderWindowScreen observes to swap the letter and reset scroll.
 */
class ReaderLetterSequenceTest {

    @Test
    fun openableSequenceContainsThreeSeedsAndOpenMovesReadingId() {
        val controller = LampLettersController()
        val seeds = StoreScreenFixtures.bundledSeedLetters()
        assertEquals(3, seeds.size)

        val setLetters = LampLettersController::class.java
            .getDeclaredMethod("setLetters", List::class.java)
        setLetters.isAccessible = true
        setLetters.invoke(controller, seeds)

        val openableIds = controller.deskPresentations()
            .filter { it.canOpen }
            .map { it.letter.id }

        assertEquals(3, openableIds.size)
        assertTrue(
            "openable sequence $openableIds must contain every bundled seed id ${seeds.map { it.id }}",
            openableIds.containsAll(seeds.map { it.id }),
        )

        val secondId = openableIds[1]
        val result = controller.openLetter(secondId)
        assertTrue("opening the second seed should succeed, was $result", result is OpenLetterResult.Opened)
        assertEquals(secondId, controller.readingLetterId)

        // Moving to the previous id (the U2 onPrevLetter path) switches again.
        val firstId = openableIds[0]
        controller.openLetter(firstId)
        assertEquals(firstId, controller.readingLetterId)

        // And the next id from the first position is the second seed.
        controller.openLetter(openableIds[1])
        assertEquals(openableIds[1], controller.readingLetterId)
    }
}
