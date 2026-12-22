import { useState } from 'react'
import { Pause, Play, Plus, Sparkles, Trash2, Volume2, X } from 'lucide-react'
import {
  getTargetLanguage,
  type FlashcardEntity,
  type UserLanguageEntity,
} from '../data/models'
import { previewIntervalLabel } from '../data/sm2'
import { PageContainer } from '../components/Common'

export function FlashcardsScreen({
  activeLanguage,
  dueCards,
  allCards,
  onReviewCard,
  onAddCard,
  onGenerateCards,
  onToggleSuspend,
  onDeleteCard,
  onSpeakText,
}: {
  activeLanguage: UserLanguageEntity
  dueCards: FlashcardEntity[]
  allCards: FlashcardEntity[]
  onReviewCard: (card: FlashcardEntity, quality: number) => void
  onAddCard: (word: string, definition: string, translation: string, example: string) => void
  onGenerateCards: (topic: string, count: number) => Promise<void>
  onToggleSuspend: (card: FlashcardEntity) => void
  onDeleteCard: (id: number) => void
  onSpeakText: (text: string) => void
}) {
  const [revealed, setRevealed] = useState(false)
  const [showAdd, setShowAdd] = useState(false)
  const [showGenerate, setShowGenerate] = useState(false)
  const [isGenerating, setIsGenerating] = useState(false)

  const [word, setWord] = useState('')
  const [definition, setDefinition] = useState('')
  const [translation, setTranslation] = useState('')
  const [example, setExample] = useState('')

  const [topic, setTopic] = useState('')
  const [genCount, setGenCount] = useState(4)

  const targetMeta = getTargetLanguage(activeLanguage.code)
  const currentCard = dueCards[0] ?? null

  const handleRate = (quality: number) => {
    if (!currentCard) return
    onReviewCard(currentCard, quality)
    setRevealed(false)
  }

  const handleSaveManual = (e: React.FormEvent) => {
    e.preventDefault()
    if (!word.trim()) return
    onAddCard(word, definition, translation, example)
    setWord('')
    setDefinition('')
    setTranslation('')
    setExample('')
    setShowAdd(false)
  }

  const handleGenerate = async (e: React.FormEvent) => {
    e.preventDefault()
    setIsGenerating(true)
    try {
      await onGenerateCards(topic || 'Everyday speaking', genCount)
      setTopic('')
      setShowGenerate(false)
    } finally {
      setIsGenerating(false)
    }
  }

  const ratings: Array<{ q: number; label: string; tone: string }> = [
    { q: 1, label: 'Again', tone: 'border-[#DC2626]/30 bg-[#FEE2E2]/70 text-[#DC2626]' },
    { q: 3, label: 'Hard', tone: 'border-[#F59E0B]/35 bg-[#FEF3C7]/70 text-[#B45309]' },
    { q: 4, label: 'Good', tone: 'border-[#15803D]/30 bg-[#DCFCE7]/70 text-[#15803D]' },
    { q: 5, label: 'Easy', tone: 'border-[#1D4ED8]/30 bg-[#DBEAFE]/70 text-[#1D4ED8]' },
  ]

  return (
    <PageContainer wide>
      <div className="flex flex-col sm:flex-row sm:items-center justify-between gap-3 mb-6">
        <div>
          <h1 className="font-display text-2xl font-bold text-[#18181B]">Cards</h1>
          <p className="text-xs text-[#78716C] tabular-nums">
            {targetMeta.flagEmoji} {targetMeta.name} · {dueCards.length} due · {allCards.length} total (SM-2)
          </p>
        </div>
        <div className="flex flex-wrap gap-2">
          <button
            type="button"
            onClick={() => setShowGenerate(true)}
            className="flex items-center gap-1.5 rounded-xl border border-[#D6CCBB] bg-[#FFFFFF] px-3.5 py-2 text-xs font-semibold text-[#18181B] hover:bg-[#F8F4EB]"
          >
            <Sparkles className="h-3.5 w-3.5 text-[#EA580C]" />
            Generate cards
          </button>
          <button
            type="button"
            onClick={() => setShowAdd(true)}
            className="flex items-center gap-1.5 rounded-xl bg-[#FF6A1A] px-3.5 py-2 text-xs font-semibold text-white hover:bg-[#EA580C]"
          >
            <Plus className="h-4 w-4" />
            Add card
          </button>
        </div>
      </div>

      {/* Review Stage */}
      <div className="mb-8 rounded-2xl border border-[#E7DFD1] bg-[#FFFFFF] p-6 sm:p-8 text-center">
        {!currentCard ? (
          <div className="py-8">
            <h2 className="font-display text-xl font-bold text-[#18181B]">All caught up!</h2>
            <p className="mt-1.5 text-sm text-[#52525B]">
              No cards are due right now. Add your own phrases or generate a fresh topic set.
            </p>
          </div>
        ) : (
          <div className="max-w-lg mx-auto">
            <div className="flex items-center justify-center gap-2 mb-3">
              <span className="font-mono text-xs text-[#78716C]">
                Card 1 of {dueCards.length}
              </span>
              <button
                type="button"
                onClick={() => onSpeakText(currentCard.word)}
                aria-label="Pronounce word"
                className="rounded-lg p-1.5 text-[#52525B] hover:bg-[#F8F4EB] hover:text-[#EA580C]"
              >
                <Volume2 className="h-4 w-4" />
              </button>
            </div>

            <button
              type="button"
              onClick={() => setRevealed((r) => !r)}
              className="w-full rounded-2xl border border-[#E7DFD1] bg-[#F8F4EB]/65 px-6 py-10 text-center hover:border-[#D6CCBB] transition-colors"
            >
              <div className="font-display text-2xl sm:text-3xl font-bold text-[#18181B]">
                {currentCard.word}
              </div>
              {revealed ? (
                <div className="mt-5 pt-4 border-t border-[#E7DFD1] space-y-2 text-left">
                  {currentCard.translation && (
                    <div className="text-sm font-semibold text-[#EA580C]">
                      {currentCard.translation}
                    </div>
                  )}
                  {currentCard.definition && (
                    <p className="text-sm text-[#18181B]">{currentCard.definition}</p>
                  )}
                  {currentCard.exampleSentence && (
                    <p className="text-xs italic text-[#52525B]">
                      “{currentCard.exampleSentence}”
                    </p>
                  )}
                </div>
              ) : (
                <p className="mt-3 text-xs text-[#78716C]">Tap card to reveal answer</p>
              )}
            </button>

            {!revealed ? (
              <button
                type="button"
                onClick={() => setRevealed(true)}
                className="mt-5 w-full rounded-xl bg-[#FF6A1A] px-5 py-3 text-sm font-semibold text-white hover:bg-[#EA580C]"
              >
                Show Answer
              </button>
            ) : (
              <div className="mt-5 grid grid-cols-4 gap-2">
                {ratings.map((r) => (
                  <button
                    key={r.q}
                    type="button"
                    onClick={() => handleRate(r.q)}
                    className={`rounded-xl border py-2.5 px-2 text-center font-semibold transition-transform active:scale-95 ${r.tone}`}
                  >
                    <div className="text-xs">{r.label}</div>
                    <div className="font-mono text-[10px] tabular-nums opacity-85 mt-0.5">
                      {previewIntervalLabel(
                        r.q,
                        currentCard.repetitions,
                        currentCard.interval,
                        currentCard.easeFactor,
                      )}
                    </div>
                  </button>
                ))}
              </div>
            )}
          </div>
        )}
      </div>

      {/* All Cards Deck List */}
      <section className="rounded-2xl border border-[#E7DFD1] bg-[#FFFFFF] p-5">
        <h3 className="font-display text-base font-semibold text-[#18181B] mb-3">
          Deck ({allCards.length})
        </h3>
        <div className="divide-y divide-[#E7DFD1]">
          {allCards.map((card) => (
            <div key={card.id} className="flex items-start justify-between gap-3 py-3">
              <div className="min-w-0">
                <div className="text-sm font-semibold text-[#18181B]">
                  {card.word}
                  {card.suspended && (
                    <span className="ml-2 text-xs font-normal text-[#78716C]">(Paused)</span>
                  )}
                </div>
                <p className="text-xs text-[#52525B] mt-0.5">
                  {card.translation || card.definition}
                </p>
                <div className="font-mono text-[10px] text-[#78716C] tabular-nums mt-0.5">
                  interval {card.interval}d · ease {card.easeFactor.toFixed(2)} · {card.source}
                </div>
              </div>
              <div className="flex items-center gap-1 shrink-0">
                <button
                  type="button"
                  onClick={() => onSpeakText(card.word)}
                  aria-label="Speak card"
                  className="rounded-lg p-1.5 text-[#52525B] hover:bg-[#F8F4EB]"
                >
                  <Volume2 className="h-4 w-4" />
                </button>
                <button
                  type="button"
                  onClick={() => onToggleSuspend(card)}
                  aria-label={card.suspended ? 'Resume card' : 'Pause card'}
                  className="rounded-lg p-1.5 text-[#52525B] hover:bg-[#F8F4EB]"
                >
                  {card.suspended ? <Play className="h-4 w-4" /> : <Pause className="h-4 w-4" />}
                </button>
                <button
                  type="button"
                  onClick={() => onDeleteCard(card.id)}
                  aria-label="Delete card"
                  className="rounded-lg p-1.5 text-[#78716C] hover:bg-[#FEE2E2] hover:text-[#DC2626]"
                >
                  <Trash2 className="h-4 w-4" />
                </button>
              </div>
            </div>
          ))}
        </div>
      </section>

      {/* Add Card Modal */}
      {showAdd && (
        <div
          className="fixed inset-0 z-50 flex items-center justify-center bg-black/45 p-4"
          role="dialog"
          aria-modal="true"
        >
          <form
            onSubmit={handleSaveManual}
            className="w-full max-w-md rounded-2xl border border-[#E7DFD1] bg-[#FFFFFF] p-6 space-y-4 shadow-xl"
          >
            <div className="flex items-center justify-between">
              <h2 className="font-display text-lg font-bold text-[#18181B]">Add Flashcard</h2>
              <button
                type="button"
                onClick={() => setShowAdd(false)}
                className="rounded-lg p-1 text-[#52525B] hover:bg-[#F0EAE0]"
              >
                <X className="h-5 w-5" />
              </button>
            </div>
            <input
              required
              value={word}
              onChange={(e) => setWord(e.target.value)}
              placeholder="Word / Phrase"
              className="w-full rounded-xl border border-[#D6CCBB] px-3.5 py-2.5 text-sm focus:border-[#FF6A1A] focus:outline-none"
            />
            <input
              value={translation}
              onChange={(e) => setTranslation(e.target.value)}
              placeholder="Translation"
              className="w-full rounded-xl border border-[#D6CCBB] px-3.5 py-2.5 text-sm focus:border-[#FF6A1A] focus:outline-none"
            />
            <input
              value={definition}
              onChange={(e) => setDefinition(e.target.value)}
              placeholder="Definition"
              className="w-full rounded-xl border border-[#D6CCBB] px-3.5 py-2.5 text-sm focus:border-[#FF6A1A] focus:outline-none"
            />
            <input
              value={example}
              onChange={(e) => setExample(e.target.value)}
              placeholder="Example sentence"
              className="w-full rounded-xl border border-[#D6CCBB] px-3.5 py-2.5 text-sm focus:border-[#FF6A1A] focus:outline-none"
            />
            <div className="flex justify-end gap-2 pt-1">
              <button
                type="button"
                onClick={() => setShowAdd(false)}
                className="rounded-xl border border-[#D6CCBB] px-4 py-2 text-xs font-medium text-[#18181B]"
              >
                Cancel
              </button>
              <button
                type="submit"
                className="rounded-xl bg-[#FF6A1A] px-5 py-2 text-xs font-semibold text-white hover:bg-[#EA580C]"
              >
                Save
              </button>
            </div>
          </form>
        </div>
      )}

      {/* Generate Cards Modal */}
      {showGenerate && (
        <div
          className="fixed inset-0 z-50 flex items-center justify-center bg-black/45 p-4"
          role="dialog"
          aria-modal="true"
        >
          <form
            onSubmit={handleGenerate}
            className="w-full max-w-md rounded-2xl border border-[#E7DFD1] bg-[#FFFFFF] p-6 space-y-4 shadow-xl"
          >
            <div className="flex items-center justify-between">
              <h2 className="font-display text-lg font-bold text-[#18181B]">
                Generate Sample Cards
              </h2>
              <button
                type="button"
                onClick={() => setShowGenerate(false)}
                className="rounded-lg p-1 text-[#52525B] hover:bg-[#F0EAE0]"
              >
                <X className="h-5 w-5" />
              </button>
            </div>
            <input
              value={topic}
              onChange={(e) => setTopic(e.target.value)}
              placeholder="Topic (e.g., Airport check-in, Job interview)"
              className="w-full rounded-xl border border-[#D6CCBB] px-3.5 py-2.5 text-sm focus:border-[#FF6A1A] focus:outline-none"
            />
            <div className="flex items-center justify-between text-xs">
              <span className="font-medium text-[#52525B]">Cards: {genCount}</span>
              <input
                type="range"
                min={2}
                max={8}
                value={genCount}
                onChange={(e) => setGenCount(Number(e.target.value))}
                className="w-40 accent-[#FF6A1A]"
              />
            </div>
            <div className="flex justify-end gap-2 pt-1">
              <button
                type="button"
                onClick={() => setShowGenerate(false)}
                className="rounded-xl border border-[#D6CCBB] px-4 py-2 text-xs font-medium text-[#18181B]"
              >
                Cancel
              </button>
              <button
                type="submit"
                disabled={isGenerating}
                className="rounded-xl bg-[#FF6A1A] px-5 py-2 text-xs font-semibold text-white hover:bg-[#EA580C] disabled:opacity-50"
              >
                {isGenerating ? 'Generating…' : 'Generate'}
              </button>
            </div>
          </form>
        </div>
      )}
    </PageContainer>
  )
}
