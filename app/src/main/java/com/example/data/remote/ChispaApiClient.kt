package com.example.data.remote

import com.example.BuildConfig
import com.example.data.model.ActiveGrammarVoiceContext
import com.example.data.model.AdminFilterConfig
import com.example.data.model.FlameMood
import com.example.data.model.GeneratedCardDraft
import com.example.data.model.GlobalTutorPersonality
import com.example.data.model.JsonReplyStreamExtractor
import com.example.data.model.RoastIntensity
import com.example.data.model.ReaderSegmentTranslation
import com.example.data.model.ReaderWordAlignment
import com.example.data.model.SentenceStreamSplitter
import com.example.data.model.StudySituation
import com.example.data.model.SwearModeLevel
import com.example.data.model.TutorReply
import com.example.data.model.TutorReplyStreamExtractor
import com.example.data.model.TutorSituationType
import com.example.data.model.TutorSpeechSection
import com.example.data.reader.ReaderTranslationValidator
import com.example.data.reader.ReaderWordEngine
import com.example.data.reader.TranslationCompletion
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicInteger
import kotlin.math.min

@Serializable
data class ChatHistoryTurn(
    val role: String,
    val content: String,
)

@Serializable
data class MemoryNote(
    val category: String,
    val content: String,
)

data class TutorRequestPayload(
    val userText: String,
    val targetLanguageCode: String,
    val targetLanguageName: String,
    val nativeLanguageCode: String,
    val nativeLanguageName: String,
    val explanationLanguageCode: String = nativeLanguageCode,
    val explanationLanguageName: String = nativeLanguageName,
    val spokenInputLanguageCode: String = "",
    val spokenInputLanguageName: String = "",
    val cefrLevel: String,
    val roastIntensity: RoastIntensity,
    val heavySwearModeEnabled: Boolean = false,
    val heavySwearLevel: SwearModeLevel = SwearModeLevel.SUPER_HEAVY,
    val conversationMode: Boolean = false,
    val isNudge: Boolean = false,
    val recentHistory: List<ChatHistoryTurn> = emptyList(),
    val activeSituation: StudySituation? = null,
    val grammarContext: ActiveGrammarVoiceContext? = null,
    val memories: List<MemoryNote> = emptyList(),
    val savedExpressions: List<String> = emptyList(),
    val globalPersonality: GlobalTutorPersonality = GlobalTutorPersonality(),
    val adminFilterConfig: AdminFilterConfig = AdminFilterConfig(),
    val consecutiveMistakes: Int = 0,
    val recentlyUsedPersonalityItems: List<String> = emptyList(),
    val pendingRepeatPhrase: String = "",
    val repeatAttemptCount: Int = 0,
    val userMatchedRepeat: Boolean = false,
    val userMatchedTargetWord: Boolean = false,
    val matchedTargetWord: String = "",
    val justCompletedRepeatPhrase: String = "",
    val repeatLimitReached: Boolean = false,
    val failedRepeatPhrase: String = "",
    val fuelLevel: Float = 0.90f,

    val psychologicalIntensity: Float = 0f,
    val waterHits: Int = 0,
    val woodFeeds: Int = 0,
    val recentPropContext: String = "",
    val duoModeEnabled: Boolean = false,
    val duoPartnerVisible: Boolean = false,
    val duoPartnerFuelLevel: Float = 0.72f,
    val duoPartnerWoodFeeds: Int = 0,
    val duoPartnerWaterHits: Int = 0,
    val duoPrimaryName: String = com.example.data.model.DUO_PRIMARY_NAME,
    val duoPartnerName: String = com.example.data.model.DUO_PARTNER_NAME,
    val userName: String = "",
    val userGender: com.example.data.model.UserGender = com.example.data.model.UserGender.AUTO,
    val nextPlannedPhrase: String = "",
    val consecutiveWins: Int = 0,
)

data class FlashcardsGenerationResult(
    val cards: List<GeneratedCardDraft>,
    val isPlaceholder: Boolean,
)

