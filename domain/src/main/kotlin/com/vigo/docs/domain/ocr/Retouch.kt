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

    /** Khối văn bản (không phải bảng) cần vẽ lại trên ảnh. */
    fun needsRedraw(b: OcrBlock) = (b.edited || b.style.customized) && b.type != BlockType.TABLE && b.lines.isNotEmpty()

    /** Một lần vẽ chữ mới: vùng đặt chữ, nội dung, kiểu, và vùng lấy mẫu màu mực. */
    data class Draw(
        val id: String, val box: Box, val text: String, val bold: Boolean, val align: Align, val maxSize: Float, val sampleBox: Box,
        val font: com.vigo.docs.domain.model.TextFont = com.vigo.docs.domain.model.TextFont.SANS,
        val italic: Boolean = false,
        /** Cho phép chữ tràn ra ngoài khung cũ (khi người dùng phóng to chữ) */
        val grow: Boolean = false,
    )

    /** Kế hoạch sửa ảnh một trang: vùng phủ nền, chữ mới, và các khối/dòng không cần lớp chữ ẩn cũ. */
    data class PagePlan(
        val cover: List<Box>,
        val draws: List<Draw>,
        /** Khối mà lớp chữ ẩn được thay bằng [keepLines] (hoặc bỏ hẳn). */
        val replacedBlocks: Set<String>,
        /** Dòng gốc vẫn đúng (ô bảng không đổi) – giữ làm lớp chữ ẩn. */
        val keepLines: List<OcrLine>,
    ) {
        val isEmpty get() = cover.isEmpty() && draws.isEmpty()
    }

    fun plan(page: OcrPage): PagePlan {
        val cover = page.erased.toMutableList()
        val draws = mutableListOf<Draw>()
        val replaced = mutableSetOf<String>()
        val keep = mutableListOf<OcrLine>()
        for (b in page.blocks) {
            if (needsRedraw(b)) {
                cover += b.box
                draws += Draw(
                    b.id, b.box, b.text.trim(), b.type == BlockType.HEADING || b.style.bold, b.style.align,
                    originalSize(b) * b.style.sizeScale, b.box, b.style.font, b.style.italic, grow = b.style.sizeScale > 1.01f,
                )
                replaced += b.id
            } else if (b.type == BlockType.TABLE && b.table != null && b.originalTable != null && b.table != b.originalTable) {
                val tp = tablePlan(b) ?: continue
                cover += tp.first
                draws += tp.second
                keep += tp.third
                replaced += b.id
            }
        }
        return PagePlan(cover, draws, replaced, keep)
    }

    /** Ô bảng: so ô hiện tại với ô gốc (theo vị trí trên ảnh) → phủ ô đổi/xoá, vẽ chữ mới vào đúng ô. */
    private fun tablePlan(b: OcrBlock): Triple<List<Box>, List<Draw>, List<OcrLine>>? {
        val t = b.table ?: return null
        val o = b.originalTable ?: return null
        // 1) vị trí + dòng gốc của từng ô gốc (bản cũ chưa lưu vị trí ô → suy ra từ các dòng OCR)
        val used = BooleanArray(b.lines.size)
        data class Orig(val cell: OcrCell, val box: Box?, val lines: List<OcrLine>)
        val origs = o.cells.sortedWith(compareBy({ it.row }, { it.col })).map { c ->
            val mine = mutableListOf<OcrLine>()
            var rest = c.text
            for (i in b.lines.indices) {
                val lt = b.lines[i].text.trim()
                if (used[i] || lt.isEmpty()) continue
                val at = rest.indexOf(lt)
                if (at >= 0) { used[i] = true; mine += b.lines[i]; rest = rest.removeRange(at, at + lt.length) }
                if (rest.isBlank()) break
            }
            Orig(c, c.box ?: mine.takeIf { it.isNotEmpty() }?.let { l -> Box.unionOf(l.map { it.box }) }, mine)
        }
        val sameShape = t.rows == o.rows && t.cols == o.cols
        fun match(c: OcrCell): Orig? =
            (c.box?.let { bx -> origs.firstOrNull { it.box == bx } }) ?: if (sameShape && c.box == null) origs.firstOrNull { it.cell.row == c.row && it.cell.col == c.col } else null

        val pairs = t.cells.map { it to match(it) }
        // 2) khung hàng/cột theo các ô hiện có vị trí
        val located = pairs.mapNotNull { (c, m) -> m?.box?.let { c to it } }
        val rowTop = IntArray(t.rows) { Int.MAX_VALUE }; val rowBottom = IntArray(t.rows) { Int.MIN_VALUE }
        val colLeft = IntArray(t.cols) { Int.MAX_VALUE }; val colRight = IntArray(t.cols) { Int.MIN_VALUE }
        for ((c, bx) in located) {
            if (c.rowSpan == 1 && c.row in 0 until t.rows) { rowTop[c.row] = min(rowTop[c.row], bx.top); rowBottom[c.row] = max(rowBottom[c.row], bx.bottom) }
            if (c.colSpan == 1 && c.col in 0 until t.cols) { colLeft[c.col] = min(colLeft[c.col], bx.left); colRight[c.col] = max(colRight[c.col], bx.right) }
        }
        val gap = max(4, b.box.width / 80)
        fun right(col: Int): Int? {
            val next = (col + 1 until t.cols).firstOrNull { colLeft[it] != Int.MAX_VALUE }?.let { colLeft[it] - gap }
            return next ?: if (colRight[col] != Int.MIN_VALUE) max(colRight[col], b.box.right) else null
        }
        val size = run {
            val hs = b.lines.map { it.box.height }.filter { it > 0 }.sorted()
            (if (hs.isNotEmpty()) hs[hs.size / 2] else b.box.height / max(1, t.rows)) * 0.82f
        }
        val cover = mutableListOf<Box>()
        val draws = mutableListOf<Draw>()
        val keep = mutableListOf<OcrLine>()
        for ((c, m) in pairs) {
            val changed = m == null || m.cell.text != c.text || m.cell.colSpan != c.colSpan || m.cell.rowSpan != c.rowSpan
            if (!changed) { keep += m!!.lines; continue }
            m?.box?.let { cover += it }
            if (c.text.isBlank()) continue
            val r0 = c.row; val r1 = (c.row + c.rowSpan - 1).coerceAtMost(t.rows - 1)
            val c0 = c.col; val c1 = (c.col + c.colSpan - 1).coerceAtMost(t.cols - 1)
            val top = rowTop.getOrNull(r0)?.takeIf { it != Int.MAX_VALUE }
            val bottom = rowBottom.getOrNull(r1)?.takeIf { it != Int.MIN_VALUE }
            val left = colLeft.getOrNull(c0)?.takeIf { it != Int.MAX_VALUE }
            val rgt = if (c1 in 0 until t.cols) right(c1) else null
            var area = if (top != null && bottom != null && left != null && rgt != null && rgt > left && bottom > top) Box(left, top, rgt, bottom) else null
            m?.box?.let { area = area?.union(it) ?: it }
            val a = area ?: continue
            draws += Draw("${b.id}:${c.row}:${c.col}", a, c.text.trim(), false, Align.LEFT, size, m?.box?.takeIf { m.cell.text.isNotBlank() } ?: b.box)
        }
        // ô gốc không còn (xoá hàng/cột, gộp ô) → xoá chữ trên ảnh
        val matched = pairs.mapNotNull { it.second }.toSet()
        origs.filter { it !in matched && it.box != null && it.cell.text.isNotBlank() }.forEach { cover += it.box!! }
        return Triple(cover, draws, keep)
    }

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
