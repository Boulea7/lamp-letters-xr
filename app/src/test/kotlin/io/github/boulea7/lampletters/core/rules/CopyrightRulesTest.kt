package io.github.boulea7.lampletters.core.rules

import io.github.boulea7.lampletters.core.TestFixtures
import io.github.boulea7.lampletters.core.model.LetterKind
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class CopyrightRulesAndSeedGateTest {
    @Test
    fun publicDomainYearMathMatchesSpecExamples() {
        // Fu Lei (1908-1966): protection ends 2016-12-31 -> PD from 2017.
        assertEquals(2017, CopyrightRules.publicDomainFromYear(1966))
        assertFalse(CopyrightRules.isPublicDomainByDeath(1966, 2016))
        assertTrue(CopyrightRules.isPublicDomainByDeath(1966, 2017))

        // Zhu Shenghao (1912-1944): PD from 1995.
        assertEquals(1995, CopyrightRules.publicDomainFromYear(1944))
        assertTrue(CopyrightRules.isPublicDomainByDeath(1944, 2026))

        // Lin Juemin (1887-1911): PD from 1962.
        assertEquals(1962, CopyrightRules.publicDomainFromYear(1911))
        assertTrue(CopyrightRules.isPublicDomainByDeath(1911, 2026))
    }

    @Test
    fun compliantSeedLetterPassesGate() {
        val report = SeedLetterGate.validate(TestFixtures.compliantSeedLetter())
        assertTrue("problems=${report.problems}", report.accepted)
        assertEquals(emptyList<String>(), report.problems)
    }

    @Test
    fun seedWithoutSourceFails() {
        val letter = TestFixtures.compliantSeedLetter().copy(source = null)
        val report = SeedLetterGate.validate(letter)
        assertFalse(report.accepted)
        assertTrue(report.problems.any { it.contains("LetterSource") })
    }

    @Test
    fun seedWithBlankProvenanceFieldFails() {
        val source = TestFixtures.seedSource().copy(pdBasis = "  ")
        val report = SeedLetterGate.validate(TestFixtures.compliantSeedLetter().copy(source = source))
        assertFalse(report.accepted)
        assertTrue(report.problems.any { it.contains("source.pdBasis") })
    }

    @Test
    fun fragmentLengthBoundsAreEnforced() {
        val tooShort = TestFixtures.compliantSeedLetter().copy(body = "太短的片段。")
        val shortReport = SeedLetterGate.validate(tooShort)
        assertFalse(shortReport.accepted)
        assertTrue(shortReport.problems.any { it.contains("fragment length") })

        val tooLong = TestFixtures.compliantSeedLetter().copy(body = "信".repeat(501))
        val longReport = SeedLetterGate.validate(tooLong)
        assertFalse(longReport.accepted)
        assertTrue(longReport.problems.any { it.contains("fragment length") })

        val boundaryOk = TestFixtures.compliantSeedLetter().copy(body = "信".repeat(150))
        assertTrue(SeedLetterGate.validate(boundaryOk).accepted)
        val upperBoundary = TestFixtures.compliantSeedLetter().copy(body = "信".repeat(500))
        assertTrue(SeedLetterGate.validate(upperBoundary).accepted)
    }

    @Test
    fun nonSeedKindIsRejectedEvenWithFullSource() {
        val user = TestFixtures.letter(
            kind = LetterKind.USER_ORDINARY,
            source = TestFixtures.seedSource(),
        )
        val report = SeedLetterGate.validate(user)
        assertFalse(report.accepted)
        assertTrue(report.problems.any { it.contains("SEED_CLASSIC") })
    }
}
