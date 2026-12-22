import { ArrowLeft, Flame, Trophy } from 'lucide-react'
import {
  GAME_META,
  formatUtcDate,
  getTargetLanguage,
  type ConversationEntity,
  type GameSessionEntity,
  type GrammarPracticeSessionEntity,
  type GrammarTopicEntity,
  type SituationHistoryEntity,
  type StudyLessonEntity,
  type TutorMemoryEntity,
  type UserLanguageEntity,
} from '../data/models'
import { DAILY_GAME_XP_CAP } from '../data/practiceCatalog'
import { PageContainer } from '../components/Common'

export function ProgressScreen({
  activeLanguage,
  lessons,
  conversations,
  gameSessions,
  grammarTopics,
  grammarSessions,
  situationHistory,
  memories,
  onBack,
}: {
  activeLanguage: UserLanguageEntity
  lessons: StudyLessonEntity[]
  conversations: ConversationEntity[]
  gameSessions: GameSessionEntity[]
  grammarTopics: GrammarTopicEntity[]
  grammarSessions: GrammarPracticeSessionEntity[]
  situationHistory: SituationHistoryEntity[]
  memories: TutorMemoryEntity[]
  onBack: () => void
}) {
  const targetMeta = getTargetLanguage(activeLanguage.code)
  const today = formatUtcDate()
  const todayGameXp = gameSessions
    .filter((g) => g.utcDate === today)
    .reduce((sum, g) => sum + g.xpAwarded, 0)

  const lessonsDone = lessons.filter((l) => l.isCompleted).length
  const lessonsPct = lessons.length > 0 ? Math.round((lessonsDone / lessons.length) * 100) : 0

  const totalGameScore = gameSessions.reduce((s, g) => s + g.score, 0)
  const totalGameMax = gameSessions.reduce((s, g) => s + g.maxScore, 0)
  const gameAccPct = totalGameMax > 0 ? Math.round((totalGameScore / totalGameMax) * 100) : 0

  const grammarAttempts = grammarTopics.reduce((s, t) => s + t.attemptsCount, 0)
  const grammarCorrect = grammarTopics.reduce((s, t) => s + t.correctCount, 0)
  const grammarAccPct = grammarAttempts > 0 ? Math.round((grammarCorrect / grammarAttempts) * 100) : 0

  const recurringErrors = memories.filter((m) => m.category === 'RECURRING_ERROR')

  const recentActivity = [
    ...gameSessions.map((g) => ({
      id: `g-${g.id}`,
      title: GAME_META[g.gameType]?.title ?? g.gameType,
      meta: `${g.score}/${g.maxScore} · +${g.xpAwarded} XP`,
      ts: g.createdAt,
    })),
    ...grammarSessions.map((g) => ({
      id: `gr-${g.id}`,
      title: `Grammar · ${g.topicTitle}`,
      meta: `${g.score}/${g.totalQuestions} · ${g.cefrLevel}`,
      ts: g.createdAt,
    })),
    ...situationHistory.map((s) => ({
      id: `s-${s.id}`,
      title: `Roleplay · ${s.situationTitle}`,
      meta: s.category.replace('_', ' '),
      ts: s.startedAt,
    })),
    ...conversations.map((c) => ({
      id: `c-${c.id}`,
      title: c.title,
      meta: c.source === 'voice' ? 'Voice session' : 'Chat session',
      ts: c.updatedAt,
    })),
  ]
    .sort((a, b) => b.ts - a.ts)
    .slice(0, 12)

  return (
    <PageContainer wide>
      <button
        type="button"
        onClick={onBack}
        className="flex items-center gap-1.5 text-sm font-medium text-[#52525B] hover:text-[#18181B] mb-4"
      >
        <ArrowLeft className="h-4 w-4" />
        Voltar
      </button>

      <div className="mb-6">
        <h1 className="font-display text-2xl sm:text-3xl font-bold text-[#18181B]">
          Seu Progresso
        </h1>
        <p className="text-xs text-[#78716C]">
          {targetMeta.flagEmoji} {targetMeta.name} · CEFR {activeLanguage.cefrLevel} · Isolated stats
        </p>
      </div>

      {/* KPI Strip */}
      <div className="grid grid-cols-2 lg:grid-cols-4 gap-3 mb-6">
        <div className="rounded-2xl border border-[#E7DFD1] bg-[#FFFFFF] p-4">
          <div className="flex items-center gap-1.5 text-xs text-[#78716C]">
            <Flame className="h-3.5 w-3.5 text-[#EA580C]" />
            Streak
          </div>
          <div className="font-display text-2xl font-bold text-[#18181B] mt-1 tabular-nums">
            {activeLanguage.streakDays} dias
          </div>
        </div>
        <div className="rounded-2xl border border-[#E7DFD1] bg-[#FFFFFF] p-4">
          <div className="flex items-center gap-1.5 text-xs text-[#78716C]">
            <Trophy className="h-3.5 w-3.5 text-[#F59E0B]" />
            Total XP
          </div>
          <div className="font-display text-2xl font-bold text-[#18181B] mt-1 tabular-nums">
            {activeLanguage.xpTotal}
          </div>
        </div>
        <div className="rounded-2xl border border-[#E7DFD1] bg-[#FFFFFF] p-4">
          <div className="text-xs text-[#78716C]">Games Today (UTC)</div>
          <div className="font-display text-2xl font-bold text-[#EA580C] mt-1 tabular-nums">
            {todayGameXp}/{DAILY_GAME_XP_CAP}
          </div>
        </div>
        <div className="rounded-2xl border border-[#E7DFD1] bg-[#FFFFFF] p-4">
          <div className="text-xs text-[#78716C]">Situations Practiced</div>
          <div className="font-display text-2xl font-bold text-[#18181B] mt-1 tabular-nums">
            {situationHistory.length}
          </div>
        </div>
      </div>

      {/* Skills Progress */}
      <section className="rounded-2xl border border-[#E7DFD1] bg-[#FFFFFF] p-5 mb-6 space-y-4">
        <h2 className="font-display text-base font-bold text-[#18181B]">Skills Progress</h2>
        {[
          { label: 'Study Lessons', pct: lessonsPct, note: `${lessonsDone}/${lessons.length}` },
          {
            label: 'Games Accuracy',
            pct: gameAccPct,
            note: totalGameMax > 0 ? `${totalGameScore}/${totalGameMax}` : 'No sessions',
          },
          {
            label: 'Grammar Practice',
            pct: grammarAccPct,
            note: grammarAttempts > 0 ? `${grammarCorrect}/${grammarAttempts}` : 'No quizzes',
          },
        ].map((row) => (
          <div key={row.label}>
            <div className="flex justify-between text-xs mb-1.5">
              <span className="font-semibold text-[#18181B]">{row.label}</span>
              <span className="font-mono text-[#78716C] tabular-nums">
                {row.pct}% · {row.note}
              </span>
            </div>
            <div className="h-2.5 w-full overflow-hidden rounded-full bg-[#F0EAE0]">
              <div
                className="h-full rounded-full bg-[#FF6A1A] transition-all duration-300"
                style={{ width: `${row.pct}%` }}
              />
            </div>
          </div>
        ))}
      </section>

      <div className="grid grid-cols-1 lg:grid-cols-2 gap-4">
        {/* Recurring Errors */}
        <section className="rounded-2xl border border-[#E7DFD1] bg-[#FFFFFF] p-5">
          <h2 className="font-display text-base font-bold text-[#18181B] mb-3">
            Recurring Errors (Global Memories)
          </h2>
          {recurringErrors.length === 0 ? (
            <p className="text-xs text-[#78716C]">
              No recurring errors saved yet. Add notes in Settings → Tutor Memories.
            </p>
          ) : (
            <ul className="space-y-2">
              {recurringErrors.map((err) => (
                <li
                  key={err.id}
                  className="rounded-xl border border-[#E7DFD1] bg-[#F8F4EB]/60 px-3.5 py-2.5 text-sm text-[#18181B]"
                >
                  {err.content}
                </li>
              ))}
            </ul>
          )}
        </section>

        {/* Recent Activity */}
        <section className="rounded-2xl border border-[#E7DFD1] bg-[#FFFFFF] p-5">
          <h2 className="font-display text-base font-bold text-[#18181B] mb-3">
            Atividade recente
          </h2>
          {recentActivity.length === 0 ? (
            <p className="text-xs text-[#78716C]">No activity recorded for this language yet.</p>
          ) : (
            <div className="divide-y divide-[#E7DFD1]">
              {recentActivity.map((item) => (
                <div key={item.id} className="flex items-center justify-between py-2.5 text-sm">
                  <span className="truncate font-medium text-[#18181B]">{item.title}</span>
                  <span className="font-mono text-xs text-[#78716C] whitespace-nowrap ml-2">
                    {item.meta}
                  </span>
                </div>
              ))}
            </div>
          )}
        </section>
      </div>
    </PageContainer>
  )
}
