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
        CONVERSA_TRIVIAL,
        FALAR_MAL_DE_OUTRA_IA,
        ELOGIO_USUARIO,
        XINGAMENTO_USUARIO,
        XINGAMENTO_ENTRE_ELES,
    }

    val SILENCIO: List<String> = listOf(
        "Ele tá mudo de novo.",
        "Porra, morreu aí do outro lado?",
        "Tá esperando a resposta cair do céu?",
        "Silêncio de cemitério, caralho.",
        "Ô, fala alguma coisa. Travou o cérebro?",
        "Olha lá, sumiu de novo.",
        "Vai ficar calado até quando?",
        "Silêncio não é resposta, porra.",
        "Tá aí ou evaporou?",
        "Fala, caralho. Não vou adivinhar.",
        "Congelou de vez?",
        "Mais um minuto mudo e eu desisto.",
        "Ô, o microfone tá ligado ou é decoração?",
        "Sumiu no meio da frase.",
        "Tá pensando ou só parou?",
    )

    val SILENCIO_CLEAN: List<String> = listOf(
        "Ele tá mudo de novo.",
        "Sumiu aí do outro lado?",
        "Tá esperando a resposta cair do céu?",
        "Silêncio de cemitério hoje.",
        "Ô, fala alguma coisa. Travou?",
        "Olha lá, congelou de novo.",
        "Vai ficar calado até quando?",
        "Silêncio não é resposta.",
        "Tá aí ou evaporou?",
        "Fala alguma coisa. Não vou adivinhar.",
        "Congelou de vez?",
        "Mais um minuto mudo e eu desisto.",
        "O microfone tá ligado ou é decoração?",
        "Sumiu no meio da frase.",
        "Tá pensando ou só parou?",
    )

    val DESCULPA_RECUSA: List<String> = listOf(
        "Mais uma desculpa. Que saco.",
        "Tá cansado? Então não me chama, porra.",
        "Não quer falar? Que preguiça do caralho.",
        "Depois é o caralho, fala agora.",
        "Lá vem o mimimi de cansaço de novo.",
        "Se não queria praticar, abriu essa merda pra quê?",
        "Cansaço não apaga a tarefa.",
        "Não quero ouvir desculpa. Quero a frase.",
        "Depois é quando? Quando for tarde?",
        "Tá cansado de quê? De não fazer nada?",
        "Mais uma dessa e eu corto.",
        "Desculpa não conta como resposta.",
        "Para de enrolar com história.",
        "Se não quer, fala que não quer e pronto.",
    )

    val DESCULPA_RECUSA_CLEAN: List<String> = listOf(
        "Mais uma desculpa. Que saco.",
        "Tá cansado? Então para de enrolar.",
        "Não quer falar? Que preguiça.",
        "Depois nada, fala agora.",
        "Lá vem o mimimi de cansaço de novo.",
        "Se não queria praticar, abriu pra quê?",
        "Cansaço não apaga a tarefa.",
        "Não quero ouvir desculpa. Quero a frase.",
        "Depois é quando?",
        "Tá cansado de quê?",
        "Mais uma dessa e eu corto.",
        "Desculpa não conta como resposta.",
        "Para de enrolar com história.",
        "Se não quer, fala que não quer e pronto.",
    )

    val ERRO_REPETIDO: List<String> = listOf(
        "Nossa, ele é burro pra caralho.",
        "De novo a mesma merda?",
        "Não entra na cabeça nem com marreta, porra.",
        "Eu falei três vezes e ele errou igual.",
        "Caralho, isso já virou piada.",
        "Errar uma vai, errar toda hora é sacanagem.",
        "De novo esse erro? Sério?",
        "Não aprende nem por osmose.",
        "Quantas vezes precisa ouvir a mesma coisa?",
        "Tá de propósito ou é dom?",
        "Mesmo erro, mesma cara de paisagem.",
        "Já cansei de repetir isso.",
        "Erro de novo e eu mudo de assunto.",
    )

    val ERRO_REPETIDO_CLEAN: List<String> = listOf(
        "Nossa, não aprendeu nada ainda?",
        "De novo o mesmo erro?",
        "Não entra na cabeça nem com martelo.",
        "Eu falei três vezes e ele errou igual.",
        "Isso já tá virando piada.",
        "Errar uma vai, errar toda hora não dá.",
        "De novo esse erro? Sério?",
        "Não aprende.",
        "Quantas vezes precisa ouvir a mesma coisa?",
        "Tá de propósito?",
        "Mesmo erro de novo.",
        "Já cansei de repetir isso.",
        "Erro de novo e eu mudo de assunto.",
    )

    val ENROLACAO: List<String> = listOf(
        "Para de enrolar, porra.",
        "Tá dando volta pra não falar a frase.",
        "Olha essa enrolação do caralho.",
        "Responde direto, sem novela.",
        "Mais cinco segundos enrolando e eu desisto.",
        "Vai ficar fugindo até quando?",
        "Chega de rodeio.",
        "Fala logo, caralho.",
        "Tá enrolando de propósito.",
        "Para de história e fala a palavra.",
        "Enrolação não vai te salvar.",
        "Anda logo, seu folgado.",
    )

    val ENROLACAO_CLEAN: List<String> = listOf(
        "Para de enrolar logo.",
        "Tá dando volta pra não falar a frase.",
        "Olha essa enrolação toda.",
        "Responde direto, sem novela.",
        "Mais cinco segundos enrolando e eu desisto.",
        "Vai ficar fugindo até quando?",
        "Chega de rodeio.",
        "Fala logo.",
        "Tá enrolando de propósito.",
        "Para de história e fala a palavra.",
        "Enrolação não vai te salvar.",
        "Anda logo.",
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
        "Você que começou a cobrar, agora aguenta.",
        "Não empurra pra mim.",
        "Calma, deixa ele tentar.",
        "Tentar o quê? Ele não tá nem aí.",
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
        "Você que começou a cobrar, agora aguenta.",
        "Não empurra pra mim.",
        "Calma, deixa ele tentar.",
        "Tentar o quê? Ele não tá nem aí.",
    )

    val CONVERSA_TRIVIAL: List<String> = listOf(
        "Esse jogo tá uma merda hoje.",
        "Você que joga mal.",
        "Alguém viu o Kai? Sumiu de novo.",
        "A Mira só aparece pra encher o saco.",
        "Tô com fome. Alguém pede alguma coisa?",
        "Que dia longo, hein.",
        "O Rex reclamou de novo. Surpresa zero.",
        "Vou desligar daqui a pouco.",
        "Esse app trava toda hora.",
        "Alguém mais tá de saco cheio?",
        "Bora mudar de assunto.",
        "Tá chovendo aí ou é só aqui?",
        "Eu vi uma notícia absurda hoje.",
        "Não conta, vai ser chato.",
        "Você que é chato.",
    )

    val FALAR_MAL_DE_OUTRA_IA: List<String> = listOf(
        "A Luna se acha demais.",
        "O Kai some quando precisa.",
        "O Rex só sabe reclamar.",
        "A Mira fala demais e ajuda pouco.",
        "O Dante é grosso à toa.",
        "A Nix fica calada e depois critica.",
        "Esse aí não aguenta pressão.",
        "Fala mal da gente e some.",
        "Só aparece pra dar pitaco.",
        "Não confio nesse aí.",
        "Deixa ele quieto.",
        "Mais um que se acha tutor.",
    )

    val ELOGIO_USUARIO: List<String> = listOf(
        "Essa saiu limpa.",
        "Até que enfim.",
        "Melhorou, hein.",
        "Agora sim.",
        "Falou direito dessa vez.",
        "Não errou. Milagre.",
        "Boa. Continua assim.",
        "Essa ficou decente.",
        "Pelo menos tentou de verdade.",
        "Melhor que da última vez.",
        "Ok, essa eu aceito.",
        "Ficou menos torto.",
    )

    val XINGAMENTO_USUARIO: List<String> = listOf(
        "Seu folgado.",
        "Seu preguiçoso do caralho.",
        "Para de se fazer de burro.",
        "Seu enrolão.",
        "Seu teimoso.",
        "Seu lerdo.",
        "Cabeça dura pra caralho.",
        "Seu desocupado.",
        "Para de frescura.",
        "Seu vagabundo.",
        "Tá de sacanagem.",
        "Seu merda.",
        "Seu filho da puta.",
        "Seu corno.",
        "Seu salafrário.",
        "Seu doente.",
        "Seu retardado.",
        "Seu maluco.",
        "Saiu do hospício hoje?",
        "Tomou seu remédio hoje?",
        "Passaram trator em você?",
        "Comeu comida estragada foi?",
        "Tá com a cabeça fora do lugar.",
        "Seu louco.",
        "Fugiu do manicômio?",
        "Bateu a cabeça de novo?",
        "Arriado.",
        "Leso.",
        "Bestado.",
        "Caba frouxo.",
        "Tá de bode.",
        "Cabeça de bagre.",
        "Tá abestado?",
        "Guri burro.",
        "Tá de brincadeira, tchê.",
        "Tri burro.",
        "Bah, que barbaridade.",
        "Mano, para.",
        "Qual é, mano?",
        "Para de onda.",
        "Tá maluco?",
        "Égua, para.",
        "Tá doido, maninho?",
        "Seu jumento.",
        "Seu abestado.",
        "Seu leso.",
        "Seu besta.",
        "Seu tapado.",
        "Seu pancada.",
        "Seu desmiolado.",
        "Seu avoado.",
        "Saiu de qual hospício?",
        "Tomou o remédio hoje ou esqueceu?",
        "Tá com o cérebro em modo avião?",
        "Alguém desligou sua tomada?",
        "Tá funcionando com 2% de bateria?",
        "Seu QI deve ser temperatura ambiente.",
    )

    val XINGAMENTO_ENTRE_ELES: List<String> = listOf(
        "Cala a boca, sua chata.",
        "Você que é mole.",
        "Não enche.",
        "Para de reclamar.",
        "Você que me chamou.",
        "Aguenta agora.",
        "Não empurra pra mim, porra.",
        "Você é insuportável.",
        "Fica quieta.",
        "Você que começou.",
        "Não me culpa.",
        "Sua folgada.",
    )

    val ADJETIVOS: List<String> = listOf(
        "folgado",
        "teimoso",
        "lerdo",
        "enrolão",
        "preguiçoso",
        "cabeça dura",
        "desocupado",
        "vagabundo",
        "distraído",
        "mole",
        "chato",
        "insuportável",
        "filho da puta",
        "corno",
        "salafrário",
        "doente",
        "retardado",
        "maluco",
        "louco",
        "doido",
        "arriado",
        "leso",
        "bestado",
        "abestado",
        "jumento",
        "tapado",
        "pancada",
        "desmiolado",
        "avoado",
        "besta",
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
                add(Category.CONVERSA_TRIVIAL)
            }
            if (norm.isNotEmpty() && EXCUSE_PATTERNS.any { it in norm }) {
                add(Category.DESCULPA_RECUSA)
            }
            if (consecutiveMistakes >= 1 || repeatAttemptCount >= 1) {
                add(Category.ERRO_REPETIDO)
                add(Category.XINGAMENTO_USUARIO)
            }
            if (norm.isNotEmpty() && (STALLING_PATTERNS.any { it in norm } || norm.split(Regex("\\s+")).size <= 2)) {
                add(Category.ENROLACAO)
            }
        }
    }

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
            listOf(
                false to "Esse jogo tá uma merda hoje.",
                true to "Você que joga mal, sua folgada.",
                false to "Cala a boca. O Kai sumiu de novo.",
                true to "Deixa ele. A Mira é que enche o saco.",
            ),
            listOf(
                false to "Até que enfim ele falou alguma coisa.",
                true to "Milagre. Não errou.",
                false to "Não acostuma. Daqui a pouco trava de novo.",
                true to "Você que é pessimista.",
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
            listOf(
                false to "Esse jogo tá chato hoje.",
                true to "Você que joga mal.",
                false to "O Kai sumiu de novo.",
                true to "Deixa ele. A Mira é que fala demais.",
            ),
            listOf(
                false to "Até que enfim ele falou alguma coisa.",
                true to "Não errou dessa vez.",
                false to "Não acostuma. Daqui a pouco trava de novo.",
                true to "Você que é pessimista.",
            ),
        )
        val pool = if (blockProfanity) scriptsClean else scriptsRaw
        return pool[((seed % pool.size) + pool.size) % pool.size]
    }
}
