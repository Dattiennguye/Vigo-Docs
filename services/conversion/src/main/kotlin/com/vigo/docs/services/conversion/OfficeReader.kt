package com.vigo.docs.services.conversion

import com.vigo.docs.domain.office.DocNode
import com.vigo.docs.domain.office.ImageNode
import com.vigo.docs.domain.office.PageBreakNode
import com.vigo.docs.domain.office.ParaAlign
import com.vigo.docs.domain.office.Paragraph
import com.vigo.docs.domain.office.Presentation
import com.vigo.docs.domain.office.RichDocument
import com.vigo.docs.domain.office.Sheet
import com.vigo.docs.domain.office.Slide
import com.vigo.docs.domain.office.SlideItem
import com.vigo.docs.domain.office.TableNode
import com.vigo.docs.domain.office.TextRun
import com.vigo.docs.domain.office.Workbook
import org.xml.sax.Attributes
import org.xml.sax.helpers.DefaultHandler
import java.io.File
import java.io.InputStream
import java.util.zip.ZipFile
import javax.xml.parsers.SAXParserFactory

/**
 * Đọc tài liệu Office Open XML (DOCX / XLSX / PPTX) bằng SAX — nhẹ, không nạp cả tệp vào RAM,
 * không phụ thuộc thư viện ngoài. Chỉ lấy nội dung & định dạng cơ bản (đủ để xem, sửa nhẹ, chuyển đổi).
 * Định dạng nhị phân cũ (DOC/XLS/PPT) không được hỗ trợ.
 */
object OfficeReader {

    private const val EMU_PER_PT = 12700f
    private const val MAX_ROWS = 20_000
    private const val MAX_COLS = 200

    private fun sax(input: InputStream, handler: DefaultHandler) {
        val f = SAXParserFactory.newInstance().apply { isNamespaceAware = false }
        runCatching { f.setFeature("http://apache.org/xml/features/disallow-doctype-decl", true) }
        f.newSAXParser().parse(input, handler)
    }

    private fun ZipFile.text(name: String): InputStream? = getEntry(name)?.let { getInputStream(it) }

    /** Đọc quan hệ (rels): Id → đường dẫn đầy đủ trong gói. */
    private fun rels(zip: ZipFile, relsPath: String, baseDir: String): Map<String, String> {
        val out = HashMap<String, String>()
        val input = zip.text(relsPath) ?: return out
        input.use {
            sax(it, object : DefaultHandler() {
                override fun startElement(uri: String?, localName: String?, qName: String, a: Attributes) {
                    if (qName.endsWith("Relationship")) {
                        val id = a.getValue("Id") ?: return
                        val target = a.getValue("Target") ?: return
                        if (a.getValue("TargetMode") == "External") return
                        out[id] = resolve(baseDir, target)
                    }
                }
            })
        }
        return out
    }

    private fun resolve(base: String, target: String): String {
        if (target.startsWith("/")) return target.removePrefix("/")
        val parts = (if (base.isEmpty()) emptyList() else base.split('/')).toMutableList()
        for (seg in target.split('/')) {
            when (seg) {
                ".." -> if (parts.isNotEmpty()) parts.removeAt(parts.lastIndex)
                ".", "" -> Unit
                else -> parts += seg
            }
        }
        return parts.joinToString("/")
    }

    private fun extractMedia(zip: ZipFile, path: String, outDir: File): File? {
        val e = zip.getEntry(path) ?: return null
        outDir.mkdirs()
        val f = File(outDir, path.replace('/', '_'))
        if (!f.exists()) zip.getInputStream(e).use { i -> f.outputStream().use { i.copyTo(it) } }
        return f
    }

    // ======================= DOCX =======================

