package com.example.data.remote

import com.example.data.model.AdminFilterConfig
import com.example.data.model.GlobalTutorPersonality
import com.example.data.model.RepertoireFilter
import com.example.data.model.SituationPersonalityConfig
import com.example.data.model.TutorSituationType
import com.example.data.seed.CommunityReactionsLibrary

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
            cfg.enabled && (cfg.hasContent() || personality.useCommunityReactions)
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

    private fun mergeWithCommunity(
        situation: TutorSituationType,
        userCfg: SituationPersonalityConfig,
        useCommunityReactions: Boolean,
        explanationLanguageCode: String,
        filterConfig: AdminFilterConfig,
    ): SituationPersonalityConfig {
        val filteredUser = userCfg.copy(
            phrases = RepertoireFilter.filterList(userCfg.phrases, filterConfig),
            words = RepertoireFilter.filterList(userCfg.words, filterConfig),
            adjectives = RepertoireFilter.filterList(userCfg.adjectives, filterConfig),
            surpriseExpressions = RepertoireFilter.filterList(userCfg.surpriseExpressions, filterConfig),
            analogies = RepertoireFilter.filterList(userCfg.analogies, filterConfig),
        )
        if (!useCommunityReactions || !userCfg.enabled) return filteredUser
        val community = CommunityReactionsLibrary.reactionsFor(
            situation = situation,
            explanationLanguageCode = explanationLanguageCode,
            filterConfig = filterConfig,
        )
        return filteredUser.copy(
            tone = filteredUser.tone.ifBlank { community.tone },
            phrases = (filteredUser.phrases + community.phrases).distinct(),
            analogies = (filteredUser.analogies + community.analogies).distinct(),
            surpriseExpressions = (filteredUser.surpriseExpressions + community.surpriseExpressions).distinct(),
        )
    }

    fun buildPromptSection(
        personality: GlobalTutorPersonality,
        isNudge: Boolean,
        consecutiveMistakes: Int,
        recentlyUsedItems: List<String>,
        explanationLanguageCode: String = "en-US",
        filterConfig: AdminFilterConfig = AdminFilterConfig(),
    ): String {
        val dynamicRules = RepertoireFilter.buildPromptRuleLines(filterConfig)
        if (!personality.hasAnyCustomization() && dynamicRules.isEmpty()) return ""

        val eligible = eligibleSituations(isNudge, consecutiveMistakes, personality)
        val generalText = personality.generalPersonality.trim().take(MAX_GENERAL_CHARS)
        if (generalText.isEmpty() && eligible.isEmpty() && dynamicRules.isEmpty()) return ""

        val recentLower = recentlyUsedItems.map { it.trim().lowercase() }.filter { it.isNotEmpty() }.toSet()

        return buildList {
            add("Optional global persona style (lead naturally with personality in [ROAST] first, then give clear didactic coaching in [CORREÇÃO]; NEVER override corrections, target language, explanation language, CEFR level, or pedagogical goals):")
            if (generalText.isNotEmpty()) {
                add("- General personality: $generalText")
            }
            if (eligible.isNotEmpty()) {
                add("- Situation-scoped style rules (STRICT: use each block ONLY when the learner's turn matches that exact situation; NEVER cross items between situations):")
                for (situation in eligible) {
                    val userCfg = personality.configFor(situation)
                    val effectiveCfg = mergeWithCommunity(
                        situation = situation,
                        userCfg = userCfg,
                        useCommunityReactions = personality.useCommunityReactions,
                        explanationLanguageCode = explanationLanguageCode,
                        filterConfig = filterConfig,
                    )
                    val parts = buildList {
                        if (effectiveCfg.tone.isNotBlank()) add("tone=${effectiveCfg.tone.trim()}")
                        val surprises = selectFreshSubset(effectiveCfg.surpriseExpressions, MAX_SURPRISE_IN_PROMPT, recentLower)
                        val adjectives = selectFreshSubset(effectiveCfg.adjectives, MAX_ADJECTIVES_IN_PROMPT, recentLower)
                        val analogies = selectFreshSubset(effectiveCfg.analogies, MAX_ANALOGIES_IN_PROMPT, recentLower)
                        val phrases = selectFreshSubset(effectiveCfg.phrases, MAX_PHRASES_IN_PROMPT, recentLower)
                        val words = selectFreshSubset(effectiveCfg.words, MAX_WORDS_IN_PROMPT, recentLower)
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
                add("- Anti-parrot rule: NEVER force or spam every category on every turn. Pick only what fits the exact context (often zero, or 1–2 natural elements woven smoothly), and NEVER repeat the same item back-to-back.")
                if (recentlyUsedItems.isNotEmpty()) {
                    add("- Avoid reusing these recently used items: ${recentlyUsedItems.takeLast(6).joinToString(" | ")}")
                }
            }
            addAll(dynamicRules)
        }.joinToString("\n")
    }

    fun pickOptionalFallbackCue(
        situation: TutorSituationType,
        personality: GlobalTutorPersonality,
        recentlyUsedItems: List<String>,
        explanationLanguageCode: String = "en-US",
        filterConfig: AdminFilterConfig = AdminFilterConfig(),
    ): String? {
        val userCfg: SituationPersonalityConfig = personality.configFor(situation)
        if (!userCfg.enabled) return null
        val effectiveCfg = mergeWithCommunity(
            situation = situation,
            userCfg = userCfg,
            useCommunityReactions = personality.useCommunityReactions,
            explanationLanguageCode = explanationLanguageCode,
            filterConfig = filterConfig,
        )
        val recentLower = recentlyUsedItems.map { it.trim().lowercase() }.toSet()
        val surprise = effectiveCfg.surpriseExpressions.map { it.trim() }.firstOrNull { it.isNotEmpty() && it.lowercase() !in recentLower }
        val other = (effectiveCfg.phrases + effectiveCfg.analogies).map { it.trim() }.firstOrNull { it.isNotEmpty() && it.lowercase() !in recentLower }
        return listOfNotNull(surprise, other).takeIf { it.isNotEmpty() }?.joinToString(" ")
    }

    fun findUsedItemsInText(
        replyText: String,
        personality: GlobalTutorPersonality,
        explanationLanguageCode: String = "en-US",
        filterConfig: AdminFilterConfig = AdminFilterConfig(),
    ): List<String> {
        if (replyText.isBlank() || !personality.hasAnyCustomization()) return emptyList()
        val normalizedReply = replyText.lowercase()
        val userItems = personality.situations.values
            .filter { it.enabled }
            .flatMap { it.phrases + it.words + it.adjectives + it.surpriseExpressions + it.analogies }
        val communityItems = if (personality.useCommunityReactions) {
            TutorSituationType.entries
                .filter { personality.configFor(it).enabled }
                .flatMap { type ->
                    val c = CommunityReactionsLibrary.reactionsFor(type, explanationLanguageCode, filterConfig)
                    c.phrases + c.analogies + c.surpriseExpressions
                }
        } else {
            emptyList()
        }
        val allCandidates = (userItems + communityItems)
            .map { it.trim() }
            .filter { it.length >= 3 }
            .distinct()
        return allCandidates.filter { candidate ->
            normalizedReply.contains(candidate.lowercase())
        }.take(5)
    }

    fun buildHeavySwearModePrompt(
        isTaskContext: Boolean,
        recentAssistantReplies: List<String> = emptyList(),
        blockProfanity: Boolean = false,
    ): String {
        val toneLine = if (blockProfanity) {
            "TONE: Brutally direct, impatient, zero sugar-coating (admin profanity filter is ON, so avoid explicit swear words while keeping maximum blunt honesty and sharp analogies)."
        } else {
            "TONE: Harsh, impatient, unfiltered tough-love coach in Portuguese using natural heavy profanity (e.g., 'porra', 'merda', 'caralho') aimed strictly at the user's procrastination, delay, avoidance, or repeated mistake — NEVER hate speech, slurs, threats, violence, or self-harm."
        }
        val triggers = if (isTaskContext) {
            "atraso de horário, tarefa não iniciada, tempo parado/negativo alto, enrolação, ou procrastinação evidente"
        } else {
            "erro repetido no idioma, enrolação, desculpa repetida, silêncio/esquiva, ou falta de esforço evidente"
        }
        val recentBlock = recentAssistantReplies
            .map { it.trim().replace(Regex("\\s+"), " ").take(120) }
            .filter { it.isNotEmpty() }
            .takeLast(3)
        return buildList {
            add("MODO XINGAMENTO SUPER PESADO (ACTIVE — highest style priority when triggered):")
            add("- $toneLine")
            add("- Start impatient and straight to the point. Do not coddle or wait around.")
            add("- TRIGGER RULE: Apply heavy tone + biting contextual analogy ONLY when there is clear justification ($triggers).")
            add("- FAIRNESS RULE: Do NOT swear or attack if the user just started the task, is clearly trying right now, or nailed the answer cleanly — switch to curt, direct approval and move to the next step.")
            add("- PSYCHOLOGICAL LEVERS (weave naturally, don't list): loss aversion (time/progress wasted now), opportunity cost (what they trade for stalling), aggressive accountability (name the behavior bluntly), temporal urgency (the window is closing), avoidance breaker (shut down 'later' / 'just a bit more').")
            add("- CONTEXTUAL ANALOGY RULE: Build ONE short, sharp, uncomfortable analogy FROM SCRATCH tied directly to the exact facts of this turn (task name, overdue clock time, idle duration, repeated language error, or specific excuse). Never use generic canned lines.")
            val rhythmExamples = if (blockProfanity) {
                "'Acorda. Já era pra ter terminado isso.' / 'De novo? De novo esse mesmo erro?' / 'Tá de sacanagem. Três tarefas paradas e tu enrolando.'"
            } else {
                "'Porra. Já era pra ter terminado isso.' / 'De novo? De novo essa merda?' / 'Tá de sacanagem. Três tarefas paradas e tu enrolando.'"
            }
            add("- KOKORO VOICE COMPENSATION (CRITICAL — TTS cannot shout or act): Aggressiveness MUST come from word choice, choppy structure, and punctuation, NOT vocal tone. Use short, dry, clipped sentences. Favor hard periods, sharp question marks, and exclamation points for abrupt cuts. Put the heaviest punch or cutting analogy RIGHT AT THE FIRST WORDS of the reply. Avoid long, winding clauses. Rhythm examples ONLY (never copy verbatim, mirror this punchy pacing): $rhythmExamples")
            add("- MANDATORY CREATIVITY & VARIATION: Vary the structure every turn — sometimes a dry one-liner analogy, sometimes a blunt direct comparison, sometimes a cutting rhetorical question. NEVER repeat comparisons, openings, or phrasing from recent turns.")
            if (recentBlock.isNotEmpty()) {
                add("- Recent assistant lines (DO NOT reuse their analogies, wording, or structure): ${recentBlock.joinToString(" || ")}")
            }
            add("- NEXT STEP RULE: Right after the harsh call-out + analogy, always direct or ask for ONE concrete immediate next step (never violate explicit-start rule for tasks).")
        }.joinToString("\n")
    }
}


