package com.example.data.reader

import com.example.data.model.MAX_READER_SPEECH_SPEED
import com.example.data.model.MIN_READER_SPEECH_SPEED

/**
 * Represents a sentence within a text block mapped to both word indices and character indices.
 */
data class ReaderSentenceRange(
    val sentenceIndex: Int,
    val wordRange: IntRange,
    val charRange: IntRange,
    val text: String,
)

/**
 * Pure proportional timing estimator for visual word-by-word and sentence-by-sentence
 * reading follow during TTS playback when exact phoneme/word timestamps are unavailable.
 */
object ReaderFollowEstimator {
    // Average characters per second at 1.0x speed across natural prose reading.
    private const val BASE_CHARS_PER_SECOND = 13.5
    private const val MIN_ESTIMATED_DURATION_MS = 650L
    private const val MAX_ESTIMATED_DURATION_MS = 180_000L

    private val wordRegex = Regex("\\S+")

    fun splitWords(text: String): List<String> =
        wordRegex.findAll(text).map { it.value }.toList()

    /**
     * Splits [text] into sentence ranges aligned with whitespace-delimited words.
     * Falls back to a single range covering the entire block when no sentence delimiter exists.
     */
    fun splitSentenceRanges(text: String): List<ReaderSentenceRange> {
        val matches = wordRegex.findAll(text).toList()
        if (matches.isEmpty()) return emptyList()

        val result = mutableListOf<ReaderSentenceRange>()
        var sentenceStartWord = 0

        matches.forEachIndexed { idx, match ->
            val endsSentence = isSentenceTerminator(match.value)
            val isLast = idx == matches.lastIndex
            if (endsSentence || isLast) {
                val startChar = matches[sentenceStartWord].range.first
                val endChar = match.range.last
                result.add(
                    ReaderSentenceRange(
                        sentenceIndex = result.size,
                        wordRange = sentenceStartWord..idx,
                        charRange = startChar..endChar,
                        text = text.substring(startChar, endChar + 1),
                    ),
                )
                sentenceStartWord = idx + 1
            }
        }
        return result
    }

    private fun isSentenceTerminator(word: String): Boolean {
        val trimmed = word.trimEnd('"', '\'', '”', '’', ')', ']', '}')
        if (trimmed.isEmpty()) return false
        val last = trimmed.last()
        if (last == '.' || last == '!' || last == '?' || last == '…' || last == '。' || last == '！' || last == '？') {
            return true
        }
        return false
    }

    private fun wordWeight(word: String): Double {
        val base = word.length.coerceAtLeast(1).toDouble() + 1.2
        val pauseBonus = when {
            word.endsWith('.') || word.endsWith('!') || word.endsWith('?') || word.endsWith('…') -> 5.0
            word.endsWith(';') || word.endsWith(':') -> 3.0
            word.endsWith(',') || word.endsWith('—') -> 2.2
            else -> 0.0
        }
        return base + pauseBonus
    }

    /**
     * Estimates spoken duration in milliseconds proportionally to text length, punctuation pauses,
     * and the selected [speechSpeed] (clamped to `0.2x..2.0x`).
     */
    fun estimateSegmentDurationMs(text: String, speechSpeed: Float): Long {
        val words = splitWords(text)
        if (words.isEmpty()) return 0L
        val safeSpeed = speechSpeed
            .takeIf { it.isFinite() && it > 0f }
            ?.coerceIn(MIN_READER_SPEECH_SPEED, MAX_READER_SPEECH_SPEED)
            ?: 1.0f
        val totalWeight = words.sumOf { wordWeight(it) }
        val baseSeconds = totalWeight / BASE_CHARS_PER_SECOND
        val scaledMs = (baseSeconds * 1000.0 / safeSpeed.toDouble()).toLong()
        return scaledMs.coerceIn(MIN_ESTIMATED_DURATION_MS, MAX_ESTIMATED_DURATION_MS)
    }

    /**
     * Computes cumulative start offsets (in ms, relative to segment start) for each word in [words],
     * scaled proportionally across [totalDurationMs].
     */
    fun computeWordStartOffsetsMs(words: List<String>, totalDurationMs: Long): List<Long> {
        if (words.isEmpty()) return emptyList()
        val safeTotal = totalDurationMs.coerceAtLeast(words.size * 60L)
        val weights = words.map { wordWeight(it) }
        val sumWeights = weights.sum().coerceAtLeast(1.0)
        var accumulated = 0.0
        return weights.map { weight ->
            val startMs = (accumulated / sumWeights * safeTotal).toLong()
            accumulated += weight
            startMs
        }
    }

    /**
     * Computes cumulative start offsets (in ms, relative to segment start) for each sentence in
     * [sentences], scaled proportionally across [totalDurationMs].
     */
    fun computeSentenceStartOffsetsMs(
        sentences: List<ReaderSentenceRange>,
        totalDurationMs: Long,
    ): List<Long> {
        if (sentences.isEmpty()) return emptyList()
        val safeTotal = totalDurationMs.coerceAtLeast(sentences.size * 180L)
        val weights = sentences.map { sentence ->
            val sentenceWords = splitWords(sentence.text)
            if (sentenceWords.isEmpty()) 1.0 else sentenceWords.sumOf { wordWeight(it) }
        }
        val sumWeights = weights.sum().coerceAtLeast(1.0)
        var accumulated = 0.0
        return weights.map { weight ->
            val startMs = (accumulated / sumWeights * safeTotal).toLong()
            accumulated += weight
            startMs
        }
    }

    /**
     * Returns the active index corresponding to [elapsedMs] given monotonically increasing [startOffsetsMs].
     */
    fun activeIndexAt(startOffsetsMs: List<Long>, elapsedMs: Long): Int {
        if (startOffsetsMs.isEmpty()) return 0
        val clamped = elapsedMs.coerceAtLeast(0L)
        var active = 0
        for (i in startOffsetsMs.indices) {
            if (clamped >= startOffsetsMs[i]) {
                active = i
            } else {
                break
            }
        }
        return active
    }
}
