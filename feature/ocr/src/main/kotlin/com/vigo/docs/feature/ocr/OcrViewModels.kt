package com.vigo.docs.feature.ocr

import android.net.Uri
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.vigo.docs.domain.model.Document
import com.vigo.docs.domain.ocr.OcrJob
import com.vigo.docs.domain.ocr.OcrJobs
import com.vigo.docs.domain.ocr.OcrLanguage
import com.vigo.docs.domain.ocr.OcrRepository
import com.vigo.docs.domain.ocr.OcrSource
import com.vigo.docs.domain.ocr.OcrSummary
import com.vigo.docs.domain.ocr.ScanMode
import com.vigo.docs.domain.ocr.ScanRepository
import com.vigo.docs.domain.repository.DocumentRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import javax.inject.Inject

fun defaultScanName(prefix: String = "Scan"): String =
    "$prefix ${SimpleDateFormat("dd-MM-yyyy HHmm", Locale.getDefault()).format(Date())}"

// ---------------- Quét ----------------

data class ScanUiState(
    val mode: ScanMode? = null,
    val pages: List<Uri> = emptyList(),
    val pdf: Uri? = null,
    val name: String = defaultScanName(),
    val saving: Boolean = false,
    val savedDocumentId: Long? = null,
    val error: Boolean = false,
)

@HiltViewModel
class ScanViewModel @Inject constructor(
    private val scans: ScanRepository,
    private val jobs: OcrJobs,
) : ViewModel() {
    private val _state = MutableStateFlow(ScanUiState())
    val state: StateFlow<ScanUiState> = _state.asStateFlow()

    fun chooseMode(mode: ScanMode) = _state.update { it.copy(mode = mode) }
    fun setName(n: String) = _state.update { it.copy(name = n) }

    fun onScanned(pages: List<Uri>, pdf: Uri?) = _state.update {
        // "Quét thêm": nối trang mới vào sau, PDF của máy quét chỉ còn đúng khi quét một lượt
        it.copy(pages = it.pages + pages, pdf = if (it.pages.isEmpty()) pdf else null)
    }

    fun removePage(index: Int) = _state.update { s -> s.copy(pages = s.pages.filterIndexed { i, _ -> i != index }, pdf = null) }
    fun movePage(from: Int, to: Int) = _state.update { s ->
        if (to !in s.pages.indices) s else s.copy(pages = s.pages.toMutableList().apply { add(to, removeAt(from)) }, pdf = null)
    }
    fun reset() = _state.update { ScanUiState(mode = it.mode) }

    fun save() {
        val s = _state.value
        val mode = s.mode ?: return
        viewModelScope.launch {
            _state.update { it.copy(saving = true, error = false) }
            val id = runCatching { scans.saveScan(s.pages.map { it.toString() }, s.pdf?.toString(), mode, s.name) }.getOrNull()
            _state.update { it.copy(saving = false, savedDocumentId = id, error = id == null) }
        }
    }

    fun startOcr(language: OcrLanguage): String {
        val s = _state.value
        return jobs.start(OcrSource.Images(s.pages.map { it.toString() }, s.name), language, s.mode?.clean ?: false)
    }
}

// ---------------- Bắt đầu OCR ----------------

@HiltViewModel
class OcrNewViewModel @Inject constructor(
    savedState: SavedStateHandle,
    documents: DocumentRepository,
    private val jobs: OcrJobs,
) : ViewModel() {
    val documentId: Long? = savedState.get<String>("doc")?.toLongOrNull()?.takeIf { it > 0 }

    val document: StateFlow<Document?> = (documentId?.let { documents.observeDocument(it) } ?: kotlinx.coroutines.flow.flowOf(null))
        .stateIn(viewModelScope, SharingStarted.Eagerly, null)

    private val _images = MutableStateFlow<List<Uri>>(emptyList())
    val images: StateFlow<List<Uri>> = _images.asStateFlow()

    fun addImages(uris: List<Uri>) = _images.update { (it + uris).distinct() }
    fun removeImage(uri: Uri) = _images.update { it - uri }

    fun start(language: OcrLanguage, clean: Boolean, pages: List<Int>?): String? {
        val docId = documentId
        return when {
            docId != null -> jobs.start(OcrSource.LibraryDocument(docId, pages), language, clean)
            _images.value.isNotEmpty() -> jobs.start(OcrSource.Images(_images.value.map { it.toString() }, defaultScanName("OCR")), language, clean)
            else -> null
        }
    }
}

// ---------------- Tiến trình ----------------

@HiltViewModel
class OcrJobViewModel @Inject constructor(
    savedState: SavedStateHandle,
    private val jobs: OcrJobs,
) : ViewModel() {
    private val jobId: String = savedState.get<String>("job").orEmpty()
    val job: StateFlow<OcrJob?> = jobs.jobs.map { it[jobId] }.stateIn(viewModelScope, SharingStarted.Eagerly, jobs.jobs.value[jobId])
    fun cancel() = jobs.cancel(jobId)
    fun dismiss() = jobs.dismiss(jobId)
}

// ---------------- Danh sách kết quả ----------------

@HiltViewModel
class OcrListViewModel @Inject constructor(
    private val repo: OcrRepository,
    private val jobs: OcrJobs,
) : ViewModel() {
    val results: StateFlow<List<OcrSummary>?> = repo.observeAll().stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)
    val running: StateFlow<List<OcrJob>> = jobs.jobs.map { m -> m.values.filter { it.status.name in setOf("QUEUED", "RUNNING") } }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())
    fun delete(id: Long) = viewModelScope.launch { repo.delete(id) }
    fun cancel(jobId: String) = jobs.cancel(jobId)
}
