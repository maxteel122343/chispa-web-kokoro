package com.example.data.ai

import android.util.Log
import com.example.BuildConfig
import com.example.data.local.TutorMemoryEntity
import com.example.data.model.ActiveGrammarVoiceContext
import com.example.data.model.CefrLevel
import com.example.data.model.GeneratedCardDraft
import com.example.data.model.RoastIntensity
import com.example.data.model.StudySituation
import com.example.data.model.SupportedLanguages
import com.example.data.model.TutorReply
import io.ktor.client.HttpClient
import io.ktor.client.call.body
import io.ktor.client.engine.android.Android
import io.ktor.client.plugins.HttpTimeout
import io.ktor.client.plugins.contentnegotiation.ContentNegotiation
import io.ktor.client.request.header
import io.ktor.client.request.post
import io.ktor.client.request.preparePost
import io.ktor.client.request.setBody
import io.ktor.http.ContentType
import io.ktor.http.HttpHeaders
import io.ktor.http.contentType
import io.ktor.http.isSuccess
import io.ktor.client.statement.bodyAsChannel
import io.ktor.serialization.kotlinx.json.json
import io.ktor.utils.io.readUTF8Line
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import java.io.Closeable

/**
 * Real AI tutor implementation backed by the OpenAI-compatible Qwen uncensored endpoint.
 *
 * Secret setup:
 * - TODO: Configure `QWEN_API_KEY` in the **Secrets panel in AI Studio** (never hardcode keys
 *   in source code or commit `.env`). The Secrets Gradle Plugin injects it into `BuildConfig.QWEN_API_KEY`.
 * - Placeholder defaults live in `.env.example`.
 *
 * Automatic fallback:
 * - When `QWEN_API_KEY` is blank/placeholder, the device is offline, or the API returns an error,
 *   requests transparently fall back to [fallbackRepository] ([LocalPlaceholderTutorAiRepository])
 *   so the app remains fully usable offline.
 */
