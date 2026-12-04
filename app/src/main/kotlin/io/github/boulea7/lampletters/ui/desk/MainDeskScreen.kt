package io.github.boulea7.lampletters.ui.desk

import android.os.Bundle
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.pico.spatial.ui.design.Icon
import com.pico.spatial.ui.design.IconButton
import com.pico.spatial.ui.design.ButtonDefaults
import com.pico.spatial.ui.design.Text
import com.pico.spatial.ui.design.icons.PicoIcons
import com.pico.spatial.ui.design.icons.filled.Bulb
import com.pico.spatial.ui.design.icons.filled.Gear
import com.pico.spatial.ui.design.icons.filled.VolumeLoud
import com.pico.spatial.ui.design.icons.filled.VolumeNone
import com.pico.spatial.ui.design.icons.outlined.ArrowLeft
import com.pico.spatial.ui.design.icons.outlined.ArrowRight
import com.pico.spatial.ui.design.icons.outlined.Edit
import com.pico.spatial.ui.design.icons.outlined.Eye
import com.pico.spatial.ui.design.windows.Subwindow
import com.pico.spatial.ui.design.windows.SubwindowPlacement
import com.pico.spatial.ui.foundation.geometry.DpOffset3D
import com.pico.spatial.ui.foundation.geometry.NormalizedPoint3D
import com.pico.spatial.ui.foundation.window.Augment
import com.pico.spatial.ui.foundation.window.AugmentContentAlignment
import com.pico.spatial.ui.platform.ViewPoint
import com.pico.spatial.ui.platform.containers.LocalSpatialNavigator
import io.github.boulea7.lampletters.core.model.Letter
import io.github.boulea7.lampletters.core.model.LocaleTag
import io.github.boulea7.lampletters.core.model.Season
import io.github.boulea7.lampletters.core.rules.RhythmConstants
import io.github.boulea7.lampletters.core.stats.LetterStatisticsCalculator
import io.github.boulea7.lampletters.i18n.LampCopy
import io.github.boulea7.lampletters.spatial.rememberLampFeedback
import io.github.boulea7.lampletters.state.ConfirmDialogState
import io.github.boulea7.lampletters.state.LampLettersController
import io.github.boulea7.lampletters.state.OpenLetterResult
import io.github.boulea7.lampletters.state.SubwindowState
import io.github.boulea7.lampletters.tokens.LampTokens
import io.github.boulea7.lampletters.tokens.SeasonTheme
import io.github.boulea7.lampletters.tokens.lampGlassSurface
import io.github.boulea7.lampletters.tokens.lampHitTarget
import io.github.boulea7.lampletters.tokens.lampLightColor
import io.github.boulea7.lampletters.ui.common.LampConfirmDialog
import io.github.boulea7.lampletters.ui.common.LampGlassButton
import io.github.boulea7.lampletters.ui.common.LampPrimaryButton
import io.github.boulea7.lampletters.ui.common.LampSlider
import io.github.boulea7.lampletters.ui.common.LampToastHost
import io.github.boulea7.lampletters.ui.common.SeasonIcon
import io.github.boulea7.lampletters.ui.settings.LockedLetterPanel
import io.github.boulea7.lampletters.ui.settings.SettingsPanel
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

/**
 * Main `MainPlanarWindow` desk surface (SPEC §5/§6.1): full-bleed procedural
 * lamp/desk/season stage, the ordered envelope shelf, the lamp control card,
 * the bottom Augment action capsule, the settings/locked-info Subwindows,
 * confirmation dialogs, onboarding coach card, error banner and toast host.
 */
