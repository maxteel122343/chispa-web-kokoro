'use client'

import React, { useMemo, useState } from 'react'
import { ArrowLeft, CheckCircle2, Flame, Gamepad2, Puzzle, Search, Volume2 } from 'lucide-react'
import {
  calculateGameXp,
  DAILY_GAME_XP_CAP,
  getDetectiveChallenges,
  getSentenceOrderChallenges,
  getVocabularyPairs,
} from '@/lib/practiceCatalog'
import type { CefrLevel, GameMode, GameType, RemoteGameSession } from '@/lib/types'

interface GamesPanelProps {
  targetLang: string
  cefrLevel: CefrLevel
  sessions: RemoteGameSession[]
  onComplete: (gameType: GameType, mode: GameMode, score: number, maxScore: number) => void
  onSpeak: (text: string) => void
}

export function GamesPanel({
  targetLang,
  cefrLevel,
  sessions,
  onComplete,
  onSpeak,
}: GamesPanelProps) {
  const [activeGame, setActiveGame] = useState<GameType | null>(null)
  const [mode, setMode] = useState<GameMode>('free')
  const todayUtc = new Date().toISOString().slice(0, 10)
  const earnedToday = useMemo(
    () =>
      sessions
        .filter((s) => s.study_language_code === targetLang && s.utc_date === todayUtc)
        .reduce((sum, s) => sum + s.xp_awarded, 0),
    [sessions, targetLang, todayUtc]
  )

  if (activeGame === 'detective') {
    return (
      <DetectiveGame
        targetLang={targetLang}
        cefrLevel={cefrLevel}
        earnedToday={earnedToday}
        onSpeak={onSpeak}
        onFinish={(score, max) => onComplete('detective', mode, score, max)}
        onClose={() => setActiveGame(null)}
      />
    )
  }

  if (activeGame === 'sentence_order') {
    return (
      <SentenceOrderGame
        targetLang={targetLang}
        earnedToday={earnedToday}
        onSpeak={onSpeak}
        onFinish={(score, max) => onComplete('sentence_order', mode, score, max)}
        onClose={() => setActiveGame(null)}
      />
    )
  }

  if (activeGame === 'vocabulary_pairs') {
    return (
      <PairsGame
        targetLang={targetLang}
        earnedToday={earnedToday}
        onSpeak={onSpeak}
        onFinish={(score, max) => onComplete('vocabulary_pairs', mode, score, max)}
        onClose={() => setActiveGame(null)}
      />
    )
  }

  const pct = Math.min(100, Math.round((earnedToday / DAILY_GAME_XP_CAP) * 100))

  return (
    <section className="space-y-4">
      <div className="rounded-2xl border border-[#EADFCE] bg-white p-5">
        <div className="flex flex-wrap items-center justify-between gap-2">
          <div>
            <h2 className="text-lg font-bold text-gray-900">Jogos de Prática</h2>
            <p className="text-xs text-gray-500">Funciona 100% offline e sincroniza via Supabase.</p>
          </div>
          <span className="inline-flex items-center gap-1 rounded-full bg-orange-100 px-3 py-1 text-xs font-bold text-orange-800">
            <Flame className="h-3.5 w-3.5" /> {earnedToday}/{DAILY_GAME_XP_CAP} XP hoje
          </span>
        </div>
        <div className="mt-3 h-2 w-full overflow-hidden rounded-full bg-orange-100">
          <div className="h-full bg-orange-500 transition-all" style={{ width: `${pct}%` }} />
        </div>
        <div className="mt-3 flex gap-2">
          {(
            [
              ['free', 'Livre'],
              ['review', 'Revisar'],
              ['prepare', 'Preparar'],
            ] as const
          ).map(([id, label]) => (
            <button
              key={id}
              onClick={() => setMode(id)}
              className={`flex-1 rounded-xl py-2 text-xs font-semibold transition ${
                mode === id ? 'bg-orange-500 text-white' : 'bg-[#FFF8F1] text-gray-700'
              }`}
            >
              {label}
            </button>
          ))}
        </div>
      </div>

      <div className="grid gap-3 sm:grid-cols-3">
        <GameCard
          title="Error Detective"
          desc="Encontre o trecho errado e escolha a correção."
          icon={Search}
          color="bg-blue-600"
          plays={sessions.filter((s) => s.game_type === 'detective').length}
          onPlay={() => setActiveGame('detective')}
        />
        <GameCard
          title="Sentence Order"
          desc="Monte frases naturais tocando nos fragmentos."
          icon={Gamepad2}
          color="bg-green-600"
          plays={sessions.filter((s) => s.game_type === 'sentence_order').length}
          onPlay={() => setActiveGame('sentence_order')}
        />
        <GameCard
          title="Vocabulary Pairs"
          desc="Conecte termos reais ao significado de primeira."
          icon={Puzzle}
          color="bg-purple-600"
          plays={sessions.filter((s) => s.game_type === 'vocabulary_pairs').length}
          onPlay={() => setActiveGame('vocabulary_pairs')}
        />
      </div>

      {sessions.length > 0 && (
        <div className="rounded-2xl border border-[#EADFCE] bg-white p-4">
          <h3 className="mb-2 text-sm font-bold text-gray-900">Histórico recente</h3>
          <ul className="space-y-2">
            {sessions.slice(0, 6).map((s, i) => (
              <li
                key={`${s.game_type}-${s.created_at_epoch_ms}-${i}`}
                className="flex items-center justify-between rounded-xl bg-[#FFF8F1] px-3 py-2 text-xs"
              >
                <span className="font-semibold text-gray-800">
                  {s.game_type.replace('_', ' ')} · {s.score}/{s.max_score}
                </span>
                <span className="font-bold text-orange-700">+{s.xp_awarded} XP</span>
              </li>
            ))}
          </ul>
        </div>
      )}
    </section>
  )
}

