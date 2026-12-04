package io.github.boulea7.lampletters.screenshot

import android.app.Application
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.github.takahirom.roborazzi.captureRoboImage
import io.github.boulea7.lampletters.core.model.LocaleTag
import io.github.boulea7.lampletters.core.model.Letter
import io.github.boulea7.lampletters.core.model.Season
import io.github.boulea7.lampletters.core.stats.LetterStatisticsCalculator
import io.github.boulea7.lampletters.i18n.LampStrings
import io.github.boulea7.lampletters.state.LampLettersController
import io.github.boulea7.lampletters.tokens.LampTokens
import io.github.boulea7.lampletters.tokens.SeasonTheme
import io.github.boulea7.lampletters.tokens.lampLightColor
import io.github.boulea7.lampletters.ui.common.LampConfirmDialog
import io.github.boulea7.lampletters.ui.common.rememberLampSerifFamily
import io.github.boulea7.lampletters.ui.desk.DeskCapsule
import io.github.boulea7.lampletters.ui.desk.DeskForegroundContent
import io.github.boulea7.lampletters.ui.desk.DeskLampFront
import io.github.boulea7.lampletters.ui.desk.DeskScene
import io.github.boulea7.lampletters.ui.desk.OnboardingCard
import io.github.boulea7.lampletters.ui.reader.MissingLetter
import io.github.boulea7.lampletters.ui.reader.ReaderContent
import io.github.boulea7.lampletters.ui.settings.LockedLetterPanel
import io.github.boulea7.lampletters.ui.settings.SettingsPanel
import io.github.boulea7.lampletters.ui.writing.WritingDeskContent
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.DataInputStream
import java.io.File
import java.io.FileInputStream

/**
 * Renders the app's REAL Compose window content on the JVM (Robolectric NATIVE
 * graphics + Roborazzi) and writes the store screenshots to the directory in
 * the `store.screens.dir` system property (set by the Gradle test tasks):
 *
 *   real-desk-default-zh.png   desk 1120x680dp, default AUTO season (winter in
 *                              December), 3 seed envelopes + sealed future card
 *   real-desk-autumn-zh.png    same desk with the Autumn season theme
 *   real-desk-spring-zh.png    same desk with the Spring season theme (glass P3-13)
 *   real-desk-summer-zh.png    same desk with the Summer season theme (glass P3-13)
 *   real-desk-en.png           English locale of the desk window
 *   real-reader-zh.png         opened 傅雷 letter with serif body + source card
 *   real-writing-future-zh.png writing desk in FUTURE segment with date picker
 *   real-writing-empty-zh.png fresh ORDINARY writing desk: placeholder only,
 *                              no first-frame red body-required error
 *   real-empty-desk-zh.png     recovery empty desk with write/reload actions
 *   real-reader-missing-zh.png reader missing-letter page (independent copy)
 *   real-confirm-dialog-zh.png clear-all modal with scrim + focus group
 *   real-locked-preview-zh.png locked future panel with the「预览到期…」entry
 *   real-settings-zh.png        settings panel with the「重新查看使用引导」replay
 *   real-reader-future-zh.png  opened preview-due future letter + ritual banner (zh)
 *   real-reader-future-en.png   same future-letter banner in English
 *   real-onboarding-zh.png     first-launch A-case coach card (zh): brand tagline,
 *                              long teaching copy, in-card 中文/English switch, 开始读信
 *   real-onboarding-en.png     same coach card in English (long copy scrolls)
 *
 * The Spatial SDK panel/scene hosts (`Augment`, `Subwindow`, window containers,
 * spatial navigator/haptics locals) are intentionally not rendered: the tests
 * target the inner content composables ([DeskForegroundContent] +
 * [DeskScene] + [DeskCapsule], [ReaderContent], [WritingDeskContent]) which are
 * the exact trees inside the Spatial panels. Run via
 * `./gradlew :app:recordStoreScreens` to write directly into store/screens/.
 */
@RunWith(RobolectricTestRunner::class)
class StoreScreenScreenshotTest {

    @Test
    @Config(qualifiers = DESK_QUALIFIERS, application = Application::class)
    fun realDeskDefaultSeasonZh() {
        val controller = StoreScreenFixtures.deskController(LocaleTag.ZH_CN)
        captureStorePng("real-desk-default-zh.png") { DeskCaptureHost(controller) }
    }

    @Test
    @Config(qualifiers = DESK_AUTUMN_QUALIFIERS, application = Application::class)
    fun realDeskOtherSeasonAutumnZh() {
        val controller = StoreScreenFixtures.deskController(LocaleTag.ZH_CN, Season.AUTUMN)
        captureStorePng("real-desk-autumn-zh.png") { DeskCaptureHost(controller) }
    }

