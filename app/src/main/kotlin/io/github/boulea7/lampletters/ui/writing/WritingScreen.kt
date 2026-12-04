package io.github.boulea7.lampletters.ui.writing

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.pico.spatial.ui.design.Text
import com.pico.spatial.ui.design.TextField
import com.pico.spatial.ui.design.TextFieldDefaults
import com.pico.spatial.ui.design.icons.PicoIcons
import com.pico.spatial.ui.design.icons.outlined.ArrowLeft
import com.pico.spatial.ui.platform.containers.LocalSpatialNavigator
import io.github.boulea7.lampletters.core.model.DraftSegment
import io.github.boulea7.lampletters.core.rules.LetterIssue
import io.github.boulea7.lampletters.core.rules.RhythmConstants
import io.github.boulea7.lampletters.core.time.LocalDates
import io.github.boulea7.lampletters.i18n.LampCopy
import io.github.boulea7.lampletters.spatial.LampFeedback
import io.github.boulea7.lampletters.spatial.rememberLampFeedback
import io.github.boulea7.lampletters.state.LampLettersController
import io.github.boulea7.lampletters.tokens.LampTokens
import io.github.boulea7.lampletters.tokens.lampGlassSurface
import io.github.boulea7.lampletters.ui.common.LampConfirmDialog
import io.github.boulea7.lampletters.ui.common.LampGlassButton
import io.github.boulea7.lampletters.ui.common.LampPrimaryButton
import java.time.LocalDate
import java.time.ZoneId

/**
 * Independent WritingDeskWindow (1120x780dp, SPEC §6.5). Binds directly to the
 * shared controller draft (debounce-persisted to draft.json); ordinary letters
 * save to the box immediately, future letters open the seal confirmation and
 * are stored with a local-midnight unlock instant. Closing the window keeps
 * the draft on disk.
 */
@Composable
fun WritingWindowScreen(rootModifier: Modifier = Modifier) {
    val controller = LampLettersController.shared
    val feedback = rememberLampFeedback(controller)
    val navigator = LocalSpatialNavigator.current

    fun closeWindow() {
        feedback.close()
        runCatching {
            navigator.closeWindowContainer(LampLettersController.WRITING_WINDOW_ID, LampLettersController.WRITING_WINDOW_ID)
        }
    }

    // Controller B/Y / system Back: dismiss the seal confirmation first, then
    // close the writing window (SPEC §5 natural back path for the secondary
    // container). The Activity-level route also knows the lifted dialog state.
    BackHandler {
        if (controller.writingSealConfirm) {
            controller.dismissWritingSealConfirm()
        } else {
            closeWindow()
        }
    }

    WritingDeskContent(
        controller = controller,
        feedback = feedback,
        onClose = ::closeWindow,
        modifier = rootModifier,
    )
}

/**
 * The writing desk's real content: header, ordinary/future segment switch,
 * title/recipient/body fields, the future-letter day-granularity date picker
 * and the submit/close row, plus the seal confirmation dialog.
 *
 * It contains no Spatial panel/scene APIs itself (the navigator and the
 * PICO haptic/audio feedback are injected), so the JVM Roborazzi screenshot
 * tests render this exact tree with a seeded future draft. [feedback] is null
 * only in the screenshot harness, where the Spatial haptic/audio locals are
 * unavailable; every call site is guarded.
 */
