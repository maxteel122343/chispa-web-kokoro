package com.example.data.model

import java.util.Locale

enum class UserGender(
    val label: String,
    val shortLabel: String,
    val promptHint: String
) {
    AUTO(
        label = "Automático (pelo nome)",
        shortLabel = "Auto",
        promptHint = "auto"
    ),
    FEMININO(
        label = "Feminino",
        shortLabel = "Fem.",
        promptHint = "feminino"
    ),
    MASCULINO(
        label = "Masculino",
        shortLabel = "Masc.",
        promptHint = "masculino"
    ),
    NEUTRO(
        label = "Neutro",
        shortLabel = "Neutro",
        promptHint = "neutro"
    );

    companion object {
        fun fromName(raw: String?): UserGender {
            return entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: AUTO
        }
    }
}

private val KNOWN_MALE_NAMES_ENDING_IN_A = setOf(
    "luca", "lucas", "joshua", "nikita", "sasha", "andrea", "davi", "noah",
    "elijah", "ezra", "mika", "akira", "mustafa", "borja", "gama", "ibra",
    "costa", "garcia", "souza", "silva", "lima", "moura"
)

private val KNOWN_FEMALE_NAMES_NOT_ENDING_IN_A = setOf(
    "beatriz", "raquel", "isabel", "esther", "ester", "ruth", "rute", "miriam",
    "iris", "alice", "clarice", "denise", "luise", "louise", "simone", "michele",
    "nicole", "camile", "ariel", "carol", "helen", "ellen", "karen", "lilian",
    "vivian", "ingrid", "astrid", "yasmin", "jasmin", "salome", "naomi", "chloe",
    "zoe", "ines", "inês", "thais", "thaís", "lais", "laís", "marilis", "daniele",
    "gabriele", "emanuele", "rafele", "suzane", "aline", "caroline", "jacqueline",
    "jaqueline", "stephanie", "tiffany", "emily", "kelly", "mary", "sarah", "hannah"
)

/**
 * Resolves grammatical gender agreement for Portuguese roasting/praise adjectives.
 * Avoids defaulting blindly to masculine when the user name or preference indicates feminine.
 */
fun resolveAdjectiveAgreement(userName: String, gender: UserGender): UserGender {
    if (gender != UserGender.AUTO) return gender
    val firstToken = userName.trim()
        .split(Regex("\\s+"))
        .firstOrNull()
        .orEmpty()
        .lowercase(Locale.ROOT)
        .filter { it.isLetter() }
    if (firstToken.isEmpty()) return UserGender.NEUTRO
    if (firstToken in KNOWN_FEMALE_NAMES_NOT_ENDING_IN_A) return UserGender.FEMININO
    if (firstToken in KNOWN_MALE_NAMES_ENDING_IN_A) return UserGender.MASCULINO
    return when {
        firstToken.endsWith("a") || firstToken.endsWith("ã") -> UserGender.FEMININO
        firstToken.endsWith("o") || firstToken.endsWith("os") || firstToken.endsWith("or") -> UserGender.MASCULINO
        else -> UserGender.NEUTRO
    }
}

