package com.vigo.docs.domain.format

import com.vigo.docs.domain.model.DocFormat
import org.junit.Assert.assertEquals
import org.junit.Test
import java.io.ByteArrayOutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream

class FormatSnifferTest {

    private fun bytes(vararg v: Int) = ByteArray(v.size) { v[it].toByte() } + ByteArray(32)
    private fun sniff(h: ByteArray, name: String? = null, mime: String? = null) =
        FormatSniffer.sniff(SniffInput(h, name, mime))

    /** Tạo ZIP thật rồi đọc lại danh sách mục như tầng data làm. */
    private fun zip(vararg entries: Pair<String, String>, name: String? = null): DocFormat {
        val bos = ByteArrayOutputStream()
        ZipOutputStream(bos).use { z ->
            entries.forEach { (n, c) ->
                z.putNextEntry(ZipEntry(n)); z.write(c.toByteArray()); z.closeEntry()
            }
        }
        val data = bos.toByteArray()
        val names = mutableListOf<String>()
        var mimetype: String? = null
        ZipInputStream(data.inputStream()).use { zin ->
            while (true) {
                val e = zin.nextEntry ?: break
                names += e.name
                if (e.name == "mimetype") mimetype = zin.readBytes().decodeToString()
            }
        }
        return FormatSniffer.sniff(SniffInput(data.copyOf(64), name, null, names, mimetype))
    }

    @Test fun pdf() = assertEquals(DocFormat.PDF, sniff("%PDF-1.7\n%âãÏÓ".toByteArray(Charsets.ISO_8859_1)))
    @Test fun pdfWithJunkPrefix() = assertEquals(DocFormat.PDF, sniff("\r\n\r\n%PDF-1.4".toByteArray()))
    @Test fun pdfWrongExtension() = assertEquals(DocFormat.PDF, sniff("%PDF-1.5".toByteArray(), "hopdong.docx"))
    @Test fun jpeg() = assertEquals(DocFormat.JPEG, sniff(bytes(0xFF, 0xD8, 0xFF, 0xE0)))
    @Test fun png() = assertEquals(DocFormat.PNG, sniff(bytes(0x89, 0x50, 0x4E, 0x47, 0x0D, 0x0A, 0x1A, 0x0A)))
    @Test fun gif() = assertEquals(DocFormat.GIF, sniff("GIF89a".toByteArray() + ByteArray(20)))
    @Test fun webp() = assertEquals(DocFormat.WEBP, sniff("RIFF\u0000\u0000\u0000\u0000WEBPVP8 ".toByteArray(Charsets.ISO_8859_1)))
    @Test fun tiffLE() = assertEquals(DocFormat.TIFF, sniff(bytes(0x49, 0x49, 0x2A, 0x00)))
    @Test fun tiffBE() = assertEquals(DocFormat.TIFF, sniff(bytes(0x4D, 0x4D, 0x00, 0x2A)))
    @Test fun heic() = assertEquals(DocFormat.HEIC, sniff("\u0000\u0000\u0000\u0018ftypheic\u0000\u0000\u0000\u0000".toByteArray(Charsets.ISO_8859_1)))
    @Test fun bmp() = assertEquals(DocFormat.BMP, sniff("BM".toByteArray() + ByteArray(40) { 1 }))
    @Test fun rtf() = assertEquals(DocFormat.RTF, sniff("{\\rtf1\\ansi".toByteArray()))
    @Test fun oleDoc() = assertEquals(DocFormat.DOC, sniff(bytes(0xD0, 0xCF, 0x11, 0xE0, 0xA1, 0xB1, 0x1A, 0xE1), "a.doc"))
    @Test fun oleXls() = assertEquals(DocFormat.XLS, sniff(bytes(0xD0, 0xCF, 0x11, 0xE0, 0xA1, 0xB1, 0x1A, 0xE1), "a.xls"))
    @Test fun olePpt() = assertEquals(DocFormat.PPT, sniff(bytes(0xD0, 0xCF, 0x11, 0xE0, 0xA1, 0xB1, 0x1A, 0xE1), null, "application/vnd.ms-powerpoint"))
    @Test fun docx() = assertEquals(DocFormat.DOCX, zip("[Content_Types].xml" to "<x/>", "word/document.xml" to "<w/>"))
    @Test fun xlsx() = assertEquals(DocFormat.XLSX, zip("[Content_Types].xml" to "<x/>", "xl/workbook.xml" to "<w/>"))
    @Test fun pptx() = assertEquals(DocFormat.PPTX, zip("[Content_Types].xml" to "<x/>", "ppt/presentation.xml" to "<p/>"))
    @Test fun odt() = assertEquals(DocFormat.ODT, zip("mimetype" to "application/vnd.oasis.opendocument.text", "content.xml" to "<c/>"))
    @Test fun ods() = assertEquals(DocFormat.ODS, zip("mimetype" to "application/vnd.oasis.opendocument.spreadsheet"))
    @Test fun odp() = assertEquals(DocFormat.ODP, zip("mimetype" to "application/vnd.oasis.opendocument.presentation"))
    @Test fun epub() = assertEquals(DocFormat.EPUB, zip("mimetype" to "application/epub+zip", "OEBPS/a.xhtml" to "x"))
    @Test fun unknownZip() = assertEquals(DocFormat.UNKNOWN, zip("a.txt" to "x"))
    @Test fun docxRenamedToZipStillDocx() = assertEquals(DocFormat.DOCX, zip("word/document.xml" to "<w/>", name = "file.zip"))
    @Test fun txtVietnamese() = assertEquals(DocFormat.TXT, sniff("Cộng hòa xã hội chủ nghĩa Việt Nam".toByteArray()))
    @Test fun csvByExtension() = assertEquals(DocFormat.CSV, sniff("Họ tên,Tuổi\nAn,20".toByteArray(), "ds.csv"))
    @Test fun html() = assertEquals(DocFormat.HTML, sniff("<!DOCTYPE html><html>".toByteArray()))
    @Test fun binaryUnknown() = assertEquals(DocFormat.UNKNOWN, sniff(bytes(0x00, 0x01, 0x02, 0x03)))
    @Test fun empty() = assertEquals(DocFormat.UNKNOWN, sniff(ByteArray(0)))
}

class TextFoldTest {
    @Test fun foldVietnamese() = assertEquals("hop dong mua ban", com.vigo.docs.domain.util.TextFold.fold("Hợp Đồng Mua Bán"))
    @Test fun matchWithoutDiacritics() = org.junit.Assert.assertTrue(com.vigo.docs.domain.util.TextFold.matches("Báo cáo tài chính.pdf", "bao cao tai"))
    @Test fun sameLength() = assertEquals("Nguyễn Văn Ữ".length, com.vigo.docs.domain.util.TextFold.fold("Nguyễn Văn Ữ").length)
}
