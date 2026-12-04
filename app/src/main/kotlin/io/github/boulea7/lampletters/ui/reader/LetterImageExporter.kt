package io.github.boulea7.lampletters.ui.reader

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Rect
import android.graphics.Typeface
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import io.github.boulea7.lampletters.core.model.LocaleTag
import io.github.boulea7.lampletters.core.model.Letter
import io.github.boulea7.lampletters.core.rules.ExportRules
import io.github.boulea7.lampletters.core.rules.LetterRules
import io.github.boulea7.lampletters.core.time.LocalDates
import io.github.boulea7.lampletters.ui.common.LampTypefaces
import java.io.ByteArrayOutputStream
import java.time.ZoneId

/**
 * Renders a letter to a warm-paper PNG (SPEC §6.7): ~1600px wide, height grows
 * with the content so even very long letters are never clipped. Uses the
 * bundled Noto Serif SC Typeface loaded from assets, warm paper background,
 * warm low-alpha hairline border (never a black border), automatic wrapping via
 * [StaticLayout], a title/meta/source header and a brand footer. Runs on a
 * background thread; returns PNG bytes or null on failure.
 */
object LetterImageExporter {

    private const val WIDTH_PX = 1600
    private const val SIDE_PAD = 120
    private const val TOP_PAD = 110
    private const val BOTTOM_PAD = 120

    private const val TITLE_SIZE = 64f
    private const val META_SIZE = 34f
    private const val BODY_SIZE = 40f
    private const val FOOTER_SIZE = 30f

    private val PAPER = 0xFFFAF8F3.toInt()
    private val INK1 = 0xFF23201A.toInt()
    private val INK2 = 0xFF4C463C.toInt()
    private val INK3 = 0xFF6B6354.toInt()
    private val HAIRLINE = 0x245E5240
    private val CLAY = 0xFFC05F3C.toInt()

    fun renderPng(
        context: Context,
        letter: Letter,
        exportedAtEpochMs: Long,
        locale: LocaleTag = LocaleTag.ZH_CN,
    ): ByteArray? {
        return try {
            val labels = ExportRules.labelsFor(locale)
            val serif = LampTypefaces.serif(context) ?: Typeface.SERIF
            val contentWidth = WIDTH_PX - SIDE_PAD * 2

            val titlePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                color = INK1
                textSize = TITLE_SIZE
                typeface = Typeface.create(serif, Typeface.BOLD)
            }
            val metaPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                color = INK2
                textSize = META_SIZE
                typeface = serif
            }
            val bodyPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                color = INK1
                textSize = BODY_SIZE
                typeface = serif
            }
            val footerPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                color = INK3
                textSize = FOOTER_SIZE
                typeface = serif
            }
            val clayPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = CLAY }
            val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = HAIRLINE
                style = Paint.Style.STROKE
                strokeWidth = 2f
            }

            // ---- Measure vertical layout ------------------------------------
            var cursorY = TOP_PAD.toFloat()

            // Title (wrapped if very long).
            val titleLayout = StaticLayout.Builder
                .obtain(letter.title, 0, letter.title.length, titlePaint, contentWidth)
                .setAlignment(Layout.Alignment.ALIGN_NORMAL)
                .setLineSpacing(0f, 1.25f)
                .setIncludePad(false)
                .build()
            cursorY += titleLayout.height + 18f

            // Clay accent rule under the title.
            val accentHeight = 6f
            cursorY += accentHeight + 34f

            // Meta lines.
            val metaLines = buildList {
                letter.author?.takeIf { it.isNotBlank() }?.let { add(labels.author + labels.labelSeparator + it) }
                letter.recipient?.takeIf { it.isNotBlank() }?.let { add(labels.recipient + labels.labelSeparator + it) }
                val date = letter.source?.letterDate
                    ?: LocalDates.isoDate(letter.createdAtEpochMs, ZoneId.systemDefault())
                add(labels.date + labels.labelSeparator + date)
                letter.source?.attributionLine?.takeIf { it.isNotBlank() }?.let { add(labels.source + labels.labelSeparator + it) }
            }
            val metaLayouts = metaLines.map { line ->
                StaticLayout.Builder
                    .obtain(line, 0, line.length, metaPaint, contentWidth)
                    .setLineSpacing(0f, 1.4f)
                    .setIncludePad(false)
                    .build()
            }
            metaLayouts.forEach { cursorY += it.height + 10f }
            cursorY += 26f

            // Body paragraphs (each its own layout with a paragraph gap).
            val paragraphs = LetterRules.splitParagraphs(letter.body)
            val bodyLayouts = paragraphs.map { para ->
                StaticLayout.Builder
                    .obtain(para, 0, para.length, bodyPaint, contentWidth)
                    .setAlignment(Layout.Alignment.ALIGN_NORMAL)
                    .setLineSpacing(0f, 1.8f)
                    .setIncludePad(false)
                    .build()
            }
            val paragraphGap = BODY_SIZE * 0.62f
            bodyLayouts.forEach { cursorY += it.height + paragraphGap }
            cursorY += 24f

            // Footer.
            val footerText = labels.footer + "　" + labels.exportedAt + labels.labelSeparator +
                LocalDates.dateTimeMinute(exportedAtEpochMs, ZoneId.systemDefault())
            val footerLayout = StaticLayout.Builder
                .obtain(footerText, 0, footerText.length, footerPaint, contentWidth)
                .setLineSpacing(0f, 1.3f)
                .setIncludePad(false)
                .build()
            cursorY += footerLayout.height

            val height = maxOf(2200, (cursorY + BOTTOM_PAD).toInt())
            val bitmap = Bitmap.createBitmap(WIDTH_PX, height, Bitmap.Config.ARGB_8888)
            // Recycle on every exit path: a throw from drawing/compression (e.g.
            // an extremely long letter or a graphics failure) must not leave the
            // large ARGB bitmap waiting for GC during a long soak.
            try {
                val canvas = Canvas(bitmap)
                canvas.drawColor(PAPER)

                // Warm hairline frame (inset).
                canvas.drawRect(40f, 40f, WIDTH_PX - 40f, height - 40f, borderPaint)

                // ---- Draw (each StaticLayout is translated to its measured y) ---
                var y = TOP_PAD.toFloat()
                drawLayoutAt(canvas, titleLayout, SIDE_PAD.toFloat(), y)
                y += titleLayout.height + 18f
                canvas.drawRect(SIDE_PAD.toFloat(), y, SIDE_PAD + 120f, y + accentHeight, clayPaint)
                y += accentHeight + 34f

                metaLayouts.forEach { layout ->
                    drawLayoutAt(canvas, layout, SIDE_PAD.toFloat(), y)
                    y += layout.height + 10f
                }
                y += 26f

                bodyLayouts.forEach { layout ->
                    drawLayoutAt(canvas, layout, SIDE_PAD.toFloat(), y)
                    y += layout.height + paragraphGap
                }
                y += 24f
                drawLayoutAt(canvas, footerLayout, SIDE_PAD.toFloat(), y)

                val out = ByteArrayOutputStream()
                bitmap.compress(Bitmap.CompressFormat.PNG, 100, out)
                return out.toByteArray()
            } finally {
                bitmap.recycle()
            }
        } catch (_: Throwable) {
            null
        }
    }

    private fun drawLayoutAt(canvas: Canvas, layout: StaticLayout, x: Float, y: Float) {
        canvas.save()
        canvas.translate(x, y)
        layout.draw(canvas)
        canvas.restore()
    }
}
