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
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.dp
import io.github.boulea7.lampletters.tokens.LampTokens
import io.github.boulea7.lampletters.tokens.SeasonTheme

/**
 * Horizontal anchor of the lamp group as a fraction of the stage width.
 *
 * The right control rail is a fixed 308dp column pinned to the window edge
 * (MainDeskScreen): at the 1040dp minimum width its left edge is at ~0.681w
 * and at the 1120dp default at ~0.704w. The lamp's solid silhouette (base
 * extends to anchor + 0.055w, shade to anchor + ~0.013w) must stay left of
 * that rail at every supported size, so the anchor is 0.585w (base right edge
 * ~0.640w). The soft light cone/reflection may still wash under the glass
 * cards — glow over glass is the intended layered look; the bronze silhouette
 * is no longer hidden behind the control/stats cards.
 */
private const val LAMP_ANCHOR_X_FRACTION = 0.585f

/**
 * The lamp-lit desk stage for the main window, drawn entirely with Compose
 * [Canvas] + gradients (SPEC §4.2; no glTF/3D loading in v1):
 *  - warm plaster wall with a framed window whose sky/foliage follow the season;
 *  - warm wooden desk with plank lines and a lamp reflection;
 *  - a desk-lamp silhouette (base, two arm segments, shade);
 *  - a radial halo + linear light cone under the shade whose color interpolates
 *    2200K warm orange -> 4000K warm white and whose alpha/radius follow the
 *    brightness slider; a slow breathing pulse is disabled by reduce-motion.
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
    val breath = if (reduceMotion) {
        1f
    } else {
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
        animated
    }

    Canvas(modifier = modifier.fillMaxSize()) {
        drawWall()
        drawWindow(season)
        drawDesk(season, lampColor, brightness)
        drawLampAndLight(season, lampColor, brightness, breath)
        // Season ambient tint over the whole room, very subtle.
        drawRect(color = season.AmbientTint)
    }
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

    // Outer warm frame (light wood / cream, gradient edge language).
    drawRoundRect(
        brush = Brush.linearGradient(
            colors = listOf(Color(0xFFFBF6EA), Color(0xFFE3D3B4)),
            start = Offset(left - frame, top - frame),
            end = Offset(left + winW + frame, top + winH + frame),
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
            endY = top + winH,
        ),
        topLeft = Offset(left, top),
        size = Size(winW, winH),
        cornerRadius = androidx.compose.ui.geometry.CornerRadius(radius, radius),
    )

    // Season foliage / light shapes outside the glass.
    val foliageAlpha = 0.55f
    drawCircle(
        color = season.Foliage.copy(alpha = foliageAlpha),
        radius = winW * 0.22f,
        center = Offset(left + winW * 0.22f, top + winH * 0.82f),
    )
    drawCircle(
        color = season.Foliage.copy(alpha = foliageAlpha * 0.8f),
        radius = winW * 0.30f,
        center = Offset(left + winW * 0.55f, top + winH * 0.95f),
    )
    drawCircle(
        color = season.Foliage.copy(alpha = foliageAlpha * 0.6f),
        radius = winW * 0.18f,
        center = Offset(left + winW * 0.85f, top + winH * 0.80f),
    )
    // A soft sun/moon disc matching the season light.
    drawCircle(
        color = Color(0x66FFFFFF),
        radius = winW * 0.09f,
        center = Offset(left + winW * 0.74f, top + winH * 0.24f),
    )

    // Mullions (warm hairline cross).
    val mullion = 4.dp.toPx()
    drawLine(
        color = Color(0x595E5240),
        start = Offset(left + winW / 2, top),
        end = Offset(left + winW / 2, top + winH),
        strokeWidth = mullion,
    )
    drawLine(
        color = Color(0x595E5240),
        start = Offset(left, top + winH / 2),
        end = Offset(left + winW, top + winH / 2),
        strokeWidth = mullion,
    )
    // Glass reflective sheen.
    drawRoundRect(
        brush = Brush.linearGradient(
            colors = listOf(Color(0x55FFFFFF), Color(0x00FFFFFF)),
            start = Offset(left, top),
            end = Offset(left + winW * 0.7f, top + winH),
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

private fun DrawScope.drawLampAndLight(
    season: SeasonTheme,
    lampColor: Color,
    brightness: Float,
    breath: Float,
) {
    val deskTop = size.height * 0.66f
    val baseX = size.width * LAMP_ANCHOR_X_FRACTION
    val baseY = deskTop + (size.height - deskTop) * 0.16f

    // ---- Light cone from the shade down onto the desk (behind the lamp) ----
    val shadeX = baseX - size.width * 0.055f
    val shadeY = size.height * 0.34f
    val coneAlpha = (0.10f + 0.34f * brightness) * breath
    val conePath = Path().apply {
        moveTo(shadeX - size.width * 0.045f, shadeY + size.height * 0.03f)
        lineTo(shadeX + size.width * 0.045f, shadeY + size.height * 0.03f)
        lineTo(baseX + size.width * 0.20f, deskTop + size.height * 0.02f)
        lineTo(baseX - size.width * 0.20f, deskTop + size.height * 0.02f)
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
            start = Offset(shadeX, shadeY),
            end = Offset(baseX, deskTop + size.height * 0.02f),
        ),
    )

    // ---- Radial halo around the shade (brightness + breath drive alpha/radius)
    val haloRadius = size.width * 0.20f * (0.70f + 0.60f * brightness) * breath
    val haloAlpha = (0.22f + 0.58f * brightness) * breath.coerceAtMost(1.1f)
    drawCircle(
        brush = Brush.radialGradient(
            colors = listOf(
                lampColor.copy(alpha = haloAlpha.coerceAtMost(0.85f)),
                lampColor.copy(alpha = (haloAlpha * 0.35f).coerceAtMost(0.4f)),
                lampColor.copy(alpha = 0f),
            ),
            center = Offset(shadeX, shadeY + size.height * 0.02f),
            radius = haloRadius,
        ),
        center = Offset(shadeX, shadeY + size.height * 0.02f),
        radius = haloRadius,
    )

    // ---- Lamp silhouette (warm dark bronze, never pure black) --------------
    val bronze = Color(0xFF3A3128)
    val bronzeLight = Color(0xFF574A3A)
    val stroke = 7.dp.toPx()

    // Base (elliptical foot on the desk).
    drawOval(
        brush = Brush.verticalGradient(listOf(bronzeLight, bronze)),
        topLeft = Offset(baseX - size.width * 0.055f, baseY - size.height * 0.012f),
        size = Size(size.width * 0.11f, size.height * 0.028f),
    )
    // Lower arm: base -> elbow.
    val elbow = Offset(baseX + size.width * 0.012f, baseY - size.height * 0.16f)
    drawLine(
        color = bronze,
        start = Offset(baseX, baseY - size.height * 0.005f),
        end = elbow,
        strokeWidth = stroke,
    )
    // Upper arm: elbow -> shade joint.
    val joint = Offset(shadeX + size.width * 0.02f, shadeY + size.height * 0.05f)
    drawLine(
        color = bronzeLight,
        start = elbow,
        end = joint,
        strokeWidth = stroke * 0.86f,
    )
    // Joint knobs.
    drawCircle(color = bronze, radius = 9.dp.toPx(), center = elbow)
    drawCircle(color = bronze, radius = 8.dp.toPx(), center = joint)

    // Shade: a tapered trapezoid (lamp shade) with the glowing underside.
    val shadeW = size.width * 0.13f
    val shadeH = size.height * 0.075f
    val shadePath = Path().apply {
        moveTo(shadeX - shadeW * 0.30f, shadeY)
        lineTo(shadeX + shadeW * 0.30f, shadeY)
        lineTo(shadeX + shadeW * 0.52f, shadeY + shadeH)
        lineTo(shadeX - shadeW * 0.52f, shadeY + shadeH)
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
            center = Offset(shadeX, shadeY + shadeH * 0.92f),
            radius = shadeW * 0.5f,
        ),
        topLeft = Offset(shadeX - shadeW * 0.46f, shadeY + shadeH * 0.72f),
        size = Size(shadeW * 0.92f, shadeH * 0.42f),
    )
}