@Composable
internal fun WritingDeskContent(
    controller: LampLettersController,
    feedback: LampFeedback?,
    onClose: () -> Unit,
    modifier: Modifier = Modifier,
    /** Initial scroll offset in px for the bounded form column; the JVM
     *  screenshot harness scrolls to the future-letter date picker this way. */
    initialScrollY: Int = 0,
) {
    val copy = controller.copy
    val settings = controller.settings
    val draft = controller.draft
    val zone = remember { ZoneId.systemDefault() }
    val today = remember { LocalDate.now(zone) }
    val unlockDate: LocalDate = remember(draft.unlockAtEpochMs) {
        draft.unlockAtEpochMs?.let { LocalDates.localDate(it, zone) } ?: today.plusDays(RhythmConstants.DEFAULT_FUTURE_DAYS)
    }
    val validation = controller.validateWriting(
        segment = draft.segment,
        body = draft.body,
        unlockDate = if (draft.segment == DraftSegment.FUTURE) unlockDate else null,
    )

    // Local in-flight guard for the confirm button; the controller also has a
    // content+time dedupe guard so no input path can commit two letters.
    var submitting by remember { mutableStateOf(false) }

    // Empty-body error timing (onboarding 问题6): the red BlankBody message must
    // not accuse the user on the first frame. It only appears after the body
    // field has lost focus once or a submit was attempted; the primary buttons
    // are disabled while validation is invalid, so focus-loss is the real path.
    var bodyTouched by remember { mutableStateOf(false) }
    var submitAttempted by remember { mutableStateOf(false) }

    // Reset the button guard whenever the seal dialog is (re)opened.
    LaunchedEffect(controller.writingSealConfirm) {
        if (controller.writingSealConfirm) submitting = false
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .then(modifier),
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(16.dp)
                .lampGlassSurface(
                    shape = RoundedCornerShape(LampTokens.RadiusWindow),
                    fill = LampTokens.GlassWindow,
                    opaque = settings.reduceTransparency,
                    elevation = 12.dp,
                )
                .padding(LampTokens.WindowPadding),
            verticalArrangement = Arrangement.spacedBy(LampTokens.GapMin),
        ) {
            // Header.
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(LampTokens.GapMin),
            ) {
                Text(
                    text = copy.writingTitle,
                    fontSize = LampTokens.DisplaySize,
                    fontWeight = LampTokens.StrongWeight,
                    color = LampTokens.Ink1,
                    modifier = Modifier.weight(1f),
                )
                LampGlassButton(
                    text = copy.actionCloseWriting,
                    onClick = onClose,
                    leadingIcon = PicoIcons.Outlined.ArrowLeft,
                    iconContentDescription = copy.writingCloseCd,
                )
            }

            // Segment switch (standard PICO Buttons styled as a segmented control).
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(LampTokens.GapMin),
            ) {
                SegmentChoice(
                    label = copy.segmentOrdinary,
                    selected = draft.segment == DraftSegment.ORDINARY,
                    modifier = Modifier.weight(1f),
                    onClick = {
                        feedback?.select()
                        controller.updateDraft { it.copy(segment = DraftSegment.ORDINARY) }
                    },
                )
                SegmentChoice(
                    label = copy.segmentFuture,
                    selected = draft.segment == DraftSegment.FUTURE,
                    modifier = Modifier.weight(1f),
                    onClick = {
                        feedback?.select()
                        controller.updateDraft { d ->
                            d.copy(
                                segment = DraftSegment.FUTURE,
                                unlockAtEpochMs = d.unlockAtEpochMs
                                    ?: LocalDates.defaultUnlockEpochMs(System.currentTimeMillis(), zone),
                            )
                        }
                    },
                )
            }

            // Scrollable form (bounded): title / recipient / the large body
            // editor and the autosave note. The future-letter date block is a
            // FIXED section below the scroll area (review F7) so the store
            // frame and the real desk always show title, recipient, body and the
            // date picker together instead of scrolling to the very bottom.
            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState(initial = initialScrollY))
                    .padding(end = 8.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                FieldLabel(copy.fieldTitle)
                TextField(
                    value = draft.title,
                    onValueChange = { value -> controller.updateDraft { it.copy(title = value) } },
                    modifier = Modifier.fillMaxWidth(),
                    placeholder = {
                        Text(
                            text = copy.fieldTitlePlaceholder,
                            fontSize = LampTokens.BodySize,
                            color = LampTokens.Ink4,
                        )
                    },
                    singleLine = true,
                )

                FieldLabel(copy.fieldRecipient)
                TextField(
                    value = draft.recipient,
                    onValueChange = { value -> controller.updateDraft { it.copy(recipient = value) } },
                    modifier = Modifier.fillMaxWidth(),
                    placeholder = {
                        Text(
                            text = copy.fieldRecipientPlaceholder,
                            fontSize = LampTokens.BodySize,
                            color = LampTokens.Ink4,
                        )
                    },
                    singleLine = true,
                )

                FieldLabel(copy.fieldBody)
                // The PICO TextField's own fill only wraps the text lines (the
                // min-height modifier did not stretch its gray container), which
                // left a small input bar over a large empty hole. The glass editor
                // Box owns the full min-height surface; the TextField itself is
                // transparent so the paper/glass fill is the editor background.
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = LampTokens.TextareaMinHeight)
                        .lampGlassSurface(
                            shape = RoundedCornerShape(LampTokens.RadiusControl),
                            fill = LampTokens.GlassInput,
                        )
                        .padding(12.dp),
                ) {
                    TextField(
                        value = draft.body,
                        onValueChange = { value -> controller.updateDraft { it.copy(body = value) } },
                        modifier = Modifier
                            .fillMaxWidth()
                            .onFocusChanged { state ->
                                if (!state.isFocused) bodyTouched = true
                            },
                        placeholder = {
                            Text(
                                text = copy.fieldBodyPlaceholder,
                                fontSize = LampTokens.BodySize,
                                color = LampTokens.Ink4,
                            )
                        },
                        singleLine = false,
                        colors = TextFieldDefaults.textFieldColors(
                            backgroundColor = Color.Transparent,
                            focusedColor = Color.Transparent,
                        ),
                    )
                }
                if ((bodyTouched || submitAttempted) &&
                    validation.issues.any { it is LetterIssue.BlankBody }
                ) {
                    Text(
                        text = copy.bodyRequired,
                        fontSize = LampTokens.MetaSize,
                        fontWeight = LampTokens.StrongWeight,
                        color = LampTokens.Danger,
                    )
                }
                Text(
                    text = copy.draftAutosaved,
                    fontSize = LampTokens.MetaSize,
                    fontWeight = LampTokens.BodyWeight,
                    color = LampTokens.Ink3,
                )
            }

            // Fixed future-letter date section (never scrolled away).
            if (draft.segment == DraftSegment.FUTURE) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    FieldLabel(copy.dateLabel)
                    DatePickerRow(
                        date = unlockDate,
                        today = today,
                        copy = copy,
                        onDateChange = { date ->
                            controller.updateDraft {
                                it.copy(unlockAtEpochMs = LocalDates.epochMillis(date, zone))
                            }
                        },
                    )
                    Text(
                        text = copy.dateMinHint,
                        fontSize = LampTokens.MetaSize,
                        fontWeight = LampTokens.BodyWeight,
                        color = LampTokens.Ink3,
                    )
                    if (validation.issues.any { it is LetterIssue.UnlockDateNotFuture }) {
                        Text(
                            text = copy.dateInvalid,
                            fontSize = LampTokens.MetaSize,
                            fontWeight = LampTokens.StrongWeight,
                            color = LampTokens.Danger,
                        )
                    }
                }
            }

            // Submit row.
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(LampTokens.GapMin),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (draft.segment == DraftSegment.ORDINARY) {
                    LampPrimaryButton(
                        text = copy.actionSaveOrdinary,
                        onClick = {
                            submitAttempted = true
                            if (submitting) return@LampPrimaryButton
                            submitting = true
                            controller.saveOrdinaryLetter(draft.title, draft.recipient, draft.body)
                            feedback?.saveOrdinary()
                            onClose()
                        },
                        enabled = validation.isValid && !submitting,
                        modifier = Modifier.weight(1f),
                    )
                } else {
                    LampPrimaryButton(
                        text = copy.actionSealFuture,
                        onClick = {
                            submitAttempted = true
                            controller.requestWritingSealConfirm()
                        },
                        enabled = validation.isValid,
                        modifier = Modifier.weight(1f),
                    )
                }
                LampGlassButton(
                    text = copy.actionCloseWriting,
                    onClick = onClose,
                    modifier = Modifier.weight(1f),
                )
            }
        }

        if (controller.writingSealConfirm) {
            val displayTitle = draft.title.trim().ifEmpty { copy.defaultTitle }
            val dateText = LocalDates.isoDate(LocalDates.epochMillis(unlockDate, zone), zone)
            LampConfirmDialog(
                title = copy.sealConfirmTitle,
                body = copy.sealConfirmBody(displayTitle, dateText),
                confirmText = copy.actionConfirmSeal,
                cancelText = copy.actionCancel,
                confirmEnabled = !submitting,
                opaque = settings.reduceTransparency,
                onConfirm = {
                    if (submitting) return@LampConfirmDialog
                    submitting = true
                    val committed = controller.confirmWritingSeal(
                        title = draft.title,
                        recipient = draft.recipient,
                        body = draft.body,
                        unlockDate = unlockDate,
                    )
                    if (committed) {
                        feedback?.sealFuture()
                        onClose()
                    } else {
                        // Validation failed (e.g. the shared draft was cleared
                        // from the main window); the controller closed the dialog
                        // and showed the reason; re-arm the button guard.
                        submitting = false
                    }
                },
                onDismiss = { controller.dismissWritingSealConfirm() },
            )
        }
    }
}

