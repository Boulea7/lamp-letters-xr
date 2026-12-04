package io.github.boulea7.lampletters.ui.reader

import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.pico.spatial.ui.design.ButtonDefaults
import com.pico.spatial.ui.design.Icon
import com.pico.spatial.ui.design.IconButton
import com.pico.spatial.ui.design.Text
import com.pico.spatial.ui.design.icons.PicoIcons
import com.pico.spatial.ui.design.icons.filled.Clock
import com.pico.spatial.ui.design.icons.filled.Image
import com.pico.spatial.ui.design.icons.outlined.ArrowLeft
import com.pico.spatial.ui.design.icons.outlined.ArrowRight
import com.pico.spatial.ui.design.icons.outlined.Book
import com.pico.spatial.ui.design.icons.outlined.Download
import com.pico.spatial.ui.platform.containers.LocalSpatialNavigator
import io.github.boulea7.lampletters.core.model.Letter
import io.github.boulea7.lampletters.core.model.LocaleTag
import io.github.boulea7.lampletters.core.rules.ExportRules
import io.github.boulea7.lampletters.core.rules.LetterRules
import io.github.boulea7.lampletters.core.rules.ReadingTypography
import io.github.boulea7.lampletters.core.state.FutureBannerInfo
import io.github.boulea7.lampletters.core.state.FutureLetterBanner
import io.github.boulea7.lampletters.core.time.LocalDates
import io.github.boulea7.lampletters.i18n.LampCopy
import io.github.boulea7.lampletters.spatial.rememberLampFeedback
import io.github.boulea7.lampletters.state.LampLettersController
import io.github.boulea7.lampletters.tokens.LampTokens
import io.github.boulea7.lampletters.tokens.lampGlassSurface
import io.github.boulea7.lampletters.tokens.lampHitTarget
import io.github.boulea7.lampletters.ui.common.LampGlassButton
import io.github.boulea7.lampletters.ui.common.LampLocalToast
import io.github.boulea7.lampletters.ui.common.LampMetaLine
import io.github.boulea7.lampletters.ui.common.LampPrimaryButton
import io.github.boulea7.lampletters.ui.common.rememberLampSerifFamily
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.ZoneId
import java.util.Locale
import kotlin.math.roundToInt

/**
 * Independent vertical LetterReaderWindow (880x1180dp). Reads the same
 * [LampLettersController] singleton as the desk; the open letter is
 * `controller.readingLetterId` (with the Bundle letter id as a fallback for
 * container recreation). Serif Noto Serif SC body at the adjustable size/line
 * spacing, remembered scroll, source/PD card, typography + export toolbar.
 */
