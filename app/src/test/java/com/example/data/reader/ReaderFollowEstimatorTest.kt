package com.example.data.reader

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ReaderFollowEstimatorTest {

    @Test
    fun `splitSentenceRanges splits multiple sentences and preserves word ranges`() {
        val text = "Hello world! How are you? Fine."
        val sentences = ReaderFollowEstimator.splitSentenceRanges(text)

        assertEquals(3, sentences.size)
        assertEquals(0..1, sentences[0].wordRange)
        assertEquals("Hello world!", sentences[0].text)
        assertEquals(2..4, sentences[1].wordRange)
        assertEquals("How are you?", sentences[1].text)
        assertEquals(5..5, sentences[2].wordRange)
        assertEquals("Fine.", sentences[2].text)
    }

    @Test
    fun `splitSentenceRanges returns single range when text has no punctuation`() {
        val text = "One two three four"
        val sentences = ReaderFollowEstimator.splitSentenceRanges(text)

        assertEquals(1, sentences.size)
        assertEquals(0..3, sentences[0].wordRange)
    }

    @Test
    fun `estimateSegmentDurationMs scales inversely with speech speed`() {
        val text = "This is a sample paragraph with enough words to test timing scaling accurately."
        val normalMs = ReaderFollowEstimator.estimateSegmentDurationMs(text, 1.0f)
        val slowHalfMs = ReaderFollowEstimator.estimateSegmentDurationMs(text, 0.5f)
        val verySlowMs = ReaderFollowEstimator.estimateSegmentDurationMs(text, 0.2f)
        val fastMs = ReaderFollowEstimator.estimateSegmentDurationMs(text, 2.0f)

        assertTrue(slowHalfMs > normalMs)
        assertTrue(verySlowMs > slowHalfMs)
        assertTrue(fastMs < normalMs)
        assertEquals(normalMs * 2L, slowHalfMs, 200.0)
    }

    private fun assertEquals(expected: Long, actual: Long, tolerance: Double) {
        assertTrue(
            "Expected $actual to be within $tolerance of $expected",
            kotlin.math.abs(actual - expected) <= tolerance,
        )
    }

    @Test
    fun `word and sentence start offsets are monotonic and within total duration`() {
        val text = "Short. A much longer second sentence here!"
        val words = ReaderFollowEstimator.splitWords(text)
        val sentences = ReaderFollowEstimator.splitSentenceRanges(text)
        val totalMs = 4000L

        val wordOffsets = ReaderFollowEstimator.computeWordStartOffsetsMs(words, totalMs)
        assertEquals(words.size, wordOffsets.size)
        assertEquals(0L, wordOffsets.first())
        for (i in 1 until wordOffsets.size) {
            assertTrue(wordOffsets[i] >= wordOffsets[i - 1])
        }
        assertTrue(wordOffsets.last() < totalMs)

        val sentenceOffsets = ReaderFollowEstimator.computeSentenceStartOffsetsMs(sentences, totalMs)
        assertEquals(2, sentenceOffsets.size)
        assertEquals(0L, sentenceOffsets[0])
        assertTrue(sentenceOffsets[1] in 1L until totalMs)
        assertEquals(0, ReaderFollowEstimator.activeIndexAt(sentenceOffsets, 0L))
        assertEquals(1, ReaderFollowEstimator.activeIndexAt(sentenceOffsets, sentenceOffsets[1]))
    }
}
