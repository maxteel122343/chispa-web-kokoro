import { useState } from 'react'
import { ArrowLeft, Eye, EyeOff } from 'lucide-react'
import type { AuthUiState } from '../data/models'
import { PageContainer } from '../components/Common'

export function AuthScreen({
  authState,
  isBusy,
  errorMessage,
  infoMessage,
  onSignIn,
  onSignUp,
  onClearMessages,
  onContinueOffline,
}: {
  authState: AuthUiState
  isBusy: boolean
  errorMessage: string | null
  infoMessage: string | null
  onSignIn: (email: string, password: string) => void
  onSignUp: (email: string, password: string) => void
  onClearMessages: () => void
  onContinueOffline: () => void
}) {
  const [mode, setMode] = useState<'signin' | 'signup'>('signin')
  const [email, setEmail] = useState('')
  const [password, setPassword] = useState('')
  const [showPassword, setShowPassword] = useState(false)

  const handleSubmit = (e: React.FormEvent) => {
    e.preventDefault()
    if (mode === 'signin') {
      onSignIn(email, password)
    } else {
      onSignUp(email, password)
    }
  }

  return (
    <PageContainer>
      <button
        type="button"
        onClick={onContinueOffline}
        className="flex items-center gap-1.5 text-sm font-medium text-[#52525B] hover:text-[#18181B] mb-5"
      >
        <ArrowLeft className="h-4 w-4" />
        Voltar
      </button>

      <div className="mx-auto max-w-md rounded-2xl border border-[#E7DFD1] bg-[#FFFFFF] p-6 space-y-5">
        <div className="text-center">
          <img
            src="/images/ic_chispa_icon.jpg"
            alt="Chispa icon"
            referrerPolicy="no-referrer"
            className="mx-auto h-14 w-14 rounded-2xl object-cover mb-3"
          />
          <h1 className="font-display text-2xl font-bold text-[#18181B]">
            {mode === 'signin' ? 'Entrar no Chispa' : 'Criar conta'}
          </h1>
          <p className="text-xs text-[#78716C] mt-1">
            Sincronize progresso, memórias, jogos e phrasebook com Supabase.
          </p>
        </div>

        {authState.kind === 'not_configured' && (
          <div className="rounded-xl border border-[#F59E0B]/35 bg-[#FEF3C7]/70 p-3.5 text-xs text-[#78350F]">
            <strong>Supabase não configurado.</strong> Defina{' '}
            <code className="font-mono">VITE_SUPABASE_URL</code> e{' '}
            <code className="font-mono">VITE_SUPABASE_ANON_KEY</code> no ambiente para ativar login e sincronização em nuvem.
          </div>
        )}

        <div className="grid grid-cols-2 rounded-xl border border-[#E7DFD1] bg-[#F8F4EB] p-1">
          <button
            type="button"
            onClick={() => {
              setMode('signin')
              onClearMessages()
            }}
            className={`rounded-lg py-1.5 text-xs font-semibold transition-colors ${
              mode === 'signin' ? 'bg-white text-[#18181B] shadow-xs' : 'text-[#52525B]'
            }`}
          >
            Entrar
          </button>
          <button
            type="button"
            onClick={() => {
              setMode('signup')
              onClearMessages()
            }}
            className={`rounded-lg py-1.5 text-xs font-semibold transition-colors ${
              mode === 'signup' ? 'bg-white text-[#18181B] shadow-xs' : 'text-[#52525B]'
            }`}
          >
            Criar conta
          </button>
        </div>

        {errorMessage && (
          <div className="rounded-xl border border-[#DC2626]/30 bg-[#FEE2E2]/80 px-3.5 py-2.5 text-xs text-[#991B1B]">
            {errorMessage}
          </div>
        )}
        {infoMessage && (
          <div className="rounded-xl border border-[#15803D]/30 bg-[#DCFCE7]/80 px-3.5 py-2.5 text-xs text-[#15803D]">
            {infoMessage}
          </div>
        )}

        <form onSubmit={handleSubmit} className="space-y-3">
          <input
            type="email"
            required
            value={email}
            onChange={(e) => setEmail(e.target.value)}
            placeholder="E-mail"
            className="w-full rounded-xl border border-[#D6CCBB] px-3.5 py-2.5 text-sm focus:border-[#FF6A1A] focus:outline-none"
          />
          <div className="relative">
            <input
              type={showPassword ? 'text' : 'password'}
              required
              minLength={6}
              value={password}
              onChange={(e) => setPassword(e.target.value)}
              placeholder="Senha (mín. 6 caracteres)"
              className="w-full rounded-xl border border-[#D6CCBB] px-3.5 py-2.5 pr-10 text-sm focus:border-[#FF6A1A] focus:outline-none"
            />
            <button
              type="button"
              onClick={() => setShowPassword((s) => !s)}
              aria-label={showPassword ? 'Ocultar senha' : 'Mostrar senha'}
              className="absolute right-2.5 top-1/2 -translate-y-1/2 rounded-lg p-1 text-[#78716C] hover:text-[#18181B]"
            >
              {showPassword ? <EyeOff className="h-4 w-4" /> : <Eye className="h-4 w-4" />}
            </button>
          </div>
          <button
            type="submit"
            disabled={isBusy || authState.kind === 'not_configured'}
            className="w-full rounded-xl bg-[#FF6A1A] px-4 py-3 text-sm font-semibold text-white hover:bg-[#EA580C] disabled:opacity-50"
          >
            {isBusy ? 'Aguarde…' : mode === 'signin' ? 'Entrar' : 'Criar conta'}
          </button>
        </form>

        <button
          type="button"
          onClick={onContinueOffline}
          className="w-full rounded-xl border border-[#D6CCBB] px-4 py-2.5 text-xs font-semibold text-[#52525B] hover:bg-[#F8F4EB]"
        >
          Continuar offline
        </button>
      </div>
    </PageContainer>
  )
}
