package io.github.boulea7.lampletters.ui.common

import android.graphics.Typeface
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.pico.spatial.ui.design.Button
import com.pico.spatial.ui.design.ButtonDefaults
import com.pico.spatial.ui.design.Icon
import com.pico.spatial.ui.design.Slider
import com.pico.spatial.ui.design.SliderDefaults
import com.pico.spatial.ui.design.Text
import io.github.boulea7.lampletters.state.LampToast
import io.github.boulea7.lampletters.tokens.LampTokens
import io.github.boulea7.lampletters.tokens.lampGlassSurface
import io.github.boulea7.lampletters.tokens.lampHitTarget
import kotlinx.coroutines.delay

/** Bundled OFL font asset path (see ASSET_CREDITS.md). */
object LampFontPaths {
    const val SERIF = "fonts/NotoSerifSC.ttf"
}

/** Cached Android [Typeface] for the Canvas PNG exporter. */
object LampTypefaces {
    @Volatile private var serif: Typeface? = null

    fun serif(context: android.content.Context): Typeface? = synchronized(this) {
        serif ?: runCatching { Typeface.createFromAsset(context.applicationContext.assets, LampFontPaths.SERIF) }
            .getOrNull()?.also { serif = it }
    }
}

/** Noto Serif SC for letter bodies; falls back to the system serif if the asset
 *  cannot be loaded (never crashes composition). */
@Composable
fun rememberLampSerifFamily(): FontFamily {
    val context = LocalContext.current
    return remember {
        runCatching { FontFamily(Typeface.createFromAsset(context.assets, LampFontPaths.SERIF)) }
            .getOrElse { FontFamily.Serif }
    }
}

/**
 * Locale-correct label/value metadata line used by the reader header and the
 * locked-letter panel. [separator] is the localized colon (`：` for zh, `:` for
 * en); the 8dp spacing after the label keeps the ASCII colon airy.
 */
@Composable
fun LampMetaLine(
    label: String,
    value: String,
    separator: String,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Text(
            text = label + separator,
            fontSize = LampTokens.MetaSize,
            fontWeight = LampTokens.StrongWeight,
            color = LampTokens.Ink3,
        )
        Text(
            text = value,
            fontSize = LampTokens.MetaSize,
            fontWeight = LampTokens.BodyWeight,
            color = LampTokens.Ink2,
        )
    }
}

/**
 * Single primary action per screen in the brand terracotta (review F4: the old
 * warm-espresso near-black fill clashed with the store icon/brand clay and
 * introduced large dark blocks). The solid [LampTokens.PrimaryAction] stop
 * (#A84E2E) with milk text ([LampTokens.InkOnDark]) measures ~5.2:1, satisfying
 * the 4.5:1 text contrast rule. Always carries the 60dp hit target.
 */
