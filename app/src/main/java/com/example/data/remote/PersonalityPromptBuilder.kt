package com.example.data.remote

import com.example.data.model.GlobalTutorPersonality
import com.example.data.model.SituationPersonalityConfig
import com.example.data.model.TutorSituationType

object PersonalityPromptBuilder {
    const val MAX_GENERAL_CHARS = 320
    const val MAX_PHRASES_IN_PROMPT = 3
    const val MAX_WORDS_IN_PROMPT = 4
    const val MAX_ADJECTIVES_IN_PROMPT = 4
    const val MAX_SURPRISE_IN_PROMPT = 3
    const val MAX_ANALOGIES_IN_PROMPT = 2

    fun eligibleSituations(
        isNudge: Boolean,
        consecutiveMistakes: Int,
        personality: GlobalTutorPersonality,
    ): List<TutorSituationType> {
        val candidates = when {
            isNudge -> listOf(TutorSituationType.SILENCE_HESITATION)
            consecutiveMistakes >= 2 -> listOf(
                TutorSituationType.RECURRING_ERROR,
                TutorSituationType.PROGRESS,
                TutorSituationType.TOPIC_SHIFT,
            )
            else -> listOf(
                TutorSituationType.SINGLE_ERROR,
                TutorSituationType.PROGRESS,
                TutorSituationType.TOPIC_SHIFT,
            )
        }
        return candidates.filter { type ->
            val cfg = personality.configFor(type)
            cfg.enabled && cfg.hasContent()
        }
    }

    private fun selectFreshSubset(
        items: List<String>,
        maxCount: Int,
        recentlyUsed: Set<String>,
    ): List<String> {
        if (items.isEmpty()) return emptyList()
        val cleaned = items.map { it.trim() }.filter { it.isNotEmpty() }.distinct()
        val fresh = cleaned.filter { it.lowercase() !in recentlyUsed }
        val pool = if (fresh.isNotEmpty()) {
            fresh + cleaned.filter { it.lowercase() in recentlyUsed }
        } else {
            cleaned
        }
        return pool.take(maxCount)
    }

    fun buildPromptSection(
        personality: GlobalTutorPersonality,
        isNudge: Boolean,
        consecutiveMistakes: Int,
        recentlyUsedItems: List<String>,
    ): String {
        if (!personality.hasAnyCustomization()) return ""

        val eligible = eligibleSituations(isNudge, consecutiveMistakes, personality)
        val generalText = personality.generalPersonality.trim().take(MAX_GENERAL_CHARS)
        if (generalText.isEmpty() && eligible.isEmpty()) return ""

        val recentLower = recentlyUsedItems.map { it.trim().lowercase() }.filter { it.isNotEmpty() }.toSet()

        return buildList {
            add("Optional global persona style (lead naturally with personality in [ROAST] first, then give clear didactic coaching in [CORREÇÃO]; NEVER override corrections, target language, CEFR level, or pedagogical goals):")
            if (generalText.isNotEmpty()) {
                add("- General personality: $generalText")
            }
            if (eligible.isNotEmpty()) {
                add("- Situation-scoped style rules (STRICT: use each block ONLY when the learner's turn matches that exact situation; NEVER cross items between situations):")
                for (situation in eligible) {
                    val cfg = personality.configFor(situation)
                    val parts = buildList {
                        if (cfg.tone.isNotBlank()) add("tone=${cfg.tone.trim()}")
                        val surprises = selectFreshSubset(cfg.surpriseExpressions, MAX_SURPRISE_IN_PROMPT, recentLower)
                        val adjectives = selectFreshSubset(cfg.adjectives, MAX_ADJECTIVES_IN_PROMPT, recentLower)
                        val analogies = selectFreshSubset(cfg.analogies, MAX_ANALOGIES_IN_PROMPT, recentLower)
                        val phrases = selectFreshSubset(cfg.phrases, MAX_PHRASES_IN_PROMPT, recentLower)
                        val words = selectFreshSubset(cfg.words, MAX_WORDS_IN_PROMPT, recentLower)
                        if (surprises.isNotEmpty()) add("surprise_expressions=[${surprises.joinToString(" | ")}]")
                        if (adjectives.isNotEmpty()) add("adjectives_for_learner=[${adjectives.joinToString(" | ")}]")
                        if (analogies.isNotEmpty()) add("analogies=[${analogies.joinToString(" | ")}]")
                        if (phrases.isNotEmpty()) add("phrases=[${phrases.joinToString(" | ")}]")
                        if (words.isNotEmpty()) add("vocabulary_words=[${words.joinToString(" | ")}]")
                    }
                    if (parts.isNotEmpty()) {
                        add("  [ONLY FOR: ${situation.promptTag}] ${parts.joinToString("; ")}")
                    }
                }
                add("- Role distinction: vocabulary_words are words to weave naturally into your sentences; adjectives_for_learner describe the learner directly when fitting; surprise_expressions are spontaneous exclamations at the start of your reaction; analogies compare the moment vividly.")
                add("- Anti-parrot rule: NEVER force or spam every category on every turn. Pick only what fits the exact context (often zero, or 1–2 natural elements woven smoothly like 'surprise expression + best-fitting adjective/analogy'), adapt cleanly to the target language, and NEVER repeat the same item back-to-back.")
                if (recentlyUsedItems.isNotEmpty()) {
                    add("- Avoid reusing these recently used items: ${recentlyUsedItems.takeLast(6).joinToString(" | ")}")
                }
            }
        }.joinToString("\n")
    }

    fun pickOptionalFallbackCue(
        situation: TutorSituationType,
        personality: GlobalTutorPersonality,
        recentlyUsedItems: List<String>,
    ): String? {
        val cfg: SituationPersonalityConfig = personality.configFor(situation)
        if (!cfg.enabled) return null
        val recentLower = recentlyUsedItems.map { it.trim().lowercase() }.toSet()
        val surprise = cfg.surpriseExpressions.map { it.trim() }.firstOrNull { it.isNotEmpty() && it.lowercase() !in recentLower }
        val other = (cfg.phrases + cfg.analogies).map { it.trim() }.firstOrNull { it.isNotEmpty() && it.lowercase() !in recentLower }
        return listOfNotNull(surprise, other).takeIf { it.isNotEmpty() }?.joinToString(" ")
    }

    fun findUsedItemsInText(
        replyText: String,
        personality: GlobalTutorPersonality,
    ): List<String> {
        if (replyText.isBlank() || !personality.hasAnyCustomization()) return emptyList()
        val normalizedReply = replyText.lowercase()
        val allCandidates = personality.situations.values
            .filter { it.enabled }
            .flatMap { it.phrases + it.words + it.adjectives + it.surpriseExpressions + it.analogies }
            .map { it.trim() }
            .filter { it.length >= 3 }
            .distinct()
        return allCandidates.filter { candidate ->
            normalizedReply.contains(candidate.lowercase())
        }.take(5)
    }
}
