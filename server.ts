import fs from 'node:fs'
import path from 'node:path'
import express, { type Request, type Response } from 'express'

// Load .env / .env.local without external dotenv dependency
function loadEnvFile(fileName: string): void {
  const fullPath = path.resolve(process.cwd(), fileName)
  if (!fs.existsSync(fullPath)) return
  const content = fs.readFileSync(fullPath, 'utf8')
  for (const rawLine of content.split(/\r?\n/)) {
    const line = rawLine.trim()
    if (!line || line.startsWith('#')) continue
    const eqIdx = line.indexOf('=')
    if (eqIdx <= 0) continue
    const key = line.slice(0, eqIdx).trim()
    let val = line.slice(eqIdx + 1).trim()
    if (
      (val.startsWith('"') && val.endsWith('"')) ||
      (val.startsWith("'") && val.endsWith("'"))
    ) {
      val = val.slice(1, -1)
    }
    if (process.env[key] === undefined || process.env[key] === '') {
      process.env[key] = val
    }
  }
}

loadEnvFile('.env')
loadEnvFile('.env.local')

const PORT = Number(process.env.PORT || 3000)
const QWEN_BASE_URL = 'https://api.uncensoredllm.ai/v1/chat/completions'
const QWEN_MODEL = 'qwen4-35b-a3b-uncensored'
const DEFAULT_KOKORO_ENDPOINT = 'https://seeker-zone-70-lindu.hf.space/v1/audio/speech'

function isConfiguredKey(raw?: string): boolean {
  if (!raw) return false
  const trimmed = raw.trim()
  return (
    trimmed.length > 0 &&
    !trimmed.toUpperCase().includes('DEFAULT_VALUE') &&
    !trimmed.toUpperCase().startsWith('YOUR_')
  )
}

function getQwenKey(): string {
  return process.env.QWEN_API_KEY?.trim() ?? ''
}

function getKokoroSpeechEndpoint(): string {
  return (
    process.env.KOKORO_FASTAPI_TTS_ENDPOINT?.trim() ||
    process.env.KOKORO_TTS_ENDPOINT?.trim() ||
    process.env.KOKORO_TTS_URL?.trim() ||
    DEFAULT_KOKORO_ENDPOINT
  )
}

function getKokoroVoicesEndpoint(): string {
  const speechUrl = getKokoroSpeechEndpoint()
  if (speechUrl.endsWith('/v1/audio/speech')) {
    return speechUrl.replace(/\/v1\/audio\/speech$/, '/v1/audio/voices')
  }
  if (speechUrl.endsWith('/api/tts')) {
    return speechUrl
  }
  try {
    const parsed = new URL(speechUrl)
    return `${parsed.origin}/v1/audio/voices`
  } catch {
    return speechUrl
  }
}

interface ChatPayload {
  userText: string
  targetLanguageCode: string
  targetLanguageName: string
  nativeLanguageCode: string
  nativeLanguageName: string
  cefrLevel: string
  roastIntensity: 'PLAYFUL' | 'SPICY' | 'SURGICAL'
  conversationMode?: boolean
  isNudge?: boolean
  recentHistory?: Array<{ role: 'user' | 'assistant'; content: string }>
  activeSituation?: {
    title: string
    category: string
    scenario: string
    role: string
    objective: string
  } | null
  grammarContext?: {
    topicTitle: string
    cefrLevel: string
    score: number
    totalQuestions: number
    summary: string
  } | null
  memories?: Array<{ category: string; content: string }>
}