@Composable
fun ReaderWindowScreen(bundleLetterId: String?, rootModifier: Modifier = Modifier) {
    val controller = LampLettersController.shared
    val copy = controller.copy
    val settings = controller.settings
    val feedback = rememberLampFeedback(controller)
    val navigator = LocalSpatialNavigator.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val serifFamily = rememberLampSerifFamily()

    val letterId = controller.readingLetterId ?: bundleLetterId
    val letter: Letter? = letterId?.let { controller.letterById(it) }

    var exportMessage by remember { mutableStateOf<String?>(null) }
    // Increments per export result so repeating the same message restarts the timer.
    var exportToken by remember { mutableStateOf(0L) }

    fun reportExportResult(ok: Boolean, okMessage: String) {
        exportMessage = if (ok) okMessage else copy.toastExportFailed
        exportToken += 1L
    }

    val txtLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("text/plain"),
    ) { uri: Uri? ->
        if (uri != null && letter != null) {
            exportText(
                context = context,
                scope = scope,
                controller = controller,
                letter = letter,
                uri = uri,
                locale = settings.locale,
                onResult = { ok -> reportExportResult(ok, copy.toastExportTxtOk) },
            )
        }
    }
    val pngLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("image/png"),
    ) { uri: Uri? ->
        if (uri != null && letter != null) {
            exportPng(
                context = context,
                scope = scope,
                controller = controller,
                letter = letter,
                uri = uri,
                locale = settings.locale,
                onResult = { ok -> reportExportResult(ok, copy.toastExportPngOk) },
            )
        }
    }

    // Controller B/Y / system Back closes the reader window (SPEC §5).
    BackHandler {
        feedback.close()
        runCatching {
            navigator.closeWindowContainer(LampLettersController.READER_WINDOW_ID, LampLettersController.READER_WINDOW_ID)
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .then(rootModifier),
    ) {
        if (letter == null) {
            MissingLetter(
                copy = copy,
                reduceTransparency = settings.reduceTransparency,
                onClose = {
                    runCatching { navigator.closeWindowContainer(LampLettersController.READER_WINDOW_ID, LampLettersController.READER_WINDOW_ID) }
                },
            )
        } else {
            // Continuous reading (interaction U2): the sequence is the desk's
            // currently openable cards in desk order (three seeds + any due
            // user letters). Switching calls controller.openLetter directly so
            // readingLetterId/letters/readingStates update and this screen
            // recomposes to the new letter; the ReaderContent LaunchedEffect
            // resets scroll per letter id.
            val openableIds = remember(controller.letters, controller.nowMs) {
                controller.deskPresentations().filter { it.canOpen }.map { it.letter.id }
            }
            val currentIndex = openableIds.indexOf(letter.id)
            ReaderContent(
                letter = letter,
                copy = copy,
                locale = settings.locale,
                fontSizeSp = ReadingTypography.fontSizeSp(settings),
                lineSpacing = settings.lineSpacing,
                reduceTransparency = settings.reduceTransparency,
                serifFamily = serifFamily,
                onFontStep = { delta ->
                    feedback.select()
                    controller.stepFontSize(delta)
                },
                onLineStep = { delta ->
                    feedback.select()
                    controller.stepLineSpacing(delta)
                },
                onExportTxt = {
                    feedback.select()
                    val now = System.currentTimeMillis()
                    txtLauncher.launch(
                        ExportRules.txtFileName(letter, now, ZoneId.systemDefault(), settings.locale),
                    )
                },
                onExportPng = {
                    feedback.select()
                    val now = System.currentTimeMillis()
                    pngLauncher.launch(
                        ExportRules.pngFileName(letter, now, ZoneId.systemDefault(), settings.locale),
                    )
                },
                onClose = {
                    feedback.close()
                    runCatching {
                        navigator.closeWindowContainer(LampLettersController.READER_WINDOW_ID, LampLettersController.READER_WINDOW_ID)
                    }
                },
                onScrollY = { y -> controller.updateScrollY(letter.id, y) },
                initialScrollY = controller.readingStates[letter.id]?.scrollY ?: 0,
                canPrev = currentIndex > 0,
                canNext = currentIndex in 0 until openableIds.lastIndex,
                onPrevLetter = {
                    openableIds.getOrNull(currentIndex - 1)?.let { id ->
                        feedback.select()
                        controller.openLetter(id)
                    }
                },
                onNextLetter = {
                    openableIds.getOrNull(currentIndex + 1)?.let { id ->
                        feedback.select()
                        controller.openLetter(id)
                    }
                },
            )
        }

        LampLocalToast(
            message = exportMessage,
            token = exportToken,
            // Clears both 60dp toolbar rows (bottom row at ~40-100dp, typography
            // row at ~114-174dp from the window bottom); 28dp overlapped labels.
            bottomInset = 184.dp,
            opaque = settings.reduceTransparency,
            onDismiss = { exportMessage = null },
        )
    }
}

/**
 * The reader window's real content (title/metadata/source card/serif body/
 * toolbars). Internal so the JVM Roborazzi screenshot tests render the exact
 * same tree with a seeded letter; [ReaderWindowScreen] adds the Spatial
 * navigator, Activity result launchers, BackHandler and export wiring.
 */
