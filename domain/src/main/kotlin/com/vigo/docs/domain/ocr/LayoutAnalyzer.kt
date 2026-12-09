package com.vigo.docs.domain.ocr

import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min

/** Khối thô từ engine OCR (chưa phân tích bố cục). */
data class RawBlock(val box: Box, val lines: List<OcrLine>)

/**
 * Dựng lại cấu trúc trang từ kết quả OCR thô:
 * bảng (theo hàng/cột thẳng hàng), thứ tự đọc (1 hoặc 2 cột), tiêu đề, header/footer, số trang,
 * căn lề và cỡ chữ ước lượng. Thuần Kotlin để kiểm thử được.
 */
object LayoutAnalyzer {

    fun analyze(pageWidth: Int, pageHeight: Int, raw: List<RawBlock>, idPrefix: String): List<OcrBlock> {
        val nonEmpty = raw.filter { b -> b.lines.any { it.text.isNotBlank() } }
        if (nonEmpty.isEmpty()) return emptyList()

        val allLines = nonEmpty.flatMap { it.lines }
        val medianLineH = allLines.map { it.box.height }.sorted().let { it[it.size / 2] }.coerceAtLeast(1)
        // Giả định khổ A4: suy ra DPI từ chiều rộng ảnh để ước lượng cỡ chữ (pt).
        val dpi = pageWidth / 8.27f

        // 1) Bảng
        val tables = TableDetector.detect(allLines, pageWidth, medianLineH)
        val tableLines: MutableSet<OcrLine> = java.util.Collections.newSetFromMap(java.util.IdentityHashMap())
        tables.forEach { tableLines.addAll(it.lines) }

        var counter = 0
        fun nextId() = "$idPrefix-${counter++}"

        val blocks = mutableListOf<OcrBlock>()
        for (t in tables) {
            val text = (0 until t.table.rows).joinToString("\n") { r -> (0 until t.table.cols).joinToString("\t") { c -> t.table.text(r, c) } }
            blocks += OcrBlock(
                id = nextId(), type = BlockType.TABLE, box = t.box, text = text, originalText = text,
                lines = t.lines, table = t.table, originalTable = t.table,
                confidence = t.lines.map { it.confidence }.average().toFloat(),
                style = BlockStyle(fontSizePt = fontSize(medianLineH, dpi)),
            )
        }

        // 2) Khối văn bản còn lại
        for (rb in nonEmpty) {
            val lines = rb.lines.filter { it !in tableLines && it.text.isNotBlank() }
            if (lines.isEmpty()) continue
            val box = Box.unionOf(lines.map { it.box })
            val text = lines.joinToString("\n") { it.text }
            val avgH = lines.map { it.box.height }.average().toFloat()
            val type = classify(text, box, avgH, medianLineH, pageWidth, pageHeight, lines.size)
            val size = fontSize(avgH.toInt(), dpi)
            blocks += OcrBlock(
                id = nextId(), type = type, box = box, text = text, originalText = text, lines = lines,
                confidence = lines.map { it.confidence }.average().toFloat(),
                style = BlockStyle(
                    fontSizePt = size,
                    bold = type == BlockType.HEADING,
                    align = alignment(box, pageWidth, lines),
                ),
            )
        }
        return readingOrder(blocks, pageWidth)
    }

    private fun fontSize(lineHeightPx: Int, dpi: Float): Float {
        // chiều cao dòng ≈ 1.2 × cỡ chữ
        val pt = lineHeightPx / dpi * 72f / 1.2f
        return (Math.round(pt * 2) / 2f).coerceIn(6f, 48f)
    }

    private fun classify(text: String, box: Box, avgH: Float, medianH: Int, w: Int, h: Int, lineCount: Int): BlockType {
        val t = text.trim()
        val nearTop = box.bottom < h * 0.07f
        val nearBottom = box.top > h * 0.93f
        if ((nearTop || nearBottom) && t.length <= 12 && t.matches(Regex("""^[\-–—\s]*(trang|page)?\s*\d{1,4}(\s*/\s*\d{1,4})?[\-–—\s]*$""", RegexOption.IGNORE_CASE))) {
            return BlockType.PAGE_NUMBER
        }
        if (nearTop && lineCount <= 2 && t.length < 90) return BlockType.HEADER
        if (nearBottom && lineCount <= 2 && t.length < 120) return BlockType.FOOTER
        if (lineCount <= 3 && avgH >= medianH * 1.35f && t.length < 160) return BlockType.HEADING
        if (Regex("""^(\d{1,3}[.)]|[a-zđ][.)]|[•\-–*+▪●○])\s+""", RegexOption.IGNORE_CASE).containsMatchIn(t) && lineCount <= 4) return BlockType.LIST_ITEM
        return BlockType.PARAGRAPH
    }

    private fun alignment(box: Box, pageWidth: Int, lines: List<OcrLine>): Align {
        val center = pageWidth / 2f
        val centered = abs(box.centerX - center) < pageWidth * 0.05f && box.width < pageWidth * 0.75f
        if (centered) return Align.CENTER
        if (lines.size >= 2) {
            val lefts = lines.map { it.box.left }
            val rights = lines.dropLast(1).map { it.box.right }
            val leftSpread = lefts.max() - lefts.min()
            val rightSpread = if (rights.isEmpty()) Int.MAX_VALUE else rights.max() - rights.min()
            if (leftSpread > pageWidth * 0.08f && rightSpread < pageWidth * 0.02f) return Align.RIGHT
            if (leftSpread < pageWidth * 0.02f && rightSpread < pageWidth * 0.015f && lines.size >= 3) return Align.JUSTIFY
        } else if (box.left > pageWidth * 0.55f) {
            return Align.RIGHT
        }
        return Align.LEFT
    }

