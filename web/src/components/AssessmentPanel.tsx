'use client'

import { useState } from 'react'
import { CheckCircle2, ChevronRight } from 'lucide-react'
import { CefrLevel } from '@/lib/types'

interface AssessmentQuestion {
  prompt: string
  options: string[]
  answer: string
}

interface AssessmentPanelProps {
  onComplete: (level: CefrLevel) => void
}

const QUESTIONS: AssessmentQuestion[] = [
  {
    prompt: 'Choose the correct sentence.',
    options: ['I am going to the store.', 'Me going to the store.', 'I go store.'],
    answer: 'I am going to the store.',
  },
  {
    prompt: 'If I ___ more time, I would practice.',
    options: ['have', 'had', 'will have'],
    answer: 'had',
  },
  {
    prompt: 'She ___ to the office every morning.',
    options: ['go', 'goes', 'going'],
    answer: 'goes',
  },
  {
    prompt: 'By the time we arrive, they ___ dinner.',
    options: ['finish', 'will finish', 'will have finished'],
    answer: 'will have finished',
  },
  {
    prompt: 'The proposal was rejected, ___ it was well prepared.',
    options: ['despite', 'although', 'because'],
    answer: 'although',
  },
]

function levelFromScore(score: number): CefrLevel {
  if (score <= 1) return 'A1'
  if (score === 2) return 'A2'
  if (score === 3) return 'B1'
  if (score === 4) return 'B2'
  return 'C1'
}

export function AssessmentPanel({ onComplete }: AssessmentPanelProps) {
  const [questionIndex, setQuestionIndex] = useState(0)
  const [selected, setSelected] = useState<string | null>(null)
  const [score, setScore] = useState(0)
  const [finished, setFinished] = useState(false)

  const question = QUESTIONS[questionIndex]
  const progress = Math.round(((questionIndex + 1) / QUESTIONS.length) * 100)

  function submitAnswer() {
    if (!selected) return
    const nextScore = score + (selected === question.answer ? 1 : 0)
    setScore(nextScore)

    if (questionIndex === QUESTIONS.length - 1) {
      setFinished(true)
      onComplete(levelFromScore(nextScore))
      return
    }

    setQuestionIndex((current) => current + 1)
    setSelected(null)
  }

  function restart() {
    setQuestionIndex(0)
    setSelected(null)
    setScore(0)
    setFinished(false)
  }

  return (
    <section className="rounded-2xl border border-[#EADFCE] bg-white p-5">
      {!finished ? (
        <>
          <div className="flex items-center justify-between gap-3">
            <div>
              <p className="text-xs font-bold uppercase tracking-wide text-orange-700">
                Assessment
              </p>
              <h2 className="mt-1 text-xl font-black text-gray-900">
                Questão {questionIndex + 1} de {QUESTIONS.length}
              </h2>
            </div>
            <span className="text-sm font-bold text-orange-700">{progress}%</span>
          </div>

          <div className="mt-3 h-2 overflow-hidden rounded-full bg-orange-100">
            <div className="h-full bg-orange-500" style={{ width: `${progress}%` }} />
          </div>

          <div className="mt-5 rounded-2xl bg-[#FFF8F1] p-5">
            <p className="text-lg font-semibold text-gray-900">{question.prompt}</p>
          </div>

          <div className="mt-4 space-y-2">
            {question.options.map((option, index) => (
              <button
                key={option}
                type="button"
                onClick={() => setSelected(option)}
                className={`flex w-full items-center gap-3 rounded-xl border px-4 py-3 text-left text-sm font-semibold ${
                  selected === option
                    ? 'border-orange-500 bg-orange-50 text-orange-800'
                    : 'border-[#EADFCE] bg-white text-gray-800'
                }`}
              >
                <span className="flex h-8 w-8 items-center justify-center rounded-lg bg-gray-100 font-black">
                  {String.fromCharCode(65 + index)}
                </span>
                {option}
              </button>
            ))}
          </div>

          <button
            type="button"
            disabled={!selected}
            onClick={submitAnswer}
            className="mt-5 inline-flex w-full items-center justify-center gap-2 rounded-xl bg-orange-500 px-5 py-3 text-sm font-bold text-white disabled:opacity-50"
          >
            {questionIndex === QUESTIONS.length - 1 ? 'Ver nível' : 'Próxima questão'}
            <ChevronRight className="h-4 w-4" />
          </button>
        </>
      ) : (
        <div className="py-8 text-center">
          <CheckCircle2 className="mx-auto h-12 w-12 text-green-600" />
          <p className="mt-3 text-xs font-bold uppercase tracking-wide text-orange-700">
            Seu nível
          </p>
          <h2 className="mt-1 text-4xl font-black text-gray-900">
            {levelFromScore(score)}
          </h2>
          <p className="mt-2 text-sm text-gray-600">
            Você acertou {score} de {QUESTIONS.length} questões.
          </p>
          <button
            type="button"
            onClick={restart}
            className="mt-5 rounded-xl border border-[#EADFCE] bg-[#FFF8F1] px-5 py-3 text-sm font-bold text-gray-800"
          >
            Refazer assessment
          </button>
        </div>
      )}
    </section>
  )
}