class QwenTutorAiRepository(
    private val apiKey: String = BuildConfig.QWEN_API_KEY,
    private val fallbackRepository: TutorAiRepository = LocalPlaceholderTutorAiRepository(),
    private val httpClient: HttpClient = createDefaultHttpClient(),
    private val ownsHttpClient: Boolean = true,
) : TutorAiRepository, Closeable {

    override val isPlaceholderMode: Boolean
        get() = !isApiKeyConfigured(apiKey)

    override suspend fun replyToMessage(
        userText: String,
        targetLanguageCode: String,
        nativeLanguageCode: String,
        cefrLevel: CefrLevel,
        roastIntensity: RoastIntensity,
        activeSituation: StudySituation?,
        memories: List<TutorMemoryEntity>,
        grammarContext: ActiveGrammarVoiceContext?,
        onStreamUpdate: (String, Boolean) -> Unit,
    ): TutorReply {
        if (!isApiKeyConfigured(apiKey)) {
            return fallbackRepository.replyToMessage(
                userText = userText,
                targetLanguageCode = targetLanguageCode,
                nativeLanguageCode = nativeLanguageCode,
                cefrLevel = cefrLevel,
                roastIntensity = roastIntensity,
                activeSituation = activeSituation,
                memories = memories,
                grammarContext = grammarContext,
                onStreamUpdate = onStreamUpdate,
            )
        }

        val systemPrompt = buildSystemPrompt(
            targetLanguageCode = targetLanguageCode,
            nativeLanguageCode = nativeLanguageCode,
            cefrLevel = cefrLevel,
            roastIntensity = roastIntensity,
            activeSituation = activeSituation,
            memories = memories,
            grammarContext = grammarContext,
        )

        val rawContent = requestStreamingChatCompletion(
            messages = listOf(
                ChatMessage(role = "system", content = systemPrompt),
                ChatMessage(role = "user", content = userText.trim()),
            ),
            temperature = when (roastIntensity) {
                RoastIntensity.PLAYFUL -> 0.75
                RoastIntensity.SPICY -> 0.85
                RoastIntensity.SURGICAL -> 0.65
            },
            onStreamUpdate = onStreamUpdate,
        )

        if (rawContent.isNullOrBlank()) {
            return fallbackRepository.replyToMessage(
                userText = userText,
                targetLanguageCode = targetLanguageCode,
                nativeLanguageCode = nativeLanguageCode,
                cefrLevel = cefrLevel,
                roastIntensity = roastIntensity,
                activeSituation = activeSituation,
                memories = memories,
                grammarContext = grammarContext,
                onStreamUpdate = onStreamUpdate,
            )
        }

        return parseTutorReply(
            rawContent = rawContent,
            userText = userText,
            activeSituation = activeSituation,
            hasGrammarContext = grammarContext != null,
        )
    }

    override suspend fun generateFlashcards(
        topic: String,
        count: Int,
        targetLanguageCode: String,
        nativeLanguageCode: String,
        cefrLevel: CefrLevel,
    ): List<GeneratedCardDraft> {
        if (!isApiKeyConfigured(apiKey)) {
            return fallbackRepository.generateFlashcards(
                topic = topic,
                count = count,
                targetLanguageCode = targetLanguageCode,
                nativeLanguageCode = nativeLanguageCode,
                cefrLevel = cefrLevel,
            )
        }

        val targetLang = SupportedLanguages.byCode(targetLanguageCode)
        val nativeLabel = SupportedLanguages.nativeName(nativeLanguageCode)
        val safeCount = count.coerceIn(1, 8)
        val safeTopic = topic.trim().ifEmpty { "Everyday speaking" }

        val systemPrompt = """
            You are Chispa, a language tutor generating spaced-repetition flashcards.
            Return ONLY a valid JSON array with exactly $safeCount objects (no markdown, no explanation).
            Each object must have string keys: "word", "definition", "translation", "exampleSentence".
            - Target language: ${targetLang.name} (${targetLang.code}), CEFR level: ${cefrLevel.code}.
            - Translation/explanation language: $nativeLabel ($nativeLanguageCode).
            - Keep words, definitions, and natural examples tailored to CEFR ${cefrLevel.code}.
        """.trimIndent()

        val rawContent = requestChatCompletion(
            messages = listOf(
                ChatMessage(role = "system", content = systemPrompt),
                ChatMessage(role = "user", content = "Topic: $safeTopic"),
            ),
            temperature = 0.6,
        )

        val parsed = rawContent?.let { parseFlashcardDrafts(it, safeCount) }.orEmpty()
        if (parsed.isNotEmpty()) {
            return parsed
        }

        return fallbackRepository.generateFlashcards(
            topic = topic,
            count = count,
            targetLanguageCode = targetLanguageCode,
            nativeLanguageCode = nativeLanguageCode,
            cefrLevel = cefrLevel,
        )
    }

    override suspend fun generateLessonPrompt(
        lessonTitle: String,
        targetLanguageCode: String,
        cefrLevel: CefrLevel,
        roastIntensity: RoastIntensity,
    ): String {
        if (!isApiKeyConfigured(apiKey)) {
            return fallbackRepository.generateLessonPrompt(
                lessonTitle = lessonTitle,
                targetLanguageCode = targetLanguageCode,
                cefrLevel = cefrLevel,
                roastIntensity = roastIntensity,
            )
        }

        val targetLang = SupportedLanguages.byCode(targetLanguageCode)
        val systemPrompt = """
            You are Chispa, a ${roastIntensity.title.lowercase()} language tutor.
            Write ONE concise warm-up speaking prompt (1-2 sentences, plain text, no tags) for a learner
            practicing ${targetLang.name} (${targetLang.code}) at CEFR ${cefrLevel.code}.
        """.trimIndent()

        val rawContent = requestChatCompletion(
            messages = listOf(
                ChatMessage(role = "system", content = systemPrompt),
                ChatMessage(role = "user", content = "Lesson title: $lessonTitle"),
            ),
            temperature = 0.8,
        )

        return rawContent?.trim()?.takeIf { it.isNotEmpty() }
            ?: fallbackRepository.generateLessonPrompt(
                lessonTitle = lessonTitle,
                targetLanguageCode = targetLanguageCode,
                cefrLevel = cefrLevel,
                roastIntensity = roastIntensity,
            )
    }

    private suspend fun requestStreamingChatCompletion(
        messages: List<ChatMessage>,
        temperature: Double,
        onStreamUpdate: (String, Boolean) -> Unit,
    ): String? = withContext(Dispatchers.IO) {
        try {
            httpClient.preparePost(CHAT_COMPLETIONS_ENDPOINT) {
                header(HttpHeaders.Authorization, "Bearer ${apiKey.trim()}")
                contentType(ContentType.Application.Json)
                setBody(
                    StreamingChatCompletionRequest(
                        model = MODEL,
                        messages = messages,
                        temperature = temperature,
                    ),
                )
            }.execute { response ->
                if (!response.status.isSuccess()) {
                    Log.w(
                        TAG,
                        "Qwen streaming API returned HTTP ${response.status.value}; falling back to placeholder.",
                    )
                    return@execute null
                }

                val rawContent = StringBuilder()
                val channel = response.bodyAsChannel()
                while (true) {
                    val line = channel.readUTF8Line() ?: break
                    if (!line.startsWith("data:")) continue
                    val data = line.substringAfter("data:").trim()
                    if (data.isEmpty()) continue
                    if (data == "[DONE]") break

                    val event = json.decodeFromString<ChatCompletionStreamResponse>(data)
                    val delta = event.choices.firstOrNull()?.delta?.content
                    if (!delta.isNullOrEmpty()) {
                        rawContent.append(delta)
                        onStreamUpdate(rawContent.toString(), false)
                    }
                }

                val completed = rawContent.toString()
                if (completed.isBlank()) {
                    Log.w(TAG, "Qwen streaming API returned no content; falling back to placeholder.")
                    null
                } else {
                    onStreamUpdate(completed, true)
                    completed
                }
            }
        } catch (ce: CancellationException) {
            throw ce
        } catch (ex: Exception) {
            Log.w(
                TAG,
                "Qwen streaming request failed (${ex::class.simpleName}); falling back to placeholder.",
            )
            null
        }
    }

    private suspend fun requestChatCompletion(
        messages: List<ChatMessage>,
        temperature: Double,
    ): String? = withContext(Dispatchers.IO) {
        try {
            val requestBody = ChatCompletionRequest(
                model = MODEL,
                messages = messages,
                temperature = temperature,
            )
            val response = httpClient.post(CHAT_COMPLETIONS_ENDPOINT) {
                header(HttpHeaders.Authorization, "Bearer ${apiKey.trim()}")
                contentType(ContentType.Application.Json)
                setBody(requestBody)
            }

            if (!response.status.isSuccess()) {
                Log.w(TAG, "Qwen API returned HTTP ${response.status.value}; falling back to placeholder.")
                return@withContext null
            }

            val parsed: ChatCompletionResponse = response.body()
            parsed.choices.firstOrNull()?.message?.content?.trim()
                ?: run {
                    Log.w(TAG, "Qwen API returned empty choices; falling back to placeholder.")
                    null
                }
        } catch (ce: CancellationException) {
            throw ce
        } catch (ex: Exception) {
            Log.w(TAG, "Qwen API request failed (${ex::class.simpleName}); falling back to placeholder.")
            null
        }
    }

    override fun close() {
        if (ownsHttpClient) {
            httpClient.close()
        }
    }

    companion object {
        private const val TAG = "QwenTutorAiRepository"

        const val BASE_URL = "https://api.uncensoredllm.ai/v1"
        const val MODEL = "qwen4-35b-a3b-uncensored"
        const val CHAT_COMPLETIONS_ENDPOINT = "$BASE_URL/chat/completions"

        // Matches the default placeholder in .env.example.
        private const val PLACEHOLDER_API_KEY = "QWEN_API_KEY_DEFAULT_VALUE"
        private const val MAX_MEMORIES_IN_PROMPT = 5

        private val json = Json {
            ignoreUnknownKeys = true
            isLenient = true
            encodeDefaults = true
        }

        private val SECTION_CORRECTION_REGEX = Regex(
            pattern = """\[CORRE(?:ÇÃO|CAO|CTION)]\s*:?\s*(.*?)(?=\s*\[(?:ROAST|DESAFIO|CHALLENGE)]|\z)""",
            options = setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL),
        )
        private val SECTION_ROAST_REGEX = Regex(
            pattern = """\[ROAST]\s*:?\s*(.*?)(?=\s*\[(?:CORRE(?:ÇÃO|CAO|CTION)|DESAFIO|CHALLENGE)]|\z)""",
            options = setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL),
        )
        private val SECTION_CHALLENGE_REGEX = Regex(
            pattern = """\[(?:DESAFIO|CHALLENGE)]\s*:?\s*(.*?)(?=\s*\[(?:CORRE(?:ÇÃO|CAO|CTION)|ROAST)]|\z)""",
            options = setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL),
        )

        /**
         * Returns true only when [rawKey] contains a non-placeholder API key.
         */
        fun isApiKeyConfigured(rawKey: String = BuildConfig.QWEN_API_KEY): Boolean {
            val trimmed = rawKey.trim()
            return trimmed.isNotEmpty() &&
                !trimmed.equals(PLACEHOLDER_API_KEY, ignoreCase = true) &&
                !trimmed.startsWith("YOUR_", ignoreCase = true)
        }

        private fun createDefaultHttpClient(): HttpClient = HttpClient(Android) {
            install(ContentNegotiation) {
                json(json)
            }
            install(HttpTimeout) {
                connectTimeoutMillis = 15_000L
                requestTimeoutMillis = 45_000L
                socketTimeoutMillis = 45_000L
            }
        }

        internal fun buildSystemPrompt(
            targetLanguageCode: String,
            nativeLanguageCode: String,
            cefrLevel: CefrLevel,
            roastIntensity: RoastIntensity,
            activeSituation: StudySituation?,
            memories: List<TutorMemoryEntity>,
            grammarContext: ActiveGrammarVoiceContext? = null,
        ): String {
            val targetLang = SupportedLanguages.byCode(targetLanguageCode)
            val nativeLabel = SupportedLanguages.nativeName(nativeLanguageCode)

            val intensityGuidance = when (roastIntensity) {
                RoastIntensity.PLAYFUL ->
                    "Playful — gentle nudges, warm humor, encouraging teasing without harshness."
                RoastIntensity.SPICY ->
                    "Spicy — witty banter, crisp honesty, playful sarcasm aimed at habits (never personal insults)."
                RoastIntensity.SURGICAL ->
                    "Surgical — sharp, direct, unapologetically candid coaching focused on precision and fluency."
            }

            val situationSection = if (activeSituation != null) {
                """
                Active roleplay situation:
                - Title: ${activeSituation.title} (${activeSituation.category})
                - Scenario: ${activeSituation.scenario}
                - Your role: ${activeSituation.role}
                - Learner objective: ${activeSituation.objective}
                Keep your roast and challenge grounded in this roleplay.
                """.trimIndent()
            } else {
                "Active roleplay situation: None (free speaking practice)."
            }

            val grammarSection = if (grammarContext != null) {
                """
                Active grammar voice continuation:
                - Topic: ${grammarContext.topicTitle} (${grammarContext.cefrLevel})
                - Recent quiz score: ${grammarContext.score}/${grammarContext.totalQuestions}
                - Rule focus: ${grammarContext.summary}
                Actively test this exact grammar pattern in every [DESAFIO] and call out slips on it in [CORREÇÃO].
                """.trimIndent()
            } else {
                "Active grammar voice continuation: None."
            }

            val recentMemories = memories.take(MAX_MEMORIES_IN_PROMPT)
            val memoriesSection = if (recentMemories.isNotEmpty()) {
                val formatted = recentMemories.joinToString(separator = "\n") { mem ->
                    "- [${mem.category}] ${mem.content}"
                }
                "Relevant tutor memories from previous sessions:\n$formatted"
            } else {
                "Relevant tutor memories: None recorded yet."
            }

            return """
                You are Chispa, a sharp, memorable, witty, voice-first language tutor.

                Learner profile:
                - Target language: ${targetLang.name} (${targetLang.code})
                - Native language: $nativeLabel ($nativeLanguageCode)
                - CEFR level: ${cefrLevel.code} (${cefrLevel.label} — ${cefrLevel.roastTone})
                - Roast intensity: ${roastIntensity.title} — $intensityGuidance

                $situationSection

                $grammarSection

                $memoriesSection

                Instructions:
                - Keep each section to 1–2 short sentences, natural and suitable for text-to-speech.
                - Use $nativeLabel when clarifying subtle grammar errors, and keep examples/challenges focused on ${targetLang.name}.
                - Never skip the roast or the challenge; make the learner smile while actually improving.
                - You MUST respond using EXACTLY these three sections in order, with no extra preamble or closing text:
                [CORREÇÃO] Concise correction of the learner's phrasing/grammar and one natural rewrite.
                [ROAST] Memorable witty roast calibrated to the roast intensity and CEFR level.
                [DESAFIO] One clear, immediate speaking challenge or follow-up question to answer aloud right away.
            """.trimIndent()
        }

        internal fun parseTutorReply(
            rawContent: String,
            userText: String,
            activeSituation: StudySituation?,
            hasGrammarContext: Boolean = false,
        ): TutorReply {
            val cleaned = rawContent.trim()
            val extractedCorrection = SECTION_CORRECTION_REGEX.find(cleaned)?.groupValues?.getOrNull(1)?.trim().orEmpty()
            val extractedRoast = SECTION_ROAST_REGEX.find(cleaned)?.groupValues?.getOrNull(1)?.trim().orEmpty()
            val extractedChallenge = SECTION_CHALLENGE_REGEX.find(cleaned)?.groupValues?.getOrNull(1)?.trim().orEmpty()

            val hasStructuredTags = extractedCorrection.isNotEmpty() ||
                extractedRoast.isNotEmpty() ||
                extractedChallenge.isNotEmpty()

            val correction = if (hasStructuredTags) {
                extractedCorrection.ifEmpty { "Solid attempt — keep focusing on natural phrasing and rhythm." }
            } else {
                cleaned
            }
            val roast = extractedRoast
            val nextChallenge = extractedChallenge

            val spokenText = listOf(correction, roast, nextChallenge)
                .filter { it.isNotBlank() }
                .joinToString(separator = " ")
                .ifBlank { cleaned }

            val wordCount = userText.trim().split(Regex("\\s+")).count { it.isNotBlank() }
            val xp = (12 + (wordCount.coerceAtMost(24) / 2) + if (activeSituation != null || hasGrammarContext) 5 else 0)

            return TutorReply(
                correction = correction,
                roast = roast,
                nextChallenge = nextChallenge,
                spokenText = spokenText,
                xpAwarded = xp,
                isPlaceholder = false,
                memorySuggestion = null,
            )
        }

        internal fun parseFlashcardDrafts(rawContent: String, maxCount: Int): List<GeneratedCardDraft> {
            val stripped = rawContent.trim()
                .removePrefix("```json")
                .removePrefix("```JSON")
                .removePrefix("```")
                .removeSuffix("```")
                .trim()

            val startIdx = stripped.indexOf('[')
            val endIdx = stripped.lastIndexOf(']')
            if (startIdx == -1 || endIdx <= startIdx) return emptyList()

            val arraySlice = stripped.substring(startIdx, endIdx + 1)
            return try {
                val decoded = json.decodeFromString<List<RemoteFlashcardDraft>>(arraySlice)
                decoded
                    .mapNotNull { item ->
                        val word = item.word.trim()
                        val definition = item.definition.trim()
                        if (word.isEmpty() || definition.isEmpty()) return@mapNotNull null
                        GeneratedCardDraft(
                            word = word,
                            definition = definition,
                            translation = item.translation.trim(),
                            exampleSentence = item.exampleSentence.trim(),
                        )
                    }
                    .take(maxCount)
            } catch (_: Exception) {
                emptyList()
            }
        }
    }
}

@Serializable
private data class ChatCompletionRequest(
    val model: String,
    val messages: List<ChatMessage>,
    val temperature: Double = 0.7,
)

@Serializable
private data class StreamingChatCompletionRequest(
    val model: String,
    val messages: List<ChatMessage>,
    val temperature: Double,
    val stream: Boolean = true,
    @SerialName("max_tokens") val maxTokens: Int = 280,
)

@Serializable
private data class ChatMessage(
    val role: String,
    val content: String,
)

@Serializable
private data class ChatCompletionResponse(
    val choices: List<ChatChoice> = emptyList(),
)

@Serializable
private data class ChatChoice(
    val message: ChatMessage? = null,
)

@Serializable
private data class ChatCompletionStreamResponse(
    val choices: List<ChatStreamChoice> = emptyList(),
)

@Serializable
private data class ChatStreamChoice(
    val delta: ChatDelta? = null,
)

@Serializable
private data class ChatDelta(
    val content: String? = null,
)

@Serializable
private data class RemoteFlashcardDraft(
    val word: String = "",
    val definition: String = "",
    val translation: String = "",
    @SerialName("exampleSentence") val exampleSentence: String = "",
)
