package com.vigo.docs.services.conversion

import com.vigo.docs.domain.ocr.Align
import com.vigo.docs.domain.ocr.BlockType
import com.vigo.docs.domain.ocr.OcrBlock
import com.vigo.docs.domain.ocr.OcrDocument
import com.vigo.docs.domain.ocr.OcrTable
import java.io.OutputStream
import kotlin.math.roundToInt

/**
 * Ghi tài liệu Word (.docx) tối giản, đúng chuẩn OOXML, mở được bằng Word / WPS / Google Docs.
 * @param preserveLayout true: giữ căn lề, cỡ chữ ước lượng, ngắt trang như bản gốc.
 *                       false: văn bản sạch, cỡ chữ thống nhất, dễ chỉnh sửa.
 */
object DocxWriter {

    fun write(doc: OcrDocument, out: OutputStream, preserveLayout: Boolean, pageBreaks: Boolean = preserveLayout) {
        ZipWriter(out).use { z ->
            z.put("[Content_Types].xml", CONTENT_TYPES)
            z.put("_rels/.rels", RELS)
            z.put("word/_rels/document.xml.rels", DOC_RELS)
            z.put("word/styles.xml", STYLES)
            z.put("docProps/core.xml", core(doc.title))
            z.put("word/document.xml", document(doc, preserveLayout, pageBreaks))
        }
    }

    internal fun document(doc: OcrDocument, preserveLayout: Boolean, pageBreaks: Boolean = preserveLayout): String {
        val body = StringBuilder()
        doc.pages.forEachIndexed { pi, page ->
            if (pi > 0 && pageBreaks) body.append("""<w:p><w:r><w:br w:type="page"/></w:r></w:p>""")
            for (b in page.blocks) {
                if (b.type == BlockType.PAGE_NUMBER) continue
                val t = b.table
                if (b.type == BlockType.TABLE && t != null) body.append(table(t)).append("<w:p/>")
                else body.append(paragraph(b, preserveLayout))
            }
        }
        return """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<w:document xmlns:w="http://schemas.openxmlformats.org/wordprocessingml/2006/main"><w:body>$body<w:sectPr><w:pgSz w:w="11906" w:h="16838"/><w:pgMar w:top="1134" w:right="1134" w:bottom="1134" w:left="1418" w:header="567" w:footer="567" w:gutter="0"/></w:sectPr></w:body></w:document>"""
    }

    private fun paragraph(b: OcrBlock, preserve: Boolean): String {
        val style = when (b.type) {
            BlockType.HEADING -> "Heading1"
            BlockType.HEADER, BlockType.FOOTER -> "Small"
            BlockType.LIST_ITEM -> "ListParagraph"
            else -> null
        }
        val custom = b.style.customized
        val jc = if (preserve || custom || b.type == BlockType.HEADING) when (b.style.align) {
            Align.CENTER -> "center"; Align.RIGHT -> "right"; Align.JUSTIFY -> "both"; Align.LEFT -> null
        } else null
        val pPr = buildString {
            if (style != null) append("""<w:pStyle w:val="$style"/>""")
            if (jc != null) append("""<w:jc w:val="$jc"/>""")
        }
        val rPr = buildString {
            // Kiểu chữ người dùng chọn (Arial / Times New Roman / Courier New)
            if (custom) { val f = b.style.font.docxName; append("""<w:rFonts w:ascii="$f" w:hAnsi="$f" w:cs="$f"/>""") }
            if (b.style.bold && b.type != BlockType.HEADING) append("<w:b/>")
            if (b.style.italic) append("<w:i/>")
            if ((preserve && b.type != BlockType.HEADING) || custom) {
                val hp = (b.style.effectiveSizePt * 2).roundToInt().coerceIn(12, 192)
                append("""<w:sz w:val="$hp"/><w:szCs w:val="$hp"/>""")
            }
        }
        // Đoạn văn thường: nối các dòng bị ngắt do khổ giấy; danh sách / tiêu đề: giữ xuống dòng
        val paragraphs = b.text.split(Regex("\n{2,}"))
        return paragraphs.joinToString("") { para ->
            val lines = para.split('\n')
            val runs = if (b.type == BlockType.PARAGRAPH && !preserve) {
                run(lines.joinToString(" ") { it.trim() }, rPr)
            } else {
                lines.mapIndexed { i, l -> (if (i > 0) "<w:r><w:br/></w:r>" else "") + run(l, rPr) }.joinToString("")
            }
            "<w:p>${if (pPr.isNotEmpty()) "<w:pPr>$pPr</w:pPr>" else ""}$runs</w:p>"
        }
    }

    private fun run(text: String, rPr: String) =
        """<w:r>${if (rPr.isNotEmpty()) "<w:rPr>$rPr</w:rPr>" else ""}<w:t xml:space="preserve">${xmlEscape(text)}</w:t></w:r>"""

