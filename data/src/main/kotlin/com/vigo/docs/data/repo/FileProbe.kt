package com.vigo.docs.data.repo

import android.content.ContentResolver
import android.net.Uri
import android.provider.OpenableColumns
import com.vigo.docs.domain.format.FormatSniffer
import com.vigo.docs.domain.format.SniffInput
import com.vigo.docs.domain.model.DocFormat
import java.io.File
import java.util.zip.ZipInputStream

internal data class FileMeta(val name: String, val size: Long, val mime: String?)

/** Đọc thông tin & phần đầu tệp để nhận diện định dạng. Chỉ đọc, không ghi. */
internal class FileProbe(private val resolver: ContentResolver) {

    fun meta(uri: Uri): FileMeta {
        var name: String? = null
        var size = -1L
        if (uri.scheme == "file") {
            val f = File(requireNotNull(uri.path))
            name = f.name; size = f.length()
        } else {
            runCatching {
                resolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME, OpenableColumns.SIZE), null, null, null)?.use { c ->
                    if (c.moveToFirst()) {
                        val ni = c.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                        val si = c.getColumnIndex(OpenableColumns.SIZE)
                        if (ni >= 0 && !c.isNull(ni)) name = c.getString(ni)
                        if (si >= 0 && !c.isNull(si)) size = c.getLong(si)
                    }
                }
            }
        }
        val mime = runCatching { resolver.getType(uri) }.getOrNull()
        return FileMeta(name ?: uri.lastPathSegment?.substringAfterLast('/') ?: "Tài liệu", size, mime)
    }

    fun detect(uri: Uri, meta: FileMeta): DocFormat {
        val header = resolver.openInputStream(uri)?.use { input ->
            val buf = ByteArray(HEADER_BYTES)
            var read = 0
            while (read < buf.size) {
                val n = input.read(buf, read, buf.size - read)
                if (n <= 0) break
                read += n
            }
            buf.copyOf(read)
        } ?: return DocFormat.UNKNOWN

        var entries = emptyList<String>()
        var mimetype: String? = null
        if (FormatSniffer.isZip(header)) {
            runCatching {
                resolver.openInputStream(uri)?.use { raw ->
                    ZipInputStream(raw).use { zin ->
                        val names = mutableListOf<String>()
                        var count = 0
                        while (count++ < MAX_ZIP_ENTRIES) {
                            val e = zin.nextEntry ?: break
                            names += e.name
                            if (e.name == "mimetype") mimetype = String(zin.readBytes().take(200).toByteArray())
                            if (e.name.startsWith("word/") || e.name.startsWith("xl/") || e.name.startsWith("ppt/")) break
                        }
                        entries = names
                    }
                }
            }
        }
        return FormatSniffer.sniff(SniffInput(header, meta.name, meta.mime, entries, mimetype))
    }

    companion object {
        private const val HEADER_BYTES = 8192
        private const val MAX_ZIP_ENTRIES = 400
    }
}