@Composable
private fun FieldLabel(text: String) {
    Text(
        text = text,
        fontSize = LampTokens.BodySize,
        fontWeight = LampTokens.StrongWeight,
        color = LampTokens.Ink1,
    )
}

@Composable
private fun SegmentChoice(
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

/**
 * Day-granularity date picker with explicit previous/next/+1-year controls and
 * three today-anchored quick presets (onboarding 问题5). Every control is a
 * standard 60dp PICO button (gaze/pinch/keyboard equivalent); the rule
 * "minimum tomorrow" is enforced by disabling the previous step that would
 * land on today or earlier and by validation.
 *
 * Glass P2-5: the stepper axis is a full-width Box with SpaceBetween groups
 * (previous on the start, next + +1 year on the end) and the date Text centered
 * on the whole row via [Alignment.Center], so the date axis shares the window's
 * center with the title and the bottom dual CTAs instead of sitting in a
 * weight column.
 */
@Composable
private fun DatePickerRow(
    date: LocalDate,
    today: LocalDate,
    copy: LampCopy,
    onDateChange: (LocalDate) -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Box(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                LampGlassButton(
                    text = copy.datePrev,
                    onClick = { onDateChange(date.minusDays(1)) },
                    enabled = date.minusDays(1).isAfter(today),
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    LampGlassButton(
                        text = copy.dateNext,
                        onClick = { onDateChange(date.plusDays(1)) },
                    )
                    LampGlassButton(
                        text = copy.datePlusYear,
                        onClick = { onDateChange(date.plusYears(1)) },
                    )
                }
            }
            Text(
                text = date.toString(),
                fontSize = LampTokens.TitleSmSize,
                fontWeight = LampTokens.StrongWeight,
                color = LampTokens.AccentPressed,
                modifier = Modifier.align(Alignment.Center),
                textAlign = androidx.compose.ui.text.style.TextAlign.Center,
            )
        }
        // Quick presets are anchored to TODAY (LocalDates.quickUnlockDates),
        // not the currently selected date, so repeated use cannot accumulate
        // relative shifts and every preset stays beyond tomorrow.
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            val quickDates = LocalDates.quickUnlockDates(today)
            LampGlassButton(
                text = copy.dateQuickWeek,
                onClick = { onDateChange(quickDates[0]) },
                modifier = Modifier.weight(1f),
            )
            LampGlassButton(
                text = copy.dateQuickMonth,
                onClick = { onDateChange(quickDates[1]) },
                modifier = Modifier.weight(1f),
            )
            LampGlassButton(
                text = copy.dateQuickQuarter,
                onClick = { onDateChange(quickDates[2]) },
                modifier = Modifier.weight(1f),
            )
        }
    }
}
