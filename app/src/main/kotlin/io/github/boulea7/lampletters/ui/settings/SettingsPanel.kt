package io.github.boulea7.lampletters.ui.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.pico.spatial.ui.design.Icon
import com.pico.spatial.ui.design.Switch
import com.pico.spatial.ui.design.Text
import com.pico.spatial.ui.design.icons.PicoIcons
import com.pico.spatial.ui.design.icons.filled.Clock
import com.pico.spatial.ui.design.icons.filled.Lock
import com.pico.spatial.ui.design.icons.outlined.ArrowLeft
import com.pico.spatial.ui.design.icons.outlined.Book
import com.pico.spatial.ui.design.icons.outlined.Delete
import com.pico.spatial.ui.design.icons.outlined.Eye
import io.github.boulea7.lampletters.core.model.LocaleTag
import io.github.boulea7.lampletters.core.model.Season
import io.github.boulea7.lampletters.core.rules.ReadingTypography
import io.github.boulea7.lampletters.core.time.Countdowns
import io.github.boulea7.lampletters.core.time.LocalDates
import io.github.boulea7.lampletters.i18n.LampCopy
import io.github.boulea7.lampletters.spatial.LampFeedback
import io.github.boulea7.lampletters.state.LampLettersController
import io.github.boulea7.lampletters.tokens.LampTokens
import io.github.boulea7.lampletters.tokens.lampGlassSurface
import io.github.boulea7.lampletters.tokens.lampHitTarget
import io.github.boulea7.lampletters.ui.common.LampGlassButton
import io.github.boulea7.lampletters.ui.common.LampMetaLine
import io.github.boulea7.lampletters.ui.common.LampPrimaryButton
import io.github.boulea7.lampletters.ui.common.LampSlider
import java.time.ZoneId
import java.util.Locale
import kotlin.math.roundToInt

/**
 * The right-side settings Subwindow content (SPEC §5/§6.8). Every change is
 * applied immediately through the controller and persisted by the prefs
 * adapter; the About page is a second in-panel level with its own back path.
 */
@Composable
fun SettingsPanel(
    controller: LampLettersController,
    copy: LampCopy,
    onReplayOnboarding: () -> Unit,
    feedback: LampFeedback? = null,
    onClose: () -> Unit,
    scrollState: ScrollState = rememberScrollState(),
) {
    Column(
        modifier = Modifier
            .width(LampTokens.SubwindowWidth)
            .lampGlassSurface(
                shape = RoundedCornerShape(LampTokens.RadiusWindow),
                fill = LampTokens.GlassWindow,
                opaque = controller.settings.reduceTransparency,
                elevation = 12.dp,
            )
            .padding(LampTokens.WindowPadding),
        verticalArrangement = Arrangement.spacedBy(LampTokens.GapMin),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(LampTokens.GapMin),
        ) {
            Text(
                text = if (controller.settingsAboutOpen) copy.aboutTitle else copy.settingsTitle,
                fontSize = LampTokens.TitleSize,
                fontWeight = LampTokens.StrongWeight,
                color = LampTokens.Ink1,
                modifier = Modifier.weight(1f),
            )
            if (!controller.settingsAboutOpen) {
                LampPrimaryButton(text = copy.settingsDone, onClick = {
                    feedback?.close()
                    onClose()
                })
            }
        }

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = 600.dp)
                .verticalScroll(scrollState),
            verticalArrangement = Arrangement.spacedBy(LampTokens.SectionGap),
        ) {
            if (controller.settingsAboutOpen) {
                AboutContent(
                    controller = controller,
                    copy = copy,
                    feedback = feedback,
                )
            } else {
                SettingsMainContent(
                    controller = controller,
                    copy = copy,
                    feedback = feedback,
                    onReplayOnboarding = onReplayOnboarding,
                )
            }
        }
    }
}