@Composable
fun MainDeskScreen(controller: LampLettersController, rootModifier: Modifier = Modifier) {
    val copy = controller.copy
    val settings = controller.settings
    val feedback = rememberLampFeedback(controller)
    val navigator = LocalSpatialNavigator.current

    val isRtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    val followPoints = remember(isRtl) {
        setOf(ViewPoint.Front, if (isRtl) ViewPoint.Right else ViewPoint.Left)
    }

    val season = SeasonTheme.forSeason(controller.resolvedSeason())
    val lampColor = lampLightColor(settings.lampColorTempK)
    val presentations = controller.deskPresentations()
    val stats = remember(controller.letters, controller.nowMs) {
        LetterStatisticsCalculator.compute(controller.letters, controller.nowMs)
    }

    // Busy guard for the main-window confirm dialogs (rapid double activation).
    var confirmBusy by remember { mutableStateOf(false) }
    LaunchedEffect(controller.confirmDialog) {
        if (controller.confirmDialog != null) confirmBusy = false
    }

    /**
     * Main-window modal layers (confirm dialog or first-launch onboarding)
     * gate desk actions in code as well as via the consuming scrim, because
     * the native Augment capsule is a spatial ornament outside the Compose
     * scrim hierarchy.
     */
    fun mainModalOpen(): Boolean = controller.confirmDialog != null || controller.onboardingVisible

    // 30s desk tick: refreshes countdowns and runs the due watcher.
    LaunchedEffect(Unit) {
        while (true) {
            controller.tick()
            delay(RhythmConstants.DESK_TICK_INTERVAL_MS)
        }
    }
    // Soft due cue for newly matured letters (cold start or tick).
    LaunchedEffect(controller.dueCueTick) {
        if (controller.dueCueTick > 0) feedback.due()
    }

    fun openLetter(letter: Letter) {
        if (mainModalOpen()) return
        when (val result = controller.openLetter(letter.id)) {
            is OpenLetterResult.Opened -> {
                feedback.sealOpen()
                runCatching {
                    navigator.openWindowContainer(
                        LampLettersController.READER_WINDOW_ID,
                        LampLettersController.READER_WINDOW_ID,
                        Bundle().apply { putString(LampLettersController.EXTRA_LETTER_ID, letter.id) },
                    )
                }
            }

            is OpenLetterResult.Locked -> controller.openLockedInfo(letter.id)
            OpenLetterResult.NotFound -> Unit
        }
    }

    fun openWritingDesk() {
        if (mainModalOpen()) return
        feedback.select()
        runCatching {
            navigator.openWindowContainer(
                LampLettersController.WRITING_WINDOW_ID,
                LampLettersController.WRITING_WINDOW_ID,
                Bundle(),
            )
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .then(rootModifier),
    ) {
        // 1. Procedural stage (wall / window / desk / lamp / light).
        DeskScene(
            season = season,
            lampColor = lampColor,
            brightness = settings.lampBrightness,
            reduceMotion = settings.reduceMotion,
            modifier = Modifier.matchParentSize(),
        )

        // 2. Foreground content (extracted as [DeskForegroundContent] so the
        //    exact same Compose tree can be rendered by JVM screenshot tests
        //    without the Spatial-only Augment/Subwindow hosts).
        DeskForegroundContent(
            controller = controller,
            copy = copy,
            season = season,
            presentations = presentations,
            stats = stats,
            onOpenLetter = ::openLetter,
            onLockedDetails = { letter ->
                if (mainModalOpen()) return@DeskForegroundContent
                feedback.select()
                controller.openLockedInfo(letter.id)
            },
            onCycleSeason = {
                if (!mainModalOpen()) {
                    feedback.select()
                    controller.cycleSeason()
                }
            },
            // Onboarding 问题12: the empty desk offers the two recovery actions.
            onWriteFirstLetter = ::openWritingDesk,
            onReload = { controller.retryLoad() },
        )

        // 2b. Hero lamp shade + halo drawn ABOVE the envelope cards (review F3):
        //     the lamp is the product protagonist; its back structure (arms,
        //     base, light cone) stays in DeskScene behind the glass cards while
        //     the shade and warm halo are re-drawn here at the raised anchor so
        //     they are never swallowed by the card row. This Canvas has no
        //     pointer input and never blocks the cards/buttons beneath.
        DeskLampFront(
            lampColor = lampColor,
            brightness = settings.lampBrightness,
            reduceMotion = settings.reduceMotion,
            modifier = Modifier.matchParentSize(),
        )

        // 3. Bottom action capsule (native Augment ornament).
        Augment(
            anchor = NormalizedPoint3D.Bottom,
            alignment = AugmentContentAlignment.TopCenter,
            offset = DpOffset3D(x = 0.dp, y = (-24).dp, z = 24.dp),
            followViewpoints = followPoints,
            cornerRadius = LampTokens.RadiusPill,
            enableMaterialBackground = !settings.reduceTransparency,
        ) {
            DeskCapsule(
                copy = copy,
                season = season.season,
                seasonLabel = if (settings.locale == io.github.boulea7.lampletters.core.model.LocaleTag.ZH_CN) {
                    season.labelZh
                } else {
                    season.labelEn
                },
                audioEnabled = settings.audioEnabled,
                opaque = settings.reduceTransparency,
                onWrite = ::openWritingDesk,
                onSettings = {
                    if (!mainModalOpen()) {
                        feedback.select()
                        controller.openSettings()
                    }
                },
                onToggleLocale = {
                    if (!mainModalOpen()) {
                        feedback.select()
                        controller.toggleLocale()
                    }
                },
                onCycleSeason = {
                    if (!mainModalOpen()) {
                        feedback.select()
                        controller.cycleSeason()
                    }
                },
                onToggleAudio = {
                    if (!mainModalOpen()) {
                        val next = !settings.audioEnabled
                        controller.setAudioEnabled(next)
                        if (next) feedback.select()
                    }
                },
            )
        }

        // 4. First-launch coach card.
        if (controller.onboardingVisible) {
            OnboardingCard(
                copy = copy,
                opaque = settings.reduceTransparency,
                locale = settings.locale,
                onLocaleChange = { controller.setLocale(it) },
                onStart = {
                    feedback.select()
                    // completeOnboarding() clears onboardingVisible synchronously,
                    // so the mainModalOpen() gate inside openLetter() passes.
                    controller.completeOnboarding()
                    // A-case onboarding 问题1/18:「开始读信」goes straight to the
                    // first openable letter (the first bundled classic on a fresh
                    // install) instead of only dismissing the card.
                    controller.deskPresentations().firstOrNull()?.letter?.let { openLetter(it) }
                },
            )
        }

        // 5. Load / corruption and persistence-write error banners.
        if (controller.loadNotice != null || controller.storageError != null) {
            Column(
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .padding(top = 88.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                controller.loadNotice?.let { notice ->
                    ErrorBanner(
                        message = notice,
                        copy = copy,
                        onDismiss = { controller.dismissLoadNotice() },
                        opaque = settings.reduceTransparency,
                    )
                }
                controller.storageError?.let { message ->
                    ErrorBanner(
                        message = message,
                        copy = copy,
                        onDismiss = { controller.dismissStorageError() },
                        opaque = settings.reduceTransparency,
                    )
                }
            }
        }

        // 6. Native Subwindows: settings (with About level) or locked-letter info.
        if (controller.subwindow == SubwindowState.Settings) {
            Subwindow(
                followViewpoints = followPoints,
                placement = SubwindowPlacement.Right,
                focusable = true,
            ) {
                SettingsPanel(
                    controller = controller,
                    copy = copy,
                    feedback = feedback,
                    onClose = { controller.closeSubwindow() },
                    // Onboarding 问题4: close the settings Subwindow first so the
                    // main-window coach card is the single modal layer; the back
                    // route in LampLettersController handles the guide dismissal.
                    onReplayOnboarding = {
                        controller.closeSubwindow()
                        controller.replayOnboarding()
                    },
                )
            }
        }
        val lockedInfo = controller.subwindow as? SubwindowState.LockedInfo
        if (lockedInfo != null) {
            Subwindow(
                followViewpoints = followPoints,
                placement = SubwindowPlacement.Right,
                focusable = true,
            ) {
                LockedLetterPanel(
                    controller = controller,
                    copy = copy,
                    feedback = feedback,
                    letterId = lockedInfo.letterId,
                    onClose = { controller.closeSubwindow() },
                )
            }
        }

        // 7. Main-window confirmation dialogs (clear all / delete sealed letter).
        when (val dialog = controller.confirmDialog) {
            is ConfirmDialogState.ClearAll -> LampConfirmDialog(
                title = copy.clearConfirmTitle,
                body = copy.clearConfirmBody,
                confirmText = copy.actionDelete,
                cancelText = copy.actionCancel,
                destructive = true,
                confirmEnabled = !confirmBusy,
                opaque = settings.reduceTransparency,
                onConfirm = {
                    if (confirmBusy) return@LampConfirmDialog
                    confirmBusy = true
                    feedback.destructive()
                    controller.clearAllUserData()
                    controller.dismissConfirm()
                },
                onDismiss = { controller.dismissConfirm() },
            )

            is ConfirmDialogState.DeleteLetter -> {
                val target = controller.letterById(dialog.letterId)
                LampConfirmDialog(
                    title = copy.deleteConfirmTitle,
                    body = copy.deleteConfirmBody(target?.title.orEmpty()),
                    confirmText = copy.actionDelete,
                    cancelText = copy.actionCancel,
                    destructive = true,
                    confirmEnabled = !confirmBusy,
                    opaque = settings.reduceTransparency,
                    onConfirm = {
                        if (confirmBusy) return@LampConfirmDialog
                        confirmBusy = true
                        feedback.destructive()
                        controller.deleteUserLetter(dialog.letterId)
                        controller.dismissConfirm()
                        controller.closeSubwindow()
                    },
                    onDismiss = { controller.dismissConfirm() },
                )
            }

            null -> Unit
        }

        // 8. Cross-window / controller toasts.
        LampToastHost(
            toast = controller.toast,
            bottomInset = 118.dp,
            opaque = settings.reduceTransparency,
        )
    }
}

/**
 * The renderable 2D content of the desk window inside the Spatial panel:
 * header (brand + season chip), the ordered envelope shelf, the lamp control
 * rail and stats card, and the reserved bottom strip for the action capsule.
 *
 * This tree contains no Spatial SDK panel/scene APIs (no `Augment` /
 * `Subwindow` / navigator / haptic locals), so it is the exact composable
 * rendered by the JVM Roborazzi screenshot tests with sample state. The real
 * [MainDeskScreen] hosts it inside the Spatial container and adds the native
 * Augment capsule and Subwindow/dialog layers around it.
 */
@Composable
internal fun DeskForegroundContent(
    controller: LampLettersController,
    copy: LampCopy,
    season: SeasonTheme,
    presentations: List<io.github.boulea7.lampletters.core.state.CardPresentation>,
    stats: io.github.boulea7.lampletters.core.stats.LetterStatistics,
    onOpenLetter: (Letter) -> Unit,
    onLockedDetails: (Letter) -> Unit,
    onCycleSeason: () -> Unit,
    onWriteFirstLetter: () -> Unit,
    onReload: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val settings = controller.settings
    // Main-window modal layers (confirm dialog or first-launch/replayed
    // onboarding) gate the background lamp sliders too: while a modal is open
    // the rail controls must not be keyboard-focusable or changeable
    // (interaction 问题8 modal focus gating).
    val modalOpen = controller.confirmDialog != null || controller.onboardingVisible
    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(LampTokens.WindowPadding),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        DeskHeader(
            copy = copy,
            season = season,
            locale = settings.locale,
            reduceTransparency = settings.reduceTransparency,
            onCycleSeason = onCycleSeason,
        )

        Row(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(20.dp),
        ) {
            // Letter shelf ------------------------------------------------
            val shelfListState = rememberLazyListState()
            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight(),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Text(
                    text = copy.letterShelfTitle,
                    fontSize = LampTokens.TitleSmSize,
                    fontWeight = LampTokens.StrongWeight,
                    color = LampTokens.Ink1,
                )
                if (!controller.ready) {
                    Box(modifier = Modifier.fillMaxWidth().height(300.dp), contentAlignment = Alignment.Center) {
                        Text(
                            text = copy.deskSubtitle,
                            fontSize = LampTokens.BodySize,
                            color = LampTokens.Ink2,
                        )
                    }
                } else if (presentations.isEmpty()) {
                    EmptyDeskCard(
                        copy = copy,
                        opaque = settings.reduceTransparency,
                        onWrite = onWriteFirstLetter,
                        onReload = onReload,
                    )
                } else {
                    EnvelopeShelfRow(
                        presentations = presentations,
                        copy = copy,
                        locale = settings.locale,
                        reduceMotion = settings.reduceMotion,
                        opaqueSurfaces = settings.reduceTransparency,
                        listState = shelfListState,
                        // The row takes every remaining vertical dp after the
                        // shelf title and footer, so the 640dp minimum window
                        // never overflows and collapses the footer (F1 tiers).
                        modifier = Modifier.weight(1f),
                        onOpenLetter = onOpenLetter,
                        onLockedDetails = onLockedDetails,
                    )
                }
                ShelfFooterRow(
                    copy = copy,
                    presentationCount = presentations.size,
                    listState = shelfListState,
                    opaque = settings.reduceTransparency,
                )
            }

            // Lamp control rail ------------------------------------------
            Column(
                modifier = Modifier.width(308.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                LampControlCard(
                    controller = controller,
                    copy = copy,
                    slidersEnabled = !modalOpen,
                )
                DeskStatsCard(
                    stats = stats,
                    copy = copy,
                    opaque = settings.reduceTransparency,
                )
            }
        }

        // Reserve space for the bottom Augment capsule.
        Spacer(modifier = Modifier.height(92.dp))
    }
}

/** Gap between shelf cards. */
private val SHELF_GAP = 20.dp
private val SHELF_CONTENT_PADDING_H = 4.dp
/** Width of the explicit third-card peek guaranteed by the adaptive formula. */
private val SHELF_PEEK_WIDTH = 64.dp
/**
 * Width of the true alpha-fade band at each shelf viewport edge. The band
 * covers the ~64dp peek so a card crossing the edge dissolves through a
 * gradient DstIn mask instead of being hard-clipped with half glyphs.
 */
private val SHELF_EDGE_FADE_WIDTH = 64.dp
/** Wider edge dissolve for English peek cards (Glass P2-10: Latin fragments). */
private val EN_SHELF_EDGE_FADE_WIDTH = 88.dp

/**
 * Adaptive envelope shelf (review F1): the old fixed 300dp cards + 20dp gaps
 * hard-clipped the third card at the LazyRow viewport (a ~20dp sliver at the
 * 1040dp minimum width, with the clipped card's Open button outside the view).
 * Card width is derived from the available shelf width so every supported
 * window size shows TWO complete cards plus a clear ~68dp peek of the next
 * card; a gradient alpha mask ([Modifier.shelfEdgeFadeMask]) dissolves the
 * peeking card at the viewport edge (right edge whenever more cards exist
 * ahead, left edge once the row is scrolled back), and the page dots in the
 * footer communicate that more letters exist. The peek card's CTA is never
 * the only visible action: the two full cards always carry their own buttons.
 *
 * The row height is not fixed either: the caller gives it `Modifier.weight(1f)`
 * inside the shelf Column, so at the 1040x640 minimum window the title, the
 * flexible row and the footer all fit without overflow (a fixed 348dp row
 * pushed the footer past the column edge and the Robolectric render collapsed
 * its pills to empty bars). Cards fill the row cross axis and their internal
 * weight spacer absorbs the height difference.
 *
 * The prev/next page arrows are NOT overlays on this row anymore: they live in
 * the footer pager cluster next to the page dots ([ShelfPagerCluster]), so a
 * 60dp control can never land on a card's title/meta text at any window tier.
 */
@Composable
private fun EnvelopeShelfRow(
    presentations: List<io.github.boulea7.lampletters.core.state.CardPresentation>,
    copy: LampCopy,
    locale: LocaleTag,
    reduceMotion: Boolean,
    opaqueSurfaces: Boolean,
    listState: LazyListState,
    modifier: Modifier = Modifier,
    onOpenLetter: (Letter) -> Unit,
    onLockedDetails: (Letter) -> Unit,
) {
    BoxWithConstraints(
        modifier = modifier.fillMaxWidth(),
    ) {
        // cardWidth = (width - horizontal content padding*2 - two inter-card
        // gaps - reserved peek) / 2. The third card then exposes a stable
        // ~SHELF_PEEK_WIDTH + a few dp segment at every width.
        val cardWidth = (
            maxWidth -
                SHELF_CONTENT_PADDING_H * 2 -
                SHELF_GAP * 2 -
                SHELF_PEEK_WIDTH
            ) / 2
        // Glass P2-10: in English the peeking card's Latin fragments are wider
        // and the 64dp fade band left word fragments half-visible; widen the
        // dissolve band for EN only (CJK glyphs fit the default band).
        val fadeWidth = if (locale == LocaleTag.EN_US) EN_SHELF_EDGE_FADE_WIDTH else SHELF_EDGE_FADE_WIDTH
        // Edge masks follow the scroll position: the end (right in LTR) edge
        // fades while another card is peeking ahead; the start (left in LTR)
        // edge only fades after the row has scrolled away from its first item,
        // so the fully visible first card is never washed out at rest.
        val fadeAtStart = listState.canScrollBackward
        val fadeAtEnd = listState.canScrollForward
        LazyRow(
            state = listState,
            modifier = Modifier
                .fillMaxSize()
                .shelfEdgeFadeMask(
                    fadeWidth = fadeWidth,
                    fadeAtStart = fadeAtStart,
                    fadeAtEnd = fadeAtEnd,
                ),
            contentPadding = PaddingValues(
                horizontal = SHELF_CONTENT_PADDING_H,
                vertical = 6.dp,
            ),
            horizontalArrangement = Arrangement.spacedBy(SHELF_GAP),
        ) {
            items(items = presentations, key = { it.letter.id }) { presentation ->
                EnvelopeCard(
                    presentation = presentation,
                    copy = copy,
                    locale = locale,
                    reduceMotion = reduceMotion,
                    opaqueSurfaces = opaqueSurfaces,
                    onOpen = onOpenLetter,
                    onLockedDetails = onLockedDetails,
                    modifier = Modifier.width(cardWidth),
                )
            }
        }
    }
}

/**
 * Fades the shelf list's own pixels to transparent across a [fadeWidth] band
 * at the start/end viewport edges.
 *
 * The mask is a horizontal alpha ramp painted with [BlendMode.DstIn] inside an
 * offscreen [graphicsLayer], so it multiplies only the LazyRow content (cards,
 * envelopes, CTAs and their shadows); the procedural desk scene and the lamp
 * layers behind/above the shelf are untouched and show through the dissolved
 * edge. This replaces the earlier color-wash overlay, which only lightened the
 * clipped glyphs toward a fixed paper color and left a hard seam where the
 * wash ended against the desk backdrop. With the mask, a card crossing the
 * edge reaches zero alpha exactly at the LazyRow clip boundary, so no half
 * character or hard vertical cut is visible.
 */
private fun Modifier.shelfEdgeFadeMask(
    fadeWidth: Dp,
    fadeAtStart: Boolean,
    fadeAtEnd: Boolean,
): Modifier = this
    .graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
    .drawWithContent {
        drawContent()
        val bandPx = fadeWidth.toPx()
        val widthPx = size.width
        val heightPx = size.height
        if (fadeAtEnd && widthPx > bandPx) {
            // Mask alpha is opaque at the inner side of the band and ramps to
            // zero at the viewport edge: the peeking card dissolves outward.
            val bandStart = widthPx - bandPx
            drawRect(
                brush = Brush.horizontalGradient(
                    0f to Color.White,
                    1f to Color.Transparent,
                    startX = bandStart,
                    endX = widthPx,
                ),
                topLeft = Offset(bandStart, 0f),
                size = Size(bandPx, heightPx),
                blendMode = BlendMode.DstIn,
            )
        }
        if (fadeAtStart && widthPx > bandPx) {
            // Mirrored ramp for the edge the row scrolls under.
            drawRect(
                brush = Brush.horizontalGradient(
                    0f to Color.Transparent,
                    1f to Color.White,
                    startX = 0f,
                    endX = bandPx,
                ),
                topLeft = Offset(0f, 0f),
                size = Size(bandPx, heightPx),
                blendMode = BlendMode.DstIn,
            )
        }
    }

/**
 * Shelf footer: the gaze/pinch teaching hint in a warm glass pill (review F6:
 * bare Ink2 text on the brown desk measured only ~2.2:1) on the left and the
 * pager cluster on the right — the prev/next round arrows flanking the
 * tappable page-dot capsule. All three navigation channels (drag, dots,
 * arrows) drive the same [LazyListState]; the arrows live in this row rather
 * than overlaying the card row so no control can cross card text at any window
 * tier (store defect: the old CenterStart/CenterEnd overlays landed on the
 * first card's title/meta, and the disabled left arrow's internal alpha left
 * a stray faint chevron).
 */
@Composable
private fun ShelfFooterRow(
    copy: LampCopy,
    presentationCount: Int,
    listState: LazyListState,
    opaque: Boolean,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Row(
            modifier = Modifier
                .lampGlassSurface(
                    shape = RoundedCornerShape(LampTokens.RadiusPill),
                    fill = LampTokens.GlassChromeStrong,
                    opaque = opaque,
                )
                .padding(horizontal = 16.dp, vertical = 7.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Icon(
                imageVector = PicoIcons.Outlined.Eye,
                contentDescription = null,
                tint = LampTokens.Ink2,
                modifier = Modifier.size(18.dp),
            )
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = copy.dwellHint,
                    fontSize = LampTokens.MetaSize,
                    fontWeight = LampTokens.BodyWeight,
                    color = LampTokens.Ink1,
                )
                Text(
                    text = copy.shelfSwipeHint,
                    fontSize = LampTokens.MetaSize,
                    fontWeight = LampTokens.BodyWeight,
                    color = LampTokens.Ink2,
                )
            }
        }
        if (presentationCount > 1) {
            ShelfPagerCluster(
                copy = copy,
                count = presentationCount,
                listState = listState,
                opaque = opaque,
            )
        }
    }
}

