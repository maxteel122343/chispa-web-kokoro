package com.example.data.reader

import com.example.data.model.ReaderChunkPart
import com.example.data.model.ReaderSegment
import com.example.data.model.ReaderWordInsertion
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ReaderTranslationValidatorTest {

    @Test
    fun `parses reordered word alignment with omitted source word and inserted translation word`() {
        val result = ReaderTranslationValidator.parseSegmentTranslationResponse(
            rawContent = """{"translation":"Ontem fui para casa.","sourceWordToTargetWordIndices":[[],[1],[3],[0]],"insertions":[{"targetWordIndex":2,"afterSourceWordIndex":1}]}""",
            sourceText = "I went home yesterday",
        )

        assertEquals("Ontem fui para casa.", result.text)
        assertEquals(
            listOf(emptyList(), listOf(1), listOf(3), listOf(0)),
            result.wordAlignment?.sourceWordToTargetWordIndices,
        )
        assertEquals(
            listOf(ReaderWordInsertion(targetWordIndex = 2, afterSourceWordIndex = 1)),
            result.wordAlignment?.insertions,
        )
    }

    @Test
    fun `keeps a valid translation when alignment metadata is invalid`() {
        val result = ReaderTranslationValidator.parseSegmentTranslationResponse(
            rawContent = """{"translation":"Olá mundo","sourceWordToTargetWordIndices":[[0]],"insertions":[]}""",
            sourceText = "Hello world",
        )

        assertEquals("Olá mundo", result.text)
        assertNull(result.wordAlignment)
    }

    @Test
    fun `repairs duplicate and omitted target word indices in alignment metadata`() {
        val result = ReaderTranslationValidator.parseSegmentTranslationResponse(
            rawContent = """{"translation":"Ontem fui para casa.","sourceWordToTargetWordIndices":[[0],[1,1],[3],[]],"insertions":[]}""",
            sourceText = "Yesterday went home now",
        )

        assertEquals("Ontem fui para casa.", result.text)
        assertEquals(
            listOf(listOf(0), listOf(1), listOf(3), emptyList()),
            result.wordAlignment?.sourceWordToTargetWordIndices,
        )
        assertEquals(
            listOf(ReaderWordInsertion(targetWordIndex = 2, afterSourceWordIndex = 1)),
            result.wordAlignment?.insertions,
        )
    }

    @Test(expected = IllegalStateException::class)
    fun `rejects valid JSON that is not a translation object`() {
        ReaderTranslationValidator.parseSegmentTranslationResponse(
            rawContent = """["Olá mundo"]""",
            sourceText = "Hello world",
        )
    }

    @Test
    fun `rejects truncated response when finish_reason is length`() {
        val result = ReaderTranslationValidator.parseAndValidateBatchResponse(
            rawContent = "<<<0>>> Olá mundo.\n<<<1>>> Texto cor",
            expectedCount = 2,
            finishReason = "length",
        )
        assertTrue(result is TranslationBatchResult.Incomplete)
    }

    @Test
    fun `rejects response missing expected segment marker`() {
        val result = ReaderTranslationValidator.parseAndValidateBatchResponse(
            rawContent = "<<<0>>> Primeiro.\n<<<2>>> Terceiro.",
            expectedCount = 3,
            finishReason = "stop",
        )
        assertTrue(result is TranslationBatchResult.Incomplete)
    }

    @Test
    fun `rejects duplicate or blank markers`() {
        val duplicate = ReaderTranslationValidator.parseAndValidateBatchResponse(
            rawContent = "<<<0>>> Um.\n<<<0>>> Dois.",
            expectedCount = 2,
            finishReason = "stop",
        )
        assertTrue(duplicate is TranslationBatchResult.Incomplete)

        val blank = ReaderTranslationValidator.parseAndValidateBatchResponse(
            rawContent = "<<<0>>> Um.\n<<<1>>>    ",
            expectedCount = 2,
            finishReason = "stop",
        )
        assertTrue(blank is TranslationBatchResult.Incomplete)
    }

    @Test
    fun `parses valid ordered segments stripping markdown fences`() {
        val result = ReaderTranslationValidator.parseAndValidateBatchResponse(
            rawContent = "```\n<<<0>>> Bom dia.\n<<<1>>> Boa noite.\n```",
            expectedCount = 2,
            finishReason = "stop",
        )
        assertTrue(result is TranslationBatchResult.Success)
        assertEquals(
            listOf("Bom dia.", "Boa noite."),
            (result as TranslationBatchResult.Success).translations,
        )
    }

    @Test
    fun `splits batch and retries when initial multi-segment call is truncated`() = runBlocking {
        val calls = mutableListOf<List<String>>()
        val result = ReaderTranslationValidator.translateAllWithRetry(
            segments = listOf("One", "Two", "Three", "Four"),
        ) { batchTexts, _ ->
            calls.add(batchTexts)
            if (batchTexts.size >= 2) {
                TranslationCompletion(
                    content = "<<<0>>> Um",
                    finishReason = "length",
                )
            } else {
                val body = batchTexts.mapIndexed { idx, txt -> "<<<$idx>>> PT:$txt" }.joinToString("\n")
                TranslationCompletion(content = body, finishReason = "stop")
            }
        }

        assertTrue(result.isSuccess)
        assertEquals(
            listOf("PT:One", "PT:Two", "PT:Three", "PT:Four"),
            result.getOrNull(),
        )
        assertTrue("Expected initial truncated batch to split and retry", calls.size >= 3)
    }

    @Test
    fun `returns failure and never partial output when single segment remains truncated`() = runBlocking {
        val result = ReaderTranslationValidator.translateAllWithRetry(
            segments = listOf("Alpha", "Beta"),
        ) { batchTexts, _ ->
            if ("Beta" in batchTexts) {
                TranslationCompletion(content = "<<<0>>> Bet", finishReason = "length")
            } else {
                val body = batchTexts.mapIndexed { idx, txt -> "<<<$idx>>> PT:$txt" }.joinToString("\n")
                TranslationCompletion(content = body, finishReason = "stop")
            }
        }

        assertTrue(result.isFailure)
    }

    @Test
    fun `retries single truncated segment with boosted maxTokens and succeeds`() = runBlocking {
        val seenTokens = mutableListOf<Int>()
        val result = ReaderTranslationValidator.translateAllWithRetry(
            segments = listOf("Long paragraph"),
        ) { _, maxTokens ->
            seenTokens.add(maxTokens)
            if (seenTokens.size == 1) {
                TranslationCompletion(content = "<<<0>>> Parág", finishReason = "length")
            } else {
                TranslationCompletion(content = "<<<0>>> Parágrafo longo completo.", finishReason = "stop")
            }
        }

        assertTrue(result.isSuccess)
        assertEquals(listOf("Parágrafo longo completo."), result.getOrNull())
        assertEquals(2, seenTokens.size)
        assertTrue("Expected boosted maxTokens on retry", seenTokens[1] > seenTokens[0])
    }

    @Test
    fun `retries single truncated segment with boosted maxTokens after batch split`() = runBlocking {
        val betaTokens = mutableListOf<Int>()
        val result = ReaderTranslationValidator.translateAllWithRetry(
            segments = listOf("Alpha", "Beta paragraph"),
        ) { batchTexts, maxTokens ->
            if (batchTexts.size > 1) {
                TranslationCompletion(content = "<<<0>>> Alfa", finishReason = "length")
            } else if (batchTexts.single() == "Alpha") {
                TranslationCompletion(content = "<<<0>>> Alfa", finishReason = "stop")
            } else {
                betaTokens.add(maxTokens)
                if (betaTokens.size == 1) {
                    TranslationCompletion(content = "<<<0>>> Beta trunc", finishReason = "length")
                } else {
                    TranslationCompletion(content = "<<<0>>> Beta completo.", finishReason = "stop")
                }
            }
        }

        assertTrue(result.isSuccess)
        assertEquals(listOf("Alfa", "Beta completo."), result.getOrNull())
        assertEquals(2, betaTokens.size)
        assertTrue("Expected boosted maxTokens after split", betaTokens[1] > betaTokens[0])
    }

    @Test
    fun `falls back to plain text only for the single persistently truncated segment`() = runBlocking {
        val fallbackTexts = mutableListOf<String>()
        val progressEvents = mutableListOf<Pair<Int, Int>>()
        val result = ReaderTranslationValidator.translateAllWithRetry(
            segments = listOf("First", "Second"),
            onProgress = { done, total -> progressEvents.add(done to total) },
            plainFallbackCaller = { text, _ ->
                fallbackTexts.add(text)
                TranslationCompletion(content = "<<<0>>> Plain:$text", finishReason = "stop")
            },
        ) { batchTexts, _ ->
            if (batchTexts.size > 1) {
                TranslationCompletion(content = "<<<0>>> One", finishReason = "length")
            } else if (batchTexts.single() == "First") {
                TranslationCompletion(content = "<<<0>>> JSON:First", finishReason = "stop")
            } else {
                TranslationCompletion(content = "<<<0>>> Trunc", finishReason = "length")
            }
        }

        assertTrue(result.isSuccess)
        assertEquals(listOf("JSON:First", "Plain:Second"), result.getOrNull())
        assertEquals(listOf("Second"), fallbackTexts)
        assertEquals(2 to 2, progressEvents.last())
    }

    @Test
    fun `continues multi-part translation preserving completed parts and never marking partial complete`() {
        val part0 = ReaderChunkPart(
            partIndex = 0,
            totalParts = 3,
            segments = listOf(ReaderSegment(0, "Hello"), ReaderSegment(1, "World")),
            translatedSegments = listOf("Olá", "Mundo"),
            targetLanguageCode = "pt-BR",
        )
        val part1 = ReaderChunkPart(
            partIndex = 1,
            totalParts = 3,
            segments = listOf(ReaderSegment(2, "Good"), ReaderSegment(3, "Morning")),
        )
        val part2 = ReaderChunkPart(
            partIndex = 2,
            totalParts = 3,
            segments = listOf(ReaderSegment(4, "See"), ReaderSegment(5, "You")),
        )
        val initial = listOf(part0, part1, part2)

        // Partial list (only 1 of 2 items) must be rejected.
        val rejectedPartial = ReaderTranslationValidator.applyValidatedPartTranslation(
            parts = initial,
            partIndex = 1,
            translatedSegments = listOf("Bom"),
            targetLanguageCode = "pt-BR",
        )
        assertNull(rejectedPartial)

        // Blank item must be rejected.
        val rejectedBlank = ReaderTranslationValidator.applyValidatedPartTranslation(
            parts = initial,
            partIndex = 1,
            translatedSegments = listOf("Bom", "   "),
            targetLanguageCode = "pt-BR",
        )
        assertNull(rejectedBlank)
        assertFalse(part1.isTranslated)

        // Valid continuation preserves part 0 and leaves part 2 pending.
        val afterPart1 = ReaderTranslationValidator.applyValidatedPartTranslation(
            parts = initial,
            partIndex = 1,
            translatedSegments = listOf("Bom", "Dia"),
            targetLanguageCode = "pt-BR",
        )!!
        assertTrue(afterPart1[0].isTranslated)
        assertEquals(listOf("Olá", "Mundo"), afterPart1[0].translatedSegments)
        assertTrue(afterPart1[1].isTranslated)
        assertEquals(listOf("Bom", "Dia"), afterPart1[1].translatedSegments)
        assertFalse(afterPart1[2].isTranslated)
    }

    @Test
    fun `formatIndexedTokens numbers whitespace-separated source tokens from zero`() {
        assertEquals(
            "0:Samedi | 1:matin, | 2:Ciara",
            ReaderTranslationValidator.formatIndexedTokens("Samedi matin, Ciara"),
        )
    }

    @Test
    fun `parseSegmentTranslationResponse extracts outermost JSON object around stray prose`() {
        val result = ReaderTranslationValidator.parseSegmentTranslationResponse(
            rawContent = """Result: {"translation":"Bom dia","sourceWordToTargetWordIndices":[[0],[1]],"insertions":[]}""",
            sourceText = "Good morning",
        )
        assertEquals("Bom dia", result.text)
        assertEquals(listOf(listOf(0), listOf(1)), result.wordAlignment?.sourceWordToTargetWordIndices)
    }

    @Test
    fun `parseAlignmentOnlyResponse accepts null and scalar entries but rejects mismatched token count`() {
        val valid = ReaderTranslationValidator.parseAlignmentOnlyResponse(
            rawContent = """{"sourceWordToTargetWordIndices":[null,0,[1]],"insertions":[]}""",
            sourceText = "The cat sleeps",
            translatedText = "Gato dorme",
        )
        assertEquals(
            listOf(emptyList(), listOf(0), listOf(1)),
            valid?.sourceWordToTargetWordIndices,
        )

        val mismatched = ReaderTranslationValidator.parseAlignmentOnlyResponse(
            rawContent = """{"sourceWordToTargetWordIndices":[[0]],"insertions":[]}""",
            sourceText = "Good morning",
            translatedText = "Bom dia",
        )
        assertNull(mismatched)
    }
}
