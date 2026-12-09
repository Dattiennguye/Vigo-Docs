package com.vigo.docs.feature.viewer

import android.content.Context
import android.graphics.Bitmap
import android.net.Uri
import android.os.Build
import android.util.LruCache
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.vigo.docs.core.common.DevicePerformance
import com.vigo.docs.core.common.SafeLog
import com.vigo.docs.core.designsystem.R
import com.vigo.docs.domain.model.DocFormat
import com.vigo.docs.domain.model.Document
import com.vigo.docs.domain.model.PdfKind
import com.vigo.docs.domain.model.ViewerKind
import com.vigo.docs.domain.repository.DocumentRepository
import com.vigo.docs.domain.repository.SettingsRepository
import com.vigo.docs.services.pdf.PdfContentKind
import com.vigo.docs.services.pdf.PdfOpenException
import com.vigo.docs.services.pdf.PdfPasswordRequiredException
import com.vigo.docs.services.pdf.PdfService
import com.vigo.docs.services.pdf.PdfSession
import com.vigo.docs.services.pdf.PdfWrongPasswordException
import com.vigo.docs.services.pdf.SearchHit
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
import javax.inject.Inject

sealed interface ViewerState {
    data object Loading : ViewerState
    data class Pdf(val doc: Document, val session: PdfSession, val kind: PdfKind) : ViewerState
    data class NeedPassword(val doc: Document, val wrong: Boolean) : ViewerState
    data class Image(val doc: Document) : ViewerState
    data class Text(val doc: Document, val lines: List<String>, val truncated: Boolean, val charset: String) : ViewerState
    data class Csv(val doc: Document, val rows: List<List<String>>, val columns: Int, val truncated: Boolean) : ViewerState
    data class External(val doc: Document) : ViewerState
    data class Office(val doc: Document) : ViewerState
    data class Error(val doc: Document?, val message: Int) : ViewerState
}

