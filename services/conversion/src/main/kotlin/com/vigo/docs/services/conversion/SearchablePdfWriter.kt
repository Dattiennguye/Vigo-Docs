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
            pdf.documentInformation.title = doc.title
            pdf.documentInformation.creator = "VIGO Docs"
            for (page in doc.pages) {
                val bmp = pageImage(page)
                try {
                    val wPt = PDRectangle.A4.width
                    val hPt = wPt * bmp.height / bmp.width
                    val pg = PDPage(PDRectangle(wPt, hPt))
                    pdf.addPage(pg)
                    val img = JPEGFactory.createFromImage(pdf, bmp, jpegQuality)
                    val scale = wPt / page.width.coerceAtLeast(1)
                    PDPageContentStream(pdf, pg).use { cs ->
                        cs.drawImage(img, 0f, 0f, wPt, hPt)
                        cs.beginText()
                        cs.setRenderingMode(RenderingMode.NEITHER)
                        for (b in page.blocks) {
                            for ((text, box) in textRuns(b)) {
                                placeText(cs, font, text, box, scale, hPt)
                            }
                        }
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

    /** Bỏ ký tự font không có (tránh lỗi khi ghi). */
    private fun supported(font: PDType0Font, s: String): String = try {
        font.encode(s); s
    } catch (e: Exception) {
        s.filter { ch -> runCatching { font.encode(ch.toString()) }.isSuccess }
    }
}
