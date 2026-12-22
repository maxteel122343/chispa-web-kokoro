import { useMemo, useState } from 'react'
import { ArrowLeft, CheckCircle2, RotateCcw, Trophy, Volume2, XCircle } from 'lucide-react'
import {
  GAME_META,
  GAME_MODES,
  buildCorrectedSentence,
  formatUtcDate,
  getTargetLanguage,
  type GameMode,
  type GameSessionEntity,
  type GameType,
  type UserLanguageEntity,
} from '../data/models'
import {
  DAILY_GAME_XP_CAP,
  detectiveChallenges,
  sentenceOrderChallenges,
  vocabularyPairs,
} from '../data/practiceCatalog'
import { PageContainer } from '../components/Common'

type ActiveGame = null | GameType

export function GamesScreen({
  activeLanguage,
  gameSessions,
  onCompleteGame,
  onSpeakText,
}: {
  activeLanguage: UserLanguageEntity
  gameSessions: GameSessionEntity[]
  onCompleteGame: (gameType: GameType, mode: GameMode, score: number, maxScore: number) => number
  onSpeakText: (text: string) => void
}) {
  const [selectedMode, setSelectedMode] = useState<GameMode>('free')
  const [activeGame, setActiveGame] = useState<ActiveGame>(null)
  const [lastAwardedXp, setLastAwardedXp] = useState<number | null>(null)
  const [lastSummary, setLastSummary] = useState<{ score: number; maxScore: number } | null>(null)

  const today = formatUtcDate()
  const dailyXpEarned = useMemo(
    () =>
      gameSessions
        .filter((g) => g.utcDate === today)
        .reduce((sum, g) => sum + g.xpAwarded, 0),
    [gameSessions, today],
  )
  const dailyProgressPct = Math.min(100, Math.round((dailyXpEarned / DAILY_GAME_XP_CAP) * 100))
  const targetMeta = getTargetLanguage(activeLanguage.code)

  const finishGame = (gameType: GameType, score: number, maxScore: number) => {
    const awarded = onCompleteGame(gameType, selectedMode, score, maxScore)
    setLastAwardedXp(awarded)
    setLastSummary({ score, maxScore })
  }

  if (activeGame && lastSummary) {
    return (
      <PageContainer>
        <div className="rounded-2xl border border-[#E7DFD1] bg-[#FFFFFF] p-7 text-center">
          <Trophy className="mx-auto h-12 w-12 text-[#F59E0B] mb-3" />
          <h2 className="font-display text-2xl font-bold text-[#18181B]">
            {GAME_META[activeGame].title}
          </h2>
          <p className="mt-1 text-sm text-[#52525B] tabular-nums">
            Score: {lastSummary.score} / {lastSummary.maxScore}
          </p>
          <div className="mt-4 inline-block rounded-xl bg-[#FFEDE0] px-4 py-2 font-mono text-sm font-semibold text-[#EA580C] tabular-nums">
            +{lastAwardedXp ?? 0} XP
          </div>
          {dailyXpEarned >= DAILY_GAME_XP_CAP && (
            <p className="mt-3 text-xs text-[#78716C]">
              Meta diária atingida! Jogue à vontade.
            </p>
          )}
          <div className="mt-6 flex flex-wrap justify-center gap-3">
            <button
              type="button"
              onClick={() => {
                setLastSummary(null)
                setLastAwardedXp(null)
              }}
              className="flex items-center gap-1.5 rounded-xl bg-[#FF6A1A] px-5 py-2.5 text-sm font-semibold text-white hover:bg-[#EA580C]"
            >
              <RotateCcw className="h-4 w-4" />
              Jogar de novo
            </button>
            <button
              type="button"
              onClick={() => {
                setActiveGame(null)
                setLastSummary(null)
                setLastAwardedXp(null)
              }}
              className="rounded-xl border border-[#D6CCBB] bg-[#FFFFFF] px-5 py-2.5 text-sm font-medium text-[#18181B] hover:bg-[#F8F4EB]"
            >
              Voltar aos jogos
            </button>
          </div>
        </div>
      </PageContainer>
    )
  }

  if (activeGame === 'detective') {
    return (
      <DetectiveGameView
        languageCode={activeLanguage.code}
        level={activeLanguage.cefrLevel}
        onSpeakText={onSpeakText}
        onBack={() => setActiveGame(null)}
        onFinish={(score, max) => finishGame('detective', score, max)}
      />
    )
  }

  if (activeGame === 'sentence_order') {
    return (
      <SentenceOrderGameView
        languageCode={activeLanguage.code}
        onSpeakText={onSpeakText}
        onBack={() => setActiveGame(null)}
        onFinish={(score, max) => finishGame('sentence_order', score, max)}
      />
    )
  }

  if (activeGame === 'vocabulary_pairs') {
    return (
      <VocabularyPairsGameView
        languageCode={activeLanguage.code}
        onSpeakText={onSpeakText}
        onBack={() => setActiveGame(null)}
        onFinish={(score, max) => finishGame('vocabulary_pairs', score, max)}
      />
    )
  }

  return (
    <PageContainer wide>
      <div className="flex flex-col sm:flex-row sm:items-end justify-between gap-4 mb-6">
        <div>
          <h1 className="font-display text-2xl font-bold text-[#18181B]">Games</h1>
          <p className="text-xs text-[#78716C]">
            {targetMeta.flagEmoji} {targetMeta.name} · 5 desafios · sem cronômetro
          </p>
        </div>

        {/* Mode Segmented Control */}
        <div className="inline-flex rounded-xl border border-[#E7DFD1] bg-[#FFFFFF] p-1 self-start">
          {GAME_MODES.map((m) => (
            <button
              key={m.id}
              type="button"
              onClick={() => setSelectedMode(m.id)}
              className={`rounded-lg px-3.5 py-1.5 text-xs font-semibold transition-colors whitespace-nowrap ${
                selectedMode === m.id
                  ? 'bg-[#FF6A1A] text-white'
                  : 'text-[#52525B] hover:text-[#18181B]'
              }`}
            >
              {m.label}
            </button>
          ))}
        </div>
      </div>

      {/* Daily Game XP Cap */}
      <div className="mb-6 rounded-2xl border border-[#E7DFD1] bg-[#FFFFFF] p-4 sm:p-5">
        <div className="flex items-center justify-between text-xs mb-2">
          <span className="font-semibold text-[#18181B]">Daily game XP</span>
          <span className="font-mono text-[#EA580C] tabular-nums">
            {dailyXpEarned} / {DAILY_GAME_XP_CAP} XP
          </span>
        </div>
        <div className="h-2.5 w-full overflow-hidden rounded-full bg-[#F0EAE0]">
          <div
            className="h-full rounded-full bg-[#FF6A1A] transition-all duration-300"
            style={{ width: `${dailyProgressPct}%` }}
          />
        </div>
        {dailyXpEarned >= DAILY_GAME_XP_CAP && (
          <p className="mt-2 text-xs text-[#15803D]">
            Meta diária atingida! Jogue à vontade.
          </p>
        )}
      </div>

      {/* 3 Game Cards */}
      <div className="grid grid-cols-1 md:grid-cols-3 gap-4 mb-8">
        {(['detective', 'sentence_order', 'vocabulary_pairs'] as GameType[]).map((type) => {
          const meta = GAME_META[type]
          return (
            <article
              key={type}
              className="flex flex-col justify-between rounded-2xl border border-[#E7DFD1] bg-[#FFFFFF] p-5"
            >
              <div>
                <h2 className="font-display text-lg font-bold text-[#18181B]">
                  {meta.title}
                </h2>
                <p className="mt-1.5 text-sm text-[#52525B] leading-relaxed">
                  {meta.subtitle}
                </p>
              </div>
              <button
                type="button"
                onClick={() => {
                  setLastSummary(null)
                  setLastAwardedXp(null)
                  setActiveGame(type)
                }}
                className="mt-5 w-full rounded-xl bg-[#FF6A1A] px-4 py-2.5 text-sm font-semibold text-white hover:bg-[#EA580C] transition-colors"
              >
                Jogar
              </button>
            </article>
          )
        })}
      </div>

      {/* Recent History */}
      <section className="rounded-2xl border border-[#E7DFD1] bg-[#FFFFFF] p-5">
        <h3 className="font-display text-base font-semibold text-[#18181B] mb-3">
          Histórico recente
        </h3>
        {gameSessions.length === 0 ? (
          <p className="text-xs text-[#78716C]">No game sessions played for this language yet.</p>
        ) : (
          <div className="divide-y divide-[#E7DFD1]">
            {gameSessions.slice(0, 8).map((s) => (
              <div key={s.id} className="flex items-center justify-between py-2.5 text-sm">
                <div>
                  <span className="font-semibold text-[#18181B]">
                    {GAME_META[s.gameType]?.title ?? s.gameType}
                  </span>
                  <span className="text-xs text-[#78716C]">
                    {' '}· {s.mode} · {s.utcDate}
                  </span>
                </div>
                <div className="font-mono text-xs tabular-nums text-[#52525B]">
                  {s.score}/{s.maxScore} · +{s.xpAwarded} XP
                </div>
              </div>
            ))}
          </div>
        )}
      </section>
    </PageContainer>
  )
}