@Composable
internal fun ReaderContent(
    letter: Letter,
    copy: LampCopy,
    locale: LocaleTag,
    fontSizeSp: Float,
    lineSpacing: Float,
    reduceTransparency: Boolean,
    serifFamily: androidx.compose.ui.text.font.FontFamily,
    onFontStep: (Int) -> Unit,
    onLineStep: (Int) -> Unit,
    onExportTxt: () -> Unit,
    onExportPng: () -> Unit,
    onClose: () -> Unit,
    onScrollY: (Int) -> Unit,
    initialScrollY: Int,
    canPrev: Boolean = false,
    canNext: Boolean = false,
    onPrevLetter: () -> Unit = {},
    onNextLetter: () -> Unit = {},
) {
    val scrollState = rememberScrollState(initial = initialScrollY)
    var pdExpanded by remember(letter.id) { mutableStateOf(false) }

    LaunchedEffect(letter.id) {
        if (scrollState.value != initialScrollY) {
            scrollState.scrollTo(initialScrollY)
        }
    }
    LaunchedEffect(scrollState.value) {
        onScrollY(scrollState.value)
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp)
            .lampGlassSurface(
                shape = RoundedCornerShape(LampTokens.RadiusWindow),
                fill = LampTokens.GlassWindowStrong,
                opaque = reduceTransparency,
                elevation = 12.dp,
            )
            .padding(LampTokens.WindowPadding),
        // SP-ERG-002: keep the 16dp spatial gap token (the previous 14.dp
        // packed the rows once the prev/next IconButtons joined the tree).
        verticalArrangement = Arrangement.spacedBy(LampTokens.GapMin),
    ) {
        // Top bar: explicit close (no X icon in PICO 6.3.4).
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            LampGlassButton(
                text = copy.actionCloseReader,
                onClick = onClose,
                leadingIcon = PicoIcons.Outlined.ArrowLeft,
                iconContentDescription = copy.readerCloseCd,
            )
            Text(
                text = copy.readerFontSize(fontSizeSp.roundToInt()) + " · " +
                    copy.readerLineSpacing(String.format(java.util.Locale.US, "%.1f", lineSpacing)),
                fontSize = LampTokens.MetaSize,
                fontWeight = LampTokens.BodyWeight,
                color = LampTokens.Ink3,
            )
        }

        // P1 ritual banner for any opened USER_FUTURE letter — both a real
        // unlock payoff and the process-local "preview due" demo path.
        FutureLetterBanner.of(letter)?.let { info ->
            FutureBannerCard(info, copy, locale, serifFamily, reduceTransparency)
        }

        // Title + metadata (serif title for the reading-app feel). Locale-aware
        // for the bundled classics' English/pinyin display fields (review F9).
        Text(
            text = letter.displayTitle(locale),
            fontFamily = serifFamily,
            fontSize = (fontSizeSp + 8f).coerceIn(26f, 40f).sp,
            fontWeight = FontWeight.SemiBold,
            color = LampTokens.Ink1,
        )
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            letter.displayAuthor(locale)?.takeIf { it.isNotBlank() }?.let { author ->
                LampMetaLine(copy.readerAuthorLabel, author, copy.metaColon)
            }
            letter.displayRecipient(locale)?.takeIf { it.isNotBlank() }?.let { recipient ->
                LampMetaLine(copy.readerRecipientLabel, recipient, copy.metaColon)
            }
            val date = letter.source?.letterDate
                ?: LocalDatesIso(letter.createdAtEpochMs)
            LampMetaLine(copy.readerDateLabel, date, copy.metaColon)
        }

        // Source / public-domain card (seed letters only).
        letter.source?.let { source ->
            SourceCard(
                attribution = source.displayAttributionLine(locale),
                edition = source.displayEdition(locale),
                pdBasis = source.displayPdBasis(locale),
                expanded = pdExpanded,
                expandLabel = if (pdExpanded) copy.readerPdCollapse else copy.readerPdExpand,
                onToggle = { pdExpanded = !pdExpanded },
                reduceTransparency = reduceTransparency,
            )
        }

        // Serif body in a bounded scroll container (CE-008).
        Column(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .verticalScroll(scrollState)
                .padding(end = 8.dp),
            verticalArrangement = Arrangement.spacedBy((fontSizeSp * 0.62f).dp),
        ) {
            LetterRules.splitParagraphs(letter.body).forEach { paragraph ->
                Text(
                    text = paragraph,
                    fontFamily = serifFamily,
                    fontSize = fontSizeSp.sp,
                    lineHeight = (fontSizeSp * lineSpacing).sp,
                    fontWeight = FontWeight.Normal,
                    color = LampTokens.Ink1,
                )
            }
            Spacer(modifier = Modifier.height(24.dp))
        }

        // Toolbar: typography steps then export/close.
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(LampTokens.GapMin),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            LampGlassButton(
                text = "A−",
                onClick = { onFontStep(-1) },
                modifier = Modifier.weight(1f),
                enabled = fontSizeSp > ReadingTypography.MIN_FONT_SIZE_SP,
                iconContentDescription = copy.readerFontMinusCd,
            )
            LampGlassButton(
                text = "A+",
                onClick = { onFontStep(1) },
                modifier = Modifier.weight(1f),
                enabled = fontSizeSp < ReadingTypography.MAX_FONT_SIZE_SP,
                iconContentDescription = copy.readerFontPlusCd,
            )
            LampGlassButton(
                text = copy.readerLineMinusLabel,
                onClick = { onLineStep(-1) },
                modifier = Modifier.weight(1f),
                enabled = lineSpacing > ReadingTypography.MIN_LINE_SPACING,
                iconContentDescription = copy.readerLineMinusCd,
            )
            LampGlassButton(
                text = copy.readerLinePlusLabel,
                onClick = { onLineStep(1) },
                modifier = Modifier.weight(1f),
                enabled = lineSpacing < ReadingTypography.MAX_LINE_SPACING,
                iconContentDescription = copy.readerLinePlusCd,
            )
        }
        // Bottom action row: continuous-reading prev/next circles flank the two
        // export actions. The duplicate bottom Close was removed (interaction
        // 问题14): closing is the top-left "< 关闭" button and the system Back /
        // controller B-Y BackHandler in ReaderWindowScreen.
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(LampTokens.GapMin),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(
                onClick = onPrevLetter,
                modifier = Modifier.lampHitTarget(),
                colors = ButtonDefaults.buttonColors(
                    containerColor = LampTokens.GlassChromeStrong,
                    contentColor = LampTokens.Ink1,
                ),
                shape = CircleShape,
                enabled = canPrev,
            ) {
                Icon(
                    imageVector = PicoIcons.Outlined.ArrowLeft,
                    contentDescription = copy.readerPrevCd,
                    tint = LampTokens.Ink1,
                    modifier = Modifier.size(24.dp),
                )
            }
            LampGlassButton(
                text = copy.actionExportTxt,
                onClick = onExportTxt,
                modifier = Modifier.weight(1f),
                leadingIcon = PicoIcons.Outlined.Download,
                iconContentDescription = copy.actionExportTxt,
            )
            // The PNG export is the reader's signature shareable action and the
            // single terracotta primary in this window (review F4/F13).
            LampPrimaryButton(
                text = copy.actionExportPng,
                onClick = onExportPng,
                modifier = Modifier.weight(1f),
                leadingIcon = PicoIcons.Filled.Image,
                iconContentDescription = copy.actionExportPng,
            )
            IconButton(
                onClick = onNextLetter,
                modifier = Modifier.lampHitTarget(),
                colors = ButtonDefaults.buttonColors(
                    containerColor = LampTokens.GlassChromeStrong,
                    contentColor = LampTokens.Ink1,
                ),
                shape = CircleShape,
                enabled = canNext,
            ) {
                Icon(
                    imageVector = PicoIcons.Outlined.ArrowRight,
                    contentDescription = copy.readerNextCd,
                    tint = LampTokens.Ink1,
                    modifier = Modifier.size(24.dp),
                )
            }
        }
    }
}

