package com.example.data.reader

import com.example.data.model.ReaderSegment
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ReaderDocumentProcessorTitleTest {

    @Test
    fun `extractMeaningfulPdfTitle prefers valid metadata title`() {
        val title = ReaderDocumentProcessor.extractMeaningfulPdfTitle(
            metadataTitle = "  The Art of Reading  ",
            fileName = "scan_001.pdf",
        )
        assertEquals("The Art of Reading", title)
    }

    @Test
    fun `extractMeaningfulPdfTitle rejects generic metadata and cleans filename fallback`() {
        val title = ReaderDocumentProcessor.extractMeaningfulPdfTitle(
            metadataTitle = "Microsoft Word - draft1",
            fileName = "Atomic_Habits_Summary.pdf",
        )
        assertEquals("Atomic Habits Summary", title)
    }

    @Test
    fun `extractMeaningfulPdfTitle returns null when both metadata and filename are generic or numeric`() {
        assertNull(
            ReaderDocumentProcessor.extractMeaningfulPdfTitle(
                metadataTitle = "Untitled",
                fileName = "Document1.pdf",
            ),
        )
        assertNull(
            ReaderDocumentProcessor.extractMeaningfulPdfTitle(
                metadataTitle = null,
                fileName = "2026-12-23.pdf",
            ),
        )
    }

    @Test
    fun `prependTitleIfMissing prepends title at index 0 and shifts existing segment indices`() {
        val body = listOf(
            ReaderSegment(globalIndex = 0, text = "First body sentence.", pageNumber = 1),
            ReaderSegment(globalIndex = 1, text = "Second body sentence.", pageNumber = 1),
        )
        val result = ReaderDocumentProcessor.prependTitleIfMissing(
            segments = body,
            metadataTitle = "Learning Languages Fast",
            fileName = "doc.pdf",
        )

        assertEquals(3, result.size)
        assertEquals(0, result[0].globalIndex)
        assertEquals("Learning Languages Fast", result[0].text)
        assertEquals(1, result[0].pageNumber)
        assertEquals(1, result[1].globalIndex)
        assertEquals("First body sentence.", result[1].text)
        assertEquals(2, result[2].globalIndex)
    }

    @Test
    fun `prependTitleIfMissing avoids duplicating title when body already begins with it`() {
        val body = listOf(
            ReaderSegment(globalIndex = 0, text = "Learning Languages Fast", pageNumber = 1),
            ReaderSegment(globalIndex = 1, text = "Introduction paragraph.", pageNumber = 1),
        )
        val result = ReaderDocumentProcessor.prependTitleIfMissing(
            segments = body,
            metadataTitle = "Learning Languages Fast",
            fileName = "learning_languages_fast.pdf",
        )

        assertEquals(body, result)
    }
}
