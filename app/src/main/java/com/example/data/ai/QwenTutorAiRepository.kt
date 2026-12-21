package com.example.data.ai

import android.util.Log
import com.example.BuildConfig
import com.example.data.local.TutorMemoryEntity
import com.example.data.model.ActiveGrammarVoiceContext
import com.example.data.model.CefrLevel
import com.example.data.model.GeneratedCardDraft
import com.example.data.model.ResponseMode
import com.example.data.model.RoastIntensity
import com.example.data.model.StudySituation
import com.example.data.model.SupportedLanguages
import com.example.data.model.TutorReply
import com.example.data.remote.SupabaseSessionRequiredException
import io.ktor.client.HttpClient
import io.ktor.client.engine.android.Android
import io.ktor.client.plugins.HttpTimeout
import io.ktor.client.plugins.contentnegotiation.ContentNegotiation
import io.ktor.client.request.header
import io.ktor.client.request.post
import io.ktor.client.request.preparePost
import io.ktor.client.request.setBody
import io.ktor.client.statement.bodyAsChannel
import io.ktor.client.statement.bodyAsText
import io.ktor.http.ContentType
import io.ktor.http.HttpHeaders
import io.ktor.http.contentType
import io.ktor.http.isSuccess
import io.ktor.serialization.kotlinx.json.json
import io.ktor.utils.io.readUTF8Line
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.channelFlow
import kotlinx.coroutines.withContext
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import java.io.Closeable
import java.io.IOException

/**
 * Surfaces real proxy/HTTP error codes instead of hiding failures behind generic text.
 */
class ChatProxyException(
    val statusCode: Int?,
    override val message: String,
    cause: Throwable? = null,
) : IOException(message, cause)

/**
 * Authenticated AI tutor client backed by the Vercel `/api/chat` proxy (`BuildConfig.CHISPA_CHAT_URL`).
 *
 * Keeps `QWEN_API_KEY` strictly on the server (never bundled in the APK).
 * Supports opt-in SSE streaming (`stream: true`) using `channelFlow` + `send()` to remain
 * safe with Ktor 3.2.2 `HttpStatement.execute`.
 */
