package io.github.boulea7.lampletters.tokens

import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.Easing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.boulea7.lampletters.core.model.Season
import io.github.boulea7.lampletters.core.rules.LampRules

/**
 * 灯下回信 — the app's single theme-token source, ported from the white liquid
 * glass v1 token set (`pico-design-lab/glass/v1/compose/GlassTokens.kt`) and
 * re-tuned to the warm paper / lamp-light palette locked by SPEC §4.
 *
 * Every screen reads colors, radii, spacing, type sizes, rim brushes and motion
 * from this object so the four seasons, the lamp controls and the glass tiers
 * stay consistent across the main desk window, the reader window, the writing
 * desk window and the settings Subwindow.
 *
 * Hard visual rules (SPEC §4.1 / §12.3):
 * - no black or dark-grey solid borders; edges are the gradient reflective rim
 *   ([RimLight]) or the warm low-alpha hairline ([Hairline]);
 * - glass fills carry alpha in default mode; the reduce-transparency mode
 *   switches to opaque warm paper ([Modifier.lampGlassSurface] `opaque = true`);
 * - every interactive target is at least 60.dp ([lampHitTarget]).
 */
object LampTokens {

    // ---- Paper palette (warm cream; never pure white over the room) --------
    val Paper0: Color = Color(0xFFF4F1EA) // page fallback paper
    val Paper1: Color = Color(0xFFFAF8F3) // lightest milk paper (window opaque)
    val Paper2: Color = Color(0xFFFFFDF8) // brightest paper (cards / modal)

    val Ink1: Color = Color(0xFF23201A) // primary text, warm near-black
    val Ink2: Color = Color(0xFF4C463C) // secondary text
    val Ink3: Color = Color(0xFF6B6354) // muted text (>= 4.5:1 on 86% paper glass)
    val Ink4: Color = Color(0xFF746B5A) // placeholder
    val InkOnDark: Color = Color(0xFFFBF7EF) // milk text on espresso buttons

    // ---- Brand accent (single clay terracotta; constant across seasons) ----
    val Accent: Color = Color(0xFFC05F3C)
    val AccentPressed: Color = Color(0xFFA84E2E)
    val AccentSoft: Color = Color(0x1FC05F3C) // rgba(192,95,60,.12)
    val AccentInk: Color = Color(0xFFFFF8F2)

    val Success: Color = Color(0xFF3F7A5B)
    val SuccessSoft: Color = Color(0x213F7A5B)
    val Warning: Color = Color(0xFFB07D2B)
    val WarningSoft: Color = Color(0x24B07D2B)
    val Danger: Color = Color(0xFFB2402F)
    val DangerSoft: Color = Color(0x1FB2402F)
    val DangerInk: Color = Color(0xFF8E3327)

    // ---- Glass material tiers (ARGB from the Glass v1 CSS rgba values) -----
    val GlassWindow: Color = Color(0xDBFCFAF5) // ~86% warm milk white (main/reader)
    val GlassWindowStrong: Color = Color(0xF0FDFBF7) // ~94% strong reading surface
    val GlassCard: Color = Color(0xB8FFFDF8) // ~72% inner cards
    val GlassCardHover: Color = Color(0xEBFFFEFA) // ~92% hovered card
    val GlassChrome: Color = Color(0x9EFAF7F0) // ~62% chrome capsules / sliders
    val GlassChromeStrong: Color = Color(0xCCFDFBF7) // ~80%
    val GlassInput: Color = Color(0xA8FFFFFF) // ~66% input fields
    val GlassPill: Color = Color(0x85FFFFFF) // ~52% ornament pill

    // ---- Warm hairlines / tracks (low alpha warm grey; never black) --------
    val Hairline: Color = Color(0x245E5240) // rgba(94,82,64,.14)
    val HairlineStrong: Color = Color(0x385E5240) // rgba(94,82,64,.22)
    val Track: Color = Color(0x215E5240)

    // ---- Slider chrome (review F2): the SDK default track washed out on white
    // glass and its filled segment rendered near-white. The unfilled groove is
    // an opaque warm taupe with enough contrast against the paper card, and the
    // filled segment uses the brand terracotta ramp (glass/v1 .gk-range--accent).
    val SliderTrack: Color = Color(0xFFC9B99C) // warm taupe groove (~2.4:1 on paper)
    val SliderTrackEdge: Color = Color(0x335E5240) // soft warm edge over the groove

    // ---- Secondary glass button surface (review F10): the 80% white chrome
    // fill vanished on the near-white reader/writing panels. A more opaque warm
    // greige plus the strong warm hairline keeps the control legible on both the
    // brown desk scene and the white reading/writing surfaces.
    val GlassButtonFill: Color = Color(0xFFEDE4D2) // opaque warm greige
    val GlassButtonFillPressed: Color = Color(0xFFE2D5BC)

