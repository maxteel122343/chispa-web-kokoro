import type {
  CefrLevel,
  DetectiveChallenge,
  GrammarTopicTemplate,
  PhrasebookSeedItem,
  SentenceOrderChallenge,
  VocabularyPairItem,
} from './models'

export const DAILY_GAME_XP_CAP = 45
export const GAME_BASE_XP = 5
export const GAME_PER_CHALLENGE_XP = 2

export function calculateGameXp(correctCount: number, dailyXpAlreadyEarned: number): number {
  const raw = GAME_BASE_XP + correctCount * GAME_PER_CHALLENGE_XP
  const remaining = Math.max(0, DAILY_GAME_XP_CAP - dailyXpAlreadyEarned)
  return Math.min(raw, remaining)
}

const HIGH_LEVELS: CefrLevel[] = ['B2', 'C1', 'C2']

export function detectiveChallenges(languageCode: string, level: CefrLevel): DetectiveChallenge[] {
  if (languageCode.startsWith('es')) {
    return [
      { id: 'es-d1', fragments: ['Ayer', 'yo', 'voy', 'al', 'mercado.'], errorIndex: 2, options: ['fui', 'voy', 'iré'], correctOptionIndex: 0, explanation: "Para acciones pasadas concluidas ('ayer'), use o pretérito indefinido 'fui'." },
      { id: 'es-d2', fragments: ['Me', 'gusta', 'mucho', 'las', 'frutas.'], errorIndex: 1, options: ['gustan', 'gusta', 'gustó'], correctOptionIndex: 0, explanation: "Com sujeito plural ('las frutas'), o verbo 'gustar' vai para o plural 'gustan'." },
      { id: 'es-d3', fragments: ['Tengo', 'que', 'ir', 'en', 'casa.'], errorIndex: 3, options: ['a', 'en', 'por'], correctOptionIndex: 0, explanation: "Com verbos de movimento ('ir'), usa-se a preposição 'a'." },
      { id: 'es-d4', fragments: ['Ella', 'es', 'muy', 'cansada', 'hoy.'], errorIndex: 1, options: ['está', 'es', 'tiene'], correctOptionIndex: 0, explanation: "Estados temporários como cansaço usam o verbo 'estar'." },
      { id: 'es-d5', fragments: ['Estudio', 'español', 'desde', 'dos', 'años.'], errorIndex: 2, options: ['hace', 'desde', 'para'], correctOptionIndex: 0, explanation: "Com duração ('dos años'), use 'desde hace' ou 'hace dos años que estudio'." },
    ]
  }
  if (languageCode.startsWith('pt')) {
    return [
      { id: 'pt-d1', fragments: ['Eu', 'fui', 'no', 'cinema', 'ontem.'], errorIndex: 2, options: ['ao', 'no', 'na'], correctOptionIndex: 0, explanation: "Na norma culta, o verbo 'ir' pede 'a' ('ao cinema')." },
      { id: 'pt-d2', fragments: ['Fazem', 'dois', 'anos', 'que', 'estudo.'], errorIndex: 0, options: ['Faz', 'Fazem', 'Fizeram'], correctOptionIndex: 0, explanation: "O verbo 'fazer' indicando tempo decorrido é impessoal: 'Faz dois anos'." },
      { id: 'pt-d3', fragments: ['Me', 'diz', 'onde', 'fica', 'a estação.'], errorIndex: 0, options: ['Diga-me', 'Me diz', 'Diz me'], correctOptionIndex: 0, explanation: "Evite iniciar frases com pronome oblíquo; prefira 'Diga-me'." },
      { id: 'pt-d4', fragments: ['Prefiro', 'café', 'do que', 'chá.'], errorIndex: 2, options: ['a', 'do que', 'que'], correctOptionIndex: 0, explanation: "O verbo 'preferir' rege a preposição 'a': 'Prefiro café a chá'." },
      { id: 'pt-d5', fragments: ['Houveram', 'muitas', 'dúvidas', 'na', 'aula.'], errorIndex: 0, options: ['Houve', 'Houveram', 'Haviam'], correctOptionIndex: 0, explanation: "'Haver' no sentido de existir é impessoal: 'Houve muitas dúvidas'." },
    ]
  }
  if (languageCode.startsWith('fr')) {
    return [
      { id: 'fr-d1', fragments: ['Je', 'suis', 'allé', 'à', 'le parc.'], errorIndex: 3, options: ['au', 'à', 'en'], correctOptionIndex: 0, explanation: "Em francês, 'à + le' sempre se contrai para 'au'." },
      { id: 'fr-d2', fragments: ['Elle', 'a', '25', 'ans', 'est.'], errorIndex: 4, options: ['.', 'est', 'a'], correctOptionIndex: 0, explanation: "Idade usa apenas o verbo 'avoir': 'Elle a 25 ans.'" },
      { id: 'fr-d3', fragments: ["J'ai", 'besoin', 'un', 'café.'], errorIndex: 2, options: ["d'un", 'un', 'le'], correctOptionIndex: 0, explanation: "A expressão 'avoir besoin de' exige a preposição 'de' → 'd'un'." },
      { id: 'fr-d4', fragments: ['Nous', 'sommes', 'très', 'faim.'], errorIndex: 1, options: ['avons', 'sommes', 'faisons'], correctOptionIndex: 0, explanation: "Fome em francês se expressa com 'avoir': 'Nous avons très faim.'" },
      { id: 'fr-d5', fragments: ['Il', 'y', 'a', 'beaucoup', 'des gens.'], errorIndex: 4, options: ['de gens', 'des gens', 'du gens'], correctOptionIndex: 0, explanation: "Após 'beaucoup', usa-se apenas 'de': 'beaucoup de gens'." },
    ]
  }
  if (HIGH_LEVELS.includes(level)) {
    return [
      { id: 'en-d1b', fragments: ['Had', 'I', 'knew,', 'I', 'would have called.'], errorIndex: 2, options: ['known', 'knew', 'know'], correctOptionIndex: 0, explanation: "Inverted third conditional requires the past participle: 'Had I known'." },
      { id: 'en-d2b', fragments: ['She', 'insisted', 'on', 'to pay', 'for dinner.'], errorIndex: 3, options: ['paying', 'to pay', 'pay'], correctOptionIndex: 0, explanation: "Prepositions like 'on' are always followed by a gerund (-ing)." },
      { id: 'en-d3b', fragments: ['The', 'news', 'were', 'surprisingly', 'encouraging.'], errorIndex: 2, options: ['was', 'were', 'are'], correctOptionIndex: 0, explanation: "'News' is uncountable and takes a singular verb: 'was'." },
      { id: 'en-d4b', fragments: ['Hardly', 'we had', 'arrived', 'when', 'it poured.'], errorIndex: 1, options: ['had we', 'we had', 'did we'], correctOptionIndex: 0, explanation: "After negative adverbs like 'Hardly', invert auxiliary and subject: 'had we'." },
      { id: 'en-d5b', fragments: ['I', 'look forward', 'to', 'meet', 'you soon.'], errorIndex: 3, options: ['meeting', 'meet', 'met'], correctOptionIndex: 0, explanation: "Here 'to' is a preposition, so use the gerund: 'looking forward to meeting'." },
    ]
  }
  return [
    { id: 'en-d1', fragments: ['She', "don't", 'like', 'cold', 'coffee.'], errorIndex: 1, options: ["doesn't", "don't", "isn't"], correctOptionIndex: 0, explanation: "Third person singular ('she') uses 'doesn't', not 'don't'." },
    { id: 'en-d2', fragments: ['I', 'am', 'living', 'here', 'since two years.'], errorIndex: 4, options: ['for two years.', 'since two years.', 'during two years.'], correctOptionIndex: 0, explanation: "Use 'for' with durations ('two years') and 'since' with starting points." },
    { id: 'en-d3', fragments: ['We', 'goed', 'to', 'the museum', 'yesterday.'], errorIndex: 1, options: ['went', 'goed', 'gone'], correctOptionIndex: 0, explanation: "'Go' is irregular in the past simple: the form is 'went'." },
    { id: 'en-d4', fragments: ['Can', 'you', 'give', 'me', 'an advice?'], errorIndex: 4, options: ['some advice?', 'an advice?', 'advices?'], correctOptionIndex: 0, explanation: "'Advice' is uncountable in English — say 'some advice' or 'a piece of advice'." },
    { id: 'en-d5', fragments: ['I', 'would', 'like', 'order', 'a tea.'], errorIndex: 3, options: ['to order', 'order', 'ordering'], correctOptionIndex: 0, explanation: "'Would like' is followed by 'to + infinitive': 'would like to order'." },
  ]
}

