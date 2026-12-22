import { useState } from 'react'
import { ArrowRight, Check } from 'lucide-react'
import {
  ALL_TARGET_LANGUAGES,
  CEFR_LEVELS,
  DEFAULT_TARGET_CODE,
  NATIVE_LANGUAGE_OPTIONS,
  ROAST_INTENSITIES,
  type CefrLevel,
  type RoastIntensity,
} from '../data/models'

export function OnboardingScreen({
  onComplete,
}: {
  onComplete: (
    targetCode: string,
    level: CefrLevel,
    intensity: RoastIntensity,
    nativeCode: string,
  ) => void
}) {
  const [targetCode, setTargetCode] = useState(DEFAULT_TARGET_CODE)
  const [nativeCode, setNativeCode] = useState('en')
  const [level, setLevel] = useState<CefrLevel>('A1')
  const [intensity, setIntensity] = useState<RoastIntensity>('SPICY')

  return (
    <div className="min-h-screen bg-[#F8F4EB] flex flex-col justify-center py-8 px-4 sm:px-6">
      <div className="mx-auto w-full max-w-2xl">
        <div className="flex flex-col items-center text-center mb-8">
          <img
            src="/images/img_chispa_mascot.jpg"
            alt="Chispa mascot tutor"
            referrerPolicy="no-referrer"
            className="h-28 w-28 rounded-full object-cover mascot-blend mb-3"
          />
          <h1 className="font-display text-3xl sm:text-4xl font-bold tracking-tight text-[#18181B]">
            Meet Chispa
          </h1>
          <p className="mt-2 max-w-md text-sm sm:text-base text-[#52525B] leading-relaxed">
            Your cheeky spark tutor. Speak freely, get corrected first, roasted gently, and challenged next.
          </p>
        </div>

        <div className="rounded-2xl border border-[#E7DFD1] bg-[#FFFFFF] p-5 sm:p-7 space-y-6">
          {/* Target Language */}
          <div>
            <label
              htmlFor="onboarding-target"
              className="block font-mono text-[11px] font-medium uppercase tracking-wider text-[#78716C] mb-2"
            >
              Language to speak
            </label>
            <select
              id="onboarding-target"
              value={targetCode}
              onChange={(e) => setTargetCode(e.target.value)}
              className="w-full rounded-xl border border-[#D6CCBB] bg-[#F8F4EB]/50 px-3.5 py-2.5 text-sm font-medium text-[#18181B] focus:border-[#FF6A1A] focus:outline-none"
            >
              {ALL_TARGET_LANGUAGES.map((lang) => (
                <option key={lang.code} value={lang.code}>
                  {lang.flagEmoji} {lang.name} ({lang.nameEn})
                </option>
              ))}
            </select>
          </div>

          {/* Native Language */}
          <div>
            <label
              htmlFor="onboarding-native"
              className="block font-mono text-[11px] font-medium uppercase tracking-wider text-[#78716C] mb-2"
            >
              Explanations & translations in
            </label>
            <select
              id="onboarding-native"
              value={nativeCode}
              onChange={(e) => setNativeCode(e.target.value)}
              className="w-full rounded-xl border border-[#D6CCBB] bg-[#F8F4EB]/50 px-3.5 py-2.5 text-sm font-medium text-[#18181B] focus:border-[#FF6A1A] focus:outline-none"
            >
              {NATIVE_LANGUAGE_OPTIONS.map(([code, label]) => (
                <option key={code} value={code}>
                  {label}
                </option>
              ))}
            </select>
          </div>

          {/* Starting CEFR Level */}
          <div>
            <span className="block font-mono text-[11px] font-medium uppercase tracking-wider text-[#78716C] mb-2">
              Starting level
            </span>
            <div className="grid grid-cols-3 sm:grid-cols-6 gap-2">
              {CEFR_LEVELS.map((item) => {
                const selected = item.code === level
                return (
                  <button
                    key={item.code}
                    type="button"
                    onClick={() => setLevel(item.code)}
                    className={`rounded-xl border px-3 py-2.5 text-center transition-colors ${
                      selected
                        ? 'border-[#FF6A1A] bg-[#FFEDE0] text-[#EA580C]'
                        : 'border-[#E7DFD1] bg-[#FFFFFF] text-[#18181B] hover:bg-[#F8F4EB]'
                    }`}
                  >
                    <div className="font-display text-sm font-bold">{item.code}</div>
                    <div className="text-[11px] text-[#78716C] truncate">{item.label}</div>
                  </button>
                )
              })}
            </div>
          </div>

          {/* Roast Intensity */}
          <div>
            <span className="block font-mono text-[11px] font-medium uppercase tracking-wider text-[#78716C] mb-2">
              Roast intensity
            </span>
            <div className="grid grid-cols-1 sm:grid-cols-3 gap-2.5">
              {ROAST_INTENSITIES.map((item) => {
                const selected = item.id === intensity
                return (
                  <button
                    key={item.id}
                    type="button"
                    onClick={() => setIntensity(item.id)}
                    className={`flex flex-col items-start rounded-xl border p-3.5 text-left transition-colors ${
                      selected
                        ? 'border-[#FF6A1A] bg-[#FFEDE0]/70'
                        : 'border-[#E7DFD1] bg-[#FFFFFF] hover:bg-[#F8F4EB]'
                    }`}
                  >
                    <div className="flex w-full items-center justify-between">
                      <span className="text-sm font-semibold text-[#18181B]">
                        {item.emoji} {item.title}
                      </span>
                      {selected && <Check className="h-4 w-4 text-[#EA580C]" />}
                    </div>
                    <span className="mt-1 text-xs text-[#52525B]">{item.subtitle}</span>
                  </button>
                )
              })}
            </div>
          </div>

          <button
            type="button"
            onClick={() => onComplete(targetCode, level, intensity, nativeCode)}
            className="w-full flex items-center justify-center gap-2 rounded-xl bg-[#FF6A1A] px-5 py-3.5 text-sm font-semibold text-white hover:bg-[#EA580C] transition-colors"
          >
            Start Speaking
            <ArrowRight className="h-4 w-4" />
          </button>
        </div>
      </div>
    </div>
  )
}