@HiltViewModel
class ViewerViewModel @Inject constructor(
    savedState: SavedStateHandle,
    @ApplicationContext private val context: Context,
    private val repo: DocumentRepository,
    private val settings: SettingsRepository,
    private val pdf: PdfService,
) : ViewModel() {

    private val id: Long = savedState.get<Long>("id") ?: -1L

    private val _state = MutableStateFlow<ViewerState>(ViewerState.Loading)
    val state: StateFlow<ViewerState> = _state.asStateFlow()

    val document: StateFlow<Document?> = repo.observeDocument(id)
        .stateIn(viewModelScope, SharingStarted.Eagerly, null)

    val nightMode: StateFlow<Boolean> = settings.settings.map { it.pdfNightMode }
        .stateIn(viewModelScope, SharingStarted.Eagerly, false)

    private val _searchHits = MutableStateFlow<List<SearchHit>>(emptyList())
    val searchHits: StateFlow<List<SearchHit>> = _searchHits.asStateFlow()
    private val _searching = MutableStateFlow(false)
    val searching: StateFlow<Boolean> = _searching.asStateFlow()
    private var searchJob: Job? = null

    private var session: PdfSession? = null
    private var savePageJob: Job? = null

    /** Cache bitmap theo dung lượng (~1/8 RAM ứng dụng). */
    private val lowEnd = DevicePerformance.isLowEnd(context)

    /** Máy yếu: render tối đa 1600 px và cache ít hơn để tránh giật / thiếu RAM. */
    private val maxRenderWidth = if (lowEnd) 1600 else PdfSession.MAX_WIDTH_PX

    private val cache = object : LruCache<String, Bitmap>((Runtime.getRuntime().maxMemory() / 1024 / if (lowEnd) 12 else 8).toInt()) {
        override fun sizeOf(key: String, value: Bitmap) = value.byteCount / 1024
    }

    init {
        load()
    }

    private fun load() = viewModelScope.launch {
        val doc = repo.getDocument(id)
        if (doc == null) {
            _state.value = ViewerState.Error(null, R.string.error_not_found)
            return@launch
        }
        repo.markOpened(id)
        _state.value = when (doc.format.viewer) {
            ViewerKind.PDF -> openPdf(doc, null)
            ViewerKind.IMAGE ->
                if (doc.format == DocFormat.HEIC && Build.VERSION.SDK_INT < 28) ViewerState.External(doc) else ViewerState.Image(doc)
            ViewerKind.TEXT -> loadText(doc)
            ViewerKind.CSV -> loadCsv(doc)
            ViewerKind.EXTERNAL -> ViewerState.External(doc)
            ViewerKind.OFFICE -> ViewerState.Office(doc)
        }
    }

    fun submitPassword(password: String) {
        val doc = (state.value as? ViewerState.NeedPassword)?.doc ?: return
        viewModelScope.launch {
            _state.value = ViewerState.Loading
            _state.value = openPdf(doc, password)
        }
    }

    private suspend fun openPdf(doc: Document, password: String?): ViewerState = try {
        val s = pdf.open(doc.uri, password)
        session?.close()
        session = s
        var kind = doc.pdfKind
        if (kind == PdfKind.UNKNOWN || kind == PdfKind.ENCRYPTED || doc.pageCount != s.pageCount) {
            val detected = runCatching { s.detectKind() }.getOrDefault(PdfContentKind.UNKNOWN)
            kind = when (detected) {
                PdfContentKind.TEXT -> PdfKind.TEXT
                PdfContentKind.SCANNED -> PdfKind.SCANNED
                PdfContentKind.MIXED -> PdfKind.MIXED
                PdfContentKind.UNKNOWN -> if (password != null) PdfKind.ENCRYPTED else PdfKind.UNKNOWN
            }
            // PDF có mật khẩu giữ nhãn ENCRYPTED trong thư viện để lần sau vẫn hỏi mật khẩu.
            repo.updatePdfInfo(doc.id, s.pageCount, if (password != null) PdfKind.ENCRYPTED else kind)
        }
        ViewerState.Pdf(doc, s, kind)
    } catch (e: PdfPasswordRequiredException) {
        ViewerState.NeedPassword(doc, wrong = false)
    } catch (e: PdfWrongPasswordException) {
        ViewerState.NeedPassword(doc, wrong = true)
    } catch (e: PdfOpenException) {
        ViewerState.Error(doc, R.string.error_open)
    }

    private suspend fun loadText(doc: Document): ViewerState = withContext(Dispatchers.IO) {
        try {
            val loaded = context.contentResolver.openInputStream(Uri.parse(doc.uri))?.use { TextLoader.load(it) }
                ?: return@withContext ViewerState.Error(doc, R.string.error_open)
            ViewerState.Text(doc, loaded.text.lines(), loaded.truncated, loaded.charset)
        } catch (e: Exception) {
            SafeLog.w("text load failed", e)
            ViewerState.Error(doc, R.string.error_open)
        }
    }

    private suspend fun loadCsv(doc: Document): ViewerState = withContext(Dispatchers.IO) {
        try {
            val loaded = context.contentResolver.openInputStream(Uri.parse(doc.uri))?.use { TextLoader.load(it) }
                ?: return@withContext ViewerState.Error(doc, R.string.error_open)
            val (rows, cut) = CsvParser.parse(loaded.text, MAX_CSV_ROWS)
            ViewerState.Csv(doc, rows, rows.maxOfOrNull { it.size } ?: 0, cut || loaded.truncated)
        } catch (e: Exception) {
            SafeLog.w("csv load failed", e)
            ViewerState.Error(doc, R.string.error_open)
        }
    }

    // ---------- PDF ----------

    fun cachedPage(index: Int): Bitmap? {
        // trả về bản lớn nhất đang có trong cache để hiển thị ngay
        return cache.snapshot().entries.filter { it.key.startsWith("$index@") }.maxByOrNull { it.value.width }?.value
    }

    suspend fun renderPage(index: Int, widthPx: Int): Bitmap? {
        val s = session ?: return null
        val bucket = ((widthPx + 199) / 200 * 200).coerceIn(200, maxRenderWidth)
        val key = "$index@$bucket"
        cache.get(key)?.let { return it }
        return try {
            s.render(index, bucket).also { cache.put(key, it) }
        } catch (e: Exception) {
            SafeLog.w("render failed", e); null
        }
    }

    fun onPageChanged(page: Int) {
        savePageJob?.cancel()
        savePageJob = viewModelScope.launch {
            delay(600)
            repo.updateLastPage(id, page)
        }
    }

    fun toggleNightMode() = viewModelScope.launch { settings.setPdfNightMode(!nightMode.value) }

    fun search(query: String) {
        val s = session ?: return
        searchJob?.cancel()
        _searchHits.value = emptyList()
        if (query.isBlank()) { _searching.value = false; return }
        searchJob = viewModelScope.launch {
            _searching.value = true
            try {
                s.search(query).collect { hit -> _searchHits.update { it + hit } }
            } catch (e: Exception) {
                SafeLog.w("search failed", e)
            } finally {
                _searching.value = false
            }
        }
    }

    suspend fun pageText(index: Int): String = try {
        session?.pageText(index).orEmpty()
    } catch (e: Exception) {
        ""
    }

    fun rename(name: String) = viewModelScope.launch { repo.rename(id, name) }

    override fun onCleared() {
        searchJob?.cancel()
        session?.close()
        session = null
        cache.evictAll()
    }

    companion object {
        private const val MAX_CSV_ROWS = 5000
    }
}