    // Glass P3-13 coverage: the Spring and Summer seasonal themes must have
    // committed store frames too (the review only had Autumn besides the
    // December AUTO/winter default), so the season chip cycle is evidenced for
    // all four seasons.
    @Test
    @Config(qualifiers = DESK_QUALIFIERS, application = Application::class)
    fun realDeskSpringZh() {
        val controller = StoreScreenFixtures.deskController(LocaleTag.ZH_CN, Season.SPRING)
        captureStorePng("real-desk-spring-zh.png") { DeskCaptureHost(controller) }
    }

    @Test
    @Config(qualifiers = DESK_QUALIFIERS, application = Application::class)
    fun realDeskSummerZh() {
        val controller = StoreScreenFixtures.deskController(LocaleTag.ZH_CN, Season.SUMMER)
        captureStorePng("real-desk-summer-zh.png") { DeskCaptureHost(controller) }
    }

    // Onboarding §5.1 A-case: render the real coach card directly with the
    // exact five replaced copy keys and the in-card locale switch (zh + en).
    // The card is internal like the other content hosts; onStart/onLocaleChange
    // are no-ops in the harness (the production wiring is covered by the
    // controller/MainDesk compile and the parity assertions).
    @Test
    @Config(qualifiers = DESK_QUALIFIERS, application = Application::class)
    fun realOnboardingZh() {
        val copy = LampStrings.forLocale(LocaleTag.ZH_CN)
        captureStorePng("real-onboarding-zh.png") {
            OnboardingCard(
                copy = copy,
                opaque = false,
                locale = LocaleTag.ZH_CN,
                onLocaleChange = { },
                onStart = { },
            )
        }
    }

    @Test
    @Config(qualifiers = DESK_QUALIFIERS, application = Application::class)
    fun realOnboardingEn() {
        val copy = LampStrings.forLocale(LocaleTag.EN_US)
        captureStorePng("real-onboarding-en.png") {
            OnboardingCard(
                copy = copy,
                opaque = false,
                locale = LocaleTag.EN_US,
                onLocaleChange = { },
                onStart = { },
            )
        }
    }

    @Test
    @Config(qualifiers = DESK_QUALIFIERS, application = Application::class)
    fun realDeskEnglishLocale() {
        val controller = StoreScreenFixtures.deskController(LocaleTag.EN_US)
        captureStorePng("real-desk-en.png") { DeskCaptureHost(controller) }
    }

    // Review F1 verification tiers: the production minimum window is
    // 1040x640dp (Main.kt windowConstraints); the adaptive shelf must show two
    // full cards + a peek at both the minimum width and the default width at the
    // minimum height. These extra renders are committed under store/screens as
    // regression evidence and are not used by the store detail composites.
    @Test
    @Config(qualifiers = DESK_MIN_QUALIFIERS, application = Application::class)
    fun realDeskMinWidth1040Height640Zh() {
        val controller = StoreScreenFixtures.deskController(LocaleTag.ZH_CN)
        captureStorePng("real-desk-w1040-h640-zh.png") { DeskCaptureHost(controller) }
    }

    @Test
    @Config(qualifiers = DESK_DEFAULT_WIDTH_MIN_HEIGHT_QUALIFIERS, application = Application::class)
    fun realDeskWidth1120Height640Zh() {
        val controller = StoreScreenFixtures.deskController(LocaleTag.ZH_CN)
        captureStorePng("real-desk-w1120-h640-zh.png") { DeskCaptureHost(controller) }
    }

    @Test
    @Config(qualifiers = READER_QUALIFIERS, application = Application::class)
    fun realReaderOpenedSerifZh() {
        val letter: Letter = StoreScreenFixtures.fuleiLetter()
        captureStorePng("real-reader-zh.png") { ReaderCaptureHost(letter, LocaleTag.ZH_CN) }
    }

    @Test
    @Config(qualifiers = WRITING_FUTURE_QUALIFIERS, application = Application::class)
    fun realWritingFutureDatePickerZh() {
        val controller = StoreScreenFixtures.writingController(LocaleTag.ZH_CN)
        // The future frame adds the 一周后/一月后/三月后 quick-preset row to
        // the fixed date block; at the production 1120x780dp tier the
        // weight(1f) form viewport cuts the 240dp body editor's first text line
        // at the scroll boundary. The store capture host uses a taller window
        // (1120x1040dp) so the whole body card + autosave note render above the
        // fixed 启封日期 section at initialScrollY=0; production layout is
        // unchanged (the real 780dp window scrolls the form as designed).
        val (width, height) = captureStorePng("real-writing-future-zh.png") { WritingCaptureHost(controller) }
        assertEquals(WRITING_FUTURE_WIDTH_PX, width)
        assertEquals(WRITING_FUTURE_HEIGHT_PX, height)
    }

