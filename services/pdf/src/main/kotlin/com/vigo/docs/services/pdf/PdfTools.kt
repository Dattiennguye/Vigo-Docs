package com.vigo.docs.services.pdf

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import com.tom_roush.pdfbox.android.PDFBoxResourceLoader
import com.tom_roush.pdfbox.cos.COSName
import com.tom_roush.pdfbox.io.MemoryUsageSetting
import com.tom_roush.pdfbox.pdmodel.PDDocument
import com.tom_roush.pdfbox.pdmodel.PDPage
import com.tom_roush.pdfbox.pdmodel.PDPageContentStream
import com.tom_roush.pdfbox.pdmodel.common.PDRectangle
import com.tom_roush.pdfbox.pdmodel.encryption.AccessPermission
import com.tom_roush.pdfbox.pdmodel.encryption.InvalidPasswordException
import com.tom_roush.pdfbox.pdmodel.encryption.StandardProtectionPolicy
import com.tom_roush.pdfbox.pdmodel.font.PDType0Font
import com.tom_roush.pdfbox.pdmodel.graphics.image.JPEGFactory
import com.tom_roush.pdfbox.pdmodel.graphics.image.LosslessFactory
import com.tom_roush.pdfbox.pdmodel.graphics.image.PDImageXObject
import com.tom_roush.pdfbox.pdmodel.graphics.state.PDExtendedGraphicsState
import com.tom_roush.pdfbox.util.Matrix
import com.vigo.docs.domain.pdf.CompressLevel
import com.vigo.docs.domain.pdf.MarkKind
import com.vigo.docs.domain.pdf.NRect
import com.vigo.docs.domain.pdf.Stamp
import dagger.hilt.android.qualifiers.ApplicationContext
import java.io.File
import java.io.InputStream
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.math.max

/**
 * Các thao tác trên tệp PDF bằng PdfBox. Luôn đọc tệp nguồn và ghi ra tệp ĐÍCH KHÁC —
 * không bao giờ ghi đè tài liệu gốc của người dùng.
 */
@Singleton
class PdfTools @Inject constructor(@ApplicationContext private val context: Context) {

    init {
        PDFBoxResourceLoader.init(context)
    }

    fun load(input: InputStream, password: String? = null): PDDocument = try {
        PDDocument.load(input, password ?: "", MemoryUsageSetting.setupTempFileOnly())
    } catch (e: InvalidPasswordException) {
        throw PdfWrongPasswordException()
    }

    fun load(file: File, password: String? = null): PDDocument = file.inputStream().use { load(it, password) }

    /** Đọc + giải mã (nếu có mật khẩu) rồi ghi bản không mật khẩu. */
    fun copyDecrypted(input: InputStream, password: String?, out: File) {
        load(input, password).use { d ->
            if (d.isEncrypted) d.setAllSecurityToBeRemoved(true)
            d.save(out)
        }
    }

    private inline fun edit(src: File, out: File, block: (PDDocument) -> Unit) {
        load(src).use { d ->
            block(d)
            d.save(out)
        }
    }

    fun pageCount(file: File): Int = load(file).use { it.numberOfPages }

    fun rotate(src: File, out: File, pages: Set<Int>, degrees: Int) = edit(src, out) { d ->
        pages.forEach { i -> d.getPage(i).let { p -> p.rotation = ((p.rotation + degrees) % 360 + 360) % 360 } }
    }

    fun delete(src: File, out: File, pages: Set<Int>) = edit(src, out) { d ->
        require(pages.size < d.numberOfPages) { "cannot delete all pages" }
        pages.sortedDescending().forEach { d.removePage(it) }
    }

    fun move(src: File, out: File, from: Int, to: Int) = edit(src, out) { d ->
        if (from == to) return@edit
        val page = d.getPage(from)
        d.pages.remove(page)
        if (to >= d.numberOfPages) d.pages.add(page) else d.pages.insertBefore(page, d.getPage(to))
    }

    fun insertBlank(src: File, out: File, after: Int) = edit(src, out) { d ->
        val ref = d.getPage(after.coerceIn(0, d.numberOfPages - 1))
        val box = ref.mediaBox
        val blank = PDPage(PDRectangle(box.width, box.height))
        d.pages.insertAfter(blank, ref)
    }

