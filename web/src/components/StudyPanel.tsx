'use client'

import { useMemo, useState } from 'react'
import {
  CheckCircle2,
  ChevronRight,
  Lock,
  MapPin,
  Search,
  Target,
} from 'lucide-react'
import {
  SITUATION_CATEGORIES,
  STUDY_SITUATIONS,
  StudySituation,
} from '@/lib/situations'

interface StudyPanelProps {
  onStartSituation: (situation: StudySituation) => void
}

const PLAN_UNITS = [
  {
    id: 'unit-1',
    title: 'Primeiros passos',
    status: 'completed',
    progress: 100,
    lessons: ['Saudações', 'Apresentar-se', 'Pedidos simples'],
  },
  {
    id: 'unit-2',
    title: 'Rotina diária',
    status: 'active',
    progress: 60,
    lessons: ['Manhãs', 'Falar do seu dia', 'Horários'],
  },
  {
    id: 'unit-3',
    title: 'Viagens e encontros',
    status: 'locked',
    progress: 0,
    lessons: ['Perguntar o caminho', 'Hotel', 'Comprar bilhete'],
  },
]

export function StudyPanel({ onStartSituation }: StudyPanelProps) {
  const [query, setQuery] = useState('')
  const [category, setCategory] = useState('all')

  const filteredSituations = useMemo(
    () =>
      STUDY_SITUATIONS.filter((item) => {
        const matchesCategory = category === 'all' || item.category === category
        const search = query.trim().toLowerCase()
        const matchesQuery =
          search.length === 0 ||
          item.title.toLowerCase().includes(search) ||
          item.objective.toLowerCase().includes(search)
        return matchesCategory && matchesQuery
      }),
    [category, query]
  )

  return (
    <section className="space-y-5">
      <div className="rounded-2xl border border-[#EADFCE] bg-white p-5">
        <div className="flex items-center justify-between gap-3">
          <div>
            <p className="text-xs font-bold uppercase tracking-wide text-orange-700">Seu plano</p>
            <h2 className="mt-1 text-2xl font-black text-gray-900">Continue aprendendo</h2>
          </div>
          <span className="rounded-full bg-orange-100 px-3 py-1 text-xs font-bold text-orange-800">
            1 de 3 unidades
          </span>
        </div>

        <div className="mt-5 space-y-3">
          {PLAN_UNITS.map((unit) => {
            const locked = unit.status === 'locked'
            return (
              <article
                key={unit.id}
                className={`rounded-2xl border p-4 ${
                  locked
                    ? 'border-gray-200 bg-gray-50 opacity-70'
                    : 'border-[#EADFCE] bg-[#FFF8F1]'
                }`}
              >
                <div className="flex items-center gap-3">
                  <span
                    className={`flex h-11 w-11 items-center justify-center rounded-xl ${
                      unit.status === 'completed'
                        ? 'bg-green-100 text-green-700'
                        : locked
                          ? 'bg-gray-200 text-gray-500'
                          : 'bg-orange-500 text-white'
                    }`}
                  >
                    {unit.status === 'completed' ? (
                      <CheckCircle2 className="h-5 w-5" />
                    ) : locked ? (
                      <Lock className="h-5 w-5" />
                    ) : (
                      <Target className="h-5 w-5" />
                    )}
                  </span>
                  <div className="min-w-0 flex-1">
                    <h3 className="font-bold text-gray-900">{unit.title}</h3>
                    <p className="text-xs text-gray-500">
                      {unit.lessons.join(' · ')}
                    </p>
                  </div>
                  <span className="text-sm font-bold text-orange-700">{unit.progress}%</span>
                </div>
                <div className="mt-3 h-2 overflow-hidden rounded-full bg-orange-100">
                  <div
                    className="h-full bg-orange-500"
                    style={{ width: `${unit.progress}%` }}
                  />
                </div>
              </article>
            )
          })}
        </div>
      </div>

      <div className="rounded-2xl border border-[#EADFCE] bg-white p-5">
        <div>
          <p className="text-xs font-bold uppercase tracking-wide text-orange-700">
            Situações reais
          </p>
          <h2 className="mt-1 text-xl font-black text-gray-900">
            Pratique uma conversa completa
          </h2>
        </div>

        <div className="mt-4 flex flex-col gap-2 sm:flex-row">
          <label className="flex flex-1 items-center gap-2 rounded-xl border border-[#EADFCE] bg-[#FFF8F1] px-3">
            <Search className="h-4 w-4 text-gray-400" />
            <input
              value={query}
              onChange={(event) => setQuery(event.target.value)}
              placeholder="Buscar situações..."
              className="h-11 flex-1 bg-transparent text-sm outline-none"
            />
          </label>
          <select
            value={category}
            onChange={(event) => setCategory(event.target.value)}
            aria-label="Categoria da situação"
            className="h-11 rounded-xl border border-[#EADFCE] bg-[#FFF8F1] px-3 text-sm"
          >
            {SITUATION_CATEGORIES.map(([value, label]) => (
              <option key={value} value={value}>
                {label}
              </option>
            ))}
          </select>
        </div>

        <div className="mt-4 grid gap-3 sm:grid-cols-2">
          {filteredSituations.map((situation) => (
            <article
              key={situation.id}
              className="rounded-2xl border border-[#EADFCE] bg-[#FFF8F1] p-4"
            >
              <div className="flex items-start gap-3">
                <span className="flex h-10 w-10 shrink-0 items-center justify-center rounded-xl bg-orange-100 text-orange-700">
                  <MapPin className="h-5 w-5" />
                </span>
                <div>
                  <p className="text-[10px] font-bold uppercase text-orange-700">
                    {SITUATION_CATEGORIES.find(([value]) => value === situation.category)?.[1]}
                  </p>
                  <h3 className="font-bold text-gray-900">{situation.title}</h3>
                  <p className="mt-1 text-xs leading-relaxed text-gray-600">
                    {situation.objective}
                  </p>
                </div>
              </div>
              <button
                type="button"
                onClick={() => onStartSituation(situation)}
                className="mt-4 inline-flex w-full items-center justify-center gap-2 rounded-xl bg-orange-500 px-4 py-2.5 text-sm font-bold text-white"
              >
                Iniciar conversa
                <ChevronRight className="h-4 w-4" />
              </button>
            </article>
          ))}
        </div>
      </div>
    </section>
  )
}
