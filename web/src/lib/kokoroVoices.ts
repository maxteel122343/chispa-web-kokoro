export interface KokoroVoiceOption {
  id: string
  name: string
}

const DEFAULT_VOICES: Record<string, string> = {
  'en-GB': 'bf_emma',
  'en-US': 'af_heart',
  'es-ES': 'ef_dora',
  'fr-FR': 'ff_siwis',
  'it-IT': 'if_sara',
  'pt-BR': 'pf_dora',
  'pt-PT': 'pf_dora',
  'ja-JP': 'jf_alpha',
  'zh-CN': 'zf_xiaobei',
}

const VOICE_LANGUAGE_NAMES: Record<string, string> = {
  af: 'English (US)',
  am: 'English (US)',
  bf: 'English (UK)',
  bm: 'English (UK)',
  ef: 'Spanish',
  em: 'Spanish',
  ff: 'French',
  hf: 'Hindi',
  hm: 'Hindi',
  if: 'Italian',
  im: 'Italian',
  jf: 'Japanese',
  jm: 'Japanese',
  pf: 'Portuguese (Brazil)',
  pm: 'Portuguese (Brazil)',
  zf: 'Chinese',
  zm: 'Chinese',
}

export function defaultKokoroVoiceForLanguage(languageCode: string): string | null {
  return DEFAULT_VOICES[languageCode] ?? null
}

export function formatKokoroVoice(voice: KokoroVoiceOption): string {
  const language = VOICE_LANGUAGE_NAMES[voice.id.slice(0, 2)] ?? 'Kokoro'
  return `${language} · ${voice.name} (${voice.id})`
}
