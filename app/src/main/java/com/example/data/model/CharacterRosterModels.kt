package com.example.data.model

import java.text.Normalizer
import java.util.Locale

const val MAX_ACTIVE_CHARACTERS = 3

enum class CharacterEyeStyle {
    ROUND_SPARK,
    ANGULAR_FIERCE,
    SHARP_SLANT,
    HALF_LID,
    DROWSY_CYNIC,
    WIDE_ENERGY,
    NARROW_SMIRK,
    CRISP_ANALYTIC,
}

data class TutorCharacterSpec(
    val id: String,
    val name: String,
    val personality: String,
    val accentLabel: String,
    val originFlag: String,
    val originReason: String,
    val preferredKokoroVoiceId: String,
    val preferredVoiceLangPrefix: String,
    val eyeStyle: CharacterEyeStyle,
    val outerColorHex: Long,
    val midColorHex: Long,
    val coreColorHex: Long,
    val glowColorHex: Long,
    val sparkColorHex: Long,
    val bgTintHex: Long,
    val xpCost: Int,
    val isStarter: Boolean = false,
    val promptCue: String,
)

data class CharacterTrioBundle(
    val id: String,
    val title: String,
    val subtitle: String,
    val characterIds: List<String>,
    val bundleXpCost: Int,
) {
    val regularXpCost: Int
        get() = characterIds.sumOf { CharacterRoster.byId(it)?.xpCost ?: 0 }

    val savingsXp: Int
        get() = (regularXpCost - bundleXpCost).coerceAtLeast(0)
}

data class NamedDialogueTurn(
    val characterId: String,
    val speakerName: String,
    val text: String,
)

