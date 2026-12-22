import { useState } from 'react'
import {
  BarChart3,
  BookmarkPlus,
  Flame,
  Keyboard,
  Mic,
  MicOff,
  PhoneOff,
  RotateCcw,
  Send,
  Settings,
  Square,
  X,
} from 'lucide-react'
import {
  ROAST_INTENSITIES,
  getTargetLanguage,
  type UserLanguageEntity,
  type UserPreferences,
  type VoiceInteractionState,
} from '../data/models'
import {
  ChispaMascotAura,
  LanguageFlagButton,
  LanguagePickerModal,
  PageContainer,
  SampleNoticeBanner,
} from '../components/Common'
import { isSpeechRecognitionSupported } from '../state/speechRecognition'

export function VoiceHomeScreen({
  activeLanguage,
  userLanguages,
  preferences,
  voiceState,
  liveAiEnabled,
  onStartListening,
  onStopListeningAndSubmit,
  onSubmitText,
  onInterrupt,
  onEndConversation,
  onToggleConversationMode,
  onReplayLastReply,
  onClearError,
  onCycleRoast,
  onSwitchLanguage,
  onSavePhrase,
  onExitSituation,
  onExitGrammar,
  onOpenProgress,
  onOpenSettings,
}: {
  activeLanguage: UserLanguageEntity
  userLanguages: UserLanguageEntity[]
  preferences: UserPreferences
  voiceState: VoiceInteractionState
  liveAiEnabled: boolean
  onStartListening: () => void
  onStopListeningAndSubmit: () => void
  onSubmitText: (text: string) => void
  onInterrupt: () => void
  onEndConversation: () => void
  onToggleConversationMode: (enabled: boolean) => void
  onReplayLastReply: () => void
  onClearError: () => void
  onCycleRoast: () => void
  onSwitchLanguage: (code: string) => void
  onSavePhrase: (phrase: string) => void
  onExitSituation: () => void
  onExitGrammar: () => void
  onOpenProgress: () => void
  onOpenSettings: () => void
}) {
  const [showLangPicker, setShowLangPicker] = useState(false)
  const [showTextBox, setShowTextBox] = useState(false)
  const [typedText, setTypedText] = useState('')

  const targetMeta = getTargetLanguage(activeLanguage.code)
  const roastMeta = ROAST_INTENSITIES.find((r) => r.id === preferences.roastIntensity) ?? ROAST_INTENSITIES[1]
  const speechSupported = isSpeechRecognitionSupported()

  const isContinuous = voiceState.conversationSessionActive
  const audioPercent = Math.round(Math.min(1, Math.max(0, voiceState.audioLevel)) * 100)
  const isMicError =
    Boolean(voiceState.errorMessage) &&
    /microfone|permiss|navegador|trava|reconhecimento|audio|áudio|mic/i.test(
      voiceState.errorMessage ?? '',
    )

  const statusText =
    voiceState.phase === 'LISTENING'
      ? isContinuous
        ? voiceState.partialTranscript
          ? 'Ouvindo… (envia ao pausar)'
          : 'Conversa ativa — pode falar'
        : 'Listening…'
      : voiceState.phase === 'THINKING'
        ? isContinuous
          ? 'Pensando resposta direta…'
          : 'Cooking a roast…'
        : voiceState.phase === 'SPEAKING'
          ? isContinuous
            ? 'Falando — fale por cima para interromper'
            : 'Chispa is speaking…'
          : preferences.conversationModeEnabled
            ? 'Modo conversa pronto · fluxo contínuo'
            : 'Ready when you are.'

  const handlePrimaryVoiceClick = () => {
    if (voiceState.phase === 'SPEAKING') {
      onInterrupt()
      return
    }
    if (voiceState.phase === 'LISTENING') {
      onStopListeningAndSubmit()
      return
    }
    if (voiceState.phase === 'THINKING') return
    onStartListening()
  }

  const handleSendTyped = (e: React.FormEvent) => {
    e.preventDefault()
    const clean = typedText.trim()
    if (!clean) return
    onSubmitText(clean)
    setTypedText('')
  }

  return (
    <PageContainer>
      {/* Top Bar */}
      <div className="flex items-center justify-between gap-3 mb-5">
        <div className="flex items-center gap-2 min-w-0">
          <LanguageFlagButton
            code={activeLanguage.code}
            onClick={() => setShowLangPicker(true)}
          />
          <button
            type="button"
            onClick={onCycleRoast}
            className="hidden sm:flex items-center gap-1.5 rounded-xl border border-[#E7DFD1] bg-[#FFFFFF] px-3 py-2 text-xs font-medium text-[#18181B] hover:bg-[#F0EAE0]/50 transition-colors whitespace-nowrap shrink-0"
            title="Cycle roast intensity"
          >
            <span aria-hidden="true">{roastMeta.emoji}</span>
            <span>{roastMeta.title}</span>
          </button>
        </div>

        <div className="flex items-center gap-2 shrink-0">
          <button
            type="button"
            onClick={onOpenProgress}
            className="flex items-center gap-1.5 rounded-xl border border-[#E7DFD1] bg-[#FFFFFF] px-3 py-2 text-xs font-medium text-[#18181B] hover:bg-[#F0EAE0]/50 transition-colors tabular-nums whitespace-nowrap"
            title="Open progress dashboard"
          >
            <Flame className="h-3.5 w-3.5 text-[#EA580C]" />
            <span>{activeLanguage.streakDays}d</span>
            <span className="text-[#D6CCBB]">·</span>
            <span>{activeLanguage.xpTotal} XP</span>
          </button>
          <button
            type="button"
            onClick={onOpenSettings}
            aria-label="Open settings"
            className="flex h-9 w-9 items-center justify-center rounded-xl border border-[#E7DFD1] bg-[#FFFFFF] text-[#52525B] hover:bg-[#F0EAE0]/50 hover:text-[#18181B] transition-colors"
          >
            <Settings className="h-4 w-4" />
          </button>
        </div>
      </div>

      {/* Active Roleplay / Grammar context strip */}
      {voiceState.activeSituation && (
        <div className="mb-4 flex items-start justify-between gap-3 rounded-xl border border-[#FF6A1A]/30 bg-[#FFEDE0]/60 px-4 py-3">
          <div className="min-w-0">
            <div className="font-mono text-[11px] font-medium text-[#EA580C]">
              Roleplay · {voiceState.activeSituation.category}
            </div>
            <div className="text-sm font-semibold text-[#18181B]">
              {voiceState.activeSituation.title}
            </div>
            <p className="text-xs text-[#52525B] mt-0.5">
              {voiceState.activeSituation.objective}
            </p>
          </div>
          <button
            type="button"
            onClick={onExitSituation}
            aria-label="Exit roleplay"
            className="rounded-lg p-1.5 text-[#52525B] hover:bg-[#FFFFFF]/80"
          >
            <X className="h-4 w-4" />
          </button>
        </div>
      )}

      {voiceState.activeGrammarContext && (
        <div className="mb-4 flex items-start justify-between gap-3 rounded-xl border border-[#1D4ED8]/25 bg-[#DBEAFE]/55 px-4 py-3">
          <div className="min-w-0">
            <div className="font-mono text-[11px] font-medium text-[#1D4ED8]">
              Grammar Voice · {voiceState.activeGrammarContext.cefrLevel} ·{' '}
              {voiceState.activeGrammarContext.score}/{voiceState.activeGrammarContext.totalQuestions}
            </div>
            <div className="text-sm font-semibold text-[#18181B]">
              {voiceState.activeGrammarContext.topicTitle}
            </div>
            <p className="text-xs text-[#52525B] mt-0.5">
              {voiceState.activeGrammarContext.summary}
            </p>
          </div>
          <button
            type="button"
            onClick={onExitGrammar}
            aria-label="Exit grammar voice session"
            className="rounded-lg p-1.5 text-[#52525B] hover:bg-[#FFFFFF]/80"
          >
            <X className="h-4 w-4" />
          </button>
        </div>
      )}

      {!liveAiEnabled && (
        <div className="mb-4">
          <SampleNoticeBanner />
        </div>
      )}

      {voiceState.errorMessage && (
        <div className="mb-4 flex items-start justify-between gap-3 rounded-xl border border-[#DC2626]/30 bg-[#FEE2E2]/80 px-4 py-3 text-xs text-[#991B1B]">
          <div className="space-y-1">
            <p className="font-medium">{voiceState.errorMessage}</p>
            {isMicError && (
              <p className="text-[11px] text-[#7F1D1D]/90">
                Se estiver dentro de uma janela incorporada (iframe) que bloqueia o microfone,
                abra o app em uma aba própria no Chrome/Edge ou use o botão Type.
              </p>
            )}
          </div>
          <button
            type="button"
            onClick={onClearError}
            aria-label="Dismiss error"
            className="rounded-lg p-1 hover:bg-white/60 shrink-0"
          >
            <X className="h-3.5 w-3.5" />
          </button>
        </div>
      )}

      {/* Main Voice Stage */}
      <div className="flex flex-col items-center text-center rounded-2xl border border-[#E7DFD1] bg-[#FFFFFF] px-5 py-8 sm:py-10">
        <div className="font-mono text-[11px] text-[#78716C] mb-1">
          {targetMeta.name} · CEFR {activeLanguage.cefrLevel} · {roastMeta.title}
        </div>

        <ChispaMascotAura
          phase={voiceState.phase}
          size={196}
          audioLevel={voiceState.audioLevel}
        />

        <p className="mt-2 font-display text-xl font-semibold text-[#18181B]">
          {statusText}
        </p>

        {voiceState.phase === 'LISTENING' && (
          <div
            className="mt-3 w-40 h-1.5 rounded-full bg-[#F0EAE0] overflow-hidden"
            aria-hidden="true"
          >
            <div
              className="h-full rounded-full bg-[#FF6A1A] transition-[width] duration-75"
              style={{ width: `${Math.max(6, audioPercent)}%` }}
            />
          </div>
        )}

        {voiceState.partialTranscript && (
          <p className="mt-2 max-w-md rounded-xl bg-[#F8F4EB] px-3.5 py-2 text-sm text-[#52525B]">
            “{voiceState.partialTranscript}”
          </p>
        )}

        {/* Primary controls */}
        <div className="mt-6 flex flex-wrap items-center justify-center gap-3">
          <button
            type="button"
            onClick={handlePrimaryVoiceClick}
            disabled={voiceState.phase === 'THINKING'}
            className={`flex items-center gap-2.5 rounded-full px-6 py-3.5 text-sm font-semibold transition-colors whitespace-nowrap ${
              voiceState.phase === 'SPEAKING'
                ? 'bg-[#18181B] text-white hover:bg-[#27272A]'
                : voiceState.phase === 'LISTENING'
                  ? 'bg-[#DC2626] text-white hover:bg-[#B91C1C]'
                  : 'bg-[#FF6A1A] text-white hover:bg-[#EA580C] disabled:opacity-60'
            }`}
          >
            {voiceState.phase === 'SPEAKING' ? (
              <>
                <Square className="h-4 w-4 fill-current" />
                {isContinuous ? 'Interromper agora' : 'Tap to interrupt'}
              </>
            ) : voiceState.phase === 'LISTENING' ? (
              <>
                <MicOff className="h-4 w-4" />
                {isContinuous ? 'Enviar agora' : 'Stop & Send'}
              </>
            ) : (
              <>
                <Mic className="h-4 w-4" />
                {preferences.conversationModeEnabled ? 'Iniciar conversa' : 'Tap to Speak'}
              </>
            )}
          </button>

          {isContinuous && (
            <button
              type="button"
              onClick={onEndConversation}
              className="flex items-center gap-2 rounded-full border border-[#DC2626]/35 bg-[#FEE2E2]/60 px-4 py-3.5 text-sm font-semibold text-[#991B1B] hover:bg-[#FEE2E2] transition-colors whitespace-nowrap"
            >
              <PhoneOff className="h-4 w-4" />
              Encerrar
            </button>
          )}

          <button
            type="button"
            onClick={() => setShowTextBox((s) => !s)}
            className="flex items-center gap-2 rounded-full border border-[#D6CCBB] bg-[#FFFFFF] px-4 py-3.5 text-sm font-medium text-[#18181B] hover:bg-[#F8F4EB] transition-colors whitespace-nowrap"
          >
            <Keyboard className="h-4 w-4" />
            {showTextBox ? 'Hide keyboard' : 'Type'}
          </button>
        </div>

        {/* Modo Conversa Toggle */}
        <div className="mt-5 flex items-center gap-3">
          <button
            type="button"
            role="switch"
            aria-checked={preferences.conversationModeEnabled}
            onClick={() => onToggleConversationMode(!preferences.conversationModeEnabled)}
            className={`relative inline-flex h-6 w-11 items-center rounded-full transition-colors ${
              preferences.conversationModeEnabled ? 'bg-[#FF6A1A]' : 'bg-[#D6CCBB]'
            }`}
          >
            <span
              className={`inline-block h-4 w-4 transform rounded-full bg-white transition-transform ${
                preferences.conversationModeEnabled ? 'translate-x-6' : 'translate-x-1'
              }`}
            />
          </button>
          <span className="text-xs font-medium text-[#52525B]">
            Modo Conversa {preferences.conversationModeEnabled ? 'ON · contínuo + interrupção por voz' : 'OFF'}
          </span>
        </div>

        {!speechSupported && (
          <p className="mt-3 text-xs text-[#78716C]">
            Voice recognition requires Chrome/Edge/Safari — use Type below in this browser.
          </p>
        )}

        {/* Inline Type Fallback */}
        {showTextBox && (
          <form onSubmit={handleSendTyped} className="mt-5 flex w-full max-w-lg gap-2">
            <input
              type="text"
              value={typedText}
              onChange={(e) => setTypedText(e.target.value)}
              placeholder={`Speak or type in ${targetMeta.name}…`}
              className="flex-1 rounded-xl border border-[#D6CCBB] bg-[#F8F4EB]/50 px-3.5 py-2.5 text-sm text-[#18181B] focus:border-[#FF6A1A] focus:outline-none"
            />
            <button
              type="submit"
              disabled={!typedText.trim() || voiceState.phase === 'THINKING'}
              aria-label="Send utterance"
              className="flex items-center gap-1.5 rounded-xl bg-[#FF6A1A] px-4 py-2.5 text-sm font-semibold text-white hover:bg-[#EA580C] disabled:opacity-50 transition-colors"
            >
              <Send className="h-4 w-4" />
            </button>
          </form>
        )}
      </div>

      {/* Structured Tutor Feedback Card */}
      {voiceState.lastReply && (
        <div className="mt-5 rounded-2xl border border-[#E7DFD1] bg-[#FFFFFF] p-5 space-y-4">
          <div className="flex items-center justify-between gap-2 border-b border-[#E7DFD1] pb-3">
            <div>
              <span className="font-mono text-[11px] font-medium text-[#78716C]">
                Last turn · +{voiceState.lastReply.xpAwarded} XP
                {voiceState.lastReply.isPlaceholder ? ' · Sample' : ''}
              </span>
              {voiceState.lastUserUtterance && (
                <p className="text-sm text-[#52525B] mt-0.5">
                  You: “{voiceState.lastUserUtterance}”
                </p>
              )}
            </div>
            <div className="flex items-center gap-1.5 shrink-0">
              <button
                type="button"
                onClick={onReplayLastReply}
                className="flex items-center gap-1 rounded-lg border border-[#E7DFD1] px-2.5 py-1.5 text-xs font-medium text-[#18181B] hover:bg-[#F8F4EB]"
              >
                <RotateCcw className="h-3.5 w-3.5" />
                Replay
              </button>
              <button
                type="button"
                onClick={() => onSavePhrase(voiceState.lastReply?.correction ?? '')}
                className="flex items-center gap-1 rounded-lg border border-[#E7DFD1] px-2.5 py-1.5 text-xs font-medium text-[#18181B] hover:bg-[#F8F4EB]"
              >
                <BookmarkPlus className="h-3.5 w-3.5" />
                Save
              </button>
            </div>
          </div>

          <div className="grid grid-cols-1 gap-3.5">
            <div className="rounded-xl bg-[#DCFCE7]/50 border border-[#15803D]/20 p-3.5">
              <div className="font-mono text-[11px] font-semibold text-[#15803D] mb-1">
                CORREÇÃO
              </div>
              <p className="text-sm text-[#18181B] leading-relaxed">
                {voiceState.lastReply.correction}
              </p>
            </div>

            {voiceState.lastReply.roast && (
              <div className="rounded-xl bg-[#FFEDE0]/70 border border-[#FF6A1A]/25 p-3.5">
                <div className="font-mono text-[11px] font-semibold text-[#EA580C] mb-1">
                  ROAST
                </div>
                <p className="text-sm text-[#18181B] leading-relaxed">
                  {voiceState.lastReply.roast}
                </p>
              </div>
            )}

            {voiceState.lastReply.nextChallenge && (
              <div className="rounded-xl bg-[#DBEAFE]/55 border border-[#1D4ED8]/20 p-3.5">
                <div className="font-mono text-[11px] font-semibold text-[#1D4ED8] mb-1">
                  DESAFIO
                </div>
                <p className="text-sm text-[#18181B] leading-relaxed">
                  {voiceState.lastReply.nextChallenge}
                </p>
              </div>
            )}
          </div>
        </div>
      )}

      {/* Quick link to Progress on mobile */}
      <button
        type="button"
        onClick={onOpenProgress}
        className="mt-4 sm:hidden w-full flex items-center justify-between rounded-xl border border-[#E7DFD1] bg-[#FFFFFF] px-4 py-3 text-sm font-medium text-[#18181B]"
      >
        <span className="flex items-center gap-2">
          <BarChart3 className="h-4 w-4 text-[#EA580C]" />
          Seu Progresso
        </span>
        <span className="font-mono text-xs text-[#78716C] tabular-nums">
          {activeLanguage.xpTotal} XP
        </span>
      </button>

      <LanguagePickerModal
        open={showLangPicker}
        activeCode={activeLanguage.code}
        existingCodes={userLanguages.map((l) => l.code)}
        onSelect={onSwitchLanguage}
        onClose={() => setShowLangPicker(false)}
      />
    </PageContainer>
  )
}
