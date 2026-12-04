package io.github.boulea7.lampletters.ui.desk

import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.unit.dp
import io.github.boulea7.lampletters.tokens.LampTokens
import io.github.boulea7.lampletters.tokens.SeasonTheme

/**
 * Horizontal anchor of the lamp group as a fraction of the stage width.
 *
 * Glass review P1-1 rework (the glass-only upgrade point this round): the old
 * anchor 0.62w put the lamp arm/joint straight through the third peek envelope
 * card and its terracotta Open CTA fragment — visible in both the main poster
 * frame and detail-1. The anchor moved right to 0.76w. Geometry at the two
 * supported desk tiers (WindowPadding 24dp each side, 20dp shelf/rail gap,
 * fixed 308dp right rail): the bookshelf viewport right edge is ~768dp
 * (0.686w) at 1120dp and ~688dp (0.662w) at 1040dp; the lamp base/shade left
 * edge at (anchor - 0.055w) is then ~790dp / ~733dp — outside the shelf
 * viewport and behind the right control rail (rail starts x>=788dp /
 * x>=708dp). The arm/joint at x>=0.725w no longer crosses the third card's
 * text or CTA. The shade stays in the wall band at
 * [LAMP_SHADE_Y_FRACTION]; the shade/halo are additionally re-drawn by
 * [DeskLampFront] ABOVE the cards; the arms/base/light cone stay in this
 * scene behind the glass.
 */
private const val LAMP_ANCHOR_X_FRACTION = 0.76f

/**
 * Shade top as a fraction of stage height (card row top is ~0.20-0.22h).
 *
 * Glass P1-1 follow-up: after the anchor moved to [LAMP_ANCHOR_X_FRACTION],
 * the front shade (drawn above the foreground rail) touched the right rail
 * card's title glyphs. 0.155 put the shade body at ~106-155dp against the
 * title ink band ~133-151dp; 0.125 cleared the CJK title on the 1120/1040
 * tiers but the English "Lamp & season" thin first letters still caught the
 * glowing underside ellipse. 0.105 lifts the shade body to ~72-122dp and the
 * glow ellipse bottom to ~130dp at 1120x680 (and higher at 1040x640), clear
 * of the title band in both locales; the re-rendered crops are the acceptance.
 */
private const val LAMP_SHADE_Y_FRACTION = 0.105f

/**
 * The lamp-lit desk stage for the main window, drawn entirely with Compose
 * [Canvas] + gradients (SPEC §4.2; no glTF/3D loading in v1):
 *  - warm plaster wall with a framed window whose sky/foliage follow the season
 *    and are clipped to the rounded glass (review F8: foliage no longer spills
 *    below the window frame);
 *  - warm wooden desk with plank lines and a lamp reflection;
 *  - the BACK part of the desk-lamp silhouette (base, two arm segments, light
 *    cone) behind the envelope cards; the front shade + halo live in
 *    [DeskLampFront];
 *  - a radial halo + light color interpolating 2200K warm orange -> 4000K warm
 *    white whose alpha/radius follow the brightness slider; a slow breathing
 *    pulse is disabled by reduce-motion.
 *
 * The envelope cards and glass control cards are Compose overlays on top of
 * this stage; the glow tints them through their translucent glass fills.
 */
@Composable
fun DeskScene(
    season: SeasonTheme,
    lampColor: Color,
    brightness: Float,
    reduceMotion: Boolean,
    modifier: Modifier = Modifier,
) {
    val breath = rememberLampBreath(reduceMotion)

    Canvas(modifier = modifier.fillMaxSize()) {
        drawWall()
        drawWindow(season)
        drawDesk(season, lampColor, brightness)
        drawLampBack(lampColor, brightness, breath)
        // Season ambient tint over the whole room, very subtle.
        drawRect(color = season.AmbientTint)
    }
}

/**
 * Foreground lamp layer (review F3): the raised shade and its warm halo drawn
 * after the envelope/control content so the hero lamp is never covered by the
 * cards. It is a pure draw layer with no pointer input. The geometry and breath
 * animation mirror [DeskScene]'s back lamp so the split reads as one lamp.
 */
@Composable
fun DeskLampFront(
    lampColor: Color,
    brightness: Float,
    reduceMotion: Boolean,
    modifier: Modifier = Modifier,
) {
    val breath = rememberLampBreath(reduceMotion)
    Canvas(modifier = modifier) {
        drawLampFront(lampColor, brightness, breath)
    }
}

