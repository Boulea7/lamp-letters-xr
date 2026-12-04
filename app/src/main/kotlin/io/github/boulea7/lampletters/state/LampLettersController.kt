package io.github.boulea7.lampletters.state

import android.app.Application
import android.content.Context
import android.util.Log
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import io.github.boulea7.lampletters.core.model.AppSettings
import io.github.boulea7.lampletters.core.model.Draft
import io.github.boulea7.lampletters.core.model.DraftSegment
import io.github.boulea7.lampletters.core.model.Letter
import io.github.boulea7.lampletters.core.model.LetterKind
import io.github.boulea7.lampletters.core.model.LetterStatus
import io.github.boulea7.lampletters.core.model.LocaleTag
import io.github.boulea7.lampletters.core.model.ReadingState
import io.github.boulea7.lampletters.core.model.Season
import io.github.boulea7.lampletters.core.rules.AppSettingsRules
import io.github.boulea7.lampletters.core.rules.LetterIdFactory
import io.github.boulea7.lampletters.core.rules.LetterIssue
import io.github.boulea7.lampletters.core.rules.LetterRules
import io.github.boulea7.lampletters.core.rules.ReadingTypography
import io.github.boulea7.lampletters.core.state.CardPresentation
import io.github.boulea7.lampletters.core.state.DueNotifier
import io.github.boulea7.lampletters.core.state.DeskCards
import io.github.boulea7.lampletters.core.state.DeskOrdering
import io.github.boulea7.lampletters.core.state.LetterLifecycle
import io.github.boulea7.lampletters.core.store.LampFileStore
import io.github.boulea7.lampletters.core.time.LocalDates
import io.github.boulea7.lampletters.core.time.SeasonCalendar
import io.github.boulea7.lampletters.core.time.SystemClock
import io.github.boulea7.lampletters.data.SeedLetters
import io.github.boulea7.lampletters.data.SettingsPrefsAdapter
import io.github.boulea7.lampletters.i18n.LampCopy
import io.github.boulea7.lampletters.i18n.LampStrings
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.asCoroutineDispatcher
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.time.LocalDate
import java.time.ZoneId
import java.util.concurrent.Executors

/** Which in-main-window side panel is shown (native PICO [Subwindow]). */
sealed interface SubwindowState {
    data object Closed : SubwindowState
    data object Settings : SubwindowState
    data class LockedInfo(val letterId: String) : SubwindowState
}

/** Modal confirmation hosted by the main desk window. */
sealed interface ConfirmDialogState {
    data object ClearAll : ConfirmDialogState
    data class DeleteLetter(val letterId: String) : ConfirmDialogState
}

/** A transient snackbar message requested by any controller action; the main
 *  window hosts the SnackbarHost and observes [LampToast.id]. */
data class LampToast(val id: Long, val message: String)

/** Result of the centralized open gate (every input path goes through it). */
sealed interface OpenLetterResult {
    data class Opened(val letter: Letter) : OpenLetterResult
    data class Locked(val letterId: String) : OpenLetterResult
    data object NotFound : OpenLetterResult
}

/**
 * Process-wide shared state controller for 灯下回信.
 *
 * One singleton backs the main desk `DefaultWindowContainer`, the independent
 * `LetterReaderWindow` and `WritingDeskWindow` containers and the settings /
 * locked-info Subwindows (same process, same Application — SPEC §5). It holds
 * Compose state only for the in-memory model; all disk access goes through
 * [LampFileStore] on background coroutines with atomic writes and corruption
 * quarantine. No Activity/Context reference is retained beyond the application
 * context.
 */
class LampLettersController {

    // ---- Compose-observable state ----------------------------------------
    var settings by mutableStateOf(AppSettings())
        private set

    /** Full collection: three read-only seed classics + persisted user letters. */
    var letters by mutableStateOf<List<Letter>>(emptyList())
        private set

    var readingStates by mutableStateOf<Map<String, ReadingState>>(emptyMap())
        private set

