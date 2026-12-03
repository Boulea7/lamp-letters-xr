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
}
