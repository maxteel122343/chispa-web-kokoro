package com.example.data.reader

import com.example.data.model.ReaderChunkPart
import com.example.data.model.ReaderSegmentTranslation
import com.example.data.model.ReaderWordAlignment
import com.example.data.model.ReaderWordInsertion
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.intOrNull
import java.util.concurrent.atomic.AtomicInteger
import kotlin.coroutines.coroutineContext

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
    const val MAX_BATCH_CHARS: Int = 750
    const val MAX_BATCH_SEGMENTS: Int = 4
    const val MIN_MAX_TOKENS: Int = 1024
    const val MAX_ALLOWED_TOKENS: Int = 4096
    const val DEFAULT_MAX_CONCURRENCY: Int = 3

    private val markerRegex = Regex("<<<(\\d+)>>>")
    private val translationJson = Json { ignoreUnknownKeys = true }

    fun estimateMaxTokens(batchTexts: List<String>): Int {
        val totalChars = batchTexts.sumOf { it.length }
        val totalWords = batchTexts.sumOf { ReaderWordEngine.splitIntoWords(it).size }
        // Accounts for language expansion (PT/FR/DE/CJK), <<<n>>> markers, and word-alignment JSON.
        val estimated = (totalChars * 1.5f) + (totalWords * 6f) + (batchTexts.size * 140f) + 420f
        return estimated.toInt().coerceIn(MIN_MAX_TOKENS, MAX_ALLOWED_TOKENS)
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

    fun formatIndexedTokens(text: String): String {
        val tokens = ReaderWordEngine.splitIntoWords(text)
        return tokens.mapIndexed { idx, tok -> "$idx:$tok" }.joinToString(" | ")
    }

    private fun extractOutermostJsonObject(raw: String): String? {
        val start = raw.indexOf('{')
        val end = raw.lastIndexOf('}')
        if (start < 0 || end <= start) return null
        return raw.substring(start, end + 1)
    }

    fun parseSegmentTranslationResponse(
        rawContent: String,
        sourceText: String,
    ): ReaderSegmentTranslation {
        val cleaned = stripCodeFences(rawContent)
        val parsedJson = try {
            translationJson.parseToJsonElement(cleaned)
        } catch (exception: SerializationException) {
            val extracted = extractOutermostJsonObject(cleaned)
            if (extracted != null) {
                try {
                    translationJson.parseToJsonElement(extracted)
                } catch (inner: SerializationException) {
                    if (cleaned.startsWith("{")) {
                        throw IllegalStateException("A resposta estruturada da tradução veio inválida.", inner)
                    }
                    null
                }
            } else if (cleaned.startsWith("{")) {
                throw IllegalStateException("A resposta estruturada da tradução veio inválida.", exception)
            } else {
                null
            }
        }
        val response = parsedJson as? JsonObject
        if (parsedJson != null && response == null) {
            throw IllegalStateException("A resposta estruturada da tradução precisa ser um objeto JSON.")
        }
        if (response == null) {
            if (cleaned.isBlank()) {
                throw IllegalStateException("A resposta da tradução veio vazia.")
            }
            return ReaderSegmentTranslation(text = cleaned, wordAlignment = null)
        }

        val translation = (response["translation"] as? JsonPrimitive)
            ?.takeIf { it.isString }
            ?.contentOrNull
            ?.trim()
            ?.takeIf { it.isNotBlank() }
            ?: throw IllegalStateException("A resposta estruturada não contém uma tradução válida.")

        return ReaderSegmentTranslation(
            text = translation,
            wordAlignment = parseWordAlignment(
                response = response,
                sourceWordCount = ReaderWordEngine.splitIntoWords(sourceText).size,
                targetWordCount = ReaderWordEngine.splitIntoWords(translation).size,
            ),
        )
    }

    fun parseAlignmentOnlyResponse(
        rawContent: String,
        sourceText: String,
        translatedText: String,
    ): ReaderWordAlignment? {
        val cleaned = stripCodeFences(rawContent)
        val candidate = extractOutermostJsonObject(cleaned) ?: cleaned
        val response = runCatching {
            translationJson.parseToJsonElement(candidate) as? JsonObject
        }.getOrNull() ?: return null
        return parseWordAlignment(
            response = response,
            sourceWordCount = ReaderWordEngine.splitIntoWords(sourceText).size,
            targetWordCount = ReaderWordEngine.splitIntoWords(translatedText).size,
        )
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
        maxConcurrency: Int = DEFAULT_MAX_CONCURRENCY,
        onProgress: ((completed: Int, total: Int) -> Unit)? = null,
        plainFallbackCaller: (suspend (text: String, maxTokens: Int) -> TranslationCompletion?)? = null,
        batchCaller: suspend (batchTexts: List<String>, maxTokens: Int) -> TranslationCompletion?,
    ): Result<List<String>> {
        if (segments.isEmpty()) return Result.success(emptyList())
        val batches = buildBatches(segments)
        val totalSegments = segments.size
        val completedCount = AtomicInteger(0)
        runCatching { onProgress?.invoke(0, totalSegments) }

        val semaphore = Semaphore(maxConcurrency.coerceAtLeast(1))
        val batchOutcomes = coroutineScope {
            batches.map { batch ->
                async {
                    semaphore.withPermit {
                        coroutineContext.ensureActive()
                        val outcome = translateBatchRecursive(
                            texts = batch.map { it.second },
                            batchCaller = batchCaller,
                            plainFallbackCaller = plainFallbackCaller,
                            depth = 0,
                        )
                        if (outcome is TranslationBatchResult.Success &&
                            outcome.translations.size == batch.size &&
                            outcome.translations.none { it.isBlank() }
                        ) {
                            val done = completedCount.addAndGet(batch.size).coerceAtMost(totalSegments)
                            runCatching { onProgress?.invoke(done, totalSegments) }
                        }
                        batch to outcome
                    }
                }
            }.awaitAll()
        }

        val results = MutableList(segments.size) { "" }
        for ((batch, batchResult) in batchOutcomes) {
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
        plainFallbackCaller: (suspend (String, Int) -> TranslationCompletion?)?,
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
            val left = translateBatchRecursive(texts.subList(0, mid), batchCaller, plainFallbackCaller, depth + 1)
            if (left !is TranslationBatchResult.Success) return left
            val right = translateBatchRecursive(texts.subList(mid, texts.size), batchCaller, plainFallbackCaller, depth + 1)
            if (right !is TranslationBatchResult.Success) return right
            return TranslationBatchResult.Success(left.translations + right.translations)
        }

        // Single segment truncated: retry with boosted token headroom regardless of split depth.
        if (texts.size == 1 && completion.finishReason?.equals("length", ignoreCase = true) == true) {
            var currentTokens = maxTokens
            var lastParsed: TranslationBatchResult = parsed
            repeat(2) {
                if (currentTokens >= MAX_ALLOWED_TOKENS) return@repeat
                val boosted = (currentTokens * 1.8f).toInt().coerceIn(currentTokens + 1, MAX_ALLOWED_TOKENS)
                currentTokens = boosted
                coroutineContext.ensureActive()
                val retryCompletion = try {
                    batchCaller(texts, boosted)
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    return TranslationBatchResult.Failed(
                        e.message ?: "Falha ao repetir segmento truncado.",
                    )
                } ?: return TranslationBatchResult.Failed("Falha ao repetir segmento truncado.")
                lastParsed = parseAndValidateBatchResponse(
                    rawContent = retryCompletion.content,
                    expectedCount = 1,
                    finishReason = retryCompletion.finishReason,
                )
                if (lastParsed is TranslationBatchResult.Success) return lastParsed
                if (retryCompletion.finishReason?.equals("length", ignoreCase = true) != true) {
                    return lastParsed
                }
            }
            // If alignment JSON still exceeded the output cap on this single segment, try plain text
            // strictly for this segment so all already-completed batches keep their alignment.
            if (plainFallbackCaller != null) {
                coroutineContext.ensureActive()
                val fallbackCompletion = try {
                    plainFallbackCaller(texts.first(), MAX_ALLOWED_TOKENS)
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    return TranslationBatchResult.Failed(
                        e.message ?: "Falha ao traduzir segmento em texto simples.",
                    )
                }
                if (fallbackCompletion != null) {
                    return parseAndValidateBatchResponse(
                        rawContent = fallbackCompletion.content,
                        expectedCount = 1,
                        finishReason = fallbackCompletion.finishReason,
                    )
                }
            }
            return lastParsed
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
        wordAlignments: List<ReaderWordAlignment?>? = null,
    ): List<ReaderChunkPart>? {
        val targetPart = parts.getOrNull(partIndex) ?: return null
        if (translatedSegments.size != targetPart.segments.size) return null
        if (translatedSegments.any { it.isBlank() }) return null
        if (wordAlignments != null && wordAlignments.size != translatedSegments.size) return null
        return parts.mapIndexed { idx, part ->
            if (idx == partIndex) {
                part.copy(
                    translatedSegments = translatedSegments.toList(),
                    translatedWordAlignments = wordAlignments?.toList(),
                    targetLanguageCode = targetLanguageCode,
                )
            } else {
                part
            }
        }
    }

    private fun parseWordAlignment(
        response: JsonObject,
        sourceWordCount: Int,
        targetWordCount: Int,
    ): ReaderWordAlignment? {
        val rawSourceMap = response["sourceWordToTargetWordIndices"] as? JsonArray ?: return null
        if (rawSourceMap.size != sourceWordCount) return null

        val claimedTargetIndices = mutableSetOf<Int>()
        val sourceMap = mutableListOf<List<Int>>()
        val targetToSource = mutableMapOf<Int, Int>()
        for ((sourceIdx, rawIndices) in rawSourceMap.withIndex()) {
            val indices = mutableListOf<Int>()
            when (rawIndices) {
                is JsonArray -> {
                    for (rawIndex in rawIndices) {
                        val index = (rawIndex as? JsonPrimitive)?.intOrNull ?: continue
                        if (index !in 0 until targetWordCount) continue
                        if (claimedTargetIndices.add(index)) {
                            indices += index
                            targetToSource[index] = sourceIdx
                        }
                    }
                }
                is JsonPrimitive -> {
                    val index = rawIndices.intOrNull
                    if (index != null && index in 0 until targetWordCount && claimedTargetIndices.add(index)) {
                        indices += index
                        targetToSource[index] = sourceIdx
                    }
                }
                is JsonNull -> Unit
                else -> return null
            }
            sourceMap += indices
        }

        val insertions = mutableListOf<ReaderWordInsertion>()
        val insertedTargetIndices = mutableSetOf<Int>()
        val rawInsertions = response["insertions"]
        if (rawInsertions is JsonArray) {
            for (rawInsertion in rawInsertions) {
                val insertion = rawInsertion as? JsonObject ?: continue
                val targetIndex = (insertion["targetWordIndex"] as? JsonPrimitive)?.intOrNull ?: continue
                val afterSourceIndex =
                    (insertion["afterSourceWordIndex"] as? JsonPrimitive)?.intOrNull ?: continue
                if (targetIndex !in 0 until targetWordCount) continue
                if (afterSourceIndex !in -1 until sourceWordCount) continue
                if (targetIndex in claimedTargetIndices) continue
                if (insertedTargetIndices.add(targetIndex)) {
                    insertions += ReaderWordInsertion(targetIndex, afterSourceIndex)
                }
            }
        }

        // Automatically attach any target words omitted by the model near their neighboring word.
        var lastAnchorSourceIndex = -1
        for (targetIndex in 0 until targetWordCount) {
            val mappedSource = targetToSource[targetIndex]
            if (mappedSource != null) {
                lastAnchorSourceIndex = mappedSource
            } else if (insertedTargetIndices.add(targetIndex)) {
                insertions += ReaderWordInsertion(targetIndex, lastAnchorSourceIndex)
            }
        }

        return ReaderWordAlignment(sourceMap, insertions)
    }
}