    var draft by mutableStateOf(Draft())
        private set

    var ready by mutableStateOf(false)
        private set

    /** Non-fatal load/recovery notice shown as an error banner on the desk. */
    var loadNotice by mutableStateOf<String?>(null)
        private set

    fun dismissLoadNotice() {
        loadNotice = null
    }

    /** Wall-clock mirror advanced by the desk 30s tick so countdowns recompose. */
    var nowMs by mutableLongStateOf(System.currentTimeMillis())
        private set

    var subwindow by mutableStateOf<SubwindowState>(SubwindowState.Closed)
        private set

    var settingsAboutOpen by mutableStateOf(false)
        private set

    var onboardingVisible by mutableStateOf(false)
        private set

    var confirmDialog by mutableStateOf<ConfirmDialogState?>(null)
        private set

    /**
     * The WritingDesk window's local seal-confirmation is lifted to the
     * controller so the Activity back route can dismiss it (the dialog is
     * component state in the writing window otherwise). It is independent of
     * the main-window [confirmDialog]: SPEC §5 keeps all three windows alive
     * and interactive at once.
     */
    var writingSealConfirm by mutableStateOf(false)
        private set

    var toast by mutableStateOf<LampToast?>(null)
        private set

    /** Non-fatal persistence failure banner (write/rename/delete IO error). */
    var storageError by mutableStateOf<String?>(null)
        private set

    fun dismissStorageError() {
        storageError = null
    }

    /** Letter currently shown in the reader window (set before opening it). */
    var readingLetterId by mutableStateOf<String?>(null)
        private set

    /**
     * Roadshow/demo-only in-memory ids of future letters whose time lock is
     * simulated as due. Never persisted; process restart restores the real lock
     * (SPEC §12.2 debug entry). unlockAt/body are never mutated.
     */
    var previewDueIds by mutableStateOf<Set<String>>(emptySet())
        private set

    /** Incremented whenever a future letter becomes newly due; the main screen
     *  plays the soft due cue when this changes. */
    var dueCueTick by mutableIntStateOf(0)
        private set

    val copy: LampCopy get() = LampStrings.forLocale(settings.locale)

    // ---- Infrastructure (initialized in bootstrap) ------------------------
    private var appContext: Context? = null
    private var prefsAdapter: SettingsPrefsAdapter? = null
    private var store: LampFileStore? = null
    private val zone: ZoneId = ZoneId.systemDefault()
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private val dueNotifier = DueNotifier()
    private val idFactory = LetterIdFactory(SystemClock)

    /**
     * Single serial writer for every JSON document mutation. All save/delete
     * tasks are queued on this one-thread dispatcher in call order, and
     * [AtomicJsonFile] additionally uses unique temp names, so concurrent
     * submissions can never truncate the same tmp file or let an old snapshot
     * rename over a newer one.
     */
    private val persistDispatcher = Executors.newSingleThreadExecutor { runnable ->
        Thread(runnable, "lamp-persist").apply { isDaemon = true }
    }.asCoroutineDispatcher()

    /** Backstop dedupe for repeated confirm activations (UI has its own flag). */
    private val commitGuard = SubmissionGuard()

    private var draftSaveJob: Job? = null
    private var readingSaveJob: Job? = null
    private var toastSeq = 0L

    /**
     * Runs a file mutation on the serial write queue. Failures are logged and
     * surfaced via [storageError] instead of being silently swallowed.
     */
    private fun queuePersist(label: String, block: () -> Unit) {
        scope.launch(persistDispatcher) {
            try {
                block()
            } catch (t: Throwable) {
                Log.e(TAG, "persistence task '$label' failed", t)
                withContext(Dispatchers.Main) {
                    storageError = copy.storageWriteFailed
                }
            }
        }
    }

