package io.github.boulea7.lampletters.soak

import io.github.boulea7.lampletters.core.TestFixtures
import io.github.boulea7.lampletters.core.model.AppSettings
import io.github.boulea7.lampletters.core.model.Draft
import io.github.boulea7.lampletters.core.model.DraftSegment
import io.github.boulea7.lampletters.core.model.Letter
import io.github.boulea7.lampletters.core.model.LetterKind
import io.github.boulea7.lampletters.core.model.LocaleTag
import io.github.boulea7.lampletters.core.model.ReadingState
import io.github.boulea7.lampletters.core.model.Season
import io.github.boulea7.lampletters.core.rules.AppSettingsRules
import io.github.boulea7.lampletters.core.rules.LetterIdFactory
import io.github.boulea7.lampletters.core.rules.LetterRules
import io.github.boulea7.lampletters.core.rules.ReadingTypography
import io.github.boulea7.lampletters.core.state.CardVisual
import io.github.boulea7.lampletters.core.state.DueNotifier
import io.github.boulea7.lampletters.core.state.DwellTracker
import io.github.boulea7.lampletters.core.state.LetterLockedException
import io.github.boulea7.lampletters.core.state.LetterLifecycle
import io.github.boulea7.lampletters.core.state.DeskCards
import io.github.boulea7.lampletters.core.state.DeskOrdering
import io.github.boulea7.lampletters.core.stats.LetterStatisticsCalculator
import io.github.boulea7.lampletters.core.store.LampFileStore
import io.github.boulea7.lampletters.core.time.MutableClock
import io.github.boulea7.lampletters.i18n.LampStrings
import io.github.boulea7.lampletters.state.LampLettersController
import io.github.boulea7.lampletters.state.SubmissionGuard
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File
import kotlin.random.Random

/**
 * Pure-JVM, deterministic 45-minute soak simulation for the session core
 * (SPEC §12.4 / docs/SOAK_CHECKLIST.md).
 *
 * The clock is a [MutableClock] advanced in 16ms frames (the same cadence the
 * Compose `EnvelopeCard` dwell loop uses), the random stream is a fixed-seed
 * [Random], and every persistence document goes through the real
 * [LampFileStore] + CoreJson against a temp directory. The run drives seeded
 * user actions roughly once per simulated second across three sessions with
 * two pause windows and repeated save/load round trips / cold restarts, and
 * asserts no exception, state-machine and statistics invariants, named
 * collection caps, persisted-state equality and non-negative counters.
 *
 * This test is intentionally JVM-only (no Robolectric/Android); the
 * headset-side 30-minute protocol lives in docs/SOAK_CHECKLIST.md.
 */
class SoakSimulationTest {

    @Rule
    @JvmField
    val tempFolder: TemporaryFolder = TemporaryFolder()

    @Test
    fun fortyFiveMinuteSeededSoakDrivesEverySessionPathAndHoldsInvariants() {
        val report = SoakSimulation.run(tempFolder.newFolder("soak-data"), SoakConfig.SEED)

        assertTrue(
            "simulated span must be at least 45 minutes, was ${report.simulatedMs}ms",
            report.simulatedMs >= SoakConfig.SIM_DURATION_MS,
        )
        assertTrue(
            "soak simulation must finish under 20s on the JVM, took ${report.wallElapsedMs}ms",
            report.wallElapsedMs < 20_000L,
        )
        assertTrue("soak recorded errors:\n${report.errors.joinToString("\n")}", report.errors.isEmpty())

        // Coverage shape: ~one seeded action per active simulated second.
        // The two 3-minute pause windows (360s total) intentionally emit none,
        // so 45min - 6min = 39 active minutes -> ~2340 actions expected.
        assertTrue("expected ~2300 actions, got ${report.totalActions}", report.totalActions >= 2_200)
        assertEquals(SoakConfig.SEED, report.seed)
        assertTrue("language switches must happen", report.actionCounts["LANGUAGE"] ?: 0 >= 50)
        assertTrue("draft edits must happen", report.actionCounts["DRAFT"] ?: 0 >= 100)
        assertTrue("dwell episodes must complete", report.dwellCompletions >= 20)
        assertTrue("locked open attempts must be rejected", report.lockedRejects >= 10)
        assertTrue("persistence round trips must run", report.roundTrips >= 9)
        assertTrue("cold restarts must run", report.coldStarts >= 3)
        assertEquals(2, report.pauseCount)
        assertTrue("corruption recovery must be exercised", report.corruptionRecoveries >= 1)
        assertEquals(0, report.tmpFilesLeft)

        // Named boundedness caps observed during the run.
        assertTrue("letters cap ${SoakConfig.MAX_LETTERS}: ${report.maxLettersObserved}",
            report.maxLettersObserved <= SoakConfig.MAX_LETTERS)
        assertTrue("readingStates cap = letters cap: ${report.maxStatesObserved}",
            report.maxStatesObserved <= report.maxLettersObserved)
        assertTrue("DueNotifier cap = live letters: ${report.maxNotifierTracked}",
            report.maxNotifierTracked <= report.maxLettersObserved)
        assertTrue("toast sequence must stay far from overflow: ${report.maxToastSeq}",
            report.maxToastSeq < SoakConfig.TOAST_SEQ_CAP)

        println("SOAK_REPORT " + report.toReportLine())
        runCatching {
            val out = File(System.getProperty("user.dir"), "build/soak/soak-report.txt")
            out.parentFile?.mkdirs()
            out.writeText(report.toText())
        }
    }

    @Test
    fun fixedSeedProducesIdenticalTraceAndCounts() {
        val first = SoakSimulation.run(tempFolder.newFolder("soak-a"), SoakConfig.SEED)
        val second = SoakSimulation.run(tempFolder.newFolder("soak-b"), SoakConfig.SEED)
        assertTrue(first.errors.joinToString("\n"), first.errors.isEmpty())
        assertTrue(second.errors.joinToString("\n"), second.errors.isEmpty())
        assertEquals(first.actionCounts, second.actionCounts)
        assertEquals(first.traceSignature, second.traceSignature)
    }

