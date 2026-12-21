package com.example.data.ai

import com.example.data.model.TutorReply

/**
 * Incrementally splits streamed freeform text (Dynamic mode) into short,
 * TTS-friendly sentences so Kokoro can begin speaking before the reply completes.
 */
class DynamicSentenceSplitter {
    private val buffer = StringBuilder()

    fun append(delta: String): List<String> {
        if (delta.isEmpty()) return emptyList()
        buffer.append(delta)
        val emitted = mutableListOf<String>()

        while (true) {
            val splitIndex = findBoundaryIndex(buffer) ?: break
            val sentence = buffer.substring(0, splitIndex).trim()
            buffer.delete(0, splitIndex)
            if (sentence.isNotEmpty()) {
                emitted += sentence
            }
        }
        return emitted
    }

    fun flush(): String? {
        val remaining = buffer.toString().trim()
        buffer.clear()
        return remaining.takeIf { it.isNotEmpty() }
    }

    private fun findBoundaryIndex(sb: CharSequence): Int? {
        var i = 0
        while (i < sb.length) {
            val ch = sb[i]
            if (ch == '\n') {
                val candidate = sb.subSequence(0, i).toString().trim()
                if (candidate.length >= MIN_LINE_CHARS) {
                    return i + 1
                }
            } else if (ch == '.' || ch == '!' || ch == '?') {
                // Wait for the next character so ellipsis (...) or decimals stay intact.
                if (i + 1 >= sb.length) return null
                val next = sb[i + 1]
                val isRepeatedPunct = next == '.' || next == '!' || next == '?'
                val isWhitespace = next.isWhitespace()
                if (!isRepeatedPunct && isWhitespace) {
                    val candidate = sb.subSequence(0, i + 1).toString().trim()
                    if (isCompleteSentence(candidate)) {
                        return i + 1
                    }
                }
            }
            i++
        }
        return null
    }

    private fun isCompleteSentence(candidate: String): Boolean {
        if (candidate.length < MIN_SENTENCE_CHARS) return false
        val lower = candidate.lowercase()
        return ABBREVIATIONS.none { lower.endsWith(it) }
    }

    companion object {
        private const val MIN_SENTENCE_CHARS = 18
        private const val MIN_LINE_CHARS = 12
        private val ABBREVIATIONS = setOf("mr.", "mrs.", "ms.", "dr.", "sr.", "sra.", "etc.", "ex.", "p.ex.")
    }
}

/**
 * Incrementally parses Oddi-style Tutor mode streams containing
 * [CORREÇÃO] / [ROAST] / [DESAFIO] tags and emits each section once completed.
 */
class TutorSectionStreamParser {
    private val accumulated = StringBuilder()
    private val emittedKeys = mutableSetOf<String>()

    data class CompletedSection(
        val key: String,
        val text: String,
    )

    fun append(delta: String): List<CompletedSection> {
        if (delta.isEmpty()) return emptyList()
        accumulated.append(delta)
        val raw = accumulated.toString()
        val matches = HEADER_REGEX.findAll(raw).toList()
        if (matches.size < 2) return emptyList()

        val newlyCompleted = mutableListOf<CompletedSection>()
        for (idx in 0 until matches.size - 1) {
            val current = matches[idx]
            val next = matches[idx + 1]
            val key = normalizeKey(current.groupValues[1])
            if (key in emittedKeys) continue
            val text = raw.substring(current.range.last + 1, next.range.first).trim()
            if (text.isNotEmpty()) {
                emittedKeys += key
                newlyCompleted += CompletedSection(key = key, text = text)
            }
        }
        return newlyCompleted
    }

    fun flush(): List<CompletedSection> {
        val raw = accumulated.toString()
        val matches = HEADER_REGEX.findAll(raw).toList()
        if (matches.isEmpty()) {
            val fallback = raw.trim()
            return if (fallback.isNotEmpty() && "raw" !in emittedKeys) {
                emittedKeys += "raw"
                listOf(CompletedSection(key = "raw", text = fallback))
            } else {
                emptyList()
            }
        }

        val remaining = mutableListOf<CompletedSection>()
        for (idx in matches.indices) {
            val current = matches[idx]
            val key = normalizeKey(current.groupValues[1])
            if (key in emittedKeys) continue
            val end = if (idx + 1 < matches.size) matches[idx + 1].range.first else raw.length
            val text = raw.substring(current.range.last + 1, end).trim()
            if (text.isNotEmpty()) {
                emittedKeys += key
                remaining += CompletedSection(key = key, text = text)
            }
        }
        return remaining
    }

    fun previewReply(): TutorReply {
        val raw = accumulated.toString().trim()
        val correction = extractSection(raw, "correction")
        val roast = extractSection(raw, "roast")
        val challenge = extractSection(raw, "challenge")
        val spoken = listOf(correction, roast, challenge)
            .filter { it.isNotBlank() }
            .joinToString(" ")
            .ifBlank { raw }
        return TutorReply(
            correction = correction,
            roast = roast,
            nextChallenge = challenge,
            spokenText = spoken,
            xpAwarded = 0,
            isPlaceholder = false,
        )
    }

    private fun extractSection(raw: String, targetKey: String): String {
        val matches = HEADER_REGEX.findAll(raw).toList()
        for (idx in matches.indices) {
            val key = normalizeKey(matches[idx].groupValues[1])
            if (key != targetKey) continue
            val end = if (idx + 1 < matches.size) matches[idx + 1].range.first else raw.length
            return raw.substring(matches[idx].range.last + 1, end).trim()
        }
        return ""
    }

    private fun normalizeKey(label: String): String = when {
        label.startsWith("CORRE", ignoreCase = true) -> "correction"
        label.startsWith("ROAST", ignoreCase = true) -> "roast"
        else -> "challenge"
    }

    companion object {
        private val HEADER_REGEX = Regex(
            pattern = """\[(CORRE(?:ÇÃO|CAO|CTION)|ROAST|DESAFIO|CHALLENGE)]\s*:?""",
            options = setOf(RegexOption.IGNORE_CASE),
        )
    }
}
