package io.github.boulea7.lampletters.screenshot

import io.github.boulea7.lampletters.core.codec.CoreJson
import io.github.boulea7.lampletters.core.model.LocaleTag
import io.github.boulea7.lampletters.core.model.Letter
import io.github.boulea7.lampletters.core.model.LetterKind
import io.github.boulea7.lampletters.core.model.Season
import io.github.boulea7.lampletters.core.time.LocalDates
import io.github.boulea7.lampletters.state.LampLettersController
import io.github.boulea7.lampletters.state.OpenLetterResult
import java.io.File
import java.time.LocalDate
import java.time.ZoneId

/**
 * Sample-state builders for the JVM store screenshots.
 *
 * The screenshots render the REAL inner Compose content composables with the
 * same bundled seed letters the app ships (`app/src/main/assets/letters/
 * seed_letters.json`, decoded by the production [CoreJson] parser) plus one
 * sealed future letter whose countdown drives the locked envelope card and the
 * writing-desk date picker. The controller is never bootstrapped (no Android
 * Context / store), so persistence tasks are safe no-ops; the in-memory state
 * is seeded through the controller's public commit API plus reflection for
 * the read-only collection/ready flags that production fills during bootstrap.
 */
object StoreScreenFixtures {

    /** The three bundled public-domain seed letters (傅雷 / 朱生豪 / 林觉民). */
    fun bundledSeedLetters(): List<Letter> {
        val candidates = listOf(
            File("src/main/assets/letters/seed_letters.json"),
            File("../app/src/main/assets/letters/seed_letters.json"),
            File(System.getProperty("user.dir"), "src/main/assets/letters/seed_letters.json"),
        )
        val file = candidates.firstOrNull { it.exists() }
            ?: error("seed_letters.json not found; user.dir=${System.getProperty("user.dir")}")
        return CoreJson.decodeUserLetters(file.readText(Charsets.UTF_8))
    }

    /**
     * Desk controller: three seed classics + one sealed future letter
     * (unlocks in 3 days, so the first shelf card shows the countdown),
     * ready=true and the requested locale/season. Reduced motion is enabled
     * so the procedural lamp breathing transition cannot make the JVM capture
     * non-deterministic or keep the Compose frame loop busy.
     */
    fun deskController(
        locale: LocaleTag = LocaleTag.ZH_CN,
        season: Season? = null,
    ): LampLettersController {
        val controller = LampLettersController()
        injectLetters(controller, bundledSeedLetters())
        setReady(controller, true)

        val zone = ZoneId.systemDefault()
        val unlockDate = LocalDate.now(zone).plusDays(FUTURE_COUNTDOWN_DAYS)
        // The EN store frame simulates an English-locale user who wrote the
        // future letter in English, so card 1 is fully localized instead of
        // mixing English chrome with a Chinese title/recipient (review F9).
        val english = locale == LocaleTag.EN_US
        val committed = controller.confirmWritingSeal(
            title = if (english) "Myself Three Years Later" else "给三年后的自己",
            recipient = if (english) "Dear Me" else "亲爱的我",
            body = if (english) {
                "A quiet night under the warm lamp. I seal this letter now, " +
                    "to be opened three years from today. I hope the you of " +
                    "then has kept the childlike heart and still remembers " +
                    "the warmth of this lamp."
            } else {
                "见字如面。愿你仍在暖色台灯下写信，愿赤子之心不老，" +
                    "愿每一个等待启封的日子都有光。"
            },
            unlockDate = unlockDate,
        )
        check(committed) { "fixture future letter commit failed" }

        controller.setLocale(locale)
        if (season != null) controller.setSeason(season)
        controller.setReduceMotion(true)
        controller.tick()
        return controller
    }

    /** Writing-desk controller with a prefilled FUTURE draft and date picker. */
    fun writingController(locale: LocaleTag = LocaleTag.ZH_CN): LampLettersController {
        val controller = LampLettersController()
        controller.setLocale(locale)
        val zone = ZoneId.systemDefault()
        val unlockDate = LocalDate.now(zone).plusDays(100)
        controller.updateDraft { draft ->
            draft.copy(
                segment = io.github.boulea7.lampletters.core.model.DraftSegment.FUTURE,
                title = "写给一百天后的我",
                recipient = "未来的自己",
                body = "此刻是灯下的一个安静夜晚。我把这封信封好，" +
                    "约定一百天后再启封。希望那时的你，已经完成了今天写下的心愿，" +
                    "也依然记得这盏灯的温度。",
                unlockAtEpochMs = LocalDates.epochMillis(unlockDate, zone),
            )
        }
        return controller
    }

    /**
     * Writing-desk controller with a fresh empty ORDINARY draft (the first
     * frame of the writing desk on a new install). Used by
     * real-writing-empty-zh to prove the red BlankBody error is gated behind
     * focus-loss/submit and does not accuse the user on first open.
     */
    fun writingEmptyController(locale: LocaleTag = LocaleTag.ZH_CN): LampLettersController {
        val controller = LampLettersController()
        controller.setLocale(locale)
        return controller
    }

    /**
     * Desk controller in the recovery empty state (onboarding 问题12): the
     * three bundled classics failed to load, so the collection is empty but
     * `ready=true` (the desk shows [io.github.boulea7.lampletters.ui.desk.EmptyDeskCard]
     * with the「写第一封信 / 重新加载」actions instead of the loading placeholder).
     */
    fun emptyDeskController(locale: LocaleTag = LocaleTag.ZH_CN): LampLettersController {
        val controller = LampLettersController()
        injectLetters(controller, emptyList())
        setReady(controller, true)
        controller.setLocale(locale)
        controller.setReduceMotion(true)
        return controller
    }

    /** The 傅雷 seed letter (longest serif body with the public-domain card). */
    fun fuleiLetter(): Letter =
        bundledSeedLetters().first { it.id == "seed-fulei-chizi-1954" }

    /** Id of the single USER_FUTURE letter created by [deskController]. */
    fun sealedFutureId(controller: LampLettersController): String =
        controller.letters.first { it.kind == LetterKind.USER_FUTURE }.id

    /**
     * Drives the P1 demo path on a fresh desk controller: simulate due via the
     * in-memory preview override and open the letter through the real gate.
     * The returned letter carries the session-only openedAt so the reader
     * renders the ritual future-letter banner; nothing is persisted.
     */
    fun previewedFutureLetter(locale: LocaleTag): Letter {
        val controller = deskController(locale)
        val id = sealedFutureId(controller)
        check(controller.previewDue(id)) { "previewDue failed for fixture future letter $id" }
        return (controller.openLetter(id) as OpenLetterResult.Opened).letter
    }

    private fun injectLetters(controller: LampLettersController, letters: List<Letter>) {
        val setter = LampLettersController::class.java
            .getDeclaredMethod("setLetters", List::class.java)
        setter.isAccessible = true
        setter.invoke(controller, letters)
    }

    private fun setReady(controller: LampLettersController, ready: Boolean) {
        val setter = LampLettersController::class.java
            .getDeclaredMethod("setReady", java.lang.Boolean.TYPE)
        setter.isAccessible = true
        setter.invoke(controller, ready)
    }

    const val FUTURE_COUNTDOWN_DAYS = 3L
}
