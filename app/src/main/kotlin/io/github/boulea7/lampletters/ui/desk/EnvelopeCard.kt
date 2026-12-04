package io.github.boulea7.lampletters.ui.desk

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.hoverable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.pico.spatial.ui.design.Icon
import com.pico.spatial.ui.design.Text
import com.pico.spatial.ui.design.icons.PicoIcons
import com.pico.spatial.ui.design.icons.filled.Clock
import com.pico.spatial.ui.design.icons.filled.Lock
import com.pico.spatial.ui.design.icons.outlined.Check
import com.pico.spatial.ui.foundation.hover.spatialHoverEffect
import io.github.boulea7.lampletters.core.model.Letter
import io.github.boulea7.lampletters.core.model.LetterKind
import io.github.boulea7.lampletters.core.model.LocaleTag
import io.github.boulea7.lampletters.core.state.CardPresentation
import io.github.boulea7.lampletters.core.state.CardVisual
import io.github.boulea7.lampletters.core.state.OpenCoalescer
import io.github.boulea7.lampletters.core.time.LocalDates
import io.github.boulea7.lampletters.i18n.LampCopy
import io.github.boulea7.lampletters.tokens.LampTokens
import io.github.boulea7.lampletters.tokens.lampGlassSurface
import io.github.boulea7.lampletters.ui.common.LampGlassButton
import io.github.boulea7.lampletters.ui.common.LampPrimaryButton
import kotlinx.coroutines.delay
import java.time.ZoneId

/**
 * Height of the procedural envelope artwork. Kept compact (96dp) so the card
 * column — art + title + meta + status + CTA — fits the adaptive shelf row at
 * the 1040x640 minimum window; the weight spacer still aligns all CTAs.
 */
private const val ENVELOPE_ART_HEIGHT_DP = 96

/**
 * One envelope card on the desk shelf.
 *
 * Interaction contract (SPEC §6.2/§6.3):
 *  - gaze/ray hover drives the native [spatialHoverEffect] highlight plus a
 *    1.025 scale and the pure [DwellTracker] 1s progress ring; leaving decays;
 *  - dwell completion or card pinch/click calls [onOpen] through the single
 *    controller gate;
 *  - the explicit 启封/详情 button is the guaranteed equivalent channel
 *    (gaze on the button, controller trigger, keyboard Enter);
 *  - sealed future letters never start dwell and route to [onLockedDetails].
 */
