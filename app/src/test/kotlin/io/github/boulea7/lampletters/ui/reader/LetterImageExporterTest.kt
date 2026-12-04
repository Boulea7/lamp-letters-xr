package io.github.boulea7.lampletters.ui.reader

import android.app.Application
import io.github.boulea7.lampletters.core.TestFixtures
import io.github.boulea7.lampletters.core.model.LocaleTag
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

/**
 * JVM/Robolectric regression for [LetterImageExporter]: the warm-paper PNG
 * must render for normal and very long letters and always return a decodable
 * 1600px-wide PNG. The bitmap is recycled in a finally block after the
 * soak-stability hardening (a throw mid-draw must not leak the ARGB bitmap).
 */
@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class)
class LetterImageExporterTest {

    private val context get() = RuntimeEnvironment.getApplication()

    @Test
    fun rendersSeedLetterToValidPngAtFixedWidth() {
        val letter = TestFixtures.compliantSeedLetter()
        val bytes = LetterImageExporter.renderPng(
            context = context,
            letter = letter,
            exportedAtEpochMs = TestFixtures.NOW,
            locale = LocaleTag.ZH_CN,
        )

        assertNotNull("exporter returned null", bytes)
        requireNotNull(bytes)
        assertPngSignature(bytes)
        assertEquals(1_600, pngWidth(bytes))
        // Short content still gets the 2200px minimum canvas height.
        assertTrue("height should be >= 2200, was ${pngHeight(bytes)}", pngHeight(bytes) >= 2_200)
        assertTrue("PNG should carry real pixels (>20 KiB), was ${bytes.size}", bytes.size > 20_000)
    }

    @Test
    fun rendersVeryLongLetterWithGrowingHeightWithoutFailure() {
        val longBody = buildString {
            repeat(240) { i ->
                append("这是第 ").append(i + 1).append(" 段很长的书信正文，")
                append("包含中文标点。，！？、「」（）与 English words，")
                append("用来验证高度随内容增长且不裁剪。\n\n")
            }
        }
        val letter = TestFixtures.letter(
            id = "u-long-export-1",
            title = "超长信",
            body = longBody,
        )

        val bytes = LetterImageExporter.renderPng(
            context = context,
            letter = letter,
            exportedAtEpochMs = TestFixtures.NOW + 1_000L,
            locale = LocaleTag.EN_US,
        )

        assertNotNull("long-letter export returned null", bytes)
        requireNotNull(bytes)
        assertPngSignature(bytes)
        assertEquals(1_600, pngWidth(bytes))
        val height = pngHeight(bytes)
        assertTrue("long letter height should grow well beyond 2200, was $height", height > 6_000)
        assertTrue("long PNG should be sizable, was ${bytes.size}", bytes.size > 100_000)
    }

    private fun assertPngSignature(bytes: ByteArray) {
        // 8-byte PNG signature: 89 50 4E 47 0D 0A 1A 0A.
        val expected = intArrayOf(0x89, 0x50, 0x4E, 0x47, 0x0D, 0x0A, 0x1A, 0x0A)
        for (i in expected.indices) {
            assertEquals("PNG signature byte $i", expected[i], bytes[i].toInt() and 0xFF)
        }
    }

    /** IHDR width is a big-endian uint32 at bytes 16..19. */
    private fun pngWidth(bytes: ByteArray): Int =
        ((bytes[16].toInt() and 0xFF) shl 24) or
            ((bytes[17].toInt() and 0xFF) shl 16) or
            ((bytes[18].toInt() and 0xFF) shl 8) or
            (bytes[19].toInt() and 0xFF)

    /** IHDR height is a big-endian uint32 at bytes 20..23. */
    private fun pngHeight(bytes: ByteArray): Int =
        ((bytes[20].toInt() and 0xFF) shl 24) or
            ((bytes[21].toInt() and 0xFF) shl 16) or
            ((bytes[22].toInt() and 0xFF) shl 8) or
            (bytes[23].toInt() and 0xFF)
}
