'use client'

import { useEffect, useMemo, useState } from 'react'
import { RotateCcw, Star, Volume2 } from 'lucide-react'
import { getLanguageByCode } from '@/lib/types'

interface Flashcard {
  id: string
  front: string
  back: string
}

interface ReviewState {
  nextReviewAt: number
  repetitions: number
  easeFactor: number
}

interface FlashcardsPanelProps {
  targetLang: string
  onSpeak: (text: string) => void
}

const FLASHCARDS: Record<string, Flashcard[]> = {
  'en-GB': [
    { id: 'en-hello', front: 'Hello', back: 'Olá' },
    { id: 'en-thanks', front: 'Thank you', back: 'Obrigado' },
    { id: 'en-schedule', front: 'What time is it?', back: 'Que horas são?' },
  ],
  'en-US': [
    { id: 'en-us-hello', front: 'Hello', back: 'Olá' },
    { id: 'en-us-thanks', front: 'Thank you', back: 'Obrigado' },
    { id: 'en-us-schedule', front: 'What time is it?', back: 'Que horas são?' },
  ],
  'es-ES': [
    { id: 'es-hello', front: 'Hola', back: 'Olá' },
    { id: 'es-thanks', front: 'Gracias', back: 'Obrigado' },
    { id: 'es-schedule', front: '¿Qué hora es?', back: 'Que horas são?' },
  ],
  'fr-FR': [
    { id: 'fr-hello', front: 'Bonjour', back: 'Olá' },
    { id: 'fr-thanks', front: 'Merci', back: 'Obrigado' },
    { id: 'fr-schedule', front: 'Quelle heure est-il ?', back: 'Que horas são?' },
  ],
  'de-DE': [
    { id: 'de-hello', front: 'Hallo', back: 'Olá' },
    { id: 'de-thanks', front: 'Danke', back: 'Obrigado' },
    { id: 'de-schedule', front: 'Wie spät ist es?', back: 'Que horas são?' },
  ],
  'it-IT': [
    { id: 'it-hello', front: 'Ciao', back: 'Olá' },
    { id: 'it-thanks', front: 'Grazie', back: 'Obrigado' },
    { id: 'it-schedule', front: 'Che ora è?', back: 'Que horas são?' },
  ],
  'pt-BR': [
    { id: 'pt-br-hello', front: 'Olá', back: 'Hello' },
    { id: 'pt-br-thanks', front: 'Obrigado', back: 'Thank you' },
    { id: 'pt-br-schedule', front: 'Que horas são?', back: 'What time is it?' },
  ],
  'pt-PT': [
    { id: 'pt-pt-hello', front: 'Olá', back: 'Hello' },
    { id: 'pt-pt-thanks', front: 'Obrigado', back: 'Thank you' },
    { id: 'pt-pt-schedule', front: 'Que horas são?', back: 'What time is it?' },
  ],
  'ja-JP': [
    { id: 'ja-hello', front: 'こんにちは', back: 'Olá' },
    { id: 'ja-thanks', front: 'ありがとう', back: 'Obrigado' },
    { id: 'ja-schedule', front: '何時ですか？', back: 'Que horas são?' },
  ],
  'ko-KR': [
    { id: 'ko-hello', front: '안녕하세요', back: 'Olá' },
    { id: 'ko-thanks', front: '감사합니다', back: 'Obrigado' },
    { id: 'ko-schedule', front: '몇 시예요?', back: 'Que horas são?' },
  ],
  'zh-CN': [
    { id: 'zh-hello', front: '你好', back: 'Olá' },
    { id: 'zh-thanks', front: '谢谢', back: 'Obrigado' },
    { id: 'zh-schedule', front: '现在几点？', back: 'Que horas são?' },
  ],
}

const STORAGE_KEY = 'chispa_flashcard_reviews'

const QUALITY_OPTIONS = [
  { value: 0, label: 'Again', color: 'bg-red-50 text-red-700 border-red-200' },
  { value: 1, label: 'Hard', color: 'bg-amber-50 text-amber-800 border-amber-200' },
  { value: 2, label: 'Good', color: 'bg-green-50 text-green-700 border-green-200' },
  { value: 3, label: 'Easy', color: 'bg-orange-50 text-orange-700 border-orange-200' },
] as const

function intervalForQuality(quality: number, repetitions: number): number {
  if (quality === 0) return 1
  if (quality === 1) return Math.max(1, repetitions + 1)
  if (quality === 2) return Math.max(2, repetitions * 2)
  return Math.max(4, repetitions * 3)
}