@Composable
fun EnvelopeCard(
    presentation: CardPresentation,
    copy: LampCopy,
    locale: LocaleTag,
    reduceMotion: Boolean,
    opaqueSurfaces: Boolean,
    onOpen: (Letter) -> Unit,
    onLockedDetails: (Letter) -> Unit,
    modifier: Modifier = Modifier,
) {
    val letter = presentation.letter
    val canOpen = presentation.canOpen
    val tracker = remember(letter.id) { io.github.boulea7.lampletters.core.state.DwellTracker() }
    val interactionSource = remember { MutableInteractionSource() }
    val hovered by interactionSource.collectIsHoveredAsState()
    var progress by remember { mutableFloatStateOf(0f) }
    var armed by remember { androidx.compose.runtime.mutableStateOf(true) }
    // Keyboard focus drives the 3dp terracotta focus ring (interaction 问题5,
    // SPEC §9.2); hover scale/spatialHoverEffect stay a separate pointer/gaze
    // feedback channel.
    var cardFocused by remember { mutableStateOf(false) }
    // Windowed coalescer (not a permanent latch): same-burst double activations
    // (dwell completion + a near-simultaneous pinch/Open tap) are merged, but a
    // later deliberate re-open of a READ card after the reader closes is allowed.
    // The keyed LazyRow keeps this remembered instance across desk reordering.
    val openCoalescer = remember(letter.id) { OpenCoalescer() }

    fun fireOpen() {
        if (!openCoalescer.tryFire(System.currentTimeMillis())) return
        onOpen(letter)
    }

    val scale by animateFloatAsState(
        targetValue = if (hovered && !reduceMotion) LampTokens.GazeScale else 1f,
        animationSpec = spring(dampingRatio = androidx.compose.animation.core.Spring.DampingRatioNoBouncy, stiffness = androidx.compose.animation.core.Spring.StiffnessMediumLow),
        label = "cardScale",
    )

    // Feed hover enter/exit into the pure dwell state machine.
    LaunchedEffect(hovered, canOpen) {
        val now = System.currentTimeMillis()
        if (hovered) {
            if (canOpen && armed) tracker.hoverEnter(now)
        } else {
            tracker.hoverExit(now)
            armed = true
        }
    }

    // Frame clock driving the dwell tracker (~60fps; cheap pure arithmetic).
    LaunchedEffect(letter.id) {
        while (true) {
            val completed = tracker.tick(System.currentTimeMillis())
            progress = tracker.progress
            if (completed) {
                armed = false
                tracker.reset()
                progress = 0f
                fireOpen()
            }
            delay(16L)
        }
    }

    val cardClick: () -> Unit = {
        if (canOpen) {
            tracker.completeImmediately()
            tracker.reset()
            progress = 0f
            fireOpen()
        } else {
            onLockedDetails(letter)
        }
    }

    Column(
        modifier = modifier
            // The shelf row is an adaptive-weight LazyRow; every card fills the
            // cross axis so card bottoms and CTA baselines align (review F12).
            // The caller supplies the adaptive width via [modifier].
            .fillMaxHeight()
            .graphicsLayer { scaleX = scale; scaleY = scale }
            .spatialHoverEffect()
            .hoverable(interactionSource)
            .onFocusChanged { cardFocused = it.isFocused }
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                onClick = cardClick,
            )
            // The card root stays clickable for pointer/gaze/pinch activation but
            // is not an extra keyboard stop: Tab lands on the explicit Open/
            // Details CTA inside (interaction 问题6 nested focus stops).
            .focusProperties { canFocus = false }
            // Merge the title, meta and CTA naming into ONE card-level
            // accessibility action (interaction 问题7 letter-level naming).
            .semantics(mergeDescendants = true) {}
            .lampGlassSurface(
                shape = RoundedCornerShape(LampTokens.RadiusPanel),
                fill = LampTokens.GlassCard,
                opaque = opaqueSurfaces,
                elevation = 6.dp,
            )
            // 3dp terracotta focus ring per SPEC §9.2 (interaction 问题5); it is
            // distinct from the hover scale / spatialHoverEffect highlight.
            .then(
                if (cardFocused) {
                    Modifier.border(
                        width = 3.dp,
                        color = LampTokens.Accent,
                        shape = RoundedCornerShape(LampTokens.RadiusPanel),
                    )
                } else {
                    Modifier
                },
            )
            // Compact vertical rhythm so the locked card (two status lines)
            // still fits the adaptive shelf row at the 1040x640 minimum window
            // without squeezing its CTA (review F1 verification tier).
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        EnvelopeArt(
            visual = presentation.visual,
            progress = progress,
            hovered = hovered,
            accent = LampTokens.Accent,
            modifier = Modifier
                .fillMaxWidth()
                .height(ENVELOPE_ART_HEIGHT_DP.dp),
        )

        Text(
            text = letter.displayTitle(locale),
            fontSize = LampTokens.TitleSmSize,
            fontWeight = LampTokens.StrongWeight,
            color = LampTokens.Ink1,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )

        Text(
            text = cardMeta(letter, copy, locale),
            fontSize = LampTokens.MetaSize,
            fontWeight = LampTokens.BodyWeight,
            color = LampTokens.Ink3,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )

        CardStatusLine(presentation = presentation, copy = copy)

        // Absorb leftover vertical space so the CTA row sits on the same bottom
        // baseline for locked (two status lines) and open (one status line) cards.
        Spacer(modifier = Modifier.weight(1f))

        if (canOpen) {
            LampPrimaryButton(
                text = copy.actionOpen,
                onClick = {
                    tracker.completeImmediately()
                    tracker.reset()
                    progress = 0f
                    fireOpen()
                },
                modifier = Modifier.fillMaxWidth(),
                // The Open button has no leading icon, so the old
                // iconContentDescription was silently ignored; the button-level
                // content description carries the letter title (问题7).
                contentDescription = copy.cardOpenCd(letter.title),
            )
        } else {
            LampGlassButton(
                text = copy.actionDetails,
                onClick = { onLockedDetails(letter) },
                modifier = Modifier.fillMaxWidth(),
                leadingIcon = PicoIcons.Filled.Lock,
                iconContentDescription = copy.cardLockedCd(letter.title),
                contentDescription = copy.cardLockedCd(letter.title),
            )
        }
    }
}

