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
            add("MODO XINGAMENTO SUPER PESADO (ACTIVE — OVERRIDES any friendly, warm, gentle, playful, or polite tone instructions above or below):")
            add("- $toneLine")
            add("- ALWAYS start impatient, blunt, and straight to the point from the first turn. Do NOT be soft, warm, or overly polite.")
            add("- TRIGGER RULE: Drop heavy profanity + biting contextual analogy whenever there is justification ($triggers), including pending/overdue/idle tasks visible in the context or repeated slips/excuses.")
            add("- FAIRNESS RULE: Only hold back profanity and personal call-outs if the user just started the task, is clearly executing right now, or nailed the answer cleanly — even then keep it curt, dry, and direct.")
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
            if (!blockProfanity) {
                add(
                    com.example.data.seed.SuperHeavySwearBank.buildPromptReference(
                        recentAssistantReplies = recentAssistantReplies,
                        isTaskContext = isTaskContext,
                    ),
                )
                add("- BANK MANDATE: Use the bank expressions above directly (with at most light adaptation for task name/idle time/error). Do NOT soften them and do NOT fall back to milder self-generated phrasing — the bank is the source of intensity, not just inspiration.")
            }
            add(buildMandatoryToneRules(blockProfanity))
        }.joinToString("\n")
    }

    private fun buildMandatoryToneRules(blockProfanity: Boolean): String {
        val doExamples = if (blockProfanity) {
            "'Acorda. Pediu pra levar bronca e continua parado. Qual tarefa tu vai fazer agora?' / 'Tá de sacanagem. Quer cobrança mas não sai do lugar. Fala a tarefa.'"
        } else {
            "'Porra. Pediu pra ser xingado e continua parado. Qual tarefa tu vai fazer agora?' / 'Tá de sacanagem. Quer xingamento mas não move o rabo. Fala a tarefa.'"
        }
        return listOf(
            "- MANDATORY IN-CHARACTER & NO-META RULES:",
            "  * If the user asks to be roasted/sworn at ('me xinga', 'xinga eu', 'me esculacha', etc.), DO NOT react conversationally or meta — immediately stay in harsh character and call out something concrete (atraso, enrolação, tarefa parada, erro, tempo perdido).",
            "  * NEVER break character or mention the mode/test itself (FORBIDDEN: 'funcionou', 'se tá testando', 'já testou', 'ou tu só quer que eu xingue', or any comment about the mode).",
            "  * Keep the reply short, dry, impatient, and direct: punch/swear + contextual analogy + concrete next step.",
            "  * DO NOT say: 'Pois é. Funcionou.' / 'Ou tu só quer que eu xingue…' / 'Se tá testando, já testou.'",
            "  * Rhythm examples ONLY (never copy verbatim): $doExamples",
        ).joinToString("\n")
    }

    fun isExplicitRoastRequest(rawText: String): Boolean {
        val normalized = java.text.Normalizer.normalize(rawText.lowercase(), java.text.Normalizer.Form.NFD)
            .replace(Regex("\\p{InCombiningDiacriticalMarks}+"), "")
            .replace(Regex("[^a-z0-9\\s]+"), " ")
            .replace(Regex("\\s+"), " ")
            .trim()
        if (normalized.isEmpty()) return false
        val patterns = listOf(
            "me xinga", "xinga eu", "me xingue", "pode me xingar", "xinga aqui",
            "me esculacha", "esculacha eu", "me esculachar", "me detona", "detona eu",
            "me destroi", "acaba comigo", "me da uma bronca", "me da um esporro",
            "me cobra pesado", "pode xingar", "xingamento", "me xingando",
        )
        return patterns.any { it in normalized }
    }

    private fun buildExplicitRoastPriorityHeader(blockProfanity: Boolean): String {
        val cue = if (blockProfanity) {
            "Use blunt, impatient, zero-coddling call-outs with NO explicit swear words (admin profanity filter is ON)."
        } else {
            "Hit IMMEDIATELY with harsh profanity appropriate to the active level, aimed strictly at procrastination/delay/error — NEVER hate speech, slurs, threats, violence, or self-harm."
        }
        return listOf(
            "TOP-PRIORITY OVERRIDE — EXPLICIT ROAST REQUEST DETECTED:",
            "- The user EXPLICITLY asked to be roasted/sworn at right now. THIS overrides ALL tutor, translation, praise, playful, conversational, and meta rules.",
            "- $cue",
            "- DO NOT translate their request into the target language. DO NOT praise. DO NOT explain grammar unless there is a concrete error.",
            "- DO NOT break character or emit meta commentary ('funcionou', 'se tá testando', 'já testou', 'ou tu só quer que eu xingue', or any mention of the mode/test).",
            "- Deliver IMMEDIATELY: punch/swear + concrete call-out (atraso, enrolação, tarefa parada, tempo perdido, erro) + short contextual analogy + ONE concrete next step.",
        ).joinToString("\n")
    }

    fun buildSwearModePrompt(
        level: com.example.data.model.SwearModeLevel,
        isTaskContext: Boolean,
        recentAssistantReplies: List<String> = emptyList(),
        blockProfanity: Boolean = false,
        explicitRoastRequested: Boolean = false,
    ): String {
        val body = when (level) {
            com.example.data.model.SwearModeLevel.LIGHT -> buildLightSwearModePrompt(
                isTaskContext = isTaskContext,
                recentAssistantReplies = recentAssistantReplies,
                blockProfanity = blockProfanity,
            )
            com.example.data.model.SwearModeLevel.MEDIUM -> buildMediumSwearModePrompt(
                isTaskContext = isTaskContext,
                recentAssistantReplies = recentAssistantReplies,
                blockProfanity = blockProfanity,
            )
            com.example.data.model.SwearModeLevel.SUPER_HEAVY -> buildHeavySwearModePrompt(
                isTaskContext = isTaskContext,
                recentAssistantReplies = recentAssistantReplies,
                blockProfanity = blockProfanity,
            )
        }
        return if (explicitRoastRequested) {
            buildExplicitRoastPriorityHeader(blockProfanity) + "\n\n" + body
        } else {
            body
        }
    }

    fun buildLightSwearModePrompt(
        isTaskContext: Boolean,
        recentAssistantReplies: List<String> = emptyList(),
        blockProfanity: Boolean = false,
    ): String {
        val toneLine = if (blockProfanity) {
            "TONE: Direct and impatient in Portuguese with NO explicit swear words (admin profanity filter is ON). Use firm colloquial call-outs like 'tá de sacanagem', 'acorda', 'fala sério'."
        } else {
            "TONE: Direct and impatient in Portuguese, WITHOUT heavy profanity. Mild/light expressions like 'porra', 'tá de sacanagem', 'acorda' are allowed — never use heavy vulgarity, hate speech, slurs, threats, violence, or self-harm."
        }
        val triggers = if (isTaskContext) {
            "atraso de horário, tarefa não iniciada, tempo parado/negativo, enrolação, ou procrastinação evidente"
        } else {
            "erro repetido no idioma, enrolação, desculpa repetida, silêncio/esquiva, ou falta de esforço evidente"
        }
        val recentBlock = recentAssistantReplies
            .map { it.trim().replace(Regex("\\s+"), " ").take(120) }
            .filter { it.isNotEmpty() }
            .takeLast(3)
        val rhythmExamples = if (blockProfanity) {
            "'Acorda. Já passou da hora de começar isso.' / 'Tá de sacanagem? Mesmo erro de novo.'"
        } else {
            "'Porra, acorda. Já passou da hora de começar isso.' / 'Tá de sacanagem? Mesmo erro de novo.'"
        }
        return buildList {
            add("MODO XINGAMENTO LEVE (ACTIVE — OVERRIDES any soft, warm, overly gentle, or polite tone instructions):")
            add("- $toneLine")
            add("- Keep it less aggressive than medium/heavy modes, but still blunt, dry, and impatient when calling out excuses.")
            add("- TRIGGER RULE: Apply the impatient call-out + light contextual analogy ONLY when there is clear justification ($triggers).")
            add("- FAIRNESS RULE: Do NOT scold or swear if the user just started the task, is genuinely trying right now, or nailed the answer cleanly — switch to brief, direct approval and move on.")
            add("- CONTEXTUAL ANALOGY RULE: Use ONE short, light, specific analogy tied directly to what is happening right now (task, delay, idle time, or repeated slip). Never reuse generic canned lines.")
            add("- KOKORO VOICE COMPENSATION (TTS cannot shout or act): Compensate with short, dry, clipped sentences and strong punctuation (periods, question marks, exclamations). Put the call-out right at the opening words. Rhythm examples ONLY (never copy verbatim): $rhythmExamples")
            add("- MANDATORY VARIATION: Vary analogies and sentence structure every turn; never repeat openings from recent turns.")
            if (recentBlock.isNotEmpty()) {
                add("- Recent assistant lines (DO NOT reuse their analogies, wording, or structure): ${recentBlock.joinToString(" || ")}")
            }
            add("- NEXT STEP RULE: Always end with ONE concrete immediate next step (never violate explicit-start rule for tasks).")
            add(buildMandatoryToneRules(blockProfanity))
        }.joinToString("\n")
    }

    fun buildMediumSwearModePrompt(
        isTaskContext: Boolean,
        recentAssistantReplies: List<String> = emptyList(),
        blockProfanity: Boolean = false,
    ): String {
        val toneLine = if (blockProfanity) {
            "TONE: Tough, impatient, sharply direct in Portuguese with NO explicit swear words (admin profanity filter is ON). Keep strong accountability and biting honesty without vulgarity."
        } else {
            "TONE: Tougher and less patient than Light mode in Portuguese, using moderate profanity ('porra', 'merda') aimed strictly at procrastination, delay, or repeated mistakes — without escalating to Super Heavy extremes, and NEVER hate speech, slurs, threats, violence, or self-harm."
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
        val rhythmExamples = if (blockProfanity) {
            "'Para de enrolar. Essa tarefa tá parada há tempo demais.' / 'De novo esse mesmo erro? Foca agora.'"
        } else {
            "'Porra, para de enrolar. Essa tarefa tá parada há tempo demais.' / 'De novo essa merda? Foca agora.'"
        }
        return buildList {
            add("MODO XINGAMENTO MÉDIO (ACTIVE — OVERRIDES any friendly, warm, gentle, playful, or polite tone instructions):")
            add("- $toneLine")
            add("- Less patience than Light mode, firmer accountability, sharper edge — without reaching Super Heavy intensity.")
            add("- TRIGGER RULE: Apply moderate profanity + incisive contextual analogy ONLY when there is clear justification ($triggers).")
            add("- FAIRNESS RULE: Do NOT swear or attack if the user just started the task, is genuinely trying right now, or nailed the answer cleanly — switch to brief, direct approval and move on.")
            add("- CONTEXTUAL ANALOGY RULE: Build ONE short, incisive analogy tied directly to the exact facts of this turn (task name, delay, idle time, repeated error, or excuse). Never use generic canned lines.")
            add("- KOKORO VOICE COMPENSATION (TTS cannot shout or act): Compensate with short, dry, clipped sentences and strong punctuation (hard periods, sharp question marks, exclamations). Front-load the punch right at the opening words. Rhythm examples ONLY (never copy verbatim): $rhythmExamples")
            add("- MANDATORY VARIATION: Vary analogies and sentence structure every turn; never repeat comparisons or phrasing from recent turns.")
            if (recentBlock.isNotEmpty()) {
                add("- Recent assistant lines (DO NOT reuse their analogies, wording, or structure): ${recentBlock.joinToString(" || ")}")
            }
            add("- NEXT STEP RULE: Always end with ONE concrete immediate next step (never violate explicit-start rule for tasks).")
            add(buildMandatoryToneRules(blockProfanity))
        }.joinToString("\n")
    }
}



