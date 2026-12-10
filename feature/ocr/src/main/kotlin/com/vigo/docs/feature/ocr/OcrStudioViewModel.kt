package com.vigo.docs.feature.ocr

import android.net.Uri
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.vigo.docs.domain.ocr.BlockType
import com.vigo.docs.domain.ocr.ExportFormat
import com.vigo.docs.domain.ocr.ExportRequest
import com.vigo.docs.domain.ocr.ExportResult
import com.vigo.docs.domain.ocr.JobStatus
import com.vigo.docs.domain.ocr.OcrDocument
import com.vigo.docs.domain.ocr.OcrEditor
import com.vigo.docs.domain.ocr.OcrExporter
import com.vigo.docs.domain.ocr.OcrJobs
import com.vigo.docs.domain.ocr.OcrRepository
import com.vigo.docs.domain.ocr.OcrSource
import com.vigo.docs.domain.ocr.UndoStack
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Job
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.UUID
import javax.inject.Inject

enum class StudioLayout { SPLIT, IMAGE, TEXT }

data class StudioUi(
    val doc: OcrDocument? = null,
    val loading: Boolean = true,
    val page: Int = 0,
    val selected: String? = null,
    val multi: Set<String> = emptySet(),
    val editing: String? = null,
    val layout: StudioLayout = StudioLayout.SPLIT,
    val showLowConfidence: Boolean = true,
    val compare: Boolean = false,
    val canUndo: Boolean = false,
    val canRedo: Boolean = false,
    val saving: Boolean = false,
    val appending: Boolean = false,
)

sealed interface ExportState {
    data object Idle : ExportState
    data object Running : ExportState
    data class Done(val result: ExportResult, val format: ExportFormat) : ExportState
    data object Failed : ExportState
}

