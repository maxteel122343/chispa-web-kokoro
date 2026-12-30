package com.example.data.model

import kotlinx.serialization.Serializable
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone

const val DEFAULT_TARGET_CODE = "en-GB"
const val DEFAULT_MY_LANGUAGE_CODE = "en-US"

data class TargetLanguage(
    val code: String,
    val name: String,
    val nameEn: String,
    val flagEmoji: String,
    val bcp47: String,
    val usesWordSpacing: Boolean = true,
)

val ALL_TARGET_LANGUAGES: List<TargetLanguage> = listOf(
    TargetLanguage("en-GB", "English (UK)", "English (UK)", "🇬🇧", "en-GB", true),
    TargetLanguage("en-US", "English (US)", "English (US)", "🇺🇸", "en-US", true),
    TargetLanguage("es-ES", "Español", "Spanish", "🇪🇸", "es-ES", true),
    TargetLanguage("fr-FR", "Français", "French", "🇫🇷", "fr-FR", true),
    TargetLanguage("de-DE", "Deutsch", "German", "🇩🇪", "de-DE", true),
    TargetLanguage("it-IT", "Italiano", "Italian", "🇮🇹", "it-IT", true),
    TargetLanguage("pt-BR", "Português (BR)", "Portuguese (Brazil)", "🇧🇷", "pt-BR", true),
    TargetLanguage("pt-PT", "Português (PT)", "Portuguese (Portugal)", "🇵🇹", "pt-PT", true),
    TargetLanguage("ja-JP", "日本語", "Japanese", "🇯🇵", "ja-JP", false),
    TargetLanguage("ko-KR", "한국어", "Korean", "🇰🇷", "ko-KR", true),
    TargetLanguage("zh-CN", "中文（简体）", "Chinese (Simplified)", "🇨🇳", "zh-CN", false),
    TargetLanguage("nl-NL", "Nederlands", "Dutch", "🇳🇱", "nl-NL", true),
    TargetLanguage("pl-PL", "Polski", "Polish", "🇵🇱", "pl-PL", true),
    TargetLanguage("sv-SE", "Svenska", "Swedish", "🇸🇪", "sv-SE", true),
    TargetLanguage("da-DK", "Dansk", "Danish", "🇩🇰", "da-DK", true),
    TargetLanguage("fi-FI", "Suomi", "Finnish", "🇫🇮", "fi-FI", true),
    TargetLanguage("cs-CZ", "Čeština", "Czech", "🇨🇿", "cs-CZ", true),
    TargetLanguage("hr-HR", "Hrvatski", "Croatian", "🇭🇷", "hr-HR", true),
    TargetLanguage("ro-RO", "Română", "Romanian", "🇷🇴", "ro-RO", true),
    TargetLanguage("ru-RU", "Русский", "Russian", "🇷🇺", "ru-RU", true),
)

val NATIVE_LANGUAGE_OPTIONS: List<Pair<String, String>> = listOf(
    "en-US" to "English (US)",
    "en-GB" to "English (UK)",
    "en" to "English",
    "es" to "Español",
    "fr" to "Français",
    "pt-BR" to "Português (BR)",
    "pt" to "Português",
    "de" to "Deutsch",
    "it" to "Italiano",
    "pl" to "Polski",
    "nl" to "Nederlands",
    "ro" to "Română",
    "ru" to "Русский",
    "tr" to "Türkçe",
    "sv" to "Svenska",
    "da" to "Dansk",
    "fi" to "Suomi",
    "hr" to "Hrvatski",
    "zh-Hans" to "中文（简体）",
    "zh-Hant" to "中文（繁體）",
    "ja" to "日本語",
    "ko" to "한국어",
    "cs" to "Čeština",
)

fun getTargetLanguage(code: String): TargetLanguage =
    ALL_TARGET_LANGUAGES.firstOrNull { it.code.equals(code, ignoreCase = true) }
        ?: ALL_TARGET_LANGUAGES.first { it.code == DEFAULT_TARGET_CODE }

