package io.github.boulea7.lampletters.i18n

import io.github.boulea7.lampletters.core.model.LocaleTag
import io.github.boulea7.lampletters.core.time.Countdowns
import io.github.boulea7.lampletters.core.time.RemainingTime
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Guards the review finding that several visible chrome strings bypassed
 * [LampCopy] and stayed Chinese in English mode. The new keys added for the
 * line-spacing buttons, recipient prefix and locale colon must exist in both
 * locales with the expected visible text.
 */
class LampCopyParityTest {

    private val zh: LampCopy = LampStrings.forLocale(LocaleTag.ZH_CN)
    private val en: LampCopy = LampStrings.forLocale(LocaleTag.EN_US)

    @Test
    fun lineStepLabelsAreLocalized() {
        assertEquals("行距−", zh.readerLineMinusLabel)
        assertEquals("行距+", zh.readerLinePlusLabel)
        assertEquals("Leading −", en.readerLineMinusLabel)
        assertEquals("Leading +", en.readerLinePlusLabel)
    }

    @Test
    fun cardRecipientPrefixAndColonAreLocalized() {
        assertEquals("致", zh.cardRecipientPrefix)
        assertEquals("To", en.cardRecipientPrefix)
        assertEquals("：", zh.metaColon)
        assertEquals(":", en.metaColon)
    }

    @Test
    fun blankTitleDefaultIsLocalized() {
        assertEquals("无题", zh.defaultTitle)
        assertEquals("Untitled", en.defaultTitle)
    }

    @Test
    fun noticeAndStorageMessagesAreLocalizedAndCarryParameters() {
        val zhNotice = zh.corruptDataNotice("user_letters.json")
        val enNotice = en.corruptDataNotice("user_letters.json")
        assertTrue(zhNotice.contains("user_letters.json"))
        assertTrue(enNotice.contains("user_letters.json"))
        assertTrue(zhNotice.contains("无法解析"))
        assertTrue(enNotice.contains("unreadable", ignoreCase = true))
        assertTrue(zh.storageWriteFailed.isNotBlank())
        assertTrue(en.storageWriteFailed.isNotBlank())
    }

    @Test
    fun bothLocalesProvideAllCoreActionLabels() {
        listOf(
            zh.actionSaveOrdinary, zh.actionSealFuture, zh.actionConfirmSeal,
            zh.actionExportTxt, zh.actionExportPng, zh.bodyRequired,
            en.actionSaveOrdinary, en.actionSealFuture, en.actionConfirmSeal,
            en.actionExportTxt, en.actionExportPng, en.bodyRequired,
        ).forEach { assertTrue(it.isNotBlank()) }
    }

    @Test
    fun onboardingACopyStartAndBrandTaglineAreExactAndParityComplete() {
        // Onboarding review §5.1 A-case exact landing strings.
        assertEquals("开始读信", zh.onboardingStart)
        assertEquals("Start reading", en.onboardingStart)
        assertEquals("一盏灯下，写给时间的信", zh.brandTagline)
        assertEquals("A quiet desk for letters to time", en.brandTagline)

        // All five onboarding keys (title + three lines + start) stay non-blank
        // in both locales after the long A-case replacement.
        listOf(
            zh.onboardingTitle, zh.onboardingLine1, zh.onboardingLine2,
            zh.onboardingLine3, zh.onboardingStart,
            en.onboardingTitle, en.onboardingLine1, en.onboardingLine2,
            en.onboardingLine3, en.onboardingStart,
        ).forEach { assertTrue("blank onboarding copy: '$it'", it.isNotBlank()) }

        // The A-case teaching copy must mention the four equivalent open paths
        // and the Write/future-self guidance in each locale.
        assertTrue(zh.onboardingLine2.contains("Enter"))
        assertTrue(en.onboardingLine2.contains("Enter"))
        assertTrue(zh.onboardingLine3.contains("写信"))
        assertTrue(en.onboardingLine3.contains("Write"))
    }

