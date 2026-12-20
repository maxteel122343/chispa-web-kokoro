import type {
  CefrLevel,
  DetectiveChallenge,
  SentenceOrderChallenge,
  VocabularyPairItem,
} from './types'

export const DAILY_GAME_XP_CAP = 45
export const GAME_BASE_XP = 5
export const GAME_PER_CHALLENGE_XP = 2

export function calculateGameXp(correctCount: number, earnedToday: number): number {
  const raw = GAME_BASE_XP + correctCount * GAME_PER_CHALLENGE_XP
  const remaining = Math.max(0, DAILY_GAME_XP_CAP - earnedToday)
  return Math.min(raw, remaining)
}

export function getDetectiveChallenges(
  languageCode: string,
  level: CefrLevel
): DetectiveChallenge[] {
  if (languageCode.startsWith('es')) {
    return [
      {
        id: 'es-d1',
        fragments: ['Ayer', 'yo', 'voy', 'al', 'mercado.'],
        errorIndex: 2,
        options: ['fui', 'voy', 'iré'],
        correctOptionIndex: 0,
        explanation: "Para acciones pasadas concluidas ('ayer'), use 'fui'.",
      },
      {
        id: 'es-d2',
        fragments: ['Me', 'gusta', 'mucho', 'las', 'frutas.'],
        errorIndex: 1,
        options: ['gustan', 'gusta', 'gustó'],
        correctOptionIndex: 0,
        explanation: "Com sujeito plural ('las frutas'), use 'gustan'.",
      },
      {
        id: 'es-d3',
        fragments: ['Tengo', 'que', 'ir', 'en', 'casa.'],
        errorIndex: 3,
        options: ['a', 'en', 'por'],
        correctOptionIndex: 0,
        explanation: "Com verbos de movimento ('ir'), usa-se 'a'.",
      },
      {
        id: 'es-d4',
        fragments: ['Ella', 'es', 'muy', 'cansada', 'hoy.'],
        errorIndex: 1,
        options: ['está', 'es', 'tiene'],
        correctOptionIndex: 0,
        explanation: "Estados temporários como cansaço usam 'estar'.",
      },
      {
        id: 'es-d5',
        fragments: ['Estudio', 'español', 'desde', 'dos', 'años.'],
        errorIndex: 2,
        options: ['hace', 'desde', 'para'],
        correctOptionIndex: 0,
        explanation: "Com duração ('dos años'), use 'hace'.",
      },
    ]
  }
  if (languageCode.startsWith('fr')) {
    return [
      {
        id: 'fr-d1',
        fragments: ['Je', 'suis', 'allé', 'à', 'le parc.'],
        errorIndex: 3,
        options: ['au', 'à', 'en'],
        correctOptionIndex: 0,
        explanation: "Em francês, 'à + le' se contrai para 'au'.",
      },
      {
        id: 'fr-d2',
        fragments: ["J'ai", 'besoin', 'un', 'café.'],
        errorIndex: 2,
        options: ["d'un", 'un', 'le'],
        correctOptionIndex: 0,
        explanation: "'Avoir besoin de' exige a preposição 'de'.",
      },
      {
        id: 'fr-d3',
        fragments: ['Nous', 'sommes', 'très', 'faim.'],
        errorIndex: 1,
        options: ['avons', 'sommes', 'faisons'],
        correctOptionIndex: 0,
        explanation: "Fome em francês usa o verbo 'avoir'.",
      },
      {
        id: 'fr-d4',
        fragments: ['Il', 'y', 'a', 'beaucoup', 'des gens.'],
        errorIndex: 4,
        options: ['de gens', 'des gens', 'du gens'],
        correctOptionIndex: 0,
        explanation: "Após 'beaucoup', usa-se apenas 'de'.",
      },
      {
        id: 'fr-d5',
        fragments: ['Elle', 'a', '25', 'ans', 'est.'],
        errorIndex: 4,
        options: ['.', 'est', 'a'],
        correctOptionIndex: 0,
        explanation: "Idade usa apenas 'avoir': 'Elle a 25 ans.'",
      },
    ]
  }
  if (level === 'B2' || level === 'C1' || level === 'C2') {
    return [
      {
        id: 'en-d1b',
        fragments: ['Had', 'I', 'knew,', 'I', 'would have called.'],
        errorIndex: 2,
        options: ['known', 'knew', 'know'],
        correctOptionIndex: 0,
        explanation: "Inverted third conditional requires the past participle: 'known'.",
      },
      {
        id: 'en-d2b',
        fragments: ['She', 'insisted', 'on', 'to pay', 'for dinner.'],
        errorIndex: 3,
        options: ['paying', 'to pay', 'pay'],
        correctOptionIndex: 0,
        explanation: "Prepositions like 'on' are followed by a gerund (-ing).",
      },
      {
        id: 'en-d3b',
        fragments: ['The', 'news', 'were', 'surprisingly', 'encouraging.'],
        errorIndex: 2,
        options: ['was', 'were', 'are'],
        correctOptionIndex: 0,
        explanation: "'News' is uncountable and takes a singular verb: 'was'.",
      },
      {
        id: 'en-d4b',
        fragments: ['Hardly', 'we had', 'arrived', 'when', 'it poured.'],
        errorIndex: 1,
        options: ['had we', 'we had', 'did we'],
        correctOptionIndex: 0,
        explanation: "Invert auxiliary and subject after 'Hardly': 'had we'.",
      },
      {
        id: 'en-d5b',
        fragments: ['I', 'look forward', 'to', 'meet', 'you soon.'],
        errorIndex: 3,
        options: ['meeting', 'meet', 'met'],
        correctOptionIndex: 0,
        explanation: "Here 'to' is a preposition, so use 'meeting'.",
      },
    ]
  }
  return [
    {
      id: 'en-d1',
      fragments: ['She', "don't", 'like', 'cold', 'coffee.'],
      errorIndex: 1,
      options: ["doesn't", "don't", "isn't"],
      correctOptionIndex: 0,
      explanation: "Third person singular ('she') uses 'doesn't'.",
    },
    {
      id: 'en-d2',
      fragments: ['I', 'am', 'living', 'here', 'since two years.'],
      errorIndex: 4,
      options: ['for two years.', 'since two years.', 'during two years.'],
      correctOptionIndex: 0,
      explanation: "Use 'for' with durations ('two years').",
    },
    {
      id: 'en-d3',
      fragments: ['We', 'goed', 'to', 'the museum', 'yesterday.'],
      errorIndex: 1,
      options: ['went', 'goed', 'gone'],
      correctOptionIndex: 0,
      explanation: "'Go' is irregular in the past simple: 'went'.",
    },
    {
      id: 'en-d4',
      fragments: ['Can', 'you', 'give', 'me', 'an advice?'],
      errorIndex: 4,
      options: ['some advice?', 'an advice?', 'advices?'],
      correctOptionIndex: 0,
      explanation: "'Advice' is uncountable — use 'some advice'.",
    },
    {
      id: 'en-d5',
      fragments: ['I', 'would', 'like', 'order', 'a tea.'],
      errorIndex: 3,
      options: ['to order', 'order', 'ordering'],
      correctOptionIndex: 0,
      explanation: "'Would like' is followed by 'to + infinitive'.",
    },
  ]
}

