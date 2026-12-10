package com.vigo.docs.domain.ocr

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class LayoutAnalyzerTest {
    private fun line(t: String, l: Int, top: Int, r: Int, h: Int = 30, conf: Float = 0.95f) =
        OcrLine(t, Box(l, top, r, top + h), conf, listOf(OcrWord(t, Box(l, top, r, top + h), conf)))

    private fun block(vararg lines: OcrLine) = RawBlock(Box.unionOf(lines.map { it.box }), lines.toList())

    @Test fun headingDetectedByLargerText() {
        val blocks = LayoutAnalyzer.analyze(
            1240, 1754,
            listOf(
                block(line("HỢP ĐỒNG MUA BÁN", 400, 200, 840, h = 60)),
                block(line("Điều 1. Nội dung", 100, 320, 900), line("Bên A đồng ý bán cho bên B", 100, 360, 1100), line("các hàng hóa sau đây", 100, 400, 700)),
                block(line("Bên B thanh toán đủ", 100, 460, 900), line("trong vòng 30 ngày", 100, 500, 900)),
            ),
            "p0",
        )
        assertEquals(BlockType.HEADING, blocks.first().type)
        assertEquals(Align.CENTER, blocks.first().style.align)
        assertEquals(BlockType.PARAGRAPH, blocks[1].type)
    }

    @Test fun pageNumberAndHeaderAndOrder() {
        val blocks = LayoutAnalyzer.analyze(
            1240, 1754,
            listOf(
                block(line("- 3 -", 600, 1700, 660, h = 24)),
                block(line("Nội dung chính của trang", 100, 400, 1100)),
                block(line("CÔNG TY VIGO", 100, 40, 400, h = 24)),
            ),
            "p",
        )
        assertEquals(listOf(BlockType.HEADER, BlockType.PARAGRAPH, BlockType.PAGE_NUMBER), blocks.map { it.type })
    }

    @Test fun twoColumnReadingOrder() {
        val blocks = LayoutAnalyzer.analyze(
            1240, 1754,
            listOf(
                block(line("Trái 1 đoạn văn khá dài ở cột trái", 80, 300, 580)),
                block(line("Phải 1 đoạn văn khá dài ở cột phải", 660, 300, 1160)),
                block(line("Trái 2 đoạn văn khá dài ở cột trái", 80, 700, 580)),
                block(line("Phải 2 đoạn văn khá dài ở cột phải", 660, 700, 1160)),
            ),
            "p",
        )
        assertEquals(listOf("Trái 1", "Trái 2", "Phải 1", "Phải 2"), blocks.map { it.text.take(6) })
    }

    @Test fun tableDetected() {
        val rows = (0 until 4).map { r ->
            val y = 300 + r * 50
            block(line("STT$r", 100, y, 180), line("Tên $r", 400, y, 520), line("${r * 1000}", 800, y, 900))
        }
        val blocks = LayoutAnalyzer.analyze(1240, 1754, rows, "p")
        val table = blocks.single { it.type == BlockType.TABLE }.table
        assertNotNull(table)
        assertEquals(4, table!!.rows)
        assertEquals(3, table.cols)
        assertEquals("Tên 2", table.text(2, 1))
    }

    @Test fun twoColumnProseIsNotTable() {
        val rows = (0 until 5).map { r ->
            val y = 300 + r * 45
            block(line("Đây là một dòng văn bản rất dài ở cột trái số $r", 80, y, 580), line("Đây là một dòng văn bản rất dài ở cột phải số $r", 660, y, 1160))
        }
        val blocks = LayoutAnalyzer.analyze(1240, 1754, rows, "p")
        assertTrue(blocks.none { it.type == BlockType.TABLE })
    }
}

class OcrEditorTest {
    private fun doc(): OcrDocument {
        val b1 = OcrBlock("a", BlockType.PARAGRAPH, Box(0, 0, 10, 10), "Hợp đồng số 12", "Hợp đồng số 12")
        val b2 = OcrBlock("b", BlockType.PARAGRAPH, Box(0, 20, 10, 30), "hợp đồng phụ", "hợp đồng phụ")
        val t = OcrTable(2, 2, listOf(OcrCell(0, 0, "A"), OcrCell(0, 1, "B"), OcrCell(1, 0, "C"), OcrCell(1, 1, "D")))
        val b3 = OcrBlock("t", BlockType.TABLE, Box(0, 40, 10, 60), "", "", table = t, originalTable = t)
        return OcrDocument(title = "x", pages = listOf(OcrPage("p1", "", 100, 100, listOf(b1, b2, b3)), OcrPage("p2", "", 100, 100, emptyList())), createdAt = 0, updatedAt = 0)
    }

