package com.vigo.docs.data.ocr

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import com.vigo.docs.core.common.IoDispatcher
import com.vigo.docs.domain.model.DocSource
import com.vigo.docs.domain.model.HistoryAction
import com.vigo.docs.domain.ocr.ExportFormat
import com.vigo.docs.domain.ocr.ExportRequest
import com.vigo.docs.domain.ocr.ExportResult
import com.vigo.docs.domain.ocr.OcrDocument
import com.vigo.docs.domain.ocr.OcrExporter
import com.vigo.docs.domain.ocr.OcrPage
import com.vigo.docs.domain.ocr.OcrRepository
import com.vigo.docs.domain.repository.DocumentRepository
import com.vigo.docs.domain.repository.HistoryRepository
import com.vigo.docs.services.conversion.DocxWriter
import com.vigo.docs.services.conversion.SearchablePdfWriter
import com.vigo.docs.services.conversion.TxtWriter
import com.vigo.docs.services.conversion.XlsxWriter
import com.vigo.docs.services.ocr.ImageTools
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.withContext
import java.io.File
import java.io.IOException
import javax.inject.Inject
import javax.inject.Singleton

internal fun exportsDir(context: Context) = File(context.filesDir, "exports").apply { mkdirs() }

/** Tên tệp an toàn, không trùng trong thư mục. */
internal fun uniqueFile(dir: File, baseName: String, ext: String): File {
    val safe = baseName.replace(Regex("""[\\/:*?"<>|\u0000-\u001F]"""), "_").trim().ifEmpty { "VIGO" }.take(100)
    var f = File(dir, "$safe.$ext")
    var n = 2
    while (f.exists()) f = File(dir, "$safe ($n).$ext").also { n++ }
    return f
}

@Singleton
class OcrExporterImpl @Inject constructor(
    @ApplicationContext private val context: Context,
    private val ocrRepo: OcrRepository,
    private val documents: DocumentRepository,
    private val history: HistoryRepository,
    private val pdfWriter: SearchablePdfWriter,
    @IoDispatcher private val io: CoroutineDispatcher,
) : OcrExporter {

    override suspend fun estimateSize(ocrId: Long, format: ExportFormat): Long? = withContext(io) {
        val doc = ocrRepo.load(ocrId) ?: return@withContext null
        val textBytes = doc.plainText().toByteArray().size.toLong()
        when (format) {
            ExportFormat.TXT -> textBytes + 3
            ExportFormat.DOCX, ExportFormat.XLSX -> textBytes / 2 + 4_000
            ExportFormat.PDF_SEARCHABLE -> doc.pages.sumOf { File(it.imagePath).length() } + textBytes + 400_000
            ExportFormat.PDF_CLEAN -> doc.pages.sumOf { File(it.cleanImagePath ?: it.imagePath).length() } * 6 / 10 + textBytes + 400_000
        }
    }

    override suspend fun export(request: ExportRequest): ExportResult = withContext(io) {
        val doc = ocrRepo.load(request.ocrId) ?: throw IOException("OCR result not found")
        val ext = request.format.extension
        val out = uniqueFile(exportsDir(context), request.fileName, ext)
        try {
            out.outputStream().buffered().use { os ->
                when (request.format) {
                    ExportFormat.TXT -> TxtWriter.write(doc, os)
                    ExportFormat.DOCX -> DocxWriter.write(doc, os, preserveLayout = true)
                    ExportFormat.XLSX -> XlsxWriter.write(doc, os)
                    ExportFormat.PDF_SEARCHABLE -> pdfWriter.write(doc, os) { page -> loadPage(page.imagePath) }
                    ExportFormat.PDF_CLEAN -> pdfWriter.write(doc, os, jpegQuality = 0.72f) { page -> cleanPage(page) }
                }
            }
        } catch (e: Throwable) {
            out.delete()
            throw e
        }

        val result = if (request.targetUri != null) {
            // Người dùng chọn nơi lưu: chép sang đó, giữ bản trong "Tệp đã xuất" để mở lại nhanh
            val target = Uri.parse(request.targetUri)
            context.contentResolver.openOutputStream(target, "wt")?.use { os -> out.inputStream().use { it.copyTo(os) } }
                ?: throw IOException("cannot write target")
            val id = documents.registerOwnFile(target.toString(), DocSource.EXPORTED, out.name)
            out.delete()
            ExportResult(id, target.toString(), sizeOf(target, out))
        } else {
            val id = documents.registerOwnFile(Uri.fromFile(out).toString(), DocSource.EXPORTED, out.name)
            ExportResult(id, Uri.fromFile(out).toString(), out.length())
        }
        history.log(result.documentId, out.name, HistoryAction.EXPORT)
        result
    }

    private fun sizeOf(target: Uri, fallback: File): Long =
        runCatching { context.contentResolver.openFileDescriptor(target, "r")?.use { it.statSize } }.getOrNull() ?: fallback.length()

    private fun loadPage(path: String): Bitmap {
        val opts = BitmapFactory.Options().apply { inPreferredConfig = Bitmap.Config.ARGB_8888 }
        return BitmapFactory.decodeFile(path, opts) ?: throw IOException("page image missing")
    }

    private fun cleanPage(page: OcrPage): Bitmap {
        page.cleanImagePath?.let { p -> if (File(p).exists()) return loadPage(p) }
        val src = loadPage(page.imagePath)
        return ImageTools.clean(src).also { src.recycle() }
    }
}