function DetectiveGameView({
  languageCode,
  level,
  onSpeakText,
  onBack,
  onFinish,
}: {
  languageCode: string
  level: UserLanguageEntity['cefrLevel']
  onSpeakText: (text: string) => void
  onBack: () => void
  onFinish: (score: number, maxScore: number) => void
}) {
  const challenges = useMemo(() => detectiveChallenges(languageCode, level), [languageCode, level])
  const [index, setIndex] = useState(0)
  const [selectedFragment, setSelectedFragment] = useState<number | null>(null)
  const [selectedOption, setSelectedOption] = useState<number | null>(null)
  const [score, setScore] = useState(0)

  const current = challenges[index]
  const foundError = selectedFragment === current.errorIndex
  const answered = selectedOption !== null
  const isCorrect = foundError && selectedOption === current.correctOptionIndex
  const corrected = buildCorrectedSentence(current)

  const handleOptionClick = (optIdx: number) => {
    if (answered) return
    setSelectedOption(optIdx)
    if (optIdx === current.correctOptionIndex) {
      setScore((s) => s + 1)
    }
  }

  const handleNext = () => {
    if (index + 1 >= challenges.length) {
      onFinish(score, challenges.length)
      return
    }
    setIndex((i) => i + 1)
    setSelectedFragment(null)
    setSelectedOption(null)
  }

  return (
    <PageContainer>
      <div className="flex items-center justify-between mb-4">
        <button
          type="button"
          onClick={onBack}
          className="flex items-center gap-1.5 text-sm font-medium text-[#52525B] hover:text-[#18181B]"
        >
          <ArrowLeft className="h-4 w-4" />
          Voltar
        </button>
        <span className="font-mono text-xs text-[#78716C] tabular-nums">
          {index + 1} / {challenges.length}
        </span>
      </div>

      <div className="rounded-2xl border border-[#E7DFD1] bg-[#FFFFFF] p-6 space-y-5">
        <div>
          <h2 className="font-display text-xl font-bold text-[#18181B]">Error Detective</h2>
          <p className="text-xs text-[#52525B] mt-1">
            1. Toque no trecho que tem um erro:
          </p>
        </div>

        <div className="flex flex-wrap gap-2">
          {current.fragments.map((frag, i) => {
            const isPicked = selectedFragment === i
            const isRightSpot = i === current.errorIndex && isPicked
            return (
              <button
                key={`${current.id}-${i}`}
                type="button"
                disabled={foundError}
                onClick={() => setSelectedFragment(i)}
                className={`rounded-xl border px-4 py-2.5 text-base font-semibold transition-colors ${
                  isRightSpot
                    ? 'border-[#FF6A1A] bg-[#FFEDE0] text-[#EA580C]'
                    : isPicked
                      ? 'border-[#DC2626]/40 bg-[#FEE2E2] text-[#991B1B]'
                      : 'border-[#E7DFD1] bg-[#F8F4EB] text-[#18181B] hover:border-[#D6CCBB]'
                }`}
              >
                {frag}
              </button>
            )
          })}
        </div>

        {selectedFragment !== null && !foundError && (
          <p className="text-xs font-medium text-[#DC2626]">
            Esse trecho está certo — tente tocar em outro pedaço da frase.
          </p>
        )}

        {foundError && (
          <div className="space-y-3 pt-2 border-t border-[#E7DFD1]">
            <p className="text-xs font-medium text-[#52525B]">
              2. Escolha a correção para “{current.fragments[current.errorIndex]}”:
            </p>
            <div className="grid grid-cols-1 sm:grid-cols-3 gap-2">
              {current.options.map((opt, optIdx) => {
                const picked = selectedOption === optIdx
                const right = optIdx === current.correctOptionIndex
                return (
                  <button
                    key={opt}
                    type="button"
                    disabled={answered}
                    onClick={() => handleOptionClick(optIdx)}
                    className={`rounded-xl border px-4 py-3 text-sm font-semibold transition-colors ${
                      answered && right
                        ? 'border-[#15803D] bg-[#DCFCE7] text-[#15803D]'
                        : picked && !right
                          ? 'border-[#DC2626] bg-[#FEE2E2] text-[#DC2626]'
                          : 'border-[#E7DFD1] bg-[#FFFFFF] text-[#18181B] hover:bg-[#F8F4EB]'
                    }`}
                  >
                    {opt}
                  </button>
                )
              })}
            </div>
          </div>
        )}

        {answered && (
          <div className="rounded-xl border border-[#E7DFD1] bg-[#F8F4EB]/70 p-4 space-y-2">
            <div className="flex items-center gap-2 text-sm font-semibold">
              {isCorrect ? (
                <>
                  <CheckCircle2 className="h-4 w-4 text-[#15803D]" />
                  <span className="text-[#15803D]">Boa! Ponto garantido.</span>
                </>
              ) : (
                <>
                  <XCircle className="h-4 w-4 text-[#DC2626]" />
                  <span className="text-[#DC2626]">Quase lá! Confira a forma correta:</span>
                </>
              )}
            </div>
            <p className="text-sm font-semibold text-[#18181B]">{corrected}</p>
            <p className="text-xs text-[#52525B]">{current.explanation}</p>
            <div className="flex items-center justify-between pt-2">
              <button
                type="button"
                onClick={() => onSpeakText(corrected)}
                className="flex items-center gap-1.5 rounded-lg border border-[#D6CCBB] bg-white px-3 py-1.5 text-xs font-medium text-[#18181B]"
              >
                <Volume2 className="h-3.5 w-3.5" />
                Ouvir frase correta
              </button>
              <button
                type="button"
                onClick={handleNext}
                className="rounded-xl bg-[#FF6A1A] px-4 py-2 text-xs font-semibold text-white hover:bg-[#EA580C]"
              >
                {index + 1 >= challenges.length ? 'Ver resultado' : 'Próximo'}
              </button>
            </div>
          </div>
        )}
      </div>
    </PageContainer>
  )
}

