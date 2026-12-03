package io.github.boulea7.lampletters.state

import android.app.Application
import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import io.github.boulea7.lampletters.core.model.AppSettings
import io.github.boulea7.lampletters.core.model.Draft
import io.github.boulea7.lampletters.core.model.Letter
import io.github.boulea7.lampletters.core.model.LetterKind
import io.github.boulea7.lampletters.core.model.LocaleTag
import io.github.boulea7.lampletters.core.model.ReadingState
import io.github.boulea7.lampletters.core.model.Season
import io.github.boulea7.lampletters.core.rules.AppSettingsRules
import io.github.boulea7.lampletters.core.rules.LetterIdFactory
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
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.time.LocalDate
import java.time.ZoneId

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

    var toast by mutableStateOf<LampToast?>(null)
        private set

    /** Letter currently shown in the reader window (set before opening it). */
    var readingLetterId by mutableStateOf<String?>(null)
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

    private var draftSaveJob: Job? = null
    private var readingSaveJob: Job? = null
    private var toastSeq = 0L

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
        val userLoad = withContext(Dispatchers.IO) { fileStore.loadUserLetters() }
        val draftLoad = withContext(Dispatchers.IO) { fileStore.loadDraft() }
        val readingLoad = withContext(Dispatchers.IO) { fileStore.loadReadingStates() }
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
                val names = notices.joinToString("、") { it.file.name }
                loadNotice = "检测到无法解析的本地数据文件（$names），已复制为 corrupt 备份并以安全空状态启动；内置书信不受影响。"
            }
            // Immediate due check on cold start (SPEC 6.6).
            tick()
        }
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
     * (SPEC §5 / §9): modal confirm first, then the About page inside settings,
     * then any Subwindow, then the first-launch onboarding card. Returns false
     * at the root so the activity finishes.
     */
    fun handleBackNavigation(): Boolean {
        if (confirmDialog != null) {
            confirmDialog = null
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

    // ---- Letters / reading -------------------------------------------------

    fun letterById(id: String): Letter? = letters.firstOrNull { it.id == id }

    /** Desk cards in the SPEC ordering (sealed first, then due, unread, read). */
    fun deskPresentations(now: Long = nowMs): List<CardPresentation> =
        DeskOrdering.order(letters, now).map { DeskCards.present(it, now) }

    /**
     * Single open gate for dwell completion, pinch, the explicit Open button
     * and keyboard activation. Sealed future letters are rejected (the UI then
     * shows the locked info panel); opening stamps `openedAt` and persists.
     */
    fun openLetter(letterId: String, now: Long = System.currentTimeMillis()): OpenLetterResult {
        val letter = letterById(letterId) ?: return OpenLetterResult.NotFound
        return try {
            val opened = LetterLifecycle.open(letter, now)
            readingLetterId = letterId
            if (opened != letter) {
                letters = letters.map { if (it.id == letterId) opened else it }
                if (opened.kind != LetterKind.SEED_CLASSIC) persistUserLetters()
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
            withContext(Dispatchers.IO) { runCatching { store?.saveReadingStates(snapshot) } }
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
            withContext(Dispatchers.IO) { runCatching { store?.saveDraft(snapshot) } }
        }
    }

    fun clearDraft() {
        draft = Draft()
        draftSaveJob?.cancel()
        scope.launch(Dispatchers.IO) { runCatching { store?.clearDraft() } }
    }

    // ---- Writing submissions ---------------------------------------------

    fun validateWriting(
        segment: io.github.boulea7.lampletters.core.model.DraftSegment,
        body: String,
        unlockDate: LocalDate?,
    ) = LetterRules.validateDraft(segment, body, unlockDate, LocalDate.now(zone))

    /** Persists an ordinary letter from the writing desk and clears the draft. */
    fun saveOrdinaryLetter(title: String, recipient: String, body: String): Letter {
        val now = System.currentTimeMillis()
        val letter = LetterRules.createOrdinaryLetter(
            id = idFactory.nextId(),
            rawTitle = title,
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
        val unlockAt = LocalDates.epochMillis(unlockDate, zone)
        val letter = LetterRules.createFutureLetter(
            id = idFactory.nextId(),
            rawTitle = title,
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
        persistUserLetters()
        scope.launch(Dispatchers.IO) { runCatching { store?.saveReadingStates(readingStates) } }
        showToast(copy.toastDeleted)
    }

    /** Clear-all flow: removes every user document; seed classics are assets and
     *  remain. In-memory seed read stamps are reset too. */
    fun clearAllUserData() {
        scope.launch(Dispatchers.IO) { runCatching { store?.clearUserData() } }
        letters = letters
            .filter { it.kind == LetterKind.SEED_CLASSIC }
            .map { it.copy(openedAtEpochMs = null, exportedAtEpochMs = null) }
        readingStates = emptyMap()
        draft = Draft()
        draftSaveJob?.cancel()
        showToast(copy.toastCleared)
    }

    // ---- Toast -------------------------------------------------------------

    fun showToast(message: String) {
        toastSeq += 1
        toast = LampToast(id = toastSeq, message = message)
    }

    private fun persistUserLetters() {
        val users = letters.filter { it.kind != LetterKind.SEED_CLASSIC }
        scope.launch(Dispatchers.IO) { runCatching { store?.saveUserLetters(users) } }
    }

    companion object {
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
