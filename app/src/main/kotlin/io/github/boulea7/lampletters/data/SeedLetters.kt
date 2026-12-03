package io.github.boulea7.lampletters.data

import android.content.res.AssetManager
import io.github.boulea7.lampletters.core.codec.CoreJson
import io.github.boulea7.lampletters.core.model.Letter

/**
 * Loads the three read-only bundled classic letters from
 * `app/src/main/assets/letters/seed_letters.json`.
 *
 * The asset uses the same `{ "version": 1, "letters": [...] }` envelope as the
 * user-letters document, so [CoreJson.decodeUserLetters] is the single parser.
 * Any failure (missing asset, malformed JSON) is reported to the caller and
 * yields an empty seed list rather than crashing the app; the UI shows the
 * error/empty state. The content gate is enforced by the JVM test
 * `SeedLettersAssetTest` against the same file.
 */
object SeedLetters {
    const val ASSET_PATH = "letters/seed_letters.json"

    fun load(assets: AssetManager): List<Letter> = try {
        val raw = assets.open(ASSET_PATH).use { stream ->
            stream.bufferedReader(Charsets.UTF_8).readText()
        }
        CoreJson.decodeUserLetters(raw)
    } catch (t: Throwable) {
        // Asset missing or corrupt: never crash the desk; the controller surfaces
        // a load notice and the empty/error state.
        emptyList()
    }
}