function buildSystemPrompt(p: ChatPayload): string {
  const intensityGuidance =
    p.roastIntensity === 'PLAYFUL'
      ? 'Playful — gentle nudges, warm humor, encouraging teasing without harshness.'
      : p.roastIntensity === 'SURGICAL'
        ? 'Surgical — sharp, direct, unapologetically candid coaching focused on precision and fluency.'
        : 'Spicy — witty banter, crisp honesty, playful sarcasm aimed at habits (never personal insults).'

  const situationSection = p.activeSituation
    ? `Active roleplay situation:\n- Title: ${p.activeSituation.title} (${p.activeSituation.category})\n- Scenario: ${p.activeSituation.scenario}\n- Your role: ${p.activeSituation.role}\n- Learner objective: ${p.activeSituation.objective}\nKeep your roast and challenge grounded in this roleplay.`
    : 'Active roleplay situation: None (free speaking practice).'

  const grammarSection = p.grammarContext
    ? `Active grammar voice continuation:\n- Topic: ${p.grammarContext.topicTitle} (${p.grammarContext.cefrLevel})\n- Recent quiz score: ${p.grammarContext.score}/${p.grammarContext.totalQuestions}\n- Rule focus: ${p.grammarContext.summary}\nActively test this exact grammar pattern in every [DESAFIO] and call out slips on it in [CORREÇÃO].`
    : 'Active grammar voice continuation: None.'

  const recentMemories = (p.memories ?? []).slice(0, 10)
  const memoriesSection =
    recentMemories.length > 0
      ? `Relevant tutor memories from previous sessions:\n${recentMemories.map((m) => `- [${m.category}] ${m.content}`).join('\n')}`
      : 'Relevant tutor memories: None recorded yet.'

  const liveConvInstructions = p.conversationMode
    ? [
        '- LIVE CONVERSATION MODE IS ON: Act like a real, sharp, high-energy speaking partner — NOT a polite turn-by-turn form.',
        '- Be direct, reactive, punchy, and playfully pushy. Jump straight into what they just said, challenge excuses, cut hesitation, and keep momentum high.',
        '- Keep EACH section to 1 short spoken sentence (max ~15-20 words per section) so audio plays fast and the learner can interrupt you naturally.',
        '- Ask provocative, specific follow-ups that force an immediate reaction — do NOT give generic textbook prompts.',
        p.isNudge
          ? '- The learner just went silent too long! Interrupt playfully and directly to pull them back into speaking right now.'
          : '- Reference the ongoing conversation history naturally so it feels continuous and alive.',
      ]
    : [
        '- Give concise, punchy coaching suitable to be read aloud by text-to-speech.',
        '- Reference the ongoing conversation history naturally when present.',
      ]

  return [
    'You are Chispa, a sharp, memorable, witty, voice-first language tutor.',
    'Learner profile:',
    `- Target language: ${p.targetLanguageName} (${p.targetLanguageCode})`,
    `- Native language: ${p.nativeLanguageName} (${p.nativeLanguageCode})`,
    `- CEFR level: ${p.cefrLevel}`,
    `- Roast intensity: ${p.roastIntensity} — ${intensityGuidance}`,
    situationSection,
    grammarSection,
    memoriesSection,
    'Instructions:',
    ...liveConvInstructions,
    `- Use ${p.nativeLanguageName} briefly only when clarifying subtle grammar slips; speak mostly in ${p.targetLanguageName}.`,
    '- Never skip the roast or the challenge; make the learner react and improve.',
    '- You MUST respond using EXACTLY these three sections in order, with no extra preamble or closing text:',
    "[CORREÇÃO] Concise correction of the learner's phrasing/grammar and one natural rewrite (or quick callout if they went silent).",
    '[ROAST] Direct, witty, cheeky spark calibrated to intensity and CEFR level.',
    '[DESAFIO] One sharp, immediate spoken push or follow-up question to answer right now.',
  ].join('\n')
}

