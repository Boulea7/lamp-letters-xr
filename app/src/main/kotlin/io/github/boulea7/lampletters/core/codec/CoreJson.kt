package io.github.boulea7.lampletters.core.codec

import io.github.boulea7.lampletters.core.model.AppSettings
import io.github.boulea7.lampletters.core.model.Draft
import io.github.boulea7.lampletters.core.model.DraftSegment
import io.github.boulea7.lampletters.core.model.Letter
import io.github.boulea7.lampletters.core.model.LetterKind
import io.github.boulea7.lampletters.core.model.LetterSource
import io.github.boulea7.lampletters.core.model.LocaleTag
import io.github.boulea7.lampletters.core.model.ReadingState
import io.github.boulea7.lampletters.core.model.Season
import org.json.JSONArray
import org.json.JSONObject

/**
 * Hand-rolled org.json serialization for the on-disk documents (SPEC 7.1/7.2;
 * no kotlinx-serialization/Room). Main sources compile against the Android
 * platform org.json; JVM unit tests run against the real `org.json:json`
 * artifact via testImplementation.
 *
 * Decoding is strict about required structure (missing letters array, unknown
 * enum names) and throws [CorruptPersistenceException]; the file store turns
 * any failure into quarantine + empty recovery. Optional fields are omitted
 * when null and read back as null.
 */
object CoreJson {
    const val USER_LETTERS_VERSION = 1
    const val DRAFT_VERSION = 1

    // ---- Letter / source -------------------------------------------------

    fun encodeSource(source: LetterSource): JSONObject = JSONObject()
        .put("work", source.work)
        .put("author", source.author)
        .put("letterDate", source.letterDate)
        .put("edition", source.edition)
        .put("attributionLine", source.attributionLine)
        .put("pdBasis", source.pdBasis)
        .also { o ->
            source.workEn?.let { o.put("workEn", it) }
            source.attributionLineEn?.let { o.put("attributionLineEn", it) }
            source.editionEn?.let { o.put("editionEn", it) }
            source.pdBasisEn?.let { o.put("pdBasisEn", it) }
        }

    fun decodeSource(o: JSONObject): LetterSource = LetterSource(
        work = o.requireString("work"),
        author = o.requireString("author"),
        letterDate = o.requireString("letterDate"),
        edition = o.requireString("edition"),
        attributionLine = o.requireString("attributionLine"),
        pdBasis = o.requireString("pdBasis"),
        workEn = o.stringOrNull("workEn"),
        attributionLineEn = o.stringOrNull("attributionLineEn"),
        editionEn = o.stringOrNull("editionEn"),
        pdBasisEn = o.stringOrNull("pdBasisEn"),
    )

    fun encodeLetter(letter: Letter): JSONObject {
        val o = JSONObject()
            .put("id", letter.id)
            .put("kind", letter.kind.name)
            .put("title", letter.title)
            .put("body", letter.body)
            .put("createdAtEpochMs", letter.createdAtEpochMs)
        letter.author?.let { o.put("author", it) }
        letter.recipient?.let { o.put("recipient", it) }
        letter.titleEn?.let { o.put("titleEn", it) }
        letter.authorEn?.let { o.put("authorEn", it) }
        letter.recipientEn?.let { o.put("recipientEn", it) }
        letter.unlockAtEpochMs?.let { o.put("unlockAtEpochMs", it) }
        letter.openedAtEpochMs?.let { o.put("openedAtEpochMs", it) }
        letter.season?.let { o.put("season", it.name) }
        letter.exportedAtEpochMs?.let { o.put("exportedAtEpochMs", it) }
        letter.source?.let { o.put("source", encodeSource(it)) }
        return o
    }

    fun decodeLetter(o: JSONObject): Letter = Letter(
        id = o.requireString("id"),
        kind = o.requireEnum<LetterKind>("kind"),
        title = o.requireString("title"),
        body = o.requireString("body"),
        author = o.stringOrNull("author"),
        recipient = o.stringOrNull("recipient"),
        titleEn = o.stringOrNull("titleEn"),
        authorEn = o.stringOrNull("authorEn"),
        recipientEn = o.stringOrNull("recipientEn"),
        createdAtEpochMs = o.optLong("createdAtEpochMs", 0L),
        unlockAtEpochMs = o.longOrNull("unlockAtEpochMs"),
        openedAtEpochMs = o.longOrNull("openedAtEpochMs"),
        season = o.stringOrNull("season")?.let { name -> enumValueOrNull<Season>(name) },
        source = o.optJSONObject("source")?.let { decodeSource(it) },
        exportedAtEpochMs = o.longOrNull("exportedAtEpochMs"),
    )

    // ---- user_letters.json ----------------------------------------------

    fun encodeUserLetters(letters: List<Letter>): String = JSONObject()
        .put("version", USER_LETTERS_VERSION)
        .put("letters", JSONArray().apply { letters.forEach { put(encodeLetter(it)) } })
        .toString()

    /**
     * Decodes `{ "version": 1, "letters": [...] }`. A syntactically invalid
     * document throws [CorruptPersistenceException] (wrapping the underlying
     * JSONException) so the store can quarantine the whole file.
     */
    fun decodeUserLetters(raw: String): List<Letter> = try {
        val root = JSONObject(raw)
        val array = root.optJSONArray("letters")
            ?: throw CorruptPersistenceException("user_letters.json missing \"letters\" array")
        (0 until array.length()).map { index ->
            decodeLetter(array.getJSONObject(index))
        }
    } catch (e: CorruptPersistenceException) {
        throw e
    } catch (e: Exception) {
        throw CorruptPersistenceException("failed to decode user_letters.json", e)
    }

