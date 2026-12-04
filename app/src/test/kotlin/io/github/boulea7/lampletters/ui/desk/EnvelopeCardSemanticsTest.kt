package io.github.boulea7.lampletters.ui.desk

import android.app.Application
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.width
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.unit.dp
import io.github.boulea7.lampletters.core.model.LocaleTag
import io.github.boulea7.lampletters.i18n.LampStrings
import io.github.boulea7.lampletters.screenshot.StoreScreenFixtures
import io.github.boulea7.lampletters.tokens.LampTokens
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * Accessibility contract for the envelope cards (interaction 问题6/问题7 and
 * the Item 4 semantics pass): the card root merges descendants into one named
 * action, and the explicit CTA carries a letter-level content description
 * that includes the letter title (the old Open button passed
 * `iconContentDescription` with no leading icon, so the description was
 * silently dropped). Rendered under Robolectric with the real seed/fixture
 * controller, same stack as the store screenshot tests.
 */
@RunWith(RobolectricTestRunner::class)
@Config(qualifiers = "w1120dp-h680dp-xhdpi", application = Application::class)
class EnvelopeCardSemanticsTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun openSeedCardMergesTitleIntoOpenActionDescription() {
        val controller = StoreScreenFixtures.deskController(LocaleTag.ZH_CN)
        val copy = LampStrings.forLocale(LocaleTag.ZH_CN)
        val fulei = StoreScreenFixtures.fuleiLetter()
        val presentation = controller.deskPresentations().first { it.letter.id == fulei.id }
        require(presentation.canOpen) { "Fu Lei seed card should be openable" }

        composeRule.setContent {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(LampTokens.Paper0),
            ) {
                EnvelopeCard(
                    presentation = presentation,
                    copy = copy,
                    locale = LocaleTag.ZH_CN,
                    reduceMotion = true,
                    opaqueSurfaces = false,
                    onOpen = {},
                    onLockedDetails = {},
                    modifier = Modifier.width(420.dp),
                )
            }
        }

        // The letter title is part of the merged card semantics.
        composeRule.onNodeWithText("赤子孤独", substring = true).assertExists()
        // The Open CTA's letter-level description (which names the title) is
        // present in the merged semantics tree.
        composeRule
            .onNodeWithContentDescription(
                copy.cardOpenCd(fulei.title),
                substring = true,
            )
            .assertExists()
    }

    @Test
    fun lockedFutureCardExposesLockedDetailsDescription() {
        val controller = StoreScreenFixtures.deskController(LocaleTag.ZH_CN)
        val copy = LampStrings.forLocale(LocaleTag.ZH_CN)
        val locked = controller.deskPresentations().first { !it.canOpen }

        composeRule.setContent {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(LampTokens.Paper0),
            ) {
                EnvelopeCard(
                    presentation = locked,
                    copy = copy,
                    locale = LocaleTag.ZH_CN,
                    reduceMotion = true,
                    opaqueSurfaces = false,
                    onOpen = {},
                    onLockedDetails = {},
                    modifier = Modifier.width(420.dp),
                )
            }
        }

        composeRule.onNodeWithText(locked.letter.title, substring = true).assertExists()
        composeRule
            .onNodeWithContentDescription(
                copy.cardLockedCd(locked.letter.title),
                substring = true,
            )
            .assertExists()
    }
}
