import { useMemo, useState } from 'react'
import {
  BarChart3,
  BookOpen,
  CheckCircle2,
  Circle,
  ClipboardCheck,
  MessageCircle,
  X,
} from 'lucide-react'
import {
  getTargetLanguage,
  type CefrLevel,
  type SituationHistoryEntity,
  type StudyLessonEntity,
  type StudySituation,
  type UserLanguageEntity,
} from '../data/models'
import { ASSESSMENT_BANK, SITUATIONS, SITUATION_CATEGORIES } from '../data/seedCatalog'
import { PageContainer } from '../components/Common'

export function StudyScreen({
  activeLanguage,
  lessons,
  situationHistory,
  onToggleLesson,
  onStartSituation,
  onCompletePlacement,
  onOpenGrammar,
  onOpenProgress,
}: {
  activeLanguage: UserLanguageEntity
  lessons: StudyLessonEntity[]
  situationHistory: SituationHistoryEntity[]
  onToggleLesson: (lesson: StudyLessonEntity) => void
  onStartSituation: (situation: StudySituation) => void
  onCompletePlacement: (answers: Record<string, string>) => CefrLevel
  onOpenGrammar: () => void
  onOpenProgress: () => void
}) {
  const [selectedCategory, setSelectedCategory] = useState('all')
  const [showPlacement, setShowPlacement] = useState(false)
  const [placementIndex, setPlacementIndex] = useState(0)
  const [answers, setAnswers] = useState<Record<string, string>>({})

  const targetMeta = getTargetLanguage(activeLanguage.code)
  const completedCount = lessons.filter((l) => l.isCompleted).length
  const practicedSet = useMemo(
    () => new Set(situationHistory.map((h) => h.situationId)),
    [situationHistory],
  )

  const filteredSituations = useMemo(() => {
    if (selectedCategory === 'all') return SITUATIONS
    return SITUATIONS.filter((s) => s.category === selectedCategory)
  }, [selectedCategory])

  const units = useMemo(() => {
    const map = new Map<string, StudyLessonEntity[]>()
    for (const lesson of lessons) {
      const arr = map.get(lesson.unitTitle) ?? []
      arr.push(lesson)
      map.set(lesson.unitTitle, arr)
    }
    return Array.from(map.entries())
  }, [lessons])

  const currentQuestion = ASSESSMENT_BANK[placementIndex]

  return (
    <PageContainer wide>
      {/* Header Banner */}
      <div className="mb-6 rounded-2xl border border-[#E7DFD1] bg-[#FFFFFF] overflow-hidden grid grid-cols-1 md:grid-cols-[1fr_240px] items-stretch">
        <div className="p-5 sm:p-6 flex flex-col justify-between">
          <div>
            <div className="font-mono text-[11px] font-medium text-[#78716C]">
              {targetMeta.flagEmoji} {targetMeta.name} · CEFR {activeLanguage.cefrLevel} ·{' '}
              {completedCount}/{lessons.length} lessons
            </div>
            <h1 className="font-display text-2xl sm:text-3xl font-bold text-[#18181B] mt-1">
              Study Plan &amp; Situations
            </h1>
            <p className="mt-1.5 text-sm text-[#52525B] max-w-xl">
              Follow your structured CEFR lessons, drill grammar with instant feedback, or jump into 50 everyday roleplay scenarios with Chispa.
            </p>
          </div>
          <div className="mt-5 flex flex-wrap gap-2.5">
            <button
              type="button"
              onClick={() => {
                setPlacementIndex(0)
                setAnswers({})
                setShowPlacement(true)
              }}
              className="flex items-center gap-1.5 rounded-xl bg-[#FF6A1A] px-4 py-2.5 text-xs font-semibold text-white hover:bg-[#EA580C] transition-colors whitespace-nowrap"
            >
              <ClipboardCheck className="h-4 w-4" />
              Placement test
            </button>
            <button
              type="button"
              onClick={onOpenGrammar}
              className="flex items-center gap-1.5 rounded-xl border border-[#D6CCBB] bg-[#FFFFFF] px-4 py-2.5 text-xs font-semibold text-[#18181B] hover:bg-[#F8F4EB] transition-colors whitespace-nowrap"
            >
              <BookOpen className="h-4 w-4" />
              Grammar &amp; Phrasebook
            </button>
            <button
              type="button"
              onClick={onOpenProgress}
              className="flex items-center gap-1.5 rounded-xl border border-[#D6CCBB] bg-[#FFFFFF] px-4 py-2.5 text-xs font-semibold text-[#18181B] hover:bg-[#F8F4EB] transition-colors whitespace-nowrap"
            >
              <BarChart3 className="h-4 w-4" />
              Progresso
            </button>
          </div>
        </div>
        <div className="hidden md:block bg-[#F0EAE0]">
          <img
            src="/images/img_chispa_study.jpg"
            alt="Study plan header illustration"
            referrerPolicy="no-referrer"
            className="h-full w-full object-cover"
          />
        </div>
      </div>

      {/* Lessons */}
      <section className="mb-8 space-y-4">
        <h2 className="font-display text-lg font-bold text-[#18181B]">Your Units</h2>
        <div className="grid grid-cols-1 lg:grid-cols-3 gap-4">
          {units.map(([unitTitle, unitLessons]) => (
            <div
              key={unitTitle}
              className="rounded-2xl border border-[#E7DFD1] bg-[#FFFFFF] p-4 space-y-3"
            >
              <h3 className="font-display text-sm font-bold text-[#18181B]">{unitTitle}</h3>
              <div className="space-y-2">
                {unitLessons.map((lesson) => (
                  <button
                    key={lesson.id}
                    type="button"
                    onClick={() => onToggleLesson(lesson)}
                    className={`w-full flex items-start gap-2.5 rounded-xl border p-3 text-left transition-colors ${
                      lesson.isCompleted
                        ? 'border-[#15803D]/25 bg-[#DCFCE7]/40'
                        : 'border-[#E7DFD1] bg-[#F8F4EB]/45 hover:bg-[#F8F4EB]'
                    }`}
                  >
                    {lesson.isCompleted ? (
                      <CheckCircle2 className="h-4 w-4 shrink-0 mt-0.5 text-[#15803D]" />
                    ) : (
                      <Circle className="h-4 w-4 shrink-0 mt-0.5 text-[#78716C]" />
                    )}
                    <div className="min-w-0">
                      <div className="text-xs font-semibold text-[#18181B] leading-snug">
                        {lesson.title}
                      </div>
                      <div className="text-[11px] text-[#78716C] mt-0.5">
                        Day {lesson.day} · {lesson.estimatedMinutes} min
                        {lesson.isCompleted ? ' · Completed' : ' · +25 XP'}
                      </div>
                    </div>
                  </button>
                ))}
              </div>
            </div>
          ))}
        </div>
      </section>

      {/* 50 Everyday Situations */}
      <section>
        <div className="flex flex-col sm:flex-row sm:items-center justify-between gap-3 mb-4">
          <div>
            <h2 className="font-display text-lg font-bold text-[#18181B]">
              50 Everyday Situations
            </h2>
            <p className="text-xs text-[#78716C]">
              {practicedSet.size} practiced · Pick a roleplay to open directly in voice coaching.
            </p>
          </div>
          <div className="flex flex-wrap gap-1.5">
            {SITUATION_CATEGORIES.map((cat) => {
              const active = selectedCategory === cat.id
              const count =
                cat.id === 'all'
                  ? SITUATIONS.length
                  : SITUATIONS.filter((s) => s.category === cat.id).length
              return (
                <button
                  key={cat.id}
                  type="button"
                  onClick={() => setSelectedCategory(cat.id)}
                  className={`rounded-lg px-3 py-1.5 text-xs font-medium transition-colors whitespace-nowrap ${
                    active
                      ? 'bg-[#18181B] text-white'
                      : 'border border-[#E7DFD1] bg-[#FFFFFF] text-[#52525B] hover:text-[#18181B]'
                  }`}
                >
                  {cat.label} ({count})
                </button>
              )
            })}
          </div>
        </div>

        <div className="grid grid-cols-1 md:grid-cols-2 lg:grid-cols-3 gap-3">
          {filteredSituations.map((sit) => {
            const practiced = practicedSet.has(sit.id)
            return (
              <article
                key={sit.id}
                className="flex flex-col justify-between rounded-2xl border border-[#E7DFD1] bg-[#FFFFFF] p-4"
              >
                <div>
                  <div className="flex items-center justify-between gap-2 text-[11px] font-mono text-[#78716C]">
                    <span>{sit.category.replace('_', ' ')}</span>
                    {practiced && (
                      <span className="text-[#15803D] font-semibold">Practiced</span>
                    )}
                  </div>
                  <h3 className="font-display text-sm font-bold text-[#18181B] mt-1">
                    {sit.title}
                  </h3>
                  <p className="text-xs text-[#52525B] mt-1 leading-relaxed">{sit.scenario}</p>
                </div>
                <button
                  type="button"
                  onClick={() => onStartSituation(sit)}
                  className="mt-4 flex w-full items-center justify-center gap-1.5 rounded-xl border border-[#FF6A1A]/35 bg-[#FFEDE0]/60 px-3 py-2 text-xs font-semibold text-[#EA580C] hover:bg-[#FF6A1A] hover:text-white transition-colors"
                >
                  <MessageCircle className="h-3.5 w-3.5" />
                  Start roleplay
                </button>
              </article>
            )
          })}
        </div>
      </section>

      {/* Placement Test Modal */}
      {showPlacement && currentQuestion && (
        <div
          className="fixed inset-0 z-50 flex items-center justify-center bg-black/45 p-4"
          role="dialog"
          aria-modal="true"
        >
          <div className="w-full max-w-lg rounded-2xl border border-[#E7DFD1] bg-[#FFFFFF] p-6 space-y-5 shadow-xl">
            <div className="flex items-center justify-between">
              <div>
                <h2 className="font-display text-lg font-bold text-[#18181B]">
                  CEFR Placement Test
                </h2>
                <p className="font-mono text-xs text-[#78716C] tabular-nums">
                  Question {placementIndex + 1} of {ASSESSMENT_BANK.length} ·{' '}
                  {currentQuestion.skill} ({currentQuestion.difficulty})
                </p>
              </div>
              <button
                type="button"
                aria-label="Close quiz"
                onClick={() => setShowPlacement(false)}
                className="rounded-lg p-1.5 text-[#52525B] hover:bg-[#F0EAE0]"
              >
                <X className="h-5 w-5" />
              </button>
            </div>

            <p className="text-sm font-semibold text-[#18181B] leading-relaxed">
              {currentQuestion.prompt}
            </p>

            <div className="space-y-2">
              {currentQuestion.options.map((opt) => {
                const picked = answers[currentQuestion.id] === opt
                return (
                  <button
                    key={opt}
                    type="button"
                    onClick={() =>
                      setAnswers((prev) => ({ ...prev, [currentQuestion.id]: opt }))
                    }
                    className={`w-full rounded-xl border px-4 py-3 text-left text-sm font-medium transition-colors ${
                      picked
                        ? 'border-[#FF6A1A] bg-[#FFEDE0] text-[#EA580C]'
                        : 'border-[#E7DFD1] bg-[#F8F4EB]/50 text-[#18181B] hover:border-[#D6CCBB]'
                    }`}
                  >
                    {opt}
                  </button>
                )
              })}
            </div>

            <div className="flex justify-between pt-2">
              <button
                type="button"
                disabled={placementIndex === 0}
                onClick={() => setPlacementIndex((i) => Math.max(0, i - 1))}
                className="rounded-xl border border-[#D6CCBB] px-4 py-2 text-xs font-medium text-[#18181B] disabled:opacity-40"
              >
                Back
              </button>
              {placementIndex + 1 < ASSESSMENT_BANK.length ? (
                <button
                  type="button"
                  disabled={!answers[currentQuestion.id]}
                  onClick={() => setPlacementIndex((i) => i + 1)}
                  className="rounded-xl bg-[#FF6A1A] px-5 py-2 text-xs font-semibold text-white hover:bg-[#EA580C] disabled:opacity-50"
                >
                  Next
                </button>
              ) : (
                <button
                  type="button"
                  disabled={!answers[currentQuestion.id]}
                  onClick={() => {
                    onCompletePlacement(answers)
                    setShowPlacement(false)
                  }}
                  className="rounded-xl bg-[#FF6A1A] px-5 py-2 text-xs font-semibold text-white hover:bg-[#EA580C] disabled:opacity-50"
                >
                  Finish &amp; Update Plan
                </button>
              )}
            </div>
          </div>
        </div>
      )}
    </PageContainer>
  )
}
