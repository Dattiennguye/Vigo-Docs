package com.vigo.docs.services.conversion

import java.io.OutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

internal fun xmlEscape(s: String): String {
    val sb = StringBuilder(s.length + 16)
    for (c in s) {
        when {
            c == '&' -> sb.append("&amp;")
            c == '<' -> sb.append("&lt;")
            c == '>' -> sb.append("&gt;")
            c == '"' -> sb.append("&quot;")
            // ký tự điều khiển không hợp lệ trong XML 1.0
            c.code < 0x20 && c != '\t' && c != '\n' && c != '\r' -> Unit
            c == '￾' || c == '￿' -> Unit
            else -> sb.append(c)
        }
    }
    return sb.toString()
}

internal class ZipWriter(out: OutputStream) : AutoCloseable {
    private val zip = ZipOutputStream(out)
    fun put(name: String, content: String) {
        zip.putNextEntry(ZipEntry(name))
        zip.write(content.toByteArray(Charsets.UTF_8))
        zip.closeEntry()
    }
    override fun close() = zip.close()
}
