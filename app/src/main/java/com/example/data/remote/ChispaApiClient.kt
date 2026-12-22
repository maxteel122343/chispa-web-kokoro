package com.example.data.remote

import com.example.BuildConfig
import com.example.data.model.ActiveGrammarVoiceContext
import com.example.data.model.FlameMood
import com.example.data.model.GeneratedCardDraft
import com.example.data.model.GlobalTutorPersonality
import com.example.data.model.RoastIntensity
import com.example.data.model.StudySituation
import com.example.data.model.TutorReply
import com.example.data.model.TutorSituationType
import kotlinx.coroutines.Dispatchers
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
import java.util.concurrent.TimeUnit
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
    val cefrLevel: String,
    val roastIntensity: RoastIntensity,
    val conversationMode: Boolean = false,
    val isNudge: Boolean = false,
    val recentHistory: List<ChatHistoryTurn> = emptyList(),
    val activeSituation: StudySituation? = null,
    val grammarContext: ActiveGrammarVoiceContext? = null,
    val memories: List<MemoryNote> = emptyList(),
    val globalPersonality: GlobalTutorPersonality = GlobalTutorPersonality(),
    val consecutiveMistakes: Int = 0,
    val recentlyUsedPersonalityItems: List<String> = emptyList(),
    val pendingRepeatPhrase: String = "",
    val repeatAttemptCount: Int = 0,
    val userMatchedRepeat: Boolean = false,
    val justCompletedRepeatPhrase: String = "",
    val fuelLevel: Float = 0.90f,
    val psychologicalIntensity: Float = 0f,
    val waterHits: Int = 0,
    val woodFeeds: Int = 0,
    val recentPropContext: String = "",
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
    private val json = Json { ignoreUnknownKeys = true }
    private val jsonMediaType = "application/json; charset=utf-8".toMediaType()

    private val qwenBaseUrl = "https://api.uncensoredllm.ai/v1/chat/completions"
    private val qwenModel = "qwen4-35b-a3b-uncensored"

    companion object {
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
                return targetTokens[0] in userTokens
            }

            val hits = targetTokens.count { it in userTokens }
            val ratio = hits.toDouble() / targetTokens.size.toDouble()
            return ratio >= 0.78 && hits >= 2
        }

        private fun normalizeForRepeatMatch(raw: String): String {
            val noDiacritics = java.text.Normalizer.normalize(raw, java.text.Normalizer.Form.NFD)
                .replace(Regex("\\p{InCombiningDiacriticalMarks}+"), "")
            return noDiacritics
                .lowercase()
                .replace(Regex("[^\\p{L}\\p{N}\\s']"), " ")
                .replace(Regex("\\s+"), " ")
                .trim()
        }
    }

    fun isLiveAiEnabled(): Boolean = isConfiguredKey(BuildConfig.QWEN_API_KEY)

    private fun isConfiguredKey(raw: String?): Boolean {
        val trimmed = raw?.trim().orEmpty()
        return trimmed.isNotEmpty() &&
            !trimmed.uppercase().contains("DEFAULT_VALUE") &&
            !trimmed.uppercase().startsWith("YOUR_")
    }

    suspend fun requestTutorReply(payload: TutorRequestPayload): TutorReply =
        withContext(Dispatchers.IO) {
            val temperature = when (payload.roastIntensity) {
                RoastIntensity.PLAYFUL -> 0.72
                RoastIntensity.SURGICAL -> 0.62
                RoastIntensity.SPICY -> 0.80
            }
            val messages = buildList {
                add(ChatHistoryTurn("system", buildSystemPrompt(payload)))
                payload.recentHistory.takeLast(if (payload.conversationMode) 6 else 8).forEach {
                    add(ChatHistoryTurn(it.role, it.content.take(300)))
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
            val raw = callQwen(
                messages = messages,
                temperature = temperature,
                maxTokens = if (payload.conversationMode) 145 else 235,
            )
            if (raw.isNullOrBlank()) {
                buildLocalFallbackReply(payload)
            } else {
                parseTutorReply(raw, payload)
            }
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

        return runCatching {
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
        val intensityGuidance = when (p.roastIntensity) {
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

        val recentMemories = p.memories.take(10)
        val memoriesSection = if (recentMemories.isNotEmpty()) {
            "Relevant tutor memories from previous sessions:\n" +
                recentMemories.joinToString("\n") { "- [${it.category}] ${it.content}" }
        } else {
            "Relevant tutor memories: None recorded yet."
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
            p.pendingRepeatPhrase.isNotBlank() && !p.userMatchedRepeat -> {
                val attemptNumber = p.repeatAttemptCount + 1
                val escalationNote = when {
                    attemptNumber >= 3 -> "This is attempt #$attemptNumber! Be extra persistent and playfully refuse to move on — slow it down slightly and dare them to repeat every word cleanly right now."
                    attemptNumber == 2 -> "This is attempt #$attemptNumber! Call them out cheekily for dodging or missing the phrase, tease what they said instead, and insist they repeat it properly right now."
                    else -> "They did NOT repeat the corrected phrase yet! Tease them playfully for ignoring it or slipping up, and firmly demand they repeat it right now."
                }
                """
                PERSISTENT REPEAT CHECK (HIGHEST PRIORITY):
                - You previously corrected the learner and asked them to repeat: "${p.pendingRepeatPhrase}"
                - $escalationNote
                - You MUST keep [CERTO] as "${p.pendingRepeatPhrase}" (do NOT drop it or switch topics yet).
                - Do NOT abandon this phrase in [DESAFIO]: demand they say "${p.pendingRepeatPhrase}" out loud RIGHT NOW.
                """.trimIndent()
            }
            p.userMatchedRepeat && p.justCompletedRepeatPhrase.isNotBlank() -> {
                """
                REPEAT SUCCESS ON THIS TURN:
                - The learner FINALLY repeated the corrected phrase "${p.justCompletedRepeatPhrase}" properly!
                - Set [HUMOR] to happy.
                - In [ROAST], playfully celebrate/tease them with cheeky relief ("finally!", "see, that wasn't so hard!") — then STILL playfully tease the CONTENT/IDEA of what they said originally.
                - Set [ERRADO] and [CERTO] to none unless they introduced a brand-new clear error.
                """.trimIndent()
            }
            else -> ""
        }

        val psychologicalSection = buildList {
            if (p.waterHits > 0 || p.woodFeeds > 0 || p.fuelLevel < 0.35f || p.recentPropContext.isNotBlank()) {
                add("PSYCHOLOGICAL STATE & FIRE DYNAMICS:")
                add("- Flame fuel: ${(p.fuelLevel * 100).toInt()}%, Psychological intensity: ${(p.psychologicalIntensity * 100).toInt()}% (waterSplashes=${p.waterHits}, woodFeeds=${p.woodFeeds}).")
                if (p.waterHits > p.woodFeeds) {
                    add("- Because the learner splashed water on you, intensify your personality: be sharper, more demanding, dramatic, or playfully appealing — and creatively pull details from tutor memories when relevant!")
                } else if (p.woodFeeds > p.waterHits) {
                    add("- Because the learner fed you firewood, be warmer, happier, more generous, and encouraging — creatively weaving tutor memories into warm callbacks!")
                }
                if (p.psychologicalIntensity >= 0.35f && p.memories.isNotEmpty()) {
                    add("- HIGH INTENSITY MEMORY BOOST: Actively weave one saved tutor memory in a bold, surprising, creative way!")
                }
                if (p.fuelLevel < 0.34f) {
                    add("- LOW FUEL: Your flame is running low! Playfully ask the learner to drag firewood (lenha) from the corner or catch falling fuel if you want more energy.")
                }
                if (p.recentPropContext.isNotBlank()) {
                    add("- Recent physical interaction right before this turn: ${p.recentPropContext}. Reference it briefly and naturally if fitting!")
                }
            }
        }.joinToString("\n")

        return buildList {
            add("You are Chispa, a sharp, memorable, witty, voice-first language tutor.")
            add("Learner profile:")
            add("- Target language: ${p.targetLanguageName} (${p.targetLanguageCode})")
            add("- Native language: ${p.nativeLanguageName} (${p.nativeLanguageCode})")
            add("- CEFR level: ${p.cefrLevel}")
            add("- Roast intensity: ${p.roastIntensity.name} — $intensityGuidance")
            add(situationSection)
            add(grammarSection)
            add(memoriesSection)
            if (psychologicalSection.isNotEmpty()) {
                add(psychologicalSection)
            }
            add("Instructions:")
            addAll(liveConvInstructions)
            add("- Use ${p.nativeLanguageName} briefly only when clarifying subtle grammar slips; speak mostly in ${p.targetLanguageName}.")
            add("- Voice identity: Think of an expressive, cheeky, lovable companion — confident and amused when catching slips (playfully teasing with a grin, never cruel or hateful), genuinely thrilled and curious when the learner nails it, and visibly discouraged if they go off-topic or keep dodging.")
            add("- Answer-driven provocation rule (ALWAYS, EVEN WHEN THEY SPEAK CORRECTLY): Never behave like a generic interviewer firing off disconnected questions! Latch directly onto a concrete detail, opinion, excuse, choice, or claim in the learner's LAST answer and tease/provoke them playfully about it to spark real engagement. Provocation happens whether they made a mistake OR spoke perfectly!")
            add("- Never use asterisks (*), markdown bold/italics, emojis, or bullet symbols in your reply.")
            if (persistenceSection.isNotEmpty()) {
                add(persistenceSection)
            }
            val personalitySection = PersonalityPromptBuilder.buildPromptSection(
                personality = p.globalPersonality,
                isNudge = p.isNudge,
                consecutiveMistakes = p.consecutiveMistakes,
                recentlyUsedItems = p.recentlyUsedPersonalityItems,
            )
            if (personalitySection.isNotEmpty()) {
                add(personalitySection)
            }
            add("- Keep every section ultra-concise for fast voice turnaround (1 short punchy sentence each).")
            add("- You MUST respond using EXACTLY these sections in order, with no extra preamble or closing text:")
            add("[HUMOR] One word only: happy, angry, sad, disgust, curious, or cute (happy = nailed it/warm/excited, angry = fierce cheeky roast or persistent push, sad = silence/low fuel/hurt, disgust = very ugly painful error, curious = intrigued by an unexpected answer/wanting details, cute = pleading for wood/sweet effort/adorable teasing).")
            add("[ERRADO] Exact short phrase the learner said wrong (max 10 words), or none if they spoke well.")
            add("[CERTO] Exact short natural corrected phrase ONLY (max 12 words), or none if no fix needed.")
            add("[ROAST] Expressive personality reaction FIRST — react directly to what they actually answered with playful provocation/teasing (EVEN if there was no grammar error!), optionally blending a context-fitting surprise expression, adjective for the learner, or analogy — never forced, never mean.")
            add("[CORREÇÃO] THEN give clear, didactic spoken explanation saying why (in ${p.nativeLanguageName} or ${p.targetLanguageName}) and how to say it naturally (or if no error, briefly acknowledge one strong point in what they said).")
            add("[DESAFIO] If [CERTO] is NOT none, PERSISTENTLY ask the learner to repeat that EXACT [CERTO] phrase out loud right now (do NOT let them skip it). If [CERTO] is none, drop a cheeky provocation reacting specifically to their answer instead of asking a random unrelated question.")
        }.joinToString("\n")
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
        val moodRegex = Regex("\\[(?:HUMOR|MOOD)]\\s*:?\\s*([a-zA-ZÀ-ÿ]+)", RegexOption.IGNORE_CASE)
        val wrongRegex = Regex("\\[(?:ERRADO|WRONG)]\\s*:?\\s*([\\s\\S]*?)(?=\\s*\\[(?:CERTO|CORRECT|CORRE(?:ÇÃO|CAO|CTION)|ROAST|DESAFIO|CHALLENGE|HUMOR|MOOD)]|\\s*$)", RegexOption.IGNORE_CASE)
        val rightRegex = Regex("\\[(?:CERTO|CORRECT)]\\s*:?\\s*([\\s\\S]*?)(?=\\s*\\[(?:ERRADO|WRONG|CORRE(?:ÇÃO|CAO|CTION)|ROAST|DESAFIO|CHALLENGE|HUMOR|MOOD)]|\\s*$)", RegexOption.IGNORE_CASE)
        val corrRegex = Regex("\\[CORRE(?:ÇÃO|CAO|CTION)]\\s*:?\\s*([\\s\\S]*?)(?=\\s*\\[(?:ROAST|DESAFIO|CHALLENGE|HUMOR|MOOD|ERRADO|WRONG|CERTO|CORRECT)]|\\s*$)", RegexOption.IGNORE_CASE)
        val roastRegex = Regex("\\[ROAST]\\s*:?\\s*([\\s\\S]*?)(?=\\s*\\[(?:CORRE(?:ÇÃO|CAO|CTION)|DESAFIO|CHALLENGE|HUMOR|MOOD|ERRADO|WRONG|CERTO|CORRECT)]|\\s*$)", RegexOption.IGNORE_CASE)
        val challRegex = Regex("\\[(?:DESAFIO|CHALLENGE)]\\s*:?\\s*([\\s\\S]*?)(?=\\s*\\[(?:CORRE(?:ÇÃO|CAO|CTION)|ROAST|HUMOR|MOOD|ERRADO|WRONG|CERTO|CORRECT)]|\\s*$)", RegexOption.IGNORE_CASE)

        val explicitMoodTag = moodRegex.find(cleaned)?.groupValues?.get(1)?.trim()
        val strippedWithoutMoodTag = cleaned.replace(moodRegex, "").trim()

        val rawWrong = stripMarkdownForSpeech(wrongRegex.find(strippedWithoutMoodTag)?.groupValues?.get(1).orEmpty())
            .trim('"', '\'', '“', '”')
        val rawRight = stripMarkdownForSpeech(rightRegex.find(strippedWithoutMoodTag)?.groupValues?.get(1).orEmpty())
            .trim('"', '\'', '“', '”')
        val cleanWrong = rawWrong.takeUnless { it.equals("none", ignoreCase = true) || it.equals("nenhum", ignoreCase = true) || it == "-" }.orEmpty()
        val cleanRight = rawRight.takeUnless { it.equals("none", ignoreCase = true) || it.equals("nenhum", ignoreCase = true) || it == "-" }.orEmpty()

        val extractedCorrection = stripMarkdownForSpeech(corrRegex.find(strippedWithoutMoodTag)?.groupValues?.get(1).orEmpty())
        val extractedRoast = stripMarkdownForSpeech(roastRegex.find(strippedWithoutMoodTag)?.groupValues?.get(1).orEmpty())
        val extractedChallenge = stripMarkdownForSpeech(challRegex.find(strippedWithoutMoodTag)?.groupValues?.get(1).orEmpty())
        val hasTags = extractedCorrection.isNotEmpty() || extractedRoast.isNotEmpty() || extractedChallenge.isNotEmpty()

        val correction = if (hasTags) {
            extractedCorrection.ifEmpty { cleanRight.ifEmpty { "Solid attempt — keep focusing on natural phrasing and rhythm." } }
        } else {
            stripMarkdownForSpeech(strippedWithoutMoodTag)
        }
        // Speak personality reaction FIRST, then didactic correction, then next challenge
        val spokenText = stripMarkdownForSpeech(
            listOf(extractedRoast, correction, extractedChallenge)
                .filter { it.isNotBlank() }
                .joinToString(" ")
                .ifEmpty { strippedWithoutMoodTag },
        )

        val wordCount = p.userText.trim().split(Regex("\\s+")).count { it.isNotBlank() }
        val xpAwarded = if (p.isNudge) {
            0
        } else {
            12 + min(wordCount, 24) / 2 + if (p.activeSituation != null || p.grammarContext != null) 5 else 0
        }

        val mood = detectFlameMood(
            explicitTag = explicitMoodTag,
            correction = correction,
            roast = extractedRoast,
            userText = p.userText,
            isNudge = p.isNudge,
        )

        // If the LLM didn't emit explicit [ERRADO]/[CERTO] but the learner made a slip, try quoted snippets
        val quotedParts = if (cleanRight.isEmpty()) {
            Regex("[\"“]([^\"”]{2,64})[\"”]").findAll(correction).map { it.groupValues[1].trim() }.toList()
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
            roast = extractedRoast,
            nextChallenge = extractedChallenge,
            spokenText = spokenText,
            xpAwarded = xpAwarded,
            isPlaceholder = false,
            memorySuggestion = null,
            mood = mood,
            wrongPhrase = finalWrong,
            suggestedPhrase = finalRight,
        )
    }

    private fun buildLocalFallbackReply(p: TutorRequestPayload): TutorReply {
        val pendingTarget = p.pendingRepeatPhrase.trim()
        if (p.isNudge) {
            val nudgeCue = PersonalityPromptBuilder.pickOptionalFallbackCue(
                situation = TutorSituationType.SILENCE_HESITATION,
                personality = p.globalPersonality,
                recentlyUsedItems = p.recentlyUsedPersonalityItems,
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

        // Persistent repeat enforcement when the learner didn't repeat the corrected phrase
        if (pendingTarget.isNotEmpty() && !p.userMatchedRepeat) {
            val attemptNumber = p.repeatAttemptCount + 1
            val roast = when {
                attemptNumber >= 3 -> "Attempt $attemptNumber and you're STILL dodging \"$pendingTarget\"? Bold strategy — too bad I'm stubborn!"
                userSnippet.isNotEmpty() -> "Cute answer about \"$userSnippet\", seriously — but don't think that distracts me from the phrase you skipped!"
                else -> "Nope, nice try — that wasn't the phrase I asked you to repeat!"
            }
            val correction = "Continue focado na forma correta: \"$pendingTarget\"."
            val nextChallenge = "Repeat \"$pendingTarget\" out loud right now — slowly and clearly, no skipping!"
            val mood = if (attemptNumber >= 3) FlameMood.SAD else FlameMood.ANGRY
            return TutorReply(
                correction = correction,
                roast = roast,
                nextChallenge = nextChallenge,
                spokenText = stripMarkdownForSpeech("$roast $correction $nextChallenge"),
                xpAwarded = 4,
                isPlaceholder = true,
                mood = mood,
                wrongPhrase = userText.take(52),
                suggestedPhrase = pendingTarget,
            )
        }

        // Learner finally repeated the corrected phrase!
        if (p.userMatchedRepeat && p.justCompletedRepeatPhrase.isNotBlank()) {
            val completed = p.justCompletedRepeatPhrase
            val roast = when (p.roastIntensity) {
                RoastIntensity.PLAYFUL -> "YES, finally! See how clean \"$completed\" sounded? Told you you had it in you!"
                RoastIntensity.SURGICAL -> "Clean repetition on \"$completed\". That's the standard I expect every single turn."
                RoastIntensity.SPICY -> "Look at that miracle — \"$completed\" actually came out right! Don't get cocky yet though."
            }
            val correction = "Pronúncia e estrutura aprovadas em \"$completed\"."
            val nextChallenge = "Now defend your point — are you really sticking with \"$completed\" or was that just an excuse?"
            return TutorReply(
                correction = correction,
                roast = roast,
                nextChallenge = nextChallenge,
                spokenText = stripMarkdownForSpeech("$roast $correction $nextChallenge"),
                xpAwarded = 20,
                isPlaceholder = true,
                mood = FlameMood.HAPPY,
            )
        }

        val sceneTag = when {
            p.activeSituation != null -> " (${p.activeSituation.title})"
            p.grammarContext != null -> " (${p.grammarContext.topicTitle})"
            else -> ""
        }
        val memoryTag = if (p.memories.isNotEmpty()) {
            " (I still remember your notes, don't think I forgot.)"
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
}
