package com.example.data.remote

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PersonalityPromptBuilderTest {

    @Test
    fun heavySwearModeIncludesCoreRulesContextAndRecentReplies() {
        val prompt = PersonalityPromptBuilder.buildHeavySwearModePrompt(
            isTaskContext = true,
            recentAssistantReplies = listOf(
                "Resposta um",
                "Resposta dois",
                "Resposta três",
                "Resposta quatro",
            ),
            blockProfanity = false,
        )
        assertTrue(prompt.contains("MODO XINGAMENTO SUPER PESADO"))
        assertTrue(prompt.contains("TRIGGER RULE"))
        assertTrue(prompt.contains("FAIRNESS RULE"))
        assertTrue(prompt.contains("CONTEXTUAL ANALOGY RULE"))
        assertTrue(prompt.contains("KOKORO VOICE COMPENSATION"))
        assertTrue(prompt.contains("RIGHT AT THE FIRST WORDS"))
        assertTrue(prompt.contains("NEXT STEP RULE"))
        assertTrue(prompt.contains("atraso de horário"))
        assertTrue(prompt.contains("porra"))
        assertFalse(prompt.contains("Resposta um"))
        assertTrue(prompt.contains("Resposta dois"))
        assertTrue(prompt.contains("Resposta três"))
        assertTrue(prompt.contains("Resposta quatro"))
    }

    @Test
    fun heavySwearModeRespectsAdminProfanityBlockAndLanguageContext() {
        val prompt = PersonalityPromptBuilder.buildHeavySwearModePrompt(
            isTaskContext = false,
            recentAssistantReplies = emptyList(),
            blockProfanity = true,
        )
        assertTrue(prompt.contains("admin profanity filter is ON"))
        assertTrue(prompt.contains("erro repetido no idioma"))
        assertTrue(prompt.contains("KOKORO VOICE COMPENSATION"))
        assertFalse(prompt.contains("porra", ignoreCase = true))
        assertFalse(prompt.contains("merda", ignoreCase = true))
        assertFalse(prompt.contains("Recent assistant lines"))
    }
}
