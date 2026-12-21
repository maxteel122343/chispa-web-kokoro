package com.example.data.ai

import com.example.data.local.TutorMemoryEntity
import com.example.data.model.ActiveGrammarVoiceContext
import com.example.data.model.CefrLevel
import com.example.data.model.GeneratedCardDraft
import com.example.data.model.ResponseMode
import com.example.data.model.RoastIntensity
import com.example.data.model.StudySituation
import com.example.data.model.SupportedLanguages
import com.example.data.model.TutorReply
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow

sealed interface TutorTurnEvent {
    data class Partial(
        val rawText: String,
        val previewReply: TutorReply,
    ) : TutorTurnEvent

    data class SpeechSegment(
        val index: Int,
        val text: String,
        val sectionLabel: String? = null,
    ) : TutorTurnEvent

    data class Completed(
        val reply: TutorReply,
    ) : TutorTurnEvent
}

/**
 * Contract for Chispa's AI tutor capabilities.
 *
 * Production requests go through the authenticated Vercel proxy (`BuildConfig.CHISPA_CHAT_URL`)
 * using the active Supabase Bearer JWT so `QWEN_API_KEY` stays strictly server-side.
 * [LocalPlaceholderTutorAiRepository] provides offline sample responses when explicitly offline.
 */
interface TutorAiRepository {
    val isPlaceholderMode: Boolean

    suspend fun replyToMessage(
        userText: String,
        targetLanguageCode: String,
        nativeLanguageCode: String,
        cefrLevel: CefrLevel,
        roastIntensity: RoastIntensity,
        activeSituation: StudySituation?,
        memories: List<TutorMemoryEntity>,
        grammarContext: ActiveGrammarVoiceContext? = null,
        responseMode: ResponseMode = ResponseMode.DYNAMIC,
    ): TutorReply

    fun streamReplyToMessage(
        userText: String,
        targetLanguageCode: String,
        nativeLanguageCode: String,
        cefrLevel: CefrLevel,
        roastIntensity: RoastIntensity,
        activeSituation: StudySituation?,
        memories: List<TutorMemoryEntity>,
        grammarContext: ActiveGrammarVoiceContext? = null,
        responseMode: ResponseMode = ResponseMode.DYNAMIC,
    ): Flow<TutorTurnEvent> = flow {
        val reply = replyToMessage(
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
        if (reply.spokenText.isNotBlank()) {
            emit(TutorTurnEvent.SpeechSegment(index = 0, text = reply.spokenText))
        }
        emit(TutorTurnEvent.Completed(reply))
    }

    suspend fun generateFlashcards(
        topic: String,
        count: Int,
        targetLanguageCode: String,
        nativeLanguageCode: String,
        cefrLevel: CefrLevel,
    ): List<GeneratedCardDraft>

    suspend fun generateLessonPrompt(
        lessonTitle: String,
        targetLanguageCode: String,
        cefrLevel: CefrLevel,
        roastIntensity: RoastIntensity,
    ): String
}

class LocalPlaceholderTutorAiRepository : TutorAiRepository {
    override val isPlaceholderMode: Boolean = true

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
        delay(350L)

        val trimmed = userText.trim()
        val language = SupportedLanguages.byCode(targetLanguageCode)
        val nativeLabel = SupportedLanguages.nativeName(nativeLanguageCode)
        val wordCount = trimmed.split(Regex("\\s+")).count { it.isNotBlank() }
        val xp = (10 + (wordCount.coerceAtMost(20) / 2) + if (activeSituation != null || grammarContext != null) 5 else 0)

        val memorySuggestion = if (wordCount in 1..4) {
            "Practice expanding short answers with one reason or detail (${language.code})."
        } else null

        if (responseMode == ResponseMode.DYNAMIC) {
            val dynamicReply = buildDynamicSample(trimmed, language.name, cefrLevel, roastIntensity, activeSituation, grammarContext)
            return TutorReply(
                correction = "",
                roast = "",
                nextChallenge = "",
                spokenText = dynamicReply,
                xpAwarded = xp,
                isPlaceholder = true,
                memorySuggestion = memorySuggestion,
            )
        }