    private fun table(t: OcrTable): String {
        val sb = StringBuilder()
        sb.append("""<w:tbl><w:tblPr><w:tblStyle w:val="TableGrid"/><w:tblW w:w="5000" w:type="pct"/><w:tblBorders>""")
        for (side in listOf("top", "left", "bottom", "right", "insideH", "insideV")) {
            sb.append("""<w:$side w:val="single" w:sz="4" w:space="0" w:color="808080"/>""")
        }
        sb.append("</w:tblBorders></w:tblPr><w:tblGrid>")
        repeat(t.cols) { sb.append("""<w:gridCol w:w="${9000 / t.cols}"/>""") }
        sb.append("</w:tblGrid>")
        for (r in 0 until t.rows) {
            sb.append("<w:tr>")
            var c = 0
            while (c < t.cols) {
                val cell = t.cell(r, c)
                val span = (cell?.colSpan ?: 1).coerceIn(1, t.cols - c)
                sb.append("<w:tc><w:tcPr>")
                if (span > 1) sb.append("""<w:gridSpan w:val="$span"/>""")
                sb.append("</w:tcPr><w:p>")
                if (r == 0) sb.append("""<w:pPr><w:jc w:val="center"/></w:pPr>""")
                sb.append(run(cell?.text.orEmpty(), if (r == 0) "<w:b/>" else ""))
                sb.append("</w:p></w:tc>")
                c += span
            }
            sb.append("</w:tr>")
        }
        sb.append("</w:tbl>")
        return sb.toString()
    }

    private fun core(title: String) = """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<cp:coreProperties xmlns:cp="http://schemas.openxmlformats.org/package/2006/metadata/core-properties" xmlns:dc="http://purl.org/dc/elements/1.1/"><dc:title>${xmlEscape(title)}</dc:title><dc:creator>VIGO Docs</dc:creator></cp:coreProperties>"""

    private const val CONTENT_TYPES = """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<Types xmlns="http://schemas.openxmlformats.org/package/2006/content-types"><Default Extension="rels" ContentType="application/vnd.openxmlformats-package.relationships+xml"/><Default Extension="xml" ContentType="application/xml"/><Override PartName="/word/document.xml" ContentType="application/vnd.openxmlformats-officedocument.wordprocessingml.document.main+xml"/><Override PartName="/word/styles.xml" ContentType="application/vnd.openxmlformats-officedocument.wordprocessingml.styles+xml"/><Override PartName="/docProps/core.xml" ContentType="application/vnd.openxmlformats-package.core-properties+xml"/></Types>"""

    private const val RELS = """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships"><Relationship Id="rId1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/officeDocument" Target="word/document.xml"/><Relationship Id="rId2" Type="http://schemas.openxmlformats.org/package/2006/relationships/metadata/core-properties" Target="docProps/core.xml"/></Relationships>"""

    private const val DOC_RELS = """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships"><Relationship Id="rId1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/styles" Target="styles.xml"/></Relationships>"""

    private const val STYLES = """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<w:styles xmlns:w="http://schemas.openxmlformats.org/wordprocessingml/2006/main"><w:docDefaults><w:rPrDefault><w:rPr><w:rFonts w:ascii="Times New Roman" w:hAnsi="Times New Roman" w:cs="Times New Roman" w:eastAsia="Times New Roman"/><w:sz w:val="26"/><w:szCs w:val="26"/><w:lang w:val="vi-VN"/></w:rPr></w:rPrDefault><w:pPrDefault><w:pPr><w:spacing w:after="120" w:line="300" w:lineRule="auto"/></w:pPr></w:pPrDefault></w:docDefaults><w:style w:type="paragraph" w:default="1" w:styleId="Normal"><w:name w:val="Normal"/></w:style><w:style w:type="paragraph" w:styleId="Heading1"><w:name w:val="heading 1"/><w:basedOn w:val="Normal"/><w:next w:val="Normal"/><w:pPr><w:keepNext/><w:spacing w:before="240" w:after="120"/><w:outlineLvl w:val="0"/></w:pPr><w:rPr><w:b/><w:sz w:val="32"/><w:szCs w:val="32"/></w:rPr></w:style><w:style w:type="paragraph" w:styleId="ListParagraph"><w:name w:val="List Paragraph"/><w:basedOn w:val="Normal"/><w:pPr><w:ind w:left="360"/></w:pPr></w:style><w:style w:type="paragraph" w:styleId="Small"><w:name w:val="Small"/><w:basedOn w:val="Normal"/><w:rPr><w:color w:val="666666"/><w:sz w:val="18"/></w:rPr></w:style><w:style w:type="table" w:styleId="TableGrid"><w:name w:val="Table Grid"/><w:tblPr><w:tblCellMar><w:left w:w="80" w:type="dxa"/><w:right w:w="80" w:type="dxa"/></w:tblCellMar></w:tblPr></w:style></w:styles>"""
}
