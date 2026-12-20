'use client'

import { useEffect, useRef, useState } from 'react'
import { CheckCircle2, Mic, MicOff, RotateCcw, Volume2 } from 'lucide-react'
import { getLanguageByCode } from '@/lib/types'

interface RecognitionAlternative {
  transcript: string
  confidence?: number
}

interface RecognitionResult {
  [index: number]: RecognitionAlternative
}

interface RecognitionEvent {
  results: {
    [index: number]: RecognitionResult
  }
}

interface BrowserRecognition {
  lang: string
  interimResults: boolean
  continuous: boolean
  onresult: ((event: RecognitionEvent) => void) | null
  onerror: (() => void) | null
  onend: (() => void) | null
  start: () => void
  stop: () => void
}

type RecognitionConstructor = new () => BrowserRecognition

export interface PronunciationAttempt {
  id: string
  languageCode: string
  target: string
  transcript: string
  score: number
  createdAt: number
}

interface PronunciationPanelProps {
  targetLang: string
  attempts: PronunciationAttempt[]
  onAttempt: (attempt: PronunciationAttempt) => void
  onSpeak: (text: string) => void | Promise<void>
}

const PHRASES: Record<string, string[]> = {
  'en-GB': ['I enjoy learning English every day.', 'I would like a cup of tea.'],
  'en-US': ['I enjoy learning English every day.', 'I would like a cup of coffee.'],
  'es-ES': ['Me gusta aprender español cada día.', 'Quiero practicar mi pronunciación.'],
  'fr-FR': ["J'aime apprendre le français chaque jour.", 'Je voudrais pratiquer ma prononciation.'],
  'de-DE': ['Ich lerne jeden Tag gerne Deutsch.', 'Ich möchte meine Aussprache üben.'],
  'it-IT': ["Mi piace imparare l'italiano ogni giorno.", 'Vorrei allenare la mia pronuncia.'],
  'pt-BR': ['Eu gosto de aprender português todos os dias.', 'Quero treinar minha pronúncia.'],
  'pt-PT': ['Gosto de aprender português todos os dias.', 'Quero treinar a minha pronúncia.'],
  'ja-JP': ['毎日日本語を勉強するのが好きです。', '発音を練習したいです。'],
  'ko-KR': ['매일 한국어를 공부하는 것이 좋습니다.', '발음을 연습하고 싶습니다.'],
  'zh-CN': ['我喜欢每天学习中文。', '我想练习我的发音。'],
}

function normalize(text: string): string {
  return text
    .normalize('NFD')
    .replace(/\p{Diacritic}/gu, '')
    .toLowerCase()
    .replace(/[^\p{L}\p{N}]+/gu, ' ')
    .trim()
}

function longestCommonSubsequenceLength(left: string[], right: string[]): number {
  const table = Array.from({ length: left.length + 1 }, () =>
    Array(right.length + 1).fill(0) as number[]
  )

  for (let i = 1; i <= left.length; i += 1) {
    for (let j = 1; j <= right.length; j += 1) {
      table[i][j] =
        left[i - 1] === right[j - 1]
          ? table[i - 1][j - 1] + 1
          : Math.max(table[i - 1][j], table[i][j - 1])
    }
  }

  return table[left.length][right.length]
}

function calculateScore(target: string, transcript: string, confidence: number): number {
  const targetWords = normalize(target).split(/\s+/).filter(Boolean)
  const transcriptWords = normalize(transcript).split(/\s+/).filter(Boolean)
  if (targetWords.length === 0) return 0

  const sequenceScore =
    longestCommonSubsequenceLength(targetWords, transcriptWords) / targetWords.length
  const confidenceScore = Number.isFinite(confidence) ? confidence : 1
  return Math.round(Math.min(100, Math.max(0, sequenceScore * 70 + confidenceScore * 30)))
}