@Composable
private fun SettingsMainContent(
    controller: LampLettersController,
    copy: LampCopy,
    feedback: LampFeedback?,
    onReplayOnboarding: () -> Unit,
) {
    val settings = controller.settings

    // Language -------------------------------------------------------------
    SettingsSection(copy.settingsLanguage) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(LampTokens.GapMin),
        ) {
            LanguageChoice(
                label = copy.languageZh,
                selected = settings.locale == LocaleTag.ZH_CN,
                modifier = Modifier.weight(1f),
                onClick = {
                    feedback?.select()
                    controller.setLocale(LocaleTag.ZH_CN)
                },
            )
            LanguageChoice(
                label = copy.languageEn,
                selected = settings.locale == LocaleTag.EN_US,
                modifier = Modifier.weight(1f),
                onClick = {
                    feedback?.select()
                    controller.setLocale(LocaleTag.EN_US)
                },
            )
        }
    }

    // Toggles --------------------------------------------------------------
    ToggleRow(
        title = copy.settingReduceTransparency,
        checked = settings.reduceTransparency,
        onCheckedChange = { controller.setReduceTransparency(it) },
        contentDescription = copy.settingReduceTransparency,
    )
    ToggleRow(
        title = copy.settingSound,
        checked = settings.audioEnabled,
        onCheckedChange = { controller.setAudioEnabled(it) },
        contentDescription = copy.settingSound,
    )
    ToggleRow(
        title = copy.settingHaptics,
        checked = settings.hapticsEnabled,
        onCheckedChange = { controller.setHapticsEnabled(it) },
        contentDescription = copy.settingHaptics,
    )
    ToggleRow(
        title = copy.settingReduceMotion,
        checked = settings.reduceMotion,
        onCheckedChange = { controller.setReduceMotion(it) },
        contentDescription = copy.settingReduceMotion,
    )

    // Reader typography ----------------------------------------------------
    val fontSp = ReadingTypography.fontSizeSp(settings)
    SliderSection(
        title = copy.settingReaderFontSize,
        valueText = copy.readerFontSize(fontSp.roundToInt()),
        value = fontSp,
        range = ReadingTypography.MIN_FONT_SIZE_SP..ReadingTypography.MAX_FONT_SIZE_SP,
        onValueChange = { controller.setFontSizeSp(it) },
    )
    SliderSection(
        title = copy.settingLineSpacing,
        valueText = copy.readerLineSpacing(String.format(Locale.US, "%.1f", settings.lineSpacing)),
        value = settings.lineSpacing,
        range = ReadingTypography.MIN_LINE_SPACING..ReadingTypography.MAX_LINE_SPACING,
        onValueChange = { controller.setLineSpacing(it) },
    )

    // Lamp -----------------------------------------------------------------
    SliderSection(
        title = copy.settingLampBrightness,
        valueText = "${(settings.lampBrightness * 100).roundToInt()}%",
        value = settings.lampBrightness,
        range = 0f..1f,
        onValueChange = { controller.setLampBrightness(it) },
    )
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        SliderSection(
            title = copy.settingColorTemp,
            valueText = "${settings.lampColorTempK}K",
            value = settings.lampColorTempK.toFloat(),
            range = 2200f..4000f,
            onValueChange = { controller.setLampColorTempK(it.roundToInt()) },
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(
                copy.tempWarmEnd,
                fontSize = LampTokens.MetaSize,
                color = LampTokens.Ink2,
                maxLines = 1,
                modifier = Modifier.weight(1f),
                textAlign = TextAlign.Start,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                copy.tempNeutralEnd,
                fontSize = LampTokens.MetaSize,
                color = LampTokens.Ink2,
                maxLines = 1,
                modifier = Modifier.weight(1f),
                textAlign = TextAlign.End,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }

    // Season ---------------------------------------------------------------
    SettingsSection(copy.settingSeason) {
        SeasonChoices(controller = controller, copy = copy, feedback = feedback)
    }

    // Replay the first-launch guide (onboarding 问题4): re-opens the coach card
    // over the desk without resetting the onboarding-done preference.
    LampGlassButton(
        text = copy.settingsReplayOnboarding,
        onClick = {
            feedback?.select()
            onReplayOnboarding()
        },
        modifier = Modifier.fillMaxWidth(),
        leadingIcon = PicoIcons.Outlined.Eye,
        iconContentDescription = copy.settingsReplayOnboarding,
    )

    // About + data ---------------------------------------------------------
    LampGlassButton(
        text = copy.settingAbout,
        onClick = {
            feedback?.select()
            controller.openAbout()
        },
        modifier = Modifier.fillMaxWidth(),
        leadingIcon = PicoIcons.Outlined.Book,
        iconContentDescription = copy.settingAbout,
    )
    LampGlassButton(
        text = copy.settingClearData,
        onClick = {
            feedback?.select()
            controller.requestClearAll()
        },
        modifier = Modifier.fillMaxWidth(),
        leadingIcon = PicoIcons.Outlined.Delete,
        iconContentDescription = copy.settingClearData,
        danger = true,
    )
}

@Composable
private fun LanguageChoice(
    label: String,
    selected: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    if (selected) {
        LampPrimaryButton(text = label, onClick = onClick, modifier = modifier)
    } else {
        LampGlassButton(text = label, onClick = onClick, modifier = modifier)
    }
}