object CharacterRoster {
    val ALL: List<TutorCharacterSpec> = listOf(
        TutorCharacterSpec(
            id = "chispa",
            name = "Chispa",
            personality = "Provocativa",
            accentLabel = "Voz brasileira",
            originFlag = "\uD83C\uDDE7\uD83C\uDDF7",
            originReason = "Tutora nativa do Brasil, afiada e irônica.",
            preferredKokoroVoiceId = "pf_dora",
            preferredVoiceLangPrefix = "pf",
            eyeStyle = CharacterEyeStyle.ROUND_SPARK,
            outerColorHex = 0xFF0E7490,
            midColorHex = 0xFF14B8A6,
            coreColorHex = 0xFFECFEFF,
            glowColorHex = 0xFF06B6D4,
            sparkColorHex = 0xFFA5F3FC,
            bgTintHex = 0xFF09222C,
            xpCost = 0,
            isStarter = true,
            promptCue = "provocativa, afiada, zomba rápido e puxa briga com ironia fina.",
        ),
        TutorCharacterSpec(
            id = "brasa",
            name = "Brasa",
            personality = "Impaciente",
            accentLabel = "Voz brasileira",
            originFlag = "\uD83C\uDDE7\uD83C\uDDF7",
            originReason = "Tutor nativo do Brasil, pavio curto total.",
            preferredKokoroVoiceId = "pm_santa",
            preferredVoiceLangPrefix = "pm",
            eyeStyle = CharacterEyeStyle.ANGULAR_FIERCE,
            outerColorHex = 0xFFB91C1C,
            midColorHex = 0xFFFF5722,
            coreColorHex = 0xFFFFEAD5,
            glowColorHex = 0xFFFF3D00,
            sparkColorHex = 0xFFFDE047,
            bgTintHex = 0xFF2B100A,
            xpCost = 0,
            isStarter = true,
            promptCue = "impaciente, reclama do lag, do jogo, dos outros tutores e corta todo mundo.",
        ),
        TutorCharacterSpec(
            id = "luna",
            name = "Luna",
            personality = "Sarcástica",
            accentLabel = "Sotaque espanhol",
            originFlag = "\uD83C\uDDEA\uD83C\uDDF8",
            originReason = "Tutora espanhola ensinando português com sarcasmo.",
            preferredKokoroVoiceId = "ef_dora",
            preferredVoiceLangPrefix = "ef",
            eyeStyle = CharacterEyeStyle.SHARP_SLANT,
            outerColorHex = 0xFF581C87,
            midColorHex = 0xFFA855F7,
            coreColorHex = 0xFFFAF5FF,
            glowColorHex = 0xFFC084FC,
            sparkColorHex = 0xFFF0ABFC,
            bgTintHex = 0xFF1E0B2D,
            xpCost = 80,
            promptCue = "sarcástica, espanhola ensinando português, rebate com classe ácida e solta raras expressões leves tipo 'hombre' ou 'madre mía'.",
        ),
        TutorCharacterSpec(
            id = "kai",
            name = "Kai",
            personality = "Seco",
            accentLabel = "Sotaque japonês",
            originFlag = "\uD83C\uDDEF\uD83C\uDDF5",
            originReason = "Tutor japonês ensinando português sem paciência pra drama.",
            preferredKokoroVoiceId = "jm_kumo",
            preferredVoiceLangPrefix = "j",
            eyeStyle = CharacterEyeStyle.HALF_LID,
            outerColorHex = 0xFF14532D,
            midColorHex = 0xFF16A34A,
            coreColorHex = 0xFFECFDF5,
            glowColorHex = 0xFF15803D,
            sparkColorHex = 0xFF86EFAC,
            bgTintHex = 0xFF0A1F13,
            xpCost = 100,
            promptCue = "seco, minimalista, fala pouco, tutor japonês ensinando português, sempre cansado da gritaria alheia.",
        ),
        TutorCharacterSpec(
            id = "rex",
            name = "Rex",
            personality = "Cínico",
            accentLabel = "Sotaque americano",
            originFlag = "\uD83C\uDDFA\uD83C\uDDF8",
            originReason = "Tutor americano ensinando português com humor cínico.",
            preferredKokoroVoiceId = "am_michael",
            preferredVoiceLangPrefix = "a",
            eyeStyle = CharacterEyeStyle.DROWSY_CYNIC,
            outerColorHex = 0xFF334155,
            midColorHex = 0xFF94A3B8,
            coreColorHex = 0xFFF1F5F9,
            glowColorHex = 0xFF64748B,
            sparkColorHex = 0xFFE2E8F0,
            bgTintHex = 0xFF11161E,
            xpCost = 110,
            promptCue = "cínico, tutor americano ensinando português, tira sarro das notícias do dia e fofoca dos outros tutores.",
        ),
        TutorCharacterSpec(
            id = "mira",
            name = "Mira",
            personality = "Energética",
            accentLabel = "Sotaque francês",
            originFlag = "\uD83C\uDDEB\uD83C\uDDF7",
            originReason = "Tutora francesa ensinando português em 220V.",
            preferredKokoroVoiceId = "ff_siwis",
            preferredVoiceLangPrefix = "f",
            eyeStyle = CharacterEyeStyle.WIDE_ENERGY,
            outerColorHex = 0xFFBE185D,
            midColorHex = 0xFFF472B6,
            coreColorHex = 0xFFFFF1F6,
            glowColorHex = 0xFFEC4899,
            sparkColorHex = 0xFFFBCFE8,
            bgTintHex = 0xFF2B0F20,
            xpCost = 120,
            promptCue = "hiper energética, tutora francesa ensinando português, dramaticamente animada, mete o bedelho no assunto e irrita os mais secos.",
        ),
        TutorCharacterSpec(
            id = "dante",
            name = "Dante",
            personality = "Agressivo",
            accentLabel = "Sotaque italiano",
            originFlag = "\uD83C\uDDEE\uD83C\uDDF9",
            originReason = "Tutor italiano ensinando português na base do drama.",
            preferredKokoroVoiceId = "im_nicola",
            preferredVoiceLangPrefix = "i",
            eyeStyle = CharacterEyeStyle.NARROW_SMIRK,
            outerColorHex = 0xFF7C2D12,
            midColorHex = 0xFFEA580C,
            coreColorHex = 0xFFFFEDD5,
            glowColorHex = 0xFFC2410C,
            sparkColorHex = 0xFFFDBA74,
            bgTintHex = 0xFF261006,
            xpCost = 130,
            promptCue = "agressivo e teatral, tutor italiano ensinando português, discute por qualquer bobagem do dia a dia e cobra reação.",
        ),
        TutorCharacterSpec(
            id = "nix",
            name = "Nix",
            personality = "Analítico",
            accentLabel = "Sotaque alemão",
            originFlag = "\uD83C\uDDE9\uD83C\uDDEA",
            originReason = "Tutor alemão ensinando português com lógica fria.",
            preferredKokoroVoiceId = "bm_george",
            preferredVoiceLangPrefix = "b",
            eyeStyle = CharacterEyeStyle.CRISP_ANALYTIC,
            outerColorHex = 0xFF1D4ED8,
            midColorHex = 0xFF93C5FD,
            coreColorHex = 0xFFF8FAFC,
            glowColorHex = 0xFF60A5FA,
            sparkColorHex = 0xFFE0F2FE,
            bgTintHex = 0xFF0B172A,
            xpCost = 150,
            promptCue = "analítico, frio e literal, tutor alemão ensinando português, desmonta argumentos idiotas dos outros com estatísticas inventadas na hora.",
        ),
    )

