package io.github.boulea7.lampletters.core.rules

import io.github.boulea7.lampletters.core.model.LocaleTag
import io.github.boulea7.lampletters.core.model.Letter
import io.github.boulea7.lampletters.core.time.LocalDates
import java.time.ZoneId

/**
 * Export naming and plain-text rendering (SPEC 6.7 / 7.4). Files are written
 * through the Storage Access Framework by the Android layer; this object only
 * produces the suggested display name and the UTF-8 text payload.
 *
 * Metadata labels follow the UI locale ([LocaleTag]); the letter body and the
 * bundled classic source texts stay Chinese in v1 (no translations, SPEC §4.4).
 * The default locale is Simplified Chinese so the pure-JVM tests and callers
 * that do not pass a locale keep the historical output.
 */
object ExportRules {
    /** Characters illegal in file names on common desktop/mobile SAF targets. */
    private val ILLEGAL_FILE_CHARS = Regex("[\\\\/:*?\"<>|\u0000-\u001F]")
    private val WHITESPACE_RUN = Regex("\\s+")

    /** Localized field labels and brand prefix for TXT/PNG exports. */
    data class ExportLabels(
        val filePrefix: String,
        val author: String,
        val recipient: String,
        val date: String,
        val source: String,
        val pdBasis: String,
        val exportedAt: String,
        /** Colon + spacing used after a label. */
        val labelSeparator: String,
        val footer: String,
    )

    val ZH_LABELS: ExportLabels = ExportLabels(
        filePrefix = "灯下回信",
        author = "作者",
        recipient = "收件人",
        date = "时间",
        source = "出处",
        pdBasis = "公有领域依据",
        exportedAt = "导出时间",
        labelSeparator = "：",
        footer = "—— 灯下回信 · Letters Under the Lamp",
    )

    val EN_LABELS: ExportLabels = ExportLabels(
        filePrefix = "Letters-Under-the-Lamp",
        author = "Author",
        recipient = "Recipient",
        date = "Date",
        source = "Source",
        pdBasis = "Public-domain basis",
        exportedAt = "Exported at",
        labelSeparator = ": ",
        footer = "—— Letters Under the Lamp · 灯下回信",
    )

    fun labelsFor(locale: LocaleTag): ExportLabels = when (locale) {
        LocaleTag.ZH_CN -> ZH_LABELS
        LocaleTag.EN_US -> EN_LABELS
    }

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

    fun txtFileName(
        letter: Letter,
        exportedAtEpochMs: Long,
        zone: ZoneId = LocalDates.DEFAULT_ZONE,
        locale: LocaleTag = LocaleTag.ZH_CN,
    ): String {
        val labels = labelsFor(locale)
        return "${labels.filePrefix}-${safeFileComponent(letter.title)}-${LocalDates.compactDate(exportedAtEpochMs, zone)}.txt"
    }

    fun pngFileName(
        letter: Letter,
        exportedAtEpochMs: Long,
        zone: ZoneId = LocalDates.DEFAULT_ZONE,
        locale: LocaleTag = LocaleTag.ZH_CN,
    ): String {
        val labels = labelsFor(locale)
        return "${labels.filePrefix}-${safeFileComponent(letter.title)}-${LocalDates.compactDate(exportedAtEpochMs, zone)}.png"
    }

    /**
     * Builds the TXT export body: title, author/recipient, source and public
     * domain basis when present, export timestamp, then the letter body and a
     * fixed brand footer. Field labels follow [locale].
     */
    fun buildTxt(
        letter: Letter,
        exportedAtEpochMs: Long,
        zone: ZoneId = LocalDates.DEFAULT_ZONE,
        locale: LocaleTag = LocaleTag.ZH_CN,
    ): String {
        val labels = labelsFor(locale)
        val sep = labels.labelSeparator
        val out = StringBuilder()
        out.append(letter.title).append('\n')
        letter.author?.takeIf { it.isNotBlank() }?.let {
            out.append(labels.author).append(sep).append(it.trim()).append('\n')
        }
        letter.recipient?.takeIf { it.isNotBlank() }?.let {
            out.append(labels.recipient).append(sep).append(it.trim()).append('\n')
        }
        letter.source?.let { source ->
            val attribution = source.attributionLine.trim().ifEmpty {
                "${source.work} · ${source.author} · ${source.letterDate}"
            }
            out.append(labels.source).append(sep).append(attribution).append('\n')
            source.pdBasis.takeIf { it.isNotBlank() }?.let {
                out.append(labels.pdBasis).append(sep).append(it.trim()).append('\n')
            }
        }
        out.append(labels.exportedAt).append(sep)
            .append(LocalDates.dateTimeMinute(exportedAtEpochMs, zone)).append('\n')
        out.append('\n')
        out.append(letter.body.trim())
        out.append("\n\n").append(labels.footer).append('\n')
        return out.toString()
    }
}