fun buildUserProfilePromptBlock(userName: String, userGender: UserGender): String {
    val cleanName = userName.trim()
    val resolved = resolveAdjectiveAgreement(cleanName, userGender)
    val agreementRule = when (resolved) {
        UserGender.FEMININO ->
            "CONCORDÂNCIA OBRIGATÓRIA NO FEMININO (ex.: 'preguiçosa', 'lerda', 'atenta', 'esperta', 'burra', 'certinha', 'minha querida', 'ela'). NUNCA use adjetivos no masculino para o usuário."
        UserGender.MASCULINO ->
            "CONCORDÂNCIA NO MASCULINO (ex.: 'preguiçoso', 'lerdo', 'atento', 'esperto', 'burro', 'certinho', 'ele')."
        UserGender.NEUTRO, UserGender.AUTO ->
            "CONCORDÂNCIA NEUTRA OU DIRETA sem assumir gênero (ex.: 'você', 'que lerdeza', 'mandou bem demais', 'que vacilo', 'foco total', evitando 'idioto/idiota' ou 'ele/ela' sem confirmação)."
    }
    val nameRule = if (cleanName.isNotBlank()) {
        "NOME DO USUÁRIO: \"$cleanName\". OBRIGATÓRIO falar diretamente com $cleanName: ao acertar use \"Parabéns, $cleanName.\" ou \"Você está se saindo bem, $cleanName.\"; ao xingar ou cobrar atenção use o nome \"$cleanName\" direto na bronca. NUNCA dê elogio genérico sem falar com o usuário e não fique só conversando entre as IAs."
    } else {
        "NOME DO USUÁRIO: não informado. Fale direto com 'você' ao elogiar (\"Parabéns!\", \"Você está se saindo bem.\") e ao cobrar atenção."
    }
    return buildString {
        appendLine("PERFIL DO USUÁRIO:")
        appendLine("- $nameRule")
        appendLine("- $agreementRule")
    }.trimEnd()
}

enum class FlameShopItemId(val storageKey: String) {
    WOOD("WOOD"),
    CHARCOAL("CHARCOAL"),
    PEPPER_EMBER("PEPPER_EMBER"),
    RESIN_OIL("RESIN_OIL"),
    SUPER_COAL("SUPER_COAL");

    companion object {
        fun fromKey(key: String?): FlameShopItemId {
            return entries.firstOrNull { it.storageKey.equals(key, ignoreCase = true) } ?: WOOD
        }
    }
}

data class FlameShopItem(
    val id: FlameShopItemId,
    val name: String,
    val shortLabel: String,
    val description: String,
    val xpCost: Int,
    val burnDurationBonusPercent: Int,
    val flameScaleBonus: Float,
    val feedBonus: Float,
    val unlocksSkyDrop: FuelDropKind? = null
)

object FlameShopCatalog {
    val items: List<FlameShopItem> = listOf(
        FlameShopItem(
            id = FlameShopItemId.WOOD,
            name = "Lenha comum",
            shortLabel = "Lenha",
            description = "Madeira básica de graça para manter a brasa acesa.",
            xpCost = 0,
            burnDurationBonusPercent = 0,
            flameScaleBonus = 0.0f,
            feedBonus = 0.24f,
            unlocksSkyDrop = null
        ),
        FlameShopItem(
            id = FlameShopItemId.CHARCOAL,
            name = "Carvão",
            shortLabel = "Carvão",
            description = "Substitui a lenha do canto. Queima +25% mais devagar e cai carvão do céu.",
            xpCost = 60,
            burnDurationBonusPercent = 25,
            flameScaleBonus = 0.07f,
            feedBonus = 0.32f,
            unlocksSkyDrop = FuelDropKind.CHARCOAL
        ),
        FlameShopItem(
            id = FlameShopItemId.PEPPER_EMBER,
            name = "Pimenta em brasa",
            shortLabel = "Pimenta",
            description = "Deixa a chama mais nervosa e maior (+35% duração).",
            xpCost = 120,
            burnDurationBonusPercent = 35,
            flameScaleBonus = 0.12f,
            feedBonus = 0.36f,
            unlocksSkyDrop = null
        ),
        FlameShopItem(
            id = FlameShopItemId.RESIN_OIL,
            name = "Óleo de resina",
            shortLabel = "Resina",
            description = "Aumenta bastante a duração (+45%) e libera gotas de resina caindo do céu.",
            xpCost = 200,
            burnDurationBonusPercent = 45,
            flameScaleBonus = 0.15f,
            feedBonus = 0.42f,
            unlocksSkyDrop = FuelDropKind.RESIN_OIL
        ),
        FlameShopItem(
            id = FlameShopItemId.SUPER_COAL,
            name = "Carvão vulcânico",
            shortLabel = "Vulcânico",
            description = "Fogo gigante (+60% duração) e libera carvão vulcânico caindo do céu.",
            xpCost = 320,
            burnDurationBonusPercent = 60,
            flameScaleBonus = 0.20f,
            feedBonus = 0.50f,
            unlocksSkyDrop = FuelDropKind.SUPER_COAL
        )
    )

