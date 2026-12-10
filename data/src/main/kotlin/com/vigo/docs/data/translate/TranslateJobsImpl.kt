package com.vigo.docs.data.translate

import android.content.Context
import android.net.Uri
import com.vigo.docs.core.common.ApplicationScope
import com.vigo.docs.core.common.SafeLog
import com.vigo.docs.data.ocr.uniqueFile
import com.vigo.docs.domain.model.DocFormat
import com.vigo.docs.domain.model.DocSource
import com.vigo.docs.domain.model.HistoryAction
import com.vigo.docs.domain.model.ViewerKind
import com.vigo.docs.domain.ocr.BlockType
import com.vigo.docs.domain.ocr.JobStatus
import com.vigo.docs.domain.ocr.LayoutAnalyzer
import com.vigo.docs.domain.ocr.OcrDocument
import com.vigo.docs.domain.ocr.OcrLanguage
import com.vigo.docs.domain.ocr.OcrRepository
import com.vigo.docs.domain.office.DocNode
import com.vigo.docs.domain.office.Formula
import com.vigo.docs.domain.office.ImageNode
import com.vigo.docs.domain.office.PageBreakNode
import com.vigo.docs.domain.office.ParaAlign
import com.vigo.docs.domain.office.Paragraph
import com.vigo.docs.domain.office.Presentation
import com.vigo.docs.domain.office.RichDocument
import com.vigo.docs.domain.office.Sheet
import com.vigo.docs.domain.office.SlideItem
import com.vigo.docs.domain.office.TableNode
import com.vigo.docs.domain.office.TextRun
import com.vigo.docs.domain.office.Workbook
import com.vigo.docs.domain.pdf.PageRanges
import com.vigo.docs.domain.repository.DocumentRepository
import com.vigo.docs.domain.repository.HistoryRepository
import com.vigo.docs.domain.translate.LanguageUnknownException
import com.vigo.docs.domain.translate.ModelMissingException
import com.vigo.docs.domain.translate.TranslateJob
import com.vigo.docs.domain.translate.TranslateJobs
import com.vigo.docs.domain.translate.TranslateOutput
import com.vigo.docs.domain.translate.TranslateRequest
import com.vigo.docs.domain.translate.TranslateSource
import com.vigo.docs.domain.translate.TranslationEngine
import com.vigo.docs.domain.util.CsvFormat
import com.vigo.docs.domain.util.TextDecoding
import com.vigo.docs.services.conversion.OfficePdfWriter
import com.vigo.docs.services.conversion.OfficeReader
import com.vigo.docs.services.conversion.OfficeTextWriters
import com.vigo.docs.services.conversion.RichDocxWriter
import com.vigo.docs.services.conversion.XlsxWriter
import com.vigo.docs.services.ocr.ImageTools
import com.vigo.docs.services.ocr.OcrEngine
import com.vigo.docs.services.pdf.PdfPasswordCache
import com.vigo.docs.services.pdf.PdfPasswordRequiredException
import com.vigo.docs.services.pdf.PdfService
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.io.File
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.coroutines.coroutineContext
import kotlin.math.roundToInt

class TranslateFailure(message: String) : Exception(message)

/** Nội dung có cấu trúc để dịch. */
private sealed interface Content {
    data class Doc(val doc: RichDocument) : Content
    data class Book(val wb: Workbook) : Content
    data class Deck(val p: Presentation) : Content
}

/**
 * Dịch tài liệu chạy nền, trên thiết bị. Giữ cấu trúc: tiêu đề, đoạn, danh sách, bảng, ảnh, ngắt trang,
 * ô bảng tính (bỏ qua số & công thức), khung chữ trên slide.
 */