@Composable
private fun rememberLampBreath(reduceMotion: Boolean): Float {
    if (reduceMotion) return 1f
    val transition = rememberInfiniteTransition(label = "lampBreath")
    val animated by transition.animateFloat(
        initialValue = 0.94f,
        targetValue = 1.06f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = LampTokens.DurHaloMs, easing = LampTokens.EaseInOut),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "haloBreath",
    )
    return animated
}

/** Shared lamp geometry derived from the current canvas size. */
private class LampGeometry(
    val deskTop: Float,
    val baseX: Float,
    val baseY: Float,
    val shadeX: Float,
    val shadeY: Float,
    val shadeW: Float,
    val shadeH: Float,
    val elbow: Offset,
    val joint: Offset,
)

private fun DrawScope.lampGeometry(): LampGeometry {
    val deskTop = size.height * 0.66f
    val baseX = size.width * LAMP_ANCHOR_X_FRACTION
    val baseY = deskTop + (size.height - deskTop) * 0.16f
    val shadeX = baseX - size.width * 0.055f
    val shadeY = size.height * LAMP_SHADE_Y_FRACTION
    val shadeW = size.width * 0.13f
    val shadeH = size.height * 0.075f
    val elbow = Offset(baseX + size.width * 0.012f, baseY - size.height * 0.16f)
    val joint = Offset(shadeX + size.width * 0.02f, shadeY + size.height * 0.05f)
    return LampGeometry(deskTop, baseX, baseY, shadeX, shadeY, shadeW, shadeH, elbow, joint)
}

private fun DrawScope.drawWall() {
    drawRect(
        brush = Brush.verticalGradient(
            colors = listOf(Color(0xFFF2EBDB), Color(0xFFECE2CC), Color(0xFFE4D6BA)),
            startY = 0f,
            endY = size.height,
        ),
    )
    // Soft vignette to settle the edges (warm, never black).
    drawRect(
        brush = Brush.radialGradient(
            colors = listOf(Color.Transparent, Color(0x2E6B5240)),
            center = Offset(size.width * 0.5f, size.height * 0.42f),
            radius = size.maxDimension * 0.75f,
        ),
    )
}

private fun DrawScope.drawWindow(season: SeasonTheme) {
    // Window sits on the back wall, upper-center-left of the stage.
    val winW = size.width * 0.30f
    val winH = size.height * 0.34f
    val left = size.width * 0.10f
    val top = size.height * 0.08f
    val frame = 10.dp.toPx()
    val radius = 18.dp.toPx()
    val right = left + winW
    val bottom = top + winH

    // Outer warm frame (light wood / cream, gradient edge language).
    drawRoundRect(
        brush = Brush.linearGradient(
            colors = listOf(Color(0xFFFBF6EA), Color(0xFFE3D3B4)),
            start = Offset(left - frame, top - frame),
            end = Offset(right + frame, bottom + frame),
        ),
        topLeft = Offset(left - frame, top - frame),
        size = Size(winW + frame * 2, winH + frame * 2),
        cornerRadius = androidx.compose.ui.geometry.CornerRadius(radius + frame, radius + frame),
    )

    // Sky through the window.
    drawRoundRect(
        brush = Brush.verticalGradient(
            colors = listOf(season.SkyTop, season.SkyBottom),
            startY = top,
            endY = bottom,
        ),
        topLeft = Offset(left, top),
        size = Size(winW, winH),
        cornerRadius = androidx.compose.ui.geometry.CornerRadius(radius, radius),
    )

    // Everything seen through the glass (foliage + sun disc) is clipped to the
    // rounded pane (review F8): the old unclipped circles spilled ~160px below
    // the window frame and showed as a weird vertical color block in the gap
    // between cards. The circles are also shrunk/raised to sit inside.
    val glassClip = Path().apply {
        addRoundRect(
            RoundRect(
                left = left,
                top = top,
                right = right,
                bottom = bottom,
                radiusX = radius,
                radiusY = radius,
            ),
        )
    }
    clipPath(glassClip) {
        val foliageAlpha = 0.55f
        drawCircle(
            color = season.Foliage.copy(alpha = foliageAlpha),
            radius = winW * 0.16f,
            center = Offset(left + winW * 0.20f, top + winH * 0.70f),
        )
        drawCircle(
            color = season.Foliage.copy(alpha = foliageAlpha * 0.8f),
            radius = winW * 0.20f,
            center = Offset(left + winW * 0.52f, top + winH * 0.78f),
        )
        drawCircle(
            color = season.Foliage.copy(alpha = foliageAlpha * 0.6f),
            radius = winW * 0.14f,
            center = Offset(left + winW * 0.84f, top + winH * 0.68f),
        )
        // A soft sun/moon disc matching the season light.
        drawCircle(
            color = Color(0x66FFFFFF),
            radius = winW * 0.09f,
            center = Offset(left + winW * 0.74f, top + winH * 0.24f),
        )
    }

    // Mullions (warm hairline cross), drawn over the clipped glass content.
    val mullion = 4.dp.toPx()
    drawLine(
        color = Color(0x595E5240),
        start = Offset(left + winW / 2, top),
        end = Offset(left + winW / 2, bottom),
        strokeWidth = mullion,
    )
    drawLine(
        color = Color(0x595E5240),
        start = Offset(left, top + winH / 2),
        end = Offset(right, top + winH / 2),
        strokeWidth = mullion,
    )
    // Glass reflective sheen.
    drawRoundRect(
        brush = Brush.linearGradient(
            colors = listOf(Color(0x55FFFFFF), Color(0x00FFFFFF)),
            start = Offset(left, top),
            end = Offset(left + winW * 0.7f, bottom),
        ),
        topLeft = Offset(left, top),
        size = Size(winW, winH),
        cornerRadius = androidx.compose.ui.geometry.CornerRadius(radius, radius),
    )
}

