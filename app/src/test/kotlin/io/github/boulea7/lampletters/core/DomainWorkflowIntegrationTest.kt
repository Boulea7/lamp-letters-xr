package io.github.boulea7.lampletters.core

import io.github.boulea7.lampletters.core.model.DraftSegment
import io.github.boulea7.lampletters.core.model.LetterKind
import io.github.boulea7.lampletters.core.rules.LetterIdFactory
import io.github.boulea7.lampletters.core.rules.LetterRules
import io.github.boulea7.lampletters.core.state.DueNotifier
import io.github.boulea7.lampletters.core.state.LetterLifecycle
import io.github.boulea7.lampletters.core.stats.LetterStatisticsCalculator
import io.github.boulea7.lampletters.core.store.LampFileStore
import io.github.boulea7.lampletters.core.time.MutableClock
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File
import java.time.LocalDate

/**
 * End-to-end domain path for the core slice: write a future letter through the
 * rules/factory, persist it, simulate process restart by reopening the store,
 * cross the unlock day, receive the due cue, open it, and see statistics move.
 */
class DomainWorkflowIntegrationTest {
    @Rule
    @JvmField
    val tempFolder: TemporaryFolder = TemporaryFolder()

    @Test
    fun futureLetterLifecycleAcrossRestartAndCrossDay() {
        val clock = MutableClock(TestFixtures.NOW)
        val store = LampFileStore(tempFolder.newFolder("data"), clock)
        val ids = LetterIdFactory(clock) { "w0rk" }

        // Writing desk validates the chosen date (tomorrow is the minimum).
        val validation = LetterRules.validateDraft(
            segment = DraftSegment.FUTURE,
            rawBody = "亲爱的未来的我：\n\n希望你已经完成了想做的事。",
            unlockDate = LocalDate.of(2026, 12, 5),
            today = LocalDate.of(2026, 12, 4),
        )
        assertTrue(validation.isValid)

        val unlockAt = TestFixtures.TOMORROW_MIDNIGHT
        val letter = LetterRules.createFutureLetter(
            id = ids.nextId(),
            rawTitle = "写给未来的我",
            rawRecipient = "未来的我",
            rawBody = "亲爱的未来的我：\n\n希望你已经完成了想做的事。",
            unlockAtEpochMs = unlockAt,
            nowEpochMs = clock.nowMillis(),
        )
        assertEquals("u-${TestFixtures.NOW}-w0rk", letter.id)
        store.saveUserLetters(listOf(letter))

        // Simulate process restart: a brand-new store instance reads the same files.
        val restartedStore = LampFileStore(File(tempFolder.root, "data"), clock)
        val loaded = restartedStore.loadUserLetters().letters
        assertEquals(1, loaded.size)
        val restored = loaded.first()
        assertEquals(LetterKind.USER_FUTURE, restored.kind)
        assertEquals(
            io.github.boulea7.lampletters.core.model.LetterStatus.SEALED,
            restored.statusAt(clock.nowMillis()),
        )

        // Before the unlock instant the open gate must reject every path.
        assertThrows(IllegalStateException::class.java) {
            LetterLifecycle.open(restored, clock.nowMillis())
        }

        // 30s desk ticks while still sealed produce no due cue.
        val notifier = DueNotifier()
        assertTrue(notifier.check(loaded, clock.nowMillis()).newlyDue.isEmpty())

        // Cross-day: clock reaches local midnight; the next tick detects due.
        clock.set(unlockAt)
        val dueCheck = notifier.check(restartedStore.loadUserLetters().letters, clock.nowMillis())
        assertEquals(1, dueCheck.newlyDue.size)
        assertEquals(restored.id, dueCheck.newlyDue.first().id)

        // Open succeeds and the stamped letter is persisted back.
        val opened = LetterLifecycle.open(dueCheck.due.first(), clock.nowMillis())
        restartedStore.saveUserLetters(listOf(opened))
        val afterOpen = restartedStore.loadUserLetters().letters.first()
        assertEquals(clock.nowMillis(), afterOpen.openedAtEpochMs)

        val stats = LetterStatisticsCalculator.compute(listOf(afterOpen), clock.nowMillis())
        assertEquals(1, stats.openedCount)
        assertEquals(0, stats.sealedLockedCount)
        assertEquals(0, stats.dueReadyCount)
    }

    @Test
    fun ordinaryLetterSaveReloadOpenAndExport() {
        val store = LampFileStore(tempFolder.newFolder("ordinary"))
        val letter = LetterRules.createOrdinaryLetter(
            id = "u-ordinary-1",
            rawTitle = "日常存档",
            rawRecipient = null,
            rawBody = "今天的灯很暖。",
            nowEpochMs = TestFixtures.NOW,
        )
        store.saveUserLetters(listOf(letter))

        val reloaded = store.loadUserLetters().letters.first()
        val opened = LetterLifecycle.open(reloaded, TestFixtures.NOW + 1000)
        val exported = LetterLifecycle.markExported(opened, TestFixtures.NOW + 2000)
        store.saveUserLetters(listOf(exported))

        val final = store.loadUserLetters().letters.first()
        assertEquals(TestFixtures.NOW + 1000, final.openedAtEpochMs)
        assertEquals(TestFixtures.NOW + 2000, final.exportedAtEpochMs)
        assertEquals(1, LetterStatisticsCalculator.compute(listOf(final), TestFixtures.NOW + 3000).exportedCount)
    }
}
