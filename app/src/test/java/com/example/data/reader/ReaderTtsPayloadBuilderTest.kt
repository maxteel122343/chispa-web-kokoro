package com.example.data.reader

import com.example.data.model.ReaderChunkPart
import com.example.data.model.ReaderSegment
import com.example.data.model.ReaderTtsTarget
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ReaderTtsPayloadBuilderTest {

    private val segments = listOf(
        ReaderSegment(globalIndex = 0, text = "Hello world."),
        ReaderSegment(globalIndex = 1, text = "Good morning."),
        ReaderSegment(globalIndex = 2, text = "Untranslated line."),
    )

    private val parts = listOf(
        ReaderChunkPart(
            partIndex = 0,
            totalParts = 2,
            segments = segments.subList(0, 2),
            translatedSegments = listOf("Olá mundo.", "Bom dia."),
            targetLanguageCode = "pt-BR",
        ),
        ReaderChunkPart(
            partIndex = 1,
            totalParts = 2,
            segments = segments.subList(2, 3),
            translatedSegments = null,
            targetLanguageCode = "pt-BR",
        ),
    )

    @Test
    fun `ORIGINAL emits only original source text and original language code`() {
        val entries = ReaderTtsPayloadBuilder.buildEntries(
            segments = segments,
            parts = parts,
            target = ReaderTtsTarget.ORIGINAL,
            startFromIndex = 0,
            loopCurrentBlock = false,
            originalLanguageCode = "en-GB",
            fallbackTargetLanguageCode = "pt-BR",
        )

        assertEquals(3, entries.size)
        assertEquals(listOf("Hello world.", "Good morning.", "Untranslated line."), entries.map { it.text })
        assertTrue(entries.all { it.languageCode == "en-GB" })
        assertTrue(entries.none { it.text.contains("Olá") || it.text.contains("Bom dia") })
    }

    @Test
    fun `TRANSLATED emits only translated text and skips untranslated segments`() {
        val entries = ReaderTtsPayloadBuilder.buildEntries(
            segments = segments,
            parts = parts,
            target = ReaderTtsTarget.TRANSLATED,
            startFromIndex = 0,
            loopCurrentBlock = false,
            originalLanguageCode = "en-GB",
            fallbackTargetLanguageCode = "es-ES",
        )

        assertEquals(2, entries.size)
        assertEquals(listOf("Olá mundo.", "Bom dia."), entries.map { it.text })
        assertTrue(entries.all { it.languageCode == "pt-BR" })
        assertTrue(entries.none { it.text.contains("Hello") || it.text.contains("Good morning") })
    }

    @Test
    fun `loopCurrentBlock emits strictly the selected segment without concatenation`() {
        val originalLoop = ReaderTtsPayloadBuilder.buildEntries(
            segments = segments,
            parts = parts,
            target = ReaderTtsTarget.ORIGINAL,
            startFromIndex = 1,
            loopCurrentBlock = true,
            originalLanguageCode = "en-GB",
            fallbackTargetLanguageCode = "pt-BR",
        )
        val translatedLoop = ReaderTtsPayloadBuilder.buildEntries(
            segments = segments,
            parts = parts,
            target = ReaderTtsTarget.TRANSLATED,
            startFromIndex = 1,
            loopCurrentBlock = true,
            originalLanguageCode = "en-GB",
            fallbackTargetLanguageCode = "pt-BR",
        )

        assertEquals(listOf("Good morning."), originalLoop.map { it.text })
        assertEquals(listOf("Bom dia."), translatedLoop.map { it.text })
        assertFalse(originalLoop.single().text == translatedLoop.single().text)
    }
}