/**
 * The shelf's page-navigation cluster: a 60dp prev arrow, the page-dot pill
 * and a 60dp next arrow in one compact row. The arrows keep the original
 * stepping logic (one item per activation, clamped to the page range) and the
 * [LazyListState.canScrollBackward]/[LazyListState.canScrollForward] gating;
 * the content descriptions are the same `shelfScrollPrevCd`/
 * `shelfScrollNextCd` contract used by the old overlay IconButtons.
 */
@Composable
private fun ShelfPagerCluster(
    copy: LampCopy,
    count: Int,
    listState: LazyListState,
    opaque: Boolean,
) {
    val scope = rememberCoroutineScope()
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        ShelfPageArrow(
            imageVector = PicoIcons.Outlined.ArrowLeft,
            contentDescription = copy.shelfScrollPrevCd,
            enabled = listState.canScrollBackward,
            onClick = {
                val target = (listState.firstVisibleItemIndex - 1)
                    .coerceIn(0, count - 1)
                scope.launch { listState.animateScrollToItem(target) }
            },
        )
        ShelfPageDots(
            count = count,
            listState = listState,
            opaque = opaque,
            copy = copy,
        )
        ShelfPageArrow(
            imageVector = PicoIcons.Outlined.ArrowRight,
            contentDescription = copy.shelfScrollNextCd,
            enabled = listState.canScrollForward,
            onClick = {
                val target = (listState.firstVisibleItemIndex + 1)
                    .coerceIn(0, count - 1)
                scope.launch { listState.animateScrollToItem(target) }
            },
        )
    }
}

