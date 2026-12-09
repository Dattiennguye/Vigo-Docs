package com.vigo.docs.domain

import com.vigo.docs.domain.office.Formula
import org.junit.Assert.assertEquals
import org.junit.Test

class FormulaTest {
    private val grid = listOf(
        listOf("Tên", "SL", "Giá"),
        listOf("A", "2", "1000"),
        listOf("B", "3", "2500"),
        listOf("C", "=B2+B3", "=B4*10"),
    )
    private val cell = { r: Int, c: Int -> grid.getOrNull(r)?.getOrNull(c).orEmpty() }

    @Test fun sum() = assertEquals("3500", Formula.display("=SUM(C2:C3)", cell))
    @Test fun arithmetic() = assertEquals("5", Formula.display("=B2+B3", cell))
    @Test fun nested() = assertEquals("50", Formula.display("=C4", cell))
    @Test fun average() = assertEquals("1750", Formula.display("=AVERAGE(C2:C3)", cell))
    @Test fun precedence() = assertEquals("7", Formula.display("=1+2*3", cell))
    @Test fun divZero() = assertEquals("#DIV/0!", Formula.display("=1/0", cell))
    @Test fun unknown() = assertEquals("#NAME?", Formula.display("=FOO(1)", cell))
    @Test fun text() = assertEquals("abc", Formula.display("abc", cell))
    @Test fun colNames() { assertEquals("AA", Formula.colName(26)); assertEquals(27, Formula.colIndex("AB")) }
    @Test fun decimal() = assertEquals("0.5", Formula.display("=1/2", cell))
    @Test fun cycle() = assertEquals("#CYCLE", Formula.display("=A1", { _, _ -> "=A1" }))
}

class TextChunkerTest {
    @Test fun short() = assertEquals(listOf("Xin chào."), com.vigo.docs.domain.translate.TextChunker.chunks("Xin chào."))
    @Test fun splitsAtSentence() {
        val s = "Câu một rất dài. ".repeat(100)
        val parts = com.vigo.docs.domain.translate.TextChunker.chunks(s, 200)
        org.junit.Assert.assertTrue(parts.all { it.length <= 200 })
        assertEquals(s, parts.joinToString(""))
        org.junit.Assert.assertTrue(parts.first().endsWith(". "))
    }
    @Test fun noSpaces() {
        val s = "字".repeat(500)
        assertEquals(s, com.vigo.docs.domain.translate.TextChunker.chunks(s, 100).joinToString(""))
    }
}
