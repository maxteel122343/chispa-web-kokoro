package com.example.data.reader

import com.example.data.model.ReaderChunkPart
import com.example.data.model.ReaderSegment
import com.example.data.model.ReaderTtsTarget

data class ReaderTtsEntry(
    val globalIndex: Int,
    val text: String,
    val languageCode: String,
)

/**
 * Pure builder guaranteeing strict separation between original and translated TTS payloads.
 * The visible display mode (`showOnlyTranslation` / `ReaderContentDisplay`) is intentionally
 * NOT accepted here so UI visibility can never alter or concatenate spoken audio.
 */
object ReaderTtsPayloadBuilder {
    private val markdownNoiseRegex = Regex("[_`#~]+")
    private val whitespaceRegex = Regex("\\s+")

    fun buildEntries(
        segments: List<ReaderSegment>,
        parts: List<ReaderChunkPart>,
        target: ReaderTtsTarget,
        startFromIndex: Int,
        loopCurrentBlock: Boolean,
        originalLanguageCode: String,
        fallbackTargetLanguageCode: String,
    ): List<ReaderTtsEntry> {
        if (segments.isEmpty()) return emptyList()
        val startFrom = startFromIndex.coerceIn(0, segments.lastIndex)
        val endAt = if (loopCurrentBlock) startFrom else segments.lastIndex

        val entries = mutableListOf<ReaderTtsEntry>()
        for (i in startFrom..endAt) {
            val seg = segments[i]
            val text = when (target) {
                ReaderTtsTarget.ORIGINAL -> seg.text
                ReaderTtsTarget.TRANSLATED -> translationForSegment(parts, seg.globalIndex).orEmpty()
            }.trim()

            val speakable = text
                .replace("*", " ")
                .replace(markdownNoiseRegex, " ")
                .replace(whitespaceRegex, " ")
                .trim()

            if (speakable.isNotEmpty()) {
                val segLangCode = when (target) {
                    ReaderTtsTarget.ORIGINAL -> originalLanguageCode.trim()
                        .ifBlank { fallbackTargetLanguageCode }
                    ReaderTtsTarget.TRANSLATED -> translatedLanguageForSegment(parts, seg.globalIndex)
                        ?.takeIf { it.isNotBlank() }
                        ?: fallbackTargetLanguageCode
                }
                entries.add(
                    ReaderTtsEntry(
                        globalIndex = seg.globalIndex,
                        text = text,
                        languageCode = segLangCode,
                    ),
                )
            }
        }
        return entries
    }

    private fun translationForSegment(parts: List<ReaderChunkPart>, globalIndex: Int): String? {
        for (part in parts) {
            if (!part.isTranslated) continue
            val localIdx = part.segments.indexOfFirst { it.globalIndex == globalIndex }
            if (localIdx >= 0) {
                return part.translatedSegments?.getOrNull(localIdx)
            }
        }
        return null
    }

    private fun translatedLanguageForSegment(parts: List<ReaderChunkPart>, globalIndex: Int): String? =
        parts.firstOrNull { part ->
            part.isTranslated && part.segments.any { it.globalIndex == globalIndex }
        }?.targetLanguageCode
}