@Composable
fun LampPrimaryButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    leadingIcon: ImageVector? = null,
    iconContentDescription: String? = null,
    maxLines: Int = Int.MAX_VALUE,
    /**
     * Whole-button accessibility name. Prefer this over [iconContentDescription]
     * when the button has no leading icon: the icon description is only attached
     * to the optional [Icon] and was silently dropped for icon-less CTAs
     * (interaction 问题7, e.g. the envelope card Open button).
     */
    contentDescription: String? = null,
) {
    Button(
        onClick = onClick,
        enabled = enabled,
        modifier = modifier
            .lampHitTarget()
            .then(
                if (contentDescription != null) {
                    Modifier.semantics { this.contentDescription = contentDescription }
                } else {
                    Modifier
                },
            ),
        colors = ButtonDefaults.buttonColors(
            containerColor = LampTokens.PrimaryAction,
            contentColor = LampTokens.InkOnDark,
        ),
        shape = RoundedCornerShape(LampTokens.RadiusControl),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            if (leadingIcon != null) {
                Icon(
                    imageVector = leadingIcon,
                    contentDescription = iconContentDescription,
                    tint = LampTokens.InkOnDark,
                    modifier = Modifier.size(22.dp),
                )
            }
            Text(
                text = text,
                fontSize = LampTokens.BodySize,
                fontWeight = LampTokens.StrongWeight,
                color = LampTokens.InkOnDark,
                maxLines = maxLines,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

/**
 * Secondary warm-glass button with warm ink text. Review F10 strengthened the
 * container from the near-transparent 80% white chrome (which vanished on the
 * white reader/writing panels) to an opaque warm greige with a 1dp warm
 * hairline edge, so the control reads as a button on both the brown desk scene
 * and the near-white panels. [danger] uses the clay-red fill for destructive
 * commits. [leadingContent] lets callers supply a custom 22dp glyph (e.g. the
 * per-season Canvas icon) instead of a PICO [ImageVector].
 */
@Composable
fun LampGlassButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    leadingIcon: ImageVector? = null,
    iconContentDescription: String? = null,
    danger: Boolean = false,
    leadingContent: (@Composable () -> Unit)? = null,
    maxLines: Int = Int.MAX_VALUE,
    /** Whole-button accessibility name (see [LampPrimaryButton]). */
    contentDescription: String? = null,
) {
    val container = if (danger) LampTokens.Danger else LampTokens.GlassButtonFill
    val content = if (danger) Color(0xFFFFF8F2) else LampTokens.Ink1
    val shape = RoundedCornerShape(LampTokens.RadiusControl)
    Button(
        onClick = onClick,
        enabled = enabled,
        modifier = modifier
            .lampHitTarget()
            .border(width = 1.dp, color = LampTokens.HairlineStrong, shape = shape)
            .then(
                if (contentDescription != null) {
                    Modifier.semantics { this.contentDescription = contentDescription }
                } else {
                    Modifier
                },
            ),
        colors = ButtonDefaults.buttonColors(containerColor = container, contentColor = content),
        shape = shape,
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            when {
                leadingContent != null -> leadingContent()
                leadingIcon != null -> Icon(
                    imageVector = leadingIcon,
                    contentDescription = iconContentDescription,
                    tint = content,
                    modifier = Modifier.size(22.dp),
                )
            }
            Text(
                text = text,
                fontSize = LampTokens.BodySize,
                fontWeight = LampTokens.StrongWeight,
                color = content,
                maxLines = maxLines,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

/**
 * The app-wide themed slider (review F2): the PICO SDK default colors rendered
 * an almost invisible warm-grey groove on white glass and the filled segment
 * even came out near-white. Here the groove is an opaque warm taupe
 * ([LampTokens.SliderTrack]) and the filled portion uses the brand terracotta
 * ramp ([LampTokens.Accent] -> [LampTokens.AccentPressed]); the thumb is milk
 * paper with the pressed brand shade. The 60dp gaze/pinch hit target is kept.
 * Used by the desk lamp card and the settings panel so every slider shares the
 * same contract.
 */
@Composable
fun LampSlider(
    value: Float,
    onValueChange: (Float) -> Unit,
    valueRange: ClosedFloatingPointRange<Float>,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
) {
    Slider(
        value = value,
        onValueChange = onValueChange,
        modifier = modifier.lampHitTarget(),
        valueRange = valueRange,
        enabled = enabled,
        colors = SliderDefaults.sliderColors(
            trackColor = LampTokens.SliderTrack,
            progressColor = LampTokens.Accent,
            progressHighColor = LampTokens.AccentPressed,
            thumbColor = LampTokens.Paper2,
            thumbHighColor = LampTokens.AccentPressed,
        ),
    )
}

/** A labeled settings row: title (and optional subtitle) on the start, a
 *  trailing control slot. Minimum row height keeps gaze targets comfortable. */
@Composable
fun LampSettingRow(
    title: String,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    trailing: @Composable () -> Unit,
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(LampTokens.GapMin),
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                fontSize = LampTokens.BodySize,
                fontWeight = LampTokens.BodyWeight,
                color = LampTokens.Ink1,
            )
            if (subtitle != null) {
                Text(
                    text = subtitle,
                    fontSize = LampTokens.MetaSize,
                    fontWeight = LampTokens.BodyWeight,
                    color = LampTokens.Ink3,
                )
            }
        }
        trailing()
    }
}

/** Section heading used inside cards/panels. */
@Composable
fun LampSectionLabel(text: String, modifier: Modifier = Modifier) {
    Text(
        text = text,
        modifier = modifier,
        fontSize = LampTokens.TitleSmSize,
        fontWeight = LampTokens.StrongWeight,
        color = LampTokens.Ink1,
    )
}

/**
 * Modal confirmation overlay rendered at a window root. It is a custom glass
 * dialog (not the SDK AlertDialog) so its layout is fully controlled and it
 * works identically in all three containers; it always offers Cancel plus an
 * explicit confirm, and the controller back handler dismisses it.
 *
 * The full-screen scrim is itself a clickable/pointer-consuming layer: gaze or
 * pinch on the dimmed background never reaches the controls behind the modal,
 * and tapping the scrim dismisses the dialog. [confirmEnabled] lets callers
 * block the confirm button while a submission is in flight; [opaque] follows
 * the global reduce-transparency setting.
 */
@Composable
fun LampConfirmDialog(
    title: String,
    body: String,
    confirmText: String,
    cancelText: String,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
    destructive: Boolean = false,
    confirmEnabled: Boolean = true,
    opaque: Boolean = false,
) {
    val scrimInteraction = remember { MutableInteractionSource() }
    Box(modifier = Modifier.fillMaxSize()) {
        // Consumes all background pointer input so the modal is truly modal.
        // Role.Button gives the scrim a semantics role and clears the CE-010
        // raw-clickable finding (the scrim is a deliberate dismiss control).
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color(0x423A3226))
                .clickable(
                    interactionSource = scrimInteraction,
                    indication = null,
                    role = Role.Button,
                    onClick = onDismiss,
                ),
        )
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(32.dp),
            contentAlignment = Alignment.Center,
        ) {
            // Modal focus containment (interaction 问题8): the scrim is a
            // Role.Button dismiss target and the desk's background lamp sliders
            // are disabled while a main modal is open (see DeskForegroundContent).
            // NOTE: the upstream Modifier.focusGroup() API is absent from the
            // PICO modified Compose UI fork (com.pico.spatial.ui:ui 2.2.3,
            // which replaces androidx.compose.ui:ui on the classpath), so the
            // card itself does not call focusGroup(); the gating above plus the
            // dialog's own Cancel/Confirm buttons keep the modal interactive.
            Column(
                modifier = Modifier
                    .widthIn(max = 560.dp)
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
                    text = title,
                    fontSize = LampTokens.TitleSize,
                    fontWeight = LampTokens.StrongWeight,
                    color = LampTokens.Ink1,
                )
                Text(
                    text = body,
                    fontSize = LampTokens.BodySize,
                    fontWeight = LampTokens.BodyWeight,
                    color = LampTokens.Ink2,
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(LampTokens.GapMin, Alignment.End),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    LampGlassButton(text = cancelText, onClick = onDismiss)
                    if (destructive) {
                        LampGlassButton(
                            text = confirmText,
                            onClick = onConfirm,
                            danger = true,
                            enabled = confirmEnabled,
                        )
                    } else {
                        LampPrimaryButton(
                            text = confirmText,
                            onClick = onConfirm,
                            enabled = confirmEnabled,
                        )
                    }
                }
            }
        }
    }
}