    fun readDocx(file: File, title: String, mediaDir: File): RichDocument = ZipFile(file).use { zip ->
        // styleId → cấp tiêu đề
        val headingStyles = HashMap<String, Int>()
        // styleId của kiểu danh sách (Word hay gắn đánh số/gạch đầu dòng vào kiểu, không vào đoạn)
        val listStyles = HashSet<String>()
        zip.text("word/styles.xml")?.use { input ->
            sax(input, object : DefaultHandler() {
                var styleId: String? = null
                override fun startElement(uri: String?, localName: String?, q: String, a: Attributes) {
                    when (q) {
                        "w:style" -> styleId = a.getValue("w:styleId")
                        "w:name" -> {
                            val name = a.getValue("w:val")?.lowercase() ?: return
                            val id = styleId ?: return
                            val lvl = when {
                                name == "title" -> 1
                                name.startsWith("heading ") -> name.removePrefix("heading ").toIntOrNull()
                                else -> null
                            }
                            if (lvl != null) headingStyles[id] = lvl.coerceIn(1, 6)
                            if (name.startsWith("list bullet") || name.startsWith("list number")) listStyles += id
                        }
                        "w:numPr" -> styleId?.let { listStyles += it }
                    }
                }
            })
        }
        val rel = rels(zip, "word/_rels/document.xml.rels", "word")
        val nodes = mutableListOf<DocNode>()
        val input = zip.text("word/document.xml") ?: throw IllegalArgumentException("not a docx")
        input.use {
            sax(it, DocxHandler(nodes, headingStyles, listStyles) { rid -> rel[rid]?.let { p -> extractMedia(zip, p, mediaDir) } })
        }
        RichDocument(title, nodes)
    }

