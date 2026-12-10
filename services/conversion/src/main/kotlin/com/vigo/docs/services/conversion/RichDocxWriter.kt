package com.vigo.docs.services.conversion

import com.vigo.docs.domain.office.ImageNode
import com.vigo.docs.domain.office.PageBreakNode
import com.vigo.docs.domain.office.ParaAlign
import com.vigo.docs.domain.office.Paragraph
import com.vigo.docs.domain.office.RichDocument
import com.vigo.docs.domain.office.TableNode
import com.vigo.docs.domain.office.TextRun
import java.io.File
import java.io.OutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream
import kotlin.math.roundToLong

/** Ghi lại tài liệu (sau khi sửa trong Word Editor) thành DOCX: đoạn, tiêu đề, định dạng chữ, bảng, ảnh. */
object RichDocxWriter {

    private const val EMU_PER_PT = 12700.0

    fun write(doc: RichDocument, out: OutputStream) {
        val images = doc.nodes.filterIsInstance<ImageNode>().filter { File(it.path).exists() }
        val body = StringBuilder()
        var imgIndex = 0
        for (n in doc.nodes) {
            when (n) {
                is Paragraph -> body.append(para(n))
                is TableNode -> body.append(table(n)).append("<w:p/>")
                is ImageNode -> if (n in images) { imgIndex++; body.append(drawing(imgIndex, n)) }
                PageBreakNode -> body.append("""<w:p><w:r><w:br w:type="page"/></w:r></w:p>""")
            }
        }
        val zip = ZipOutputStream(out)
        fun put(name: String, s: String) { zip.putNextEntry(ZipEntry(name)); zip.write(s.toByteArray(Charsets.UTF_8)); zip.closeEntry() }
        put("[Content_Types].xml", """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<Types xmlns="http://schemas.openxmlformats.org/package/2006/content-types"><Default Extension="rels" ContentType="application/vnd.openxmlformats-package.relationships+xml"/><Default Extension="xml" ContentType="application/xml"/><Default Extension="png" ContentType="image/png"/><Default Extension="jpeg" ContentType="image/jpeg"/><Default Extension="jpg" ContentType="image/jpeg"/><Default Extension="gif" ContentType="image/gif"/><Override PartName="/word/document.xml" ContentType="application/vnd.openxmlformats-officedocument.wordprocessingml.document.main+xml"/><Override PartName="/word/styles.xml" ContentType="application/vnd.openxmlformats-officedocument.wordprocessingml.styles+xml"/></Types>""")
        put("_rels/.rels", """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships"><Relationship Id="rId1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/officeDocument" Target="word/document.xml"/></Relationships>""")
        val rels = StringBuilder("""<?xml version="1.0" encoding="UTF-8" standalone="yes"?><Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships"><Relationship Id="rIdStyles" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/styles" Target="styles.xml"/>""")
        images.forEachIndexed { i, img ->
            val ext = ext(img.path)
            rels.append("""<Relationship Id="rIdImg${i + 1}" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/image" Target="media/image${i + 1}.$ext"/>""")
            zip.putNextEntry(ZipEntry("word/media/image${i + 1}.$ext"))
            File(img.path).inputStream().use { it.copyTo(zip) }
            zip.closeEntry()
        }
        rels.append("</Relationships>")
        put("word/_rels/document.xml.rels", rels.toString())
        put("word/styles.xml", STYLES)
        put(
            "word/document.xml",
            """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<w:document xmlns:w="http://schemas.openxmlformats.org/wordprocessingml/2006/main" xmlns:r="http://schemas.openxmlformats.org/officeDocument/2006/relationships" xmlns:wp="http://schemas.openxmlformats.org/drawingml/2006/wordprocessingDrawing" xmlns:a="http://schemas.openxmlformats.org/drawingml/2006/main" xmlns:pic="http://schemas.openxmlformats.org/drawingml/2006/picture"><w:body>$body<w:sectPr><w:pgSz w:w="11906" w:h="16838"/><w:pgMar w:top="1134" w:right="1134" w:bottom="1134" w:left="1418" w:header="567" w:footer="567" w:gutter="0"/></w:sectPr></w:body></w:document>""",
        )
        zip.finish()
    }

    private fun ext(path: String): String = path.substringAfterLast('.', "png").lowercase().let { if (it in setOf("png", "jpg", "jpeg", "gif")) it else "png" }

    private fun para(p: Paragraph): String {
        val pPr = buildString {
            if (p.headingLevel in 1..6) append("""<w:pStyle w:val="Heading${p.headingLevel}"/>""")
            if (p.bullet) append("""<w:ind w:left="360" w:hanging="360"/>""")
            when (p.align) {
                ParaAlign.CENTER -> append("""<w:jc w:val="center"/>""")
                ParaAlign.RIGHT -> append("""<w:jc w:val="right"/>""")
                ParaAlign.JUSTIFY -> append("""<w:jc w:val="both"/>""")
                ParaAlign.LEFT -> Unit
            }
        }
        val runs = (if (p.bullet) listOf(TextRun("• ")) else emptyList()) + p.runs
        return "<w:p>${if (pPr.isNotEmpty()) "<w:pPr>$pPr</w:pPr>" else ""}${runs.joinToString("") { run(it) }}</w:p>"
    }

