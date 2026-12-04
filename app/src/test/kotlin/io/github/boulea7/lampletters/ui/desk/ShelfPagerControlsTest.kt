package io.github.boulea7.lampletters.ui.desk

import android.app.Application
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.test.assertHeightIsAtLeast
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertWidthIsAtLeast
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.dp
import io.github.boulea7.lampletters.core.model.LocaleTag
import io.github.boulea7.lampletters.core.stats.LetterStatisticsCalculator
import io.github.boulea7.lampletters.i18n.LampStrings
import io.github.boulea7.lampletters.screenshot.StoreScreenFixtures
import io.github.boulea7.lampletters.tokens.LampTokens
import io.github.boulea7.lampletters.tokens.SeasonTheme
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * Regression contract for the shelf page arrows after the store-frame defect
 * fix: the prev/next controls must live in the footer pager cluster next to
 * the page dots (never as overlays on the card row), keep the
 * `shelfScrollPrevCd`/`shelfScrollNextCd` content descriptions and the
 * first-page `canScrollBackward=false` / `canScrollForward=true` gating, keep
 * the 60dp hit target, and their bounds must never intersect any composed card
 * title or the footer hint text. The click path keeps the original
 * one-item stepping + `animateScrollToItem` logic and flips the end gating.
 * Rendered with the same real fixture/stack as [EnvelopeCardSemanticsTest] and
 * the store screenshot tests.
 */
@RunWith(RobolectricTestRunner::class)
@Config(qualifiers = "w1120dp-h680dp-xhdpi", application = Application::class)
class ShelfPagerControlsTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun pagerArrowsExposeDescriptionsAndEndGatingAtFirstPage() {
        val controller = StoreScreenFixtures.deskController(LocaleTag.ZH_CN)
        val copy = LampStrings.forLocale(LocaleTag.ZH_CN)
        composeRule.setContent { DeskForegroundTestHost(controller) }
        composeRule.waitForIdle()

        // First page of the four-letter fixture: prev is gated off, next on.
        composeRule
            .onNodeWithContentDescription(copy.shelfScrollPrevCd)
            .assertExists()
            .assertIsNotEnabled()
            .assertWidthIsAtLeast(60.dp)
            .assertHeightIsAtLeast(60.dp)
        composeRule
            .onNodeWithContentDescription(copy.shelfScrollNextCd)
            .assertExists()
            .assertIsEnabled()
            .assertWidthIsAtLeast(60.dp)
            .assertHeightIsAtLeast(60.dp)
    }

    @Test
    fun pagerArrowsNeverOverlapComposedCardOrHintTextBounds() {
        val controller = StoreScreenFixtures.deskController(LocaleTag.ZH_CN)
        val copy = LampStrings.forLocale(LocaleTag.ZH_CN)
        composeRule.setContent { DeskForegroundTestHost(controller) }
        composeRule.waitForIdle()

        val prevBounds = composeRule
            .onNodeWithContentDescription(copy.shelfScrollPrevCd)
            .fetchSemanticsNode()
            .boundsInRoot
        val nextBounds = composeRule
            .onNodeWithContentDescription(copy.shelfScrollNextCd)
            .fetchSemanticsNode()
            .boundsInRoot
        val arrowBounds = listOf(prevBounds, nextBounds)

        // The old overlays crossed the first card's title/meta at every capture
        // tier, so the first card title is the key regression label; the two
        // footer hint lines guard the footer width budget at the minimum tier.
        val keyLabels = listOf(
            controller.deskPresentations().first().letter.displayTitle(LocaleTag.ZH_CN),
            copy.dwellHint,
            copy.shelfSwipeHint,
        )
        for (label in keyLabels) {
            val nodes = composeRule
                .onAllNodesWithText(label, substring = true)
                .fetchSemanticsNodes()
            assertTrue("expected composed semantics nodes for text: $label", nodes.isNotEmpty())
            for (node in nodes) {
                val textBounds = node.boundsInRoot
                for (arrow in arrowBounds) {
                    assertTrue(
                        "pager arrow $arrow overlaps text '$label' bounds $textBounds",
                        !arrow.overlaps(textBounds),
                    )
                }
            }
        }

        // Every other composed card title (the peek card included) must be
        // disjoint too; Lazy items beyond the viewport are not composed at rest
        // and are covered by the recorded w1040/w1120 store frames.
        val composedTitles = controller.deskPresentations().map {
            it.letter.displayTitle(LocaleTag.ZH_CN)
        }
        var checkedTitles = 0
        for (label in composedTitles) {
            val nodes = composeRule
                .onAllNodesWithText(label, substring = true)
                .fetchSemanticsNodes()
            if (nodes.isEmpty()) continue
            checkedTitles++
            for (node in nodes) {
                for (arrow in arrowBounds) {
                    assertTrue(
                        "pager arrow $arrow overlaps card title '$label' bounds ${node.boundsInRoot}",
                        !arrow.overlaps(node.boundsInRoot),
                    )
                }
            }
        }
        assertTrue("expected at least the first two shelf cards composed", checkedTitles >= 2)
    }

    @Test
    fun nextArrowStepsOnePageAndFlipsBackGating() {
        val controller = StoreScreenFixtures.deskController(LocaleTag.ZH_CN)
        val copy = LampStrings.forLocale(LocaleTag.ZH_CN)
        composeRule.setContent { DeskForegroundTestHost(controller) }
        composeRule.waitForIdle()

        val prev = composeRule.onNodeWithContentDescription(copy.shelfScrollPrevCd)
        val next = composeRule.onNodeWithContentDescription(copy.shelfScrollNextCd)
        prev.assertIsNotEnabled()
        next.assertIsEnabled()

        // The click runs the same animateScrollToItem(+1) stepping as the old
        // overlay buttons; once the row leaves the first item the prev control
        // must become enabled (canScrollBackward).
        next.performClick()
        composeRule.waitUntil(10_000L) {
            runCatching { prev.assertIsEnabled() }.isSuccess
        }
        prev.assertIsEnabled()
        next.assertIsEnabled()

        // Stepping back to the first item re-disables the prev control.
        prev.performClick()
        composeRule.waitUntil(10_000L) {
            runCatching { prev.assertIsNotEnabled() }.isSuccess
        }
        prev.assertIsNotEnabled()
    }

    @androidx.compose.runtime.Composable
    private fun DeskForegroundTestHost(controller: io.github.boulea7.lampletters.state.LampLettersController) {
        val copy = controller.copy
        val season = SeasonTheme.forSeason(controller.resolvedSeason())
        val presentations = controller.deskPresentations()
        val stats = LetterStatisticsCalculator.compute(controller.letters, controller.nowMs)
        Box(modifier = Modifier.fillMaxSize().background(LampTokens.Paper0)) {
            DeskForegroundContent(
                controller = controller,
                copy = copy,
                season = season,
                presentations = presentations,
                stats = stats,
                onOpenLetter = { },
                onLockedDetails = { },
                onCycleSeason = { },
                onWriteFirstLetter = { },
                onReload = { },
            )
        }
    }

    private fun Rect.overlaps(other: Rect): Boolean =
        left < other.right && right > other.left && top < other.bottom && bottom > other.top
}