@Composable
private fun ToggleRow(
    title: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    contentDescription: String,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(
            text = title,
            modifier = Modifier.weight(1f).padding(end = 12.dp),
            fontSize = LampTokens.BodySize,
            fontWeight = LampTokens.BodyWeight,
            color = LampTokens.Ink1,
        )
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            modifier = Modifier
                .lampHitTarget()
                .semantics { this.contentDescription = contentDescription },
        )
    }
}

@Composable
private fun SettingsSection(title: String, content: @Composable () -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text(
            text = title,
            fontSize = LampTokens.BodySize,
            fontWeight = LampTokens.StrongWeight,
            color = LampTokens.Ink1,
        )
        content()
    }
}

@Composable
private fun SliderSection(
    title: String,
    valueText: String,
    value: Float,
    range: ClosedFloatingPointRange<Float>,
    onValueChange: (Float) -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = title,
                fontSize = LampTokens.BodySize,
                fontWeight = LampTokens.BodyWeight,
                color = LampTokens.Ink1,
            )
            Text(
                text = valueText,
                fontSize = LampTokens.MetaSize,
                fontWeight = LampTokens.StrongWeight,
                color = LampTokens.AccentPressed,
            )
        }
        LampSlider(
            value = value,
            onValueChange = onValueChange,
            valueRange = range,
            modifier = Modifier.fillMaxWidth(),
        )
    }
}

@Composable
private fun SeasonChoices(
    controller: LampLettersController,
    copy: LampCopy,
    feedback: LampFeedback?,
) {
    val options = listOf(Season.AUTO, Season.SPRING, Season.SUMMER, Season.AUTUMN, Season.WINTER)
    // Two wrapped rows of weighted 60dp-target buttons (no experimental layout API).
    val rows = options.chunked(3)
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        rows.forEach { rowOptions ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                rowOptions.forEach { season ->
                    val label = copy.seasonNames[season] ?: season.name
                    val selected = controller.settings.season == season
                    if (selected) {
                        LampPrimaryButton(
                            text = label,
                            onClick = {
                                feedback?.select()
                                controller.setSeason(season)
                            },
                            modifier = Modifier.weight(1f),
                        )
                    } else {
                        LampGlassButton(
                            text = label,
                            onClick = {
                                feedback?.select()
                                controller.setSeason(season)
                            },
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
                // Keep grid columns aligned when the last row has fewer items.
                repeat(3 - rowOptions.size) {
                    Spacer(modifier = Modifier.weight(1f))
                }
            }
        }
    }
}

@Composable
private fun AboutContent(
    controller: LampLettersController,
    copy: LampCopy,
    feedback: LampFeedback?,
) {
    LampGlassButton(
        text = copy.aboutBack,
        onClick = {
            feedback?.close()
            controller.closeAbout()
        },
        modifier = Modifier.fillMaxWidth(),
        leadingIcon = PicoIcons.Outlined.ArrowLeft,
        iconContentDescription = copy.settingsBack,
    )
    Text(
        text = copy.aboutVersion(LampLettersController.APP_VERSION),
        fontSize = LampTokens.MetaSize,
        fontWeight = LampTokens.StrongWeight,
        color = LampTokens.Ink3,
    )
    AboutCard(
        body = copy.aboutPrivacy,
        opaque = controller.settings.reduceTransparency,
    )
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .lampGlassSurface(
                shape = RoundedCornerShape(LampTokens.RadiusPanel),
                fill = LampTokens.GlassCard,
                opaque = controller.settings.reduceTransparency,
            )
            .padding(LampTokens.CardPadding),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Text(
            text = copy.aboutCreditsTitle,
            fontSize = LampTokens.BodySize,
            fontWeight = LampTokens.StrongWeight,
            color = LampTokens.Ink1,
        )
        Text(
            text = copy.aboutCreditsBody,
            fontSize = LampTokens.MetaSize,
            fontWeight = LampTokens.BodyWeight,
            color = LampTokens.Ink2,
        )
    }
    Text(
        text = copy.aboutSourcesTitle,
        fontSize = LampTokens.BodySize,
        fontWeight = LampTokens.StrongWeight,
        color = LampTokens.Ink1,
    )
    controller.letters.filter { it.source != null }.forEach { letter ->
        val source = letter.source!!
        val locale = controller.settings.locale
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .lampGlassSurface(
                    shape = RoundedCornerShape(LampTokens.RadiusPanel),
                    fill = LampTokens.GlassCard,
                    opaque = controller.settings.reduceTransparency,
                )
                .padding(LampTokens.CardPadding),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Text(
                text = source.displayAttributionLine(locale),
                fontSize = LampTokens.BodySize,
                fontWeight = LampTokens.StrongWeight,
                color = LampTokens.Ink1,
            )
            Text(
                text = source.displayEdition(locale),
                fontSize = LampTokens.MetaSize,
                fontWeight = LampTokens.BodyWeight,
                color = LampTokens.Ink2,
            )
            Text(
                text = source.displayPdBasis(locale),
                fontSize = LampTokens.MetaSize,
                fontWeight = LampTokens.BodyWeight,
                color = LampTokens.Ink3,
            )
        }
    }
}

