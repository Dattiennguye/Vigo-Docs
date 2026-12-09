package com.vigo.docs.services.conversion

import com.vigo.docs.domain.ocr.BlockType
import com.vigo.docs.domain.ocr.Box
import com.vigo.docs.domain.ocr.OcrBlock
import com.vigo.docs.domain.ocr.OcrCell
import com.vigo.docs.domain.ocr.OcrDocument
import com.vigo.docs.domain.ocr.OcrPage
import com.vigo.docs.domain.ocr.OcrTable
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.ByteArrayOutputStream
import java.util.zip.ZipInputStream
import javax.xml.parsers.DocumentBuilderFactory

class WritersTest {
    private val table = OcrTable(2, 2, listOf(OcrCell(0, 0, "Tên"), OcrCell(0, 1, "Số tiền"), OcrCell(1, 0, "A & B <x>"), OcrCell(1, 1, "1500")))
    private val doc = OcrDocument(
        title = "Hợp đồng",
        pages = listOf(
            OcrPage(
                "p", "", 1000, 1400,
                listOf(
                    OcrBlock("h", BlockType.HEADING, Box(0, 0, 1, 1), "HỢP ĐỒNG", "HỢP ĐỒNG"),
                    OcrBlock("p", BlockType.PARAGRAPH, Box(0, 0, 1, 1), "Dòng một\nDòng hai \u0001", "x"),
                    OcrBlock("t", BlockType.TABLE, Box(0, 0, 1, 1), "", "", table = table, originalTable = table),
                ),
            ),
        ),
        createdAt = 0, updatedAt = 0,
    )

    private fun entries(bytes: ByteArray): Map<String, String> {
        val out = mutableMapOf<String, String>()
        ZipInputStream(bytes.inputStream()).use { z ->
            while (true) { val e = z.nextEntry ?: break; out[e.name] = z.readBytes().decodeToString() }
        }
        return out
    }

    private fun assertWellFormed(xml: String) {
        DocumentBuilderFactory.newInstance().newDocumentBuilder().parse(xml.byteInputStream())
    }

    @Test fun docxIsValidXml() {
        val bos = ByteArrayOutputStream()
        DocxWriter.write(doc, bos, preserveLayout = false)
        val e = entries(bos.toByteArray())
        assertTrue("[Content_Types].xml" in e)
        e.filterKeys { it.endsWith(".xml") || it.endsWith(".rels") }.values.forEach(::assertWellFormed)
        val body = e.getValue("word/document.xml")
        assertTrue(body.contains("HỢP ĐỒNG"))
        assertTrue(body.contains("Dòng một Dòng hai"))
        assertTrue(body.contains("A &amp; B &lt;x&gt;"))
        assertTrue(body.contains("<w:tbl>"))
    }

    @Test fun xlsxIsValidXml() {
        val bos = ByteArrayOutputStream()
        assertEquals(1, XlsxWriter.write(doc, bos))
        val e = entries(bos.toByteArray())
        e.filterKeys { it.endsWith(".xml") || it.endsWith(".rels") }.values.forEach(::assertWellFormed)
        val sheet = e.getValue("xl/worksheets/sheet1.xml")
        assertTrue(sheet.contains("<v>1500</v>"))
        assertTrue(sheet.contains("Số tiền"))
    }

    @Test fun columnNames() {
        assertEquals("A", XlsxWriter.columnName(0))
        assertEquals("Z", XlsxWriter.columnName(25))
        assertEquals("AA", XlsxWriter.columnName(26))
    }

    @Test fun numbers() {
        assertEquals("1500", XlsxWriter.numericValue("1500"))
        assertEquals("1.5", XlsxWriter.numericValue("1,5"))
        assertNull(XlsxWriter.numericValue("12.500"))
        assertNull(XlsxWriter.numericValue("0123"))
        assertNull(XlsxWriter.numericValue("abc"))
    }
}

class OfficeRoundTripTest {
    @Test fun docxRoundTrip() {
        val doc = com.vigo.docs.domain.office.RichDocument(
            "T",
            listOf(
                com.vigo.docs.domain.office.Paragraph(listOf(com.vigo.docs.domain.office.TextRun("Tiêu đề")), headingLevel = 1),
                com.vigo.docs.domain.office.Paragraph(listOf(com.vigo.docs.domain.office.TextRun("Đậm ", bold = true), com.vigo.docs.domain.office.TextRun("nghiêng", italic = true))),
                com.vigo.docs.domain.office.TableNode(listOf(listOf(listOf(com.vigo.docs.domain.office.Paragraph(listOf(com.vigo.docs.domain.office.TextRun("A1")))), listOf(com.vigo.docs.domain.office.Paragraph(listOf(com.vigo.docs.domain.office.TextRun("B1"))))))),
            ),
        )
        val f = java.io.File.createTempFile("vigo", ".docx")
        f.outputStream().use { RichDocxWriter.write(doc, it) }
        val read = OfficeReader.readDocx(f, "T", java.nio.file.Files.createTempDirectory("m").toFile())
        val paras = read.nodes.filterIsInstance<com.vigo.docs.domain.office.Paragraph>()
        assertEquals(1, paras.first().headingLevel)
        assertEquals("Tiêu đề", paras.first().text)
        assertTrue(paras.any { p -> p.runs.any { it.bold && it.text.startsWith("Đậm") } })
        val t = read.nodes.filterIsInstance<com.vigo.docs.domain.office.TableNode>().single()
        assertEquals("B1", t.rows[0][1].first().text)
        f.delete()
    }

    @Test fun xlsxRoundTrip() {
        val f = java.io.File.createTempFile("vigo", ".xlsx")
        f.outputStream().use { XlsxWriter.writeSheets(listOf("Bảng" to listOf(listOf("Tên", "Số"), listOf("An", "12"), listOf("Bình", "=B2*2"))), it) }
        val wb = OfficeReader.readXlsx(f)
        assertEquals("Bảng", wb.sheets.single().name)
        assertEquals("An", wb.sheets.single().rows[1][0])
        assertEquals("12", wb.sheets.single().rows[1][1])
        f.delete()
    }
}