    /** Called from [io.github.boulea7.lampletters.platform.SpatialApplication.onCreate]
     *  before `launch(::mainApp)`. Settings restore synchronously so the first
     *  frame already has the persisted locale/theme/lamp values; the JSON
     *  documents and seed assets load off the main thread. */
    fun bootstrap(application: Application) {
        if (appContext != null) return
        val app = application.applicationContext
        appContext = app
        val prefs = app.getSharedPreferences(SettingsPrefsAdapter.PREFS_NAME, Context.MODE_PRIVATE)
        prefsAdapter = SettingsPrefsAdapter(prefs)
        settings = AppSettingsRules.normalize(prefsAdapter!!.load())
        onboardingVisible = !settings.onboardingDone

        val dataDir = File(app.filesDir, DATA_DIR).apply { mkdirs() }
        store = LampFileStore(dataDir, SystemClock)

        scope.launch { loadInitialData(app) }
    }

    private suspend fun loadInitialData(app: Context) {
        val fileStore = store ?: return
        // Route the document loads (including corruption-recovery rewrites)
        // through the same serial writer queue as later mutations.
        val userLoad = withContext(persistDispatcher) { fileStore.loadUserLetters() }
        val draftLoad = withContext(persistDispatcher) { fileStore.loadDraft() }
        val readingLoad = withContext(persistDispatcher) { fileStore.loadReadingStates() }
        val seeds = withContext(Dispatchers.IO) { SeedLetters.load(app.assets) }

        val states = readingLoad.states
        // Seed letters are read-only assets; their openedAt is remembered in
        // reading_state.json and merged into the in-memory seed models so the
        // desk can show the READ envelope style.
        val seedLetters = seeds.map { seed ->
            seed.copy(openedAtEpochMs = seed.openedAtEpochMs ?: states[seed.id]?.openedAtEpochMs)
        }
        val all = seedLetters + userLoad.letters

        val notices = buildList {
            userLoad.quarantine?.let { add(it) }
            draftLoad.quarantine?.let { add(it) }
            readingLoad.quarantine?.let { add(it) }
        }

        withContext(Dispatchers.Main) {
            letters = all
            readingStates = states
            draft = draftLoad.draft ?: Draft()
            ready = true
            if (notices.isNotEmpty()) {
                val names = notices.joinToString(", ") { it.file.name }
                loadNotice = copy.corruptDataNotice(names)
            }
            // Immediate due check on cold start (SPEC 6.6).
            tick()
        }
    }

    /**
     * Empty-desk「重新加载 / Reload」action (onboarding 问题12): re-runs the
     * same bootstrap load path — re-reading the JSON documents and the bundled
     * seed assets and replacing [letters]/[ready] on the main thread. No-op
     * before [bootstrap] has supplied the application context (pure-JVM tests).
     */
    fun retryLoad() {
        val app = appContext ?: return
        scope.launch { loadInitialData(app) }
    }

    // ---- Settings ----------------------------------------------------------

    private fun updateSettings(transform: (AppSettings) -> AppSettings) {
        val next = AppSettingsRules.normalize(transform(settings))
        settings = next
        prefsAdapter?.save(next)
    }

    fun setLocale(locale: LocaleTag) = updateSettings { it.copy(locale = locale) }

    fun toggleLocale() {
        setLocale(if (settings.locale == LocaleTag.ZH_CN) LocaleTag.EN_US else LocaleTag.ZH_CN)
    }

    fun setReduceTransparency(enabled: Boolean) = updateSettings { it.copy(reduceTransparency = enabled) }
    fun setHapticsEnabled(enabled: Boolean) = updateSettings { it.copy(hapticsEnabled = enabled) }
    fun setAudioEnabled(enabled: Boolean) = updateSettings { it.copy(audioEnabled = enabled) }
    fun setReduceMotion(enabled: Boolean) = updateSettings { it.copy(reduceMotion = enabled) }

    fun setFontSizeSp(sp: Float) = updateSettings { ReadingTypography.withFontSizeSp(it, sp) }

    fun stepFontSize(deltaSteps: Int) = updateSettings { current ->
        ReadingTypography.withFontSizeSp(
            current,
            ReadingTypography.stepFontSizeSp(ReadingTypography.fontSizeSp(current), deltaSteps),
        )
    }

