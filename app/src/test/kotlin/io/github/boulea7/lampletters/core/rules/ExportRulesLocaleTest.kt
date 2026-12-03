package io.github.boulea7.lampletters.core.rules

import io.github.boulea7.lampletters.core.TestFixtures
import io.github.boulea7.lampletters.core.model.LocaleTag
import org.junit.Assert.assertTrue
import org.junit.Test

class ExportRulesLocaleTest {

    @Test
    fun englishTxtUsesEnglishLabelsAndAsciiBrandPrefix() {
        val letter = TestFixtures.compliantSeedLetter()
        val txt = ExportRules.buildTxt(letter, TestFixtures.NOW, TestFixtures.ZONE, LocaleTag.EN_US)

        assertTrue(txt.contains("Author: 傅雷"))
        assertTrue(txt.contains("Recipient: 傅聪"))
        assertTrue(txt.contains("Source: 傅雷《傅雷家书》"))
        assertTrue(txt.contains("Public-domain basis: "))
        assertTrue(txt.contains("Exported at: 2026-12-04 12:00"))
        assertTrue(txt.contains("Letters Under the Lamp"))
        // The Chinese labels must not leak into the English export header.
        assertTrue(!txt.contains("作者："))
        assertTrue(!txt.contains("导出时间："))

        val name = ExportRules.txtFileName(letter, TestFixtures.NOW, TestFixtures.ZONE, LocaleTag.EN_US)
        assertTrue(name.startsWith("Letters-Under-the-Lamp-"))
        assertTrue(name.endsWith("-20261204.txt"))
    }

    @Test
    fun explicitChineseLocaleMatchesDefaultOutput() {
        val seed = TestFixtures.compliantSeedLetter()
        val default = ExportRules.buildTxt(seed, TestFixtures.NOW, TestFixtures.ZONE)
        val zh = ExportRules.buildTxt(seed, TestFixtures.NOW, TestFixtures.ZONE, LocaleTag.ZH_CN)
        assertTrue(default == zh)

        val defaultName = ExportRules.txtFileName(seed, TestFixtures.NOW, TestFixtures.ZONE)
        val zhName = ExportRules.txtFileName(seed, TestFixtures.NOW, TestFixtures.ZONE, LocaleTag.ZH_CN)
        assertTrue(defaultName == zhName)
    }
}