@Composable
private fun CardStatusLine(presentation: CardPresentation, copy: LampCopy) {
    val letter = presentation.letter
    when (presentation.visual) {
        CardVisual.LOCKED -> {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Icon(
                    imageVector = PicoIcons.Filled.Lock,
                    contentDescription = null,
                    tint = LampTokens.AccentPressed,
                    modifier = Modifier.size(18.dp),
                )
                Text(
                    text = presentation.countdown?.let { copy.countdown(it) }.orEmpty(),
                    fontSize = LampTokens.MetaSize,
                    fontWeight = LampTokens.StrongWeight,
                    color = LampTokens.AccentPressed,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Text(
                text = letter.unlockAtEpochMs?.let {
                    copy.cardUnlockDate(LocalDates.isoDate(it, ZoneId.systemDefault()))
                }.orEmpty(),
                fontSize = LampTokens.MetaSize,
                fontWeight = LampTokens.BodyWeight,
                color = LampTokens.Ink3,
                maxLines = 1,
            )
        }

        CardVisual.DUE -> Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Icon(
                imageVector = PicoIcons.Filled.Clock,
                contentDescription = null,
                tint = LampTokens.Success,
                modifier = Modifier.size(18.dp),
            )
            Text(
                text = copy.cardDueBadge,
                fontSize = LampTokens.MetaSize,
                fontWeight = LampTokens.StrongWeight,
                color = LampTokens.Success,
            )
        }

        CardVisual.READ -> Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(20.dp)
                    .clip(CircleShape)
                    .background(LampTokens.SuccessSoft),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = PicoIcons.Outlined.Check,
                    contentDescription = null,
                    tint = LampTokens.Success,
                    modifier = Modifier.size(14.dp),
                )
            }
            Text(
                text = copy.cardReadBadge,
                fontSize = LampTokens.MetaSize,
                fontWeight = LampTokens.StrongWeight,
                color = LampTokens.Success,
            )
        }

        CardVisual.UNREAD -> {
            Text(
                text = if (letter.kind == LetterKind.SEED_CLASSIC) copy.cardSeedTag else copy.cardUserTag,
                fontSize = LampTokens.MetaSize,
                fontWeight = LampTokens.BodyWeight,
                color = LampTokens.Ink3,
                maxLines = 1,
            )
        }
    }
}

/**
 * One-line card metadata. Author/recipient are locale-aware (review F9): the
 * bundled classics carry English/pinyin display fields so the EN desk screen
 * reads e.g. "Fu Lei · To Fu Cong" instead of mixing Chinese names with the
 * localized "To" prefix. User letters without English fields fall back to their
 * original (user-language) text.
 */
private fun cardMeta(letter: Letter, copy: LampCopy, locale: LocaleTag): String {
    val prefix = copy.cardRecipientPrefix
    val author = letter.displayAuthor(locale)
    val recipient = letter.displayRecipient(locale)
    return when {
        author != null && recipient != null ->
            "$author · $prefix $recipient"
        author != null -> author
        recipient != null -> "$prefix $recipient"
        else -> LocalDates.isoDate(letter.createdAtEpochMs, ZoneId.systemDefault())
    }
}

/**
 * Procedural envelope illustration with the dwell progress ring at the seal.
 * Closed envelopes show a wax seal; locked ones carry a lock badge; read ones
 * show an open flap with a letter sheet and a check badge.
 */