    fun setLineSpacing(value: Float) = updateSettings { it.copy(lineSpacing = ReadingTypography.clampLineSpacing(value)) }

    fun stepLineSpacing(deltaSteps: Int) = updateSettings { current ->
        current.copy(lineSpacing = ReadingTypography.stepLineSpacing(current.lineSpacing, deltaSteps))
    }

    fun setLampBrightness(value: Float) = updateSettings { it.copy(lampBrightness = value) }
    fun setLampColorTempK(value: Int) = updateSettings { it.copy(lampColorTempK = value) }
    fun setSeason(season: Season) = updateSettings { it.copy(season = season) }

    /** Capsule season shortcut cycles Auto -> Spring -> Summer -> Autumn -> Winter. */
    fun cycleSeason() {
        val order = listOf(Season.AUTO, Season.SPRING, Season.SUMMER, Season.AUTUMN, Season.WINTER)
        val index = order.indexOf(settings.season).let { if (it < 0) 0 else it }
        setSeason(order[(index + 1) % order.size])
    }

    fun completeOnboarding() = updateSettings { it.copy(onboardingDone = true) }.also {
        onboardingVisible = false
    }

    /**
     * Re-opens the first-launch welcome guide from Settings (onboarding 问题4).
     * Unlike [completeOnboarding], this does NOT touch `settings.onboardingDone`:
     * the guide is a replay for an already-onboarded user, and dismissing it via
     * Start/Back must not flip any persisted flag.
     */
    fun replayOnboarding() {
        onboardingVisible = true
    }

    /** Season actually rendered for the current settings + clock (AUTO resolves
     *  by device month, no location/network). */
    fun resolvedSeason(now: Long = nowMs): Season =
        SeasonCalendar.resolve(settings.season, now, zone)

    // ---- Clock / due tick --------------------------------------------------

    /** Advances the desk clock and runs the due watcher. Returns the letters
     *  that newly became due on this tick (the UI plays the soft cue). */
    fun tick(): List<Letter> {
        val now = System.currentTimeMillis()
        nowMs = now
        val check = dueNotifier.check(letters, now)
        if (check.newlyDue.isNotEmpty()) {
            dueCueTick += 1
            showToast(copy.dueToast)
        }
        return check.newlyDue
    }

    // ---- Navigation / panels / dialogs ------------------------------------

    fun openSettings() {
        settingsAboutOpen = false
        subwindow = SubwindowState.Settings
    }

    fun closeSubwindow() {
        subwindow = SubwindowState.Closed
        settingsAboutOpen = false
    }

    fun openLockedInfo(letterId: String) {
        settingsAboutOpen = false
        subwindow = SubwindowState.LockedInfo(letterId)
    }

    /**
     * Demo entry from [io.github.boulea7.lampletters.ui.settings.LockedLetterPanel].
     * Marks a still-sealed USER_FUTURE letter as preview-due for this process
     * only: the desk projects it as due and [openLetter] allows a session-only
     * open whose `openedAt` is never persisted. Returns false for unknown,
     * non-future or already-due/opened letters.
     */
    fun previewDue(letterId: String): Boolean {
        val letter = letterById(letterId) ?: return false
        if (letter.kind != LetterKind.USER_FUTURE || letter.unlockAtEpochMs == null) return false
        if (letter.statusAt(nowMs) != LetterStatus.SEALED) return false
        previewDueIds = previewDueIds + letterId
        showToast(copy.previewDueToast)
        return true
    }

    fun openAbout() {
        settingsAboutOpen = true
    }

    fun closeAbout() {
        settingsAboutOpen = false
    }

    fun requestClearAll() {
        confirmDialog = ConfirmDialogState.ClearAll
    }

    fun requestDeleteLetter(letterId: String) {
        confirmDialog = ConfirmDialogState.DeleteLetter(letterId)
    }

    fun dismissConfirm() {
        confirmDialog = null
    }

