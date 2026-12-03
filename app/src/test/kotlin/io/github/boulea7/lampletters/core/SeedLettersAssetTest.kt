package io.github.boulea7.lampletters.core

import io.github.boulea7.lampletters.core.codec.CoreJson
import io.github.boulea7.lampletters.core.rules.SeedLetterGate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * Validates the shipped `app/src/main/assets/letters/seed_letters.json`
 * content gate (SPEC §7.3 / §12.1): exactly three seed classics, every source
 * field present and every fragment inside the 150–500 non-whitespace range.
 * The unit-test working directory is the `app` module dir; candidate paths
 * keep the test robust to how Gradle launches the JVM.
 */
class SeedLettersAssetTest {

    @Test
    fun bundledSeedLettersPassTheContentGate() {
        val candidates = listOf(
            File("src/main/assets/letters/seed_letters.json"),
            File("../app/src/main/assets/letters/seed_letters.json"),
            File(System.getProperty("user.dir"), "src/main/assets/letters/seed_letters.json"),
        )
        val file = candidates.firstOrNull { it.exists() }
        assertTrue(
            "seed_letters.json not found; user.dir=${System.getProperty("user.dir")}",
            file != null,
        )

        val letters = CoreJson.decodeUserLetters(file!!.readText(Charsets.UTF_8))
        assertEquals(3, letters.size)

        val reports = SeedLetterGate.validateAll(letters)
        reports.forEach { report ->
            assertTrue(
                "seed letter ${report.letterId} failed gate: ${report.problems}",
                report.accepted,
            )
        }

        assertEquals(
            setOf(
                "seed-fulei-chizi-1954",
                "seed-zhushenghao-laoyi-1937",
                "seed-linjuemin-yqishu-1911",
            ),
            letters.map { it.id }.toSet(),
        )
        assertTrue(letters.all { it.source != null })
    }
}