/**
 * Transient glass toast pill. Observes a controller [LampToast] (id changes
 * re-trigger the timer) and auto-hides after [AUTO_DISMISS_MS].
 */
@Composable
fun LampToastHost(
    toast: LampToast?,
    modifier: Modifier = Modifier,
    bottomInset: Dp = 120.dp,
    opaque: Boolean = false,
    onConsumed: () -> Unit = {},
) {
    var visible by remember { mutableStateOf<LampToast?>(null) }
    LaunchedEffect(toast?.id) {
        if (toast != null) {
            visible = toast
            delay(AUTO_DISMISS_MS)
            visible = null
            onConsumed()
        }
    }
    Box(
        modifier = modifier
            .fillMaxSize()
            .padding(bottom = bottomInset)
            .padding(horizontal = 24.dp),
        contentAlignment = Alignment.BottomCenter,
    ) {
        AnimatedVisibility(
            visible = visible != null,
            enter = fadeIn(tween(LampTokens.DurBaseMs)),
            exit = fadeOut(tween(LampTokens.DurBaseMs)),
        ) {
            Row(
                modifier = Modifier
                    .lampGlassSurface(
                        shape = RoundedCornerShape(LampTokens.RadiusPill),
                        fill = LampTokens.GlassChromeStrong,
                        opaque = opaque,
                        elevation = 10.dp,
                    )
                    .padding(horizontal = 24.dp, vertical = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Text(
                    text = visible?.message.orEmpty(),
                    fontSize = LampTokens.MetaSize,
                    fontWeight = LampTokens.StrongWeight,
                    color = LampTokens.Ink1,
                )
            }
        }
    }
}

/**
 * Local one-shot toast for a single window (reader export results).
 *
 * [token] is an incrementing sequence so repeating the same [message] (e.g. two
 * successful exports of the same kind within the dismiss window) restarts the
 * auto-hide timer instead of leaving the old timer running.
 */
@Composable
fun LampLocalToast(
    message: String?,
    modifier: Modifier = Modifier,
    bottomInset: Dp = 32.dp,
    token: Long = 0L,
    opaque: Boolean = false,
    onDismiss: () -> Unit,
) {
    LaunchedEffect(message, token) {
        if (message != null) {
            delay(AUTO_DISMISS_MS)
            onDismiss()
        }
    }
    if (message == null) return
    Box(
        modifier = modifier
            .fillMaxSize()
            .padding(bottom = bottomInset)
            .padding(horizontal = 24.dp),
        contentAlignment = Alignment.BottomCenter,
    ) {
        Row(
            modifier = Modifier
                .lampGlassSurface(
                    shape = RoundedCornerShape(LampTokens.RadiusPill),
                    fill = LampTokens.GlassChromeStrong,
                    opaque = opaque,
                    elevation = 10.dp,
                )
                .padding(horizontal = 24.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Text(
                text = message,
                fontSize = LampTokens.MetaSize,
                fontWeight = LampTokens.StrongWeight,
                color = LampTokens.Ink1,
            )
        }
    }
}

private const val AUTO_DISMISS_MS = 3600L
