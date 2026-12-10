package com.vigo.docs.domain.ocr

import kotlinx.serialization.Serializable

/**
 * Mô hình tài liệu trung gian (VIGO Document Model) — lưu tách biệt với tệp gốc.
 * Tọa độ tính theo pixel của ảnh trang ([OcrPage.width] × [OcrPage.height]).
 */
@Serializable
data class Box(val left: Int, val top: Int, val right: Int, val bottom: Int) {
    val width: Int get() = right - left
    val height: Int get() = bottom - top
    val centerX: Int get() = (left + right) / 2
    val centerY: Int get() = (top + bottom) / 2
    fun union(o: Box) = Box(minOf(left, o.left), minOf(top, o.top), maxOf(right, o.right), maxOf(bottom, o.bottom))
    fun contains(x: Float, y: Float) = x >= left && x <= right && y >= top && y <= bottom

    companion object {
        fun unionOf(boxes: List<Box>): Box = boxes.reduce { a, b -> a.union(b) }
    }
}

@Serializable
data class OcrWord(val text: String, val box: Box, val confidence: Float = 1f)

@Serializable
data class OcrLine(val text: String, val box: Box, val confidence: Float = 1f, val words: List<OcrWord> = emptyList())

@Serializable
enum class BlockType { PARAGRAPH, HEADING, LIST_ITEM, TABLE, HEADER, FOOTER, PAGE_NUMBER }

@Serializable
enum class Align { LEFT, CENTER, RIGHT, JUSTIFY }

@Serializable
data class BlockStyle(
    val fontSizePt: Float = 11f,
    val bold: Boolean = false,
    val italic: Boolean = false,
    val align: Align = Align.LEFT,
    /** Kiểu chữ người dùng chọn */
    val font: com.vigo.docs.domain.model.TextFont = com.vigo.docs.domain.model.TextFont.SANS,
    /** Phóng to/thu nhỏ so với cỡ chữ nhận dạng được (1 = giữ nguyên) */
    val sizeScale: Float = 1f,
    /** Người dùng đã đổi định dạng → vẽ lại khối trên ảnh/PDF dù chữ không đổi */
    val customized: Boolean = false,
) {
    val effectiveSizePt: Float get() = fontSizePt * sizeScale
}

@Serializable
data class OcrCell(
    val row: Int,
    val col: Int,
    val text: String,
    val rowSpan: Int = 1,
    val colSpan: Int = 1,
    /** Vị trí ô trên ảnh gốc (null với ô người dùng thêm mới). */
    val box: Box? = null,
)

@Serializable
data class OcrTable(val rows: Int, val cols: Int, val cells: List<OcrCell>) {
    fun cell(r: Int, c: Int): OcrCell? = cells.firstOrNull { it.row == r && it.col == c }
    fun text(r: Int, c: Int): String = cell(r, c)?.text.orEmpty()
}

@Serializable
data class OcrBlock(
    val id: String,
    val type: BlockType,
    val box: Box,
    /** Nội dung hiện tại (người dùng có thể sửa). */
    val text: String,
    /** Nội dung OCR ban đầu — để đối chiếu trước/sau khi sửa. */
    val originalText: String,
    val lines: List<OcrLine> = emptyList(),
    val table: OcrTable? = null,
    val originalTable: OcrTable? = null,
    val confidence: Float = 1f,
    val style: BlockStyle = BlockStyle(),
) {
    val edited: Boolean get() = text != originalText || table != originalTable
}

@Serializable
data class OcrPage(
    val id: String,
    /** Đường dẫn ảnh trang trong bộ nhớ riêng của ứng dụng. */
    val imagePath: String,
    val width: Int,
    val height: Int,
    val blocks: List<OcrBlock>,
    /** Ảnh đã làm sạch (chế độ "Tài liệu sạch"), nếu có. */
    val cleanImagePath: String? = null,
    /** Vùng chữ gốc của các khối đã xoá — được tô màu nền khi hiển thị/xuất PDF. */
    val erased: List<Box> = emptyList(),
)

@Serializable
data class OcrDocument(
    val schemaVersion: Int = 1,
    val id: Long = 0,
    val title: String,
    val sourceDocumentId: Long? = null,
    val language: OcrLanguage = OcrLanguage.LATIN,
    val engine: String = "mlkit-v2",
    val pages: List<OcrPage>,
    val createdAt: Long,
    val updatedAt: Long,
) {
    val averageConfidence: Float
        get() {
            val words = pages.flatMap { p -> p.blocks.flatMap { b -> b.lines.flatMap { it.words } } }
            return if (words.isEmpty()) 1f else words.map { it.confidence }.average().toFloat()
        }

    fun lowConfidenceWordCount(threshold: Float = LOW_CONFIDENCE): Int =
        pages.sumOf { p -> p.blocks.filter { !it.edited }.sumOf { b -> b.lines.sumOf { l -> l.words.count { it.confidence < threshold } } } }

    fun plainText(): String = pages.joinToString("\n\n") { p -> p.blocks.joinToString("\n\n") { it.plainText() } }.trim()

    companion object {
        const val LOW_CONFIDENCE = 0.6f
    }
}

fun OcrBlock.plainText(): String = if (type == BlockType.TABLE && table != null) {
    (0 until table.rows).joinToString("\n") { r -> (0 until table.cols).joinToString("\t") { c -> table.text(r, c) } }
} else text

@Serializable
enum class OcrLanguage { LATIN, CHINESE, JAPANESE, KOREAN }

@Serializable
enum class ExportFormat(val extension: String, val mime: String) {
    TXT("txt", "text/plain"),
    DOCX("docx", "application/vnd.openxmlformats-officedocument.wordprocessingml.document"),
    PDF_SEARCHABLE("pdf", "application/pdf"),
    PDF_CLEAN("pdf", "application/pdf"),
    XLSX("xlsx", "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"),
}

/** Tóm tắt cho danh sách "Kết quả OCR". */
data class OcrSummary(
    val id: Long,
    val title: String,
    val pageCount: Int,
    val sourceDocumentId: Long?,
    val confidence: Float,
    val thumbnailPath: String?,
    val updatedAt: Long,
)