/**
 * Ritual "letter from the past" banner shown at the top of the reader for an
 * opened future letter: clay clock kicker plus serif writing/unlock dates and
 * the whole-day distance line. Pure presentation; [FutureLetterBanner] owns
 * the date math. Named [FutureBannerCard] to avoid clashing with the
 * [FutureLetterBanner] domain object that computes [FutureBannerInfo].
 */
@Composable
private fun FutureBannerCard(
    info: FutureBannerInfo,
    copy: LampCopy,
    locale: LocaleTag,
    serifFamily: FontFamily,
    reduceTransparency: Boolean,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .lampGlassSurface(
                shape = RoundedCornerShape(LampTokens.RadiusPanel),
                fill = LampTokens.GlassCard,
                opaque = reduceTransparency,
            )
            .padding(LampTokens.CardPadding),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Icon(
                imageVector = PicoIcons.Filled.Clock,
                contentDescription = null,
                tint = LampTokens.AccentPressed,
                modifier = Modifier.size(20.dp),
            )
            Text(
                text = copy.futureBannerKicker,
                fontSize = LampTokens.MetaSize,
                fontWeight = LampTokens.StrongWeight,
                color = LampTokens.AccentPressed,
            )
        }
        Text(
            text = copy.futureBannerWritten(
                LocalDates.displayDate(info.writtenDate, javaLocale(locale)),
            ),
            fontFamily = serifFamily,
            fontSize = LampTokens.BodySize,
            color = LampTokens.Ink2,
        )
        Text(
            text = copy.futureBannerUnlock(
                LocalDates.displayDate(info.unlockDate, javaLocale(locale)),
            ),
            fontFamily = serifFamily,
            fontSize = LampTokens.BodySize,
            color = LampTokens.Ink1,
        )
        Text(
            text = copy.futureBannerFromDays(info.daysBetween),
            fontFamily = serifFamily,
            fontSize = LampTokens.BodySize,
            fontWeight = FontWeight.SemiBold,
            color = LampTokens.AccentPressed,
        )
    }
}

private fun javaLocale(tag: LocaleTag): Locale =
    if (tag == LocaleTag.ZH_CN) Locale.SIMPLIFIED_CHINESE else Locale.US