    // Onboarding 问题6: a brand-new empty ORDINARY draft must render only the
    // placeholder and autosave note on the first frame — the red BlankBody
    // message is gated behind body focus-loss or a submit attempt.
    @Test
    @Config(qualifiers = WRITING_QUALIFIERS, application = Application::class)
    fun realWritingEmptyInitialZh() {
        val controller = StoreScreenFixtures.writingEmptyController(LocaleTag.ZH_CN)
        captureStorePng("real-writing-empty-zh.png") { WritingCaptureHost(controller) }
    }

    // P1招牌高潮 evidence: the locked-info panel gains the full-width
    //「预览到期效果」demo entry (feedback=null in the JVM host, like the
    // writing host), with the live countdown and no clipping at 480dp width.
    // ITEM 2 re-records with the honest longer label and the short single-line
    //「删除这封信」delete label (onboarding 问题7/10).
    @Test
    @Config(qualifiers = LOCKED_PANEL_QUALIFIERS, application = Application::class)
    fun realLockedPanelPreviewEntryZh() {
        val controller = StoreScreenFixtures.deskController(LocaleTag.ZH_CN)
        val letterId = StoreScreenFixtures.sealedFutureId(controller)
        captureStorePng("real-locked-preview-zh.png") {
            Box(Modifier.fillMaxSize().background(LampTokens.Paper0)) {
                LockedLetterPanel(
                    controller = controller,
                    copy = controller.copy,
                    feedback = null,
                    letterId = letterId,
                    onClose = {},
                )
            }
        }
    }

    // Onboarding 问题4 evidence: the Settings Subwindow at the 480x900dp panel
    // tier shows the new full-width「重新查看使用引导」replay entry directly
    // above「关于与出处」. feedback=null in the JVM host; the scroll viewport
    // is heightIn(max=600dp), so the bottom About/clear rows are below the fold
    // by design (the frame evidences the top of the panel and the new entry).
    @Test
    @Config(qualifiers = SETTINGS_QUALIFIERS, application = Application::class)
    fun realSettingsZh() {
        val controller = StoreScreenFixtures.deskController(LocaleTag.ZH_CN)
        captureStorePng("real-settings-zh.png") {
            // The settings scroll viewport is capped at 600dp; the replay entry
            // sits in the lower section above About/clear. Scroll to the bottom
            // (re-keyed on maxValue so it applies after the first layout) so the
            // committed frame evidences the new「重新查看使用引导」action.
            val scrollState = rememberScrollState()
            LaunchedEffect(scrollState.maxValue) {
                if (scrollState.maxValue > 0) scrollState.scrollTo(scrollState.maxValue)
            }
            Box(Modifier.fillMaxSize().background(LampTokens.Paper0)) {
                SettingsPanel(
                    controller = controller,
                    copy = controller.copy,
                    feedback = null,
                    onClose = {},
                    onReplayOnboarding = {},
                    scrollState = scrollState,
                )
            }
        }
    }

    // P1 payoff evidence: the reader's ritual "letter from the past" banner on
    // a future letter opened through the preview-due path (zh + en).
    @Test
    @Config(qualifiers = READER_QUALIFIERS, application = Application::class)
    fun realReaderFutureBannerZh() {
        val letter = StoreScreenFixtures.previewedFutureLetter(LocaleTag.ZH_CN)
        captureStorePng("real-reader-future-zh.png") { ReaderCaptureHost(letter, LocaleTag.ZH_CN) }
    }

    @Test
    @Config(qualifiers = READER_QUALIFIERS, application = Application::class)
    fun realReaderFutureBannerEn() {
        val letter = StoreScreenFixtures.previewedFutureLetter(LocaleTag.EN_US)
        captureStorePng("real-reader-future-en.png") { ReaderCaptureHost(letter, LocaleTag.EN_US) }
    }

    // Onboarding 问题12: the recovery empty desk (bundled classics failed to
    // load) must show the honest title/body and the two action buttons
    //「写第一封信」(primary) +「重新加载」(glass), not a dead-end message.
    @Test
    @Config(qualifiers = DESK_QUALIFIERS, application = Application::class)
    fun realEmptyDeskZh() {
        val controller = StoreScreenFixtures.emptyDeskController(LocaleTag.ZH_CN)
        captureStorePng("real-empty-desk-zh.png") { DeskCaptureHost(controller) }
    }