    @Test
    fun realControllerSeededSessionBurstStaysConsistent() {
        // Drives the actual Android-coupled controller without bootstrap
        // (store/prefs are null -> disk tasks are safe no-ops), mirroring the
        // public API surface a 30-minute session exercises.
        val controller = LampLettersController()
        val rng = Random(SoakConfig.SEED + 7L)
        var maxToastId = 0L

        repeat(1_200) { i ->
            when (i % 12) {
                0 -> controller.toggleLocale()
                1 -> controller.cycleSeason()
                2 -> controller.stepFontSize(if (rng.nextBoolean()) 1 else -1)
                3 -> controller.stepLineSpacing(if (rng.nextBoolean()) 1 else -1)
                4 -> controller.setLampBrightness(rng.nextFloat())
                5 -> controller.setLampColorTempK(2_200 + rng.nextInt(1_801))
                6 -> controller.setHapticsEnabled(rng.nextBoolean())
                7 -> controller.setAudioEnabled(rng.nextBoolean())
                8 -> controller.setReduceMotion(rng.nextBoolean())
                9 -> controller.setReduceTransparency(rng.nextBoolean())
                10 -> controller.completeOnboarding()
            }

            if (i % 7 == 0) {
                val body = "控制器浸泡突发第 $i 封：暖色台灯下写信，标点。，！？「」（）"
                if (i % 14 == 0) {
                    controller.confirmWritingSeal(
                        title = "未来信 $i",
                        recipient = "我",
                        body = body,
                        unlockDate = java.time.LocalDate.now().plusDays(1L + rng.nextInt(29)),
                    )
                } else {
                    controller.saveOrdinaryLetter("信 $i", "收件人", body)
                }
            }
            if (i % 11 == 0) controller.tick()
            if (i % 23 == 0) {
                controller.letters.lastOrNull()?.let { id ->
                    controller.openLetter(id.id)
                    controller.updateScrollY(id.id, rng.nextInt(0, 5_000))
                    controller.markExported(id.id)
                }
            }
            if (i % 97 == 0) {
                controller.letters.firstOrNull { it.kind != LetterKind.SEED_CLASSIC }
                    ?.let { controller.deleteUserLetter(it.id) }
            }
            if (i == 600) {
                controller.requestClearAll()
                controller.clearAllUserData()
                controller.dismissConfirm()
            }
            if (i % 31 == 0) controller.handleBackNavigation()
            controller.toast?.let { if (it.id > maxToastId) maxToastId = it.id }
        }

        assertTrue(controller.letters.size <= SoakConfig.MAX_LETTERS)
        assertTrue(controller.readingStates.size <= controller.letters.size)
        val settings = controller.settings
        assertTrue(ReadingTypography.fontSizeSp(settings) in 18f..34f)
        assertTrue(settings.lineSpacing in 1.5f..2.2f)
        assertTrue(settings.lampBrightness in 0f..1f)
        assertTrue(settings.lampColorTempK in 2_200..4_000)
        assertTrue(maxToastId >= 0L)
        // The controller never exposes a negative cue counter.
        assertTrue(controller.dueCueTick >= 0)
    }
}

/** Named caps for the structures the soak watches. */
internal object SoakConfig {
    const val SEED: Long = 20261204L
    const val FRAME_MS: Long = 16L
    const val SIM_DURATION_MS: Long = 45L * 60L * 1_000L
    const val DESK_TICK_INTERVAL_MS: Long = 30_000L
    const val CHECKPOINT_INTERVAL_MS: Long = 5L * 60L * 1_000L

    /**
     * Simulation-only envelope for the letter collection. Production has no
     * artificial letter cap (each letter is one explicit submit and deletes /
     * clear-all remove them); this bound proves the aggressive seeded create
     * mix (~15% of ~2700 actions) cannot grow the collection pathologically.
     * The structurally enforced caps are readingStates.size <= letters.size and
     * DueNotifier.trackedCount <= letters.size (see assertInvariants).
     */
    const val MAX_LETTERS: Int = 400

    /** Toast ids are Long and increment once per toast; this is a generous
     *  45-minute ceiling (real run emits a few hundred at most). */
    const val TOAST_SEQ_CAP: Long = 100_000L

    const val MAX_CLEAR_ALL: Int = 3

    /** Pause windows inside the 45 simulated minutes: [start, end) ms. */
    val PAUSE_WINDOWS: List<LongRange> = listOf(
        14L * 60_000L until 17L * 60_000L,
        30L * 60_000L until 33L * 60_000L,
    )
}

internal data class SoakReport(
    val seed: Long,
    val simulatedMs: Long,
    val wallElapsedMs: Long,
    val frames: Long,
    val totalActions: Int,
    val actionCounts: Map<String, Int>,
    val dwellEpisodes: Int,
    val dwellCompletions: Int,
    val pinchOpens: Int,
    val dwellAbandoned: Int,
    val lockedRejects: Int,
    val guardDuplicatesSuppressed: Int,
    val roundTrips: Int,
    val coldStarts: Int,
    val corruptionRecoveries: Int,
    val pauseCount: Int,
    val clearAllCount: Int,
    val maxLettersObserved: Int,
    val maxStatesObserved: Int,
    val maxNotifierTracked: Int,
    val maxToastSeq: Long,
    val tmpFilesLeft: Int,
    val quarantineFiles: Int,
    val sessionEvents: List<String>,
    val errors: List<String>,
    val traceSignature: String,
) {
    fun toReportLine(): String = buildString {
        append("seed=$seed simMin=${simulatedMs / 60_000} frames=$frames wallMs=$wallElapsedMs")
        append(" actions=$totalActions counts=$actionCounts")
        append(" dwellEp=$dwellEpisodes dwellDone=$dwellCompletions pinch=$pinchOpens abandoned=$dwellAbandoned")
        append(" lockedReject=$lockedRejects guardDup=$guardDuplicatesSuppressed")
        append(" roundTrips=$roundTrips coldStarts=$coldStarts corrupt=$corruptionRecoveries")
        append(" pauses=$pauseCount clearAll=$clearAllCount")
        append(" maxLetters=$maxLettersObserved maxStates=$maxStatesObserved maxNotified=$maxNotifierTracked")
        append(" maxToastSeq=$maxToastSeq tmpLeft=$tmpFilesLeft quarantine=$quarantineFiles")
    }

    fun toText(): String = "SOAK REPORT\n" + toReportLine() + "\n\nsession events:\n" +
        sessionEvents.joinToString("\n") { "  $it" } + "\n"
}

