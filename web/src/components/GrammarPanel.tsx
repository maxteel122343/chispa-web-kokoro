'use client'

import { useEffect, useState } from 'react'
import { CheckCircle2, ChevronRight, Volume2 } from 'lucide-react'

interface GrammarQuestion {
  prompt: string
  options: string[]
  answer: string
}

interface GrammarTopic {
  id: string
  title: string
  description: string
  questions: GrammarQuestion[]
}

interface GrammarPanelProps {
  onSpeak: (text: string) => void
  onComplete: (score: number, total: number) => void
}

const TOPICS: GrammarTopic[] = [
  {
    id: 'present',
    title: 'Present Tense',
    description: 'Rotina, hábitos e fatos.',
    questions: [
      {
        prompt: 'She ___ coffee every morning.',
        options: ['drink', 'drinks', 'drinking'],
        answer: 'drinks',
      },
      {
        prompt: 'We ___ in a small town.',
        options: ['live', 'lives', 'living'],
        answer: 'live',
      },
      {
        prompt: 'I ___ to the gym on Mondays.',
        options: ['go', 'goes', 'going'],
        answer: 'go',
      },
    ],
  },
  {
    id: 'past',
    title: 'Past Simple',
    description: 'Ações concluídas no passado.',
    questions: [
      {
        prompt: 'Yesterday, I ___ a long walk.',
        options: ['take', 'took', 'taken'],
        answer: 'took',
      },
      {
        prompt: 'They ___ at home last night.',
        options: ['was', 'were', 'are'],
        answer: 'were',
      },
      {
        prompt: 'Did you ___ the message?',
        options: ['see', 'saw', 'seen'],
        answer: 'see',
      },
    ],
  },
  {
    id: 'articles',
    title: 'Articles',
    description: 'A, an, the e ausência de artigo.',
    questions: [
      {
        prompt: 'I need ___ umbrella.',
        options: ['a', 'an', 'the'],
        answer: 'an',
      },
      {
        prompt: '___ sun is very bright today.',
        options: ['A', 'An', 'The'],
        answer: 'The',
      },
      {
        prompt: 'She bought ___ new laptop.',
        options: ['a', 'an', 'the'],
        answer: 'a',
      },
    ],
  },
]

export function GrammarPanel({ onSpeak, onComplete }: GrammarPanelProps) {
  const [topicId, setTopicId] = useState(TOPICS[0].id)
  const [questionIndex, setQuestionIndex] = useState(0)
  const [selected, setSelected] = useState<string | null>(null)
  const [score, setScore] = useState(0)
  const [finished, setFinished] = useState(false)

  const topic = TOPICS.find((item) => item.id === topicId) ?? TOPICS[0]
  const question = topic.questions[questionIndex]

  useEffect(() => {
    setQuestionIndex(0)
    setSelected(null)
    setScore(0)
    setFinished(false)
  }, [topicId])

  function submitAnswer() {
    if (!selected) return
    const nextScore = score + (selected === question.answer ? 1 : 0)
    setScore(nextScore)

    if (questionIndex === topic.questions.length - 1) {
      setFinished(true)
      onComplete(nextScore, topic.questions.length)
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
    <section className="space-y-4">
      <div className="grid gap-3 sm:grid-cols-3">
        {TOPICS.map((item) => (
          <button
            key={item.id}
            type="button"
            onClick={() => setTopicId(item.id)}
            className={`rounded-2xl border p-4 text-left ${
              item.id === topicId
                ? 'border-orange-400 bg-orange-50'
                : 'border-[#EADFCE] bg-white'
            }`}
          >
            <span className="font-bold text-gray-900">{item.title}</span>
            <span className="mt-1 block text-xs text-gray-500">{item.description}</span>
          </button>
        ))}
      </div>

      <div className="rounded-2xl border border-[#EADFCE] bg-white p-5">
        {!finished ? (
          <>
            <div className="flex items-center justify-between gap-3">
              <div>
                <p className="text-xs font-bold uppercase tracking-wide text-orange-700">
                  {topic.title}
                </p>
                <h2 className="mt-1 text-xl font-black text-gray-900">
                  Questão {questionIndex + 1} de {topic.questions.length}
                </h2>
              </div>
              <span className="text-sm font-bold text-orange-700">{score} acertos</span>
            </div>

            <div className="mt-5 rounded-2xl bg-[#FFF8F1] p-5">
              <p className="text-lg font-semibold text-gray-900">{question.prompt}</p>
              <button
                type="button"
                onClick={() => onSpeak(question.prompt.replace('___', question.answer))}
                className="mt-3 inline-flex items-center gap-2 text-sm font-semibold text-orange-700"
              >
                <Volume2 className="h-4 w-4" />
                Ouvir frase correta
              </button>
            </div>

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
              className="mt-5 inline-flex w-full items-center justify-center gap-2 rounded-xl bg-orange-500 px-5 py-3 text-sm font-bold text-white disabled:opacity-50"
            >
              {questionIndex === topic.questions.length - 1 ? 'Ver resultado' : 'Próxima'}
              <ChevronRight className="h-4 w-4" />
            </button>
          </>
        ) : (
          <div className="py-8 text-center">
            <CheckCircle2 className="mx-auto h-12 w-12 text-green-600" />
            <h2 className="mt-3 text-2xl font-black text-gray-900">
              {score}/{topic.questions.length} acertos
            </h2>
            <p className="mt-2 text-sm text-gray-600">
              {score === topic.questions.length
                ? 'Excelente! Você dominou este tópico.'
                : 'Bom trabalho. Repita o tópico para consolidar.'}
            </p>
            <button
              type="button"
              onClick={restart}
              className="mt-5 rounded-xl bg-orange-500 px-5 py-3 text-sm font-bold text-white"
            >
              Tentar novamente
            </button>
          </div>
        )}
      </div>
    </section>
  )
}
