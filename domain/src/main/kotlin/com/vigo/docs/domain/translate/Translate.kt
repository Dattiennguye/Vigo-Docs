package com.vigo.docs.domain.translate

import com.vigo.docs.domain.ocr.JobStatus
import kotlinx.coroutines.flow.StateFlow

/** Lỗi: chưa có gói ngôn ngữ trên máy. */
class ModelMissingException(val languages: List<String>) : Exception("missing models: $languages")

/** Không nhận ra ngôn ngữ nguồn (văn bản quá ngắn / hỗn hợp). */
class LanguageUnknownException : Exception("language unknown")

/** Engine dịch trên thiết bị. Mã ngôn ngữ dạng BCP-47 ngắn ("vi", "en", "zh", "ja"…). */
interface TranslationEngine {
    /** Ngôn ngữ hỗ trợ (đã sắp xếp). */
    val languages: List<String>

    /** Ngôn ngữ trung gian luôn có sẵn (tiếng Anh). */
    val builtIn: String

    /** @return mã ngôn ngữ hỗ trợ hoặc null nếu không nhận ra. */
    suspend fun detect(text: String): String?
    suspend fun downloaded(): Set<String>
    suspend fun download(language: String, wifiOnly: Boolean)
    suspend fun delete(language: String)

    /**
     * Dịch văn bản, giữ nguyên xuống dòng. Tự chia đoạn dài.
     * @throws ModelMissingException nếu chưa tải gói ngôn ngữ cần thiết
     */
    suspend fun translate(text: String, from: String, to: String): String
}

enum class TranslateOutput(val ext: String, val mime: String) {
    DOCX("docx", "application/vnd.openxmlformats-officedocument.wordprocessingml.document"),
    PDF("pdf", "application/pdf"),
    TXT("txt", "text/plain"),
    XLSX("xlsx", "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"),
}

sealed interface TranslateSource {
    data class LibraryDocument(val documentId: Long) : TranslateSource
    data class OcrResult(val ocrId: Long) : TranslateSource
    data class PlainText(val text: String) : TranslateSource
}

data class TranslateRequest(
    val source: TranslateSource,
    /** null = tự nhận diện */
    val from: String?,
    val to: String,
    val output: TranslateOutput,
    val name: String,
    /** Song ngữ: mỗi đoạn gốc kèm bản dịch ngay bên dưới */
    val bilingual: Boolean = false,
    /** Khoảng trang (PDF) "1-3,5" — rỗng = tất cả */
    val pageRange: String = "",
)

data class TranslateJob(
    val id: String,
    val title: String,
    val total: Int,
    val done: Int,
    val status: JobStatus,
    val outputId: Long? = null,
    val error: String? = null,
    val detected: String? = null,
) {
    val progress: Float get() = if (total <= 0) 0f else done.toFloat() / total
}

interface TranslateJobs {
    val jobs: StateFlow<Map<String, TranslateJob>>
    fun start(request: TranslateRequest): String
    fun cancel(id: String)
    fun dismiss(id: String)
}

/** Chia văn bản dài thành các phần ≤ [max] ký tự, ưu tiên cắt ở cuối câu. Thuần, kiểm thử được. */
object TextChunker {
    fun chunks(text: String, max: Int = 800): List<String> {
        if (text.length <= max) return listOf(text)
        val out = mutableListOf<String>()
        var rest = text
        while (rest.length > max) {
            val window = rest.substring(0, max)
            val cut = listOf(". ", "? ", "! ", "。", "; ", ", ", " ").firstNotNullOfOrNull { sep ->
                window.lastIndexOf(sep).takeIf { it > max / 3 }?.let { it + sep.length }
            } ?: max
            out += rest.substring(0, cut)
            rest = rest.substring(cut)
        }
        if (rest.isNotEmpty()) out += rest
        return out
    }
}