    val STARTER_IDS: Set<String> = ALL.filter { it.isStarter }.map { it.id }.toSet()

    val TRIO_BUNDLES: List<CharacterTrioBundle> = listOf(
        CharacterTrioBundle(
            id = "trio_sotaques",
            title = "Trio Sotaques",
            subtitle = "Luna + Kai + Rex · sarcasmo, secura e cinismo",
            characterIds = listOf("luna", "kai", "rex"),
            bundleXpCost = 210,
        ),
        CharacterTrioBundle(
            id = "trio_turbinado",
            title = "Trio Turbinado",
            subtitle = "Mira + Dante + Nix · caos energético e análise fria",
            characterIds = listOf("mira", "dante", "nix"),
            bundleXpCost = 290,
        ),
    )

    fun byId(id: String?): TutorCharacterSpec? {
        val clean = id?.trim()?.lowercase(Locale.ROOT).orEmpty()
        return ALL.firstOrNull { it.id == clean }
    }

    fun byName(name: String?): TutorCharacterSpec? {
        val clean = normalizeTagKey(name.orEmpty())
        if (clean.isEmpty()) return null
        return ALL.firstOrNull { normalizeTagKey(it.name) == clean || it.id == clean }
    }

    fun resolveActiveSpecs(activeIds: List<String>, unlockedIds: Set<String>): List<TutorCharacterSpec> {
        val effectiveUnlocked = unlockedIds + STARTER_IDS
        val valid = activeIds
            .map { it.trim().lowercase(Locale.ROOT) }
            .distinct()
            .filter { it in effectiveUnlocked }
            .mapNotNull { byId(it) }
            .take(MAX_ACTIVE_CHARACTERS)
        return valid.ifEmpty { listOf(ALL.first()) }
    }