private fun DrawScope.drawDesk(season: SeasonTheme, lampColor: Color, brightness: Float) {
    val deskTop = size.height * 0.66f
    // Wooden desktop gradient (warm walnut / oak).
    drawRect(
        brush = Brush.verticalGradient(
            colors = listOf(Color(0xFFB08A5E), Color(0xFF9A744C), Color(0xFF7E5C3A)),
            startY = deskTop,
            endY = size.height,
        ),
        topLeft = Offset(0f, deskTop),
        size = Size(size.width, size.height - deskTop),
    )
    // Desk front edge highlight.
    drawLine(
        color = Color(0x66FFF0DB),
        start = Offset(0f, deskTop),
        end = Offset(size.width, deskTop),
        strokeWidth = 2.dp.toPx(),
    )
    // Plank seams.
    val seamColor = Color(0x334A3826)
    repeat(4) { i ->
        val y = deskTop + (size.height - deskTop) * (0.22f + i * 0.22f)
        drawLine(
            color = seamColor,
            start = Offset(0f, y),
            end = Offset(size.width, y),
            strokeWidth = 1.5.dp.toPx(),
        )
    }
    // Warm lamp reflection pooling on the desktop (positioned under the lamp).
    val lampX = size.width * LAMP_ANCHOR_X_FRACTION
    val reflectionAlpha = (0.10f + 0.30f * brightness)
    drawOval(
        brush = Brush.radialGradient(
            colors = listOf(lampColor.copy(alpha = reflectionAlpha), lampColor.copy(alpha = 0f)),
            center = Offset(lampX, deskTop + (size.height - deskTop) * 0.32f),
            radius = size.width * 0.26f,
        ),
        topLeft = Offset(lampX - size.width * 0.26f, deskTop + (size.height - deskTop) * 0.02f),
        size = Size(size.width * 0.52f, (size.height - deskTop) * 0.62f),
    )
    // Season tint on the wood bounce.
    drawRect(
        color = season.AmbientTint,
        topLeft = Offset(0f, deskTop),
        size = Size(size.width, size.height - deskTop),
    )
}

/**
 * Back lamp structure (behind the glass cards): light cone, base and arms.
 * The shade + halo are drawn by [drawLampFront] in the foreground layer.
 */
