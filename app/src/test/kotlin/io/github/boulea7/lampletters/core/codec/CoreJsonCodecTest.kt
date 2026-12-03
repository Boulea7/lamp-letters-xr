package io.github.boulea7.lampletters.core.codec

import io.github.boulea7.lampletters.core.TestFixtures
import io.github.boulea7.lampletters.core.model.AppSettings
import io.github.boulea7.lampletters.core.model.Draft
import io.github.boulea7.lampletters.core.model.DraftSegment
import io.github.boulea7.lampletters.core.model.Letter
import io.github.boulea7.lampletters.core.model.LetterKind
import io.github.boulea7.lampletters.core.model.LocaleTag
import io.github.boulea7.lampletters.core.model.ReadingState
import io.github.boulea7.lampletters.core.model.Season
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Test

class CoreJsonCodecTest {
    @Test
    fun letterWithAllFieldsRoundTripsIncludingChineseAndSpecialChars() {
        val original = TestFixtures.compliantSeedLetter().copy(
            title = "与妻书\"片段\"\n第二行",
            body = "意映卿卿如晤：\n\n吾今以此书与汝永别矣！引号\"x\"、反斜杠\\与换行。",
            exportedAtEpochMs = TestFixtures.NOW + 1000,
            season = Season.AUTUMN,
        )
        val encoded = CoreJson.encodeLetter(original).toString()
        val decoded = CoreJson.decodeLetter(org.json.JSONObject(encoded))
        assertEquals(original, decoded)
    }

    @Test
    fun letterWithNullableFieldsOmittedRoundTripsToNull() {
        val minimal = TestFixtures.letter(
            author = null,
            recipient = null,
            unlockAtEpochMs = null,
            openedAtEpochMs = null,
            source = null,
            exportedAtEpochMs = null,
        )
        val decoded = CoreJson.decodeLetter(org.json.JSONObject(CoreJson.encodeLetter(minimal).toString()))
        assertEquals(minimal, decoded)
        assertNull(decoded.author)
        assertNull(decoded.unlockAtEpochMs)
        assertNull(decoded.source)
    }

    @Test
    fun userLettersDocumentRoundTripsList() {
        val letters = listOf(
            TestFixtures.compliantSeedLetter(),
            TestFixtures.letter(id = "u-1-a", kind = LetterKind.USER_ORDINARY),
            TestFixtures.letter(
                id = "u-2-b", kind = LetterKind.USER_FUTURE,
                unlockAtEpochMs = TestFixtures.TOMORROW_MIDNIGHT,
            ),
        )
        val json = CoreJson.encodeUserLetters(letters)
        assertEquals(1, org.json.JSONObject(json).getInt("version"))
        assertEquals(letters, CoreJson.decodeUserLetters(json))
    }

    @Test
    fun malformedUserLettersJsonThrowsCorruptException() {
        assertThrows(CorruptPersistenceException::class.java) {
            CoreJson.decodeUserLetters("{ this is not json")
        }
    }

    @Test
    fun missingLettersArrayThrowsCorruptException() {
        assertThrows(CorruptPersistenceException::class.java) {
            CoreJson.decodeUserLetters("""{"version":1}""")
        }
    }

    @Test
    fun unknownEnumValueThrowsCorruptException() {
        val bad = CoreJson.encodeLetter(TestFixtures.letter()).toString()
            .replace("USER_ORDINARY", "USER_MYSTERY")
        assertThrows(CorruptPersistenceException::class.java) {
            CoreJson.decodeUserLetters("""{"version":1,"letters":[$bad]}""")
        }
    }

    @Test
    fun draftRoundTripsFutureSegment() {
        val draft = Draft(
            segment = DraftSegment.FUTURE,
            title = "写给十年后",
            recipient = "未来的我",
            body = "希望你还在写信。",
            unlockAtEpochMs = TestFixtures.dayMidnight(2036, 12, 4),
            updatedAtEpochMs = TestFixtures.NOW,
        )
        val decoded = CoreJson.decodeDraft(CoreJson.encodeDraft(draft))
        assertEquals(draft, decoded)
    }

    @Test
    fun draftDefaultsRoundTripAndMalformedThrows() {
        val draft = Draft()
        assertEquals(draft, CoreJson.decodeDraft(CoreJson.encodeDraft(draft)))
        assertThrows(CorruptPersistenceException::class.java) {
            CoreJson.decodeDraft("not-json")
        }
    }

    @Test
    fun readingStatesMapRoundTrips() {
        val states = mapOf(
            "seed-fulei-1954" to ReadingState(openedAtEpochMs = TestFixtures.NOW, scrollY = 1234),
            "u-1-ab12" to ReadingState(openedAtEpochMs = null, scrollY = 0),
        )
        val json = CoreJson.encodeReadingStates(states)
        val decoded = CoreJson.decodeReadingStates(json)
        assertEquals(states, decoded)
    }

    @Test
    fun readingStatesMalformedThrows() {
        assertThrows(CorruptPersistenceException::class.java) {
            CoreJson.decodeReadingStates("{oops")
        }
    }

    @Test
    fun settingsJsonRoundTripsAllFields() {
        val settings = AppSettings(
            locale = LocaleTag.EN_US,
            reduceTransparency = true,
            readingFontScale = 1.36f,
            lineSpacing = 2.0f,
            lampBrightness = 0.42f,
            lampColorTempK = 3300,
            season = Season.SPRING,
            hapticsEnabled = false,
            audioEnabled = false,
            reduceMotion = true,
            onboardingDone = true,
        )
        val decoded = CoreJson.decodeSettings(CoreJson.encodeSettings(settings))
        assertEquals(settings.locale, decoded.locale)
        assertEquals(settings.reduceTransparency, decoded.reduceTransparency)
        assertEquals(settings.readingFontScale, decoded.readingFontScale, 0.001f)
        assertEquals(settings.lineSpacing, decoded.lineSpacing, 0.001f)
        assertEquals(settings.lampBrightness, decoded.lampBrightness, 0.001f)
        assertEquals(settings.lampColorTempK, decoded.lampColorTempK)
        assertEquals(settings.season, decoded.season)
        assertEquals(settings.hapticsEnabled, decoded.hapticsEnabled)
        assertEquals(settings.audioEnabled, decoded.audioEnabled)
        assertEquals(settings.reduceMotion, decoded.reduceMotion)
        assertEquals(settings.onboardingDone, decoded.onboardingDone)
    }

    @Test
    fun settingsJsonWithUnknownEnumFallsBackToDefaults() {
        val decoded = CoreJson.decodeSettings("""{"locale":"FR_FR","season":"WINTER"}""")
        assertEquals(LocaleTag.ZH_CN, decoded.locale)
        assertEquals(Season.WINTER, decoded.season)
    }
}
