package com.vigo.docs.services.pdf

import android.graphics.Bitmap
import android.graphics.Color
import android.graphics.pdf.PdfRenderer
import android.os.ParcelFileDescriptor
import com.tom_roush.pdfbox.pdmodel.PDDocument
import com.tom_roush.pdfbox.text.PDFTextStripper
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.Closeable
import java.io.File
import java.text.Normalizer

data class PageSize(val widthPt: Int, val heightPt: Int) {
    val aspect: Float get() = if (widthPt == 0) 1.414f else heightPt.toFloat() / widthPt
}

data class SearchHit(val pageIndex: Int, val count: Int, val snippet: String)

/**
 * Một tài liệu PDF đang mở. PdfRenderer chỉ cho mở một trang tại một thời điểm,
 * nên mọi lần render đi qua [renderLock].
 */
class PdfSession internal constructor(
    private val renderer: PdfRenderer,
    private val pfd: ParcelFileDescriptor,
    private val openForText: () -> PDDocument,
    private val tempFiles: List<File>,
) : Closeable {

    private val renderLock = Mutex()
    private val textLock = Mutex()
    private var textDoc: PDDocument? = null
    private val textCache = HashMap<Int, String>()
    @Volatile private var closed = false

    val pageCount: Int = renderer.pageCount

    val pageSizes: List<PageSize> = List(pageCount) { i ->
        val p = renderer.openPage(i)
        try { PageSize(p.width, p.height) } finally { p.close() }
    }

    suspend fun render(index: Int, widthPx: Int): Bitmap = renderLock.withLock {
        withContext(Dispatchers.IO) {
            check(!closed) { "session closed" }
            val page = renderer.openPage(index)
            try {
                var w = widthPx.coerceIn(64, MAX_WIDTH_PX)
                var h = (w.toFloat() * page.height / page.width.coerceAtLeast(1)).toInt().coerceAtLeast(1)
                // Giới hạn tổng số điểm ảnh để không tràn RAM với trang rất dài.
                if (w.toLong() * h > MAX_PIXELS) {
                    val k = kotlin.math.sqrt(MAX_PIXELS.toDouble() / (w.toLong() * h))
                    w = (w * k).toInt().coerceAtLeast(1); h = (h * k).toInt().coerceAtLeast(1)
                }
                val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
                bmp.eraseColor(Color.WHITE)
                page.render(bmp, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                bmp
            } finally {
                page.close()
            }
        }
    }

    /** Văn bản của một trang (lớp chữ thật). Rỗng nếu là trang scan. */
    suspend fun pageText(index: Int): String = textLock.withLock {
        withContext(Dispatchers.IO) {
            check(!closed) { "session closed" }
            textCache[index]?.let { return@withContext it }
            val doc = textDoc ?: openForText().also { textDoc = it }
            val stripper = PDFTextStripper().apply {
                sortByPosition = true
                startPage = index + 1
                endPage = index + 1
            }
            val text = stripper.getText(doc).orEmpty()
            if (textCache.size > 64) textCache.clear()
            textCache[index] = text
            text
        }
    }

    /** Các đoạn văn của một trang (theo phát hiện đoạn của PdfBox). */
    suspend fun pageParagraphs(index: Int): List<String> = textLock.withLock {
        withContext(Dispatchers.IO) {
            check(!closed) { "session closed" }
            val doc = textDoc ?: openForText().also { textDoc = it }
            val stripper = PDFTextStripper().apply {
                sortByPosition = true
                startPage = index + 1
                endPage = index + 1
                paragraphStart = ""
                paragraphEnd = "\u2029"
            }
            stripper.getText(doc).orEmpty().split('\u2029').map { it.trim() }.filter { it.isNotEmpty() }
        }
    }

    /** Lấy mẫu tối đa 5 trang để phân biệt PDF chữ / scan / hỗn hợp. */
    suspend fun detectKind(): PdfContentKind {
        if (pageCount == 0) return PdfContentKind.UNKNOWN
        val sample = (0 until pageCount).let { all ->
            if (pageCount <= 5) all.toList() else listOf(0, 1, pageCount / 2, pageCount - 2, pageCount - 1).distinct()
        }
        var withText = 0
        for (i in sample) {
            val chars = try { pageText(i).count { !it.isWhitespace() } } catch (e: Exception) { return PdfContentKind.UNKNOWN }
            if (chars >= MIN_TEXT_CHARS) withText++
        }
        return when (withText) {
            sample.size -> PdfContentKind.TEXT
            0 -> PdfContentKind.SCANNED
            else -> PdfContentKind.MIXED
        }
    }

    /** Tìm kiếm không phân biệt hoa thường và dấu tiếng Việt ("hop dong" khớp "hợp đồng"). */
    fun search(query: String): Flow<SearchHit> = flow {
        val q = fold(query.trim())
        if (q.isEmpty()) return@flow
        for (i in 0 until pageCount) {
            val text = pageText(i)
            if (text.isEmpty()) continue
            val folded = fold(text)
            var count = 0
            var first = -1
            var from = 0
            while (true) {
                val idx = folded.indexOf(q, from)
                if (idx < 0) break
                if (first < 0) first = idx
                count++
                from = idx + q.length
            }
            if (count > 0) {
                val start = (first - 40).coerceAtLeast(0)
                val end = (first + q.length + 60).coerceAtMost(text.length)
                val snippet = text.substring(start, end).replace(Regex("\\s+"), " ").trim()
                emit(SearchHit(i, count, (if (start > 0) "…" else "") + snippet + (if (end < text.length) "…" else "")))
            }
        }
    }.flowOn(Dispatchers.IO)

    /**
     * Đóng an toàn: chờ lượt render / đọc chữ đang chạy kết thúc rồi mới giải phóng
     * PdfRenderer (đóng giữa chừng có thể làm crash tầng native).
     */
    override fun close() {
        if (closed) return
        closed = true
        CoroutineScope(Dispatchers.IO).launch {
            renderLock.withLock { textLock.withLock { release() } }
        }
    }

    private fun release() {
        try { renderer.close() } catch (_: Exception) {}
        try { pfd.close() } catch (_: Exception) {}
        try { textDoc?.close() } catch (_: Exception) {}
        tempFiles.forEach { it.delete() }
    }

    companion object {
        const val MAX_WIDTH_PX = 2400
        private const val MAX_PIXELS = 2400L * 3400L
        private const val MIN_TEXT_CHARS = 15

        /** Bỏ dấu, chữ thường; giữ nguyên độ dài để vị trí khớp với văn bản gốc. */
        fun fold(s: String): String {
            val sb = StringBuilder(s.length)
            for (c in s) {
                val base = when (c) {
                    'đ', 'Đ' -> 'd'
                    else -> Normalizer.normalize(c.toString(), Normalizer.Form.NFD).firstOrNull() ?: c
                }
                sb.append(base.lowercaseChar())
            }
            return sb.toString()
        }
    }
}
