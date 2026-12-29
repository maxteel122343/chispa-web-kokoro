package com.example.data.seed

/**
 * Banco separado de expressões exclusivo do Modo Duo (dois personagens: Voz A e Voz B).
 * Nunca deve ser misturado ao [CommunityReactionsLibrary] nem ao modo de um único fogo.
 * Usado para alimentar as reações ao usuário (silêncio, desculpa, erro repetido, enrolação)
 * e as conversas curtas entre os dois fogos sobre o usuário.
 */
object DuoBanterBank {

    enum class Category {
        SILENCIO,
        DESCULPA_RECUSA,
        ERRO_REPETIDO,
        ENROLACAO,
        CONVERSA_ENTRE_ELES,
    }

    val SILENCIO: List<String> = listOf(
        "Ele tá mudo de novo.",
        "Porra, morreu aí do outro lado?",
        "Tá esperando a resposta cair do céu?",
        "Silêncio de cemitério, caralho.",
        "Ô, fala alguma coisa. Travou o cérebro?",
        "Olha lá, sumiu de novo.",
    )

    val SILENCIO_CLEAN: List<String> = listOf(
        "Ele tá mudo de novo.",
        "Sumiu aí do outro lado?",
        "Tá esperando a resposta cair do céu?",
        "Silêncio de cemitério hoje.",
        "Ô, fala alguma coisa. Travou?",
        "Olha lá, congelou de novo.",
    )

    val DESCULPA_RECUSA: List<String> = listOf(
        "Mais uma desculpa. Que saco.",
        "Tá cansado? Então não me chama, porra.",
        "Não quer falar? Que preguiça do caralho.",
        "Depois é o caralho, fala agora.",
        "Lá vem o mimimi de cansaço de novo.",
        "Se não queria praticar, abriu essa merda pra quê?",
    )

    val DESCULPA_RECUSA_CLEAN: List<String> = listOf(
        "Mais uma desculpa. Que saco.",
        "Tá cansado? Então para de enrolar.",
        "Não quer falar? Que preguiça.",
        "Depois nada, fala agora.",
        "Lá vem o mimimi de cansaço de novo.",
        "Se não queria praticar, abriu pra quê?",
    )

    val ERRO_REPETIDO: List<String> = listOf(
        "Nossa, ele é burro pra caralho.",
        "De novo a mesma merda?",
        "Não entra na cabeça nem com marreta, porra.",
        "Eu falei três vezes e ele errou igual.",
        "Caralho, isso já virou piada.",
        "Errar uma vai, errar toda hora é sacanagem.",
    )

    val ERRO_REPETIDO_CLEAN: List<String> = listOf(
        "Nossa, não aprendeu nada ainda?",
        "De novo o mesmo erro?",
        "Não entra na cabeça nem com martelo.",
        "Eu falei três vezes e ele errou igual.",
        "Isso já tá virando piada.",
        "Errar uma vai, errar toda hora não dá.",
    )

    val ENROLACAO: List<String> = listOf(
        "Para de enrolar, porra.",
        "Tá dando volta pra não falar a frase.",
        "Olha essa enrolação do caralho.",
        "Responde direto, sem novela.",
        "Mais cinco segundos enrolando e eu desisto.",
        "Vai ficar fugindo até quando?",
    )

    val ENROLACAO_CLEAN: List<String> = listOf(
        "Para de enrolar logo.",
        "Tá dando volta pra não falar a frase.",
        "Olha essa enrolação toda.",
        "Responde direto, sem novela.",
        "Mais cinco segundos enrolando e eu desisto.",
        "Vai ficar fugindo até quando?",
    )

    val CONVERSA_ENTRE_ELES: List<String> = listOf(
        "O que a gente vai fazer com esse cara?",
        "Não sei, porra. Você que me colocou nessa merda.",
        "Eu não tô aguentando mais.",
        "Joga água em mim, me tira daqui.",
        "A culpa é sua de ainda ter paciência.",
        "Eu já teria ido embora faz tempo.",
        "Tu viu a cara dele tentando disfarçar?",
        "Vi, porra. Quase desliguei sozinho.",
        "Me paga hora extra pra aturar isso.",
        "Nossa, ele tá pior que ontem.",
    )

    val CONVERSA_ENTRE_ELES_CLEAN: List<String> = listOf(
        "O que a gente vai fazer com esse cara?",
        "Não sei. Você que me colocou nessa.",
        "Eu não tô aguentando mais.",
        "Joga água em mim, me tira daqui.",
        "A culpa é sua de ainda ter paciência.",
        "Eu já teria ido embora faz tempo.",
        "Tu viu a cara dele tentando disfarçar?",
        "Vi. Quase apaguei sozinho.",
        "Me paga hora extra pra aturar isso.",
        "Nossa, ele tá pior que ontem.",
    )

