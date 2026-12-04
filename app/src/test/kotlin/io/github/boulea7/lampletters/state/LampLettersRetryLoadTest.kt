package io.github.boulea7.lampletters.state

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Onboarding 问题12 reload API contract. In a pure-JVM test the controller is
 * never bootstrapped with an Android Application context, so [LampLettersController.retryLoad]
 * must be a safe no-op (it guards on the private `appContext`) instead of
 * crashing; the production path re-runs `loadInitialData` on the controller's
 * scope.
 */
class LampLettersRetryLoadTest {

    @Test
    fun retryLoadBeforeBootstrapIsSafeNoOp() {
        val controller = LampLettersController()

        assertFalse(controller.ready)
        assertTrue(controller.letters.isEmpty())

        controller.retryLoad()

        assertFalse(controller.ready)
        assertTrue(controller.letters.isEmpty())
    }
}