    private class DocxHandler(
        val out: MutableList<DocNode>,
        val headingStyles: Map<String, Int>,
        val listStyles: Set<String>,
        val image: (String) -> File?,
    ) : DefaultHandler() {
        // ngăn xếp bảng: mỗi bảng = danh sách hàng, mỗi hàng = danh sách ô, mỗi ô = danh sách đoạn
        private val tables = ArrayDeque<MutableList<MutableList<MutableList<Paragraph>>>>()
        private var runs = mutableListOf<TextRun>()
        private var inPara = false
        private var heading = 0
        private var align = ParaAlign.LEFT
        private var bullet = false
        private var inRun = false
        private var inRPr = false
        private var bold = false; private var italic = false; private var underline = false
        private var size: Float? = null; private var color: Int? = null; private var font: com.vigo.docs.domain.model.TextFont? = null
        private var inText = false
        private val text = StringBuilder()
        private var extentW = 0L; private var extentH = 0L
        private val pendingImages = mutableListOf<ImageNode>()

        private fun emit(node: DocNode) {
            val t = tables.lastOrNull()
            if (t != null && node is Paragraph) t.lastOrNull()?.lastOrNull()?.add(node)
            else if (t == null) out += node
        }

        override fun startElement(uri: String?, localName: String?, q: String, a: Attributes) {
            when (q) {
                "w:tbl" -> tables.addLast(mutableListOf())
                "w:tr" -> tables.lastOrNull()?.add(mutableListOf())
                "w:tc" -> tables.lastOrNull()?.lastOrNull()?.add(mutableListOf())
                "w:p" -> { inPara = true; runs = mutableListOf(); heading = 0; align = ParaAlign.LEFT; bullet = false }
                "w:pStyle" -> {
                    val st = a.getValue("w:val")
                    heading = headingStyles[st] ?: heading
                    if (st in listStyles) bullet = true
                }
                "w:outlineLvl" -> a.getValue("w:val")?.toIntOrNull()?.let { if (heading == 0) heading = (it + 1).coerceIn(1, 6) }
                "w:jc" -> if (!inRPr) align = when (a.getValue("w:val")) {
                    "center" -> ParaAlign.CENTER; "right", "end" -> ParaAlign.RIGHT; "both", "distribute" -> ParaAlign.JUSTIFY; else -> ParaAlign.LEFT
                }
                "w:numPr" -> bullet = true
                "w:r" -> { inRun = true; bold = false; italic = false; underline = false; size = null; color = null; font = null }
                "w:rFonts" -> if (inRPr) font = com.vigo.docs.domain.model.TextFont.fromName(a.getValue("w:ascii") ?: a.getValue("w:hAnsi"))
                "w:rPr" -> if (inRun) inRPr = true
                "w:b" -> if (inRPr) bold = a.getValue("w:val").let { it == null || it == "1" || it == "true" }
                "w:i" -> if (inRPr) italic = a.getValue("w:val").let { it == null || it == "1" || it == "true" }
                "w:u" -> if (inRPr) underline = a.getValue("w:val").let { it != null && it != "none" }
                "w:sz" -> if (inRPr) size = a.getValue("w:val")?.toFloatOrNull()?.div(2f)
                "w:color" -> if (inRPr) color = a.getValue("w:val")?.takeIf { it.length == 6 }?.toIntOrNull(16)?.let { it or 0xFF000000.toInt() }
                "w:t" -> { inText = true; text.setLength(0) }
                "w:tab" -> if (inRun) addRun("\t")
                "w:br" -> if (a.getValue("w:type") == "page") {
                    flushPara(); emit(PageBreakNode)
                } else if (inRun) addRun("\n")
                "wp:extent" -> { extentW = a.getValue("cx")?.toLongOrNull() ?: 0; extentH = a.getValue("cy")?.toLongOrNull() ?: 0 }
                "a:blip" -> a.getValue("r:embed")?.let { rid ->
                    image(rid)?.let { f ->
                        val w = if (extentW > 0) extentW / EMU_PER_PT else 300f
                        val h = if (extentH > 0) extentH / EMU_PER_PT else 200f
                        pendingImages += ImageNode(f.absolutePath, w, h)
                    }
                }
            }
        }

        private fun addRun(t: String) {
            runs += TextRun(t, bold, italic, underline, size, color, font)
        }

        override fun characters(ch: CharArray, start: Int, length: Int) {
            if (inText) text.append(ch, start, length)
        }

        private fun flushPara() {
            if (runs.isNotEmpty()) {
                emit(Paragraph(merge(runs), heading, align, bullet))
                runs = mutableListOf()
            }
        }

        override fun endElement(uri: String?, localName: String?, q: String) {
            when (q) {
                "w:t" -> { inText = false; if (text.isNotEmpty()) addRun(text.toString()) }
                "w:rPr" -> inRPr = false
                "w:r" -> inRun = false
                "w:p" -> {
                    inPara = false
                    // đoạn rỗng vẫn giữ để có khoảng trắng như bản gốc
                    emit(Paragraph(merge(runs), heading, align, bullet))
                    runs = mutableListOf()
                    if (pendingImages.isNotEmpty() && tables.isEmpty()) { out.addAll(pendingImages); }
                    pendingImages.clear()
                }
                "w:tbl" -> {
                    val t = tables.removeLast()
                    val node = TableNode(t.map { r -> r.map { c -> c.toList() } })
                    val parent = tables.lastOrNull()
                    if (parent == null) out += node
                    else {
                        // bảng lồng: làm phẳng thành các đoạn trong ô cha
                        node.rows.forEach { r -> parent.lastOrNull()?.lastOrNull()?.add(Paragraph(listOf(TextRun(r.joinToString(" | ") { c -> c.joinToString(" ") { it.text } })))) }
                    }
                }
            }
        }

        private fun merge(rs: List<TextRun>): List<TextRun> {
            val out = mutableListOf<TextRun>()
            for (r in rs) {
                val last = out.lastOrNull()
                if (last != null && last.copy(text = "") == r.copy(text = "")) out[out.lastIndex] = last.copy(text = last.text + r.text) else out += r
            }
            return out
        }
    }

    // ======================= XLSX =======================