function SentenceOrderGameView({
  languageCode,
  onSpeakText,
  onBack,
  onFinish,
}: {
  languageCode: string
  onSpeakText: (text: string) => void
  onBack: () => void
  onFinish: (score: number, maxScore: number) => void
}) {
  const challenges = useMemo(() => sentenceOrderChallenges(languageCode), [languageCode])
  const [index, setIndex] = useState(0)
  const [pickedIndices, setPickedIndices] = useState<number[]>([])
  const [checked, setChecked] = useState(false)
  const [score, setScore] = useState(0)

  const current = challenges[index]
  const builtSentence = pickedIndices.map((i) => current.shuffledFragments[i]).join(current.separator ?? ' ')
  const isCorrect =
    checked &&
    current.acceptedSentences.some(
      (acc) => acc.trim().toLowerCase() === builtSentence.trim().toLowerCase(),
    )

  const handleCheck = () => {
    if (pickedIndices.length !== current.shuffledFragments.length) return
    const ok = current.acceptedSentences.some(
      (acc) => acc.trim().toLowerCase() === builtSentence.trim().toLowerCase(),
    )
    if (ok) setScore((s) => s + 1)
    setChecked(true)
  }

  const handleNext = () => {
    if (index + 1 >= challenges.length) {
      onFinish(score, challenges.length)
      return
    }
    setIndex((i) => i + 1)
    setPickedIndices([])
    setChecked(false)
  }

  return (
    <PageContainer>
      <div className="flex items-center justify-between mb-4">
        <button
          type="button"
          onClick={onBack}
          className="flex items-center gap-1.5 text-sm font-medium text-[#52525B] hover:text-[#18181B]"
        >
          <ArrowLeft className="h-4 w-4" />
          Voltar
        </button>
        <span className="font-mono text-xs text-[#78716C] tabular-nums">
          {index + 1} / {challenges.length}
        </span>
      </div>

      <div className="rounded-2xl border border-[#E7DFD1] bg-[#FFFFFF] p-6 space-y-5">
        <div>
          <span className="font-mono text-[10px] font-semibold text-[#78716C]">PISTA</span>
          <p className="text-base font-semibold text-[#18181B] mt-0.5">{current.clue}</p>
        </div>

        {/* Built sentence slot */}
        <div className="min-h-[68px] rounded-xl border border-dashed border-[#D6CCBB] bg-[#F8F4EB]/70 p-3 flex flex-wrap gap-2 items-center">
          {pickedIndices.length === 0 ? (
            <span className="text-xs text-[#78716C]">
              Toque nos blocos abaixo para montar a frase…
            </span>
          ) : (
            pickedIndices.map((fragIdx) => (
              <button
                key={`picked-${fragIdx}`}
                type="button"
                disabled={checked}
                onClick={() => setPickedIndices((prev) => prev.filter((x) => x !== fragIdx))}
                className="rounded-xl border border-[#FF6A1A] bg-[#FFEDE0] px-3.5 py-2 text-sm font-semibold text-[#EA580C]"
              >
                {current.shuffledFragments[fragIdx]}
              </button>
            ))
          )}
        </div>

        {/* Pool */}
        <div className="flex flex-wrap gap-2">
          {current.shuffledFragments.map((frag, fragIdx) => {
            const used = pickedIndices.includes(fragIdx)
            return (
              <button
                key={`pool-${fragIdx}`}
                type="button"
                disabled={used || checked}
                onClick={() => setPickedIndices((prev) => [...prev, fragIdx])}
                className={`rounded-xl border px-3.5 py-2 text-sm font-semibold transition-colors ${
                  used
                    ? 'border-[#E7DFD1] bg-[#F0EAE0]/50 text-[#A8A29E]'
                    : 'border-[#E7DFD1] bg-[#FFFFFF] text-[#18181B] hover:border-[#D6CCBB] hover:bg-[#F8F4EB]'
                }`}
              >
                {frag}
              </button>
            )
          })}
        </div>

        {!checked ? (
          <div className="flex items-center gap-2">
            <button
              type="button"
              disabled={pickedIndices.length !== current.shuffledFragments.length}
              onClick={handleCheck}
              className="rounded-xl bg-[#FF6A1A] px-5 py-2.5 text-sm font-semibold text-white hover:bg-[#EA580C] disabled:opacity-50"
            >
              Conferir frase
            </button>
            <button
              type="button"
              onClick={() => setPickedIndices([])}
              className="rounded-xl border border-[#D6CCBB] px-4 py-2.5 text-sm font-medium text-[#52525B]"
            >
              Repetir
            </button>
          </div>
        ) : (
          <div className="rounded-xl border border-[#E7DFD1] bg-[#F8F4EB]/70 p-4 space-y-2">
            <div className="text-sm font-semibold">
              {isCorrect ? (
                <span className="text-[#15803D]">Ordem perfeita!</span>
              ) : (
                <span className="text-[#DC2626]">Resposta esperada:</span>
              )}
            </div>
            <p className="text-sm font-semibold text-[#18181B]">{current.canonicalSentence}</p>
            <p className="text-xs text-[#52525B]">{current.explanation}</p>
            <div className="flex items-center justify-between pt-2">
              <button
                type="button"
                onClick={() => onSpeakText(current.canonicalSentence)}
                className="flex items-center gap-1.5 rounded-lg border border-[#D6CCBB] bg-white px-3 py-1.5 text-xs font-medium text-[#18181B]"
              >
                <Volume2 className="h-3.5 w-3.5" />
                Ouvir frase
              </button>
              <button
                type="button"
                onClick={handleNext}
                className="rounded-xl bg-[#FF6A1A] px-4 py-2 text-xs font-semibold text-white hover:bg-[#EA580C]"
              >
                {index + 1 >= challenges.length ? 'Ver resultado' : 'Próximo'}
              </button>
            </div>
          </div>
        )}
      </div>
    </PageContainer>
  )
}