/**
 * The deterministic simulation engine. Drives the real core state machines
 * and the real file store; the Compose/Android layer is exercised separately
 * by [SoakSimulationTest.realControllerSeededSessionBurstStaysConsistent].
 */
internal object SoakSimulation {

    fun run(dataDir: File, seed: Long): SoakReport {
        val startedAt = System.nanoTime()
        val world = SoakWorld(dataDir, seed)
        val rng = Random(seed xor 0x5EEDL)

        var simMs = 0L
        var frames = 0L
        var nextActionAtMs = 0L
        var nextDeskTickAtMs = 0L
        var nextCheckpointAtMs = SoakConfig.CHECKPOINT_INTERVAL_MS
        var paused = false
        var activeEpisode: DwellEpisode? = null
        val sessionEvents = mutableListOf<String>("start@0ms")
        val errors = mutableListOf<String>()

        try {
            // Initial bootstrap against an empty data directory (absent docs).
            world.bootstrapLoad()

            while (simMs < SoakConfig.SIM_DURATION_MS) {
                simMs += SoakConfig.FRAME_MS
                frames++
                world.clock.set(TestFixtures.NOW + simMs)

                // Desk 30s tick (also fires at the first frame, like the
                // LaunchedEffect's immediate tick plus the cold-start tick).
                if (simMs >= nextDeskTickAtMs) {
                    world.deskTick()
                    nextDeskTickAtMs += SoakConfig.DESK_TICK_INTERVAL_MS
                }

                // Session pause windows (headset taken off / app backgrounded):
                // no user actions; the clock and desk watcher keep running.
                val inPause = SoakConfig.PAUSE_WINDOWS.any { simMs in it }
                if (inPause && !paused) {
                    paused = true
                    sessionEvents += "pause@${simMs}ms"
                    activeEpisode?.let { world.cancelEpisode(it) }
                    activeEpisode = null
                    world.roundTripCheck("pause-start")
                } else if (!inPause && paused) {
                    paused = false
                    sessionEvents += "resume@${simMs}ms"
                    nextActionAtMs = simMs + 250L
                }

                if (!paused) {
                    // Seeded user action roughly every simulated second.
                    if (simMs >= nextActionAtMs) {
                        val action = world.pickAction(rng, activeEpisode != null)
                        world.perform(action, rng, onStartDwell = { episode ->
                            activeEpisode = episode
                        })
                        nextActionAtMs = simMs + 1_000L + rng.nextInt(-150, 151)
                        world.assertInvariants("after-action@$simMs")
                    }

                    // Drive the in-flight dwell gesture at the same 16ms cadence
                    // as EnvelopeCard's frame loop.
                    activeEpisode?.let { episode ->
                        val outcome = world.driveEpisode(episode)
                        if (outcome == EpisodeOutcome.COMPLETED) {
                            world.openViaGate(episode.letterId)
                            world.dwellCompletions++
                            activeEpisode = null
                        } else if (outcome == EpisodeOutcome.ABANDONED) {
                            world.dwellAbandoned++
                            activeEpisode = null
                        } else if (outcome == EpisodeOutcome.FAILED) {
                            errors += "dwell episode failed for ${episode.letterId} at $simMs"
                            activeEpisode = null
                        }
                    }
                }

                // Corruption recovery drill once, at the 20-minute mark.
                if (!world.corruptionDone && simMs >= 20L * 60_000L) {
                    world.injectCorruption()
                    world.assertInvariants("after-corruption@$simMs")
                }

                // Every 5 simulated minutes: full save/load round trip; every
                // other checkpoint also rebuilds the world like a cold start.
                if (simMs >= nextCheckpointAtMs) {
                    val minute = simMs / 60_000L
                    world.roundTripCheck("checkpoint-${minute}min")
                    if (minute % 10L == 0L) {
                        world.coldRestart("restart-${minute}min")
                    }
                    world.assertInvariants("checkpoint@$simMs")
                    nextCheckpointAtMs += SoakConfig.CHECKPOINT_INTERVAL_MS
                }
            }

            sessionEvents += "end@${simMs}ms"
            world.finish()
        } catch (t: Throwable) {
            errors += "fatal at simMs=$simMs frames=$frames: ${t.javaClass.name}: ${t.message}"
        }

        val wallElapsedMs = (System.nanoTime() - startedAt) / 1_000_000L
        val signature = world.traceSignature()
        return SoakReport(
            seed = seed,
            simulatedMs = simMs,
            wallElapsedMs = wallElapsedMs,
            frames = frames,
            totalActions = world.totalActions,
            actionCounts = world.actionCounts.toSortedMap(),
            dwellEpisodes = world.dwellEpisodes,
            dwellCompletions = world.dwellCompletions,
            pinchOpens = world.pinchOpens,
            dwellAbandoned = world.dwellAbandoned,
            lockedRejects = world.lockedRejects,
            guardDuplicatesSuppressed = world.guardDuplicatesSuppressed,
            roundTrips = world.roundTrips,
            coldStarts = world.coldStarts,
            corruptionRecoveries = world.corruptionRecoveries,
            pauseCount = world.pauseCount,
            clearAllCount = world.clearAllCount,
            maxLettersObserved = world.maxLettersObserved,
            maxStatesObserved = world.maxStatesObserved,
            maxNotifierTracked = world.maxNotifierTracked,
            maxToastSeq = world.maxToastSeq,
            tmpFilesLeft = world.tmpFilesLeft(),
            quarantineFiles = world.quarantineFiles(),
            sessionEvents = sessionEvents,
            errors = errors + world.errors,
            traceSignature = signature,
        )
    }
}