    /**
     * Thứ tự đọc: header → nội dung → footer. Nội dung chia thành các dải theo khối "trải rộng";
     * trong mỗi dải, nếu có hai cột thì đọc hết cột trái rồi mới sang cột phải.
     */
    fun readingOrder(blocks: List<OcrBlock>, pageWidth: Int): List<OcrBlock> {
        val headers = blocks.filter { it.type == BlockType.HEADER }.sortedBy { it.box.top }
        val footers = blocks.filter { it.type == BlockType.FOOTER || it.type == BlockType.PAGE_NUMBER }.sortedBy { it.box.top }
        val body = blocks.filter { it !in headers && it !in footers }.sortedBy { it.box.top }

        val mid = pageWidth / 2f
        fun column(b: OcrBlock): Int = when {
            b.box.right < mid + pageWidth * 0.05f -> 0
            b.box.left > mid - pageWidth * 0.05f -> 1
            else -> -1
        }
        val twoColumn = body.count { column(it) == 0 } >= 2 && body.count { column(it) == 1 } >= 2

        val ordered = mutableListOf<OcrBlock>()
        if (!twoColumn) {
            // các khối cùng hàng (đỉnh gần nhau) đọc từ trái sang phải
            var row = mutableListOf<OcrBlock>()
            for (b in body) {
                val first = row.firstOrNull()
                if (first != null && abs(b.box.top - first.box.top) > min(first.box.height, b.box.height) / 2) {
                    ordered += row.sortedBy { it.box.left }; row = mutableListOf()
                }
                row += b
            }
            ordered += row.sortedBy { it.box.left }
        } else {
            var segment = mutableListOf<OcrBlock>()
            fun flush() {
                ordered += segment.filter { column(it) == 0 }.sortedBy { it.box.top }
                ordered += segment.filter { column(it) == 1 }.sortedBy { it.box.top }
                segment = mutableListOf()
            }
            for (b in body) {
                if (column(b) == -1) {
                    flush(); ordered += b
                } else segment += b
            }
            flush()
        }
        return headers + ordered + footers
    }
}

/** Nhận diện bảng từ các dòng thẳng hàng theo hàng và cột. */
object TableDetector {

    data class Detected(val table: OcrTable, val box: Box, val lines: List<OcrLine>)

    fun detect(lines: List<OcrLine>, pageWidth: Int, medianLineH: Int): List<Detected> {
        if (lines.size < 6) return emptyList()
        // Gom dòng thành hàng theo trục dọc
        val rows = mutableListOf<MutableList<OcrLine>>()
        for (l in lines.sortedBy { it.box.centerY }) {
            val row = rows.lastOrNull()
            if (row != null && overlapsVertically(row, l)) row += l else rows += mutableListOf(l)
        }
        rows.forEach { r -> r.sortBy { it.box.left } }

        val result = mutableListOf<Detected>()
        var i = 0
        while (i < rows.size) {
            if (rows[i].size < 2) { i++; continue }
            var j = i
            while (j + 1 < rows.size && rows[j + 1].size >= 2 &&
                rows[j + 1].minOf { it.box.top } - rows[j].maxOf { it.box.bottom } < medianLineH * 2.5f
            ) j++
            val group = rows.subList(i, j + 1)
            if (group.size >= 3) buildTable(group, pageWidth)?.let { result += it }
            i = j + 1
        }
        return result
    }

    private fun overlapsVertically(row: List<OcrLine>, l: OcrLine): Boolean {
        val top = row.minOf { it.box.top }
        val bottom = row.maxOf { it.box.bottom }
        val overlap = min(bottom, l.box.bottom) - max(top, l.box.top)
        return overlap > 0.5f * min(bottom - top, l.box.height)
    }

    private fun buildTable(group: List<List<OcrLine>>, pageWidth: Int): Detected? {
        val tol = pageWidth * 0.035f
        // Gom vị trí cạnh trái thành các cột
        val clusters = mutableListOf<MutableList<Int>>()
        for (x in group.flatten().map { it.box.left }.sorted()) {
            val c = clusters.lastOrNull()
            if (c != null && x - c.average() < tol) c += x else clusters += mutableListOf(x)
        }
        // Giữ các cột xuất hiện ở ≥ 40% số hàng
        val minHits = (group.size * 0.4f).coerceAtLeast(2f)
        val cols = clusters.filter { it.size >= minHits }.map { it.average().toFloat() }
        if (cols.size < 2) return null

        val cells = group.flatten()
        val avgLen = cells.map { it.text.length }.average()
        // Hai cột chữ dài thường là bố cục 2 cột, không phải bảng
        if (cols.size == 2 && avgLen > 28) return null

        val aligned = cells.count { c -> cols.any { abs(it - c.box.left) < tol } }
        if (aligned < cells.size * 0.7f) return null

        val out = mutableListOf<OcrCell>()
        group.forEachIndexed { r, row ->
            val byCol = row.groupBy { line -> cols.indices.minBy { abs(cols[it] - line.box.left) } }
            byCol.forEach { (c, ls) -> out += OcrCell(r, c, ls.joinToString(" ") { it.text }, box = Box.unionOf(ls.map { it.box })) }
        }
        return Detected(OcrTable(group.size, cols.size, out), Box.unionOf(cells.map { it.box }), cells)
    }
}
