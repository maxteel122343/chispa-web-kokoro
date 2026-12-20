'use client'

import { useEffect, useState } from 'react'
import { CheckCircle2, Headphones, Volume2 } from 'lucide-react'
import { getLanguageByCode } from '@/lib/types'

interface ListeningQuestion {
  prompt: string
  options: string[]
  answer: string
}

interface ListeningExercise {
  passage: string
  questions: ListeningQuestion[]
}

interface ListeningPanelProps {
  targetLang: string
  onSpeak: (text: string) => void
}

const EXERCISES: Record<string, ListeningExercise> = {
  'en-GB': {
    passage:
      'Yesterday I went to the market and bought fresh fruit, vegetables and a little bread. After that, I cooked dinner for my family.',
    questions: [
      {
        prompt: 'Where did the speaker go?',
        options: ['The market', 'The cinema', 'The station'],
        answer: 'The market',
      },
      {
        prompt: 'What did the speaker do after shopping?',
        options: ['Watched a film', 'Cooked dinner', 'Went to bed'],
        answer: 'Cooked dinner',
      },
    ],
  },
  'en-US': {
    passage:
      'Yesterday I went to the market and bought fresh fruit, vegetables and a little bread. After that, I cooked dinner for my family.',
    questions: [
      {
        prompt: 'Where did the speaker go?',
        options: ['The market', 'The cinema', 'The station'],
        answer: 'The market',
      },
      {
        prompt: 'What did the speaker do after shopping?',
        options: ['Watched a film', 'Cooked dinner', 'Went to bed'],
        answer: 'Cooked dinner',
      },
    ],
  },
  'es-ES': {
    passage:
      'Ayer fui al mercado y compré fruta fresca, verduras y un poco de pan. Después preparé la cena para mi familia.',
    questions: [
      {
        prompt: '¿Dónde fue la persona?',
        options: ['Al mercado', 'Al cine', 'A la estación'],
        answer: 'Al mercado',
      },
      {
        prompt: '¿Qué hizo después de comprar?',
        options: ['Preparó la cena', 'Vio una película', 'Se fue a dormir'],
        answer: 'Preparó la cena',
      },
    ],
  },
  'pt-BR': {
    passage:
      'Ontem fui ao mercado e comprei frutas frescas, verduras e um pouco de pão. Depois preparei o jantar para minha família.',
    questions: [
      {
        prompt: 'Onde a pessoa foi?',
        options: ['Ao mercado', 'Ao cinema', 'À estação'],
        answer: 'Ao mercado',
      },
      {
        prompt: 'O que ela fez depois das compras?',
        options: ['Preparou o jantar', 'Assistiu a um filme', 'Foi dormir'],
        answer: 'Preparou o jantar',
      },
    ],
  },
}

const WAVEFORM = [8, 12, 18, 10, 22, 16, 28, 20, 32, 24, 34, 18, 26, 14, 30, 20, 24, 12, 18, 8]

export function ListeningPanel({ targetLang, onSpeak }: ListeningPanelProps) {
  const [showText, setShowText] = useState(false)
  const [questionIndex, setQuestionIndex] = useState(0)
  const [selected, setSelected] = useState<string | null>(null)
  const [score, setScore] = useState(0)
  const [finished, setFinished] = useState(false)

  const exercise = EXERCISES[targetLang] ?? EXERCISES['en-GB']
  const question = exercise.questions[questionIndex]
  const language = getLanguageByCode(targetLang)

  useEffect(() => {
    setShowText(false)
    setQuestionIndex(0)
    setSelected(null)
    setScore(0)
    setFinished(false)
  }, [targetLang])

  function submitAnswer() {
    if (!selected) return
    const nextScore = score + (selected === question.answer ? 1 : 0)
    setScore(nextScore)

    if (questionIndex === exercise.questions.length - 1) {
      setFinished(true)
      return
    }

    setQuestionIndex((current) => current + 1)
    setSelected(null)
  }

  return (
    <section className="space-y-4">
      <div className="rounded-2xl border border-[#EADFCE] bg-white p-5">
        <div className="flex items-center gap-3">
          <span className="flex h-12 w-12 items-center justify-center rounded-2xl bg-orange-100 text-orange-700">
            <Headphones className="h-6 w-6" />
          </span>
          <div>
            <p className="text-xs font-bold uppercase tracking-wide text-orange-700">
              Listening Practice
            </p>
            <h2 className="text-xl font-black text-gray-900">
              Ouça e responda em {language.name}
            </h2>
          </div>
        </div>

        <div className="mt-5 rounded-2xl bg-[#FFF8F1] p-5">
          <div className="flex h-20 items-center justify-center gap-1">
            {WAVEFORM.map((height, index) => (
              <span
                key={`${height}-${index}`}
                className="w-1 rounded-full bg-orange-500"
                style={{ height }}
              />
            ))}
          </div>
          <button
            type="button"
            onClick={() => onSpeak(exercise.passage)}
            className="mx-auto flex min-h-14 items-center gap-2 rounded-2xl bg-orange-500 px-6 text-sm font-bold text-white"
          >
            <Volume2 className="h-5 w-5" />
            Ouvir a frase
          </button>
        </div>

        <button
          type="button"
          onClick={() => setShowText((current) => !current)}
          className="mt-4 text-sm font-semibold text-orange-700 underline"
        >
          {showText ? 'Ocultar texto ouvido' : 'Mostrar texto ouvido'}
        </button>
        {showText && (
          <p className="mt-3 rounded-xl border border-[#EADFCE] bg-white p-4 text-sm leading-relaxed text-gray-800">
            {exercise.passage}
          </p>
        )}
      </div>

      <div className="rounded-2xl border border-[#EADFCE] bg-white p-5">
        {!finished ? (
          <>
            <p className="text-xs font-bold uppercase tracking-wide text-gray-500">
              Pergunta {questionIndex + 1} de {exercise.questions.length}
            </p>
            <h3 className="mt-2 text-lg font-bold text-gray-900">{question.prompt}</h3>
            <div className="mt-4 space-y-2">
              {question.options.map((option) => (
                <button
                  key={option}
                  type="button"
                  onClick={() => setSelected(option)}
                  className={`w-full rounded-xl border px-4 py-3 text-left text-sm font-semibold ${
                    selected === option
                      ? 'border-orange-500 bg-orange-50 text-orange-800'
                      : 'border-[#EADFCE] bg-white text-gray-800'
                  }`}
                >
                  {option}
                </button>
              ))}
            </div>
            <button
              type="button"
              disabled={!selected}
              onClick={submitAnswer}
              className="mt-5 w-full rounded-xl bg-orange-500 px-5 py-3 text-sm font-bold text-white disabled:opacity-50"
            >
              {questionIndex === exercise.questions.length - 1 ? 'Ver resultado' : 'Próxima'}
            </button>
          </>
        ) : (
          <div className="py-8 text-center">
            <CheckCircle2 className="mx-auto h-12 w-12 text-green-600" />
            <h3 className="mt-3 text-2xl font-black text-gray-900">
              {score}/{exercise.questions.length}
            </h3>
            <p className="mt-2 text-sm text-gray-600">
              {score === exercise.questions.length
                ? 'Excelente compreensão!'
                : 'Ouça novamente e tente mais uma vez.'}
            </p>
          </div>
        )}
      </div>
    </section>
  )
}
