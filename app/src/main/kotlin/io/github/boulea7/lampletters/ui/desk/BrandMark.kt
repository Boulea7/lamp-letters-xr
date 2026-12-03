package io.github.boulea7.lampletters.ui.desk

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.pico.spatial.ui.design.Text
import io.github.boulea7.lampletters.tokens.LampTokens

/**
 * Warm brand tile for the desk header (review F5): replaces the old 52dp
 * near-black espresso tile with a generic white bulb glyph that clashed with
 * the warm illustrated store icon. This mini mark reuses the exact brand
 * motif of `store/source/icon-source-1024.png` — cream envelope, terracotta
 * 「灯」 wax seal and the bronze desk lamp with warm glow — drawn in Compose so
 * the JVM screenshot harness renders it without bitmap-resource risk.
 *
 * The Canvas uses a 100x100 virtual grid scaled to the tile; the seal glyph
 * is a real [Text] so the 「灯」 character stays crisp.
 */
@Composable
fun LampBrandMark(modifier: Modifier = Modifier) {
    val tileShape = RoundedCornerShape(16.dp)
    Box(
        modifier = modifier
            .size(52.dp)
            .background(
                Brush.verticalGradient(
                    colors = listOf(Color(0xFFFCF5E8), Color(0xFFEAD6B6)),
                ),
                shape = tileShape,
            )
            .border(width = 1.dp, color = LampTokens.HairlineStrong, shape = tileShape),
        contentAlignment = Alignment.Center,
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val u = size.width / 100f
            fun px(v: Float) = v * u

            // Warm lamp halo behind the shade.
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(Color(0x80F3C98F), Color(0x00F3C98F)),
                    center = Offset(px(50f), px(26f)),
                    radius = px(30f),
                ),
                radius = px(30f),
                center = Offset(px(50f), px(26f)),
            )

            val bronze = Color(0xFF3A3128)
            val bronzeLight = Color(0xFF574A3A)

            // Lamp base (elliptical foot resting on the envelope top).
            drawOval(
                brush = Brush.verticalGradient(listOf(bronzeLight, bronze)),
                topLeft = Offset(px(44f), px(47f)),
                size = Size(px(32f), px(7f)),
            )
            // Lower + upper arms and joints.
            drawLine(
                color = bronze,
                start = Offset(px(58f), px(48f)),
                end = Offset(px(66f), px(36f)),
                strokeWidth = px(3.2f),
            )
            drawCircle(color = bronze, radius = px(2.7f), center = Offset(px(66f), px(36f)))
            drawLine(
                color = bronzeLight,
                start = Offset(px(66f), px(36f)),
                end = Offset(px(58f), px(27f)),
                strokeWidth = px(2.6f),
            )
            drawCircle(color = bronze, radius = px(2.3f), center = Offset(px(58f), px(27f)))

            // Shade trapezoid with the glowing underside.
            val shade = Path().apply {
                moveTo(px(42f), px(14f))
                lineTo(px(58f), px(14f))
                lineTo(px(63f), px(27f))
                lineTo(px(37f), px(27f))
                close()
            }
            drawPath(
                path = shade,
                brush = Brush.verticalGradient(listOf(Color(0xFF4A3F31), Color(0xFF2E2920))),
            )
            drawPath(
                path = shade,
                color = Color(0x66FFF0DB),
                style = Stroke(width = px(1f)),
            )
            drawOval(
                brush = Brush.radialGradient(
                    colors = listOf(Color(0xFFFFE7B8), Color(0x40F2B96E)),
                    center = Offset(px(50f), px(27.5f)),
                    radius = px(11f),
                ),
                topLeft = Offset(px(39f), px(24.3f)),
                size = Size(px(22f), px(6.4f)),
            )

            // Envelope body.
            val envelopeRect = androidx.compose.ui.geometry.Rect(
                offset = Offset(px(14f), px(52f)),
                size = Size(px(72f), px(36f)),
            )
            drawRoundRect(
                brush = Brush.verticalGradient(listOf(Color(0xFFFFFDF8), Color(0xFFF0E3CA))),
                topLeft = envelopeRect.topLeft,
                size = envelopeRect.size,
                cornerRadius = androidx.compose.ui.geometry.CornerRadius(px(6f), px(6f)),
            )
            drawRoundRect(
                color = Color(0x385E5240),
                topLeft = envelopeRect.topLeft,
                size = envelopeRect.size,
                cornerRadius = androidx.compose.ui.geometry.CornerRadius(px(6f), px(6f)),
                style = Stroke(width = px(1.2f)),
            )
            // Closed flap.
            val flap = Path().apply {
                moveTo(px(15f), px(54f))
                lineTo(px(50f), px(72f))
                lineTo(px(85f), px(54f))
                close()
            }
            drawPath(
                path = flap,
                brush = Brush.verticalGradient(listOf(Color(0xFFF6EBD2), Color(0xFFE6D5B2))),
            )
            drawPath(flap, color = Color(0x385E5240), style = Stroke(width = px(1f)))

            // Terracotta wax seal with a light rim (the 灯 glyph is a Text overlay).
            val sealCenter = Offset(px(50f), px(70f))
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(LampTokens.Accent, LampTokens.AccentPressed),
                    center = sealCenter,
                    radius = px(10f),
                ),
                radius = px(10f),
                center = sealCenter,
            )
            drawCircle(
                color = Color(0xCCFFF8F2),
                radius = px(10f),
                center = sealCenter,
                style = Stroke(width = px(1.1f)),
            )
        }
        Text(
            text = "灯",
            fontSize = 10.sp,
            fontWeight = FontWeight.Bold,
            color = LampTokens.AccentInk,
            modifier = Modifier.offset(y = 10.dp),
        )
    }
}