    private fun run(r: TextRun): String {
        val rPr = buildString {
            r.font?.let { val f = it.docxName; append("""<w:rFonts w:ascii="$f" w:hAnsi="$f" w:cs="$f"/>""") }
            if (r.bold) append("<w:b/>")
            if (r.italic) append("<w:i/>")
            if (r.underline) append("""<w:u w:val="single"/>""")
            r.colorArgb?.let { append("""<w:color w:val="${String.format("%06X", it and 0xFFFFFF)}"/>""") }
            r.sizePt?.let { val hp = (it * 2).roundToLong(); append("""<w:sz w:val="$hp"/><w:szCs w:val="$hp"/>""") }
        }
        val parts = r.text.split('\n')
        return parts.mapIndexed { i, t ->
            (if (i > 0) "<w:r><w:br/></w:r>" else "") +
                """<w:r>${if (rPr.isNotEmpty()) "<w:rPr>$rPr</w:rPr>" else ""}<w:t xml:space="preserve">${xmlEscape(t)}</w:t></w:r>"""
        }.joinToString("")
    }

    private fun table(t: TableNode): String {
        val cols = t.columnCount.coerceAtLeast(1)
        val sb = StringBuilder("""<w:tbl><w:tblPr><w:tblW w:w="5000" w:type="pct"/><w:tblBorders>""")
        for (side in listOf("top", "left", "bottom", "right", "insideH", "insideV")) sb.append("""<w:$side w:val="single" w:sz="4" w:space="0" w:color="808080"/>""")
        sb.append("</w:tblBorders></w:tblPr><w:tblGrid>")
        repeat(cols) { sb.append("""<w:gridCol w:w="${9000 / cols}"/>""") }
        sb.append("</w:tblGrid>")
        for (row in t.rows) {
            sb.append("<w:tr>")
            for (c in 0 until cols) {
                val cell = row.getOrNull(c).orEmpty()
                sb.append("<w:tc><w:tcPr/>")
                if (cell.isEmpty()) sb.append("<w:p/>") else cell.forEach { sb.append(para(it)) }
                sb.append("</w:tc>")
            }
            sb.append("</w:tr>")
        }
        sb.append("</w:tbl>")
        return sb.toString()
    }

    private fun drawing(i: Int, n: ImageNode): String {
        val maxW = 6.3 * 72 // ~ bề rộng vùng in
        val k = if (n.widthPt > maxW) maxW / n.widthPt else 1.0
        val cx = (n.widthPt * k * EMU_PER_PT).roundToLong()
        val cy = (n.heightPt * k * EMU_PER_PT).roundToLong()
        return """<w:p><w:r><w:drawing><wp:inline distT="0" distB="0" distL="0" distR="0"><wp:extent cx="$cx" cy="$cy"/><wp:docPr id="$i" name="Image $i"/><a:graphic><a:graphicData uri="http://schemas.openxmlformats.org/drawingml/2006/picture"><pic:pic><pic:nvPicPr><pic:cNvPr id="$i" name="image$i"/><pic:cNvPicPr/></pic:nvPicPr><pic:blipFill><a:blip r:embed="rIdImg$i"/><a:stretch><a:fillRect/></a:stretch></pic:blipFill><pic:spPr><a:xfrm><a:off x="0" y="0"/><a:ext cx="$cx" cy="$cy"/></a:xfrm><a:prstGeom prst="rect"><a:avLst/></a:prstGeom></pic:spPr></pic:pic></a:graphicData></a:graphic></wp:inline></w:drawing></w:r></w:p>"""
    }

    private val STYLES = """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<w:styles xmlns:w="http://schemas.openxmlformats.org/wordprocessingml/2006/main"><w:docDefaults><w:rPrDefault><w:rPr><w:rFonts w:ascii="Times New Roman" w:hAnsi="Times New Roman" w:cs="Times New Roman"/><w:sz w:val="26"/><w:szCs w:val="26"/><w:lang w:val="vi-VN"/></w:rPr></w:rPrDefault><w:pPrDefault><w:pPr><w:spacing w:after="120" w:line="300" w:lineRule="auto"/></w:pPr></w:pPrDefault></w:docDefaults><w:style w:type="paragraph" w:default="1" w:styleId="Normal"><w:name w:val="Normal"/></w:style>""" +
        (1..6).joinToString("") { l ->
            val sz = when (l) { 1 -> 36; 2 -> 30; 3 -> 28; 4 -> 26; else -> 24 }
            """<w:style w:type="paragraph" w:styleId="Heading$l"><w:name w:val="heading $l"/><w:basedOn w:val="Normal"/><w:next w:val="Normal"/><w:pPr><w:keepNext/><w:spacing w:before="240" w:after="120"/><w:outlineLvl w:val="${l - 1}"/></w:pPr><w:rPr><w:b/><w:sz w:val="$sz"/><w:szCs w:val="$sz"/></w:rPr></w:style>"""
        } + "</w:styles>"
}