    @Test fun replaceAllCaseInsensitive() {
        val (d, n) = OcrEditor.replaceAll(doc(), "hợp đồng", "HĐ")
        assertEquals(2, n)
        assertEquals("HĐ số 12", d.pages[0].blocks[0].text)
        assertTrue(d.pages[0].blocks[0].edited)
    }

    @Test fun mergeAndDelete() {
        val m = OcrEditor.mergeBlocks(doc(), setOf("a", "b"))
        assertEquals(2, m.pages[0].blocks.size)
        assertEquals("Hợp đồng số 12\nhợp đồng phụ", m.pages[0].blocks[0].text)
        val d = OcrEditor.deleteBlocks(m, setOf("t"))
        assertEquals(1, d.pages[0].blocks.size)
    }

    @Test fun tableEdits() {
        var d = OcrEditor.updateCell(doc(), "t", 1, 1, "Đ")
        assertEquals("Đ", d.pages[0].blocks[2].table!!.text(1, 1))
        assertTrue(d.pages[0].blocks[2].edited)
        d = OcrEditor.addTableRow(d, "t", 0)
        assertEquals(3, d.pages[0].blocks[2].table!!.rows)
        assertEquals("C", d.pages[0].blocks[2].table!!.text(2, 0))
        d = OcrEditor.deleteTableColumn(d, "t", 0)
        assertEquals(1, d.pages[0].blocks[2].table!!.cols)
        d = OcrEditor.mergeCellRight(OcrEditor.addTableColumn(d, "t", 0), "t", 0, 0)
        assertEquals(2, d.pages[0].blocks[2].table!!.cell(0, 0)!!.colSpan)
    }

    @Test fun pages() {
        val d = OcrEditor.movePage(doc(), 0, 1)
        assertEquals("p2", d.pages[0].id)
        assertEquals(1, OcrEditor.deletePage(d, 0).pages.size)
        assertEquals(1, OcrEditor.deletePage(OcrEditor.deletePage(d, 0), 0).pages.size) // không xóa trang cuối
    }

    @Test fun undoRedo() {
        val s = UndoStack<Int>()
        s.push(1); s.push(2)
        assertEquals(2, s.undo(3))
        assertEquals(3, s.redo(2))
        assertFalse(s.canRedo)
        assertNull(UndoStack<Int>().undo(0))
    }
}

class RetouchTest {
    private val measure: (String, Float) -> Float = { s, size -> s.length * size * 0.5f }

    @org.junit.Test fun fitShrinksUntilItFits() {
        val f = Retouch.fit("Món ăn thường thức hằng ngày", width = 100f, height = 30f, maxSize = 40f, measure = measure)
        org.junit.Assert.assertTrue(f.lines.size * f.size * 1.15f <= 30f * 1.02f)
        f.lines.forEach { org.junit.Assert.assertTrue(measure(it, f.size) <= 100f) }
        org.junit.Assert.assertEquals("Món ăn thường thức hằng ngày", f.lines.joinToString(" "))
    }

    @org.junit.Test fun sampleColorsFindsInkAndPaper() {
        val paper = 0xFFF0E8C0.toInt(); val ink = 0xFF902030.toInt()
        val box = Box(20, 20, 80, 40)
        val c = Retouch.sampleColors(100, 60, box) { x, y -> if (x in 30..70 && y in 25..35 && (x + y) % 2 == 0) ink else paper }
        org.junit.Assert.assertEquals(paper, c.background)
        org.junit.Assert.assertEquals(ink, c.ink)
    }

    @org.junit.Test fun deleteRemembersErasedArea() {
        val b = OcrBlock("b1", BlockType.PARAGRAPH, Box(1, 2, 3, 4), "x", "x", lines = listOf(OcrLine("x", Box(1, 2, 3, 4))))
        val doc = OcrDocument(title = "t", pages = listOf(OcrPage("p", "", 10, 10, listOf(b))), createdAt = 0, updatedAt = 0)
        val out = OcrEditor.deleteBlocks(doc, setOf("b1"))
        org.junit.Assert.assertEquals(listOf(Box(1, 2, 3, 4)), out.pages[0].erased)
    }
}

class RetouchTableTest {
    private fun tableDoc(): OcrDocument {
        val lines = listOf(
            OcrLine("Tên", Box(10, 10, 40, 20)), OcrLine("Giá", Box(100, 10, 130, 20)),
            OcrLine("Cà phê", Box(10, 30, 60, 40)), OcrLine("20000", Box(100, 30, 150, 40)),
        )
        // bảng kiểu "cũ": ô chưa có vị trí → phải suy ra từ các dòng
        val t = OcrTable(2, 2, listOf(OcrCell(0, 0, "Tên"), OcrCell(0, 1, "Giá"), OcrCell(1, 0, "Cà phê"), OcrCell(1, 1, "20000")))
        val b = OcrBlock("t", BlockType.TABLE, Box(10, 10, 150, 40), OcrEditor.tableText(t), OcrEditor.tableText(t), lines = lines, table = t, originalTable = t)
        return OcrDocument(title = "t", pages = listOf(OcrPage("p", "", 300, 200, listOf(b))), createdAt = 0, updatedAt = 0)
    }

