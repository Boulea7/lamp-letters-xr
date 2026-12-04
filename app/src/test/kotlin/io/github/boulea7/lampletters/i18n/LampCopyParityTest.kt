package io.github.boulea7.lampletters.i18n

import io.github.boulea7.lampletters.core.model.LocaleTag
import org.junit.Assert.assertEquals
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
    fun previewDueAndFutureBannerCopyAreParityComplete() {
        listOf(
            zh.lockedPreviewDue, zh.previewDueToast, zh.futureBannerKicker,
            zh.futureBannerWritten("2026-12-04"), zh.futureBannerUnlock("2026-12-07"),
            zh.futureBannerFromDays(3),
            en.lockedPreviewDue, en.previewDueToast, en.futureBannerKicker,
            en.futureBannerWritten("Dec 4, 2026"), en.futureBannerUnlock("Dec 7, 2026"),
            en.futureBannerFromDays(3),
        ).forEach { assertTrue("blank banner/preview copy: '$it'", it.isNotBlank()) }

        assertEquals("预览到期效果", zh.lockedPreviewDue)
        assertEquals("Preview due", en.lockedPreviewDue)

        val zhDays = zh.futureBannerFromDays(3)
        assertTrue(zhDays.contains("3"))
        assertTrue(zhDays.contains("天"))
        assertTrue(en.futureBannerFromDays(3).contains("3"))
    }
}
