'use client'

import React, { useEffect, useRef, useState } from 'react'
import {
  Brain,
  BookOpen,
  ClipboardCheck,
  Flame,
  Gamepad2,
  GraduationCap,
  Headphones,
  Layers3,
  LogOut,
  MessageSquare,
  Mic,
  MicOff,
  Send,
  Trash2,
  TrendingUp,
  User,
  Volume2,
} from 'lucide-react'
import type { Session } from '@supabase/supabase-js'
import { AssessmentPanel } from '@/components/AssessmentPanel'
import { GamesPanel } from '@/components/GamesPanel'
import { HomePanel } from '@/components/HomePanel'
import { FlashcardsPanel } from '@/components/FlashcardsPanel'
import { GrammarPanel } from '@/components/GrammarPanel'
import { ListeningPanel } from '@/components/ListeningPanel'
import { ProfileSummary } from '@/components/ProfileSummary'
import { StudyPanel } from '@/components/StudyPanel'
import {
  PronunciationAttempt,
  PronunciationPanel,
} from '@/components/PronunciationPanel'
import { calculateGameXp, DAILY_GAME_XP_CAP } from '@/lib/practiceCatalog'
import {
  defaultKokoroVoiceForLanguage,
  formatKokoroVoice,
} from '@/lib/kokoroVoices'
import type { KokoroVoiceOption } from '@/lib/kokoroVoices'
import { getSupabaseBrowserClient, isSupabaseConfigured } from '@/lib/supabase'
import {
  buildPlaceholderReply,
  extractCompletedTutorSections,
  parseTutorReply,
} from '@/lib/tutorPrompt'
import {
  CEFR_LEVELS,
  CefrLevel,
  ChatTurn,
  DEFAULT_TARGET_CODE,
  GameMode,
  GameType,
  getLanguageByCode,
  MemoryCategory,
  RemoteGameSession,
  RemoteLanguageProgress,
  RemoteTutorMemory,
  ROAST_OPTIONS,
  RoastIntensity,
  SUPPORTED_LANGUAGES,
  TutorReply,
} from '@/lib/types'

type ActiveTab =
  | 'home'
  | 'chat'
  | 'pronunciation'
  | 'study'
  | 'flashcards'
  | 'grammar'
  | 'listening'
  | 'assessment'
  | 'games'
  | 'progress'
  | 'memories'
  | 'auth'

interface WebSpeechRecognitionEvent {
  results: {
    [index: number]: { [index: number]: { transcript: string } }
  }
}

interface WebSpeechRecognition {
  lang: string
  interimResults: boolean
  continuous: boolean
  onresult: ((e: WebSpeechRecognitionEvent) => void) | null
  onerror: (() => void) | null
  onend: (() => void) | null
  start: () => void
  stop: () => void
}

type SpeechCtor = new () => WebSpeechRecognition
type TtsVoiceMode = 'kokoro_fastapi' | 'system'

const WEB_PREFERENCES_STORAGE_KEY = 'chispa_web_preferences'
const PRONUNCIATION_ATTEMPTS_STORAGE_KEY = 'chispa_pronunciation_attempts'

function parseKokoroVoiceIds(value: unknown): Record<string, string> {
  if (typeof value !== 'object' || value === null || Array.isArray(value)) return {}

  return Object.fromEntries(
    Object.entries(value).filter(
      (entry): entry is [string, string] =>
        typeof entry[1] === 'string' &&
        SUPPORTED_LANGUAGES.some((language) => language.code === entry[0]),
    ),
  )
}

function parseKokoroVoiceOptions(value: unknown): KokoroVoiceOption[] {
  const entries = Array.isArray(value)
    ? value
    : typeof value === 'object' &&
        value !== null &&
        'voices' in value &&
        Array.isArray(value.voices)
      ? value.voices
      : []

  return entries.flatMap((entry) => {
    if (
      typeof entry !== 'object' ||
      entry === null ||
      !('id' in entry) ||
      !('name' in entry)
    ) {
      return []
    }
    if (typeof entry.id !== 'string' || typeof entry.name !== 'string') {
      return []
    }
    return [{ id: entry.id, name: entry.name }]
  })
}

