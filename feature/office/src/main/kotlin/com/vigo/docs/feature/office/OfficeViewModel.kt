package com.vigo.docs.feature.office

import android.content.Context
import android.net.Uri
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.vigo.docs.domain.model.DocFormat
import com.vigo.docs.domain.model.DocSource
import com.vigo.docs.domain.model.Document
import com.vigo.docs.domain.model.HistoryAction
import com.vigo.docs.domain.ocr.UndoStack
import com.vigo.docs.domain.office.DocNode
import com.vigo.docs.domain.office.ImageNode
import com.vigo.docs.domain.office.ParaAlign
import com.vigo.docs.domain.office.Paragraph
import com.vigo.docs.domain.office.Presentation
import com.vigo.docs.domain.office.RichDocument
import com.vigo.docs.domain.office.Sheet
import com.vigo.docs.domain.office.TableNode
import com.vigo.docs.domain.office.TextRun
import com.vigo.docs.domain.office.Workbook
import com.vigo.docs.domain.repository.DocumentRepository
import com.vigo.docs.domain.repository.HistoryRepository
import com.vigo.docs.domain.util.CsvFormat
import com.vigo.docs.domain.util.TextDecoding
import com.vigo.docs.services.conversion.OfficePdfWriter
import com.vigo.docs.services.conversion.OfficeReader
import com.vigo.docs.services.conversion.OfficeTextWriters
import com.vigo.docs.services.conversion.RichDocxWriter
import com.vigo.docs.services.conversion.XlsxWriter
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.util.UUID
import javax.inject.Inject

sealed interface OfficeContent {
    data class Word(val doc: RichDocument) : OfficeContent
    data class Sheets(val wb: Workbook) : OfficeContent
    data class Slides(val p: Presentation) : OfficeContent
}

enum class SaveFormat(val ext: String) { DOCX("docx"), XLSX("xlsx"), CSV("csv"), PDF("pdf"), HTML("html") }

data class OfficeUi(
    val doc: Document? = null,
    val content: OfficeContent? = null,
    val loading: Boolean = true,
    val error: Boolean = false,
    val editing: Boolean = false,
    val dirty: Boolean = false,
    val canUndo: Boolean = false,
    val canRedo: Boolean = false,
    val saving: Boolean = false,
    val sheet: Int = 0,
)

sealed interface OfficeEvent { data class Saved(val id: Long) : OfficeEvent; data object Failed : OfficeEvent }

