package io.github.boulea7.lampletters.core.store

import io.github.boulea7.lampletters.core.codec.CoreJson
import io.github.boulea7.lampletters.core.model.Draft
import io.github.boulea7.lampletters.core.model.Letter
import io.github.boulea7.lampletters.core.model.ReadingState
import io.github.boulea7.lampletters.core.time.Clock
import io.github.boulea7.lampletters.core.time.SystemClock
import java.io.File
import java.nio.file.Files
import java.nio.file.StandardCopyOption

/**
 * Writes a JSON document atomically: content goes to a **unique** temporary
 * file in the same directory (never the fixed `<name>.tmp`, which concurrent
 * writers would truncate/rename over each other) and is then renamed over the
 * target, so a crash mid-write never leaves a half-written main document
 * (SPEC 7.2). The temp file is removed if writing or the rename fails.
 */
class AtomicJsonFile(private val target: File) {
    fun write(text: String) {
        target.parentFile?.mkdirs()
        val tmp = Files.createTempFile(
            target.parentFile.toPath(),
            target.name + ".",
            ".tmp",
        ).toFile()
        try {
            tmp.writeText(text, Charsets.UTF_8)
            try {
                Files.move(
                    tmp.toPath(),
                    target.toPath(),
                    StandardCopyOption.REPLACE_EXISTING,
                    StandardCopyOption.ATOMIC_MOVE,
                )
            } catch (_: java.nio.file.AtomicMoveNotSupportedException) {
                // Some platforms/filesystems do not support atomic move; a
                // same-directory replace is still atomic enough for our docs.
                Files.move(
                    tmp.toPath(),
                    target.toPath(),
                    StandardCopyOption.REPLACE_EXISTING,
                )
            }
        } catch (t: Throwable) {
            runCatching { tmp.delete() }
            throw t
        }
    }

    fun readIfExists(): String? =
        if (target.exists() && target.isFile) target.readText(Charsets.UTF_8) else null

    fun deleteIfExists() {
        if (target.exists()) target.delete()
    }

    val file: File get() = target
}

/** Record of a corrupted document that was isolated for later inspection. */
data class Quarantine(val file: File, val reason: String)

/** Result of loading the user-letters document. */
data class LettersLoad(
    val letters: List<Letter>,
    val quarantine: Quarantine?,
    val existed: Boolean,
)

/** Result of loading the draft; [draft] is null when absent or unrecoverable. */
data class DraftLoad(
    val draft: Draft?,
    val quarantine: Quarantine?,
    val existed: Boolean,
)

/** Result of loading reading-state memory. */
data class ReadingStateLoad(
    val states: Map<String, ReadingState>,
    val quarantine: Quarantine?,
    val existed: Boolean,
)

/**
 * File-backed persistence for the three JSON documents under
 * `filesDir/lampletters/` (the Android layer constructs this with that
 * directory). Pure JVM/java.io so the full atomic-write and corruption-recovery
 * behavior is unit-tested with temporary folders.
 *
 * Recovery policy (SPEC 7.2 / 12.4): a parse failure copies the bad bytes to
 * `<name>.corrupt-<ts>.json`, resets the live document to a valid empty state
 * (or removes the draft), and reports the quarantine instead of throwing. The
 * app never crashes on corrupted data.
 */
class LampFileStore(
    private val directory: File,
    private val clock: Clock = SystemClock,
) {
    private val lettersFile = AtomicJsonFile(File(directory, FILE_USER_LETTERS))
    private val draftFile = AtomicJsonFile(File(directory, FILE_DRAFT))
    private val readingStateFile = AtomicJsonFile(File(directory, FILE_READING_STATE))

    init {
        directory.mkdirs()
    }

    // ---- user_letters.json ----------------------------------------------

    fun loadUserLetters(): LettersLoad {
        val raw = lettersFile.readIfExists() ?: return LettersLoad(emptyList(), null, existed = false)
        return try {
            LettersLoad(CoreJson.decodeUserLetters(raw), quarantine = null, existed = true)
        } catch (t: Throwable) {
            val quarantine = quarantine(lettersFile.file, "user_letters", t)
            // Replace the corrupt live document with a valid empty one so the
            // next launch does not re-quarantine the same bytes.
            lettersFile.write(CoreJson.encodeUserLetters(emptyList()))
            LettersLoad(emptyList(), quarantine, existed = true)
        }
    }

    fun saveUserLetters(letters: List<Letter>) {
        lettersFile.write(CoreJson.encodeUserLetters(letters))
    }

    // ---- draft.json ------------------------------------------------------

    fun loadDraft(): DraftLoad {
        val raw = draftFile.readIfExists() ?: return DraftLoad(null, null, existed = false)
        return try {
            DraftLoad(CoreJson.decodeDraft(raw), quarantine = null, existed = true)
        } catch (t: Throwable) {
            val quarantine = quarantine(draftFile.file, "draft", t)
            draftFile.deleteIfExists()
            DraftLoad(null, quarantine, existed = true)
        }
    }

    fun saveDraft(draft: Draft) {
        if (draft.isBlank()) {
            draftFile.deleteIfExists()
        } else {
            draftFile.write(CoreJson.encodeDraft(draft))
        }
    }

    fun clearDraft() {
        draftFile.deleteIfExists()
    }

    // ---- reading_state.json ---------------------------------------------

    fun loadReadingStates(): ReadingStateLoad {
        val raw = readingStateFile.readIfExists()
            ?: return ReadingStateLoad(emptyMap(), null, existed = false)
        return try {
            ReadingStateLoad(CoreJson.decodeReadingStates(raw), quarantine = null, existed = true)
        } catch (t: Throwable) {
            val quarantine = quarantine(readingStateFile.file, "reading_state", t)
            readingStateFile.write(CoreJson.encodeReadingStates(emptyMap()))
            ReadingStateLoad(emptyMap(), quarantine, existed = true)
        }
    }

    fun saveReadingStates(states: Map<String, ReadingState>) {
        readingStateFile.write(CoreJson.encodeReadingStates(states))
    }

    /** Convenience read-modify-write for one letter's reading memory. */
    fun updateReadingState(letterId: String, state: ReadingState): Map<String, ReadingState> {
        val current = loadReadingStates().states.toMutableMap()
        current[letterId] = state
        saveReadingStates(current)
        return current
    }

    /**
     * Deletes all user data documents (clear-my-letters flow). Seed letters live
     * in assets and are untouched. Returns the deleted file names for logging.
     */
    fun clearUserData(): List<String> {
        val removed = mutableListOf<String>()
        if (lettersFile.file.exists()) {
            lettersFile.deleteIfExists()
            removed += FILE_USER_LETTERS
        }
        if (draftFile.file.exists()) {
            draftFile.deleteIfExists()
            removed += FILE_DRAFT
        }
        if (readingStateFile.file.exists()) {
            readingStateFile.deleteIfExists()
            removed += FILE_READING_STATE
        }
        return removed
    }

    private fun quarantine(source: File, prefix: String, cause: Throwable): Quarantine {
        val timestamp = clock.nowMillis()
        val target = File(directory, "$prefix.corrupt-$timestamp.json")
        source.copyTo(target, overwrite = true)
        return Quarantine(target, cause.message ?: cause.javaClass.simpleName)
    }

    companion object {
        const val FILE_USER_LETTERS = "user_letters.json"
        const val FILE_DRAFT = "draft.json"
        const val FILE_READING_STATE = "reading_state.json"
    }
}
