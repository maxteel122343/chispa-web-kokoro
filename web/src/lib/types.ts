export type CefrLevel = 'A1' | 'A2' | 'B1' | 'B2' | 'C1' | 'C2'
export type RoastIntensity = 'PLAYFUL' | 'SPICY' | 'SURGICAL'
export type MemoryCategory = 'RECURRING_ERROR' | 'TOPIC' | 'PROGRESS' | 'PREFERENCE'

export interface TargetLanguage {
  code: string
  name: string
  flagEmoji: string
  bcp47: string
}

export const DEFAULT_TARGET_CODE = 'en-GB'

export const SUPPORTED_LANGUAGES: TargetLanguage[] = [
  { code: 'en-GB', name: 'English (UK)', flagEmoji: '🇬🇧', bcp47: 'en-GB' },
  { code: 'en-US', name: 'English (US)', flagEmoji: '🇺🇸', bcp47: 'en-US' },
  { code: 'es-ES', name: 'Español', flagEmoji: '🇪🇸', bcp47: 'es-ES' },
  { code: 'fr-FR', name: 'Français', flagEmoji: '🇫🇷', bcp47: 'fr-FR' },
  { code: 'de-DE', name: 'Deutsch', flagEmoji: '🇩🇪', bcp47: 'de-DE' },
  { code: 'it-IT', name: 'Italiano', flagEmoji: '🇮🇹', bcp47: 'it-IT' },
  { code: 'pt-BR', name: 'Português (BR)', flagEmoji: '🇧🇷', bcp47: 'pt-BR' },
  { code: 'pt-PT', name: 'Português (PT)', flagEmoji: '🇵🇹', bcp47: 'pt-PT' },
  { code: 'ja-JP', name: '日本語', flagEmoji: '🇯🇵', bcp47: 'ja-JP' },
  { code: 'ko-KR', name: '한국어', flagEmoji: '🇰🇷', bcp47: 'ko-KR' },
  { code: 'zh-CN', name: '中文（简体）', flagEmoji: '🇨🇳', bcp47: 'zh-CN' },
]

export const CEFR_LEVELS: CefrLevel[] = ['A1', 'A2', 'B1', 'B2', 'C1', 'C2']

export const ROAST_OPTIONS: { value: RoastIntensity; label: string; emoji: string }[] = [
  { value: 'PLAYFUL', label: 'Playful', emoji: '✨' },
  { value: 'SPICY', label: 'Spicy', emoji: '🌶️' },
  { value: 'SURGICAL', label: 'Surgical', emoji: '🔥' },
]

export function getLanguageByCode(code: string): TargetLanguage {
  return (
    SUPPORTED_LANGUAGES.find((l) => l.code.toLowerCase() === code.toLowerCase()) ??
    SUPPORTED_LANGUAGES[0]
  )
}

export interface TutorReply {
  correction: string
  roast: string
  nextChallenge: string
  spokenText: string
  xpAwarded: number
  isPlaceholder: boolean
}

export interface RemoteTutorMemory {
  id?: string
  user_id?: string
  local_id?: number | null
  content: string
  category: MemoryCategory
  study_language_code: string
  created_at_epoch_ms: number
}

export interface RemoteLanguageProgress {
  user_id?: string
  language_code: string
  cefr_level: CefrLevel
  xp_total: number
  streak_days: number
  last_active_date: string | null
  updated_at_epoch_ms: number
}

export interface ChatTurn {
  id: string
  role: 'user' | 'assistant'
  userText?: string
  reply?: TutorReply
  createdAt: number
}

export type GameType = 'detective' | 'sentence_order' | 'vocabulary_pairs'
export type GameMode = 'free' | 'review' | 'prepare'

export interface RemoteGameSession {
  id?: string
  user_id?: string
  study_language_code: string
  game_type: GameType
  mode: GameMode
  cefr_level: CefrLevel
  score: number
  max_score: number
  xp_awarded: number
  utc_date: string
  details_json: string
  created_at_epoch_ms: number
}

export interface DetectiveChallenge {
  id: string
  fragments: string[]
  errorIndex: number
  options: string[]
  correctOptionIndex: number
  explanation: string
}

export interface SentenceOrderChallenge {
  id: string
  clue: string
  shuffledFragments: string[]
  canonicalSentence: string
  acceptedSentences: string[]
  explanation: string
}

export interface VocabularyPairItem {
  id: string
  term: string
  meaning: string
  exampleSentence: string
  translation: string
}

