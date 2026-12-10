package com.vigo.docs.domain.office

/** Mô hình tài liệu văn bản (đọc từ DOCX / TXT) — dùng để xem, sửa nhẹ và chuyển đổi. */
data class TextRun(
    val text: String,
    val bold: Boolean = false,
    val italic: Boolean = false,
    val underline: Boolean = false,
    val sizePt: Float? = null,
    val colorArgb: Int? = null,
    /** Kiểu chữ (null = mặc định của tài liệu) */
    val font: com.vigo.docs.domain.model.TextFont? = null,
)

enum class ParaAlign { LEFT, CENTER, RIGHT, JUSTIFY }

sealed interface DocNode

data class Paragraph(
    val runs: List<TextRun>,
    /** 0 = đoạn thường, 1..6 = tiêu đề cấp n */
    val headingLevel: Int = 0,
    val align: ParaAlign = ParaAlign.LEFT,
    val bullet: Boolean = false,
) : DocNode {
    val text: String get() = runs.joinToString("") { it.text }
}

data class TableNode(val rows: List<List<List<Paragraph>>>) : DocNode {
    val columnCount: Int get() = rows.maxOfOrNull { it.size } ?: 0
}

/** Ảnh đã giải nén ra tệp tạm; kích thước theo pt. */
data class ImageNode(val path: String, val widthPt: Float, val heightPt: Float) : DocNode

data object PageBreakNode : DocNode

data class RichDocument(val title: String, val nodes: List<DocNode>) {
    fun plainText(): String = nodes.joinToString("\n") { n ->
        when (n) {
            is Paragraph -> (if (n.bullet) "• " else "") + n.text
            is TableNode -> n.rows.joinToString("\n") { r -> r.joinToString("\t") { c -> c.joinToString(" ") { it.text } } }
            is ImageNode -> ""
            PageBreakNode -> "\u000C"
        }
    }.replace(Regex("\n{3,}"), "\n\n").trim() + "\n"
}

/** Bảng tính */
data class Sheet(val name: String, val rows: List<List<String>>) {
    val columnCount: Int get() = rows.maxOfOrNull { it.size } ?: 0
}

data class Workbook(val sheets: List<Sheet>, val truncated: Boolean = false)

/** Trình chiếu: các phần tử đặt theo toạ độ chuẩn hoá 0..1 của slide. */
sealed interface SlideItem {
    val x: Float; val y: Float; val w: Float; val h: Float
    data class TextBox(override val x: Float, override val y: Float, override val w: Float, override val h: Float, val paragraphs: List<Paragraph>, val isTitle: Boolean) : SlideItem
    data class Picture(override val x: Float, override val y: Float, override val w: Float, override val h: Float, val path: String) : SlideItem
}

data class Slide(val index: Int, val items: List<SlideItem>) {
    val title: String get() = items.filterIsInstance<SlideItem.TextBox>().firstOrNull { it.isTitle }?.paragraphs?.joinToString(" ") { it.text }.orEmpty()
}

data class Presentation(val widthEmu: Long, val heightEmu: Long, val slides: List<Slide>) {
    val aspect: Float get() = if (widthEmu <= 0) 0.5625f else heightEmu.toFloat() / widthEmu
}

/** Biểu thức Excel đơn giản cho trình sửa bảng tính (SUM, AVERAGE, MIN, MAX, COUNT, + - * /, ô A1, vùng A1:B3). */
object Formula {
    class FormulaError(msg: String) : Exception(msg)

    fun isFormula(s: String) = s.startsWith("=") && s.length > 1

    fun colIndex(letters: String): Int = letters.uppercase().fold(0) { acc, c -> acc * 26 + (c - 'A' + 1) } - 1

    fun colName(index: Int): String {
        var i = index
        val sb = StringBuilder()
        do { sb.insert(0, 'A' + i % 26); i = i / 26 - 1 } while (i >= 0)
        return sb.toString()
    }

    /** @param cell lấy giá trị thô của ô (row, col) */
    fun evaluate(expr: String, cell: (Int, Int) -> String, depth: Int = 0): Double {
        if (depth > 20) throw FormulaError("#CYCLE")
        val p = Parser(expr.removePrefix("=").trim(), cell, depth)
        val v = p.parseExpr()
        if (!p.atEnd()) throw FormulaError("#SYNTAX")
        return v
    }

    fun display(raw: String, cell: (Int, Int) -> String): String {
        if (!isFormula(raw)) return raw
        return try {
            val v = evaluate(raw, cell)
            if (v == Math.floor(v) && !v.isInfinite() && kotlin.math.abs(v) < 1e15) v.toLong().toString()
            else String.format(java.util.Locale.US, "%.4f", v).trimEnd('0').trimEnd('.')
        } catch (e: FormulaError) {
            e.message ?: "#ERR"
        } catch (e: Exception) {
            "#ERR"
        }
    }