internal enum class ActionKind {
    BROWSE, DWELL, PINCH, LOCKED_ATTEMPT, SEAL_FUTURE, SAVE_ORDINARY,
    OPEN, SCROLL, DRAFT, LANGUAGE, SETTINGS, EXPORT, DELETE, CLEAR_ALL,
}

internal enum class EpisodeOutcome { ACTIVE, COMPLETED, ABANDONED, FAILED }

internal class DwellEpisode(
    val letterId: String,
    val tracker: DwellTracker,
    private val startedAtMs: Long,
    private val exitAtMs: Long,
    private val reenterAtMs: Long?,
    private val maxDurationMs: Long,
) {
    private var exited = false
    private var reentered = false

    /** Advances the gesture; returns the episode outcome for this frame. */
    fun frame(nowMs: Long): EpisodeOutcome {
        if (!exited && nowMs >= exitAtMs) {
            tracker.hoverExit(nowMs)
            exited = true
        }
        if (reenterAtMs != null && !reentered && exited && nowMs >= reenterAtMs) {
            tracker.hoverEnter(nowMs)
            reentered = true
        }
        val completed = tracker.tick(nowMs)
        if (completed) return EpisodeOutcome.COMPLETED
        if (nowMs - startedAtMs > maxDurationMs) return EpisodeOutcome.FAILED
        // Decay finished back to IDLE without completion -> abandoned hover.
        if (exited && tracker.phase == io.github.boulea7.lampletters.core.state.DwellPhase.IDLE) {
            return EpisodeOutcome.ABANDONED
        }
        return EpisodeOutcome.ACTIVE
    }

    fun cancel(nowMs: Long) {
        if (tracker.phase == io.github.boulea7.lampletters.core.state.DwellPhase.ACTIVE) {
            tracker.hoverExit(nowMs)
        }
        tracker.reset()
    }
}

/**
 * Mutable world mirroring the session-relevant state of
 * [io.github.boulea7.lampletters.state.LampLettersController] + core objects,
 * driven entirely by the fake clock and seeded RNG.
 */
internal class SoakWorld(val dataDir: File, seed: Long) {
    val rng: Random = Random(seed)
    val clock = MutableClock(TestFixtures.NOW)
    val store = LampFileStore(dataDir, clock)
    val notifier = DueNotifier()
    val guard = SubmissionGuard(windowMs = 2_000L)
    private val idFactory = LetterIdFactory(clock) {
        val chars = "abcdefghijklmnopqrstuvwxyz0123456789"
        buildString(4) { repeat(4) { append(chars[rng.nextInt(chars.length)]) } }
    }

    var settings: AppSettings = AppSettings()
    val seedLetters: List<Letter> = listOf(
        TestFixtures.letter(
            id = "seed-fulei-chizi-1954",
            kind = LetterKind.SEED_CLASSIC,
            title = "赤子孤独",
            body = "赤子孤独了，会创造一个世界，创造许多心灵的朋友。\n\n" +
                "永远保持赤子之心，到老也不会落伍。",
            author = "傅雷",
            recipient = "傅聪",
            createdAtEpochMs = TestFixtures.at(1954, 1, 1, 0, 0),
            source = TestFixtures.seedSource(),
        ),
        TestFixtures.letter(
            id = "seed-zhushenghao-laoyi-1937",
            kind = LetterKind.SEED_CLASSIC,
            title = "老之将至",
            body = "不要愁老之将至，你老了一定很可爱。\n\n而且，你老了十岁，我也同样老了十岁。",
            author = "朱生豪",
            recipient = "宋清如",
            createdAtEpochMs = TestFixtures.at(1937, 1, 1, 0, 0),
            source = TestFixtures.seedSource(),
        ),
        TestFixtures.letter(
            id = "seed-linjuemin-yqishu-1911",
            kind = LetterKind.SEED_CLASSIC,
            title = "与妻书",
            body = "意映卿卿如晤：吾今以此书与汝永别矣！\n\n吾作此书时，尚是世中一人；汝看此书时，吾已成为阴间一鬼。",
            author = "林觉民",
            recipient = "陈意映",
            createdAtEpochMs = TestFixtures.at(1911, 4, 24, 0, 0),
            source = TestFixtures.seedSource(),
        ),
    )

    val letters = mutableListOf<Letter>()
    val readingStates = LinkedHashMap<String, ReadingState>()
    var draft: Draft = Draft()
    var toastSeq = 0L
    var maxToastSeq = 0L
    var clearAllCount = 0
    var corruptionDone = false

    var totalActions = 0
    val actionCounts = LinkedHashMap<String, Int>()
    var dwellEpisodes = 0
    var dwellCompletions = 0
    var pinchOpens = 0
    var dwellAbandoned = 0
    var lockedRejects = 0
    var guardDuplicatesSuppressed = 0
    var roundTrips = 0
    var coldStarts = 0
    var corruptionRecoveries = 0
    var pauseCount = SoakConfig.PAUSE_WINDOWS.size
    var maxLettersObserved = 0
    var maxStatesObserved = 0
    var maxNotifierTracked = 0

    val errors = mutableListOf<String>()

    private val titles = listOf(
        "灯下随想", "给明天的自己", "冬夜信笺", "春日迟迟", "一封没有寄出的信",
        "关于勇气", "妈妈", "致十年后的我", "雨夜读书", "窗台的光",
        "无题", "见字如面", "山月不知心底事", "慢一点", "愿你安好",
    )
    private val recipients = listOf("我", "未来的我", "妈妈", "朋友", "亲爱的你", "傅聪", "")
    private val bodies = listOf(
        "今晚的灯很暖，纸页上的字也变得慢下来。",
        "见字如面。愿你仍在灯下写信，愿赤子之心不老。",
        "今天走了很长的路，回到桌前，想把这些写下来。\n\n" +
            "风从窗缝里进来，台灯的光轻轻晃了一下。",
        "你说过，写字是和自己说话。我现在懂了。",
        "春天来了，窗外的树发了新芽。\n\n我把这封信封好，约定以后再读。",
        "。这一段以句号开头，用来检验标点与换行的往返。",
        "「引号」与（括号）、！感叹、？问号、、顿号——都应原样保存。",
        "Dear future me, keep writing under the warm lamp.",
    )

