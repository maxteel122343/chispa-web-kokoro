import { useState, type ReactNode } from 'react'
import { Check, Info, X } from 'lucide-react'
import {
  ALL_TARGET_LANGUAGES,
  getTargetLanguage,
  type RoastIntensity,
  type VoicePhase,
} from '../data/models'

export function ChispaMascotAura({
  phase,
  size = 200,
  audioLevel = 0,
}: {
  phase: VoicePhase
  size?: number
  audioLevel?: number
}) {
  const [imgFailed, setImgFailed] = useState(false)
  const clampedLevel = Math.min(1, Math.max(0, audioLevel))
  const dynamicScale = phase === 'LISTENING' ? 1 + clampedLevel * 0.28 : 1
  const ringScale = phase === 'LISTENING' ? 1 + clampedLevel * 0.16 : 1

  const auraClass =
    phase === 'SPEAKING'
      ? 'animate-aura-speak bg-[#EA580C]/20'
      : phase === 'LISTENING'
        ? 'bg-[#FF6A1A]/25'
        : phase === 'THINKING'
          ? 'animate-aura-think bg-[#F59E0B]/22'
          : 'animate-aura-idle bg-[#FF6A1A]/12'

  return (
    <div
      className="relative flex items-center justify-center select-none"
      style={{ width: size, height: size }}
    >
      <div
        className={`absolute inset-2 rounded-full transition-transform duration-100 ease-out ${auraClass}`}
        style={
          phase === 'LISTENING'
            ? { transform: `scale(${dynamicScale.toFixed(3)})` }
            : undefined
        }
        aria-hidden="true"
      />
      {phase !== 'IDLE' && (
        <div
          className="absolute inset-6 rounded-full border border-[#FF6A1A]/35 transition-transform duration-100 ease-out"
          style={
            phase === 'LISTENING'
              ? { transform: `scale(${ringScale.toFixed(3)})` }
              : undefined
          }
          aria-hidden="true"
        />
      )}
      {imgFailed ? (
        <div className="relative z-10 flex h-36 w-36 items-center justify-center rounded-full bg-[#FFEDE0] text-5xl font-display font-bold text-[#EA580C]">
          C
        </div>
      ) : (
        <img
          src="/images/img_chispa_mascot.jpg"
          alt="Chispa mascot tutor"
          referrerPolicy="no-referrer"
          onError={() => setImgFailed(true)}
          className="relative z-10 h-[76%] w-[76%] rounded-full object-cover mascot-blend"
        />
      )}
    </div>
  )
}

export function LanguagePickerModal({
  open,
  activeCode,
  existingCodes,
  onSelect,
  onClose,
}: {
  open: boolean
  activeCode: string
  existingCodes: string[]
  onSelect: (code: string) => void
  onClose: () => void
}) {
  if (!open) return null

  return (
    <div
      className="fixed inset-0 z-50 flex items-center justify-center bg-black/40 p-4"
      role="dialog"
      aria-modal="true"
      aria-label="Choose target language"
      onClick={onClose}
    >
      <div
        className="flex max-h-[82vh] w-full max-w-lg flex-col rounded-2xl border border-[#E7DFD1] bg-[#FFFFFF] shadow-xl"
        onClick={(e) => e.stopPropagation()}
      >
        <div className="flex items-center justify-between border-b border-[#E7DFD1] px-5 py-4">
          <div>
            <h2 className="font-display text-lg font-semibold text-[#18181B]">
              Target Languages
            </h2>
            <p className="text-xs text-[#78716C]">
              Each language keeps isolated progress, plan, and flashcards.
            </p>
          </div>
          <button
            type="button"
            onClick={onClose}
            aria-label="Close"
            className="flex h-9 w-9 items-center justify-center rounded-full text-[#52525B] hover:bg-[#F0EAE0] transition-colors"
          >
            <X className="h-5 w-5" />
          </button>
        </div>

        <div className="overflow-y-auto p-3 grid grid-cols-1 sm:grid-cols-2 gap-1.5">
          {ALL_TARGET_LANGUAGES.map((lang) => {
            const isActive = lang.code === activeCode
            const isStarted = existingCodes.includes(lang.code)
            return (
              <button
                key={lang.code}
                type="button"
                onClick={() => {
                  onSelect(lang.code)
                  onClose()
                }}
                className={`flex items-center justify-between gap-2 rounded-xl border px-3.5 py-2.5 text-left transition-colors ${
                  isActive
                    ? 'border-[#FF6A1A] bg-[#FFEDE0]/60 text-[#18181B]'
                    : 'border-transparent hover:bg-[#F8F4EB] text-[#18181B]'
                }`}
              >
                <div className="flex items-center gap-2.5 min-w-0">
                  <span className="text-xl shrink-0" aria-hidden="true">
                    {lang.flagEmoji}
                  </span>
                  <div className="min-w-0">
                    <div className="truncate text-sm font-semibold">{lang.name}</div>
                    <div className="truncate text-xs text-[#78716C]">
                      {lang.nameEn}
                      {isStarted && !isActive ? ' · Started' : ''}
                    </div>
                  </div>
                </div>
                {isActive && <Check className="h-4 w-4 shrink-0 text-[#EA580C]" />}
              </button>
            )
          })}
        </div>
      </div>
    </div>
  )
}

export function SampleNoticeBanner({ text }: { text?: string }) {
  return (
    <div className="flex items-start gap-2.5 rounded-xl border border-[#F59E0B]/35 bg-[#FEF3C7]/70 px-3.5 py-2.5 text-xs text-[#78350F]">
      <Info className="h-4 w-4 shrink-0 mt-0.5 text-[#D97706]" />
      <span>
        {text ??
          'Modo offline com respostas de exemplo — configure QWEN_API_KEY para ativar a IA real.'}
      </span>
    </div>
  )
}

export function RoastLabel({ intensity }: { intensity: RoastIntensity }) {
  const map: Record<RoastIntensity, string> = {
    PLAYFUL: '✨ Playful',
    SPICY: '🌶️ Spicy',
    SURGICAL: '🔥 Surgical',
  }
  return <span>{map[intensity]}</span>
}

export function PageContainer({
  children,
  wide = false,
}: {
  children: ReactNode
  wide?: boolean
}) {
  return (
    <div
      className={`mx-auto w-full px-4 sm:px-6 lg:px-8 py-5 sm:py-6 ${
        wide ? 'max-w-5xl' : 'max-w-3xl'
      }`}
    >
      {children}
    </div>
  )
}

export function LanguageFlagButton({
  code,
  onClick,
}: {
  code: string
  onClick: () => void
}) {
  const lang = getTargetLanguage(code)
  return (
    <button
      type="button"
      onClick={onClick}
      className="flex items-center gap-2 rounded-xl border border-[#E7DFD1] bg-[#FFFFFF] px-3 py-2 text-sm font-medium text-[#18181B] hover:border-[#D6CCBB] hover:bg-[#F0EAE0]/40 transition-colors whitespace-nowrap shrink-0"
      title="Switch or add language"
    >
      <span aria-hidden="true">{lang.flagEmoji}</span>
      <span className="max-w-[120px] truncate">{lang.name}</span>
    </button>
  )
}