export function sentenceOrderChallenges(languageCode: string): SentenceOrderChallenge[] {
  if (languageCode.startsWith('es')) {
    return [
      { id: 'es-o1', clue: 'Eu gostaria de um café, por favor.', shuffledFragments: ['por favor.', 'un café,', 'Me gustaría'], canonicalSentence: 'Me gustaría un café, por favor.', acceptedSentences: ['Me gustaría un café, por favor.'], explanation: 'Estrutura educada padrão para pedir em cafeterias.' },
      { id: 'es-o2', clue: 'Ontem fui ao parque com amigos.', shuffledFragments: ['con amigos.', 'al parque', 'Ayer', 'fui'], canonicalSentence: 'Ayer fui al parque con amigos.', acceptedSentences: ['Ayer fui al parque con amigos.', 'Fui al parque con amigos ayer.'], explanation: 'Marcador temporal pode ir no início ou no fim.' },
      { id: 'es-o3', clue: 'Você pode repetir mais devagar?', shuffledFragments: ['más despacio?', 'repetir', '¿Puedes'], canonicalSentence: '¿Puedes repetir más despacio?', acceptedSentences: ['¿Puedes repetir más despacio?'], explanation: 'Ordem direta de pergunta com verbo modal.' },
      { id: 'es-o4', clue: 'Estou aprendendo espanhol todos os dias.', shuffledFragments: ['todos los días.', 'español', 'Estoy aprendiendo'], canonicalSentence: 'Estoy aprendiendo español todos os días.', acceptedSentences: ['Estoy aprendiendo español todos los días.'], explanation: "Perífrase 'estar + gerúndio' seguida do objeto." },
      { id: 'es-o5', clue: 'A que horas sai o próximo trem?', shuffledFragments: ['el próximo tren?', 'sale', '¿A qué hora'], canonicalSentence: '¿A qué hora sale el próximo tren?', acceptedSentences: ['¿A qué hora sale el próximo tren?'], explanation: 'Pergunta clássica de transporte em espanhol.' },
    ]
  }
  if (languageCode.startsWith('fr')) {
    return [
      { id: 'fr-o1', clue: 'Eu gostaria de um café, por favor.', shuffledFragments: ["s'il vous plaît.", 'un café,', 'Je voudrais'], canonicalSentence: "Je voudrais un café, s'il vous plaît.", acceptedSentences: ["Je voudrais un café, s'il vous plaît."], explanation: "'Je voudrais' é a forma polida ideal." },
      { id: 'fr-o2', clue: 'Onde fica a estação de trem?', shuffledFragments: ['la gare ?', 'se trouve', 'Où'], canonicalSentence: 'Où se trouve la gare ?', acceptedSentences: ['Où se trouve la gare ?'], explanation: 'Estrutura formal e muito útil em viagens.' },
      { id: 'fr-o3', clue: 'Você pode falar mais devagar?', shuffledFragments: ['plus lentement ?', 'parler', 'Pouvez-vous'], canonicalSentence: 'Pouvez-vous parler plus lentement ?', acceptedSentences: ['Pouvez-vous parler plus lentement ?'], explanation: 'Inversão sujeito-verbo na forma educada.' },
      { id: 'fr-o4', clue: 'Eu trabalho de casa às segundas.', shuffledFragments: ['le lundi.', 'de la maison', 'Je travaille'], canonicalSentence: 'Je travaille de la maison le lundi.', acceptedSentences: ['Je travaille de la maison le lundi.'], explanation: "'Le lundi' indica hábito semanal." },
      { id: 'fr-o5', clue: 'Quanto custa este casaco?', shuffledFragments: ['ce manteau ?', 'coûte', 'Combien'], canonicalSentence: 'Combien coûte ce manteau ?', acceptedSentences: ['Combien coûte ce manteau ?'], explanation: "Use 'combien coûte' antes do substantivo." },
    ]
  }
  return [
    { id: 'en-o1', clue: 'Eu gostaria de um café com leite, por favor.', shuffledFragments: ['please.', 'with milk,', 'I would like', 'a coffee'], canonicalSentence: 'I would like a coffee with milk, please.', acceptedSentences: ['I would like a coffee with milk, please.'], explanation: 'Polite café request pattern.' },
    { id: 'en-o2', clue: 'Você poderia falar um pouco mais devagar?', shuffledFragments: ['more slowly?', 'a little', 'speak', 'Could you'], canonicalSentence: 'Could you speak a little more slowly?', acceptedSentences: ['Could you speak a little more slowly?'], explanation: "Natural polite request using 'Could you + base verb'." },
    { id: 'en-o3', clue: 'Ontem perdemos o último trem.', shuffledFragments: ['last train.', 'the', 'missed', 'we', 'Yesterday'], canonicalSentence: 'Yesterday we missed the last train.', acceptedSentences: ['Yesterday we missed the last train.', 'We missed the last train yesterday.'], explanation: 'Time adverbs can open or close the clause.' },
    { id: 'en-o4', clue: 'Estou ansioso para conhecer sua equipe.', shuffledFragments: ['your team.', 'meeting', 'to', 'I am looking forward'], canonicalSentence: 'I am looking forward to meeting your team.', acceptedSentences: ['I am looking forward to meeting your team.'], explanation: "'Look forward to' always takes a gerund (-ing)." },
    { id: 'en-o5', clue: 'Precisamos confirmar o horário até sexta.', shuffledFragments: ['by Friday.', 'the time', 'to confirm', 'We need'], canonicalSentence: 'We need to confirm the time by Friday.', acceptedSentences: ['We need to confirm the time by Friday.'], explanation: 'Clear workplace scheduling phrasing.' },
  ]
}