@HiltViewModel
class OcrStudioViewModel @Inject constructor(
    savedState: SavedStateHandle,
    private val repo: OcrRepository,
    private val exporter: OcrExporter,
    private val jobs: OcrJobs,
) : ViewModel() {

    private val id: Long = savedState.get<Long>("id") ?: 0L
    val documentId: Long get() = id
    private val undo = UndoStack<OcrDocument>(60)
    private var saveJob: Job? = null

    private val _ui = MutableStateFlow(StudioUi())
    val ui: StateFlow<StudioUi> = _ui.asStateFlow()

    private val _export = MutableStateFlow<ExportState>(ExportState.Idle)
    val export: StateFlow<ExportState> = _export.asStateFlow()

    init {
        viewModelScope.launch {
            val d = repo.load(id)
            _ui.update { it.copy(doc = d, loading = false) }
        }
    }

    // ---------- điều hướng / chọn ----------
    fun setPage(p: Int) = _ui.update { it.copy(page = p.coerceIn(0, (it.doc?.pages?.size ?: 1) - 1), selected = null, multi = emptySet(), editing = null) }
    fun select(blockId: String?) = _ui.update { s ->
        if (s.multi.isNotEmpty() && blockId != null) s.copy(multi = if (blockId in s.multi) s.multi - blockId else s.multi + blockId)
        else s.copy(selected = blockId, editing = if (s.editing == blockId) s.editing else null)
    }
    fun toggleMulti(blockId: String) = _ui.update { s -> s.copy(multi = if (blockId in s.multi) s.multi - blockId else s.multi + blockId, editing = null) }
    fun clearMulti() = _ui.update { it.copy(multi = emptySet()) }
    fun setLayout(l: StudioLayout) = _ui.update { it.copy(layout = l) }
    fun toggleLowConfidence() = _ui.update { it.copy(showLowConfidence = !it.showLowConfidence) }
    fun toggleCompare() = _ui.update { it.copy(compare = !it.compare) }

    // ---------- sửa ----------
    /** Bắt đầu sửa một khối: lưu một mốc hoàn tác cho cả lượt sửa (không phải từng phím). */
    fun beginEdit(blockId: String) {
        val d = _ui.value.doc ?: return
        if (_ui.value.editing == blockId) return
        undo.push(d)
        _ui.update { it.copy(editing = blockId, selected = blockId, canUndo = true, canRedo = false) }
    }
    fun endEdit() = _ui.update { it.copy(editing = null) }
    fun editText(blockId: String, text: String) = mutate(pushUndo = false) { OcrEditor.updateBlockText(it, blockId, text) }

    fun editCell(blockId: String, r: Int, c: Int, text: String) = mutate { OcrEditor.updateCell(it, blockId, r, c, text) }
    fun addRow(blockId: String, after: Int) = mutate { OcrEditor.addTableRow(it, blockId, after) }
    fun deleteRow(blockId: String, r: Int) = mutate { OcrEditor.deleteTableRow(it, blockId, r) }
    fun addColumn(blockId: String, after: Int) = mutate { OcrEditor.addTableColumn(it, blockId, after) }
    fun deleteColumn(blockId: String, c: Int) = mutate { OcrEditor.deleteTableColumn(it, blockId, c) }
    fun mergeCellRight(blockId: String, r: Int, c: Int) = mutate { OcrEditor.mergeCellRight(it, blockId, r, c) }
    fun splitCell(blockId: String, r: Int, c: Int) = mutate { OcrEditor.splitCell(it, blockId, r, c) }

    fun deleteBlocks(ids: Set<String>) { mutate { OcrEditor.deleteBlocks(it, ids) }; _ui.update { it.copy(multi = emptySet(), selected = null) } }
    fun setStyle(ids: Set<String>, f: (com.vigo.docs.domain.ocr.BlockStyle) -> com.vigo.docs.domain.ocr.BlockStyle) = mutate { OcrEditor.setStyle(it, ids, f) }
    fun setType(ids: Set<String>, type: BlockType) { mutate { OcrEditor.setType(it, ids, type) }; clearMulti() }
    fun merge(ids: Set<String>) { mutate { OcrEditor.mergeBlocks(it, ids) }; clearMulti() }
    fun moveBlock(id: String, delta: Int) = mutate { OcrEditor.moveBlock(it, id, delta) }
    fun addBlockAfter(afterId: String?) {
        val newId = "new-" + UUID.randomUUID().toString().take(8)
        mutate { OcrEditor.addBlockAfter(it, _ui.value.page, afterId, newId) }
        _ui.update { it.copy(selected = newId, editing = newId) }
    }

    fun movePage(delta: Int) {
        val p = _ui.value.page
        mutate { OcrEditor.movePage(it, p, p + delta) }
        setPage(p + delta)
    }
    fun deletePage() {
        val p = _ui.value.page
        mutate { OcrEditor.deletePage(it, p) }
        setPage(p.coerceAtMost((_ui.value.doc?.pages?.size ?: 1) - 1))
    }
    fun rename(title: String) = mutate { it.copy(title = title.trim().ifEmpty { it.title }) }

    /** @return số chỗ đã thay */
    fun replaceAll(find: String, replace: String, ignoreCase: Boolean): Int {
        val d = _ui.value.doc ?: return 0
        val (nd, n) = OcrEditor.replaceAll(d, find, replace, ignoreCase)
        if (n > 0) { undo.push(d); apply(nd) }
        return n
    }
    fun countMatches(find: String, ignoreCase: Boolean) = _ui.value.doc?.let { OcrEditor.countMatches(it, find, ignoreCase) } ?: 0

    fun undo() {
        val d = _ui.value.doc ?: return
        undo.undo(d)?.let { apply(it, editingReset = true) }
    }
    fun redo() {
        val d = _ui.value.doc ?: return
        undo.redo(d)?.let { apply(it, editingReset = true) }
    }

    /** Thêm trang từ ảnh: OCR các ảnh mới rồi nối vào cuối. */
    fun appendImages(uris: List<Uri>) {
        if (uris.isEmpty()) return
        viewModelScope.launch {
            flushSave()
            _ui.update { it.copy(appending = true) }
            val jobId = jobs.start(OcrSource.AppendImages(id, uris.map { it.toString() }), _ui.value.doc?.language ?: com.vigo.docs.domain.ocr.OcrLanguage.LATIN, false)
            val done = jobs.jobs.first { m -> m[jobId]?.status.let { it == JobStatus.DONE || it == JobStatus.FAILED || it == JobStatus.CANCELLED } }
            jobs.dismiss(jobId)
            if (done[jobId]?.status == JobStatus.DONE) {
                val d = repo.load(id)
                undo.push(_ui.value.doc ?: return@launch)
                _ui.update { it.copy(doc = d, appending = false, canUndo = true) }
            } else _ui.update { it.copy(appending = false) }
        }
    }

    private fun mutate(pushUndo: Boolean = true, f: (OcrDocument) -> OcrDocument) {
        val d = _ui.value.doc ?: return
        val nd = f(d)
        if (nd == d) return
        if (pushUndo) undo.push(d)
        apply(nd)
    }

    private fun apply(nd: OcrDocument, editingReset: Boolean = false) {
        _ui.update {
            it.copy(
                doc = nd,
                page = it.page.coerceIn(0, (nd.pages.size - 1).coerceAtLeast(0)),
                canUndo = undo.canUndo,
                canRedo = undo.canRedo,
                editing = if (editingReset) null else it.editing,
            )
        }
        scheduleSave()
    }

    // ---------- lưu tự động ----------
    private fun scheduleSave() {
        saveJob?.cancel()
        saveJob = viewModelScope.launch {
            delay(800)
            save()
        }
    }

    private suspend fun save() {
        val d = _ui.value.doc ?: return
        _ui.update { it.copy(saving = true) }
        withContext(NonCancellable) { repo.save(d) }
        _ui.update { it.copy(saving = false) }
    }

    suspend fun flushSave() {
        if (saveJob?.isActive == true) { saveJob?.cancel(); save() }
    }

    // ---------- xuất ----------
    suspend fun estimate(format: ExportFormat): Long? { flushSave(); return exporter.estimateSize(id, format) }

    fun export(format: ExportFormat, fileName: String, target: Uri?) {
        viewModelScope.launch {
            flushSave()
            _export.value = ExportState.Running
            _export.value = runCatching { exporter.export(ExportRequest(id, format, fileName, target?.toString())) }
                .map { ExportState.Done(it, format) }
                .getOrElse { ExportState.Failed }
        }
    }
    fun resetExport() { _export.value = ExportState.Idle }

    fun delete(onDone: () -> Unit) = viewModelScope.launch { saveJob?.cancel(); repo.delete(id); onDone() }

    @OptIn(kotlinx.coroutines.DelicateCoroutinesApi::class)
    override fun onCleared() {
        // lưu nốt thay đổi đang chờ
        if (saveJob?.isActive == true) {
            val d = _ui.value.doc ?: return
            kotlinx.coroutines.GlobalScope.launch(NonCancellable) { repo.save(d) }
        }
    }
}