fun getNativeLanguageName(code: String): String =
    NATIVE_LANGUAGE_OPTIONS.firstOrNull { it.first.equals(code, ignoreCase = true) }?.second
        ?: when (code.lowercase()) {
            "pt-br" -> "Português (BR)"
            "pt-pt" -> "Português"
            "en-us" -> "English (US)"
            "en-gb" -> "English (UK)"
            else -> "English (US)"
        }

enum class CefrLevel(val code: String, val label: String, val roastTone: String) {
    A1("A1", "Beginner", "Playful & gentle spark"),
    A2("A2", "Elementary", "Light cheeky teasing"),
    B1("B1", "Intermediate", "Warm witty banter"),
    B2("B2", "Upper Int.", "Medium crisp bite"),
    C1("C1", "Advanced", "Sharp & surgical"),
    C2("C2", "Mastery", "Precision roastmaster");

    companion object {
        fun fromCode(code: String): CefrLevel =
            entries.firstOrNull { it.code.equals(code, ignoreCase = true) } ?: A1
    }
}

enum class RoastIntensity(val title: String, val subtitle: String, val emoji: String) {
    PLAYFUL("Playful", "Gentle nudges & warm humor", "✨"),
    SPICY("Spicy", "Witty banter & crisp honesty", "🌶️"),
    SURGICAL("Surgical", "Direct, sharp precision coaching", "🔥");

    fun next(): RoastIntensity {
        val all = entries
        return all[(ordinal + 1) % all.size]
    }

    companion object {
        fun fromName(raw: String): RoastIntensity =
            entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: SPICY
    }
}

enum class MemoryCategory(val label: String) {
    RECURRING_ERROR("Recurring Error"),
    TOPIC("Preferred Topic"),
    PROGRESS("Progress Note"),
    PREFERENCE("Preference");

    companion object {
        fun fromName(raw: String): MemoryCategory =
            entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: RECURRING_ERROR
    }
}

enum class TtsVoiceMode {
    KOKORO_FASTAPI,
    SYSTEM,
}

enum class VoicePhase {
    IDLE,
    LISTENING,
    THINKING,
    SPEAKING,
}

@Serializable
enum class FlameMood {
    NEUTRAL,
    HAPPY,
    ANGRY,
    SAD,
    DISGUST,
    CURIOUS,
    CUTE;

    companion object {
        fun fromTag(raw: String?): FlameMood? = when (raw?.trim()?.lowercase()) {
            "happy", "alegre", "feliz", "positive", "good", "great", "excited" -> HAPPY
            "angry", "bravo", "roast", "mad", "furious", "raiva", "error" -> ANGRY
            "sad", "triste", "hard", "struggling", "nudge", "confused" -> SAD
            "disgust", "nojo", "gross", "terrible", "awful", "cringe" -> DISGUST
            "curious", "curioso", "curiosidade", "intrigued", "wonder", "hmm" -> CURIOUS
            "cute", "fofo", "adorable", "sweet", "shy", "pleading", "manhoso" -> CUTE
            "neutral", "neutro" -> NEUTRAL
            else -> null
        }
    }
}

enum class WaterThreatMode {
    NONE,
    SCARED,
    DEFIANT,
}

enum class FuelDropKind(
    val fuelGain: Float,
    val energyGain: Float,
    val label: String,
) {
    PAPER(fuelGain = 0.16f, energyGain = 0.12f, label = "papel"),
    TWIG(fuelGain = 0.22f, energyGain = 0.18f, label = "graveto"),
    LOG(fuelGain = 0.30f, energyGain = 0.26f, label = "lenha"),
    CHARCOAL(fuelGain = 0.34f, energyGain = 0.30f, label = "carvão"),
    RESIN_OIL(fuelGain = 0.42f, energyGain = 0.36f, label = "óleo de resina"),
    SUPER_COAL(fuelGain = 0.50f, energyGain = 0.42f, label = "carvão vulcânico"),
}

