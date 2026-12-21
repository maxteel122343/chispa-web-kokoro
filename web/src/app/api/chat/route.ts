import { NextRequest, NextResponse } from 'next/server'
import {
  buildPlaceholderReply,
  buildSystemPrompt,
  parseTutorReply,
  QWEN_CHAT_ENDPOINT,
  QWEN_MODEL,
} from '@/lib/tutorPrompt'
import {
  CEFR_LEVELS,
  CefrLevel,
  DEFAULT_TARGET_CODE,
  RemoteTutorMemory,
  RoastIntensity,
} from '@/lib/types'
import { requireSupabaseUser } from '@/lib/requireSupabaseUser'

const VALID_INTENSITIES: RoastIntensity[] = ['PLAYFUL', 'SPICY', 'SURGICAL']
const MAX_COMPLETION_MESSAGES = 4
const MAX_COMPLETION_CHARS = 12_000
const MAX_MEMORIES_IN_PROMPT = 4
const MAX_TOKENS_DYNAMIC = 200
const MAX_TOKENS_TUTOR = 260

type ResponseMode = 'dynamic' | 'tutor'

function parseResponseMode(value: unknown): ResponseMode {
  return value === 'tutor' ? 'tutor' : 'dynamic'
}

function maxTokensForMode(mode: ResponseMode): number {
  return mode === 'tutor' ? MAX_TOKENS_TUTOR : MAX_TOKENS_DYNAMIC
}

function buildDynamicSystemPrompt(params: {
  targetLanguageCode: string
  nativeLanguageCode: string
  cefrLevel: CefrLevel
  roastIntensity: RoastIntensity
  memories: Pick<RemoteTutorMemory, 'category' | 'content'>[]
}): string {
  const memoryLines = params.memories.slice(0, MAX_MEMORIES_IN_PROMPT).map((m) => `- [${m.category}] ${m.content}`)
  const memoriesBlock = memoryLines.length ? `Memories:\n${memoryLines.join('\n')}` : ''
  return [
    `You are Chispa, a witty, natural voice-first language tutor.`,
    `Target language: ${params.targetLanguageCode} (CEFR ${params.cefrLevel}). Native: ${params.nativeLanguageCode}. Roast: ${params.roastIntensity}.`,
    `Style: Dynamic conversation. Reply naturally in 2-3 short sentences suitable for speech.`,
    `Correct a mistake briefly ONLY when genuinely useful; otherwise keep the conversation flowing naturally.`,
    `Do NOT use [CORREÇÃO], [ROAST], or [DESAFIO] tags.`,
    memoriesBlock,
  ]
    .filter(Boolean)
    .join('\n')
}

function createSsePassthroughResponse(upstream: Response): NextResponse {
  if (!upstream.body) {
    return NextResponse.json(
      { error: 'O serviço de IA retornou uma resposta vazia.' },
      { status: 502 },
    )
  }
  return new NextResponse(upstream.body, {
    status: 200,
    headers: {
      'Content-Type': 'text/event-stream; charset=utf-8',
      'Cache-Control': 'no-cache, no-transform',
      Connection: 'keep-alive',
    },
  })
}

type CompletionMessage = {
  role: 'system' | 'user'
  content: string
}

function isValidApiKey(value: string | undefined): value is string {
  if (!value) return false
  const trimmed = value.trim()
  return (
    trimmed.length > 0 &&
    trimmed !== 'QWEN_API_KEY_DEFAULT_VALUE' &&
    !trimmed.startsWith('YOUR_')
  )
}

function parseCompletionMessages(value: unknown): CompletionMessage[] | null {
  if (!Array.isArray(value) || value.length < 2 || value.length > MAX_COMPLETION_MESSAGES) {
    return null
  }

  const messages: CompletionMessage[] = []
  let totalLength = 0
  for (const item of value) {
    if (
      !item ||
      typeof item !== 'object' ||
      !('role' in item) ||
      !('content' in item) ||
      (item.role !== 'system' && item.role !== 'user') ||
      typeof item.content !== 'string' ||
      !item.content.trim()
    ) {
      return null
    }

    totalLength += item.content.length
    if (totalLength > MAX_COMPLETION_CHARS) return null
    messages.push({ role: item.role, content: item.content.trim() })
  }

  if (messages[0]?.role !== 'system' || !messages.some((message) => message.role === 'user')) {
    return null
  }
  return messages
}

