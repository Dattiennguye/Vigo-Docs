package com.vigo.docs.services.conversion

import android.content.Context
import android.graphics.Bitmap
import com.tom_roush.pdfbox.android.PDFBoxResourceLoader
import com.tom_roush.pdfbox.pdmodel.PDDocument
import com.tom_roush.pdfbox.pdmodel.PDPage
import com.tom_roush.pdfbox.pdmodel.PDPageContentStream
import com.tom_roush.pdfbox.pdmodel.common.PDRectangle
import com.tom_roush.pdfbox.pdmodel.font.PDType0Font
import com.tom_roush.pdfbox.pdmodel.graphics.image.JPEGFactory
import com.tom_roush.pdfbox.pdmodel.graphics.state.RenderingMode
import com.tom_roush.pdfbox.util.Matrix
import com.vigo.docs.domain.ocr.BlockType
import com.vigo.docs.domain.ocr.Box
import com.vigo.docs.domain.ocr.OcrBlock
import com.vigo.docs.domain.ocr.OcrDocument
import com.vigo.docs.domain.ocr.OcrPage
import com.vigo.docs.domain.ocr.Retouch
import com.vigo.docs.domain.ocr.Inpaint
import dagger.hilt.android.qualifiers.ApplicationContext
import java.io.OutputStream
import javax.inject.Inject
import javax.inject.Singleton

/**
 * PDF "giữ nguyên bố cục": mỗi trang là ảnh gốc (hoặc ảnh đã làm sạch), phủ lớp chữ vô hình
 * đúng vị trí → nhìn y hệt bản gốc nhưng tìm kiếm, chọn và sao chép chữ được.
 * Font DejaVu Sans (giấy phép tự do) được nhúng để chữ tiếng Việt có dấu chính xác.
 */
