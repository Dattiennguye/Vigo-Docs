package com.vigo.docs.feature.pdf

import android.content.Context
import android.graphics.Bitmap
import android.net.Uri
import android.util.LruCache
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.vigo.docs.domain.pdf.NRect
import com.vigo.docs.domain.pdf.PdfOp
import com.vigo.docs.domain.pdf.PdfStudio
import com.vigo.docs.domain.pdf.Protection
import com.vigo.docs.domain.pdf.Stamp
import com.vigo.docs.domain.pdf.WorkingPdf
import com.vigo.docs.services.pdf.PageSize
import com.vigo.docs.services.pdf.PdfPasswordRequiredException
import com.vigo.docs.services.pdf.PdfService
import com.vigo.docs.services.pdf.PdfSession
import com.vigo.docs.services.pdf.PdfWrongPasswordException
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.io.File
import java.util.UUID
import javax.inject.Inject

enum class StudioTab { PAGES, ANNOTATE, SECURITY }

data class PdfStudioUi(
    val work: WorkingPdf? = null,
    val pageSizes: List<PageSize> = emptyList(),
    val loading: Boolean = true,
    val needPassword: Boolean = false,
    val wrongPassword: Boolean = false,
    val error: Boolean = false,
    val busy: Boolean = false,
    val selection: Set<Int> = emptySet(),
    val tab: StudioTab = StudioTab.PAGES,
    val canUndo: Boolean = false,
    val canRedo: Boolean = false,
    val pending: List<Stamp> = emptyList(),
    val annotatePage: Int = 0,
    val fileSize: Long = 0,
)

sealed interface StudioEvent {
    data class Saved(val documentId: Long) : StudioEvent
    data class SavedMany(val count: Int) : StudioEvent
    data class Message(val res: Int) : StudioEvent
}

