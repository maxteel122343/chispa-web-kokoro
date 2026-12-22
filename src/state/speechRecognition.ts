// Browser Web Speech API SpeechRecognition + Web Audio RMS level & barge-in monitor

interface SpeechRecognitionResultEventLike {
  resultIndex: number
  results: {
    length: number
    [index: number]: {
      isFinal: boolean
      [alt: number]: { transcript: string }
    }
  }
}

interface SpeechRecognitionErrorEventLike {
  error: string
}

interface SpeechRecognitionLike {
  lang: string
  continuous: boolean
  interimResults: boolean
  onstart: (() => void) | null
  onresult: ((ev: SpeechRecognitionResultEventLike) => void) | null
  onerror: ((ev: SpeechRecognitionErrorEventLike) => void) | null
  onend: (() => void) | null
  start: () => void
  stop: () => void
  abort: () => void
}

type SpeechRecognitionCtor = new () => SpeechRecognitionLike

function getCtor(): SpeechRecognitionCtor | null {
  if (typeof window === 'undefined') return null
  const w = window as unknown as {
    SpeechRecognition?: SpeechRecognitionCtor
    webkitSpeechRecognition?: SpeechRecognitionCtor
  }
  return w.SpeechRecognition ?? w.webkitSpeechRecognition ?? null
}

export function isSpeechRecognitionSupported(): boolean {
  return getCtor() !== null
}

export function isMediaStreamSupported(): boolean {
  return typeof navigator !== 'undefined' && Boolean(navigator.mediaDevices?.getUserMedia)
}

/**
 * Keeps an active microphone stream open across a conversation session to:
 * 1) Prompt permissions cleanly on first click (never hang silently)
 * 2) Compute live RMS audio level (0..1) for visual feedback
 * 3) Trigger real-time barge-in when the user speaks over Chispa
 */
export class LiveMicMonitor {
  private stream: MediaStream | null = null
  private audioCtx: AudioContext | null = null
  private analyser: AnalyserNode | null = null
  private dataArray: Uint8Array<ArrayBuffer> | null = null
  private rafId: number | null = null
  private bargeAboveSince: number | null = null
  private onLevelCb: ((level: number) => void) | null = null
  private onBargeInCb: (() => void) | null = null
  private bargeInArmed = false

  async open(): Promise<{ ok: true } | { ok: false; message: string }> {
    if (this.stream && this.stream.active) {
      return { ok: true }
    }
    if (!isMediaStreamSupported()) {
      return {
        ok: false,
        message: 'Este navegador não disponibiliza acesso ao microfone. Use o modo Type para digitar.',
      }
    }
    try {
      const stream = await navigator.mediaDevices.getUserMedia({
        audio: {
          echoCancellation: true,
          noiseSuppression: true,
          autoGainControl: true,
        },
      })
      this.stream = stream
      const AudioCtx = window.AudioContext || (window as unknown as { webkitAudioContext: typeof AudioContext }).webkitAudioContext
      if (AudioCtx) {
        const ctx = new AudioCtx()
        if (ctx.state === 'suspended') {
          await ctx.resume().catch(() => {})
        }
        const source = ctx.createMediaStreamSource(stream)
        const analyser = ctx.createAnalyser()
        analyser.fftSize = 512
        analyser.smoothingTimeConstant = 0.6
        source.connect(analyser)
        this.audioCtx = ctx
        this.analyser = analyser
        this.dataArray = new Uint8Array(new ArrayBuffer(analyser.frequencyBinCount))
        this.startLoop()
      }
      return { ok: true }
    } catch (err) {
      const name = err instanceof Error ? err.name : ''
      if (name === 'NotAllowedError' || name === 'PermissionDeniedError') {
        return {
          ok: false,
          message:
            'Permissão de microfone bloqueada. Autorize o microfone no ícone do cadeado da barra do navegador e tente de novo (ou use Type).',
        }
      }
      if (name === 'NotFoundError' || name === 'DevicesNotFoundError') {
        return {
          ok: false,
          message: 'Nenhum microfone detectado neste dispositivo. Conecte um microfone ou use o modo Type.',
        }
      }
      return {
        ok: false,
        message: `Não foi possível ativar o microfone (${name || 'erro de áudio'}). Tente novamente ou use o modo Type.`,
      }
    }
  }

  setCallbacks(opts: {
    onLevel: (level: number) => void
    onBargeIn: () => void
  }): void {
    this.onLevelCb = opts.onLevel
    this.onBargeInCb = opts.onBargeIn
  }

  setBargeInArmed(armed: boolean): void {
    this.bargeInArmed = armed
    this.bargeAboveSince = null
  }

  private startLoop(): void {
    if (this.rafId !== null) cancelAnimationFrame(this.rafId)
    const tick = () => {
      if (!this.analyser || !this.dataArray) return
      this.analyser.getByteTimeDomainData(this.dataArray)
      let sum = 0
      for (let i = 0; i < this.dataArray.length; i += 1) {
        const v = (this.dataArray[i] - 128) / 128
        sum += v * v
      }
      const rms = Math.sqrt(sum / this.dataArray.length)
      const normalized = Math.min(1, rms * 4.5)
      this.onLevelCb?.(normalized)

      if (this.bargeInArmed) {
        // Require sustained speech above threshold so speaker bleed doesn't false-trigger
        if (normalized > 0.34) {
          const now = performance.now()
          if (this.bargeAboveSince === null) {
            this.bargeAboveSince = now
          } else if (now - this.bargeAboveSince > 220) {
            this.bargeInArmed = false
            this.bargeAboveSince = null
            this.onBargeInCb?.()
          }
        } else {
          this.bargeAboveSince = null
        }
      }

      this.rafId = requestAnimationFrame(tick)
    }
    this.rafId = requestAnimationFrame(tick)
  }