@Composable
private fun SourceCard(
    attribution: String,
    edition: String,
    pdBasis: String,
    expanded: Boolean,
    expandLabel: String,
    onToggle: () -> Unit,
    reduceTransparency: Boolean,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .lampGlassSurface(
                shape = RoundedCornerShape(LampTokens.RadiusPanel),
                fill = LampTokens.GlassCard,
                opaque = reduceTransparency,
            )
            .padding(LampTokens.CardPadding),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Icon(
                imageVector = PicoIcons.Outlined.Book,
                contentDescription = null,
                tint = LampTokens.AccentPressed,
                modifier = Modifier.size(22.dp),
            )
            Text(
                text = attribution,
                fontSize = LampTokens.BodySize,
                fontWeight = LampTokens.StrongWeight,
                color = LampTokens.Ink1,
                modifier = Modifier.weight(1f),
            )
            LampGlassButton(text = expandLabel, onClick = onToggle)
        }
        Text(
            text = edition,
            fontSize = LampTokens.MetaSize,
            fontWeight = LampTokens.BodyWeight,
            color = LampTokens.Ink2,
        )
        if (expanded) {
            Text(
                text = pdBasis,
                fontSize = LampTokens.MetaSize,
                fontWeight = LampTokens.BodyWeight,
                color = LampTokens.Ink3,
            )
        }
    }
}

/**
 * Reader window content when the requested letter id no longer resolves
 * (onboarding 问题12): an independent missing-letter page instead of reusing
 * the desk empty-state title. `internal` so the JVM screenshot test can render
 * the exact page (`real-reader-missing-zh.png`).
 */
@Composable
internal fun MissingLetter(copy: LampCopy, reduceTransparency: Boolean, onClose: () -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(32.dp)
            .lampGlassSurface(
                shape = RoundedCornerShape(LampTokens.RadiusWindow),
                fill = LampTokens.GlassWindowStrong,
                opaque = reduceTransparency,
            )
            .padding(LampTokens.WindowPadding),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(
            text = copy.readerMissingTitle,
            fontSize = LampTokens.TitleSize,
            fontWeight = LampTokens.StrongWeight,
            color = LampTokens.Ink1,
            textAlign = TextAlign.Center,
        )
        Spacer(modifier = Modifier.height(12.dp))
        Text(
            text = copy.readerMissingBody,
            fontSize = LampTokens.BodySize,
            fontWeight = LampTokens.BodyWeight,
            color = LampTokens.Ink2,
            textAlign = TextAlign.Center,
        )
        Spacer(modifier = Modifier.height(16.dp))
        LampPrimaryButton(text = copy.actionCloseReader, onClick = onClose)
    }
}

private fun LocalDatesIso(epochMs: Long): String =
    io.github.boulea7.lampletters.core.time.LocalDates.isoDate(epochMs, ZoneId.systemDefault())

private fun exportText(
    context: android.content.Context,
    scope: kotlinx.coroutines.CoroutineScope,
    controller: LampLettersController,
    letter: Letter,
    uri: Uri,
    locale: LocaleTag,
    onResult: (Boolean) -> Unit,
) {
    val now = System.currentTimeMillis()
    val payload = ExportRules.buildTxt(letter, now, ZoneId.systemDefault(), locale)
    scope.launch {
        val ok = withContext(Dispatchers.IO) {
            runCatching {
                context.contentResolver.openOutputStream(uri)?.use { stream ->
                    stream.write(payload.toByteArray(Charsets.UTF_8))
                } ?: error("openOutputStream returned null")
            }.isSuccess
        }
        if (ok) controller.markExported(letter.id)
        onResult(ok)
    }
}

private fun exportPng(
    context: android.content.Context,
    scope: kotlinx.coroutines.CoroutineScope,
    controller: LampLettersController,
    letter: Letter,
    uri: Uri,
    locale: LocaleTag,
    onResult: (Boolean) -> Unit,
) {
    val now = System.currentTimeMillis()
    scope.launch {
        val bytes = withContext(Dispatchers.IO) {
            LetterImageExporter.renderPng(context, letter, now, locale)
        }
        val ok = bytes != null && withContext(Dispatchers.IO) {
            runCatching {
                context.contentResolver.openOutputStream(uri)?.use { stream ->
                    stream.write(bytes)
                } ?: error("openOutputStream returned null")
            }.isSuccess
        }
        if (ok) controller.markExported(letter.id)
        onResult(ok)
    }
}