@Composable
private fun AboutCard(body: String, opaque: Boolean) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .lampGlassSurface(
                shape = RoundedCornerShape(LampTokens.RadiusPanel),
                fill = LampTokens.GlassCard,
                opaque = opaque,
            )
            .padding(LampTokens.CardPadding),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Text(
            text = body,
            fontSize = LampTokens.MetaSize,
            fontWeight = LampTokens.BodyWeight,
            color = LampTokens.Ink2,
        )
    }
}

/**
 * Detail panel for a still-sealed future letter (SPEC §6.6): title, scheduled
 * date, live countdown and the only destructive path. The body is never shown.
 */
@Composable
fun LockedLetterPanel(
    controller: LampLettersController,
    copy: LampCopy,
    feedback: LampFeedback? = null,
    letterId: String,
    onClose: () -> Unit,
) {
    val letter = controller.letterById(letterId)
    Column(
        modifier = Modifier
            .width(LampTokens.SubwindowWidth)
            .lampGlassSurface(
                shape = RoundedCornerShape(LampTokens.RadiusWindow),
                fill = LampTokens.GlassWindow,
                opaque = controller.settings.reduceTransparency,
                elevation = 12.dp,
            )
            .padding(LampTokens.WindowPadding),
        verticalArrangement = Arrangement.spacedBy(LampTokens.GapMin),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Icon(
                imageVector = PicoIcons.Filled.Lock,
                contentDescription = null,
                tint = LampTokens.AccentPressed,
                modifier = Modifier.size(26.dp),
            )
            Text(
                text = copy.lockedTitle,
                fontSize = LampTokens.TitleSize,
                fontWeight = LampTokens.StrongWeight,
                color = LampTokens.Ink1,
                modifier = Modifier.weight(1f),
            )
        }

        if (letter != null) {
            Text(
                text = letter.title,
                fontSize = LampTokens.TitleSmSize,
                fontWeight = LampTokens.StrongWeight,
                color = LampTokens.Ink1,
            )
            val remaining = letter.unlockAtEpochMs?.let { Countdowns.remaining(it, controller.nowMs) }
            Text(
                text = remaining?.let { copy.countdown(it) }.orEmpty(),
                fontSize = LampTokens.TitleSize,
                fontWeight = LampTokens.StrongWeight,
                color = LampTokens.AccentPressed,
            )
            val unlockDateText = letter.unlockAtEpochMs?.let {
                LocalDates.isoDate(it, ZoneId.systemDefault())
            }.orEmpty()
            LampMetaLine(
                label = copy.lockedDateLabel,
                value = unlockDateText,
                separator = copy.metaColon,
            )
            Text(
                text = copy.lockedHint,
                fontSize = LampTokens.MetaSize,
                fontWeight = LampTokens.BodyWeight,
                color = LampTokens.Ink3,
            )
            // P1 roadshow climax (SPEC §12.2): simulate the unlock instant in
            // memory only. The toast explains the lock returns after restart.
            LampPrimaryButton(
                text = copy.lockedPreviewDue,
                onClick = {
                    feedback?.select()
                    if (controller.previewDue(letter.id)) onClose()
                },
                modifier = Modifier.fillMaxWidth(),
                leadingIcon = PicoIcons.Filled.Clock,
                iconContentDescription = copy.lockedPreviewDue,
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(LampTokens.GapMin),
            ) {
                LampGlassButton(
                    text = copy.lockedClose,
                    onClick = {
                        feedback?.close()
                        onClose()
                    },
                    modifier = Modifier.weight(1f),
                )
                LampGlassButton(
                    text = copy.lockedDelete,
                    onClick = {
                        feedback?.select()
                        controller.requestDeleteLetter(letter.id)
                    },
                    modifier = Modifier.weight(1f),
                    leadingIcon = PicoIcons.Outlined.Delete,
                    danger = true,
                    // Onboarding 问题7 / interaction 问题9: the short delete
                    // label must stay on one line in the half-width button.
                    maxLines = 1,
                )
            }
        }
    }
}
