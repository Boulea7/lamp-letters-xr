package io.github.boulea7.lampletters.core.store

import io.github.boulea7.lampletters.core.TestFixtures
import io.github.boulea7.lampletters.core.codec.CoreJson
import io.github.boulea7.lampletters.core.model.Draft
import io.github.boulea7.lampletters.core.model.DraftSegment
import io.github.boulea7.lampletters.core.model.LetterKind
import io.github.boulea7.lampletters.core.model.ReadingState
import io.github.boulea7.lampletters.core.time.MutableClock
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File

class LampFileStoreTest {
    @Rule
    @JvmField
    val tempFolder: TemporaryFolder = TemporaryFolder()

    private fun newStore(clock: MutableClock = MutableClock(1_700_000_000_000L)): Pair<LampFileStore, File> {
        val dir = tempFolder.newFolder("lampletters")
        return LampFileStore(dir, clock) to dir
    }

    @Test
    fun missingDocumentsReportAbsentAndEmpty() {
        val (store, _) = newStore()
        val letters = store.loadUserLetters()
        assertFalse(letters.existed)
        assertTrue(letters.letters.isEmpty())
        assertNull(letters.quarantine)

        val draft = store.loadDraft()
        assertFalse(draft.existed)
        assertNull(draft.draft)

        val reading = store.loadReadingStates()
        assertFalse(reading.existed)
        assertTrue(reading.states.isEmpty())
    }

    @Test
    fun userLettersSaveAndLoadRoundTripAndLeavesNoTmpFile() {
        val (store, dir) = newStore()
        val letters = listOf(
            TestFixtures.letter(id = "u-1-a", kind = LetterKind.USER_ORDINARY),
            TestFixtures.letter(
                id = "u-2-b", kind = LetterKind.USER_FUTURE,
                unlockAtEpochMs = TestFixtures.TOMORROW_MIDNIGHT,
            ),
        )
        store.saveUserLetters(letters)

        val reloaded = store.loadUserLetters()
        assertTrue(reloaded.existed)
        assertNull(reloaded.quarantine)
        assertEquals(letters, reloaded.letters)
        assertTrue(File(dir, LampFileStore.FILE_USER_LETTERS).exists())
        assertFalse(File(dir, "${LampFileStore.FILE_USER_LETTERS}.tmp").exists())
    }

    @Test
    fun corruptUserLettersAreQuarantinedAndAppStartsEmpty() {
        val clock = MutableClock(1_700_000_000_000L)
        val (store, dir) = newStore(clock)
        val live = File(dir, LampFileStore.FILE_USER_LETTERS)
        live.writeText("{ this is corrupted json", Charsets.UTF_8)
        val corruptBytes = live.readText()

        val result = store.loadUserLetters()
        assertTrue(result.letters.isEmpty())
        assertNotNull(result.quarantine)
        val quarantine = result.quarantine!!
        assertEquals("user_letters.corrupt-1700000000000.json", quarantine.file.name)
        assertTrue(quarantine.file.exists())
        assertEquals(corruptBytes, quarantine.file.readText(Charsets.UTF_8))

        // The live document was replaced with a valid empty document.
        val reparsed = CoreJson.decodeUserLetters(live.readText(Charsets.UTF_8))
        assertTrue(reparsed.isEmpty())

        // A second load must succeed and must not quarantine the same bytes again.
        val second = store.loadUserLetters()
        assertNull(second.quarantine)
        val quarantineFiles = dir.listFiles { f -> f.name.startsWith("user_letters.corrupt-") }
        assertEquals(1, quarantineFiles?.size)
    }

    @Test
    fun corruptDraftIsQuarantinedAndTreatedAsNoDraft() {
        val clock = MutableClock(1_700_000_000_123L)
        val (store, dir) = newStore(clock)
        File(dir, LampFileStore.FILE_DRAFT).writeText("<<<bad draft>>>", Charsets.UTF_8)

        val result = store.loadDraft()
        assertNull(result.draft)
        assertNotNull(result.quarantine)
        assertEquals("draft.corrupt-1700000000123.json", result.quarantine!!.file.name)
        assertFalse(File(dir, LampFileStore.FILE_DRAFT).exists())
    }