function GameCard({
  title,
  desc,
  icon: Icon,
  color,
  plays,
  onPlay,
}: {
  title: string
  desc: string
  icon: React.ComponentType<{ className?: string }>
  color: string
  plays: number
  onPlay: () => void
}) {
  return (
    <div className="flex flex-col justify-between rounded-2xl border border-[#EADFCE] bg-white p-4">
      <div>
        <div className={`mb-3 flex h-10 w-10 items-center justify-center rounded-full text-white ${color}`}>
          <Icon className="h-5 w-5" />
        </div>
        <h3 className="font-bold text-gray-900">{title}</h3>
        <p className="mt-1 text-xs text-gray-600">{desc}</p>
        <p className="mt-2 text-[11px] font-semibold text-orange-700">
          {plays === 0 ? 'Sem cronômetro' : `${plays} partidas`}
        </p>
      </div>
      <button
        onClick={onPlay}
        className="mt-4 w-full rounded-xl bg-orange-500 py-2 text-xs font-bold text-white hover:bg-orange-600"
      >
        Jogar
      </button>
    </div>
  )
}

function DetectiveGame({
  targetLang,
  cefrLevel,
  earnedToday,
  onSpeak,
  onFinish,
  onClose,
}: {
  targetLang: string
  cefrLevel: CefrLevel
  earnedToday: number
  onSpeak: (text: string) => void
  onFinish: (score: number, max: number) => void
  onClose: () => void
}) {
  const items = useMemo(() => getDetectiveChallenges(targetLang, cefrLevel), [targetLang, cefrLevel])
  const [idx, setIdx] = useState(0)
  const [frag, setFrag] = useState<number | null>(null)
  const [opt, setOpt] = useState<number | null>(null)
  const [score, setScore] = useState(0)
  const [done, setDone] = useState(false)

  if (done) {
    return (
      <DoneBox
        title="Error Detective"
        score={score}
        max={items.length}
        xp={calculateGameXp(score, earnedToday)}
        onClose={onClose}
      />
    )
  }

  const cur = items[idx]
  const corrected = cur.fragments.map((p, i) => (i === cur.errorIndex ? cur.options[cur.correctOptionIndex] : p)).join(' ')

  return (
    <div className="space-y-4 rounded-2xl border border-[#EADFCE] bg-white p-5">
      <div className="flex items-center justify-between">
        <button onClick={onClose} className="inline-flex items-center gap-1 text-xs font-semibold text-gray-600">
          <ArrowLeft className="h-4 w-4" /> Voltar
        </button>
        <span className="text-xs font-bold text-orange-700">
          {idx + 1}/{items.length}
        </span>
      </div>
      <p className="text-sm font-semibold text-gray-900">1. Toque no trecho errado:</p>
      <div className="flex flex-wrap gap-2">
        {cur.fragments.map((part, i) => (
          <button
            key={`${cur.id}-${i}`}
            disabled={frag !== null}
            onClick={() => setFrag(i)}
            className={`rounded-xl border px-3 py-2 text-sm font-medium ${
              frag === null
                ? 'border-[#EADFCE] bg-[#FFF8F1]'
                : i === cur.errorIndex
                  ? 'border-green-500 bg-green-50 text-green-800'
                  : frag === i
                    ? 'border-red-500 bg-red-50 text-red-700'
                    : 'border-[#EADFCE] bg-gray-50'
            }`}
          >
            {part}
          </button>
        ))}
      </div>
      {frag !== null && (
        <div className="space-y-2">
          <p className="text-xs font-semibold text-gray-700">2. Escolha a correção:</p>
          {cur.options.map((choice, oi) => (
            <button
              key={choice}
              disabled={opt !== null}
              onClick={() => {
                setOpt(oi)
                if (frag === cur.errorIndex && oi === cur.correctOptionIndex) setScore((s) => s + 1)
              }}
              className={`block w-full rounded-xl border px-4 py-2.5 text-left text-sm font-medium ${
                opt === null
                  ? 'border-[#EADFCE] bg-white hover:bg-orange-50'
                  : oi === cur.correctOptionIndex
                    ? 'border-green-500 bg-green-50'
                    : opt === oi
                      ? 'border-red-500 bg-red-50'
                      : 'border-[#EADFCE]'
              }`}
            >
              {choice}
            </button>
          ))}
        </div>
      )}
      {opt !== null && (
        <div className="space-y-2 rounded-xl bg-[#FFF8F1] p-3 text-sm">
          <p className="font-semibold text-gray-900">{corrected}</p>
          <p className="text-xs text-gray-600">{cur.explanation}</p>
          <div className="flex gap-2">
            <button onClick={() => onSpeak(corrected)} className="inline-flex items-center gap-1 rounded-xl border border-[#EADFCE] bg-white px-3 py-2 text-xs font-semibold">
              <Volume2 className="h-3.5 w-3.5" /> Ouvir
            </button>
            <button
              onClick={() => {
                if (idx < items.length - 1) {
                  setIdx((i) => i + 1)
                  setFrag(null)
                  setOpt(null)
                } else {
                  onFinish(score, items.length)
                  setDone(true)
                }
              }}
              className="flex-1 rounded-xl bg-orange-500 py-2 text-xs font-bold text-white"
            >
              {idx < items.length - 1 ? 'Próximo' : 'Finalizar'}
            </button>
          </div>
        </div>
      )}
    </div>
  )
}

