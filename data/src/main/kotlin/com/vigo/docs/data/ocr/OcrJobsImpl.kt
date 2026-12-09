package com.vigo.docs.data.ocr

import android.content.Context
import android.graphics.Bitmap
import android.net.Uri
import com.vigo.docs.core.common.ApplicationScope
import com.vigo.docs.core.common.SafeLog
import com.vigo.docs.domain.model.DocFormat
import com.vigo.docs.domain.model.HistoryAction
import com.vigo.docs.domain.model.ViewerKind
import com.vigo.docs.domain.ocr.JobStatus
import com.vigo.docs.domain.ocr.LayoutAnalyzer
import com.vigo.docs.domain.ocr.OcrDocument
import com.vigo.docs.domain.ocr.OcrJob
import com.vigo.docs.domain.ocr.OcrJobs
import com.vigo.docs.domain.ocr.OcrLanguage
import com.vigo.docs.domain.ocr.OcrPage
import com.vigo.docs.domain.ocr.OcrRepository
import com.vigo.docs.domain.ocr.OcrSource
import com.vigo.docs.domain.repository.DocumentRepository
import com.vigo.docs.domain.repository.HistoryRepository
import com.vigo.docs.services.ocr.ImageTools
import com.vigo.docs.services.ocr.OcrEngine
import com.vigo.docs.services.pdf.PdfPasswordCache
import com.vigo.docs.services.pdf.PdfPasswordRequiredException
import com.vigo.docs.services.pdf.PdfService
import com.vigo.docs.services.pdf.PdfSession
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.File
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.math.roundToInt

class OcrFailure(message: String) : Exception(message)

/**
 * Hàng đợi OCR chạy nền ở phạm vi ứng dụng: rời màn hình vẫn tiếp tục, có tiến trình theo trang,
 * hủy được. Xử lý tuần tự từng tác vụ, từng trang → kiểm soát RAM trên máy yếu.
 */