    fun readXlsx(file: File): Workbook = ZipFile(file).use { zip ->
        val shared = mutableListOf<String>()
        zip.text("xl/sharedStrings.xml")?.use { input ->
            sax(input, object : DefaultHandler() {
                val sb = StringBuilder(); var inSi = false; var inT = false; var inRPh = false
                override fun startElement(uri: String?, l: String?, q: String, a: Attributes) {
                    when (q) { "si" -> { inSi = true; sb.setLength(0) }; "t" -> inT = true; "rPh" -> inRPh = true }
                }
                override fun characters(ch: CharArray, s: Int, n: Int) { if (inSi && inT && !inRPh) sb.append(ch, s, n) }
                override fun endElement(uri: String?, l: String?, q: String) {
                    when (q) { "si" -> { inSi = false; shared += sb.toString() }; "t" -> inT = false; "rPh" -> inRPh = false }
                }
            })
        }
        val wbRels = rels(zip, "xl/_rels/workbook.xml.rels", "xl")
        val sheetsMeta = mutableListOf<Pair<String, String>>()
        zip.text("xl/workbook.xml")?.use { input ->
            sax(input, object : DefaultHandler() {
                override fun startElement(uri: String?, l: String?, q: String, a: Attributes) {
                    if (q == "sheet") {
                        val name = a.getValue("name") ?: "Sheet"
                        val rid = a.getValue("r:id") ?: return
                        wbRels[rid]?.let { sheetsMeta += name to it }
                    }
                }
            })
        }
        var truncated = false
        val sheets = sheetsMeta.map { (name, path) ->
            val cells = HashMap<Int, HashMap<Int, String>>()
            var maxRow = -1; var maxCol = -1
            zip.text(path)?.use { input ->
                sax(input, object : DefaultHandler() {
                    var ref = ""; var type = ""; var inV = false; var inIs = false; var inT = false; var inF = false
                    val sb = StringBuilder()
                    val fsb = StringBuilder()
                    var autoCol = 0; var row = -1
                    override fun startElement(uri: String?, l: String?, q: String, a: Attributes) {
                        when (q) {
                            "row" -> { row = (a.getValue("r")?.toIntOrNull() ?: (row + 2)) - 1; autoCol = 0 }
                            "c" -> { ref = a.getValue("r") ?: ""; type = a.getValue("t") ?: ""; sb.setLength(0); fsb.setLength(0) }
                            "v" -> inV = true
                            "f" -> inF = true
                            "is" -> inIs = true
                            "t" -> if (inIs) inT = true
                        }
                    }
                    override fun characters(ch: CharArray, s: Int, n: Int) { if (inV || inT) sb.append(ch, s, n); if (inF) fsb.append(ch, s, n) }
                    override fun endElement(uri: String?, l: String?, q: String) {
                        when (q) {
                            "v" -> inV = false
                            "f" -> inF = false
                            "t" -> inT = false
                            "is" -> inIs = false
                            "c" -> {
                                val col = if (ref.isNotEmpty()) colOf(ref) else autoCol
                                autoCol = col + 1
                                if (row >= MAX_ROWS || col >= MAX_COLS) { truncated = true; return }
                                val raw = sb.toString()
                                val value = when (type) {
                                    "s" -> raw.toIntOrNull()?.let { shared.getOrNull(it) } ?: ""
                                    "b" -> if (raw == "1") "TRUE" else "FALSE"
                                    else -> raw
                                }.ifEmpty { if (fsb.isNotEmpty()) "=" + fsb.toString() else "" }
                                if (value.isNotEmpty()) {
                                    cells.getOrPut(row) { HashMap() }[col] = value
                                    maxRow = maxOf(maxRow, row); maxCol = maxOf(maxCol, col)
                                }
                            }
                        }
                    }
                })
            }
            val rows = (0..maxRow).map { r -> (0..maxCol).map { c -> cells[r]?.get(c).orEmpty() } }
            Sheet(name, rows)
        }
        Workbook(sheets, truncated)
    }

    private fun colOf(ref: String): Int {
        var c = 0
        for (ch in ref) { if (ch.isLetter()) c = c * 26 + (ch.uppercaseChar() - 'A' + 1) else break }
        return c - 1
    }

    // ======================= PPTX =======================

    fun readPptx(file: File, mediaDir: File): Presentation = ZipFile(file).use { zip ->
        var cx = 9_144_000L; var cy = 5_143_500L
        val order = mutableListOf<String>()
        zip.text("ppt/presentation.xml")?.use { input ->
            sax(input, object : DefaultHandler() {
                override fun startElement(uri: String?, l: String?, q: String, a: Attributes) {
                    when (q) {
                        "p:sldSz" -> { cx = a.getValue("cx")?.toLongOrNull() ?: cx; cy = a.getValue("cy")?.toLongOrNull() ?: cy }
                        "p:sldId" -> a.getValue("r:id")?.let { order += it }
                    }
                }
            })
        }
        val presRels = rels(zip, "ppt/_rels/presentation.xml.rels", "ppt")
        val slides = order.mapNotNull { presRels[it] }.mapIndexed { idx, path ->
            val dir = path.substringBeforeLast('/')
            val name = path.substringAfterLast('/')
            val sRels = rels(zip, "$dir/_rels/$name.rels", dir)
            val items = mutableListOf<SlideItem>()
            zip.text(path)?.use { input -> sax(input, SlideHandler(items, cx, cy) { rid -> sRels[rid]?.let { p -> extractMedia(zip, p, mediaDir) } }) }
            Slide(idx, items)
        }
        Presentation(cx, cy, slides)
    }