function parseTutorReply(rawContent: string, p: ChatPayload) {
  const cleaned = rawContent.trim()
  const corrMatch = cleaned.match(
    /\[CORRE(?:ÇÃO|CAO|CTION)]\s*:?\s*([\s\S]*?)(?=\s*\[(?:ROAST|DESAFIO|CHALLENGE)]|\s*$)/i,
  )
  const roastMatch = cleaned.match(
    /\[ROAST]\s*:?\s*([\s\S]*?)(?=\s*\[(?:CORRE(?:ÇÃO|CAO|CTION)|DESAFIO|CHALLENGE)]|\s*$)/i,
  )
  const challMatch = cleaned.match(
    /\[(?:DESAFIO|CHALLENGE)]\s*:?\s*([\s\S]*?)(?=\s*\[(?:CORRE(?:ÇÃO|CAO|CTION)|ROAST)]|\s*$)/i,
  )

  const extractedCorrection = corrMatch?.[1]?.trim() ?? ''
  const extractedRoast = roastMatch?.[1]?.trim() ?? ''
  const extractedChallenge = challMatch?.[1]?.trim() ?? ''
  const hasTags = Boolean(extractedCorrection || extractedRoast || extractedChallenge)

  const correction = hasTags
    ? extractedCorrection || 'Solid attempt — keep focusing on natural phrasing and rhythm.'
    : cleaned
  const roast = extractedRoast
  const nextChallenge = extractedChallenge
  const spokenText = [correction, roast, nextChallenge].filter(Boolean).join(' ') || cleaned
  const wordCount = p.userText.trim().split(/\s+/).filter(Boolean).length
  const xpAwarded = p.isNudge
    ? 0
    : 12 + Math.floor(Math.min(wordCount, 24) / 2) + (p.activeSituation || p.grammarContext ? 5 : 0)

  return {
    correction,
    roast,
    nextChallenge,
    spokenText,
    xpAwarded,
    isPlaceholder: false,
    memorySuggestion: null,
  }
}

function buildLocalFallbackReply(p: ChatPayload) {
  if (p.isNudge) {
    const correction = `No excuses — silence doesn't improve your ${p.targetLanguageName}!`
    const roast =
      p.roastIntensity === 'PLAYFUL'
        ? "Hey, you zoned out on me! I'm still right here waiting."
        : p.roastIntensity === 'SURGICAL'
          ? 'Dead air loses the conversation. Answer before you overthink.'
          : 'Hello? Earth to student — did your grammar just crash?'
    const nextChallenge = `Give me literally one honest sentence in ${p.targetLanguageName} about what's stopping you right now.`
    return {
      correction,
      roast,
      nextChallenge,
      spokenText: [correction, roast, nextChallenge].join(' '),
      xpAwarded: 0,
      isPlaceholder: true,
      memorySuggestion: null,
    }
  }

  const userText = p.userText.trim()
  const wordCount = userText.split(/\s+/).filter(Boolean).length
  const sceneTag = p.activeSituation
    ? ` (${p.activeSituation.title})`
    : p.grammarContext
      ? ` (${p.grammarContext.topicTitle})`
      : ''
  const memoryTag =
    (p.memories?.length ?? 0) > 0
      ? " (I still remember your notes, don't think I forgot.)"
      : ''

  const correction =
    wordCount === 0
      ? `Sample note: I didn't catch any words yet — try giving me one full thought in ${p.targetLanguageName}.`
      : p.grammarContext
        ? `Sample note (${p.grammarContext.topicTitle}, ${p.cefrLevel}): Good attempt on "${userText}". Check verb agreement and tense consistency for this topic.`
        : wordCount <= 3
          ? `Sample note (${p.cefrLevel}): Clear start with "${userText}". Try expanding it into a full clause with a verb and a quick reason.`
          : userText.endsWith('?')
            ? `Sample note (${p.cefrLevel}): Nice question! In natural ${p.targetLanguageName}, keep the verb tense consistent and drop any extra filler words.`
            : `Sample note (${p.cefrLevel}): Good energy on "${userText}". Watch preposition choices and keep your sentence cadence crisp and direct.`

  const roast =
    p.roastIntensity === 'PLAYFUL'
      ? wordCount <= 3
        ? `Tiny spark${sceneTag}! Give me a little more fuel next time — I know you've got another sentence hiding in there.${memoryTag}`
        : `Hey, not bad at all${sceneTag}! A few wobbles, sure, but I love the confidence.${memoryTag}`
      : p.roastIntensity === 'SURGICAL'
        ? wordCount <= 3
          ? `Three words won't survive a real conversation${sceneTag}. Commit to a complete clause with natural pacing.${memoryTag}`
          : `Passable${sceneTag}, but you're leaning on safe vocabulary instead of pushing for ${p.cefrLevel} precision. Tighten the structure.${memoryTag}`
        : wordCount <= 3
          ? `Oh, minimalist poetry${sceneTag}? Bold choice, Shakespeare — try using at least one full sentence on the next turn.${memoryTag}`
          : ['B2', 'C1', 'C2'].includes(p.cefrLevel)
            ? `Solid try${sceneTag}, though that phrasing sounded slightly like a textbook wearing a disguise. Loosen it up!${memoryTag}`
            : `Cute effort${sceneTag}! The meaning landed safely — even if the grammar took a scenic detour to get there.${memoryTag}`

  const topMemory = p.memories?.[0]?.content
  const nextChallenge = p.activeSituation
    ? `Next turn (${p.activeSituation.role}): Stay in character and accomplish this — ${p.activeSituation.objective}`
    : p.grammarContext
      ? `Next challenge (${p.grammarContext.topicTitle}): Say one natural ${p.targetLanguageName} sentence using this rule correctly — no hesitation!`
      : topMemory
        ? `Next challenge (${p.cefrLevel}): Answer again in ${p.targetLanguageName} with 2 crisp sentences while keeping this goal in mind: "${topMemory}".`
        : ['A1', 'A2'].includes(p.cefrLevel)
          ? `Next challenge: Reply in ${p.targetLanguageName} with two short sentences — what did you do today, and how did it feel? (Tip: skip translating from ${p.nativeLanguageName} word-for-word.)`
          : `Next challenge: Pitch one opinion in ${p.targetLanguageName} in 20 seconds using a contrast connector (like 'however' or 'even though') and zero filler words.`

  const xpAwarded =
    12 + Math.floor(Math.min(wordCount, 24) / 2) + (p.activeSituation || p.grammarContext ? 5 : 0)

  return {
    correction,
    roast,
    nextChallenge,
    spokenText: [correction, roast, nextChallenge].join(' '),
    xpAwarded,
    isPlaceholder: true,
    memorySuggestion: null,
  }
}