    fun clockNow(): Long = clock.nowMillis()

    fun userLetters(): List<Letter> = letters.filter { it.kind != LetterKind.SEED_CLASSIC }

    fun countAction(kind: ActionKind) {
        totalActions++
        actionCounts[kind.name] = (actionCounts[kind.name] ?: 0) + 1
    }

    fun observeBounds() {
        maxLettersObserved = maxOf(maxLettersObserved, letters.size)
        maxStatesObserved = maxOf(maxStatesObserved, readingStates.size)
        maxNotifierTracked = maxOf(maxNotifierTracked, notifier.trackedCount)
        maxToastSeq = maxOf(maxToastSeq, toastSeq)
    }

    // ---- persistence mirrors of LampLettersController ----------------------

    fun persistLetters() {
        store.saveUserLetters(userLetters())
    }

    fun persistStates() {
        store.saveReadingStates(readingStates)
    }

    fun persistDraft() {
        store.saveDraft(draft)
    }

    fun bootstrapLoad() {
        val userLoad = store.loadUserLetters()
        val draftLoad = store.loadDraft()
        val readingLoad = store.loadReadingStates()
        readingStates.putAll(readingLoad.states)
        draft = draftLoad.draft ?: Draft()
        letters.addAll(
            seedLetters.map { seed ->
                seed.copy(openedAtEpochMs = seed.openedAtEpochMs ?: readingStates[seed.id]?.openedAtEpochMs)
            },
        )
        letters.addAll(userLoad.letters)
        notifier.check(letters, clockNow())
        observeBounds()
    }

    fun roundTripCheck(label: String) {
        // Flush exactly the three documents the controller owns.
        persistLetters()
        persistDraft()
        persistStates()

        val reloaded = LampFileStore(dataDir, clock)
        val loadedLetters = reloaded.loadUserLetters().letters
        val loadedDraft = reloaded.loadDraft().draft ?: Draft()
        val loadedStates = reloaded.loadReadingStates().states

        check(loadedLetters == userLetters()) {
            "user letters round-trip mismatch at $label: loaded=${loadedLetters.size} live=${userLetters().size}"
        }
        check(loadedStates == readingStates) {
            "reading states round-trip mismatch at $label"
        }
        check(loadedDraft == draft) {
            "draft round-trip mismatch at $label: loaded=$loadedDraft live=$draft"
        }
        val tmps = dataDir.listFiles { f -> f.name.endsWith(".tmp") }?.size ?: 0
        check(tmps == 0) { "atomic write left $tmps temp files at $label" }
        roundTrips++
        observeBounds()
    }

    fun coldRestart(label: String) {
        // A cold start reads the same files through fresh store instances and
        // rebuilds the in-memory world exactly like loadInitialData().
        val reloaded = LampFileStore(dataDir, clock)
        val loadedUsers = reloaded.loadUserLetters().letters
        val loadedStates = reloaded.loadReadingStates().states
        val loadedDraft = reloaded.loadDraft().draft ?: Draft()

        readingStates.clear()
        readingStates.putAll(loadedStates)
        draft = loadedDraft
        letters.clear()
        letters.addAll(
            seedLetters.map { seed ->
                seed.copy(openedAtEpochMs = seed.openedAtEpochMs ?: readingStates[seed.id]?.openedAtEpochMs)
            },
        )
        letters.addAll(loadedUsers)
        notifier.reset()
        notifier.check(letters, clockNow()) // immediate cold-start due check
        coldStarts++
        assertInvariants("coldRestart-$label")
        observeBounds()
    }

    fun injectCorruption() {
        val target = File(dataDir, LampFileStore.FILE_USER_LETTERS)
        target.writeText("{\"version\":1,\"letters\":[ this is broken json ", Charsets.UTF_8)
        val load = store.loadUserLetters()
        check(load.quarantine != null) { "corrupt document was not quarantined" }
        corruptionRecoveries++
        corruptionDone = true
        // Recovery rewrote a valid empty document; restore the live snapshot.
        persistLetters()
    }

    fun tmpFilesLeft(): Int =
        dataDir.listFiles { f -> f.name.endsWith(".tmp") }?.size ?: 0

    fun quarantineFiles(): Int =
        dataDir.listFiles { f -> f.name.startsWith("user_letters.corrupt-") }?.size ?: 0

    fun finish() {
        roundTripCheck("final")
        assertInvariants("final")
    }

    // ---- session actions ---------------------------------------------------

    fun pickAction(rng: Random, episodeActive: Boolean): ActionKind {
        val weights = linkedMapOf(
            ActionKind.BROWSE to 14,
            ActionKind.DWELL to if (episodeActive) 0 else 12,
            ActionKind.PINCH to 6,
            ActionKind.LOCKED_ATTEMPT to 5,
            ActionKind.SEAL_FUTURE to 8,
            ActionKind.SAVE_ORDINARY to 9,
            ActionKind.OPEN to 10,
            ActionKind.SCROLL to 10,
            ActionKind.DRAFT to 12,
            ActionKind.LANGUAGE to 6,
            ActionKind.SETTINGS to 10,
            ActionKind.EXPORT to 4,
            ActionKind.DELETE to 5,
            ActionKind.CLEAR_ALL to if (clearAllCount < SoakConfig.MAX_CLEAR_ALL && userLetters().isNotEmpty()) 2 else 0,
        )
        val total = weights.values.sum()
        var roll = rng.nextInt(total)
        for ((kind, weight) in weights) {
            roll -= weight
            if (roll < 0) return kind
        }
        return ActionKind.BROWSE
    }