    // Onboarding 问题12: the reader's missing-letter page uses its own title
    // and body (it previously reused the desk empty-state title) and keeps the
    // close action; rendered at the reader panel tier.
    @Test
    @Config(qualifiers = READER_QUALIFIERS, application = Application::class)
    fun realReaderMissingZh() {
        captureStorePng("real-reader-missing-zh.png") {
            Box(Modifier.fillMaxSize().background(LampTokens.Paper0)) {
                MissingLetter(
                    copy = LampStrings.forLocale(LocaleTag.ZH_CN),
                    reduceTransparency = false,
                    onClose = {},
                )
            }
        }
    }

    // Interaction 问题8 / CE-010 evidence: the main-window clear-all modal with
    // the Role.Button scrim and focus-grouped card; the fixture copy matches
    // LampCopy.clearConfirm* (the screenshot uses the exact review wording).
    @Test
    @Config(qualifiers = DESK_QUALIFIERS, application = Application::class)
    fun realConfirmDialogZh() {
        captureStorePng("real-confirm-dialog-zh.png") {
            Box(Modifier.fillMaxSize().background(LampTokens.Paper0)) {
                LampConfirmDialog(
                    title = "清除全部信件？",
                    body = "将删除你写的全部普通信、未来信与草稿；内置三封经典书信保留。此操作不可撤销。",
                    confirmText = "删除",
                    cancelText = "取消",
                    destructive = true,
                    onConfirm = {},
                    onDismiss = {},
                )
            }
        }
    }

    private fun captureStorePng(fileName: String, content: @Composable () -> Unit): Pair<Int, Int> {
        val dir = File(System.getProperty("store.screens.dir") ?: "build/store-screens")
        dir.mkdirs()
        val out = File(dir, fileName)
        // roborazzi.test.record=true is set by the Gradle Test tasks; without
        // it Roborazzi defaults to task type None and silently no-ops.
        captureRoboImage(out.absolutePath) { content() }

        assertTrue("screenshot was not written: ${out.absolutePath}", out.exists())
        assertTrue("screenshot too small: ${out.absolutePath} (${out.length()} bytes)", out.length() > 30_000)
        // Read dimensions straight from the PNG IHDR chunk. BitmapFactory.decodeFile
        // trips Robolectric's FileDescriptor interceptor on JDK 21 module access.
        val (width, height) = readPngDimensions(out)
        assertTrue("screenshot has no decodable dimensions: ${out.absolutePath}", width > 0 && height > 0)
        println("STORE_SCREEN $fileName ${width}x${height} ${out.length()}B -> ${out.absolutePath}")
        return width to height
    }

    /** Parses the PNG IHDR width/height (big-endian uint32 at bytes 16..23). */
    private fun readPngDimensions(png: File): Pair<Int, Int> {
        DataInputStream(FileInputStream(png)).use { input ->
            val signature = ByteArray(8)
            input.readFully(signature)
            check(signature.contentEquals(
                byteArrayOf(0x89.toByte(), 0x50, 0x4E, 0x47, 0x0D, 0x0A, 0x1A, 0x0A),
            )) {
                "not a PNG: ${png.absolutePath}"
            }
            input.readInt() // IHDR chunk length
            val type = ByteArray(4)
            input.readFully(type)
            check(type.contentEquals("IHDR".toByteArray())) { "missing IHDR: ${png.absolutePath}" }
            val width = input.readInt()
            val height = input.readInt()
            return width to height
        }
    }