function VocabularyPairsGameView({
  languageCode,
  onSpeakText,
  onBack,
  onFinish,
}: {
  languageCode: string
  onSpeakText: (text: string) => void
  onBack: () => void
  onFinish: (score: number, maxScore: number) => void
}) {
  const items = useMemo(() => vocabularyPairs(languageCode), [languageCode])
  const shuffledMeanings = useMemo(
    () => [...items].sort((a, b) => a.meaning.localeCompare(b.meaning)),
    [items],
  )
  const [selectedTermId, setSelectedTermId] = useState<string | null>(null)
  const [matchedIds, setMatchedIds] = useState<string[]>([])
  const [missedIds, setMissedIds] = useState<string[]>([])
  const [wrongFlash, setWrongFlash] = useState(false)

  const handleMeaningClick = (meaningItemId: string) => {
    if (!selectedTermId || matchedIds.includes(meaningItemId)) return
    if (selectedTermId === meaningItemId) {
      const nextMatched = [...matchedIds, meaningItemId]
      setMatchedIds(nextMatched)
      setSelectedTermId(null)
      setWrongFlash(false)
      if (nextMatched.length === items.length) {
        const firstTryScore = items.filter((it) => !missedIds.includes(it.id)).length
        onFinish(firstTryScore, items.length)
      }
    } else {
      if (!missedIds.includes(selectedTermId)) {
        setMissedIds((prev) => [...prev, selectedTermId])
      }
      setWrongFlash(true)
      window.setTimeout(() => setWrongFlash(false), 600)
    }
  }

  return (
    <PageContainer>
      <div className="flex items-center justify-between mb-4">
        <button
          type="button"
          onClick={onBack}
          className="flex items-center gap-1.5 text-sm font-medium text-[#52525B] hover:text-[#18181B]"
        >
          <ArrowLeft className="h-4 w-4" />
          Voltar
        </button>
        <span className="font-mono text-xs text-[#78716C] tabular-nums">
          {matchedIds.length} / {items.length}
        </span>
      </div>

      <div className="rounded-2xl border border-[#E7DFD1] bg-[#FFFFFF] p-6 space-y-5">
        <div>
          <h2 className="font-display text-xl font-bold text-[#18181B]">Vocabulary Pairs</h2>
          <p className="text-xs text-[#52525B] mt-1">
            Toque em uma expressão à esquerda e combine com o significado à direita.
          </p>
        </div>

        <div className="grid grid-cols-1 sm:grid-cols-2 gap-4">
          <div className="space-y-2">
            <div className="font-mono text-[10px] font-semibold text-[#78716C]">EXPRESSÃO</div>
            {items.map((item) => {
              const matched = matchedIds.includes(item.id)
              const active = selectedTermId === item.id
              return (
                <div key={item.id} className="flex gap-1.5">
                  <button
                    type="button"
                    disabled={matched}
                    onClick={() => setSelectedTermId(item.id)}
                    className={`flex-1 rounded-xl border px-3.5 py-2.5 text-left text-sm font-semibold transition-colors ${
                      matched
                        ? 'border-[#15803D]/30 bg-[#DCFCE7]/70 text-[#15803D]'
                        : active
                          ? wrongFlash
                            ? 'border-[#DC2626] bg-[#FEE2E2] text-[#DC2626]'
                            : 'border-[#FF6A1A] bg-[#FFEDE0] text-[#EA580C]'
                          : 'border-[#E7DFD1] bg-[#FFFFFF] text-[#18181B] hover:bg-[#F8F4EB]'
                    }`}
                  >
                    {item.term}
                  </button>
                  <button
                    type="button"
                    onClick={() => onSpeakText(item.term)}
                    aria-label="Ouvir"
                    className="flex h-10 w-10 items-center justify-center rounded-xl border border-[#E7DFD1] text-[#52525B] hover:bg-[#F8F4EB]"
                  >
                    <Volume2 className="h-4 w-4" />
                  </button>
                </div>
              )
            })}
          </div>

          <div className="space-y-2">
            <div className="font-mono text-[10px] font-semibold text-[#78716C]">SIGNIFICADO</div>
            {shuffledMeanings.map((item) => {
              const matched = matchedIds.includes(item.id)
              return (
                <button
                  key={`m-${item.id}`}
                  type="button"
                  disabled={matched}
                  onClick={() => handleMeaningClick(item.id)}
                  className={`w-full rounded-xl border px-3.5 py-2.5 text-left text-sm font-medium transition-colors ${
                    matched
                      ? 'border-[#15803D]/30 bg-[#DCFCE7]/70 text-[#15803D]'
                      : 'border-[#E7DFD1] bg-[#F8F4EB]/60 text-[#18181B] hover:border-[#D6CCBB]'
                  }`}
                >
                  {item.meaning}
                </button>
              )
            })}
          </div>
        </div>
      </div>
    </PageContainer>
  )
}