    /** Chèn ảnh thành trang mới (khổ của trang tham chiếu, ảnh căn giữa). */
    fun insertImages(src: File, out: File, after: Int, images: List<() -> Bitmap>) = edit(src, out) { d ->
        var ref = d.getPage(after.coerceIn(0, d.numberOfPages - 1))
        for (load in images) {
            val bmp = load()
            try {
                val landscape = bmp.width > bmp.height
                val rect = if (landscape) PDRectangle(PDRectangle.A4.height, PDRectangle.A4.width) else PDRectangle.A4
                val page = PDPage(rect)
                d.pages.insertAfter(page, ref)
                val img = JPEGFactory.createFromImage(d, bmp, 0.85f)
                val k = minOf((rect.width - 36) / bmp.width, (rect.height - 36) / bmp.height)
                val w = bmp.width * k
                val h = bmp.height * k
                PDPageContentStream(d, page).use { it.drawImage(img, (rect.width - w) / 2, (rect.height - h) / 2, w, h) }
                ref = page
            } finally {
                bmp.recycle()
            }
        }
    }

    /** Chèn toàn bộ trang của một PDF khác sau trang [after]. */
    fun insertPdf(src: File, out: File, after: Int, other: InputStream, otherPassword: String? = null) {
        load(other, otherPassword).use { o ->
            edit(src, out) { d ->
                var ref = d.getPage(after.coerceIn(0, d.numberOfPages - 1))
                for (p in o.pages) {
                    val imported = d.importPage(p)
                    d.pages.remove(imported)
                    d.pages.insertAfter(imported, ref)
                    ref = imported
                }
            }
        }
    }

    fun extract(src: File, out: File, pages: List<Int>) {
        load(src).use { s ->
            PDDocument().use { d ->
                pages.forEach { d.importPage(s.getPage(it)) }
                d.save(out)
            }
        }
    }

    fun merge(inputs: List<() -> InputStream>, out: File) {
        PDDocument().use { d ->
            val opened = mutableListOf<PDDocument>()
            try {
                for (open in inputs) {
                    val s = open().use { load(it) }
                    opened += s
                    s.pages.forEach { d.importPage(it) }
                }
                d.save(out)
            } finally {
                opened.forEach { runCatching { it.close() } }
            }
        }
    }

    fun protect(src: File, out: File, userPassword: String, ownerPassword: String, allowPrint: Boolean, allowCopy: Boolean) = edit(src, out) { d ->
        val ap = AccessPermission().apply {
            setCanPrint(allowPrint)
            setCanExtractContent(allowCopy)
            setCanModify(false)
        }
        val policy = StandardProtectionPolicy(ownerPassword.ifEmpty { userPassword }, userPassword, ap)
        policy.encryptionKeyLength = 128
        d.protect(policy)
    }

    fun watermark(src: File, out: File, text: String, opacity: Float, sizePt: Float, argb: Int) = edit(src, out) { d ->
        val font = font(d)
        val gs = PDExtendedGraphicsState().apply { nonStrokingAlphaConstant = opacity.coerceIn(0.05f, 1f) }
        for (page in d.pages) {
            val box = page.cropBox
            PDPageContentStream(d, page, PDPageContentStream.AppendMode.APPEND, true, true).use { cs ->
                cs.setGraphicsStateParameters(gs)
                cs.setNonStrokingColor((argb shr 16) and 0xFF, (argb shr 8) and 0xFF, argb and 0xFF)
                val w = font.getStringWidth(text) / 1000f * sizePt
                val cx = box.lowerLeftX + box.width / 2
                val cy = box.lowerLeftY + box.height / 2
                val angle = Math.toRadians(if (page.rotation % 180 == 0) 35.0 else 125.0)
                val m = Matrix.getRotateInstance(angle, cx, cy)
                m.translate(-w / 2, -sizePt / 3)
                cs.beginText()
                cs.setFont(font, sizePt)
                cs.setTextMatrix(m)
                cs.showText(supported(font, text))
                cs.endText()
            }
        }
    }

