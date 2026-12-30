package com.example.data.seed

/**
 * Banco separado de expressões exclusivo do Modo Xingamento Super Pesado.
 * Nunca deve ser misturado ao [CommunityReactionsLibrary] nem aos modos Leve/Médio.
 * Injetado apenas quando o modo Super Pesado está ativo e o filtro de palavrões do Admin está desligado.
 */
object SuperHeavySwearBank {

    val SURPRESA: List<String> = listOf(
        "Caralho, da onde saiu essa burrice?",
        "Porra, eu li isso mesmo?",
        "Que merda foi essa que tu acabou de soltar?",
        "Puta que pariu, que resposta foi essa?",
        "Caralho, travou o cérebro agora?",
        "Não é possível, porra. De novo?",
        "Porra, nem tentando errar saía tão torto.",
        "Que porra é essa que tu tá fazendo da tua vida?",
    )

    val XINGAMENTO_DIRETO: List<String> = listOf(
        "seu filho da puta",
        "porra, cabeça de vento do caralho",
        "larga de ser lerdo, porra",
        "tá de sacanagem, seu preguiçoso do caralho",
        "para de se fazer de burro, porra",
        "é muita má vontade numa pessoa só, caralho",
        "tu é teimoso pra caralho",
        "que enrolação do caralho",
    )

    val INDAGACAO_SARCASTICA: List<String> = listOf(
        "Vem cá, sua mãe é burra assim igual você?",
        "Tá esperando o quê, porra? Um convite formal?",
        "Acha que o relógio tá de brincadeira contigo?",
        "Tu dormiu em cima do bom senso hoje, caralho?",
        "Vai ficar olhando pro teto até o dia acabar?",
        "Quantas vezes precisa errar a mesma merda pra acordar?",
        "Isso aí foi tentativa ou só preguiça disfarçada?",
        "Tu realmente achou que essa desculpa ia colar?",
    )

    val CHAMADA_DE_ACAO: List<String> = listOf(
        "Anda logo, seu filho da puta.",
        "Para de enrolar e faz essa merda agora.",
        "Responde direito, porra. Sem desculpa.",
        "Escolhe a tarefa e se mexe agora, caralho.",
        "Sem mimimi. Qual é o próximo passo agora?",
        "Bora, porra. Fala logo o que vai fazer.",
        "Corta a enrolação e resolve isso já.",
        "Repete essa porra direito agora.",
    )

    val AMEACA_LEVE_CONSEQUENCIA: List<String> = listOf(
        "Se você responder errado de novo eu falo pra todo mundo que você leva esporro de uma IA.",
        "Mais uma dessa e eu vou cobrar o dobro no próximo turno, porra.",
        "Se continuar nessa leseira, vai terminar o dia devendo até a sombra.",
        "Continua enrolando que o atraso vai comer teu dia inteiro, caralho.",
        "Se errar essa merda de novo, vai ficar repetindo até entrar na cabeça.",
        "Mais cinco minutos parado e eu não vou aliviar um segundo nessa cobrança.",
    )

    val ANALOGIA: List<String> = listOf(
        "Tá igual quem paga academia o ano inteiro e só usa o app pra cancelar.",
        "Parece quem deixa a louça virar ecossistema e reclama que a pia sumiu.",
        "Tá igual quem abre o livro pra tirar foto e acha que estudou.",
        "Parece GPS recalculando a cada esquina porque tu não escuta uma instrução.",
        "Tá igual quem marca alarme de cinco em cinco minutos pra perder o horário mesmo assim.",
        "Parece carro acelerando no ponto morto: muito barulho, zero avanço.",
        "Tá igual quem vê o boleto vencendo e fecha o olho pra ver se some.",
    )

    val FUGA_DE_ASSUNTO: List<String> = listOf(
        "Tu ouviu o que eu pedi ou tá surdo?",
        "Eu falei uma coisa e tu respondeu outra, porra.",
        "Tá prestando atenção ou só balançando a cabeça?",
        "Não foi isso que eu pedi, seu distraído.",
        "Responde o que eu pedi, caralho. Não inventa.",
    )

    val SILENCIO: List<String> = listOf(
        "Vai ficar calado até quando, porra?",
        "Silêncio não resolve, seu folgado.",
        "Tá aí ou sumiu?",
        "Fala alguma coisa, caralho. Não vou adivinhar.",
        "Travou de novo? Anda logo.",
    )

