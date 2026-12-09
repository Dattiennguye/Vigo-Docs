package com.vigo.docs.domain.format

import com.vigo.docs.domain.model.DocFormat

/**
 * Thông tin đọc được từ phần đầu tệp, do tầng data cung cấp.
 * @param header vài KB đầu của tệp
 * @param zipEntries tên các mục trong tệp ZIP (nếu tệp là ZIP)
 * @param zipMimetype nội dung mục `mimetype` (ODF / EPUB), nếu có
 */
data class SniffInput(
    val header: ByteArray,
    val fileName: String? = null,
    val declaredMime: String? = null,
    val zipEntries: List<String> = emptyList(),
    val zipMimetype: String? = null,
)

/**
 * Nhận diện định dạng dựa vào nội dung. Thuần Kotlin để kiểm thử được trên JVM.
 * Đuôi tệp / MIME chỉ dùng làm gợi ý khi nội dung không đủ để phân biệt (VD: DOC/XLS/PPT cũ).
 */
object FormatSniffer {

    fun isZip(header: ByteArray): Boolean = header.startsWith(0x50, 0x4B, 0x03, 0x04)

    fun sniff(input: SniffInput): DocFormat {
        val h = input.header
        if (h.isEmpty()) return DocFormat.UNKNOWN
        val ext = input.fileName?.substringAfterLast('.', "")?.lowercase().orEmpty()
        val mime = input.declaredMime?.lowercase().orEmpty()

        // PDF: "%PDF-" có thể không nằm ngay byte 0 (một số tệp có rác ở đầu).
        if (h.indexOf("%PDF-".toByteArray(), limit = 1024) >= 0) return DocFormat.PDF

        if (isZip(h)) return sniffZip(input, ext)

        // OLE2 (Office 97–2003)
        if (h.startsWith(0xD0, 0xCF, 0x11, 0xE0, 0xA1, 0xB1, 0x1A, 0xE1)) {
            return when {
                ext == "xls" || "excel" in mime -> DocFormat.XLS
                ext == "ppt" || "powerpoint" in mime -> DocFormat.PPT
                else -> DocFormat.DOC
            }
        }

        if (h.startsWith(0xFF, 0xD8, 0xFF)) return DocFormat.JPEG
        if (h.startsWith(0x89, 0x50, 0x4E, 0x47)) return DocFormat.PNG
        if (h.startsWithAscii("GIF8")) return DocFormat.GIF
        if (h.startsWithAscii("RIFF") && h.asciiAt(8, 4) == "WEBP") return DocFormat.WEBP
        if (h.startsWith(0x49, 0x49, 0x2A, 0x00) || h.startsWith(0x4D, 0x4D, 0x00, 0x2A)) return DocFormat.TIFF
        if (h.asciiAt(4, 4) == "ftyp") {
            val brand = h.asciiAt(8, 4)
            if (brand in HEIF_BRANDS) return DocFormat.HEIC
        }
        if (h.startsWithAscii("BM") && h.size >= 14) return DocFormat.BMP
        if (h.startsWithAscii("{\\rtf")) return DocFormat.RTF

        if (looksLikeText(h)) {
            val text = String(h, Charsets.UTF_8).trimStart('﻿', ' ', '\n', '\r', '\t').lowercase()
            return when {
                ext == "html" || ext == "htm" || text.startsWith("<!doctype html") || text.startsWith("<html") -> DocFormat.HTML
                ext == "csv" || mime == "text/csv" || mime == "text/comma-separated-values" -> DocFormat.CSV
                ext == "rtf" -> DocFormat.RTF
                else -> DocFormat.TXT
            }
        }
        return DocFormat.UNKNOWN
    }

    private fun sniffZip(input: SniffInput, ext: String): DocFormat {
        when (input.zipMimetype?.trim()) {
            "application/vnd.oasis.opendocument.text" -> return DocFormat.ODT
            "application/vnd.oasis.opendocument.spreadsheet" -> return DocFormat.ODS
            "application/vnd.oasis.opendocument.presentation" -> return DocFormat.ODP
            "application/epub+zip" -> return DocFormat.EPUB
        }
        val entries = input.zipEntries
        return when {
            entries.any { it.startsWith("word/") } -> DocFormat.DOCX
            entries.any { it.startsWith("xl/") } -> DocFormat.XLSX
            entries.any { it.startsWith("ppt/") } -> DocFormat.PPTX
            // Không đọc được danh sách mục: dựa vào đuôi tệp
            ext == "docx" -> DocFormat.DOCX
            ext == "xlsx" -> DocFormat.XLSX
            ext == "pptx" -> DocFormat.PPTX
            ext == "odt" -> DocFormat.ODT
            ext == "ods" -> DocFormat.ODS
            ext == "odp" -> DocFormat.ODP
            ext == "epub" -> DocFormat.EPUB
            else -> DocFormat.UNKNOWN
        }
    }

    /** Văn bản: không có byte NUL và phần lớn là ký tự in được / UTF-8 hợp lệ. */
    fun looksLikeText(h: ByteArray): Boolean {
        if (h.isEmpty()) return false
        var control = 0
        for (b in h) {
            val v = b.toInt() and 0xFF
            if (v == 0) return false
            if (v < 0x09 || (v in 0x0E..0x1F)) control++
        }
        return control * 100 / h.size < 2
    }

    private val HEIF_BRANDS = setOf("heic", "heix", "hevc", "hevx", "mif1", "msf1", "heif")
}

private fun ByteArray.startsWith(vararg bytes: Int): Boolean {
    if (size < bytes.size) return false
    for (i in bytes.indices) if ((this[i].toInt() and 0xFF) != bytes[i]) return false
    return true
}

private fun ByteArray.startsWithAscii(s: String): Boolean = asciiAt(0, s.length) == s

private fun ByteArray.asciiAt(offset: Int, len: Int): String {
    if (size < offset + len) return ""
    return String(this, offset, len, Charsets.ISO_8859_1)
}

private fun ByteArray.indexOf(needle: ByteArray, limit: Int): Int {
    val max = minOf(size, limit) - needle.size
    outer@ for (i in 0..max) {
        for (j in needle.indices) if (this[i + j] != needle[j]) continue@outer
        return i
    }
    return -1
}