    /**
     * Nén: mã hoá lại ảnh bên trong (JPEG chất lượng thấp hơn, giảm độ phân giải quá lớn).
     * Ảnh có kênh trong suốt được giữ nguyên để không làm hỏng hiển thị.
     * @return số ảnh đã nén
     */
    fun compress(src: File, out: File, level: CompressLevel): Int {
        var count = 0
        edit(src, out) { d ->
            val seen = HashSet<Any>()
            for (page in d.pages) {
                val res = page.resources ?: continue
                for (name in res.xObjectNames.toList()) {
                    val xo = runCatching { res.getXObject(name) }.getOrNull() as? PDImageXObject ?: continue
                    if (!seen.add(xo.cosObject)) continue
                    if (xo.cosObject.containsKey(COSName.SMASK) || xo.cosObject.containsKey(COSName.MASK)) continue
                    val oldLen = xo.cosObject.length
                    val bmp = runCatching { xo.image }.getOrNull() ?: continue
                    try {
                        val scaled = scaleDown(bmp, level.maxSide)
                        val newImg = JPEGFactory.createFromImage(d, scaled, level.quality)
                        if (newImg.cosObject.length < oldLen * 0.9) {
                            res.put(name, newImg)
                            count++
                        }
                        if (scaled !== bmp) scaled.recycle()
                    } finally {
                        bmp.recycle()
                    }
                }
            }
        }
        return count
    }

    /** "Làm phẳng" chú thích / chữ / ảnh / chữ ký vào nội dung trang. */
    fun stamp(src: File, out: File, stamps: List<Stamp>) = edit(src, out) { d ->
        val font by lazy { font(d) }
        val fonts = PdfFonts(context, d)
        stamps.groupBy { it.page }.forEach { (pageIndex, items) ->
            val page = d.getPage(pageIndex)
            val box = page.cropBox
            val rot = ((page.rotation % 360) + 360) % 360
            val (dw, dh) = if (rot % 180 == 0) box.width to box.height else box.height to box.width
            PDPageContentStream(d, page, PDPageContentStream.AppendMode.APPEND, true, true).use { cs ->
                cs.saveGraphicsState()
                cs.transform(displayToUser(rot, box))
                for (s in items) drawStamp(d, cs, s, dw, dh, fonts) { font }
                cs.restoreGraphicsState()
            }
        }
    }

    /** Ma trận đổi từ hệ toạ độ trang đang hiển thị (đã xoay, gốc dưới-trái) sang hệ toạ độ PDF. */
    private fun displayToUser(rot: Int, box: PDRectangle): Matrix {
        val w = box.width
        val h = box.height
        val (a, b, c, dd) = when (rot) {
            90 -> listOf(0f, 1f, -1f, 0f)
            180 -> listOf(-1f, 0f, 0f, -1f)
            270 -> listOf(0f, -1f, 1f, 0f)
            else -> listOf(1f, 0f, 0f, 1f)
        }
        val (e, f) = when (rot) {
            90 -> w to 0f
            180 -> w to h
            270 -> 0f to h
            else -> 0f to 0f
        }
        return Matrix(a, b, c, dd, e + box.lowerLeftX, f + box.lowerLeftY)
    }

