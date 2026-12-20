'use client'

import Image from 'next/image'
import {
  Brain,
  ChevronRight,
  Flame,
  Globe2,
  GraduationCap,
  Star,
} from 'lucide-react'

interface ProfileSummaryProps {
  email?: string
  languageName: string
  languageFlag: string
  level: string
  xp: number
  streak: number
  completedActivities: number
  onOpenStudy: () => void
  onOpenProgress: () => void
  onOpenMemories: () => void
}

export function ProfileSummary({
  email,
  languageName,
  languageFlag,
  level,
  xp,
  streak,
  completedActivities,
  onOpenStudy,
  onOpenProgress,
  onOpenMemories,
}: ProfileSummaryProps) {
  return (
    <div className="space-y-4">
      <div className="relative overflow-hidden rounded-3xl bg-gradient-to-br from-orange-50 to-amber-100 p-5">
        <div className="absolute -right-10 -top-12 h-36 w-36 rounded-full bg-orange-300/30 blur-2xl" />
        <div className="relative flex items-center gap-4">
          <div className="h-24 w-24 shrink-0 overflow-hidden rounded-full border-4 border-white bg-white shadow-md">
            <Image
              src="/assets/chispa/mascot-full.jpg"
              alt="Mascote Chispa"
              width={240}
              height={240}
              className="h-full w-full object-cover"
            />
          </div>
          <div className="min-w-0">
            <p className="text-xs font-bold uppercase tracking-wide text-orange-700">
              Perfil Chispa
            </p>
            <h2 className="mt-1 truncate text-2xl font-black text-gray-900">
              {email ?? 'Aprendiz Chispa'}
            </h2>
            <p className="mt-1 inline-flex items-center gap-1 text-sm font-semibold text-gray-700">
              <Globe2 className="h-4 w-4 text-orange-600" />
              {languageFlag} {languageName} · {level}
            </p>
          </div>
        </div>
      </div>

      <div className="grid grid-cols-3 gap-2">
        <div className="rounded-2xl border border-[#EADFCE] bg-[#FFF8F1] p-3 text-center">
          <Star className="mx-auto h-5 w-5 text-orange-600" />
          <p className="mt-1 text-xl font-black text-gray-900">{xp}</p>
          <p className="text-[10px] font-semibold text-gray-500">XP total</p>
        </div>
        <div className="rounded-2xl border border-[#EADFCE] bg-[#FFF8F1] p-3 text-center">
          <Flame className="mx-auto h-5 w-5 text-orange-600" />
          <p className="mt-1 text-xl font-black text-gray-900">{streak}</p>
          <p className="text-[10px] font-semibold text-gray-500">dias seguidos</p>
        </div>
        <div className="rounded-2xl border border-[#EADFCE] bg-[#FFF8F1] p-3 text-center">
          <GraduationCap className="mx-auto h-5 w-5 text-orange-600" />
          <p className="mt-1 text-xl font-black text-gray-900">{completedActivities}</p>
          <p className="text-[10px] font-semibold text-gray-500">atividades</p>
        </div>
      </div>

      <div className="space-y-2">
        <button
          type="button"
          onClick={onOpenStudy}
          className="flex w-full items-center justify-between rounded-2xl border border-[#EADFCE] bg-white px-4 py-3 text-left"
        >
          <span className="inline-flex items-center gap-3">
            <span className="flex h-9 w-9 items-center justify-center rounded-xl bg-orange-100 text-orange-700">
              <GraduationCap className="h-5 w-5" />
            </span>
            <span>
              <span className="block text-sm font-bold text-gray-900">Seu plano</span>
              <span className="block text-xs text-gray-500">Unidades e situações</span>
            </span>
          </span>
          <ChevronRight className="h-5 w-5 text-gray-400" />
        </button>

        <button
          type="button"
          onClick={onOpenProgress}
          className="flex w-full items-center justify-between rounded-2xl border border-[#EADFCE] bg-white px-4 py-3 text-left"
        >
          <span className="inline-flex items-center gap-3">
            <span className="flex h-9 w-9 items-center justify-center rounded-xl bg-orange-100 text-orange-700">
              <Star className="h-5 w-5" />
            </span>
            <span>
              <span className="block text-sm font-bold text-gray-900">Progresso</span>
              <span className="block text-xs text-gray-500">XP, skills e histórico</span>
            </span>
          </span>
          <ChevronRight className="h-5 w-5 text-gray-400" />
        </button>

        <button
          type="button"
          onClick={onOpenMemories}
          className="flex w-full items-center justify-between rounded-2xl border border-[#EADFCE] bg-white px-4 py-3 text-left"
        >
          <span className="inline-flex items-center gap-3">
            <span className="flex h-9 w-9 items-center justify-center rounded-xl bg-orange-100 text-orange-700">
              <Brain className="h-5 w-5" />
            </span>
            <span>
              <span className="block text-sm font-bold text-gray-900">Memórias</span>
              <span className="block text-xs text-gray-500">Preferências do tutor</span>
            </span>
          </span>
          <ChevronRight className="h-5 w-5 text-gray-400" />
        </button>
      </div>
    </div>
  )
}