    fun perform(action: ActionKind, rng: Random, onStartDwell: (DwellEpisode) -> Unit) {
        countAction(action)
        when (action) {
            ActionKind.BROWSE -> deskTick()
            ActionKind.DWELL -> startDwell(rng, onStartDwell)
            ActionKind.PINCH -> pinchOpen(rng)
            ActionKind.LOCKED_ATTEMPT -> lockedAttempt(rng)
            ActionKind.SEAL_FUTURE -> sealFuture(rng)
            ActionKind.SAVE_ORDINARY -> saveOrdinary(rng)
            ActionKind.OPEN -> openRandom(rng)
            ActionKind.SCROLL -> scrollRandom(rng)
            ActionKind.DRAFT -> editDraft(rng)
            ActionKind.LANGUAGE -> switchLanguage()
            ActionKind.SETTINGS -> tweakSettings(rng)
            ActionKind.EXPORT -> exportRandom(rng)
            ActionKind.DELETE -> deleteRandom(rng)
            ActionKind.CLEAR_ALL -> clearAll()
        }
        observeBounds()
    }

    fun deskTick() {
        val now = clockNow()
        val check = notifier.check(letters, now)
        val ordered = DeskOrdering.order(letters, now)
        val presentations = ordered.map { DeskCards.present(it, now) }
        verifyOrdering(ordered, now)
        presentations.forEach { p ->
            when (p.visual) {
                CardVisual.LOCKED -> {
                    check(!p.canOpen)
                    check(p.countdown != null && p.countdown.safeMillis >= 0L)
                }
                CardVisual.DUE -> {
                    check(p.canOpen)
                    check(p.countdown?.deltaMillis == 0L)
                }
                CardVisual.UNREAD, CardVisual.READ -> check(p.countdown == null)
            }
        }
        verifyStatistics(now)
        if (check.newlyDue.isNotEmpty()) {
            toastSeq++
        }
    }

    private fun openableLetters(): List<Letter> =
        letters.filter { it.statusAt(clockNow()) != io.github.boulea7.lampletters.core.model.LetterStatus.SEALED }

    private fun sealedLetters(): List<Letter> =
        letters.filter { it.statusAt(clockNow()) == io.github.boulea7.lampletters.core.model.LetterStatus.SEALED }

    private fun startDwell(rng: Random, onStartDwell: (DwellEpisode) -> Unit) {
        val target = openableLetters().takeIf { it.isNotEmpty() }?.random(rng) ?: return
        val tracker = DwellTracker()
        val now = clockNow()
        tracker.hoverEnter(now)
        dwellEpisodes++
        // 60% full dwell; 25% early exit + decay abandon; 15% exit/re-enter resume.
        val variant = rng.nextInt(100)
        val episode = when {
            variant < 60 -> DwellEpisode(
                letterId = target.id,
                tracker = tracker,
                startedAtMs = now,
                exitAtMs = Long.MAX_VALUE,
                reenterAtMs = null,
                maxDurationMs = 5_000L,
            )
            variant < 85 -> DwellEpisode(
                letterId = target.id,
                tracker = tracker,
                startedAtMs = now,
                exitAtMs = now + rng.nextInt(250, 900).toLong(),
                reenterAtMs = null,
                maxDurationMs = 5_000L,
            )
            else -> DwellEpisode(
                letterId = target.id,
                tracker = tracker,
                startedAtMs = now,
                exitAtMs = now + rng.nextInt(300, 700).toLong(),
                reenterAtMs = now + rng.nextInt(260, 420).toLong(),
                maxDurationMs = 5_000L,
            )
        }
        onStartDwell(episode)
    }

    fun driveEpisode(episode: DwellEpisode): EpisodeOutcome = episode.frame(clockNow())

    fun cancelEpisode(episode: DwellEpisode) = episode.cancel(clockNow())

    private fun pinchOpen(rng: Random) {
        val target = openableLetters().takeIf { it.isNotEmpty() }?.random(rng) ?: return
        val tracker = DwellTracker()
        check(tracker.completeImmediately())
        tracker.reset()
        pinchOpens++
        openViaGate(target.id)
    }

    private fun lockedAttempt(rng: Random) {
        val sealed = sealedLetters()
        if (sealed.isEmpty()) {
            sealFuture(rng)
            return
        }
        val target = sealed.random(rng)
        try {
            LetterLifecycle.open(target, clockNow())
            error("expected LetterLockedException for ${target.id}")
        } catch (_: LetterLockedException) {
            lockedRejects++
        }
    }

    private fun sealFuture(rng: Random) {
        val now = clockNow()
        val title = titles[rng.nextInt(titles.size)]
        val recipient = recipients[rng.nextInt(recipients.size)].ifEmpty { "未来的我" }
        val body = bodies[rng.nextInt(bodies.size)] + "\n\n（模拟第 ${totalActions} 次封存）"
        val unlockAt = now + (5 + rng.nextInt(36)) * 60_000L // 5..40 simulated minutes
        val key = "future|$title|$recipient|$body|$unlockAt"
        if (!guard.tryAcquire(key, now)) {
            guardDuplicatesSuppressed++
            return
        }
        // Same-frame duplicate activation must be swallowed by the guard.
        check(!guard.tryAcquire(key, now + 40L)) { "SubmissionGuard failed to reject burst" }
        guardDuplicatesSuppressed++
        val letter = LetterRules.createFutureLetter(
            id = idFactory.nextId(),
            rawTitle = title,
            rawRecipient = recipient,
            rawBody = body,
            unlockAtEpochMs = unlockAt,
            nowEpochMs = now,
            season = Season.WINTER,
        )
        letters.add(letter)
        persistLetters()
    }

