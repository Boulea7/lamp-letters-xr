package io.github.boulea7.lampletters.state

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Onboarding 问题4 contract for the Settings「重新查看使用引导 / Replay the
 * welcome guide」entry: completing the first-launch guide persists
 * `onboardingDone` and hides the card; replaying from Settings shows the card
 * again but must NOT clear (or otherwise rewrite) the persisted done flag, so
 * the guide stays a replay and the next cold start does not force it again.
 */
class OnboardingReplayTest {

    @Test
    fun completeOnboardingMarksDoneAndHidesGuide() {
        val controller = LampLettersController()

        assertFalse("fresh install starts with onboardingDone=false",
            controller.settings.onboardingDone)

        controller.completeOnboarding()

        assertTrue(controller.settings.onboardingDone)
        assertFalse("completing the guide must hide the coach card",
            controller.onboardingVisible)
    }

    @Test
    fun replayOnboardingShowsGuideWhileKeepingDoneFlag() {
        val controller = LampLettersController()
        controller.completeOnboarding()
        assertTrue(controller.settings.onboardingDone)
        assertFalse(controller.onboardingVisible)

        controller.replayOnboarding()

        assertTrue("replay must show the coach card", controller.onboardingVisible)
        assertTrue("replay must not reset onboardingDone",
            controller.settings.onboardingDone)

        // Dismissing the replayed guide through the normal completion path
        // keeps the done flag true and hides the card again.
        controller.completeOnboarding()
        assertTrue(controller.settings.onboardingDone)
        assertFalse(controller.onboardingVisible)
    }
}
