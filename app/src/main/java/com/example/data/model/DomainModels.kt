package com.example.data.model

import androidx.compose.runtime.Immutable

@Immutable
data class TargetLanguage(
    val code: String,
    val name: String,
    val nameEn: String,
    val flagEmoji: String,
    val bcp47: String,
    val usesWordSpacing: Boolean = true,
)

object SupportedLanguages {
    const val DEFAULT_TARGET_CODE = "en-GB"

    val ALL_TARGETS: List<TargetLanguage> = listOf(
        TargetLanguage("en-GB", "English (UK)", "English (UK)", "🇬🇧", "en-GB"),
        TargetLanguage("en-US", "English (US)", "English (US)", "🇺🇸", "en-US"),
        TargetLanguage("es-ES", "Español", "Spanish", "🇪🇸", "es-ES"),
        TargetLanguage("fr-FR", "Français", "French", "🇫🇷", "fr-FR"),
        TargetLanguage("de-DE", "Deutsch", "German", "🇩🇪", "de-DE"),
        TargetLanguage("it-IT", "Italiano", "Italian", "🇮🇹", "it-IT"),
        TargetLanguage("pt-BR", "Português (BR)", "Portuguese (Brazil)", "🇧🇷", "pt-BR"),
        TargetLanguage("pt-PT", "Português (PT)", "Portuguese (Portugal)", "🇵🇹", "pt-PT"),
        TargetLanguage("ja-JP", "日本語", "Japanese", "🇯🇵", "ja-JP", usesWordSpacing = false),
        TargetLanguage("ko-KR", "한국어", "Korean", "🇰🇷", "ko-KR"),
        TargetLanguage("zh-CN", "中文（简体）", "Chinese (Simplified)", "🇨🇳", "zh-CN", usesWordSpacing = false),
        TargetLanguage("nl-NL", "Nederlands", "Dutch", "🇳🇱", "nl-NL"),
        TargetLanguage("pl-PL", "Polski", "Polish", "🇵🇱", "pl-PL"),
        TargetLanguage("sv-SE", "Svenska", "Swedish", "🇸🇪", "sv-SE"),
        TargetLanguage("da-DK", "Dansk", "Danish", "🇩🇰", "da-DK"),
        TargetLanguage("fi-FI", "Suomi", "Finnish", "🇫🇮", "fi-FI"),
        TargetLanguage("cs-CZ", "Čeština", "Czech", "🇨🇿", "cs-CZ"),
        TargetLanguage("hr-HR", "Hrvatski", "Croatian", "🇭🇷", "hr-HR"),
        TargetLanguage("ro-RO", "Română", "Romanian", "🇷🇴", "ro-RO"),
        TargetLanguage("ru-RU", "Русский", "Russian", "🇷🇺", "ru-RU"),
    )

    val NATIVE_OPTIONS: List<Pair<String, String>> = listOf(
        "en" to "English",
        "es" to "Español",
        "fr" to "Français",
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

    fun byCode(code: String): TargetLanguage =
        ALL_TARGETS.firstOrNull { it.code.equals(code, ignoreCase = true) }
            ?: ALL_TARGETS.first { it.code == DEFAULT_TARGET_CODE }

    fun nativeName(code: String): String =
        NATIVE_OPTIONS.firstOrNull { it.first == code }?.second ?: "English"
}

enum class CefrLevel(val code: String, val label: String, val roastTone: String) {
    A1("A1", "Beginner", "Playful & gentle spark"),
    A2("A2", "Elementary", "Light cheeky teasing"),
    B1("B1", "Intermediate", "Warm witty banter"),
    B2("B2", "Upper Int.", "Medium crisp bite"),
    C1("C1", "Advanced", "Sharp & surgical"),
    C2("C2", "Mastery", "Precision roastmaster");

    fun step(delta: Int): CefrLevel {
        val idx = (ordinal + delta).coerceIn(0, entries.lastIndex)
        return entries[idx]
    }

    companion object {
        fun fromCode(code: String): CefrLevel =
            entries.firstOrNull { it.code.equals(code, ignoreCase = true) } ?: A1
    }
}

enum class RoastIntensity(val title: String, val subtitle: String, val emoji: String) {
    PLAYFUL("Playful", "Gentle nudges & warm humor", "✨"),
    SPICY("Spicy", "Witty banter & crisp honesty", "🌶️"),
    SURGICAL("Surgical", "Direct, sharp precision coaching", "🔥");

    companion object {
        fun fromName(raw: String): RoastIntensity =
            entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: SPICY
    }
}

enum class ResponseMode(val wireValue: String, val label: String, val subtitle: String) {
    DYNAMIC(
        wireValue = "dynamic",
        label = "Dinâmica",
        subtitle = "Conversa livre e natural, corrige só quando útil",
    ),
    TUTOR(
        wireValue = "tutor",
        label = "Modo Tutor",
        subtitle = "Sempre [CORREÇÃO] · [ROAST] · [DESAFIO]",
    ),
    ;

    companion object {
        fun fromName(raw: String?): ResponseMode = when (raw?.lowercase()) {
            "tutor" -> TUTOR
            "dynamic" -> DYNAMIC
            else -> entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: DYNAMIC
        }
    }
}

enum class MemoryCategory(val label: String) {
    RECURRING_ERROR("Recurring Error"),
    TOPIC("Preferred Topic"),
    PROGRESS("Progress Note"),
    PREFERENCE("Preference");

    companion object {
        fun fromName(raw: String): MemoryCategory =
            entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: PROGRESS
    }
}

@Immutable
data class StudySituation(
    val id: String,
    val category: String,
    val title: String,
    val scenario: String,
    val role: String,
    val objective: String,
)

@Immutable
data class AssessmentQuestion(
    val id: String,
    val skill: String,
    val difficulty: CefrLevel,
    val prompt: String,
    val options: List<String>,
    val correct: String,
)

@Immutable
data class TutorReply(
    val correction: String,
    val roast: String,
    val nextChallenge: String,
    val spokenText: String,
    val xpAwarded: Int,
    val isPlaceholder: Boolean = true,
    val memorySuggestion: String? = null,
)

@Immutable
data class GeneratedCardDraft(
    val word: String,
    val definition: String,
    val translation: String,
    val exampleSentence: String,
)

@Immutable
data class PlanUnitTemplate(
    val unitNumber: Int,
    val title: String,
    val lessonTypes: List<String>,
    val objectives: List<String>,
)

@Immutable
data class VoiceInteractionState(
    val phase: VoicePhase = VoicePhase.IDLE,
    val partialTranscript: String = "",
    val lastUserUtterance: String = "",
    val lastReply: TutorReply? = null,
    val streamingText: String = "",
    val streamingReply: TutorReply? = null,
    val audioLevel: Float = 0f,
    val errorMessage: String? = null,
    val activeSituation: StudySituation? = null,
    val activeGrammarContext: ActiveGrammarVoiceContext? = null,
)

enum class VoicePhase {
    IDLE,
    LISTENING,
    THINKING,
    SPEAKING,
}