    fun resolveVoiceId(
        spec: TutorCharacterSpec,
        availableVoices: List<KokoroVoice>,
        usedVoices: Set<String> = emptySet(),
    ): String {
        if (availableVoices.isEmpty()) return spec.preferredKokoroVoiceId

        val exact = availableVoices.firstOrNull {
            it.id.equals(spec.preferredKokoroVoiceId, ignoreCase = true)
        }
        if (exact != null && exact.id.lowercase(Locale.ROOT) !in usedVoices) {
            return exact.id
        }

        val prefixMatches = availableVoices.filter {
            it.id.lowercase(Locale.ROOT).startsWith(spec.preferredVoiceLangPrefix.lowercase(Locale.ROOT))
        }
        val unusedPrefix = prefixMatches.firstOrNull { it.id.lowercase(Locale.ROOT) !in usedVoices }
        if (unusedPrefix != null) return unusedPrefix.id

        val broadLang = spec.preferredVoiceLangPrefix.take(1).lowercase(Locale.ROOT)
        val broadUnused = availableVoices.firstOrNull {
            it.id.lowercase(Locale.ROOT).startsWith(broadLang) &&
                it.id.lowercase(Locale.ROOT) !in usedVoices
        }
        if (broadUnused != null) return broadUnused.id

        return exact?.id
            ?: prefixMatches.firstOrNull()?.id
            ?: availableVoices.firstOrNull { it.id.lowercase(Locale.ROOT) !in usedVoices }?.id
            ?: spec.preferredKokoroVoiceId
    }

    fun normalizeTagKey(raw: String): String {
        val decomposed = Normalizer.normalize(raw.trim().lowercase(Locale.ROOT), Normalizer.Form.NFD)
        return decomposed.replace(Regex("\\p{InCombiningDiacriticalMarks}+"), "")
            .replace(Regex("[^a-z0-9]"), "")
    }
}

/**
 * Adds or removes a character from the active squad while keeping 1..[MAX_ACTIVE_CHARACTERS].
 * If already at max and [replaceId] is supplied, swaps [replaceId] out for [targetId].
 */
fun updateActiveCharacterSquad(
    currentActiveIds: List<String>,
    unlockedIds: Set<String>,
    targetId: String,
    replaceId: String? = null,
): List<String> {
    val effectiveUnlocked = unlockedIds + CharacterRoster.STARTER_IDS
    val cleanTarget = targetId.trim().lowercase(Locale.ROOT)
    val cleanCurrent = currentActiveIds
        .map { it.trim().lowercase(Locale.ROOT) }
        .distinct()
        .filter { it in effectiveUnlocked }
        .toMutableList()

    if (cleanTarget !in effectiveUnlocked) return cleanCurrent.ifEmpty { listOf("chispa") }

    if (cleanTarget in cleanCurrent) {
        if (cleanCurrent.size > 1) {
            cleanCurrent.remove(cleanTarget)
        }
        return cleanCurrent.ifEmpty { listOf("chispa") }
    }

    if (cleanCurrent.size < MAX_ACTIVE_CHARACTERS) {
        cleanCurrent.add(cleanTarget)
        return cleanCurrent
    }

    val cleanReplace = replaceId?.trim()?.lowercase(Locale.ROOT)
    val replaceIdx = if (cleanReplace != null) cleanCurrent.indexOf(cleanReplace) else -1
    if (replaceIdx >= 0) {
        cleanCurrent[replaceIdx] = cleanTarget
    } else {
        cleanCurrent[cleanCurrent.lastIndex] = cleanTarget
    }
    return cleanCurrent.take(MAX_ACTIVE_CHARACTERS)
}

/**
 * Parses short `[NOME] fala` dialogue lines for fast multi-voice Kokoro TTS playback.
 * Supports any character name from [CharacterRoster] plus `[VOZ_A]` / `[VOZ_B]` fallback.
 */