/**
 * Round shelf page arrow with an explicit enabled/disabled treatment. The
 * whole 60dp box is the hit target (the minimum gaze/pinch/keyboard target);
 * the glass disc fills it. Unlike the PICO [IconButton]'s internal disabled
 * alpha (which faded the container to near-invisible and left a stray
 * chevron over the cards), the disabled state here keeps a muted but clearly
 * round disc with a legible Ink3 chevron, and `clickable(enabled = false)`
 * exposes the standard Disabled semantics.
 */
@Composable
private fun ShelfPageArrow(
    imageVector: androidx.compose.ui.graphics.vector.ImageVector,
    contentDescription: String,
    enabled: Boolean,
    onClick: () -> Unit,
) {
    Box(
        modifier = Modifier
            .size(60.dp)
            .lampGlassSurface(
                shape = CircleShape,
                fill = if (enabled) {
                    LampTokens.GlassChromeStrong
                } else {
                    // Replaces (not multiplies) the token alpha: a 60% warm
                    // cream disc that stays visibly round over the brown desk.
                    LampTokens.GlassChromeStrong.copy(alpha = SHELF_ARROW_DISABLED_FILL_ALPHA)
                },
                elevation = if (enabled) 6.dp else 0.dp,
            )
            .clickable(
                enabled = enabled,
                role = Role.Button,
                onClick = onClick,
            )
            .semantics { this.contentDescription = contentDescription },
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = imageVector,
            contentDescription = null,
            tint = if (enabled) LampTokens.Ink1 else LampTokens.Ink3,
            modifier = Modifier.size(24.dp),
        )
    }
}

