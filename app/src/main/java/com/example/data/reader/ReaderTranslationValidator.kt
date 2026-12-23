package com.example.data.reader

import com.example.data.model.ReaderChunkPart
import kotlinx.coroutines.CancellationException
import kotlin.coroutines.coroutineContext
import kotlinx.coroutines.ensureActive

data class TranslationCompletion(
    val content: String,
    val finishReason: String? = null,
)

sealed class TranslationBatchResult {
    data class Success(val translations: List<String>) : TranslationBatchResult()
    data class Incomplete(val reason: String) : TranslationBatchResult()
    data class Failed(val reason: String) : TranslationBatchResult()
}

/**
 * Pure validation, batching, retry-by-split, and multi-part continuation logic for Reader
 * document translation. Keeps ordering strict and never marks partial responses as complete.
 */
object ReaderTranslationValidator {
    const val MAX_BATCH_CHARS: Int = 900
    const val MAX_BATCH_SEGMENTS: Int = 6
    const val MIN_MAX_TOKENS: Int = 512
    const val MAX_ALLOWED_TOKENS: Int = 3200

    private val markerRegex = Regex("<<<(\\d+)>>>")

    fun estimateMaxTokens(batchTexts: List<String>): Int {
        val totalChars = batchTexts.sumOf { it.length }
        // Generous multiplier accounts for language expansion (PT/FR/DE/CJK) and <<<n>>> markers.
        return ((totalChars * 1.35f) + 420f).toInt().coerceIn(MIN_MAX_TOKENS, MAX_ALLOWED_TOKENS)
    }

    fun buildBatches(segments: List<String>): List<List<Pair<Int, String>>> {
        if (segments.isEmpty()) return emptyList()
        val batches = mutableListOf<List<Pair<Int, String>>>()
        var current = mutableListOf<Pair<Int, String>>()
        var currentChars = 0

        segments.forEachIndexed { idx, raw ->
            val clean = raw.trim()
            val wouldOverflow = current.isNotEmpty() &&
                (currentChars + clean.length > MAX_BATCH_CHARS || current.size >= MAX_BATCH_SEGMENTS)
            if (wouldOverflow) {
                batches.add(current)
                current = mutableListOf()
                currentChars = 0
            }
            current.add(idx to clean)
            currentChars += clean.length
        }
        if (current.isNotEmpty()) batches.add(current)
        return batches
    }

    fun stripCodeFences(raw: String): String {
        val trimmed = raw.trim()
        if (!trimmed.startsWith("```")) return trimmed
        val firstNewline = trimmed.indexOf('\n')
        val withoutOpen = if (firstNewline >= 0) trimmed.substring(firstNewline + 1) else trimmed.removePrefix("```")
        return withoutOpen.removeSuffix("```").trim()
    }

    fun parseAndValidateBatchResponse(
        rawContent: String,
        expectedCount: Int,
        finishReason: String?,
    ): TranslationBatchResult {
        if (expectedCount <= 0) return TranslationBatchResult.Success(emptyList())

        val normalizedFinish = finishReason?.trim()?.lowercase().orEmpty()
        if (normalizedFinish == "length") {
            return TranslationBatchResult.Incomplete(
                "A resposta de tradução foi truncada por limite de tamanho (finish_reason=length).",
            )
        }

        val cleaned = stripCodeFences(rawContent)
        if (cleaned.isBlank()) {
            return TranslationBatchResult.Incomplete("A resposta de tradução veio vazia.")
        }

        val matches = markerRegex.findAll(cleaned).toList()
        if (matches.isEmpty()) {
            return if (expectedCount == 1) {
                if (cleaned.contains("<<<") || cleaned.contains(">>>")) {
                    TranslationBatchResult.Incomplete("Marcador de segmento incompleto na resposta.")
                } else {
                    TranslationBatchResult.Success(listOf(cleaned))
                }
            } else {
                TranslationBatchResult.Incomplete(
                    "Resposta sem marcadores esperados (recebido 0 de $expectedCount blocos).",
                )
            }
        }

        val seen = mutableMapOf<Int, String>()
        for (i in matches.indices) {
            val idx = matches[i].groupValues[1].toIntOrNull()
                ?: return TranslationBatchResult.Incomplete("Marcador numérico inválido na resposta.")
            if (idx !in 0 until expectedCount) {
                return TranslationBatchResult.Incomplete(
                    "Marcador fora do intervalo esperado: <<<$idx>>> (esperado 0..${expectedCount - 1}).",
                )
            }
            if (seen.containsKey(idx)) {
                return TranslationBatchResult.Incomplete("Marcador duplicado na resposta: <<<$idx>>>.")
            }
            val start = matches[i].range.last + 1
            val end = if (i + 1 < matches.size) matches[i + 1].range.first else cleaned.length
            val value = cleaned.substring(start, end).trim()
            if (value.isBlank()) {
                return TranslationBatchResult.Incomplete("Segmento <<<$idx>>> veio vazio na resposta.")
            }
            if (value.contains("<<<") || value.contains(">>>")) {
                return TranslationBatchResult.Incomplete("Segmento <<<$idx>>> contém marcador truncado.")
            }
            seen[idx] = value
        }

        if (seen.size != expectedCount) {
            val missing = (0 until expectedCount).filterNot { seen.containsKey(it) }
            return TranslationBatchResult.Incomplete(
                "Tradução incompleta: faltam os segmentos ${missing.joinToString(", ") { "<<<$it>>>" }} (recebido ${seen.size} de $expectedCount).",
            )
        }

        return TranslationBatchResult.Success((0 until expectedCount).map { seen.getValue(it) })
    }