    /**
     * Android 13+ back routing for the LaunchActivity OnBackInvokedCallback
     * (SPEC §5 / §9): main-window modal confirm first, then the WritingDesk
     * seal confirmation (lifted controller state), then the About page inside
     * settings, then any Subwindow, then the first-launch onboarding card.
     * Returns false at the root so the activity finishes. The reader/writing
     * windows also install their own Compose BackHandler that closes the
     * focused secondary container before this root route runs.
     */
    fun handleBackNavigation(): Boolean {
        if (confirmDialog != null) {
            confirmDialog = null
            return true
        }
        if (writingSealConfirm) {
            writingSealConfirm = false
            return true
        }
        if (settingsAboutOpen) {
            settingsAboutOpen = false
            return true
        }
        if (subwindow != SubwindowState.Closed) {
            closeSubwindow()
            return true
        }
        if (onboardingVisible) {
            completeOnboarding()
            return true
        }
        return false
    }

    // ---- Writing seal confirmation (WritingDesk window) ------------------

    fun requestWritingSealConfirm() {
        writingSealConfirm = true
    }

    fun dismissWritingSealConfirm() {
        writingSealConfirm = false
    }

    /**
     * Validates the captured writing-desk snapshot and commits exactly one
     * future letter. Re-validation here is the crash guard for the cross-window
     * clear-all sequence (the shared draft can be reset while the dialog is
     * mounted): an invalid snapshot closes the dialog and shows the localized
     * reason instead of letting [LetterRules.createFutureLetter]'s require
     * throw. The [SubmissionGuard] rejects duplicate activations.
     *
     * @return true when a letter was committed (or a duplicate burst was
     *  swallowed after the first commit); false when validation failed.
     */
    fun confirmWritingSeal(
        title: String,
        recipient: String,
        body: String,
        unlockDate: LocalDate,
    ): Boolean {
        val validation = LetterRules.validateDraft(
            DraftSegment.FUTURE,
            body,
            unlockDate,
            LocalDate.now(zone),
        )
        if (!validation.isValid) {
            writingSealConfirm = false
            showToast(
                if (validation.issues.any { it is LetterIssue.BlankBody }) {
                    copy.bodyRequired
                } else {
                    copy.dateInvalid
                },
            )
            return false
        }
        val dateKey = LocalDates.isoDate(LocalDates.epochMillis(unlockDate, zone), zone)
        val key = "future|${title.trim()}|${recipient.trim()}|${body.trim()}|$dateKey"
        if (!commitGuard.tryAcquire(key, System.currentTimeMillis())) {
            // Duplicate activation of the same confirm; the first one already
            // committed and closed the dialog.
            writingSealConfirm = false
            return true
        }
        sealFutureLetter(title, recipient, body, unlockDate)
        writingSealConfirm = false
        return true
    }

    // ---- Letters / reading -------------------------------------------------

    fun letterById(id: String): Letter? = letters.firstOrNull { it.id == id }

    /** Desk cards in the SPEC ordering (sealed first, then due, unread, read). */
    fun deskPresentations(now: Long = nowMs): List<CardPresentation> {
        // Demo projection only: preview ids get a copy whose unlock instant is
        // already past. The true [letters] collection (and its persisted JSON)
        // is never mutated; DeskOrdering/DeskCards pure rules stay unchanged.
        val projected = letters.map { l ->
            if (l.id in previewDueIds) l.copy(unlockAtEpochMs = now - 1L) else l
        }
        return DeskOrdering.order(projected, now).map { DeskCards.present(it, now) }
    }