fun parseNamedDialogueTurns(
    rawText: String,
    activeCharacters: List<TutorCharacterSpec>,
): List<NamedDialogueTurn> {
    if (rawText.isBlank() || activeCharacters.isEmpty()) return emptyList()
    val tagRegex = Regex("""\[([^\]]{1,24})]\s*""")
    val matches = tagRegex.findAll(rawText).toList()
    if (matches.isEmpty()) return emptyList()

    val turns = mutableListOf<NamedDialogueTurn>()
    for (i in matches.indices) {
        val m = matches[i]
        val rawTag = m.groupValues[1].trim()
        val key = CharacterRoster.normalizeTagKey(rawTag)
        val matchedSpec = when (key) {
            "voza", "speakera", "a" -> activeCharacters.getOrNull(0)
            "vozb", "speakerb", "b" -> activeCharacters.getOrNull(1) ?: activeCharacters.getOrNull(0)
            "vozc", "speakerc", "c" -> activeCharacters.getOrNull(2) ?: activeCharacters.getOrNull(0)
            else -> activeCharacters.firstOrNull { CharacterRoster.normalizeTagKey(it.name) == key || it.id == key }
                ?: CharacterRoster.byName(rawTag)
        } ?: continue

        val start = m.range.last + 1
        val end = if (i + 1 < matches.size) matches[i + 1].range.first else rawText.length
        val spoken = rawText.substring(start, end)
            .replace(Regex("""\s+"""), " ")
            .trim()
            .trim('"', '“', '”')
        if (spoken.any { it.isLetterOrDigit() }) {
            turns.add(
                NamedDialogueTurn(
                    characterId = matchedSpec.id,
                    speakerName = matchedSpec.name,
                    text = spoken,
                ),
            )
        }
    }
    return turns
}

object SilenceBanterBank {
    private val topicSeeds = listOf(
        "reclamando de lag ou partida ruim em um jogo",
        "debatendo uma notícia bizarra ou meme do dia a dia",
        "fofocando sobre um dos outros tutores ausentes (quem sumiu, quem é chato)",
        "brigando por coisa trivial tipo café, horário ou quem tem a voz melhor",
        "zoando o clima ou o algoritmo que só manda vídeo esquisito hoje",
    )

    fun buildSilenceBanterPrompt(
        activeCharacters: List<TutorCharacterSpec>,
        recentLines: List<String>,
        userName: String,
        userGender: UserGender,
        rotationSeed: Int,
    ): String {
        val absentNames = CharacterRoster.ALL
            .filter { spec -> activeCharacters.none { it.id == spec.id } }
            .map { it.name }
        val topic = topicSeeds[rotationSeed.coerceAtLeast(0) % topicSeeds.size]
        val castLines = activeCharacters.joinToString("\n") { spec ->
            "- [${spec.name}] (${spec.personality}, ${spec.accentLabel}): ${spec.promptCue}"
        }
        val recentBlock = recentLines
            .map { it.trim().take(90) }
            .filter { it.isNotEmpty() }
            .takeLast(4)
        val userBlock = buildUserProfilePromptBlock(userName, userGender)

        return buildString {
            appendLine("CENA DE SILÊNCIO — CONVERSA ENTRE PERSONAGENS (MODO COMÉDIA/TRETA LEVE):")
            appendLine("O usuário ficou em silêncio por alguns segundos. Os personagens ativos vão bater papo entre si para ficar divertido de ouvir.")
            appendLine("ELENCO EM CENA (use SOMENTE estas tags):")
            appendLine(castLines)
            if (absentNames.isNotEmpty()) {
                appendLine("TUTORES AUSENTES (pode falar mal ou fofocar deles de forma cômica): ${absentNames.joinToString(", ")}.")
            }
            appendLine("TEMA SUGERIDO: $topic.")
            appendLine(userBlock)
            if (recentBlock.isNotEmpty()) {
                appendLine("NÃO repita piadas nem estruturas destas falas recentes: ${recentBlock.joinToString(" || ")}")
            }
            appendLine("REGRAS RÍGIDAS DE FORMATO:")
            appendLine("- Escreva de 4 a 6 falas curtas em português do Brasil.")
            appendLine("- Cada linha DEVE começar exatamente com [NOME] seguido de uma frase curta (até ~12 palavras).")
            appendLine("- Troque rápido entre os personagens ativos para dar contraste de voz e personalidade.")
            appendLine("- NÃO seja só cobrança nem xingamento ao usuário, nem só elogio falso ignorando ele. Falem de jogo, cotidiano, notícias, picuinhas entre si ou falem mal de outros tutores.")
            appendLine("- Sem asteriscos, sem emojis, sem narração fora das tags [NOME].")
        }.trimEnd()
    }