@Composable
private fun EnvelopeArt(
    visual: CardVisual,
    progress: Float,
    hovered: Boolean,
    accent: Color,
    modifier: Modifier = Modifier,
) {
    Box(modifier = modifier, contentAlignment = Alignment.Center) {
        Canvas(modifier = Modifier.fillMaxWidth().height(ENVELOPE_ART_HEIGHT_DP.dp)) {
            val w = size.width
            val h = size.height
            val bodyW = w * 0.86f
            val bodyH = h * 0.78f
            val left = (w - bodyW) / 2f
            val top = (h - bodyH) / 2f + h * 0.04f
            val radius = 10.dp.toPx()

            val paperTop = Color(0xFFFFFDF8)
            val paperBottom = Color(0xFFF1E8D6)
            val edge = Color(0x385E5240)

            if (visual == CardVisual.READ) {
                // Letter sheet peeking out of the open envelope.
                val sheetW = bodyW * 0.82f
                val sheetH = bodyH * 0.92f
                val sheetLeft = (w - sheetW) / 2f
                val sheetTop = top - sheetH * 0.42f
                drawRoundRect(
                    color = Color(0xFFFFFDF8),
                    topLeft = androidx.compose.ui.geometry.Offset(sheetLeft, sheetTop),
                    size = androidx.compose.ui.geometry.Size(sheetW, sheetH),
                    cornerRadius = androidx.compose.ui.geometry.CornerRadius(radius * 0.7f, radius * 0.7f),
                )
                repeat(4) { i ->
                    val lineY = sheetTop + sheetH * (0.22f + i * 0.16f)
                    drawLine(
                        color = Color(0x245E5240),
                        start = androidx.compose.ui.geometry.Offset(sheetLeft + sheetW * 0.12f, lineY),
                        end = androidx.compose.ui.geometry.Offset(sheetLeft + sheetW * 0.88f, lineY),
                        strokeWidth = 2.dp.toPx(),
                    )
                }
                // Open flap raised above the envelope.
                val flap = Path().apply {
                    moveTo(left, top)
                    lineTo(left + bodyW / 2f, top - bodyH * 0.42f)
                    lineTo(left + bodyW, top)
                    close()
                }
                drawPath(flap, brush = androidx.compose.ui.graphics.Brush.linearGradient(
                    colors = listOf(Color(0xFFEFE4CE), Color(0xFFE2D3B4)),
                    start = androidx.compose.ui.geometry.Offset(left, top),
                    end = androidx.compose.ui.geometry.Offset(left + bodyW, top - bodyH * 0.4f),
                ))
                drawPath(flap, color = edge, style = Stroke(width = 1.dp.toPx()))
            }

            // Envelope body.
            drawRoundRect(
                brush = androidx.compose.ui.graphics.Brush.verticalGradient(
                    colors = listOf(paperTop, paperBottom),
                    startY = top,
                    endY = top + bodyH,
                ),
                topLeft = androidx.compose.ui.geometry.Offset(left, top),
                size = androidx.compose.ui.geometry.Size(bodyW, bodyH),
                cornerRadius = androidx.compose.ui.geometry.CornerRadius(radius, radius),
            )
            drawRoundRect(
                color = edge,
                topLeft = androidx.compose.ui.geometry.Offset(left, top),
                size = androidx.compose.ui.geometry.Size(bodyW, bodyH),
                cornerRadius = androidx.compose.ui.geometry.CornerRadius(radius, radius),
                style = Stroke(width = 1.dp.toPx()),
            )

            if (visual != CardVisual.READ) {
                // Closed flap triangle.
                val flap = Path().apply {
                    moveTo(left, top + 2.dp.toPx())
                    lineTo(left + bodyW / 2f, top + bodyH * 0.52f)
                    lineTo(left + bodyW, top + 2.dp.toPx())
                    close()
                }
                drawPath(
                    path = flap,
                    brush = androidx.compose.ui.graphics.Brush.linearGradient(
                        colors = listOf(Color(0xFFF7EFDD), Color(0xFFE7D9BE)),
                        start = androidx.compose.ui.geometry.Offset(left, top),
                        end = androidx.compose.ui.geometry.Offset(left + bodyW, top + bodyH * 0.5f),
                    ),
                )
                drawPath(flap, color = edge, style = Stroke(width = 1.dp.toPx()))
            }

            // Wax seal / dwell ring center.
            val sealCenter = androidx.compose.ui.geometry.Offset(w / 2f, top + bodyH * 0.52f)
            val sealR = 15.dp.toPx()
            if (progress > 0.01f || hovered) {
                // Track ring.
                drawCircle(
                    color = Color(0x335E5240),
                    radius = sealR + 7.dp.toPx(),
                    center = sealCenter,
                    style = Stroke(width = 5.dp.toPx()),
                )
                // Progress arc.
                drawArc(
                    color = accent,
                    startAngle = -90f,
                    sweepAngle = 360f * progress.coerceIn(0f, 1f),
                    useCenter = false,
                    topLeft = androidx.compose.ui.geometry.Offset(sealCenter.x - sealR - 7.dp.toPx(), sealCenter.y - sealR - 7.dp.toPx()),
                    size = androidx.compose.ui.geometry.Size((sealR + 7.dp.toPx()) * 2, (sealR + 7.dp.toPx()) * 2),
                    style = Stroke(width = 5.dp.toPx(), cap = androidx.compose.ui.graphics.StrokeCap.Round),
                )
            } else {
                drawCircle(
                    brush = androidx.compose.ui.graphics.Brush.radialGradient(
                        colors = listOf(LampTokens.Accent, LampTokens.AccentPressed),
                        center = sealCenter,
                        radius = sealR,
                    ),
                    radius = sealR,
                    center = sealCenter,
                )
            }
        }

        // Status badge icons over the seal.
        when (visual) {
            CardVisual.LOCKED -> Icon(
                imageVector = PicoIcons.Filled.Lock,
                contentDescription = null,
                tint = Color(0xFFFFF8F2),
                modifier = Modifier.size(20.dp),
            )
            CardVisual.READ -> Box(
                modifier = Modifier
                    .padding(top = 6.dp)
                    .size(30.dp)
                    .clip(CircleShape)
                    .background(LampTokens.Success),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = PicoIcons.Outlined.Check,
                    contentDescription = null,
                    tint = LampTokens.InkOnDark,
                    modifier = Modifier.size(18.dp),
                )
            }
            else -> Unit
        }
    }
}