/** Disabled arrow disc fill alpha (see [ShelfPageArrow]). */
private const val SHELF_ARROW_DISABLED_FILL_ALPHA = 0.6f

@Composable
private fun ShelfPageDots(
    count: Int,
    listState: LazyListState,
    opaque: Boolean,
    copy: LampCopy,
) {
    val scope = rememberCoroutineScope()
    val activeIndex by remember {
        derivedStateOf { listState.firstVisibleItemIndex.coerceIn(0, (count - 1).coerceAtLeast(0)) }
    }
    Row(
        modifier = Modifier
            .lampGlassSurface(
                shape = RoundedCornerShape(LampTokens.RadiusPill),
                fill = LampTokens.GlassChromeStrong,
                opaque = opaque,
            )
            .padding(horizontal = 12.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        repeat(count) { index ->
            val active = index == activeIndex
            // 40dp tap box around each visual dot (not lampHitTarget's 60dp:
            // N letters would blow the page-dot capsule width). The semantics
            // label names the letter; tapping animates the shelf to that page.
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .semantics {
                        contentDescription = copy.shelfPageLabel(index + 1)
                    }
                    .clickable(
                        role = Role.Button,
                        onClick = {
                            scope.launch { listState.animateScrollToItem(index) }
                        },
                    ),
                contentAlignment = Alignment.Center,
            ) {
                Box(
                    modifier = Modifier
                        .then(
                            if (active) {
                                Modifier
                                    .width(16.dp)
                                    .height(8.dp)
                            } else {
                                Modifier.size(8.dp)
                            },
                        )
                        .clip(CircleShape)
                        .background(if (active) LampTokens.Accent else Color(0x595E5240)),
                )
            }
        }
    }
}