        val correction = buildCorrection(trimmed, language.name, cefrLevel, wordCount, grammarContext)
        val roast = buildRoast(roastIntensity, cefrLevel, activeSituation, grammarContext, memories.size, wordCount)
        val nextChallenge = buildNextChallenge(language.name, nativeLabel, cefrLevel, activeSituation, grammarContext, memories)
        val spokenText = "$correction $roast $nextChallenge"

        return TutorReply(
            correction = correction,
            roast = roast,
            nextChallenge = nextChallenge,
            spokenText = spokenText,
            xpAwarded = xp,
            isPlaceholder = true,
            memorySuggestion = memorySuggestion,
        )
    }

    override suspend fun generateFlashcards(
        topic: String,
        count: Int,
        targetLanguageCode: String,
        nativeLanguageCode: String,
        cefrLevel: CefrLevel,
    ): List<GeneratedCardDraft> {
        delay(350L)
        val safeTopic = topic.trim().ifEmpty { "Everyday speaking" }
        val lang = SupportedLanguages.byCode(targetLanguageCode)
        val targetCount = count.coerceIn(1, 8)
        val templates = listOf(
            GeneratedCardDraft(
                word = "$safeTopic — opener",
                definition = "Sample ${lang.name} (${cefrLevel.code}) phrase to start talking about $safeTopic.",
                translation = "Sample starter ($nativeLanguageCode)",
                exampleSentence = "When it comes to $safeTopic, here is how I usually see it.",
            ),
            GeneratedCardDraft(
                word = "$safeTopic — nuance",
                definition = "Sample connector to contrast ideas while discussing $safeTopic.",
                translation = "On the other hand",
                exampleSentence = "On the one hand, $safeTopic sounds easy; on the other, timing matters.",
            ),
            GeneratedCardDraft(
                word = "$safeTopic — follow-up",
                definition = "Sample question keeping a conversation about $safeTopic alive.",
                translation = "What about you?",
                exampleSentence = "That works for me — how do you normally handle $safeTopic?",
            ),
            GeneratedCardDraft(
                word = "$safeTopic — idiom",
                definition = "Sample idiomatic cue (${cefrLevel.code}) to sound less textbook on $safeTopic.",
                translation = "Long story short",
                exampleSentence = "Long story short, practicing $safeTopic out loud beats memorising lists.",
            ),
            GeneratedCardDraft(
                word = "$safeTopic — reaction",
                definition = "Sample natural agreement reaction for $safeTopic roleplays.",
                translation = "Fair point",
                exampleSentence = "Fair point — I hadn't looked at $safeTopic from that angle.",
            ),
            GeneratedCardDraft(
                word = "$safeTopic — clarification",
                definition = "Sample polite way to buy thinking time during $safeTopic.",
                translation = "Let me rephrase that",
                exampleSentence = "Let me rephrase that so my point about $safeTopic is clearer.",
            ),
            GeneratedCardDraft(
                word = "$safeTopic — closer",
                definition = "Sample wrap-up expression to finish a $safeTopic turn cleanly.",
                translation = "Sounds like a plan",
                exampleSentence = "Sounds like a plan — let's revisit $safeTopic tomorrow.",
            ),
            GeneratedCardDraft(
                word = "$safeTopic — emphasis",
                definition = "Sample emphasis marker suited to ${cefrLevel.code} learners.",
                translation = "What really stands out",
                exampleSentence = "What really stands out about $safeTopic is how quickly rhythm improves.",
            ),
        )
        return templates.take(targetCount)
    }

    override suspend fun generateLessonPrompt(
        lessonTitle: String,
        targetLanguageCode: String,
        cefrLevel: CefrLevel,
        roastIntensity: RoastIntensity,
    ): String {
        val lang = SupportedLanguages.byCode(targetLanguageCode)
        return "Sample ${lang.name} (${cefrLevel.code}, ${roastIntensity.title}) warm-up: Give me two quick sentences about \"$lessonTitle\" — don't overthink it, just speak!"
    }

