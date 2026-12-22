import type { KokoroVoice, TtsVoiceMode } from '../data/models'

let activeAudio: HTMLAudioElement | null = null
let activeObjectUrl: string | null = null
let activeAbort: AbortController | null = null
let requestToken = 0
let unlockedOnce = false

/** Call inside a user click/tap gesture so subsequent hands-free replies play cleanly. */
export function unlockAudioPlayback(): void {
  if (unlockedOnce || typeof window === 'undefined') return
  unlockedOnce = true
  try {
    const AudioCtx =
      window.AudioContext ||
      (window as unknown as { webkitAudioContext: typeof AudioContext }).webkitAudioContext
    if (AudioCtx) {
      const ctx = new AudioCtx()
      if (ctx.state === 'suspended') {
        void ctx.resume().finally(() => {
          void ctx.close().catch(() => {})
        })
      } else {
        void ctx.close().catch(() => {})
      }
    }
  } catch {
    // Best-effort unlock
  }
}

export function stopAllSpeech(): void {
  requestToken += 1
  if (activeAbort) {
    activeAbort.abort()
    activeAbort = null
  }
  if (activeAudio) {
    activeAudio.pause()
    activeAudio.src = ''
    activeAudio = null
  }
  if (activeObjectUrl) {
    URL.revokeObjectURL(activeObjectUrl)
    activeObjectUrl = null
  }
  if (typeof window !== 'undefined' && 'speechSynthesis' in window) {
    window.speechSynthesis.cancel()
  }
}

export async function fetchKokoroVoices(): Promise<KokoroVoice[]> {
  const resp = await fetch('/api/tts', { method: 'GET' })
  if (!resp.ok) {
    let msg = `Kokoro voice catalog returned HTTP ${resp.status}`
    try {
      const data = (await resp.json()) as { error?: string }
      if (data.error) msg = data.error
    } catch {
      // Keep default message
    }
    throw new Error(msg)
  }
  const data = (await resp.json()) as KokoroVoice[]
  if (!Array.isArray(data) || data.length === 0) {
    throw new Error('Kokoro returned an empty or invalid voice catalog')
  }
  return data
}

export async function speakWithSelectedMode(opts: {
  text: string
  languageCode: string
  voiceMode: TtsVoiceMode
  kokoroVoiceId: string | null
  onStarted?: () => void
  onFinished?: () => void
  onError?: (message: string) => void
}): Promise<void> {
  const cleanText = opts.text.trim()
  if (!cleanText) {
    opts.onFinished?.()
    return
  }

  stopAllSpeech()
  const myToken = requestToken

  if (opts.voiceMode === 'SYSTEM') {
    if (typeof window === 'undefined' || !('speechSynthesis' in window)) {
      opts.onError?.('Voz do sistema não está disponível neste navegador.')
      return
    }
    const utterance = new SpeechSynthesisUtterance(cleanText)
    utterance.lang = opts.languageCode
    utterance.onstart = () => {
      if (myToken === requestToken) opts.onStarted?.()
    }
    utterance.onend = () => {
      if (myToken === requestToken) opts.onFinished?.()
    }
    utterance.onerror = () => {
      if (myToken === requestToken) {
        opts.onError?.('Falha ao reproduzir com a voz do sistema.')
      }
    }
    const voices = window.speechSynthesis.getVoices()
    const match =
      voices.find((v) => v.lang.toLowerCase() === opts.languageCode.toLowerCase()) ||
      voices.find((v) => v.lang.toLowerCase().startsWith(opts.languageCode.slice(0, 2).toLowerCase()))
    if (match) utterance.voice = match
    window.speechSynthesis.speak(utterance)
    return
  }

  // Kokoro-FastAPI mode — never silently fall back to system TTS
  const voice = opts.kokoroVoiceId?.trim() || ''
  if (!voice) {
    opts.onError?.(
      'Nenhuma voz Kokoro configurada para este idioma. Escolha uma voz em Settings ou selecione Voz do sistema.',
    )
    return
  }

  const controller = new AbortController()
  activeAbort = controller

  try {
    const resp = await fetch('/api/tts', {
      method: 'POST',
      headers: { 'Content-Type': 'application/json' },
      body: JSON.stringify({
        text: cleanText,
        voice,
        language: opts.languageCode,
        provider: 'kokoro_fastapi',
      }),
      signal: controller.signal,
    })

    if (myToken !== requestToken) return

    if (!resp.ok) {
      let msg = `Kokoro TTS returned HTTP ${resp.status}`
      try {
        const data = (await resp.json()) as { error?: string }
        if (data.error) msg = data.error
      } catch {
        // Keep HTTP error
      }
      throw new Error(msg)
    }

    const blob = await resp.blob()
    if (blob.size < 100) {
      throw new Error('Kokoro TTS returned an empty or invalid audio response')
    }

    if (myToken !== requestToken) return

    const url = URL.createObjectURL(blob)
    activeObjectUrl = url
    const audio = new Audio(url)
    activeAudio = audio

    audio.onplay = () => {
      if (myToken === requestToken) opts.onStarted?.()
    }
    audio.onended = () => {
      if (myToken === requestToken) {
        stopAllSpeech()
        opts.onFinished?.()
      }
    }
    audio.onerror = () => {
      if (myToken === requestToken) {
        stopAllSpeech()
        opts.onError?.('Falha ao reproduzir o áudio Kokoro-FastAPI.')
      }
    }

    await audio.play()
  } catch (err) {
    if (myToken !== requestToken) return
    if (err instanceof DOMException && err.name === 'AbortError') return
    const msg = err instanceof Error ? err.message : 'Kokoro-FastAPI indisponível.'
    opts.onError?.(
      `${msg} — selecione Voz do sistema em Settings se quiser usar a voz offline do navegador.`,
    )
  } finally {
    if (activeAbort === controller) activeAbort = null
  }
}