@Composable
private fun DeskHeader(
    copy: LampCopy,
    season: SeasonTheme,
    locale: io.github.boulea7.lampletters.core.model.LocaleTag,
    reduceTransparency: Boolean,
    onCycleSeason: () -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        // Warm illustrated brand tile (same lamp + envelope + 灯 seal motif as
        // store/icon-1024.jpg) instead of the old near-black bulb tile (F5).
        LampBrandMark()
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = copy.brandWordmark,
                fontSize = LampTokens.DisplaySize,
                fontWeight = LampTokens.StrongWeight,
                color = LampTokens.Ink1,
            )
            Text(
                text = copy.deskSubtitle,
                fontSize = LampTokens.MetaSize,
                fontWeight = LampTokens.BodyWeight,
                // F6: Ink3 measured ~4.4-4.5:1 over the seasonal window; Ink2
                // stays comfortably above 4.5:1 on every season's sky/wall.
                color = LampTokens.Ink2,
            )
        }
        // Season chip is a real cycle control (onboarding finding 8 / interaction
        // finding 12): the capsule season button was the only cycle path and the
        // header chip looked like a static label. The explicit content
        // description names the cycle action for accessibility (问题7).
        Row(
            modifier = Modifier
                .lampHitTarget()
                .clickable(role = Role.Button, onClick = onCycleSeason)
                .semantics { contentDescription = copy.capsuleSeasonCd }
                .lampGlassSurface(
                    shape = RoundedCornerShape(LampTokens.RadiusPill),
                    fill = LampTokens.GlassCard,
                    opaque = reduceTransparency,
                )
                .padding(horizontal = 18.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            SeasonIcon(
                season = season.season,
                tint = season.Accent,
                modifier = Modifier.size(22.dp),
            )
            Text(
                text = if (locale == io.github.boulea7.lampletters.core.model.LocaleTag.ZH_CN) season.labelZh else season.labelEn,
                fontSize = LampTokens.BodySize,
                fontWeight = LampTokens.StrongWeight,
                color = LampTokens.Ink1,
            )
        }
    }
}