    @Composable
    private fun DeskCaptureHost(controller: LampLettersController) {
        val copy = controller.copy
        val settings = controller.settings
        val season = SeasonTheme.forSeason(controller.resolvedSeason())
        val lampColor = lampLightColor(settings.lampColorTempK)
        val presentations = controller.deskPresentations()
        val stats = remember(controller.letters, controller.nowMs) {
            LetterStatisticsCalculator.compute(controller.letters, controller.nowMs)
        }
        Box(modifier = Modifier.fillMaxSize()) {
            // Procedural lamp/desk/season stage (pure Compose Canvas).
            DeskScene(
                season = season,
                lampColor = lampColor,
                brightness = settings.lampBrightness,
                reduceMotion = settings.reduceMotion,
                modifier = Modifier.fillMaxSize(),
            )
            // Exact foreground tree used inside the MainPlanarWindow panel.
            DeskForegroundContent(
                controller = controller,
                copy = copy,
                season = season,
                presentations = presentations,
                stats = stats,
                onOpenLetter = { },
                onLockedDetails = { },
                onCycleSeason = { },
                onWriteFirstLetter = { },
                onReload = { },
            )
            // Hero lamp shade/halo layer above the cards (same as production).
            DeskLampFront(
                lampColor = lampColor,
                brightness = settings.lampBrightness,
                reduceMotion = settings.reduceMotion,
                modifier = Modifier.fillMaxSize(),
            )
            // The production capsule is hosted by the Spatial Augment ornament;
            // render the same DeskCapsule as a bottom-aligned overlay in the
            // reserved strip so the store image shows the real action bar.
            Box(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = 14.dp),
            ) {
                DeskCapsule(
                    copy = copy,
                    season = season.season,
                    seasonLabel = if (settings.locale == LocaleTag.ZH_CN) season.labelZh else season.labelEn,
                    audioEnabled = settings.audioEnabled,
                    opaque = settings.reduceTransparency,
                    onWrite = { },
                    onSettings = { },
                    onToggleLocale = { },
                    onCycleSeason = { },
                    onToggleAudio = { },
                )
            }
        }
    }

    @Composable
    private fun ReaderCaptureHost(letter: Letter, locale: LocaleTag) {
        val copy = LampStrings.forLocale(locale)
        // Loads the bundled Noto Serif SC asset under Robolectric and falls
        // back to the system serif exactly like the production reader.
        val serifFamily = rememberLampSerifFamily()
        // Opaque warm panel backdrop standing in for the Spatial panel material
        // background (enableMaterialBackground = true on the reader container).
        Box(modifier = Modifier.fillMaxSize().background(LampTokens.Paper0)) {
            ReaderContent(
                letter = letter,
                copy = copy,
                locale = locale,
                // Store reader frames use the comfortable 26sp / 2.0 leading
                //档 (inside the legal 18-34sp / 1.5-2.2 ranges) so the serif
                // body fills the tall reader frame instead of leaving a large
                // empty band; production defaults stay 22sp / 1.8.
                fontSizeSp = 26f,
                lineSpacing = 2.0f,
                reduceTransparency = false,
                serifFamily = serifFamily,
                onFontStep = { },
                onLineStep = { },
                onExportTxt = { },
                onExportPng = { },
                onClose = { },
                onScrollY = { },
                initialScrollY = 0,
            )
        }
    }

    @Composable
    private fun WritingCaptureHost(controller: LampLettersController) {
        Box(modifier = Modifier.fillMaxSize().background(LampTokens.Paper0)) {
            WritingDeskContent(
                controller = controller,
                feedback = null,
                onClose = { },
                // Review F7: render the form at its top so title/recipient/body
                // are visible; the future date block is now a fixed section.
                initialScrollY = 0,
            )
        }
    }

    companion object {
        // Panel default sizes from Main.kt / AndroidManifest metadata, at xhdpi
        // (density 2.0 -> e.g. 1120x680dp renders 2240x1360 px). The future
        // writing frame deliberately uses the taller WRITING_FUTURE_QUALIFIERS
        // capture host (see realWritingFutureDatePickerZh) while the empty
        // writing frame keeps the production 1120x780dp tier.
        private const val DESK_QUALIFIERS = "w1120dp-h680dp-xhdpi"
        private const val DESK_AUTUMN_QUALIFIERS = "w1120dp-h680dp-xhdpi"
        // Production minimum desk window (Main.kt windowConstraints min 1040x640).
        private const val DESK_MIN_QUALIFIERS = "w1040dp-h640dp-xhdpi"
        private const val DESK_DEFAULT_WIDTH_MIN_HEIGHT_QUALIFIERS = "w1120dp-h640dp-xhdpi"
        private const val READER_QUALIFIERS = "w880dp-h1180dp-xhdpi"
        private const val WRITING_QUALIFIERS = "w1120dp-h780dp-xhdpi"
        // The future-date writing frame needs a taller capture host (1120x1040dp)
        // so the scrollable form shows the full 240dp body editor at scroll top
        // above the fixed date block; xhdpi -> 2240x2080 px.
        private const val WRITING_FUTURE_QUALIFIERS = "w1120dp-h1040dp-xhdpi"
        private const val WRITING_FUTURE_WIDTH_PX = 2240
        private const val WRITING_FUTURE_HEIGHT_PX = 2080
        // Locked-info Subwindow content width (LampTokens.SubwindowWidth ~480dp).
        private const val LOCKED_PANEL_QUALIFIERS = "w480dp-h760dp-xhdpi"
        // Settings Subwindow render tier (taller viewport so the replay entry
        // and the main settings groups are visible; scroll area caps at 600dp).
        private const val SETTINGS_QUALIFIERS = "w480dp-h900dp-xhdpi"
    }
}
