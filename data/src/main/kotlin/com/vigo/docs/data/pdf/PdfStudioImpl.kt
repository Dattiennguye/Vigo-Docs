package com.vigo.docs.data.pdf

import android.content.Context
import android.net.Uri
import com.vigo.docs.core.common.IoDispatcher
import com.vigo.docs.data.ocr.uniqueFile
import com.vigo.docs.domain.model.DocFormat
import com.vigo.docs.domain.model.DocSource
import com.vigo.docs.domain.model.HistoryAction
import com.vigo.docs.domain.pdf.PdfOp
import com.vigo.docs.domain.pdf.PdfStudio
import com.vigo.docs.domain.pdf.Protection
import com.vigo.docs.domain.pdf.WorkingPdf
import com.vigo.docs.domain.repository.DocumentRepository
import com.vigo.docs.domain.repository.HistoryRepository
import com.vigo.docs.services.ocr.ImageTools
import com.vigo.docs.services.pdf.PdfPasswordCache
import com.vigo.docs.services.pdf.PdfPasswordRequiredException
import com.vigo.docs.services.pdf.PdfTools
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.withContext
import java.io.File
import java.io.IOException
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton

internal fun convertedDir(context: Context) = File(context.filesDir, "converted").apply { mkdirs() }

@Singleton
class PdfStudioImpl @Inject constructor(
    @ApplicationContext private val context: Context,
    private val tools: PdfTools,
    private val documents: DocumentRepository,
    private val history: HistoryRepository,
    @IoDispatcher private val io: CoroutineDispatcher,
) : PdfStudio {

    private fun sessionDir(path: String) = File(path).parentFile!!

    override suspend fun open(documentId: Long, password: String?): WorkingPdf = withContext(io) {
        val doc = documents.getDocument(documentId) ?: throw IOException("not found")
        require(doc.format == DocFormat.PDF) { "not a pdf" }
        val dir = File(context.cacheDir, "pdf-studio/${UUID.randomUUID().toString().take(8)}").apply { mkdirs() }
        val v0 = File(dir, "v0.pdf")
        val pw = password ?: PdfPasswordCache.get(doc.uri)
        val input = context.contentResolver.openInputStream(Uri.parse(doc.uri)) ?: throw IOException("cannot read")
        val encrypted = try {
            input.use { tools.copyDecrypted(it, pw, v0) }
            pw != null
        } catch (e: com.vigo.docs.services.pdf.PdfWrongPasswordException) {
            dir.deleteRecursively()
            if (pw == null) throw PdfPasswordRequiredException() else throw e
        }
        if (password != null) PdfPasswordCache.put(doc.uri, password)
        WorkingPdf(doc.id, doc.name.substringBeforeLast('.'), v0.absolutePath, tools.pageCount(v0), 0, encrypted)
    }

    override suspend fun apply(work: WorkingPdf, op: PdfOp): WorkingPdf = withContext(io) {
        val src = File(work.path)
        val out = File(sessionDir(work.path), "v${work.version + 1}.pdf")
        when (op) {
            is PdfOp.Rotate -> tools.rotate(src, out, op.pages, op.degrees)
            is PdfOp.Delete -> tools.delete(src, out, op.pages)
            is PdfOp.Move -> tools.move(src, out, op.from, op.to)
            is PdfOp.InsertBlank -> tools.insertBlank(src, out, op.after)
            is PdfOp.InsertImages -> tools.insertImages(src, out, op.after, op.uris.map { u ->
                { ImageTools.decode(context, Uri.parse(u), 2400) ?: throw IOException("image") }
            })
            is PdfOp.InsertPdf -> {
                val input = context.contentResolver.openInputStream(Uri.parse(op.uri)) ?: throw IOException("pdf")
                input.use { tools.insertPdf(src, out, op.after, it, PdfPasswordCache.get(op.uri)) }
            }
            is PdfOp.Watermark -> tools.watermark(src, out, op.text, op.opacity, op.sizePt, op.argb)
            is PdfOp.Compress -> tools.compress(src, out, op.level)
            is PdfOp.Stamps -> tools.stamp(src, out, op.stamps)
        }
        // giữ tối đa 12 phiên bản gần nhất để hoàn tác
        File(sessionDir(work.path), "v${work.version - 11}.pdf").delete()
        work.copy(path = out.absolutePath, pageCount = tools.pageCount(out), version = work.version + 1)
    }

    override suspend fun saveAsNew(work: WorkingPdf, name: String, targetUri: String?, protection: Protection?): Long = withContext(io) {
        val out = uniqueFile(convertedDir(context), name, "pdf")
        if (protection != null) {
            tools.protect(File(work.path), out, protection.userPassword, protection.ownerPassword, protection.allowPrint, protection.allowCopy)
        } else {
            File(work.path).copyTo(out, overwrite = true)
        }
        val id = register(out, targetUri)
        history.log(id, out.name, HistoryAction.PDF_EDIT)
        id
    }

    override suspend fun extract(work: WorkingPdf, pages: List<Int>, name: String): Long = withContext(io) {
        val out = uniqueFile(convertedDir(context), name, "pdf")
        tools.extract(File(work.path), out, pages)
        register(out, null).also { history.log(it, out.name, HistoryAction.PDF_EDIT) }
    }

    override suspend fun split(work: WorkingPdf, groups: List<List<Int>>, baseName: String): List<Long> = withContext(io) {
        groups.filter { it.isNotEmpty() }.mapIndexed { i, g ->
            val out = uniqueFile(convertedDir(context), "$baseName (${i + 1})", "pdf")
            tools.extract(File(work.path), out, g)
            register(out, null)
        }.also { if (it.isNotEmpty()) history.log(it.first(), baseName, HistoryAction.PDF_EDIT) }
    }

    override suspend fun merge(documentIds: List<Long>, name: String): Long = withContext(io) {
        val docs = documentIds.mapNotNull { documents.getDocument(it) }.filter { it.format == DocFormat.PDF }
        require(docs.size >= 2) { "need 2+ pdfs" }
        val out = uniqueFile(convertedDir(context), name, "pdf")
        tools.merge(docs.map { d -> { context.contentResolver.openInputStream(Uri.parse(d.uri)) ?: throw IOException("read") } }, out)
        register(out, null).also { history.log(it, out.name, HistoryAction.PDF_EDIT) }
    }

    override suspend fun unlock(documentId: Long, password: String, name: String): Long = withContext(io) {
        val doc = documents.getDocument(documentId) ?: throw IOException("not found")
        val out = uniqueFile(convertedDir(context), name, "pdf")
        val input = context.contentResolver.openInputStream(Uri.parse(doc.uri)) ?: throw IOException("read")
        input.use { tools.copyDecrypted(it, password, out) }
        register(out, null).also { history.log(it, out.name, HistoryAction.PDF_EDIT) }
    }

    override fun discard(work: WorkingPdf) {
        runCatching { sessionDir(work.path).deleteRecursively() }
    }

    private suspend fun register(out: File, targetUri: String?): Long {
        if (targetUri != null) {
            val target = Uri.parse(targetUri)
            context.contentResolver.openOutputStream(target, "wt")?.use { os -> out.inputStream().use { it.copyTo(os) } }
                ?: throw IOException("write")
            val id = documents.registerOwnFile(targetUri, DocSource.EDITED, out.name)
            out.delete()
            return id
        }
        return documents.registerOwnFile(Uri.fromFile(out).toString(), DocSource.EDITED, out.name)
    }
}
