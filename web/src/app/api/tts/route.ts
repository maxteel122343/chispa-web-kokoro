import { NextRequest, NextResponse } from 'next/server'
import { defaultKokoroVoiceForLanguage } from '@/lib/kokoroVoices'
import { requireSupabaseUser } from '@/lib/requireSupabaseUser'

const DEFAULT_KOKORO_URL = 'http://localhost:8880/v1/audio/speech'
const DEFAULT_KOKORO_MODEL = 'kokoro'
const MAX_TEXT_LENGTH = 1200
const KOKORO_FASTAPI_PROVIDER = 'kokoro_fastapi'

function isValidVoice(value: string): boolean {
  return /^[A-Za-z0-9_-]{1,64}$/.test(value)
}

function isValidLanguage(value: string): boolean {
  return /^[A-Za-z]{2,3}(?:-[A-Za-z0-9]{2,8}){0,3}$/.test(value)
}

function isRecord(value: unknown): value is Record<string, unknown> {
  return typeof value === 'object' && value !== null
}

function getVoicesEndpoint(upstreamUrl: string): string {
  const url = new URL(upstreamUrl)
  url.pathname = '/v1/audio/voices'
  url.search = ''
  return url.toString()
}

export async function GET(req: Request) {
  const auth = await requireSupabaseUser(req)
  if (!auth.ok) return auth.response

  const upstreamUrl =
    process.env.KOKORO_FASTAPI_TTS_ENDPOINT?.trim() ||
    process.env.KOKORO_TTS_ENDPOINT?.trim() ||
    process.env.KOKORO_TTS_URL?.trim() ||
    DEFAULT_KOKORO_URL
  const apiKey = process.env.KOKORO_TTS_API_KEY?.trim()

  try {
    const upstream = await fetch(getVoicesEndpoint(upstreamUrl), {
      headers: apiKey ? { Authorization: `Bearer ${apiKey}` } : {},
      signal: AbortSignal.timeout(30_000),
    })

    if (!upstream.ok) {
      console.error(`[tts] Kokoro-FastAPI voices returned HTTP ${upstream.status}`)
      return NextResponse.json(
        { error: `Não foi possível carregar as vozes Kokoro (HTTP ${upstream.status}).` },
        { status: 502 },
      )
    }

    const payload: unknown = await upstream.json()
    const entries = Array.isArray(payload)
      ? payload
      : isRecord(payload) && Array.isArray(payload.voices)
        ? payload.voices
        : null
    const voices = entries
      ?.filter(isRecord)
      .flatMap((entry) => {
        const id = typeof entry.id === 'string' ? entry.id : ''
        if (!isValidVoice(id)) return []
        const name = typeof entry.name === 'string' ? entry.name : id
        return [{ id, name }]
      })

    if (!voices?.length) {
      console.error('[tts] Kokoro-FastAPI returned an invalid voice catalog')
      return NextResponse.json(
        { error: 'O catálogo de vozes Kokoro está vazio ou inválido.' },
        { status: 502 },
      )
    }

    return NextResponse.json(voices, {
      headers: { 'Cache-Control': 'no-store' },
    })
  } catch (error) {
    console.error('[tts] Failed to load Kokoro voice catalog', error)
    return NextResponse.json(
      { error: 'Não foi possível carregar as vozes Kokoro.' },
      { status: 502 },
    )
  }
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

  const text =
    typeof body.text === 'string' ? body.text.trim().slice(0, MAX_TEXT_LENGTH) : ''
  const requestedVoice =
    typeof body.voice === 'string' && body.voice.trim()
      ? body.voice.trim()
      : null
  const language =
    typeof body.language === 'string' && body.language.trim()
      ? body.language.trim()
      : 'en-US'
  const voice = requestedVoice ?? defaultKokoroVoiceForLanguage(language) ?? ''
  const provider =
    body.provider === undefined ? KOKORO_FASTAPI_PROVIDER : body.provider

  if (!text) {
    return NextResponse.json({ error: 'Envie um texto não vazio.' }, { status: 400 })
  }
  if (provider !== KOKORO_FASTAPI_PROVIDER) {
    return NextResponse.json({ error: 'Provedor TTS inválido.' }, { status: 400 })
  }
  if (!isValidVoice(voice)) {
    return NextResponse.json(
      { error: 'Voz inválida ou não disponível para este idioma.' },
      { status: 400 },
    )
  }
  if (!isValidLanguage(language)) {
    return NextResponse.json({ error: 'Idioma inválido.' }, { status: 400 })
  }

  const upstreamUrl =
    process.env.KOKORO_FASTAPI_TTS_ENDPOINT?.trim() ||
    process.env.KOKORO_TTS_ENDPOINT?.trim() ||
    process.env.KOKORO_TTS_URL?.trim() ||
    DEFAULT_KOKORO_URL
  const model =
    process.env.KOKORO_TTS_MODEL?.trim() || DEFAULT_KOKORO_MODEL
  const apiKey = process.env.KOKORO_TTS_API_KEY?.trim()

  try {
    const upstream = await fetch(upstreamUrl, {
      method: 'POST',
      headers: {
        'Content-Type': 'application/json',
        ...(apiKey ? { Authorization: `Bearer ${apiKey}` } : {}),
      },
      body: JSON.stringify({
        model,
        input: text,
        voice,
        language,
        response_format: 'mp3',
      }),
      signal: AbortSignal.timeout(180_000),
    })

    if (!upstream.ok) {
      console.error(
        `[tts] Kokoro-FastAPI returned HTTP ${upstream.status} for voice=${voice}`,
      )
      return NextResponse.json(
        {
          error: `Kokoro-FastAPI indisponível (HTTP ${upstream.status}).`,
        },
        { status: 502 },
      )
    }

    if (!upstream.body) {
      console.error('[tts] Kokoro-FastAPI returned an empty audio response')
      return NextResponse.json(
        { error: 'Kokoro-FastAPI retornou áudio vazio.' },
        { status: 502 },
      )
    }

    const contentType = upstream.headers.get('content-type')
    const audioType =
      contentType?.startsWith('audio/mpeg') ||
      contentType?.startsWith('audio/wav')
        ? contentType
        : 'audio/mpeg'

    return new NextResponse(upstream.body, {
      status: 200,
      headers: {
        'Content-Type': audioType,
        'Cache-Control': 'no-store',
      },
    })
  } catch (error) {
    console.error('[tts] Kokoro request failed', error)
    return NextResponse.json(
      { error: 'Kokoro-FastAPI indisponível.' },
      { status: 502 },
    )
  }
}
