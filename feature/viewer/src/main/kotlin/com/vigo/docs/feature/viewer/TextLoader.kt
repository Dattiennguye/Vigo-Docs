package com.vigo.docs.feature.viewer

import java.io.InputStream
import java.nio.ByteBuffer
import java.nio.charset.CharacterCodingException
import java.nio.charset.Charset
import java.nio.charset.CodingErrorAction

internal data class LoadedText(val text: String, val truncated: Boolean, val charset: String)

/** Đọc văn bản an toàn: giới hạn dung lượng, tự nhận UTF-8 / UTF-16 / Windows-1258 (tiếng Việt cũ). */
internal object TextLoader {
    const val MAX_BYTES = 2 * 1024 * 1024

    fun load(input: InputStream): LoadedText {
        val buf = ByteArray(MAX_BYTES + 1)
        var read = 0
        while (read < buf.size) {
            val n = input.read(buf, read, buf.size - read)
            if (n <= 0) break
            read += n
        }
        val truncated = read > MAX_BYTES
        var bytes = buf.copyOf(if (truncated) MAX_BYTES else read)

        // BOM
        if (bytes.size >= 2 && bytes[0] == 0xFF.toByte() && bytes[1] == 0xFE.toByte()) {
            return LoadedText(String(bytes, 2, bytes.size - 2, Charsets.UTF_16LE), truncated, "UTF-16LE")
        }
        if (bytes.size >= 2 && bytes[0] == 0xFE.toByte() && bytes[1] == 0xFF.toByte()) {
            return LoadedText(String(bytes, 2, bytes.size - 2, Charsets.UTF_16BE), truncated, "UTF-16BE")
        }
        var offset = 0
        if (bytes.size >= 3 && bytes[0] == 0xEF.toByte() && bytes[1] == 0xBB.toByte() && bytes[2] == 0xBF.toByte()) offset = 3
        if (truncated) bytes = trimIncompleteUtf8(bytes)

        strict(bytes, offset, Charsets.UTF_8)?.let { return LoadedText(it, truncated, "UTF-8") }
        val cp1258 = runCatching { Charset.forName("windows-1258") }.getOrNull()
        if (cp1258 != null) strict(bytes, offset, cp1258)?.let { return LoadedText(it, truncated, "Windows-1258") }
        return LoadedText(String(bytes, offset, bytes.size - offset, Charsets.ISO_8859_1), truncated, "ISO-8859-1")
    }

    private fun strict(bytes: ByteArray, offset: Int, cs: Charset): String? = try {
        cs.newDecoder()
            .onMalformedInput(CodingErrorAction.REPORT)
            .onUnmappableCharacter(CodingErrorAction.REPORT)
            .decode(ByteBuffer.wrap(bytes, offset, bytes.size - offset))
            .toString()
    } catch (e: CharacterCodingException) {
        null
    }

    private fun trimIncompleteUtf8(b: ByteArray): ByteArray {
        var end = b.size
        var back = 0
        while (back < 4 && end - back - 1 >= 0) {
            val v = b[end - back - 1].toInt() and 0xFF
            if (v and 0xC0 != 0x80) {
                // byte bắt đầu ký tự: nếu là ký tự nhiều byte chưa đủ thì cắt bỏ
                val need = when {
                    v < 0x80 -> 1
                    v >= 0xF0 -> 4
                    v >= 0xE0 -> 3
                    v >= 0xC0 -> 2
                    else -> 1
                }
                if (need > back + 1) end -= back + 1
                break
            }
            back++
        }
        return b.copyOf(end)
    }
}

/** Đọc CSV đơn giản (RFC 4180): ngoặc kép, dấu phân cách , ; hoặc tab. */
internal object CsvParser {
    fun parse(text: String, maxRows: Int): Pair<List<List<String>>, Boolean> {
        val firstLine = text.lineSequence().firstOrNull().orEmpty()
        val delim = listOf(',', ';', '\t').maxBy { c -> firstLine.count { it == c } }
        val rows = mutableListOf<List<String>>()
        var row = mutableListOf<String>()
        val cell = StringBuilder()
        var inQuotes = false
        var i = 0
        while (i < text.length) {
            val c = text[i]
            if (inQuotes) {
                if (c == '"') {
                    if (i + 1 < text.length && text[i + 1] == '"') { cell.append('"'); i++ } else inQuotes = false
                } else cell.append(c)
            } else {
                when (c) {
                    '"' -> inQuotes = true
                    delim -> { row.add(cell.toString()); cell.clear() }
                    '\r' -> Unit
                    '\n' -> {
                        row.add(cell.toString()); cell.clear()
                        rows.add(row); row = mutableListOf()
                        if (rows.size >= maxRows) return rows to true
                    }
                    else -> cell.append(c)
                }
            }
            i++
        }
        if (cell.isNotEmpty() || row.isNotEmpty()) { row.add(cell.toString()); rows.add(row) }
        return rows to false
    }
}
