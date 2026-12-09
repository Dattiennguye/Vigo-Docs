package com.vigo.docs.domain

import com.vigo.docs.domain.pdf.PageRanges
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class PageRangesTest {
    @Test fun parse() = assertEquals(listOf(0, 1, 2, 4, 7, 8, 9), PageRanges.parse("1-3, 5, 8–10", 10))
    @Test fun outOfRange() = assertNull(PageRanges.parse("1-12", 10))
    @Test fun invalid() = assertNull(PageRanges.parse("abc", 10))
    @Test fun reversed() = assertNull(PageRanges.parse("5-2", 10))
    @Test fun chunks() = assertEquals(listOf(listOf(0, 1), listOf(2, 3), listOf(4)), PageRanges.chunks(5, 2))
    @Test fun format() = assertEquals("1-3, 5, 8", PageRanges.format(listOf(4, 0, 1, 2, 7)))
}
