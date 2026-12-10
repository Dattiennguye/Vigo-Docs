package com.vigo.docs.feature.translate

import android.content.Context
import android.net.Uri
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.vigo.docs.domain.model.DocFormat
import com.vigo.docs.domain.model.Document
import com.vigo.docs.domain.model.LibraryFilter
import com.vigo.docs.domain.model.LibraryQuery
import com.vigo.docs.domain.model.ViewerKind
import com.vigo.docs.domain.ocr.LayoutAnalyzer
import com.vigo.docs.domain.ocr.OcrLanguage
import com.vigo.docs.domain.ocr.OcrRepository
import com.vigo.docs.domain.ocr.plainText
import com.vigo.docs.domain.repository.DocumentRepository
import com.vigo.docs.domain.translate.ModelMissingException
import com.vigo.docs.domain.translate.TranslateJob
import com.vigo.docs.domain.translate.TranslateJobs
import com.vigo.docs.domain.translate.TranslateOutput
import com.vigo.docs.domain.translate.TranslateRequest
import com.vigo.docs.domain.translate.TranslateSource
import com.vigo.docs.domain.translate.TranslationEngine
import com.vigo.docs.services.ocr.ImageTools
import com.vigo.docs.services.ocr.OcrEngine
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.Locale
import javax.inject.Inject

const val AUTO = "auto"

/** Tên ngôn ngữ theo ngôn ngữ giao diện hiện tại, VD "vi" → "Tiếng Việt". */
fun languageName(code: String): String {
    if (code == AUTO) return ""
    val name = Locale.forLanguageTag(code).getDisplayName(Locale.getDefault())
    return name.replaceFirstChar { it.titlecase(Locale.getDefault()) }.ifBlank { code }
}

/** Gói ngôn ngữ: dùng chung cho mọi màn hình dịch. */
open class ModelsHolder(private val engine: TranslationEngine, private val scopeProvider: () -> kotlinx.coroutines.CoroutineScope) {
    val languages: List<String> = engine.languages.sortedBy { languageName(it) }
    private val _downloaded = MutableStateFlow<Set<String>>(setOf(engine.builtIn))
    val downloaded: StateFlow<Set<String>> = _downloaded.asStateFlow()
    private val _downloading = MutableStateFlow<Set<String>>(emptySet())
    val downloading: StateFlow<Set<String>> = _downloading.asStateFlow()
    private val _failed = MutableStateFlow<String?>(null)
    val failed: StateFlow<String?> = _failed.asStateFlow()

    fun refresh() = scopeProvider().launch { runCatching { _downloaded.value = engine.downloaded() } }

    fun download(langs: List<String>, wifiOnly: Boolean, then: (() -> Unit)? = null) = scopeProvider().launch {
        _failed.value = null
        _downloading.update { it + langs }
        var ok = true
        for (l in langs) {
            runCatching { engine.download(l, wifiOnly) }.onFailure { ok = false; _failed.value = l }
        }
        _downloading.update { it - langs.toSet() }
        refresh().join()
        if (ok) then?.invoke()
    }

    fun delete(l: String) = scopeProvider().launch { runCatching { engine.delete(l) }; refresh() }
}

data class QuickUi(
    val from: String = AUTO,
    val to: String = Locale.getDefault().language.takeIf { it == "vi" } ?: "vi",
    val input: String = "",
    val output: String = "",
    val detected: String? = null,
    val translating: Boolean = false,
    val missing: List<String> = emptyList(),
    val unknown: Boolean = false,
    /** Văn bản đã ở sẵn ngôn ngữ đích */
    val sameLang: Boolean = false,
    val recognizing: Boolean = false,
)

@HiltViewModel
class QuickTranslateViewModel @Inject constructor(
    savedState: SavedStateHandle,
    @ApplicationContext private val context: Context,
    private val engine: TranslationEngine,
    private val ocr: OcrEngine,
    ocrRepo: OcrRepository,
) : ViewModel() {
    val models = ModelsHolder(engine) { viewModelScope }
    private val _ui = MutableStateFlow(QuickUi(input = savedState.get<String>("text").orEmpty()))
    val ui: StateFlow<QuickUi> = _ui.asStateFlow()
    private var job: Job? = null

    init {
        models.refresh()
        // mở từ kết quả OCR: nạp sẵn nội dung
        savedState.get<String>("ocr")?.toLongOrNull()?.let { id ->
            viewModelScope.launch { ocrRepo.load(id)?.let { setInput(it.plainText()) } }
        }
        if (_ui.value.input.isNotBlank()) schedule()
    }

    fun setInput(t: String) { _ui.update { it.copy(input = t) }; schedule() }
    fun setFrom(l: String) { _ui.update { it.copy(from = l) }; schedule() }
    fun setTo(l: String) { _ui.update { it.copy(to = l) }; schedule() }
    fun swap() {
        val s = _ui.value
        val newFrom = if (s.from == AUTO) (s.detected ?: return) else s.from
        _ui.update { it.copy(from = s.to, to = newFrom, input = s.output.ifBlank { s.input }, output = "") }
        schedule()
    }

    fun schedule(immediate: Boolean = false) {
        job?.cancel()
        job = viewModelScope.launch {
            if (!immediate) delay(500)
            translateNow()
        }
    }

    private suspend fun translateNow() {
        val s = _ui.value
        if (s.input.isBlank()) { _ui.update { it.copy(output = "", detected = null, missing = emptyList(), unknown = false, sameLang = false) }; return }
        _ui.update { it.copy(translating = true, unknown = false) }
        val from = if (s.from == AUTO) engine.detect(s.input) else s.from
        if (from == null) { _ui.update { it.copy(translating = false, unknown = true, detected = null, sameLang = false) }; return }
        if (from == s.to) { _ui.update { it.copy(translating = false, output = "", detected = from, sameLang = true, missing = emptyList()) }; return }
        try {
            val out = engine.translate(s.input, from, s.to)
            _ui.update { it.copy(output = out, detected = from, missing = emptyList(), translating = false, sameLang = false) }
        } catch (e: ModelMissingException) {
            _ui.update { it.copy(missing = e.languages, detected = from, translating = false) }
        } catch (e: Exception) {
            _ui.update { it.copy(translating = false) }
        }
    }

    fun downloadMissing(wifiOnly: Boolean) = models.download(_ui.value.missing, wifiOnly) { schedule(immediate = true) }

    /** Ảnh / ảnh chụp → nhận dạng chữ (OCR trên máy) → đưa vào ô nhập. */
    fun recognizeImage(uri: Uri) = viewModelScope.launch {
        _ui.update { it.copy(recognizing = true) }
        val text = withContext(Dispatchers.Default) {
            runCatching {
                val bmp = ImageTools.decode(context, uri) ?: return@runCatching ""
                try {
                    val blocks = LayoutAnalyzer.analyze(bmp.width, bmp.height, ocr.recognize(bmp, OcrLanguage.LATIN), "q")
                    blocks.joinToString("\n\n") { it.plainText() }
                } finally { bmp.recycle() }
            }.getOrDefault("")
        }
        _ui.update { it.copy(recognizing = false) }
        if (text.isNotBlank()) setInput(text)
    }
}