@HiltViewModel
class OfficeViewModel @Inject constructor(
    savedState: SavedStateHandle,
    @ApplicationContext private val context: Context,
    private val repo: DocumentRepository,
    private val history: HistoryRepository,
    private val pdfWriter: OfficePdfWriter,
) : ViewModel() {
    private val id: Long = savedState.get<Long>("id") ?: 0L
    private val undo = UndoStack<OfficeContent>(40)
    private val mediaDir = File(context.cacheDir, "office-media/${UUID.randomUUID().toString().take(8)}")

    private val _ui = MutableStateFlow(OfficeUi())
    val ui: StateFlow<OfficeUi> = _ui.asStateFlow()
    private val _events = Channel<OfficeEvent>(Channel.BUFFERED)
    val events = _events.receiveAsFlow()

    init {
        viewModelScope.launch {
            val doc = repo.getDocument(id)
            if (doc == null) { _ui.update { it.copy(loading = false, error = true) }; return@launch }
            repo.markOpened(id)
            val content = withContext(Dispatchers.IO) {
                runCatching {
                    val tmp = File(context.cacheDir, "office-${UUID.randomUUID()}")
                    context.contentResolver.openInputStream(Uri.parse(doc.uri))?.use { i -> tmp.outputStream().use { i.copyTo(it) } } ?: error("read")
                    try {
                        when (doc.format) {
                            DocFormat.DOCX -> OfficeContent.Word(OfficeReader.readDocx(tmp, doc.name.substringBeforeLast('.'), mediaDir))
                            DocFormat.XLSX -> OfficeContent.Sheets(OfficeReader.readXlsx(tmp))
                            DocFormat.CSV -> OfficeContent.Sheets(Workbook(listOf(Sheet(doc.name.substringBeforeLast('.').take(31), CsvFormat.parse(TextDecoding.decode(tmp.readBytes()), 20_000)))))
                            DocFormat.PPTX -> OfficeContent.Slides(OfficeReader.readPptx(tmp, mediaDir))
                            else -> error("unsupported")
                        }
                    } finally { tmp.delete() }
                }.getOrNull()
            }
            _ui.update { it.copy(doc = doc, content = content, loading = false, error = content == null) }
        }
    }

    fun setEditing(e: Boolean) = _ui.update { it.copy(editing = e) }
    fun setSheet(i: Int) = _ui.update { it.copy(sheet = i) }

    private fun mutate(f: (OfficeContent) -> OfficeContent) {
        val c = _ui.value.content ?: return
        val n = f(c)
        if (n == c) return
        undo.push(c)
        _ui.update { it.copy(content = n, dirty = true, canUndo = undo.canUndo, canRedo = undo.canRedo) }
    }

    fun undo() { val c = _ui.value.content ?: return; undo.undo(c)?.let { n -> _ui.update { it.copy(content = n, canUndo = undo.canUndo, canRedo = undo.canRedo, dirty = true) } } }
    fun redo() { val c = _ui.value.content ?: return; undo.redo(c)?.let { n -> _ui.update { it.copy(content = n, canUndo = undo.canUndo, canRedo = undo.canRedo, dirty = true) } } }

    // ---------------- Word ----------------
    private fun word(f: (MutableList<DocNode>) -> Unit) = mutate { c ->
        if (c !is OfficeContent.Word) c else {
            val nodes = c.doc.nodes.toMutableList(); f(nodes); OfficeContent.Word(c.doc.copy(nodes = nodes))
        }
    }

    /** Sửa chữ một đoạn: giữ định dạng của đoạn chữ đầu tiên. */
    fun editParagraph(index: Int, text: String) = word { n ->
        val p = n.getOrNull(index) as? Paragraph ?: return@word
        val base = p.runs.firstOrNull() ?: TextRun("")
        n[index] = p.copy(runs = listOf(base.copy(text = text)))
    }

    fun setHeading(index: Int, level: Int) = word { n -> (n.getOrNull(index) as? Paragraph)?.let { n[index] = it.copy(headingLevel = level) } }
    fun setAlign(index: Int, a: ParaAlign) = word { n -> (n.getOrNull(index) as? Paragraph)?.let { n[index] = it.copy(align = a) } }
    fun setFont(index: Int, f: com.vigo.docs.domain.model.TextFont) = word { n ->
        (n.getOrNull(index) as? Paragraph)?.let { p -> n[index] = p.copy(runs = p.runs.map { it.copy(font = f) }) }
    }
    /** Phóng to/thu nhỏ chữ cả đoạn; giữ tương quan cỡ chữ giữa các phần trong đoạn. */
    fun scaleSize(index: Int, factor: Float) = word { n ->
        (n.getOrNull(index) as? Paragraph)?.let { p ->
            val base = defaultSize(p)
            n[index] = p.copy(runs = p.runs.map { r -> r.copy(sizePt = ((r.sizePt ?: base) * factor).coerceIn(6f, 96f)) })
        }
    }
    fun defaultSize(p: Paragraph): Float = when (p.headingLevel) { 1 -> 20f; 2 -> 16f; 3 -> 14f; 4 -> 13f; 5, 6 -> 12f; else -> 11f }
    fun toggleBullet(index: Int) = word { n -> (n.getOrNull(index) as? Paragraph)?.let { n[index] = it.copy(bullet = !it.bullet) } }
    fun toggleStyle(index: Int, bold: Boolean? = null, italic: Boolean? = null, underline: Boolean? = null) = word { n ->
        val p = n.getOrNull(index) as? Paragraph ?: return@word
        val allBold = p.runs.all { it.bold }; val allItalic = p.runs.all { it.italic }; val allU = p.runs.all { it.underline }
        n[index] = p.copy(runs = p.runs.map { r ->
            r.copy(
                bold = if (bold != null) !allBold else r.bold,
                italic = if (italic != null) !allItalic else r.italic,
                underline = if (underline != null) !allU else r.underline,
            )
        })
    }
    fun insertParagraphAfter(index: Int) = word { n -> n.add((index + 1).coerceIn(0, n.size), Paragraph(listOf(TextRun("")))) }
    fun deleteNode(index: Int) = word { n -> if (index in n.indices) n.removeAt(index) }
    fun moveNode(index: Int, delta: Int) = word { n -> val j = index + delta; if (index in n.indices && j in n.indices) n.add(j, n.removeAt(index)) }
    fun insertTableAfter(index: Int, rows: Int, cols: Int) = word { n ->
        n.add((index + 1).coerceIn(0, n.size), TableNode(List(rows) { List(cols) { listOf(Paragraph(listOf(TextRun("")))) } }))
    }
    fun editTableCell(index: Int, r: Int, c: Int, text: String) = word { n ->
        val t = n.getOrNull(index) as? TableNode ?: return@word
        n[index] = TableNode(t.rows.mapIndexed { ri, row -> if (ri != r) row else row.mapIndexed { ci, cell -> if (ci != c) cell else listOf(Paragraph(listOf((cell.firstOrNull()?.runs?.firstOrNull() ?: TextRun("")).copy(text = text)))) } })
    }
    fun tableAddRow(index: Int) = word { n ->
        val t = n.getOrNull(index) as? TableNode ?: return@word
        n[index] = TableNode(t.rows + listOf(List(t.columnCount) { listOf(Paragraph(listOf(TextRun("")))) }))
    }
    fun tableAddColumn(index: Int) = word { n ->
        val t = n.getOrNull(index) as? TableNode ?: return@word
        n[index] = TableNode(t.rows.map { it + listOf(listOf(Paragraph(listOf(TextRun(""))))) })
    }
    fun insertImageAfter(index: Int, uri: Uri) {
        viewModelScope.launch {
            val f = withContext(Dispatchers.IO) {
                runCatching {
                    mediaDir.mkdirs()
                    val out = File(mediaDir, "ins-${UUID.randomUUID().toString().take(6)}.jpg")
                    val bmp = context.contentResolver.openInputStream(uri)?.use { android.graphics.BitmapFactory.decodeStream(it) } ?: error("img")
                    val k = (1600f / maxOf(bmp.width, bmp.height)).coerceAtMost(1f)
                    val sc = android.graphics.Bitmap.createScaledBitmap(bmp, (bmp.width * k).toInt().coerceAtLeast(1), (bmp.height * k).toInt().coerceAtLeast(1), true)
                    out.outputStream().use { sc.compress(android.graphics.Bitmap.CompressFormat.JPEG, 88, it) }
                    Triple(out, sc.width, sc.height)
                }.getOrNull()
            } ?: return@launch
            val (file, w, h) = f
            val wPt = 400f
            word { n -> n.add((index + 1).coerceIn(0, n.size), ImageNode(file.absolutePath, wPt, wPt * h / w)) }
        }
    }

    /** @return số chỗ đã thay */
    fun replaceAll(find: String, replace: String): Int {
        if (find.isEmpty()) return 0
        var count = 0
        val rx = Regex(Regex.escape(find), RegexOption.IGNORE_CASE)
        fun fix(p: Paragraph) = p.copy(runs = p.runs.map { r -> val n = rx.findAll(r.text).count(); count += n; if (n > 0) r.copy(text = rx.replace(r.text, Regex.escapeReplacement(replace))) else r })
        val c = _ui.value.content as? OfficeContent.Word ?: return 0
        val nodes = c.doc.nodes.map { n ->
            when (n) {
                is Paragraph -> fix(n)
                is TableNode -> TableNode(n.rows.map { r -> r.map { cell -> cell.map(::fix) } })
                else -> n
            }
        }
        if (count > 0) mutate { OfficeContent.Word(c.doc.copy(nodes = nodes)) }
        return count
    }

    // ---------------- Sheet ----------------
    private fun sheet(f: (MutableList<MutableList<String>>) -> Unit) = mutate { c ->
        if (c !is OfficeContent.Sheets) c else {
            val i = _ui.value.sheet.coerceIn(0, c.wb.sheets.lastIndex)
            val s = c.wb.sheets[i]
            val rows = s.rows.map { it.toMutableList() }.toMutableList()
            f(rows)
            // chuẩn hoá: mọi hàng cùng số cột
            val cols = rows.maxOfOrNull { it.size } ?: 0
            rows.forEach { r -> while (r.size < cols) r.add("") }
            OfficeContent.Sheets(c.wb.copy(sheets = c.wb.sheets.toMutableList().also { it[i] = s.copy(rows = rows) }))
        }
    }

    fun setCell(r: Int, c: Int, v: String) = sheet { rows ->
        while (rows.size <= r) rows.add(mutableListOf())
        val row = rows[r]
        while (row.size <= c) row.add("")
        row[c] = v
    }
    fun insertRow(at: Int) = sheet { rows -> rows.add(at.coerceIn(0, rows.size), MutableList(rows.firstOrNull()?.size ?: 1) { "" }) }
    fun deleteRow(r: Int) = sheet { rows -> if (r in rows.indices) rows.removeAt(r) }
    fun insertColumn(at: Int) = sheet { rows -> if (rows.isEmpty()) rows.add(mutableListOf("")) else rows.forEach { it.add(at.coerceIn(0, it.size), "") } }
    fun deleteColumn(c: Int) = sheet { rows -> rows.forEach { if (c in it.indices) it.removeAt(c) } }

    /** Sắp xếp theo cột (giữ hàng tiêu đề đầu tiên). Số được so sánh theo giá trị. */
    fun sortBy(col: Int, ascending: Boolean, hasHeader: Boolean) = sheet { rows ->
        if (rows.size < 2) return@sheet
        val head = if (hasHeader) listOf(rows.first()) else emptyList()
        val body = if (hasHeader) rows.drop(1) else rows.toList()
        val coll = java.text.Collator.getInstance(java.util.Locale("vi", "VN"))
        val sorted = body.sortedWith { a, b ->
            val x = a.getOrNull(col).orEmpty(); val y = b.getOrNull(col).orEmpty()
            val nx = x.replace(',', '.').toDoubleOrNull(); val ny = y.replace(',', '.').toDoubleOrNull()
            val cmp = if (nx != null && ny != null) nx.compareTo(ny) else coll.compare(x, y)
            if (ascending) cmp else -cmp
        }
        rows.clear(); rows.addAll(head + sorted)
    }

    fun addSheet() = mutate { c ->
        if (c !is OfficeContent.Sheets) c else OfficeContent.Sheets(c.wb.copy(sheets = c.wb.sheets + Sheet("Sheet${c.wb.sheets.size + 1}", listOf(listOf("", "", "")))))
    }

    // ---------------- Lưu (luôn là tệp mới) ----------------
    fun saveAs(format: SaveFormat, name: String) {
        val c = _ui.value.content ?: return
        viewModelScope.launch {
            _ui.update { it.copy(saving = true) }
            val result = withContext(Dispatchers.IO) {
                runCatching {
                    val dir = File(context.filesDir, "converted").apply { mkdirs() }
                    var f = File(dir, "${name.replace(Regex("""[\\/:*?"<>|]"""), "_")}.${format.ext}")
                    var k = 2
                    while (f.exists()) f = File(dir, "$name ($k).${format.ext}").also { k++ }
                    f.outputStream().buffered().use { os ->
                        when {
                            c is OfficeContent.Word && format == SaveFormat.DOCX -> RichDocxWriter.write(c.doc, os)
                            c is OfficeContent.Word && format == SaveFormat.PDF -> pdfWriter.document(c.doc, os)
                            c is OfficeContent.Word && format == SaveFormat.HTML -> OfficeTextWriters.html(c.doc, os)
                            c is OfficeContent.Sheets && format == SaveFormat.XLSX -> XlsxWriter.writeSheets(c.wb.sheets.map { it.name to it.rows }, os, headerBold = false)
                            c is OfficeContent.Sheets && format == SaveFormat.CSV -> OfficeTextWriters.csv(c.wb.sheets[_ui.value.sheet.coerceIn(0, c.wb.sheets.lastIndex)].evaluated(), os)
                            c is OfficeContent.Sheets && format == SaveFormat.PDF -> pdfWriter.workbook(Workbook(c.wb.sheets.map { it.evaluated() }), os)
                            c is OfficeContent.Slides && format == SaveFormat.PDF -> pdfWriter.presentation(c.p, os)
                            else -> error("unsupported")
                        }
                    }
                    f
                }.getOrNull()
            }
            if (result == null) {
                _ui.update { it.copy(saving = false) }
                _events.send(OfficeEvent.Failed)
            } else {
                val newId = repo.registerOwnFile(Uri.fromFile(result).toString(), DocSource.EDITED, result.name)
                history.log(newId, result.name, HistoryAction.CONVERT)
                _ui.update { it.copy(saving = false, dirty = false) }
                _events.send(OfficeEvent.Saved(newId))
            }
        }
    }

    override fun onCleared() { mediaDir.deleteRecursively() }
}

/** Bảng đã tính giá trị công thức (để xuất CSV / PDF). */
fun Sheet.evaluated(): Sheet {
    val cell = { r: Int, c: Int -> rows.getOrNull(r)?.getOrNull(c).orEmpty() }
    return copy(rows = rows.map { row -> row.map { com.vigo.docs.domain.office.Formula.display(it, cell) } })
}