class QwenTutorAiRepository(
    private val endpointUrl: String = BuildConfig.CHISPA_CHAT_URL,
    private val accessTokenProvider: () -> String?,
    private val fallbackRepository: TutorAiRepository = LocalPlaceholderTutorAiRepository(),
    private val httpClient: HttpClient = createDefaultHttpClient(),
    private val ownsHttpClient: Boolean = true,
) : TutorAiRepository, Closeable {

    override val isPlaceholderMode: Boolean
        get() = !isEndpointConfigured(endpointUrl)

    override suspend fun replyToMessage(
        userText: String,
        targetLanguageCode: String,
        nativeLanguageCode: String,
        cefrLevel: CefrLevel,
        roastIntensity: RoastIntensity,
        activeSituation: StudySituation?,
        memories: List<TutorMemoryEntity>,
        grammarContext: ActiveGrammarVoiceContext?,
        responseMode: ResponseMode,
    ): TutorReply {
        if (!isEndpointConfigured(endpointUrl)) {
            return fallbackRepository.replyToMessage(
                userText = userText,
                targetLanguageCode = targetLanguageCode,
                nativeLanguageCode = nativeLanguageCode,
                cefrLevel = cefrLevel,
                roastIntensity = roastIntensity,
                activeSituation = activeSituation,
                memories = memories,
                grammarContext = grammarContext,
                responseMode = responseMode,
            )
        }

        val token = requireAccessToken()
        val systemPrompt = buildSystemPrompt(
            targetLanguageCode = targetLanguageCode,
            nativeLanguageCode = nativeLanguageCode,
            cefrLevel = cefrLevel,
            roastIntensity = roastIntensity,
            activeSituation = activeSituation,
            memories = memories,
            grammarContext = grammarContext,
            responseMode = responseMode,
        )

        val rawContent = requestNonStreamingCompletion(
            token = token,
            messages = listOf(
                ChatMessage(role = "system", content = systemPrompt),
                ChatMessage(role = "user", content = userText.trim()),
            ),
            temperature = temperatureFor(roastIntensity),
            maxTokens = maxTokensFor(responseMode),
            responseMode = responseMode,
        )

        return parseTutorReply(
            rawContent = rawContent,
            userText = userText,
            activeSituation = activeSituation,
            hasGrammarContext = grammarContext != null,
            responseMode = responseMode,
        )
    }

    override fun streamReplyToMessage(
        userText: String,
        targetLanguageCode: String,
        nativeLanguageCode: String,
        cefrLevel: CefrLevel,
        roastIntensity: RoastIntensity,
        activeSituation: StudySituation?,
        memories: List<TutorMemoryEntity>,
        grammarContext: ActiveGrammarVoiceContext?,
        responseMode: ResponseMode,
    ): Flow<TutorTurnEvent> = channelFlow {
        if (!isEndpointConfigured(endpointUrl)) {
            val fallback = fallbackRepository.replyToMessage(
                userText = userText,
                targetLanguageCode = targetLanguageCode,
                nativeLanguageCode = nativeLanguageCode,
                cefrLevel = cefrLevel,
                roastIntensity = roastIntensity,
                activeSituation = activeSituation,
                memories = memories,
                grammarContext = grammarContext,
                responseMode = responseMode,
            )
            if (fallback.spokenText.isNotBlank()) {
                send(TutorTurnEvent.SpeechSegment(index = 0, text = fallback.spokenText))
            }
            send(TutorTurnEvent.Completed(fallback))
            return@channelFlow
        }

        val token = requireAccessToken()
        val systemPrompt = buildSystemPrompt(
            targetLanguageCode = targetLanguageCode,
            nativeLanguageCode = nativeLanguageCode,
            cefrLevel = cefrLevel,
            roastIntensity = roastIntensity,
            activeSituation = activeSituation,
            memories = memories,
            grammarContext = grammarContext,
            responseMode = responseMode,
        )
        val requestBody = ProxyChatRequest(
            messages = listOf(
                ChatMessage(role = "system", content = systemPrompt),
                ChatMessage(role = "user", content = userText.trim()),
            ),
            temperature = temperatureFor(roastIntensity),
            maxTokens = maxTokensFor(responseMode),
            stream = true,
            responseMode = responseMode.wireValue,
        )

        val accumulated = StringBuilder()
        val sentenceSplitter = DynamicSentenceSplitter()
        val sectionParser = TutorSectionStreamParser()
        var emittedAnyChunk = false
        var nextSegmentIndex = 0

        try {
            withContext(Dispatchers.IO) {
                httpClient.preparePost(endpointUrl.trim()) {
                    header(HttpHeaders.Authorization, "Bearer $token")
                    header(HttpHeaders.Accept, "text/event-stream, application/json")
                    contentType(ContentType.Application.Json)
                    setBody(requestBody)
                }.execute { response ->
                    val status = response.status.value
                    if (status == 401) {
                        throw SupabaseSessionRequiredException()
                    }
                    if (!response.status.isSuccess()) {
                        val serverDetail = extractServerError(response.bodyAsText())
                        throw ChatProxyException(
                            statusCode = status,
                            message = serverDetail ?: "Proxy de IA retornou HTTP $status.",
                        )
                    }

                    val contentTypeHeader = response.headers[HttpHeaders.ContentType].orEmpty().lowercase()
                    if (!contentTypeHeader.contains("text/event-stream")) {
                        // Server replied directly with JSON (e.g. legacy non-streaming proxy).
                        val bodyText = response.bodyAsText()
                        val fullText = extractContentFromJson(bodyText)
                            ?: throw ChatProxyException(status, "Resposta vazia do proxy de IA.")
                        accumulated.append(fullText)
                        emittedAnyChunk = true
                        val parsedReply = parseTutorReply(
                            rawContent = fullText,
                            userText = userText,
                            activeSituation = activeSituation,
                            hasGrammarContext = grammarContext != null,
                            responseMode = responseMode,
                        )
                        if (responseMode == ResponseMode.DYNAMIC) {
                            sentenceSplitter.append(fullText).forEach { seg ->
                                send(TutorTurnEvent.SpeechSegment(index = nextSegmentIndex++, text = seg))
                            }
                            sentenceSplitter.flush()?.let { seg ->
                                send(TutorTurnEvent.SpeechSegment(index = nextSegmentIndex++, text = seg))
                            }
                        } else {
                            listOf(
                                "correction" to parsedReply.correction,
                                "roast" to parsedReply.roast,
                                "challenge" to parsedReply.nextChallenge,
                            ).filter { it.second.isNotBlank() }.forEach { (key, text) ->
                                send(
                                    TutorTurnEvent.SpeechSegment(
                                        index = nextSegmentIndex++,
                                        text = text,
                                        sectionLabel = key,
                                    ),
                                )
                            }
                        }
                        send(TutorTurnEvent.Completed(parsedReply))
                        return@execute
                    }

                    val channel = response.bodyAsChannel()
                    while (!channel.isClosedForRead) {
                        val line = channel.readUTF8Line() ?: break
                        val trimmed = line.trim()
                        if (trimmed.isEmpty() || !trimmed.startsWith("data:")) continue
                        val payload = trimmed.removePrefix("data:").trim()
                        if (payload == "[DONE]") break

                        val delta = extractDeltaFromSsePayload(payload) ?: continue
                        if (delta.isEmpty()) continue

                        emittedAnyChunk = true
                        accumulated.append(delta)

                        val preview = if (responseMode == ResponseMode.TUTOR) {
                            sectionParser.previewReply()
                        } else {
                            val soFar = accumulated.toString()
                            TutorReply(
                                correction = "",
                                roast = "",
                                nextChallenge = "",
                                spokenText = soFar,
                                xpAwarded = 0,
                                isPlaceholder = false,
                            )
                        }
                        send(TutorTurnEvent.Partial(rawText = accumulated.toString(), previewReply = preview))

                        if (responseMode == ResponseMode.DYNAMIC) {
                            sentenceSplitter.append(delta).forEach { seg ->
                                send(TutorTurnEvent.SpeechSegment(index = nextSegmentIndex++, text = seg))
                            }
                        } else {
                            sectionParser.append(delta).forEach { section ->
                                send(
                                    TutorTurnEvent.SpeechSegment(
                                        index = nextSegmentIndex++,
                                        text = section.text,
                                        sectionLabel = section.key,
                                    ),
                                )
                            }
                        }
                    }

                    // Flush remaining text once stream ends.
                    val fullRaw = accumulated.toString().trim()
                    if (fullRaw.isEmpty()) {
                        throw ChatProxyException(status, "Stream de IA encerrado sem texto.")
                    }

                    if (responseMode == ResponseMode.DYNAMIC) {
                        sentenceSplitter.flush()?.let { seg ->
                            send(TutorTurnEvent.SpeechSegment(index = nextSegmentIndex++, text = seg))
                        }
                    } else {
                        sectionParser.flush().forEach { section ->
                            send(
                                TutorTurnEvent.SpeechSegment(
                                    index = nextSegmentIndex++,
                                    text = section.text,
                                    sectionLabel = section.key,
                                ),
                            )
                        }
                    }

                    val completed = parseTutorReply(
                        rawContent = fullRaw,
                        userText = userText,
                        activeSituation = activeSituation,
                        hasGrammarContext = grammarContext != null,
                        responseMode = responseMode,
                    )
                    send(TutorTurnEvent.Completed(completed))
                }
            }
        } catch (ce: CancellationException) {
            throw ce
        } catch (auth: SupabaseSessionRequiredException) {
            throw auth
        } catch (err: Exception) {
            if (emittedAnyChunk) {
                throw err
            }
            Log.w(TAG, "Streaming failed before first chunk (${err::class.simpleName}: ${err.message}); retrying JSON fallback.")
            val fallbackRaw = requestNonStreamingCompletion(
                token = token,
                messages = requestBody.messages,
                temperature = requestBody.temperature,
                maxTokens = requestBody.maxTokens,
                responseMode = responseMode,
            )
            val reply = parseTutorReply(
                rawContent = fallbackRaw,
                userText = userText,
                activeSituation = activeSituation,
                hasGrammarContext = grammarContext != null,
                responseMode = responseMode,
            )
            if (reply.spokenText.isNotBlank()) {
                send(TutorTurnEvent.SpeechSegment(index = 0, text = reply.spokenText))
            }
            send(TutorTurnEvent.Completed(reply))
        }
    }

    override suspend fun generateFlashcards(
        topic: String,
        count: Int,
        targetLanguageCode: String,
        nativeLanguageCode: String,
        cefrLevel: CefrLevel,
    ): List<GeneratedCardDraft> {
        if (!isEndpointConfigured(endpointUrl)) {
            return fallbackRepository.generateFlashcards(topic, count, targetLanguageCode, nativeLanguageCode, cefrLevel)
        }
        val token = accessTokenProvider()
            ?: return fallbackRepository.generateFlashcards(topic, count, targetLanguageCode, nativeLanguageCode, cefrLevel)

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

        return try {
            val raw = requestNonStreamingCompletion(
                token = token,
                messages = listOf(
                    ChatMessage(role = "system", content = systemPrompt),
                    ChatMessage(role = "user", content = "Topic: $safeTopic"),
                ),
                temperature = 0.6,
                maxTokens = 700,
                responseMode = ResponseMode.DYNAMIC,
            )
            parseFlashcardDrafts(raw, safeCount).ifEmpty {
                fallbackRepository.generateFlashcards(topic, count, targetLanguageCode, nativeLanguageCode, cefrLevel)
            }
        } catch (ce: CancellationException) {
            throw ce
        } catch (auth: SupabaseSessionRequiredException) {
            throw auth
        } catch (ex: Exception) {
            Log.w(TAG, "Flashcard generation failed; using offline samples", ex)
            fallbackRepository.generateFlashcards(topic, count, targetLanguageCode, nativeLanguageCode, cefrLevel)
        }
    }

    override suspend fun generateLessonPrompt(
        lessonTitle: String,
        targetLanguageCode: String,
        cefrLevel: CefrLevel,
        roastIntensity: RoastIntensity,
    ): String {
        if (!isEndpointConfigured(endpointUrl)) {
            return fallbackRepository.generateLessonPrompt(lessonTitle, targetLanguageCode, cefrLevel, roastIntensity)
        }
        val token = accessTokenProvider()
            ?: return fallbackRepository.generateLessonPrompt(lessonTitle, targetLanguageCode, cefrLevel, roastIntensity)

        val targetLang = SupportedLanguages.byCode(targetLanguageCode)
        val systemPrompt = """
            You are Chispa, a ${roastIntensity.title.lowercase()} language tutor.
            Write ONE concise warm-up speaking prompt (1-2 sentences, plain text, no tags) for a learner
            practicing ${targetLang.name} (${targetLang.code}) at CEFR ${cefrLevel.code}.
        """.trimIndent()

        return try {
            requestNonStreamingCompletion(
                token = token,
                messages = listOf(
                    ChatMessage(role = "system", content = systemPrompt),
                    ChatMessage(role = "user", content = "Lesson title: $lessonTitle"),
                ),
                temperature = 0.8,
                maxTokens = 140,
                responseMode = ResponseMode.DYNAMIC,
            ).trim().ifEmpty {
                fallbackRepository.generateLessonPrompt(lessonTitle, targetLanguageCode, cefrLevel, roastIntensity)
            }
        } catch (ce: CancellationException) {
            throw ce
        } catch (auth: SupabaseSessionRequiredException) {
            throw auth
        } catch (_: Exception) {
            fallbackRepository.generateLessonPrompt(lessonTitle, targetLanguageCode, cefrLevel, roastIntensity)
        }
    }

    private fun requireAccessToken(): String =
        accessTokenProvider()?.takeIf { it.isNotBlank() }
            ?: throw SupabaseSessionRequiredException()

    private suspend fun requestNonStreamingCompletion(
        token: String,
        messages: List<ChatMessage>,
        temperature: Double,
        maxTokens: Int,
        responseMode: ResponseMode,
    ): String = withContext(Dispatchers.IO) {
        val response = httpClient.post(endpointUrl.trim()) {
            header(HttpHeaders.Authorization, "Bearer $token")
            contentType(ContentType.Application.Json)
            setBody(
                ProxyChatRequest(
                    messages = messages,
                    temperature = temperature,
                    maxTokens = maxTokens,
                    stream = false,
                    responseMode = responseMode.wireValue,
                ),
            )
        }
        val status = response.status.value
        val bodyText = response.bodyAsText()
        if (status == 401) {
            throw SupabaseSessionRequiredException(
                extractServerError(bodyText) ?: "Entre na sua conta para usar a IA.",
            )
        }
        if (!response.status.isSuccess()) {
            throw ChatProxyException(
                statusCode = status,
                message = extractServerError(bodyText) ?: "Proxy de IA retornou HTTP $status.",
            )
        }
        extractContentFromJson(bodyText)
            ?: throw ChatProxyException(statusCode = status, message = "Resposta vazia do proxy de IA.")
    }

    override fun close() {
        if (ownsHttpClient) {
            httpClient.close()
        }
    }

    companion object {
        private const val TAG = "QwenTutorAiRepository"
        private const val MAX_MEMORIES_IN_PROMPT = 4
        private const val DYNAMIC_MAX_TOKENS = 200
        private const val TUTOR_MAX_TOKENS = 260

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

        fun isEndpointConfigured(rawUrl: String = BuildConfig.CHISPA_CHAT_URL): Boolean {
            val trimmed = rawUrl.trim()
            return (trimmed.startsWith("http://") || trimmed.startsWith("https://")) &&
                !trimmed.contains("DEFAULT_VALUE", ignoreCase = true)
        }

        fun formatAiError(error: Throwable): String = when (error) {
            is SupabaseSessionRequiredException ->
                error.message ?: "Entre na sua conta em Settings para usar a IA."
            is ChatProxyException ->
                if (error.statusCode != null) "Erro da IA (HTTP ${error.statusCode}): ${error.message}"
                else "Erro da IA: ${error.message}"
            else -> {
                val detail = error.message?.takeIf { it.isNotBlank() } ?: error::class.simpleName.orEmpty()
                "Não foi possível conectar à IA ($detail)."
            }
        }

        private fun temperatureFor(intensity: RoastIntensity): Double = when (intensity) {
            RoastIntensity.PLAYFUL -> 0.75
            RoastIntensity.SPICY -> 0.85
            RoastIntensity.SURGICAL -> 0.65
        }

        private fun maxTokensFor(mode: ResponseMode): Int = when (mode) {
            ResponseMode.DYNAMIC -> DYNAMIC_MAX_TOKENS
            ResponseMode.TUTOR -> TUTOR_MAX_TOKENS
        }

        private fun createDefaultHttpClient(): HttpClient = HttpClient(Android) {
            install(ContentNegotiation) {
                json(json)
            }
            install(HttpTimeout) {
                connectTimeoutMillis = 15_000L
                requestTimeoutMillis = 60_000L
                socketTimeoutMillis = 60_000L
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
            responseMode: ResponseMode = ResponseMode.DYNAMIC,
        ): String {
            val targetLang = SupportedLanguages.byCode(targetLanguageCode)
            val nativeLabel = SupportedLanguages.nativeName(nativeLanguageCode)
            val intensityGuidance = when (roastIntensity) {
                RoastIntensity.PLAYFUL -> "Playful, warm humor."
                RoastIntensity.SPICY -> "Spicy, witty banter (never personal insults)."
                RoastIntensity.SURGICAL -> "Surgical, crisp, direct coaching."
            }

            val contextLines = buildList {
                if (activeSituation != null) {
                    add("Roleplay: ${activeSituation.title} | Your role: ${activeSituation.role} | Goal: ${activeSituation.objective}")
                }
                if (grammarContext != null) {
                    add("Grammar focus: ${grammarContext.topicTitle} (${grammarContext.cefrLevel}) — ${grammarContext.summary}")
                }
                val recentMemories = memories.take(MAX_MEMORIES_IN_PROMPT)
                if (recentMemories.isNotEmpty()) {
                    add("Memories: " + recentMemories.joinToString("; ") { "[${it.category}] ${it.content}" })
                }
            }.joinToString("\n")

            val profileBlock = """
                Target: ${targetLang.name} (${targetLang.code}) | Native: $nativeLabel | Level: ${cefrLevel.code} | Roast: ${roastIntensity.title} ($intensityGuidance)
                $contextLines
            """.trimIndent()

            return when (responseMode) {
                ResponseMode.DYNAMIC -> """
                    You are Chispa, a fast, natural, voice-first language tutor.
                    $profileBlock
                    Rules:
                    - Reply in 2 to 3 short, conversational sentences ready to be spoken aloud.
                    - No tags, no bullet lists, no markdown.
                    - Correct mistakes only when helpful; keep the conversation flowing naturally in ${targetLang.name} (brief clarification in $nativeLabel only if needed).
                """.trimIndent()

                ResponseMode.TUTOR -> """
                    You are Chispa, a witty, Oddi-style voice-first language tutor.
                    $profileBlock
                    Rules:
                    - Keep EACH section to 1 or 2 short, punchy sentences ready for TTS.
                    - Use $nativeLabel for quick clarifications and ${targetLang.name} for examples/drills (e.g. "Pronuncia X. Repete.").
                    - Respond using EXACTLY these 3 tags in order, no extra text:
                    [CORREÇÃO] Quick correction + natural phrasing.
                    [ROAST] Calibrated witty roast.
                    [DESAFIO] One immediate speaking prompt.
                """.trimIndent()
            }
        }

        internal fun parseTutorReply(
            rawContent: String,
            userText: String,
            activeSituation: StudySituation?,
            hasGrammarContext: Boolean = false,
            responseMode: ResponseMode = ResponseMode.DYNAMIC,
        ): TutorReply {
            val cleaned = rawContent.trim()
            val wordCount = userText.trim().split(Regex("\\s+")).count { it.isNotBlank() }
            val xp = (12 + (wordCount.coerceAtMost(24) / 2) + if (activeSituation != null || hasGrammarContext) 5 else 0)

            if (responseMode == ResponseMode.DYNAMIC) {
                return TutorReply(
                    correction = "",
                    roast = "",
                    nextChallenge = "",
                    spokenText = cleaned,
                    xpAwarded = xp,
                    isPlaceholder = false,
                    memorySuggestion = null,
                )
            }

            val extractedCorrection = SECTION_CORRECTION_REGEX.find(cleaned)?.groupValues?.getOrNull(1)?.trim().orEmpty()
            val extractedRoast = SECTION_ROAST_REGEX.find(cleaned)?.groupValues?.getOrNull(1)?.trim().orEmpty()
            val extractedChallenge = SECTION_CHALLENGE_REGEX.find(cleaned)?.groupValues?.getOrNull(1)?.trim().orEmpty()

            val hasStructuredTags = extractedCorrection.isNotEmpty() ||
                extractedRoast.isNotEmpty() ||
                extractedChallenge.isNotEmpty()

            val correction = if (hasStructuredTags) {
                extractedCorrection.ifEmpty { "Solid attempt — keep focusing on natural rhythm." }
            } else {
                cleaned
            }
            val roast = extractedRoast
            val nextChallenge = extractedChallenge

            val spokenText = listOf(correction, roast, nextChallenge)
                .filter { it.isNotBlank() }
                .joinToString(separator = " ")
                .ifBlank { cleaned }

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

        private fun extractServerError(bodyText: String): String? = try {
            val obj = json.parseToJsonElement(bodyText).jsonObject
            obj["error"]?.jsonPrimitive?.content?.takeIf { it.isNotBlank() }
                ?: obj["message"]?.jsonPrimitive?.content?.takeIf { it.isNotBlank() }
        } catch (_: Exception) {
            null
        }

        private fun extractContentFromJson(bodyText: String): String? = try {
            val obj = json.parseToJsonElement(bodyText).jsonObject
            obj["reply"]?.jsonPrimitive?.content?.takeIf { it.isNotBlank() }
                ?: obj["content"]?.jsonPrimitive?.content?.takeIf { it.isNotBlank() }
                ?: obj["text"]?.jsonPrimitive?.content?.takeIf { it.isNotBlank() }
                ?: obj["choices"]?.jsonArray?.firstOrNull()?.jsonObject
                    ?.get("message")?.jsonObject
                    ?.get("content")?.jsonPrimitive?.content?.trim()
        } catch (_: Exception) {
            null
        }

        private fun extractDeltaFromSsePayload(payload: String): String? = try {
            val obj = json.parseToJsonElement(payload).jsonObject
            obj["choices"]?.jsonArray?.firstOrNull()?.jsonObject
                ?.get("delta")?.jsonObject
                ?.get("content")?.jsonPrimitive?.content
                ?: obj["delta"]?.jsonPrimitive?.content
                ?: obj["text"]?.jsonPrimitive?.content
                ?: obj["content"]?.jsonPrimitive?.content
        } catch (_: Exception) {
            null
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
private data class ProxyChatRequest(
    val messages: List<ChatMessage>,
    val temperature: Double,
    @SerialName("max_tokens") val maxTokens: Int,
    val stream: Boolean,
    val responseMode: String,
)

@Serializable
private data class ChatMessage(
    val role: String,
    val content: String,
)

@Serializable
private data class RemoteFlashcardDraft(
    val word: String = "",
    val definition: String = "",
    val translation: String = "",
    @SerialName("exampleSentence") val exampleSentence: String = "",
)
