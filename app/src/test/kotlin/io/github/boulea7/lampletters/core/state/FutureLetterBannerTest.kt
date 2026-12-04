package io.github.boulea7.lampletters.core.state

import io.github.boulea7.lampletters.core.TestFixtures
import io.github.boulea7.lampletters.core.model.LetterKind
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.LocalDate

class FutureLetterBannerTest {

    @Test
    fun futureLetterBannerMapsWrittenUnlockAndWholeDays() {
        val letter = TestFixtures.letter(
            kind = LetterKind.USER_FUTURE,
            createdAtEpochMs = TestFixtures.NOW,
            unlockAtEpochMs = TestFixtures.TOMORROW_MIDNIGHT,
        )

        val info = FutureLetterBanner.of(letter, TestFixtures.ZONE)
        requireNotNull(info)
        assertEquals(LocalDate.of(2026, 12, 4), info.writtenDate)
        assertEquals(LocalDate.of(2026, 12, 5), info.unlockDate)
        assertEquals(1, info.daysBetween)
    }

    @Test
    fun ordinaryLetterHasNoBanner() {
        val letter = TestFixtures.letter(kind = LetterKind.USER_ORDINARY)
        assertNull(FutureLetterBanner.of(letter, TestFixtures.ZONE))
    }

    @Test
    fun futureLetterWithoutUnlockInstantHasNoBanner() {
        val letter = TestFixtures.letter(
            kind = LetterKind.USER_FUTURE,
            unlockAtEpochMs = null,
        )
        assertNull(FutureLetterBanner.of(letter, TestFixtures.ZONE))
    }
}