    // ---- Espresso ink surfaces (legacy glass/v1 action fill) --------------
    // Review F4 moved every large action fill to the brand terracotta
    // (LampPrimaryButton uses AccentPressed with InkOnDark text, ~5.2:1). These
    // espresso stops remain available for small ink artwork / the lamp silhouette
    // family; they must not be used as large button blocks anymore.
    val PrimaryButtonTop: Color = Color(0xFF2E2920)
    val PrimaryButtonBottom: Color = Color(0xFF1D1A14)
    val PrimaryButtonGradient: Brush = Brush.verticalGradient(
        0f to PrimaryButtonTop,
        1f to PrimaryButtonBottom,
    )

    // Brand action fill for primary buttons: the darker terracotta stop keeps
    // milk text at >= 4.5:1 (Accent #C05F3C alone is only ~3.8:1 with milk).
    val PrimaryAction: Color = AccentPressed // #A84E2E, ~5.2:1 with InkOnDark
    val PrimaryActionPressed: Color = Color(0xFF93401F)

    // ---- Reflective rim + face light (the no-black-border replacement) ------
    val RimLight: Brush = Brush.linearGradient(
        0.00f to Color(0xFAFFFFFF),
        0.14f to Color(0xB8FFFFFF),
        0.38f to Color(0x2EFFFFFF),
        0.52f to Color(0x0DFFFFFF),
        0.74f to Color(0x4DFFFFFF),
        1.00f to Color(0xD1FFFFFF),
    )

    val FaceLight: Brush = Brush.linearGradient(
        0.00f to Color.White.copy(alpha = 0.90f),
        0.42f to Color.White.copy(alpha = 0.10f),
        0.56f to Color.Transparent,
        1.00f to Color(0x40FFF0DB), // warm bounce rgba(255,240,219,.25)
    )

    val ShadowTint: Color = Color(0x4D423626) // warm three-layer shadow tint

    // ---- Concentric radii (SPEC §4.1: window 32 -> panel/letter 22 -> 16) -
    val RadiusWindow: Dp = 32.dp
    val RadiusPanel: Dp = 22.dp
    val RadiusControl: Dp = 16.dp
    val RadiusIcon: Dp = 14.dp
    val RadiusPill: Dp = 999.dp

    // ---- Spacing / ergonomics ---------------------------------------------
    val HitMin: Dp = 60.dp
    val GapMin: Dp = 16.dp
    val DestructiveGap: Dp = 24.dp
    val SectionGap: Dp = 24.dp
    val WindowPadding: Dp = 24.dp
    val CardPadding: Dp = 20.dp
    val SubwindowWidth: Dp = 400.dp
    val TextareaMinHeight: Dp = 240.dp

    // ---- Typography scale (spatial floor: meta >= 15sp, no light weights) --
    val DisplaySize = 34.sp
    val TitleSize = 22.sp
    val TitleSmSize = 19.sp
    val BodySize = 17.sp
    val MetaSize = 15.sp
    val BodyWeight: FontWeight = FontWeight.Medium
    val StrongWeight: FontWeight = FontWeight.SemiBold
    val BoldWeight: FontWeight = FontWeight.Bold

    // Reader typography defaults (see ReadingTypography for the adjustable range)
    const val ReaderDefaultSizeSp: Float = 22f
    const val ReaderDefaultLineSpacing: Float = 1.8f

    // ---- Motion (Glass v1 durations / easings; reduced-motion collapses) --
    const val DurFastMs: Int = 150
    const val DurBaseMs: Int = 260
    const val DurSlowMs: Int = 460
    const val DurOpenMs: Int = 450 // envelope flap opening (SPEC 6.2)
    const val DurHaloMs: Int = 2200 // lamp halo breathing period
    const val DwellMs: Long = 1_000L
    const val DwellCancelDecayMs: Long = 200L

    val EaseOut: Easing = CubicBezierEasing(0.22f, 1f, 0.36f, 1f)
    val EaseInOut: Easing = CubicBezierEasing(0.65f, 0f, 0.35f, 1f)
    val EaseSpring: Easing = CubicBezierEasing(0.34f, 1.45f, 0.64f, 1f)

    const val GazeScale: Float = 1.025f
    const val PressScale: Float = 0.965f

    fun <T> contentSpring() = spring<T>(
        dampingRatio = Spring.DampingRatioNoBouncy,
        stiffness = Spring.StiffnessMediumLow,
    )

    fun <T> openSpring() = spring<T>(
        dampingRatio = Spring.DampingRatioMediumBouncy,
        stiffness = Spring.StiffnessMedium,
    )
}

/** Seasonal palette for the desk scene (SPEC §4.2 table). Brand clay and the
 *  primary espresso button never change with the season. */