private fun DrawScope.drawLampBack(lampColor: Color, brightness: Float, breath: Float) {
    val g = lampGeometry()

    // ---- Light cone from the raised shade down onto the desk (behind all) ----
    val coneAlpha = (0.10f + 0.34f * brightness) * breath
    val conePath = Path().apply {
        moveTo(g.shadeX - size.width * 0.045f, g.shadeY + size.height * 0.03f)
        lineTo(g.shadeX + size.width * 0.045f, g.shadeY + size.height * 0.03f)
        lineTo(g.baseX + size.width * 0.20f, g.deskTop + size.height * 0.02f)
        lineTo(g.baseX - size.width * 0.20f, g.deskTop + size.height * 0.02f)
        close()
    }
    drawPath(
        path = conePath,
        brush = Brush.linearGradient(
            colors = listOf(
                lampColor.copy(alpha = coneAlpha),
                lampColor.copy(alpha = coneAlpha * 0.35f),
                lampColor.copy(alpha = 0f),
            ),
            start = Offset(g.shadeX, g.shadeY),
            end = Offset(g.baseX, g.deskTop + size.height * 0.02f),
        ),
    )

    // ---- Lamp silhouette (warm dark bronze, never pure black) --------------
    val bronze = Color(0xFF3A3128)
    val bronzeLight = Color(0xFF574A3A)
    val stroke = 7.dp.toPx()

    // Base (elliptical foot on the desk).
    drawOval(
        brush = Brush.verticalGradient(listOf(bronzeLight, bronze)),
        topLeft = Offset(g.baseX - size.width * 0.055f, g.baseY - size.height * 0.012f),
        size = Size(size.width * 0.11f, size.height * 0.028f),
    )
    // Lower arm: base -> elbow.
    drawLine(
        color = bronze,
        start = Offset(g.baseX, g.baseY - size.height * 0.005f),
        end = g.elbow,
        strokeWidth = stroke,
    )
    // Upper arm: elbow -> shade joint.
    drawLine(
        color = bronzeLight,
        start = g.elbow,
        end = g.joint,
        strokeWidth = stroke * 0.86f,
    )
    // Joint knobs.
    drawCircle(color = bronze, radius = 9.dp.toPx(), center = g.elbow)
    drawCircle(color = bronze, radius = 8.dp.toPx(), center = g.joint)
}

/**
 * Front lamp layer (above the cards): the breathing radial halo around the
 * raised shade, the tapered bronze shade and its glowing underside.
 */
private fun DrawScope.drawLampFront(lampColor: Color, brightness: Float, breath: Float) {
    val g = lampGeometry()

    // ---- Radial halo around the shade (brightness + breath drive alpha/radius)
    val haloRadius = size.width * 0.20f * (0.70f + 0.60f * brightness) * breath
    val haloAlpha = (0.22f + 0.58f * brightness) * breath.coerceAtMost(1.1f)
    val haloCenter = Offset(g.shadeX, g.shadeY + size.height * 0.02f)
    drawCircle(
        brush = Brush.radialGradient(
            colors = listOf(
                lampColor.copy(alpha = haloAlpha.coerceAtMost(0.85f)),
                lampColor.copy(alpha = (haloAlpha * 0.35f).coerceAtMost(0.4f)),
                lampColor.copy(alpha = 0f),
            ),
            center = haloCenter,
            radius = haloRadius,
        ),
        center = haloCenter,
        radius = haloRadius,
    )

    // ---- Shade: a tapered trapezoid (lamp shade) with the glowing underside.
    val shadePath = Path().apply {
        moveTo(g.shadeX - g.shadeW * 0.30f, g.shadeY)
        lineTo(g.shadeX + g.shadeW * 0.30f, g.shadeY)
        lineTo(g.shadeX + g.shadeW * 0.52f, g.shadeY + g.shadeH)
        lineTo(g.shadeX - g.shadeW * 0.52f, g.shadeY + g.shadeH)
        close()
    }
    drawPath(
        path = shadePath,
        brush = Brush.verticalGradient(listOf(Color(0xFF4A3F31), Color(0xFF2E2920))),
    )
    // Shade rim highlight (gradient reflective edge language).
    drawPath(
        path = shadePath,
        color = Color(0x66FFF0DB),
        style = Stroke(width = 1.5.dp.toPx()),
    )
    // Glowing bulb / underside of the shade.
    drawOval(
        brush = Brush.radialGradient(
            colors = listOf(lampColor, lampColor.copy(alpha = 0.25f)),
            center = Offset(g.shadeX, g.shadeY + g.shadeH * 0.92f),
            radius = g.shadeW * 0.5f,
        ),
        topLeft = Offset(g.shadeX - g.shadeW * 0.46f, g.shadeY + g.shadeH * 0.72f),
        size = Size(g.shadeW * 0.92f, g.shadeH * 0.42f),
    )
}
