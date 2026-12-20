import { NextRequest, NextResponse } from 'next/server'
import { createClient } from '@supabase/supabase-js'
import {
  buildPlaceholderReply,
  buildSystemPrompt,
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

const VALID_INTENSITIES: RoastIntensity[] = ['PLAYFUL', 'SPICY', 'SURGICAL']

function isValidApiKey(value: string | undefined): value is string {
  if (!value) return false
  const trimmed = value.trim()
  return (
    trimmed.length > 0 &&
    trimmed !== 'QWEN_API_KEY_DEFAULT_VALUE' &&
    !trimmed.startsWith('YOUR_')
  )
}

export async function POST(req: NextRequest) {
  let body: Record<string, unknown>
  try {
    body = (await req.json()) as Record<string, unknown>
  } catch {
    return NextResponse.json({ error: 'JSON inválido.' }, { status: 400 })
  }

  // If Supabase is configured and the caller supplied a Bearer token, verify it server-side.
  const supabaseUrl = process.env.NEXT_PUBLIC_SUPABASE_URL?.trim()
  const supabaseAnonKey = process.env.NEXT_PUBLIC_SUPABASE_ANON_KEY?.trim()
  const authHeader = req.headers.get('authorization')
  if (authHeader && supabaseUrl?.startsWith('https://') && supabaseAnonKey) {
    const token = authHeader.replace(/^Bearer\s+/i, '').trim()
    if (!token) {
      return NextResponse.json({ error: 'Token inválido.' }, { status: 401 })
    }
    const authClient = createClient(supabaseUrl, supabaseAnonKey)
    const { error } = await authClient.auth.getUser(token)
    if (error) {
      return NextResponse.json({ error: 'Sessão inválida ou expirada.' }, { status: 401 })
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

  const rawMemories = Array.isArray(body.memories) ? body.memories : []
  const memories: Pick<RemoteTutorMemory, 'category' | 'content'>[] = rawMemories
    .slice(0, 5)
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
    const systemPrompt = buildSystemPrompt({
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
        stream: true,
        max_tokens: 280,
        temperature: roastIntensity === 'SPICY' ? 0.85 : roastIntensity === 'SURGICAL' ? 0.65 : 0.75,
        messages: [
          { role: 'system', content: systemPrompt },
          { role: 'user', content: userText },
        ],
      }),
      signal: AbortSignal.timeout(40_000),
    })

    if (!upstream.ok) {
      console.error(`[chat] Qwen returned HTTP ${upstream.status}`)
      return NextResponse.json(
        buildPlaceholderReply({
          userText,
          targetLanguageCode,
          cefrLevel,
          roastIntensity,
        })
      )
    }

    if (!upstream.body) {
      console.error('[chat] Qwen returned an empty streaming response')
      return NextResponse.json(
        buildPlaceholderReply({
          userText,
          targetLanguageCode,
          cefrLevel,
          roastIntensity,
        })
      )
    }

    return new Response(upstream.body, {
      status: 200,
      headers: {
        'Content-Type': 'text/event-stream; charset=utf-8',
        'Cache-Control': 'no-cache, no-transform',
        Connection: 'keep-alive',
        'X-Accel-Buffering': 'no',
      },
    })
  } catch (error) {
    console.error('[chat] Qwen streaming request failed', error)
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