function SentenceOrderGame({
  targetLang,
  earnedToday,
  onSpeak,
  onFinish,
  onClose,
}: {
  targetLang: string
  earnedToday: number
  onSpeak: (text: string) => void
  onFinish: (score: number, max: number) => void
  onClose: () => void
}) {
  const items = useMemo(() => getSentenceOrderChallenges(targetLang), [targetLang])
  const [idx, setIdx] = useState(0)
  const [chosen, setChosen] = useState<number[]>([])
  const [checked, setChecked] = useState(false)
  const [ok, setOk] = useState(false)
  const [score, setScore] = useState(0)
  const [done, setDone] = useState(false)

  if (done) {
    return (
      <DoneBox
        title="Sentence Order"
        score={score}
        max={items.length}
        xp={calculateGameXp(score, earnedToday)}
        onClose={onClose}
      />
    )
  }

  const cur = items[idx]
  const built = chosen.map((i) => cur.shuffledFragments[i]).join(' ')

  return (
    <div className="space-y-4 rounded-2xl border border-[#EADFCE] bg-white p-5">
      <div className="flex items-center justify-between">
        <button onClick={onClose} className="inline-flex items-center gap-1 text-xs font-semibold text-gray-600">
          <ArrowLeft className="h-4 w-4" /> Voltar
        </button>
        <span className="text-xs font-bold text-orange-700">{idx + 1}/{items.length}</span>
      </div>
      <div className="rounded-xl bg-blue-50 p-3 text-sm font-semibold text-blue-900">Pista: {cur.clue}</div>
      <div className="flex min-h-14 flex-wrap gap-2 rounded-xl border border-[#EADFCE] bg-[#FFF8F1] p-3">
        {chosen.map((fi, pos) => (
          <button
            key={`${fi}-${pos}`}
            disabled={checked}
            onClick={() => setChosen((prev) => prev.filter((_, p) => p !== pos))}
            className="rounded-lg bg-orange-100 px-3 py-1.5 text-sm font-semibold text-orange-800"
          >
            {cur.shuffledFragments[fi]}
          </button>
        ))}
      </div>
      <div className="flex flex-wrap gap-2">
        {cur.shuffledFragments.map((part, fi) => {
          const used = chosen.includes(fi)
          return (
            <button
              key={`${cur.id}-${fi}`}
              disabled={used || checked}
              onClick={() => setChosen((prev) => [...prev, fi])}
              className={`rounded-lg border px-3 py-2 text-sm font-medium ${
                used ? 'border-transparent bg-gray-100 text-gray-300' : 'border-[#EADFCE] bg-white'
              }`}
            >
              {part}
            </button>
          )
        })}
      </div>
      {!checked ? (
        <button
          disabled={chosen.length !== cur.shuffledFragments.length}
          onClick={() => {
            const norm = built.replace(/\s+/g, ' ').trim().toLowerCase()
            const matched = cur.acceptedSentences.some((s) => s.replace(/\s+/g, ' ').trim().toLowerCase() === norm)
            setOk(matched)
            if (matched) setScore((s) => s + 1)
            setChecked(true)
          }}
          className="w-full rounded-xl bg-orange-500 py-2.5 text-xs font-bold text-white disabled:opacity-50"
        >
          Conferir frase
        </button>
      ) : (
        <div className={`space-y-2 rounded-xl p-3 text-sm ${ok ? 'bg-green-50' : 'bg-red-50'}`}>
          <p className="font-semibold text-gray-900">{cur.canonicalSentence}</p>
          <p className="text-xs text-gray-600">{cur.explanation}</p>
          <div className="flex gap-2">
            <button onClick={() => onSpeak(cur.canonicalSentence)} className="inline-flex items-center gap-1 rounded-xl border bg-white px-3 py-2 text-xs font-semibold">
              <Volume2 className="h-3.5 w-3.5" /> Ouvir
            </button>
            <button
              onClick={() => {
                if (idx < items.length - 1) {
                  setIdx((i) => i + 1)
                  setChosen([])
                  setChecked(false)
                } else {
                  onFinish(score, items.length)
                  setDone(true)
                }
              }}
              className="flex-1 rounded-xl bg-orange-500 py-2 text-xs font-bold text-white"
            >
              {idx < items.length - 1 ? 'Próximo' : 'Finalizar'}
            </button>
          </div>
        </div>
      )}
    </div>
  )
}