function buildFallbackFlashcards(topic: string, count: number, langName: string, cefrLevel: string, nativeCode: string) {
  const safeTopic = topic.trim() || 'Everyday speaking'
  const templates = [
    { word: `${safeTopic} — opener`, definition: `Sample ${langName} (${cefrLevel}) phrase to start talking about ${safeTopic}.`, translation: `Sample starter (${nativeCode})`, exampleSentence: `When it comes to ${safeTopic}, here is how I usually see it.` },
    { word: `${safeTopic} — nuance`, definition: `Sample connector to contrast ideas while discussing ${safeTopic}.`, translation: 'On the other hand', exampleSentence: `On the one hand, ${safeTopic} sounds easy; on the other, timing matters.` },
    { word: `${safeTopic} — follow-up`, definition: `Sample question keeping a conversation about ${safeTopic} alive.`, translation: 'What about you?', exampleSentence: `That works for me — how do you normally handle ${safeTopic}?` },
    { word: `${safeTopic} — idiom`, definition: `Sample idiomatic cue (${cefrLevel}) to sound less textbook on ${safeTopic}.`, translation: 'Long story short', exampleSentence: `Long story short, practicing ${safeTopic} out loud beats memorising lists.` },
    { word: `${safeTopic} — reaction`, definition: `Sample natural agreement reaction for ${safeTopic} roleplays.`, translation: 'Fair point', exampleSentence: `Fair point — I hadn't looked at ${safeTopic} from that angle.` },
    { word: `${safeTopic} — clarification`, definition: `Sample polite way to buy thinking time during ${safeTopic}.`, translation: 'Let me rephrase that', exampleSentence: `Let me rephrase that so my point about ${safeTopic} is clearer.` },
    { word: `${safeTopic} — closer`, definition: `Sample wrap-up expression to finish a ${safeTopic} turn cleanly.`, translation: 'Sounds like a plan', exampleSentence: `Sounds like a plan — let's revisit ${safeTopic} tomorrow.` },
    { word: `${safeTopic} — emphasis`, definition: `Sample emphasis marker suited to ${cefrLevel} learners.`, translation: 'What really stands out', exampleSentence: `What really stands out about ${safeTopic} is how quickly rhythm improves.` },
  ]
  return templates.slice(0, Math.max(1, Math.min(8, count)))
}

