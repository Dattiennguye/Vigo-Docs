package com.vigo.docs.domain.convert

import com.vigo.docs.domain.model.DocCategory
import com.vigo.docs.domain.model.DocFormat
import com.vigo.docs.domain.ocr.JobStatus
import kotlinx.coroutines.flow.StateFlow

/** Các kiểu chuyển đổi được hỗ trợ — chỉ liệt kê những gì đã làm được thật. */
enum class ConversionType(
    val inputs: Set<DocFormat>,
    val outputExt: String,
    val outputMime: String,
    /** Gộp mọi tệp vào thành một tệp ra */
    val combinesInputs: Boolean = false,
    /** Có thể làm thay đổi bố cục → hiển thị cảnh báo */
    val layoutRisk: Boolean = false,
) {
    IMAGES_TO_PDF(IMAGES, "pdf", "application/pdf", combinesInputs = true),
    MERGE_PDF(setOf(DocFormat.PDF), "pdf", "application/pdf", combinesInputs = true),
    PDF_TO_JPG(setOf(DocFormat.PDF), "jpg", "image/jpeg"),
    PDF_TO_PNG(setOf(DocFormat.PDF), "png", "image/png"),
    PDF_TO_DOCX(setOf(DocFormat.PDF), "docx", "application/vnd.openxmlformats-officedocument.wordprocessingml.document", layoutRisk = true),
    PDF_TO_XLSX(setOf(DocFormat.PDF), "xlsx", "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet", layoutRisk = true),
    PDF_TO_TXT(setOf(DocFormat.PDF), "txt", "text/plain", layoutRisk = true),
    DOCX_TO_PDF(setOf(DocFormat.DOCX), "pdf", "application/pdf", layoutRisk = true),
    DOCX_TO_TXT(setOf(DocFormat.DOCX), "txt", "text/plain", layoutRisk = true),
    DOCX_TO_HTML(setOf(DocFormat.DOCX), "html", "text/html", layoutRisk = true),
    XLSX_TO_PDF(setOf(DocFormat.XLSX, DocFormat.CSV), "pdf", "application/pdf", layoutRisk = true),
    XLSX_TO_CSV(setOf(DocFormat.XLSX), "csv", "text/csv"),
    CSV_TO_XLSX(setOf(DocFormat.CSV), "xlsx", "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"),
    PPTX_TO_PDF(setOf(DocFormat.PPTX), "pdf", "application/pdf", layoutRisk = true),
    TXT_TO_PDF(setOf(DocFormat.TXT), "pdf", "application/pdf");

    fun accepts(f: DocFormat) = f in inputs
}

private val IMAGES = DocFormat.entries.filter { it.category == DocCategory.IMAGE && it != DocFormat.TIFF && it != DocFormat.GIF }.toSet()

enum class ImagePageSize { FIT, A4 }

data class ConvertOptions(
    val dpi: Int = 150,
    val pageSize: ImagePageSize = ImagePageSize.A4,
    /** Ảnh → PDF: gộp tất cả ảnh vào một PDF (true) hay mỗi ảnh một PDF */
    val combine: Boolean = true,
    /** Khoảng trang kiểu "1-3,5" (rỗng = tất cả) */
    val pageRange: String = "",
    /** PDF → ảnh nhiều trang: đóng gói ZIP (khi lưu trong ứng dụng) */
    val zipImages: Boolean = true,
)

data class ConvertInput(val documentId: Long?, val uri: String, val name: String, val format: DocFormat)

data class ConvertRequest(
    val type: ConversionType,
    val inputs: List<ConvertInput>,
    val outputName: String,
    val options: ConvertOptions = ConvertOptions(),
    /** Thư mục do người dùng chọn (SAF tree). null → lưu trong VIGO Docs */
    val targetTreeUri: String? = null,
)

data class ConvertJob(
    val id: String,
    val title: String,
    val total: Int,
    val done: Int,
    val status: JobStatus,
    val outputs: List<Long> = emptyList(),
    val error: String? = null,
) {
    val progress: Float get() = if (total <= 0) 0f else done.toFloat() / total
}

interface ConvertJobs {
    val jobs: StateFlow<Map<String, ConvertJob>>
    fun start(request: ConvertRequest): String
    fun cancel(id: String)
    fun dismiss(id: String)
}

/** Các kiểu chuyển đổi có thể áp dụng cho một định dạng đầu vào. */
fun conversionsFor(format: DocFormat): List<ConversionType> = ConversionType.entries.filter { it.accepts(format) }