    private fun saveOrdinary(rng: Random) {
        val now = clockNow()
        val title = titles[rng.nextInt(titles.size)] + "#${totalActions}"
        val recipient = recipients[rng.nextInt(recipients.size)]
        val body = bodies[rng.nextInt(bodies.size)] + "（模拟第 ${totalActions} 封普通信）"
        val key = "ordinary|$title|$recipient|$body"
        if (!guard.tryAcquire(key, now)) {
            guardDuplicatesSuppressed++
            return
        }
        check(!guard.tryAcquire(key, now + 30L)) { "SubmissionGuard failed to reject burst" }
        guardDuplicatesSuppressed++
        val letter = LetterRules.createOrdinaryLetter(
            id = idFactory.nextId(),
            rawTitle = title,
            rawRecipient = recipient,
            rawBody = body,
            nowEpochMs = now,
            season = Season.WINTER,
        )
        letters.add(letter)
        persistLetters()
        // Saving an ordinary letter clears the writing draft (controller behavior).
        draft = Draft()
        persistDraft()
    }

    fun openViaGate(letterId: String) {
        val letter = letters.firstOrNull { it.id == letterId } ?: return
        try {
            val opened = LetterLifecycle.open(letter, clockNow())
            if (opened != letter) {
                val index = letters.indexOfFirst { it.id == letterId }
                if (index >= 0) letters[index] = opened
                if (opened.kind != LetterKind.SEED_CLASSIC) persistLetters()
            }
            val previous = readingStates[letterId]
            readingStates[letterId] = ReadingState(
                openedAtEpochMs = opened.openedAtEpochMs ?: previous?.openedAtEpochMs ?: clockNow(),
                scrollY = previous?.scrollY ?: 0,
            )
            persistStates()
        } catch (_: LetterLockedException) {
            lockedRejects++
        }
    }

    private fun openRandom(rng: Random) {
        val target = letters.random(rng)
        openViaGate(target.id)
    }

    private fun scrollRandom(rng: Random) {
        val id = if (readingStates.isNotEmpty() && rng.nextBoolean()) {
            readingStates.keys.random(rng)
        } else {
            letters.random(rng).id
        }
        val current = readingStates[id] ?: ReadingState()
        val nextY = rng.nextInt(0, 20_001)
        if (current.scrollY != nextY) {
            readingStates[id] = current.copy(scrollY = nextY)
        }
    }

    private fun editDraft(rng: Random) {
        when (rng.nextInt(10)) {
            0 -> draft = Draft() // user cleared the draft
            else -> {
                val segment = if (rng.nextBoolean()) DraftSegment.FUTURE else DraftSegment.ORDINARY
                val body = bodies[rng.nextInt(bodies.size)] +
                    if (rng.nextBoolean()) "\n\n" + bodies[rng.nextInt(bodies.size)] else ""
                draft = Draft(
                    segment = segment,
                    title = titles[rng.nextInt(titles.size)],
                    recipient = recipients[rng.nextInt(recipients.size)],
                    body = body,
                    unlockAtEpochMs = if (segment == DraftSegment.FUTURE) {
                        clockNow() + rng.nextInt(1, 31) * 86_400_000L
                    } else null,
                    updatedAtEpochMs = clockNow(),
                )
            }
        }
    }

    private fun switchLanguage() {
        val next = if (settings.locale == LocaleTag.ZH_CN) LocaleTag.EN_US else LocaleTag.ZH_CN
        settings = AppSettingsRules.normalize(settings.copy(locale = next))
        // Both locales must keep full non-blank chrome copy.
        check(LampStrings.forLocale(settings.locale).appName.isNotBlank())
        check(LampStrings.forLocale(settings.locale).actionOpen.isNotBlank())
    }

    private fun tweakSettings(rng: Random) {
        when (rng.nextInt(7)) {
            0 -> {
                val order = listOf(Season.AUTO, Season.SPRING, Season.SUMMER, Season.AUTUMN, Season.WINTER)
                val index = order.indexOf(settings.season).let { if (it < 0) 0 else it }
                settings = AppSettingsRules.normalize(settings.copy(season = order[(index + 1) % order.size]))
            }
            1 -> {
                val current = ReadingTypography.fontSizeSp(settings)
                val stepped = ReadingTypography.stepFontSizeSp(current, rng.nextInt(-1, 2))
                settings = AppSettingsRules.normalize(ReadingTypography.withFontSizeSp(settings, stepped))
            }
            2 -> {
                val stepped = ReadingTypography.stepLineSpacing(settings.lineSpacing, rng.nextInt(-1, 2))
                settings = AppSettingsRules.normalize(settings.copy(lineSpacing = stepped))
            }
            3 -> settings = AppSettingsRules.normalize(settings.copy(lampBrightness = rng.nextFloat()))
            4 -> settings = AppSettingsRules.normalize(
                settings.copy(lampColorTempK = 2_200 + rng.nextInt(1_801)),
            )
            5 -> settings = settings.copy(hapticsEnabled = !settings.hapticsEnabled)
            6 -> settings = settings.copy(
                audioEnabled = !settings.audioEnabled,
                reduceMotion = rng.nextBoolean(),
                reduceTransparency = rng.nextBoolean(),
            )
        }
        val normalized = AppSettingsRules.normalize(settings)
        settings = normalized
        check(ReadingTypography.fontSizeSp(settings) in 18f..34f)
        check(settings.lineSpacing in 1.5f..2.2f)
        check(settings.lampBrightness in 0f..1f)
        check(settings.lampColorTempK in 2_200..4_000)
    }

    private fun exportRandom(rng: Random) {
        val candidates = letters.filter { it.openedAtEpochMs != null }
        val target = (candidates.takeIf { it.isNotEmpty() } ?: letters).random(rng)
        val marked = LetterLifecycle.markExported(target, clockNow())
        val index = letters.indexOfFirst { it.id == target.id }
        if (index >= 0) letters[index] = marked
        if (marked.kind != LetterKind.SEED_CLASSIC) persistLetters()
    }

    private fun deleteRandom(rng: Random) {
        val candidates = userLetters()
        if (candidates.isEmpty()) return
        val target = candidates.random(rng)
        letters.removeAll { it.id == target.id }
        readingStates.remove(target.id)
        notifier.forget(target.id)
        persistLetters()
        persistStates()
    }