    /**
     * Single open gate for dwell completion, pinch, the explicit Open button
     * and keyboard activation. Sealed future letters are rejected (the UI then
     * shows the locked info panel); opening stamps `openedAt` and persists.
     *
     * Preview-due letters ([previewDueIds]) take a session-only bypass: the
     * in-memory letter gets an `openedAt` so the reader can render, but the
     * stamp is never written to user_letters.json — otherwise a restart would
     * derive OPENED from the persisted stamp and the real time lock would be
     * lost.
     */
    fun openLetter(letterId: String, now: Long = System.currentTimeMillis()): OpenLetterResult {
        val letter = letterById(letterId) ?: return OpenLetterResult.NotFound
        return try {
            val previewBypass = letterId in previewDueIds &&
                letter.openedAtEpochMs == null && letter.statusAt(now) == LetterStatus.SEALED
            val opened = if (previewBypass) letter.copy(openedAtEpochMs = now)
            else LetterLifecycle.open(letter, now)
            readingLetterId = letterId
            if (opened != letter) {
                letters = letters.map { if (it.id == letterId) opened else it }
                // Preview stamps are session-only; persisting openedAt would defeat restart re-lock.
                if (opened.kind != LetterKind.SEED_CLASSIC && !previewBypass) persistUserLetters()
            }
            val previous = readingStates[letterId]
            readingStates = readingStates + (
                letterId to ReadingState(
                    openedAtEpochMs = opened.openedAtEpochMs ?: previous?.openedAtEpochMs ?: now,
                    scrollY = previous?.scrollY ?: 0,
                )
                )
            scheduleReadingStateSave()
            OpenLetterResult.Opened(opened)
        } catch (_: io.github.boulea7.lampletters.core.state.LetterLockedException) {
            OpenLetterResult.Locked(letterId)
        }
    }

    fun updateScrollY(letterId: String, scrollY: Int) {
        val current = readingStates[letterId] ?: ReadingState()
        if (current.scrollY == scrollY) return
        readingStates = readingStates + (letterId to current.copy(scrollY = scrollY))
        scheduleReadingStateSave()
    }

    private fun scheduleReadingStateSave() {
        readingSaveJob?.cancel()
        readingSaveJob = scope.launch {
            delay(READING_SAVE_DEBOUNCE_MS)
            val snapshot = readingStates
            withContext(persistDispatcher) {
                runCatching { store?.saveReadingStates(snapshot) }
                    .onFailure { Log.e(TAG, "saveReadingStates failed", it) }
            }
        }
    }

    fun markExported(letterId: String) {
        val now = System.currentTimeMillis()
        letters = letters.map { if (it.id == letterId) LetterLifecycle.markExported(it, now) else it }
        persistUserLetters()
    }

    // ---- Draft -------------------------------------------------------------

    fun updateDraft(transform: (Draft) -> Draft) {
        draft = transform(draft).copy(updatedAtEpochMs = System.currentTimeMillis())
        scheduleDraftSave()
    }

    private fun scheduleDraftSave() {
        draftSaveJob?.cancel()
        draftSaveJob = scope.launch {
            delay(DRAFT_SAVE_DEBOUNCE_MS)
            val snapshot = draft
            withContext(persistDispatcher) {
                runCatching { store?.saveDraft(snapshot) }
                    .onFailure { Log.e(TAG, "saveDraft failed", it) }
            }
        }
    }

    fun clearDraft() {
        draft = Draft()
        draftSaveJob?.cancel()
        queuePersist("clear-draft") { store?.clearDraft() }
    }

    // ---- Writing submissions ---------------------------------------------

    fun validateWriting(
        segment: DraftSegment,
        body: String,
        unlockDate: LocalDate?,
    ) = LetterRules.validateDraft(segment, body, unlockDate, LocalDate.now(zone))

