package com.example

import com.example.domain.model.PageRangeMode
import com.example.domain.print.PageRangeParser
import com.example.domain.print.PageRangeResult
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class PageRangeParserTest {

    @Test
    fun `all pages resolves 1 to total`() {
        val res = PageRangeParser.resolvePages(PageRangeMode.ALL, 1, "", 5)
        assertTrue(res is PageRangeResult.Valid)
        val valid = res as PageRangeResult.Valid
        assertEquals(listOf(1, 2, 3, 4, 5), valid.oneBasedPages)
        assertEquals(listOf(0, 1, 2, 3, 4), valid.zeroBasedPages)
    }

    @Test
    fun `single page rejects out of bounds`() {
        val res = PageRangeParser.resolvePages(PageRangeMode.SINGLE, 6, "", 5)
        assertTrue(res is PageRangeResult.Invalid)
    }

    @Test
    fun `custom range parses mixed ranges and deduplicates`() {
        val res = PageRangeParser.resolvePages(PageRangeMode.CUSTOM, 1, "3-5, 1, 4", 6)
        assertTrue(res is PageRangeResult.Valid)
        assertEquals(listOf(1, 3, 4, 5), (res as PageRangeResult.Valid).oneBasedPages)
    }

    @Test
    fun `custom range rejects inverted or overflowing range`() {
        assertTrue(PageRangeParser.resolvePages(PageRangeMode.CUSTOM, 1, "4-2", 5) is PageRangeResult.Invalid)
        assertTrue(PageRangeParser.resolvePages(PageRangeMode.CUSTOM, 1, "1-6", 5) is PageRangeResult.Invalid)
        assertTrue(PageRangeParser.resolvePages(PageRangeMode.CUSTOM, 1, "abc", 5) is PageRangeResult.Invalid)
        assertTrue(PageRangeParser.resolvePages(PageRangeMode.CUSTOM, 1, "", 5) is PageRangeResult.Invalid)
    }
}