    fun byId(id: String?): FlameShopItem {
        val parsed = FlameShopItemId.fromKey(id)
        return items.firstOrNull { it.id == parsed } ?: items.first()
    }

    fun unlockedSkyDrops(ownedItemIds: Set<String>): List<FuelDropKind> {
        return items
            .filter { it.id.storageKey in ownedItemIds && it.unlocksSkyDrop != null }
            .mapNotNull { it.unlocksSkyDrop }
    }
}

/**
 * Multiplier applied to fuel decay per tick (< 1.0 means fire bar lasts longer).
 * Both the equipped item and accumulated XP gently slow down decay.
 */
fun burnDecayMultiplier(
    xpBalance: Int,
    ownedItems: Set<String>,
    equippedItemId: String
): Float {
    val equipped = FlameShopCatalog.byId(equippedItemId)
    val itemFactor = 1f / (1f + equipped.burnDurationBonusPercent / 100f)
    val xpBonus = (xpBalance.coerceAtLeast(0) / 100f * 0.04f).coerceAtMost(0.20f)
    val collectionBonus = ((ownedItems.size - 1).coerceAtLeast(0) * 0.02f).coerceAtMost(0.08f)
    return (itemFactor * (1f - xpBonus - collectionBonus)).coerceIn(0.45f, 1.0f)
}

/**
 * Visual scale bonus for the flame based on equipped item and spendable XP.
 */
fun flameSizeBonusMultiplier(
    xpBalance: Int,
    equippedItemId: String
): Float {
    val equipped = FlameShopCatalog.byId(equippedItemId)
    val xpBoost = (xpBalance.coerceAtLeast(0) / 400f * 0.06f).coerceAtMost(0.08f)
    return (1f + equipped.flameScaleBonus + xpBoost).coerceIn(1.0f, 1.28f)
}

data class CefrPhrasePlanItem(
    val level: CefrLevel,
    val english: String,
    val hintPt: String
)