function PairsGame({
  targetLang,
  earnedToday,
  onSpeak,
  onFinish,
  onClose,
}: {
  targetLang: string
  earnedToday: number
  onSpeak: (text: string) => void
  onFinish: (score: number, max: number) => void
  onClose: () => void
}) {
  const pairs = useMemo(() => getVocabularyPairs(targetLang), [targetLang])
  const meanings = useMemo(() => [...pairs].reverse(), [pairs])
  const [termId, setTermId] = useState<string | null>(null)
  const [meanId, setMeanId] = useState<string | null>(null)
  const [solved, setSolved] = useState<string[]>([])
  const [assisted, setAssisted] = useState<string[]>([])
  const [msg, setMsg] = useState<string | null>(null)
  const [done, setDone] = useState(false)

  if (done) {
    const firstTry = pairs.filter((p) => !assisted.includes(p.id)).length
    return (
      <div className="space-y-4">
        <DoneBox
          title="Vocabulary Pairs"
          score={firstTry}
          max={pairs.length}
          xp={calculateGameXp(firstTry, earnedToday)}
          onClose={onClose}
        />
        <div className="space-y-2 rounded-2xl border border-[#EADFCE] bg-white p-4">
          {pairs.map((p) => (
            <div key={p.id} className="flex items-center justify-between rounded-xl bg-[#FFF8F1] p-3 text-xs">
              <div>
                <p className="font-bold text-gray-900">{p.term} — {p.meaning}</p>
                <p className="text-gray-600">{p.exampleSentence}</p>
              </div>
              <button onClick={() => onSpeak(p.exampleSentence)} className="p-2 text-orange-700">
                <Volume2 className="h-4 w-4" />
              </button>
            </div>
          ))}
        </div>
      </div>
    )
  }

  return (
    <div className="space-y-4 rounded-2xl border border-[#EADFCE] bg-white p-5">
      <div className="flex items-center justify-between">
        <button onClick={onClose} className="inline-flex items-center gap-1 text-xs font-semibold text-gray-600">
          <ArrowLeft className="h-4 w-4" /> Voltar
        </button>
        <span className="text-xs font-bold text-orange-700">{solved.length}/{pairs.length}</span>
      </div>
      <div className="grid grid-cols-2 gap-3">
        <div className="space-y-2">
          {pairs.map((p) => {
            const isSolved = solved.includes(p.id)
            return (
              <button
                key={p.id}
                disabled={isSolved}
                onClick={() => setTermId(p.id)}
                className={`w-full rounded-xl border p-2.5 text-left text-xs font-semibold ${
                  isSolved ? 'border-green-400 bg-green-50 text-green-700' : termId === p.id ? 'border-orange-500 bg-orange-50' : 'border-[#EADFCE]'
                }`}
              >
                {p.term}
              </button>
            )
          })}
        </div>
        <div className="space-y-2">
          {meanings.map((p) => {
            const isSolved = solved.includes(p.id)
            return (
              <button
                key={p.id}
                disabled={isSolved}
                onClick={() => setMeanId(p.id)}
                className={`w-full rounded-xl border p-2.5 text-left text-xs ${
                  isSolved ? 'border-green-400 bg-green-50 text-green-700' : meanId === p.id ? 'border-orange-500 bg-orange-50' : 'border-[#EADFCE]'
                }`}
              >
                {p.meaning}
              </button>
            )
          })}
        </div>
      </div>
      {msg && <p className="text-xs font-semibold text-orange-700">{msg}</p>}
      <button
        disabled={!termId || !meanId}
        onClick={() => {
          if (!termId || !meanId) return
          if (termId === meanId) {
            const nextSolved = [...solved, termId]
            setSolved(nextSolved)
            const matched = pairs.find((p) => p.id === termId)
            if (matched) onSpeak(matched.term)
            setTermId(null)
            setMeanId(null)
            setMsg('Par certo!')
            if (nextSolved.length === pairs.length) {
              const firstTry = pairs.filter((p) => !assisted.includes(p.id)).length
              onFinish(firstTry, pairs.length)
              setDone(true)
            }
          } else {
            setAssisted((prev) => Array.from(new Set([...prev, termId, meanId])))
            setMsg('Ainda não — ambos perderam o bônus de 1ª tentativa.')
          }
        }}
        className="w-full rounded-xl bg-orange-500 py-2.5 text-xs font-bold text-white disabled:opacity-50"
      >
        Conferir par
      </button>
    </div>
  )
}

function DoneBox({
  title,
  score,
  max,
  xp,
  onClose,
}: {
  title: string
  score: number
  max: number
  xp: number
  onClose: () => void
}) {
  return (
    <div className="space-y-3 rounded-2xl border border-[#EADFCE] bg-white p-6 text-center">
      <CheckCircle2 className="mx-auto h-10 w-10 text-green-600" />
      <h3 className="text-lg font-bold text-gray-900">{title} concluído!</h3>
      <p className="text-sm text-gray-600">
        {score} de {max} acertos de primeira · <strong className="text-orange-700">+{xp} XP</strong>
      </p>
      <button onClick={onClose} className="rounded-xl bg-orange-500 px-5 py-2.5 text-xs font-bold text-white">
        Voltar aos jogos
      </button>
    </div>
  )
}
