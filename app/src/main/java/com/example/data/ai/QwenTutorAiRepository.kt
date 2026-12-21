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
import io.ktor.client.call.body
import io.ktor.client.engine.android.Android
import io.ktor.client.plugins.HttpTimeout
import io.ktor.client.plugins.contentnegotiation.ContentNegotiation
import io.ktor.client.request.accept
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
import kotlinx.coroutines.channels.ProducerScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.channelFlow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.withContext
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import java.io.Closeable

/**
 * Real AI tutor implementation backed by the authenticated web chat proxy.
 *
 * `QWEN_API_KEY` remains server-side; Android sends its Supabase session token to the proxy.
 *
 * Automatic fallback:
 * - When the proxy URL is not configured, requests use [fallbackRepository]
 *   ([LocalPlaceholderTutorAiRepository]).
 * - Auth errors ([SupabaseSessionRequiredException] / HTTP 401) always propagate immediately.
 * - For streaming turns, non-streaming JSON fallback only runs if zero text chunks were emitted.
 */
class ChatProxyException(
    val statusCode: Int,
    override val message: String,
) : Exception(message)

class QwenTutorAiRepository(
    private val chatEndpoint: String = BuildConfig.CHISPA_CHAT_URL,
    private val accessTokenProvider: suspend () -> String? = { null },
    private val fallbackRepository: TutorAiRepository = LocalPlaceholderTutorAiRepository(),
    private val httpClient: HttpClient = createDefaultHttpClient(),
    private val ownsHttpClient: Boolean = true,
) : TutorAiRepository, Closeable {

    override val isPlaceholderMode: Boolean
        get() = !isChatEndpointConfigured(chatEndpoint)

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
        if (!isChatEndpointConfigured(chatEndpoint)) {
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

        val rawContent = requestChatCompletion(
            messages = listOf(
                ChatMessage(role = "system", content = systemPrompt),
                ChatMessage(role = "user", content = userText.trim()),
            ),
            temperature = temperatureFor(roastIntensity),
            responseMode = responseMode,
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
                responseMode = responseMode,
            )
        }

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
        if (!isChatEndpointConfigured(chatEndpoint)) {
            val reply = fallbackRepository.replyToMessage(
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
            sendSegmentsForReply(reply)
            send(TutorTurnEvent.Completed(reply))
            return@channelFlow
        }

        val accessToken = accessTokenProvider()?.takeIf(String::isNotBlank)
            ?: throw SupabaseSessionRequiredException()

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

        val messages = listOf(
            ChatMessage(role = "system", content = systemPrompt),
            ChatMessage(role = "user", content = userText.trim()),
        )
        val temperature = temperatureFor(roastIntensity)

        var emittedAnyChunk = false
        var segmentIndex = 0
        val accumulated = StringBuilder()
        val dynamicSplitter = if (responseMode == ResponseMode.DYNAMIC) DynamicSentenceSplitter() else null
        val tutorParser = if (responseMode == ResponseMode.TUTOR) TutorSectionStreamParser() else null

        try {
            val streamRequest = ProxyChatRequest(
                mode = "completion",
                messages = messages,
                temperature = temperature,
                stream = true,
                responseMode = responseMode.wireName,
            )

            var handledAsJson = false
            var jsonFallbackBody: ProxyChatResponse? = null

            httpClient.preparePost(chatEndpoint) {
                header(HttpHeaders.Authorization, "Bearer $accessToken")
                accept(ContentType.Text.EventStream)
                contentType(ContentType.Application.Json)
                setBody(streamRequest)
            }.execute { response ->
                if (response.status.value == 401) {
                    throw SupabaseSessionRequiredException()
                }
                if (!response.status.isSuccess()) {
                    val errorBody = runCatching { response.bodyAsText() }.getOrDefault("").take(200)
                    val detail = extractProxyError(errorBody)
                    throw ChatProxyException(
                        statusCode = response.status.value,
                        message = detail ?: "HTTP ${response.status.value}",
                    )
                }

                val responseContentType = response.contentType()
                val isSse = responseContentType != null &&
                    responseContentType.contentType.equals("text", ignoreCase = true) &&
                    responseContentType.contentSubtype.equals("event-stream", ignoreCase = true)
                if (!isSse) {
                    handledAsJson = true
                    jsonFallbackBody = response.body<ProxyChatResponse>()
                    return@execute
                }

                val channel = response.bodyAsChannel()
                while (true) {
                    val line = channel.readUTF8Line() ?: break
                    val trimmed = line.trim()
                    if (!trimmed.startsWith("data:")) continue
                    val payload = trimmed.removePrefix("data:").trim()
                    if (payload.isEmpty()) continue
                    if (payload == "[DONE]") break

                    val delta = extractSseDeltaContent(payload) ?: continue
                    if (delta.isEmpty()) continue

                    emittedAnyChunk = true
                    accumulated.append(delta)

                    if (responseMode == ResponseMode.DYNAMIC) {
                        val completedSegments = dynamicSplitter!!.append(delta)
                        val liveText = accumulated.toString().trim()
                        send(
                            TutorTurnEvent.PartialText(
                                previewText = liveText,
                                partialReply = TutorReply(
                                    correction = "",
                                    roast = "",
                                    nextChallenge = "",
                                    spokenText = liveText,
                                    xpAwarded = 0,
                                    isPlaceholder = false,
                                    responseMode = ResponseMode.DYNAMIC,
                                ),
                            ),
                        )
                        completedSegments.forEach { seg ->
                            send(TutorTurnEvent.SpeechSegmentReady(index = segmentIndex++, text = seg))
                        }
                    } else {
                        val closedSections = tutorParser!!.append(delta)
                        val partialReply = tutorParser.buildPartialReply()
                        send(
                            TutorTurnEvent.PartialText(
                                previewText = partialReply.spokenText,
                                partialReply = partialReply,
                            ),
                        )
                        closedSections.forEach { seg ->
                            send(TutorTurnEvent.SpeechSegmentReady(index = segmentIndex++, text = seg))
                        }
                    }
                }
            }

            if (handledAsJson) {
                val raw = jsonFallbackBody?.completion?.trim().orEmpty()
                if (raw.isEmpty()) {
                    throw IllegalStateException("Chat proxy returned an empty JSON completion.")
                }
                val reply = parseTutorReply(
                    rawContent = raw,
                    userText = userText,
                    activeSituation = activeSituation,
                    hasGrammarContext = grammarContext != null,
                    responseMode = responseMode,
                )
                sendSegmentsForReply(reply)
                send(TutorTurnEvent.Completed(reply))
                return@channelFlow
            }

            val finalRaw = accumulated.toString().trim()
            if (finalRaw.isEmpty()) {
                throw IllegalStateException("Chat stream ended without content.")
            }

            val tailSegments = if (responseMode == ResponseMode.DYNAMIC) {
                dynamicSplitter!!.flush()
            } else {
                tutorParser!!.flushRemaining()
            }
            tailSegments.forEach { seg ->
                send(TutorTurnEvent.SpeechSegmentReady(index = segmentIndex++, text = seg))
            }

            val finalReply = parseTutorReply(
                rawContent = finalRaw,
                userText = userText,
                activeSituation = activeSituation,
                hasGrammarContext = grammarContext != null,
                responseMode = responseMode,
            )
            send(TutorTurnEvent.Completed(finalReply))
        } catch (error: SupabaseSessionRequiredException) {
            throw error
        } catch (ce: CancellationException) {
            throw ce
        } catch (ex: Exception) {
            if (emittedAnyChunk) {
                Log.w(TAG, "Chat stream interrupted after partial output (${ex::class.simpleName}: ${ex.message}).")
                send(TutorTurnEvent.Failed(ex))
            } else {
                Log.w(TAG, "Chat stream failed before first chunk (${ex::class.simpleName}: ${ex.message}); trying single JSON fallback.")
                val rawFallback = requestChatCompletion(
                    messages = messages,
                    temperature = temperature,
                    responseMode = responseMode,
                )
                if (!rawFallback.isNullOrBlank()) {
                    val reply = parseTutorReply(
                        rawContent = rawFallback,
                        userText = userText,
                        activeSituation = activeSituation,
                        hasGrammarContext = grammarContext != null,
                        responseMode = responseMode,
                    )
                    sendSegmentsForReply(reply)
                    send(TutorTurnEvent.Completed(reply))
                } else {
                    send(TutorTurnEvent.Failed(ex))
                }
            }
        }
    }.flowOn(Dispatchers.IO)

    private suspend fun ProducerScope<TutorTurnEvent>.sendSegmentsForReply(
        reply: TutorReply,
    ) {
        val segments = if (reply.responseMode == ResponseMode.TUTOR) {
            listOf(reply.correction, reply.roast, reply.nextChallenge).filter { it.isNotBlank() }
        } else {
            val splitter = DynamicSentenceSplitter()
            val emitted = splitter.append(reply.spokenText) + splitter.flush()
            emitted.ifEmpty { listOf(reply.spokenText).filter { it.isNotBlank() } }
        }
        segments.forEachIndexed { idx, seg ->
            send(TutorTurnEvent.SpeechSegmentReady(index = idx, text = seg))
        }
    }

    override suspend fun generateFlashcards(
        topic: String,
        count: Int,
        targetLanguageCode: String,
        nativeLanguageCode: String,
        cefrLevel: CefrLevel,
    ): List<GeneratedCardDraft> {
        if (!isChatEndpointConfigured(chatEndpoint)) {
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
            responseMode = null,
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
        if (!isChatEndpointConfigured(chatEndpoint)) {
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
            responseMode = null,
        )

        return rawContent?.trim()?.takeIf { it.isNotEmpty() }
            ?: fallbackRepository.generateLessonPrompt(
                lessonTitle = lessonTitle,
                targetLanguageCode = targetLanguageCode,
                cefrLevel = cefrLevel,
                roastIntensity = roastIntensity,
            )
    }

    private suspend fun requestChatCompletion(
        messages: List<ChatMessage>,
        temperature: Double,
        responseMode: ResponseMode?,
    ): String? = withContext(Dispatchers.IO) {
        try {
            val accessToken = accessTokenProvider()?.takeIf(String::isNotBlank)
                ?: throw SupabaseSessionRequiredException()
            val requestBody = ProxyChatRequest(
                mode = "completion",
                messages = messages,
                temperature = temperature,
                stream = null,
                responseMode = responseMode?.wireName,
            )
            val response = httpClient.post(chatEndpoint) {
                header(HttpHeaders.Authorization, "Bearer $accessToken")
                contentType(ContentType.Application.Json)
                setBody(requestBody)
            }

            if (response.status.value == 401) {
                throw SupabaseSessionRequiredException()
            }
            if (!response.status.isSuccess()) {
                val errorBody = runCatching { response.bodyAsText() }.getOrDefault("").take(200)
                Log.w(TAG, "Chat proxy returned HTTP ${response.status.value}: ${extractProxyError(errorBody) ?: "no body"}")
                return@withContext null
            }

            val parsed: ProxyChatResponse = response.body()
            parsed.completion.trim().takeIf { it.isNotEmpty() }
                ?: run {
                    Log.w(TAG, "Chat proxy returned an empty completion.")
                    null
                }
        } catch (error: SupabaseSessionRequiredException) {
            throw error
        } catch (ce: CancellationException) {
            throw ce
        } catch (ex: Exception) {
            Log.w(TAG, "Chat proxy request failed (${ex::class.simpleName}: ${ex.message}).")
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

        const val MAX_MEMORIES_IN_PROMPT = 4

        private val json = Json {
            ignoreUnknownKeys = true
            isLenient = true
            encodeDefaults = false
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

        fun isChatEndpointConfigured(rawUrl: String = BuildConfig.CHISPA_CHAT_URL): Boolean {
            val trimmed = rawUrl.trim()
            return (trimmed.startsWith("https://") || trimmed.startsWith("http://")) &&
                !trimmed.contains("DEFAULT_VALUE")
        }

        private fun temperatureFor(roastIntensity: RoastIntensity): Double = when (roastIntensity) {
            RoastIntensity.PLAYFUL -> 0.75
            RoastIntensity.SPICY -> 0.85
            RoastIntensity.SURGICAL -> 0.65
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

        internal fun extractProxyError(rawBody: String): String? {
            if (rawBody.isBlank()) return null
            return try {
                val root = json.parseToJsonElement(rawBody).jsonObject
                root["error"]?.jsonPrimitive?.contentOrNull?.trim()?.takeIf { it.isNotEmpty() }
            } catch (_: Exception) {
                null
            }
        }

        internal fun extractSseDeltaContent(payload: String): String? {
            return try {
                val root = json.parseToJsonElement(payload).jsonObject
                val choices = root["choices"] as? JsonArray ?: return null
                val first = choices.firstOrNull() as? JsonObject ?: return null
                val delta = first["delta"] as? JsonObject
                val fromDelta = delta?.get("content")?.jsonPrimitive?.contentOrNull
                if (fromDelta != null) return fromDelta
                val message = first["message"] as? JsonObject
                message?.get("content")?.jsonPrimitive?.contentOrNull
            } catch (_: Exception) {
                null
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
                RoastIntensity.PLAYFUL -> "Playful: warm humor, gentle nudges."
                RoastIntensity.SPICY -> "Spicy: witty banter, crisp honesty (never personal insults)."
                RoastIntensity.SURGICAL -> "Surgical: sharp, direct precision coaching."
            }

            val situationLine = if (activeSituation != null) {
                "Roleplay: ${activeSituation.title} — ${activeSituation.scenario} (Your role: ${activeSituation.role}; goal: ${activeSituation.objective})."
            } else null

            val grammarLine = if (grammarContext != null) {
                "Grammar focus: ${grammarContext.topicTitle} (${grammarContext.cefrLevel}), score ${grammarContext.score}/${grammarContext.totalQuestions}. Rule: ${grammarContext.summary}."
            } else null

            val recentMemories = memories.take(MAX_MEMORIES_IN_PROMPT)
            val memoriesBlock = if (recentMemories.isNotEmpty()) {
                "Memories:\n" + recentMemories.joinToString("\n") { "- [${it.category}] ${it.content}" }
            } else null

            val contextLines = listOfNotNull(situationLine, grammarLine, memoriesBlock)
                .joinToString("\n")

            if (responseMode == ResponseMode.DYNAMIC) {
                return buildString {
                    appendLine("You are Chispa, a sharp, natural voice-first language tutor.")
                    appendLine("Learner: ${targetLang.name} (${targetLang.code}), CEFR ${cefrLevel.code}, native $nativeLabel ($nativeLanguageCode).")
                    appendLine("Tone: ${roastIntensity.title} — $intensityGuidance")
                    if (contextLines.isNotBlank()) appendLine(contextLines)
                    appendLine("Rules:")
                    appendLine("- Reply naturally in 2-3 short spoken sentences, ready for TTS.")
                    appendLine("- Correct only when genuinely useful; keep the conversation flowing.")
                    appendLine("- Use ${targetLang.name} mainly; use $nativeLabel only for brief clarifications.")
                    append("- Do NOT use [CORREÇÃO], [ROAST], or [DESAFIO] tags or bullet lists.")
                }.trim()
            }

            return buildString {
                appendLine("You are Chispa (Oddi-style), a witty, direct voice-first language tutor.")
                appendLine("Learner: ${targetLang.name} (${targetLang.code}), CEFR ${cefrLevel.code}, native $nativeLabel ($nativeLanguageCode).")
                appendLine("Roast: ${roastIntensity.title} — $intensityGuidance")
                if (contextLines.isNotBlank()) appendLine(contextLines)
                appendLine("Rules:")
                appendLine("- Short, punchy sentences ideal for TTS (max 1-2 short sentences per section).")
                appendLine("- Include a direct speaking cue when useful (e.g. \"Pronuncia X. Repete.\").")
                appendLine("- Use $nativeLabel for quick grammar notes; keep examples/challenges in ${targetLang.name}.")
                appendLine("- Respond ONLY with these 3 tags in order, no extra text:")
                appendLine("[CORREÇÃO] Brief fix + one natural rewrite.")
                appendLine("[ROAST] One witty, calibrated line.")
                append("[DESAFIO] One immediate speaking prompt.")
            }.trim()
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
            val xp = 12 + (wordCount.coerceAtMost(24) / 2) + if (activeSituation != null || hasGrammarContext) 5 else 0

            if (responseMode == ResponseMode.DYNAMIC) {
                return TutorReply(
                    correction = "",
                    roast = "",
                    nextChallenge = "",
                    spokenText = cleaned,
                    xpAwarded = xp,
                    isPlaceholder = false,
                    memorySuggestion = null,
                    responseMode = ResponseMode.DYNAMIC,
                )
            }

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

            return TutorReply(
                correction = correction,
                roast = roast,
                nextChallenge = nextChallenge,
                spokenText = spokenText,
                xpAwarded = xp,
                isPlaceholder = false,
                memorySuggestion = null,
                responseMode = if (hasStructuredTags) ResponseMode.TUTOR else ResponseMode.DYNAMIC,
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

/**
 * Splits freeform streaming text into natural sentence/clause segments for progressive TTS.
 */
internal class DynamicSentenceSplitter(
    private val minChars: Int = 24,
    private val softMaxChars: Int = 160,
) {
    private val buffer = StringBuilder()

    fun append(chunk: String): List<String> {
        if (chunk.isEmpty()) return emptyList()
        buffer.append(chunk)
        val ready = mutableListOf<String>()

        while (true) {
            val cut = findSplitIndex(buffer)
            if (cut <= 0) break
            val segment = buffer.substring(0, cut).trim()
            buffer.delete(0, cut)
            if (segment.isNotEmpty()) {
                ready.add(segment)
            }
        }
        return ready
    }

    fun flush(): List<String> {
        val tail = buffer.toString().trim()
        buffer.clear()
        return if (tail.isNotEmpty()) listOf(tail) else emptyList()
    }

    private fun findSplitIndex(text: CharSequence): Int {
        val len = text.length
        for (i in 0 until len) {
            val c = text[i]
            if (c == '\n') {
                val segmentLen = i
                if (segmentLen >= 1) return i + 1
            }
            if ((c == '.' || c == '!' || c == '?') && i + 1 >= minChars) {
                val hasBoundaryAfter = i + 1 < len && (text[i + 1].isWhitespace() || text[i + 1] == '"' || text[i + 1] == ')')
                if (hasBoundaryAfter && !isAbbreviationOrDecimal(text, i)) {
                    return i + 1
                }
            }
        }
        if (len >= softMaxChars) {
            for (i in (softMaxChars - 1) downTo minChars) {
                val c = text[i]
                if ((c == ',' || c == ';' || c == ':') && i + 1 < len && text[i + 1].isWhitespace()) {
                    return i + 1
                }
            }
            for (i in (softMaxChars - 1) downTo minChars) {
                if (text[i].isWhitespace()) return i + 1
            }
        }
        return -1
    }

    private fun isAbbreviationOrDecimal(text: CharSequence, dotIndex: Int): Boolean {
        if (text[dotIndex] != '.') return false
        if (dotIndex > 0 && dotIndex + 1 < text.length &&
            text[dotIndex - 1].isDigit() && text[dotIndex + 1].isDigit()
        ) {
            return true
        }
        var start = dotIndex
        while (start > 0 && (text[start - 1].isLetter() || text[start - 1] == '.')) {
            start--
        }
        val token = text.subSequence(start, dotIndex + 1).toString().lowercase()
        return token in ABBREVIATIONS
    }

    companion object {
        private val ABBREVIATIONS = setOf(
            "mr.", "mrs.", "ms.", "dr.", "prof.", "sr.", "sra.", "st.", "etc.", "e.g.", "i.e.", "vs.",
        )
    }
}

/**
 * Incrementally parses [CORREÇÃO] / [ROAST] / [DESAFIO] tags from a streaming Tutor response.
 * Emits each section text the moment the following tag opens.
 */
internal class TutorSectionStreamParser {
    private enum class Section { NONE, CORRECTION, ROAST, CHALLENGE }

    private val raw = StringBuilder()
    private val emittedSections = mutableSetOf<Section>()
    private var lastParsed: Map<Section, String> = emptyMap()
    private var lastOrder: List<Section> = emptyList()
    private var lastClosedOrder: List<Section> = emptyList()

    fun append(chunk: String): List<String> {
        if (chunk.isEmpty()) return emptyList()
        raw.append(chunk)
        reparse()
        val newlyClosed = mutableListOf<String>()
        for (section in lastClosedOrder) {
            if (section == Section.NONE || section in emittedSections) continue
            val content = lastParsed[section]?.trim().orEmpty()
            if (content.isNotEmpty()) {
                emittedSections.add(section)
                newlyClosed.add(content)
            }
        }
        return newlyClosed
    }

    fun buildPartialReply(): TutorReply {
        val correction = lastParsed[Section.CORRECTION].orEmpty()
        val roast = lastParsed[Section.ROAST].orEmpty()
        val challenge = lastParsed[Section.CHALLENGE].orEmpty()
        val fallback = if (correction.isBlank() && roast.isBlank() && challenge.isBlank()) {
            stripTrailingPartialTag(raw.toString()).trim()
        } else {
            ""
        }
        val spoken = listOf(correction, roast, challenge)
            .filter { it.isNotBlank() }
            .joinToString(" ")
            .ifBlank { fallback }

        return TutorReply(
            correction = correction.ifBlank { fallback },
            roast = roast,
            nextChallenge = challenge,
            spokenText = spoken,
            xpAwarded = 0,
            isPlaceholder = false,
            responseMode = if (lastOrder.isNotEmpty()) ResponseMode.TUTOR else ResponseMode.DYNAMIC,
        )
    }

    fun flushRemaining(): List<String> {
        reparse()
        val remaining = mutableListOf<String>()
        if (lastOrder.isEmpty()) {
            val all = raw.toString().trim()
            if (all.isNotEmpty()) remaining.add(all)
            return remaining
        }
        for (section in lastOrder) {
            if (section == Section.NONE || section in emittedSections) continue
            val content = lastParsed[section]?.trim().orEmpty()
            if (content.isNotEmpty()) {
                emittedSections.add(section)
                remaining.add(content)
            }
        }
        return remaining
    }

    private fun reparse() {
        val full = raw.toString()
        val matches = TAG_REGEX.findAll(full).toList()
        if (matches.isEmpty()) {
            lastParsed = emptyMap()
            lastOrder = emptyList()
            lastClosedOrder = emptyList()
            return
        }

        val sections = linkedMapOf<Section, String>()
        val closed = mutableListOf<Section>()
        for (i in matches.indices) {
            val match = matches[i]
            val section = sectionForTag(match.groupValues[1])
            val contentStart = match.range.last + 1
            val contentEnd = if (i + 1 < matches.size) matches[i + 1].range.first else full.length
            val rawSlice = full.substring(contentStart, contentEnd)
            val cleaned = if (i + 1 < matches.size) {
                rawSlice.trim()
            } else {
                stripTrailingPartialTag(rawSlice).trim()
            }
            sections[section] = cleaned
            if (i + 1 < matches.size) {
                closed.add(section)
            }
        }
        lastParsed = sections
        lastOrder = sections.keys.toList()
        lastClosedOrder = closed
    }

    private fun sectionForTag(tag: String): Section = when (tag.uppercase()) {
        "CORREÇÃO", "CORRECAO", "CORRECTION" -> Section.CORRECTION
        "ROAST" -> Section.ROAST
        "DESAFIO", "CHALLENGE" -> Section.CHALLENGE
        else -> Section.NONE
    }

    private fun stripTrailingPartialTag(value: String): String {
        val idx = value.lastIndexOf('[')
        if (idx == -1) return value
        val tail = value.substring(idx)
        return if (!tail.contains(']') && tail.length <= 14 && POSSIBLE_TAG_PREFIXES.any { it.startsWith(tail.uppercase()) }) {
            value.substring(0, idx)
        } else {
            value
        }
    }

    companion object {
        private val TAG_REGEX = Regex(
            pattern = """\[(CORRE(?:ÇÃO|CAO|CTION)|ROAST|DESAFIO|CHALLENGE)]\s*:?""",
            options = setOf(RegexOption.IGNORE_CASE),
        )
        private val POSSIBLE_TAG_PREFIXES = listOf(
            "[CORREÇÃO]",
            "[CORRECAO]",
            "[CORRECTION]",
            "[ROAST]",
            "[DESAFIO]",
            "[CHALLENGE]",
        )
    }
}

@Serializable
private data class ProxyChatRequest(
    val mode: String,
    val messages: List<ChatMessage>,
    val temperature: Double,
    val stream: Boolean? = null,
    val responseMode: String? = null,
)

@Serializable
private data class ChatMessage(
    val role: String,
    val content: String,
)

@Serializable
private data class ProxyChatResponse(
    val completion: String = "",
)

@Serializable
private data class RemoteFlashcardDraft(
    val word: String = "",
    val definition: String = "",
    val translation: String = "",
    @SerialName("exampleSentence") val exampleSentence: String = "",
)