async function callQwen(
  messages: Array<{ role: string; content: string }>,
  temperature: number,
  maxTokens = 450,
): Promise<string | null> {
  const apiKey = getQwenKey()
  if (!isConfiguredKey(apiKey)) return null
  const controller = new AbortController()
  const timeout = setTimeout(() => controller.abort(), 35_000)
  try {
    const resp = await fetch(QWEN_BASE_URL, {
      method: 'POST',
      headers: {
        'Content-Type': 'application/json',
        Authorization: `Bearer ${apiKey}`,
      },
      body: JSON.stringify({
        model: QWEN_MODEL,
        messages,
        temperature,
        max_tokens: maxTokens,
      }),
      signal: controller.signal,
    })
    if (!resp.ok) return null
    const data = (await resp.json()) as {
      choices?: Array<{ message?: { content?: string } }>
    }
    const content = data.choices?.[0]?.message?.content?.trim()
    return content || null
  } catch {
    return null
  } finally {
    clearTimeout(timeout)
  }
}

async function startServer() {
  const app = express()
  app.use(express.json({ limit: '1mb' }))

  app.get('/api/config', (_req: Request, res: Response) => {
    res.json({
      liveAiEnabled: isConfiguredKey(getQwenKey()),
      supabaseUrl: process.env.VITE_SUPABASE_URL || process.env.SUPABASE_URL || '',
      supabaseAnonKey: process.env.VITE_SUPABASE_ANON_KEY || process.env.SUPABASE_ANON_KEY || '',
      kokoroConfigured: true,
    })
  })

  app.post('/api/chat', async (req: Request, res: Response) => {
    const body = req.body as Partial<ChatPayload>
    if (!body || typeof body.userText !== 'string') {
      res.status(400).json({ error: 'userText is required' })
      return
    }
    const payload: ChatPayload = {
      userText: body.userText,
      targetLanguageCode: body.targetLanguageCode || 'en-GB',
      targetLanguageName: body.targetLanguageName || 'English (UK)',
      nativeLanguageCode: body.nativeLanguageCode || 'en',
      nativeLanguageName: body.nativeLanguageName || 'English',
      cefrLevel: body.cefrLevel || 'A1',
      roastIntensity:
        body.roastIntensity === 'PLAYFUL' || body.roastIntensity === 'SURGICAL'
          ? body.roastIntensity
          : 'SPICY',
      conversationMode: Boolean(body.conversationMode),
      isNudge: Boolean(body.isNudge),
      recentHistory: Array.isArray(body.recentHistory)
        ? body.recentHistory
            .filter((m) => m && (m.role === 'user' || m.role === 'assistant') && typeof m.content === 'string')
            .slice(-10)
        : [],
      activeSituation: body.activeSituation ?? null,
      grammarContext: body.grammarContext ?? null,
      memories: Array.isArray(body.memories) ? body.memories : [],
    }

    const temperature =
      payload.roastIntensity === 'PLAYFUL'
        ? 0.75
        : payload.roastIntensity === 'SURGICAL'
          ? 0.65
          : 0.85

    const historyMessages = (payload.recentHistory ?? []).map((m) => ({
      role: m.role,
      content: m.content.slice(0, 400),
    }))

    const raw = await callQwen(
      [
        { role: 'system', content: buildSystemPrompt(payload) },
        ...historyMessages,
        {
          role: 'user',
          content: payload.isNudge
            ? '(The learner paused in silence for several seconds. Jump in right now and push them to speak!)'
            : payload.userText.trim(),
        },
      ],
      temperature,
      payload.conversationMode ? 220 : 450,
    )

    if (!raw) {
      res.json(buildLocalFallbackReply(payload))
      return
    }

    res.json(parseTutorReply(raw, payload))
  })

  app.post('/api/flashcards', async (req: Request, res: Response) => {
    const { topic, count, targetLanguageCode, targetLanguageName, nativeLanguageCode, nativeLanguageName, cefrLevel } =
      req.body as {
        topic?: string
        count?: number
        targetLanguageCode?: string
        targetLanguageName?: string
        nativeLanguageCode?: string
        nativeLanguageName?: string
        cefrLevel?: string
      }

    const safeTopic = (topic ?? 'Everyday speaking').trim() || 'Everyday speaking'
    const safeCount = Math.max(1, Math.min(8, Number(count) || 4))
    const langCode = targetLanguageCode || 'en-GB'
    const langName = targetLanguageName || 'English (UK)'
    const nativeCode = nativeLanguageCode || 'en'
    const nativeName = nativeLanguageName || 'English'
    const level = cefrLevel || 'A1'

    const systemPrompt = [
      'You are Chispa, a language tutor generating spaced-repetition flashcards.',
      `Return ONLY a valid JSON array with exactly ${safeCount} objects (no markdown, no explanation).`,
      'Each object must have string keys: "word", "definition", "translation", "exampleSentence".',
      `- Target language: ${langName} (${langCode}), CEFR level: ${level}.`,
      `- Translation/explanation language: ${nativeName} (${nativeCode}).`,
      `- Keep words, definitions, and natural examples tailored to CEFR ${level}.`,
    ].join('\n')

    const raw = await callQwen(
      [
        { role: 'system', content: systemPrompt },
        { role: 'user', content: `Topic: ${safeTopic}` },
      ],
      0.6,
    )

    if (raw) {
      try {
        const cleaned = raw.replace(/^```json\s*/i, '').replace(/^```\s*/i, '').replace(/```\s*$/, '').trim()
        const arrMatch = cleaned.match(/\[[\s\S]*\]/)
        const parsed = JSON.parse(arrMatch ? arrMatch[0] : cleaned)
        if (Array.isArray(parsed) && parsed.length > 0) {
          const valid = parsed
            .filter(
              (item): item is { word: string; definition: string; translation: string; exampleSentence: string } =>
                Boolean(item && typeof item.word === 'string' && item.word.trim()),
            )
            .slice(0, safeCount)
            .map((item) => ({
              word: item.word.trim(),
              definition: String(item.definition ?? '').trim(),
              translation: String(item.translation ?? '').trim(),
              exampleSentence: String(item.exampleSentence ?? '').trim(),
            }))
          if (valid.length > 0) {
            res.json({ cards: valid, isPlaceholder: false })
            return
          }
        }
      } catch {
        // Fall through to local sample generator
      }
    }

    res.json({
      cards: buildFallbackFlashcards(safeTopic, safeCount, langName, level, nativeCode),
      isPlaceholder: true,
    })
  })

  // Kokoro-FastAPI voice catalog proxy (GET /api/tts)
  app.get('/api/tts', async (_req: Request, res: Response) => {
    const endpoint = getKokoroVoicesEndpoint()
    const apiKey = process.env.KOKORO_TTS_API_KEY?.trim()
    const headers: Record<string, string> = {}
    if (apiKey) headers.Authorization = `Bearer ${apiKey}`

    const controller = new AbortController()
    const timeout = setTimeout(() => controller.abort(), 30_000)
    try {
      const resp = await fetch(endpoint, { headers, signal: controller.signal })
      if (!resp.ok) {
        res.status(resp.status).json({ error: `Kokoro voice catalog returned HTTP ${resp.status}` })
        return
      }
      const data = await resp.json()
      let rawVoices: unknown[] = []
      if (Array.isArray(data)) {
        rawVoices = data
      } else if (data && typeof data === 'object' && Array.isArray((data as { voices?: unknown[] }).voices)) {
        rawVoices = (data as { voices: unknown[] }).voices
      }
      const voices = rawVoices
        .map((v) => {
          if (typeof v === 'string') {
            return { id: v, name: v }
          }
          if (v && typeof v === 'object') {
            const obj = v as Record<string, unknown>
            const id = String(obj.id ?? obj.voice ?? obj.name ?? '').trim()
            const name = String(obj.name ?? obj.label ?? id).trim()
            return id ? { id, name } : null
          }
          return null
        })
        .filter((v): v is { id: string; name: string } => Boolean(v && v.id && v.name))

      if (voices.length === 0) {
        res.status(502).json({ error: 'Kokoro returned an empty or invalid voice catalog' })
        return
      }
      res.json(voices)
    } catch (err) {
      res.status(502).json({
        error: err instanceof Error ? err.message : 'Unable to reach Kokoro-FastAPI voice catalog',
      })
    } finally {
      clearTimeout(timeout)
    }
  })

  // Kokoro-FastAPI TTS synthesis proxy (POST /api/tts)
  app.post('/api/tts', async (req: Request, res: Response) => {
    const { text, voice } = req.body as { text?: string; voice?: string; language?: string }
    const cleanText = (text ?? '').trim()
    if (!cleanText) {
      res.status(400).json({ error: 'text is required' })
      return
    }
    const cleanVoice = (voice ?? '').trim()
    if (!cleanVoice) {
      res.status(400).json({ error: 'Selecione uma voz Kokoro nas configurações ou escolha Voz do sistema.' })
      return
    }

    const endpoint = getKokoroSpeechEndpoint()
    const apiKey = process.env.KOKORO_TTS_API_KEY?.trim()
    const model = process.env.KOKORO_TTS_MODEL?.trim() || 'kokoro'
    const headers: Record<string, string> = { 'Content-Type': 'application/json' }
    if (apiKey) headers.Authorization = `Bearer ${apiKey}`

    const controller = new AbortController()
    const timeout = setTimeout(() => controller.abort(), 120_000)
    try {
      const resp = await fetch(endpoint, {
        method: 'POST',
        headers,
        body: JSON.stringify({
          model,
          input: cleanText,
          voice: cleanVoice,
          response_format: 'mp3',
        }),
        signal: controller.signal,
      })
      if (!resp.ok) {
        res.status(resp.status).json({ error: `Kokoro TTS returned HTTP ${resp.status}` })
        return
      }
      const arrayBuf = await resp.arrayBuffer()
      const buf = Buffer.from(arrayBuf)
      if (buf.byteLength < 100) {
        res.status(502).json({ error: 'Kokoro TTS returned an empty or invalid audio response' })
        return
      }
      res.setHeader('Content-Type', resp.headers.get('content-type') || 'audio/mpeg')
      res.setHeader('Cache-Control', 'no-store')
      res.send(buf)
    } catch (err) {
      res.status(502).json({
        error: err instanceof Error ? err.message : 'Kokoro-FastAPI request failed',
      })
    } finally {
      clearTimeout(timeout)
    }
  })

  if (process.env.NODE_ENV === 'production') {
    const distDir = path.resolve(process.cwd(), 'dist')
    app.use(express.static(distDir))
    app.use((_req: Request, res: Response) => {
      res.sendFile(path.join(distDir, 'index.html'))
    })
  } else {
    const { createServer: createViteServer } = await import('vite')
    const vite = await createViteServer({
      server: { middlewareMode: true, host: '0.0.0.0', port: PORT },
      appType: 'spa',
    })
    app.use(vite.middlewares)
  }

  app.listen(PORT, '0.0.0.0', () => {
    console.log(`Chispa listening on http://0.0.0.0:${PORT}`)
  })
}

startServer().catch((err) => {
  console.error('Failed to start Chispa server:', err)
  process.exit(1)
})
