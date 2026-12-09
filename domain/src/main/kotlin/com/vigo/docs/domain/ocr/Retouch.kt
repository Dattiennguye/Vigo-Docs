package com.vigo.docs.domain.ocr

import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min

/**
 * "Sửa chữ trên ảnh": khi người dùng sửa một khối, chữ cũ trên ảnh được phủ bằng màu nền
 * lấy mẫu quanh khối, rồi chữ mới được vẽ lại bằng màu mực lấy mẫu trong khối.
 * Dùng chung cho xem trước trong OCR Studio và khi xuất PDF.
 */
object Retouch {

    /** Khối cần vẽ lại trên ảnh. Bảng giữ nguyên ảnh (chỉ sửa lớp chữ). */
    fun needsRedraw(b: OcrBlock) = b.edited && b.type != BlockType.TABLE && b.lines.isNotEmpty()

    /** Ô phủ rộng hơn khung chữ một chút để che hết nét chữ cũ. */
    fun coverBox(box: Box, pageW: Int, pageH: Int): Box {
        val pad = max(2, box.height / 12)
        return Box(max(0, box.left - pad), max(0, box.top - pad), min(pageW, box.right + pad), min(pageH, box.bottom + pad))
    }

    data class Colors(val background: Int, val ink: Int)

    /**
     * Lấy mẫu màu. [pixel] trả về ARGB tại (x, y) theo toạ độ ảnh [w]×[h] (đã được giới hạn trong ảnh).
     * Nền = trung vị độ sáng các điểm trên viền ngoài khối. Mực = trung bình 15% điểm khác nền nhất bên trong.
     */
    fun sampleColors(w: Int, h: Int, box: Box, pixel: (Int, Int) -> Int): Colors {
        if (w <= 0 || h <= 0) return Colors(WHITE, BLACK)
        fun px(x: Int, y: Int) = pixel(x.coerceIn(0, w - 1), y.coerceIn(0, h - 1))
        val m = max(3, box.height / 8)
        val ring = ArrayList<Int>()
        val stepX = max(1, box.width / 40)
        val stepY = max(1, box.height / 12)
        var x = box.left - m
        while (x <= box.right + m) { ring += px(x, box.top - m); ring += px(x, box.bottom + m); x += stepX }
        var y = box.top - m
        while (y <= box.bottom + m) { ring += px(box.left - m, y); ring += px(box.right + m, y); y += stepY }
        val bg = ring.sortedBy { luma(it) }[ring.size / 2] or OPAQUE

        val inside = ArrayList<Int>()
        val sx = max(1, box.width / 60)
        val sy = max(1, box.height / 20)
        y = box.top
        while (y < box.bottom) { x = box.left; while (x < box.right) { inside += px(x, y); x += sx }; y += sy }
        if (inside.isEmpty()) return Colors(bg, contrast(bg))
        val far = inside.sortedByDescending { distance(it, bg) }.take(max(1, inside.size * 15 / 100))
        if (distance(far.first(), bg) < 60) return Colors(bg, contrast(bg))
        val r = far.sumOf { (it shr 16) and 0xFF } / far.size
        val g = far.sumOf { (it shr 8) and 0xFF } / far.size
        val b = far.sumOf { it and 0xFF } / far.size
        return Colors(bg, OPAQUE or (r shl 16) or (g shl 8) or b)
    }

    data class Fit(val size: Float, val lines: List<String>)

    /**
     * Chọn cỡ chữ lớn nhất ≤ [maxSize] để [text] (tự xuống dòng) vừa khung [width]×[height].
     * [measure] trả về bề rộng chuỗi ở cỡ chữ cho trước.
     */
    fun fit(text: String, width: Float, height: Float, maxSize: Float, lineSpacing: Float = 1.15f, minSize: Float = 3f, measure: (String, Float) -> Float): Fit {
        var size = maxSize.coerceAtLeast(minSize)
        while (true) {
            val lines = wrap(text, width, size, measure)
            if (lines.size * size * lineSpacing <= height * 1.02f || size <= minSize) return Fit(size, lines)
            size = max(minSize, size * 0.92f)
        }
    }

    fun wrap(text: String, width: Float, size: Float, measure: (String, Float) -> Float): List<String> {
        val out = mutableListOf<String>()
        for (para in text.split('\n')) {
            if (para.isBlank()) { out += ""; continue }
            var line = ""
            for (word in para.split(' ').filter { it.isNotEmpty() }) {
                val cand = if (line.isEmpty()) word else "$line $word"
                if (measure(cand, size) <= width) { line = cand; continue }
                if (line.isNotEmpty()) out += line
                // từ dài hơn cả dòng → cắt theo ký tự
                var rest = word
                while (measure(rest, size) > width && rest.length > 1) {
                    var n = rest.length - 1
                    while (n > 1 && measure(rest.substring(0, n), size) > width) n--
                    out += rest.substring(0, n); rest = rest.substring(n)
                }
                line = rest
            }
            out += line
        }
        while (out.size > 1 && out.last().isEmpty()) out.removeAt(out.size - 1)
        return out
    }

    /** Cỡ chữ gốc (đơn vị pixel ảnh) ước từ chiều cao dòng OCR. */
    fun originalSize(b: OcrBlock): Float {
        val hs = b.lines.map { it.box.height }.filter { it > 0 }
        val lineH = if (hs.isNotEmpty()) hs.sorted()[hs.size / 2] else b.box.height
        return lineH * 0.82f
    }

    private const val OPAQUE = 0xFF shl 24
    const val WHITE = -1
    const val BLACK = 0xFF000000.toInt()
    private fun luma(c: Int) = (((c shr 16) and 0xFF) * 299 + ((c shr 8) and 0xFF) * 587 + (c and 0xFF) * 114) / 1000
    private fun distance(a: Int, b: Int) =
        abs(((a shr 16) and 0xFF) - ((b shr 16) and 0xFF)) + abs(((a shr 8) and 0xFF) - ((b shr 8) and 0xFF)) + abs((a and 0xFF) - (b and 0xFF))
    private fun contrast(bg: Int) = if (luma(bg) > 128) BLACK else WHITE
}