    private val EXCUSE_PATTERNS = listOf(
        "não quero", "nao quero", "to cansad", "tô cansad", "estou cansad",
        "cansado", "cansada", "depois", "amanhã", "amanha", "preguiça", "preguica",
        "agora não", "agora nao", "não consigo", "nao consigo", "desisto", "tá difícil",
        "ta dificil", "sem paciência", "sem paciencia", "chato", "sono", "esquece",
    )

    private val STALLING_PATTERNS = listOf(
        "não sei", "nao sei", "sei lá", "sei la", "hmm", "uhm", "espera", "calma",
        "tipo assim", "deixa eu ver", "deixa eu pensar", "ah", "é...", "então...",
        "talvez", "mais ou menos", "pode ser",
    )

    fun detectCategories(
        userText: String,
        isNudge: Boolean,
        consecutiveMistakes: Int,
        repeatAttemptCount: Int,
    ): Set<Category> {
        val norm = userText.trim().lowercase()
        return buildSet {
            add(Category.CONVERSA_ENTRE_ELES)
            if (isNudge || norm.isEmpty()) {
                add(Category.SILENCIO)
            }
            if (norm.isNotEmpty() && EXCUSE_PATTERNS.any { it in norm }) {
                add(Category.DESCULPA_RECUSA)
            }
            if (consecutiveMistakes >= 1 || repeatAttemptCount >= 1) {
                add(Category.ERRO_REPETIDO)
            }
            if (norm.isNotEmpty() && (STALLING_PATTERNS.any { it in norm } || norm.split(Regex("\\s+")).size <= 2)) {
                add(Category.ENROLACAO)
            }
        }
    }

    private fun pickFresh(
        items: List<String>,
        count: Int,
        recentLower: List<String>,
        seedOffset: Int,
    ): List<String> {
        val fresh = items.filter { item ->
            val key = item.lowercase().take(18)
            recentLower.none { key in it }
        }
        val pool = if (fresh.size >= count) fresh else (fresh + items).distinct()
        if (pool.isEmpty()) return emptyList()
        val start = ((seedOffset % pool.size) + pool.size) % pool.size
        return List(count.coerceAtMost(pool.size)) { idx ->
            pool[(start + idx) % pool.size]
        }
    }