object CefrPhrasePlan {
    private val bankByLevel: Map<CefrLevel, List<CefrPhrasePlanItem>> = mapOf(
        CefrLevel.A1 to listOf(
            CefrPhrasePlanItem(CefrLevel.A1, "I need water now.", "Eu preciso de água agora."),
            CefrPhrasePlanItem(CefrLevel.A1, "I am ready today.", "Estou pronto(a) hoje."),
            CefrPhrasePlanItem(CefrLevel.A1, "Please speak slowly.", "Por favor, fale devagar."),
            CefrPhrasePlanItem(CefrLevel.A1, "I like coffee in the morning.", "Eu gosto de café de manhã."),
            CefrPhrasePlanItem(CefrLevel.A1, "Where is the bathroom?", "Onde fica o banheiro?"),
            CefrPhrasePlanItem(CefrLevel.A1, "Can you help me please?", "Pode me ajudar, por favor?"),
            CefrPhrasePlanItem(CefrLevel.A1, "I work from home.", "Eu trabalho de casa."),
            CefrPhrasePlanItem(CefrLevel.A1, "I want to learn English.", "Eu quero aprender inglês."),
            CefrPhrasePlanItem(CefrLevel.A1, "This is my favorite song.", "Essa é minha música favorita."),
            CefrPhrasePlanItem(CefrLevel.A1, "See you tomorrow morning.", "Vejo você amanhã de manhã.")
        ),
        CefrLevel.A2 to listOf(
            CefrPhrasePlanItem(CefrLevel.A2, "I went to the store yesterday.", "Eu fui à loja ontem."),
            CefrPhrasePlanItem(CefrLevel.A2, "Could you repeat that sentence?", "Você poderia repetir essa frase?"),
            CefrPhrasePlanItem(CefrLevel.A2, "I usually wake up at seven.", "Eu costumo acordar às sete."),
            CefrPhrasePlanItem(CefrLevel.A2, "I am looking for my keys.", "Estou procurando minhas chaves."),
            CefrPhrasePlanItem(CefrLevel.A2, "We had dinner together last night.", "Nós jantamos juntos ontem à noite."),
            CefrPhrasePlanItem(CefrLevel.A2, "It is going to rain soon.", "Vai chover logo."),
            CefrPhrasePlanItem(CefrLevel.A2, "I finished my homework early.", "Terminei minha tarefa cedo."),
            CefrPhrasePlanItem(CefrLevel.A2, "Do you have time right now?", "Você tem tempo agora?")
        ),
        CefrLevel.B1 to listOf(
            CefrPhrasePlanItem(CefrLevel.B1, "I have been studying every day this week.", "Tenho estudado todo dia nesta semana."),
            CefrPhrasePlanItem(CefrLevel.B1, "If I practice more, I will speak better.", "Se eu praticar mais, vou falar melhor."),
            CefrPhrasePlanItem(CefrLevel.B1, "I need to focus before the meeting starts.", "Preciso focar antes da reunião começar."),
            CefrPhrasePlanItem(CefrLevel.B1, "Could you explain what that word means?", "Você pode explicar o que essa palavra significa?"),
            CefrPhrasePlanItem(CefrLevel.B1, "I used to forget new words very quickly.", "Eu costumava esquecer palavras novas muito rápido."),
            CefrPhrasePlanItem(CefrLevel.B1, "She told me to call her back later.", "Ela me disse para ligar de volta mais tarde."),
            CefrPhrasePlanItem(CefrLevel.B1, "Even though I am tired, I will finish.", "Mesmo cansado(a), vou terminar.")
        ),
        CefrLevel.B2 to listOf(
            CefrPhrasePlanItem(CefrLevel.B2, "I would have arrived earlier if traffic had been lighter.", "Eu teria chegado mais cedo se o trânsito estivesse mais leve."),
            CefrPhrasePlanItem(CefrLevel.B2, "Making consistent progress matters more than being perfect.", "Fazer progresso constante importa mais do que ser perfeito."),
            CefrPhrasePlanItem(CefrLevel.B2, "I was supposed to send the report before noon.", "Eu deveria ter enviado o relatório antes do meio-dia."),
            CefrPhrasePlanItem(CefrLevel.B2, "The more I listen carefully, the easier it becomes.", "Quanto mais eu escuto com atenção, mais fácil fica."),
            CefrPhrasePlanItem(CefrLevel.B2, "She managed to solve the issue without any help.", "Ela conseguiu resolver o problema sem nenhuma ajuda.")
        ),
        CefrLevel.C1 to listOf(
            CefrPhrasePlanItem(CefrLevel.C1, "Had I known about the delay, I would have rescheduled everything.", "Se eu soubesse do atraso, teria reagendado tudo."),
            CefrPhrasePlanItem(CefrLevel.C1, "Rather than avoiding difficult structures, I try to embrace them.", "Em vez de evitar estruturas difíceis, tento encará-las."),
            CefrPhrasePlanItem(CefrLevel.C1, "His argument was compelling, though it overlooked a few nuances.", "O argumento dele era convincente, embora ignorasse algumas nuances."),
            CefrPhrasePlanItem(CefrLevel.C1, "It is high time we streamlined this entire workflow.", "Já passou da hora de simplificarmos todo esse fluxo.")
        ),
        CefrLevel.C2 to listOf(
            CefrPhrasePlanItem(CefrLevel.C2, "Notwithstanding the initial setbacks, the initiative yielded remarkable results.", "Apesar dos contratempos iniciais, a iniciativa gerou resultados notáveis."),
            CefrPhrasePlanItem(CefrLevel.C2, "She articulated a nuanced critique without undermining the team's morale.", "Ela articulou uma crítica sutil sem abalar a moral da equipe."),
            CefrPhrasePlanItem(CefrLevel.C2, "Scarcely had the briefing concluded when fresh revisions emerged.", "Mal havia terminado a reunião quando surgiram novas revisões.")
        )
    )

