package com.vigo.docs.data.convert

import android.content.Context
import android.graphics.Bitmap
import android.net.Uri
import android.provider.DocumentsContract
import com.vigo.docs.core.common.ApplicationScope
import com.vigo.docs.core.common.SafeLog
import com.vigo.docs.data.ocr.uniqueFile
import com.vigo.docs.domain.convert.ConversionType
import com.vigo.docs.domain.convert.ConvertInput
import com.vigo.docs.domain.convert.ConvertJob
import com.vigo.docs.domain.convert.ConvertJobs
import com.vigo.docs.domain.convert.ConvertRequest
import com.vigo.docs.domain.convert.ImagePageSize
import com.vigo.docs.domain.model.DocSource
import com.vigo.docs.domain.model.HistoryAction
import com.vigo.docs.domain.ocr.BlockType
import com.vigo.docs.domain.ocr.Box
import com.vigo.docs.domain.ocr.JobStatus
import com.vigo.docs.domain.ocr.LayoutAnalyzer
import com.vigo.docs.domain.ocr.OcrBlock
import com.vigo.docs.domain.ocr.OcrDocument
import com.vigo.docs.domain.ocr.OcrLanguage
import com.vigo.docs.domain.ocr.OcrPage
import com.vigo.docs.domain.office.Sheet
import com.vigo.docs.domain.office.Workbook
import com.vigo.docs.domain.pdf.PageRanges
import com.vigo.docs.domain.repository.DocumentRepository
import com.vigo.docs.domain.repository.HistoryRepository
import com.vigo.docs.domain.util.CsvFormat
import com.vigo.docs.domain.util.TextDecoding
import com.vigo.docs.services.conversion.DocxWriter
import com.vigo.docs.services.conversion.ImagesToPdfWriter
import com.vigo.docs.services.conversion.OfficePdfWriter
import com.vigo.docs.services.conversion.OfficeReader
import com.vigo.docs.services.conversion.OfficeTextWriters
import com.vigo.docs.services.conversion.PdfPageSize
import com.vigo.docs.services.conversion.TxtWriter
import com.vigo.docs.services.conversion.XlsxWriter
import com.vigo.docs.services.ocr.ImageTools
import com.vigo.docs.services.ocr.OcrEngine
import com.vigo.docs.services.pdf.PdfPasswordCache
import com.vigo.docs.services.pdf.PdfPasswordRequiredException
import com.vigo.docs.services.pdf.PdfService
import com.vigo.docs.services.pdf.PdfTools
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
import java.io.IOException
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.coroutines.coroutineContext
import kotlin.math.roundToInt

class ConvertFailure(message: String) : Exception(message)

