package io.github.boulea7.lampletters.state

import io.github.boulea7.lampletters.core.model.LetterKind
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

/**
 * Process-controller regression for the seal-confirmation duplicate submit and
 * the cross-window clear-all crash path. The controller is constructed without
 * [LampLettersController.bootstrap] (no Android Context / store), so disk
 * tasks are no-ops; the in-memory commit and dedupe logic is what is tested.
 */
class LampLettersControllerSubmitTest {

    @Test
    fun blankSnapshotConfirmFailsWithoutThrowingOrCreatingLetter() {
        val controller = LampLettersController()
        controller.requestWritingSealConfirm()

        // Mirrors the state after clearAllUserData reset the shared draft while
        // the dialog was still mounted: empty body must be rejected, not crash
        // inside LetterRules.createFutureLetter's require.
        val committed = controller.confirmWritingSeal(
            title = "",
            recipient = "",
            body = "",
            unlockDate = LocalDate.now().plusDays(2),
        )

        assertFalse(committed)
        assertEquals(0, controller.letters.size)
        assertFalse(controller.writingSealConfirm)
    }

    @Test
    fun duplicateSealConfirmCommitsExactlyOneFutureLetter() {
        val controller = LampLettersController()
        val date = LocalDate.now().plusDays(3)

        val first = controller.confirmWritingSeal(
            title = "十年后的我",
            recipient = "我",
            body = "见字如面，愿你仍在灯下写信。",
            unlockDate = date,
        )
        assertTrue(first)
        val futureCount = controller.letters.count { it.kind == LetterKind.USER_FUTURE }
        assertEquals(1, futureCount)
        assertFalse(controller.writingSealConfirm)

        // Same snapshot re-dispatched in the same burst window (double pinch /
        // key repeat / dwell+pinch): the guard swallows it, no second letter.
        val second = controller.confirmWritingSeal(
            title = "十年后的我",
            recipient = "我",
            body = "见字如面，愿你仍在灯下写信。",
            unlockDate = date,
        )
        assertTrue(second)
        assertEquals(1, controller.letters.count { it.kind == LetterKind.USER_FUTURE })
    }

    @Test
    fun clearAllDismissesWritingSealConfirm() {
        val controller = LampLettersController()
        controller.requestWritingSealConfirm()
        assertTrue(controller.writingSealConfirm)

        controller.clearAllUserData()

        assertFalse(controller.writingSealConfirm)
        assertEquals(0, controller.letters.count { it.kind != LetterKind.SEED_CLASSIC })
    }
}