export function ChispaWebApp() {
  const [tab, setTab] = useState<ActiveTab>('home')
  const [session, setSession] = useState<Session | null>(null)
  const [offlineMode, setOfflineMode] = useState(!isSupabaseConfigured)

  // Auth form
  const [isSignUp, setIsSignUp] = useState(false)
  const [email, setEmail] = useState('')
  const [password, setPassword] = useState('')
  const [authError, setAuthError] = useState<string | null>(null)
  const [authInfo, setAuthInfo] = useState<string | null>(null)
  const [authBusy, setAuthBusy] = useState(false)

  // Learning state (mirrors Android contract)
  const [targetLang, setTargetLang] = useState<string>(DEFAULT_TARGET_CODE)
  const [cefrLevel, setCefrLevel] = useState<CefrLevel>('A1')
  const [roastIntensity, setRoastIntensity] = useState<RoastIntensity>('SPICY')
  const [progressList, setProgressList] = useState<RemoteLanguageProgress[]>([
    {
      language_code: DEFAULT_TARGET_CODE,
      cefr_level: 'A1',
      xp_total: 0,
      streak_days: 0,
      last_active_date: null,
      updated_at_epoch_ms: Date.now(),
    },
  ])
  const [memories, setMemories] = useState<RemoteTutorMemory[]>([])
  const [gameSessions, setGameSessions] = useState<RemoteGameSession[]>([])
  const [pronunciationAttempts, setPronunciationAttempts] = useState<
    PronunciationAttempt[]
  >([])
  const [newMemory, setNewMemory] = useState('')
  const [newMemoryCategory, setNewMemoryCategory] = useState<MemoryCategory>('RECURRING_ERROR')

  // Chat & Voice
  const [turns, setTurns] = useState<ChatTurn[]>([])
  const [inputText, setInputText] = useState('')
  const [sending, setSending] = useState(false)
  const [isListening, setIsListening] = useState(false)
  const [continuousVoice, setContinuousVoice] = useState(false)
  const [streamingReplyText, setStreamingReplyText] = useState('')
  const [ttsVoiceMode, setTtsVoiceMode] = useState<TtsVoiceMode>('kokoro_fastapi')
  const [kokoroVoiceIds, setKokoroVoiceIds] = useState<Record<string, string>>({})
  const [kokoroVoices, setKokoroVoices] = useState<KokoroVoiceOption[]>([])
  const [kokoroVoicesLoading, setKokoroVoicesLoading] = useState(true)
  const [kokoroVoicesError, setKokoroVoicesError] = useState<string | null>(null)
  const [preferencesLoaded, setPreferencesLoaded] = useState(false)
  const [voiceNotice, setVoiceNotice] = useState<string | null>(null)
  const recognitionRef = useRef<WebSpeechRecognition | null>(null)
  const chatEndRef = useRef<HTMLDivElement | null>(null)
  const audioRef = useRef<HTMLAudioElement | null>(null)
  const audioUrlRef = useRef<string | null>(null)
  const ttsRequestRef = useRef(0)
  const activeSpeechDoneRef = useRef<((success: boolean) => void) | null>(null)
  const chatAbortControllerRef = useRef<AbortController | null>(null)
  const speechQueueRef = useRef<{ text: string; languageCode: string }[]>([])
  const speechQueueActiveRef = useRef(false)
  const speechQueueResumeRef = useRef(false)
  const speechQueueFailedRef = useRef(false)
  const responseStreamingRef = useRef(false)

  const supabase = getSupabaseBrowserClient()

  useEffect(() => {
    try {
      const rawPreferences = window.localStorage.getItem(WEB_PREFERENCES_STORAGE_KEY)
      if (rawPreferences) {
        const preferences = JSON.parse(rawPreferences) as {
          targetLang?: unknown
          continuousVoice?: unknown
          ttsVoiceMode?: unknown
          kokoroVoiceIds?: unknown
          cefrLevel?: unknown
        }
        if (
          typeof preferences.targetLang === 'string' &&
          SUPPORTED_LANGUAGES.some((language) => language.code === preferences.targetLang)
        ) {
          setTargetLang(preferences.targetLang)
        }
        if (typeof preferences.continuousVoice === 'boolean') {
          setContinuousVoice(preferences.continuousVoice)
        }
        setKokoroVoiceIds(parseKokoroVoiceIds(preferences.kokoroVoiceIds))
        if (preferences.ttsVoiceMode === 'system') {
          setTtsVoiceMode('system')
        } else if (
          preferences.ttsVoiceMode === 'kokoro' ||
          preferences.ttsVoiceMode === 'kokoro_fastapi'
        ) {
          setTtsVoiceMode('kokoro_fastapi')
        }
        if (
          typeof preferences.cefrLevel === 'string' &&
          CEFR_LEVELS.includes(preferences.cefrLevel as CefrLevel)
        ) {
          setCefrLevel(preferences.cefrLevel as CefrLevel)
        }
      }
    } catch {
      window.localStorage.removeItem(WEB_PREFERENCES_STORAGE_KEY)
    } finally {
      setPreferencesLoaded(true)
    }
  }, [])

  useEffect(() => {
    let active = true

    async function loadKokoroVoices() {
      try {
        const response = await fetch('/api/tts')
        if (!response.ok) {
          throw new Error(`HTTP ${response.status}`)
        }
        const voices = parseKokoroVoiceOptions(await response.json())
        if (voices.length === 0) {
          throw new Error('O catálogo não contém vozes válidas.')
        }
        if (active) {
          setKokoroVoices(voices)
          setKokoroVoicesError(null)
        }
      } catch (error) {
        console.warn('[tts] Failed to load Kokoro voices', error)
        if (active) {
          setKokoroVoicesError(
            'Não foi possível carregar as vozes Kokoro. Verifique a conexão e recarregue a página.',
          )
        }
      } finally {
        if (active) setKokoroVoicesLoading(false)
      }
    }

    void loadKokoroVoices()
    return () => {
      active = false
    }
  }, [])

  useEffect(() => {
    try {
      const rawAttempts = window.localStorage.getItem(PRONUNCIATION_ATTEMPTS_STORAGE_KEY)
      if (rawAttempts) {
        const parsed = JSON.parse(rawAttempts) as PronunciationAttempt[]
        if (Array.isArray(parsed)) {
          setPronunciationAttempts(parsed)
        }
      }
    } catch {
      window.localStorage.removeItem(PRONUNCIATION_ATTEMPTS_STORAGE_KEY)
    }
  }, [])

  useEffect(() => {
    window.localStorage.setItem(
      PRONUNCIATION_ATTEMPTS_STORAGE_KEY,
      JSON.stringify(pronunciationAttempts),
    )
  }, [pronunciationAttempts])

  useEffect(() => {
    if (!preferencesLoaded) return
    window.localStorage.setItem(
      WEB_PREFERENCES_STORAGE_KEY,
      JSON.stringify({
        targetLang,
        continuousVoice,
        ttsVoiceMode,
        kokoroVoiceIds,
        cefrLevel,
      }),
    )
  }, [
    cefrLevel,
    continuousVoice,
    kokoroVoiceIds,
    preferencesLoaded,
    targetLang,
    ttsVoiceMode,
  ])

  useEffect(() => {
    chatEndRef.current?.scrollIntoView({ behavior: 'smooth' })
  }, [turns, sending])

  useEffect(() => {
    if (!supabase) return
    supabase.auth.getSession().then(({ data }) => {
      setSession(data.session)
      if (data.session) {
        setOfflineMode(false)
        void loadCloudData(data.session.user.id)
      }
    })
    const {
      data: { subscription },
    } = supabase.auth.onAuthStateChange((_event, nextSession) => {
      setSession(nextSession)
      if (nextSession) {
        setOfflineMode(false)
        void loadCloudData(nextSession.user.id)
      }
    })
    return () => subscription.unsubscribe()
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [])

  async function loadCloudData(userId: string) {
    if (!supabase) return
    const [progRes, memRes, gameRes] = await Promise.all([
      supabase.from('language_progress').select('*').eq('user_id', userId),
      supabase
        .from('tutor_memories')
        .select('*')
        .eq('user_id', userId)
        .order('created_at_epoch_ms', { ascending: false }),
      supabase
        .from('game_sessions')
        .select('*')
        .eq('user_id', userId)
        .order('created_at_epoch_ms', { ascending: false }),
    ])

    if (!progRes.error && progRes.data && progRes.data.length > 0) {
      const typed = progRes.data as RemoteLanguageProgress[]
      setProgressList(typed)
      const active = typed.find((p) => p.language_code === targetLang) ?? typed[0]
      if (active) {
        setCefrLevel(active.cefr_level)
      }
    }
    if (!memRes.error && memRes.data) {
      setMemories(memRes.data as RemoteTutorMemory[])
    }
    if (!gameRes.error && gameRes.data) {
      setGameSessions(gameRes.data as RemoteGameSession[])
    }
  }

  async function handleGameComplete(
    gameType: GameType,
    mode: GameMode,
    score: number,
    maxScore: number
  ) {
    const today = new Date().toISOString().slice(0, 10)
    const earnedToday = gameSessions
      .filter((s) => s.study_language_code === targetLang && s.utc_date === today)
      .reduce((sum, s) => sum + s.xp_awarded, 0)
    const xp = calculateGameXp(score, earnedToday)
    const record: RemoteGameSession = {
      user_id: session?.user.id,
      study_language_code: targetLang,
      game_type: gameType,
      mode,
      cefr_level: cefrLevel,
      score,
      max_score: maxScore,
      xp_awarded: xp,
      utc_date: today,
      details_json: JSON.stringify({ game: gameType }),
      created_at_epoch_ms: Date.now(),
    }
    setGameSessions((prev) => [record, ...prev])
    if (xp > 0) {
      void awardXp(xp)
    }
    if (supabase && session) {
      await supabase.from('game_sessions').upsert(record, {
        onConflict: 'user_id,study_language_code,game_type,created_at_epoch_ms',
      })
    }
  }

  async function handleAuthSubmit(e: React.FormEvent) {
    e.preventDefault()
    if (!supabase) return
    setAuthBusy(true)
    setAuthError(null)
    setAuthInfo(null)
    try {
      if (isSignUp) {
        const { data, error } = await supabase.auth.signUp({
          email: email.trim(),
          password,
        })
        if (error) {
          setAuthError(error.message)
        } else if (data.session) {
          setTab('chat')
        } else {
          setAuthInfo('Conta criada! Verifique seu e-mail para confirmar.')
        }
      } else {
        const { error } = await supabase.auth.signInWithPassword({
          email: email.trim(),
          password,
        })
        if (error) {
          setAuthError(error.message)
        } else {
          setTab('chat')
        }
      }
    } finally {
      setAuthBusy(false)
    }
  }

  async function handleSignOut() {
    if (!supabase) return
    await supabase.auth.signOut()
    setSession(null)
  }

  function stopActiveSpeech() {
    ttsRequestRef.current += 1
    audioRef.current?.pause()
    audioRef.current = null
    if (audioUrlRef.current) {
      URL.revokeObjectURL(audioUrlRef.current)
      audioUrlRef.current = null
    }
    if (typeof window !== 'undefined') {
      window.speechSynthesis?.cancel()
    }
    activeSpeechDoneRef.current?.(false)
    activeSpeechDoneRef.current = null
  }

  function stopSpeaking() {
    chatAbortControllerRef.current?.abort()
    speechQueueRef.current = []
    speechQueueActiveRef.current = false
    speechQueueResumeRef.current = false
    speechQueueFailedRef.current = false
    responseStreamingRef.current = false
    stopActiveSpeech()
  }

  function speakWithWebSpeech(
    text: string,
    language: string,
    requestId: number,
    onComplete: (success: boolean) => void,
  ) {
    if (
      typeof window === 'undefined' ||
      !('speechSynthesis' in window) ||
      ttsRequestRef.current !== requestId
    ) {
      onComplete(false)
      return
    }
    window.speechSynthesis.cancel()
    const lang = getLanguageByCode(targetLang)
    const utter = new SpeechSynthesisUtterance(text)
    utter.lang = language || lang.bcp47
    utter.rate = 0.98
    utter.onend = () => {
      onComplete(true)
      if (continuousVoice && ttsRequestRef.current === requestId) {
        startListening()
      }
    }
    utter.onerror = () => onComplete(false)
    window.speechSynthesis.speak(utter)
  }

  async function speakText(
    text: string,
    options: {
      languageCode?: string
      resumeListening?: boolean
      onComplete?: (success: boolean) => void
    } = {},
  ) {
    if (typeof window === 'undefined') {
      options.onComplete?.(false)
      return
    }

    stopActiveSpeech()
    setVoiceNotice(null)
    const requestId = ttsRequestRef.current
    const languageCode = options.languageCode ?? targetLang
    const resumeListening = options.resumeListening ?? true
    const language = getLanguageByCode(languageCode).bcp47
    let completed = false
    const complete = (success: boolean) => {
      if (completed) return
      completed = true
      if (activeSpeechDoneRef.current === complete) {
        activeSpeechDoneRef.current = null
      }
      options.onComplete?.(success)
    }
    activeSpeechDoneRef.current = complete

    if (ttsVoiceMode === 'system') {
      speakWithWebSpeech(text, language, requestId, complete)
      return
    }

    const voice =
      kokoroVoiceIds[languageCode] ?? defaultKokoroVoiceForLanguage(languageCode)
    if (!voice) {
      setVoiceNotice(
        `Kokoro não tem uma voz recomendada para ${getLanguageByCode(languageCode).name}. Escolha uma voz nas configurações ou selecione Voz do sistema.`,
      )
      complete(false)
      if (resumeListening && continuousVoice) startListening()
      return
    }

    let failureHandled = false
    const handleKokoroFailure = (error: unknown) => {
      if (failureHandled || ttsRequestRef.current !== requestId) return
      failureHandled = true
      console.warn('[tts] Kokoro-FastAPI playback failed', error)
      const details = error instanceof Error ? ` (${error.message})` : ''
      setVoiceNotice(
        `Kokoro-FastAPI indisponível${details}. A voz do sistema não foi acionada automaticamente; selecione-a nas configurações.`,
      )
      complete(false)
      if (resumeListening && continuousVoice) {
        startListening()
      }
    }

    try {
      const response = await fetch('/api/tts', {
        method: 'POST',
        headers: { 'Content-Type': 'application/json' },
        body: JSON.stringify({
          text,
          voice,
          language,
          provider: 'kokoro_fastapi',
        }),
      })
      if (!response.ok) {
        const errorBody = (await response.json().catch(() => null)) as
          | { error?: unknown }
          | null
        const message =
          errorBody && typeof errorBody.error === 'string'
            ? errorBody.error
            : `HTTP ${response.status}`
        throw new Error(message)
      }

      const blob = await response.blob()
      if (ttsRequestRef.current !== requestId) return

      const url = URL.createObjectURL(blob)
      audioUrlRef.current = url
      const audio = new Audio(url)
      audioRef.current = audio
      audio.muted = true
      audio.onended = () => {
        audioRef.current = null
        URL.revokeObjectURL(url)
        audioUrlRef.current = null
        complete(true)
        if (resumeListening && continuousVoice && ttsRequestRef.current === requestId) {
          startListening()
        }
      }
      audio.onerror = () => {
        audioRef.current = null
        URL.revokeObjectURL(url)
        audioUrlRef.current = null
        handleKokoroFailure(new Error('o áudio recebido não pôde ser reproduzido'))
      }
      await audio.play()
      audio.muted = false
    } catch (error) {
      handleKokoroFailure(error)
    }
  }

  function finishSpeechQueue() {
    if (responseStreamingRef.current || speechQueueActiveRef.current) return
    if (speechQueueRef.current.length > 0) {
      playNextQueuedSection()
      return
    }
    if (speechQueueResumeRef.current) {
      speechQueueResumeRef.current = false
      if (continuousVoice) startListening()
    }
  }

  function playNextQueuedSection() {
    if (speechQueueActiveRef.current || speechQueueFailedRef.current) return
    const section = speechQueueRef.current.shift()
    if (!section) {
      finishSpeechQueue()
      return
    }

    speechQueueActiveRef.current = true
    speakText(section.text, {
      languageCode: section.languageCode,
      resumeListening: false,
      onComplete: (success) => {
        speechQueueActiveRef.current = false
        if (!success) {
          speechQueueFailedRef.current = true
          speechQueueRef.current = []
        }
        finishSpeechQueue()
      },
    })
  }

  function enqueueTutorSection(text: string, languageCode: string) {
    if (!text || speechQueueFailedRef.current) return
    speechQueueRef.current.push({ text, languageCode })
    playNextQueuedSection()
  }

  async function awardXp(xpDelta: number) {
    const today = new Date().toISOString().slice(0, 10)
    const existing = progressList.find((p) => p.language_code === targetLang)
    const updated: RemoteLanguageProgress = {
      user_id: session?.user.id,
      language_code: targetLang,
      cefr_level: cefrLevel,
      xp_total: (existing?.xp_total ?? 0) + xpDelta,
      streak_days: existing?.last_active_date === today ? Math.max(1, existing.streak_days) : (existing?.streak_days ?? 0) + 1,
      last_active_date: today,
      updated_at_epoch_ms: Date.now(),
    }
    setProgressList((prev) => {
      const rest = prev.filter((p) => p.language_code !== targetLang)
      return [updated, ...rest]
    })
    if (supabase && session) {
      await supabase.from('language_progress').upsert(updated, {
        onConflict: 'user_id,language_code',
      })
    }
  }

  async function sendMessage(rawText: string, speakResponse = continuousVoice) {
    const clean = rawText.trim()
    if (!clean || sending) return
    setInputText('')
    setSending(true)
    setStreamingReplyText('')
    stopSpeaking()
    const abortController = new AbortController()
    chatAbortControllerRef.current = abortController
    responseStreamingRef.current = true
    const responseLanguage = targetLang
    let completedSections = 0
    let streamedContent = ''

    const updateStreamedContent = (content: string, isFinal = false) => {
      if (abortController.signal.aborted) return
      streamedContent = content
      setStreamingReplyText(content)
      const sections = extractCompletedTutorSections(content, isFinal)
      while (completedSections < sections.length) {
        if (speakResponse) {
          enqueueTutorSection(sections[completedSections].text, responseLanguage)
        }
        completedSections += 1
      }
    }

    const userTurn: ChatTurn = {
      id: `u-${Date.now()}`,
      role: 'user',
      userText: clean,
      createdAt: Date.now(),
    }
    setTurns((prev) => [...prev, userTurn])

    let reply: TutorReply
    try {
      const headers: Record<string, string> = { 'Content-Type': 'application/json' }
      if (session?.access_token) {
        headers.Authorization = `Bearer ${session.access_token}`
      }
      const res = await fetch('/api/chat', {
        method: 'POST',
        headers,
        signal: abortController.signal,
        body: JSON.stringify({
          userText: clean,
          targetLanguageCode: targetLang,
          nativeLanguageCode: 'pt-BR',
          cefrLevel,
          roastIntensity,
          memories: memories.slice(0, 5).map((m) => ({
            category: m.category,
            content: m.content,
          })),
        }),
      })
      if (!res.ok) throw new Error(`API error (${res.status})`)

      if (res.headers.get('content-type')?.includes('application/json')) {
        reply = (await res.json()) as TutorReply
      } else {
        if (!res.body) throw new Error('A resposta de streaming veio vazia.')
        const reader = res.body.getReader()
        const decoder = new TextDecoder()
        let buffer = ''
        let pendingData: string[] = []
        let receivedDone = false

        const processEvent = () => {
          if (pendingData.length === 0) return
          const data = pendingData.join('\n')
          pendingData = []
          if (data === '[DONE]') {
            receivedDone = true
            return
          }
          const event = JSON.parse(data) as {
            choices?: { delta?: { content?: string | null } }[]
          }
          const delta = event.choices?.[0]?.delta?.content
          if (typeof delta === 'string' && delta) {
            updateStreamedContent(`${streamedContent}${delta}`)
          }
        }

        while (!receivedDone) {
          const { value, done } = await reader.read()
          buffer += decoder.decode(value, { stream: !done })
          const lines = buffer.split(/\r?\n/)
          buffer = lines.pop() ?? ''
          for (const line of lines) {
            if (line === '') {
              processEvent()
            } else if (line.startsWith('data:')) {
              pendingData.push(line.slice(5).trimStart())
            }
          }
          if (done) {
            if (buffer.startsWith('data:')) {
              pendingData.push(buffer.slice(5).trimStart())
            }
            processEvent()
            break
          }
        }

        if (!receivedDone || !streamedContent.trim()) {
          throw new Error('A resposta de streaming do tutor foi interrompida.')
        }
        updateStreamedContent(streamedContent, true)
        reply = parseTutorReply(streamedContent, clean)
      }
    } catch (error) {
      if (abortController.signal.aborted) {
        if (chatAbortControllerRef.current === abortController) {
          setStreamingReplyText('')
          setSending(false)
          responseStreamingRef.current = false
          speechQueueResumeRef.current = false
          chatAbortControllerRef.current = null
        }
        return
      }
      console.error('[chat] Qwen streaming failed; using the offline reply', error)
      reply = buildPlaceholderReply({
        userText: clean,
        targetLanguageCode: targetLang,
        cefrLevel,
        roastIntensity,
      })
    }

    if (reply.isPlaceholder && speakResponse) {
      updateStreamedContent(
        `[CORREÇÃO] ${reply.correction}\n[ROAST] ${reply.roast}\n[DESAFIO] ${reply.nextChallenge}`,
        true,
      )
    }

    const aiTurn: ChatTurn = {
      id: `a-${Date.now()}`,
      role: 'assistant',
      reply,
      createdAt: Date.now(),
    }
    setTurns((prev) => [...prev, aiTurn])
    setStreamingReplyText('')
    setSending(false)
    void awardXp(reply.xpAwarded)
    responseStreamingRef.current = false
    if (chatAbortControllerRef.current === abortController) {
      chatAbortControllerRef.current = null
    }
    speechQueueResumeRef.current = continuousVoice && completedSections > 0
    finishSpeechQueue()
  }

  function startListening() {
    if (typeof window === 'undefined') return
    const w = window as unknown as {
      SpeechRecognition?: SpeechCtor
      webkitSpeechRecognition?: SpeechCtor
    }
    const Ctor = w.SpeechRecognition ?? w.webkitSpeechRecognition
    if (!Ctor) {
      setVoiceNotice('Seu navegador não suporta Web Speech API. Use o campo de texto abaixo.')
      return
    }
    setVoiceNotice(null)
    stopSpeaking()
    setSending(false)
    setStreamingReplyText('')
    const recognition = new Ctor()
    recognition.lang = getLanguageByCode(targetLang).bcp47
    recognition.interimResults = false
    recognition.continuous = false
    recognition.onresult = (event) => {
      const transcript = event.results?.[0]?.[0]?.transcript?.trim()
      if (transcript) {
        void sendMessage(transcript, true)
      }
    }
    recognition.onerror = () => {
      setIsListening(false)
      setVoiceNotice('Não foi possível captar áudio. Tente novamente ou digite.')
    }
    recognition.onend = () => setIsListening(false)
    recognitionRef.current = recognition
    setIsListening(true)
    recognition.start()
  }

  function stopListening() {
    recognitionRef.current?.stop()
    setIsListening(false)
  }

  async function handleAddMemory(e: React.FormEvent) {
    e.preventDefault()
    const clean = newMemory.trim()
    if (!clean) return
    const entry: RemoteTutorMemory = {
      user_id: session?.user.id,
      content: clean,
      category: newMemoryCategory,
      study_language_code: targetLang,
      created_at_epoch_ms: Date.now(),
    }
    setMemories((prev) => [entry, ...prev])
    setNewMemory('')
    if (supabase && session) {
      await supabase.from('tutor_memories').upsert(entry, {
        onConflict: 'user_id,study_language_code,content',
      })
    }
  }

  async function handleDeleteMemory(item: RemoteTutorMemory) {
    setMemories((prev) =>
      prev.filter(
        (m) => !(m.content === item.content && m.study_language_code === item.study_language_code)
      )
    )
    if (supabase && session) {
      await supabase
        .from('tutor_memories')
        .delete()
        .eq('user_id', session.user.id)
        .eq('study_language_code', item.study_language_code)
        .eq('content', item.content)
    }
  }

  const activeProgress = progressList.find((p) => p.language_code === targetLang)
  const activeLangMeta = getLanguageByCode(targetLang)

  return (
    <div className="mx-auto flex min-h-screen max-w-6xl flex-col px-4 py-4">
      {/* Header */}
      <header className="mb-4 flex flex-col items-stretch gap-3 rounded-2xl border border-[#EADFCE] bg-white px-4 py-3 shadow-sm lg:flex-row lg:items-center lg:justify-between">
        <div className="flex shrink-0 items-center gap-2.5">
          <div className="flex h-9 w-9 items-center justify-center rounded-xl bg-orange-500 text-lg font-bold text-white">
            C
          </div>
          <div>
            <h1 className="text-base font-bold leading-tight text-gray-900">Chispa Web</h1>
            <p className="text-xs text-gray-500">
              {activeLangMeta.flagEmoji} {activeLangMeta.name} · {cefrLevel} ·{' '}
              {activeProgress?.xp_total ?? 0} XP
            </p>
          </div>
        </div>

        <nav
          aria-label="Navegação principal"
          className="flex w-full flex-wrap items-center justify-center gap-1 lg:w-auto lg:flex-1 lg:justify-end"
        >
          {(
            [
              ['home', 'Início', Flame],
              ['chat', 'Chat', MessageSquare],
              ['pronunciation', 'Pronúncia', Mic],
              ['study', 'Plano', BookOpen],
              ['flashcards', 'Flashcards', Layers3],
              ['grammar', 'Gramática', GraduationCap],
              ['listening', 'Listening', Headphones],
              ['assessment', 'Assessment', ClipboardCheck],
              ['games', 'Jogos', Gamepad2],
              ['progress', 'Progresso', TrendingUp],
              ['memories', 'Memórias', Brain],
              ['auth', 'Perfil', User],
            ] as const
          ).map(([id, label, Icon]) => (
            <button
              key={id}
              onClick={() => setTab(id)}
              className={`inline-flex items-center gap-1.5 rounded-xl px-2.5 py-2 text-sm font-medium transition sm:px-3 ${
                tab === id
                  ? 'bg-orange-100 text-orange-800'
                  : 'text-gray-600 hover:bg-orange-50'
              }`}
            >
              <Icon className="h-4 w-4" />
              <span className="hidden sm:inline">{label}</span>
            </button>
          ))}
        </nav>
      </header>

      {/* Main Content */}
      <main className="flex flex-1 flex-col">
        {tab === 'home' && (
          <HomePanel
            languageName={activeLangMeta.name}
            level={cefrLevel}
            xp={activeProgress?.xp_total ?? 0}
            streak={activeProgress?.streak_days ?? 0}
            onStartTalking={() => {
              setTab('chat')
              startListening()
            }}
            onOpenProfile={() => setTab('auth')}
          />
        )}

        {tab === 'chat' && (
          <div className="flex flex-1 flex-col gap-3">
            {/* Quick Controls */}
            <div className="flex flex-wrap items-center gap-2 rounded-2xl border border-[#EADFCE] bg-white p-3">
              <select
                value={targetLang}
                onChange={(e) => setTargetLang(e.target.value)}
                aria-label="Idioma alvo"
                className="rounded-xl border border-[#EADFCE] bg-[#FFF8F1] px-3 py-1.5 text-sm font-medium"
              >
                {SUPPORTED_LANGUAGES.map((l) => (
                  <option key={l.code} value={l.code}>
                    {l.flagEmoji} {l.name}
                  </option>
                ))}
              </select>

              <select
                value={cefrLevel}
                onChange={(e) => setCefrLevel(e.target.value as CefrLevel)}
                aria-label="Nível CEFR"
                className="rounded-xl border border-[#EADFCE] bg-[#FFF8F1] px-3 py-1.5 text-sm font-medium"
              >
                {CEFR_LEVELS.map((lvl) => (
                  <option key={lvl} value={lvl}>
                    {lvl}
                  </option>
                ))}
              </select>

              <div className="flex items-center gap-1">
                {ROAST_OPTIONS.map((opt) => (
                  <button
                    key={opt.value}
                    onClick={() => setRoastIntensity(opt.value)}
                    className={`rounded-xl px-2.5 py-1.5 text-xs font-semibold transition ${
                      roastIntensity === opt.value
                        ? 'bg-orange-500 text-white'
                        : 'bg-[#FFF8F1] text-gray-700 hover:bg-orange-100'
                    }`}
                  >
                    {opt.emoji} {opt.label}
                  </button>
                ))}
              </div>

              <label className="ml-auto inline-flex cursor-pointer items-center gap-2 text-xs font-semibold text-gray-700">
                <span
                  className={`h-2.5 w-2.5 rounded-full ${
                    isListening
                      ? 'animate-pulse bg-red-600'
                      : continuousVoice
                        ? 'bg-red-400'
                        : 'bg-gray-300'
                  }`}
                />
                Modo Conversa
                <input
                  type="checkbox"
                  checked={continuousVoice}
                  onChange={(e) => setContinuousVoice(e.target.checked)}
                  className="h-4 w-4 accent-orange-500"
                />
              </label>
            </div>

            {voiceNotice && (
              <div className="rounded-xl border border-amber-200 bg-amber-50 px-3 py-2 text-xs text-amber-900">
                {voiceNotice}
              </div>
            )}

            {/* Chat Feed */}
            <div className="flex-1 space-y-3 overflow-y-auto rounded-2xl border border-[#EADFCE] bg-white p-4">
              {turns.length === 0 && (
                <div className="py-10 text-center text-sm text-gray-500">
                  <Flame className="mx-auto mb-2 h-8 w-8 text-orange-500" />
                  <p className="font-semibold text-gray-800">Fale ou escreva em {activeLangMeta.name}</p>
                  <p className="mt-1">
                    O Chispa responde com <strong>[CORREÇÃO]</strong>, <strong>[ROAST]</strong> e{' '}
                    <strong>[DESAFIO]</strong>.
                  </p>
                  {!session && !offlineMode && (
                    <button
                      onClick={() => setTab('auth')}
                      className="mt-3 text-xs font-semibold text-orange-700 underline"
                    >
                      Entrar para sincronizar progresso e memórias
                    </button>
                  )}
                </div>
              )}

              {turns.map((turn) =>
                turn.role === 'user' ? (
                  <div key={turn.id} className="flex justify-end">
                    <div className="max-w-[82%] rounded-2xl bg-orange-500 px-4 py-2.5 text-sm text-white">
                      {turn.userText}
                    </div>
                  </div>
                ) : (
                  turn.reply && (
                    <div
                      key={turn.id}
                      className="max-w-[90%] space-y-2 rounded-2xl border border-[#EADFCE] bg-[#FFF8F1] p-4 text-sm"
                    >
                      {turn.reply.isPlaceholder && (
                        <span className="inline-block rounded-full bg-amber-100 px-2 py-0.5 text-[10px] font-bold uppercase text-amber-800">
                          Resposta de exemplo (offline)
                        </span>
                      )}
                      <div>
                        <p className="text-[11px] font-bold uppercase text-green-700">Correção</p>
                        <p className="text-gray-900">{turn.reply.correction}</p>
                      </div>
                      {turn.reply.roast && (
                        <div>
                          <p className="text-[11px] font-bold uppercase text-orange-600">Roast</p>
                          <p className="text-gray-900">{turn.reply.roast}</p>
                        </div>
                      )}
                      {turn.reply.nextChallenge && (
                        <div>
                          <p className="text-[11px] font-bold uppercase text-blue-700">Desafio</p>
                          <p className="text-gray-900">{turn.reply.nextChallenge}</p>
                        </div>
                      )}
                      <button
                        onClick={() => speakText(turn.reply!.spokenText)}
                        className="inline-flex items-center gap-1 pt-1 text-xs font-semibold text-orange-700 hover:underline"
                      >
                        <Volume2 className="h-3.5 w-3.5" /> Ouvir
                      </button>
                    </div>
                  )
                )
              )}
              {sending && (
                <div className="space-y-2 rounded-2xl border border-orange-200 bg-white p-3 text-sm text-gray-600">
                  <p className="text-xs italic">
                    {streamingReplyText ? 'Chispa está respondendo…' : 'Chispa está pensando…'}
                  </p>
                  {streamingReplyText && (
                    <p className="whitespace-pre-wrap text-gray-900">{streamingReplyText}</p>
                  )}
                </div>
              )}
              <div ref={chatEndRef} />
            </div>

            {/* Composer */}
            <form
              onSubmit={(e) => {
                e.preventDefault()
                void sendMessage(inputText)
              }}
              className="flex items-center gap-2"
            >
              <button
                type="button"
                onClick={() => (isListening ? stopListening() : startListening())}
                aria-label={isListening ? 'Parar microfone' : 'Falar'}
                className={`flex h-12 w-12 shrink-0 items-center justify-center rounded-2xl text-white transition ${
                  isListening ? 'bg-red-600' : 'bg-gray-800 hover:bg-gray-900'
                }`}
              >
                {isListening ? <MicOff className="h-5 w-5" /> : <Mic className="h-5 w-5" />}
              </button>
              <input
                type="text"
                value={inputText}
                onChange={(e) => setInputText(e.target.value)}
                placeholder={`Escreva em ${activeLangMeta.name}…`}
                className="h-12 flex-1 rounded-2xl border border-[#EADFCE] bg-white px-4 text-sm outline-none focus:border-orange-500"
              />
              <button
                type="submit"
                disabled={sending || !inputText.trim()}
                aria-label="Enviar mensagem"
                className="flex h-12 w-12 shrink-0 items-center justify-center rounded-2xl bg-orange-500 text-white disabled:opacity-50"
              >
                <Send className="h-5 w-5" />
              </button>
            </form>
          </div>
        )}

        {tab === 'games' && (
          <GamesPanel
            targetLang={targetLang}
            cefrLevel={cefrLevel}
            sessions={gameSessions.filter((s) => s.study_language_code === targetLang)}
            onComplete={(type, mode, score, max) => void handleGameComplete(type, mode, score, max)}
            onSpeak={speakText}
          />
        )}

        {tab === 'pronunciation' && (
          <PronunciationPanel
            targetLang={targetLang}
            attempts={pronunciationAttempts}
            onAttempt={(attempt) =>
              setPronunciationAttempts((current) => [...current, attempt].slice(-100))
            }
            onSpeak={speakText}
          />
        )}

        {tab === 'study' && (
          <StudyPanel
            onStartSituation={(situation) => {
              setTab('chat')
              void sendMessage(
                `Inicie uma roleplay em ${activeLangMeta.name}: "${situation.title}". Objetivo: ${situation.objective} Seu papel: ${situation.role}. Comece a conversa com uma fala curta.`
              )
            }}
          />
        )}

        {tab === 'flashcards' && (
          <FlashcardsPanel targetLang={targetLang} onSpeak={speakText} />
        )}

        {tab === 'grammar' && (
          <GrammarPanel
            onSpeak={speakText}
            onComplete={(score, total) => void awardXp(score * 2 + total)}
          />
        )}

        {tab === 'listening' && (
          <ListeningPanel targetLang={targetLang} onSpeak={speakText} />
        )}

        {tab === 'assessment' && (
          <AssessmentPanel
            onComplete={(level) => {
              setCefrLevel(level)
            }}
          />
        )}

        {tab === 'progress' && (() => {
          const today = new Date().toISOString().slice(0, 10)
          const langGames = gameSessions.filter((s) => s.study_language_code === targetLang)
          const todayGameXp = langGames
            .filter((s) => s.utc_date === today)
            .reduce((sum, s) => sum + s.xp_awarded, 0)
          const totalGameScore = langGames.reduce((sum, s) => sum + s.score, 0)
          const totalGameMax = Math.max(1, langGames.reduce((sum, s) => sum + s.max_score, 0))
          const gamesAccPct = langGames.length === 0 ? 0 : Math.round((totalGameScore / totalGameMax) * 100)
          const speakingPct = Math.min(100, turns.filter((t) => t.role === 'user').length * 10)
          const pronunciationScores = pronunciationAttempts
            .filter((attempt) => attempt.languageCode === targetLang)
            .map((attempt) => attempt.score)
          const pronunciationPct =
            pronunciationScores.length === 0
              ? 0
              : Math.round(
                  pronunciationScores.reduce((sum, score) => sum + score, 0) /
                    pronunciationScores.length
                )
          const recurring = memories.filter((m) => m.category === 'RECURRING_ERROR')
          return (
            <section className="space-y-4">
              <div className="grid grid-cols-3 gap-3">
                <div className="rounded-2xl border border-[#EADFCE] bg-white p-4">
                  <p className="text-[11px] font-semibold text-gray-500">Streak</p>
                  <p className="mt-1 text-2xl font-bold text-gray-900">{activeProgress?.streak_days ?? 0}</p>
                  <p className="text-[11px] text-orange-700">dias seguidos</p>
                </div>
                <div className="rounded-2xl border border-[#EADFCE] bg-white p-4">
                  <p className="text-[11px] font-semibold text-gray-500">Jogos hoje</p>
                  <p className="mt-1 text-2xl font-bold text-gray-900">{todayGameXp}</p>
                  <div className="mt-1.5 h-1.5 overflow-hidden rounded-full bg-orange-100">
                    <div
                      className="h-full bg-orange-500"
                      style={{ width: `${Math.min(100, Math.round((todayGameXp / DAILY_GAME_XP_CAP) * 100))}%` }}
                    />
                  </div>
                </div>
                <div className="rounded-2xl border border-[#EADFCE] bg-white p-4">
                  <p className="text-[11px] font-semibold text-gray-500">Total XP</p>
                  <p className="mt-1 text-2xl font-bold text-gray-900">{activeProgress?.xp_total ?? 0}</p>
                  <p className="text-[11px] text-orange-700">CEFR {cefrLevel}</p>
                </div>
              </div>

              <div className="space-y-3 rounded-2xl border border-[#EADFCE] bg-white p-5">
                <h2 className="text-base font-bold text-gray-900">Skills Progress</h2>
                <div>
                  <div className="mb-1 flex justify-between text-xs font-semibold">
                    <span>Conversação</span>
                    <span>{speakingPct}%</span>
                  </div>
                  <div className="h-2 overflow-hidden rounded-full bg-orange-100">
                    <div className="h-full bg-orange-500" style={{ width: `${speakingPct}%` }} />
                  </div>
                </div>
                <div>
                  <div className="mb-1 flex justify-between text-xs font-semibold">
                    <span>Pronúncia</span>
                    <span>{pronunciationPct}%</span>
                  </div>
                  <div className="h-2 overflow-hidden rounded-full bg-orange-100">
                    <div
                      className="h-full bg-orange-500"
                      style={{ width: `${pronunciationPct}%` }}
                    />
                  </div>
                </div>
                <div>
                  <div className="mb-1 flex justify-between text-xs font-semibold">
                    <span>Precisão nos Jogos ({langGames.length} partidas)</span>
                    <span>{gamesAccPct}%</span>
                  </div>
                  <div className="h-2 overflow-hidden rounded-full bg-orange-100">
                    <div className="h-full bg-orange-500" style={{ width: `${gamesAccPct}%` }} />
                  </div>
                </div>
              </div>

              <div className="space-y-3 rounded-2xl border border-[#EADFCE] bg-white p-5">
                <h2 className="text-base font-bold text-gray-900">Progresso por idioma</h2>
                <p className="text-xs text-gray-500">
                  {session
                    ? `Sincronizado com ${session.user.email} via Supabase.`
                    : 'Modo local — entre na sua conta para sincronizar com o app Android.'}
                </p>
                <div className="space-y-2">
                  {progressList.map((item) => {
                    const meta = getLanguageByCode(item.language_code)
                    return (
                      <div
                        key={item.language_code}
                        className="flex items-center justify-between rounded-xl border border-[#EADFCE] bg-[#FFF8F1] px-4 py-3"
                      >
                        <div>
                          <p className="font-semibold text-gray-900">
                            {meta.flagEmoji} {meta.name}
                          </p>
                          <p className="text-xs text-gray-600">CEFR {item.cefr_level}</p>
                        </div>
                        <div className="text-right">
                          <p className="font-bold text-orange-700">{item.xp_total} XP</p>
                          <p className="text-xs text-gray-600">{item.streak_days}d streak</p>
                        </div>
                      </div>
                    )
                  })}
                </div>
              </div>

              {recurring.length > 0 && (
                <div className="space-y-2 rounded-2xl border border-[#EADFCE] bg-white p-5">
                  <h2 className="text-base font-bold text-gray-900">Erros recorrentes</h2>
                  <ul className="space-y-1.5 text-sm text-gray-800">
                    {recurring.slice(0, 5).map((m, i) => (
                      <li key={`${m.content}-${i}`} className="rounded-lg bg-[#FFF8F1] px-3 py-2 text-xs">
                        • {m.content}
                      </li>
                    ))}
                  </ul>
                </div>
              )}
            </section>
          )
        })()}

        {tab === 'memories' && (
          <section className="space-y-4 rounded-2xl border border-[#EADFCE] bg-white p-5">
            <div>
              <h2 className="text-lg font-bold text-gray-900">Memórias do tutor</h2>
              <p className="text-xs text-gray-500">
                Compartilhadas entre todos os idiomas e enviadas no prompt do Qwen.
              </p>
            </div>

            <form onSubmit={(e) => void handleAddMemory(e)} className="flex flex-col gap-2 sm:flex-row">
              <input
                type="text"
                value={newMemory}
                onChange={(e) => setNewMemory(e.target.value)}
                placeholder="Ex: sempre confundo 'for' e 'since'"
                className="flex-1 rounded-xl border border-[#EADFCE] bg-[#FFF8F1] px-3 py-2 text-sm"
              />
              <select
                value={newMemoryCategory}
                onChange={(e) => setNewMemoryCategory(e.target.value as MemoryCategory)}
                className="rounded-xl border border-[#EADFCE] bg-[#FFF8F1] px-3 py-2 text-sm"
              >
                <option value="RECURRING_ERROR">Erro recorrente</option>
                <option value="TOPIC">Tópico</option>
                <option value="PROGRESS">Progresso</option>
                <option value="PREFERENCE">Preferência</option>
              </select>
              <button
                type="submit"
                className="rounded-xl bg-orange-500 px-4 py-2 text-sm font-semibold text-white"
              >
                Salvar
              </button>
            </form>

            {memories.length === 0 ? (
              <p className="text-sm text-gray-500">Nenhuma memória salva ainda.</p>
            ) : (
              <ul className="space-y-2">
                {memories.map((m, i) => (
                  <li
                    key={`${m.study_language_code}-${m.content}-${i}`}
                    className="flex items-start justify-between gap-2 rounded-xl border border-[#EADFCE] bg-[#FFF8F1] px-3 py-2.5"
                  >
                    <div>
                      <p className="text-[11px] font-bold uppercase text-orange-700">
                        {m.category} · {m.study_language_code}
                      </p>
                      <p className="text-sm text-gray-900">{m.content}</p>
                    </div>
                    <button
                      onClick={() => void handleDeleteMemory(m)}
                      aria-label="Excluir memória"
                      className="rounded-lg p-1.5 text-red-600 hover:bg-red-50"
                    >
                      <Trash2 className="h-4 w-4" />
                    </button>
                  </li>
                ))}
              </ul>
            )}
          </section>
        )}

        {tab === 'auth' && (
          <section className="mx-auto w-full max-w-lg space-y-5 rounded-2xl border border-[#EADFCE] bg-white p-6">
            <ProfileSummary
              email={session?.user.email}
              languageName={activeLangMeta.name}
              languageFlag={activeLangMeta.flagEmoji}
              level={cefrLevel}
              xp={activeProgress?.xp_total ?? 0}
              streak={activeProgress?.streak_days ?? 0}
              completedActivities={
                pronunciationAttempts.filter(
                  (attempt) => attempt.languageCode === targetLang
                ).length + gameSessions.filter((session) => session.study_language_code === targetLang).length
              }
              onOpenStudy={() => setTab('study')}
              onOpenProgress={() => setTab('progress')}
              onOpenMemories={() => setTab('memories')}
            />

            <div className="space-y-4">
              <div>
                <h2 className="text-lg font-bold text-gray-900">Perfil e configurações</h2>
                <p className="mt-1 text-xs text-gray-500">
                  Preferências salvas neste navegador.
                </p>
              </div>

              <label className="block space-y-1">
                <span className="text-sm font-semibold text-gray-700">Idioma para aprender</span>
                <select
                  value={targetLang}
                  onChange={(e) => setTargetLang(e.target.value)}
                  className="w-full rounded-xl border border-[#EADFCE] bg-white px-3 py-2.5 text-sm"
                >
                  {SUPPORTED_LANGUAGES.map((language) => (
                    <option key={language.code} value={language.code}>
                      {language.flagEmoji} {language.name}
                    </option>
                  ))}
                </select>
              </label>

              <label className="block space-y-1">
                <span className="text-sm font-semibold text-gray-700">Voz de leitura</span>
                <select
                  value={ttsVoiceMode}
                  onChange={(e) => {
                    setTtsVoiceMode(e.target.value as TtsVoiceMode)
                    setVoiceNotice(null)
                  }}
                  className="w-full rounded-xl border border-[#EADFCE] bg-white px-3 py-2.5 text-sm"
                >
                  <option value="kokoro_fastapi">Kokoro-FastAPI</option>
                  <option value="system">Voz do sistema</option>
                </select>
                <span className="block text-xs text-gray-500">
                  Kokoro-FastAPI é a opção padrão e não troca de voz automaticamente. Para usar voz offline, selecione Voz do sistema.
                </span>
              </label>

              {ttsVoiceMode === 'kokoro_fastapi' && (
                <label className="block space-y-1">
                  <span className="text-sm font-semibold text-gray-700">
                    Voz Kokoro para {getLanguageByCode(targetLang).name}
                  </span>
                  <select
                    value={kokoroVoiceIds[targetLang] ?? ''}
                    onChange={(event) => {
                      const voiceId = event.target.value
                      setKokoroVoiceIds((current) => {
                        const next = { ...current }
                        if (voiceId) {
                          next[targetLang] = voiceId
                        } else {
                          delete next[targetLang]
                        }
                        return next
                      })
                      setVoiceNotice(null)
                    }}
                    className="w-full rounded-xl border border-[#EADFCE] bg-white px-3 py-2.5 text-sm"
                  >
                    <option value="">
                      Voz recomendada
                      {defaultKokoroVoiceForLanguage(targetLang)
                        ? ` (${defaultKokoroVoiceForLanguage(targetLang)})`
                        : ' (selecione uma voz)'}
                    </option>
                    {kokoroVoiceIds[targetLang] &&
                      !kokoroVoices.some(
                        (voice) => voice.id === kokoroVoiceIds[targetLang],
                      ) && (
                        <option value={kokoroVoiceIds[targetLang]}>
                          Voz salva ({kokoroVoiceIds[targetLang]})
                        </option>
                      )}
                    {kokoroVoices.map((voice) => (
                      <option key={voice.id} value={voice.id}>
                        {formatKokoroVoice(voice)}
                      </option>
                    ))}
                  </select>
                  <span className="block text-xs text-gray-500">
                    {kokoroVoicesLoading
                      ? 'Carregando vozes Kokoro…'
                      : `${kokoroVoices.length} vozes disponíveis em 8 idiomas.`}
                  </span>
                  {kokoroVoicesError && (
                    <span className="block text-xs text-amber-700">
                      {kokoroVoicesError}
                    </span>
                  )}
                  {targetLang === 'pt-PT' && (
                    <span className="block text-xs text-amber-700">
                      O Kokoro oferece vozes em português brasileiro; em pt-PT a pronúncia também será brasileira.
                    </span>
                  )}
                  {!defaultKokoroVoiceForLanguage(targetLang) &&
                    !kokoroVoiceIds[targetLang] && (
                      <span className="block text-xs text-amber-700">
                        Este idioma não tem voz nativa no Kokoro. Você pode testar uma das vozes disponíveis ou escolher Voz do sistema.
                      </span>
                    )}
                </label>
              )}

              <label className="flex items-center justify-between gap-3 rounded-xl border border-[#EADFCE] bg-[#FFF8F1] px-3 py-3">
                <span>
                  <span className="block text-sm font-semibold text-gray-700">
                    Conversação contínua
                  </span>
                  <span className="block text-xs text-gray-500">
                    Reabre o microfone após Chispa terminar de falar.
                  </span>
                </span>
                <input
                  type="checkbox"
                  checked={continuousVoice}
                  onChange={(e) => setContinuousVoice(e.target.checked)}
                  className="h-5 w-5 accent-orange-500"
                />
              </label>
            </div>

            {session ? (
              <div className="space-y-3 text-center">
                <p className="text-sm text-gray-600">Conectado como</p>
                <p className="font-bold text-gray-900">{session.user.email}</p>
                <button
                  onClick={() => void handleSignOut()}
                  className="inline-flex items-center gap-2 rounded-xl border border-red-200 bg-red-50 px-4 py-2 text-sm font-semibold text-red-700"
                >
                  <LogOut className="h-4 w-4" /> Sair
                </button>
              </div>
            ) : (
              <>
                <h2 className="text-lg font-bold text-gray-900">
                  {isSignUp ? 'Criar conta Chispa' : 'Entrar no Chispa'}
                </h2>
                {!isSupabaseConfigured && (
                  <p className="rounded-xl bg-amber-50 p-3 text-xs text-amber-900">
                    Configure <code>NEXT_PUBLIC_SUPABASE_URL</code> e{' '}
                    <code>NEXT_PUBLIC_SUPABASE_ANON_KEY</code> em <code>web/.env.local</code> para
                    ativar login e sincronização.
                  </p>
                )}
                <div className="flex gap-2">
                  <button
                    type="button"
                    onClick={() => setIsSignUp(false)}
                    className={`flex-1 rounded-xl py-2 text-sm font-semibold ${
                      !isSignUp ? 'bg-orange-100 text-orange-800' : 'bg-[#FFF8F1] text-gray-600'
                    }`}
                  >
                    Entrar
                  </button>
                  <button
                    type="button"
                    onClick={() => setIsSignUp(true)}
                    className={`flex-1 rounded-xl py-2 text-sm font-semibold ${
                      isSignUp ? 'bg-orange-100 text-orange-800' : 'bg-[#FFF8F1] text-gray-600'
                    }`}
                  >
                    Criar conta
                  </button>
                </div>

                <form onSubmit={(e) => void handleAuthSubmit(e)} className="space-y-3">
                  <input
                    type="email"
                    required
                    value={email}
                    onChange={(e) => setEmail(e.target.value)}
                    placeholder="seu@email.com"
                    className="w-full rounded-xl border border-[#EADFCE] px-3 py-2.5 text-sm"
                  />
                  <input
                    type="password"
                    required
                    minLength={6}
                    value={password}
                    onChange={(e) => setPassword(e.target.value)}
                    placeholder="Senha (mín. 6 caracteres)"
                    className="w-full rounded-xl border border-[#EADFCE] px-3 py-2.5 text-sm"
                  />
                  {authError && <p className="text-xs text-red-600">{authError}</p>}
                  {authInfo && <p className="text-xs text-orange-700">{authInfo}</p>}
                  <button
                    type="submit"
                    disabled={!isSupabaseConfigured || authBusy}
                    className="w-full rounded-xl bg-orange-500 py-2.5 text-sm font-semibold text-white disabled:opacity-50"
                  >
                    {authBusy ? 'Aguarde…' : isSignUp ? 'Criar conta' : 'Entrar'}
                  </button>
                </form>

                <button
                  type="button"
                  onClick={() => {
                    setOfflineMode(true)
                    setTab('chat')
                  }}
                  className="w-full py-2 text-xs font-semibold text-gray-500 hover:underline"
                >
                  Continuar offline
                </button>
              </>
            )}
          </section>
        )}
      </main>
    </div>
  )
}
