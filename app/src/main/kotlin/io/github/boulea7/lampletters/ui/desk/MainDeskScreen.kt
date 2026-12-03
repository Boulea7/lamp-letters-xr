package io.github.boulea7.lampletters.ui.desk

import android.os.Bundle
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.pico.spatial.ui.design.Icon
import com.pico.spatial.ui.design.IconButton
import com.pico.spatial.ui.design.ButtonDefaults
import com.pico.spatial.ui.design.Text
import com.pico.spatial.ui.design.icons.PicoIcons
import com.pico.spatial.ui.design.icons.filled.Bulb
import com.pico.spatial.ui.design.icons.filled.Gear
import com.pico.spatial.ui.design.icons.filled.Sun
import com.pico.spatial.ui.design.icons.filled.VolumeLoud
import com.pico.spatial.ui.design.icons.filled.VolumeNone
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
import io.github.boulea7.lampletters.ui.common.LampToastHost
import io.github.boulea7.lampletters.ui.settings.LockedLetterPanel
import io.github.boulea7.lampletters.ui.settings.SettingsPanel
import kotlinx.coroutines.delay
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
                onStart = {
                    feedback.select()
                    controller.completeOnboarding()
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
    modifier: Modifier = Modifier,
) {
    val settings = controller.settings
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
        )

        Row(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(20.dp),
        ) {
            // Letter shelf ------------------------------------------------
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
                            color = LampTokens.Ink3,
                        )
                    }
                } else if (presentations.isEmpty()) {
                    EmptyDeskCard(copy = copy, opaque = settings.reduceTransparency)
                } else {
                    LazyRow(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(348.dp),
                        contentPadding = PaddingValues(horizontal = 4.dp, vertical = 6.dp),
                        horizontalArrangement = Arrangement.spacedBy(20.dp),
                    ) {
                        items(items = presentations, key = { it.letter.id }) { presentation ->
                            EnvelopeCard(
                                presentation = presentation,
                                copy = copy,
                                reduceMotion = settings.reduceMotion,
                                opaqueSurfaces = settings.reduceTransparency,
                                onOpen = onOpenLetter,
                                onLockedDetails = onLockedDetails,
                            )
                        }
                    }
                }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Icon(
                        imageVector = PicoIcons.Outlined.Eye,
                        contentDescription = null,
                        tint = LampTokens.Ink3,
                        modifier = Modifier.size(18.dp),
                    )
                    Text(
                        text = copy.dwellHint,
                        fontSize = LampTokens.MetaSize,
                        fontWeight = LampTokens.BodyWeight,
                        color = LampTokens.Ink2,
                    )
                }
            }

            // Lamp control rail ------------------------------------------
            Column(
                modifier = Modifier.width(308.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                LampControlCard(controller = controller, copy = copy)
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

@Composable
private fun DeskHeader(
    copy: LampCopy,
    season: SeasonTheme,
    locale: io.github.boulea7.lampletters.core.model.LocaleTag,
    reduceTransparency: Boolean,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Box(
            modifier = Modifier
                .size(52.dp)
                .clip(RoundedCornerShape(16.dp))
                .background(LampTokens.PrimaryButtonGradient),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = PicoIcons.Filled.Bulb,
                contentDescription = null,
                tint = LampTokens.InkOnDark,
                modifier = Modifier.size(28.dp),
            )
        }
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
                color = LampTokens.Ink3,
            )
        }
        Row(
            modifier = Modifier.lampGlassSurface(
                shape = RoundedCornerShape(LampTokens.RadiusPill),
                fill = LampTokens.GlassCard,
                opaque = reduceTransparency,
            ).padding(horizontal = 18.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Icon(
                imageVector = PicoIcons.Filled.Sun,
                contentDescription = null,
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
private fun LampControlCard(controller: LampLettersController, copy: LampCopy) {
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
        )
        LampSliderRow(
            label = copy.settingColorTemp,
            valueText = "${settings.lampColorTempK}K",
            value = settings.lampColorTempK.toFloat(),
            range = 2200f..4000f,
            onChange = { controller.setLampColorTempK(it.roundToInt()) },
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(copy.tempWarmEnd, fontSize = LampTokens.MetaSize, color = LampTokens.Ink3)
            Text(copy.tempNeutralEnd, fontSize = LampTokens.MetaSize, color = LampTokens.Ink3)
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
) {
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(label, fontSize = LampTokens.MetaSize, fontWeight = LampTokens.BodyWeight, color = LampTokens.Ink2)
            Text(valueText, fontSize = LampTokens.MetaSize, fontWeight = LampTokens.StrongWeight, color = LampTokens.AccentPressed)
        }
        com.pico.spatial.ui.design.Slider(
            value = value,
            onValueChange = onChange,
            modifier = Modifier
                .fillMaxWidth()
                .lampHitTarget(),
            valueRange = range,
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
            color = LampTokens.Ink3,
        )
    }
}

@Composable
internal fun DeskCapsule(
    copy: LampCopy,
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
            leadingIcon = PicoIcons.Filled.Sun,
            iconContentDescription = copy.capsuleSeasonCd,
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
private fun OnboardingCard(copy: LampCopy, opaque: Boolean, onStart: () -> Unit) {
    val scrimInteraction = remember { MutableInteractionSource() }
    Box(modifier = Modifier.fillMaxSize()) {
        // Consume background input so the Augment capsule and desk controls
        // behind the first-launch card cannot be activated before Begin.
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color(0x333A3226))
                .clickable(
                    interactionSource = scrimInteraction,
                    indication = null,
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
                    .padding(LampTokens.WindowPadding),
                verticalArrangement = Arrangement.spacedBy(LampTokens.GapMin),
            ) {
                Text(
                    text = copy.onboardingTitle,
                    fontSize = LampTokens.DisplaySize,
                    fontWeight = LampTokens.StrongWeight,
                    color = LampTokens.Ink1,
                )
                OnboardingLine(copy.onboardingLine1)
                OnboardingLine(copy.onboardingLine2)
                OnboardingLine(copy.onboardingLine3)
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
private fun EmptyDeskCard(copy: LampCopy, opaque: Boolean) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .height(300.dp)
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
        )
        Spacer(modifier = Modifier.height(12.dp))
        Text(
            text = copy.emptyDeskBody,
            fontSize = LampTokens.BodySize,
            fontWeight = LampTokens.BodyWeight,
            color = LampTokens.Ink2,
        )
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