data class SeasonTheme(
    val season: Season,
    /** Upper sky / window light gradient stops. */
    val SkyTop: Color,
    val SkyBottom: Color,
    /** Distant foliage / shadow shape color outside the window. */
    val Foliage: Color,
    /** Season accent used for envelope dots / small highlights. */
    val Accent: Color,
    /** Tint mixed into the desk reflection / ambient light. */
    val AmbientTint: Color,
    /** Label key into LampCopy (resolved by the UI layer). */
    val labelZh: String,
    val labelEn: String,
) {
    companion object {
        val SPRING = SeasonTheme(
            season = Season.SPRING,
            SkyTop = Color(0xFFDCEBD8), // 嫩绿天光
            SkyBottom = Color(0xFFF2D7D5), // 樱粉
            Foliage = Color(0xFF9DBF9A),
            Accent = Color(0xFF7A9B6E), // 新芽绿
            AmbientTint = Color(0x147A9B6E),
            labelZh = "春",
            labelEn = "Spring",
        )
        val SUMMER = SeasonTheme(
            season = Season.SUMMER,
            SkyTop = Color(0xFFCFE4E8), // 清蓝天光
            SkyBottom = Color(0xFFE4EFE6),
            Foliage = Color(0xFF9DBF9A), // 浓绿树影
            Accent = Color(0xFF55704A), // 夏绿
            AmbientTint = Color(0x1455704A),
            labelZh = "夏",
            labelEn = "Summer",
        )
        val AUTUMN = SeasonTheme(
            season = Season.AUTUMN,
            SkyTop = Color(0xFFF0D9B5), // 琥珀天光
            SkyBottom = Color(0xFFF6E7CE),
            Foliage = Color(0xFFC08A3E), // 赭叶
            Accent = Color(0xFFA84E2E), // 赭橙
            AmbientTint = Color(0x18C08A3E),
            labelZh = "秋",
            labelEn = "Autumn",
        )
        val WINTER = SeasonTheme(
            season = Season.WINTER,
            SkyTop = Color(0xFFDCE6F0), // 冷蓝白雪光
            SkyBottom = Color(0xFFEEF3F8),
            Foliage = Color(0xFFB9C8D8),
            Accent = Color(0xFF3F6480), // 霜蓝
            AmbientTint = Color(0x183F6480),
            labelZh = "冬",
            labelEn = "Winter",
        )

        fun forSeason(season: Season): SeasonTheme = when (season) {
            Season.SPRING -> SPRING
            Season.SUMMER -> SUMMER
            Season.AUTUMN -> AUTUMN
            Season.WINTER -> WINTER
            Season.AUTO -> WINTER // resolved before lookup; defensive fallback
        }
    }
}

/** Lamp light color as a Compose [Color] from the locked 2200–4000K ramp. */
fun lampLightColor(colorTempK: Int): Color {
    val c = LampRules.lampColor(colorTempK)
    return Color(c.r, c.g, c.b)
}

/** Enforces the 60.dp x 60.dp eye-gaze + pinch minimum hit target. */
fun Modifier.lampHitTarget(): Modifier =
    this.sizeIn(minWidth = LampTokens.HitMin, minHeight = LampTokens.HitMin)

/**
 * Warm white liquid-glass surface: warm translucent fill, upper-left softbox /
 * warm bounce face light and the 1dp reflective gradient rim (a light edge,
 * never a black border), plus a warm elevation shadow.
 *
 * In reduce-transparency mode ([opaque] = true) the surface becomes an opaque
 * warm paper slab (never pure white/black) with a warm hairline edge.
 */
fun Modifier.lampGlassSurface(
    shape: Shape = RoundedCornerShape(LampTokens.RadiusPanel),
    fill: Color = LampTokens.GlassCard,
    opaque: Boolean = false,
    rim: Brush = LampTokens.RimLight,
    faceLight: Brush = LampTokens.FaceLight,
    elevation: Dp = 8.dp,
): Modifier {
    if (opaque) {
        return this
            .shadow(elevation, shape, clip = false, ambientColor = LampTokens.ShadowTint, spotColor = LampTokens.ShadowTint)
            .clip(shape)
            .background(LampTokens.Paper1)
            .border(width = 1.dp, color = LampTokens.HairlineStrong, shape = shape)
    }
    return this
        .shadow(elevation, shape, clip = false, ambientColor = LampTokens.ShadowTint, spotColor = LampTokens.ShadowTint)
        .clip(shape)
        .background(fill)
        .background(faceLight)
        .border(width = 1.dp, brush = rim, shape = shape)
}

/** Warm hairline border for drawn paper/envelope edges where a gradient rim is
 *  not appropriate (e.g. the exported PNG uses the same color on Canvas). */
val WarmHairlineColor: Color = LampTokens.Hairline
