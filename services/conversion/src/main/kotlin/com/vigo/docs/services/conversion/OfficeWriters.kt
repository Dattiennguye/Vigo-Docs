package com.vigo.docs.services.conversion

import android.content.Context
import android.graphics.BitmapFactory
import com.tom_roush.pdfbox.android.PDFBoxResourceLoader
import com.tom_roush.pdfbox.pdmodel.PDDocument
import com.tom_roush.pdfbox.pdmodel.PDPage
import com.tom_roush.pdfbox.pdmodel.PDPageContentStream
import com.tom_roush.pdfbox.pdmodel.common.PDRectangle
import com.tom_roush.pdfbox.pdmodel.font.PDType0Font
import com.tom_roush.pdfbox.pdmodel.graphics.image.JPEGFactory
import com.tom_roush.pdfbox.pdmodel.graphics.image.LosslessFactory
import com.tom_roush.pdfbox.util.Matrix
import com.vigo.docs.domain.office.ImageNode
import com.vigo.docs.domain.office.PageBreakNode
import com.vigo.docs.domain.office.ParaAlign
import com.vigo.docs.domain.office.Paragraph
import com.vigo.docs.domain.office.Presentation
import com.vigo.docs.domain.office.RichDocument
import com.vigo.docs.domain.office.Sheet
import com.vigo.docs.domain.office.SlideItem
import com.vigo.docs.domain.office.TableNode
import com.vigo.docs.domain.office.TextRun
import com.vigo.docs.domain.office.Workbook
import dagger.hilt.android.qualifiers.ApplicationContext
import java.io.File
import java.io.OutputStream
import java.util.Base64
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.math.max
import kotlin.math.min

/** HTML / CSV / TXT từ mô hình Office (thuần, kiểm thử được). */
object OfficeTextWriters {

    fun html(doc: RichDocument, out: OutputStream, embedImages: Boolean = true) {
        val sb = StringBuilder()
        sb.append("<!DOCTYPE html><html lang=\"vi\"><head><meta charset=\"utf-8\"><meta name=\"viewport\" content=\"width=device-width,initial-scale=1\"><title>")
            .append(xmlEscape(doc.title)).append("</title><style>body{font-family:'Times New Roman',serif;max-width:800px;margin:24px auto;padding:0 16px;line-height:1.5}table{border-collapse:collapse;margin:12px 0}td{border:1px solid #999;padding:4px 8px;vertical-align:top}img{max-width:100%}</style></head><body>")
        for (n in doc.nodes) {
            when (n) {
                is Paragraph -> {
                    val tag = if (n.headingLevel in 1..6) "h${n.headingLevel}" else if (n.bullet) "li" else "p"
                    val style = when (n.align) { ParaAlign.CENTER -> " style=\"text-align:center\""; ParaAlign.RIGHT -> " style=\"text-align:right\""; ParaAlign.JUSTIFY -> " style=\"text-align:justify\""; else -> "" }
                    sb.append("<$tag$style>").append(runsHtml(n.runs)).append("</$tag>")
                }
                is TableNode -> {
                    sb.append("<table>")
                    n.rows.forEach { r -> sb.append("<tr>"); r.forEach { c -> sb.append("<td>").append(c.joinToString("<br>") { runsHtml(it.runs) }).append("</td>") }; sb.append("</tr>") }
                    sb.append("</table>")
                }
                is ImageNode -> if (embedImages) {
                    val f = File(n.path)
                    if (f.exists() && f.length() < 8_000_000) {
                        val mime = if (f.name.endsWith(".png", true)) "image/png" else "image/jpeg"
                        sb.append("<p><img src=\"data:$mime;base64,").append(Base64.getEncoder().encodeToString(f.readBytes())).append("\" width=\"${n.widthPt.toInt()}\"></p>")
                    }
                }
                PageBreakNode -> sb.append("<hr style=\"page-break-after:always\">")
            }
        }
        sb.append("</body></html>")
        out.write(sb.toString().toByteArray(Charsets.UTF_8))
    }