enum class GameType(
    val id: String,
    val title: String,
    val subtitle: String,
    val maxChallengeCount: Int = 5,
) {
    DETECTIVE(
        id = "detective",
        title = "Error Detective",
        subtitle = "Spot the wrong fragment, then choose the natural fix.",
    ),
    SENTENCE_ORDER(
        id = "sentence_order",
        title = "Sentence Order",
        subtitle = "Tap shuffled fragments to build the natural sentence.",
    ),
    VOCABULARY_PAIRS(
        id = "vocabulary_pairs",
        title = "Vocabulary Pairs",
        subtitle = "Match target terms with meanings on the first try.",
    );

    companion object {
        fun fromId(id: String): GameType =
            entries.firstOrNull { it.id == id } ?: DETECTIVE
    }
}

enum class GameMode(val id: String, val label: String) {
    FREE("free", "Livre"),
    REVIEW("review", "Revisar"),
    PREPARE("prepare", "Preparar"),
}

data class StudySituation(
    val id: String,
    val category: String,
    val title: String,
    val scenario: String,
    val role: String,
    val objective: String,
)

data class AssessmentQuestion(
    val id: String,
    val skill: String,
    val difficulty: CefrLevel,
    val prompt: String,
    val options: List<String>,
    val correct: String,
)

enum class CorrectionStage {
    HIDDEN,
    SHOW_WRONG,
    SHOW_CORRECT,
}

@Serializable
data class DuoDialogueTurn(
    val isPartner: Boolean,
    val text: String,
)

@Serializable
data class TutorReply(
    val correction: String,
    val roast: String,
    val nextChallenge: String,
    val spokenText: String,
    val xpAwarded: Int,
    val isPlaceholder: Boolean,
    val memorySuggestion: String? = null,
    val mood: FlameMood = FlameMood.NEUTRAL,
    val wrongPhrase: String = "",
    val suggestedPhrase: String = "",
    val duoTurns: List<DuoDialogueTurn> = emptyList(),
)

@Serializable
data class GeneratedCardDraft(
    val word: String,
    val definition: String = "",
    val translation: String = "",
    val exampleSentence: String = "",
)

data class PlanUnitTemplate(
    val unitNumber: Int,
    val title: String,
    val lessonTypes: List<String>,
    val objectives: List<String>,
)

data class DetectiveChallenge(
    val id: String,
    val fragments: List<String>,
    val errorIndex: Int,
    val options: List<String>,
    val correctOptionIndex: Int,
    val explanation: String,
    val separator: String = " ",
) {
    fun buildCorrectedSentence(): String {
        val replaced = fragments.mapIndexed { idx, part ->
            if (idx == errorIndex) options[correctOptionIndex] else part
        }
        return replaced
            .joinToString(separator)
            .replace(" ,", ",")
            .replace(" .", ".")
            .replace(" ?", "?")
            .replace(" !", "!")
    }
}

data class SentenceOrderChallenge(
    val id: String,
    val clue: String,
    val shuffledFragments: List<String>,
    val canonicalSentence: String,
    val acceptedSentences: List<String>,
    val explanation: String,
    val separator: String = " ",
)

data class VocabularyPairItem(
    val id: String,
    val term: String,
    val meaning: String,
    val exampleSentence: String,
    val translation: String,
)

enum class GrammarQuestionType {
    MULTIPLE_CHOICE,
    FILL_BLANK,
}

data class GrammarQuestion(
    val id: String,
    val type: GrammarQuestionType,
    val prompt: String,
    val options: List<String> = emptyList(),
    val correctOptionIndex: Int = 0,
    val acceptedAnswers: List<String> = emptyList(),
    val explanation: String,
)

data class GrammarTopicTemplate(
    val slug: String,
    val title: String,
    val category: String,
    val cefrLevel: CefrLevel,
    val summary: String,
    val questions: List<GrammarQuestion>,
)

data class PhrasebookSeedItem(
    val phrase: String,
    val translation: String,
    val category: String,
    val note: String,
    val cefrLevel: String,
)

