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

    @Test
    fun lightAndMediumModesRespectRulesAndProfanityFilter() {
        val light = PersonalityPromptBuilder.buildSwearModePrompt(
            level = com.example.data.model.SwearModeLevel.LIGHT,
            isTaskContext = true,
            recentAssistantReplies = listOf("Anterior A"),
            blockProfanity = false,
        )
        assertTrue(light.contains("MODO XINGAMENTO LEVE"))
        assertTrue(light.contains("tá de sacanagem"))
        assertTrue(light.contains("KOKORO VOICE COMPENSATION"))
        assertTrue(light.contains("MANDATORY IN-CHARACTER & NO-META RULES"))
        assertTrue(light.contains("me xinga"))
        assertTrue(light.contains("Anterior A"))
        assertFalse(light.contains("caralho", ignoreCase = true))

        val lightFiltered = PersonalityPromptBuilder.buildSwearModePrompt(
            level = com.example.data.model.SwearModeLevel.LIGHT,
            isTaskContext = false,
            blockProfanity = true,
        )
        assertTrue(lightFiltered.contains("MANDATORY IN-CHARACTER & NO-META RULES"))
        assertFalse(lightFiltered.contains("porra", ignoreCase = true))
        assertFalse(lightFiltered.contains("merda", ignoreCase = true))

        val medium = PersonalityPromptBuilder.buildSwearModePrompt(
            level = com.example.data.model.SwearModeLevel.MEDIUM,
            isTaskContext = true,
            blockProfanity = false,
        )
        assertTrue(medium.contains("MODO XINGAMENTO MÉDIO"))
        assertTrue(medium.contains("merda"))
        assertTrue(medium.contains("NEXT STEP RULE"))
        assertTrue(medium.contains("MANDATORY IN-CHARACTER & NO-META RULES"))
        assertFalse(medium.contains("caralho", ignoreCase = true))

        val mediumFiltered = PersonalityPromptBuilder.buildSwearModePrompt(
            level = com.example.data.model.SwearModeLevel.MEDIUM,
            isTaskContext = false,
            blockProfanity = true,
        )
        assertTrue(mediumFiltered.contains("MANDATORY IN-CHARACTER & NO-META RULES"))
        assertFalse(mediumFiltered.contains("porra", ignoreCase = true))
        assertFalse(mediumFiltered.contains("merda", ignoreCase = true))
    }

    @Test
    fun superHeavyDispatchMatchesExistingPromptAndAdminDefaultsOff() {
        val dispatched = PersonalityPromptBuilder.buildSwearModePrompt(
            level = com.example.data.model.SwearModeLevel.SUPER_HEAVY,
            isTaskContext = true,
            recentAssistantReplies = listOf("Old line"),
            blockProfanity = false,
        )
        val direct = PersonalityPromptBuilder.buildHeavySwearModePrompt(
            isTaskContext = true,
            recentAssistantReplies = listOf("Old line"),
            blockProfanity = false,
        )
        assertTrue(dispatched == direct)
        assertTrue(dispatched.contains("MANDATORY IN-CHARACTER & NO-META RULES"))

        val defaultAdmin = com.example.data.model.AdminFilterConfig()
        assertFalse(defaultAdmin.blockProfanityTerms)
        assertFalse(defaultAdmin.hasActiveRestrictions())
        assertTrue(
            com.example.data.model.SwearModeLevel.fromName(null) ==
                com.example.data.model.SwearModeLevel.SUPER_HEAVY,
        )
    }

    @Test
    fun explicitRoastRequestPrependsTopPriorityOverrideAndRespectsFilter() {
        assertTrue(PersonalityPromptBuilder.isExplicitRoastRequest("me xinga"))
        assertTrue(PersonalityPromptBuilder.isExplicitRoastRequest("Chispa, xinga eu agora!"))
        assertTrue(PersonalityPromptBuilder.isExplicitRoastRequest("me esculacha"))
        assertFalse(PersonalityPromptBuilder.isExplicitRoastRequest("qual minha próxima tarefa?"))

        val prompt = PersonalityPromptBuilder.buildSwearModePrompt(
            level = com.example.data.model.SwearModeLevel.SUPER_HEAVY,
            isTaskContext = false,
            blockProfanity = false,
            explicitRoastRequested = true,
        )
        assertTrue(prompt.startsWith("TOP-PRIORITY OVERRIDE"))
        assertTrue(prompt.contains("DO NOT translate their request"))
        assertTrue(prompt.contains("MODO XINGAMENTO SUPER PESADO"))

        val filtered = PersonalityPromptBuilder.buildSwearModePrompt(
            level = com.example.data.model.SwearModeLevel.SUPER_HEAVY,
            isTaskContext = false,
            blockProfanity = true,
            explicitRoastRequested = true,
        )
        assertTrue(filtered.startsWith("TOP-PRIORITY OVERRIDE"))
        assertFalse(filtered.contains("porra", ignoreCase = true))
        assertFalse(filtered.contains("merda", ignoreCase = true))
    }

    @Test
    fun superHeavySwearBankIsInjectedExclusivelyWhenSuperHeavyAndUnfiltered() {
        assertTrue(com.example.data.seed.SuperHeavySwearBank.SURPRESA.isNotEmpty())
        assertTrue(com.example.data.seed.SuperHeavySwearBank.XINGAMENTO_DIRETO.isNotEmpty())
        assertTrue(com.example.data.seed.SuperHeavySwearBank.INDAGACAO_SARCASTICA.isNotEmpty())
        assertTrue(com.example.data.seed.SuperHeavySwearBank.CHAMADA_DE_ACAO.isNotEmpty())
        assertTrue(com.example.data.seed.SuperHeavySwearBank.AMEACA_LEVE_CONSEQUENCIA.isNotEmpty())
        assertTrue(com.example.data.seed.SuperHeavySwearBank.ANALOGIA.isNotEmpty())
        assertTrue(com.example.data.seed.SuperHeavySwearBank.FUGA_DE_ASSUNTO.isNotEmpty())
        assertTrue(com.example.data.seed.SuperHeavySwearBank.SILENCIO.isNotEmpty())
        assertTrue(com.example.data.seed.SuperHeavySwearBank.DESCULPA_RECUSA.isNotEmpty())

        assertTrue(
            com.example.data.seed.SuperHeavySwearBank.SURPRESA.any {
                it.contains("Caralho, da onde saiu essa burrice?")
            },
        )
        assertTrue(
            com.example.data.seed.SuperHeavySwearBank.XINGAMENTO_DIRETO.contains("seu filho da puta"),
        )
        assertTrue(
            com.example.data.seed.SuperHeavySwearBank.INDAGACAO_SARCASTICA.any {
                it.contains("sua mãe é burra")
            },
        )
        assertTrue(
            com.example.data.seed.SuperHeavySwearBank.CHAMADA_DE_ACAO.contains("Anda logo, seu filho da puta."),
        )
        assertTrue(
            com.example.data.seed.SuperHeavySwearBank.AMEACA_LEVE_CONSEQUENCIA.any {
                it.contains("esporro de uma IA")
            },
        )
        assertTrue(
            com.example.data.seed.SuperHeavySwearBank.FUGA_DE_ASSUNTO.contains("Tu ouviu o que eu pedi ou tá surdo?"),
        )
        assertTrue(
            com.example.data.seed.SuperHeavySwearBank.SILENCIO.contains("Vai ficar calado até quando, porra?"),
        )
        assertTrue(
            com.example.data.seed.SuperHeavySwearBank.DESCULPA_RECUSA.contains("Tá cansado? Então dorme. Mas não enrola."),
        )

        val superHeavy = PersonalityPromptBuilder.buildSwearModePrompt(
            level = com.example.data.model.SwearModeLevel.SUPER_HEAVY,
            isTaskContext = true,
            blockProfanity = false,
        )
        assertTrue(superHeavy.contains("SUPER HEAVY VOCABULARY & STRUCTURE BANK"))
        assertTrue(superHeavy.contains("SOURCE OF INTENSITY"))
        assertTrue(superHeavy.contains("DIRECT USE"))
        assertTrue(superHeavy.contains("LIGHT ADAPTATION ALLOWED"))
        assertTrue(superHeavy.contains("BANK MANDATE"))
        assertTrue(superHeavy.contains("Surpresa:"))
        assertTrue(superHeavy.contains("Xingamento direto:"))
        assertTrue(superHeavy.contains("Indagação sarcástica pesada:"))
        assertTrue(superHeavy.contains("Chamada de ação:"))
        assertTrue(superHeavy.contains("Ameaça leve / consequência"))
        assertTrue(superHeavy.contains("Analogia"))
        assertTrue(superHeavy.contains("Fuga de assunto"))
        assertTrue(superHeavy.contains("Silêncio"))
        assertTrue(superHeavy.contains("Desculpa / recusa"))

        val superHeavyFiltered = PersonalityPromptBuilder.buildSwearModePrompt(
            level = com.example.data.model.SwearModeLevel.SUPER_HEAVY,
            isTaskContext = true,
            blockProfanity = true,
        )
        assertFalse(superHeavyFiltered.contains("SUPER HEAVY VOCABULARY & STRUCTURE BANK"))
        assertFalse(superHeavyFiltered.contains("caralho", ignoreCase = true))

        val light = PersonalityPromptBuilder.buildSwearModePrompt(
            level = com.example.data.model.SwearModeLevel.LIGHT,
            isTaskContext = true,
            blockProfanity = false,
        )
        assertFalse(light.contains("SUPER HEAVY VOCABULARY & STRUCTURE BANK"))

        val medium = PersonalityPromptBuilder.buildSwearModePrompt(
            level = com.example.data.model.SwearModeLevel.MEDIUM,
            isTaskContext = true,
            blockProfanity = false,
        )
        assertFalse(medium.contains("SUPER HEAVY VOCABULARY & STRUCTURE BANK"))
    }
}