@HiltViewModel
class PdfStudioViewModel @Inject constructor(
    savedState: SavedStateHandle,
    @ApplicationContext private val context: Context,
    private val studio: PdfStudio,
    private val pdf: PdfService,
) : ViewModel() {

    private val docId: Long = savedState.get<Long>("id") ?: 0L
    private val undo = ArrayDeque<WorkingPdf>()
    private val redo = ArrayDeque<WorkingPdf>()
    private var session: PdfSession? = null
    private val thumbs = object : LruCache<String, Bitmap>((Runtime.getRuntime().maxMemory() / 1024 / 10).toInt()) {
        override fun sizeOf(key: String, value: Bitmap) = value.byteCount / 1024
    }

    private val _ui = MutableStateFlow(PdfStudioUi())
    val ui: StateFlow<PdfStudioUi> = _ui.asStateFlow()
    private val _events = Channel<StudioEvent>(Channel.BUFFERED)
    val events = _events.receiveAsFlow()

    init { open(null) }

    fun open(password: String?) = viewModelScope.launch {
        _ui.update { it.copy(loading = true, needPassword = false) }
        try {
            val w = studio.open(docId, password)
            setWork(w)
        } catch (e: PdfPasswordRequiredException) {
            _ui.update { it.copy(loading = false, needPassword = true, wrongPassword = false) }
        } catch (e: PdfWrongPasswordException) {
            _ui.update { it.copy(loading = false, needPassword = true, wrongPassword = true) }
        } catch (e: Exception) {
            _ui.update { it.copy(loading = false, error = true) }
        }
    }

    private suspend fun setWork(w: WorkingPdf) {
        session?.close()
        val s = pdf.open(Uri.fromFile(File(w.path)).toString(), null)
        session = s
        _ui.update {
            it.copy(
                work = w, pageSizes = s.pageSizes, loading = false, busy = false,
                selection = it.selection.filter { p -> p < w.pageCount }.toSet(),
                canUndo = undo.isNotEmpty(), canRedo = redo.isNotEmpty(),
                annotatePage = it.annotatePage.coerceIn(0, (w.pageCount - 1).coerceAtLeast(0)),
                fileSize = File(w.path).length(),
            )
        }
    }

    suspend fun thumbnail(page: Int, widthPx: Int): Bitmap? {
        val w = _ui.value.work ?: return null
        val key = "${w.version}:$page:$widthPx"
        thumbs.get(key)?.let { return it }
        val s = session ?: return null
        return runCatching { s.render(page, widthPx) }.getOrNull()?.also { thumbs.put(key, it) }
    }

    fun apply(op: PdfOp, clearSelection: Boolean = true) {
        val w = _ui.value.work ?: return
        viewModelScope.launch {
            _ui.update { it.copy(busy = true) }
            try {
                val nw = studio.apply(w, op)
                undo.addLast(w)
                if (undo.size > 10) undo.removeFirst()
                redo.clear()
                if (clearSelection) _ui.update { it.copy(selection = emptySet()) }
                setWork(nw)
            } catch (e: Exception) {
                _ui.update { it.copy(busy = false) }
                _events.send(StudioEvent.Message(com.vigo.docs.core.designsystem.R.string.pdf_op_failed))
            }
        }
    }

    fun undo() {
        val cur = _ui.value.work ?: return
        val prev = undo.removeLastOrNull() ?: return
        redo.addLast(cur)
        viewModelScope.launch { setWork(prev) }
    }

    fun redo() {
        val cur = _ui.value.work ?: return
        val next = redo.removeLastOrNull() ?: return
        undo.addLast(cur)
        viewModelScope.launch { setWork(next) }
    }

    fun setTab(t: StudioTab) = _ui.update { it.copy(tab = t) }
    fun toggle(page: Int) = _ui.update { s -> s.copy(selection = if (page in s.selection) s.selection - page else s.selection + page) }
    fun selectAll() = _ui.update { s -> s.copy(selection = if (s.selection.size == (s.work?.pageCount ?: 0)) emptySet() else (0 until (s.work?.pageCount ?: 0)).toSet()) }

    // ----- chú thích -----
    fun setAnnotatePage(p: Int) = _ui.update { it.copy(annotatePage = p) }
    fun addStamp(s: Stamp) = _ui.update { it.copy(pending = it.pending + s) }
    fun replaceStamp(index: Int, s: Stamp) = _ui.update { it.copy(pending = it.pending.toMutableList().also { l -> if (index in l.indices) l[index] = s }) }
    fun removeStamp(index: Int) = _ui.update { it.copy(pending = it.pending.filterIndexed { i, _ -> i != index }) }
    fun undoStamp() = _ui.update { it.copy(pending = it.pending.dropLast(1)) }
    fun applyStamps() {
        val p = _ui.value.pending
        if (p.isEmpty()) return
        _ui.update { it.copy(pending = emptyList()) }
        apply(PdfOp.Stamps(p), clearSelection = false)
    }

    /** Lưu ảnh chữ ký / ảnh chèn vào bộ nhớ đệm để đóng dấu. */
    fun savePicture(bmp: Bitmap): String {
        val f = File(File(context.cacheDir, "stamps").apply { mkdirs() }, UUID.randomUUID().toString().take(10) + ".png")
        f.outputStream().use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
        return f.absolutePath
    }

    fun placePicture(path: String, page: Int, aspect: Float) {
        val w = 0.4f
        val ps = _ui.value.pageSizes.getOrNull(page)
        val pageAspect = ps?.let { it.heightPt.toFloat() / it.widthPt } ?: 1.414f
        val h = (w * aspect / pageAspect).coerceAtMost(0.6f)
        addStamp(Stamp.Picture(page, NRect(0.3f, 0.5f - h / 2, 0.7f, 0.5f + h / 2), path))
    }

    // ----- lưu -----
    fun save(name: String, target: Uri?, protection: Protection?) {
        val w = _ui.value.work ?: return
        viewModelScope.launch {
            _ui.update { it.copy(busy = true) }
            runCatching { studio.saveAsNew(w, name, target?.toString(), protection) }
                .onSuccess { _events.send(StudioEvent.Saved(it)) }
                .onFailure { _events.send(StudioEvent.Message(com.vigo.docs.core.designsystem.R.string.pdf_op_failed)) }
            _ui.update { it.copy(busy = false) }
        }
    }

    fun extract(pages: List<Int>, name: String) = runMany { listOf(studio.extract(_ui.value.work!!, pages, name)) }
    fun split(groups: List<List<Int>>, baseName: String) = runMany { studio.split(_ui.value.work!!, groups, baseName) }

    private fun runMany(block: suspend () -> List<Long>) {
        if (_ui.value.work == null) return
        viewModelScope.launch {
            _ui.update { it.copy(busy = true) }
            runCatching { block() }
                .onSuccess { ids -> _events.send(if (ids.size == 1) StudioEvent.Saved(ids.first()) else StudioEvent.SavedMany(ids.size)) }
                .onFailure { _events.send(StudioEvent.Message(com.vigo.docs.core.designsystem.R.string.pdf_op_failed)) }
            _ui.update { it.copy(busy = false) }
        }
    }

    override fun onCleared() {
        session?.close()
        _ui.value.work?.let { studio.discard(it) }
    }
}