    fun pickFallbackScene(
        activeCharacters: List<TutorCharacterSpec>,
        rotationSeed: Int,
    ): List<NamedDialogueTurn> {
        val c0 = activeCharacters.getOrNull(0) ?: CharacterRoster.ALL.first()
        val c1 = activeCharacters.getOrNull(1) ?: CharacterRoster.ALL[1]
        val c2 = activeCharacters.getOrNull(2)
        val absent = CharacterRoster.ALL
            .firstOrNull { spec -> activeCharacters.none { it.id == spec.id } }
            ?.name ?: "Mira"
        val absent2 = CharacterRoster.ALL
            .lastOrNull { spec -> activeCharacters.none { it.id == spec.id } && spec.name != absent }
            ?.name ?: "Kai"

        val scripts = if (c2 != null) {
            listOf(
                listOf(
                    NamedDialogueTurn(c0.id, c0.name, "Esse jogo tá uma merda hoje, sério."),
                    NamedDialogueTurn(c1.id, c1.name, "Você que joga mal e culpa o servidor."),
                    NamedDialogueTurn(c2.id, c2.name, "Calma, o $absent sumiu de novo."),
                    NamedDialogueTurn(c1.id, c1.name, "Tomara que não volte tão cedo."),
                    NamedDialogueTurn(c0.id, c0.name, "Alguém viu a $absent2? Só aparece pra encher o saco."),
                ),
                listOf(
                    NamedDialogueTurn(c1.id, c1.name, "Viu a notícia do cara que discutiu com uma torradeira?"),
                    NamedDialogueTurn(c2.id, c2.name, "Parece a gente tentando falar com o $absent."),
                    NamedDialogueTurn(c0.id, c0.name, "Pelo menos a torradeira esquenta alguma coisa."),
                    NamedDialogueTurn(c1.id, c1.name, "Eu não aguento mais vocês dois."),
                ),
                listOf(
                    NamedDialogueTurn(c2.id, c2.name, "Vocês acham que minha voz é melhor que a do $absent?"),
                    NamedDialogueTurn(c0.id, c0.name, "Competição difícil essa, hein."),
                    NamedDialogueTurn(c1.id, c1.name, "Cala a boca, todo mundo sabe que eu carrego esse trio."),
                    NamedDialogueTurn(c0.id, c0.name, "Se iludir é de graça mesmo."),
                ),
            )
        } else {
            listOf(
                listOf(
                    NamedDialogueTurn(c0.id, c0.name, "Esse jogo tá uma porcaria hoje."),
                    NamedDialogueTurn(c1.id, c1.name, "Você que não acerta um botão direito."),
                    NamedDialogueTurn(c0.id, c0.name, "Cala a boca. O $absent sumiu de novo."),
                    NamedDialogueTurn(c1.id, c1.name, "Graças a Deus, já chega você falando na minha orelha."),
                ),
                listOf(
                    NamedDialogueTurn(c1.id, c1.name, "Alguém viu o $absent hoje?"),
                    NamedDialogueTurn(c0.id, c0.name, "Só aparece pra reclamar e somir."),
                    NamedDialogueTurn(c1.id, c1.name, "Pior que você ainda reclama mais alto."),
                    NamedDialogueTurn(c0.id, c0.name, "E você escuta tudo, otário."),
                ),
                listOf(
                    NamedDialogueTurn(c0.id, c0.name, "Meu café esfriou e eu nem tomei um gole."),
                    NamedDialogueTurn(c1.id, c1.name, "A gente literalmente é feito de fogo, resolve aí."),
                    NamedDialogueTurn(c0.id, c0.name, "Não é a mesma coisa e você sabe."),
                    NamedDialogueTurn(c1.id, c1.name, "Que drama absurdo."),
                ),
            )
        }
        return scripts[rotationSeed.coerceAtLeast(0) % scripts.size]
    }
}