@Composable
private fun LampControlCard(
    controller: LampLettersController,
    copy: LampCopy,
    slidersEnabled: Boolean = true,
) {
    val settings = controller.settings
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .lampGlassSurface(
                shape = RoundedCornerShape(LampTokens.RadiusPanel),
                fill = LampTokens.GlassCard,
                opaque = settings.reduceTransparency,
            )
            .padding(LampTokens.CardPadding),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Icon(
                imageVector = PicoIcons.Filled.Bulb,
                contentDescription = null,
                tint = LampTokens.AccentPressed,
                modifier = Modifier.size(22.dp),
            )
            Text(
                text = copy.lampCardTitle,
                fontSize = LampTokens.TitleSmSize,
                fontWeight = LampTokens.StrongWeight,
                color = LampTokens.Ink1,
            )
        }
        LampSliderRow(
            label = copy.settingLampBrightness,
            valueText = "${(settings.lampBrightness * 100).roundToInt()}%",
            value = settings.lampBrightness,
            range = 0f..1f,
            onChange = controller::setLampBrightness,
            enabled = slidersEnabled,
        )
        LampSliderRow(
            label = copy.settingColorTemp,
            valueText = "${settings.lampColorTempK}K",
            value = settings.lampColorTempK.toFloat(),
            range = 2200f..4000f,
            onChange = { controller.setLampColorTempK(it.roundToInt()) },
            enabled = slidersEnabled,
        )
        // F9: short endpoint labels with wrapping protection so the two ends
        // never touch in the 268dp content width of the 308dp rail (and under
        // larger system font scales / longer locales). Glass P2-4: the English
        // endpoints were long enough to leave almost no margin; each end now
        // owns half the row with ellipsis as the last-resort guard.
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(
                text = copy.tempWarmEnd,
                fontSize = LampTokens.MetaSize,
                color = LampTokens.Ink2,
                maxLines = 1,
                modifier = Modifier.weight(1f),
                textAlign = TextAlign.Start,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = copy.tempNeutralEnd,
                fontSize = LampTokens.MetaSize,
                color = LampTokens.Ink2,
                maxLines = 1,
                modifier = Modifier.weight(1f),
                textAlign = TextAlign.End,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun LampSliderRow(
    label: String,
    valueText: String,
    value: Float,
    range: ClosedFloatingPointRange<Float>,
    onChange: (Float) -> Unit,
    enabled: Boolean = true,
) {
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(label, fontSize = LampTokens.MetaSize, fontWeight = LampTokens.BodyWeight, color = LampTokens.Ink2)
            Text(valueText, fontSize = LampTokens.MetaSize, fontWeight = LampTokens.StrongWeight, color = LampTokens.AccentPressed)
        }
        LampSlider(
            value = value,
            onValueChange = onChange,
            valueRange = range,
            modifier = Modifier.fillMaxWidth(),
            enabled = enabled,
        )
    }
}

@Composable
private fun DeskStatsCard(
    stats: io.github.boulea7.lampletters.core.stats.LetterStatistics,
    copy: LampCopy,
    opaque: Boolean,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .lampGlassSurface(
                shape = RoundedCornerShape(LampTokens.RadiusPanel),
                fill = LampTokens.GlassCard,
                opaque = opaque,
            )
            .padding(LampTokens.CardPadding),
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        StatBlock(value = stats.totalLetters, label = copy.statTotal)
        StatBlock(value = stats.sealedLockedCount, label = copy.cardSealedBadge)
        StatBlock(value = stats.openedCount, label = copy.cardReadBadge)
    }
}

@Composable
private fun StatBlock(value: Int, label: String) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(
            text = value.toString(),
            fontSize = LampTokens.TitleSize,
            fontWeight = LampTokens.StrongWeight,
            color = LampTokens.AccentPressed,
        )
        Text(
            text = label,
            fontSize = LampTokens.MetaSize,
            fontWeight = LampTokens.BodyWeight,
            // Glass P1-2: Ink3 #6B6354 measured ~4.25:1 on the sampled stat
            // card paper #E2D9CD; Ink2 #4C463C is ~6.7:1 (LampTokenContrastTest).
            color = LampTokens.Ink2,
        )
    }
}