export function vocabularyPairs(languageCode: string): VocabularyPairItem[] {
  if (languageCode.startsWith('es')) {
    return [
      { id: 'es-p1', term: 'Dar la vuelta', meaning: 'Dar uma volta', exampleSentence: 'Vamos a dar la vuelta por el barrio.', translation: 'Vamos dar uma volta pelo bairro.' },
      { id: 'es-p2', term: 'Por si acaso', meaning: 'Por precaução / vai que', exampleSentence: 'Lleva una chaqueta por si acaso.', translation: 'Leve uma jaqueta por precaução.' },
      { id: 'es-p3', term: 'Aprovechar', meaning: 'Aproveitar', exampleSentence: 'Quiero aprovechar el fin de semana.', translation: 'Quero aproveitar o fim de semana.' },
      { id: 'es-p4', term: 'Sin embargo', meaning: 'No entanto', exampleSentence: 'Estaba cansado; sin embargo, estudié.', translation: 'Eu estava cansado; no entanto, estudei.' },
      { id: 'es-p5', term: 'Quedarse en blanco', meaning: 'Dar um branco', exampleSentence: 'Durante la entrevista me quedé en blanco.', translation: 'Durante a entrevista me deu um branco.' },
    ]
  }
  if (languageCode.startsWith('fr')) {
    return [
      { id: 'fr-p1', term: 'Au fait', meaning: 'A propósito', exampleSentence: 'Au fait, tu viens demain ?', translation: 'A propósito, você vem amanhã?' },
      { id: 'fr-p2', term: 'Se débrouiller', meaning: 'Se virar / dar conta', exampleSentence: 'Je me débrouille bien en français.', translation: 'Eu me viro bem em francês.' },
      { id: 'fr-p3', term: 'En fait', meaning: 'Na verdade', exampleSentence: "En fait, j'adore le thé.", translation: 'Na verdade, eu adoro chá.' },
      { id: 'fr-p4', term: "À l'heure", meaning: 'No horário', exampleSentence: "Le train est arrivé à l'heure.", translation: 'O trem chegou no horário.' },
      { id: 'fr-p5', term: 'Boulangerie', meaning: 'Padaria', exampleSentence: 'Je vais à la boulangerie ce matin.', translation: 'Vou à padaria hoje de manhã.' },
    ]
  }
  return [
    { id: 'en-p1', term: 'Spot on', meaning: 'Na mosca / exato', exampleSentence: 'Your pronunciation was spot on!', translation: 'Sua pronúncia foi na mosca!' },
    { id: 'en-p2', term: 'Long story short', meaning: 'Resumindo', exampleSentence: 'Long story short, we got the job.', translation: 'Resumindo, conseguimos a vaga.' },
    { id: 'en-p3', term: 'Have a go', meaning: 'Tentar / arriscar', exampleSentence: "Don't be shy — have a go!", translation: 'Não tenha vergonha — tente!' },
    { id: 'en-p4', term: 'Fair point', meaning: 'Bom argumento', exampleSentence: "Fair point, let's adjust the deadline.", translation: 'Bom argumento, vamos ajustar o prazo.' },
    { id: 'en-p5', term: 'Straight away', meaning: 'Imediatamente', exampleSentence: "Let's fix that tense straight away.", translation: 'Vamos corrigir esse tempo verbal imediatamente.' },
  ]
}