@Singleton
class TranslateJobsImpl @Inject constructor(
    @ApplicationContext private val context: Context,
    @ApplicationScope private val scope: CoroutineScope,
    private val engine: TranslationEngine,
    private val documents: DocumentRepository,
    private val ocrRepo: OcrRepository,
    private val history: HistoryRepository,
    private val pdf: PdfService,
    private val ocr: OcrEngine,
    private val officePdf: OfficePdfWriter,
) : TranslateJobs {

    private val _jobs = MutableStateFlow<Map<String, TranslateJob>>(emptyMap())
    override val jobs: StateFlow<Map<String, TranslateJob>> = _jobs.asStateFlow()
    private val running = ConcurrentHashMap<String, Job>()
    private val queue = Mutex()
    private val tmpDir get() = File(context.cacheDir, "translate").apply { mkdirs() }
    private val outDir get() = File(context.filesDir, "converted").apply { mkdirs() }

    override fun start(request: TranslateRequest): String {
        val id = UUID.randomUUID().toString()
        _jobs.update { it + (id to TranslateJob(id, request.name, 0, 0, JobStatus.QUEUED)) }
        val job = scope.launch(Dispatchers.Default, start = CoroutineStart.LAZY) {
            try {
                queue.withLock {
                    try {
                        update(id) { it.copy(status = JobStatus.RUNNING) }
                        val out = run(id, request)
                        update(id) { it.copy(status = JobStatus.DONE, outputId = out, done = it.total) }
                        history.log(out, request.name, HistoryAction.TRANSLATE)
                    } finally {
                        tmpDir.listFiles()?.forEach { it.deleteRecursively() }
                    }
                }
            } catch (e: CancellationException) {
                update(id) { it.copy(status = JobStatus.CANCELLED) }
            } catch (e: ModelMissingException) {
                update(id) { it.copy(status = JobStatus.FAILED, error = "MODELS:" + e.languages.joinToString(",")) }
            } catch (e: LanguageUnknownException) {
                update(id) { it.copy(status = JobStatus.FAILED, error = "UNKNOWN_LANG") }
            } catch (e: TranslateFailure) {
                update(id) { it.copy(status = JobStatus.FAILED, error = e.message) }
            } catch (e: Throwable) {
                SafeLog.e("translate failed", e)
                update(id) { it.copy(status = JobStatus.FAILED, error = "GENERIC") }
            } finally {
                running.remove(id)
            }
        }
        running[id] = job
        job.start()
        return id
    }

    override fun cancel(id: String) { running[id]?.cancel() }
    override fun dismiss(id: String) = _jobs.update { it - id }
    private fun update(id: String, f: (TranslateJob) -> TranslateJob) = _jobs.update { m -> m[id]?.let { m + (id to f(it)) } ?: m }

    // ------------------------------------------------------------------

    private suspend fun run(id: String, r: TranslateRequest): Long {
        val content = load(r)
        val sample = sampleText(content)
        val from = r.from ?: engine.detect(sample) ?: throw LanguageUnknownException()
        // Dịch sang chính ngôn ngữ của tài liệu thì vô nghĩa → báo rõ thay vì tạo bản sao y hệt
        if (from == r.to) throw TranslateFailure("SAME_LANG:$from")
        update(id) { it.copy(detected = from, total = countUnits(content)) }

        suspend fun tr(text: String): String {
            coroutineContext.ensureActive()
            val out = if (text.isBlank() || isNonText(text)) text else engine.translate(text, from, r.to)
            update(id) { it.copy(done = it.done + 1) }
            return out
        }

        val translated: Content = when (content) {
            is Content.Doc -> Content.Doc(translateDoc(content.doc, r.bilingual) { tr(it) })
            is Content.Book -> Content.Book(Workbook(content.wb.sheets.map { s ->
                Sheet(s.name, s.rows.map { row -> row.map { v -> if (v.isBlank() || Formula.isFormula(v) || isNonText(v)) v else tr(v).let { t -> if (r.bilingual) "$v\n$t" else t } } })
            }))
            is Content.Deck -> Content.Deck(content.p.copy(slides = content.p.slides.map { sl ->
                sl.copy(items = sl.items.map { item ->
                    if (item is SlideItem.TextBox) item.copy(paragraphs = item.paragraphs.map { p -> p.copy(runs = listOf(firstStyle(p).copy(text = tr(p.text)))) }) else item
                })
            }))
        }

        val output = when (translated) {
            is Content.Book -> if (r.output == TranslateOutput.PDF) TranslateOutput.PDF else TranslateOutput.XLSX
            is Content.Deck -> TranslateOutput.PDF
            is Content.Doc -> if (r.output == TranslateOutput.XLSX) TranslateOutput.DOCX else r.output
        }
        val f = uniqueFile(outDir, r.name, output.ext)
        f.outputStream().buffered().use { os ->
            when (translated) {
                is Content.Doc -> when (output) {
                    TranslateOutput.DOCX -> RichDocxWriter.write(translated.doc, os)
                    TranslateOutput.PDF -> officePdf.document(translated.doc, os)
                    else -> OfficeTextWriters.txt(translated.doc, os)
                }
                is Content.Book -> if (output == TranslateOutput.PDF) officePdf.workbook(translated.wb, os)
                else XlsxWriter.writeSheets(translated.wb.sheets.map { it.name to it.rows }, os, headerBold = false)
                is Content.Deck -> officePdf.presentation(translated.p, os)
            }
        }
        return documents.registerOwnFile(Uri.fromFile(f).toString(), DocSource.EXPORTED, f.name)
    }

    /** Số, ngày, mã… không cần dịch. */
    private fun isNonText(s: String) = s.none { it.isLetter() }

    private fun firstStyle(p: Paragraph) = (p.runs.firstOrNull { it.text.isNotBlank() } ?: p.runs.firstOrNull() ?: TextRun("")).copy(text = "")

    private suspend fun translateDoc(doc: RichDocument, bilingual: Boolean, tr: suspend (String) -> String): RichDocument {
        val out = mutableListOf<DocNode>()
        suspend fun para(p: Paragraph): List<Paragraph> {
            val t = tr(p.text)
            val translated = p.copy(runs = listOf(firstStyle(p).copy(text = t)))
            return if (!bilingual || p.text.isBlank()) listOf(translated)
            else listOf(p, translated.copy(headingLevel = 0, runs = listOf(TextRun(t, italic = true, colorArgb = 0xFF2F4FD0.toInt(), sizePt = p.runs.firstNotNullOfOrNull { it.sizePt }))))
        }
        for (n in doc.nodes) {
            when (n) {
                is Paragraph -> out += para(n)
                is TableNode -> out += TableNode(n.rows.map { row -> row.map { cell -> cell.flatMap { para(it) } } })
                is ImageNode, PageBreakNode -> out += n
            }
        }
        return doc.copy(nodes = out)
    }

    private fun countUnits(c: Content): Int = when (c) {
        is Content.Doc -> c.doc.nodes.sumOf { n -> when (n) { is Paragraph -> 1; is TableNode -> n.rows.sumOf { r -> r.sumOf { it.size } }; else -> 0 }.toInt() }
        is Content.Book -> c.wb.sheets.sumOf { s -> s.rows.sumOf { r -> r.count { it.isNotBlank() && !Formula.isFormula(it) && !isNonText(it) } } }
        is Content.Deck -> c.p.slides.sumOf { s -> s.items.filterIsInstance<SlideItem.TextBox>().sumOf { it.paragraphs.size } }
    }

    private fun sampleText(c: Content): String = when (c) {
        is Content.Doc -> c.doc.plainText()
        is Content.Book -> c.wb.sheets.flatMap { it.rows.flatten() }.filter { !isNonText(it) }.joinToString(" ")
        is Content.Deck -> c.p.slides.flatMap { s -> s.items.filterIsInstance<SlideItem.TextBox>().flatMap { it.paragraphs.map { p -> p.text } } }.joinToString(" ")
    }.take(3000)

    // ---------------- đọc nguồn ----------------

    private suspend fun load(r: TranslateRequest): Content = when (val s = r.source) {
        is TranslateSource.PlainText -> Content.Doc(OfficeReader.textToDocument(s.text, r.name))
        is TranslateSource.OcrResult -> Content.Doc(fromOcr(ocrRepo.load(s.ocrId) ?: throw TranslateFailure("NOT_FOUND")))
        is TranslateSource.LibraryDocument -> {
            val d = documents.getDocument(s.documentId) ?: throw TranslateFailure("NOT_FOUND")
            fun temp(): File {
                val f = File(tmpDir, UUID.randomUUID().toString())
                context.contentResolver.openInputStream(Uri.parse(d.uri))?.use { i -> f.outputStream().use { i.copyTo(it) } } ?: throw TranslateFailure("READ")
                return f
            }
            val title = d.name.substringBeforeLast('.')
            try {
                when {
                    d.format == DocFormat.PDF -> Content.Doc(fromPdf(d.uri, title, r.pageRange))
                    d.format == DocFormat.DOCX -> Content.Doc(OfficeReader.readDocx(temp(), title, File(tmpDir, "media")))
                    d.format == DocFormat.XLSX -> Content.Book(OfficeReader.readXlsx(temp()))
                    d.format == DocFormat.CSV -> Content.Book(Workbook(listOf(Sheet(title.take(31), CsvFormat.parse(TextDecoding.decode(temp().readBytes()))))))
                    d.format == DocFormat.PPTX -> Content.Deck(OfficeReader.readPptx(temp(), File(tmpDir, "media")))
                    d.format == DocFormat.TXT || d.format == DocFormat.HTML ->
                        Content.Doc(OfficeReader.textToDocument(TextDecoding.decode(temp().readBytes()).let { if (d.format == DocFormat.HTML) stripHtml(it) else it }, title))
                    d.format.viewer == ViewerKind.IMAGE -> Content.Doc(fromImage(d.uri, title))
                    else -> throw TranslateFailure("UNSUPPORTED")
                }
            } catch (e: TranslateFailure) {
                throw e
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                SafeLog.w("translate load failed", e)
                throw TranslateFailure("PARSE")
            }
        }
    }

    private fun stripHtml(s: String) = s.replace(Regex("(?is)<(script|style).*?</\\1>"), " ")
        .replace(Regex("(?i)<br\\s*/?>|</p>|</h[1-6]>|</li>|</div>"), "\n").replace(Regex("<[^>]+>"), "")
        .replace("&nbsp;", " ").replace("&amp;", "&").replace("&lt;", "<").replace("&gt;", ">").replace("&quot;", "\"")

    private fun fromOcr(o: OcrDocument): RichDocument {
        val nodes = mutableListOf<DocNode>()
        o.pages.forEachIndexed { i, p ->
            if (i > 0) nodes += PageBreakNode
            for (b in p.blocks) {
                if (b.type == BlockType.PAGE_NUMBER) continue
                val t = b.table
                if (b.type == BlockType.TABLE && t != null) {
                    nodes += TableNode((0 until t.rows).map { r -> (0 until t.cols).map { c -> listOf(Paragraph(listOf(TextRun(t.text(r, c))))) } })
                } else {
                    val text = if (b.type == BlockType.PARAGRAPH && b.lines.size > 1 && b.text == b.originalText) b.text.replace('\n', ' ') else b.text
                    nodes += Paragraph(
                        listOf(TextRun(text)),
                        headingLevel = if (b.type == BlockType.HEADING) 2 else 0,
                        align = when (b.style.align) { com.vigo.docs.domain.ocr.Align.CENTER -> ParaAlign.CENTER; com.vigo.docs.domain.ocr.Align.RIGHT -> ParaAlign.RIGHT; else -> ParaAlign.LEFT },
                    )
                }
            }
        }
        return RichDocument(o.title, nodes)
    }

    private suspend fun fromImage(uri: String, title: String): RichDocument {
        val bmp = ImageTools.decode(context, Uri.parse(uri)) ?: throw TranslateFailure("READ")
        try {
            val blocks = LayoutAnalyzer.analyze(bmp.width, bmp.height, ocr.recognize(bmp, OcrLanguage.LATIN), "img")
            val now = System.currentTimeMillis()
            return fromOcr(OcrDocument(title = title, pages = listOf(com.vigo.docs.domain.ocr.OcrPage("img", "", bmp.width, bmp.height, blocks)), createdAt = now, updatedAt = now))
        } finally {
            bmp.recycle()
        }
    }

    /** PDF: lớp chữ thật nếu có; trang scan thì OCR. Mỗi trang PDF → một trang trong bản dịch. */
    private suspend fun fromPdf(uri: String, title: String, range: String): RichDocument {
        val session = try { pdf.open(uri, PdfPasswordCache.get(uri)) } catch (e: PdfPasswordRequiredException) { throw TranslateFailure("PASSWORD") }
        try {
            val pages = if (range.isBlank()) (0 until session.pageCount).toList() else PageRanges.parse(range, session.pageCount) ?: throw TranslateFailure("RANGE")
            val nodes = mutableListOf<DocNode>()
            for ((k, p) in pages.withIndex()) {
                coroutineContext.ensureActive()
                if (k > 0) nodes += PageBreakNode
                val paras = runCatching { session.pageParagraphs(p) }.getOrDefault(emptyList())
                if (paras.sumOf { it.length } >= 20) {
                    paras.forEach { t ->
                        val flat = t.replace(Regex("\\s*\\n\\s*"), " ")
                        val heading = flat.length < 90 && !flat.endsWith('.') && flat.count { it.isUpperCase() } > flat.count { it.isLetter() } * 0.6
                        nodes += Paragraph(listOf(TextRun(flat)), headingLevel = if (heading) 2 else 0)
                    }
                } else {
                    val size = session.pageSizes[p]
                    val bmp = session.render(p, (size.widthPt * 2.5f).roundToInt().coerceIn(1200, 2400))
                    try {
                        val blocks = LayoutAnalyzer.analyze(bmp.width, bmp.height, ocr.recognize(bmp, OcrLanguage.LATIN), "p$p")
                        val now = System.currentTimeMillis()
                        nodes += fromOcr(OcrDocument(title = title, pages = listOf(com.vigo.docs.domain.ocr.OcrPage("p$p", "", bmp.width, bmp.height, blocks)), createdAt = now, updatedAt = now)).nodes
                    } finally {
                        bmp.recycle()
                    }
                }
            }
            return RichDocument(title, nodes)
        } finally {
            session.close()
        }
    }
}
