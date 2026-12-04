package io.github.boulea7.lampletters.state

import io.github.boulea7.lampletters.core.codec.CoreJson
import io.github.boulea7.lampletters.core.model.LetterKind
import io.github.boulea7.lampletters.core.state.CardVisual
import io.github.boulea7.lampletters.core.state.LetterLockedException
import io.github.boulea7.lampletters.core.state.LetterLifecycle
import io.github.boulea7.lampletters.core.store.LampFileStore
import io.github.boulea7.lampletters.core.time.SystemClock
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.time.LocalDate

/**
 * P1招牌机制 (candidate 1) regression for the process-local "preview due"
 * roadshow entry. The controller is constructed bare (no bootstrap), matching
 * [LampLettersControllerSubmitTest]; the persistence case injects a real
 * [LampFileStore] via reflection to prove the preview openedAt never reaches
 * user_letters.json and a fresh store reload re-locks the letter.
 */
class LampLettersPreviewDueTest {

    @Test
    fun previewFlipsCardToDueAndOpenReturnsOpenedWithBody() {
        val controller = LampLettersController()
        assertTrue(
            controller.confirmWritingSeal(
                title = "给两年后的我",
                recipient = "未来的我",
                body = "见字如面。愿你仍在灯下写信，愿灯火可亲。",
                unlockDate = LocalDate.now().plusDays(2),
            ),
        )
        val id = controller.letters.single { it.kind == LetterKind.USER_FUTURE }.id

        val beforeOpen = controller.openLetter(id)
        assertTrue(beforeOpen is OpenLetterResult.Locked)
        val before = controller.deskPresentations().first { it.letter.id == id }
        assertFalse(before.canOpen)
        assertEquals(CardVisual.LOCKED, before.visual)

        assertTrue(controller.previewDue(id))

        val after = controller.deskPresentations().first { it.letter.id == id }
        assertTrue(after.canOpen)
        assertEquals(CardVisual.DUE, after.visual)

        val opened = controller.openLetter(id) as OpenLetterResult.Opened
        assertTrue(opened.letter.body.contains("见字如面"))
        assertEquals(id, controller.readingLetterId)
    }

    @Test
    fun previewDoesNotMutateLockAndOverrideIsSessionOnly() {
        val controller = LampLettersController()
        controller.sealFutureLetter(
            title = "预览信",
            recipient = "未来的我",
            body = "见字如面。",
            unlockDate = LocalDate.now().plusDays(2),
        )
        val id = controller.letters.single { it.kind == LetterKind.USER_FUTURE }.id
        val unlockBefore = controller.letterById(id)!!.unlockAtEpochMs

        assertTrue(controller.previewDue(id))
        assertTrue(controller.openLetter(id) is OpenLetterResult.Opened)

        // The true letter model keeps its real unlock instant; only the
        // presentation projection and the session open stamp changed.
        assertEquals(unlockBefore, controller.letterById(id)!!.unlockAtEpochMs)
        assertEquals(setOf(id), controller.previewDueIds)

        // A new process/controller has no preview override.
        val fresh = LampLettersController()
        assertTrue(fresh.previewDueIds.isEmpty())
    }

    @Test
    fun previewRejectsUnknownAndOrdinary() {
        val controller = LampLettersController()
        assertFalse(controller.previewDue("does-not-exist"))

        val ordinary = controller.saveOrdinaryLetter("普通信", "朋友", "今天灯下很好。")
        requireNotNull(ordinary)
        assertEquals(LetterKind.USER_ORDINARY, controller.letterById(ordinary.id)!!.kind)
        assertFalse(controller.previewDue(ordinary.id))
    }

    @Test
    fun previewOpenDoesNotPersistOpenedAtAndRestartRelocks() {
        val dir = java.nio.file.Files.createTempDirectory("lamp-preview").toFile()
        try {
            val store = LampFileStore(dir, SystemClock)
            val storeField = LampLettersController::class.java.getDeclaredField("store")
            storeField.isAccessible = true
            val controller = LampLettersController()
            storeField.set(controller, store)

            val unlockDate = LocalDate.now().plusDays(2)
            controller.sealFutureLetter(
                title = "重启后应重新锁定",
                recipient = "未来的我",
                body = "见字如面。愿你仍在灯下写信。",
                unlockDate = unlockDate,
            )
            val id = controller.letters.single { it.kind == LetterKind.USER_FUTURE }.id
            val jsonFile = File(dir, LampFileStore.FILE_USER_LETTERS)

            // The seal's serial write queue lands the document asynchronously.
            val deadline = System.currentTimeMillis() + 3_000L
            while (!jsonFile.exists() && System.currentTimeMillis() < deadline) {
                Thread.sleep(50L)
            }
            assertTrue("user_letters.json was not written after seal", jsonFile.exists())

            val persistedAfterSeal = CoreJson.decodeUserLetters(jsonFile.readText(Charsets.UTF_8))
                .single { it.id == id }
            assertNull(persistedAfterSeal.openedAtEpochMs)
            val unlockAtBefore = persistedAfterSeal.unlockAtEpochMs
            requireNotNull(unlockAtBefore)

            val bytesBeforePreview = jsonFile.readBytes()
            assertTrue(controller.previewDue(id))
            assertTrue(controller.openLetter(id) is OpenLetterResult.Opened)

            // Cross the 700ms reading-state debounce (writes reading_state.json
            // only); the user-letters document must stay byte-identical because
            // the preview openedAt is session-only.
            Thread.sleep(1_200L)
            assertTrue(
                "user_letters.json changed after a preview open",
                bytesBeforePreview.contentEquals(jsonFile.readBytes()),
            )

            val persistedAfterPreview = CoreJson.decodeUserLetters(jsonFile.readText(Charsets.UTF_8))
                .single { it.id == id }
            assertNull(persistedAfterPreview.openedAtEpochMs)
            assertEquals(unlockAtBefore, persistedAfterPreview.unlockAtEpochMs)

            // Simulate restart: reload the document from disk with a fresh store
            // and run the real lifecycle gate — the lock must be back.
            val reloaded = LampFileStore(dir, SystemClock).loadUserLetters()
                .letters.single { it.id == id }
            assertNull(reloaded.openedAtEpochMs)
            assertThrows(
                LetterLockedException::class.java,
            ) { LetterLifecycle.open(reloaded, System.currentTimeMillis()) }
        } finally {
            dir.deleteRecursively()
        }
    }
}