export function PronunciationPanel({
  targetLang,
  attempts,
  onAttempt,
  onSpeak,
}: PronunciationPanelProps) {
  const [phraseIndex, setPhraseIndex] = useState(0)
  const [isListening, setIsListening] = useState(false)
  const [transcript, setTranscript] = useState('')
  const [score, setScore] = useState<number | null>(null)
  const [notice, setNotice] = useState<string | null>(null)
  const [isPreparingAudio, setIsPreparingAudio] = useState(false)
  const recognitionRef = useRef<BrowserRecognition | null>(null)

  const phrases = PHRASES[targetLang] ?? PHRASES['en-GB']
  const target = phrases[phraseIndex % phrases.length]
  const language = getLanguageByCode(targetLang)
  const languageAttempts = attempts.filter((attempt) => attempt.languageCode === targetLang)
  const averageScore =
    languageAttempts.length === 0
      ? null
      : Math.round(
          languageAttempts.reduce((sum, attempt) => sum + attempt.score, 0) /
            languageAttempts.length
        )

  useEffect(() => {
    setPhraseIndex(0)
    setTranscript('')
    setScore(null)
    setNotice(null)
  }, [targetLang])

  useEffect(
    () => () => {
      recognitionRef.current?.stop()
    },
    []
  )

  function stopListening() {
    recognitionRef.current?.stop()
    setIsListening(false)
  }

  function startListening() {
    const browserWindow = window as unknown as {
      SpeechRecognition?: RecognitionConstructor
      webkitSpeechRecognition?: RecognitionConstructor
    }
    const Constructor =
      browserWindow.SpeechRecognition ?? browserWindow.webkitSpeechRecognition

    if (!Constructor) {
      setNotice('Seu navegador não suporta reconhecimento de fala. Use Chrome ou Edge.')
      return
    }

    stopListening()
    setNotice(null)
    setTranscript('')
    setScore(null)

    const recognition = new Constructor()
    recognition.lang = language.bcp47
    recognition.interimResults = false
    recognition.continuous = false
    recognition.onresult = (event) => {
      const result = event.results?.[0]?.[0]
      const spoken = result?.transcript?.trim()
      if (!spoken) {
        setNotice('Não consegui entender. Tente falar novamente.')
        return
      }

      const nextScore = calculateScore(target, spoken, result.confidence ?? 1)
      setTranscript(spoken)
      setScore(nextScore)
      onAttempt({
        id: `pronunciation-${Date.now()}`,
        languageCode: targetLang,
        target,
        transcript: spoken,
        score: nextScore,
        createdAt: Date.now(),
      })
    }
    recognition.onerror = () => {
      setIsListening(false)
      setNotice('Não foi possível captar o áudio. Confira a permissão do microfone.')
    }
    recognition.onend = () => setIsListening(false)
    recognitionRef.current = recognition
    setIsListening(true)
    recognition.start()
  }

  function nextPhrase() {
    stopListening()
    setPhraseIndex((current) => current + 1)
    setTranscript('')
    setScore(null)
    setNotice(null)
  }

  async function handleSpeak() {
    setIsPreparingAudio(true)
    try {
      await onSpeak(target)
    } finally {
      setIsPreparingAudio(false)
    }
  }

  return (
    <section className="space-y-4">
      <div className="rounded-2xl border border-[#EADFCE] bg-white p-5">
        <div className="flex items-start justify-between gap-3">
          <div>
            <p className="text-xs font-bold uppercase tracking-wide text-orange-700">
              Treino de pronúncia
            </p>
            <h2 className="mt-1 text-xl font-bold text-gray-900">
              Fale a frase em {language.name}
            </h2>
          </div>
          {averageScore !== null && (
            <span className="rounded-full bg-orange-100 px-3 py-1 text-sm font-bold text-orange-800">
              Média {averageScore}%
            </span>
          )}
        </div>

        <div className="mt-5 rounded-2xl bg-[#FFF8F1] p-5 text-center">
          <p className="text-lg font-semibold leading-relaxed text-gray-900">{target}</p>
          <button
            type="button"
            disabled={isPreparingAudio}
            onClick={() => void handleSpeak()}
            className="mt-3 inline-flex items-center gap-2 rounded-xl border border-orange-200 bg-white px-4 py-2 text-sm font-semibold text-orange-700"
          >
            <Volume2 className="h-4 w-4" />
            {isPreparingAudio ? 'Gerando áudio...' : 'Ouvir frase'}
          </button>
        </div>

        <div className="mt-4 flex flex-wrap items-center justify-center gap-3">
          <button
            type="button"
            onClick={() => (isListening ? stopListening() : startListening())}
            className={`inline-flex h-14 items-center gap-2 rounded-2xl px-5 text-sm font-bold text-white ${
              isListening ? 'bg-red-600' : 'bg-orange-500'
            }`}
          >
            {isListening ? <MicOff className="h-5 w-5" /> : <Mic className="h-5 w-5" />}
            {isListening ? 'Parar' : 'Falar agora'}
          </button>
          <button
            type="button"
            onClick={nextPhrase}
            className="inline-flex h-14 items-center gap-2 rounded-2xl border border-[#EADFCE] bg-white px-5 text-sm font-semibold text-gray-700"
          >
            <RotateCcw className="h-4 w-4" />
            Próxima frase
          </button>
        </div>

        {notice && (
          <p className="mt-4 rounded-xl bg-amber-50 px-3 py-2 text-sm text-amber-900">
            {notice}
          </p>
        )}

        {transcript && score !== null && (
          <div className="mt-5 rounded-2xl border border-[#EADFCE] bg-white p-4">
            <div className="flex items-center justify-between gap-3">
              <div>
                <p className="text-xs font-bold uppercase text-gray-500">Você disse</p>
                <p className="mt-1 text-sm font-medium text-gray-900">{transcript}</p>
              </div>
              <div className="text-right">
                <p className="text-2xl font-black text-orange-600">{score}%</p>
                <p className="text-xs text-gray-500">similaridade</p>
              </div>
            </div>
            <div className="mt-3 h-2 overflow-hidden rounded-full bg-orange-100">
              <div className="h-full bg-orange-500" style={{ width: `${score}%` }} />
            </div>
            {score >= 80 && (
              <p className="mt-3 inline-flex items-center gap-1 text-sm font-semibold text-green-700">
                <CheckCircle2 className="h-4 w-4" />
                Pronúncia clara!
              </p>
            )}
          </div>
        )}
      </div>

      <div className="rounded-2xl border border-[#EADFCE] bg-white p-5">
        <h3 className="font-bold text-gray-900">Tentativas recentes</h3>
        {languageAttempts.length === 0 ? (
          <p className="mt-2 text-sm text-gray-500">
            Sua primeira tentativa aparecerá aqui.
          </p>
        ) : (
          <ul className="mt-3 space-y-2">
            {languageAttempts.slice(-5).reverse().map((attempt) => (
              <li
                key={attempt.id}
                className="flex items-center justify-between gap-3 rounded-xl bg-[#FFF8F1] px-3 py-2"
              >
                <span className="truncate text-xs text-gray-700">{attempt.transcript}</span>
                <span className="font-bold text-orange-700">{attempt.score}%</span>
              </li>
            ))}
          </ul>
        )}
      </div>
    </section>
  )
}