    private fun buildDynamicSample(
        userText: String,
        languageName: String,
        cefrLevel: CefrLevel,
        intensity: RoastIntensity,
        situation: StudySituation?,
        grammarContext: ActiveGrammarVoiceContext?,
    ): String {
        val contextHint = when {
            situation != null -> " (${situation.title})"
            grammarContext != null -> " (${grammarContext.topicTitle})"
            else -> ""
        }
        val tone = when (intensity) {
            RoastIntensity.PLAYFUL -> "Boa tentativa$contextHint!"
            RoastIntensity.SPICY -> "Olha só$contextHint, já vi mais ousadia — mas tá indo bem!"
            RoastIntensity.SURGICAL -> "Direto ao ponto$contextHint:"
        }
        return if (userText.isBlank()) {
            "$tone Me manda uma frase completa em $languageName ($cefrLevel) para a gente conversar."
        } else {
            "$tone Entendi \"$userText\" em $languageName. Agora me responde em uma frase curta com mais um detalhe!"
        }
    }

    private fun buildCorrection(
        userText: String,
        languageName: String,
        cefrLevel: CefrLevel,
        wordCount: Int,
        grammarContext: ActiveGrammarVoiceContext?,
    ): String = when {
        wordCount == 0 ->
            "Sample note: I didn't catch any words yet — try giving me one full thought in $languageName."
        grammarContext != null ->
            "Sample note (${grammarContext.topicTitle}, $cefrLevel): Good attempt on \"$userText\". Check verb agreement and tense consistency for this topic."
        wordCount <= 3 ->
            "Sample note ($cefrLevel): Clear start with \"$userText\". Try expanding it into a full clause with a verb and a quick reason."
        userText.endsWith("?") ->
            "Sample note ($cefrLevel): Nice question! In natural $languageName, keep the verb tense consistent and drop any extra filler words."
        else ->
            "Sample note ($cefrLevel): Good energy on \"$userText\". Watch preposition choices and keep your sentence cadence crisp and direct."
    }

    private fun buildRoast(
        intensity: RoastIntensity,
        cefrLevel: CefrLevel,
        situation: StudySituation?,
        grammarContext: ActiveGrammarVoiceContext?,
        memoryCount: Int,
        wordCount: Int,
    ): String {
        val sceneTag = when {
            situation != null -> " (${situation.title})"
            grammarContext != null -> " (${grammarContext.topicTitle})"
            else -> ""
        }
        val memoryTag = if (memoryCount > 0) " (I still remember your notes, don't think I forgot.)" else ""
        return when (intensity) {
            RoastIntensity.PLAYFUL -> when {
                wordCount <= 3 -> "Tiny spark$sceneTag! Give me a little more fuel next time.$memoryTag"
                else -> "Hey, not bad at all$sceneTag! Keep that rhythm going.$memoryTag"
            }
            RoastIntensity.SPICY -> when {
                wordCount <= 3 -> "Oh, minimalist poetry$sceneTag? Bold choice — give me one full sentence next.$memoryTag"
                cefrLevel.ordinal >= CefrLevel.B2.ordinal -> "Solid try$sceneTag, though that sounded slightly textbook. Loosen it up!$memoryTag"
                else -> "Cute effort$sceneTag! Meaning landed, grammar took a scenic detour.$memoryTag"
            }
            RoastIntensity.SURGICAL -> when {
                wordCount <= 3 -> "Three words won't survive a real conversation$sceneTag. Give me a full clause.$memoryTag"
                else -> "Passable$sceneTag, but push past safe vocabulary for ${cefrLevel.code} precision.$memoryTag"
            }
        }
    }

    private fun buildNextChallenge(
        languageName: String,
        nativeLabel: String,
        cefrLevel: CefrLevel,
        situation: StudySituation?,
        grammarContext: ActiveGrammarVoiceContext?,
        memories: List<TutorMemoryEntity>,
    ): String {
        val topMemory = memories.firstOrNull()?.content
        return when {
            situation != null ->
                "Next turn (${situation.role}): Stay in character — ${situation.objective}"
            grammarContext != null ->
                "Next challenge (${grammarContext.topicTitle}): Say one natural $languageName sentence using this rule."
            topMemory != null ->
                "Next challenge ($cefrLevel): Reply in $languageName keeping \"$topMemory\" in mind."
            cefrLevel.ordinal <= CefrLevel.A2.ordinal ->
                "Next challenge: Reply in $languageName with two short sentences (skip translating from $nativeLabel)."
            else ->
                "Next challenge: Give one opinion in $languageName using 'however' or 'even though'."
        }
    }
}