    fun phrasesFor(level: CefrLevel): List<CefrPhrasePlanItem> = bankByLevel[level].orEmpty()

    fun nextPlannedPhrase(level: CefrLevel, masteredPhrases: Set<String>): CefrPhrasePlanItem {
        val list = phrasesFor(level)
        if (list.isEmpty()) return CefrPhrasePlanItem(level, "I am ready today.", "Estou pronto(a) hoje.")
        val normalizedMastered = masteredPhrases.map { normalizePhraseKey(it) }.toSet()
        return list.firstOrNull { normalizePhraseKey(it.english) !in normalizedMastered } ?: list.first()
    }

    fun normalizePhraseKey(text: String): String {
        return text.trim().lowercase(Locale.ROOT).replace(Regex("[^a-z0-9 ]"), "").replace(Regex("\\s+"), " ")
    }

    fun maxWordsForLevel(level: CefrLevel): Int = when (level) {
        CefrLevel.A1 -> 6
        CefrLevel.A2 -> 8
        CefrLevel.B1 -> 11
        CefrLevel.B2 -> 14
        CefrLevel.C1 -> 17
        CefrLevel.C2 -> 20
    }

    fun levelDescription(level: CefrLevel): String = when (level) {
        CefrLevel.A1 -> "A1 (iniciante absoluto): frases curtas (3-6 palavras), presente simples, vocabulário cotidiano básico. PROIBIDO tempos perfeitos, condicionais ou vocabulário intermediário."
        CefrLevel.A2 -> "A2 (básico): frases curtas/médias (4-8 palavras), passado simples, futuro simples (going to), rotina e compras. PROIBIDO subjuntivo ou estruturas B2+."
        CefrLevel.B1 -> "B1 (intermediário): frases claras (6-11 palavras), present perfect simples, condicionais tipo 1, conectores comuns."
        CefrLevel.B2 -> "B2 (intermediário superior): frases naturais (8-14 palavras), condicionais 2/3, voz passiva e nuances moderadas."
        CefrLevel.C1 -> "C1 (avançado): frases sofisticadas, inversões leves e vocabulário preciso."
        CefrLevel.C2 -> "C2 (proficiente): frases idiomáticas complexas e registro natural de alto nível."
    }
}

private val STOP_WORDS = setOf(
    "i", "a", "an", "the", "to", "of", "in", "on", "at", "is", "am", "are", "be",
    "it", "my", "me", "we", "you", "do", "so", "or", "and", "but", "for", "with"
)

/**
 * Picks a single meaningful word from a target phrase for word-by-word scaffolding
 * when the user struggles to repeat the full sentence.
 */
fun extractScaffoldingWord(fullPhrase: String, attemptIndex: Int = 0): String {
    val tokens = fullPhrase
        .split(Regex("\\s+"))
        .map { it.trim { ch -> !ch.isLetter() && ch != '\'' } }
        .filter { it.isNotBlank() }
    if (tokens.isEmpty()) return ""
    val contentWords = tokens.filter { it.lowercase(Locale.ROOT) !in STOP_WORDS && it.length >= 3 }
    val pool = if (contentWords.isNotEmpty()) contentWords else tokens
    return pool[attemptIndex.coerceAtLeast(0) % pool.size]
}

const val CEFR_ADVANCE_STREAK_REQUIRED = 6

/**
 * Advances CEFR level only when the user achieves a sustained streak of clean wins.
 */
fun shouldAdvanceCefrLevel(consecutiveWins: Int, currentLevel: CefrLevel): CefrLevel? {
    if (consecutiveWins < CEFR_ADVANCE_STREAK_REQUIRED) return null
    return when (currentLevel) {
        CefrLevel.A1 -> CefrLevel.A2
        CefrLevel.A2 -> CefrLevel.B1
        CefrLevel.B1 -> CefrLevel.B2
        CefrLevel.B2 -> CefrLevel.C1
        CefrLevel.C1 -> CefrLevel.C2
        CefrLevel.C2 -> null
    }
}
