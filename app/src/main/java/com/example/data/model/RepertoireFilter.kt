package com.example.data.model

/**
 * Evaluates whether a reaction item is allowed through the repertoire based on the
 * developer-controlled [AdminFilterConfig].
 *
 * When all toggles are off and [AdminFilterConfig.customBlockedTerms] is empty, all
 * items pass without automatic filtering. Allowlist entries always take precedence.
 */
object RepertoireFilter {

    private val defaultHumiliationKeywords = listOf(
        "burro", "idiota", "imbecil", "patético", "patetico", "inútil", "inutil",
        "stupid", "idiot", "pathetic", "useless", "loser", "dumb", "worthless",
        "vergonha alheia", "lixo", "trash", "hopeless",
    )

    private val defaultProfanityKeywords = listOf(
        "porra", "caralho", "merda", "puta", "foda", "cuzao", "cuzão",
        "fuck", "shit", "bitch", "asshole", "bastard", "damn",
    )

    data class EvaluationResult(
        val allowed: Boolean,
        val reason: String,
    )

    fun evaluate(text: String, config: AdminFilterConfig): EvaluationResult {
        val cleaned = text.trim()
        if (cleaned.isEmpty()) {
            return EvaluationResult(allowed = false, reason = "Texto vazio")
        }
        val lower = cleaned.lowercase()

        // Explicit allowlist always passes first
        val allowedHit = config.customAllowedTerms
            .map { it.trim() }
            .firstOrNull { it.isNotEmpty() && lower.contains(it.lowercase()) }
        if (allowedHit != null) {
            return EvaluationResult(allowed = true, reason = "Liberado pela lista de permitidos: \"$allowedHit\"")
        }

        // Custom blocklist
        val blockedHit = config.customBlockedTerms
            .map { it.trim() }
            .firstOrNull { it.isNotEmpty() && lower.contains(it.lowercase()) }
        if (blockedHit != null) {
            return EvaluationResult(allowed = false, reason = "Bloqueado pela lista personalizada: \"$blockedHit\"")
        }

        // Optional built-in humiliation filter (disabled by default)
        if (config.blockHumiliationTerms) {
            val hit = defaultHumiliationKeywords.firstOrNull { containsTerm(lower, it) }
            if (hit != null) {
                return EvaluationResult(allowed = false, reason = "Bloqueado pelo filtro de humilhação: \"$hit\"")
            }
        }

        // Optional built-in profanity filter (disabled by default)
        if (config.blockProfanityTerms) {
            val hit = defaultProfanityKeywords.firstOrNull { containsTerm(lower, it) }
            if (hit != null) {
                return EvaluationResult(allowed = false, reason = "Bloqueado pelo filtro de palavrões: \"$hit\"")
            }
        }

        return EvaluationResult(allowed = true, reason = "Permitido (nenhum filtro ativo bloqueou)")
    }

    fun filterList(items: List<String>, config: AdminFilterConfig): List<String> {
        if (!config.hasActiveRestrictions()) return items
        return items.filter { evaluate(it, config).allowed }
    }

    fun buildPromptRuleLines(config: AdminFilterConfig): List<String> = buildList {
        if (config.requireLightEncouragingTone) {
            add("- Dev filter ON: keep banter light and encouraging; avoid harsh personal attacks or humiliation.")
        }
        if (config.blockHumiliationTerms) {
            add("- Dev filter ON: do not use humiliating or demeaning language toward the learner.")
        }
        if (config.blockProfanityTerms) {
            add("- Dev filter ON: avoid profanity or vulgar terms.")
        }
        if (config.customBlockedTerms.isNotEmpty()) {
            add("- Dev blocked repertoire terms (DO NOT use): ${config.customBlockedTerms.take(20).joinToString(" | ")}")
        }
        if (config.customAllowedTerms.isNotEmpty()) {
            add("- Dev allowed repertoire terms (permitted when fitting): ${config.customAllowedTerms.take(20).joinToString(" | ")}")
        }
        val note = config.customFilterNote.trim()
        if (note.isNotEmpty()) {
            add("- Dev custom policy note: $note")
        }
    }

    private fun containsTerm(haystackLower: String, needleLower: String): Boolean {
        val pattern = Regex("(?<!\\p{L})${Regex.escape(needleLower)}(?!\\p{L})")
        return pattern.containsMatchIn(haystackLower)
    }
}
