package com.vigo.docs.services.pdf

import android.content.Context
import android.graphics.Bitmap
import android.graphics.pdf.PdfRenderer
import android.net.Uri
import android.os.ParcelFileDescriptor
import com.tom_roush.pdfbox.android.PDFBoxResourceLoader
import com.tom_roush.pdfbox.io.MemoryUsageSetting
import com.tom_roush.pdfbox.pdmodel.PDDocument
import com.tom_roush.pdfbox.pdmodel.encryption.InvalidPasswordException
import com.vigo.docs.core.common.SafeLog
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.IOException
import javax.inject.Inject
import javax.inject.Singleton

class PdfPasswordRequiredException : Exception("PDF cần mật khẩu")
class PdfWrongPasswordException : Exception("Sai mật khẩu PDF")
class PdfOpenException(cause: Throwable? = null) : Exception("Không mở được PDF", cause)

enum class PdfContentKind { TEXT, SCANNED, MIXED, UNKNOWN }

data class PdfInfo(val pageCount: Int, val encrypted: Boolean, val kind: PdfContentKind)

/**
 * Cổng vào mọi thao tác PDF.
 * - Hiển thị: android.graphics.pdf.PdfRenderer (pdfium có sẵn trong Android), render từng trang theo nhu cầu.
 * - Lớp chữ, mật khẩu: PdfBox-Android (Apache 2.0).
 * Tệp gốc luôn chỉ được mở để đọc. Tệp tạm (bản giải mã / bản sao) nằm trong cacheDir và bị xóa khi đóng.
 */
@Singleton
class PdfService @Inject constructor(
    @ApplicationContext private val context: Context,
) {
    init {
        PDFBoxResourceLoader.init(context)
    }

    private val workDir: File
        get() = File(context.cacheDir, "pdf-sessions").apply { mkdirs() }

    suspend fun open(uriString: String, password: String? = null): PdfSession = withContext(Dispatchers.IO) {
        val uri = Uri.parse(uriString)
        val temps = mutableListOf<File>()
        try {
            val (pfd, renderer) = try {
                openRenderer(uri, temps)
            } catch (e: SecurityException) {
                // PDF có mật khẩu
                if (password.isNullOrEmpty()) throw PdfPasswordRequiredException()
                val decrypted = decryptToTemp(uri, password)
                temps += decrypted
                val fd = ParcelFileDescriptor.open(decrypted, ParcelFileDescriptor.MODE_READ_ONLY)
                fd to PdfRenderer(fd)
            }
            if (!password.isNullOrEmpty()) PdfPasswordCache.put(uriString, password)
            val textSourceFile = temps.lastOrNull()
            PdfSession(
                renderer = renderer,
                pfd = pfd,
                openForText = {
                    val input = if (textSourceFile != null) textSourceFile.inputStream()
                    else context.contentResolver.openInputStream(uri) ?: throw IOException("no stream")
                    input.use {
                        PDDocument.load(it, if (textSourceFile != null) "" else (password ?: ""), MemoryUsageSetting.setupTempFileOnly())
                    }
                },
                tempFiles = temps,
            )
        } catch (e: PdfPasswordRequiredException) {
            temps.forEach { it.delete() }; throw e
        } catch (e: PdfWrongPasswordException) {
            temps.forEach { it.delete() }; throw e
        } catch (e: Exception) {
            temps.forEach { it.delete() }
            SafeLog.w("open pdf failed", e)
            throw PdfOpenException(e)
        }
    }

    /** Thông tin nhanh khi nhập tệp: số trang, có mật khẩu, PDF chữ hay scan. */
    suspend fun inspect(uriString: String, fileSize: Long): PdfInfo = withContext(Dispatchers.IO) {
        val session = try {
            open(uriString, null)
        } catch (e: PdfPasswordRequiredException) {
            return@withContext PdfInfo(0, encrypted = true, kind = PdfContentKind.UNKNOWN)
        }
        session.use { s ->
            val kind = if (fileSize in 1..MAX_INSPECT_BYTES) s.detectKind() else PdfContentKind.UNKNOWN
            PdfInfo(s.pageCount, encrypted = false, kind = kind)
        }
    }

    suspend fun renderThumbnail(uriString: String, widthPx: Int): Bitmap? = try {
        open(uriString, null).use { it.render(0, widthPx) }
    } catch (e: Exception) {
        null
    }

    private fun openRenderer(uri: Uri, temps: MutableList<File>): Pair<ParcelFileDescriptor, PdfRenderer> {
        val first = context.contentResolver.openFileDescriptor(uri, "r") ?: throw IOException("no fd")
        try {
            return first to PdfRenderer(first)
        } catch (e: SecurityException) {
            first.close(); throw e
        } catch (e: IOException) {
            // Một số nguồn trả về luồng không tua được (pipe) — sao chép tạm rồi mở lại.
            first.close()
            val copy = File(workDir, "copy_${System.nanoTime()}.pdf")
            context.contentResolver.openInputStream(uri)?.use { input ->
                copy.outputStream().use { input.copyTo(it) }
            } ?: throw e
            temps += copy
            val fd = ParcelFileDescriptor.open(copy, ParcelFileDescriptor.MODE_READ_ONLY)
            return fd to PdfRenderer(fd)
        }
    }

    private fun decryptToTemp(uri: Uri, password: String): File {
        val out = File(workDir, "dec_${System.nanoTime()}.pdf")
        val input = context.contentResolver.openInputStream(uri) ?: throw IOException("no stream")
        input.use {
            val doc = try {
                PDDocument.load(it, password, MemoryUsageSetting.setupTempFileOnly())
            } catch (e: InvalidPasswordException) {
                throw PdfWrongPasswordException()
            }
            doc.use { d ->
                d.setAllSecurityToBeRemoved(true)
                d.save(out)
            }
        }
        return out
    }

    companion object {
        private const val MAX_INSPECT_BYTES = 40L * 1024 * 1024
    }
}