    private fun runsHtml(runs: List<TextRun>) = runs.joinToString("") { r ->
        var t = xmlEscape(r.text).replace("\n", "<br>")
        if (r.bold) t = "<b>$t</b>"
        if (r.italic) t = "<i>$t</i>"
        if (r.underline) t = "<u>$t</u>"
        t
    }

    fun txt(doc: RichDocument, out: OutputStream) {
        out.write(byteArrayOf(0xEF.toByte(), 0xBB.toByte(), 0xBF.toByte()))
        out.write(doc.plainText().toByteArray(Charsets.UTF_8))
    }

    /** CSV chuẩn RFC 4180, có BOM để Excel mở đúng tiếng Việt. */
    fun csv(sheet: Sheet, out: OutputStream) {
        out.write(byteArrayOf(0xEF.toByte(), 0xBB.toByte(), 0xBF.toByte()))
        val sb = StringBuilder()
        for (r in sheet.rows) {
            sb.append(r.joinToString(",") { v -> if (v.any { it == ',' || it == '"' || it == '\n' || it == '\r' }) "\"" + v.replace("\"", "\"\"") + "\"" else v })
            sb.append("\r\n")
        }
        out.write(sb.toString().toByteArray(Charsets.UTF_8))
    }
}

/**
 * Dàn trang tài liệu (đoạn văn, tiêu đề, bảng, ảnh) / bảng tính / trình chiếu thành PDF bằng PdfBox.
 * Font DejaVu Sans nhúng sẵn → tiếng Việt hiển thị đúng ở mọi máy.
 */
@Singleton
class OfficePdfWriter @Inject constructor(@ApplicationContext private val context: Context) {

    init { PDFBoxResourceLoader.init(context) }

    private class Fonts(val all: com.vigo.docs.services.pdf.PdfFonts) {
        val regular get() = all.get(com.vigo.docs.domain.model.TextFont.SANS, false)
        val bold get() = all.get(com.vigo.docs.domain.model.TextFont.SANS, true)
        fun of(f: com.vigo.docs.domain.model.TextFont?, b: Boolean) = all.get(f ?: com.vigo.docs.domain.model.TextFont.SANS, b)
    }

    private fun fonts(d: PDDocument) = Fonts(com.vigo.docs.services.pdf.PdfFonts(context, d))

    private fun safe(font: PDType0Font, s: String): String = try {
        font.encode(s); s
    } catch (e: Exception) {
        s.filter { ch -> runCatching { font.encode(ch.toString()) }.isSuccess }
    }

    // ---------- Văn bản ----------

    private class Word(val text: String, val run: TextRun, val font: PDType0Font, val size: Float, val width: Float)