export function grammarTopics(): GrammarTopicTemplate[] {
  return [
    {
      slug: 'present-tense',
      title: 'Present Tense',
      category: 'Verbs',
      cefrLevel: 'A1',
      summary: 'Rotinas, fatos e concordância na terceira pessoa.',
      questions: [
        { id: 'g-pt-1', type: 'MULTIPLE_CHOICE', prompt: 'She ___ to work by train every day.', options: ['go', 'goes', 'going', 'gone'], correctOptionIndex: 1, explanation: "Terceira pessoa singular ('she') exige -es → 'goes'." },
        { id: 'g-pt-2', type: 'MULTIPLE_CHOICE', prompt: 'Do they ___ near the park?', options: ['lives', 'living', 'live', 'lived'], correctOptionIndex: 2, explanation: "Após o auxiliar 'do', use sempre o verbo na forma base." },
        { id: 'g-pt-3', type: 'MULTIPLE_CHOICE', prompt: 'Water ___ at 100 degrees Celsius.', options: ['boil', 'boils', 'is boiling', 'boiled'], correctOptionIndex: 1, explanation: 'Fatos universais usam presente simples com -s.' },
        { id: 'g-pt-4', type: 'FILL_BLANK', prompt: 'He ___ (not/like) spicy food.', acceptedAnswers: ["doesn't like", 'does not like'], explanation: "Negativa na terceira pessoa: doesn't + verbo base." },
        { id: 'g-pt-5', type: 'FILL_BLANK', prompt: 'We usually ___ (start) at 9 a.m.', acceptedAnswers: ['start'], explanation: "Hábito com 'we' usa o verbo na forma base." },
      ],
    },
    {
      slug: 'past-simple',
      title: 'Past Simple',
      category: 'Verbs',
      cefrLevel: 'A2',
      summary: 'Ações concluídas no passado, verbos regulares e irregulares.',
      questions: [
        { id: 'g-ps-1', type: 'MULTIPLE_CHOICE', prompt: 'Yesterday we ___ a great film.', options: ['see', 'saw', 'seen', 'seeing'], correctOptionIndex: 1, explanation: "'Saw' é o passado simples irregular de 'see'." },
        { id: 'g-ps-2', type: 'MULTIPLE_CHOICE', prompt: '___ you call the hotel last night?', options: ['Do', 'Did', 'Were', 'Have'], correctOptionIndex: 1, explanation: "Perguntas no passado simples usam 'Did'." },
        { id: 'g-ps-3', type: 'MULTIPLE_CHOICE', prompt: "She didn't ___ the message.", options: ['readed', 'reading', 'read', 'reads'], correctOptionIndex: 2, explanation: "Após 'didn't', o verbo sempre volta para a forma base." },
        { id: 'g-ps-4', type: 'FILL_BLANK', prompt: 'I ___ (go) to Lisbon last summer.', acceptedAnswers: ['went'], explanation: "'Go' é irregular no passado: 'went'." },
        { id: 'g-ps-5', type: 'FILL_BLANK', prompt: 'They ___ (finish) the project early.', acceptedAnswers: ['finished'], explanation: "Verbo regular: adicione -ed → 'finished'." },
      ],
    },
    {
      slug: 'articles',
      title: 'Articles (a, an, the)',
      category: 'Foundations',
      cefrLevel: 'A1',
      summary: 'Quando usar artigo definido, indefinido ou nenhum artigo.',
      questions: [
        { id: 'g-ar-1', type: 'MULTIPLE_CHOICE', prompt: 'It takes ___ hour to get there.', options: ['a', 'an', 'the', 'no article'], correctOptionIndex: 1, explanation: "'Hour' começa com som de vogal (h mudo), então use 'an'." },
        { id: 'g-ar-2', type: 'MULTIPLE_CHOICE', prompt: 'Could you close ___ window, please?', options: ['a', 'an', 'the', 'some'], correctOptionIndex: 2, explanation: "Ambos sabem qual janela está em questão → use 'the'." },
        { id: 'g-ar-3', type: 'MULTIPLE_CHOICE', prompt: 'I need ___ advice about my resume.', options: ['a', 'an', 'the', 'some'], correctOptionIndex: 3, explanation: "'Advice' é incontável; não use 'a/an'." },
        { id: 'g-ar-4', type: 'FILL_BLANK', prompt: 'She bought ___ umbrella before the storm.', acceptedAnswers: ['an'], explanation: "'Umbrella' começa com som de vogal → 'an'." },
        { id: 'g-ar-5', type: 'FILL_BLANK', prompt: '___ sun rises in the east.', acceptedAnswers: ['The', 'the'], explanation: "Elementos únicos usam artigo definido 'the'." },
      ],
    },
    {
      slug: 'prepositions-time',
      title: 'Prepositions (for / since / in / on)',
      category: 'Precision',
      cefrLevel: 'B1',
      summary: 'Durações, pontos no tempo e expressões naturais.',
      questions: [
        { id: 'g-pr-1', type: 'MULTIPLE_CHOICE', prompt: "I've lived here ___ three years.", options: ['since', 'for', 'during', 'from'], correctOptionIndex: 1, explanation: "'For' acompanha duração (three years)." },
        { id: 'g-pr-2', type: 'MULTIPLE_CHOICE', prompt: 'The meeting is ___ Monday morning.', options: ['in', 'at', 'on', 'by'], correctOptionIndex: 2, explanation: "Dias específicos da semana usam 'on'." },
        { id: 'g-pr-3', type: 'MULTIPLE_CHOICE', prompt: "Let's meet ___ 6:30 p.m.", options: ['on', 'in', 'at', 'for'], correctOptionIndex: 2, explanation: "Horários exatos usam 'at'." },
        { id: 'g-pr-4', type: 'FILL_BLANK', prompt: "We haven't met ___ January.", acceptedAnswers: ['since'], explanation: "Ponto inicial no tempo → 'since'." },
        { id: 'g-pr-5', type: 'FILL_BLANK', prompt: 'My birthday is ___ April.', acceptedAnswers: ['in'], explanation: "Meses isolados usam 'in'." },
      ],
    },
    {
      slug: 'conditionals',
      title: 'Conditionals',
      category: 'Fluency',
      cefrLevel: 'B2',
      summary: 'Situações reais, hipotéticas e arrependimentos.',
      questions: [
        { id: 'g-co-1', type: 'MULTIPLE_CHOICE', prompt: 'If I ___ more time, I would learn Japanese.', options: ['have', 'had', 'will have', 'am having'], correctOptionIndex: 1, explanation: 'Second conditional: If + past simple, would + infinitivo.' },
        { id: 'g-co-2', type: 'MULTIPLE_CHOICE', prompt: 'If it rains tomorrow, we ___ inside.', options: ['stay', 'will stay', 'would stay', 'stayed'], correctOptionIndex: 1, explanation: 'First conditional: possibilidade futura real.' },
        { id: 'g-co-3', type: 'MULTIPLE_CHOICE', prompt: 'She would have joined if she ___ invited.', options: ['was', 'were', 'had been', 'would be'], correctOptionIndex: 2, explanation: 'Third conditional: past perfect na oração condicional.' },
        { id: 'g-co-4', type: 'FILL_BLANK', prompt: 'If you heat ice, it ___ (melt).', acceptedAnswers: ['melts'], explanation: 'Zero conditional: fato científico usa presente simples.' },
        { id: 'g-co-5', type: 'FILL_BLANK', prompt: "I'll call you when I ___ (arrive).", acceptedAnswers: ['arrive'], explanation: 'Em cláusulas temporais de futuro, use presente simples.' },
      ],
    },
  ]
}

