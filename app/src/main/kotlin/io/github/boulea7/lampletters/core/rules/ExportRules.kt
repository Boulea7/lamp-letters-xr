package io.github.boulea7.lampletters.core.rules

import io.github.boulea7.lampletters.core.model.Letter
import io.github.boulea7.lampletters.core.time.LocalDates
import java.time.ZoneId

/**
 * Export naming and plain-text rendering (SPEC 6.7 / 7.4). Files are written
 * through the Storage Access Framework by the Android layer; this object only
 * produces the suggested display name and the UTF-8 text payload.
 */
object ExportRules {
    /** Characters illegal in file names on common desktop/mobile SAF targets. */
    private val ILLEGAL_FILE_CHARS = Regex("[\\\\/:*?\"<>|\u0000-\u001F]")
    private val WHITESPACE_RUN = Regex("\\s+")

    /**
     * Sanitizes a title into a safe file-name component: illegal characters
     * become `_`, whitespace runs collapse, and the result is bounded. Empty
     * input falls back to `letter`.
     */
    fun safeFileComponent(raw: String, maxLength: Int = 60): String {
        val cleaned = raw.trim()
            .replace(ILLEGAL_FILE_CHARS, "_")
            .replace(WHITESPACE_RUN, " ")
            .trim('.', ' ')
        return cleaned.ifEmpty { "letter" }.take(maxLength)
    }

    fun txtFileName(letter: Letter, exportedAtEpochMs: Long, zone: ZoneId = LocalDates.DEFAULT_ZONE): String =
        "灯下回信-${safeFileComponent(letter.title)}-${LocalDates.compactDate(exportedAtEpochMs, zone)}.txt"

    fun pngFileName(letter: Letter, exportedAtEpochMs: Long, zone: ZoneId = LocalDates.DEFAULT_ZONE): String =
        "灯下回信-${safeFileComponent(letter.title)}-${LocalDates.compactDate(exportedAtEpochMs, zone)}.png"

    /**
     * Builds the TXT export body: title, author/recipient, source and public
     * domain basis when present, export timestamp, then the letter body and a
     * fixed brand footer.
     */
    fun buildTxt(letter: Letter, exportedAtEpochMs: Long, zone: ZoneId = LocalDates.DEFAULT_ZONE): String {
        val out = StringBuilder()
        out.append(letter.title).append('\n')
        letter.author?.takeIf { it.isNotBlank() }?.let { out.append("作者：").append(it.trim()).append('\n') }
        letter.recipient?.takeIf { it.isNotBlank() }?.let { out.append("收件人：").append(it.trim()).append('\n') }
        letter.source?.let { source ->
            val attribution = source.attributionLine.trim().ifEmpty {
                "${source.work} · ${source.author} · ${source.letterDate}"
            }
            out.append("出处：").append(attribution).append('\n')
            source.pdBasis.takeIf { it.isNotBlank() }?.let {
                out.append("公有领域依据：").append(it.trim()).append('\n')
            }
        }
        out.append("导出时间：").append(LocalDates.dateTimeMinute(exportedAtEpochMs, zone)).append('\n')
        out.append('\n')
        out.append(letter.body.trim())
        out.append("\n\n—— 灯下回信 · Letters Under the Lamp\n")
        return out.toString()
    }
}
