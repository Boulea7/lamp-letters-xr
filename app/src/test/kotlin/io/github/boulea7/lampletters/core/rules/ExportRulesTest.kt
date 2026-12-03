package io.github.boulea7.lampletters.core.rules

import io.github.boulea7.lampletters.core.TestFixtures
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ExportRulesTest {
    @Test
    fun sanitizesIllegalFileNameCharacters() {
        val safe = ExportRules.safeFileComponent("a/b:c*d?e\"f<g>h|i")
        assertFalse(safe.contains('/'))
        assertFalse(safe.contains(':'))
        assertFalse(safe.contains('*'))
        assertFalse(safe.contains('?'))
        assertFalse(safe.contains('"'))
        assertFalse(safe.contains('<'))
        assertFalse(safe.contains('>'))
        assertFalse(safe.contains('|'))
        assertTrue(safe.startsWith("a_b_c_d"))
    }

    @Test
    fun emptyComponentFallsBackToLetterAndIsBounded() {
        assertEquals("letter", ExportRules.safeFileComponent("   "))
        val long = "字".repeat(200)
        assertEquals(60, ExportRules.safeFileComponent(long).length)
    }

    @Test
    fun txtFileNameUsesBrandPrefixTitleAndCompactDate() {
        val letter = TestFixtures.letter(title = "赤子孤独")
        val name = ExportRules.txtFileName(letter, TestFixtures.NOW, TestFixtures.ZONE)
        assertEquals("灯下回信-赤子孤独-20261204.txt", name)
        val png = ExportRules.pngFileName(letter, TestFixtures.NOW, TestFixtures.ZONE)
        assertEquals("灯下回信-赤子孤独-20261204.png", png)
    }

    @Test
    fun txtExportContainsFullMetadataHeaderAndFooter() {
        val seed = TestFixtures.compliantSeedLetter()
        val txt = ExportRules.buildTxt(seed, TestFixtures.NOW, TestFixtures.ZONE)
        assertTrue(txt.contains("赤子孤独"))
        assertTrue(txt.contains("作者：傅雷"))
        assertTrue(txt.contains("收件人：傅聪"))
        assertTrue(txt.contains("出处：傅雷《傅雷家书》（1954），致傅聪"))
        assertTrue(txt.contains("公有领域依据："))
        assertTrue(txt.contains("2017 年起进入公有领域"))
        assertTrue(txt.contains("导出时间：2026-12-04 12:00"))
        assertTrue(txt.contains(seed.body))
        assertTrue(txt.contains("—— 灯下回信 · Letters Under the Lamp"))
    }

    @Test
    fun txtExportForUserLetterOmitsSourceBlockButKeepsHeader() {
        val user = TestFixtures.letter(title = "无题", author = null, recipient = "老友")
        val txt = ExportRules.buildTxt(user, TestFixtures.NOW, TestFixtures.ZONE)
        assertTrue(txt.contains("无题"))
        assertTrue(txt.contains("收件人：老友"))
        assertFalse(txt.contains("出处："))
        assertTrue(txt.contains("这是一封用于单元测试的信。"))
    }
}
