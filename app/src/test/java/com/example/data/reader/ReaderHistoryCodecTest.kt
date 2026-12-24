package com.example.data.reader

import com.example.data.model.ReaderChunkPart
import com.example.data.model.ReaderSegment
import com.example.data.model.ReaderWordAlignment
import com.example.data.model.ReaderWordInsertion
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ReaderHistoryCodecTest {
    @Test
    fun encodeAndDecodeRoundTripsSegmentsTranslationsAndAlignments() {
        val parts = listOf(
            ReaderChunkPart(
                partIndex = 0,
                totalParts = 2,
                segments = listOf(
                    ReaderSegment(globalIndex = 0, text = "Hello world", pageNumber = 1),
                    ReaderSegment(globalIndex = 1, text = "Good morning", pageNumber = 1),
                ),
                translatedSegments = listOf("Olá mundo", "Bom dia"),
                translatedWordAlignments = listOf(
                    ReaderWordAlignment(
                        sourceWordToTargetWordIndices = listOf(listOf(0), listOf(1)),
                        insertions = listOf(ReaderWordInsertion(targetWordIndex = 1, afterSourceWordIndex = 0)),
                    ),
                    null,
                ),
                targetLanguageCode = "pt-BR",
            ),
            ReaderChunkPart(
                partIndex = 1,
                totalParts = 2,
                segments = listOf(
                    ReaderSegment(globalIndex = 2, text = "See you later", pageNumber = 2),
                ),
            ),
        )

        val encoded = ReaderHistoryCodec.encodeParts(parts)
        val decoded = ReaderHistoryCodec.decodeParts(encoded)

        assertEquals(2, decoded.size)
        assertTrue(decoded[0].isTranslated)
        assertFalse(decoded[1].isTranslated)
        assertEquals("pt-BR", decoded[0].targetLanguageCode)
        assertEquals(listOf("Olá mundo", "Bom dia"), decoded[0].translatedSegments)
        assertEquals(listOf(listOf(0), listOf(1)), decoded[0].translatedWordAlignments?.get(0)?.sourceWordToTargetWordIndices)
        assertEquals(1, decoded[0].translatedWordAlignments?.get(0)?.insertions?.size)
        assertNull(decoded[0].translatedWordAlignments?.get(1))
        assertEquals("See you later", decoded[1].segments[0].text)
    }

    @Test
    fun clearTranslationsPreservesOriginalSegmentsAndResetsTranslatedFields() {
        val parts = listOf(
            ReaderChunkPart(
                partIndex = 0,
                totalParts = 1,
                segments = listOf(
                    ReaderSegment(globalIndex = 0, text = "Original text", pageNumber = 3),
                ),
                translatedSegments = listOf("Texto traduzido"),
                translatedWordAlignments = listOf(
                    ReaderWordAlignment(
                        sourceWordToTargetWordIndices = listOf(listOf(0), listOf(1)),
                        insertions = emptyList(),
                    ),
                ),
                targetLanguageCode = "pt-BR",
            ),
        )

        val encoded = ReaderHistoryCodec.encodeParts(parts)
        val cleared = ReaderHistoryCodec.decodeParts(ReaderHistoryCodec.clearTranslationsInJson(encoded))

        assertEquals(1, cleared.size)
        assertEquals("Original text", cleared[0].segments[0].text)
        assertEquals(3, cleared[0].segments[0].pageNumber)
        assertNull(cleared[0].translatedSegments)
        assertNull(cleared[0].translatedWordAlignments)
        assertEquals("", cleared[0].targetLanguageCode)
        assertFalse(cleared[0].isTranslated)
    }

    @Test
    fun decodeBlankOrCorruptJsonReturnsEmptyList() {
        assertTrue(ReaderHistoryCodec.decodeParts("").isEmpty())
        assertTrue(ReaderHistoryCodec.decodeParts("not-json").isEmpty())
    }

    @Test
    fun storeLargePayloadOffloadsToDiskAndResolvesCleanly() {
        val tempDir = kotlin.io.path.createTempDirectory("reader_history_test").toFile()
        try {
            val largeText = "word ".repeat(60_000) // ~300 KB > INLINE_JSON_MAX_CHARS
            val parts = listOf(
                ReaderChunkPart(
                    partIndex = 0,
                    totalParts = 1,
                    segments = listOf(ReaderSegment(globalIndex = 0, text = largeText, pageNumber = 1)),
                ),
            )
            val key = "doc/unsafe:key"
            val stored = ReaderHistoryCodec.storePartsPayload(tempDir, key, parts)
            assertTrue(stored.startsWith(ReaderHistoryCodec.FILE_POINTER_PREFIX))

            val decoded = ReaderHistoryCodec.decodeParts(tempDir, stored)
            assertEquals(1, decoded.size)
            assertEquals(largeText, decoded[0].segments[0].text)

            val resolvedJson = ReaderHistoryCodec.resolvePartsJson(tempDir, stored)
            assertTrue(resolvedJson.contains("word word"))

            ReaderHistoryCodec.deleteExternalPayloadIfAny(tempDir, key)
            assertTrue(ReaderHistoryCodec.decodeParts(tempDir, stored).isEmpty())
        } finally {
            tempDir.deleteRecursively()
        }
    }
}