    @Test fun editedCellIsRedrawnInPlace() {
        val doc = OcrEditor.updateCell(tableDoc(), "t", 1, 1, "25000")
        val plan = Retouch.plan(doc.pages[0])
        assertEquals(listOf(Box(100, 30, 150, 40)), plan.cover)
        assertEquals(1, plan.draws.size)
        assertEquals("25000", plan.draws[0].text)
        assertTrue(plan.draws[0].box.left == 100 && plan.draws[0].box.top == 30)
        assertEquals(3, plan.keepLines.size)
    }

    @Test fun unchangedTableNeedsNothing() {
        assertTrue(Retouch.plan(tableDoc().pages[0]).isEmpty)
    }
}

class InpaintTest {
    private fun rgb(r: Int, g: Int, b: Int) = (0xFF shl 24) or (r shl 16) or (g shl 8) or b

    @Test fun strokesDisappearAndPatternSurvives() {
        val w = 120; val h = 60
        // nền vàng nhạt có sọc hoa văn + gradient
        val bg = { x: Int, y: Int -> val v = if ((x / 4) % 2 == 0) 8 else 0; rgb(240 - y / 4 + v, 228 - y / 4 + v, 190 + v) }
        val px = IntArray(w * h) { i -> bg(i % w, i / w) }
        val ink = rgb(150, 30, 40)
        val box = Box(30, 20, 90, 40)
        // nét chữ: vài nét dọc/ngang
        for (y in 22..38) for (x in 30 until 90) if (x % 9 in 0..2 || y in 29..31) px[y * w + x] = ink
        val untouched = px[5 * w + 5]
        Inpaint.eraseText(px, w, h, box, bg(60, 30), ink)
        var maxErr = 0
        for (y in 22..38) for (x in 30..90) {
            val p = px[y * w + x]; val q = bg(x, y)
            val e = kotlin.math.abs(((p shr 16) and 0xFF) - ((q shr 16) and 0xFF)) + kotlin.math.abs(((p shr 8) and 0xFF) - ((q shr 8) and 0xFF)) + kotlin.math.abs((p and 0xFF) - (q and 0xFF))
            maxErr = maxOf(maxErr, e)
        }
        assertTrue("sai lệch lớn nhất $maxErr", maxErr < 60)
        assertEquals(untouched, px[5 * w + 5])
        // không còn điểm nào gần màu mực
        assertTrue((22..38).none { y -> (30..90).any { x -> px[y * w + x] == ink } })
    }
}

class TextStyleTest {
    @Test fun styleChangeRedrawsBlockWithChosenFontAndSize() {
        val b = OcrBlock("b1", BlockType.PARAGRAPH, Box(0, 0, 100, 20), "Xin chào", "Xin chào", lines = listOf(OcrLine("Xin chào", Box(0, 0, 100, 20))))
        val doc = OcrDocument(title = "t", pages = listOf(OcrPage("p", "", 200, 100, listOf(b))), createdAt = 0, updatedAt = 0)
        assertTrue(Retouch.plan(doc.pages[0]).isEmpty)
        val out = OcrEditor.setStyle(doc, setOf("b1")) { it.copy(font = com.vigo.docs.domain.model.TextFont.SERIF, sizeScale = 1.5f, align = Align.CENTER) }
        val plan = Retouch.plan(out.pages[0])
        assertEquals(1, plan.draws.size)
        val d = plan.draws[0]
        assertEquals(com.vigo.docs.domain.model.TextFont.SERIF, d.font)
        assertEquals(Align.CENTER, d.align)
        assertTrue(d.grow)
        assertEquals(Retouch.originalSize(b) * 1.5f, d.maxSize, 0.01f)
    }

    @Test fun fontFromWordName() {
        assertEquals(com.vigo.docs.domain.model.TextFont.SERIF, com.vigo.docs.domain.model.TextFont.fromName("Times New Roman"))
        assertEquals(com.vigo.docs.domain.model.TextFont.MONO, com.vigo.docs.domain.model.TextFont.fromName("Courier New"))
        assertEquals(com.vigo.docs.domain.model.TextFont.SANS, com.vigo.docs.domain.model.TextFont.fromName("Arial"))
    }
}