  close(): void {
    this.bargeInArmed = false
    this.bargeAboveSince = null
    if (this.rafId !== null) {
      cancelAnimationFrame(this.rafId)
      this.rafId = null
    }
    if (this.stream) {
      for (const track of this.stream.getTracks()) track.stop()
      this.stream = null
    }
    if (this.audioCtx) {
      this.audioCtx.close().catch(() => {})
      this.audioCtx = null
    }
    this.analyser = null
    this.dataArray = null
    this.onLevelCb?.(0)
  }
}

export class BrowserSpeechRecognizer {
  private recognition: SpeechRecognitionLike | null = null
  private silenceTimer: number | null = null
  private startWatchdog: number | null = null
  private transcript = ''
  private stoppedManually = false
  private started = false

  start(opts: {
    bcp47: string
    autoSubmitOnSilence: boolean
    silenceMs?: number
    onStart?: () => void
    onPartial: (text: string) => void
    onFinal: (text: string) => void
    onError: (message: string, fatal: boolean) => void
    onEnd: (hadText: boolean) => void
  }): boolean {
    const Ctor = getCtor()
    if (!Ctor) {
      opts.onError(
        'Reconhecimento de voz não suportado neste navegador. Abra no Chrome/Edge/Safari ou use o modo Type.',
        true,
      )
      return false
    }

    this.stop(true)
    this.transcript = ''
    this.stoppedManually = false
    this.started = false

    const rec = new Ctor()
    rec.lang = opts.bcp47
    rec.continuous = true
    rec.interimResults = true

    const clearTimers = () => {
      if (this.silenceTimer !== null) {
        window.clearTimeout(this.silenceTimer)
        this.silenceTimer = null
      }
      if (this.startWatchdog !== null) {
        window.clearTimeout(this.startWatchdog)
        this.startWatchdog = null
      }
    }

    // Watchdog prevents silent infinite hang if the browser never starts recognition
    this.startWatchdog = window.setTimeout(() => {
      if (!this.started && !this.stoppedManually) {
        this.stop(true)
        opts.onError(
          'O reconhecimento de voz não respondeu a tempo (comum em abas incorporadas ou sem permissão). Recarregue a permissão de microfone ou use Type.',
          true,
        )
      }
    }, 3000)

    rec.onstart = () => {
      this.started = true
      if (this.startWatchdog !== null) {
        window.clearTimeout(this.startWatchdog)
        this.startWatchdog = null
      }
      opts.onStart?.()
    }

    rec.onresult = (event) => {
      this.started = true
      if (this.startWatchdog !== null) {
        window.clearTimeout(this.startWatchdog)
        this.startWatchdog = null
      }
      let full = ''
      for (let i = 0; i < event.results.length; i += 1) {
        const res = event.results[i]
        full += res[0]?.transcript ?? ''
      }
      this.transcript = full.trim()
      opts.onPartial(this.transcript)

      if (opts.autoSubmitOnSilence && this.transcript.length > 0) {
        if (this.silenceTimer !== null) window.clearTimeout(this.silenceTimer)
        const waitMs = opts.silenceMs ?? 1150
        this.silenceTimer = window.setTimeout(() => {
          const finalText = this.transcript.trim()
          this.stop(true)
          if (finalText) {
            opts.onFinal(finalText)
          } else {
            opts.onEnd(false)
          }
        }, waitMs)
      }
    }

    rec.onerror = (ev) => {
      clearTimers()
      if (this.stoppedManually || ev.error === 'aborted' || ev.error === 'no-speech') {
        return
      }
      if (ev.error === 'not-allowed' || ev.error === 'service-not-allowed') {
        opts.onError(
          'Permissão de microfone negada pelo navegador. Libere o microfone na barra de endereço ou use o modo Type.',
          true,
        )
      } else if (ev.error === 'audio-capture') {
        opts.onError('Nenhum microfone disponível para captura. Verifique o dispositivo de áudio.', true)
      } else if (ev.error === 'network') {
        opts.onError('Serviço de reconhecimento de voz offline ou bloqueado pela rede. Use o modo Type.', true)
      } else {
        opts.onError(`Erro no microfone (${ev.error}). Tente novamente ou digite.`, false)
      }
    }

    rec.onend = () => {
      clearTimers()
      const finalText = this.transcript.trim()
      const wasManual = this.stoppedManually
      this.recognition = null
      if (!wasManual && finalText) {
        opts.onFinal(finalText)
      } else {
        opts.onEnd(Boolean(finalText))
      }
    }

    this.recognition = rec
    try {
      rec.start()
      return true
    } catch {
      clearTimers()
      this.recognition = null
      opts.onError('Não foi possível iniciar o reconhecimento de voz. Tente clicar novamente ou use Type.', true)
      return false
    }
  }

  finish(): string {
    const captured = this.transcript.trim()
    this.stoppedManually = true
    if (this.silenceTimer !== null) {
      window.clearTimeout(this.silenceTimer)
      this.silenceTimer = null
    }
    if (this.startWatchdog !== null) {
      window.clearTimeout(this.startWatchdog)
      this.startWatchdog = null
    }
    try {
      this.recognition?.stop()
    } catch {
      // Ignore already stopped
    }
    this.recognition = null
    return captured
  }

  stop(abort = false): void {
    this.stoppedManually = true
    if (this.silenceTimer !== null) {
      window.clearTimeout(this.silenceTimer)
      this.silenceTimer = null
    }
    if (this.startWatchdog !== null) {
      window.clearTimeout(this.startWatchdog)
      this.startWatchdog = null
    }
    try {
      if (abort) {
        this.recognition?.abort()
      } else {
        this.recognition?.stop()
      }
    } catch {
      // Ignore
    }
    this.recognition = null
  }
}
