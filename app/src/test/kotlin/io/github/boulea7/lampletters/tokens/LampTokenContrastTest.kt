package io.github.boulea7.lampletters.tokens

import androidx.compose.ui.graphics.Color
import android.app.Application
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * WCAG 2.1 relative-luminance contrast guards for the Glass review P1-2
 * stat-card label fix and the brand primary action.
 *
 * The stat card's sampled surface is `#E2D9CD` (the opaque warm greige
 * [LampTokens.GlassButtonFillPressed] family under the stats card); the old
 * label token [LampTokens.Ink3] `#6B6354` measured ~4.25:1 and failed AA for
 * 15sp medium text, while [LampTokens.Ink2] `#4C463C` measures ~6.7:1. The
 * terracotta [LampTokens.PrimaryAction] `#A84E2E` must keep >= 4.5:1 against
 * the milk text [LampTokens.InkOnDark] used on every primary button (~5.2:1).
 *
 * Robolectric is used per the repo's token-test convention; `application` is
 * pinned to the plain framework [Application] so the manifest's Spatial
 * application (which touches the PICO Spatial runtime) is never created.
 */
@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class)
class LampTokenContrastTest {

    @Test
    fun ink2MeetsAaOnSampledStatCardPaper() {
        val ratio = contrastRatio(LampTokens.Ink2, Color(0xFFE2D9CD))
        assertTrue(
            "Ink2 #4C463C on #E2D9CD should be >= 4.5:1, was $ratio",
            ratio >= 4.5,
        )
    }

    @Test
    fun primaryActionMeetsAaWithMilkText() {
        val ratio = contrastRatio(LampTokens.PrimaryAction, LampTokens.InkOnDark)
        assertTrue(
            "PrimaryAction #A84E2E on InkOnDark #FBF7EF should be >= 4.5:1, was $ratio",
            ratio >= 4.5,
        )
    }

    /** WCAG relative luminance contrast ratio (lighter over darker). */
    private fun contrastRatio(foreground: Color, background: Color): Double {
        val l1 = relativeLuminance(foreground)
        val l2 = relativeLuminance(background)
        val lighter = maxOf(l1, l2)
        val darker = minOf(l1, l2)
        return (lighter + 0.05) / (darker + 0.05)
    }

    private fun relativeLuminance(color: Color): Double {
        val r = linearize(color.red.toDouble())
        val g = linearize(color.green.toDouble())
        val b = linearize(color.blue.toDouble())
        return 0.2126 * r + 0.7152 * g + 0.0722 * b
    }

    private fun linearize(channel: Double): Double =
        if (channel <= 0.03928) channel / 12.92 else Math.pow((channel + 0.055) / 1.055, 2.4)
}