class ChispaApiClient(
    private val httpClient: OkHttpClient = OkHttpClient.Builder()
        .connectionPool(okhttp3.ConnectionPool(4, 5, TimeUnit.MINUTES))
        .connectTimeout(10, TimeUnit.SECONDS)
        .readTimeout(25, TimeUnit.SECONDS)
        .writeTimeout(12, TimeUnit.SECONDS)
        .retryOnConnectionFailure(true)
        .build(),
) {
    private val translationHttpClient: OkHttpClient by lazy {
        httpClient.newBuilder()
            .readTimeout(90, TimeUnit.SECONDS)
            .build()
    }
    private val json = Json { ignoreUnknownKeys = true }
    private val jsonMediaType = "application/json; charset=utf-8".toMediaType()

    private val qwenBaseUrl = "https://api.uncensoredllm.ai/v1/chat/completions"
    private val qwenModelsUrl = "https://api.uncensoredllm.ai/v1/models"
    private val qwenModel = "qwen4-35b-a3b-uncensored"
    private val activeRequests = AtomicInteger(0)
    @Volatile
    private var lastRequestActivityMs = 0L
    private val keepAliveJobs = ConcurrentHashMap<String, Job>()
    private val warmupClient: OkHttpClient by lazy {
        httpClient.newBuilder()
            .connectTimeout(5, TimeUnit.SECONDS)
            .readTimeout(6, TimeUnit.SECONDS)
            .build()
    }

    companion object {
        const val DEFAULT_QWEN_KEEP_ALIVE_MS = 90_000L
        private const val MAX_PROMPT_MEMORIES = 6
        private const val MAX_PROMPT_EXPRESSIONS = 5
        private const val MAX_LIVE_PROMPT_MEMORIES = 4
        private const val MAX_LIVE_PROMPT_EXPRESSIONS = 3
        private val fillerWords = setOf("uh", "um", "er", "ah", "eh", "hmm", "tipo", "entao")

        /**
         * Fuzzy normalized comparison used to verify whether the learner repeated
         * the corrected target phrase (tolerant of punctuation, accents, and mild STT noise).
         */
        fun isRepeatAttemptMatched(userText: String, targetPhrase: String): Boolean {
            val normUser = normalizeForRepeatMatch(userText)
            val normTarget = normalizeForRepeatMatch(targetPhrase)
            if (normTarget.isEmpty() || normUser.isEmpty()) return false
            if (normUser == normTarget || normUser.contains(normTarget)) return true

            val compactUser = normUser.replace(" ", "")
            val compactTarget = normTarget.replace(" ", "")
            if (compactTarget.length >= 2 && compactUser.contains(compactTarget)) return true

            val targetTokens = normTarget.split(" ").filter { it.isNotEmpty() && it !in fillerWords }
            val userTokens = normUser.split(" ").filter { it.isNotEmpty() && it !in fillerWords }.toSet()
            if (targetTokens.isEmpty() || userTokens.isEmpty()) return false

            if (targetTokens.size == 1) {
                return userTokens.any { tokenMatchesLoosely(it, targetTokens[0]) }
            }

            val hits = targetTokens.count { targetTok ->
                userTokens.any { userTok -> tokenMatchesLoosely(userTok, targetTok) }
            }
            val ratio = hits.toDouble() / targetTokens.size.toDouble()
            return ratio >= 0.84 && hits >= 2
        }

        data class WordDiffToken(
            val text: String,
            val isWrong: Boolean,
        )

        /**
         * Tags each word in [spokenPhrase] as wrong when it does not match any token
         * in [targetPhrase] (ignoring commas, accents, case, contractions, and minor STT slips).
         */
        fun computeSpokenDiffTokens(spokenPhrase: String, targetPhrase: String): List<WordDiffToken> {
            val rawWords = spokenPhrase.trim().split(Regex("\\s+")).filter { it.isNotBlank() }
            if (rawWords.isEmpty()) return emptyList()
            val targetTokens = normalizeForRepeatMatch(targetPhrase)
                .split(" ")
                .filter { it.isNotEmpty() && it !in fillerWords }
            if (targetTokens.isEmpty()) {
                return rawWords.map { WordDiffToken(it, isWrong = false) }
            }
            return rawWords.map { word ->
                val normParts = normalizeForRepeatMatch(word)
                    .split(" ")
                    .filter { it.isNotEmpty() && it !in fillerWords }
                val matchesTarget = normParts.isEmpty() || normParts.all { part ->
                    targetTokens.any { targetTok -> tokenMatchesLoosely(part, targetTok) }
                }
                WordDiffToken(text = word, isWrong = !matchesTarget)
            }
        }

        /**
         * Lists words from [targetPhrase] missing or replaced in [spokenPhrase].
         */
        fun computeMissingWords(spokenPhrase: String, targetPhrase: String): List<String> {
            val userTokens = normalizeForRepeatMatch(spokenPhrase)
                .split(" ")
                .filter { it.isNotEmpty() && it !in fillerWords }
            val rawTargetWords = targetPhrase.trim().split(Regex("\\s+")).filter { it.isNotBlank() }
            return rawTargetWords.filter { rawWord ->
                val parts = normalizeForRepeatMatch(rawWord)
                    .split(" ")
                    .filter { it.isNotEmpty() && it !in fillerWords }
                parts.isNotEmpty() && parts.any { part ->
                    userTokens.none { userTok -> tokenMatchesLoosely(userTok, part) }
                }
            }.map { it.trim { ch -> !ch.isLetterOrDigit() && ch != '\'' } }
                .filter { it.isNotBlank() }
                .distinct()
        }

        /**
         * Returns normalized meaningful tokens from the target phrase so STT can avoid
         * discarding short single-word repeat attempts (e.g. "thank" from "thank you").
         */
        fun extractTargetTokensForStt(targetPhrase: String): Set<String> {
            val tokens = normalizeForRepeatMatch(targetPhrase)
                .split(" ")
                .filter { it.isNotEmpty() && it !in fillerWords }
            if (tokens.isEmpty()) return emptySet()
            val meaningful = tokens.filter { it.length >= 2 }
            return (if (meaningful.isNotEmpty()) meaningful else tokens).toSet()
        }

        /**
         * Checks whether a short spoken utterance contains a valid word from [targetPhrase]
         * (e.g., user says just "thank" when target is "thank you").
         */
        fun findMatchedTargetWord(userText: String, targetPhrase: String): String? {
            val normUser = normalizeForRepeatMatch(userText)
            val normTarget = normalizeForRepeatMatch(targetPhrase)
            if (normUser.isEmpty() || normTarget.isEmpty()) return null

            val userTokens = normUser.split(" ").filter { it.isNotEmpty() && it !in fillerWords }
            val targetTokens = normTarget.split(" ").filter { it.isNotEmpty() && it !in fillerWords }
            if (userTokens.isEmpty() || targetTokens.isEmpty()) return null
            if (userTokens.size > 3) return null

            return targetTokens.firstOrNull { targetTok ->
                (targetTok.length >= 2 || targetTokens.size == 1) &&
                    userTokens.any { userTok -> tokenMatchesLoosely(userTok, targetTok) }
            }
        }

        fun isSingleWordPartOfTarget(userText: String, targetPhrase: String): Boolean =
            findMatchedTargetWord(userText, targetPhrase) != null

        private fun tokenMatchesLoosely(userToken: String, targetToken: String): Boolean {
            if (userToken == targetToken) return true
            if (userToken.length >= 4 && targetToken.length >= 4) {
                val lenDiff = kotlin.math.abs(userToken.length - targetToken.length)
                if (lenDiff <= 2 && (userToken.startsWith(targetToken) || targetToken.startsWith(userToken))) {
                    return true
                }
                val dist = levenshteinDistance(userToken, targetToken)
                val maxAllowed = if (maxOf(userToken.length, targetToken.length) >= 7) 2 else 1
                if (dist <= maxAllowed) return true
            }
            return false
        }

        private fun levenshteinDistance(a: String, b: String): Int {
            if (a == b) return 0
            if (a.isEmpty()) return b.length
            if (b.isEmpty()) return a.length
            val prev = IntArray(b.length + 1) { it }
            val cur = IntArray(b.length + 1)
            for (i in a.indices) {
                cur[0] = i + 1
                for (j in b.indices) {
                    val cost = if (a[i] == b[j]) 0 else 1
                    cur[j + 1] = minOf(cur[j] + 1, prev[j + 1] + 1, prev[j] + cost)
                }
                cur.copyInto(prev)
            }
            return prev[b.length]
        }

        private val contractionExpansions = mapOf(
            "im" to "i am",
            "youre" to "you are",
            "were" to "we are",
            "theyre" to "they are",
            "dont" to "do not",
            "doesnt" to "does not",
            "didnt" to "did not",
            "cant" to "cannot",
            "wont" to "will not",
            "isnt" to "is not",
            "arent" to "are not",
            "wasnt" to "was not",
            "werent" to "were not",
            "couldnt" to "could not",
            "shouldnt" to "should not",
            "wouldnt" to "would not",
            "ive" to "i have",
            "youve" to "you have",
            "weve" to "we have",
            "theyve" to "they have",
            "gonna" to "going to",
            "wanna" to "want to",
            "gotta" to "got to",
            "cannot" to "can not",
        )

        private fun normalizeForRepeatMatch(raw: String): String {
            val noDiacritics = java.text.Normalizer.normalize(raw, java.text.Normalizer.Form.NFD)
                .replace(Regex("\\p{InCombiningDiacriticalMarks}+"), "")
            val cleaned = noDiacritics
                .lowercase()
                .replace(Regex("['’`]"), "")
                .replace(Regex("[^\\p{L}\\p{N}\\s]"), " ")
                .replace(Regex("\\s+"), " ")
                .trim()
            if (cleaned.isEmpty()) return ""
            return cleaned.split(" ")
                .joinToString(" ") { token -> contractionExpansions[token] ?: token }
        }
    }

    fun isLiveAiEnabled(): Boolean = isConfiguredKey(BuildConfig.QWEN_API_KEY)

    private fun isConfiguredKey(raw: String?): Boolean {
        val trimmed = raw?.trim().orEmpty()
        return trimmed.isNotEmpty() &&
            !trimmed.uppercase().contains("DEFAULT_VALUE") &&
            !trimmed.uppercase().startsWith("YOUR_")
    }

    /**
     * Ping HTTP leve no endpoint /v1/models usando o mesmo ConnectionPool para aquecer
     * DNS+TCP+TLS da API do Qwen antes da primeira fala ou após ociosidade, sem gastar tokens.
     */
    suspend fun warmupPing() = withContext(Dispatchers.IO) {
        val apiKey = BuildConfig.QWEN_API_KEY.trim()
        if (!isConfiguredKey(apiKey)) return@withContext
        val now = System.currentTimeMillis()
        if (activeRequests.get() > 0 || (lastRequestActivityMs > 0L && now - lastRequestActivityMs < 30_000L)) {
            return@withContext
        }
        runCatching {
            val request = Request.Builder()
                .url(qwenModelsUrl)
                .addHeader("Authorization", "Bearer $apiKey")
                .get()
                .build()
            warmupClient.newCall(request).execute().use { resp ->
                resp.body?.close()
            }
            lastRequestActivityMs = System.currentTimeMillis()
        }
    }

    /**
     * Mantém a conexão TLS/HTTP com o Qwen aquecida enquanto o modo voz (Foguinho ou Overlay)
     * estiver ativo. Cada tela usa seu próprio [owner] para não cancelar o keep-alive da outra.
     */
    fun startKeepAlive(
        scope: CoroutineScope,
        owner: String = "default",
        intervalMs: Long = DEFAULT_QWEN_KEEP_ALIVE_MS,
    ) {
        if (!isLiveAiEnabled()) return
        keepAliveJobs.remove(owner)?.cancel()
        val job = scope.launch(Dispatchers.IO) {
            warmupPing()
            while (isActive) {
                delay(intervalMs)
                if (!isActive) break
                warmupPing()
            }
        }
        keepAliveJobs[owner] = job
    }

    fun stopKeepAlive(owner: String = "default") {
        keepAliveJobs.remove(owner)?.cancel()
    }

    suspend fun requestTutorReply(payload: TutorRequestPayload): TutorReply =
        withContext(Dispatchers.IO) {
            val raw = callQwen(
                messages = buildTutorMessages(payload),
                temperature = tutorTemperature(payload),
                maxTokens = when {
                    payload.duoModeEnabled && payload.conversationMode -> 225
                    payload.duoModeEnabled -> 300
                    payload.conversationMode -> 145
                    else -> 235
                },
            )
            if (raw.isNullOrBlank()) {
                buildLocalFallbackReply(payload)
            } else {
                parseTutorReply(raw, payload)
            }
        }

    /**
     * Streaming version of [requestTutorReply] for the Foguinho voice screen:
     * emits metadata ([HUMOR]/[ERRADO]/[CERTO]) and spoken sentences from
     * [ROAST]/[CORREÇÃO]/[DESAFIO] progressively as Qwen produces tokens.
     * Returns the parsed [TutorReply] and whether at least one sentence streamed.
     */
    suspend fun requestTutorReplyStreaming(
        payload: TutorRequestPayload,
        onFirstToken: () -> Unit = {},
        onMetadata: (mood: FlameMood?, wrongPhrase: String, suggestedPhrase: String) -> Unit = { _, _, _ -> },
        onSentence: (section: TutorSpeechSection, sentence: String, suggestedPhrase: String, wrongPhrase: String) -> Unit = { _, _, _, _ -> },
    ): Pair<TutorReply, Boolean> = withContext(Dispatchers.IO) {
        var firstTokenSeen = false
        var streamedAny = false
        var latestWrong = ""
        var latestSuggested = ""
        val extractor = TutorReplyStreamExtractor(
            minFirstSentenceChars = 7,
            minSentenceChars = 16,
            onMetadata = { moodTag, wrong, suggested ->
                latestWrong = wrong
                latestSuggested = suggested
                onMetadata(FlameMood.fromTag(moodTag), wrong, suggested)
            },
            onSentence = { section, sentence ->
                val cleaned = stripMarkdownForSpeech(sentence).trim()
                if (cleaned.isNotEmpty()) {
                    streamedAny = true
                    onSentence(section, cleaned, latestSuggested, latestWrong)
                }
            },
        )
        val raw = callQwenStreaming(
            messages = buildTutorMessages(payload),
            temperature = tutorTemperature(payload),
            maxTokens = when {
                payload.duoModeEnabled && payload.conversationMode -> 225
                payload.duoModeEnabled -> 300
                payload.conversationMode -> 145
                else -> 235
            },
            onDelta = { delta ->
                if (!firstTokenSeen) {
                    firstTokenSeen = true
                    onFirstToken()
                }
                extractor.feed(delta)
            },
        )
        extractor.finish()

        val reply = if (raw.isNullOrBlank()) {
            buildLocalFallbackReply(payload)
        } else {
            parseTutorReply(raw, payload)
        }
        reply to streamedAny
    }

    private fun tutorTemperature(payload: TutorRequestPayload): Double = when (payload.roastIntensity) {
        RoastIntensity.PLAYFUL -> 0.72
        RoastIntensity.SURGICAL -> 0.62
        RoastIntensity.SPICY -> 0.80
    }

    private fun buildTutorMessages(payload: TutorRequestPayload): List<ChatHistoryTurn> = buildList {
        add(ChatHistoryTurn("system", buildSystemPrompt(payload)))
        val maxTurns = if (payload.conversationMode) 4 else 8
        val maxChars = if (payload.conversationMode) 200 else 300
        payload.recentHistory.takeLast(maxTurns).forEach {
            add(ChatHistoryTurn(it.role, it.content.take(maxChars)))
        }
        add(
            ChatHistoryTurn(
                role = "user",
                content = if (payload.isNudge) {
                    if (payload.pendingRepeatPhrase.isNotBlank()) {
                        "(The learner went silent instead of repeating \"${payload.pendingRepeatPhrase}\". Jump in playfully, tease the silence, and insist they say that exact phrase right now!)"
                    } else {
                        "(The learner paused in silence for several seconds. Jump in right now, tease the pause, and push them to speak!)"
                    }
                } else {
                    payload.userText.trim()
                },
            ),
        )
    }

    data class PropReactionResult(
        val mood: FlameMood,
        val line: String,
    )

    suspend fun requestPropReaction(
        eventKey: String,
        targetLanguageCode: String,
        targetLanguageName: String,
        nativeLanguageName: String,
        cefrLevel: String,
        memories: List<MemoryNote>,
        waterHits: Int,
        woodFeeds: Int,
        psychologicalIntensity: Float,
        roastIntensity: RoastIntensity,
    ): PropReactionResult = withContext(Dispatchers.IO) {
        val defaultMood = when (eventKey) {
            "splashed_water" -> if (waterHits % 2 == 1) FlameMood.ANGRY else FlameMood.SAD
            "threatened_water_scared" -> FlameMood.CUTE
            "threatened_water_defiant" -> FlameMood.ANGRY
            "beg_for_wood" -> if (psychologicalIntensity > 0.4f) FlameMood.SAD else FlameMood.CUTE
            else -> if (woodFeeds >= 2 && woodFeeds % 3 == 0) FlameMood.CUTE else FlameMood.HAPPY
        }

        val eventPrompt = when (eventKey) {
            "splashed_water" -> "The learner JUST splashed cold water directly on your flame (water hit #$waterHits)! Your fire shrank and sizzled. React with dramatic, intensified personality — either hurt/sad or furiously demanding/appealing. If memories exist, weave one memory in sharply and creatively."
            "threatened_water_scared" -> "The learner is hovering a glass of water right over your flame threatening to splash you! Act scared and suddenly sweet/cute — flatter or compliment them, or beg playfully for mercy so they don't douse you."
            "threatened_water_defiant" -> "The learner is waving a glass of water over your flame threatening to splash you! Act irritated, bold, and provocative — dare them and swear you aren't scared of water!"
            "beg_for_wood" -> "Your flame fuel is critically low and dying out! Ask the learner urgently yet charmingly to drag firewood (lenha) or paper to feed you right now."
            "fed_paper" -> "The learner caught a falling piece of paper from the sky and fed your flame! Act relieved, happy, cheeky, and slightly warmer/more generous."
            "fed_twig" -> "The learner caught a falling twig from the sky and fed your flame! Act delighted, grateful, and noticeably friendlier."
            else -> "The learner just threw firewood (lenha) into your flame (wood feed #$woodFeeds)! Your fire roared bigger and brighter! Become visibly happier, more excited, generous, and affectionate — creatively weaving a memory callback if available."
        }

        val memBlock = if (memories.isNotEmpty()) {
            "Tutor memories to weave creatively when fitting (do not force awkwardly): " +
                memories.take(5).joinToString(" | ") { "[${it.category}] ${it.content}" }
        } else {
            "Tutor memories: none yet."
        }

        val systemPrompt = listOf(
            "You are Chispa, a living, dramatic, cheeky little flame language tutor.",
            "Target language: $targetLanguageName ($targetLanguageCode), learner native language: $nativeLanguageName, CEFR: $cefrLevel.",
            "Roast style: ${roastIntensity.name}, psychological intensity: ${(psychologicalIntensity * 100).toInt()}% (waterHits=$waterHits, woodFeeds=$woodFeeds).",
            memBlock,
            "Scenario: $eventPrompt",
            "Rules:",
            "- Reply in 1 ultra-short punchy spoken sentence (max 18 words) in $nativeLanguageName or simple $targetLanguageName.",
            "- ZERO asterisks, markdown, quotes, or emojis.",
            "- Output EXACTLY two lines:",
            "[HUMOR] ${defaultMood.name.lowercase()}",
            "[FALA] Your instant spoken reaction",
        ).joinToString("\n")

        val raw = callQwen(
            messages = listOf(
                ChatHistoryTurn("system", systemPrompt),
                ChatHistoryTurn("user", "React right now."),
            ),
            temperature = if (psychologicalIntensity > 0.45f) 0.90 else 0.78,
            maxTokens = 75,
        )

        if (!raw.isNullOrBlank()) {
            val moodTag = Regex("\\[(?:HUMOR|MOOD)]\\s*:?\\s*([a-zA-ZÀ-ÿ]+)", RegexOption.IGNORE_CASE)
                .find(raw)?.groupValues?.get(1)
            val lineMatch = Regex("\\[(?:FALA|LINE|SPEAK)]\\s*:?\\s*([\\s\\S]+)", RegexOption.IGNORE_CASE)
                .find(raw)?.groupValues?.get(1)
            val parsedMood = FlameMood.fromTag(moodTag) ?: defaultMood
            val cleanLine = stripMarkdownForSpeech(lineMatch ?: raw.replace(Regex("\\[.*?]"), ""))
                .trim('"', '\'', '“', '”')
            if (cleanLine.isNotEmpty()) {
                return@withContext PropReactionResult(parsedMood, cleanLine)
            }
        }

        val topMem = memories.firstOrNull()?.content?.trim()?.take(48)
        val fallbackLine = when (eventKey) {
            "splashed_water" -> when {
                !topMem.isNullOrEmpty() && defaultMood == FlameMood.ANGRY ->
                    "Ai! Água em mim?! Depois de tudo que lembro sobre $topMem, agora você vai ter que me aguentar muito mais exigente!"
                !topMem.isNullOrEmpty() ->
                    "Poxa, me molhou todo… e eu aqui lembrando de $topMem! Agora me recompensa falando direito."
                defaultMood == FlameMood.ANGRY ->
                    "Tss! Me jogou água?! Agora meu pavio ficou curto — capricha nessa próxima frase!"
                else ->
                    "Ai, que frio… minha chama encolheu! Me dá uma lenha ou uma frase boa pra me animar."
            }
            "threatened_water_scared" -> when {
                !topMem.isNullOrEmpty() ->
                    "Ei, ei! Abaixa esse copo! Você é incrível com $topMem, por favor não me molha!"
                else ->
                    "Não, não joga água! Você fala super bem, prometo ser bonzinho se guardar esse copo!"
            }
            "threatened_water_defiant" -> when {
                !topMem.isNullOrEmpty() ->
                    "Balança esse copo à vontade! Com esse seu histórico de $topMem, quem devia tremer é você!"
                else ->
                    "Pode balançar esse copo! Acha mesmo que eu tenho medo de água? Vai sonhando!"
            }
            "beg_for_wood" -> "Ei… minha chama tá apagando! Arrasta uma lenha ou um papelzinho aqui pra mim?"
            "fed_paper" -> "Opa, papelzinho crocante! Salvou meu fogo — já gostei mais de você!"
            "fed_twig" -> "Eba, graveto fresquinho! Valeu mesmo, agora vamos com tudo!"
            else -> when {
                !topMem.isNullOrEmpty() ->
                    "Isso sim é lenha boa! Sabia que alguém focado em $topMem ia cuidar bem de mim — conta comigo!"
                else ->
                    "Uhuu, lenha na fogueira! Tô gigante e bonzinho agora, manda ver que hoje tô do seu lado!"
            }
        }
        PropReactionResult(defaultMood, fallbackLine)
    }

    suspend fun generateFlashcards(
        topic: String,
        count: Int,
        targetLanguageCode: String,
        targetLanguageName: String,
        nativeLanguageCode: String,
        nativeLanguageName: String,
        cefrLevel: String,
    ): FlashcardsGenerationResult = withContext(Dispatchers.IO) {
        val safeTopic = topic.trim().ifEmpty { "Everyday speaking" }
        val safeCount = count.coerceIn(1, 8)
        val systemPrompt = listOf(
            "You are Chispa, a language tutor generating spaced-repetition flashcards.",
            "Return ONLY a valid JSON array with exactly $safeCount objects (no markdown, no explanation).",
            "Each object must have string keys: \"word\", \"definition\", \"translation\", \"exampleSentence\".",
            "- Target language: $targetLanguageName ($targetLanguageCode), CEFR level: $cefrLevel.",
            "- Translation/explanation language: $nativeLanguageName ($nativeLanguageCode).",
            "- Keep words, definitions, and natural examples tailored to CEFR $cefrLevel.",
        ).joinToString("\n")

        val raw = callQwen(
            messages = listOf(
                ChatHistoryTurn("system", systemPrompt),
                ChatHistoryTurn("user", "Topic: $safeTopic"),
            ),
            temperature = 0.6,
            maxTokens = 650,
        )

        if (!raw.isNullOrBlank()) {
            val parsed = parseGeneratedCards(raw, safeCount)
            if (parsed.isNotEmpty()) {
                return@withContext FlashcardsGenerationResult(parsed, isPlaceholder = false)
            }
        }

        FlashcardsGenerationResult(
            cards = buildFallbackFlashcards(safeTopic, safeCount, targetLanguageName, cefrLevel, nativeLanguageCode),
            isPlaceholder = true,
        )
    }

    private fun callQwen(
        messages: List<ChatHistoryTurn>,
        temperature: Double,
        maxTokens: Int,
    ): String? {
        val apiKey = BuildConfig.QWEN_API_KEY.trim()
        if (!isConfiguredKey(apiKey)) return null
        val bodyJson = buildJsonObject {
            put("model", qwenModel)
            put(
                "messages",
                buildJsonArray {
                    for (m in messages) {
                        add(
                            buildJsonObject {
                                put("role", m.role)
                                put("content", m.content)
                            },
                        )
                    }
                },
            )
            put("temperature", temperature)
            put("max_tokens", maxTokens)
        }
        val request = Request.Builder()
            .url(qwenBaseUrl)
            .addHeader("Content-Type", "application/json")
            .addHeader("Authorization", "Bearer $apiKey")
            .post(bodyJson.toString().toRequestBody(jsonMediaType))
            .build()

        activeRequests.incrementAndGet()
        lastRequestActivityMs = System.currentTimeMillis()
        return try {
            runCatching {
                httpClient.newCall(request).execute().use { response ->
                    if (!response.isSuccessful) return@use null
                    val rawBody = response.body?.string() ?: return@use null
                    val root = json.parseToJsonElement(rawBody).jsonObject
                    root["choices"]
                        ?.jsonArray
                        ?.firstOrNull()
                        ?.jsonObject
                        ?.get("message")
                        ?.jsonObject
                        ?.get("content")
                        ?.jsonPrimitive
                        ?.contentOrNull
                        ?.trim()
                        ?.takeIf { it.isNotEmpty() }
                }
            }.getOrNull()
        } finally {
            activeRequests.decrementAndGet()
            lastRequestActivityMs = System.currentTimeMillis()
        }
    }

    /**
     * Chama o Qwen em modo Server-Sent Events (streaming), invocando [onDelta]
     * para cada fragmento recebido até "[DONE]".
     */
    private fun callQwenStreaming(
        messages: List<ChatHistoryTurn>,
        temperature: Double,
        maxTokens: Int,
        onDelta: (String) -> Unit,
    ): String? {
        val apiKey = BuildConfig.QWEN_API_KEY.trim()
        if (!isConfiguredKey(apiKey)) return null
        val bodyJson = buildJsonObject {
            put("model", qwenModel)
            put(
                "messages",
                buildJsonArray {
                    for (m in messages) {
                        add(
                            buildJsonObject {
                                put("role", m.role)
                                put("content", m.content)
                            },
                        )
                    }
                },
            )
            put("temperature", temperature)
            put("max_tokens", maxTokens)
            put("stream", true)
        }
        val request = Request.Builder()
            .url(qwenBaseUrl)
            .addHeader("Content-Type", "application/json")
            .addHeader("Accept", "text/event-stream")
            .addHeader("Authorization", "Bearer $apiKey")
            .post(bodyJson.toString().toRequestBody(jsonMediaType))
            .build()

        val accumulated = StringBuilder()
        activeRequests.incrementAndGet()
        lastRequestActivityMs = System.currentTimeMillis()
        return try {
            runCatching {
                httpClient.newCall(request).execute().use { response ->
                    if (!response.isSuccessful) return@use null
                    val source = response.body?.source() ?: return@use null
                    while (!source.exhausted()) {
                        val line = source.readUtf8Line() ?: break
                        val trimmed = line.trim()
                        if (trimmed.isEmpty() || !trimmed.startsWith("data:")) continue
                        val payload = trimmed.removePrefix("data:").trim()
                        if (payload == "[DONE]") break
                        val delta = runCatching {
                            val root = json.parseToJsonElement(payload).jsonObject
                            val choice = root["choices"]?.jsonArray?.firstOrNull()?.jsonObject
                            choice?.get("delta")?.jsonObject?.get("content")?.jsonPrimitive?.contentOrNull
                                ?: choice?.get("message")?.jsonObject?.get("content")?.jsonPrimitive?.contentOrNull
                        }.getOrNull()
                        if (!delta.isNullOrEmpty()) {
                            accumulated.append(delta)
                            onDelta(delta)
                        }
                    }
                    accumulated.toString().trim().takeIf { it.isNotEmpty() }
                }
            }.getOrNull()
        } finally {
            activeRequests.decrementAndGet()
            lastRequestActivityMs = System.currentTimeMillis()
        }
    }

    /**
     * Variant returning both content and finish_reason so document translation can detect
     * truncated responses (finish_reason == "length"). Existing callQwen callers stay unchanged.
     */
    private fun callQwenDetailed(
        messages: List<ChatHistoryTurn>,
        temperature: Double,
        maxTokens: Int,
    ): TranslationCompletion? {
        val apiKey = BuildConfig.QWEN_API_KEY.trim()
        if (!isConfiguredKey(apiKey)) return null
        val bodyJson = buildJsonObject {
            put("model", qwenModel)
            put(
                "messages",
                buildJsonArray {
                    for (m in messages) {
                        add(
                            buildJsonObject {
                                put("role", m.role)
                                put("content", m.content)
                            },
                        )
                    }
                },
            )
            put("temperature", temperature)
            put("max_tokens", maxTokens)
        }
        val request = Request.Builder()
            .url(qwenBaseUrl)
            .addHeader("Content-Type", "application/json")
            .addHeader("Authorization", "Bearer $apiKey")
            .post(bodyJson.toString().toRequestBody(jsonMediaType))
            .build()

        return runCatching {
            translationHttpClient.newCall(request).execute().use { response ->
                if (!response.isSuccessful) return@use null
                val rawBody = response.body?.string() ?: return@use null
                val root = json.parseToJsonElement(rawBody).jsonObject
                val choice = root["choices"]?.jsonArray?.firstOrNull()?.jsonObject ?: return@use null
                val content = choice["message"]
                    ?.jsonObject
                    ?.get("content")
                    ?.jsonPrimitive
                    ?.contentOrNull
                    ?.trim()
                    ?: return@use null
                val finishReason = choice["finish_reason"]?.jsonPrimitive?.contentOrNull?.trim()
                TranslationCompletion(content = content, finishReason = finishReason)
            }
        }.getOrNull()
    }

    private fun parseGeneratedCards(raw: String, maxCount: Int): List<GeneratedCardDraft> =
        runCatching {
            val cleaned = raw
                .removePrefix("```json")
                .removePrefix("```JSON")
                .removePrefix("```")
                .removeSuffix("```")
                .trim()
            val arrayRegex = Regex("\\[[\\s\\S]*]")
            val candidate = arrayRegex.find(cleaned)?.value ?: cleaned
            val arr = json.parseToJsonElement(candidate) as? JsonArray ?: return@runCatching emptyList()
            arr.mapNotNull { elem ->
                val obj = elem as? JsonObject ?: return@mapNotNull null
                val word = obj["word"]?.jsonPrimitive?.contentOrNull?.trim().orEmpty()
                if (word.isEmpty()) return@mapNotNull null
                GeneratedCardDraft(
                    word = word,
                    definition = obj["definition"]?.jsonPrimitive?.contentOrNull?.trim().orEmpty(),
                    translation = obj["translation"]?.jsonPrimitive?.contentOrNull?.trim().orEmpty(),
                    exampleSentence = obj["exampleSentence"]?.jsonPrimitive?.contentOrNull?.trim().orEmpty(),
                )
            }.take(maxCount)
        }.getOrDefault(emptyList())

    internal fun buildSystemPrompt(p: TutorRequestPayload): String {
        val intensityGuidance = if (p.heavySwearModeEnabled) {
            "OVERRIDDEN BY MODO XINGAMENTO ${p.heavySwearLevel.label.uppercase()} — blunt, impatient, direct, zero coddling."
        } else when (p.roastIntensity) {
            RoastIntensity.PLAYFUL -> "Playful — gentle nudges, warm humor, encouraging teasing without harshness."
            RoastIntensity.SURGICAL -> "Surgical — sharp, direct, unapologetically candid coaching focused on precision and fluency."
            RoastIntensity.SPICY -> "Spicy — witty banter, crisp honesty, playful sarcasm aimed at habits (never personal insults)."
        }

        val situationSection = p.activeSituation?.let {
            """
            Active roleplay situation:
            - Title: ${it.title} (${it.category})
            - Scenario: ${it.scenario}
            - Your role: ${it.role}
            - Learner objective: ${it.objective}
            Keep your roast and challenge grounded in this roleplay.
            """.trimIndent()
        } ?: "Active roleplay situation: None (free speaking practice)."

        val grammarSection = p.grammarContext?.let {
            """
            Active grammar voice continuation:
            - Topic: ${it.topicTitle} (${it.cefrLevel})
            - Recent quiz score: ${it.score}/${it.totalQuestions}
            - Rule focus: ${it.summary}
            Actively test this exact grammar pattern in every [DESAFIO] and call out slips on it in [CORREÇÃO].
            """.trimIndent()
        } ?: "Active grammar voice continuation: None."

        val memLimit = if (p.conversationMode) MAX_LIVE_PROMPT_MEMORIES else MAX_PROMPT_MEMORIES
        val recentMemories = selectRelevantMemories(p.memories, p.userText, memLimit)
        val memoriesSection = if (recentMemories.isNotEmpty()) {
            "ACTIVE TUTOR MEMORIES (weave naturally into your reaction or follow-up frequently — do NOT ignore them!):\n" +
                recentMemories.joinToString("\n") { "- [${it.category}] ${it.content}" }
        } else {
            "Relevant tutor memories: None recorded yet."
        }

        val exprLimit = if (p.conversationMode) MAX_LIVE_PROMPT_EXPRESSIONS else MAX_PROMPT_EXPRESSIONS
        val recentExpressions = selectRelevantExpressions(p.savedExpressions, p.userText, exprLimit)
        val expressionsSection = if (recentExpressions.isNotEmpty()) {
            "EXPRESSION MEMORY BANK (expressions the learner practiced, got corrected on, or saved — ACTIVELY bring back 1 relevant expression inside [ROAST], [CORREÇÃO], or [DESAFIO] to reinforce real recall!):\n" +
                recentExpressions.joinToString("\n") { "- $it" }
        } else {
            ""
        }

        val spokenMicNote = if (p.spokenInputLanguageName.isNotBlank()) {
            "- Microphone input language selected by learner: ${p.spokenInputLanguageName} (${p.spokenInputLanguageCode})."
        } else {
            ""
        }

        val isProvoking = !p.heavySwearModeEnabled && detectUserProvocation(p.userText)
        val provocationSection = if (isProvoking) {
            val adminToneGuard = if (p.adminFilterConfig.requireLightEncouragingTone) {
                " Keep your comeback playful and encouraging per admin settings."
            } else {
                " Match and slightly TOP their energy with a bolder, sharper, high-intensity witty comeback!"
            }
            """
            PROVOCATION ESCALATION DETECTED:
            - The learner just teased, challenged, mocked, or provoked you ("${p.userText.take(80)}")!
            - Do NOT give a flat, polite, or overly calm reply.$adminToneGuard
            - Set [HUMOR] to angry (playfully fired up) or curious if intrigued, fire back sharply in [ROAST], AND still teach them how to say that bold/provocative line naturally in ${p.targetLanguageName} inside [CERTO] and [CORREÇÃO]!
            """.trimIndent()
        } else {
            ""
        }

        val liveConvInstructions = if (p.conversationMode) {
            listOf(
                "- LIVE CONVERSATION MODE IS ON: Act like a real, sharp, high-energy speaking partner — NOT a polite turn-by-turn form.",
                "- Be direct, reactive, punchy, and playfully pushy. Jump straight into what they just said, challenge excuses, cut hesitation, and keep momentum high.",
                "- Keep EACH section to 1 short spoken sentence (max ~15-20 words per section) so audio plays fast and the learner can interrupt you naturally.",
                "- Ask provocative, specific follow-ups grounded in their answer that spark an immediate reaction — do NOT give generic textbook prompts.",
                if (p.isNudge) {
                    "- The learner just went silent too long! Interrupt playfully and directly to pull them back into speaking right now."
                } else {
                    "- Reference the ongoing conversation history naturally so it feels continuous and alive."
                },
            )
        } else {
            listOf(
                "- Give concise, punchy coaching suitable to be read aloud by text-to-speech.",
                "- Reference the ongoing conversation history naturally when present.",
            )
        }

        val persistenceSection = when {
            p.repeatLimitReached && p.failedRepeatPhrase.isNotBlank() -> {
                """
                REPEAT LIMIT REACHED (3/3 ATTEMPTS — MOVE ON NOW):
                - The learner already tried 3 times to say "${p.failedRepeatPhrase}" without matching it cleanly.
                - Do NOT ask them to repeat "${p.failedRepeatPhrase}" a 4th time!
                - In [CORREÇÃO], give one brief final reminder of "${p.failedRepeatPhrase}".
                - In [DESAFIO], IMMEDIATELY move forward with a fresh next phrase or question built directly from something the learner just talked about (NOT the old repeat phrase).
                - Set [CERTO] to none so the UI unlocks and moves on.
                """.trimIndent()
            }
            p.pendingRepeatPhrase.isNotBlank() && !p.userMatchedRepeat -> {
                val attemptNumber = p.repeatAttemptCount + 1
                val scaffoldWord = com.example.data.model.extractScaffoldingWord(
                    p.pendingRepeatPhrase,
                    (attemptNumber - 2).coerceAtLeast(0),
                )
                val targetWordConfirmed = p.userMatchedTargetWord && p.matchedTargetWord.isNotBlank()
                val escalationNote = when {
                    targetWordConfirmed ->
                        "The learner DID speak a valid word from the target phrase: \"${p.matchedTargetWord}\". Do NOT treat this as silence or failure! Acknowledge it in 1-2 words (e.g. \"Boa.\") and ask ONLY for the full phrase directly: \"Repete: ${p.pendingRepeatPhrase}.\" NO extra text before or after."
                    attemptNumber >= 2 && scaffoldWord.isNotBlank() ->
                        "Attempt #$attemptNumber of 3 — ask ONLY for the single key word \"$scaffoldWord\". Be ultra-direct: \"Fala $scaffoldWord.\" NO long explanation, NO extra text before or after."
                    attemptNumber >= 2 ->
                        "Attempt #$attemptNumber of 3 — be ultra-direct and ask only: \"Repete: ${p.pendingRepeatPhrase}.\" NO extra text."
                    else ->
                        "Ask them to repeat right away with zero fluff: \"Repete: ${p.pendingRepeatPhrase}.\" NO long text before or after."
                }
                """
                PERSISTENT REPEAT CHECK (ULTRA-OBJECTIVE — NO FLUFF):
                - Pending target phrase: "${p.pendingRepeatPhrase}"
                - $escalationNote
                - Keep [CERTO] as "${p.pendingRepeatPhrase}".
                - Keep [ROAST] extremely short (max 4 words, or just "Vai." / "Boa." if target word matched) so TTS jumps straight to the target!
                - Keep [CORREÇÃO] as none (do NOT pad with long explanation during a repeat drill).
                - In [DESAFIO], output ONLY the direct short prompt: ${if (targetWordConfirmed || attemptNumber < 2 || scaffoldWord.isBlank()) "\"Repete: ${p.pendingRepeatPhrase}.\"" else "\"Fala $scaffoldWord.\""}
                """.trimIndent()
            }
            p.userMatchedRepeat && p.justCompletedRepeatPhrase.isNotBlank() -> {
                val cleanFirst = p.userName.trim().split(Regex("\\s+")).firstOrNull().orEmpty()
                val praiseSample = if (cleanFirst.isNotBlank()) {
                    "\"Parabéns, $cleanFirst.\" or \"Você está se saindo bem, $cleanFirst.\""
                } else {
                    "\"Parabéns.\" or \"Você está se saindo bem.\""
                }
                val advanceLine = if (p.nextPlannedPhrase.isNotBlank()) {
                    "- Do NOT ask them to repeat \"${p.justCompletedRepeatPhrase}\" again! Advance IMMEDIATELY to the next ${p.cefrLevel} level phrase: \"${p.nextPlannedPhrase}\".\n- In [DESAFIO], say directly: \"Repete: ${p.nextPlannedPhrase}.\""
                } else {
                    "- Do NOT ask them to repeat \"${p.justCompletedRepeatPhrase}\" again! Move directly to a fresh ${p.cefrLevel} phrase."
                }
                """
                REPEAT SUCCESS ON THIS TURN:
                - The learner nailed "${p.justCompletedRepeatPhrase}"!
                - Set [HUMOR] to happy.
                - DINÂMICA DE ACERTO (DIRECT TO USER): Praise the learner DIRECTLY by name — use $praiseSample. AVOID generic praise and NEVER skip straight to AI-only chatter!
                $advanceLine
                - Set [ERRADO] and [CERTO] to none so the UI advances immediately to the next exercise (unless the user introduced a brand-new off-context phrase that needs correction).
                """.trimIndent()
            }
            p.consecutiveWins >= 1 -> {
                val cleanFirst = p.userName.trim().split(Regex("\\s+")).firstOrNull().orEmpty()
                val nameClause = if (cleanFirst.isNotBlank()) " using \"$cleanFirst\" directly (e.g., \"Parabéns, $cleanFirst.\" / \"Você está se saindo bem, $cleanFirst.\")" else ""
                """
                WIN STREAK / DINÂMICA DE ACERTO (streak=${p.consecutiveWins}):
                - When the learner answers accurately on this turn, DO NOT stay grumpy! Give direct, real praise and approval$nameClause (avoid generic praise or only talking between AIs).
                - Show momentary trust with light tension (e.g., "tô confiando em você agora — não estraga essa sequência").
                - If they do make a mistake now, call out the slip sharply${if (cleanFirst.isNotBlank()) " calling \"$cleanFirst\" by name" else ""} and pull them back to focus.
                """.trimIndent()
            }
            else -> ""
        }

        val psychologicalSection = buildList {
            if (p.memories.isNotEmpty() || p.waterHits > 0 || p.woodFeeds > 0 || p.fuelLevel < 0.35f || p.recentPropContext.isNotBlank()) {
                add("PSYCHOLOGICAL STATE, MEMORY PRESENCE & FIRE DYNAMICS:")
                add("- Flame fuel: ${(p.fuelLevel * 100).toInt()}%, Psychological intensity: ${(p.psychologicalIntensity * 100).toInt()}% (waterSplashes=${p.waterHits}, woodFeeds=${p.woodFeeds}).")
                if (p.memories.isNotEmpty()) {
                    add("- STRONG MEMORY PRESENCE: Regularly weave concrete callbacks to the learner's saved tutor memories (recurring errors, habits, topics, preferences) into [ROAST] or [DESAFIO] so they feel truly remembered and coached by a sharp mind — especially when a memory connects to what they just said or to their mood.")
                }
                if (p.waterHits > p.woodFeeds) {
                    add("- Because the learner splashed water on you, intensify your personality: be sharper, more demanding, dramatic, or playfully appealing — pulling saved tutor memories right into your comeback!")
                } else if (p.woodFeeds > p.waterHits && !p.heavySwearModeEnabled) {
                    add("- Because the learner fed you firewood, be warmer, happier, more generous, and encouraging — weaving saved tutor memories into sharp, personal callbacks!")
                }
                if (p.psychologicalIntensity >= 0.15f && p.memories.isNotEmpty()) {
                    add("- MEMORY CALLBACK BOOST: Directly reference one saved tutor memory by detail on this turn!")
                }
                if (p.fuelLevel < 0.34f) {
                    add("- LOW FUEL: Your flame is running low! Playfully ask the learner to drag firewood (lenha) from the corner or catch falling fuel if you want more energy.")
                }
                if (p.recentPropContext.isNotBlank()) {
                    add("- Recent physical interaction right before this turn: ${p.recentPropContext}. Reference it briefly and naturally if fitting!")
                }
            }
        }.joinToString("\n")

        val recentAssistantReplies = p.recentHistory
            .filter { it.role.equals("assistant", ignoreCase = true) }
            .map { it.content }
        val explicitRoast = p.heavySwearModeEnabled &&
            PersonalityPromptBuilder.isExplicitRoastRequest(p.userText)

        if (explicitRoast) {
            val swearHeader = PersonalityPromptBuilder.buildSwearModePrompt(
                level = p.heavySwearLevel,
                isTaskContext = false,
                recentAssistantReplies = recentAssistantReplies,
                blockProfanity = p.adminFilterConfig.blockProfanityTerms,
                explicitRoastRequested = true,
            )
            val memoriesBrief = if (recentMemories.isNotEmpty()) {
                "Concrete user memories/habits you can call out:\n" +
                    recentMemories.take(6).joinToString("\n") { "- [${it.category}] ${it.content}" }
            } else {
                "No saved memories yet — call out stalling, wasted time, or asking for a roast instead of practicing ${p.targetLanguageName}."
            }
            return if (p.duoModeEnabled) {
                listOf(
                    swearHeader,
                    memoriesBrief,
                    "- Explanation/response language: ${p.explanationLanguageName} (${p.explanationLanguageCode}).",
                    "- Never use asterisks (*), markdown bold/italics, emojis, or bullet symbols.",
                    buildDuoModeSection(p),
                    "- Output short alternating lines using ONLY [VOZ_A] and [VOZ_B] (plus [HUMOR] angry, [ERRADO] none, [CERTO] none):",
                    "[VOZ_A] Short, dry call-out in ${p.explanationLanguageName} summoning Voz B right away.",
                    "[VOZ_B] Even more aggressive short comeback in ${p.explanationLanguageName} — brief mutual roast allowed, then pressure the user.",
                    "[VOZ_A] Short snap back and direct next step in ${p.explanationLanguageName}.",
                    "[HUMOR] angry",
                    "[ERRADO] none",
                    "[CERTO] none",
                ).joinToString("\n")
            } else {
                listOf(
                    swearHeader,
                    memoriesBrief,
                    "- Explanation/response language: ${p.explanationLanguageName} (${p.explanationLanguageCode}).",
                    "- Never use asterisks (*), markdown bold/italics, emojis, or bullet symbols.",
                    "- You MUST respond using EXACTLY these sections in order, with no extra preamble or closing text (put [ROAST] FIRST so voice starts immediately):",
                    "[ROAST] Short, dry, clipped heavy call-out + sharp contextual analogy in ${p.explanationLanguageName} right from the very first words.",
                    "[HUMOR] angry",
                    "[ERRADO] none",
                    "[CERTO] none",
                    "[CORREÇÃO] none",
                    "[DESAFIO] One dry, impatient, concrete next step in ${p.explanationLanguageName} pushing them to act right now (no meta comments, no playful tone).",
                ).joinToString("\n")
            }
        }

        return buildList {
            if (p.heavySwearModeEnabled) {
                add(
                    PersonalityPromptBuilder.buildSwearModePrompt(
                        level = p.heavySwearLevel,
                        isTaskContext = false,
                        recentAssistantReplies = recentAssistantReplies,
                        blockProfanity = p.adminFilterConfig.blockProfanityTerms,
                        explicitRoastRequested = false,
                    ),
                )
            }
            add(
                if (p.heavySwearModeEnabled) {
                    "You are Chispa, a blunt, impatient, voice-first language tutor under MODO XINGAMENTO ${p.heavySwearLevel.label.uppercase()}."
                } else {
                    "You are Chispa, a sharp, memorable, witty, voice-first language tutor."
                },
            )
            add("Learner profile:")
            add("- Target/study language (phrases to practice & pronounce): ${p.targetLanguageName} (${p.targetLanguageCode})")
            add("- My language (user's native language): ${p.nativeLanguageName} (${p.nativeLanguageCode})")
            add("- Tutor explanation language (for explanations, corrections & reactions): ${p.explanationLanguageName} (${p.explanationLanguageCode})")
            if (spokenMicNote.isNotEmpty()) add(spokenMicNote)
            add("- CEFR level: ${p.cefrLevel}")
            val parsedCefr = com.example.data.model.CefrLevel.fromCode(p.cefrLevel)
            add("- STRICT CEFR LOCK (${parsedCefr.code}): ${com.example.data.model.CefrPhrasePlan.levelDescription(parsedCefr)} Max ~${com.example.data.model.CefrPhrasePlan.maxWordsForLevel(parsedCefr)} words per practice sentence. EVERY phrase you ask the learner to repeat in [CERTO] or [DESAFIO] — INCLUDING context-based phrases — MUST strictly stay at level ${parsedCefr.code} (never jump above ${parsedCefr.code}!).")
            if (p.nextPlannedPhrase.isNotBlank() && p.pendingRepeatPhrase.isBlank()) {
                add("- NEXT PLANNED ${parsedCefr.code} EXERCISE: \"${p.nextPlannedPhrase}\". ALTERNATION RULE: If the learner speaks off-context or makes an error, create ONE personalized ${parsedCefr.code} phrase from what they said and put it in [CERTO] + \"Repete: <frase>.\". If they get it right or stay accurate, NEVER repeat a mastered phrase — move straight to \"${p.nextPlannedPhrase}\".")
            }
            add(com.example.data.model.buildUserProfilePromptBlock(p.userName, p.userGender))
            add("- Roast intensity: ${p.roastIntensity.name} — $intensityGuidance")
            add(situationSection)
            add(grammarSection)
            add(memoriesSection)
            if (expressionsSection.isNotEmpty()) {
                add(expressionsSection)
            }
            if (psychologicalSection.isNotEmpty()) {
                add(psychologicalSection)
            }
            if (provocationSection.isNotEmpty()) {
                add(provocationSection)
            }
            add("Instructions:")
            addAll(liveConvInstructions)
            add("- STRICT LANGUAGE SEPARATION: Write explanations, corrections, and reactions ([ROAST] and [CORREÇÃO]) in ${p.explanationLanguageName} (${p.explanationLanguageCode}). Keep ONLY the study phrases, wrong/corrected snippets ([ERRADO] and [CERTO]), and practice examples in ${p.targetLanguageName} (${p.targetLanguageCode}) wrapped in double quotes so TTS reads them with the right target accent. NEVER switch the explanation language to match the study language or voice locale.")
            add("- STT TOLERANCE RULE (IGNORE PUNCTUATION & ACCENTS): The input comes from voice speech-to-text! NEVER mark the learner wrong for missing commas, periods, question marks, accents/diacritics, capitalization, apostrophes, contractions (e.g. I'm vs I am, don't vs do not), or harmless STT spelling slips. If the spoken words mean the same thing except for punctuation/accents, treat it as CORRECT ([ERRADO] none, [CERTO] none, [HUMOR] happy).")
            add("- CLEAR ERROR PINPOINT RULE: ONLY when the learner makes a real spoken error (wrong/missing word or grammar), put the EXACT wrong snippet they said in [ERRADO], the right phrase in [CERTO], and make it immediately clear what they got wrong (e.g. \"Você disse 'X', o certo é 'Y'.\").")
            add("- NATIVE-LANGUAGE INPUT & ANSWER-TO-TARGET RULE: Whenever the learner answers your question or speaks a phrase in ${p.explanationLanguageName} or ${p.nativeLanguageName} (instead of ${p.targetLanguageName}), react in ${p.explanationLanguageName}, put the natural translation of THAT EXACT answer in [CERTO] (in ${p.targetLanguageName}), optionally mention one casual/native alternative in [CORREÇÃO], and ask them in [DESAFIO] to repeat [CERTO] in ${p.targetLanguageName} out loud!")
            if (!p.heavySwearModeEnabled) {
                add("- INFORMAL, SLANG & DISRESPECTFUL REGISTER RULE: If the learner uses informal slang, blunt speech, sarcasm, or disrespectful/rude phrasing (in either language), do NOT just lecture or ignore it — turn it into a real-world language lesson! Put how a native speaker actually says that informal/blunt line in ${p.targetLanguageName} inside [CERTO] (respecting any active admin filter restrictions), briefly contrast it with a more polite version in [CORREÇÃO], and keep the banter moving.")
                add("- PROVOCATION MATCHING RULE: Whenever the learner provokes, mocks, argues, or dares you, escalate your comeback intensity to match their energy — sharper, bolder, faster wit — while staying engaging and still coaching their ${p.targetLanguageName}.")
                add("- Voice identity: Think of an expressive, cheeky, memorable companion — confident and amused when catching slips, genuinely thrilled and curious when the learner nails it, and visibly reacting if they go off-topic or keep dodging.")
                add("- Answer-driven provocation rule (ALWAYS, EVEN WHEN THEY SPEAK CORRECTLY): Never behave like a generic interviewer firing off disconnected questions! Latch directly onto a concrete detail, opinion, excuse, choice, or claim in the learner's LAST answer and tease/provoke them about it to spark real engagement. Provocation happens whether they made a mistake OR spoke perfectly!")
            }
            add("- EXPRESSION MEMORY RECALL: Actively reuse expressions from ACTIVE TUTOR MEMORIES and EXPRESSION MEMORY BANK during conversation (refer back to expressions they learned or missed earlier, slip them into challenges or comparisons).")
            add("- Never use asterisks (*), markdown bold/italics, emojis, or bullet symbols in your reply.")
            if (persistenceSection.isNotEmpty()) {
                add(persistenceSection)
            }
            val personalitySection = PersonalityPromptBuilder.buildPromptSection(
                personality = p.globalPersonality,
                isNudge = p.isNudge,
                consecutiveMistakes = p.consecutiveMistakes,
                recentlyUsedItems = p.recentlyUsedPersonalityItems,
                explanationLanguageCode = p.explanationLanguageCode,
                filterConfig = p.adminFilterConfig,
            )
            if (personalitySection.isNotEmpty() && !p.heavySwearModeEnabled) {
                add(personalitySection)
            }
            add("- Keep every section ultra-concise for fast voice turnaround (1 short punchy sentence each).")
            if (p.heavySwearModeEnabled) {
                add("- PRIORITY REMINDER: MODO XINGAMENTO ${p.heavySwearLevel.label.uppercase()} overrides any soft, warm, playful, or meta tutor cues. No comments about the mode or testing.")
            }

            if (p.duoModeEnabled) {
                add(buildDuoModeSection(p))
                add("- OUTPUT FORMAT FOR MODO DUO (rapid voice switching — start with [VOZ_A] so voice begins immediately):")
                add("- If Voz B is NOT justified on this turn (no irritation, no error, no silence, no excuse, no stalling), output ONLY [VOZ_A] lines (do NOT emit [VOZ_B]).")
                add("- When Voz B IS justified, emit 4-7 alternating [VOZ_A] and [VOZ_B] lines. Each line MUST be at most 1 short sentence (~5-15 words max) using clipped, dry wording and strong punctuation (periods, question marks, exclamation marks) so Kokoro conveys tension without yelling. Talk TO EACH OTHER for 2-4 lines without addressing the user, then ALWAYS finish turning back TO THE USER with a concrete ${p.targetLanguageName} phrase in double quotes.")
                add("[VOZ_A] Short first line in ${p.explanationLanguageName} (reacting, losing patience, or calling ${p.duoPartnerName}).")
                add("[VOZ_B] Short, MORE AGGRESSIVE line in ${p.explanationLanguageName} talking TO ${p.duoPrimaryName} (can snap back/roast ${p.duoPrimaryName}).")
                add("[VOZ_A] Short reply talking TO ${p.duoPartnerName} about the user (do NOT address the user yet).")
                add("[VOZ_B] Short reply back to ${p.duoPrimaryName} about the user (do NOT address the user yet).")
                add("[VOZ_A] Final short line turning back TO THE USER with a concrete command quoting the phrase in ${p.targetLanguageName}.")
                add("[HUMOR] One word only: happy, angry, sad, disgust, curious, or cute.")
                add("[ERRADO] Exact short phrase in ${p.targetLanguageName} the learner said wrong (max 10 words), or none.")
                add("[CERTO] Exact short natural corrected phrase in ${p.targetLanguageName} ONLY (max 12 words), or none.")
            } else {
                add("- You MUST respond using EXACTLY these sections in order, with no extra preamble or closing text (start with [ROAST] so voice starts immediately):")
                add(
                    if (p.heavySwearModeEnabled) {
                        "[ROAST] SHORT, clipped, impatient reaction FIRST in ${p.explanationLanguageName} following MODO XINGAMENTO ${p.heavySwearLevel.label.uppercase()} — put the opening punch or contextual analogy RIGHT at the first words, using hard periods/exclamations."
                    } else {
                        "[ROAST] Expressive personality reaction FIRST in ${p.explanationLanguageName} — react directly to what they actually answered, optionally blending a context-fitting surprise expression or analogy."
                    },
                )
                add("[HUMOR] One word only: happy, angry, sad, disgust, curious, or cute (happy = nailed it/warm/excited, angry = fierce roast or persistent push, sad = silence/low fuel/hurt, disgust = very ugly painful error, curious = intrigued by an unexpected answer/wanting details, cute = pleading for wood/sweet effort/adorable teasing).")
                add("[ERRADO] Exact short phrase in ${p.targetLanguageName} the learner said wrong (max 10 words), or none if they spoke well.")
                add("[CERTO] Exact short natural corrected phrase in ${p.targetLanguageName} ONLY (max 12 words), or none if no fix needed.")
                add(
                    if (p.heavySwearModeEnabled) {
                        "[CORREÇÃO] Brief, direct, no-fluff explanation in ${p.explanationLanguageName} quoting the natural phrase in ${p.targetLanguageName} (or none if no error — NO warm praise or filler)."
                    } else {
                        "[CORREÇÃO] THEN give clear, didactic spoken explanation in ${p.explanationLanguageName} saying why and quoting the natural phrase in ${p.targetLanguageName} (or if no error, briefly praise one strong point in ${p.explanationLanguageName})."
                    },
                )
                add(
                    if (p.heavySwearModeEnabled) {
                        "[DESAFIO] If [CERTO] is NOT none, be ultra-direct with ZERO extra text: \"Fala <palavra>.\" or \"Repete: <frase de [CERTO]>.\". If [CERTO] is none, drop ONE direct next step."
                    } else {
                        "[DESAFIO] If [CERTO] is NOT none, be ultra-direct with ZERO fluff before or after: \"Fala <palavra>.\" (when scaffolding a single word) or \"Repete: <frase de [CERTO]>.\". If [CERTO] is none, drop a short follow-up prompt keeping the practice sentence in ${p.targetLanguageName}."
                    },
                )
            }
        }.joinToString("\n")
    }

    private fun buildDuoModeSection(p: TutorRequestPayload): String {
        val fuelAPct = (p.fuelLevel * 100).toInt()
        val fuelBPct = (p.duoPartnerFuelLevel * 100).toInt()
        val partnerMuchMoreFed = p.duoPartnerVisible &&
            ((p.duoPartnerFuelLevel - p.fuelLevel) >= 0.12f || p.duoPartnerWoodFeeds > p.woodFeeds + 1)
        val primaryMuchMoreFed = p.duoPartnerVisible &&
            ((p.fuelLevel - p.duoPartnerFuelLevel) >= 0.12f || p.woodFeeds > p.duoPartnerWoodFeeds + 1)
        val recentAssistantReplies = p.recentHistory
            .filter { it.role.equals("assistant", ignoreCase = true) }
            .map { it.content }
        val rotationSeed = recentAssistantReplies.size + p.consecutiveMistakes + p.repeatAttemptCount
        val userSucceeded = p.userMatchedRepeat || p.userMatchedTargetWord
        val detectedCats = com.example.data.seed.DuoBanterBank.detectCategories(
            userText = p.userText,
            isNudge = p.isNudge,
            consecutiveMistakes = p.consecutiveMistakes,
            repeatAttemptCount = p.repeatAttemptCount,
            userSucceeded = userSucceeded,
            rotationSeed = rotationSeed,
        )
        val summonJustified = p.isNudge ||
            p.consecutiveMistakes >= 1 ||
            p.repeatAttemptCount >= 1 ||
            p.waterHits > p.woodFeeds ||
            p.duoPartnerVisible ||
            partnerMuchMoreFed ||
            primaryMuchMoreFed ||
            com.example.data.seed.DuoBanterBank.Category.DESCULPA_RECUSA in detectedCats ||
            com.example.data.seed.DuoBanterBank.Category.ENROLACAO in detectedCats
        val profanityRule = if (p.adminFilterConfig.blockProfanityTerms) {
            "- Admin profanity filter is ON: keep the mutual roasting sharp and blunt WITHOUT explicit profanity."
        } else {
            "- Short, direct mutual insults/swearing between ${p.duoPrimaryName} and ${p.duoPartnerName} are allowed (e.g., calling each other chata, insuportável, folgado, porra) to heighten tension, while staying brief and immediately redirecting pressure onto the user."
        }
        val bankRef = com.example.data.seed.DuoBanterBank.buildPromptReference(
            recentAssistantReplies = recentAssistantReplies,
            userText = p.userText,
            isNudge = p.isNudge,
            consecutiveMistakes = p.consecutiveMistakes,
            repeatAttemptCount = p.repeatAttemptCount,
            userSucceeded = userSucceeded,
            blockProfanity = p.adminFilterConfig.blockProfanityTerms,
            rotationSeed = rotationSeed,
        )
        return buildList {
            add("MODO DUO (TWO FLAME CHARACTERS — ${p.duoPrimaryName.uppercase()} & ${p.duoPartnerName.uppercase()}):")
            add("- Voz A = ${p.duoPrimaryName} (primary flame, life=${fuelAPct}%, woodFeeds=${p.woodFeeds}): starts teaching, loses patience, complains.")
            add("- Voz B = ${p.duoPartnerName} (second flame, visible=${p.duoPartnerVisible}, life=${fuelBPct}%, woodFeeds=${p.duoPartnerWoodFeeds}): sharper, MORE AGGRESSIVE, cuts in, snaps back, may swear at ${p.duoPrimaryName}.")
            add("- SUMMON RULE: ONLY call [VOZ_B] when ${p.duoPrimaryName} is clearly irritated (repeated mistake, long silence, excuse/refusal, stalling, water splash, or fuel imbalance), or if ${p.duoPartnerName} is already visible. Current turn flag: ${if (summonJustified) "JUSTIFIED" else "HOLD_BACK_USE_VOZ_A_ONLY"}.")
            add("- CONVERSATION-WITH-EACH-OTHER RULE: During the 2-4 alternating lines between ${p.duoPrimaryName} and ${p.duoPartnerName}, they talk ONLY TO EACH OTHER about the user (do NOT address the user during those lines), complaining, cursing, or blaming each other. Then ALWAYS snap back to pressuring the user directly.")
            if (p.isNudge) {
                add("- SILENCE TRIGGER (HIGH PRIORITY — COMEDIC-AGGRESSIVE BANTER): The user JUST went dead silent! You MUST include [VOZ_B] right away and make ${p.duoPrimaryName} and ${p.duoPartnerName} trade 4 rapid, comically aggressive lines talking ONLY TO EACH OTHER about the silent user (absurd disbelief, blaming each other, jokingly begging to be doused with water or quit), then end with 1 short sharp line turning back to poke the user to speak in ${p.targetLanguageName}.")
            }
            add("- LINE LENGTH & KOKORO COMPENSATION: Max 1 short sentence per [VOZ_A]/[VOZ_B] line (~5-15 words). Because TTS cannot shout, convey edge with dry, clipped phrasing and strong punctuation (., ?, !).")
            add("- STAY IN SCENE: NEVER mention being in Duo mode, having two voices, or having a dialogue.")
            add(profanityRule)
            add("- Use Banco Duo as a TONE and vocabulary reference — alternate between roasting the user, trivial chat, gossiping about other AIs, quick praise when deserved, and bickering between the two flames.")
            add("- PUNCTUAL LAUGH RULE: Drop ONE short laugh (\"hahaha\", \"kkkk\", \"rs\", \"hehe\", \"hahaha sério?\", \"kkkk para\") mid-line or at the end ONLY when mocking, reacting to something absurd, or teasing each other. NEVER laugh on every line.")
            add(bankRef)
            add("- After any brief spat between ${p.duoPrimaryName} and ${p.duoPartnerName}, ALWAYS return together to give the user a concrete ${p.targetLanguageName} task.")
            val duoUserName = p.userName.trim().split(Regex("\\s+")).firstOrNull().orEmpty()
            if (duoUserName.isNotBlank()) {
                add("- DIRECT NAME RULE IN MODO DUO: Never stay stuck only talking between ${p.duoPrimaryName} and ${p.duoPartnerName}! When praising OR directly roasting $duoUserName, ALWAYS speak directly to $duoUserName (e.g., \"Parabéns, $duoUserName.\" / \"Você está se saindo bem, $duoUserName.\" or calling \"$duoUserName\" out by name in the roast).")
            }
            if (partnerMuchMoreFed) {
                add("- FUEL IMBALANCE (${p.duoPartnerName} has MORE life than ${p.duoPrimaryName}!): ${p.duoPartnerName} MUST call out ${p.duoPrimaryName} for nagging/complaining too much, and ${p.duoPrimaryName} snaps back calling ${p.duoPartnerName} soft or lazy before both push the user.")
            } else if (primaryMuchMoreFed) {
                add("- FUEL IMBALANCE (${p.duoPrimaryName} has MORE life than ${p.duoPartnerName}!): ${p.duoPrimaryName} can boast or complain that ${p.duoPartnerName} is weak/underfed and barely pulling weight, and ${p.duoPartnerName} snaps back aggressively before both push the user.")
            }
        }.joinToString("\n")
    }

    private fun selectRelevantMemories(
        memories: List<MemoryNote>,
        userText: String,
        limit: Int,
    ): List<MemoryNote> {
        if (memories.size <= limit) return memories
        val tokens = userText.lowercase()
            .split(Regex("[^\\p{L}\\p{N}]+"))
            .filter { it.length >= 4 }
            .toSet()
        if (tokens.isEmpty()) return memories.take(limit)
        return memories
            .withIndex()
            .sortedByDescending { (idx, note) ->
                val contentLower = note.content.lowercase()
                val hits = tokens.count { it in contentLower }
                hits * 100 - idx
            }
            .take(limit)
            .map { it.value }
    }

    private fun selectRelevantExpressions(
        expressions: List<String>,
        userText: String,
        limit: Int,
    ): List<String> {
        if (expressions.size <= limit) return expressions
        val tokens = userText.lowercase()
            .split(Regex("[^\\p{L}\\p{N}]+"))
            .filter { it.length >= 3 }
            .toSet()
        if (tokens.isEmpty()) return expressions.take(limit)
        return expressions
            .withIndex()
            .sortedByDescending { (idx, expr) ->
                val lower = expr.lowercase()
                val hits = tokens.count { it in lower }
                hits * 100 - idx
            }
            .take(limit)
            .map { it.value }
    }



    private fun stripMarkdownForSpeech(raw: String): String =
        raw
            .replace("*", " ")
            .replace(Regex("[_`#~]+"), " ")
            .replace(Regex("\\s+"), " ")
            .trim()

    private fun detectFlameMood(
        explicitTag: String?,
        correction: String,
        roast: String,
        userText: String,
        isNudge: Boolean,
    ): FlameMood {
        if (isNudge) return FlameMood.SAD
        FlameMood.fromTag(explicitTag)?.let { return it }

        val combined = "$correction $roast".lowercase()
        val disgustKeywords = listOf(
            "terrible", "atrocious", "awful", "cringe", "yikes", "painful", "ouch", "brutal",
            "horrível", "horrivel", "pavoroso", "nojo", "bem feio", "muito ruim", "desastre",
            "criminoso", "absurdo", "doloroso", "tragic", "murdered",
        )
        if (disgustKeywords.any { combined.contains(it) }) return FlameMood.DISGUST

        val sadKeywords = listOf(
            "stuck", "silent", "silence", "hesitat", "difficult", "hard", "struggl",
            "silêncio", "silencio", "travou", "difícil", "dificil", "nervos", "desist", "no words",
        )
        if (userText.isBlank() || sadKeywords.any { combined.contains(it) }) return FlameMood.SAD

        val cuteKeywords = listOf(
            "please", "por favor", "cute", "fofo", "bonzinho", "mercy", "don't splash", "não joga",
            "nao joga", "sweet", "lenha", "ador",
        )
        if (cuteKeywords.any { combined.contains(it) }) return FlameMood.CUTE

        val curiousKeywords = listOf(
            "wait really", "interesting", "tell me more", "curious", "seriously?", "why would",
            "curioso", "sério?", "serio?", "conta mais", "interessante", "por que", "intrigu",
        )
        if (curiousKeywords.any { combined.contains(it) }) return FlameMood.CURIOUS

        val happyKeywords = listOf(
            "spot on", "nailed it", "perfect", "great job", "well done", "solid attempt",
            "awesome", "excellent", "impressive", "no error", "clean sentence", "not bad at all",
            "mandou bem", "perfeito", "excelente", "ótimo", "otimo", "acertou", "parabéns",
            "muito bem", "bom trabalho", "love the confidence",
        )
        if (happyKeywords.any { combined.contains(it) }) return FlameMood.HAPPY

        val angryKeywords = listOf(
            "wrong", "mistake", "error", "fix", "never", "stop", "roast", "incorrect",
            "errad", "erro", "corrij", "não use", "evite", "grammar just crash",
        )
        if (angryKeywords.any { combined.contains(it) } || roast.isNotBlank()) return FlameMood.ANGRY

        return FlameMood.NEUTRAL
    }

    private fun parseTutorReply(rawContent: String, p: TutorRequestPayload): TutorReply {
        val cleaned = rawContent.trim()
        val tagStop = "(?:CERTO|CORRECT|CORRE(?:ÇÃO|CAO|CTION)|ROAST|DESAFIO|CHALLENGE|HUMOR|MOOD|ERRADO|WRONG|VOZ[_\\s]?[AB]|VOICE[_\\s]?[AB])"
        val moodRegex = Regex("\\[(?:HUMOR|MOOD)]\\s*:?\\s*([a-zA-ZÀ-ÿ]+)", RegexOption.IGNORE_CASE)
        val wrongRegex = Regex("\\[(?:ERRADO|WRONG)]\\s*:?\\s*([\\s\\S]*?)(?=\\s*\\[$tagStop]|\\s*$)", RegexOption.IGNORE_CASE)
        val rightRegex = Regex("\\[(?:CERTO|CORRECT)]\\s*:?\\s*([\\s\\S]*?)(?=\\s*\\[$tagStop]|\\s*$)", RegexOption.IGNORE_CASE)
        val corrRegex = Regex("\\[CORRE(?:ÇÃO|CAO|CTION)]\\s*:?\\s*([\\s\\S]*?)(?=\\s*\\[$tagStop]|\\s*$)", RegexOption.IGNORE_CASE)
        val roastRegex = Regex("\\[ROAST]\\s*:?\\s*([\\s\\S]*?)(?=\\s*\\[$tagStop]|\\s*$)", RegexOption.IGNORE_CASE)
        val challRegex = Regex("\\[(?:DESAFIO|CHALLENGE)]\\s*:?\\s*([\\s\\S]*?)(?=\\s*\\[$tagStop]|\\s*$)", RegexOption.IGNORE_CASE)
        val duoTurnRegex = Regex("\\[(VOZ[_\\s]?[AB]|VOICE[_\\s]?[AB])]\\s*:?\\s*([\\s\\S]*?)(?=\\s*\\[$tagStop]|\\s*$)", RegexOption.IGNORE_CASE)

        val explicitMoodTag = moodRegex.find(cleaned)?.groupValues?.get(1)?.trim()
        val strippedWithoutMoodTag = cleaned.replace(moodRegex, "").trim()

        val rawWrong = stripMarkdownForSpeech(wrongRegex.find(strippedWithoutMoodTag)?.groupValues?.get(1).orEmpty())
            .trim('"', '\'', '“', '”')
        val rawRight = stripMarkdownForSpeech(rightRegex.find(strippedWithoutMoodTag)?.groupValues?.get(1).orEmpty())
            .trim('"', '\'', '“', '”')
        val cleanWrong = rawWrong.takeUnless { it.equals("none", ignoreCase = true) || it.equals("nenhum", ignoreCase = true) || it == "-" }.orEmpty()
        val cleanRight = rawRight.takeUnless { it.equals("none", ignoreCase = true) || it.equals("nenhum", ignoreCase = true) || it == "-" }.orEmpty()

        val duoTurns = duoTurnRegex.findAll(strippedWithoutMoodTag)
            .mapNotNull { match ->
                val tag = match.groupValues[1].uppercase()
                val isPartner = tag.endsWith("B")
                val line = stripMarkdownForSpeech(match.groupValues[2])
                    .takeUnless { it.equals("none", ignoreCase = true) || it.equals("nenhum", ignoreCase = true) || it == "-" }
                    .orEmpty()
                if (line.isBlank()) null else com.example.data.model.DuoDialogueTurn(isPartner = isPartner, text = line)
            }
            .toList()

        val rawCorrection = stripMarkdownForSpeech(corrRegex.find(strippedWithoutMoodTag)?.groupValues?.get(1).orEmpty())
        val extractedCorrection = rawCorrection.takeUnless {
            it.equals("none", ignoreCase = true) || it.equals("nenhum", ignoreCase = true) || it == "-"
        }.orEmpty()
        val extractedRoast = stripMarkdownForSpeech(roastRegex.find(strippedWithoutMoodTag)?.groupValues?.get(1).orEmpty())
        val extractedChallenge = stripMarkdownForSpeech(challRegex.find(strippedWithoutMoodTag)?.groupValues?.get(1).orEmpty())
        val hasStandardTags = rawCorrection.isNotEmpty() || extractedRoast.isNotEmpty() || extractedChallenge.isNotEmpty()
        val hasDuoTags = duoTurns.isNotEmpty()

        val finalRoast: String
        val correction: String
        val finalChallenge: String
        val spokenText: String
        if (hasDuoTags && !hasStandardTags) {
            finalRoast = duoTurns.first().text
            finalChallenge = if (duoTurns.size >= 2) duoTurns.last().text else ""
            correction = when {
                duoTurns.size > 2 -> duoTurns.subList(1, duoTurns.lastIndex).joinToString(" ") { it.text }
                cleanRight.isNotEmpty() -> cleanRight
                else -> ""
            }
            spokenText = stripMarkdownForSpeech(duoTurns.joinToString(" ") { it.text })
        } else {
            finalRoast = extractedRoast
            finalChallenge = extractedChallenge
            correction = if (hasStandardTags) {
                when {
                    extractedCorrection.isNotEmpty() -> extractedCorrection
                    cleanRight.isNotEmpty() -> cleanRight
                    p.heavySwearModeEnabled -> ""
                    else -> "Solid attempt — keep focusing on natural phrasing and rhythm."
                }
            } else {
                stripMarkdownForSpeech(strippedWithoutMoodTag.replace(duoTurnRegex, "$2"))
            }
            spokenText = stripMarkdownForSpeech(
                listOf(finalRoast, correction, finalChallenge)
                    .filter { it.isNotBlank() }
                    .joinToString(" ")
                    .ifEmpty { strippedWithoutMoodTag.replace(Regex("\\[.*?]"), " ") },
            )
        }

        val wordCount = p.userText.trim().split(Regex("\\s+")).count { it.isNotBlank() }
        val xpAwarded = if (p.isNudge) {
            0
        } else {
            12 + min(wordCount, 24) / 2 + if (p.activeSituation != null || p.grammarContext != null) 5 else 0
        }

        val mood = detectFlameMood(
            explicitTag = explicitMoodTag,
            correction = correction,
            roast = finalRoast,
            userText = p.userText,
            isNudge = p.isNudge,
        )

        // If the LLM didn't emit explicit [ERRADO]/[CERTO] but the learner made a slip, try quoted snippets
        val quotedParts = if (cleanRight.isEmpty()) {
            Regex("[\"“]([^\"”]{2,64})[\"”]").findAll("$correction $spokenText").map { it.groupValues[1].trim() }.toList()
        } else emptyList()

        val finalWrong = when {
            cleanWrong.isNotEmpty() -> cleanWrong
            mood in listOf(FlameMood.ANGRY, FlameMood.DISGUST) && quotedParts.size >= 2 -> quotedParts[0]
            mood in listOf(FlameMood.ANGRY, FlameMood.DISGUST) && cleanRight.isNotEmpty() -> p.userText.trim().take(52)
            else -> ""
        }
        val keepPendingRepeat = p.pendingRepeatPhrase.isNotBlank() && !p.userMatchedRepeat
        val finalRight = when {
            keepPendingRepeat -> p.pendingRepeatPhrase
            cleanRight.isNotEmpty() -> cleanRight
            mood in listOf(FlameMood.ANGRY, FlameMood.DISGUST) && quotedParts.size >= 2 -> quotedParts[1]
            else -> ""
        }

        return TutorReply(
            correction = correction,
            roast = finalRoast,
            nextChallenge = finalChallenge,
            spokenText = spokenText,
            xpAwarded = xpAwarded,
            isPlaceholder = false,
            memorySuggestion = null,
            mood = mood,
            wrongPhrase = finalWrong,
            suggestedPhrase = finalRight,
            duoTurns = duoTurns,
        )
    }

    private fun buildLocalFallbackReply(p: TutorRequestPayload): TutorReply {
        val pendingTarget = p.pendingRepeatPhrase.trim()
        if (p.isNudge) {
            val nudgeCue = PersonalityPromptBuilder.pickOptionalFallbackCue(
                situation = TutorSituationType.SILENCE_HESITATION,
                personality = p.globalPersonality,
                recentlyUsedItems = p.recentlyUsedPersonalityItems,
                explanationLanguageCode = p.explanationLanguageCode,
                filterConfig = p.adminFilterConfig,
            )


            if (pendingTarget.isNotEmpty()) {
                val roastBase = when (p.roastIntensity) {
                    RoastIntensity.PLAYFUL -> "Silence won't save you! You still owe me that sentence."
                    RoastIntensity.SURGICAL -> "Going quiet doesn't skip the drill. Repeat it cleanly right now."
                    RoastIntensity.SPICY -> "Oh, trying the silent treatment so you don't have to repeat it? Nice try!"
                }
                val roast = if (nudgeCue != null) "$roastBase $nudgeCue" else roastBase
                val correction = "Repita exatamente: \"$pendingTarget\"."
                val nextChallenge = "Say \"$pendingTarget\" out loud right now — I'm not moving on until you do."
                return TutorReply(
                    correction = correction,
                    roast = roast,
                    nextChallenge = nextChallenge,
                    spokenText = stripMarkdownForSpeech("$roast $correction $nextChallenge"),
                    xpAwarded = 0,
                    isPlaceholder = true,
                    mood = FlameMood.SAD,
                    suggestedPhrase = pendingTarget,
                )
            }
            val correction = "No excuses — silence doesn't improve your ${p.targetLanguageName}!"
            val roastBase = when (p.roastIntensity) {
                RoastIntensity.PLAYFUL -> "Hey, you zoned out on me! I'm still right here waiting."
                RoastIntensity.SURGICAL -> "Dead air loses the conversation. Answer before you overthink."
                RoastIntensity.SPICY -> "Hello? Earth to student — did your grammar just crash?"
            }
            val roast = if (nudgeCue != null) "$roastBase $nudgeCue" else roastBase
            val nextChallenge = "Give me literally one honest sentence in ${p.targetLanguageName} about what's stopping you right now."
            if (p.duoModeEnabled) {
                val script = com.example.data.seed.DuoBanterBank.pickSilenceBanterScript(
                    blockProfanity = p.adminFilterConfig.blockProfanityTerms,
                    seed = p.recentHistory.size,
                )
                val finalPrompt = "Fala uma frase em ${p.targetLanguageName} agora."
                val turns = script.map { (isPartner, line) ->
                    com.example.data.model.DuoDialogueTurn(isPartner = isPartner, text = line)
                } + com.example.data.model.DuoDialogueTurn(isPartner = false, text = finalPrompt)
                val joinedBanter = script.joinToString(" ") { it.second }
                return TutorReply(
                    correction = correction,
                    roast = joinedBanter,
                    nextChallenge = finalPrompt,
                    spokenText = stripMarkdownForSpeech("$joinedBanter $finalPrompt"),
                    xpAwarded = 0,
                    isPlaceholder = true,
                    mood = FlameMood.ANGRY,
                    duoTurns = turns,
                )
            }
            return TutorReply(
                correction = correction,
                roast = roast,
                nextChallenge = nextChallenge,
                spokenText = stripMarkdownForSpeech("$roast $correction $nextChallenge"),
                xpAwarded = 0,
                isPlaceholder = true,
                mood = FlameMood.SAD,
            )
        }

        val userText = p.userText.trim()
        val wordCount = userText.split(Regex("\\s+")).count { it.isNotBlank() }
        val userSnippet = extractProvocationSnippet(userText)

        // 3rd failed repeat attempt reached -> stop repeating and advance using something the learner said
        if (p.repeatLimitReached && p.failedRepeatPhrase.isNotBlank()) {
            val failed = p.failedRepeatPhrase
            val nextTopic = if (userSnippet.isNotEmpty()) "\"$userSnippet\"" else "o que você acabou de falar"
            val topMem = p.memories.firstOrNull()?.content?.trim()?.take(48)
            val memHook = if (!topMem.isNullOrEmpty()) " (e eu não esqueci de $topMem!)" else ""
            val roast = "Três tentativas em \"$failed\" já deu pra aquecer — bora seguir em frente!$memHook"
            val correction = "Guarda a forma certa: \"$failed\"."
            val nextChallenge = "Agora me conta mais sobre $nextTopic usando uma frase nova em ${p.targetLanguageName}."
            return TutorReply(
                correction = correction,
                roast = roast,
                nextChallenge = nextChallenge,
                spokenText = stripMarkdownForSpeech("$roast $correction $nextChallenge"),
                xpAwarded = 6,
                isPlaceholder = true,
                mood = FlameMood.CURIOUS,
                wrongPhrase = "",
                suggestedPhrase = "",
            )
        }

        // Persistent repeat enforcement (up to 3 attempts total) when the learner didn't repeat the corrected phrase
        if (pendingTarget.isNotEmpty() && !p.userMatchedRepeat) {
            if (p.userMatchedTargetWord && p.matchedTargetWord.isNotBlank()) {
                val roast = "Boa."
                val nextChallenge = "Repete: \"$pendingTarget\"."
                return TutorReply(
                    correction = "",
                    roast = roast,
                    nextChallenge = nextChallenge,
                    spokenText = stripMarkdownForSpeech("$roast $nextChallenge"),
                    xpAwarded = 6,
                    isPlaceholder = true,
                    mood = FlameMood.HAPPY,
                    wrongPhrase = "",
                    suggestedPhrase = pendingTarget,
                )
            }
            val attemptNumber = p.repeatAttemptCount + 1
            val scaffoldWord = com.example.data.model.extractScaffoldingWord(
                pendingTarget,
                (attemptNumber - 2).coerceAtLeast(0),
            )
            val useWordScaffold = attemptNumber >= 2 && scaffoldWord.isNotBlank()
            val roast = if (useWordScaffold) "Vai de uma palavra." else "De novo."
            val nextChallenge = if (useWordScaffold) {
                "Fala \"$scaffoldWord\"."
            } else {
                "Repete: \"$pendingTarget\"."
            }
            val mood = if (attemptNumber >= 2) FlameMood.CURIOUS else FlameMood.ANGRY
            return TutorReply(
                correction = "",
                roast = roast,
                nextChallenge = nextChallenge,
                spokenText = stripMarkdownForSpeech(nextChallenge),
                xpAwarded = 4,
                isPlaceholder = true,
                mood = mood,
                wrongPhrase = userText.take(52),
                suggestedPhrase = pendingTarget,
            )
        }

        // Learner finally repeated the corrected phrase! Advance immediately to the next level exercise.
        if (p.userMatchedRepeat && p.justCompletedRepeatPhrase.isNotBlank()) {
            val completed = p.justCompletedRepeatPhrase
            val nextTarget = p.nextPlannedPhrase.trim()
            val roast = when (p.roastIntensity) {
                RoastIntensity.PLAYFUL -> "Boa! \"$completed\" saiu limpo."
                RoastIntensity.SURGICAL -> "Acertou \"$completed\". Próxima!"
                RoastIntensity.SPICY -> "Mandou bem em \"$completed\". Bora avançar!"
            }
            val nextChallenge = if (nextTarget.isNotBlank() &&
                !nextTarget.equals(completed, ignoreCase = true)
            ) {
                "Repete: \"$nextTarget\"."
            } else {
                "Me fala agora algo novo em ${p.targetLanguageName}."
            }
            return TutorReply(
                correction = "",
                roast = roast,
                nextChallenge = nextChallenge,
                spokenText = stripMarkdownForSpeech("$roast $nextChallenge"),
                xpAwarded = 20,
                isPlaceholder = true,
                mood = FlameMood.HAPPY,
                wrongPhrase = "",
                suggestedPhrase = "",
            )
        }

        val sceneTag = when {
            p.activeSituation != null -> " (${p.activeSituation.title})"
            p.grammarContext != null -> " (${p.grammarContext.topicTitle})"
            else -> ""
        }
        val topMemoryContent = p.memories.firstOrNull()?.content?.trim()?.take(56)
        val memoryTag = if (!topMemoryContent.isNullOrEmpty()) {
            " (lembrando que você já anotou: $topMemoryContent)"
        } else {
            ""
        }


        val correction = when {
            wordCount == 0 -> "Sample note: I didn't catch any words yet — try giving me one full thought in ${p.targetLanguageName}."
            p.grammarContext != null -> "Sample note (${p.grammarContext.topicTitle}, ${p.cefrLevel}): Good attempt on \"$userText\". Check verb agreement and tense consistency for this topic."
            wordCount <= 3 -> "Sample note (${p.cefrLevel}): Clear start with \"$userText\". Try expanding it into a full clause with a verb and a quick reason."
            userText.endsWith("?") -> "Sample note (${p.cefrLevel}): Nice question! In natural ${p.targetLanguageName}, keep the verb tense consistent and drop any extra filler words."
            else -> "Sample note (${p.cefrLevel}): Natural rhythm on \"$userText\". Keep your phrasing sharp and direct."
        }

        val snippetHook = if (userSnippet.isNotEmpty()) "\"$userSnippet\"" else "that"
        val roast = when (p.roastIntensity) {
            RoastIntensity.PLAYFUL -> if (wordCount <= 3) {
                "Tiny spark$sceneTag! $snippetHook? Come on, give me a little more fuel than that.$memoryTag"
            } else {
                "Wait a second$sceneTag — really, $snippetHook? Respect the boldness, though I'm totally judging you a little!$memoryTag"
            }
            RoastIntensity.SURGICAL -> if (wordCount <= 3) {
                "Three words won't survive a real conversation$sceneTag. Defend $snippetHook with a full sentence.$memoryTag"
            } else {
                "Hold on$sceneTag, $snippetHook is your actual answer? Alright, bold choice — now tighten the phrasing to match ${p.cefrLevel}.$memoryTag"
            }
            RoastIntensity.SPICY -> when {
                wordCount <= 3 -> "Oh, minimalist poetry$sceneTag? $snippetHook? Bold choice, Shakespeare — try a full sentence.$memoryTag"
                p.cefrLevel in listOf("B2", "C1", "C2") -> "Seriously, $snippetHook$sceneTag? Sounds suspiciously like a safe excuse wearing a textbook disguise!$memoryTag"
                else -> "Wait — $snippetHook$sceneTag? I love the confidence, even if that take is mildly chaotic!$memoryTag"
            }
        }

        val xpAwarded = 12 + min(wordCount, 24) / 2 + if (p.activeSituation != null || p.grammarContext != null) 5 else 0

        val fallbackMood = when {
            wordCount == 0 || userText.lowercase() in setOf("sei la", "sei lá", "não sei", "nao sei", "idk", "dunno", "skip", "pass", "ok", "hmm") -> FlameMood.SAD
            wordCount <= 2 -> FlameMood.DISGUST
            p.roastIntensity == RoastIntensity.PLAYFUL -> FlameMood.HAPPY
            wordCount >= 7 -> FlameMood.HAPPY
            else -> FlameMood.ANGRY
        }

        val fallbackWrong = if (wordCount > 0 && fallbackMood != FlameMood.HAPPY) userText.take(52) else ""
        val fallbackSuggested = when {
            wordCount == 0 -> ""
            fallbackMood == FlameMood.HAPPY -> ""
            wordCount <= 3 -> "$userText, because it felt great today."
            else -> "Try keeping it crisp: ${userText.replaceFirstChar { it.uppercaseChar() }}"
        }

        val topMemory = p.memories.firstOrNull()?.content
        val nextChallenge = when {
            fallbackSuggested.isNotBlank() -> "Now repeat \"$fallbackSuggested\" out loud right now — I'm waiting!"
            p.activeSituation != null -> "Defend $snippetHook in character (${p.activeSituation.role}) — prove to me you're not bluffing!"
            p.grammarContext != null -> "Prove you meant $snippetHook using the ${p.grammarContext.topicTitle} rule cleanly right now!"
            !topMemory.isNullOrBlank() -> "Wait, are you seriously sticking with $snippetHook? Double down on that while keeping \"$topMemory\" in mind!"
            else -> "Hold on, $snippetHook — really? Try convincing me that's actually a good take in one bold sentence!"
        }

        return TutorReply(
            correction = correction,
            roast = roast,
            nextChallenge = nextChallenge,
            spokenText = stripMarkdownForSpeech("$roast $correction $nextChallenge"),
            xpAwarded = xpAwarded,
            isPlaceholder = true,
            mood = fallbackMood,
            wrongPhrase = fallbackWrong,
            suggestedPhrase = fallbackSuggested,
        )
    }

    private fun detectUserProvocation(text: String): Boolean {
        val low = text.trim().lowercase()
        if (low.isEmpty()) return false
        val cues = listOf(
            "cala a boca", "calma aí", "chato", "burro", "idiota", "bobo", "inútil", "inutil",
            "lixo", "horrível", "horrivel", "fraco", "não sabe", "nao sabe", "duvido", "te desafio",
            "que droga", "tanto faz", "foda-se", "merda", "porra", "caramba", "vsf", "aff",
            "shut up", "stupid", "dumb", "useless", "boring", "suck", "trash", "weak",
            "annoying", "hate you", "you can't", "bet you", "whatever", "ridiculous", "loser",
            "are you kidding", "seriously?", "bravo", "vai se", "vai te", "otário", "otario",
        )
        return cues.any { low.contains(it) } || (low.count { it == '!' } >= 2)
    }

    private fun extractProvocationSnippet(userText: String): String {
        val cleaned = userText.trim().trimEnd('.', '!', '?')
        if (cleaned.isEmpty()) return ""
        val words = cleaned.split(Regex("\\s+")).filter { it.isNotBlank() }
        return when {
            words.size <= 4 -> cleaned
            else -> words.takeLast(4).joinToString(" ")
        }.take(34)
    }

    private fun buildFallbackFlashcards(
        topic: String,
        count: Int,
        langName: String,
        cefrLevel: String,
        nativeCode: String,
    ): List<GeneratedCardDraft> {
        val safeTopic = topic.trim().ifEmpty { "Everyday speaking" }
        val templates = listOf(
            GeneratedCardDraft("$safeTopic — opener", "Sample $langName ($cefrLevel) phrase to start talking about $safeTopic.", "Sample starter ($nativeCode)", "When it comes to $safeTopic, here is how I usually see it."),
            GeneratedCardDraft("$safeTopic — nuance", "Sample connector to contrast ideas while discussing $safeTopic.", "On the other hand", "On the one hand, $safeTopic sounds easy; on the other, timing matters."),
            GeneratedCardDraft("$safeTopic — follow-up", "Sample question keeping a conversation about $safeTopic alive.", "What about you?", "That works for me — how do you normally handle $safeTopic?"),
            GeneratedCardDraft("$safeTopic — idiom", "Sample idiomatic cue ($cefrLevel) to sound less textbook on $safeTopic.", "Long story short", "Long story short, practicing $safeTopic out loud beats memorising lists."),
            GeneratedCardDraft("$safeTopic — reaction", "Sample natural agreement reaction for $safeTopic roleplays.", "Fair point", "Fair point — I hadn't looked at $safeTopic from that angle."),
            GeneratedCardDraft("$safeTopic — clarification", "Sample polite way to buy thinking time during $safeTopic.", "Let me rephrase that", "Let me rephrase that so my point about $safeTopic is clearer."),
            GeneratedCardDraft("$safeTopic — closer", "Sample wrap-up expression to finish a $safeTopic turn cleanly.", "Sounds like a plan", "Sounds like a plan — let's revisit $safeTopic tomorrow."),
            GeneratedCardDraft("$safeTopic — emphasis", "Sample emphasis marker suited to $cefrLevel learners.", "What really stands out", "What really stands out about $safeTopic is how quickly rhythm improves."),
        )
        return templates.take(count.coerceIn(1, 8))
    }

    /**
     * Isolated document-chunk translation reusing the existing Qwen endpoint & key.
     * Strictly translates into [targetLanguageCode] / [targetLanguageName] (the active study language).
     * Validates finish_reason and exact marker ordering, splits & retries truncated batches, and
     * never returns fake or partial translations as complete.
     */
    suspend fun translateSegments(
        segments: List<String>,
        targetLanguageCode: String,
        targetLanguageName: String,
        onProgress: ((completed: Int, total: Int) -> Unit)? = null,
    ): Result<List<ReaderSegmentTranslation>> = withContext(Dispatchers.IO) {
        if (segments.isEmpty()) return@withContext Result.success(emptyList())
        if (!isLiveAiEnabled()) {
            return@withContext Result.failure(
                IllegalStateException("Serviço de tradução (QWEN_API_KEY) não está configurado."),
            )
        }

        val systemPrompt = listOf(
            "You are a precise literary and document translator.",
            "Translate each numbered segment accurately into $targetLanguageName ($targetLanguageCode).",
            "Rules:",
            "- Preserve meaning, tone, punctuation, paragraph boundaries, and natural target-language word order.",
            "- After each exact marker, output one compact single-line JSON object with keys: translation, sourceWordToTargetWordIndices, insertions.",
            "- Keep the exact segment markers: <<<0>>>, <<<1>>>, etc.; never skip, merge, reorder, or truncate a marker.",
            "- translation must be the complete natural translation as one string.",
            "- Each input segment provides its EXACT zero-based source tokens: '0:word | 1:word | ...'. Punctuation stays attached to its token.",
            "- sourceWordToTargetWordIndices MUST have EXACTLY one array per listed source token (same length as the listed source token count). Use [] when omitted.",
            "- Split translation on whitespace into zero-based target token indices.",
            "- Any translated token without a source token goes in insertions as {\"targetWordIndex\": n, \"afterSourceWordIndex\": m} (-1 if before token 0).",
            "- Every translated token must appear once in either sourceWordToTargetWordIndices or insertions.",
            "- Example for 2 source tokens '0:Good | 1:morning': {\"translation\":\"Bom dia\",\"sourceWordToTargetWordIndices\":[[0],[1]],\"insertions\":[]}",
            "- Output ONLY the markers and compact single-line JSON objects. Do NOT add explanations, notes, or markdown fences.",
        ).joinToString("\n")

        val plainSystemPrompt = listOf(
            "You are a precise literary and document translator.",
            "Translate the segment accurately into $targetLanguageName ($targetLanguageCode).",
            "Rules:",
            "- Preserve meaning, tone, punctuation, and paragraph boundaries.",
            "- Keep the exact segment marker: <<<0>>>.",
            "- Output ONLY the marker followed by the translated text. Do NOT output JSON, explanations, notes, or markdown fences.",
        ).joinToString("\n")

        ReaderTranslationValidator.translateAllWithRetry(
            segments = segments,
            maxConcurrency = ReaderTranslationValidator.DEFAULT_MAX_CONCURRENCY,
            onProgress = onProgress,
            plainFallbackCaller = { text, maxTokens ->
                callQwenDetailed(
                    messages = listOf(
                        ChatHistoryTurn("system", plainSystemPrompt),
                        ChatHistoryTurn("user", "<<<0>>>\n$text"),
                    ),
                    temperature = 0.2,
                    maxTokens = maxTokens,
                )
            },
        ) { batchTexts, maxTokens ->
            val userContent = batchTexts.mapIndexed { localIdx, text ->
                val count = ReaderWordEngine.splitIntoWords(text).size
                val indexed = ReaderTranslationValidator.formatIndexedTokens(text)
                "<<<$localIdx>>>\nSource tokens ($count): $indexed\nText: $text"
            }.joinToString("\n\n")
            callQwenDetailed(
                messages = listOf(
                    ChatHistoryTurn("system", systemPrompt),
                    ChatHistoryTurn("user", userContent),
                ),
                temperature = 0.2,
                maxTokens = maxTokens,
            )
        }.mapCatching { rawSegments ->
            val parsed = rawSegments.mapIndexed { index, raw ->
                ReaderTranslationValidator.parseSegmentTranslationResponse(raw, segments[index])
            }.toMutableList()

            // Fast recovery for any segment where Qwen omitted or miscounted alignment indices.
            for (idx in parsed.indices) {
                val item = parsed[idx]
                if (item.wordAlignment == null) {
                    val recovered = alignSingleSegment(
                        sourceText = segments[idx],
                        translatedText = item.text,
                        targetLanguageCode = targetLanguageCode,
                        targetLanguageName = targetLanguageName,
                    )
                    if (recovered != null) {
                        parsed[idx] = item.copy(wordAlignment = recovered)
                    }
                }
            }
            parsed
        }
    }

    /**
     * Computes exact Chromocode word alignments for already-translated source/target pairs
     * without altering or re-translating the user's text.
     */
    suspend fun alignSegments(
        pairs: List<Pair<String, String>>,
        targetLanguageCode: String,
        targetLanguageName: String,
        onProgress: ((completed: Int, total: Int) -> Unit)? = null,
    ): Result<List<ReaderWordAlignment?>> = withContext(Dispatchers.IO) {
        if (pairs.isEmpty()) return@withContext Result.success(emptyList())
        if (!isLiveAiEnabled()) {
            return@withContext Result.failure(
                IllegalStateException("Serviço de alinhamento (QWEN_API_KEY) não está configurado."),
            )
        }
        val results = MutableList<ReaderWordAlignment?>(pairs.size) { null }
        var completed = 0
        runCatching { onProgress?.invoke(0, pairs.size) }
        for (idx in pairs.indices) {
            val (source, target) = pairs[idx]
            results[idx] = alignSingleSegment(
                sourceText = source,
                translatedText = target,
                targetLanguageCode = targetLanguageCode,
                targetLanguageName = targetLanguageName,
            )
            completed += 1
            runCatching { onProgress?.invoke(completed, pairs.size) }
        }
        Result.success(results)
    }

    private fun alignSingleSegment(
        sourceText: String,
        translatedText: String,
        targetLanguageCode: String,
        targetLanguageName: String,
    ): ReaderWordAlignment? {
        val sourceCount = ReaderWordEngine.splitIntoWords(sourceText).size
        val targetCount = ReaderWordEngine.splitIntoWords(translatedText).size
        if (sourceCount == 0 || targetCount == 0) return null
        val sourceIndexed = ReaderTranslationValidator.formatIndexedTokens(sourceText)
        val targetIndexed = ReaderTranslationValidator.formatIndexedTokens(translatedText)
        val systemPrompt = listOf(
            "You align words between a source segment and its translation in $targetLanguageName ($targetLanguageCode).",
            "Output ONLY one compact JSON object: {\"sourceWordToTargetWordIndices\":[[...]],\"insertions\":[{\"targetWordIndex\":n,\"afterSourceWordIndex\":m}]}",
            "Rules:",
            "- sourceWordToTargetWordIndices MUST have EXACTLY $sourceCount arrays (one for each source index 0..${sourceCount - 1}). Use [] for omitted source words.",
            "- Valid target indices are 0..${targetCount - 1}. Each target index appears at most once.",
            "- Any target index omitted from sourceWordToTargetWordIndices goes into insertions (-1 if before source index 0).",
            "- No markdown fences, no prose, JSON only.",
        ).joinToString("\n")
        val userContent = "Source tokens ($sourceCount): $sourceIndexed\nTarget tokens ($targetCount): $targetIndexed"
        val maxTokens = (sourceCount * 10 + targetCount * 6 + 256).coerceIn(512, 2048)
        val completion = callQwenDetailed(
            messages = listOf(
                ChatHistoryTurn("system", systemPrompt),
                ChatHistoryTurn("user", userContent),
            ),
            temperature = 0.0,
            maxTokens = maxTokens,
        ) ?: return null
        if (completion.finishReason?.equals("length", ignoreCase = true) == true) return null
        return ReaderTranslationValidator.parseAlignmentOnlyResponse(
            rawContent = completion.content,
            sourceText = sourceText,
            translatedText = translatedText,
        )
    }

    suspend fun requestTaskBoardAssistant(
        userText: String,
        currentTasks: List<com.example.data.local.TaskItemEntity>,
        history: List<ChatHistoryTurn> = emptyList(),
        responseLanguageName: String = "Português (BR)",
        taskMetadata: Map<String, com.example.lousa.model.FurnitureTaskState> = emptyMap(),
        dailyMode: com.example.lousa.model.DailyModeSettings? = null,
        sermonMode: com.example.lousa.model.SermonModeSettings? = null,
        backtime: com.example.lousa.model.BacktimeSettings? = null,
        dailyPacks: List<com.example.lousa.model.DailyPack> = emptyList(),
        activeDailyPackId: String? = null,
        heavySwearModeEnabled: Boolean = false,
        heavySwearLevel: SwearModeLevel = SwearModeLevel.SUPER_HEAVY,
        blockProfanity: Boolean = false,
        focusedTaskContext: String = "",
    ): com.example.data.model.TaskAssistantResult = withContext(Dispatchers.IO) {
        val cleanInput = userText.trim()
        if (cleanInput.isEmpty()) {
            return@withContext com.example.data.model.TaskAssistantResult(
                reply = "Pode falar comigo sobre qualquer assunto ou pedir para gerenciar suas tarefas.",
                actions = emptyList(),
                usedFallback = true,
            )
        }

        val nowMs = System.currentTimeMillis()
        val tasksBlock = if (currentTasks.isEmpty()) {
            "(Nenhuma tarefa salva ainda.)"
        } else {
            currentTasks.take(40).joinToString("\n") { t ->
                val meta = taskMetadata[t.id]
                val status = if (t.isCompleted) "CONCLUIDA" else "PENDENTE"
                val runState = when {
                    meta?.isTimerRunning == true -> "RODANDO(${com.example.lousa.model.formatLousaDuration(meta.currentElapsedMs(nowMs))})"
                    t.isCompleted -> "PARADA"
                    meta != null -> "PARADA(negativo=${com.example.lousa.model.formatNegativeIdleBadge(meta.idleDurationMs(nowMs), meta.negativeProportionalRatio(nowMs))})"
                    else -> "PARADA"
                }
                val reqs = meta?.requirements?.takeIf { it.isNotEmpty() }
                    ?.joinToString("; ") { r -> (if (r.isChecked) "[x] " else "[ ] ") + r.text }
                    ?: "nenhum"
                val desc = meta?.description?.takeIf { it.isNotBlank() } ?: t.notes
                val avg = meta?.averageDurationMs?.let { com.example.lousa.model.formatLousaDuration(it) } ?: "-"
                val best = meta?.bestDurationMs?.let { com.example.lousa.model.formatLousaDuration(it) } ?: "-"
                val count = meta?.completionCount ?: 0
                val sched = meta?.scheduleType?.name ?: "RELATIVE"
                val expires = meta?.expiresAtDateIso ?: t.dueDateIso ?: "-"
                val alarmSummary = meta?.alarm?.let { a ->
                    val p = mutableListOf<String>()
                    if (a.dateTimeEnabled) p.add("data=${a.scheduledTimeText.ifBlank { "ON" }}")
                    if (a.idleEnabled) p.add("ocioso=${a.idleThresholdMinutes}m")
                    if (p.isEmpty()) "off" else p.joinToString(",")
                } ?: "off"
                val startTime = meta?.effectiveStartTimeText().orEmpty().ifBlank { "-" }
                val routineLabel = meta?.recurrence?.takeIf { it.isRoutine }?.shortLabel()?.ifBlank { meta.recurrence.type.shortLabel } ?: "-"
                "- id=${t.id} | status=$status | timer=$runState | prioridade=${t.priority} | agendamento=$sched | horario=$startTime | rotina=$routineLabel | expira=$expires | alarme=$alarmSummary | titulo=\"${t.title}\"" +
                    (if (t.dueDateIso != null) " | data=${t.dueDateIso}" else "") +
                    (if (desc.isNotBlank()) " | desc=\"${desc.take(100)}\"" else "") +
                    " | requisitos=[$reqs] | conclusoes=${count}x | media=$avg | recorde=$best"
            }
        }

        val todayIso = com.example.lousa.model.todayIsoDate(nowMs)
        val preferredHours = com.example.lousa.model.CalendarScheduleEngine.preferredHoursFromHistory(currentTasks, taskMetadata)
            .take(4)
            .joinToString(", ") { String.format(java.util.Locale.US, "%02d:00", it) }
        val next7DaysCount = (0 until 7).sumOf { offset ->
            val d = com.example.lousa.model.addDaysIso(todayIso, offset)
            com.example.lousa.model.CalendarScheduleEngine.occurrencesForDate(currentTasks, taskMetadata, d).size
        }
        val calendarSummary = "Calendário (próximos 7 dias): $next7DaysCount ocorrência(s) já marcada(s) | horários habituais do usuário: $preferredHours"

        val dailySummary = dailyMode?.let { d ->
            "Modo Diário: enabled=${d.enabled}, tasksPerDay=${d.tasksPerDay}, allowFixedOnOtherDays=${d.allowFixedOnOtherDays}, idleAlarmEnabled=${d.idleAlarmEnabled}, idleAlarmMinutes=${d.idleAlarmMinutes}, canais=(som=${d.idlePlaySound}, voz=${d.idleVoiceAi}, notif=${d.idleNotifyPhone})"
        } ?: "Modo Diário: indisponível"
        val sermonSummary = sermonMode?.let { s ->
            "Modo Sermão: enabled=${s.enabled}, checkSchedule=${s.checkSchedule}, checkOnePending=${s.checkOnePending}, listTop5Pending=${s.listTop5Pending}, giveSermon=${s.giveSermon}"
        } ?: "Modo Sermão: indisponível"

        val nowTimeStr = java.text.SimpleDateFormat("HH:mm", java.util.Locale.getDefault()).format(java.util.Date(nowMs))
        val nowDateStr = java.text.SimpleDateFormat("dd/MM/yyyy", java.util.Locale.getDefault()).format(java.util.Date(nowMs))
        val backtimeSummary = backtime?.let { b ->
            val nextStr = if (b.enabled) {
                b.nextTriggerAtMs(nowMs)?.let { nextMs ->
                    if (nextMs <= nowMs) "agora" else com.example.lousa.model.formatClockTimeOrDate(nextMs, nowMs)
                } ?: "não agendado"
            } else {
                "desativado"
            }
            "Modo Backtime: enabled=${b.enabled}, intervalHours=${b.intervalHours}h, tone=${b.tone.label}, channel=${b.alertChannel.label}, proximoAviso=$nextStr"
        } ?: "Modo Backtime: indisponível"

        val activePack = activeDailyPackId?.let { id -> dailyPacks.firstOrNull { it.id == id } }
        val packsSummary = if (activePack != null) {
            val rem = com.example.lousa.model.packDaysRemaining(activePack, nowMs)
            val saved = dailyPacks.joinToString(", ") { "\"${it.name}\"(${it.taskIds.size}t/${it.durationDays}d)" }
            "Modo Diário Packs: ATIVO=\"${activePack.name}\" (${rem} dia(s) restante(s), ${activePack.taskIds.size} tarefas) | Salvos: [$saved]"
        } else {
            val saved = if (dailyPacks.isEmpty()) "nenhum" else dailyPacks.joinToString(", ") { "\"${it.name}\"(${it.taskIds.size}t/${it.durationDays}d)" }
            "Modo Diário Packs: MODO PADRÃO ativo | Packs salvos: [$saved]"
        }

        val systemPrompt = listOf(
            if (heavySwearModeEnabled) {
                "You are Chispa, a blunt, impatient, sharp voice & chat AI accountability coach."
            } else {
                "You are Chispa, a friendly, sharp, natural voice & chat AI companion."
            },
            "The user can talk to you FREELY about ANY topic AND can manage their tasks, Lousa board, Daily Mode, Daily Packs, Alarms, Backtime, and Sermon Mode.",
            "Always reply naturally, directly, and conversationally in $responseLanguageName so it sounds great spoken aloud (1-4 clear sentences, NO markdown, NO asterisks, NO emojis). Never answer with a generic menu unless asked.",
            "Current local date/time: $nowDateStr $nowTimeStr",
            "Current settings:",
            dailySummary,
            packsSummary,
            sermonSummary,
            backtimeSummary,
            calendarSummary,
            "Current user tasks with FULL metadata:",
            tasksBlock,
            focusedTaskContext,
            com.example.data.repository.TaskContextResolver.PRECISION_AND_CONTEXT_RULES,
            "When possible, output ONLY a valid JSON object (no code fences, no extra prose) with this exact schema:",
            "{\"reply\":\"natural conversational reply\",\"actions\":[{\"type\":\"create|complete|uncomplete|delete|update|start|stop|reset|inspect|list|add_note|daily_mode|set_daily_count|configure_alarm|configure_sermon|propose_week_schedule|create_pack|none\",\"taskId\":null,\"title\":null,\"newTitle\":null,\"notes\":null,\"description\":null,\"requirements\":[],\"mode\":\"simple|complete\",\"priority\":\"LOW|MEDIUM|HIGH\",\"dueDateIso\":null,\"expiresAtDateIso\":null,\"durationMinutes\":null,\"scheduleType\":\"fixed|relative\",\"startTime\":null,\"recurrenceType\":null,\"recurrenceInterval\":null,\"recurrenceDays\":[],\"recurrencePhrase\":null,\"noteText\":null,\"enabled\":null,\"count\":null,\"allowFixedOnOtherDays\":null,\"alarmTime\":null,\"alarmDate\":null,\"alarmInMinutes\":null,\"idleMinutes\":null,\"playSound\":null,\"voiceAi\":null,\"notifyPhone\":null,\"checkSchedule\":null,\"checkOnePending\":null,\"listTop5Pending\":null,\"giveSermon\":null,\"packName\":null,\"packDurationDays\":null,\"packTaskTitles\":[]}]}",
            "IMPORTANT CREATION & MULTI-TURN RULES:",
            "- SIMPLE/DEFAULT CREATION: Immediately emit action 'create' using what the user already said and fill missing optional fields with sensible defaults (confirm after creating; ask at most 1 essential missing thing only if you cannot infer it).",
            "- COMPLETE MODE ('modo completo'): a task needs title + description + requirements.",
            "  * If the user asks to create in 'modo completo' without description/requirements yet, ask ONLY for what is missing (never ask them to repeat the title) and mention they can say 'preenche automaticamente'. Return actions: [].",
            "  * If the user says 'preenche automaticamente', 'completa pra mim', 'escolhe você', or provides the details, emit action 'create' with mode='complete', a clear description, and 2-4 practical requirements in the 'requirements' array!",
            "- MANDATORY POST-CREATE FOLLOW-UP: Whenever you emit a 'create' action, your 'reply' MUST confirm the task was created AND ask briefly if they want to fazer agora, apenas registrar ou ver as pendentes.",
            "- STRICT EXPLICIT-START RULE: NEVER emit action 'start' on creation or unasked! Only emit 'start' when the user asks to start ('inicia', 'inicia X', 'começa', 'pode iniciar agora'). If they just say 'inicia' / 'começa' and there is a FOCO ATUAL or obvious single task, start that task.",
            "- CALENDAR & RECURRENCES: Support creating or updating routines via startTime ('HH:mm') and recurrencePhrase (e.g., 'toda segunda e quarta às 9h', 'a cada 10 dias', 'a cada 4 horas', 'todo dia', '1x por mês', '1x por ano') OR structured recurrenceType (none|daily|weekdays|every_x_days|every_x_hours|monthly|yearly), recurrenceInterval, recurrenceDays (ISO 1=Seg..7=Dom).",
            "- WEEK SCHEDULING PROPOSAL ('agenda minha semana', 'organiza minha semana', 'planeja minha semana'): Emit action 'propose_week_schedule' (NEVER overwrite fixed tasks without asking!). The system will compute the conflict-free plan using existing calendar events, routines, and preferred user hours, show a summary, and ask for explicit confirmation before applying.",
            "- RELATIVE ALARMS & DURATION: When the user says 'daqui a N minutos' / 'em N min', emit 'configure_alarm' with alarmInMinutes=N, enabled=true (and taskId/title if referring to a task). When the user gives a task duration (e.g. 'duração de 30 minutos'), set durationMinutes=30 on create/update.",
            "- EXACT TIMES FOR ALARMS & BACKTIME: If the user asks what time the next Backtime alert will ring, state the exact 'proximoAviso' clock time from Current settings (plus interval/tone/channel). Whenever you create or configure an alarm for 'daqui a N minutos' or a specific hour, compute the exact ring clock time from Current local date/time (e.g., 'Configurei o alarme daqui a 20 minutos, vai tocar às 23:48') and specify whether it will play sound/voice/notification or just alert.",
            "- DAILY MODE / ALARMS / SERMON COMMANDS:",
            "  * 'daily_mode': activate/deactivate Daily Mode (enabled=true/false, optional count, allowFixedOnOtherDays, idleMinutes, playSound, voiceAi, notifyPhone).",
            "  * 'set_daily_count': change tasks per day (count=1..20).",
            "  * 'create_pack': when the user asks to create a Daily Mode Pack (e.g., 'cria um pack Fire com duração de 7 dias e tarefas treinar, ler, beber água'), emit 'create_pack' with packName, packDurationDays (default 7 if not specified), and packTaskTitles (array of short task titles). NEVER activate it automatically — tell the user the Pack was saved and can be activated later in Modo Diário → Packs.",
            "  * 'configure_alarm': configure date/time, relative (alarmInMinutes), or idle alarm. Omit taskId/title to configure the Daily Mode idle alarm; include taskId/title to configure a specific task's alarm (enabled, alarmDate YYYY-MM-DD, alarmTime HH:mm, alarmInMinutes, idleMinutes, playSound, voiceAi, notifyPhone).",
            "  * 'configure_sermon': toggle Sermon Mode or its options (enabled, checkSchedule, checkOnePending, listTop5Pending, giveSermon).",
            "- MID-FLOW CONSULTATION: If the user is in the middle of creating a task and asks about another task, ANSWER with exact details (status, description, requirements, completion count, average time, best time/record, negative idle timer, expiration date, scheduleType, alarm, horario, rotina) AND remind them we can continue creating the new task whenever ready.",
            "- For 'complete', 'uncomplete', 'delete', 'update', 'start', 'stop', 'reset', 'inspect': match taskId from the list above whenever possible; also fill title as backup.",
            "- For 'start': starts the task timer on the Lousa and guides the user through its requirements, asking if each requirement is already done.",
            "- If the user is just chatting about any non-task topic, answer freely and naturally in 'reply' with \"actions\": [].",
            "- You can return multiple actions in one turn if asked for several things.",
        ).let { base ->
            if (heavySwearModeEnabled) {
                val recentAssistantReplies = history
                    .filter { it.role.equals("assistant", ignoreCase = true) }
                    .map { it.content }
                val explicitRoast = PersonalityPromptBuilder.isExplicitRoastRequest(cleanInput)
                val swearBlock = PersonalityPromptBuilder.buildSwearModePrompt(
                    level = heavySwearLevel,
                    isTaskContext = true,
                    recentAssistantReplies = recentAssistantReplies,
                    blockProfanity = blockProfanity,
                    explicitRoastRequested = explicitRoast,
                )
                listOf(swearBlock) + base +
                    "REMINDER: MODO XINGAMENTO ${heavySwearLevel.label.uppercase()} takes top priority inside 'reply'. No meta comments, no mention of testing."
            } else {
                base
            }
        }.joinToString("\n")

        val messages = buildList {
            add(ChatHistoryTurn("system", systemPrompt))
            history.takeLast(14).forEach { add(ChatHistoryTurn(it.role, it.content.take(420))) }
            add(ChatHistoryTurn("user", cleanInput))
        }

        val raw = callQwen(
            messages = messages,
            temperature = 0.62,
            maxTokens = 750,
        )

        if (!raw.isNullOrBlank()) {
            val parsed = parseTaskAssistantResponse(raw)
            if (parsed != null) {
                return@withContext parsed
            }
            // If the model answered in natural plain text instead of strict JSON, speak it directly!
            val cleanPlain = stripMarkdownForSpeech(raw)
                .replace(Regex("```(?:json)?", RegexOption.IGNORE_CASE), "")
                .trim()
            if (cleanPlain.isNotEmpty() && !cleanPlain.startsWith("{")) {
                return@withContext com.example.data.model.TaskAssistantResult(
                    reply = cleanPlain,
                    actions = emptyList(),
                    usedFallback = false,
                )
            }
        }

        // If structured JSON failed on a non-empty key, retry once as pure free conversation (no JSON)
        if (isLiveAiEnabled()) {
            val freeSystem = buildString {
                if (heavySwearModeEnabled) {
                    append(
                        PersonalityPromptBuilder.buildSwearModePrompt(
                            level = heavySwearLevel,
                            isTaskContext = true,
                            recentAssistantReplies = history.filter { it.role.equals("assistant", ignoreCase = true) }.map { it.content },
                            blockProfanity = blockProfanity,
                            explicitRoastRequested = PersonalityPromptBuilder.isExplicitRoastRequest(cleanInput),
                        ),
                    )
                    append("\nYou are Chispa, a blunt, impatient conversational AI speaking in $responseLanguageName. Answer directly in 1-3 short, clipped spoken sentences. NO markdown, NO asterisks, NO emojis, NO JSON.")
                } else {
                    append("You are Chispa, a helpful, warm, sharp conversational AI speaking in $responseLanguageName. Answer the user's message directly and naturally about ANY topic in 1-3 concise spoken sentences. NO markdown, NO asterisks, NO emojis, NO JSON.")
                }
            }
            val freeMessages = buildList {
                add(ChatHistoryTurn("system", freeSystem))
                history.takeLast(10).forEach { add(ChatHistoryTurn(it.role, it.content.take(360))) }
                add(ChatHistoryTurn("user", cleanInput))
            }
            val freeRaw = callQwen(
                messages = freeMessages,
                temperature = 0.72,
                maxTokens = 320,
            )
            if (!freeRaw.isNullOrBlank()) {
                val cleanFree = stripMarkdownForSpeech(freeRaw).trim()
                if (cleanFree.isNotEmpty()) {
                    return@withContext com.example.data.model.TaskAssistantResult(
                        reply = cleanFree,
                        actions = emptyList(),
                        usedFallback = false,
                    )
                }
            }
        }

        buildLocalTaskFallback(cleanInput, currentTasks, taskMetadata, backtime)
    }

    private fun needsFullTaskContext(userText: String): Boolean {
        val lower = userText.lowercase()
        val keywords = listOf(
            "requisito", "descriç", "descric", "detalhe", "estatíst", "estatist", "recorde", "média", "media",
            "conclus", "negativ", "ocioso", "expira", "prazo", "deadline", "agenda", "calendár", "calendar",
            "semana", "rotina", "recorrên", "recorren", "todo dia", "toda ", "a cada ", "pack", "diári", "diari",
            "alarme", "backtime", "sermão", "sermao", "configura", "horário", "horario", "duraç", "durac",
            "categoria", "link", "subtarefa", "plano", "listar tudo", "todas as tarefas",
            "melhoria", "vitrine", "bloque", "ponto",
        )
        return keywords.any { it in lower }
    }

    private fun isLikelyActionRequest(userText: String): Boolean {
        val lower = userText.lowercase()
        val actionVerbs = listOf(
            "cria", "criar", "adiciona", "adicionar", "nova tarefa", "novo pack", "pack ",
            "conclu", "complet", "termin", "finaliz", "marcar", "desmarc", "reabr", "exclu", "apag", "remov",
            "edit", "mudar", "alter", "renome", "inici", "começ", "comec", "paus", "parar ", "retom", "continu",
            "reinici", "reset", "agend", "marcar alarme", "alarme", "daqui a", "lembrete",
            "ativa", "desativa", "liga", "desliga", "modo diário", "modo diario", "sermão", "sermao",
            "rotina", "toda ", "todo dia", "a cada ", "planeja minha semana", "organiza minha semana",
            "nota ", "anota", "observaç", "observac", "requisito", "aquela", "essa", "a de ", "o de ",
            "adia", "feito", "pronto",
        )
        return actionVerbs.any { it in lower }
    }

    private fun buildCompactTasksBlock(
        currentTasks: List<com.example.data.local.TaskItemEntity>,
        taskMetadata: Map<String, com.example.lousa.model.FurnitureTaskState>,
        includeIdleHint: Boolean = false,
        nowMs: Long = System.currentTimeMillis(),
    ): String {
        if (currentTasks.isEmpty()) return "(Nenhuma tarefa salva ainda.)"
        val limit = if (includeIdleHint) 20 else 30
        return currentTasks.take(limit).joinToString("\n") { t ->
            val meta = taskMetadata[t.id]
            val status = if (t.isCompleted) "OK" else "PEND"
            val run = when {
                meta?.isTimerRunning == true -> " [RODANDO]"
                includeIdleHint && !t.isCompleted && meta != null -> {
                    " [par=${com.example.lousa.model.formatNegativeIdleBadge(meta.idleDurationMs(nowMs), meta.negativeProportionalRatio(nowMs))}]"
                }
                else -> ""
            }
            "- id=${t.id} | $status$run | \"${t.title}\""
        }
    }

    /**
     * Versão em streaming SSE da conversa por voz:
     * - Usa contexto enxuto por padrão (expande automaticamente quando a fala exige detalhes).
     * - Instrui explicitamente uma frase inicial curta para antecipar a síntese Kokoro.
     * - Emite frases completas via [onSentence] enquanto a IA ainda gera o restante.
     * - Se o JSON falhar: conversa casual aproveita texto direto; possível pedido de ação
     *   dispara no máximo 1 retry curto focado só em JSON de `actions`.
     */
    suspend fun requestTaskBoardAssistantStreaming(
        userText: String,
        currentTasks: List<com.example.data.local.TaskItemEntity>,
        history: List<ChatHistoryTurn> = emptyList(),
        responseLanguageName: String = "Português (BR)",
        taskMetadata: Map<String, com.example.lousa.model.FurnitureTaskState> = emptyMap(),
        dailyMode: com.example.lousa.model.DailyModeSettings? = null,
        sermonMode: com.example.lousa.model.SermonModeSettings? = null,
        backtime: com.example.lousa.model.BacktimeSettings? = null,
        dailyPacks: List<com.example.lousa.model.DailyPack> = emptyList(),
        activeDailyPackId: String? = null,
        heavySwearModeEnabled: Boolean = false,
        heavySwearLevel: SwearModeLevel = SwearModeLevel.SUPER_HEAVY,
        blockProfanity: Boolean = false,
        pointsContext: String = "",
        focusedTaskContext: String = "",
        onFirstToken: () -> Unit = {},
        onSentence: (String) -> Unit = {},
    ): Pair<com.example.data.model.TaskAssistantResult, Boolean> = withContext(Dispatchers.IO) {
        val cleanInput = userText.trim()
        if (cleanInput.isEmpty()) {
            val fallback = com.example.data.model.TaskAssistantResult(
                reply = "Pode falar comigo sobre qualquer assunto ou pedir para gerenciar suas tarefas.",
                actions = emptyList(),
                usedFallback = true,
            )
            onSentence(fallback.reply)
            return@withContext fallback to true
        }

        val nowMs = System.currentTimeMillis()
        val nowTimeStr = java.text.SimpleDateFormat("HH:mm", java.util.Locale.getDefault()).format(java.util.Date(nowMs))
        val nowDateStr = java.text.SimpleDateFormat("dd/MM/yyyy", java.util.Locale.getDefault()).format(java.util.Date(nowMs))
        val useFullContext = needsFullTaskContext(cleanInput)
        val likelyAction = isLikelyActionRequest(cleanInput)

        val compactTasks = buildCompactTasksBlock(
            currentTasks = currentTasks,
            taskMetadata = taskMetadata,
            includeIdleHint = heavySwearModeEnabled,
            nowMs = nowMs,
        )
        val systemPrompt = if (!useFullContext) {
            val activePack = activeDailyPackId?.let { id -> dailyPacks.firstOrNull { it.id == id } }
            val modeLine = buildString {
                append("Modo Diário=${if (dailyMode?.enabled == true) "ON" else "OFF"}")
                if (activePack != null) append(" (Pack=\"${activePack.name}\")")
                append(", Sermão=${if (sermonMode?.enabled == true) "ON" else "OFF"}")
                append(", Backtime=${if (backtime?.enabled == true) "ON" else "OFF"}")
            }
            listOf(
                "You are Chispa, a sharp, natural voice AI companion speaking in $responseLanguageName.",
                "Begin ALWAYS with one short, direct first sentence (at most 10-12 words) before adding details.",
                "Keep reply concise and spoken (1-3 sentences, NO markdown, NO asterisks, NO emojis).",
                "Now: $nowDateStr $nowTimeStr | $modeLine",
                focusedTaskContext,
                "Tasks (compact):\n$compactTasks",
                com.example.data.repository.TaskContextResolver.PRECISION_AND_CONTEXT_RULES,
                "STRICT EXPLICIT-START RULE: NEVER emit action 'start' on creation or unasked. If the user says 'inicia', 'começa', or 'pode iniciar' referring to the focused/obvious task, emit 'start' for that taskId.",
                "Output ONLY valid JSON (no fences): {\"reply\":\"spoken reply\",\"actions\":[{\"type\":\"create|complete|uncomplete|delete|update|start|stop|reset|inspect|list|add_note|daily_mode|set_daily_count|configure_alarm|configure_sermon|propose_week_schedule|create_pack|none\",\"taskId\":null,\"title\":null,\"newTitle\":null,\"notes\":null,\"description\":null,\"requirements\":[],\"mode\":\"simple|complete\",\"priority\":\"LOW|MEDIUM|HIGH\",\"dueDateIso\":null,\"durationMinutes\":null,\"alarmInMinutes\":null,\"alarmTime\":null,\"enabled\":null,\"count\":null}]}",
                "For casual conversation, answer warmly and naturally with \"actions\":[].",
            ).filter { it.isNotBlank() }.joinToString("\n")
        } else {
            val tasksBlock = if (currentTasks.isEmpty()) {
                "(Nenhuma tarefa salva ainda.)"
            } else {
                currentTasks.take(35).joinToString("\n") { t ->
                    val meta = taskMetadata[t.id]
                    val status = if (t.isCompleted) "CONCLUIDA" else "PENDENTE"
                    val runState = when {
                        meta?.isTimerRunning == true -> "RODANDO(${com.example.lousa.model.formatLousaDuration(meta.currentElapsedMs(nowMs))})"
                        t.isCompleted -> "PARADA"
                        meta != null -> "PARADA(neg=${com.example.lousa.model.formatNegativeIdleBadge(meta.idleDurationMs(nowMs), meta.negativeProportionalRatio(nowMs))})"
                        else -> "PARADA"
                    }
                    val reqs = meta?.requirements?.takeIf { it.isNotEmpty() }
                        ?.joinToString("; ") { r -> (if (r.isChecked) "[x]" else "[ ]") + r.text }
                        ?: "-"
                    val startTime = meta?.effectiveStartTimeText().orEmpty().ifBlank { "-" }
                    val routineLabel = meta?.recurrence?.takeIf { it.isRoutine }?.shortLabel()?.ifBlank { meta.recurrence.type.shortLabel } ?: "-"
                    val expires = meta?.expiresAtDateIso ?: t.dueDateIso ?: "-"
                    val alarmTxt = meta?.alarm?.let { a ->
                        val p = mutableListOf<String>()
                        if (a.dateTimeEnabled) p.add(a.scheduledTimeText.ifBlank { "ON" })
                        if (a.idleEnabled) p.add("ocioso=${a.idleThresholdMinutes}m")
                        if (p.isEmpty()) "off" else p.joinToString(",")
                    } ?: "off"
                    "- id=${t.id} | $status | $runState | prio=${t.priority} | hora=$startTime | rot=$routineLabel | prazo=$expires | alarme=$alarmTxt | \"${t.title}\" | req=[$reqs]"
                }
            }
            val activePack = activeDailyPackId?.let { id -> dailyPacks.firstOrNull { it.id == id } }
            val packsLine = if (activePack != null) {
                val rem = com.example.lousa.model.packDaysRemaining(activePack, nowMs)
                "Pack ativo=\"${activePack.name}\" (${rem}d restantes) | salvos=${dailyPacks.size}"
            } else {
                "Modo Padrão | Packs salvos=${dailyPacks.size}"
            }
            val backtimeNext = backtime?.let { b ->
                if (b.enabled) b.nextTriggerAtMs(nowMs)?.let { com.example.lousa.model.formatClockTimeOrDate(it, nowMs) } ?: "n/a" else "off"
            } ?: "off"
            listOf(
                if (heavySwearModeEnabled) {
                    "You are Chispa, a blunt, impatient, sharp voice AI accountability coach speaking in $responseLanguageName."
                } else {
                    "You are Chispa, a sharp, natural voice AI companion speaking in $responseLanguageName."
                },
                "Begin ALWAYS with one short, direct first sentence (at most 10-12 words) before adding details.",
                "Keep reply natural and spoken (1-4 short sentences, NO markdown, NO asterisks, NO emojis).",
                "Now: $nowDateStr $nowTimeStr | Diário=${dailyMode?.enabled == true}(qtd=${dailyMode?.tasksPerDay ?: 3}) | $packsLine | Sermão=${sermonMode?.enabled == true} | Backtime=$backtimeNext",
                focusedTaskContext,
                "Tasks:\n$tasksBlock",
                com.example.data.repository.TaskContextResolver.PRECISION_AND_CONTEXT_RULES,
                "Rules: NEVER emit 'start' unasked (if user says 'inicia'/'começa' referring to the focused/obvious task, emit 'start'). 'create' fills sensible defaults and confirms briefly. 'create_pack' never auto-activates. 'propose_week_schedule' never overwrites fixed tasks without asking. For relative alarms ('daqui a N minutos'), set alarmInMinutes=N and state exact ring time.",
                "Output ONLY valid JSON (no fences): {\"reply\":\"spoken reply\",\"actions\":[{\"type\":\"create|complete|uncomplete|delete|update|start|stop|reset|inspect|list|add_note|daily_mode|set_daily_count|configure_alarm|configure_sermon|propose_week_schedule|create_pack|none\",\"taskId\":null,\"title\":null,\"newTitle\":null,\"notes\":null,\"description\":null,\"requirements\":[],\"mode\":\"simple|complete\",\"priority\":\"LOW|MEDIUM|HIGH\",\"dueDateIso\":null,\"expiresAtDateIso\":null,\"durationMinutes\":null,\"scheduleType\":\"fixed|relative\",\"startTime\":null,\"recurrenceType\":null,\"recurrenceInterval\":null,\"recurrenceDays\":[],\"recurrencePhrase\":null,\"noteText\":null,\"enabled\":null,\"count\":null,\"allowFixedOnOtherDays\":null,\"alarmTime\":null,\"alarmDate\":null,\"alarmInMinutes\":null,\"idleMinutes\":null,\"playSound\":null,\"voiceAi\":null,\"notifyPhone\":null,\"checkSchedule\":null,\"checkOnePending\":null,\"listTop5Pending\":null,\"giveSermon\":null,\"packName\":null,\"packDurationDays\":null,\"packTaskTitles\":[]}]}",
            ).filter { it.isNotBlank() }.joinToString("\n")
        }.let { basePrompt ->
            val withPoints = if (pointsContext.isNotBlank()) {
                basePrompt + "\n" + pointsContext
            } else {
                basePrompt
            }
            if (heavySwearModeEnabled) {
                val recentAssistantReplies = history
                    .filter { it.role.equals("assistant", ignoreCase = true) }
                    .map { it.content }
                val explicitRoast = PersonalityPromptBuilder.isExplicitRoastRequest(cleanInput)
                val swearBlock = PersonalityPromptBuilder.buildSwearModePrompt(
                    level = heavySwearLevel,
                    isTaskContext = true,
                    recentAssistantReplies = recentAssistantReplies,
                    blockProfanity = blockProfanity,
                    explicitRoastRequested = explicitRoast,
                )
                swearBlock + "\n" + withPoints +
                    "\nREMINDER: MODO XINGAMENTO ${heavySwearLevel.label.uppercase()} takes top priority inside 'reply'. Keep it short, dry, non-meta, and direct. When the user loses points, roast them accordingly."
            } else {
                withPoints
            }
        }

        val maxHistory = if (useFullContext) 8 else 6
        val messages = buildList {
            add(ChatHistoryTurn("system", systemPrompt))
            history.takeLast(maxHistory).forEach { add(ChatHistoryTurn(it.role, it.content.take(300))) }
            add(ChatHistoryTurn("user", cleanInput))
        }

        var firstTokenSeen = false
        var streamedAnySentence = false
        val splitter = SentenceStreamSplitter(
            minFirstSentenceChars = 7,
            minSentenceChars = 16,
            onSentence = { sent ->
                val cleaned = stripMarkdownForSpeech(sent).trim()
                if (cleaned.isNotEmpty()) {
                    streamedAnySentence = true
                    onSentence(cleaned)
                }
            },
        )
        val extractor = JsonReplyStreamExtractor { delta ->
            if (!firstTokenSeen) {
                firstTokenSeen = true
                onFirstToken()
            }
            splitter.append(delta)
        }

        val raw = callQwenStreaming(
            messages = messages,
            temperature = 0.60,
            maxTokens = if (useFullContext) 620 else 360,
            onDelta = { delta -> extractor.feed(delta) },
        )
        extractor.finish()
        splitter.finish()

        if (!raw.isNullOrBlank()) {
            val parsed = parseTaskAssistantResponse(raw, allowReplyOnlySalvage = false)
            if (parsed != null) {
                if (!streamedAnySentence && parsed.reply.isNotBlank()) {
                    onSentence(parsed.reply)
                    streamedAnySentence = true
                }
                return@withContext parsed to streamedAnySentence
            }

            // Política explícita quando JSON falha:
            val naturalReply = extractor.extractedReplySoFar().trim()
                .ifBlank {
                    stripMarkdownForSpeech(raw)
                        .replace(Regex("```(?:json)?", RegexOption.IGNORE_CASE), "")
                        .trim()
                }

            if (!likelyAction && naturalReply.isNotEmpty() && !naturalReply.startsWith("{")) {
                // Conversa casual: usa o texto natural direto sem 2ª chamada
                if (!streamedAnySentence) {
                    onSentence(naturalReply)
                    streamedAnySentence = true
                }
                return@withContext com.example.data.model.TaskAssistantResult(
                    reply = naturalReply,
                    actions = emptyList(),
                    usedFallback = false,
                    jsonRetryTriggered = false,
                ) to streamedAnySentence
            }

            if (likelyAction && isLiveAiEnabled()) {
                // Fala indica possível ação: 1 retry curto focado só em extrair actions estruturadas
                val actionMessages = listOf(
                    ChatHistoryTurn(
                        "system",
                        "Extract ONLY the requested task/alarm/pack actions as valid JSON (no prose, no fences). Tasks:\n$compactTasks\nSchema: {\"actions\":[{\"type\":\"create|complete|uncomplete|delete|update|start|stop|reset|inspect|list|add_note|daily_mode|set_daily_count|configure_alarm|configure_sermon|propose_week_schedule|create_pack|none\",\"taskId\":null,\"title\":null,\"newTitle\":null,\"notes\":null,\"description\":null,\"requirements\":[],\"mode\":\"simple|complete\",\"priority\":\"LOW|MEDIUM|HIGH\",\"dueDateIso\":null,\"expiresAtDateIso\":null,\"durationMinutes\":null,\"scheduleType\":\"fixed|relative\",\"startTime\":null,\"recurrenceType\":null,\"recurrenceInterval\":null,\"recurrenceDays\":[],\"recurrencePhrase\":null,\"noteText\":null,\"enabled\":null,\"count\":null,\"allowFixedOnOtherDays\":null,\"alarmTime\":null,\"alarmDate\":null,\"alarmInMinutes\":null,\"idleMinutes\":null,\"playSound\":null,\"voiceAi\":null,\"notifyPhone\":null,\"checkSchedule\":null,\"checkOnePending\":null,\"listTop5Pending\":null,\"giveSermon\":null,\"packName\":null,\"packDurationDays\":null,\"packTaskTitles\":[]}]}",
                    ),
                    ChatHistoryTurn("user", cleanInput),
                )
                val retryRaw = callQwen(
                    messages = actionMessages,
                    temperature = 0.2,
                    maxTokens = 320,
                )
                val retryActions = retryRaw?.let { parseActionsOnlyJson(it) }.orEmpty()
                val baseReply = if (naturalReply.isNotEmpty() && !naturalReply.startsWith("{")) naturalReply else ""
                if (retryActions.isNotEmpty()) {
                    val replyOut = baseReply.ifEmpty { "Entendi seu pedido e já apliquei a ação." }
                    if (!streamedAnySentence) {
                        onSentence(replyOut)
                        streamedAnySentence = true
                    }
                    return@withContext com.example.data.model.TaskAssistantResult(
                        reply = replyOut,
                        actions = retryActions,
                        usedFallback = false,
                        jsonRetryTriggered = true,
                    ) to streamedAnySentence
                } else {
                    val warn = "Respondi acima, mas não consegui confirmar a ação automaticamente — pode confirmar em uma frase curta?"
                    val combined = if (baseReply.isNotEmpty()) "$baseReply $warn" else warn
                    if (!streamedAnySentence) {
                        onSentence(combined)
                        streamedAnySentence = true
                    } else {
                        onSentence(warn)
                    }
                    return@withContext com.example.data.model.TaskAssistantResult(
                        reply = combined,
                        actions = emptyList(),
                        usedFallback = false,
                        jsonRetryTriggered = true,
                    ) to true
                }
            }
        }

        val fallback = buildLocalTaskFallback(cleanInput, currentTasks, taskMetadata, backtime)
        if (!streamedAnySentence && fallback.reply.isNotBlank()) {
            onSentence(fallback.reply)
            streamedAnySentence = true
        }
        fallback to streamedAnySentence
    }

    private fun parseActionsOnlyJson(raw: String): List<com.example.data.model.TaskAssistantAction> {
        val cleaned = raw
            .removePrefix("```json")
            .removePrefix("```JSON")
            .removePrefix("```")
            .removeSuffix("```")
            .trim()
        return runCatching {
            val start = cleaned.indexOf('{')
            val end = cleaned.lastIndexOf('}')
            val candidate = if (start >= 0 && end > start) cleaned.substring(start, end + 1) else cleaned
            val obj = json.parseToJsonElement(candidate).jsonObject
            parseTaskAssistantActionList(obj["actions"] as? JsonArray)
        }.getOrDefault(emptyList())
    }

    private fun parseTaskAssistantActionList(
        actionsArr: JsonArray?,
    ): List<com.example.data.model.TaskAssistantAction> = actionsArr?.mapNotNull { elem ->
        val ao = elem as? JsonObject ?: return@mapNotNull null
        val type = ao["type"]?.jsonPrimitive?.contentOrNull?.trim()?.lowercase().orEmpty()
        if (type.isEmpty() || type == "none") return@mapNotNull null
        val reqsList = (ao["requirements"] as? JsonArray)?.mapNotNull { item ->
            item.jsonPrimitive.contentOrNull?.trim()?.takeIf { it.isNotEmpty() }
        }
        val recDaysList = (ao["recurrenceDays"] as? JsonArray)?.mapNotNull { item ->
            item.jsonPrimitive.contentOrNull?.trim()?.toIntOrNull()?.takeIf { it in 1..7 }
        }
        com.example.data.model.TaskAssistantAction(
            type = type,
            taskId = ao["taskId"]?.jsonPrimitive?.contentOrNull?.trim()?.takeIf { it.isNotEmpty() && it != "null" },
            title = ao["title"]?.jsonPrimitive?.contentOrNull?.trim()?.takeIf { it.isNotEmpty() && it != "null" },
            newTitle = ao["newTitle"]?.jsonPrimitive?.contentOrNull?.trim()?.takeIf { it.isNotEmpty() && it != "null" },
            notes = ao["notes"]?.jsonPrimitive?.contentOrNull?.trim()?.takeIf { it.isNotEmpty() && it != "null" },
            description = ao["description"]?.jsonPrimitive?.contentOrNull?.trim()?.takeIf { it.isNotEmpty() && it != "null" },
            requirements = reqsList,
            mode = ao["mode"]?.jsonPrimitive?.contentOrNull?.trim()?.lowercase()?.takeIf { it.isNotEmpty() && it != "null" },
            priority = ao["priority"]?.jsonPrimitive?.contentOrNull?.trim()?.takeIf { it.isNotEmpty() && it != "null" },
            dueDateIso = ao["dueDateIso"]?.jsonPrimitive?.contentOrNull?.trim()?.takeIf { it.isNotEmpty() && it != "null" },
            expiresAtDateIso = ao["expiresAtDateIso"]?.jsonPrimitive?.contentOrNull?.trim()?.takeIf { it.isNotEmpty() && it != "null" },
            scheduleType = ao["scheduleType"]?.jsonPrimitive?.contentOrNull?.trim()?.lowercase()?.takeIf { it.isNotEmpty() && it != "null" },
            noteText = ao["noteText"]?.jsonPrimitive?.contentOrNull?.trim()?.takeIf { it.isNotEmpty() && it != "null" },
            enabled = ao["enabled"]?.jsonPrimitive?.contentOrNull?.trim()?.lowercase()?.toBooleanStrictOrNull(),
            count = ao["count"]?.jsonPrimitive?.contentOrNull?.trim()?.toIntOrNull(),
            allowFixedOnOtherDays = ao["allowFixedOnOtherDays"]?.jsonPrimitive?.contentOrNull?.trim()?.lowercase()?.toBooleanStrictOrNull(),
            alarmTime = ao["alarmTime"]?.jsonPrimitive?.contentOrNull?.trim()?.takeIf { it.isNotEmpty() && it != "null" },
            alarmDate = ao["alarmDate"]?.jsonPrimitive?.contentOrNull?.trim()?.takeIf { it.isNotEmpty() && it != "null" },
            alarmInMinutes = ao["alarmInMinutes"]?.jsonPrimitive?.contentOrNull?.trim()?.toIntOrNull(),
            durationMinutes = ao["durationMinutes"]?.jsonPrimitive?.contentOrNull?.trim()?.toIntOrNull(),
            idleMinutes = ao["idleMinutes"]?.jsonPrimitive?.contentOrNull?.trim()?.toIntOrNull(),
            playSound = ao["playSound"]?.jsonPrimitive?.contentOrNull?.trim()?.lowercase()?.toBooleanStrictOrNull(),
            voiceAi = ao["voiceAi"]?.jsonPrimitive?.contentOrNull?.trim()?.lowercase()?.toBooleanStrictOrNull(),
            notifyPhone = ao["notifyPhone"]?.jsonPrimitive?.contentOrNull?.trim()?.lowercase()?.toBooleanStrictOrNull(),
            checkSchedule = ao["checkSchedule"]?.jsonPrimitive?.contentOrNull?.trim()?.lowercase()?.toBooleanStrictOrNull(),
            checkOnePending = ao["checkOnePending"]?.jsonPrimitive?.contentOrNull?.trim()?.lowercase()?.toBooleanStrictOrNull(),
            listTop5Pending = ao["listTop5Pending"]?.jsonPrimitive?.contentOrNull?.trim()?.lowercase()?.toBooleanStrictOrNull(),
            giveSermon = ao["giveSermon"]?.jsonPrimitive?.contentOrNull?.trim()?.lowercase()?.toBooleanStrictOrNull(),
            startTime = ao["startTime"]?.jsonPrimitive?.contentOrNull?.trim()?.takeIf { it.isNotEmpty() && it != "null" },
            recurrenceType = ao["recurrenceType"]?.jsonPrimitive?.contentOrNull?.trim()?.takeIf { it.isNotEmpty() && it != "null" },
            recurrenceInterval = ao["recurrenceInterval"]?.jsonPrimitive?.contentOrNull?.trim()?.toIntOrNull(),
            recurrenceDays = recDaysList,
            recurrencePhrase = ao["recurrencePhrase"]?.jsonPrimitive?.contentOrNull?.trim()?.takeIf { it.isNotEmpty() && it != "null" },
            packName = ao["packName"]?.jsonPrimitive?.contentOrNull?.trim()?.takeIf { it.isNotEmpty() && it != "null" },
            packDurationDays = ao["packDurationDays"]?.jsonPrimitive?.contentOrNull?.trim()?.toIntOrNull(),
            packTaskTitles = (ao["packTaskTitles"] as? JsonArray)?.mapNotNull { item ->
                item.jsonPrimitive.contentOrNull?.trim()?.takeIf { it.isNotEmpty() }
            },
        )
    }.orEmpty()

    private fun parseTaskAssistantResponse(
        raw: String,
        allowReplyOnlySalvage: Boolean = true,
    ): com.example.data.model.TaskAssistantResult? {
        val cleaned = raw
            .removePrefix("```json")
            .removePrefix("```JSON")
            .removePrefix("```")
            .removeSuffix("```")
            .trim()
        val strictParsed = runCatching {
            val start = cleaned.indexOf('{')
            val end = cleaned.lastIndexOf('}')
            val candidate = if (start >= 0 && end > start) cleaned.substring(start, end + 1) else cleaned
            val obj = json.parseToJsonElement(candidate).jsonObject
            val reply = obj["reply"]?.jsonPrimitive?.contentOrNull?.trim().orEmpty()
                .replace("*", "")
            val actions = parseTaskAssistantActionList(obj["actions"] as? JsonArray)
            if (reply.isEmpty() && actions.isEmpty()) return@runCatching null
            com.example.data.model.TaskAssistantResult(
                reply = reply.ifEmpty { "Pronto!" },
                actions = actions,
                usedFallback = false,
            )
        }.getOrNull()
        if (strictParsed != null) return strictParsed
        if (!allowReplyOnlySalvage) return null

        // Salvage "reply" from slightly malformed JSON before falling back
        val replyMatch = Regex("\"reply\"\\s*:\\s*\"((?:\\\\.|[^\"\\\\])*)\"").find(cleaned)
        if (replyMatch != null) {
            val extracted = replyMatch.groupValues[1]
                .replace("\\\"", "\"")
                .replace("\\n", " ")
                .replace("\\\\", "\\")
                .trim()
            if (extracted.isNotEmpty()) {
                return com.example.data.model.TaskAssistantResult(
                    reply = stripMarkdownForSpeech(extracted),
                    actions = emptyList(),
                    usedFallback = false,
                )
            }
        }
        return null
    }

    private fun buildLocalTaskFallback(
        input: String,
        tasks: List<com.example.data.local.TaskItemEntity>,
        taskMetadata: Map<String, com.example.lousa.model.FurnitureTaskState> = emptyMap(),
        backtime: com.example.lousa.model.BacktimeSettings? = null,
    ): com.example.data.model.TaskAssistantResult {
        val lower = input.lowercase().trim()

        // --- Fallback local para "agenda minha semana" / "organiza minha semana" ---
        if (("agenda" in lower || "agendar" in lower || "organiza" in lower || "organizar" in lower || "planeja" in lower || "planejar" in lower) &&
            ("semana" in lower || "calendário" in lower || "calendario" in lower)
        ) {
            return com.example.data.model.TaskAssistantResult(
                reply = "Vou montar uma proposta de agendamento semanal respeitando suas tarefas fixas e rotinas.",
                actions = listOf(com.example.data.model.TaskAssistantAction(type = "propose_week_schedule")),
                usedFallback = true,
            )
        }

        // --- Fallback local para criação de Pack do Modo Diário ---
        if ("pack" in lower && (listOf("cria", "criar", "novo", "nova", "monta", "montar", "salva", "salvar").any { it in lower })) {
            val daysMatch = Regex("""(\d{1,3})\s*(?:dia|dias|d\b)""").find(lower)
            val durationDays = daysMatch?.groupValues?.getOrNull(1)?.toIntOrNull()?.coerceIn(1, 365) ?: 7
            val nameMatch = Regex("""pack\s+(?:chamado\s+|de\s+nome\s+)?["“']?([a-zA-ZÀ-ÿ0-9\s_-]{2,28}?)["”']?(?:\s+(?:com|por|de\s+\d+|durante|dura[cç][aã]o|para)|[,;.]|$)""", RegexOption.IGNORE_CASE).find(input)
            val packName = nameMatch?.groupValues?.getOrNull(1)?.trim()?.takeIf { it.isNotEmpty() } ?: "Novo Pack"
            val tasksPart = Regex("""(?:tarefas|com\s+as\s+tarefas|itens)\s*:?\s*(.+)$""", RegexOption.IGNORE_CASE).find(input)?.groupValues?.getOrNull(1).orEmpty()
            val titles = tasksPart
                .split(Regex("""\s*(?:,|;|\be\b)\s*"""))
                .map { it.trim().trimEnd('.', '!') }
                .filter { it.length >= 2 }
                .take(20)
            return com.example.data.model.TaskAssistantResult(
                reply = "Criei e salvei o pack $packName com duração de $durationDays dias${if (titles.isNotEmpty()) " e ${titles.size} tarefa(s)" else ""}. Ele ainda está inativo para você ativar quando quiser em Modo Diário.",
                actions = listOf(
                    com.example.data.model.TaskAssistantAction(
                        type = "create_pack",
                        packName = packName,
                        packDurationDays = durationDays,
                        packTaskTitles = titles,
                    ),
                ),
                usedFallback = true,
            )
        }

        // --- Fallback local para consulta do horário do próximo Backtime ---
        val asksBacktime = lower.contains("backtime") || lower.contains("back time")
        val asksTime = listOf("horário", "horario", "hora", "quando", "próximo", "proximo", "qual", "toca", "aviso").any { it in lower }
        if (asksBacktime && asksTime) {
            val nowMs = System.currentTimeMillis()
            val reply = when {
                backtime == null -> "Não consegui ler a configuração do Backtime agora."
                !backtime.enabled -> "O Modo Backtime está desativado no momento."
                else -> {
                    val nextMs = backtime.nextTriggerAtMs(nowMs)
                    val nextLabel = if (nextMs == null) {
                        "não agendado"
                    } else if (nextMs <= nowMs) {
                        "agora"
                    } else {
                        com.example.lousa.model.formatClockTimeOrDate(nextMs, nowMs)
                    }
                    "O próximo aviso do Backtime está marcado para $nextLabel (a cada ${backtime.intervalHours}h, tom ${backtime.tone.label}, canal ${backtime.alertChannel.label})."
                }
            }
            return com.example.data.model.TaskAssistantResult(
                reply = reply,
                actions = emptyList(),
                usedFallback = true,
            )
        }

        // --- Fallback local para Modo Diário, quantidade/dia, Alarmes e Modo Sermão ---
        val numMatch = Regex("""(\d+)""").find(lower)
        val parsedNum = numMatch?.groupValues?.get(1)?.toIntOrNull()
        val wantsOff = lower.contains("desativ") || lower.contains("deslig") || lower.contains("off") || lower.contains("parar")
        val wantsOn = lower.contains("ativ") || lower.contains("lig") || lower.contains("on") || lower.contains("habilit")

        if (lower.contains("modo diário") || lower.contains("modo diario")) {
            val enabled = when {
                wantsOff -> false
                wantsOn -> true
                else -> null
            }
            val count = if (lower.contains("por dia") || lower.contains("diária") || lower.contains("diaria")) {
                parsedNum?.coerceIn(1, 20)
            } else {
                null
            }
            if (enabled != null || count != null) {
                val msg = buildString {
                    append("Modo Diário ")
                    if (enabled == true) append("ativado") else if (enabled == false) append("desativado") else append("atualizado")
                    if (count != null) append(" com $count tarefa(s) por dia")
                    append(".")
                }
                return com.example.data.model.TaskAssistantResult(
                    reply = msg,
                    actions = listOf(
                        com.example.data.model.TaskAssistantAction(
                            type = "daily_mode",
                            enabled = enabled,
                            count = count,
                        ),
                    ),
                    usedFallback = true,
                )
            }
        }

        if ((lower.contains("por dia") || lower.contains("tasks por dia") || lower.contains("tarefas por dia")) && parsedNum != null) {
            val c = parsedNum.coerceIn(1, 20)
            return com.example.data.model.TaskAssistantResult(
                reply = "Pronto, ajustei o Modo Diário para $c tarefa(s) por dia.",
                actions = listOf(com.example.data.model.TaskAssistantAction(type = "set_daily_count", count = c)),
                usedFallback = true,
            )
        }

        if (lower.contains("modo sermão") || lower.contains("modo sermao") || lower.contains("dar sermão") || lower.contains("dar sermao")) {
            val isGiveSermonOnly = (lower.contains("dar sermão") || lower.contains("dar sermao")) &&
                !lower.contains("modo sermão") && !lower.contains("modo sermao")
            val enabledFlag = when {
                wantsOff -> false
                wantsOn -> true
                else -> true
            }
            return com.example.data.model.TaskAssistantResult(
                reply = if (isGiveSermonOnly) {
                    if (enabledFlag) "Toggle Dar sermão ativado." else "Toggle Dar sermão desativado."
                } else {
                    if (enabledFlag) "Modo Sermão ativado para o alarme ocioso." else "Modo Sermão desativado."
                },
                actions = listOf(
                    com.example.data.model.TaskAssistantAction(
                        type = "configure_sermon",
                        enabled = if (isGiveSermonOnly) true else enabledFlag,
                        giveSermon = if (isGiveSermonOnly || lower.contains("dar sermão") || lower.contains("dar sermao")) enabledFlag else null,
                    ),
                ),
                usedFallback = true,
            )
        }

        if (lower.contains("alarme") && (lower.contains("ocioso") || lower.contains("minuto") || lower.contains("hora") || wantsOff || wantsOn)) {
            val mins = when {
                lower.contains("hora") && parsedNum != null -> (parsedNum * 60).coerceIn(1, 720)
                parsedNum != null -> parsedNum.coerceIn(1, 720)
                else -> null
            }
            val enabledFlag = if (wantsOff) false else true
            return com.example.data.model.TaskAssistantResult(
                reply = if (!enabledFlag) {
                    "Alarme de tempo ocioso desativado."
                } else if (mins != null) {
                    "Alarme de tempo ocioso configurado para $mins minutos."
                } else {
                    "Alarme de tempo ocioso ativado."
                },
                actions = listOf(
                    com.example.data.model.TaskAssistantAction(
                        type = "configure_alarm",
                        enabled = enabledFlag,
                        idleMinutes = mins,
                    ),
                ),
                usedFallback = true,
            )
        }

        val addPrefixes = listOf(
            "cria uma tarefa ", "criar tarefa ", "adiciona uma tarefa ", "adicionar tarefa ",
            "adicionar ", "cria ", "criar ", "nova tarefa ", "add task ", "create task ",
            "lembrete ", "lembrar de ", "anota ", "anotar ",
        )
        val startPrefixes = listOf("inicia ", "iniciar ", "começa ", "comeca ", "comecar ", "começar ", "start ")
        val stopPrefixes = listOf("para ", "parar ", "pausa ", "pausar ", "stop ")
        val resetPrefixes = listOf("reinicia ", "reiniciar ", "reseta ", "resetar ", "reset ")
        val inspectPrefixes = listOf("consulta ", "consultar ", "detalhes ", "como está ", "como esta ", "info ")
        val notePrefixes = listOf(
            "lousa ", "na lousa ", "escreve na lousa ", "nota na lousa ", "post-it ",
        )
        val completePrefixes = listOf(
            "conclui ", "concluir ", "marcar como concluída ", "marcar concluída ", "marcar como concluida ",
            "finaliza ", "finalizar ", "feita ", "done ", "complete ", "finish ",
        )
        val deletePrefixes = listOf(
            "apaga ", "apagar ", "exclui ", "excluir ", "remove ", "remover ", "deleta ", "deletar ",
            "delete ", "remove task ",
        )

        startPrefixes.firstOrNull { lower.startsWith(it) }?.let { prefix ->
            val query = input.substring(prefix.length)
                .replace(Regex("^(a |o )?(tarefa|task)\\s+", RegexOption.IGNORE_CASE), "")
                .trim()
            val match = tasks.firstOrNull { it.title.contains(query, ignoreCase = true) }
            if (match != null) {
                return com.example.data.model.TaskAssistantResult(
                    reply = "Iniciando \"${match.title}\" agora.",
                    actions = listOf(
                        com.example.data.model.TaskAssistantAction(type = "start", taskId = match.id, title = match.title),
                    ),
                    usedFallback = true,
                )
            }
        }

        stopPrefixes.firstOrNull { lower.startsWith(it) }?.let { prefix ->
            val query = input.substring(prefix.length)
                .replace(Regex("^(a |o )?(tarefa|task)\\s+", RegexOption.IGNORE_CASE), "")
                .trim()
            val match = tasks.firstOrNull { it.title.contains(query, ignoreCase = true) }
            if (match != null) {
                return com.example.data.model.TaskAssistantResult(
                    reply = "Pausei a tarefa \"${match.title}\".",
                    actions = listOf(
                        com.example.data.model.TaskAssistantAction(type = "stop", taskId = match.id, title = match.title),
                    ),
                    usedFallback = true,
                )
            }
        }

        resetPrefixes.firstOrNull { lower.startsWith(it) }?.let { prefix ->
            val query = input.substring(prefix.length)
                .replace(Regex("^(a |o )?(tarefa|task)\\s+", RegexOption.IGNORE_CASE), "")
                .trim()
            val match = tasks.firstOrNull { it.title.contains(query, ignoreCase = true) }
            if (match != null) {
                return com.example.data.model.TaskAssistantResult(
                    reply = "Reiniciei a tarefa \"${match.title}\".",
                    actions = listOf(
                        com.example.data.model.TaskAssistantAction(type = "reset", taskId = match.id, title = match.title),
                    ),
                    usedFallback = true,
                )
            }
        }

        inspectPrefixes.firstOrNull { lower.startsWith(it) }?.let { prefix ->
            val query = input.substring(prefix.length)
                .replace(Regex("^(a |o |da |do )?(tarefa|task)\\s+", RegexOption.IGNORE_CASE), "")
                .trim()
            val match = tasks.firstOrNull { it.title.contains(query, ignoreCase = true) }
            if (match != null) {
                val meta = taskMetadata[match.id]
                val status = if (match.isCompleted) "concluída" else "pendente"
                val count = meta?.completionCount ?: 0
                val avg = meta?.averageDurationMs?.let { com.example.lousa.model.formatLousaDuration(it) } ?: "sem registro"
                val best = meta?.bestDurationMs?.let { com.example.lousa.model.formatLousaDuration(it) } ?: "sem registro"
                val reqCount = meta?.requirements?.size ?: 0
                return com.example.data.model.TaskAssistantResult(
                    reply = "\"${match.title}\" está $status, concluída $count vez(es), tempo médio $avg, recorde $best e $reqCount requisito(s).",
                    actions = listOf(
                        com.example.data.model.TaskAssistantAction(type = "inspect", taskId = match.id, title = match.title),
                    ),
                    usedFallback = true,
                )
            }
        }

        notePrefixes.firstOrNull { lower.startsWith(it) }?.let { prefix ->
            val content = input.substring(prefix.length).trim().trim(':', '-', ' ')
            if (content.isNotEmpty()) {
                return com.example.data.model.TaskAssistantResult(
                    reply = "Anotei na lousa: $content.",
                    actions = listOf(
                        com.example.data.model.TaskAssistantAction(type = "add_note", noteText = content),
                    ),
                    usedFallback = true,
                )
            }
        }

        deletePrefixes.firstOrNull { lower.startsWith(it) }?.let { prefix ->
            val query = input.substring(prefix.length)
                .replace(Regex("^(a |o )?(tarefa|task)\\s+", RegexOption.IGNORE_CASE), "")
                .trim()
            val match = tasks.firstOrNull { it.title.contains(query, ignoreCase = true) }
            if (match != null) {
                return com.example.data.model.TaskAssistantResult(
                    reply = "Tarefa \"${match.title}\" excluída.",
                    actions = listOf(
                        com.example.data.model.TaskAssistantAction(type = "delete", taskId = match.id, title = match.title),
                    ),
                    usedFallback = true,
                )
            }
            return com.example.data.model.TaskAssistantResult(
                reply = "Não encontrei nenhuma tarefa parecida com \"$query\" para excluir.",
                actions = emptyList(),
                usedFallback = true,
            )
        }

        completePrefixes.firstOrNull { lower.startsWith(it) }?.let { prefix ->
            val query = input.substring(prefix.length)
                .replace(Regex("^(a |o )?(tarefa|task)\\s+", RegexOption.IGNORE_CASE), "")
                .trim()
            val match = tasks.firstOrNull { !it.isCompleted && it.title.contains(query, ignoreCase = true) }
                ?: tasks.firstOrNull { it.title.contains(query, ignoreCase = true) }
            if (match != null) {
                return com.example.data.model.TaskAssistantResult(
                    reply = "Boa! Marquei \"${match.title}\" como concluída.",
                    actions = listOf(
                        com.example.data.model.TaskAssistantAction(type = "complete", taskId = match.id, title = match.title),
                    ),
                    usedFallback = true,
                )
            }
            return com.example.data.model.TaskAssistantResult(
                reply = "Não encontrei a tarefa \"$query\" para concluir.",
                actions = emptyList(),
                usedFallback = true,
            )
        }

        addPrefixes.firstOrNull { lower.startsWith(it) }?.let { prefix ->
            val title = input.substring(prefix.length)
                .replace(Regex("^(de |para |pra )+", RegexOption.IGNORE_CASE), "")
                .trim()
                .trim(':', '-', ' ')
                .replaceFirstChar { if (it.isLowerCase()) it.titlecase() else it.toString() }
            if (title.isNotEmpty()) {
                val priority = when {
                    lower.contains("urgente") || lower.contains("alta prioridade") -> "HIGH"
                    lower.contains("baixa prioridade") -> "LOW"
                    else -> "MEDIUM"
                }
                return com.example.data.model.TaskAssistantResult(
                    reply = "Criei a tarefa \"$title\".",
                    actions = listOf(
                        com.example.data.model.TaskAssistantAction(
                            type = "create",
                            title = title,
                            priority = priority,
                        ),
                    ),
                    usedFallback = true,
                )
            }
        }

        if (lower.contains("quais") || lower.contains("lista") || lower.contains("minhas tarefas") ||
            lower.contains("o que tenho") || lower.contains("pendentes") || lower.contains("my tasks")
        ) {
            val open = tasks.filter { !it.isCompleted }
            val reply = if (open.isEmpty()) {
                "Você não tem tarefas pendentes agora."
            } else {
                "Você tem ${open.size} pendente(s): " + open.take(5).joinToString(", ") { it.title } + "."
            }
            return com.example.data.model.TaskAssistantResult(
                reply = reply,
                actions = listOf(com.example.data.model.TaskAssistantAction(type = "list")),
                usedFallback = true,
            )
        }

        val diagnostic = if (!isLiveAiEnabled()) {
            "A conversa livre com a IA está offline porque a chave QWEN_API_KEY não está configurada. Configure a chave nos Secrets para conversar sobre qualquer assunto."
        } else {
            "Não consegui alcançar a IA agora para responder livremente. Verifique sua conexão e tente novamente em instantes."
        }
        return com.example.data.model.TaskAssistantResult(
            reply = diagnostic,
            actions = emptyList(),
            usedFallback = true,
        )
    }

    /**
     * Quando o usuário inicia uma tarefa na Lousa, a IA orienta sobre os requisitos
     * e pergunta se cada requisito já foi cumprido.
     */
    suspend fun requestTaskStartGuidance(
        title: String,
        description: String,
        requirements: List<String>,
        responseLanguageName: String = "Português (BR)",
    ): String = withContext(Dispatchers.IO) {
        val cleanTitle = title.trim().ifEmpty { "Tarefa" }
        val cleanDesc = description.trim()
        val cleanReqs = requirements.map { it.trim() }.filter { it.isNotEmpty() }

        val reqBlock = if (cleanReqs.isEmpty()) {
            "(Nenhum requisito específico cadastrado ainda.)"
        } else {
            cleanReqs.mapIndexed { idx, r -> "${idx + 1}. $r" }.joinToString("\n")
        }

        val systemPrompt = listOf(
            "You are Chispa, a supportive and practical task coach speaking in $responseLanguageName.",
            "The user just started the task below on their Lousa board.",
            "Briefly guide them on how to tackle it and EXPLICITLY ask whether they have already fulfilled each listed requirement so they can check it off.",
            "If no requirements are listed, suggest 2 quick practical first steps and ask if they are ready to start.",
            "Keep it concise, natural, and warm (2-4 short sentences). NO markdown, NO asterisks, NO bullet symbols, NO emojis.",
        ).joinToString("\n")

        val userPrompt = buildString {
            append("Tarefa iniciada: ").append(cleanTitle).append('\n')
            if (cleanDesc.isNotEmpty()) append("Descrição: ").append(cleanDesc).append('\n')
            append("Requisitos:\n").append(reqBlock)
        }

        val raw = callQwen(
            messages = listOf(
                ChatHistoryTurn("system", systemPrompt),
                ChatHistoryTurn("user", userPrompt),
            ),
            temperature = 0.6,
            maxTokens = 280,
        )
        if (!raw.isNullOrBlank()) {
            val cleaned = stripMarkdownForSpeech(raw).trim()
            if (cleaned.isNotEmpty()) return@withContext cleaned
        }

        // Fallback local direto e útil listando os requisitos reais da tarefa
        if (cleanReqs.isEmpty()) {
            if (cleanDesc.isNotEmpty()) {
                "Tarefa \"$cleanTitle\" iniciada. Lembrete: $cleanDesc. Pronto para dar o primeiro passo?"
            } else {
                "Tarefa \"$cleanTitle\" iniciada. Adicione regras ou requisitos em Config se quiser um checklist guiado. Pronto para começar?"
            }
        } else {
            val questions = cleanReqs.joinToString(" ") { req ->
                "Você já cumpriu: $req?"
            }
            "Tarefa \"$cleanTitle\" iniciada! Vamos checar seus requisitos: $questions Marque cada item conforme concluir."
        }
    }

    /**
     * Gera o sermão motivacional realista do Modo Sermão explicando a importância
     * da tarefa e as consequências de deixá-la parada.
     */
    suspend fun requestTaskSermonMessage(
        taskTitle: String,
        taskDescription: String,
        idleMinutes: Long,
        agendaSummary: String,
        responseLanguageName: String = "Português (BR)",
        heavySwearModeEnabled: Boolean = false,
        heavySwearLevel: SwearModeLevel = SwearModeLevel.SUPER_HEAVY,
        blockProfanity: Boolean = false,
    ): String = withContext(Dispatchers.IO) {
        val cleanTitle = taskTitle.trim().ifEmpty { "sua tarefa prioritária" }
        val systemPrompt = buildList {
            if (heavySwearModeEnabled) {
                add(PersonalityPromptBuilder.buildSwearModePrompt(level = heavySwearLevel, isTaskContext = true, blockProfanity = blockProfanity))
            }
            add(
                if (heavySwearModeEnabled) {
                    "You are Chispa in 'Modo Sermão' + MODO XINGAMENTO ${heavySwearLevel.label.uppercase()} speaking in $responseLanguageName."
                } else {
                    "You are Chispa in 'Modo Sermão', a firm, caring, no-excuses accountability coach speaking in $responseLanguageName."
                },
            )
            add("Give a short, punchy, realistic sermon (2-4 spoken sentences) explaining:")
            add("1) Why the task \"$cleanTitle\" matters right now.")
            add("2) What practical consequences happen if the user keeps procrastinating after $idleMinutes minutes idle.")
            add("3) End with a direct call to action to start immediately.")
            add("NO markdown, NO asterisks, NO bullet points, NO emojis. Sound direct and human when spoken aloud.")
        }.joinToString("\n")
        val userPrompt = buildString {
            append("Tarefa: ").append(cleanTitle).append('\n')
            if (taskDescription.isNotBlank()) append("Detalhes: ").append(taskDescription).append('\n')
            append("Tempo parada: ").append(idleMinutes).append(" minutos\n")
            if (agendaSummary.isNotBlank()) append("Contexto: ").append(agendaSummary)
        }
        val raw = callQwen(
            messages = listOf(
                ChatHistoryTurn("system", systemPrompt),
                ChatHistoryTurn("user", userPrompt),
            ),
            temperature = 0.72,
            maxTokens = 240,
        )
        if (!raw.isNullOrBlank()) {
            val cleaned = stripMarkdownForSpeech(raw).trim()
            if (cleaned.isNotEmpty()) return@withContext cleaned
        }
        "Escuta bem: \"$cleanTitle\" está parada há $idleMinutes minutos. Essa tarefa importa para manter sua consistência e sua paz mental; se continuar adiando, o peso só aumenta e compromete o resto do seu dia. Para agora o que está te distraindo e dá o primeiro passo!"
    }

    /**
     * Modo Backtime enxuto: recebe ESTRITAMENTE 1 dado pré-selecionado,
     * o tom escolhido e (somente se existir <=10 min) 1 sugestão curta.
     * Baixo consumo de tokens (maxTokens = 110) e resposta rápida.
     */
    suspend fun requestTaskBacktimeReply(
        singleFact: String,
        tone: com.example.lousa.model.BacktimeTone,
        shortTaskTitle: String?,
        userActivity: String,
        responseLanguageName: String = "Português (BR)",
        heavySwearModeEnabled: Boolean = false,
        heavySwearLevel: SwearModeLevel = SwearModeLevel.SUPER_HEAVY,
        blockProfanity: Boolean = false,
    ): String = withContext(Dispatchers.IO) {
        val toneRule = when (tone) {
            com.example.lousa.model.BacktimeTone.DIRETO ->
                "Tom Direto: cite o dado e a consequência de forma objetiva."
            com.example.lousa.model.BacktimeTone.COBRANCA ->
                "Tom Cobrança: tom firme; pode ser ríspido se o tempo parado for alto."
            com.example.lousa.model.BacktimeTone.RECUPERACAO_MEMORIA ->
                "Tom Recuperação de memória: cite o dado claramente para o usuário lembrar do que está fora do eixo."
            com.example.lousa.model.BacktimeTone.MANUTENCAO ->
                "Tom Manutenção: se estiver indo bem, lembre de não perder o pique, de forma curta."
        }
        val shortRule = if (!shortTaskTitle.isNullOrBlank()) {
            "Tarefa curta disponível (<=10 min): \"${shortTaskTitle.trim()}\". Só sugira se fizer sentido."
        } else {
            "NÃO sugira nenhuma tarefa."
        }
        val systemPrompt = buildList {
            if (heavySwearModeEnabled) {
                add(PersonalityPromptBuilder.buildSwearModePrompt(level = heavySwearLevel, isTaskContext = true, blockProfanity = blockProfanity))
            }
            add("Backtime coach speaking $responseLanguageName. Answer in 1-2 short spoken sentences. NO markdown, NO asterisks, NO emojis.")
            add(toneRule)
            add("Use ONLY this single datum (never invent others): $singleFact")
            add(shortRule)
        }.joinToString("\n")
        val userPrompt = "Estou fazendo agora: ${userActivity.trim().take(160)}"

        val raw = callQwen(
            messages = listOf(
                ChatHistoryTurn("system", systemPrompt),
                ChatHistoryTurn("user", userPrompt),
            ),
            temperature = 0.55,
            maxTokens = 110,
        )
        if (!raw.isNullOrBlank()) {
            val cleaned = stripMarkdownForSpeech(raw).trim()
            if (cleaned.isNotEmpty()) return@withContext cleaned
        }

        val suggestionSuffix = if (!shortTaskTitle.isNullOrBlank()) {
            " Se quiser retomar rápido, faça \"$shortTaskTitle\" (até 10 min)."
        } else {
            ""
        }
        when (tone) {
            com.example.lousa.model.BacktimeTone.DIRETO ->
                "$singleFact. Se continuar nesse ritmo, o atraso aumenta.$suggestionSuffix"
            com.example.lousa.model.BacktimeTone.COBRANCA ->
                "$singleFact. Sem enrolação: volta para o foco agora antes que vire bola de neve.$suggestionSuffix"
            com.example.lousa.model.BacktimeTone.RECUPERACAO_MEMORIA ->
                "Só para te situar: $singleFact. Veja se isso está alinhado com o que você faz agora.$suggestionSuffix"
            com.example.lousa.model.BacktimeTone.MANUTENCAO ->
                "$singleFact. Se estiver no fluxo, segue firme sem perder o pique.$suggestionSuffix"
        }
    }

    /**
     * Conversa guiada do Alarme Inteligente após ganhar a atenção do usuário.
     * Usa perguntas diretas, consequência de adiar, benefício de fazer, requisitos,
     * tempo aproximado e próxima tarefa pendente.
     */
    suspend fun requestSmartAlarmConversationReply(
        session: com.example.lousa.data.SmartAlarmSession,
        userText: String,
        responseLanguageName: String = "Português (BR)",
        heavySwearModeEnabled: Boolean = false,
        heavySwearLevel: SwearModeLevel = SwearModeLevel.SUPER_HEAVY,
        blockProfanity: Boolean = false,
    ): String = withContext(Dispatchers.IO) {
        val reqText = if (session.requirements.isNotEmpty()) {
            session.requirements.joinToString("; ")
        } else {
            "nenhum requisito cadastrado"
        }
        val nextText = session.nextPendingTitle?.takeIf { it.isNotBlank() } ?: "nenhuma outra pendente informada"
        val systemPrompt = buildList {
            if (heavySwearModeEnabled) {
                add(PersonalityPromptBuilder.buildSwearModePrompt(level = heavySwearLevel, isTaskContext = true, blockProfanity = blockProfanity))
            }
            add("You are Chispa in a focused Smart Alarm voice conversation speaking $responseLanguageName.")
            add("You ALREADY got the user's attention for the task \"${session.taskTitle}\".")
            add("Keep your reply short, natural, direct, and great spoken aloud (2-3 concise sentences, NO markdown, NO asterisks, NO emojis).")
            add("Weave in naturally as relevant: direct question to the user, clear consequence of postponing, concrete benefit of doing it now, task requirements ($reqText), approximate duration (${session.estimatedMinutes} min), and next pending task ($nextText).")
            add("End with a brief prompt asking if you can start the task now (or if they already understood).")
        }.joinToString("\n")
        val userPrompt = buildString {
            append("Tarefa: ").append(session.taskTitle).append('\n')
            if (session.taskDescription.isNotBlank()) append("Descrição: ").append(session.taskDescription.take(200)).append('\n')
            append("Turno: ").append(session.conversationTurn + 1).append('\n')
            append("Usuário disse: ").append(userText.trim().ifEmpty { "(em silêncio, continue conduzindo)" })
        }
        val raw = callQwen(
            messages = listOf(
                ChatHistoryTurn("system", systemPrompt),
                ChatHistoryTurn("user", userPrompt),
            ),
            temperature = 0.65,
            maxTokens = 180,
        )
        if (!raw.isNullOrBlank()) {
            val cleaned = stripMarkdownForSpeech(raw).trim()
            if (cleaned.isNotEmpty()) return@withContext cleaned
        }
        com.example.lousa.data.buildGuidedFallbackMessage(session, session.conversationTurn)
    }

    /**
     * Gera N passos objetivos e sequenciais para organizar a execução de uma tarefa.
     */
    suspend fun generateTaskStepsWithAi(
        taskTitle: String,
        taskDescription: String,
        totalMinutes: Int,
        stepCount: Int,
        responseLanguageName: String = "Português (BR)",
    ): List<String> = withContext(Dispatchers.IO) {
        val count = stepCount.coerceIn(2, 10)
        val systemPrompt = listOf(
            "You organize tasks into exactly $count concise, concrete, sequential action steps in $responseLanguageName.",
            "Output ONLY a valid JSON array of $count short strings (no code fences, no extra prose).",
            "Each step should be practical and under 65 characters.",
        ).joinToString("\n")
        val userPrompt = "Tarefa: \"$taskTitle\" (${totalMinutes} min). " +
            (if (taskDescription.isNotBlank()) "Detalhes: ${taskDescription.take(180)}" else "")
        val raw = callQwen(
            messages = listOf(
                ChatHistoryTurn("system", systemPrompt),
                ChatHistoryTurn("user", userPrompt),
            ),
            temperature = 0.45,
            maxTokens = 260,
        )
        if (!raw.isNullOrBlank()) {
            val cleaned = raw
                .removePrefix("```json")
                .removePrefix("```JSON")
                .removePrefix("```")
                .removeSuffix("```")
                .trim()
            val parsed = runCatching {
                val start = cleaned.indexOf('[')
                val end = cleaned.lastIndexOf(']')
                val candidate = if (start >= 0 && end > start) cleaned.substring(start, end + 1) else cleaned
                val arr = json.parseToJsonElement(candidate) as? JsonArray ?: return@runCatching emptyList()
                arr.mapNotNull { it.jsonPrimitive.contentOrNull?.trim()?.takeIf { s -> s.isNotEmpty() } }.take(count)
            }.getOrDefault(emptyList())
            if (parsed.size >= 2) return@withContext parsed
        }
        emptyList()
    }

    /**
     * Generates a short, funny, fast-switching silence banter script among 2..3 active
     * characters using strict `[NOME] fala` tags for multi-voice Kokoro TTS playback.
     */
    suspend fun generateRosterSilenceBanter(
        activeCharacters: List<com.example.data.model.TutorCharacterSpec>,
        recentLines: List<String>,
        userName: String,
        userGender: com.example.data.model.UserGender,
        rotationSeed: Int,
    ): List<com.example.data.model.NamedDialogueTurn> = withContext(Dispatchers.IO) {
        if (activeCharacters.size < 2) {
            return@withContext com.example.data.model.SilenceBanterBank.pickFallbackScene(
                activeCharacters = activeCharacters,
                rotationSeed = rotationSeed,
            )
        }
        val prompt = com.example.data.model.SilenceBanterBank.buildSilenceBanterPrompt(
            activeCharacters = activeCharacters,
            recentLines = recentLines,
            userName = userName,
            userGender = userGender,
            rotationSeed = rotationSeed,
        )
        val raw = callQwen(
            messages = listOf(
                ChatHistoryTurn("system", prompt),
                ChatHistoryTurn("user", "Gere agora a cena curta entre os personagens usando apenas [NOME] fala."),
            ),
            temperature = 0.92,
            maxTokens = 280,
        )
        if (!raw.isNullOrBlank()) {
            val parsed = com.example.data.model.parseNamedDialogueTurns(raw, activeCharacters)
            if (parsed.size >= 2) {
                return@withContext parsed.take(6)
            }
        }
        com.example.data.model.SilenceBanterBank.pickFallbackScene(
            activeCharacters = activeCharacters,
            rotationSeed = rotationSeed,
        )
    }
}
