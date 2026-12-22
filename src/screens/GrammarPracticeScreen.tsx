import { useMemo, useState } from 'react'
import {
  ArrowLeft,
  CheckCircle2,
  Mic,
  Plus,
  Search,
  Trash2,
  Volume2,
  X,
  XCircle,
} from 'lucide-react'
import {
  getTargetLanguage,
  type ActiveGrammarVoiceContext,
  type CefrLevel,
  type GrammarPracticeSessionEntity,
  type GrammarTopicEntity,
  type GrammarTopicTemplate,
  type PhrasebookEntryEntity,
  type UserLanguageEntity,
} from '../data/models'
import { grammarTopics as getGrammarTemplates } from '../data/practiceCatalog'
import { PageContainer } from '../components/Common'

export function GrammarPracticeScreen({
  activeLanguage,
  grammarTopics,
  grammarSessions,
  phrasebookEntries,
  onBack,
  onRecordPractice,
  onContinueInVoice,
  onAddPhrase,
  onDeletePhrase,
  onSpeakText,
}: {
  activeLanguage: UserLanguageEntity
  grammarTopics: GrammarTopicEntity[]
  grammarSessions: GrammarPracticeSessionEntity[]
  phrasebookEntries: PhrasebookEntryEntity[]
  onBack: () => void
  onRecordPractice: (
    topicSlug: string,
    topicTitle: string,
    cefrLevel: CefrLevel,
    score: number,
    totalQuestions: number,
  ) => void
  onContinueInVoice: (ctx: ActiveGrammarVoiceContext) => void
  onAddPhrase: (phrase: string, translation: string, category: string, note: string) => void
  onDeletePhrase: (id: number) => void
  onSpeakText: (text: string) => void
}) {
  const templates = useMemo(() => getGrammarTemplates(), [])
  const [activeTab, setActiveTab] = useState<'grammar' | 'phrasebook'>('grammar')
  const [activeQuiz, setActiveQuiz] = useState<GrammarTopicTemplate | null>(null)
  const [qIndex, setQIndex] = useState(0)
  const [selectedOpt, setSelectedOpt] = useState<number | null>(null)
  const [fillInput, setFillInput] = useState('')
  const [checked, setChecked] = useState(false)
  const [score, setScore] = useState(0)
  const [finishedScore, setFinishedScore] = useState<number | null>(null)

  const [phraseSearch, setPhraseSearch] = useState('')
  const [showAddPhrase, setShowAddPhrase] = useState(false)
  const [newPhrase, setNewPhrase] = useState('')
  const [newTranslation, setNewTranslation] = useState('')
  const [newCategory, setNewCategory] = useState('Everyday')
  const [newNote, setNewNote] = useState('')

  const targetMeta = getTargetLanguage(activeLanguage.code)

  const filteredPhrases = useMemo(() => {
    const q = phraseSearch.trim().toLowerCase()
    if (!q) return phrasebookEntries
    return phrasebookEntries.filter(
      (p) =>
        p.phrase.toLowerCase().includes(q) ||
        p.translation.toLowerCase().includes(q) ||
        p.category.toLowerCase().includes(q),
    )
  }, [phrasebookEntries, phraseSearch])

  const startQuiz = (tpl: GrammarTopicTemplate) => {
    setActiveQuiz(tpl)
    setQIndex(0)
    setSelectedOpt(null)
    setFillInput('')
    setChecked(false)
    setScore(0)
    setFinishedScore(null)
  }

  const handleCheckAnswer = () => {
    if (!activeQuiz || checked) return
    const q = activeQuiz.questions[qIndex]
    let ok = false
    if (q.type === 'MULTIPLE_CHOICE') {
      ok = selectedOpt === q.correctOptionIndex
    } else {
      const normalized = fillInput.trim().toLowerCase()
      ok = (q.acceptedAnswers ?? []).some((a) => a.trim().toLowerCase() === normalized)
    }
    if (ok) setScore((s) => s + 1)
    setChecked(true)
  }

  const handleNextQuestion = () => {
    if (!activeQuiz) return
    if (qIndex + 1 >= activeQuiz.questions.length) {
      onRecordPractice(
        activeQuiz.slug,
        activeQuiz.title,
        activeQuiz.cefrLevel,
        score,
        activeQuiz.questions.length,
      )
      setFinishedScore(score)
      return
    }
    setQIndex((i) => i + 1)
    setSelectedOpt(null)
    setFillInput('')
    setChecked(false)
  }

  const handleSavePhrase = (e: React.FormEvent) => {
    e.preventDefault()
    if (!newPhrase.trim()) return
    onAddPhrase(newPhrase, newTranslation, newCategory, newNote)
    setNewPhrase('')
    setNewTranslation('')
    setNewCategory('Everyday')
    setNewNote('')
    setShowAddPhrase(false)
  }

  if (activeQuiz && finishedScore !== null) {
    return (
      <PageContainer>
        <div className="rounded-2xl border border-[#E7DFD1] bg-[#FFFFFF] p-7 text-center space-y-4">
          <CheckCircle2 className="mx-auto h-12 w-12 text-[#15803D]" />
          <h2 className="font-display text-2xl font-bold text-[#18181B]">
            {activeQuiz.title}
          </h2>
          <p className="text-sm text-[#52525B] tabular-nums">
            Score: {finishedScore} / {activeQuiz.questions.length} · +{10 + finishedScore * 2} XP
          </p>
          <p className="text-xs text-[#78716C] max-w-sm mx-auto">{activeQuiz.summary}</p>
          <div className="flex flex-wrap justify-center gap-2.5 pt-2">
            <button
              type="button"
              onClick={() =>
                onContinueInVoice({
                  topicSlug: activeQuiz.slug,
                  topicTitle: activeQuiz.title,
                  cefrLevel: activeQuiz.cefrLevel,
                  score: finishedScore,
                  totalQuestions: activeQuiz.questions.length,
                  summary: activeQuiz.summary,
                })
              }
              className="flex items-center gap-2 rounded-xl bg-[#FF6A1A] px-5 py-2.5 text-sm font-semibold text-white hover:bg-[#EA580C]"
            >
              <Mic className="h-4 w-4" />
              Continuar em voz com Chispa
            </button>
            <button
              type="button"
              onClick={() => setActiveQuiz(null)}
              className="rounded-xl border border-[#D6CCBB] bg-[#FFFFFF] px-4 py-2.5 text-sm font-medium text-[#18181B] hover:bg-[#F8F4EB]"
            >
              Voltar para tópicos
            </button>
          </div>
        </div>
      </PageContainer>
    )
  }

  if (activeQuiz) {
    const q = activeQuiz.questions[qIndex]
    const isCorrect =
      checked &&
      (q.type === 'MULTIPLE_CHOICE'
        ? selectedOpt === q.correctOptionIndex
        : (q.acceptedAnswers ?? []).some(
            (a) => a.trim().toLowerCase() === fillInput.trim().toLowerCase(),
          ))

    return (
      <PageContainer>
        <div className="flex items-center justify-between mb-4">
          <button
            type="button"
            onClick={() => setActiveQuiz(null)}
            className="flex items-center gap-1.5 text-sm font-medium text-[#52525B] hover:text-[#18181B]"
          >
            <ArrowLeft className="h-4 w-4" />
            Fechar quiz
          </button>
          <span className="font-mono text-xs text-[#78716C] tabular-nums">
            {qIndex + 1} / {activeQuiz.questions.length}
          </span>
        </div>

        <div className="rounded-2xl border border-[#E7DFD1] bg-[#FFFFFF] p-6 space-y-5">
          <div>
            <span className="font-mono text-[10px] font-semibold text-[#EA580C]">
              {q.type === 'MULTIPLE_CHOICE'
                ? 'ESCOLHA A OPÇÃO CORRETA'
                : 'COMPLETE A LACUNA'}
            </span>
            <h2 className="font-display text-lg font-bold text-[#18181B] mt-1">{q.prompt}</h2>
          </div>

          {q.type === 'MULTIPLE_CHOICE' ? (
            <div className="grid grid-cols-1 sm:grid-cols-2 gap-2.5">
              {(q.options ?? []).map((opt, idx) => {
                const picked = selectedOpt === idx
                const right = idx === q.correctOptionIndex
                return (
                  <button
                    key={opt}
                    type="button"
                    disabled={checked}
                    onClick={() => setSelectedOpt(idx)}
                    className={`rounded-xl border px-4 py-3 text-left text-sm font-medium transition-colors ${
                      checked && right
                        ? 'border-[#15803D] bg-[#DCFCE7] text-[#15803D]'
                        : checked && picked && !right
                          ? 'border-[#DC2626] bg-[#FEE2E2] text-[#DC2626]'
                          : picked
                            ? 'border-[#FF6A1A] bg-[#FFEDE0] text-[#EA580C]'
                            : 'border-[#E7DFD1] bg-[#F8F4EB]/50 text-[#18181B] hover:border-[#D6CCBB]'
                    }`}
                  >
                    {opt}
                  </button>
                )
              })}
            </div>
          ) : (
            <input
              type="text"
              disabled={checked}
              value={fillInput}
              onChange={(e) => setFillInput(e.target.value)}
              placeholder="Digite a resposta correta…"
              className="w-full rounded-xl border border-[#D6CCBB] bg-[#F8F4EB]/50 px-3.5 py-2.5 text-sm text-[#18181B] focus:border-[#FF6A1A] focus:outline-none"
            />
          )}

          {!checked ? (
            <button
              type="button"
              disabled={
                q.type === 'MULTIPLE_CHOICE' ? selectedOpt === null : !fillInput.trim()
              }
              onClick={handleCheckAnswer}
              className="rounded-xl bg-[#FF6A1A] px-5 py-2.5 text-sm font-semibold text-white hover:bg-[#EA580C] disabled:opacity-50"
            >
              Conferir resposta
            </button>
          ) : (
            <div className="rounded-xl border border-[#E7DFD1] bg-[#F8F4EB]/70 p-4 space-y-2">
              <div className="flex items-center gap-2 text-sm font-semibold">
                {isCorrect ? (
                  <>
                    <CheckCircle2 className="h-4 w-4 text-[#15803D]" />
                    <span className="text-[#15803D]">Correto!</span>
                  </>
                ) : (
                  <>
                    <XCircle className="h-4 w-4 text-[#DC2626]" />
                    <span className="text-[#DC2626]">
                      Resposta esperada:{' '}
                      {q.type === 'MULTIPLE_CHOICE'
                        ? q.options?.[q.correctOptionIndex ?? 0]
                        : q.acceptedAnswers?.[0]}
                    </span>
                  </>
                )}
              </div>
              <p className="text-xs text-[#52525B]">{q.explanation}</p>
              <button
                type="button"
                onClick={handleNextQuestion}
                className="mt-2 rounded-xl bg-[#FF6A1A] px-4 py-2 text-xs font-semibold text-white hover:bg-[#EA580C]"
              >
                {qIndex + 1 >= activeQuiz.questions.length ? 'Ver resultado' : 'Próxima questão'}
              </button>
            </div>
          )}
        </div>
      </PageContainer>
    )
  }

  return (
    <PageContainer wide>
      <div className="flex items-center justify-between gap-3 mb-5">
        <button
          type="button"
          onClick={onBack}
          className="flex items-center gap-1.5 text-sm font-medium text-[#52525B] hover:text-[#18181B]"
        >
          <ArrowLeft className="h-4 w-4" />
          Voltar
        </button>
        <div className="inline-flex rounded-xl border border-[#E7DFD1] bg-[#FFFFFF] p-1">
          <button
            type="button"
            onClick={() => setActiveTab('grammar')}
            className={`rounded-lg px-3.5 py-1.5 text-xs font-semibold transition-colors ${
              activeTab === 'grammar' ? 'bg-[#FF6A1A] text-white' : 'text-[#52525B]'
            }`}
          >
            Grammar
          </button>
          <button
            type="button"
            onClick={() => setActiveTab('phrasebook')}
            className={`rounded-lg px-3.5 py-1.5 text-xs font-semibold transition-colors ${
              activeTab === 'phrasebook' ? 'bg-[#FF6A1A] text-white' : 'text-[#52525B]'
            }`}
          >
            Phrasebook ({phrasebookEntries.length})
          </button>
        </div>
      </div>

      <div className="mb-6">
        <h1 className="font-display text-2xl font-bold text-[#18181B]">
          Grammar Practice &amp; Phrasebook
        </h1>
        <p className="text-xs text-[#78716C]">
          {targetMeta.flagEmoji} {targetMeta.name} · 5-question drills with voice continuation
        </p>
      </div>

      {activeTab === 'grammar' ? (
        <div className="space-y-6">
          <div className="grid grid-cols-1 md:grid-cols-2 lg:grid-cols-3 gap-4">
            {templates.map((tpl) => {
              const stat = grammarTopics.find((t) => t.slug === tpl.slug)
              const acc =
                stat && stat.attemptsCount > 0
                  ? Math.round((stat.correctCount / stat.attemptsCount) * 100)
                  : null
              return (
                <article
                  key={tpl.slug}
                  className="flex flex-col justify-between rounded-2xl border border-[#E7DFD1] bg-[#FFFFFF] p-5"
                >
                  <div>
                    <div className="font-mono text-[11px] text-[#78716C] tabular-nums">
                      {tpl.category} · {tpl.cefrLevel}
                      {acc !== null ? ` · ${acc}% acc` : ' · Novo tópico'}
                    </div>
                    <h2 className="font-display text-base font-bold text-[#18181B] mt-1">
                      {tpl.title}
                    </h2>
                    <p className="text-xs text-[#52525B] mt-1 leading-relaxed">{tpl.summary}</p>
                  </div>
                  <button
                    type="button"
                    onClick={() => startQuiz(tpl)}
                    className="mt-4 w-full rounded-xl bg-[#FF6A1A] px-4 py-2 text-xs font-semibold text-white hover:bg-[#EA580C]"
                  >
                    Praticar
                  </button>
                </article>
              )
            })}
          </div>

          {grammarSessions.length > 0 && (
            <section className="rounded-2xl border border-[#E7DFD1] bg-[#FFFFFF] p-5">
              <h3 className="font-display text-base font-semibold text-[#18181B] mb-3">
                Últimas práticas
              </h3>
              <div className="divide-y divide-[#E7DFD1]">
                {grammarSessions.slice(0, 6).map((s) => (
                  <div key={s.id} className="flex items-center justify-between py-2.5 text-sm">
                    <span className="font-medium text-[#18181B]">{s.topicTitle}</span>
                    <span className="font-mono text-xs text-[#52525B] tabular-nums">
                      {s.score}/{s.totalQuestions} · {s.cefrLevel}
                    </span>
                  </div>
                ))}
              </div>
            </section>
          )}
        </div>
      ) : (
        <div className="space-y-4">
          <div className="flex flex-col sm:flex-row gap-2.5">
            <div className="relative flex-1">
              <Search className="absolute left-3 top-1/2 -translate-y-1/2 h-4 w-4 text-[#78716C]" />
              <input
                type="text"
                value={phraseSearch}
                onChange={(e) => setPhraseSearch(e.target.value)}
                placeholder="Buscar frases ou categoria…"
                className="w-full rounded-xl border border-[#D6CCBB] bg-[#FFFFFF] pl-9 pr-3.5 py-2.5 text-sm focus:border-[#FF6A1A] focus:outline-none"
              />
            </div>
            <button
              type="button"
              onClick={() => setShowAddPhrase(true)}
              className="flex items-center justify-center gap-1.5 rounded-xl bg-[#FF6A1A] px-4 py-2.5 text-xs font-semibold text-white hover:bg-[#EA580C] whitespace-nowrap"
            >
              <Plus className="h-4 w-4" />
              Adicionar frase
            </button>
          </div>

          <div className="grid grid-cols-1 md:grid-cols-2 gap-3">
            {filteredPhrases.map((item) => (
              <article
                key={item.id}
                className="rounded-2xl border border-[#E7DFD1] bg-[#FFFFFF] p-4 flex items-start justify-between gap-3"
              >
                <div className="min-w-0">
                  <div className="font-mono text-[10px] text-[#78716C]">
                    {item.category} · {item.cefrLevel}
                  </div>
                  <div className="text-sm font-bold text-[#18181B] mt-0.5">{item.phrase}</div>
                  {item.translation && (
                    <div className="text-xs text-[#EA580C] mt-0.5">{item.translation}</div>
                  )}
                  {item.note && (
                    <div className="text-xs text-[#52525B] mt-1">{item.note}</div>
                  )}
                </div>
                <div className="flex items-center gap-1 shrink-0">
                  <button
                    type="button"
                    onClick={() => onSpeakText(item.phrase)}
                    aria-label="Ouvir frase"
                    className="rounded-lg p-1.5 text-[#52525B] hover:bg-[#F8F4EB]"
                  >
                    <Volume2 className="h-4 w-4" />
                  </button>
                  <button
                    type="button"
                    onClick={() => onDeletePhrase(item.id)}
                    aria-label="Remover frase"
                    className="rounded-lg p-1.5 text-[#78716C] hover:bg-[#FEE2E2] hover:text-[#DC2626]"
                  >
                    <Trash2 className="h-4 w-4" />
                  </button>
                </div>
              </article>
            ))}
          </div>
        </div>
      )}

      {/* Add Phrase Modal */}
      {showAddPhrase && (
        <div
          className="fixed inset-0 z-50 flex items-center justify-center bg-black/45 p-4"
          role="dialog"
          aria-modal="true"
        >
          <form
            onSubmit={handleSavePhrase}
            className="w-full max-w-md rounded-2xl border border-[#E7DFD1] bg-[#FFFFFF] p-6 space-y-3.5 shadow-xl"
          >
            <div className="flex items-center justify-between">
              <h2 className="font-display text-lg font-bold text-[#18181B]">Nova frase</h2>
              <button
                type="button"
                onClick={() => setShowAddPhrase(false)}
                className="rounded-lg p-1 text-[#52525B] hover:bg-[#F0EAE0]"
              >
                <X className="h-5 w-5" />
              </button>
            </div>
            <input
              required
              value={newPhrase}
              onChange={(e) => setNewPhrase(e.target.value)}
              placeholder="Frase no idioma alvo"
              className="w-full rounded-xl border border-[#D6CCBB] px-3.5 py-2.5 text-sm focus:border-[#FF6A1A] focus:outline-none"
            />
            <input
              value={newTranslation}
              onChange={(e) => setNewTranslation(e.target.value)}
              placeholder="Tradução / significado"
              className="w-full rounded-xl border border-[#D6CCBB] px-3.5 py-2.5 text-sm focus:border-[#FF6A1A] focus:outline-none"
            />
            <input
              value={newCategory}
              onChange={(e) => setNewCategory(e.target.value)}
              placeholder="Categoria (ex: Work, Travel)"
              className="w-full rounded-xl border border-[#D6CCBB] px-3.5 py-2.5 text-sm focus:border-[#FF6A1A] focus:outline-none"
            />
            <input
              value={newNote}
              onChange={(e) => setNewNote(e.target.value)}
              placeholder="Nota de uso (opcional)"
              className="w-full rounded-xl border border-[#D6CCBB] px-3.5 py-2.5 text-sm focus:border-[#FF6A1A] focus:outline-none"
            />
            <div className="flex justify-end gap-2 pt-1">
              <button
                type="button"
                onClick={() => setShowAddPhrase(false)}
                className="rounded-xl border border-[#D6CCBB] px-4 py-2 text-xs font-medium text-[#18181B]"
              >
                Fechar
              </button>
              <button
                type="submit"
                className="rounded-xl bg-[#FF6A1A] px-5 py-2 text-xs font-semibold text-white hover:bg-[#EA580C]"
              >
                Salvar no Phrasebook
              </button>
            </div>
          </form>
        </div>
      )}
    </PageContainer>
  )
}
