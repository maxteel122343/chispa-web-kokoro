package com.example.data.model

import androidx.compose.runtime.Immutable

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
            entries.firstOrNull { it.id.equals(id, ignoreCase = true) } ?: DETECTIVE
    }
}

enum class GameMode(val id: String, val label: String) {
    FREE("free", "Livre"),
    REVIEW("review", "Revisar"),
    PREPARE("prepare", "Preparar"),
}

@Immutable
data class DetectiveChallenge(
    val id: String,
    val fragments: List<String>,
    val errorIndex: Int,
    val options: List<String>, // 3 options
    val correctOptionIndex: Int,
    val explanation: String,
    val separator: String = " ",
) {
    fun buildCorrectedSentence(): String {
        val replaced = fragments.mapIndexed { idx, part ->
            if (idx == errorIndex) options[correctOptionIndex] else part
        }
        return replaced.joinToString(separator).replace(" ,", ",").replace(" .", ".").replace(" ?", "?").replace(" !", "!")
    }
}

@Immutable
data class SentenceOrderChallenge(
    val id: String,
    val clue: String,
    val shuffledFragments: List<String>,
    val canonicalSentence: String,
    val acceptedSentences: List<String>,
    val explanation: String,
    val separator: String = " ",
)

@Immutable
data class VocabularyPairItem(
    val id: String,
    val term: String,
    val meaning: String,
    val exampleSentence: String,
    val translation: String,
)

@Immutable
data class GrammarTopicTemplate(
    val slug: String,
    val title: String,
    val category: String,
    val cefrLevel: CefrLevel,
    val summary: String,
    val questions: List<GrammarQuestion>,
)

@Immutable
data class GrammarQuestion(
    val id: String,
    val type: GrammarQuestionType,
    val prompt: String,
    val options: List<String> = emptyList(), // 4 options for MCQ
    val correctOptionIndex: Int = 0,
    val acceptedAnswers: List<String> = emptyList(), // for fill-in-the-blank
    val explanation: String,
)

enum class GrammarQuestionType {
    MULTIPLE_CHOICE,
    FILL_BLANK,
}

@Immutable
data class PhrasebookSeedItem(
    val phrase: String,
    val translation: String,
    val category: String,
    val note: String,
    val cefrLevel: String,
)

@Immutable
data class ActiveGrammarVoiceContext(
    val topicSlug: String,
    val topicTitle: String,
    val cefrLevel: String,
    val score: Int,
    val totalQuestions: Int,
    val summary: String,
)
