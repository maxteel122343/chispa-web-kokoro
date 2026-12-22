import { useEffect, useState } from 'react'
import { ArrowLeft, Cloud, Plus, RefreshCw, Trash2 } from 'lucide-react'
import {
  MEMORY_CATEGORIES,
  NATIVE_LANGUAGE_OPTIONS,
  ROAST_INTENSITIES,
  getTargetLanguage,
  type AuthUiState,
  type KokoroVoice,
  type MemoryCategory,
  type RoastIntensity,
  type TtsVoiceMode,
  type TutorMemoryEntity,
  type UserLanguageEntity,
  type UserPreferences,
} from '../data/models'
import { formatKokoroVoiceDisplay, recommendedKokoroVoice } from '../data/kokoro'
import { LanguagePickerModal, PageContainer } from '../components/Common'

export function SettingsScreen({
  activeLanguage,
  userLanguages,
  preferences,
  kokoroVoices,
  isLoadingKokoroVoices,
  kokoroVoicesError,
  memories,
  authState,
  isSyncing,
  isLiveAiEnabled,
  onBack,
  onOpenAuth,
  onSyncNow,
  onSignOut,
  onSwitchOrAddLanguage,
  onSetNativeLanguage,
  onSetRoastIntensity,
  onSetAutoSpeak,
  onSetTtsVoiceMode,
  onSetKokoroVoiceId,
  onLoadKokoroVoices,
  onRetryLoadKokoroVoices,
  onAddMemory,
  onDeleteMemory,
}: {
  activeLanguage: UserLanguageEntity
  userLanguages: UserLanguageEntity[]
  preferences: UserPreferences
  kokoroVoices: KokoroVoice[]
  isLoadingKokoroVoices: boolean
  kokoroVoicesError: string | null
  memories: TutorMemoryEntity[]
  authState: AuthUiState
  isSyncing: boolean
  isLiveAiEnabled: boolean
  onBack: () => void
  onOpenAuth: () => void
  onSyncNow: () => void
  onSignOut: () => void
  onSwitchOrAddLanguage: (code: string) => void
  onSetNativeLanguage: (code: string) => void
  onSetRoastIntensity: (intensity: RoastIntensity) => void
  onSetAutoSpeak: (enabled: boolean) => void
  onSetTtsVoiceMode: (mode: TtsVoiceMode) => void
  onSetKokoroVoiceId: (languageCode: string, voiceId: string) => void
  onLoadKokoroVoices: () => void
  onRetryLoadKokoroVoices: () => void
  onAddMemory: (content: string, category: MemoryCategory) => void
  onDeleteMemory: (id: number) => void
}) {
  const [showLangPicker, setShowLangPicker] = useState(false)
  const [newMemory, setNewMemory] = useState('')
  const [newMemCat, setNewMemCat] = useState<MemoryCategory>('RECURRING_ERROR')

  const savedVoiceId =
    preferences.kokoroVoiceIds[activeLanguage.code] ||
    recommendedKokoroVoice(activeLanguage.code) ||
    ''

  useEffect(() => {
    if (preferences.ttsVoiceMode === 'KOKORO_FASTAPI') {
      onLoadKokoroVoices()
    }
  }, [preferences.ttsVoiceMode, onLoadKokoroVoices])

  const handleAddMemory = (e: React.FormEvent) => {
    e.preventDefault()
    if (!newMemory.trim()) return
    onAddMemory(newMemory, newMemCat)
    setNewMemory('')
  }

  return (
    <PageContainer>
      <button
        type="button"
        onClick={onBack}
        className="flex items-center gap-1.5 text-sm font-medium text-[#52525B] hover:text-[#18181B] mb-4"
      >
        <ArrowLeft className="h-4 w-4" />
        Back
      </button>

      <h1 className="font-display text-2xl font-bold text-[#18181B] mb-6">Settings</h1>

      <div className="space-y-5">
        {/* Account & Sync */}
        <section className="rounded-2xl border border-[#E7DFD1] bg-[#FFFFFF] p-5 space-y-3">
          <div className="font-mono text-[11px] font-semibold uppercase tracking-wider text-[#78716C]">
            Conta e sincronização (Supabase)
          </div>
          <div className="flex flex-wrap items-center justify-between gap-3">
            <div>
              <div className="text-sm font-semibold text-[#18181B]">
                {authState.kind === 'signed_in'
                  ? authState.user.email || 'Conta conectada'
                  : authState.kind === 'not_configured'
                    ? 'Modo local (Supabase não configurado)'
                    : 'Modo offline'}
              </div>
              <p className="text-xs text-[#78716C]">
                {isLiveAiEnabled ? 'AI tutor: live Qwen proxy' : 'AI tutor: sample replies offline'}
              </p>
            </div>
            <div className="flex items-center gap-2">
              {authState.kind === 'signed_in' ? (
                <>
                  <button
                    type="button"
                    disabled={isSyncing}
                    onClick={onSyncNow}
                    className="flex items-center gap-1.5 rounded-xl bg-[#FF6A1A] px-3.5 py-2 text-xs font-semibold text-white hover:bg-[#EA580C] disabled:opacity-50"
                  >
                    <RefreshCw className={`h-3.5 w-3.5 ${isSyncing ? 'animate-spin' : ''}`} />
                    Sincronizar
                  </button>
                  <button
                    type="button"
                    onClick={onSignOut}
                    className="rounded-xl border border-[#D6CCBB] px-3.5 py-2 text-xs font-medium text-[#18181B]"
                  >
                    Sair
                  </button>
                </>
              ) : (
                <button
                  type="button"
                  onClick={onOpenAuth}
                  className="flex items-center gap-1.5 rounded-xl border border-[#D6CCBB] px-3.5 py-2 text-xs font-semibold text-[#18181B] hover:bg-[#F8F4EB]"
                >
                  <Cloud className="h-3.5 w-3.5" />
                  Entrar ou criar conta
                </button>
              )}
            </div>
          </div>
        </section>

        {/* Languages (Isolated Progress) */}
        <section className="rounded-2xl border border-[#E7DFD1] bg-[#FFFFFF] p-5 space-y-3">
          <div className="flex items-center justify-between">
            <span className="font-mono text-[11px] font-semibold uppercase tracking-wider text-[#78716C]">
              My languages (isolated progress)
            </span>
            <button
              type="button"
              onClick={() => setShowLangPicker(true)}
              className="flex items-center gap-1 rounded-lg text-xs font-semibold text-[#EA580C] hover:underline"
            >
              <Plus className="h-3.5 w-3.5" />
              Add or switch
            </button>
          </div>
          <div className="grid grid-cols-1 sm:grid-cols-2 gap-2">
            {userLanguages.map((ul) => {
              const meta = getTargetLanguage(ul.code)
              const active = ul.code === activeLanguage.code
              return (
                <button
                  key={ul.code}
                  type="button"
                  onClick={() => onSwitchOrAddLanguage(ul.code)}
                  className={`flex items-center justify-between rounded-xl border px-3.5 py-2.5 text-left transition-colors ${
                    active
                      ? 'border-[#FF6A1A] bg-[#FFEDE0]/60'
                      : 'border-[#E7DFD1] bg-[#F8F4EB]/40 hover:bg-[#F8F4EB]'
                  }`}
                >
                  <div className="flex items-center gap-2 min-w-0">
                    <span className="text-lg">{meta.flagEmoji}</span>
                    <div className="min-w-0">
                      <div className="truncate text-sm font-semibold text-[#18181B]">
                        {meta.name}
                      </div>
                      <div className="font-mono text-[10px] text-[#78716C] tabular-nums">
                        {ul.cefrLevel} · {ul.xpTotal} XP · {ul.streakDays}d
                      </div>
                    </div>
                  </div>
                  {active && (
                    <span className="font-mono text-[10px] font-semibold text-[#EA580C]">
                      ACTIVE
                    </span>
                  )}
                </button>
              )
            })}
          </div>
        </section>

        {/* Native Language & Roast Intensity */}
        <section className="rounded-2xl border border-[#E7DFD1] bg-[#FFFFFF] p-5 space-y-4">
          <div>
            <label
              htmlFor="settings-native"
              className="block font-mono text-[11px] font-semibold uppercase tracking-wider text-[#78716C] mb-1.5"
            >
              Native Language
            </label>
            <select
              id="settings-native"
              value={preferences.nativeLanguage}
              onChange={(e) => onSetNativeLanguage(e.target.value)}
              className="w-full rounded-xl border border-[#D6CCBB] bg-[#F8F4EB]/50 px-3.5 py-2.5 text-sm font-medium text-[#18181B]"
            >
              {NATIVE_LANGUAGE_OPTIONS.map(([code, label]) => (
                <option key={code} value={code}>
                  {label}
                </option>
              ))}
            </select>
          </div>

          <div>
            <span className="block font-mono text-[11px] font-semibold uppercase tracking-wider text-[#78716C] mb-2">
              Roast Intensity
            </span>
            <div className="grid grid-cols-3 gap-2">
              {ROAST_INTENSITIES.map((r) => {
                const selected = preferences.roastIntensity === r.id
                return (
                  <button
                    key={r.id}
                    type="button"
                    onClick={() => onSetRoastIntensity(r.id)}
                    className={`rounded-xl border px-3 py-2.5 text-xs font-semibold transition-colors ${
                      selected
                        ? 'border-[#FF6A1A] bg-[#FFEDE0] text-[#EA580C]'
                        : 'border-[#E7DFD1] text-[#18181B] hover:bg-[#F8F4EB]'
                    }`}
                  >
                    {r.emoji} {r.title}
                  </button>
                )
              })}
            </div>
          </div>
        </section>

        {/* Voice & TTS */}
        <section className="rounded-2xl border border-[#E7DFD1] bg-[#FFFFFF] p-5 space-y-4">
          <div className="flex items-center justify-between gap-3">
            <div>
              <div className="text-sm font-semibold text-[#18181B]">Auto-speak replies</div>
              <p className="text-xs text-[#78716C]">
                Read Correction + Roast + Challenge aloud
              </p>
            </div>
            <button
              type="button"
              role="switch"
              aria-checked={preferences.autoSpeakEnabled}
              onClick={() => onSetAutoSpeak(!preferences.autoSpeakEnabled)}
              className={`relative inline-flex h-6 w-11 items-center rounded-full transition-colors ${
                preferences.autoSpeakEnabled ? 'bg-[#FF6A1A]' : 'bg-[#D6CCBB]'
              }`}
            >
              <span
                className={`inline-block h-4 w-4 transform rounded-full bg-white transition-transform ${
                  preferences.autoSpeakEnabled ? 'translate-x-6' : 'translate-x-1'
                }`}
              />
            </button>
          </div>

          <div className="border-t border-[#E7DFD1] pt-4 space-y-3">
            <span className="block font-mono text-[11px] font-semibold uppercase tracking-wider text-[#78716C]">
              Voice Engine
            </span>
            <div className="grid grid-cols-1 sm:grid-cols-2 gap-2">
              <button
                type="button"
                onClick={() => onSetTtsVoiceMode('KOKORO_FASTAPI')}
                className={`rounded-xl border px-4 py-2.5 text-left text-xs font-semibold ${
                  preferences.ttsVoiceMode === 'KOKORO_FASTAPI'
                    ? 'border-[#FF6A1A] bg-[#FFEDE0] text-[#EA580C]'
                    : 'border-[#E7DFD1] text-[#18181B]'
                }`}
              >
                Kokoro-FastAPI (Default)
              </button>
              <button
                type="button"
                onClick={() => onSetTtsVoiceMode('SYSTEM')}
                className={`rounded-xl border px-4 py-2.5 text-left text-xs font-semibold ${
                  preferences.ttsVoiceMode === 'SYSTEM'
                    ? 'border-[#FF6A1A] bg-[#FFEDE0] text-[#EA580C]'
                    : 'border-[#E7DFD1] text-[#18181B]'
                }`}
              >
                Voz do sistema (Offline)
              </button>
            </div>

            {preferences.ttsVoiceMode === 'KOKORO_FASTAPI' && (
              <div className="space-y-2">
                <label
                  htmlFor="kokoro-voice-select"
                  className="block text-xs font-medium text-[#52525B]"
                >
                  Escolher voz Kokoro para {getTargetLanguage(activeLanguage.code).name}
                </label>
                {isLoadingKokoroVoices ? (
                  <p className="text-xs text-[#78716C]">Carregando vozes Kokoro…</p>
                ) : kokoroVoicesError ? (
                  <div className="flex flex-wrap items-center justify-between gap-2 rounded-xl border border-[#DC2626]/25 bg-[#FEE2E2]/60 px-3 py-2 text-xs text-[#991B1B]">
                    <span>{kokoroVoicesError}</span>
                    <button
                      type="button"
                      onClick={onRetryLoadKokoroVoices}
                      className="font-semibold underline"
                    >
                      Tentar carregar novamente
                    </button>
                  </div>
                ) : (
                  <select
                    id="kokoro-voice-select"
                    value={savedVoiceId}
                    onChange={(e) => onSetKokoroVoiceId(activeLanguage.code, e.target.value)}
                    className="w-full rounded-xl border border-[#D6CCBB] bg-[#F8F4EB]/50 px-3.5 py-2.5 text-xs font-medium text-[#18181B]"
                  >
                    <option value="">Selecione uma voz Kokoro…</option>
                    {kokoroVoices.map((v) => (
                      <option key={v.id} value={v.id}>
                        {formatKokoroVoiceDisplay(v)}
                      </option>
                    ))}
                    {savedVoiceId && !kokoroVoices.some((v) => v.id === savedVoiceId) && (
                      <option value={savedVoiceId}>{savedVoiceId}</option>
                    )}
                  </select>
                )}
              </div>
            )}
          </div>
        </section>

        {/* Global Tutor Memories */}
        <section className="rounded-2xl border border-[#E7DFD1] bg-[#FFFFFF] p-5 space-y-4">
          <div className="font-mono text-[11px] font-semibold uppercase tracking-wider text-[#78716C]">
            Tutor Memories (Global)
          </div>

          <form onSubmit={handleAddMemory} className="flex flex-col sm:flex-row gap-2">
            <select
              value={newMemCat}
              onChange={(e) => setNewMemCat(e.target.value as MemoryCategory)}
              className="rounded-xl border border-[#D6CCBB] bg-[#F8F4EB]/50 px-3 py-2 text-xs font-medium text-[#18181B]"
            >
              {MEMORY_CATEGORIES.map((c) => (
                <option key={c.id} value={c.id}>
                  {c.label}
                </option>
              ))}
            </select>
            <input
              value={newMemory}
              onChange={(e) => setNewMemory(e.target.value)}
              placeholder="Ex: Always drops articles before countable nouns"
              className="flex-1 rounded-xl border border-[#D6CCBB] px-3.5 py-2 text-sm focus:border-[#FF6A1A] focus:outline-none"
            />
            <button
              type="submit"
              disabled={!newMemory.trim()}
              className="rounded-xl bg-[#FF6A1A] px-4 py-2 text-xs font-semibold text-white hover:bg-[#EA580C] disabled:opacity-50"
            >
              Add
            </button>
          </form>

          {memories.length === 0 ? (
            <p className="text-xs text-[#78716C]">No tutor memories saved yet.</p>
          ) : (
            <div className="divide-y divide-[#E7DFD1]">
              {memories.map((mem) => (
                <div key={mem.id} className="flex items-start justify-between gap-2 py-2.5">
                  <div>
                    <div className="font-mono text-[10px] text-[#78716C]">
                      {mem.category} · from {mem.studyLanguageCode}
                    </div>
                    <div className="text-sm text-[#18181B]">{mem.content}</div>
                  </div>
                  <button
                    type="button"
                    onClick={() => onDeleteMemory(mem.id)}
                    aria-label="Delete memory"
                    className="rounded-lg p-1.5 text-[#78716C] hover:bg-[#FEE2E2] hover:text-[#DC2626]"
                  >
                    <Trash2 className="h-4 w-4" />
                  </button>
                </div>
              ))}
            </div>
          )}
        </section>
      </div>

      <LanguagePickerModal
        open={showLangPicker}
        activeCode={activeLanguage.code}
        existingCodes={userLanguages.map((l) => l.code)}
        onSelect={onSwitchOrAddLanguage}
        onClose={() => setShowLangPicker(false)}
      />
    </PageContainer>
  )
}