data class ActiveGrammarVoiceContext(
    val topicSlug: String,
    val topicTitle: String,
    val cefrLevel: String,
    val score: Int,
    val totalQuestions: Int,
    val summary: String,
)

@Serializable
data class KokoroVoice(
    val id: String,
    val name: String,
)

@Serializable
enum class TutorSituationType(
    val title: String,
    val description: String,
    val promptTag: String,
) {
    PROGRESS(
        title = "Acerto / Progresso",
        description = "Quando você acerta, melhora ou conclui um desafio bem.",
        promptTag = "PROGRESS",
    ),
    SINGLE_ERROR(
        title = "Erro pontual",
        description = "Quando ocorre um deslize isolado na resposta atual.",
        promptTag = "SINGLE_ERROR",
    ),
    RECURRING_ERROR(
        title = "Erro recorrente",
        description = "Quando o mesmo tipo de erro ou sequência de falhas se repete.",
        promptTag = "RECURRING_ERROR",
    ),
    SILENCE_HESITATION(
        title = "Silêncio / Hesitação",
        description = "Quando você demora a responder ou trava no modo conversa.",
        promptTag = "SILENCE_HESITATION",
    ),
    TOPIC_SHIFT(
        title = "Mudança de assunto",
        description = "Quando você foge do tema ou muda de assunto de repente.",
        promptTag = "TOPIC_SHIFT",
    ),
}

enum class PersonalityItemKind(val label: String, val placeholder: String) {
    PHRASE("Frases", "Ex.: Boa! Agora sim pegou o ritmo."),
    WORD("Palavras (vocabulário)", "Ex.: firmeza, foco, afiado"),
    ADJECTIVE("Adjetivos (para você)", "Ex.: esperto, distraído, corajoso"),
    SURPRISE_EXPRESSION("Expressões de surpresa", "Ex.: Meu Deus do céu! / Não acredito que falou isso!"),
    ANALOGY("Analogias", "Ex.: parece uma IA ambulante / como afinar um violão"),
}

val PERSONALITY_TONE_OPTIONS: List<String> = listOf(
    "Encorajador",
    "Provocativo",
    "Direto",
    "Curioso",
    "Calmo",
    "Bem-humorado",
    "Exigente",
)

@Serializable
data class SituationPersonalityConfig(
    val enabled: Boolean = true,
    val tone: String = "",
    val phrases: List<String> = emptyList(),
    val words: List<String> = emptyList(),
    val adjectives: List<String> = emptyList(),
    val surpriseExpressions: List<String> = emptyList(),
    val analogies: List<String> = emptyList(),
) {
    fun hasContent(): Boolean =
        tone.isNotBlank() ||
            phrases.isNotEmpty() ||
            words.isNotEmpty() ||
            adjectives.isNotEmpty() ||
            surpriseExpressions.isNotEmpty() ||
            analogies.isNotEmpty()

    fun totalCustomItems(): Int =
        phrases.size + words.size + adjectives.size + surpriseExpressions.size + analogies.size
}

@Serializable
data class GlobalTutorPersonality(
    val generalPersonality: String = "",
    val situations: Map<TutorSituationType, SituationPersonalityConfig> = emptyMap(),
    val useCommunityReactions: Boolean = true,
    val shareTraitsAnonymously: Boolean = false,
    val shareTraitsConsentAt: Long = 0L,
    val updatedAt: Long = 0L,
    val schemaVersion: Int = 2,
) {
    fun configFor(type: TutorSituationType): SituationPersonalityConfig =
        situations[type] ?: SituationPersonalityConfig()

    fun hasAnyCustomization(): Boolean =
        generalPersonality.isNotBlank() ||
            situations.values.any { it.enabled && it.hasContent() } ||
            useCommunityReactions
}