@Composable
internal fun DeskCapsule(
    copy: LampCopy,
    season: Season,
    seasonLabel: String,
    audioEnabled: Boolean,
    opaque: Boolean,
    onWrite: () -> Unit,
    onSettings: () -> Unit,
    onToggleLocale: () -> Unit,
    onCycleSeason: () -> Unit,
    onToggleAudio: () -> Unit,
) {
    Row(
        modifier = Modifier
            .lampGlassSurface(
                shape = RoundedCornerShape(LampTokens.RadiusPill),
                fill = LampTokens.GlassChrome,
                opaque = opaque,
                elevation = 10.dp,
            )
            .padding(horizontal = 12.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        val seasonAccent = SeasonTheme.forSeason(season).Accent
        LampPrimaryButton(
            text = copy.capsuleWrite,
            onClick = onWrite,
            leadingIcon = PicoIcons.Outlined.Edit,
            iconContentDescription = copy.capsuleWrite,
        )
        LampGlassButton(
            text = copy.capsuleSettings,
            onClick = onSettings,
            leadingIcon = PicoIcons.Filled.Gear,
            iconContentDescription = copy.capsuleSettings,
        )
        LampGlassButton(
            text = copy.capsuleLangOther,
            onClick = onToggleLocale,
        )
        LampGlassButton(
            text = seasonLabel,
            onClick = onCycleSeason,
            iconContentDescription = copy.capsuleSeasonCd,
            // leadingContent (the per-season Canvas icon) drops
            // iconContentDescription, so set the whole-button description too
            // (interaction 问题7).
            contentDescription = copy.capsuleSeasonCd,
            leadingContent = {
                SeasonIcon(
                    season = season,
                    tint = seasonAccent,
                    modifier = Modifier.size(22.dp),
                )
            },
        )
        IconButton(
            onClick = onToggleAudio,
            modifier = Modifier.lampHitTarget(),
            colors = ButtonDefaults.buttonColors(
                containerColor = LampTokens.GlassChromeStrong,
                contentColor = LampTokens.Ink1,
            ),
            shape = RoundedCornerShape(LampTokens.RadiusControl),
        ) {
            Icon(
                imageVector = if (audioEnabled) PicoIcons.Filled.VolumeLoud else PicoIcons.Filled.VolumeNone,
                contentDescription = if (audioEnabled) copy.capsuleSoundOnCd else copy.capsuleSoundOffCd,
                tint = LampTokens.Ink1,
                modifier = Modifier.size(24.dp),
            )
        }
    }
}

@Composable
internal fun OnboardingCard(
    copy: LampCopy,
    opaque: Boolean,
    locale: LocaleTag,
    onLocaleChange: (LocaleTag) -> Unit,
    onStart: () -> Unit,
) {
    val scrimInteraction = remember { MutableInteractionSource() }
    Box(modifier = Modifier.fillMaxSize()) {
        // Consume background input so the Augment capsule and desk controls
        // behind the first-launch card cannot be activated before Start.
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color(0x333A3226))
                .clickable(
                    interactionSource = scrimInteraction,
                    indication = null,
                    role = Role.Button,
                    onClick = { /* modal scrim: no dismiss on tap */ },
                ),
        )
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(48.dp),
            contentAlignment = Alignment.Center,
        ) {
            Column(
                modifier = Modifier
                    .width(620.dp)
                    .lampGlassSurface(
                        shape = RoundedCornerShape(LampTokens.RadiusWindow),
                        fill = LampTokens.GlassWindowStrong,
                        opaque = opaque,
                        elevation = 16.dp,
                    )
                    .padding(LampTokens.WindowPadding)
                    // A-case copy is deliberately long (esp. English); let the
                    // card scroll instead of overflowing the 680dp window.
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(LampTokens.GapMin),
            ) {
                Text(
                    text = copy.onboardingTitle,
                    fontSize = LampTokens.DisplaySize,
                    fontWeight = LampTokens.StrongWeight,
                    color = LampTokens.Ink1,
                )
                Text(
                    text = copy.brandTagline,
                    fontSize = LampTokens.MetaSize,
                    fontWeight = LampTokens.BodyWeight,
                    color = LampTokens.Ink2,
                )
                OnboardingLine(copy.onboardingLine1)
                OnboardingLine(copy.onboardingLine2)
                OnboardingLine(copy.onboardingLine3)
                // In-card language switch (onboarding 问题2): the bottom capsule's
                // locale button is gated by the modal scrim while onboarding is up,
                // so the choice must be reachable inside the card itself.
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    if (locale == LocaleTag.ZH_CN) {
                        LampPrimaryButton(
                            text = copy.languageZh,
                            onClick = { onLocaleChange(LocaleTag.ZH_CN) },
                            modifier = Modifier.weight(1f),
                        )
                    } else {
                        LampGlassButton(
                            text = copy.languageZh,
                            onClick = { onLocaleChange(LocaleTag.ZH_CN) },
                            modifier = Modifier.weight(1f),
                        )
                    }
                    if (locale == LocaleTag.EN_US) {
                        LampPrimaryButton(
                            text = copy.languageEn,
                            onClick = { onLocaleChange(LocaleTag.EN_US) },
                            modifier = Modifier.weight(1f),
                        )
                    } else {
                        LampGlassButton(
                            text = copy.languageEn,
                            onClick = { onLocaleChange(LocaleTag.EN_US) },
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
                LampPrimaryButton(
                    text = copy.onboardingStart,
                    onClick = onStart,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }
    }
}

@Composable
private fun OnboardingLine(text: String) {
    Text(
        text = text,
        fontSize = LampTokens.BodySize,
        fontWeight = LampTokens.BodyWeight,
        color = LampTokens.Ink2,
    )
}

@Composable
private fun EmptyDeskCard(
    copy: LampCopy,
    opaque: Boolean,
    onWrite: () -> Unit,
    onReload: () -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            // Grow with the action row instead of a fixed 300dp that could
            // squeeze the buttons at large font scales / long locales.
            .heightIn(min = 300.dp)
            .lampGlassSurface(
                shape = RoundedCornerShape(LampTokens.RadiusPanel),
                fill = LampTokens.GlassCard,
                opaque = opaque,
            )
            .padding(LampTokens.WindowPadding),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(
            text = copy.emptyDeskTitle,
            fontSize = LampTokens.TitleSize,
            fontWeight = LampTokens.StrongWeight,
            color = LampTokens.Ink1,
            textAlign = TextAlign.Center,
        )
        Spacer(modifier = Modifier.height(12.dp))
        Text(
            text = copy.emptyDeskBody,
            fontSize = LampTokens.BodySize,
            fontWeight = LampTokens.BodyWeight,
            color = LampTokens.Ink2,
            textAlign = TextAlign.Center,
        )
        Spacer(modifier = Modifier.height(20.dp))
        // Onboarding 问题12: the unique empty state must offer a real action
        // (write the first letter) plus the recovery reload instead of a dead
        // end with only explanatory copy.
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            LampPrimaryButton(
                text = copy.emptyDeskActionWrite,
                onClick = onWrite,
                modifier = Modifier.weight(1f),
            )
            LampGlassButton(
                text = copy.emptyDeskActionReload,
                onClick = onReload,
                modifier = Modifier.weight(1f),
            )
        }
    }
}

@Composable
private fun ErrorBanner(
    message: String,
    copy: LampCopy,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
    opaque: Boolean = false,
) {
    Row(
        modifier = modifier
            .width(640.dp)
            .lampGlassSurface(
                shape = RoundedCornerShape(LampTokens.RadiusPanel),
                fill = LampTokens.GlassWindowStrong,
                opaque = opaque,
                elevation = 12.dp,
            )
            .padding(LampTokens.CardPadding),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(LampTokens.GapMin),
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = copy.errorLoadTitle,
                fontSize = LampTokens.BodySize,
                fontWeight = LampTokens.StrongWeight,
                color = LampTokens.Danger,
            )
            Text(
                text = message,
                fontSize = LampTokens.MetaSize,
                fontWeight = LampTokens.BodyWeight,
                color = LampTokens.Ink2,
            )
        }
        LampGlassButton(text = copy.errorDismiss, onClick = onDismiss)
    }
}