    private class SlideHandler(val out: MutableList<SlideItem>, val cx: Long, val cy: Long, val image: (String) -> File?) : DefaultHandler() {
        var inSp = false; var inPic = false; var isTitle = false
        var x = 0L; var y = 0L; var w = 0L; var h = 0L
        val paras = mutableListOf<Paragraph>()
        var runs = mutableListOf<TextRun>()
        var align = ParaAlign.LEFT
        var bold = false; var italic = false; var size: Float? = null
        var inT = false; val sb = StringBuilder()
        var picFile: File? = null
        var depth = 0

        override fun startElement(uri: String?, l: String?, q: String, a: Attributes) {
            when (q) {
                "p:sp" -> { inSp = true; isTitle = false; paras.clear(); x = 0; y = 0; w = 0; h = 0 }
                "p:pic" -> { inPic = true; picFile = null; x = 0; y = 0; w = 0; h = 0 }
                "p:ph" -> if (inSp) a.getValue("type")?.let { if (it == "title" || it == "ctrTitle") isTitle = true }
                "a:off" -> if (inSp || inPic) { x = a.getValue("x")?.toLongOrNull() ?: 0; y = a.getValue("y")?.toLongOrNull() ?: 0 }
                "a:ext" -> if ((inSp || inPic) && w == 0L) { w = a.getValue("cx")?.toLongOrNull() ?: 0; h = a.getValue("cy")?.toLongOrNull() ?: 0 }
                "a:p" -> { runs = mutableListOf(); align = ParaAlign.LEFT }
                "a:pPr" -> align = when (a.getValue("algn")) { "ctr" -> ParaAlign.CENTER; "r" -> ParaAlign.RIGHT; "just" -> ParaAlign.JUSTIFY; else -> ParaAlign.LEFT }
                "a:rPr", "a:endParaRPr" -> {
                    bold = a.getValue("b") == "1"; italic = a.getValue("i") == "1"
                    size = a.getValue("sz")?.toFloatOrNull()?.div(100f)
                }
                "a:t" -> { inT = true; sb.setLength(0) }
                "a:blip" -> if (inPic) picFile = a.getValue("r:embed")?.let(image)
            }
        }

        override fun characters(ch: CharArray, s: Int, n: Int) { if (inT) sb.append(ch, s, n) }

        override fun endElement(uri: String?, l: String?, q: String) {
            when (q) {
                "a:t" -> { inT = false; runs += TextRun(sb.toString(), bold, italic, false, size) }
                "a:p" -> if (inSp) paras += Paragraph(runs.toList(), 0, align)
                "p:sp" -> {
                    inSp = false
                    if (paras.any { it.text.isNotBlank() }) {
                        // Vị trí kế thừa từ bố cục mẫu (không có xfrm): dùng vị trí chuẩn
                        val bodyCount = out.count { it is SlideItem.TextBox && !it.isTitle }
                        val (bx, by, bw, bh) = if (w > 0 && h > 0) listOf(nx(x), ny(y), nx(w), ny(h))
                        else if (isTitle) listOf(0.06f, 0.05f, 0.88f, 0.16f)
                        else listOf(0.06f, 0.24f + bodyCount * 0.05f, 0.88f, 0.68f)
                        out += SlideItem.TextBox(bx, by, bw, bh, paras.toList(), isTitle)
                    }
                }
                "p:pic" -> {
                    inPic = false
                    picFile?.let { out += SlideItem.Picture(nx(x), ny(y), nx(w), ny(h), it.absolutePath) }
                }
            }
        }

        fun nx(v: Long) = if (cx <= 0) 0f else v.toFloat() / cx
        fun ny(v: Long) = if (cy <= 0) 0f else v.toFloat() / cy
    }

    // ======================= TXT / CSV =======================

    fun textToDocument(text: String, title: String): RichDocument =
        RichDocument(title, text.split('\n').map { Paragraph(listOf(TextRun(it.trimEnd('\r')))) })
}