    /**
     * Translates ordered [segments] using [batchCaller]. If a multi-segment batch returns an
     * incomplete/truncated response, splits the batch in half and retries automatically.
     * Single-segment truncation or persistent failures return Result.failure (never partial).
     */
    suspend fun translateAllWithRetry(
        segments: List<String>,
        batchCaller: suspend (batchTexts: List<String>, maxTokens: Int) -> TranslationCompletion?,
    ): Result<List<String>> {
        if (segments.isEmpty()) return Result.success(emptyList())
        val results = MutableList(segments.size) { "" }
        val batches = buildBatches(segments)

        for (batch in batches) {
            coroutineContext.ensureActive()
            val batchResult = translateBatchRecursive(batch.map { it.second }, batchCaller, depth = 0)
            when (batchResult) {
                is TranslationBatchResult.Success -> {
                    if (batchResult.translations.size != batch.size || batchResult.translations.any { it.isBlank() }) {
                        return Result.failure(
                            IllegalStateException("A tradução retornou conteúdo incompleto. Tente novamente."),
                        )
                    }
                    batch.forEachIndexed { localIdx, (globalIdx, _) ->
                        results[globalIdx] = batchResult.translations[localIdx]
                    }
                }
                is TranslationBatchResult.Incomplete -> {
                    return Result.failure(
                        IllegalStateException(
                            "${batchResult.reason} Nenhuma parte parcial foi marcada como concluída. Tente novamente.",
                        ),
                    )
                }
                is TranslationBatchResult.Failed -> {
                    return Result.failure(IllegalStateException(batchResult.reason))
                }
            }
        }

        if (results.any { it.isBlank() }) {
            return Result.failure(
                IllegalStateException("A tradução ficou incompleta em um ou mais trechos. Tente novamente."),
            )
        }
        return Result.success(results)
    }

    private suspend fun translateBatchRecursive(
        texts: List<String>,
        batchCaller: suspend (List<String>, Int) -> TranslationCompletion?,
        depth: Int,
    ): TranslationBatchResult {
        coroutineContext.ensureActive()
        val maxTokens = estimateMaxTokens(texts)
        val completion = try {
            batchCaller(texts, maxTokens)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            return TranslationBatchResult.Failed(
                e.message ?: "Falha ao conectar ao serviço de tradução.",
            )
        } ?: return TranslationBatchResult.Failed(
            "Falha ao traduzir com o serviço de IA. Verifique conexão e tente novamente.",
        )

        val parsed = parseAndValidateBatchResponse(
            rawContent = completion.content,
            expectedCount = texts.size,
            finishReason = completion.finishReason,
        )
        if (parsed is TranslationBatchResult.Success) return parsed

        // If a batch of 2+ segments was incomplete/truncated, split in half and retry cleanly.
        if (texts.size > 1 && depth < 4) {
            val mid = texts.size / 2
            val left = translateBatchRecursive(texts.subList(0, mid), batchCaller, depth + 1)
            if (left !is TranslationBatchResult.Success) return left
            val right = translateBatchRecursive(texts.subList(mid, texts.size), batchCaller, depth + 1)
            if (right !is TranslationBatchResult.Success) return right
            return TranslationBatchResult.Success(left.translations + right.translations)
        }

        // Single segment incomplete: allow one retry with extra token headroom if truncated.
        if (texts.size == 1 && depth == 0 && completion.finishReason?.equals("length", ignoreCase = true) == true) {
            val boosted = (maxTokens * 1.6f).toInt().coerceAtMost(MAX_ALLOWED_TOKENS)
            val retryCompletion = try {
                batchCaller(texts, boosted)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                return TranslationBatchResult.Failed(
                    e.message ?: "Falha ao repetir segmento truncado.",
                )
            } ?: return TranslationBatchResult.Failed("Falha ao repetir segmento truncado.")
            return parseAndValidateBatchResponse(
                rawContent = retryCompletion.content,
                expectedCount = 1,
                finishReason = retryCompletion.finishReason,
            )
        }

        return parsed
    }

    /**
     * Applies a validated translation result to [partIndex] without altering previously translated
     * parts. Returns null if the translation is incomplete or blank so partial output is never
     * marked as complete.
     */
    fun applyValidatedPartTranslation(
        parts: List<ReaderChunkPart>,
        partIndex: Int,
        translatedSegments: List<String>,
        targetLanguageCode: String,
    ): List<ReaderChunkPart>? {
        val targetPart = parts.getOrNull(partIndex) ?: return null
        if (translatedSegments.size != targetPart.segments.size) return null
        if (translatedSegments.any { it.isBlank() }) return null
        return parts.mapIndexed { idx, part ->
            if (idx == partIndex) {
                part.copy(
                    translatedSegments = translatedSegments.toList(),
                    targetLanguageCode = targetLanguageCode,
                )
            } else {
                part
            }
        }
    }
}