@Singleton
class SearchablePdfWriter @Inject constructor(
    @ApplicationContext private val context: Context,
) {
    init {
        PDFBoxResourceLoader.init(context)
    }

    /** @param pageImage cung cấp ảnh trang (gọi lần lượt, ảnh được giải phóng ngay sau khi ghi) */
    fun write(doc: OcrDocument, out: OutputStream, jpegQuality: Float = 0.8f, pageImage: (OcrPage) -> Bitmap) {
        PDDocument().use { pdf ->
            val font = context.assets.open("fonts/DejaVuSans.ttf").use { PDType0Font.load(pdf, it) }
            val fonts = com.vigo.docs.services.pdf.PdfFonts(context, pdf)
            pdf.documentInformation.title = doc.title
            pdf.documentInformation.creator = "VIGO Docs"
            for (page in doc.pages) {
                var bmp = pageImage(page)
                try {
                    val wPt = PDRectangle.A4.width
                    val hPt = wPt * bmp.height / bmp.width
                    val pg = PDPage(PDRectangle(wPt, hPt))
                    pdf.addPage(pg)
                    val scale = wPt / page.width.coerceAtLeast(1)
                    // Tỉ lệ ảnh thật so với toạ độ OCR (ảnh làm sạch có thể khác kích thước)
                    val ix = bmp.width.toFloat() / page.width.coerceAtLeast(1)
                    val iy = bmp.height.toFloat() / page.height.coerceAtLeast(1)
                    val plan = Retouch.plan(page)
                    val inkColors: List<Int>
                    if (!plan.isEmpty) {
                        val b0 = bmp
                        fun sample(box: Box) = Retouch.sampleColors(page.width, page.height, box) { x, y ->
                            b0.getPixel((x * ix).toInt().coerceIn(0, b0.width - 1), (y * iy).toInt().coerceIn(0, b0.height - 1))
                        }
                        val coverColors = plan.cover.map { sample(it) }
                        inkColors = plan.draws.map { sample(it.sampleBox).ink }
                        if (!bmp.isMutable) { val m = bmp.copy(Bitmap.Config.ARGB_8888, true); bmp.recycle(); bmp = m }
                        // 1) xoá chữ cũ: lấp nét chữ bằng nền tái tạo (giữ vân giấy, hoa văn)
                        plan.cover.forEachIndexed { k, box ->
                            val c = Retouch.coverBox(box, page.width, page.height)
                            val ib = Box((c.left * ix).toInt(), (c.top * iy).toInt(), (c.right * ix).toInt().coerceAtMost(bmp.width), (c.bottom * iy).toInt().coerceAtMost(bmp.height))
                            erase(bmp, ib, coverColors[k])
                        }
                    } else inkColors = emptyList()
                    val img = JPEGFactory.createFromImage(pdf, bmp, jpegQuality)
                    PDPageContentStream(pdf, pg).use { cs ->
                        cs.drawImage(img, 0f, 0f, wPt, hPt)
                        // 2) chữ mới, hiển thị thật
                        plan.draws.forEachIndexed { k, d -> drawVisible(cs, fonts.get(d.font, d.bold), d, inkColors[k], scale, hPt) }
                        // 3) lớp chữ vô hình cho phần còn nguyên
                        cs.beginText()
                        cs.setRenderingMode(RenderingMode.NEITHER)
                        for (b in page.blocks) {
                            if (b.id in plan.replacedBlocks) continue
                            for ((text, box) in textRuns(b)) placeText(cs, font, text, box, scale, hPt)
                        }
                        for (l in plan.keepLines) placeText(cs, font, l.text, l.box, scale, hPt)
                        cs.endText()
                    }
                } finally {
                    bmp.recycle()
                }
            }
            pdf.save(out)
        }
    }

    /** Các đoạn chữ kèm vị trí. Khối đã sửa: phân bố lại nội dung mới trong khung cũ. */
    private fun textRuns(b: OcrBlock): List<Pair<String, Box>> {
        if (!b.edited && b.lines.isNotEmpty()) return b.lines.map { it.text to it.box }
        val newLines = (if (b.type == BlockType.TABLE) b.text.replace('\t', ' ') else b.text).split('\n').filter { it.isNotBlank() }
        if (newLines.isEmpty()) return emptyList()
        if (newLines.size == b.lines.size) return newLines.zip(b.lines.map { it.box })
        val h = (b.box.height / newLines.size).coerceAtLeast(1)
        return newLines.mapIndexed { i, t -> t to Box(b.box.left, b.box.top + i * h, b.box.right, b.box.top + (i + 1) * h) }
    }

    private fun placeText(cs: PDPageContentStream, font: PDType0Font, raw: String, box: Box, scale: Float, pageH: Float) {
        val text = supported(font, raw.trim())
        if (text.isEmpty() || box.width <= 0 || box.height <= 0) return
        val size = (box.height * scale * 0.8f).coerceIn(2f, 200f)
        val width = font.getStringWidth(text) / 1000f * size
        if (width <= 0f) return
        cs.setFont(font, size)
        // Giãn ngang để chữ vô hình phủ đúng bề rộng dòng → chọn chữ khớp với ảnh
        cs.setHorizontalScaling((box.width * scale / width * 100f).coerceIn(10f, 1000f))
        val x = box.left * scale
        val y = pageH - box.bottom * scale + box.height * scale * 0.2f
        cs.setTextMatrix(Matrix.getTranslateInstance(x, y))
        cs.showText(text)
    }

    private fun erase(bmp: Bitmap, box: Box, colors: Retouch.Colors) {
        if (box.width <= 1 || box.height <= 1) return
        val r = Inpaint.region(box, bmp.width, bmp.height)
        val px = IntArray(r.width * r.height)
        bmp.getPixels(px, 0, r.width, r.left, r.top, r.width, r.height)
        Inpaint.eraseText(px, r.width, r.height, Box(box.left - r.left, box.top - r.top, box.right - r.left, box.bottom - r.top), colors.background, colors.ink)
        bmp.setPixels(px, 0, r.width, r.left, r.top, r.width, r.height)
    }

    @Suppress("unused")
    private fun fillBox(cs: PDPageContentStream, box: Box, argb: Int, scale: Float, pageH: Float) {
        cs.setNonStrokingColor((argb shr 16) and 0xFF, (argb shr 8) and 0xFF, argb and 0xFF)
        cs.addRect(box.left * scale, pageH - box.bottom * scale, box.width * scale, box.height * scale)
        cs.fill()
    }

    /** Vẽ chữ mới đè lên đúng khung cũ: tự xuống dòng, tự thu nhỏ cho vừa, giữ căn lề. */
    private fun drawVisible(cs: PDPageContentStream, font: PDType0Font, b: Retouch.Draw, ink: Int, scale: Float, pageH: Float) {
        val text = supported(font, b.text)
        if (text.isEmpty()) return
        val w = b.box.width * scale
        val h = b.box.height * scale
        val measure = { s: String, size: Float -> runCatching { font.getStringWidth(supported(font, s)) / 1000f * size }.getOrDefault(s.length * size * 0.55f) }
        // phóng to chữ: giữ đúng cỡ đã chọn, cho phép tràn xuống dưới khung cũ
        val fit = Retouch.fit(text, w, if (b.grow) Float.MAX_VALUE else h, b.maxSize * scale, measure = measure)
        val lineH = fit.size * 1.15f
        val totalH = fit.lines.size * lineH
        var y = pageH - b.box.top * scale - (h - totalH).coerceAtLeast(0f) / 2 - fit.size
        cs.beginText()
        cs.setRenderingMode(RenderingMode.FILL)
        cs.setNonStrokingColor((ink shr 16) and 0xFF, (ink shr 8) and 0xFF, ink and 0xFF)
        cs.setFont(font, fit.size)
        for (line in fit.lines) {
            val lw = measure(line, fit.size)
            val x = b.box.left * scale + when (b.align) {
                com.vigo.docs.domain.ocr.Align.CENTER -> (w - lw) / 2
                com.vigo.docs.domain.ocr.Align.RIGHT -> w - lw
                else -> 0f
            }.coerceAtLeast(0f)
            // chữ nghiêng: nghiêng khung chữ ~12°
            cs.setTextMatrix(if (b.italic) Matrix(1f, 0f, 0.21f, 1f, x, y) else Matrix.getTranslateInstance(x, y))
            if (line.isNotEmpty()) cs.showText(line)
            y -= lineH
        }
        cs.endText()
    }

    /** Bỏ ký tự font không có (tránh lỗi khi ghi). */
    private fun supported(font: PDType0Font, s: String): String = try {
        font.encode(s); s
    } catch (e: Exception) {
        s.filter { ch -> runCatching { font.encode(ch.toString()) }.isSuccess }
    }
}
