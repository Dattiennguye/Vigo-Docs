package com.vigo.docs.domain.ocr

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.StateFlow

interface OcrRepository {
    fun observeAll(): Flow<List<OcrSummary>>
    suspend fun load(id: Long): OcrDocument?
    /** Lưu (tạo mới nếu id = 0). @return id */
    suspend fun save(doc: OcrDocument): Long
    suspend fun delete(id: Long)
}

/** Nguồn đầu vào cho một tác vụ OCR. */
sealed interface OcrSource {
    /** Ảnh (content:// hoặc file://) — từ thư viện ảnh hoặc máy quét. */
    data class Images(val uris: List<String>, val title: String) : OcrSource
    /** Tài liệu trong thư viện (PDF hoặc ảnh). [pages] = null: tất cả trang. */
    data class LibraryDocument(val documentId: Long, val pages: List<Int>? = null) : OcrSource
    /** Thêm trang vào kết quả OCR đã có. */
    data class AppendImages(val ocrId: Long, val uris: List<String>) : OcrSource
}

enum class JobStatus { QUEUED, RUNNING, DONE, FAILED, CANCELLED }

data class OcrJob(
    val id: String,
    val title: String,
    val totalPages: Int,
    val donePages: Int,
    val status: JobStatus,
    val resultId: Long? = null,
    val error: String? = null,
) {
    val progress: Float get() = if (totalPages <= 0) 0f else donePages.toFloat() / totalPages
}

interface OcrJobs {
    val jobs: StateFlow<Map<String, OcrJob>>
    fun start(source: OcrSource, language: OcrLanguage, clean: Boolean): String
    fun cancel(jobId: String)
    fun dismiss(jobId: String)
}

data class ExportRequest(
    val ocrId: Long,
    val format: ExportFormat,
    val fileName: String,
    /** URI đích do người dùng chọn (SAF). null → lưu trong "Tệp đã xuất" của ứng dụng. */
    val targetUri: String? = null,
)

data class ExportResult(val documentId: Long?, val uri: String, val sizeBytes: Long)

interface OcrExporter {
    /** Ước lượng dung lượng tệp xuất (byte), null nếu không tính được. */
    suspend fun estimateSize(ocrId: Long, format: ExportFormat): Long?
    suspend fun export(request: ExportRequest): ExportResult
}

/** Chế độ quét: quyết định số trang tối đa và cách xử lý ảnh sau khi quét. */
enum class ScanMode(val clean: Boolean, val pageLimit: Int) {
    COLOR(clean = false, pageLimit = 50),
    BW_TEXT(clean = true, pageLimit = 50),
    RECEIPT(clean = true, pageLimit = 10),
    ID_CARD(clean = false, pageLimit = 2),
    BOOK(clean = false, pageLimit = 100),
    CONTRACT(clean = true, pageLimit = 100),
}

interface ScanRepository {
    /**
     * Lưu bản quét thành PDF trong thư viện ("Tài liệu đã quét").
     * Chế độ cần làm sạch → dựng lại PDF từ ảnh đã xử lý; ngược lại dùng PDF của máy quét.
     * @return id tài liệu
     */
    suspend fun saveScan(pageUris: List<String>, scannerPdfUri: String?, mode: ScanMode, name: String): Long
}
