package com.example.domain.print

import com.example.domain.model.PageRangeMode

sealed class PageRangeResult {
    data class Valid(val zeroBasedPages: List<Int>, val oneBasedPages: List<Int>) : PageRangeResult()
    data class Invalid(val reason: String) : PageRangeResult()
}

object PageRangeParser {
    fun resolvePages(
        mode: PageRangeMode,
        singlePage: Int,
        customRangeText: String,
        totalPages: Int
    ): PageRangeResult {
        if (totalPages <= 0) {
            return PageRangeResult.Invalid("Document has no pages")
        }
        return when (mode) {
            PageRangeMode.ALL -> {
                val oneBased = (1..totalPages).toList()
                PageRangeResult.Valid(oneBased.map { it - 1 }, oneBased)
            }
            PageRangeMode.SINGLE -> {
                if (singlePage !in 1..totalPages) {
                    PageRangeResult.Invalid("Page $singlePage is outside 1..$totalPages")
                } else {
                    PageRangeResult.Valid(listOf(singlePage - 1), listOf(singlePage))
                }
            }
            PageRangeMode.CUSTOM -> parseCustomRange(customRangeText, totalPages)
        }
    }

    fun parseCustomRange(input: String, totalPages: Int): PageRangeResult {
        if (totalPages <= 0) return PageRangeResult.Invalid("Document has no pages")
        val trimmed = input.trim()
        if (trimmed.isEmpty()) {
            return PageRangeResult.Invalid("Empty page range")
        }
        val pages = linkedSetOf<Int>()
        val parts = trimmed.split(",")
        for (rawPart in parts) {
            val part = rawPart.trim()
            if (part.isEmpty()) {
                return PageRangeResult.Invalid("Empty segment in range")
            }
            if (part.contains("-")) {
                val bounds = part.split("-")
                if (bounds.size != 2) {
                    return PageRangeResult.Invalid("Invalid range token: $part")
                }
                val start = bounds[0].trim().toIntOrNull()
                    ?: return PageRangeResult.Invalid("Invalid start page: ${bounds[0]}")
                val end = bounds[1].trim().toIntOrNull()
                    ?: return PageRangeResult.Invalid("Invalid end page: ${bounds[1]}")
                if (start > end) {
                    return PageRangeResult.Invalid("Start page $start > end page $end")
                }
                if (start < 1 || end > totalPages) {
                    return PageRangeResult.Invalid("Range $start-$end exceeds 1..$totalPages")
                }
                for (p in start..end) pages.add(p)
            } else {
                val page = part.toIntOrNull()
                    ?: return PageRangeResult.Invalid("Invalid page number: $part")
                if (page !in 1..totalPages) {
                    return PageRangeResult.Invalid("Page $page exceeds 1..$totalPages")
                }
                pages.add(page)
            }
        }
        if (pages.isEmpty()) {
            return PageRangeResult.Invalid("No pages resolved")
        }
        val oneBased = pages.sorted()
        return PageRangeResult.Valid(oneBased.map { it - 1 }, oneBased)
    }
}