export async function POST(req: NextRequest) {
  const auth = await requireSupabaseUser(req)
  if (!auth.ok) return auth.response

  let body: Record<string, unknown>
  try {
    body = (await req.json()) as Record<string, unknown>
  } catch {
    return NextResponse.json({ error: 'JSON inválido.' }, { status: 400 })
  }

  if (body.mode === 'completion') {
    const messages = parseCompletionMessages(body.messages)
    const temperature =
      typeof body.temperature === 'number' && Number.isFinite(body.temperature)
        ? body.temperature
        : null
    const wantsStream = body.stream === true
    const hasExplicitResponseMode = body.responseMode === 'dynamic' || body.responseMode === 'tutor'
    const responseMode = parseResponseMode(body.responseMode)
    if (!messages || temperature === null || temperature < 0 || temperature > 1.5) {
      return NextResponse.json({ error: 'Solicitação de IA inválida.' }, { status: 400 })
    }

    const apiKey = process.env.QWEN_API_KEY
    if (!isValidApiKey(apiKey)) {
      return NextResponse.json(
        { error: 'O serviço de IA não está configurado.' },
        { status: 503 },
      )
    }

    const serverMaxTokens =
      wantsStream || hasExplicitResponseMode ? maxTokensForMode(responseMode) : undefined

    try {
      const upstream = await fetch(QWEN_CHAT_ENDPOINT, {
        method: 'POST',
        headers: {
          Authorization: `Bearer ${apiKey.trim()}`,
          'Content-Type': 'application/json',
        },
        body: JSON.stringify({
          model: QWEN_MODEL,
          temperature,
          messages,
          ...(serverMaxTokens ? { max_tokens: serverMaxTokens } : {}),
          ...(wantsStream ? { stream: true } : {}),
        }),
        signal: AbortSignal.timeout(40_000),
      })

      if (!upstream.ok) {
        console.error(`[chat] Qwen returned HTTP ${upstream.status} for completion mode`)
        return NextResponse.json(
          { error: 'O serviço de IA está indisponível.' },
          { status: 502 },
        )
      }

      if (wantsStream) {
        return createSsePassthroughResponse(upstream)
      }

      const data: unknown = await upstream.json()
      const content =
        typeof data === 'object' &&
        data !== null &&
        'choices' in data &&
        Array.isArray(data.choices) &&
        typeof data.choices[0] === 'object' &&
        data.choices[0] !== null &&
        'message' in data.choices[0] &&
        typeof data.choices[0].message === 'object' &&
        data.choices[0].message !== null &&
        'content' in data.choices[0].message &&
        typeof data.choices[0].message.content === 'string'
          ? data.choices[0].message.content.trim()
          : ''
      if (!content) {
        console.error('[chat] Qwen returned an empty completion')
        return NextResponse.json(
          { error: 'O serviço de IA retornou uma resposta vazia.' },
          { status: 502 },
        )
      }

      return NextResponse.json({ completion: content })
    } catch (error) {
      console.error('[chat] Qwen completion request failed', error)
      return NextResponse.json(
        { error: 'O serviço de IA está indisponível.' },
        { status: 502 },
      )
    }
  }

  const userText = typeof body.userText === 'string' ? body.userText.trim().slice(0, 1200) : ''
  if (!userText) {
    return NextResponse.json({ error: 'Envie uma mensagem não vazia.' }, { status: 400 })
  }

  const targetLanguageCode =
    typeof body.targetLanguageCode === 'string' && body.targetLanguageCode.trim()
      ? body.targetLanguageCode.trim().slice(0, 12)
      : DEFAULT_TARGET_CODE

  const nativeLanguageCode =
    typeof body.nativeLanguageCode === 'string' && body.nativeLanguageCode.trim()
      ? body.nativeLanguageCode.trim().slice(0, 12)
      : 'pt-BR'

  const rawLevel = typeof body.cefrLevel === 'string' ? body.cefrLevel.toUpperCase() : 'A1'
  const cefrLevel: CefrLevel = CEFR_LEVELS.includes(rawLevel as CefrLevel)
    ? (rawLevel as CefrLevel)
    : 'A1'

  const rawIntensity =
    typeof body.roastIntensity === 'string' ? body.roastIntensity.toUpperCase() : 'SPICY'
  const roastIntensity: RoastIntensity = VALID_INTENSITIES.includes(rawIntensity as RoastIntensity)
    ? (rawIntensity as RoastIntensity)
    : 'SPICY'

  const wantsStream = body.stream === true
  const responseMode = parseResponseMode(body.responseMode)

  const rawMemories = Array.isArray(body.memories) ? body.memories : []
  const memories: Pick<RemoteTutorMemory, 'category' | 'content'>[] = rawMemories
    .slice(0, MAX_MEMORIES_IN_PROMPT)
    .filter(
      (item): item is { category: RemoteTutorMemory['category']; content: string } =>
        Boolean(item) &&
        typeof item === 'object' &&
        typeof (item as { content?: unknown }).content === 'string'
    )
    .map((m) => ({
      category: m.category ?? 'PROGRESS',
      content: m.content.trim().slice(0, 240),
    }))

  const apiKey = process.env.QWEN_API_KEY
  if (!isValidApiKey(apiKey)) {
    return NextResponse.json(
      buildPlaceholderReply({
        userText,
        targetLanguageCode,
        cefrLevel,
        roastIntensity,
      })
    )
  }

  try {
    const systemPrompt =
      responseMode === 'tutor'
        ? buildSystemPrompt({
            targetLanguageCode,
            nativeLanguageCode,
            cefrLevel,
            roastIntensity,
            memories,
          })
        : buildDynamicSystemPrompt({
            targetLanguageCode,
            nativeLanguageCode,
            cefrLevel,
            roastIntensity,
            memories,
          })

    const upstream = await fetch(QWEN_CHAT_ENDPOINT, {
      method: 'POST',
      headers: {
        Authorization: `Bearer ${apiKey.trim()}`,
        'Content-Type': 'application/json',
      },
      body: JSON.stringify({
        model: QWEN_MODEL,
        temperature: roastIntensity === 'SPICY' ? 0.85 : roastIntensity === 'SURGICAL' ? 0.65 : 0.75,
        max_tokens: maxTokensForMode(responseMode),
        ...(wantsStream ? { stream: true } : {}),
        messages: [
          { role: 'system', content: systemPrompt },
          { role: 'user', content: userText },
        ],
      }),
      signal: AbortSignal.timeout(40_000),
    })

    if (!upstream.ok) {
      return NextResponse.json(
        buildPlaceholderReply({
          userText,
          targetLanguageCode,
          cefrLevel,
          roastIntensity,
        })
      )
    }

    if (wantsStream) {
      return createSsePassthroughResponse(upstream)
    }

    const data = (await upstream.json()) as {
      choices?: { message?: { content?: string } }[]
    }
    const content = data.choices?.[0]?.message?.content?.trim()
    if (!content) {
      return NextResponse.json(
        buildPlaceholderReply({
          userText,
          targetLanguageCode,
          cefrLevel,
          roastIntensity,
        })
      )
    }

    if (responseMode === 'dynamic') {
      return NextResponse.json({
        correction: '',
        roast: '',
        nextChallenge: '',
        spokenText: content,
        xpAwarded: 12,
        isPlaceholder: false,
        responseMode: 'dynamic',
      })
    }

    return NextResponse.json(parseTutorReply(content, userText))
  } catch {
    return NextResponse.json(
      buildPlaceholderReply({
        userText,
        targetLanguageCode,
        cefrLevel,
        roastIntensity,
      })
    )
  }
}