export function getSentenceOrderChallenges(languageCode: string): SentenceOrderChallenge[] {
  if (languageCode.startsWith('es')) {
    return [
      {
        id: 'es-o1',
        clue: 'Eu gostaria de um café, por favor.',
        shuffledFragments: ['por favor.', 'un café,', 'Me gustaría'],
        canonicalSentence: 'Me gustaría un café, por favor.',
        acceptedSentences: ['Me gustaría un café, por favor.'],
        explanation: 'Estrutura educada padrão para pedir em cafeterias.',
      },
      {
        id: 'es-o2',
        clue: 'Ontem fui ao parque com amigos.',
        shuffledFragments: ['con amigos.', 'al parque', 'Ayer', 'fui'],
        canonicalSentence: 'Ayer fui al parque con amigos.',
        acceptedSentences: ['Ayer fui al parque con amigos.', 'Fui al parque con amigos ayer.'],
        explanation: 'Marcador temporal pode ir no início ou no fim.',
      },
      {
        id: 'es-o3',
        clue: 'Você pode repetir mais devagar?',
        shuffledFragments: ['más despacio?', 'repetir', '¿Puedes'],
        canonicalSentence: '¿Puedes repetir más despacio?',
        acceptedSentences: ['¿Puedes repetir más despacio?'],
        explanation: 'Ordem direta de pergunta com verbo modal.',
      },
    ]
  }
  return [
    {
      id: 'en-o1',
      clue: 'Eu gostaria de um café com leite, por favor.',
      shuffledFragments: ['please.', 'with milk,', 'I would like', 'a coffee'],
      canonicalSentence: 'I would like a coffee with milk, please.',
      acceptedSentences: ['I would like a coffee with milk, please.'],
      explanation: 'Polite café request pattern.',
    },
    {
      id: 'en-o2',
      clue: 'Você poderia falar um pouco mais devagar?',
      shuffledFragments: ['more slowly?', 'a little', 'speak', 'Could you'],
      canonicalSentence: 'Could you speak a little more slowly?',
      acceptedSentences: ['Could you speak a little more slowly?'],
      explanation: "Polite request using 'Could you + base verb'.",
    },
    {
      id: 'en-o3',
      clue: 'Ontem perdemos o último trem.',
      shuffledFragments: ['last train.', 'the', 'missed', 'we', 'Yesterday'],
      canonicalSentence: 'Yesterday we missed the last train.',
      acceptedSentences: [
        'Yesterday we missed the last train.',
        'We missed the last train yesterday.',
      ],
      explanation: 'Time adverbs can open or close the clause.',
    },
  ]
}

export function getVocabularyPairs(languageCode: string): VocabularyPairItem[] {
  if (languageCode.startsWith('es')) {
    return [
      { id: 'es-p1', term: 'Dar la vuelta', meaning: 'Dar uma volta', exampleSentence: 'Vamos a dar la vuelta por el barrio.', translation: 'Vamos dar uma volta pelo bairro.' },
      { id: 'es-p2', term: 'Por si acaso', meaning: 'Por precaução', exampleSentence: 'Lleva una chaqueta por si acaso.', translation: 'Leve uma jaqueta por precaução.' },
      { id: 'es-p3', term: 'Aprovechar', meaning: 'Aproveitar', exampleSentence: 'Quiero aprovechar el fin de semana.', translation: 'Quero aproveitar o fim de semana.' },
      { id: 'es-p4', term: 'Sin embargo', meaning: 'No entanto', exampleSentence: 'Estaba cansado; sin embargo, estudié.', translation: 'Eu estava cansado; no entanto, estudei.' },
      { id: 'es-p5', term: 'Quedarse en blanco', meaning: 'Dar um branco', exampleSentence: 'En la entrevista me quedé en blanco.', translation: 'Na entrevista me deu um branco.' },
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