    // ---- draft.json ------------------------------------------------------

    fun encodeDraft(draft: Draft): String = JSONObject()
        .put("version", DRAFT_VERSION)
        .put("segment", draft.segment.name)
        .put("title", draft.title)
        .put("recipient", draft.recipient)
        .put("body", draft.body)
        .put("updatedAtEpochMs", draft.updatedAtEpochMs)
        .also { o -> draft.unlockAtEpochMs?.let { o.put("unlockAtEpochMs", it) } }
        .toString()

    fun decodeDraft(raw: String): Draft = try {
        val o = JSONObject(raw)
        Draft(
            segment = o.requireEnum<DraftSegment>("segment"),
            title = o.optString("title", ""),
            recipient = o.optString("recipient", ""),
            body = o.optString("body", ""),
            unlockAtEpochMs = o.longOrNull("unlockAtEpochMs"),
            updatedAtEpochMs = o.optLong("updatedAtEpochMs", 0L),
        )
    } catch (e: CorruptPersistenceException) {
        throw e
    } catch (e: Exception) {
        throw CorruptPersistenceException("failed to decode draft.json", e)
    }

    // ---- reading_state.json ---------------------------------------------

    /**
     * The file is a direct map `{ "<letterId>": { "openedAt": ..., "scrollY": ... } }`
     * per SPEC 7.2 (no version wrapper).
     */
    fun encodeReadingStates(states: Map<String, ReadingState>): String {
        val root = JSONObject()
        states.forEach { (letterId, state) ->
            val entry = JSONObject().put("scrollY", state.scrollY)
            state.openedAtEpochMs?.let { entry.put("openedAt", it) }
            root.put(letterId, entry)
        }
        return root.toString()
    }

    fun decodeReadingStates(raw: String): Map<String, ReadingState> = try {
        val root = JSONObject(raw)
        val result = LinkedHashMap<String, ReadingState>()
        val keys = root.keys()
        while (keys.hasNext()) {
            val letterId = keys.next()
            // A stray "version" key from a future wrapper is ignored, not treated as a state.
            if (letterId == "version") continue
            val entry = root.optJSONObject(letterId) ?: continue
            result[letterId] = ReadingState(
                openedAtEpochMs = entry.longOrNull("openedAt"),
                scrollY = entry.optInt("scrollY", 0),
            )
        }
        result
    } catch (e: Exception) {
        throw CorruptPersistenceException("failed to decode reading_state.json", e)
    }

    // ---- AppSettings JSON (debug/backup surface; prefs are the runtime store)

    fun encodeSettings(settings: AppSettings): String = JSONObject()
        .put("locale", settings.locale.name)
        .put("reduceTransparency", settings.reduceTransparency)
        .put("readingFontScale", settings.readingFontScale)
        .put("lineSpacing", settings.lineSpacing)
        .put("lampBrightness", settings.lampBrightness)
        .put("lampColorTempK", settings.lampColorTempK)
        .put("season", settings.season.name)
        .put("hapticsEnabled", settings.hapticsEnabled)
        .put("audioEnabled", settings.audioEnabled)
        .put("reduceMotion", settings.reduceMotion)
        .put("onboardingDone", settings.onboardingDone)
        .toString()

    fun decodeSettings(raw: String): AppSettings = try {
        val o = JSONObject(raw)
        AppSettings(
            locale = o.stringOrNull("locale")?.let { enumValueOrNull<LocaleTag>(it) } ?: LocaleTag.ZH_CN,
            reduceTransparency = o.optBoolean("reduceTransparency", false),
            readingFontScale = o.optDouble("readingFontScale", 1.0).toFloat(),
            lineSpacing = o.optDouble("lineSpacing", 1.8).toFloat(),
            lampBrightness = o.optDouble("lampBrightness", 0.8).toFloat(),
            lampColorTempK = o.optInt("lampColorTempK", 2700),
            season = o.stringOrNull("season")?.let { enumValueOrNull<Season>(it) } ?: Season.AUTO,
            hapticsEnabled = o.optBoolean("hapticsEnabled", true),
            audioEnabled = o.optBoolean("audioEnabled", true),
            reduceMotion = o.optBoolean("reduceMotion", false),
            onboardingDone = o.optBoolean("onboardingDone", false),
        )
    } catch (e: Exception) {
        throw CorruptPersistenceException("failed to decode settings", e)
    }
}

/** Raised when a persisted document cannot be parsed into the domain model. */
class CorruptPersistenceException(message: String, cause: Throwable? = null) :
    RuntimeException(message, cause)

// ---- org.json convenience extensions ------------------------------------

private fun JSONObject.requireString(key: String): String {
    if (!has(key) || isNull(key)) {
        throw CorruptPersistenceException("missing required string field \"$key\"")
    }
    return getString(key)
}

private fun JSONObject.stringOrNull(key: String): String? =
    if (!has(key) || isNull(key)) null else getString(key)

private fun JSONObject.longOrNull(key: String): Long? =
    if (!has(key) || isNull(key)) null else getLong(key)

private inline fun <reified T : Enum<T>> JSONObject.requireEnum(key: String): T {
    val name = requireString(key)
    return enumValueOrNull<T>(name)
        ?: throw CorruptPersistenceException("unknown $key enum value \"$name\"")
}

private inline fun <reified T : Enum<T>> enumValueOrNull(name: String): T? =
    runCatching { enumValueOf<T>(name) }.getOrNull()