@Singleton
class OcrJobsImpl @Inject constructor(
    @ApplicationContext private val context: Context,
    @ApplicationScope private val scope: CoroutineScope,
    private val engine: OcrEngine,
    private val pdf: PdfService,
    private val documents: DocumentRepository,
    private val ocrRepo: OcrRepository,
    private val history: HistoryRepository,
) : OcrJobs {

    private val _jobs = MutableStateFlow<Map<String, OcrJob>>(emptyMap())
    override val jobs: StateFlow<Map<String, OcrJob>> = _jobs.asStateFlow()
    private val running = ConcurrentHashMap<String, Job>()
    private val queue = Mutex()

    override fun start(source: OcrSource, language: OcrLanguage, clean: Boolean): String {
        val id = UUID.randomUUID().toString()
        val title = when (source) {
            is OcrSource.Images -> source.title
            is OcrSource.LibraryDocument -> "…"
            is OcrSource.AppendImages -> "…"
        }
        set(OcrJob(id, title, 0, 0, JobStatus.QUEUED))
        val job = scope.launch(Dispatchers.Default, start = CoroutineStart.LAZY) {
            try {
                queue.withLock {
                    val resultId = run(id, source, language, clean)
                    update(id) { it.copy(status = JobStatus.DONE, resultId = resultId) }
                }
            } catch (e: CancellationException) {
                    update(id) { it.copy(status = JobStatus.CANCELLED) }
            } catch (e: OcrFailure) {
                update(id) { it.copy(status = JobStatus.FAILED, error = e.message) }
            } catch (e: Throwable) {
                SafeLog.e("ocr job failed", e)
                update(id) { it.copy(status = JobStatus.FAILED, error = e.javaClass.simpleName) }
            } finally {
                running.remove(id)
            }
        }
        running[id] = job
        job.start()
        return id
    }

    override fun cancel(jobId: String) {
        running[jobId]?.cancel()
    }

    override fun dismiss(jobId: String) {
        _jobs.update { it - jobId }
    }

    private suspend fun run(jobId: String, source: OcrSource, lang: OcrLanguage, clean: Boolean): Long {
        val now = System.currentTimeMillis()
        val inputs: PageInputs
        var title: String
        var sourceDocId: Long? = null
        var base: OcrDocument? = null

        when (source) {
            is OcrSource.Images -> {
                inputs = ImageInputs(source.uris)
                title = source.title
            }
            is OcrSource.AppendImages -> {
                base = ocrRepo.load(source.ocrId) ?: throw OcrFailure("NOT_FOUND")
                inputs = ImageInputs(source.uris)
                title = base.title
            }
            is OcrSource.LibraryDocument -> {
                val doc = documents.getDocument(source.documentId) ?: throw OcrFailure("NOT_FOUND")
                sourceDocId = doc.id
                title = doc.name.substringBeforeLast('.')
                inputs = when {
                    doc.format == DocFormat.PDF -> {
                        val session = try {
                            pdf.open(doc.uri, PdfPasswordCache.get(doc.uri))
                        } catch (e: PdfPasswordRequiredException) {
                            throw OcrFailure("PASSWORD")
                        }
                        PdfInputs(session, source.pages ?: (0 until session.pageCount).toList())
                    }
                    doc.format.viewer == ViewerKind.IMAGE -> ImageInputs(listOf(doc.uri))
                    else -> throw OcrFailure("UNSUPPORTED")
                }
            }
        }
        update(jobId) { it.copy(title = title, totalPages = inputs.count, status = JobStatus.RUNNING) }

        val pages = mutableListOf<OcrPage>()
        try {
            for (i in 0 until inputs.count) {
                val bmp = inputs.load(i) ?: throw OcrFailure("READ")
                try {
                    val pageId = UUID.randomUUID().toString().take(12)
                    val img = File(ocrPagesDir(context), "$pageId.jpg")
                    var ocrBitmap = bmp
                    var cleanPath: String? = null
                    if (clean) {
                        // Làm sạch trước khi nhận dạng giúp ảnh chụp có bóng / nền ố nhận dạng tốt hơn
                        ocrBitmap = ImageTools.clean(bmp)
                        val cf = File(ocrPagesDir(context), "${pageId}_clean.jpg")
                        ImageTools.saveJpeg(ocrBitmap, cf)
                        cleanPath = cf.absolutePath
                    }
                    ImageTools.saveJpeg(bmp, img)
                    val raw = try {
                        engine.recognize(ocrBitmap, lang)
                    } catch (e: CancellationException) {
                        throw e
                    } catch (e: Exception) {
                        // Trung/Nhật/Hàn cần tải mô hình qua Google Play services
                        throw OcrFailure(if (lang == OcrLanguage.LATIN) "ENGINE" else "MODEL_DOWNLOAD")
                    }
                    val blocks = LayoutAnalyzer.analyze(bmp.width, bmp.height, raw, pageId)
                    pages += OcrPage(pageId, img.absolutePath, bmp.width, bmp.height, blocks, cleanPath)
                    if (ocrBitmap !== bmp) ocrBitmap.recycle()
                } finally {
                    bmp.recycle()
                }
                update(jobId) { it.copy(donePages = i + 1) }
            }
        } catch (e: Throwable) {
            // bỏ ảnh của tác vụ dở dang
            pages.forEach { p -> File(p.imagePath).delete(); p.cleanImagePath?.let { File(it).delete() } }
            throw e
        } finally {
            inputs.close()
        }

        val result = if (base != null) base.copy(pages = base.pages + pages)
        else OcrDocument(
            title = title, sourceDocumentId = sourceDocId, language = lang, pages = pages,
            createdAt = now, updatedAt = now,
        )
        val id = withContext(Dispatchers.IO) { ocrRepo.save(result) }
        history.log(sourceDocId, title, HistoryAction.OCR)
        return id
    }

    private fun set(job: OcrJob) = _jobs.update { it + (job.id to job) }
    private fun update(id: String, f: (OcrJob) -> OcrJob) = _jobs.update { m -> m[id]?.let { m + (id to f(it)) } ?: m }

    private interface PageInputs {
        val count: Int
        suspend fun load(index: Int): Bitmap?
        fun close() {}
    }

    private inner class ImageInputs(private val uris: List<String>) : PageInputs {
        override val count = uris.size
        override suspend fun load(index: Int): Bitmap? = withContext(Dispatchers.IO) {
            ImageTools.decode(context, Uri.parse(uris[index]))
        }
    }

    private class PdfInputs(private val session: PdfSession, private val pages: List<Int>) : PageInputs {
        override val count = pages.size
        override suspend fun load(index: Int): Bitmap? {
            val p = pages[index]
            val size = session.pageSizes.getOrNull(p) ?: return null
            // ~180 DPI: đủ nét cho chữ 8pt, không quá nặng
            val width = (size.widthPt * 2.5f).roundToInt().coerceIn(1200, 2400)
            return session.render(p, width)
        }
        override fun close() = session.close()
    }
}