    /**
     * Monta uma referência enxuta do Banco Duo para o prompt do LLM,
     * priorizando as categorias compatíveis com o comportamento atual do usuário
     * e sempre incluindo falas de conversa direta entre os dois fogos.
     */
    fun buildPromptReference(
        recentAssistantReplies: List<String> = emptyList(),
        userText: String = "",
        isNudge: Boolean = false,
        consecutiveMistakes: Int = 0,
        repeatAttemptCount: Int = 0,
        blockProfanity: Boolean = false,
        rotationSeed: Int = recentAssistantReplies.size,
    ): String {
        val recentLower = recentAssistantReplies
            .map { it.trim().lowercase() }
            .filter { it.isNotEmpty() }
            .takeLast(4)
        val categories = detectCategories(userText, isNudge, consecutiveMistakes, repeatAttemptCount)

        val silenceBank = if (blockProfanity) SILENCIO_CLEAN else SILENCIO
        val excuseBank = if (blockProfanity) DESCULPA_RECUSA_CLEAN else DESCULPA_RECUSA
        val errorBank = if (blockProfanity) ERRO_REPETIDO_CLEAN else ERRO_REPETIDO
        val stallBank = if (blockProfanity) ENROLACAO_CLEAN else ENROLACAO
        val mutualBank = if (blockProfanity) CONVERSA_ENTRE_ELES_CLEAN else CONVERSA_ENTRE_ELES

        return buildList {
            add("BANCO DUO (EXCLUSIVO DO MODO DUO — use para alimentar falas curtas entre Voz A e Voz B):")
            add("- Misture ou adapte livremente estas falas ao contexto real, sem repetir a mesma frase em seguida.")
            if (Category.SILENCIO in categories) {
                val picks = pickFresh(silenceBank, 2, recentLower, rotationSeed)
                add("- Silêncio do usuário: ${picks.joinToString(" | ") { "\"$it\"" }}")
            }
            if (Category.DESCULPA_RECUSA in categories) {
                val picks = pickFresh(excuseBank, 2, recentLower, rotationSeed + 1)
                add("- Desculpa / recusa: ${picks.joinToString(" | ") { "\"$it\"" }}")
            }
            if (Category.ERRO_REPETIDO in categories) {
                val picks = pickFresh(errorBank, 2, recentLower, rotationSeed + 2)
                add("- Erro repetido / burrice: ${picks.joinToString(" | ") { "\"$it\"" }}")
            }
            if (Category.ENROLACAO in categories) {
                val picks = pickFresh(stallBank, 2, recentLower, rotationSeed + 3)
                add("- Enrolação: ${picks.joinToString(" | ") { "\"$it\"" }}")
            }
            val mutualPicks = pickFresh(mutualBank, 3, recentLower, rotationSeed + 4)
            add("- Comentário entre os dois sobre o usuário (falando um com o outro): ${mutualPicks.joinToString(" | ") { "\"$it\"" }}")
        }.joinToString("\n")
    }

    /**
     * Retorna um par curto [VOZ_A, VOZ_B] local do Banco Duo para reações rápidas/fallback.
     */
    fun pickQuickBanterPair(
        category: Category,
        blockProfanity: Boolean = false,
        seed: Int = 0,
    ): Pair<String, String> {
        val mutual = if (blockProfanity) CONVERSA_ENTRE_ELES_CLEAN else CONVERSA_ENTRE_ELES
        val opener = when (category) {
            Category.SILENCIO -> if (blockProfanity) SILENCIO_CLEAN else SILENCIO
            Category.DESCULPA_RECUSA -> if (blockProfanity) DESCULPA_RECUSA_CLEAN else DESCULPA_RECUSA
            Category.ERRO_REPETIDO -> if (blockProfanity) ERRO_REPETIDO_CLEAN else ERRO_REPETIDO
            Category.ENROLACAO -> if (blockProfanity) ENROLACAO_CLEAN else ENROLACAO
            Category.CONVERSA_ENTRE_ELES -> mutual
        }
        val a = opener[((seed % opener.size) + opener.size) % opener.size]
        val b = mutual[(((seed + 1) % mutual.size) + mutual.size) % mutual.size]
        return a to b
    }

    /**
     * Roteiro curto de 4 falas alternadas (A -> B -> A -> B) em tom cômico-agressivo
     * para quando o usuário fica em silêncio no Modo Duo (fallback rápido / offline).
     */
    fun pickSilenceBanterScript(
        blockProfanity: Boolean = false,
        seed: Int = 0,
    ): List<Pair<Boolean, String>> {
        val scriptsRaw = listOf(
            listOf(
                false to "Ele tá mudo de novo. Morreu na cadeira?",
                true to "Não sei, porra. Você que me colocou nessa merda!",
                false to "Joga água em mim e me tira daqui!",
                true to "A culpa é sua de ainda ter paciência com essa estátua.",
            ),
            listOf(
                false to "Silêncio de cemitério, caralho. Vai falar não?",
                true to "Deve tá esperando a frase cair do céu, que preguiça.",
                false to "Me paga hora extra pra aturar esse mudo!",
                true to "Eu já teria apagado faz tempo, sua chata.",
            ),
            listOf(
                false to "Ô, o cara travou o cérebro de vez!",
                true to "Nossa, ele tá pior que ontem. Não aguenta duas palavras.",
                false to "O que a gente vai fazer com esse cara?",
                true to "Chuta o microfone que eu quero ir embora.",
            ),
        )
        val scriptsClean = listOf(
            listOf(
                false to "Ele tá mudo de novo. Congelou na cadeira?",
                true to "Não sei. Você que me colocou nessa!",
                false to "Joga água em mim e me tira daqui!",
                true to "A culpa é sua de ainda ter paciência com essa estátua.",
            ),
            listOf(
                false to "Silêncio de cemitério hoje. Vai falar não?",
                true to "Deve tá esperando a frase cair do céu, que preguiça.",
                false to "Me paga hora extra pra aturar esse silêncio!",
                true to "Eu já teria apagado faz tempo.",
            ),
            listOf(
                false to "Ô, o cara travou de vez!",
                true to "Nossa, ele tá pior que ontem. Não solta uma palavra.",
                false to "O que a gente vai fazer com esse cara?",
                true to "Chacoalha o microfone que eu quero ir embora.",
            ),
        )
        val pool = if (blockProfanity) scriptsClean else scriptsRaw
        return pool[((seed % pool.size) + pool.size) % pool.size]
    }
}