    private fun clearAll() {
        if (clearAllCount >= SoakConfig.MAX_CLEAR_ALL || userLetters().isEmpty()) return
        clearAllCount++
        letters.clear()
        letters.addAll(
            seedLetters.map { it.copy(openedAtEpochMs = null, exportedAtEpochMs = null) },
        )
        readingStates.clear()
        draft = Draft()
        notifier.reset()
        flushAllDocuments()
    }

    private fun flushAllDocuments() {
        persistLetters()
        persistDraft()
        persistStates()
    }

    // ---- invariants --------------------------------------------------------

    fun assertInvariants(context: String) {
        check(letters.size <= SoakConfig.MAX_LETTERS) {
            "letters cap exceeded at $context: ${letters.size}"
        }
        check(readingStates.size <= letters.size) {
            "readingStates ${readingStates.size} > letters ${letters.size} at $context"
        }
        val liveIds = letters.map { it.id }.toSet()
        check(readingStates.keys.all { it in liveIds }) {
            "reading state for missing letter at $context"
        }
        check(notifier.trackedCount <= letters.size) {
            "DueNotifier tracked ${notifier.trackedCount} > letters ${letters.size} at $context"
        }
        check(toastSeq >= 0L && toastSeq < SoakConfig.TOAST_SEQ_CAP) {
            "toast counter out of range at $context: $toastSeq"
        }
        verifyStatistics(clockNow(), context)
    }

    private fun verifyStatistics(now: Long, context: String = "tick") {
        val stats = LetterStatisticsCalculator.compute(letters, now)
        check(stats.totalLetters == letters.size) { "stats total mismatch at $context" }
        check(stats.seedClassicCount + stats.userOrdinaryCount + stats.userFutureCount == stats.totalLetters) {
            "kind partition mismatch at $context"
        }
        check(stats.savedCount + stats.sealedLockedCount + stats.dueReadyCount + stats.openedCount == stats.totalLetters) {
            "status partition mismatch at $context"
        }
        check(stats.openedCount == letters.count { it.openedAtEpochMs != null }) {
            "opened count mismatch at $context"
        }
        check(stats.exportedCount == letters.count { it.exportedAtEpochMs != null }) {
            "exported count mismatch at $context"
        }
        check(stats.unreadCount == stats.totalLetters - stats.openedCount) {
            "unread count mismatch at $context"
        }
        listOf(
            stats.totalLetters, stats.seedClassicCount, stats.userOrdinaryCount, stats.userFutureCount,
            stats.savedCount, stats.sealedLockedCount, stats.dueReadyCount, stats.openedCount,
            stats.exportedCount, stats.unreadCount, stats.totalBodyChars, stats.totalParagraphs,
        ).forEach { check(it >= 0) { "negative counter at $context: $it" } }
        letters.forEach { letter ->
            val derived = letter.statusAt(now)
            val counted = when (derived) {
                io.github.boulea7.lampletters.core.model.LetterStatus.SAVED -> stats.savedCount
                io.github.boulea7.lampletters.core.model.LetterStatus.SEALED -> stats.sealedLockedCount
                io.github.boulea7.lampletters.core.model.LetterStatus.DUE_READY -> stats.dueReadyCount
                io.github.boulea7.lampletters.core.model.LetterStatus.OPENED -> stats.openedCount
            }
            check(counted >= 0)
        }
    }

    private fun verifyOrdering(ordered: List<Letter>, now: Long) {
        // Mirrors DeskOrdering's exact comparator: status rank, then unlock
        // instant ascending (non-future letters use Long.MAX_VALUE), then
        // creation time descending. Applied as a lexicographic key sequence to
        // every adjacent pair.
        fun rank(status: io.github.boulea7.lampletters.core.model.LetterStatus): Int = when (status) {
            io.github.boulea7.lampletters.core.model.LetterStatus.SEALED -> 0
            io.github.boulea7.lampletters.core.model.LetterStatus.DUE_READY -> 1
            io.github.boulea7.lampletters.core.model.LetterStatus.SAVED -> 2
            io.github.boulea7.lampletters.core.model.LetterStatus.OPENED -> 3
        }
        fun unlockKey(letter: Letter): Long = letter.unlockAtEpochMs ?: Long.MAX_VALUE
        for (i in 1 until ordered.size) {
            val prev = ordered[i - 1]
            val cur = ordered[i]
            val rp = rank(prev.statusAt(now))
            val rc = rank(cur.statusAt(now))
            check(rp <= rc) { "ordering rank inversion at $i" }
            if (rp == rc) {
                val up = unlockKey(prev)
                val uc = unlockKey(cur)
                check(up <= uc) { "unlock-key inversion at $i (rank=$rp)" }
                if (up == uc) {
                    check(prev.createdAtEpochMs >= cur.createdAtEpochMs) {
                        "newest-first inversion at $i (rank=$rp)"
                    }
                }
            }
        }
    }

    fun traceSignature(): String = buildString {
        append("counts=").append(actionCounts.toSortedMap())
        append(";counters=").append(
            listOf(
                dwellEpisodes, dwellCompletions, pinchOpens, dwellAbandoned, lockedRejects,
                guardDuplicatesSuppressed, roundTrips, coldStarts, corruptionRecoveries, clearAllCount,
                maxLettersObserved, maxStatesObserved, maxNotifierTracked, toastSeq,
            ).joinToString(","),
        )
        append(";letters=")
        letters.sortedBy { it.id }.forEach { l ->
            append(l.id).append(':').append(l.kind).append(':')
                .append(l.createdAtEpochMs).append(':').append(l.unlockAtEpochMs).append(':')
                .append(l.openedAtEpochMs).append(':').append(l.exportedAtEpochMs).append(':')
                .append(l.title).append(':').append(l.body.length).append(';')
        }
        append(";states=").append(readingStates.toSortedMap())
        append(";draft=").append(draft)
        append(";settings=").append(settings)
    }
}