data class DocUi(
    val document: Document? = null,
    val ocrId: Long? = null,
    val from: String = AUTO,
    val to: String = "vi",
    val output: TranslateOutput = TranslateOutput.DOCX,
    val bilingual: Boolean = false,
    val pageRange: String = "",
    val name: String = "",
    val importing: Boolean = false,
)

@HiltViewModel
class TranslateDocViewModel @Inject constructor(
    savedState: SavedStateHandle,
    private val repo: DocumentRepository,
    private val ocrRepo: OcrRepository,
    private val engine: TranslationEngine,
    private val jobs: TranslateJobs,
) : ViewModel() {
    val models = ModelsHolder(engine) { viewModelScope }
    private val _ui = MutableStateFlow(DocUi())
    val ui: StateFlow<DocUi> = _ui.asStateFlow()

    val candidates: StateFlow<List<Document>> = repo.observeLibrary(LibraryQuery(LibraryFilter.ALL))
        .map { l -> l.filter { supported(it) } }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    init {
        models.refresh()
        savedState.get<String>("doc")?.toLongOrNull()?.takeIf { it > 0 }?.let { id -> viewModelScope.launch { repo.getDocument(id)?.let(::choose) } }
        savedState.get<String>("ocr")?.toLongOrNull()?.takeIf { it > 0 }?.let { id ->
            viewModelScope.launch { ocrRepo.load(id)?.let { o -> _ui.update { it.copy(ocrId = id, document = null, name = o.title + " (bản dịch)") } } }
        }
    }

    fun supported(d: Document) = d.format in setOf(DocFormat.PDF, DocFormat.DOCX, DocFormat.XLSX, DocFormat.CSV, DocFormat.PPTX, DocFormat.TXT, DocFormat.HTML) || d.format.viewer == ViewerKind.IMAGE

    fun choose(d: Document) = _ui.update {
        it.copy(
            document = d, ocrId = null, name = d.name.substringBeforeLast('.') + " (bản dịch)",
            output = when (d.format) { DocFormat.XLSX, DocFormat.CSV -> TranslateOutput.XLSX; DocFormat.PPTX -> TranslateOutput.PDF; else -> TranslateOutput.DOCX },
        )
    }

    fun pickFromLibrary(id: Long) = viewModelScope.launch { repo.getDocument(id)?.let(::choose) }
    fun importFromDevice(uri: Uri) = viewModelScope.launch {
        _ui.update { it.copy(importing = true) }
        val r = repo.importUris(listOf(uri.toString()))
        _ui.update { it.copy(importing = false) }
        r.documentIds.firstOrNull()?.let { repo.getDocument(it) }?.let(::choose)
    }

    fun set(f: (DocUi) -> DocUi) = _ui.update(f)

    /** Gói ngôn ngữ còn thiếu cho lựa chọn hiện tại (nguồn "tự động" chỉ kiểm tra được đích). */
    fun missing(): List<String> {
        val s = _ui.value
        return listOfNotNull(s.from.takeIf { it != AUTO }, s.to).distinct().filter { it !in models.downloaded.value }
    }

    fun start(): String? {
        val s = _ui.value
        val source = when {
            s.ocrId != null -> TranslateSource.OcrResult(s.ocrId)
            s.document != null -> TranslateSource.LibraryDocument(s.document.id)
            else -> return null
        }
        return jobs.start(TranslateRequest(source, s.from.takeIf { it != AUTO }, s.to, s.output, s.name.trim().ifEmpty { "Bản dịch" }, s.bilingual, s.pageRange))
    }
}

@HiltViewModel
class TranslateJobViewModel @Inject constructor(
    savedState: SavedStateHandle,
    private val jobs: TranslateJobs,
    engine: TranslationEngine,
) : ViewModel() {
    private val id = savedState.get<String>("job").orEmpty()
    val models = ModelsHolder(engine) { viewModelScope }
    val job: StateFlow<TranslateJob?> = jobs.jobs.map { it[id] }.stateIn(viewModelScope, SharingStarted.Eagerly, jobs.jobs.value[id])
    fun cancel() = jobs.cancel(id)
}

@HiltViewModel
class ModelsViewModel @Inject constructor(engine: TranslationEngine) : ViewModel() {
    val models = ModelsHolder(engine) { viewModelScope }
    init { models.refresh() }
}