    @Test
    fun previewDueAndFutureBannerCopyAreParityComplete() {
        listOf(
            zh.lockedPreviewDue, zh.previewDueToast, zh.futureBannerKicker,
            zh.futureBannerWritten("2026-12-04"), zh.futureBannerUnlock("2026-12-07"),
            zh.futureBannerFromDays(3),
            en.lockedPreviewDue, en.previewDueToast, en.futureBannerKicker,
            en.futureBannerWritten("Dec 4, 2026"), en.futureBannerUnlock("Dec 7, 2026"),
            en.futureBannerFromDays(3),
        ).forEach { assertTrue("blank banner/preview copy: '$it'", it.isNotBlank()) }

        assertEquals("预览到期后的样子（仅本次模拟）", zh.lockedPreviewDue)
        assertEquals("Preview the unlocked view (temporary)", en.lockedPreviewDue)

        // Onboarding 问题7: the locked-panel delete label is the short
        // single-line form in both locales.
        assertEquals("删除这封信", zh.lockedDelete)
        assertEquals("Delete letter", en.lockedDelete)

        // Onboarding 问题4: the settings replay entry exists and is localized.
        assertEquals("重新查看使用引导", zh.settingsReplayOnboarding)
        assertEquals("Replay the welcome guide", en.settingsReplayOnboarding)

        val zhDays = zh.futureBannerFromDays(3)
        assertTrue(zhDays.contains("3"))
        assertTrue(zhDays.contains("天"))
        assertTrue(en.futureBannerFromDays(3).contains("3"))
    }

    @Test
    fun emptyAndMissingStatesAreLocalized() {
        // Onboarding 问题12: the empty desk gained action labels and the reader
        // gained an independent missing-letter page; all six keys must be
        // non-blank in both locales with the exact Chinese missing title.
        listOf(
            zh.emptyDeskTitle, zh.emptyDeskBody,
            zh.emptyDeskActionWrite, zh.emptyDeskActionReload,
            zh.readerMissingTitle, zh.readerMissingBody,
            en.emptyDeskTitle, en.emptyDeskBody,
            en.emptyDeskActionWrite, en.emptyDeskActionReload,
            en.readerMissingTitle, en.readerMissingBody,
        ).forEach { assertTrue("blank empty/missing copy: '$it'", it.isNotBlank()) }

        assertEquals("找不到这封信", zh.readerMissingTitle)
        assertEquals("This letter is unavailable", en.readerMissingTitle)
        assertEquals("写第一封信", zh.emptyDeskActionWrite)
        assertEquals("Write your first letter", en.emptyDeskActionWrite)
        assertEquals("重新加载", zh.emptyDeskActionReload)
        assertEquals("Reload", en.emptyDeskActionReload)
        assertEquals("信匣还没准备好", zh.emptyDeskTitle)
        assertEquals("The letter box is not ready yet", en.emptyDeskTitle)
    }

    @Test
    fun polishedCopyBatchUsesNaturalWordingAndUnifiedDueLabel() {
        // Onboarding 问题13 / interaction 文案润色批: the embedded English
        // "corrupt" jargon is replaced by natural Chinese, the seal-confirm
        // tail sentences are warmer, the public-domain toggle reads as a
        // question/action pair, and the due badge matches the countdown.
        assertEquals("Due today", en.cardDueBadge)
        assertEquals("已到启封日", zh.cardDueBadge)
        assertEquals("Due today", Countdowns.formatEn(RemainingTime(-1L)))

        assertEquals("查看为什么属于公有领域", zh.readerPdExpand)
        assertEquals("收起说明", zh.readerPdCollapse)
        assertEquals("Why it is public domain", en.readerPdExpand)
        assertEquals("Hide notes", en.readerPdCollapse)

        assertEquals("All your letters were deleted", en.toastCleared)
        assertEquals("全部信件已清除", zh.toastCleared)

        assertTrue(zh.settingHaptics.contains("保存或封存"))
        assertEquals("触觉反馈（保存或封存时轻震）", zh.settingHaptics)
        assertEquals("Haptic feedback on save & seal", en.settingHaptics)

        assertEquals(
            "The three bundled letters and their public-domain notes",
            en.aboutSourcesTitle,
        )
        assertEquals("三封内置书信与公有领域依据", zh.aboutSourcesTitle)

        assertTrue(zh.errorLoadBody.contains("损坏备份"))
        assertFalse(zh.errorLoadBody.contains("corrupt"))
        assertTrue(zh.corruptDataNotice("user_letters.json").contains("损坏备份"))
        assertFalse(zh.corruptDataNotice("user_letters.json").contains("corrupt"))

        val zhSeal = zh.sealConfirmBody("给十年后的我", "2026-12-05")
        assertEquals(
            "《给十年后的我》将于 2026-12-05 启封。到期前它将保持封存，书桌上只显示倒计时，在那一天到来之前，谁也打不开这封信。",
            zhSeal,
        )
        assertFalse(zhSeal.contains("任何路径都无法提前阅读正文"))
        val enSeal = en.sealConfirmBody("Future me", "Dec 5, 2026")
        assertEquals(
            "\"Future me\" unlocks on Dec 5, 2026. Until then it stays sealed on the desk with only a countdown; the letter cannot be opened before that date.",
            enSeal,
        )
        assertFalse(enSeal.contains("no path can read the body early"))
    }
}
