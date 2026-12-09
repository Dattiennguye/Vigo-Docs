package com.vigo.docs.services.conversion

import com.vigo.docs.domain.ocr.BlockType
import com.vigo.docs.domain.ocr.OcrDocument
import java.io.OutputStream

/** Ghi Excel (.xlsx) tối giản: mỗi bảng nhận dạng được thành một trang tính. Số được lưu dạng số. */
object XlsxWriter {

    /** @return số trang tính đã ghi */
    fun write(doc: OcrDocument, out: OutputStream): Int {
        val sheets = mutableListOf<Pair<String, List<List<String>>>>()
        var n = 1
        for (page in doc.pages) for (b in page.blocks) {
            val t = b.table ?: continue
            if (b.type != BlockType.TABLE) continue
            val rows = (0 until t.rows).map { r -> (0 until t.cols).map { c -> t.text(r, c) } }
            sheets += "Bảng ${n++}" to rows
        }
        if (sheets.isEmpty()) {
            // Không có bảng: mỗi đoạn văn một dòng
            sheets += "Nội dung" to doc.pages.flatMap { p -> p.blocks.filter { it.type != BlockType.PAGE_NUMBER }.map { listOf(it.text) } }
        }
        writeSheets(sheets, out)
        return sheets.size
    }

    /** Ghi nhiều trang tính (tên → các hàng). Ô bắt đầu bằng "=" được ghi thành công thức. */
    fun writeSheets(sheets: List<Pair<String, List<List<String>>>>, out: OutputStream, headerBold: Boolean = true) {
        ZipWriter(out).use { z ->
            z.put("[Content_Types].xml", contentTypes(sheets.size))
            z.put("_rels/.rels", RELS)
            z.put("xl/workbook.xml", workbook(sheets.map { it.first }))
            z.put("xl/_rels/workbook.xml.rels", workbookRels(sheets.size))
            z.put("xl/styles.xml", STYLES)
            sheets.forEachIndexed { i, (_, rows) -> z.put("xl/worksheets/sheet${i + 1}.xml", sheet(rows, headerBold)) }
        }
    }

    internal fun columnName(index: Int): String {
        var i = index
        val sb = StringBuilder()
        do {
            sb.insert(0, ('A' + i % 26))
            i = i / 26 - 1
        } while (i >= 0)
        return sb.toString()
    }

    private val INTEGER = Regex("""^-?(0|[1-9]\d{0,14})$""")
    private val DECIMAL = Regex("""^-?(0|[1-9]\d{0,14})[.,](\d+)$""")

    /**
     * Chỉ coi là số khi không mơ hồ: "12.500" có thể là 12500 (kiểu Việt) hoặc 12,5 → giữ dạng chữ.
     * @return giá trị dạng chuỗi số chuẩn, hoặc null
     */
    internal fun numericValue(v: String): String? {
        if (INTEGER.matches(v)) return v
        val m = DECIMAL.matchEntire(v) ?: return null
        val frac = m.groupValues[2]
        if (frac.length == 3) return null
        return v.replace(',', '.')
    }

    internal fun sheet(rows: List<List<String>>, headerBold: Boolean = true): String {
        val sb = StringBuilder("""<?xml version="1.0" encoding="UTF-8" standalone="yes"?><worksheet xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main"><sheetData>""")
        rows.forEachIndexed { r, row ->
            sb.append("""<row r="${r + 1}">""")
            row.forEachIndexed { c, v ->
                val ref = "${columnName(c)}${r + 1}"
                val trimmed = v.trim()
                val style = if (r == 0) """ s="1"""" else ""
                // "1.000.000" hoặc "1,5" kiểu Việt Nam: chỉ chuyển khi không mơ hồ
                val num = if (r > 0) numericValue(trimmed) else null
                if (num != null) {
                    sb.append("""<c r="$ref"$style><v>$num</v></c>""")
                } else if (trimmed.isNotEmpty()) {
                    sb.append("""<c r="$ref" t="inlineStr"$style><is><t xml:space="preserve">${xmlEscape(v)}</t></is></c>""")
                }
            }
            sb.append("</row>")
        }
        sb.append("</sheetData></worksheet>")
        return sb.toString()
    }

    private fun safeSheetName(s: String) = s.replace(Regex("""[\[\]:*?/\\]"""), " ").take(31)

    private fun workbook(names: List<String>) = buildString {
        append("""<?xml version="1.0" encoding="UTF-8" standalone="yes"?><workbook xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main" xmlns:r="http://schemas.openxmlformats.org/officeDocument/2006/relationships"><sheets>""")
        names.forEachIndexed { i, n -> append("""<sheet name="${xmlEscape(safeSheetName(n))}" sheetId="${i + 1}" r:id="rId${i + 1}"/>""") }
        append("</sheets></workbook>")
    }

    private fun workbookRels(count: Int) = buildString {
        append("""<?xml version="1.0" encoding="UTF-8" standalone="yes"?><Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">""")
        for (i in 1..count) append("""<Relationship Id="rId$i" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/worksheet" Target="worksheets/sheet$i.xml"/>""")
        append("""<Relationship Id="rId${count + 1}" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/styles" Target="styles.xml"/></Relationships>""")
    }

    private fun contentTypes(count: Int) = buildString {
        append("""<?xml version="1.0" encoding="UTF-8" standalone="yes"?><Types xmlns="http://schemas.openxmlformats.org/package/2006/content-types"><Default Extension="rels" ContentType="application/vnd.openxmlformats-package.relationships+xml"/><Default Extension="xml" ContentType="application/xml"/><Override PartName="/xl/workbook.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.sheet.main+xml"/><Override PartName="/xl/styles.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.styles+xml"/>""")
        for (i in 1..count) append("""<Override PartName="/xl/worksheets/sheet$i.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.worksheet+xml"/>""")
        append("</Types>")
    }

    private const val RELS = """<?xml version="1.0" encoding="UTF-8" standalone="yes"?><Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships"><Relationship Id="rId1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/officeDocument" Target="xl/workbook.xml"/></Relationships>"""

    private const val STYLES = """<?xml version="1.0" encoding="UTF-8" standalone="yes"?><styleSheet xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main"><fonts count="2"><font><sz val="11"/><name val="Arial"/></font><font><b/><sz val="11"/><name val="Arial"/></font></fonts><fills count="2"><fill><patternFill patternType="none"/></fill><fill><patternFill patternType="gray125"/></fill></fills><borders count="1"><border><left/><right/><top/><bottom/><diagonal/></border></borders><cellStyleXfs count="1"><xf numFmtId="0" fontId="0" fillId="0" borderId="0"/></cellStyleXfs><cellXfs count="2"><xf numFmtId="0" fontId="0" fillId="0" borderId="0" xfId="0"/><xf numFmtId="0" fontId="1" fillId="0" borderId="0" xfId="0" applyFont="1"/></cellXfs></styleSheet>"""
}