    private class Parser(val s: String, val cell: (Int, Int) -> String, val depth: Int) {
        var i = 0
        fun atEnd(): Boolean { skip(); return i >= s.length }
        fun skip() { while (i < s.length && s[i] == ' ') i++ }

        fun parseExpr(): Double {
            var v = parseTerm()
            while (true) {
                skip()
                if (i < s.length && (s[i] == '+' || s[i] == '-')) { val op = s[i++]; val r = parseTerm(); v = if (op == '+') v + r else v - r } else return v
            }
        }

        fun parseTerm(): Double {
            var v = parseFactor()
            while (true) {
                skip()
                if (i < s.length && (s[i] == '*' || s[i] == '/')) {
                    val op = s[i++]; val r = parseFactor()
                    v = if (op == '*') v * r else { if (r == 0.0) throw FormulaError("#DIV/0!"); v / r }
                } else return v
            }
        }

        fun parseFactor(): Double {
            skip()
            if (i >= s.length) throw FormulaError("#SYNTAX")
            val c = s[i]
            if (c == '-') { i++; return -parseFactor() }
            if (c == '(') { i++; val v = parseExpr(); skip(); expect(')'); return v }
            if (c.isDigit() || c == '.') {
                val st = i
                while (i < s.length && (s[i].isDigit() || s[i] == '.')) i++
                return s.substring(st, i).toDoubleOrNull() ?: throw FormulaError("#VALUE!")
            }
            if (c.isLetter()) {
                val st = i
                while (i < s.length && s[i].isLetter()) i++
                val name = s.substring(st, i).uppercase()
                skip()
                if (i < s.length && s[i] == '(') {
                    i++
                    val values = mutableListOf<Double>()
                    while (true) {
                        skip()
                        if (i < s.length && s[i] == ')') { i++; break }
                        values += parseArg()
                        skip()
                        if (i < s.length && (s[i] == ',' || s[i] == ';')) i++
                    }
                    return when (name) {
                        "SUM" -> values.sum()
                        "AVERAGE", "AVG" -> if (values.isEmpty()) throw FormulaError("#DIV/0!") else values.average()
                        "MIN" -> values.minOrNull() ?: 0.0
                        "MAX" -> values.maxOrNull() ?: 0.0
                        "COUNT" -> values.size.toDouble()
                        "ROUND" -> if (values.size >= 2) Math.round(values[0] * Math.pow(10.0, values[1])) / Math.pow(10.0, values[1]) else Math.round(values.firstOrNull() ?: 0.0).toDouble()
                        "ABS" -> kotlin.math.abs(values.firstOrNull() ?: 0.0)
                        else -> throw FormulaError("#NAME?")
                    }
                }
                // tham chiếu ô
                val st2 = i
                while (i < s.length && s[i].isDigit()) i++
                val row = s.substring(st2, i).toIntOrNull() ?: throw FormulaError("#NAME?")
                return cellValue(row - 1, colIndex(name))
            }
            throw FormulaError("#SYNTAX")
        }

        /** Tham số hàm: có thể là vùng A1:B3 */
        fun parseArg(): List<Double> {
            skip()
            val save = i
            val m = Regex("""^([A-Za-z]{1,3})(\d+):([A-Za-z]{1,3})(\d+)""").find(s.substring(i))
            if (m != null) {
                i += m.value.length
                val c1 = colIndex(m.groupValues[1]); val r1 = m.groupValues[2].toInt() - 1
                val c2 = colIndex(m.groupValues[3]); val r2 = m.groupValues[4].toInt() - 1
                val out = mutableListOf<Double>()
                for (r in minOf(r1, r2)..maxOf(r1, r2)) for (c in minOf(c1, c2)..maxOf(c1, c2)) {
                    numberOrNull(r, c)?.let { out += it }
                }
                return out
            }
            i = save
            return listOf(parseExpr())
        }

        fun numberOrNull(r: Int, c: Int): Double? {
            val raw = cell(r, c).trim()
            if (raw.isEmpty()) return null
            return if (isFormula(raw)) evaluate(raw, cell, depth + 1) else raw.replace(',', '.').toDoubleOrNull()
        }

        fun cellValue(r: Int, c: Int): Double = numberOrNull(r, c) ?: 0.0

        fun expect(ch: Char) { if (i < s.length && s[i] == ch) i++ else throw FormulaError("#SYNTAX") }
    }
}