    private fun drawStamp(d: PDDocument, cs: PDPageContentStream, s: Stamp, dw: Float, dh: Float, fonts: PdfFonts, font: () -> PDType0Font) {
        fun rx(r: NRect) = r.left * dw
        fun ry(r: NRect) = (1 - r.bottom) * dh
        fun rw(r: NRect) = (r.right - r.left) * dw
        fun rh(r: NRect) = (r.bottom - r.top) * dh
        fun color(argb: Int, stroke: Boolean) {
            val r = (argb shr 16) and 0xFF; val g = (argb shr 8) and 0xFF; val b = argb and 0xFF
            if (stroke) cs.setStrokingColor(r, g, b) else cs.setNonStrokingColor(r, g, b)
        }
        when (s) {
            is Stamp.Mark -> {
                cs.saveGraphicsState()
                when (s.kind) {
                    MarkKind.HIGHLIGHT -> {
                        cs.setGraphicsStateParameters(PDExtendedGraphicsState().apply { nonStrokingAlphaConstant = 0.35f })
                        color(s.argb, false)
                        cs.addRect(rx(s.rect), ry(s.rect), rw(s.rect), rh(s.rect))
                        cs.fill()
                    }
                    MarkKind.UNDERLINE, MarkKind.STRIKE -> {
                        color(s.argb, true)
                        cs.setLineWidth(max(1f, rh(s.rect) * 0.08f))
                        val y = if (s.kind == MarkKind.UNDERLINE) ry(s.rect) + 1f else ry(s.rect) + rh(s.rect) / 2
                        cs.moveTo(rx(s.rect), y)
                        cs.lineTo(rx(s.rect) + rw(s.rect), y)
                        cs.stroke()
                    }
                }
                cs.restoreGraphicsState()
            }
            is Stamp.Ink -> {
                cs.saveGraphicsState()
                color(s.argb, true)
                cs.setLineWidth(s.widthPt)
                cs.setLineCapStyle(1)
                cs.setLineJoinStyle(1)
                for (stroke in s.strokes) {
                    if (stroke.isEmpty()) continue
                    cs.moveTo(stroke[0].x * dw, (1 - stroke[0].y) * dh)
                    for (p in stroke.drop(1)) cs.lineTo(p.x * dw, (1 - p.y) * dh)
                    if (stroke.size == 1) cs.lineTo(stroke[0].x * dw + 0.1f, (1 - stroke[0].y) * dh)
                    cs.stroke()
                }
                cs.restoreGraphicsState()
            }
            is Stamp.TextBox -> {
                val f = fonts.get(s.font, s.bold)
                if (s.note) {
                    cs.saveGraphicsState()
                    cs.setNonStrokingColor(255, 244, 179)
                    cs.addRect(rx(s.rect), ry(s.rect), rw(s.rect), rh(s.rect))
                    cs.fill()
                    cs.restoreGraphicsState()
                }
                val pad = if (s.note) 4f else 0f
                val lines = wrap(f, supported(f, s.text), s.sizePt, rw(s.rect) - 2 * pad)
                cs.saveGraphicsState()
                color(s.argb, false)
                cs.beginText()
                cs.setFont(f, s.sizePt)
                var y = ry(s.rect) + rh(s.rect) - pad - s.sizePt
                val boxW = rw(s.rect) - 2 * pad
                for (l in lines) {
                    val lw = f.getStringWidth(l) / 1000f * s.sizePt
                    val x = rx(s.rect) + pad + when (s.align) {
                        com.vigo.docs.domain.ocr.Align.CENTER -> (boxW - lw) / 2
                        com.vigo.docs.domain.ocr.Align.RIGHT -> boxW - lw
                        else -> 0f
                    }.coerceAtLeast(0f)
                    cs.setTextMatrix(if (s.italic) Matrix(1f, 0f, 0.21f, 1f, x, y) else Matrix.getTranslateInstance(x, y))
                    cs.showText(l)
                    y -= s.sizePt * 1.25f
                }
                cs.endText()
                cs.restoreGraphicsState()
            }
            is Stamp.Picture -> {
                val bmp = BitmapFactory.decodeFile(s.imagePath) ?: return
                try {
                    val img = if (bmp.hasAlpha()) LosslessFactory.createFromImage(d, bmp) else JPEGFactory.createFromImage(d, bmp, 0.9f)
                    cs.drawImage(img, rx(s.rect), ry(s.rect), rw(s.rect), rh(s.rect))
                } finally {
                    bmp.recycle()
                }
            }
        }
    }

    private fun wrap(font: PDType0Font, text: String, size: Float, width: Float): List<String> {
        val out = mutableListOf<String>()
        for (para in text.split('\n')) {
            var line = ""
            for (word in para.split(' ')) {
                val cand = if (line.isEmpty()) word else "$line $word"
                if (line.isNotEmpty() && font.getStringWidth(cand) / 1000f * size > width) {
                    out += line; line = word
                } else line = cand
            }
            out += line
        }
        return out
    }

    fun font(d: PDDocument): PDType0Font = context.assets.open("fonts/DejaVuSans.ttf").use { PDType0Font.load(d, it) }

    fun supported(font: PDType0Font, s: String): String = try {
        font.encode(s); s
    } catch (e: Exception) {
        s.filter { ch -> ch == '\n' || runCatching { font.encode(ch.toString()) }.isSuccess }
    }

    private fun scaleDown(src: Bitmap, maxSide: Int): Bitmap {
        val longSide = max(src.width, src.height)
        if (longSide <= maxSide) return src
        val k = maxSide.toFloat() / longSide
        return Bitmap.createScaledBitmap(src, (src.width * k).toInt().coerceAtLeast(1), (src.height * k).toInt().coerceAtLeast(1), true)
    }
}