export function starterPhrasebook(languageCode: string): PhrasebookSeedItem[] {
  if (languageCode.startsWith('es')) {
    return [
      { phrase: '¿Me podrías echar una mano?', translation: 'Você poderia me dar uma mão?', category: 'Everyday', note: 'Educado e muito natural', cefrLevel: 'A2' },
      { phrase: 'A ver cómo sale.', translation: 'Vamos ver como sai.', category: 'Social', note: 'Ótima expressão de transição', cefrLevel: 'B1' },
      { phrase: 'No pasa nada.', translation: 'Não tem problema / tudo bem.', category: 'Everyday', note: 'Desarma qualquer situação', cefrLevel: 'A1' },
      { phrase: 'Me quedo con este.', translation: 'Vou ficar com este.', category: 'Shopping', note: 'Perfeito em lojas', cefrLevel: 'A2' },
    ]
  }
  if (languageCode.startsWith('fr')) {
    return [
      { phrase: 'Je vous en prie.', translation: 'De nada / por favor.', category: 'Everyday', note: "Resposta elegante a 'merci'", cefrLevel: 'A1' },
      { phrase: 'Ça marche !', translation: 'Fechado! / Combinado!', category: 'Social', note: 'Muito usado no dia a dia', cefrLevel: 'A2' },
      { phrase: 'On verra bien.', translation: 'A gente vê depois.', category: 'Everyday', note: 'Expressão natural e leve', cefrLevel: 'B1' },
      { phrase: "L'addition, s'il vous plaît.", translation: 'A conta, por favor.', category: 'Travel', note: 'Essencial em restaurantes', cefrLevel: 'A1' },
    ]
  }
  return [
    { phrase: "I'd love to, thanks!", translation: 'Adoraria, obrigado!', category: 'Social', note: 'Warm acceptance', cefrLevel: 'A1' },
    { phrase: 'Could you clarify what you mean by…?', translation: 'Pode esclarecer o que você quer dizer com…?', category: 'Work', note: 'Great for meetings', cefrLevel: 'B1' },
    { phrase: 'Let me think about that for a second.', translation: 'Deixa eu pensar nisso um segundo.', category: 'Everyday', note: 'Buys thinking time naturally', cefrLevel: 'A2' },
    { phrase: 'Could I get that to go, please?', translation: 'Pode ser para viagem, por favor?', category: 'Travel', note: 'Natural café phrase', cefrLevel: 'A1' },
    { phrase: 'That makes total sense.', translation: 'Faz todo sentido.', category: 'Work', note: 'Crisp confirmation phrase', cefrLevel: 'B1' },
  ]
}
