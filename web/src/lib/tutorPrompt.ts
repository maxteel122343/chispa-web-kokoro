import {
  CefrLevel,
  getLanguageByCode,
  RemoteTutorMemory,
  RoastIntensity,
  TutorReply,
} from './types'

export const QWEN_BASE_URL = 'https://api.uncensoredllm.ai/v1'
export const QWEN_MODEL = 'qwen4-35b-a3b-uncensored'
export const QWEN_CHAT_ENDPOINT = `${QWEN_BASE_URL}/chat/completions`

export interface CompletedTutorSection {
  key: 'correction' | 'roast' | 'challenge'
  text: string
}

const SECTION_MARKER_RE =
  /\[(CORRE(?:ÇÃO|CAO|CTION)|ROAST|DESAFIO|CHALLENGE)]\s*:?\s*/gi
const CORRECTION_RE =
  /\[CORRE(?:ÇÃO|CAO|CTION)]\s*:?\s*([\s\S]*?)(?=\s*\[(?:ROAST|DESAFIO|CHALLENGE)]|$)/i
const ROAST_RE =
  /\[ROAST]\s*:?\s*([\s\S]*?)(?=\s*\[(?:CORRE(?:ÇÃO|CAO|CTION)|DESAFIO|CHALLENGE)]|$)/i
const CHALLENGE_RE =
  /\[(?:DESAFIO|CHALLENGE)]\s*:?\s*([\s\S]*?)(?=\s*\[(?:CORRE(?:ÇÃO|CAO|CTION)|ROAST)]|$)/i

export function buildSystemPrompt(params: {
  targetLanguageCode: string
  nativeLanguageCode: string
  cefrLevel: CefrLevel
  roastIntensity: RoastIntensity
  memories: Pick<RemoteTutorMemory, 'category' | 'content'>[]
}): string {
  const targetLang = getLanguageByCode(params.targetLanguageCode)

  const intensityGuidance =
    params.roastIntensity === 'PLAYFUL'
      ? 'Playful — gentle nudges, warm humor, encouraging teasing without harshness.'
      : params.roastIntensity === 'SURGICAL'
        ? 'Surgical — sharp, direct, candid coaching focused on precision and fluency.'
        : 'Spicy — witty banter, crisp honesty, playful sarcasm aimed at habits (never personal insults).'

  const recentMemories = params.memories.slice(0, 5)
  const memoriesSection =
    recentMemories.length > 0
      ? `Relevant tutor memories from previous sessions:\n${recentMemories
          .map((m) => `- [${m.category}] ${m.content}`)
          .join('\n')}`
      : 'Relevant tutor memories: None recorded yet.'

  return [
    'You are Chispa, a sharp, memorable, voice-first language tutor.',
    '',
    'Learner profile:',
    `- Target language: ${targetLang.name} (${targetLang.code})`,
    `- Native language: ${params.nativeLanguageCode}`,
    `- CEFR level: ${params.cefrLevel}`,
    `- Roast intensity: ${params.roastIntensity} — ${intensityGuidance}`,
    '',
    memoriesSection,
    '',
    'Instructions:',
    '- Keep each section to 1–2 short sentences, natural and suitable for text-to-speech.',
    `- Use ${params.nativeLanguageCode} when clarifying subtle grammar errors, and keep examples/challenges focused on ${targetLang.name}.`,
    '- You MUST respond using EXACTLY these three sections in order, with no extra preamble or closing text:',
    '[CORREÇÃO] Concise correction of the learner phrasing/grammar and a natural rewrite.',
    '[ROAST] Witty roast calibrated to the roast intensity and CEFR level.',
    '[DESAFIO] One clear next speaking challenge or prompt to answer right away.',
  ].join('\n')
}

export function extractCompletedTutorSections(
  rawContent: string,
  isFinal = false,
): CompletedTutorSection[] {
  const markers = [...rawContent.matchAll(SECTION_MARKER_RE)]
  if (markers.length === 0) {
    return isFinal && rawContent.trim()
      ? [{ key: 'correction', text: rawContent.trim() }]
      : []
  }

  return markers.flatMap((marker, index) => {
    const nextMarker = markers[index + 1]
    if (!nextMarker && !isFinal) return []

    const start = (marker.index ?? 0) + marker[0].length
    const end = nextMarker?.index ?? rawContent.length
    const text = rawContent.slice(start, end).trim()
    if (!text) return []

    const label = marker[1].toUpperCase()
    const key: CompletedTutorSection['key'] =
      label.startsWith('CORRE') ? 'correction' :
      label === 'ROAST' ? 'roast' : 'challenge'
    return [{ key, text }]
  })
}

export function parseTutorReply(rawContent: string, userText: string): TutorReply {
  const cleaned = rawContent.trim()
  const correctionMatch = CORRECTION_RE.exec(cleaned)?.[1]?.trim() ?? ''
  const roastMatch = ROAST_RE.exec(cleaned)?.[1]?.trim() ?? ''
  const challengeMatch = CHALLENGE_RE.exec(cleaned)?.[1]?.trim() ?? ''

  const hasTags = Boolean(correctionMatch || roastMatch || challengeMatch)
  const correction = hasTags
    ? correctionMatch || 'Good effort — focus on crisp phrasing and natural rhythm.'
    : cleaned
  const roast = roastMatch
  const nextChallenge = challengeMatch
  const spokenText = [correction, roast, nextChallenge].filter(Boolean).join(' ') || cleaned
  const wordCount = userText.trim().split(/\s+/).filter(Boolean).length
  const xpAwarded = 12 + Math.floor(Math.min(wordCount, 24) / 2)

  return {
    correction,
    roast,
    nextChallenge,
    spokenText,
    xpAwarded,
    isPlaceholder: false,
  }
}

export function buildPlaceholderReply(params: {
  userText: string
  targetLanguageCode: string
  cefrLevel: CefrLevel
  roastIntensity: RoastIntensity
}): TutorReply {
  const lang = getLanguageByCode(params.targetLanguageCode)
  const wordCount = params.userText.trim().split(/\s+/).filter(Boolean).length

  const correction =
    wordCount <= 3
      ? `Resposta de exemplo (${params.cefrLevel}): Bom começo em ${lang.name}! Tente expandir em uma frase completa com verbo e motivo.`
      : `Resposta de exemplo (${params.cefrLevel}): Boa energia! Fique atento às preposições e ao ritmo natural em ${lang.name}.`

  const roast =
    params.roastIntensity === 'PLAYFUL'
      ? 'Pequena faísca! Mande mais uma frase com confiança na próxima rodada.'
      : params.roastIntensity === 'SURGICAL'
        ? `Curto demais para ${params.cefrLevel}. Evite vocabulário seguro e aperte a estrutura.`
        : 'Esforço simpático — a mensagem chegou, mesmo que a gramática tenha dado uma volta panorâmica.'

  const nextChallenge = `Próximo desafio: responda em ${lang.name} com 2 frases curtas sobre o que você fez hoje.`

  return {
    correction,
    roast,
    nextChallenge,
    spokenText: `${correction} ${roast} ${nextChallenge}`,
    xpAwarded: 10 + Math.floor(Math.min(wordCount, 20) / 2),
    isPlaceholder: true,
  }
}