    @Test
    fun draftSaveLoadAndClearWorks() {
        val (store, dir) = newStore()
        val draft = Draft(
            segment = DraftSegment.FUTURE,
            title = "十年后的我",
            recipient = "我",
            body = "见字如面。",
            unlockAtEpochMs = TestFixtures.dayMidnight(2036, 12, 4),
            updatedAtEpochMs = TestFixtures.NOW,
        )
        store.saveDraft(draft)
        assertEquals(draft, store.loadDraft().draft)

        store.clearDraft()
        val afterClear = store.loadDraft()
        assertFalse(afterClear.existed)
        assertNull(afterClear.draft)
        assertFalse(File(dir, LampFileStore.FILE_DRAFT).exists())
    }

    @Test
    fun savingBlankDraftRemovesFile() {
        val (store, dir) = newStore()
        store.saveDraft(Draft(body = "有内容"))
        assertTrue(File(dir, LampFileStore.FILE_DRAFT).exists())
        store.saveDraft(Draft())
        assertFalse(File(dir, LampFileStore.FILE_DRAFT).exists())
    }

    @Test
    fun readingStatesRoundTripAndUpdate() {
        val (store, _) = newStore()
        val initial = mapOf("seed-1" to ReadingState(openedAtEpochMs = TestFixtures.NOW, scrollY = 10))
        store.saveReadingStates(initial)
        assertEquals(initial, store.loadReadingStates().states)

        val updated = store.updateReadingState("u-1", ReadingState(openedAtEpochMs = TestFixtures.NOW + 1, scrollY = 99))
        assertEquals(2, updated.size)
        assertEquals(99, updated["u-1"]?.scrollY)
        val reloaded = store.loadReadingStates().states
        assertEquals(99, reloaded["u-1"]?.scrollY)
        assertEquals(10, reloaded["seed-1"]?.scrollY)
    }

    @Test
    fun corruptReadingStateIsQuarantinedAndReset() {
        val (store, dir) = newStore()
        File(dir, LampFileStore.FILE_READING_STATE).writeText("broken", Charsets.UTF_8)
        val result = store.loadReadingStates()
        assertTrue(result.states.isEmpty())
        assertNotNull(result.quarantine)
        assertTrue(result.quarantine!!.file.name.startsWith("reading_state.corrupt-"))
    }

    @Test
    fun clearUserDataRemovesAllDocuments() {
        val (store, dir) = newStore()
        store.saveUserLetters(listOf(TestFixtures.letter()))
        store.saveDraft(Draft(body = "draft"))
        store.saveReadingStates(mapOf("a" to ReadingState()))

        val removed = store.clearUserData()
        assertEquals(
            setOf(
                LampFileStore.FILE_USER_LETTERS,
                LampFileStore.FILE_DRAFT,
                LampFileStore.FILE_READING_STATE,
            ),
            removed.toSet(),
        )
        assertFalse(File(dir, LampFileStore.FILE_USER_LETTERS).exists())
        assertFalse(File(dir, LampFileStore.FILE_DRAFT).exists())
        assertFalse(File(dir, LampFileStore.FILE_READING_STATE).exists())
        assertTrue(dir.exists())
    }

    @Test
    fun atomicJsonFileOverwritesAndNeverLeavesTmp() {
        val dir = tempFolder.newFolder("atomic")
        val target = File(dir, "doc.json")
        val atomic = AtomicJsonFile(target)
        atomic.write("""{"v":1}""")
        atomic.write("""{"v":2}""")
        assertEquals("""{"v":2}""", target.readText())
        assertFalse(File(dir, "doc.json.tmp").exists())
    }
}
