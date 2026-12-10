package com.vigo.docs.domain.pdf

/** Bản làm việc của PDF Studio: một bản sao trong bộ nhớ đệm, mỗi thao tác tạo phiên bản mới. */
data class WorkingPdf(
    val sourceDocumentId: Long,
    val name: String,
    val path: String,
    val pageCount: Int,
    val version: Int,
    val encrypted: Boolean = false,
)

/** Toạ độ chuẩn hoá 0..1 theo trang (gốc trên-trái) — độc lập độ phân giải hiển thị. */
data class NRect(val left: Float, val top: Float, val right: Float, val bottom: Float)

data class NPoint(val x: Float, val y: Float)

enum class MarkKind { HIGHLIGHT, UNDERLINE, STRIKE }

/** Nội dung đóng dấu lên trang (được "làm phẳng" vào PDF khi lưu). */
sealed interface Stamp {
    val page: Int
    data class Ink(override val page: Int, val strokes: List<List<NPoint>>, val argb: Int, val widthPt: Float) : Stamp
    data class Mark(override val page: Int, val rect: NRect, val kind: MarkKind, val argb: Int) : Stamp
    data class TextBox(
        override val page: Int, val rect: NRect, val text: String, val sizePt: Float, val argb: Int, val note: Boolean = false,
        val font: com.vigo.docs.domain.model.TextFont = com.vigo.docs.domain.model.TextFont.SANS,
        val bold: Boolean = false,
        val italic: Boolean = false,
        val align: com.vigo.docs.domain.ocr.Align = com.vigo.docs.domain.ocr.Align.LEFT,
    ) : Stamp
    /** Ảnh hoặc chữ ký (PNG trong suốt) */
    data class Picture(override val page: Int, val rect: NRect, val imagePath: String) : Stamp
}

enum class CompressLevel(val quality: Float, val maxSide: Int) {
    LOW(0.85f, 2400), MEDIUM(0.7f, 1800), HIGH(0.5f, 1300)
}

sealed interface PdfOp {
    data class Rotate(val pages: Set<Int>, val degrees: Int) : PdfOp
    data class Delete(val pages: Set<Int>) : PdfOp
    data class Move(val from: Int, val to: Int) : PdfOp
    data class InsertBlank(val after: Int) : PdfOp
    data class InsertImages(val after: Int, val uris: List<String>) : PdfOp
    data class InsertPdf(val after: Int, val uri: String) : PdfOp
    data class Watermark(val text: String, val opacity: Float, val sizePt: Float, val argb: Int) : PdfOp
    data class Compress(val level: CompressLevel) : PdfOp
    data class Stamps(val stamps: List<Stamp>) : PdfOp
}

data class Protection(val userPassword: String, val ownerPassword: String, val allowPrint: Boolean, val allowCopy: Boolean)

interface PdfStudio {
    /** Mở bản làm việc (sao chép bản gốc). PDF có mật khẩu cần [password]. */
    suspend fun open(documentId: Long, password: String?): WorkingPdf
    suspend fun apply(work: WorkingPdf, op: PdfOp): WorkingPdf

    /** Lưu bản làm việc thành tài liệu MỚI (bản gốc giữ nguyên). [protection] để đặt mật khẩu. */
    suspend fun saveAsNew(work: WorkingPdf, name: String, targetUri: String?, protection: Protection? = null): Long

    /** Trích các trang thành PDF mới. */
    suspend fun extract(work: WorkingPdf, pages: List<Int>, name: String): Long

    /** Tách: mỗi nhóm trang thành một PDF. @return id các tài liệu mới */
    suspend fun split(work: WorkingPdf, groups: List<List<Int>>, baseName: String): List<Long>

    /** Gộp nhiều PDF trong thư viện theo thứ tự. */
    suspend fun merge(documentIds: List<Long>, name: String): Long

    /** Gỡ mật khẩu (người dùng biết mật khẩu) → tài liệu mới không mật khẩu. */
    suspend fun unlock(documentId: Long, password: String, name: String): Long

    fun discard(work: WorkingPdf)
}

/** Phân tích chuỗi khoảng trang kiểu "1-3, 5, 8-10" (đánh số từ 1) → chỉ số từ 0. null nếu sai cú pháp. */
object PageRanges {
    fun parse(input: String, pageCount: Int): List<Int>? {
        val out = mutableListOf<Int>()
        val parts = input.split(',', ';').map { it.trim() }.filter { it.isNotEmpty() }
        if (parts.isEmpty()) return null
        for (p in parts) {
            val m = Regex("""^(\d+)\s*[-–]\s*(\d+)$""").matchEntire(p)
            if (m != null) {
                val a = m.groupValues[1].toInt()
                val b = m.groupValues[2].toInt()
                if (a < 1 || b > pageCount || a > b) return null
                out += (a - 1 until b)
            } else {
                val n = p.toIntOrNull() ?: return null
                if (n !in 1..pageCount) return null
                out += n - 1
            }
        }
        return out.distinct()
    }

    /** Chia đều thành các phần mỗi phần [size] trang. */
    fun chunks(pageCount: Int, size: Int): List<List<Int>> = (0 until pageCount).chunked(size.coerceAtLeast(1))

    /** Hiển thị lại danh sách trang dạng gọn "1-3, 5". */
    fun format(pages: List<Int>): String {
        if (pages.isEmpty()) return ""
        val s = pages.sorted().map { it + 1 }
        val out = mutableListOf<String>()
        var start = s[0]
        var prev = s[0]
        for (n in s.drop(1) + Int.MIN_VALUE) {
            if (n == prev + 1) { prev = n; continue }
            out += if (start == prev) "$start" else "$start-$prev"
            start = n; prev = n
        }
        return out.joinToString(", ")
    }
}