export function FlashcardsPanel({ targetLang, onSpeak }: FlashcardsPanelProps) {
  const [showBack, setShowBack] = useState(false)
  const [cardIndex, setCardIndex] = useState(0)
  const [reviews, setReviews] = useState<Record<string, ReviewState>>({})
  const cards = FLASHCARDS[targetLang] ?? FLASHCARDS['en-GB']
  const card = cards[cardIndex % cards.length]
  const language = getLanguageByCode(targetLang)

  useEffect(() => {
    try {
      const saved = window.localStorage.getItem(STORAGE_KEY)
      if (saved) setReviews(JSON.parse(saved) as Record<string, ReviewState>)
    } catch {
      window.localStorage.removeItem(STORAGE_KEY)
    }
  }, [])

  useEffect(() => {
    window.localStorage.setItem(STORAGE_KEY, JSON.stringify(reviews))
  }, [reviews])

  useEffect(() => {
    setCardIndex(0)
    setShowBack(false)
  }, [targetLang])

  const reviewedCount = useMemo(
    () => Object.keys(reviews).filter((key) => key.startsWith(`${targetLang}:`)).length,
    [reviews, targetLang]
  )

  function reviewCard(quality: number) {
    const previous = reviews[`${targetLang}:${card.id}`]
    const repetitions = previous?.repetitions ?? 0
    const intervalDays = intervalForQuality(quality, repetitions)
    const nextReviewAt = Date.now() + intervalDays * 86_400_000
    const easeFactor = Math.max(
      1.3,
      (previous?.easeFactor ?? 2.5) + (quality === 3 ? 0.15 : quality === 0 ? -0.2 : 0)
    )

    setReviews((current) => ({
      ...current,
      [`${targetLang}:${card.id}`]: {
        nextReviewAt,
        repetitions: quality === 0 ? 0 : repetitions + 1,
        easeFactor,
      },
    }))
    setShowBack(false)
    setCardIndex((current) => current + 1)
  }

  return (
    <section className="space-y-4">
      <div className="rounded-2xl border border-[#EADFCE] bg-white p-5">
        <div className="flex items-center justify-between gap-3">
          <div>
            <p className="text-xs font-bold uppercase tracking-wide text-orange-700">
              Flashcards
            </p>
            <h2 className="mt-1 text-xl font-black text-gray-900">
              Revisão em {language.name}
            </h2>
          </div>
          <span className="rounded-full bg-orange-100 px-3 py-1 text-sm font-bold text-orange-800">
            {reviewedCount}/{cards.length}
          </span>
        </div>

        <button
          type="button"
          onClick={() => setShowBack((current) => !current)}
          className="mt-5 flex min-h-[240px] w-full flex-col items-center justify-center rounded-3xl border border-[#EADFCE] bg-[#FFF8F1] p-6 text-center"
        >
          <span className="text-xs font-bold uppercase text-gray-500">
            {showBack ? 'Tradução' : 'Palavra'}
          </span>
          <span className="mt-4 text-4xl font-black text-gray-900">
            {showBack ? card.back : card.front}
          </span>
          <span className="mt-4 text-xs font-semibold text-gray-500">
            Toque para virar
          </span>
        </button>

        <div className="mt-4 flex items-center justify-center gap-3">
          <button
            type="button"
            onClick={() => onSpeak(card.front)}
            className="inline-flex items-center gap-2 rounded-xl border border-orange-200 bg-orange-50 px-4 py-2.5 text-sm font-bold text-orange-700"
          >
            <Volume2 className="h-4 w-4" />
            Ouvir
          </button>
          <button
            type="button"
            onClick={() => {
              setShowBack(false)
              setCardIndex((current) => current + 1)
            }}
            className="inline-flex items-center gap-2 rounded-xl border border-[#EADFCE] bg-white px-4 py-2.5 text-sm font-semibold text-gray-700"
          >
            <RotateCcw className="h-4 w-4" />
            Pular
          </button>
        </div>

        {showBack && (
          <div className="mt-5 grid grid-cols-2 gap-2 sm:grid-cols-4">
            {QUALITY_OPTIONS.map((option) => (
              <button
                key={option.value}
                type="button"
                onClick={() => reviewCard(option.value)}
                className={`rounded-xl border px-3 py-3 text-sm font-bold ${option.color}`}
              >
                {option.label}
              </button>
            ))}
          </div>
        )}
      </div>

      <div className="rounded-2xl border border-[#EADFCE] bg-white p-5">
        <h3 className="inline-flex items-center gap-2 font-bold text-gray-900">
          <Star className="h-4 w-4 text-orange-500" />
          Revisão ativa
        </h3>
        <p className="mt-2 text-sm text-gray-600">
          Cada resposta ajusta o próximo intervalo. As revisões ficam salvas neste navegador.
        </p>
      </div>
    </section>
  )
}