/** Hàng đợi chuyển đổi chạy nền (phạm vi ứng dụng), xử lý tuần tự, có tiến trình và huỷ được. */
@Singleton
class ConvertJobsImpl @Inject constructor(
    @ApplicationContext private val context: Context,
    @ApplicationScope private val scope: CoroutineScope,
    private val documents: DocumentRepository,
    private val history: HistoryRepository,
    private val pdf: PdfService,
    private val tools: PdfTools,
    private val ocr: OcrEngine,
    private val imagesToPdf: ImagesToPdfWriter,
    private val officePdf: OfficePdfWriter,
) : ConvertJobs {

    private val _jobs = MutableStateFlow<Map<String, ConvertJob>>(emptyMap())
    override val jobs: StateFlow<Map<String, ConvertJob>> = _jobs.asStateFlow()
    private val running = ConcurrentHashMap<String, Job>()
    private val queue = Mutex()

    private val outDir get() = File(context.filesDir, "converted").apply { mkdirs() }
    private val tmpDir get() = File(context.cacheDir, "convert").apply { mkdirs() }

    override fun start(request: ConvertRequest): String {
        val id = UUID.randomUUID().toString()
        _jobs.update { it + (id to ConvertJob(id, request.outputName, 0, 0, JobStatus.QUEUED)) }
        val job = scope.launch(Dispatchers.Default, start = CoroutineStart.LAZY) {
            try {
                queue.withLock {
                    try {
                        update(id) { it.copy(status = JobStatus.RUNNING) }
                        val outputs = run(id, request)
                        update(id) { it.copy(status = JobStatus.DONE, outputs = outputs, done = it.total) }
                        outputs.firstOrNull()?.let { history.log(it, request.outputName, HistoryAction.CONVERT) }
                    } finally {
                        tmpDir.listFiles()?.forEach { it.deleteRecursively() }
                    }
                }
            } catch (e: CancellationException) {
                update(id) { it.copy(status = JobStatus.CANCELLED) }
            } catch (e: ConvertFailure) {
                update(id) { it.copy(status = JobStatus.FAILED, error = e.message) }
            } catch (e: Throwable) {
                SafeLog.e("convert failed", e)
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

    private fun update(id: String, f: (ConvertJob) -> ConvertJob) = _jobs.update { m -> m[id]?.let { m + (id to f(it)) } ?: m }
    private fun setTotal(id: String, total: Int) = update(id) { it.copy(total = total) }
    private fun tick(id: String) = update(id) { it.copy(done = it.done + 1) }

    private fun open(input: ConvertInput) = context.contentResolver.openInputStream(Uri.parse(input.uri)) ?: throw ConvertFailure("READ")

    /** Chép đầu vào ra tệp tạm (ZipFile cần tệp thật). */
    private fun toTemp(input: ConvertInput): File {
        val f = File(tmpDir, UUID.randomUUID().toString())
        open(input).use { i -> f.outputStream().use { i.copyTo(it) } }
        return f
    }

    private fun base(name: String) = name.substringBeforeLast('.').ifBlank { "VIGO" }

    private suspend fun run(id: String, r: ConvertRequest): List<Long> {
        val produced = mutableListOf<Pair<File, String>>() // tệp + mime
        fun out(name: String, ext: String) = uniqueFile(outDir, name, ext)
        when (r.type) {
            ConversionType.IMAGES_TO_PDF -> {
                setTotal(id, r.inputs.size)
                val size = if (r.options.pageSize == ImagePageSize.A4) PdfPageSize.A4 else PdfPageSize.FIT_IMAGE
                val margin = if (r.options.pageSize == ImagePageSize.A4) 18f else 0f
                val groups = if (r.options.combine) listOf(r.inputs) else r.inputs.map { listOf(it) }
                for (g in groups) {
                    val f = out(if (r.options.combine) r.outputName else base(g.first().name), "pdf")
                    f.outputStream().buffered().use { os ->
                        imagesToPdf.write(g.size, os, size, 0.85f, margin) { i ->
                            val b = ImageTools.decode(context, Uri.parse(g[i].uri), 2600) ?: throw ConvertFailure("READ")
                            tick(id); b
                        }
                    }
                    produced += f to "application/pdf"
                }
            }
            ConversionType.MERGE_PDF -> {
                if (r.inputs.size < 2) throw ConvertFailure("NEED_TWO")
                setTotal(id, 1)
                val f = out(r.outputName, "pdf")
                tools.merge(r.inputs.map { inp -> { open(inp) } }, f)
                tick(id)
                produced += f to "application/pdf"
            }
            ConversionType.PDF_TO_JPG, ConversionType.PDF_TO_PNG -> {
                val png = r.type == ConversionType.PDF_TO_PNG
                for (inp in r.inputs) {
                    val session = openPdf(inp)
                    try {
                        val pages = pagesOf(r.options.pageRange, session.pageCount)
                        update(id) { it.copy(total = it.total + pages.size) }
                        val files = mutableListOf<File>()
                        for (p in pages) {
                            coroutineContext.ensureActive()
                            val size = session.pageSizes[p]
                            val px = (size.widthPt * r.options.dpi / 72f).roundToInt().coerceIn(200, 4000)
                            val bmp = session.render(p, px)
                            val f = File(tmpDir, "${base(inp.name)} - ${p + 1}.${if (png) "png" else "jpg"}")
                            f.outputStream().use { bmp.compress(if (png) Bitmap.CompressFormat.PNG else Bitmap.CompressFormat.JPEG, 90, it) }
                            bmp.recycle()
                            files += f
                            tick(id)
                        }
                        if (files.size > 1 && r.options.zipImages && r.targetTreeUri == null) {
                            val z = out("${base(inp.name)} (ảnh)", "zip")
                            ZipOutputStream(z.outputStream().buffered()).use { zos ->
                                for (f in files) { zos.putNextEntry(ZipEntry(f.name)); f.inputStream().use { it.copyTo(zos) }; zos.closeEntry() }
                            }
                            produced += z to "application/zip"
                        } else {
                            for (f in files) {
                                val dst = out(f.nameWithoutExtension, f.extension)
                                f.renameTo(dst) || run { f.copyTo(dst, true); true }
                                produced += dst to if (png) "image/png" else "image/jpeg"
                            }
                        }
                    } finally {
                        session.close()
                    }
                }
            }
            ConversionType.PDF_TO_DOCX, ConversionType.PDF_TO_TXT, ConversionType.PDF_TO_XLSX -> {
                for (inp in r.inputs) {
                    val doc = pdfToModel(id, inp, r, forceOcr = r.type == ConversionType.PDF_TO_XLSX)
                    val (ext, mime) = when (r.type) {
                        ConversionType.PDF_TO_DOCX -> "docx" to ConversionType.PDF_TO_DOCX.outputMime
                        ConversionType.PDF_TO_XLSX -> "xlsx" to ConversionType.PDF_TO_XLSX.outputMime
                        else -> "txt" to "text/plain"
                    }
                    val f = out(if (r.inputs.size == 1) r.outputName else base(inp.name), ext)
                    f.outputStream().buffered().use { os ->
                        when (r.type) {
                            ConversionType.PDF_TO_DOCX -> DocxWriter.write(doc, os, preserveLayout = false, pageBreaks = true)
                            ConversionType.PDF_TO_XLSX -> XlsxWriter.write(doc, os)
                            else -> TxtWriter.write(doc, os)
                        }
                    }
                    produced += f to mime
                }
            }
            ConversionType.DOCX_TO_PDF, ConversionType.DOCX_TO_TXT, ConversionType.DOCX_TO_HTML -> {
                setTotal(id, r.inputs.size)
                for (inp in r.inputs) {
                    val tmp = toTemp(inp)
                    val doc = try { OfficeReader.readDocx(tmp, base(inp.name), File(tmpDir, "media")) } catch (e: Exception) { throw ConvertFailure("PARSE") }
                    val ext = r.type.outputExt
                    val f = out(if (r.inputs.size == 1) r.outputName else base(inp.name), ext)
                    f.outputStream().buffered().use { os ->
                        when (r.type) {
                            ConversionType.DOCX_TO_PDF -> officePdf.document(doc, os)
                            ConversionType.DOCX_TO_HTML -> OfficeTextWriters.html(doc, os)
                            else -> OfficeTextWriters.txt(doc, os)
                        }
                    }
                    produced += f to r.type.outputMime
                    tick(id)
                }
            }
            ConversionType.XLSX_TO_PDF, ConversionType.XLSX_TO_CSV -> {
                setTotal(id, r.inputs.size)
                for (inp in r.inputs) {
                    val wb = readWorkbook(inp)
                    if (r.type == ConversionType.XLSX_TO_PDF) {
                        val f = out(if (r.inputs.size == 1) r.outputName else base(inp.name), "pdf")
                        f.outputStream().buffered().use { officePdf.workbook(wb, it) }
                        produced += f to "application/pdf"
                    } else {
                        for (s in wb.sheets) {
                            val name = if (wb.sheets.size == 1) base(inp.name) else "${base(inp.name)} - ${s.name}"
                            val f = out(name, "csv")
                            f.outputStream().buffered().use { OfficeTextWriters.csv(s, it) }
                            produced += f to "text/csv"
                        }
                    }
                    tick(id)
                }
            }
            ConversionType.CSV_TO_XLSX -> {
                setTotal(id, r.inputs.size)
                for (inp in r.inputs) {
                    val rows = CsvFormat.parse(TextDecoding.decode(open(inp).use { it.readBytes() }))
                    val f = out(if (r.inputs.size == 1) r.outputName else base(inp.name), "xlsx")
                    f.outputStream().buffered().use { XlsxWriter.writeSheets(listOf(base(inp.name).take(31) to rows), it) }
                    produced += f to r.type.outputMime
                    tick(id)
                }
            }
            ConversionType.PPTX_TO_PDF -> {
                setTotal(id, r.inputs.size)
                for (inp in r.inputs) {
                    val tmp = toTemp(inp)
                    val p = try { OfficeReader.readPptx(tmp, File(tmpDir, "media")) } catch (e: Exception) { throw ConvertFailure("PARSE") }
                    val f = out(if (r.inputs.size == 1) r.outputName else base(inp.name), "pdf")
                    f.outputStream().buffered().use { officePdf.presentation(p, it) }
                    produced += f to "application/pdf"
                    tick(id)
                }
            }
            ConversionType.TXT_TO_PDF -> {
                setTotal(id, r.inputs.size)
                for (inp in r.inputs) {
                    val text = TextDecoding.decode(open(inp).use { it.readBytes() })
                    val f = out(if (r.inputs.size == 1) r.outputName else base(inp.name), "pdf")
                    f.outputStream().buffered().use { officePdf.document(OfficeReader.textToDocument(text, base(inp.name)), it) }
                    produced += f to "application/pdf"
                    tick(id)
                }
            }
        }
        return deliver(produced, r.targetTreeUri)
    }

    private fun readWorkbook(inp: ConvertInput): Workbook =
        if (inp.name.endsWith(".csv", true) || inp.format == com.vigo.docs.domain.model.DocFormat.CSV) {
            Workbook(listOf(Sheet(base(inp.name), CsvFormat.parse(TextDecoding.decode(open(inp).use { it.readBytes() })))))
        } else {
            val tmp = toTemp(inp)
            try { OfficeReader.readXlsx(tmp) } catch (e: Exception) { throw ConvertFailure("PARSE") }
        }

    private suspend fun openPdf(inp: ConvertInput) = try {
        pdf.open(inp.uri, PdfPasswordCache.get(inp.uri))
    } catch (e: PdfPasswordRequiredException) {
        throw ConvertFailure("PASSWORD")
    } catch (e: Exception) {
        throw ConvertFailure("READ")
    }

    private fun pagesOf(range: String, count: Int): List<Int> =
        if (range.isBlank()) (0 until count).toList() else PageRanges.parse(range, count) ?: throw ConvertFailure("RANGE")

    /**
     * PDF → mô hình văn bản: trang có lớp chữ thì lấy chữ thật (chính xác, nhanh);
     * trang ảnh scan (hoặc khi cần dựng bảng) thì nhận dạng OCR trên thiết bị.
     */
    private suspend fun pdfToModel(id: String, inp: ConvertInput, r: ConvertRequest, forceOcr: Boolean): OcrDocument {
        val session = openPdf(inp)
        try {
            val pages = pagesOf(r.options.pageRange, session.pageCount)
            update(id) { it.copy(total = it.total + pages.size) }
            val out = mutableListOf<OcrPage>()
            for (p in pages) {
                coroutineContext.ensureActive()
                val paragraphs = if (forceOcr) emptyList() else runCatching { session.pageParagraphs(p) }.getOrDefault(emptyList())
                if (paragraphs.sumOf { it.length } >= 20) {
                    out += OcrPage(
                        "p$p", "", 0, 0,
                        paragraphs.mapIndexed { i, t ->
                            val heading = t.length < 90 && !t.trimEnd().endsWith('.') && t.count { it.isUpperCase() } > t.count { it.isLetter() } * 0.6
                            OcrBlock("p$p-$i", if (heading) BlockType.HEADING else BlockType.PARAGRAPH, Box(0, 0, 0, 0), t, t)
                        },
                    )
                } else {
                    val size = session.pageSizes[p]
                    val bmp = session.render(p, (size.widthPt * 2.5f).roundToInt().coerceIn(1200, 2400))
                    try {
                        val raw = ocr.recognize(bmp, OcrLanguage.LATIN)
                        out += OcrPage("p$p", "", bmp.width, bmp.height, LayoutAnalyzer.analyze(bmp.width, bmp.height, raw, "p$p"))
                    } finally {
                        bmp.recycle()
                    }
                }
                tick(id)
            }
            val now = System.currentTimeMillis()
            return OcrDocument(title = base(inp.name), pages = out, createdAt = now, updatedAt = now)
        } finally {
            session.close()
        }
    }

    /** Đăng ký kết quả vào thư viện, hoặc ghi vào thư mục người dùng chọn. */
    private suspend fun deliver(files: List<Pair<File, String>>, treeUri: String?): List<Long> {
        if (treeUri == null) return files.map { (f, _) -> documents.registerOwnFile(Uri.fromFile(f).toString(), DocSource.EXPORTED, f.name) }
        val tree = Uri.parse(treeUri)
        val parent = DocumentsContract.buildDocumentUriUsingTree(tree, DocumentsContract.getTreeDocumentId(tree))
        return files.map { (f, mime) ->
            val target = DocumentsContract.createDocument(context.contentResolver, parent, mime, f.name) ?: throw IOException("create")
            context.contentResolver.openOutputStream(target, "w")?.use { os -> f.inputStream().use { it.copyTo(os) } } ?: throw IOException("write")
            val id = documents.registerOwnFile(target.toString(), DocSource.EXPORTED, f.name)
            f.delete()
            id
        }
    }
}