@Serializable
data class AdminFilterConfig(
    val requireLightEncouragingTone: Boolean = false,
    val blockHumiliationTerms: Boolean = false,
    val blockProfanityTerms: Boolean = false,
    val customBlockedTerms: List<String> = emptyList(),
    val customAllowedTerms: List<String> = emptyList(),
    val customFilterNote: String = "",
    val showAdminIconInSettings: Boolean = false,
) {
    fun hasActiveRestrictions(): Boolean =
        requireLightEncouragingTone ||
            blockHumiliationTerms ||
            blockProfanityTerms ||
            customBlockedTerms.isNotEmpty() ||
            customAllowedTerms.isNotEmpty() ||
            customFilterNote.isNotBlank()
}

enum class SwearModeLevel(val label: String) {
    LIGHT("Leve"),
    MEDIUM("Médio"),
    SUPER_HEAVY("Super Pesado"),
    ;

    companion object {
        fun fromName(raw: String?): SwearModeLevel =
            entries.firstOrNull { it.name == raw } ?: SUPER_HEAVY
    }
}

const val DEFAULT_VOICE_SPEED = 1.3f
const val MIN_VOICE_SPEED = 0.5f
const val MAX_VOICE_SPEED = 2.0f
val VOICE_SPEED_OPTIONS: List<Float> = listOf(0.5f, 1.0f, 1.3f, 1.5f, 2.0f)

fun sanitizeVoiceSpeed(raw: Float, fallback: Float = DEFAULT_VOICE_SPEED): Float =
    if (raw.isFinite() && raw > 0f) raw.coerceIn(MIN_VOICE_SPEED, MAX_VOICE_SPEED) else fallback

fun formatVoiceSpeedLabel(speed: Float): String =
    String.format(java.util.Locale.US, "%.1fx", sanitizeVoiceSpeed(speed))

data class UserPreferences(
    val nativeLanguage: String = DEFAULT_MY_LANGUAGE_CODE,
    val explanationLanguage: String = "",
    val roastIntensity: RoastIntensity = RoastIntensity.SPICY,
    val autoSpeakEnabled: Boolean = true,
    val conversationModeEnabled: Boolean = true,
    val alwaysOpenMicEnabled: Boolean = false,
    val muteVoiceCueSounds: Boolean = true,
    val voiceSilenceProfile: VoiceSilenceProfile = VoiceSilenceProfile.BALANCED,
    val showVoiceLatencyDebug: Boolean = false,
    val heavySwearModeEnabled: Boolean = false,
    val heavySwearLevel: SwearModeLevel = SwearModeLevel.SUPER_HEAVY,
    val ttsVoiceMode: TtsVoiceMode = TtsVoiceMode.KOKORO_FASTAPI,
    val kokoroVoiceIds: Map<String, String> = emptyMap(),
    val tutorKokoroVoiceId: String = "",
    val voiceSpeed: Float = DEFAULT_VOICE_SPEED,
    val duoModeEnabled: Boolean = false,
    val duoSecondaryKokoroVoiceId: String = "",
    val duoSecondaryVoiceSpeed: Float = 0f,
    val onboardingCompleted: Boolean = false,
    val globalPersonality: GlobalTutorPersonality = GlobalTutorPersonality(),
    val adminFilterConfig: AdminFilterConfig = AdminFilterConfig(),
    val userName: String = "",
    val userAvatarPath: String = "",
    val userGender: UserGender = UserGender.AUTO,
    val spendableXp: Int = 0,
    val ownedFlameItems: Set<String> = setOf(FlameShopItemId.WOOD.storageKey),
    val equippedFlameItemId: String = FlameShopItemId.WOOD.storageKey,
    val masteredPhrases: Set<String> = emptySet(),
    val unlockedCharacterIds: Set<String> = CharacterRoster.STARTER_IDS,
    val activeCharacterIds: List<String> = listOf("chispa"),
) {
    fun effectiveExplanationLanguageCode(): String =
        explanationLanguage.trim().ifEmpty { nativeLanguage.trim().ifEmpty { DEFAULT_MY_LANGUAGE_CODE } }

    fun effectiveVoiceSpeed(): Float = sanitizeVoiceSpeed(voiceSpeed)

    fun resolveDuoPartnerVoiceSpeed(): Float =
        if (duoSecondaryVoiceSpeed > 0f && duoSecondaryVoiceSpeed.isFinite()) {
            sanitizeVoiceSpeed(duoSecondaryVoiceSpeed, effectiveVoiceSpeed())
        } else {
            effectiveVoiceSpeed()
        }
}

