'use client'

import Image from 'next/image'
import { Flame, MessageCircle, Mic, User } from 'lucide-react'

interface HomePanelProps {
  languageName: string
  level: string
  xp: number
  streak: number
  onStartTalking: () => void
  onOpenProfile: () => void
}

export function HomePanel({
  languageName,
  level,
  xp,
  streak,
  onStartTalking,
  onOpenProfile,
}: HomePanelProps) {
  return (
    <section className="relative overflow-hidden rounded-[2rem] border border-[#EADFCE] bg-[#FFF8F1] px-5 py-7 shadow-sm">
      <div className="absolute -right-16 -top-16 h-48 w-48 rounded-full bg-orange-200/40 blur-2xl" />
      <div className="absolute -bottom-20 -left-16 h-52 w-52 rounded-full bg-amber-100/70 blur-2xl" />

      <div className="relative mx-auto max-w-xl text-center">
        <div className="mb-3 inline-flex items-center gap-2 rounded-full border border-orange-200 bg-white/90 px-3 py-1 text-xs font-bold text-orange-700">
          <Flame className="h-4 w-4" />
          {level} · {xp} XP · {streak} dias
        </div>

        <div className="mx-auto h-[270px] w-[270px] sm:h-[320px] sm:w-[320px]">
          <Image
            src="/assets/chispa/mascot-full.jpg"
            alt="Mascote Chispa"
            width={640}
            height={640}
            priority
            className="h-full w-full object-contain"
          />
        </div>

        <h2 className="mt-2 text-3xl font-black tracking-tight text-gray-900">
          Olá! Estou pronto.
        </h2>
        <p className="mx-auto mt-2 max-w-md text-sm leading-relaxed text-gray-600">
          Vamos praticar {languageName} com uma conversa rápida, correção e um desafio
          personalizado.
        </p>

        <div className="mt-6 flex flex-col items-stretch justify-center gap-3 sm:flex-row">
          <button
            type="button"
            onClick={onStartTalking}
            className="inline-flex min-h-14 items-center justify-center gap-2 rounded-2xl bg-orange-500 px-6 text-base font-bold text-white shadow-[0_8px_24px_rgba(249,115,22,0.28)]"
          >
            <Mic className="h-5 w-5" />
            Começar a falar
          </button>
          <button
            type="button"
            onClick={onOpenProfile}
            className="inline-flex min-h-14 items-center justify-center gap-2 rounded-2xl border border-[#EADFCE] bg-white px-6 text-base font-bold text-gray-800"
          >
            <User className="h-5 w-5" />
            Meu perfil
          </button>
        </div>

        <div className="mt-5 inline-flex items-center gap-2 rounded-xl bg-white/80 px-4 py-2 text-xs font-semibold text-gray-600">
          <MessageCircle className="h-4 w-4 text-orange-600" />
          Você também pode digitar ou usar o modo conversa contínua.
        </div>
      </div>
    </section>
  )
}
