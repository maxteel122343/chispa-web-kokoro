import { useCallback, useEffect, useMemo, useRef, useState } from 'react'
import {
  DEFAULT_TARGET_CODE,
  formatUtcDate,
  getNativeLanguageName,
  getTargetLanguage,
  type ActiveGrammarVoiceContext,
  type AuthUiState,
  type CefrLevel,
  type ConversationEntity,
  type FlashcardEntity,
  type GameMode,
  type GameType,
  type GeneratedCardDraft,
  type KokoroVoice,
  type MemoryCategory,
  type RoastIntensity,
  type StudyLessonEntity,
  type StudySituation,
  type TtsVoiceMode,
  type TutorReply,
  type UserLanguageEntity,
  type VoiceInteractionState,
} from '../data/models'
import { recommendedKokoroVoice } from '../data/kokoro'
import { calculateGameXp, grammarTopics as seedGrammarTopics, starterPhrasebook } from '../data/practiceCatalog'
import { planTemplatesForLevel, scorePlacement, starterCardsFor } from '../data/seedCatalog'
import { todayUtcEpochDay, updateSm2 } from '../data/sm2'
import { loadSnapshot, saveSnapshot, type ChispaDatabaseSnapshot } from './storage'
import { BrowserSpeechRecognizer, LiveMicMonitor } from './speechRecognition'
import { fetchInitialAuthState, getSupabaseClient, initSupabase, syncTablesToSupabase } from './supabase'
import { fetchKokoroVoices, speakWithSelectedMode, stopAllSpeech, unlockAudioPlayback } from './tts'

function allocId(db: ChispaDatabaseSnapshot): number {
  const id = db.nextId
  db.nextId += 1
  return id
}

function buildPlanLessons(db: ChispaDatabaseSnapshot, languageCode: string, level: CefrLevel): StudyLessonEntity[] {
  const templates = planTemplatesForLevel(level)
  const out: StudyLessonEntity[] = []
  let day = 1
  for (const unit of templates) {
    unit.objectives.forEach((objective, idx) => {
      const lessonType = unit.lessonTypes[idx] ?? 'speaking'
      const capType = lessonType.charAt(0).toUpperCase() + lessonType.slice(1)
      out.push({
        id: allocId(db),
        studyLanguageCode: languageCode,
        week: unit.unitNumber,
        day: day++,
        unitTitle: `Unit ${unit.unitNumber} · ${unit.title}`,
        title: `${capType}: ${objective}`,
        lessonType,
        objectivesText: objective,
        estimatedMinutes: lessonType === 'speaking' ? 10 : 15,
        isCompleted: false,
      })
    })
  }
  return out
}

function ensureSeedsForLanguage(db: ChispaDatabaseSnapshot, languageCode: string, level: CefrLevel): void {
  if (!db.lessons.some((l) => l.studyLanguageCode === languageCode)) {
    db.lessons.push(...buildPlanLessons(db, languageCode, level))
  }
  const todayDay = todayUtcEpochDay()
  if (!db.flashcards.some((c) => c.studyLanguageCode === languageCode)) {
    for (const draft of starterCardsFor(languageCode)) {
      db.flashcards.push({
        id: allocId(db),
        studyLanguageCode: languageCode,
        word: draft.word,
        definition: draft.definition,
        translation: draft.translation,
        exampleSentence: draft.exampleSentence,
        source: 'starter',
        interval: 0,
        repetitions: 0,
        easeFactor: 2.5,
        nextReviewEpochDay: todayDay,
        suspended: false,
        createdAt: Date.now(),
      })
    }
  }
  if (!db.grammarTopics.some((t) => t.studyLanguageCode === languageCode)) {
    for (const tpl of seedGrammarTopics()) {
      db.grammarTopics.push({
        id: allocId(db),
        studyLanguageCode: languageCode,
        slug: tpl.slug,
        title: tpl.title,
        category: tpl.category,
        cefrLevel: tpl.cefrLevel,
        summary: tpl.summary,
        attemptsCount: 0,
        correctCount: 0,
        completedSessions: 0,
        lastPracticedAt: null,
      })
    }
  }
  if (!db.phrasebookEntries.some((p) => p.studyLanguageCode === languageCode)) {
    for (const item of starterPhrasebook(languageCode)) {
      db.phrasebookEntries.push({
        id: allocId(db),
        studyLanguageCode: languageCode,
        phrase: item.phrase,
        translation: item.translation,
        category: item.category,
        note: item.note,
        cefrLevel: item.cefrLevel,
        createdAt: Date.now(),
      })
    }
  }
}

function awardXpAndStreak(db: ChispaDatabaseSnapshot, languageCode: string, xpDelta: number): void {
  const lang = db.languages.find((l) => l.code === languageCode)
  if (!lang) return
  const todayStr = formatUtcDate(Date.now())
  const yesterdayStr = formatUtcDate(Date.now() - 86_400_000)
  const newStreak =
    lang.lastActiveDate === todayStr
      ? Math.max(1, lang.streakDays)
      : lang.lastActiveDate === yesterdayStr
        ? lang.streakDays + 1
        : 1
  lang.xpTotal += xpDelta
  lang.streakDays = newStreak
  lang.lastActiveDate = todayStr
}

function cloneDb(db: ChispaDatabaseSnapshot): ChispaDatabaseSnapshot {
  return structuredClone(db)
}