enum class DuoSpeaker {
    NONE,
    VOICE_A,
    VOICE_B,
}

const val DUO_PRIMARY_NAME = "Chispa"
const val DUO_PARTNER_NAME = "Brasa"

data class VoiceInteractionState(
    val phase: VoicePhase = VoicePhase.IDLE,
    val partialTranscript: String = "",
    val lastUserUtterance: String = "",
    val lastReply: TutorReply? = null,
    val audioLevel: Float = 0f,
    val conversationSessionActive: Boolean = false,
    val errorMessage: String? = null,
    val activeSituation: StudySituation? = null,
    val activeGrammarContext: ActiveGrammarVoiceContext? = null,
    val mood: FlameMood = FlameMood.NEUTRAL,
    val flameEnergy: Float = 0.85f,
    val sparkBurstToken: Int = 0,
    val consecutiveMistakes: Int = 0,
    val consecutiveWins: Int = 0,
    val fuelLevel: Float = 0.90f,
    val glancingAtFuel: Boolean = false,
    val correctionStage: CorrectionStage = CorrectionStage.HIDDEN,
    val thinkingCountdownSec: Int = 0,
    val thinkingProgress: Float = 0f,
    val thinkingStageLabel: String = "Pensando…",
    val pendingRepeatPhrase: String = "",
    val repeatAttempts: Int = 0,
    val splashEffectToken: Int = 0,
    val waterHits: Int = 0,
    val woodFeeds: Int = 0,
    val psychologicalIntensity: Float = 0f,
    val waterThreatMode: WaterThreatMode = WaterThreatMode.NONE,
    val recentPropContext: String = "",
    val propCaption: String = "",
    val micUsesNativeLanguage: Boolean = false,
    val lastVoiceMetrics: VoiceTurnMetrics? = null,
    val duoPartnerVisible: Boolean = false,
    val duoPartnerMood: FlameMood = FlameMood.ANGRY,
    val duoPartnerFuelLevel: Float = 0.72f,
    val duoPartnerEnergy: Float = 0.88f,
    val duoPartnerSparkBurstToken: Int = 0,
    val duoPartnerSplashEffectToken: Int = 0,
    val duoPartnerWoodFeeds: Int = 0,
    val duoPartnerWaterHits: Int = 0,
    val duoActiveSpeaker: DuoSpeaker = DuoSpeaker.NONE,
    val duoTalkingToEachOther: Boolean = false,
    val activeCharacterSpeakerId: String = "",
    val characterFuelLevels: Map<String, Float> = emptyMap(),
    val lastBanterLine: String = "",
    val lessonSession: LessonSessionState = LessonSessionState(),
    val rewardToast: LessonRewardToast? = null,
)

data class AuthUser(
    val id: String,
    val email: String?,
)

sealed interface AuthUiState {
    data object NotConfigured : AuthUiState
    data object Loading : AuthUiState
    data object SignedOut : AuthUiState
    data class SignedIn(val user: AuthUser) : AuthUiState
}

enum class AppRoute {
    SPEAK,
    CHAT,
    GAMES,
    STUDY,
    CARDS,
    GRAMMAR,
    PROGRESS,
    SETTINGS,
    AUTH,
    ADMIN,
    READER,
    TASKS_BOARD,
}


fun formatUtcDate(epochMillis: Long = System.currentTimeMillis()): String {
    val sdf = SimpleDateFormat("yyyy-MM-dd", Locale.US)
    sdf.timeZone = TimeZone.getTimeZone("UTC")
    return sdf.format(Date(epochMillis))
}