    private inner class Layout(val d: PDDocument, val f: Fonts, val pageSize: PDRectangle = PDRectangle.A4) {
        val margin = 56f
        val contentW = pageSize.width - 2 * margin
        var page: PDPage? = null
        var cs: PDPageContentStream? = null
        var y = 0f

        fun newPage() {
            cs?.close()
            val p = PDPage(pageSize)
            d.addPage(p)
            page = p
            cs = PDPageContentStream(d, p)
            y = pageSize.height - margin
        }

        fun ensure(h: Float) { if (cs == null || y - h < margin) newPage() }

        fun close() { cs?.close(); cs = null }

        fun paragraph(p: Paragraph, x0: Float = margin, width: Float = contentW, baseSize: Float = 11f, dry: Boolean = false, topY: Float? = null): Float {
            val headingSize = when (p.headingLevel) { 1 -> 20f; 2 -> 16f; 3 -> 14f; 4 -> 13f; 5, 6 -> 12f; else -> 0f }
            val words = mutableListOf<Word>()
            val prefix = if (p.bullet) listOf(TextRun("• ")) else emptyList()
            for (r in prefix + p.runs) {
                val bold = r.bold || p.headingLevel > 0
                val font = f.of(r.font, bold)
                // cỡ chữ người dùng đặt được ưu tiên, kể cả với tiêu đề
                val size = (r.sizePt ?: if (headingSize > 0) headingSize else baseSize).coerceIn(5f, 72f)
                // tách theo khoảng trắng nhưng giữ khoảng trắng để nối lại
                Regex("""\S+\s*|\s+""").findAll(r.text.replace('\t', ' ')).forEach { m ->
                    val t = safe(font, m.value.replace("\n", " "))
                    if (t.isNotEmpty()) words += Word(t, r, font, size, font.getStringWidth(t) / 1000f * size)
                }
            }
            val lineSize = (words.maxOfOrNull { it.size } ?: if (headingSize > 0) headingSize else baseSize)
            val lineH = lineSize * 1.35f
            // chia dòng
            val lines = mutableListOf<MutableList<Word>>()
            var cur = mutableListOf<Word>()
            var w = 0f
            for (wd in words) {
                val ww = wd.width
                if (cur.isNotEmpty() && w + wd.text.trimEnd().let { wd.font.getStringWidth(it) / 1000f * wd.size } > width) {
                    lines += cur; cur = mutableListOf(); w = 0f
                }
                if (cur.isEmpty() && wd.text.isBlank()) continue
                cur += wd; w += ww
            }
            if (cur.isNotEmpty()) lines += cur
            val spaceBefore = if (p.headingLevel > 0) lineSize * 0.6f else 0f
            val spaceAfter = lineSize * 0.45f
            val total = spaceBefore + max(1, lines.size) * lineH + spaceAfter
            if (dry) return total
            if (topY != null) { y = topY } else ensure(spaceBefore + lineH)
            y -= spaceBefore
            if (lines.isEmpty()) { y -= lineH + spaceAfter; return total }
            for (line in lines) {
                if (topY == null) ensure(lineH)
                val c = cs ?: return total
                val lineW = line.sumOf { it.width.toDouble() }.toFloat() - (line.last().width - line.last().font.getStringWidth(line.last().text.trimEnd()) / 1000f * line.last().size)
                var x = when (p.align) {
                    ParaAlign.CENTER -> x0 + (width - lineW) / 2
                    ParaAlign.RIGHT -> x0 + width - lineW
                    else -> x0
                }
                y -= lineH
                for (wd in line) {
                    c.beginText()
                    c.setFont(wd.font, wd.size)
                    val col = wd.run.colorArgb
                    if (col != null) c.setNonStrokingColor((col shr 16) and 0xFF, (col shr 8) and 0xFF, col and 0xFF) else c.setNonStrokingColor(0, 0, 0)
                    // chữ nghiêng: nghiêng ma trận văn bản (font nhúng chỉ có thường & đậm)
                    c.setTextMatrix(if (wd.run.italic) Matrix(1f, 0f, 0.21f, 1f, x, y + lineH * 0.25f) else Matrix.getTranslateInstance(x, y + lineH * 0.25f))
                    c.showText(wd.text)
                    c.endText()
                    if (wd.run.underline) {
                        c.setLineWidth(0.6f)
                        c.moveTo(x, y + lineH * 0.25f - 1.5f); c.lineTo(x + wd.width, y + lineH * 0.25f - 1.5f); c.stroke()
                    }
                    x += wd.width
                }
            }
            c0()?.setNonStrokingColor(0, 0, 0)
            y -= spaceAfter
            return total
        }

        private fun c0() = cs

        fun table(t: TableNode) {
            val cols = max(1, t.columnCount)
            val colW = contentW / cols
            val pad = 4f
            for (row in t.rows) {
                val heights = row.map { cell -> cell.sumOf { paragraph(it, width = colW - 2 * pad, baseSize = 10f, dry = true).toDouble() }.toFloat() + 2 * pad }
                val rowH = max(heights.maxOrNull() ?: 16f, 16f)
                ensure(min(rowH, pageSize.height - 2 * margin))
                val top = y
                row.forEachIndexed { ci, cell ->
                    var cy = top - pad
                    for (p in cell) {
                        paragraph(p, x0 = margin + ci * colW + pad, width = colW - 2 * pad, baseSize = 10f, topY = cy)
                        cy = y
                    }
                }
                val c = cs ?: continue
                c.setLineWidth(0.5f)
                c.setStrokingColor(130, 130, 130)
                for (ci in 0 until cols) c.addRect(margin + ci * colW, top - rowH, colW, rowH)
                c.stroke()
                y = top - rowH
            }
            y -= 8f
        }

        fun image(n: ImageNode) {
            val f = File(n.path)
            val opts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeFile(f.absolutePath, opts)
            if (opts.outWidth <= 0) return
            var sample = 1
            while (opts.outWidth / (sample * 2) >= 1600) sample *= 2
            val bmp = BitmapFactory.decodeFile(f.absolutePath, BitmapFactory.Options().apply { inSampleSize = sample }) ?: return
            try {
                val w = min(n.widthPt, contentW)
                val h = w * bmp.height / bmp.width
                val hh = min(h, pageSize.height - 2 * margin)
                val ww = hh * bmp.width / bmp.height
                ensure(hh + 6)
                val img = if (bmp.hasAlpha()) LosslessFactory.createFromImage(d, bmp) else JPEGFactory.createFromImage(d, bmp, 0.85f)
                y -= hh
                cs?.drawImage(img, margin, y, ww, hh)
                y -= 6
            } finally {
                bmp.recycle()
            }
        }
    }

