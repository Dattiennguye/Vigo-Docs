package com.vigo.docs.domain.util

import java.nio.ByteBuffer
import java.nio.charset.CharacterCodingException
import java.nio.charset.Charset
import java.nio.charset.CodingErrorAction

/** Giải mã tệp văn bản: BOM UTF-8/16, UTF-8 nghiêm ngặt, rồi Windows-1258 (tiếng Việt cũ). */
object TextDecoding {
    fun decode(bytes: ByteArray): String {
        if (bytes.size >= 2 && bytes[0] == 0xFF.toByte() && bytes[1] == 0xFE.toByte()) return String(bytes, 2, bytes.size - 2, Charsets.UTF_16LE)
        if (bytes.size >= 2 && bytes[0] == 0xFE.toByte() && bytes[1] == 0xFF.toByte()) return String(bytes, 2, bytes.size - 2, Charsets.UTF_16BE)
        val off = if (bytes.size >= 3 && bytes[0] == 0xEF.toByte() && bytes[1] == 0xBB.toByte() && bytes[2] == 0xBF.toByte()) 3 else 0
        strict(bytes, off, Charsets.UTF_8)?.let { return it }
        runCatching { Charset.forName("windows-1258") }.getOrNull()?.let { cs -> strict(bytes, off, cs)?.let { return it } }
        return String(bytes, off, bytes.size - off, Charsets.ISO_8859_1)
    }

    private fun strict(b: ByteArray, off: Int, cs: Charset): String? = try {
        cs.newDecoder().onMalformedInput(CodingErrorAction.REPORT).onUnmappableCharacter(CodingErrorAction.REPORT)
            .decode(ByteBuffer.wrap(b, off, b.size - off)).toString()
    } catch (e: CharacterCodingException) { null }
}

/** CSV theo RFC 4180, tự nhận dấu phân cách , ; hoặc tab. */
object CsvFormat {
    fun parse(text: String, maxRows: Int = Int.MAX_VALUE): List<List<String>> {
        val firstLine = text.lineSequence().firstOrNull().orEmpty()
        val delim = listOf(',', ';', '\t').maxBy { c -> firstLine.count { it == c } }
        val rows = mutableListOf<List<String>>()
        var row = mutableListOf<String>()
        val cell = StringBuilder()
        var q = false
        var i = 0
        while (i < text.length) {
            val c = text[i]
            if (q) {
                if (c == '"') { if (i + 1 < text.length && text[i + 1] == '"') { cell.append('"'); i++ } else q = false } else cell.append(c)
            } else when (c) {
                '"' -> q = true
                delim -> { row += cell.toString(); cell.clear() }
                '\r' -> Unit
                '\n' -> { row += cell.toString(); cell.clear(); rows += row; row = mutableListOf(); if (rows.size >= maxRows) return rows }
                else -> cell.append(c)
            }
            i++
        }
        if (cell.isNotEmpty() || row.isNotEmpty()) { row += cell.toString(); rows += row }
        return rows
    }
}
