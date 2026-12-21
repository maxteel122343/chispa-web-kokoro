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

/**
 * Contract for Chispa's AI tutor capabilities.
 *
 * When `BuildConfig.CHISPA_CHAT_URL` is configured and the user is authenticated,
 * [QwenTutorAiRepository] calls the authenticated server proxy and falls back to
 * [LocalPlaceholderTutorAiRepository] if offline or on error. When no proxy is configured,
 * [LocalPlaceholderTutorAiRepository] is used directly for full offline functionality.
 */
sealed interface TutorTurnEvent {
    data class PartialText(val previewText: String, val partialReply: TutorReply) : TutorTurnEvent
    data class SpeechSegmentReady(val index: Int, val text: String) : TutorTurnEvent
    data class Completed(val reply: TutorReply) : TutorTurnEvent
    data class Failed(val error: Throwable) : TutorTurnEvent
}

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
        val segments = if (reply.responseMode == ResponseMode.TUTOR) {
            listOf(reply.correction, reply.roast, reply.nextChallenge).filter { it.isNotBlank() }
        } else {
            listOf(reply.spokenText).filter { it.isNotBlank() }
        }
        segments.forEachIndexed { idx, seg ->
            emit(TutorTurnEvent.SpeechSegmentReady(index = idx, text = seg))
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
        // Short natural beat so thinking animations feel responsive.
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
            val dynamicReply = buildDynamicReply(
                userText = trimmed,
                languageName = language.name,
                cefrLevel = cefrLevel,
                roastIntensity = roastIntensity,
                activeSituation = activeSituation,
                grammarContext = grammarContext,
                wordCount = wordCount,
            )
            return TutorReply(
                correction = "",
                roast = "",
                nextChallenge = "",
                spokenText = dynamicReply,
                xpAwarded = xp,
                isPlaceholder = true,
                memorySuggestion = memorySuggestion,
                responseMode = ResponseMode.DYNAMIC,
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
            responseMode = ResponseMode.TUTOR,
        )
    }

    private fun buildDynamicReply(
        userText: String,
        languageName: String,
        cefrLevel: CefrLevel,
        roastIntensity: RoastIntensity,
        activeSituation: StudySituation?,
        grammarContext: ActiveGrammarVoiceContext?,
        wordCount: Int,
    ): String {
        val tonePrefix = when (roastIntensity) {
            RoastIntensity.PLAYFUL -> "Nice!"
            RoastIntensity.SPICY -> "Fair enough —"
            RoastIntensity.SURGICAL -> "Clear start."
        }
        return when {
            wordCount == 0 ->
                "I didn't catch that. Say one quick sentence in $languageName and let's roll."
            activeSituation != null ->
                "$tonePrefix Staying in ${activeSituation.title}, try answering naturally in one short sentence to reach: ${activeSituation.objective}"
            grammarContext != null ->
                "$tonePrefix Nice try with ${grammarContext.topicTitle}. Say another short $languageName sentence using the same rule."
            wordCount <= 3 ->
                "$tonePrefix \"$userText\" works, now give me one more detail in $languageName (${cefrLevel.code})."
            else ->
                "$tonePrefix Good flow in $languageName! What happened right after that?"
        }
    }

    override suspend fun generateFlashcards(
        topic: String,
        count: Int,
        targetLanguageCode: String,
        nativeLanguageCode: String,
        cefrLevel: CefrLevel,
    ): List<GeneratedCardDraft> {
        delay(400L)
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
                wordCount <= 3 -> "Tiny spark$sceneTag! Give me a little more fuel next time — I know you've got another sentence hiding in there.$memoryTag"
                else -> "Hey, not bad at all$sceneTag! A few wobbles, sure, but I love the confidence.$memoryTag"
            }
            RoastIntensity.SPICY -> when {
                wordCount <= 3 -> "Oh, minimalist poetry$sceneTag? Bold choice, Shakespeare — try using at least one full sentence on the next turn.$memoryTag"
                cefrLevel.ordinal >= CefrLevel.B2.ordinal -> "Solid try$sceneTag, though that phrasing sounded slightly like a textbook wearing a disguise. Loosen it up!$memoryTag"
                else -> "Cute effort$sceneTag! The meaning landed safely — even if the grammar took a scenic detour to get there.$memoryTag"
            }
            RoastIntensity.SURGICAL -> when {
                wordCount <= 3 -> "Three words won't survive a real conversation$sceneTag. Commit to a complete clause with natural pacing.$memoryTag"
                else -> "Passable$sceneTag, but you're leaning on safe vocabulary instead of pushing for ${cefrLevel.code} precision. Tighten the structure.$memoryTag"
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
                "Next turn (${situation.role}): Stay in character and accomplish this — ${situation.objective}"
            grammarContext != null ->
                "Next challenge (${grammarContext.topicTitle}): Say one natural $languageName sentence using this rule correctly — no hesitation!"
            topMemory != null ->
                "Next challenge ($cefrLevel): Answer again in $languageName with 2 crisp sentences while keeping this goal in mind: \"$topMemory\"."
            cefrLevel.ordinal <= CefrLevel.A2.ordinal ->
                "Next challenge: Reply in $languageName with two short sentences — what did you do today, and how did it feel? (Tip: skip translating from $nativeLabel word-for-word.)"
            else ->
                "Next challenge: Pitch one opinion in $languageName in 20 seconds using a contrast connector (like 'however' or 'even though') and zero filler words."
        }
    }
}