    fun document(doc: RichDocument, out: OutputStream) {
        PDDocument().use { d ->
            d.documentInformation.title = doc.title
            d.documentInformation.creator = "VIGO Docs"
            val l = Layout(d, fonts(d))
            l.newPage()
            for (n in doc.nodes) {
                when (n) {
                    is Paragraph -> l.paragraph(n)
                    is TableNode -> l.table(n)
                    is ImageNode -> l.image(n)
                    PageBreakNode -> l.newPage()
                }
            }
            l.close()
            d.save(out)
        }
    }

    // ---------- Bảng tính ----------

    fun workbook(wb: Workbook, out: OutputStream) {
        PDDocument().use { d ->
            val f = fonts(d)
            val page = PDRectangle(PDRectangle.A4.height, PDRectangle.A4.width)
            val margin = 30f
            val usable = page.width - 2 * margin
            for (sheet in wb.sheets) {
                if (sheet.rows.isEmpty()) continue
                val cols = sheet.columnCount
                // độ rộng cột theo nội dung (tối đa 40 ký tự)
                val chars = (0 until cols).map { c -> sheet.rows.take(300).maxOfOrNull { it.getOrNull(c)?.length ?: 0 }?.coerceIn(3, 40) ?: 3 }
                var size = 9f
                fun widths(s: Float) = chars.map { it * s * 0.55f + 8f }
                while (widths(size).sum() > usable && size > 6f) size -= 0.5f
                // chia cột thành các nhóm vừa khổ ngang
                val ws = widths(size).map { min(it, usable) }
                val groups = mutableListOf<IntRange>()
                var start = 0; var acc = 0f
                ws.forEachIndexed { i, w -> if (acc + w > usable && i > start) { groups += start until i; start = i; acc = 0f }; acc += w }
                groups += start until cols
                val rowH = size * 1.7f
                for (g in groups) {
                    var cs: PDPageContentStream? = null
                    var y = 0f
                    fun newPage() {
                        cs?.close()
                        val p = PDPage(page); d.addPage(p)
                        cs = PDPageContentStream(d, p)
                        y = page.height - margin
                        cs!!.beginText(); cs!!.setFont(f.bold, 10f); cs!!.setTextMatrix(Matrix.getTranslateInstance(margin, y - 10f))
                        cs!!.showText(safe(f.bold, sheet.name)); cs!!.endText()
                        y -= 20f
                    }
                    newPage()
                    sheet.rows.forEachIndexed { ri, row ->
                        if (y - rowH < margin) newPage()
                        val c = cs!!
                        var x = margin
                        for (ci in g) {
                            val w = ws[ci]
                            c.setLineWidth(0.4f); c.setStrokingColor(170, 170, 170)
                            c.addRect(x, y - rowH, w, rowH); c.stroke()
                            val font = if (ri == 0) f.bold else f.regular
                            var text = safe(font, row.getOrNull(ci).orEmpty().replace('\n', ' '))
                            while (text.isNotEmpty() && font.getStringWidth(text) / 1000f * size > w - 6) text = text.dropLast(1)
                            if (text.isNotEmpty()) {
                                c.beginText(); c.setFont(font, size); c.setNonStrokingColor(0, 0, 0)
                                c.setTextMatrix(Matrix.getTranslateInstance(x + 3f, y - rowH + size * 0.55f)); c.showText(text); c.endText()
                            }
                            x += w
                        }
                        y -= rowH
                    }
                    cs?.close()
                }
            }
            if (d.numberOfPages == 0) d.addPage(PDPage(PDRectangle.A4))
            d.save(out)
        }
    }

