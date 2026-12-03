package io.github.boulea7.lampletters.ui.common

import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.dp
import io.github.boulea7.lampletters.core.model.Season
import kotlin.math.cos
import kotlin.math.sin

/**
 * Distinct glyph for each season (review F11): the desk header chip and the
 * bottom capsule season button used the same PICO `Filled.Sun` for all four
 * seasons, so winter (resolved from AUTO in December) showed a sun. PICO
 * design 6.3.4 ships no leaf / snowflake / sprout vector, so the four marks
 * are drawn as compact line art in the caller's tint (the season accent).
 *
 * The Canvas is expected to be sized by the caller (typically 22.dp); the
 * 24x24 virtual grid is scaled to the actual draw size.
 */
@Composable
fun SeasonIcon(
    season: Season,
    tint: Color,
    modifier: Modifier = Modifier,
) {
    Canvas(modifier = modifier) {
        val strokeWidth = 1.8.dp.toPx()
        when (season) {
            Season.SPRING -> drawSprout(tint, strokeWidth)
            Season.SUMMER -> drawSummerSun(tint, strokeWidth)
            Season.AUTUMN -> drawAutumnLeaf(tint, strokeWidth)
            // AUTO is resolved to a concrete season before reaching the UI;
            // the defensive fallback is the winter snowflake.
            Season.WINTER, Season.AUTO -> drawWinterSnowflake(tint, strokeWidth)
        }
    }
}

private fun DrawScope.grid(): Float = size.width / 24f

private fun deg2rad(degrees: Float): Float = (degrees * Math.PI / 180.0).toFloat()

private fun DrawScope.drawWinterSnowflake(tint: Color, strokeWidth: Float) {
    val u = grid()
    val c = Offset(12f * u, 12f * u)
    val armR = 9f * u
    // Three main axes at 0/60/120 degrees (six rays).
    val axes = listOf(0f, 60f, 120f)
    axes.forEach { deg ->
        val rad = deg2rad(deg)
        val dx = cos(rad) * armR
        val dy = sin(rad) * armR
        drawLine(
            color = tint,
            start = Offset(c.x - dx, c.y - dy),
            end = Offset(c.x + dx, c.y + dy),
            strokeWidth = strokeWidth,
            cap = StrokeCap.Round,
        )
    }
    // Two small barbs on each of the six ray tips.
    val barbAt = 6.1f * u
    val barbLen = 2.5f * u
    for (i in 0 until 6) {
        val theta = deg2rad(i * 60f)
        val px = c.x + cos(theta) * barbAt
        val py = c.y + sin(theta) * barbAt
        listOf(theta + deg2rad(52f), theta - deg2rad(52f)).forEach { barbAngle ->
            drawLine(
                color = tint,
                start = Offset(px, py),
                end = Offset(px + cos(barbAngle) * barbLen, py + sin(barbAngle) * barbLen),
                strokeWidth = strokeWidth,
                cap = StrokeCap.Round,
            )
        }
    }
}

private fun DrawScope.drawAutumnLeaf(tint: Color, strokeWidth: Float) {
    val u = grid()
    val outline = Path().apply {
        moveTo(12f * u, 3f * u)
        cubicTo(20.5f * u, 6f * u, 21.5f * u, 14f * u, 12f * u, 21f * u)
        cubicTo(2.5f * u, 14f * u, 3.5f * u, 6f * u, 12f * u, 3f * u)
        close()
    }
    drawPath(
        path = outline,
        color = tint,
        style = Stroke(width = strokeWidth, cap = StrokeCap.Round, join = StrokeJoin.Round),
    )
    // Central vein and four side veins.
    drawLine(tint, Offset(12f * u, 4.5f * u), Offset(12f * u, 19.5f * u), strokeWidth, StrokeCap.Round)
    drawLine(tint, Offset(12f * u, 10f * u), Offset(16.5f * u, 7.5f * u), strokeWidth, StrokeCap.Round)
    drawLine(tint, Offset(12f * u, 14f * u), Offset(17f * u, 12f * u), strokeWidth, StrokeCap.Round)
    drawLine(tint, Offset(12f * u, 10f * u), Offset(7.5f * u, 7.5f * u), strokeWidth, StrokeCap.Round)
    drawLine(tint, Offset(12f * u, 14f * u), Offset(7f * u, 12f * u), strokeWidth, StrokeCap.Round)
}

private fun DrawScope.drawSprout(tint: Color, strokeWidth: Float) {
    val u = grid()
    // Stem.
    drawLine(
        tint,
        Offset(12f * u, 21f * u),
        Offset(12f * u, 11.5f * u),
        strokeWidth,
        StrokeCap.Round,
    )
    // Left leaf.
    val leftLeaf = Path().apply {
        moveTo(12f * u, 14.5f * u)
        cubicTo(7f * u, 14.5f * u, 3.8f * u, 11f * u, 4.6f * u, 7f * u)
        cubicTo(8.4f * u, 7f * u, 11.6f * u, 9.8f * u, 12f * u, 14.5f * u)
        close()
    }
    drawPath(leftLeaf, color = tint, style = Stroke(width = strokeWidth, cap = StrokeCap.Round, join = StrokeJoin.Round))
    // Right leaf.
    val rightLeaf = Path().apply {
        moveTo(12f * u, 11f * u)
        cubicTo(12.4f * u, 7f * u, 15.8f * u, 4.4f * u, 20f * u, 5f * u)
        cubicTo(19.4f * u, 9.6f * u, 16f * u, 12.2f * u, 12f * u, 11f * u)
        close()
    }
    drawPath(rightLeaf, color = tint, style = Stroke(width = strokeWidth, cap = StrokeCap.Round, join = StrokeJoin.Round))
}

private fun DrawScope.drawSummerSun(tint: Color, strokeWidth: Float) {
    val u = grid()
    val c = Offset(12f * u, 12f * u)
    drawCircle(color = tint, radius = 4.1f * u, center = c)
    for (i in 0 until 8) {
        val theta = deg2rad(i * 45f)
        val inner = 6.4f * u
        val outer = 9.3f * u
        drawLine(
            color = tint,
            start = Offset(c.x + cos(theta) * inner, c.y + sin(theta) * inner),
            end = Offset(c.x + cos(theta) * outer, c.y + sin(theta) * outer),
            strokeWidth = strokeWidth,
            cap = StrokeCap.Round,
        )
    }
}