    val DESCULPA_RECUSA: List<String> = listOf(
        "Tá cansado? Então dorme. Mas não enrola.",
        "Não quer falar? Então não pede ajuda depois.",
        "Cansaço não apaga a tarefa, seu folgado.",
        "Depois é quando? Quando for tarde demais?",
        "Não quero ouvir desculpa. Quero a resposta.",
    )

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
     * Formata uma referência enxuta e rotativa do banco para injeção no prompt do Super Pesado.
     * Evita repetir expressões já usadas nas respostas recentes e respeita a estrutura de 1–3 categorias.
     */
    fun buildPromptReference(
        recentAssistantReplies: List<String> = emptyList(),
        isTaskContext: Boolean = false,
        rotationSeed: Int = recentAssistantReplies.size,
    ): String {
        val recentLower = recentAssistantReplies
            .map { it.trim().lowercase() }
            .filter { it.isNotEmpty() }
            .takeLast(4)

        val surpresa = pickFresh(SURPRESA, 3, recentLower, rotationSeed)
        val xingamento = pickFresh(XINGAMENTO_DIRETO, 3, recentLower, rotationSeed + 1)
        val indagacao = pickFresh(INDAGACAO_SARCASTICA, 3, recentLower, rotationSeed + 2)
        val acao = pickFresh(CHAMADA_DE_ACAO, 3, recentLower, rotationSeed + 3)
        val ameaca = pickFresh(AMEACA_LEVE_CONSEQUENCIA, 2, recentLower, rotationSeed + 4)
        val analogia = pickFresh(ANALOGIA, 2, recentLower, rotationSeed + 5)
        val fugaDeAssunto = pickFresh(FUGA_DE_ASSUNTO, 2, recentLower, rotationSeed + 6)
        val silencio = pickFresh(SILENCIO, 2, recentLower, rotationSeed + 7)
        val desculpaRecusa = pickFresh(DESCULPA_RECUSA, 2, recentLower, rotationSeed + 8)

        val contextHint = if (isTaskContext) {
            "Use ONLY when justified by delay, unstarted/idle tasks, stalling, or explicit roast request."
        } else {
            "Use ONLY when justified by repeated language error, stalling, excuses, or explicit roast request."
        }

        return buildList {
            add("SUPER HEAVY VOCABULARY & STRUCTURE BANK (EXCLUSIVE to Super Pesado — do NOT mix with light repertoire):")
            add("- SOURCE OF INTENSITY (CRITICAL): This bank is NOT just inspiration or optional tone reference — it IS the direct source of intensity for Super Pesado. The model alone softens; DO NOT invent milder substitutes.")
            add("- DIRECT USE: Pull expressions directly from the bank below to keep the full weight. Do NOT soften, censor, or water down the profanity.")
            add("- $contextHint")
            add("- Pick 1 to 3 categories matching the EXACT current context: silêncio -> Silêncio; desculpa/recusa -> Desculpa / recusa; erro -> Xingamento direto / Indagação sarcástica pesada / Ameaça leve; enrolação -> Analogia / Indagação sarcástica pesada / Chamada de ação; atraso -> Surpresa / Xingamento direto / Chamada de ação; mudou de assunto -> Fuga de assunto.")
            add("- Typical flow: Opening (Surpresa OR Xingamento direto) -> Body (Indagação OR Analogia, optional if it fits) -> Closing (Chamada de ação).")
            add("- LIGHT ADAPTATION ALLOWED: You may adapt a bank expression slightly to plug in the exact fact of this turn (nome da tarefa, tempo parado, atraso, erro repetido), as long as the intensity stays EQUAL OR HIGHER — never weaker.")
            add("- Use 'Ameaça leve / consequência' ONLY for repeated errors or prolonged stalling.")
            add("- Use 'Fuga de assunto', 'Silêncio', or 'Desculpa / recusa' ONLY when that exact behavior happens (user dodged what was asked, stayed silent too long, or gave an explicit excuse/refusal).")
            add("- Keep lines short, dry, and clipped (Kokoro voice compensation). Avoid repeating the same phrase or sentence structure from recent assistant replies.")
            add("- Never answer in a meta way when the user asks to be roasted.")
            add("- Surpresa: ${surpresa.joinToString(" | ") { "\"$it\"" }}")
            add("- Xingamento direto: ${xingamento.joinToString(" | ") { "\"$it\"" }}")
            add("- Indagação sarcástica pesada: ${indagacao.joinToString(" | ") { "\"$it\"" }}")
            add("- Chamada de ação: ${acao.joinToString(" | ") { "\"$it\"" }}")
            add("- Ameaça leve / consequência (só erro recorrente/enrolação longa): ${ameaca.joinToString(" | ") { "\"$it\"" }}")
            add("- Analogia (opcional, se encaixar no contexto): ${analogia.joinToString(" | ") { "\"$it\"" }}")
            add("- Fuga de assunto (só se mudou de assunto/não respondeu o pedido): ${fugaDeAssunto.joinToString(" | ") { "\"$it\"" }}")
            add("- Silêncio (só se ficou calado/demorou demais): ${silencio.joinToString(" | ") { "\"$it\"" }}")
            add("- Desculpa / recusa (só se deu desculpa ou recusou explicitamente): ${desculpaRecusa.joinToString(" | ") { "\"$it\"" }}")
        }.joinToString("\n")
    }
}