    // ---------- Trình chiếu ----------

    fun presentation(p: Presentation, out: OutputStream) {
        PDDocument().use { d ->
            val f = fonts(d)
            val pw = 720f
            val ph = pw * p.aspect
            for (slide in p.slides) {
                val page = PDPage(PDRectangle(pw, ph)); d.addPage(page)
                PDPageContentStream(d, page).use { cs ->
                    for (item in slide.items) {
                        val x = item.x * pw; val w = item.w * pw
                        val top = ph - item.y * ph
                        when (item) {
                            is SlideItem.Picture -> {
                                val bmp = BitmapFactory.decodeFile(item.path, BitmapFactory.Options().apply { inSampleSize = 2 }) ?: continue
                                try {
                                    val img = if (bmp.hasAlpha()) LosslessFactory.createFromImage(d, bmp) else JPEGFactory.createFromImage(d, bmp, 0.85f)
                                    cs.drawImage(img, x, top - item.h * ph, w, item.h * ph)
                                } finally { bmp.recycle() }
                            }
                            is SlideItem.TextBox -> {
                                var y = top
                                for (para in item.paragraphs) {
                                    val size = (para.runs.firstNotNullOfOrNull { it.sizePt } ?: if (item.isTitle) 32f else 18f) * (pw / 720f)
                                    val font = if (item.isTitle || para.runs.any { it.bold }) f.bold else f.regular
                                    val text = safe(font, para.text)
                                    // ngắt dòng trong khung
                                    val words = text.split(' ')
                                    var line = ""
                                    val lines = mutableListOf<String>()
                                    for (wd in words) {
                                        val cand = if (line.isEmpty()) wd else "$line $wd"
                                        if (line.isNotEmpty() && font.getStringWidth(cand) / 1000f * size > w) { lines += line; line = wd } else line = cand
                                    }
                                    lines += line
                                    for (ln in lines) {
                                        y -= size * 1.2f
                                        val lw = font.getStringWidth(ln) / 1000f * size
                                        val lx = when (para.align) { ParaAlign.CENTER -> x + (w - lw) / 2; ParaAlign.RIGHT -> x + w - lw; else -> x }
                                        cs.beginText(); cs.setFont(font, size); cs.setNonStrokingColor(20, 20, 30)
                                        cs.setTextMatrix(Matrix.getTranslateInstance(lx, y)); cs.showText(ln); cs.endText()
                                    }
                                    y -= size * 0.3f
                                }
                            }
                        }
                    }
                }
            }
            if (d.numberOfPages == 0) d.addPage(PDPage(PDRectangle(pw, ph)))
            d.save(out)
        }
    }
}
