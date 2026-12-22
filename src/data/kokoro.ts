import type { KokoroVoice } from './models'

export function recommendedKokoroVoice(languageCode: string): string | null {
  switch (languageCode.toLowerCase()) {
    case 'en-gb':
      return 'bf_emma'
    case 'en-us':
      return 'af_heart'
    case 'es-es':
      return 'ef_dora'
    case 'fr-fr':
      return 'ff_siwis'
    case 'it-it':
      return 'if_sara'
    case 'pt-br':
    case 'pt-pt':
      return 'pf_dora'
    case 'ja-jp':
      return 'jf_alpha'
    case 'zh-cn':
      return 'zf_xiaobei'
    default:
      return null
  }
}

export function kokoroLanguageName(voiceId: string): string {
  switch (voiceId.slice(0, 2)) {
    case 'af':
    case 'am':
      return 'English (US)'
    case 'bf':
    case 'bm':
      return 'English (UK)'
    case 'ef':
    case 'em':
      return 'Spanish'
    case 'ff':
      return 'French'
    case 'hf':
    case 'hm':
      return 'Hindi'
    case 'if':
    case 'im':
      return 'Italian'
    case 'jf':
    case 'jm':
      return 'Japanese'
    case 'pf':
    case 'pm':
      return 'Portuguese (Brazil)'
    case 'zf':
    case 'zm':
      return 'Chinese'
    default:
      return 'Kokoro'
  }
}

export function formatKokoroVoiceDisplay(voice: KokoroVoice): string {
  return `${kokoroLanguageName(voice.id)} · ${voice.name} (${voice.id})`
}
