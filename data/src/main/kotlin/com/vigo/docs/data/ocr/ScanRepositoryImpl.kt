package com.vigo.docs.data.ocr

import android.content.Context
import android.net.Uri
import com.vigo.docs.core.common.IoDispatcher
import com.vigo.docs.domain.model.DocSource
import com.vigo.docs.domain.model.HistoryAction
import com.vigo.docs.domain.ocr.ScanMode
import com.vigo.docs.domain.ocr.ScanRepository
import com.vigo.docs.domain.repository.DocumentRepository
import com.vigo.docs.domain.repository.HistoryRepository
import com.vigo.docs.services.conversion.ImagesToPdfWriter
import com.vigo.docs.services.ocr.ImageTools
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.withContext
import java.io.File
import java.io.IOException
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class ScanRepositoryImpl @Inject constructor(
    @ApplicationContext private val context: Context,
    private val documents: DocumentRepository,
    private val history: HistoryRepository,
    private val imagesToPdf: ImagesToPdfWriter,
    @IoDispatcher private val io: CoroutineDispatcher,
) : ScanRepository {

    override suspend fun saveScan(pageUris: List<String>, scannerPdfUri: String?, mode: ScanMode, name: String): Long = withContext(io) {
        val dir = File(context.filesDir, "scans").apply { mkdirs() }
        val out = uniqueFile(dir, name, "pdf")
        try {
            if (!mode.clean && scannerPdfUri != null) {
                context.contentResolver.openInputStream(Uri.parse(scannerPdfUri))?.use { input ->
                    out.outputStream().use { input.copyTo(it) }
                } ?: throw IOException("scanner pdf missing")
            } else {
                out.outputStream().buffered().use { os ->
                    imagesToPdf.write(pageUris.size, os, quality = if (mode.clean) 0.7f else 0.82f) { i ->
                        val src = ImageTools.decode(context, Uri.parse(pageUris[i]), 2600) ?: throw IOException("page missing")
                        if (mode.clean) ImageTools.clean(src).also { src.recycle() } else src
                    }
                }
            }
        } catch (e: Throwable) {
            out.delete(); throw e
        }
        val id = documents.registerOwnFile(Uri.fromFile(out).toString(), DocSource.SCANNED, out.name)
        history.log(id, out.name, HistoryAction.SCAN)
        id
    }
}