    /**
     * Persists an ordinary letter from the writing desk and clears the draft.
     * A [SubmissionGuard] rejects a repeated activation with identical content
     * inside the burst window, so double pinch/key events never create two
     * letters.
     */
    fun saveOrdinaryLetter(title: String, recipient: String, body: String): Letter? {
        val now = System.currentTimeMillis()
        val effectiveTitle = title.trim().ifEmpty { copy.defaultTitle }
        val key = "ordinary|${effectiveTitle}|${recipient.trim()}|${body.trim()}"
        if (!commitGuard.tryAcquire(key, now)) {
            Log.w(TAG, "duplicate ordinary-letter submission suppressed")
            return letters.filter { it.kind != LetterKind.SEED_CLASSIC }.lastOrNull()
        }
        val letter = LetterRules.createOrdinaryLetter(
            id = idFactory.nextId(),
            rawTitle = effectiveTitle,
            rawRecipient = recipient,
            rawBody = body,
            nowEpochMs = now,
            season = resolvedSeason(now),
        )
        letters = letters + letter
        persistUserLetters()
        clearDraft()
        showToast(copy.toastSavedOrdinary)
        return letter
    }

    /** Persists a sealed future letter with the unlock instant at local midnight. */
    fun sealFutureLetter(title: String, recipient: String, body: String, unlockDate: LocalDate): Letter {
        val now = System.currentTimeMillis()
        val effectiveTitle = title.trim().ifEmpty { copy.defaultTitle }
        val unlockAt = LocalDates.epochMillis(unlockDate, zone)
        val letter = LetterRules.createFutureLetter(
            id = idFactory.nextId(),
            rawTitle = effectiveTitle,
            rawRecipient = recipient,
            rawBody = body,
            unlockAtEpochMs = unlockAt,
            nowEpochMs = now,
            season = resolvedSeason(now),
        )
        letters = letters + letter
        persistUserLetters()
        clearDraft()
        showToast(copy.toastSealedFuture(LocalDates.isoDate(unlockAt, zone)))
        return letter
    }

    // ---- Data management ---------------------------------------------------

    fun deleteUserLetter(letterId: String) {
        letters = letters.filterNot { it.id == letterId }
        readingStates = readingStates - letterId
        // Keep the process-local due-report set bounded by live letters.
        dueNotifier.forget(letterId)
        persistUserLetters()
        queuePersist("save-reading-states") { store?.saveReadingStates(readingStates) }
        showToast(copy.toastDeleted)
    }

    /**
     * Clear-all flow: removes every user document; seed classics are assets and
     * remain. In-memory seed read stamps are reset too. The writing desk's
     * seal confirmation is dismissed as well so a dialog mounted across the
     * shared-state window sequence cannot commit against the reset draft.
     * File deletion is queued after any already-enqueued snapshot writes.
     */
    fun clearAllUserData() {
        draftSaveJob?.cancel()
        readingSaveJob?.cancel()
        writingSealConfirm = false
        // Every user id is gone; the due-report memory must not retain stale ids.
        dueNotifier.reset()
        queuePersist("clear-user-data") { store?.clearUserData() }
        letters = letters
            .filter { it.kind == LetterKind.SEED_CLASSIC }
            .map { it.copy(openedAtEpochMs = null, exportedAtEpochMs = null) }
        readingStates = emptyMap()
        draft = Draft()
        showToast(copy.toastCleared)
    }

    // ---- Toast -------------------------------------------------------------

    fun showToast(message: String) {
        toastSeq += 1
        toast = LampToast(id = toastSeq, message = message)
    }

    private fun persistUserLetters() {
        val users = letters.filter { it.kind != LetterKind.SEED_CLASSIC }
        // Snapshot is captured on the main thread before queueing; the serial
        // dispatcher preserves call order so a later delete/clear cannot be
        // overtaken by an older snapshot rename.
        queuePersist("save-user-letters") { store?.saveUserLetters(users) }
    }

    companion object {
        private const val TAG = "LampLetters"
        const val DATA_DIR = "lampletters"
        const val APP_VERSION = "0.1.0"

        /** Stable DSL container ids (SPEC §5). */
        const val READER_WINDOW_ID = "LetterReaderWindow"
        const val WRITING_WINDOW_ID = "WritingDeskWindow"
        const val EXTRA_LETTER_ID = "letterId"

        private const val DRAFT_SAVE_DEBOUNCE_MS = 900L
        private const val READING_SAVE_DEBOUNCE_MS = 700L

        val shared: LampLettersController = LampLettersController()
    }
}