export function useChispaStore() {
  const [db, setDb] = useState<ChispaDatabaseSnapshot>(() => {
    const loaded = loadSnapshot()
    if (!loaded.languages.some((l) => l.isActive)) {
      const existing = loaded.languages[0]
      if (existing) {
        existing.isActive = true
        ensureSeedsForLanguage(loaded, existing.code, existing.cefrLevel)
      } else {
        loaded.languages.push({
          code: DEFAULT_TARGET_CODE,
          cefrLevel: 'A1',
          planWeeks: 8,
          daysPerWeek: 4,
          currentDay: 1,
          xpTotal: 0,
          streakDays: 0,
          lastActiveDate: null,
          isActive: true,
        })
        ensureSeedsForLanguage(loaded, DEFAULT_TARGET_CODE, 'A1')
      }
      saveSnapshot(loaded)
    } else {
      const active = loaded.languages.find((l) => l.isActive)!
      ensureSeedsForLanguage(loaded, active.code, active.cefrLevel)
    }
    return loaded
  })

  const dbRef = useRef(db)
  dbRef.current = db

  const commit = useCallback((updater: (draft: ChispaDatabaseSnapshot) => void) => {
    setDb((prev) => {
      const next = cloneDb(prev)
      updater(next)
      saveSnapshot(next)
      dbRef.current = next
      return next
    })
  }, [])

  const [selectedChatId, setSelectedChatId] = useState<number | null>(null)
  const [activeVoiceConvId, setActiveVoiceConvId] = useState<number | null>(null)
  const [isChatSending, setIsChatSending] = useState(false)
  const [liveAiEnabled, setLiveAiEnabled] = useState(false)
  const [statusBanner, setStatusBanner] = useState<string | null>(null)

  const [kokoroVoices, setKokoroVoices] = useState<KokoroVoice[]>([])
  const [isLoadingKokoroVoices, setIsLoadingKokoroVoices] = useState(false)
  const [kokoroVoicesError, setKokoroVoicesError] = useState<string | null>(null)
  const voicesLoadedRef = useRef(false)

  const [authState, setAuthState] = useState<AuthUiState>({ kind: 'not_configured' })
  const [isSyncing, setIsSyncing] = useState(false)
  const [isAuthBusy, setIsAuthBusy] = useState(false)
  const [authError, setAuthError] = useState<string | null>(null)
  const [authInfo, setAuthInfo] = useState<string | null>(null)

  const [voiceState, setVoiceState] = useState<VoiceInteractionState>({
    phase: 'IDLE',
    partialTranscript: '',
    lastUserUtterance: '',
    lastReply: null,
    audioLevel: 0,
    conversationSessionActive: false,
    errorMessage: null,
    activeSituation: null,
    activeGrammarContext: null,
  })

  const recognizerRef = useRef<BrowserSpeechRecognizer | null>(null)
  const micMonitorRef = useRef<LiveMicMonitor | null>(null)
  const voiceStateRef = useRef(voiceState)
  voiceStateRef.current = voiceState
  const convSessionRef = useRef(false)
  const activeVoiceConvIdRef = useRef<number | null>(null)
  activeVoiceConvIdRef.current = activeVoiceConvId
  const nudgeTimerRef = useRef<number | null>(null)
  const nudgeCountRef = useRef(0)
  const restartTimerRef = useRef<number | null>(null)
  const startListeningLoopRef = useRef<() => void>(() => {})
  const triggerNudgeRef = useRef<() => void>(() => {})
  const lastLevelPaintRef = useRef(0)

  const clearConversationTimers = useCallback(() => {
    if (nudgeTimerRef.current !== null) {
      window.clearTimeout(nudgeTimerRef.current)
      nudgeTimerRef.current = null
    }
    if (restartTimerRef.current !== null) {
      window.clearTimeout(restartTimerRef.current)
      restartTimerRef.current = null
    }
  }, [])

  // Load server config (AI key availability + Supabase creds)
  useEffect(() => {
    let active = true
    fetch('/api/config')
      .then((r) => (r.ok ? r.json() : null))
      .then(async (cfg: { liveAiEnabled?: boolean; supabaseUrl?: string; supabaseAnonKey?: string } | null) => {
        if (!active || !cfg) return
        setLiveAiEnabled(Boolean(cfg.liveAiEnabled))
        const sb = initSupabase(cfg.supabaseUrl, cfg.supabaseAnonKey)
        if (sb) {
          const initial = await fetchInitialAuthState()
          if (active) setAuthState(initial)
          sb.auth.onAuthStateChange((_ev, session) => {
            if (!active) return
            if (session?.user) {
              setAuthState({
                kind: 'signed_in',
                user: { id: session.user.id, email: session.user.email ?? null },
              })
            } else {
              setAuthState({ kind: 'signed_out' })
            }
          })
        }
      })
      .catch(() => {
        // Offline mode continues silently
      })
    return () => {
      active = false
    }
  }, [])

  // Auto-dismiss status banner after 3.5s
  useEffect(() => {
    if (!statusBanner) return
    const t = window.setTimeout(() => setStatusBanner(null), 3500)
    return () => window.clearTimeout(t)
  }, [statusBanner])

  // Cleanup speech and mic stream on unmount
  useEffect(() => {
    return () => {
      convSessionRef.current = false
      clearConversationTimers()
      recognizerRef.current?.stop(true)
      micMonitorRef.current?.close()
      stopAllSpeech()
    }
  }, [clearConversationTimers])

  const activeLanguage = useMemo<UserLanguageEntity>(() => {
    return (
      db.languages.find((l) => l.isActive) ??
      db.languages[0] ?? {
        code: DEFAULT_TARGET_CODE,
        cefrLevel: 'A1',
        planWeeks: 8,
        daysPerWeek: 4,
        currentDay: 1,
        xpTotal: 0,
        streakDays: 0,
        lastActiveDate: null,
        isActive: true,
      }
    )
  }, [db.languages])

  const activeCode = activeLanguage.code

  const lessons = useMemo(
    () =>
      db.lessons
        .filter((l) => l.studyLanguageCode === activeCode)
        .sort((a, b) => a.day - b.day),
    [db.lessons, activeCode],
  )

  const flashcards = useMemo(
    () =>
      db.flashcards
        .filter((c) => c.studyLanguageCode === activeCode)
        .sort((a, b) => b.createdAt - a.createdAt),
    [db.flashcards, activeCode],
  )

  const dueFlashcards = useMemo(() => {
    const today = todayUtcEpochDay()
    return flashcards
      .filter((c) => !c.suspended && c.nextReviewEpochDay <= today)
      .sort((a, b) => a.nextReviewEpochDay - b.nextReviewEpochDay)
  }, [flashcards])

  const conversations = useMemo(
    () =>
      db.conversations
        .filter((c) => c.studyLanguageCode === activeCode)
        .sort((a, b) => b.updatedAt - a.updatedAt),
    [db.conversations, activeCode],
  )

  const effectiveSelectedChatId = useMemo(() => {
    if (selectedChatId && conversations.some((c) => c.id === selectedChatId)) {
      return selectedChatId
    }
    return conversations[0]?.id ?? null
  }, [selectedChatId, conversations])

  const activeChatMessages = useMemo(() => {
    if (!effectiveSelectedChatId) return []
    return db.messages
      .filter((m) => m.conversationId === effectiveSelectedChatId)
      .sort((a, b) => a.createdAt - b.createdAt)
  }, [db.messages, effectiveSelectedChatId])

  const gameSessions = useMemo(
    () =>
      db.gameSessions
        .filter((g) => g.studyLanguageCode === activeCode)
        .sort((a, b) => b.createdAt - a.createdAt),
    [db.gameSessions, activeCode],
  )

  const grammarTopics = useMemo(
    () =>
      db.grammarTopics
        .filter((t) => t.studyLanguageCode === activeCode)
        .sort((a, b) => a.id - b.id),
    [db.grammarTopics, activeCode],
  )

  const grammarSessions = useMemo(
    () =>
      db.grammarSessions
        .filter((s) => s.studyLanguageCode === activeCode)
        .sort((a, b) => b.createdAt - a.createdAt),
    [db.grammarSessions, activeCode],
  )

  const phrasebookEntries = useMemo(
    () =>
      db.phrasebookEntries
        .filter((p) => p.studyLanguageCode === activeCode)
        .sort((a, b) => b.createdAt - a.createdAt),
    [db.phrasebookEntries, activeCode],
  )

  const situationHistory = useMemo(
    () =>
      db.situationHistory
        .filter((s) => s.studyLanguageCode === activeCode)
        .sort((a, b) => b.startedAt - a.startedAt),
    [db.situationHistory, activeCode],
  )

  const memories = useMemo(
    () => [...db.memories].sort((a, b) => b.createdAt - a.createdAt),
    [db.memories],
  )

  const resolvedKokoroVoiceForLanguage = useCallback(
    (languageCode: string): string | null => {
      const saved = dbRef.current.preferences.kokoroVoiceIds[languageCode]
      if (saved && saved.trim()) return saved.trim()
      return recommendedKokoroVoice(languageCode)
    },
    [],
  )

  const loadKokoroVoices = useCallback(async (force = false) => {
    if (voicesLoadedRef.current && !force) return
    setIsLoadingKokoroVoices(true)
    setKokoroVoicesError(null)
    try {
      const list = await fetchKokoroVoices()
      setKokoroVoices(list)
      voicesLoadedRef.current = true
    } catch (err) {
      setKokoroVoicesError(
        err instanceof Error ? err.message : 'Unable to load Kokoro voice catalog.',
      )
    } finally {
      setIsLoadingKokoroVoices(false)
    }
  }, [])

  const speakText = useCallback(
    (text: string, onDone?: () => void, onFail?: (msg: string) => void) => {
      const prefs = dbRef.current.preferences
      const langCode = (dbRef.current.languages.find((l) => l.isActive)?.code ?? DEFAULT_TARGET_CODE)
      const voiceId = resolvedKokoroVoiceForLanguage(langCode)
      void speakWithSelectedMode({
        text,
        languageCode: langCode,
        voiceMode: prefs.ttsVoiceMode,
        kokoroVoiceId: voiceId,
        onStarted: () => {
          setVoiceState((prev) => (prev.phase === 'THINKING' || prev.phase === 'SPEAKING' ? { ...prev, phase: 'SPEAKING' } : prev))
        },
        onFinished: () => {
          onDone?.()
        },
        onError: (msg) => {
          if (onFail) {
            onFail(msg)
          } else {
            setStatusBanner(msg)
          }
        },
      })
    },
    [resolvedKokoroVoiceForLanguage],
  )

  // Preferences setters
  const setNativeLanguage = useCallback((code: string) => {
    commit((d) => {
      d.preferences.nativeLanguage = code
    })
  }, [commit])

  const setRoastIntensity = useCallback((intensity: RoastIntensity) => {
    commit((d) => {
      d.preferences.roastIntensity = intensity
    })
  }, [commit])

  const setAutoSpeak = useCallback((enabled: boolean) => {
    commit((d) => {
      d.preferences.autoSpeakEnabled = enabled
    })
  }, [commit])

  const setConversationMode = useCallback((enabled: boolean) => {
    commit((d) => {
      d.preferences.conversationModeEnabled = enabled
    })
    if (!enabled) {
      convSessionRef.current = false
      clearConversationTimers()
      recognizerRef.current?.stop(true)
      micMonitorRef.current?.close()
      setVoiceState((prev) => ({
        ...prev,
        conversationSessionActive: false,
        phase: prev.phase === 'LISTENING' ? 'IDLE' : prev.phase,
        partialTranscript: '',
        audioLevel: 0,
      }))
    }
  }, [clearConversationTimers, commit])

  const setTtsVoiceMode = useCallback((mode: TtsVoiceMode) => {
    commit((d) => {
      d.preferences.ttsVoiceMode = mode
    })
    stopAllSpeech()
    setVoiceState((prev) => (prev.phase === 'SPEAKING' ? { ...prev, phase: 'IDLE' } : prev))
  }, [commit])

  const setKokoroVoiceId = useCallback((languageCode: string, voiceId: string) => {
    commit((d) => {
      if (!voiceId.trim()) {
        delete d.preferences.kokoroVoiceIds[languageCode]
      } else {
        d.preferences.kokoroVoiceIds[languageCode] = voiceId.trim()
      }
    })
  }, [commit])

  const completeOnboarding = useCallback(
    (targetCode: string, level: CefrLevel, intensity: RoastIntensity, nativeCode: string) => {
      commit((d) => {
        d.preferences.nativeLanguage = nativeCode
        d.preferences.roastIntensity = intensity
        d.preferences.onboardingCompleted = true
        for (const l of d.languages) l.isActive = false
        let target = d.languages.find((l) => l.code === targetCode)
        if (!target) {
          target = {
            code: targetCode,
            cefrLevel: level,
            planWeeks: 8,
            daysPerWeek: 4,
            currentDay: 1,
            xpTotal: 0,
            streakDays: 0,
            lastActiveDate: null,
            isActive: true,
          }
          d.languages.push(target)
        } else {
          target.cefrLevel = level
          target.isActive = true
        }
        d.lessons = d.lessons.filter((l) => l.studyLanguageCode !== targetCode)
        d.lessons.push(...buildPlanLessons(d, targetCode, level))
        ensureSeedsForLanguage(d, targetCode, level)
      })
    },
    [commit],
  )

  const switchOrAddLanguage = useCallback(
    (code: string) => {
      convSessionRef.current = false
      clearConversationTimers()
      stopAllSpeech()
      recognizerRef.current?.stop(true)
      micMonitorRef.current?.close()
      setSelectedChatId(null)
      setActiveVoiceConvId(null)
      setVoiceState({
        phase: 'IDLE',
        partialTranscript: '',
        lastUserUtterance: '',
        lastReply: null,
        audioLevel: 0,
        conversationSessionActive: false,
        errorMessage: null,
        activeSituation: null,
        activeGrammarContext: null,
      })
      commit((d) => {
        for (const l of d.languages) l.isActive = l.code === code
        let target = d.languages.find((l) => l.code === code)
        if (!target) {
          target = {
            code,
            cefrLevel: 'A1',
            planWeeks: 8,
            daysPerWeek: 4,
            currentDay: 1,
            xpTotal: 0,
            streakDays: 0,
            lastActiveDate: null,
            isActive: true,
          }
          d.languages.push(target)
        }
        ensureSeedsForLanguage(d, code, target.cefrLevel)
      })
      const lang = getTargetLanguage(code)
      setStatusBanner(`Switched to ${lang.flagEmoji} ${lang.name}`)
    },
    [clearConversationTimers, commit],
  )

  const callTutorApi = useCallback(
    async (opts: {
      userText: string
      languageCode: string
      conversationId?: number | null
      conversationMode?: boolean
      isNudge?: boolean
      situation: StudySituation | null
      grammarContext: ActiveGrammarVoiceContext | null
    }): Promise<TutorReply> => {
      const snapshot = dbRef.current
      const lang = snapshot.languages.find((l) => l.code === opts.languageCode)
      const targetMeta = getTargetLanguage(opts.languageCode)
      const nativeCode = snapshot.preferences.nativeLanguage
      const recentHistory = opts.conversationId
        ? snapshot.messages
            .filter((m) => m.conversationId === opts.conversationId)
            .sort((a, b) => a.createdAt - b.createdAt)
            .slice(-8)
            .map((m) => ({ role: m.role, content: m.content }))
        : []

      const resp = await fetch('/api/chat', {
        method: 'POST',
        headers: { 'Content-Type': 'application/json' },
        body: JSON.stringify({
          userText: opts.userText,
          targetLanguageCode: opts.languageCode,
          targetLanguageName: targetMeta.name,
          nativeLanguageCode: nativeCode,
          nativeLanguageName: getNativeLanguageName(nativeCode),
          cefrLevel: lang?.cefrLevel ?? 'A1',
          roastIntensity: snapshot.preferences.roastIntensity,
          conversationMode: Boolean(opts.conversationMode),
          isNudge: Boolean(opts.isNudge),
          recentHistory,
          activeSituation: opts.situation
            ? {
                title: opts.situation.title,
                category: opts.situation.category,
                scenario: opts.situation.scenario,
                role: opts.situation.role,
                objective: opts.situation.objective,
              }
            : null,
          grammarContext: opts.grammarContext
            ? {
                topicTitle: opts.grammarContext.topicTitle,
                cefrLevel: opts.grammarContext.cefrLevel,
                score: opts.grammarContext.score,
                totalQuestions: opts.grammarContext.totalQuestions,
                summary: opts.grammarContext.summary,
              }
            : null,
          memories: snapshot.memories.slice(0, 10).map((m) => ({ category: m.category, content: m.content })),
        }),
      })
      if (!resp.ok) {
        throw new Error(`Tutor API returned HTTP ${resp.status}`)
      }
      return (await resp.json()) as TutorReply
    },
    [],
  )

  const persistTutorTurn = useCallback(
    (opts: {
      conversationId: number | null
      languageCode: string
      userText: string
      source: 'voice' | 'chat'
      situation: StudySituation | null
      grammarContext: ActiveGrammarVoiceContext | null
      reply: TutorReply
    }): number => {
      let resultConvId = opts.conversationId ?? 0
      commit((d) => {
        const now = Date.now()
        let conv: ConversationEntity | undefined = opts.conversationId
          ? d.conversations.find((c) => c.id === opts.conversationId)
          : undefined
        if (!conv) {
          const title =
            opts.situation?.title ??
            (opts.grammarContext ? `Grammar · ${opts.grammarContext.topicTitle}` : opts.userText.trim().slice(0, 36) || 'Chispa Session')
          conv = {
            id: allocId(d),
            studyLanguageCode: opts.languageCode,
            title,
            source: opts.source,
            situationId: opts.situation?.id ?? null,
            createdAt: now,
            updatedAt: now,
          }
          d.conversations.push(conv)
        } else {
          conv.updatedAt = now
        }
        resultConvId = conv.id
        d.messages.push({
          id: allocId(d),
          conversationId: conv.id,
          role: 'user',
          content: opts.userText.trim(),
          correction: '',
          roast: '',
          nextChallenge: '',
          isPlaceholder: false,
          createdAt: now,
        })
        d.messages.push({
          id: allocId(d),
          conversationId: conv.id,
          role: 'assistant',
          content: opts.reply.spokenText,
          correction: opts.reply.correction,
          roast: opts.reply.roast,
          nextChallenge: opts.reply.nextChallenge,
          isPlaceholder: opts.reply.isPlaceholder,
          createdAt: now + 1,
        })
        awardXpAndStreak(d, opts.languageCode, opts.reply.xpAwarded)
      })
      return resultConvId
    },
    [commit],
  )

  const armProactiveNudge = useCallback(() => {
    if (nudgeTimerRef.current !== null) {
      window.clearTimeout(nudgeTimerRef.current)
      nudgeTimerRef.current = null
    }
    if (!convSessionRef.current || nudgeCountRef.current >= 2) return
    nudgeTimerRef.current = window.setTimeout(() => {
      if (convSessionRef.current && voiceStateRef.current.phase === 'LISTENING' && !voiceStateRef.current.partialTranscript) {
        triggerNudgeRef.current()
      }
    }, 10_000)
  }, [])

  const submitVoiceUtterance = useCallback(
    async (text: string, isNudge = false) => {
      const clean = text.trim()
      if (!clean && !isNudge) return
      clearConversationTimers()
      micMonitorRef.current?.setBargeInArmed(false)
      recognizerRef.current?.stop(true)
      stopAllSpeech()

      if (!isNudge) {
        nudgeCountRef.current = 0
      }

      const langCode = dbRef.current.languages.find((l) => l.isActive)?.code ?? DEFAULT_TARGET_CODE
      const curState = voiceStateRef.current
      const convMode = dbRef.current.preferences.conversationModeEnabled || convSessionRef.current
      const convIdBefore = activeVoiceConvIdRef.current

      setVoiceState((prev) => ({
        ...prev,
        phase: 'THINKING',
        partialTranscript: '',
        lastUserUtterance: isNudge ? prev.lastUserUtterance : clean,
        errorMessage: null,
      }))

      try {
        const reply = await callTutorApi({
          userText: isNudge ? '(silence nudge)' : clean,
          languageCode: langCode,
          conversationId: convIdBefore,
          conversationMode: convMode,
          isNudge,
          situation: curState.activeSituation,
          grammarContext: curState.activeGrammarContext,
        })

        if (!isNudge) {
          const convId = persistTutorTurn({
            conversationId: convIdBefore,
            languageCode: langCode,
            userText: clean,
            source: 'voice',
            situation: curState.activeSituation,
            grammarContext: curState.activeGrammarContext,
            reply,
          })
          setActiveVoiceConvId(convId)
          activeVoiceConvIdRef.current = convId
        }

        const shouldSpeak = dbRef.current.preferences.autoSpeakEnabled
        setVoiceState((prev) => ({
          ...prev,
          phase: shouldSpeak ? 'SPEAKING' : 'IDLE',
          lastReply: reply,
          errorMessage: null,
        }))

        const afterTurn = () => {
          micMonitorRef.current?.setBargeInArmed(false)
          if (convSessionRef.current) {
            restartTimerRef.current = window.setTimeout(() => {
              if (convSessionRef.current) {
                startListeningLoopRef.current()
              }
            }, 220)
          } else {
            setVoiceState((prev) => ({ ...prev, phase: 'IDLE' }))
          }
        }

        if (shouldSpeak) {
          // Arm real-time barge-in slightly after audio begins so speaker start doesn't false-cut
          const bargeArmTimer = window.setTimeout(() => {
            if (convSessionRef.current && voiceStateRef.current.phase === 'SPEAKING') {
              micMonitorRef.current?.setBargeInArmed(true)
            }
          }, 450)
          speakText(
            reply.spokenText,
            () => {
              window.clearTimeout(bargeArmTimer)
              afterTurn()
            },
            (errMsg) => {
              window.clearTimeout(bargeArmTimer)
              micMonitorRef.current?.setBargeInArmed(false)
              setVoiceState((prev) => ({ ...prev, phase: 'IDLE', errorMessage: errMsg }))
              // Keep conversation loop usable visually even if TTS errored
              if (convSessionRef.current && dbRef.current.preferences.ttsVoiceMode === 'SYSTEM') {
                afterTurn()
              }
            },
          )
        } else {
          afterTurn()
        }
      } catch (err) {
        micMonitorRef.current?.setBargeInArmed(false)
        setVoiceState((prev) => ({
          ...prev,
          phase: 'IDLE',
          errorMessage: err instanceof Error ? err.message : 'Unable to reach tutor right now.',
        }))
      }
    },
    [callTutorApi, clearConversationTimers, persistTutorTurn, speakText],
  )

  triggerNudgeRef.current = () => {
    if (!convSessionRef.current) return
    nudgeCountRef.current += 1
    void submitVoiceUtterance('', true)
  }

  const startRecognitionCycle = useCallback(() => {
    const langCode = dbRef.current.languages.find((l) => l.isActive)?.code ?? DEFAULT_TARGET_CODE
    const target = getTargetLanguage(langCode)
    const convMode = dbRef.current.preferences.conversationModeEnabled || convSessionRef.current

    if (!recognizerRef.current) {
      recognizerRef.current = new BrowserSpeechRecognizer()
    }

    micMonitorRef.current?.setBargeInArmed(false)
    setVoiceState((prev) => ({
      ...prev,
      phase: 'LISTENING',
      partialTranscript: '',
      errorMessage: null,
    }))

    if (convSessionRef.current) {
      armProactiveNudge()
    }

    const started = recognizerRef.current.start({
      bcp47: target.bcp47,
      autoSubmitOnSilence: convMode,
      silenceMs: 1150,
      onPartial: (t) => {
        if (t && nudgeTimerRef.current !== null) {
          window.clearTimeout(nudgeTimerRef.current)
          nudgeTimerRef.current = null
        }
        setVoiceState((prev) => ({ ...prev, partialTranscript: t }))
      },
      onFinal: (t) => {
        void submitVoiceUtterance(t)
      },
      onError: (msg, fatal) => {
        clearConversationTimers()
        if (fatal) {
          convSessionRef.current = false
          micMonitorRef.current?.close()
          setVoiceState((prev) => ({
            ...prev,
            phase: 'IDLE',
            conversationSessionActive: false,
            audioLevel: 0,
            errorMessage: msg,
          }))
        } else {
          setVoiceState((prev) => ({ ...prev, phase: 'IDLE', errorMessage: msg }))
        }
      },
      onEnd: (hadText) => {
        if (hadText) return
        // Browser ended recognition on quiet air — auto-restart seamlessly in conversation mode
        if (convSessionRef.current && voiceStateRef.current.phase === 'LISTENING') {
          restartTimerRef.current = window.setTimeout(() => {
            if (convSessionRef.current && voiceStateRef.current.phase === 'LISTENING') {
              startListeningLoopRef.current()
            }
          }, 180)
        } else if (!convSessionRef.current) {
          setVoiceState((prev) => (prev.phase === 'LISTENING' ? { ...prev, phase: 'IDLE' } : prev))
        }
      },
    })

    if (!started) {
      clearConversationTimers()
      convSessionRef.current = false
      micMonitorRef.current?.close()
      setVoiceState((prev) => ({
        ...prev,
        phase: 'IDLE',
        conversationSessionActive: false,
        audioLevel: 0,
      }))
    }
  }, [armProactiveNudge, clearConversationTimers, submitVoiceUtterance])

  startListeningLoopRef.current = startRecognitionCycle

  const startVoiceListening = useCallback(async () => {
    unlockAudioPlayback()
    stopAllSpeech()
    clearConversationTimers()

    const convMode = dbRef.current.preferences.conversationModeEnabled
    if (convMode) {
      convSessionRef.current = true
      nudgeCountRef.current = 0
      setVoiceState((prev) => ({ ...prev, conversationSessionActive: true, errorMessage: null }))
    }

    if (!micMonitorRef.current) {
      micMonitorRef.current = new LiveMicMonitor()
    }
    micMonitorRef.current.setCallbacks({
      onLevel: (level) => {
        const now = performance.now()
        if (now - lastLevelPaintRef.current > 65) {
          lastLevelPaintRef.current = now
          setVoiceState((prev) => (Math.abs(prev.audioLevel - level) > 0.03 ? { ...prev, audioLevel: level } : prev))
        }
      },
      onBargeIn: () => {
        // Real-time barge-in: cut Chispa mid-sentence and immediately listen!
        if (!convSessionRef.current) return
        stopAllSpeech()
        nudgeCountRef.current = 0
        startListeningLoopRef.current()
      },
    })

    const micRes = await micMonitorRef.current.open()
    if (!micRes.ok) {
      convSessionRef.current = false
      setVoiceState((prev) => ({
        ...prev,
        phase: 'IDLE',
        conversationSessionActive: false,
        audioLevel: 0,
        errorMessage: micRes.message,
      }))
      return
    }

    startRecognitionCycle()
  }, [clearConversationTimers, startRecognitionCycle])

  const stopVoiceListeningAndSubmit = useCallback(() => {
    clearConversationTimers()
    const captured = recognizerRef.current?.finish() ?? ''
    if (captured) {
      void submitVoiceUtterance(captured)
    } else if (!convSessionRef.current) {
      micMonitorRef.current?.close()
      setVoiceState((prev) => ({ ...prev, phase: 'IDLE', partialTranscript: '', audioLevel: 0 }))
    }
  }, [clearConversationTimers, submitVoiceUtterance])

  const interruptSpeaking = useCallback(() => {
    clearConversationTimers()
    stopAllSpeech()
    micMonitorRef.current?.setBargeInArmed(false)
    if (convSessionRef.current) {
      // Manual barge-in jumps straight back to listening instead of ending the call
      nudgeCountRef.current = 0
      startListeningLoopRef.current()
    } else {
      recognizerRef.current?.stop(true)
      micMonitorRef.current?.close()
      setVoiceState((prev) => ({ ...prev, phase: 'IDLE', partialTranscript: '', audioLevel: 0 }))
    }
  }, [clearConversationTimers])

  const endConversationSession = useCallback(() => {
    convSessionRef.current = false
    clearConversationTimers()
    stopAllSpeech()
    recognizerRef.current?.stop(true)
    micMonitorRef.current?.close()
    setVoiceState((prev) => ({
      ...prev,
      phase: 'IDLE',
      conversationSessionActive: false,
      partialTranscript: '',
      audioLevel: 0,
    }))
  }, [clearConversationTimers])

  const clearVoiceError = useCallback(() => {
    setVoiceState((prev) => ({ ...prev, errorMessage: null }))
  }, [])

  const startSituationRoleplay = useCallback(
    (situation: StudySituation) => {
      const langCode = dbRef.current.languages.find((l) => l.isActive)?.code ?? DEFAULT_TARGET_CODE
      commit((d) => {
        d.situationHistory.push({
          id: allocId(d),
          studyLanguageCode: langCode,
          situationId: situation.id,
          situationTitle: situation.title,
          category: situation.category,
          turnsCount: 1,
          startedAt: Date.now(),
        })
      })
      setActiveVoiceConvId(null)
      setVoiceState((prev) => ({
        ...prev,
        activeSituation: situation,
        activeGrammarContext: null,
        errorMessage: null,
      }))
      setStatusBanner(`Roleplay active: ${situation.title}`)
    },
    [commit],
  )

  const exitSituationRoleplay = useCallback(() => {
    setVoiceState((prev) => ({ ...prev, activeSituation: null }))
    setActiveVoiceConvId(null)
  }, [])

  const startGrammarVoicePractice = useCallback((ctx: ActiveGrammarVoiceContext) => {
    setActiveVoiceConvId(null)
    setVoiceState((prev) => ({
      ...prev,
      activeGrammarContext: ctx,
      activeSituation: null,
      errorMessage: null,
    }))
    setStatusBanner(`Grammar voice active: ${ctx.topicTitle}`)
  }, [])

  const exitGrammarVoicePractice = useCallback(() => {
    setVoiceState((prev) => ({ ...prev, activeGrammarContext: null }))
    setActiveVoiceConvId(null)
  }, [])

  // Chat actions
  const selectConversation = useCallback((id: number) => {
    setSelectedChatId(id)
  }, [])

  const startNewChat = useCallback(() => {
    const langCode = dbRef.current.languages.find((l) => l.isActive)?.code ?? DEFAULT_TARGET_CODE
    let newId = 0
    commit((d) => {
      const now = Date.now()
      newId = allocId(d)
      d.conversations.push({
        id: newId,
        studyLanguageCode: langCode,
        title: 'New Chat',
        source: 'chat',
        situationId: null,
        createdAt: now,
        updatedAt: now,
      })
    })
    setSelectedChatId(newId)
  }, [commit])

  const deleteConversation = useCallback(
    (conversationId: number) => {
      commit((d) => {
        d.conversations = d.conversations.filter((c) => c.id !== conversationId)
        d.messages = d.messages.filter((m) => m.conversationId !== conversationId)
      })
      if (selectedChatId === conversationId) setSelectedChatId(null)
    },
    [commit, selectedChatId],
  )

  const sendChatMessage = useCallback(
    async (text: string) => {
      const clean = text.trim()
      if (!clean || isChatSending) return
      setIsChatSending(true)
      const langCode = dbRef.current.languages.find((l) => l.isActive)?.code ?? DEFAULT_TARGET_CODE
      try {
        const reply = await callTutorApi({
          userText: clean,
          languageCode: langCode,
          situation: null,
          grammarContext: null,
        })
        const convId = persistTutorTurn({
          conversationId: effectiveSelectedChatId,
          languageCode: langCode,
          userText: clean,
          source: 'chat',
          situation: null,
          grammarContext: null,
          reply,
        })
        setSelectedChatId(convId)
      } catch (err) {
        setStatusBanner(err instanceof Error ? err.message : 'Failed to send message.')
      } finally {
        setIsChatSending(false)
      }
    },
    [callTutorApi, effectiveSelectedChatId, isChatSending, persistTutorTurn],
  )

  // Study plan & placement
  const toggleLessonCompleted = useCallback(
    (lesson: StudyLessonEntity) => {
      commit((d) => {
        const target = d.lessons.find((l) => l.id === lesson.id)
        if (!target) return
        target.isCompleted = !target.isCompleted
        if (target.isCompleted) {
          awardXpAndStreak(d, target.studyLanguageCode, 25)
        }
      })
    },
    [commit],
  )

  const completePlacementTest = useCallback(
    (answers: Record<string, string>) => {
      const level = scorePlacement(answers)
      const langCode = dbRef.current.languages.find((l) => l.isActive)?.code ?? DEFAULT_TARGET_CODE
      commit((d) => {
        const lang = d.languages.find((l) => l.code === langCode)
        if (lang) lang.cefrLevel = level
        d.lessons = d.lessons.filter((l) => l.studyLanguageCode !== langCode)
        d.lessons.push(...buildPlanLessons(d, langCode, level))
      })
      setStatusBanner(`Placement complete: level set to ${level}`)
      return level
    },
    [commit],
  )

  // Flashcards (SM-2)
  const reviewCard = useCallback(
    (card: FlashcardEntity, quality: number) => {
      commit((d) => {
        const target = d.flashcards.find((c) => c.id === card.id)
        if (!target) return
        const sm2 = updateSm2(
          quality,
          target.repetitions,
          target.interval,
          target.easeFactor,
          todayUtcEpochDay(),
        )
        target.interval = sm2.interval
        target.repetitions = sm2.repetitions
        target.easeFactor = sm2.easeFactor
        target.nextReviewEpochDay = sm2.nextReviewEpochDay
        awardXpAndStreak(d, target.studyLanguageCode, quality >= 3 ? 8 : 3)
      })
    },
    [commit],
  )

  const addFlashcard = useCallback(
    (word: string, definition: string, translation: string, exampleSentence: string, source = 'manual') => {
      if (!word.trim()) return
      const langCode = dbRef.current.languages.find((l) => l.isActive)?.code ?? DEFAULT_TARGET_CODE
      commit((d) => {
        d.flashcards.push({
          id: allocId(d),
          studyLanguageCode: langCode,
          word: word.trim(),
          definition: definition.trim(),
          translation: translation.trim(),
          exampleSentence: exampleSentence.trim(),
          source,
          interval: 0,
          repetitions: 0,
          easeFactor: 2.5,
          nextReviewEpochDay: todayUtcEpochDay(),
          suspended: false,
          createdAt: Date.now(),
        })
      })
      setStatusBanner(`Saved "${word.trim()}" to Cards`)
    },
    [commit],
  )

  const savePhraseToFlashcards = useCallback(
    (phrase: string) => {
      const clean = phrase.trim().slice(0, 140)
      if (!clean) return
      addFlashcard(clean, 'Saved from Chispa session', '', clean, 'tutor')
    },
    [addFlashcard],
  )

  const toggleCardSuspended = useCallback(
    (card: FlashcardEntity) => {
      commit((d) => {
        const target = d.flashcards.find((c) => c.id === card.id)
        if (target) target.suspended = !target.suspended
      })
    },
    [commit],
  )

  const deleteFlashcard = useCallback(
    (cardId: number) => {
      commit((d) => {
        d.flashcards = d.flashcards.filter((c) => c.id !== cardId)
      })
    },
    [commit],
  )

  const generateFlashcards = useCallback(
    async (topic: string, count: number) => {
      const langCode = dbRef.current.languages.find((l) => l.isActive)?.code ?? DEFAULT_TARGET_CODE
      const lang = dbRef.current.languages.find((l) => l.code === langCode)
      const targetMeta = getTargetLanguage(langCode)
      const nativeCode = dbRef.current.preferences.nativeLanguage
      try {
        const resp = await fetch('/api/flashcards', {
          method: 'POST',
          headers: { 'Content-Type': 'application/json' },
          body: JSON.stringify({
            topic,
            count,
            targetLanguageCode: langCode,
            targetLanguageName: targetMeta.name,
            nativeLanguageCode: nativeCode,
            nativeLanguageName: getNativeLanguageName(nativeCode),
            cefrLevel: lang?.cefrLevel ?? 'A1',
          }),
        })
        if (!resp.ok) throw new Error('Failed to generate flashcards')
        const data = (await resp.json()) as { cards: GeneratedCardDraft[]; isPlaceholder?: boolean }
        const cards = Array.isArray(data.cards) ? data.cards : []
        commit((d) => {
          const today = todayUtcEpochDay()
          for (const draft of cards) {
            d.flashcards.push({
              id: allocId(d),
              studyLanguageCode: langCode,
              word: draft.word,
              definition: draft.definition,
              translation: draft.translation,
              exampleSentence: draft.exampleSentence,
              source: data.isPlaceholder ? 'ai_sample' : 'ai',
              interval: 0,
              repetitions: 0,
              easeFactor: 2.5,
              nextReviewEpochDay: today,
              suspended: false,
              createdAt: Date.now(),
            })
          }
        })
        setStatusBanner(`Added ${cards.length} cards for "${topic.trim() || 'Everyday speaking'}"`)
      } catch {
        setStatusBanner('Unable to generate cards right now.')
      }
    },
    [commit],
  )

  // Games (45 XP daily cap)
  const recordGameCompletion = useCallback(
    (gameType: GameType, mode: GameMode, score: number, maxScore: number, detailsJson = '{}'): number => {
      const langCode = dbRef.current.languages.find((l) => l.isActive)?.code ?? DEFAULT_TARGET_CODE
      const today = formatUtcDate(Date.now())
      let awarded = 0
      commit((d) => {
        const lang = d.languages.find((l) => l.code === langCode)
        const earnedToday = d.gameSessions
          .filter((g) => g.studyLanguageCode === langCode && g.utcDate === today)
          .reduce((acc, g) => acc + g.xpAwarded, 0)
        awarded = calculateGameXp(score, earnedToday)
        d.gameSessions.push({
          id: allocId(d),
          studyLanguageCode: langCode,
          gameType,
          mode,
          cefrLevel: lang?.cefrLevel ?? 'A1',
          score,
          maxScore,
          xpAwarded: awarded,
          utcDate: today,
          detailsJson,
          createdAt: Date.now(),
        })
        if (awarded > 0) {
          awardXpAndStreak(d, langCode, awarded)
        }
      })
      return awarded
    },
    [commit],
  )

  // Grammar & Phrasebook
  const recordGrammarPractice = useCallback(
    (topicSlug: string, topicTitle: string, cefrLevel: CefrLevel, score: number, totalQuestions: number) => {
      const langCode = dbRef.current.languages.find((l) => l.isActive)?.code ?? DEFAULT_TARGET_CODE
      commit((d) => {
        const now = Date.now()
        d.grammarSessions.push({
          id: allocId(d),
          studyLanguageCode: langCode,
          topicSlug,
          topicTitle,
          cefrLevel,
          score,
          totalQuestions,
          answersJson: '[]',
          createdAt: now,
        })
        let topic = d.grammarTopics.find(
          (t) => t.studyLanguageCode === langCode && t.slug === topicSlug,
        )
        if (!topic) {
          topic = {
            id: allocId(d),
            studyLanguageCode: langCode,
            slug: topicSlug,
            title: topicTitle,
            category: 'Grammar',
            cefrLevel,
            summary: '',
            attemptsCount: 0,
            correctCount: 0,
            completedSessions: 0,
            lastPracticedAt: null,
          }
          d.grammarTopics.push(topic)
        }
        topic.attemptsCount += totalQuestions
        topic.correctCount += score
        topic.completedSessions += 1
        topic.lastPracticedAt = now
        awardXpAndStreak(d, langCode, 10 + score * 2)
      })
    },
    [commit],
  )

  const addPhrasebookEntry = useCallback(
    (phrase: string, translation: string, category: string, note: string) => {
      if (!phrase.trim()) return
      const langCode = dbRef.current.languages.find((l) => l.isActive)?.code ?? DEFAULT_TARGET_CODE
      commit((d) => {
        const level = d.languages.find((l) => l.code === langCode)?.cefrLevel ?? 'A1'
        d.phrasebookEntries.push({
          id: allocId(d),
          studyLanguageCode: langCode,
          phrase: phrase.trim(),
          translation: translation.trim(),
          category: category.trim() || 'Everyday',
          note: note.trim(),
          cefrLevel: level,
          createdAt: Date.now(),
        })
      })
      setStatusBanner('Frase salva no Phrasebook')
    },
    [commit],
  )

  const deletePhrasebookEntry = useCallback(
    (id: number) => {
      commit((d) => {
        d.phrasebookEntries = d.phrasebookEntries.filter((p) => p.id !== id)
      })
    },
    [commit],
  )

  // Memories (global per user)
  const addMemory = useCallback(
    (content: string, category: MemoryCategory) => {
      if (!content.trim()) return
      const langCode = dbRef.current.languages.find((l) => l.isActive)?.code ?? DEFAULT_TARGET_CODE
      commit((d) => {
        d.memories.push({
          id: allocId(d),
          content: content.trim(),
          category,
          studyLanguageCode: langCode,
          createdAt: Date.now(),
        })
      })
    },
    [commit],
  )

  const deleteMemory = useCallback(
    (id: number) => {
      commit((d) => {
        d.memories = d.memories.filter((m) => m.id !== id)
      })
    },
    [commit],
  )

  // Optional Supabase Auth & Sync
  const clearAuthMessages = useCallback(() => {
    setAuthError(null)
    setAuthInfo(null)
  }, [])

  const signIn = useCallback(async (email: string, password: string, onSuccess: () => void) => {
    const sb = getSupabaseClient()
    if (!sb) {
      setAuthError('Supabase não configurado neste ambiente.')
      return
    }
    setIsAuthBusy(true)
    setAuthError(null)
    setAuthInfo(null)
    try {
      const { error } = await sb.auth.signInWithPassword({ email: email.trim(), password })
      if (error) {
        setAuthError(error.message)
      } else {
        setStatusBanner('Conectado com sucesso!')
        onSuccess()
      }
    } catch (err) {
      setAuthError(err instanceof Error ? err.message : 'Falha ao entrar.')
    } finally {
      setIsAuthBusy(false)
    }
  }, [])

  const signUp = useCallback(async (email: string, password: string, onSuccess: () => void) => {
    const sb = getSupabaseClient()
    if (!sb) {
      setAuthError('Supabase não configurado neste ambiente.')
      return
    }
    setIsAuthBusy(true)
    setAuthError(null)
    setAuthInfo(null)
    try {
      const { data, error } = await sb.auth.signUp({ email: email.trim(), password })
      if (error) {
        setAuthError(error.message)
      } else if (data.session) {
        setStatusBanner('Conta criada e conectada!')
        onSuccess()
      } else {
        setAuthInfo('Verifique seu e-mail para confirmar a conta antes de entrar.')
      }
    } catch (err) {
      setAuthError(err instanceof Error ? err.message : 'Falha ao criar conta.')
    } finally {
      setIsAuthBusy(false)
    }
  }, [])

  const signOut = useCallback(async () => {
    const sb = getSupabaseClient()
    if (!sb) return
    await sb.auth.signOut()
    setStatusBanner('Sessão encerrada — modo offline ativo.')
  }, [])

  const syncWithCloud = useCallback(async () => {
    if (isSyncing) return
    setIsSyncing(true)
    try {
      const res = await syncTablesToSupabase({
        languages: dbRef.current.languages,
        memories: dbRef.current.memories,
        gameSessions: dbRef.current.gameSessions,
        grammarTopics: dbRef.current.grammarTopics,
        grammarSessions: dbRef.current.grammarSessions,
        phrasebookEntries: dbRef.current.phrasebookEntries,
        situationHistory: dbRef.current.situationHistory,
      })
      setStatusBanner(`Sincronizado (${res.pushed} enviados, ${res.pulled} idiomas na nuvem)`)
    } catch (err) {
      setStatusBanner(err instanceof Error ? err.message : 'Falha na sincronização.')
    } finally {
      setIsSyncing(false)
    }
  }, [isSyncing])

  return {
    preferences: db.preferences,
    languages: db.languages,
    activeLanguage,
    lessons,
    flashcards,
    dueFlashcards,
    conversations,
    selectedChatId: effectiveSelectedChatId,
    activeChatMessages,
    memories,
    gameSessions,
    grammarTopics,
    grammarSessions,
    phrasebookEntries,
    situationHistory,
    voiceState,
    isChatSending,
    liveAiEnabled,
    statusBanner,
    clearStatusBanner: () => setStatusBanner(null),
    kokoroVoices,
    isLoadingKokoroVoices,
    kokoroVoicesError,
    resolvedKokoroVoiceForLanguage,
    loadKokoroVoices,
    authState,
    isSyncing,
    isAuthBusy,
    authError,
    authInfo,
    clearAuthMessages,
    signIn,
    signUp,
    signOut,
    syncWithCloud,
    completeOnboarding,
    switchOrAddLanguage,
    setNativeLanguage,
    setRoastIntensity,
    setAutoSpeak,
    setConversationMode,
    setTtsVoiceMode,
    setKokoroVoiceId,
    speakText,
    startVoiceListening,
    stopVoiceListeningAndSubmit,
    submitVoiceUtterance,
    interruptSpeaking,
    endConversationSession,
    clearVoiceError,
    startSituationRoleplay,
    exitSituationRoleplay,
    startGrammarVoicePractice,
    exitGrammarVoicePractice,
    selectConversation,
    startNewChat,
    deleteConversation,
    sendChatMessage,
    toggleLessonCompleted,
    completePlacementTest,
    reviewCard,
    addFlashcard,
    savePhraseToFlashcards,
    toggleCardSuspended,
    deleteFlashcard,
    generateFlashcards,
    recordGameCompletion,
    recordGrammarPractice,
    addPhrasebookEntry,
    deletePhrasebookEntry,
    addMemory,
    deleteMemory,
  }
}

export type ChispaStore = ReturnType<typeof useChispaStore>
