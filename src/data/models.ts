export interface TargetLanguage {
  code: string
  name: string
  nameEn: string
  flagEmoji: string
  bcp47: string
  usesWordSpacing?: boolean
}

export const DEFAULT_TARGET_CODE = 'en-GB'

export const ALL_TARGET_LANGUAGES: TargetLanguage[] = [
  { code: 'en-GB', name: 'English (UK)', nameEn: 'English (UK)', flagEmoji: '🇬🇧', bcp47: 'en-GB', usesWordSpacing: true },
  { code: 'en-US', name: 'English (US)', nameEn: 'English (US)', flagEmoji: '🇺🇸', bcp47: 'en-US', usesWordSpacing: true },
  { code: 'es-ES', name: 'Español', nameEn: 'Spanish', flagEmoji: '🇪🇸', bcp47: 'es-ES', usesWordSpacing: true },
  { code: 'fr-FR', name: 'Français', nameEn: 'French', flagEmoji: '🇫🇷', bcp47: 'fr-FR', usesWordSpacing: true },
  { code: 'de-DE', name: 'Deutsch', nameEn: 'German', flagEmoji: '🇩🇪', bcp47: 'de-DE', usesWordSpacing: true },
  { code: 'it-IT', name: 'Italiano', nameEn: 'Italian', flagEmoji: '🇮🇹', bcp47: 'it-IT', usesWordSpacing: true },
  { code: 'pt-BR', name: 'Português (BR)', nameEn: 'Portuguese (Brazil)', flagEmoji: '🇧🇷', bcp47: 'pt-BR', usesWordSpacing: true },
  { code: 'pt-PT', name: 'Português (PT)', nameEn: 'Portuguese (Portugal)', flagEmoji: '🇵🇹', bcp47: 'pt-PT', usesWordSpacing: true },
  { code: 'ja-JP', name: '日本語', nameEn: 'Japanese', flagEmoji: '🇯🇵', bcp47: 'ja-JP', usesWordSpacing: false },
  { code: 'ko-KR', name: '한국어', nameEn: 'Korean', flagEmoji: '🇰🇷', bcp47: 'ko-KR', usesWordSpacing: true },
  { code: 'zh-CN', name: '中文（简体）', nameEn: 'Chinese (Simplified)', flagEmoji: '🇨🇳', bcp47: 'zh-CN', usesWordSpacing: false },
  { code: 'nl-NL', name: 'Nederlands', nameEn: 'Dutch', flagEmoji: '🇳🇱', bcp47: 'nl-NL', usesWordSpacing: true },
  { code: 'pl-PL', name: 'Polski', nameEn: 'Polish', flagEmoji: '🇵🇱', bcp47: 'pl-PL', usesWordSpacing: true },
  { code: 'sv-SE', name: 'Svenska', nameEn: 'Swedish', flagEmoji: '🇸🇪', bcp47: 'sv-SE', usesWordSpacing: true },
  { code: 'da-DK', name: 'Dansk', nameEn: 'Danish', flagEmoji: '🇩🇰', bcp47: 'da-DK', usesWordSpacing: true },
  { code: 'fi-FI', name: 'Suomi', nameEn: 'Finnish', flagEmoji: '🇫🇮', bcp47: 'fi-FI', usesWordSpacing: true },
  { code: 'cs-CZ', name: 'Čeština', nameEn: 'Czech', flagEmoji: '🇨🇿', bcp47: 'cs-CZ', usesWordSpacing: true },
  { code: 'hr-HR', name: 'Hrvatski', nameEn: 'Croatian', flagEmoji: '🇭🇷', bcp47: 'hr-HR', usesWordSpacing: true },
  { code: 'ro-RO', name: 'Română', nameEn: 'Romanian', flagEmoji: '🇷🇴', bcp47: 'ro-RO', usesWordSpacing: true },
  { code: 'ru-RU', name: 'Русский', nameEn: 'Russian', flagEmoji: '🇷🇺', bcp47: 'ru-RU', usesWordSpacing: true },
]

export const NATIVE_LANGUAGE_OPTIONS: Array<[string, string]> = [
  ['en', 'English'],
  ['es', 'Español'],
  ['fr', 'Français'],
  ['pt', 'Português'],
  ['de', 'Deutsch'],
  ['it', 'Italiano'],
  ['pl', 'Polski'],
  ['nl', 'Nederlands'],
  ['ro', 'Română'],
  ['ru', 'Русский'],
  ['tr', 'Türkçe'],
  ['sv', 'Svenska'],
  ['da', 'Dansk'],
  ['fi', 'Suomi'],
  ['hr', 'Hrvatski'],
  ['zh-Hans', '中文（简体）'],
  ['zh-Hant', '中文（繁體）'],
  ['ja', '日本語'],
  ['ko', '한국어'],
  ['cs', 'Čeština'],
]

export function getTargetLanguage(code: string): TargetLanguage {
  return (
    ALL_TARGET_LANGUAGES.find((l) => l.code.toLowerCase() === code.toLowerCase()) ??
    ALL_TARGET_LANGUAGES.find((l) => l.code === DEFAULT_TARGET_CODE)!
  )
}

export function getNativeLanguageName(code: string): string {
  return NATIVE_LANGUAGE_OPTIONS.find(([k]) => k === code)?.[1] ?? 'English'
}

export type CefrLevel = 'A1' | 'A2' | 'B1' | 'B2' | 'C1' | 'C2'

export const CEFR_LEVELS: Array<{ code: CefrLevel; label: string; roastTone: string }> = [
  { code: 'A1', label: 'Beginner', roastTone: 'Playful & gentle spark' },
  { code: 'A2', label: 'Elementary', roastTone: 'Light cheeky teasing' },
  { code: 'B1', label: 'Intermediate', roastTone: 'Warm witty banter' },
  { code: 'B2', label: 'Upper Int.', roastTone: 'Medium crisp bite' },
  { code: 'C1', label: 'Advanced', roastTone: 'Sharp & surgical' },
  { code: 'C2', label: 'Mastery', roastTone: 'Precision roastmaster' },
]

export type RoastIntensity = 'PLAYFUL' | 'SPICY' | 'SURGICAL'

export const ROAST_INTENSITIES: Array<{
  id: RoastIntensity
  title: string
  subtitle: string
  emoji: string
}> = [
  { id: 'PLAYFUL', title: 'Playful', subtitle: 'Gentle nudges & warm humor', emoji: '✨' },
  { id: 'SPICY', title: 'Spicy', subtitle: 'Witty banter & crisp honesty', emoji: '🌶️' },
  { id: 'SURGICAL', title: 'Surgical', subtitle: 'Direct, sharp precision coaching', emoji: '🔥' },
]

export type MemoryCategory = 'RECURRING_ERROR' | 'TOPIC' | 'PROGRESS' | 'PREFERENCE'

export const MEMORY_CATEGORIES: Array<{ id: MemoryCategory; label: string }> = [
  { id: 'RECURRING_ERROR', label: 'Recurring Error' },
  { id: 'TOPIC', label: 'Preferred Topic' },
  { id: 'PROGRESS', label: 'Progress Note' },
  { id: 'PREFERENCE', label: 'Preference' },
]

export type TtsVoiceMode = 'KOKORO_FASTAPI' | 'SYSTEM'

export type VoicePhase = 'IDLE' | 'LISTENING' | 'THINKING' | 'SPEAKING'

export type GameType = 'detective' | 'sentence_order' | 'vocabulary_pairs'

export const GAME_META: Record<
  GameType,
  { id: GameType; title: string; subtitle: string; maxChallengeCount: number }
> = {
  detective: {
    id: 'detective',
    title: 'Error Detective',
    subtitle: 'Spot the wrong fragment, then choose the natural fix.',
    maxChallengeCount: 5,
  },
  sentence_order: {
    id: 'sentence_order',
    title: 'Sentence Order',
    subtitle: 'Tap shuffled fragments to build the natural sentence.',
    maxChallengeCount: 5,
  },
  vocabulary_pairs: {
    id: 'vocabulary_pairs',
    title: 'Vocabulary Pairs',
    subtitle: 'Match target terms with meanings on the first try.',
    maxChallengeCount: 5,
  },
}

export type GameMode = 'free' | 'review' | 'prepare'

export const GAME_MODES: Array<{ id: GameMode; label: string }> = [
  { id: 'free', label: 'Livre' },
  { id: 'review', label: 'Revisar' },
  { id: 'prepare', label: 'Preparar' },
]

export interface StudySituation {
  id: string
  category: string
  title: string
  scenario: string
  role: string
  objective: string
}

export interface AssessmentQuestion {
  id: string
  skill: string
  difficulty: CefrLevel
  prompt: string
  options: string[]
  correct: string
}

export interface TutorReply {
  correction: string
  roast: string
  nextChallenge: string
  spokenText: string
  xpAwarded: number
  isPlaceholder: boolean
  memorySuggestion?: string | null
}

export interface GeneratedCardDraft {
  word: string
  definition: string
  translation: string
  exampleSentence: string
}

export interface PlanUnitTemplate {
  unitNumber: number
  title: string
  lessonTypes: string[]
  objectives: string[]
}

export interface DetectiveChallenge {
  id: string
  fragments: string[]
  errorIndex: number
  options: string[]
  correctOptionIndex: number
  explanation: string
  separator?: string
}

export interface SentenceOrderChallenge {
  id: string
  clue: string
  shuffledFragments: string[]
  canonicalSentence: string
  acceptedSentences: string[]
  explanation: string
  separator?: string
}

export interface VocabularyPairItem {
  id: string
  term: string
  meaning: string
  exampleSentence: string
  translation: string
}

export type GrammarQuestionType = 'MULTIPLE_CHOICE' | 'FILL_BLANK'

export interface GrammarQuestion {
  id: string
  type: GrammarQuestionType
  prompt: string
  options?: string[]
  correctOptionIndex?: number
  acceptedAnswers?: string[]
  explanation: string
}

export interface GrammarTopicTemplate {
  slug: string
  title: string
  category: string
  cefrLevel: CefrLevel
  summary: string
  questions: GrammarQuestion[]
}

export interface PhrasebookSeedItem {
  phrase: string
  translation: string
  category: string
  note: string
  cefrLevel: string
}

export interface ActiveGrammarVoiceContext {
  topicSlug: string
  topicTitle: string
  cefrLevel: string
  score: number
  totalQuestions: number
  summary: string
}

// Local persisted entities (1:1 port of Room v2 entities)

export interface UserLanguageEntity {
  code: string
  cefrLevel: CefrLevel
  planWeeks: number
  daysPerWeek: number
  currentDay: number
  xpTotal: number
  streakDays: number
  lastActiveDate: string | null
  isActive: boolean
}

export interface StudyLessonEntity {
  id: number
  studyLanguageCode: string
  week: number
  day: number
  unitTitle: string
  title: string
  lessonType: string
  objectivesText: string
  estimatedMinutes: number
  isCompleted: boolean
}

export interface FlashcardEntity {
  id: number
  studyLanguageCode: string
  word: string
  definition: string
  translation: string
  exampleSentence: string
  source: string
  interval: number
  repetitions: number
  easeFactor: number
  nextReviewEpochDay: number
  suspended: boolean
  createdAt: number
}

export interface ConversationEntity {
  id: number
  studyLanguageCode: string
  title: string
  source: string
  situationId: string | null
  createdAt: number
  updatedAt: number
}

export interface MessageEntity {
  id: number
  conversationId: number
  role: 'user' | 'assistant'
  content: string
  correction: string
  roast: string
  nextChallenge: string
  isPlaceholder: boolean
  createdAt: number
}

export interface TutorMemoryEntity {
  id: number
  content: string
  category: MemoryCategory
  studyLanguageCode: string
  createdAt: number
}

export interface GameSessionEntity {
  id: number
  studyLanguageCode: string
  gameType: GameType
  mode: GameMode
  cefrLevel: CefrLevel
  score: number
  maxScore: number
  xpAwarded: number
  utcDate: string
  detailsJson: string
  createdAt: number
}

export interface GrammarTopicEntity {
  id: number
  studyLanguageCode: string
  slug: string
  title: string
  category: string
  cefrLevel: CefrLevel
  summary: string
  attemptsCount: number
  correctCount: number
  completedSessions: number
  lastPracticedAt: number | null
}

export interface GrammarPracticeSessionEntity {
  id: number
  studyLanguageCode: string
  topicSlug: string
  topicTitle: string
  cefrLevel: CefrLevel
  score: number
  totalQuestions: number
  answersJson: string
  createdAt: number
}

export interface PhrasebookEntryEntity {
  id: number
  studyLanguageCode: string
  phrase: string
  translation: string
  category: string
  note: string
  cefrLevel: string
  createdAt: number
}

export interface SituationHistoryEntity {
  id: number
  studyLanguageCode: string
  situationId: string
  situationTitle: string
  category: string
  turnsCount: number
  startedAt: number
}

export interface UserPreferences {
  nativeLanguage: string
  roastIntensity: RoastIntensity
  autoSpeakEnabled: boolean
  conversationModeEnabled: boolean
  ttsVoiceMode: TtsVoiceMode
  kokoroVoiceIds: Record<string, string>
  onboardingCompleted: boolean
}

export interface KokoroVoice {
  id: string
  name: string
}

export interface VoiceInteractionState {
  phase: VoicePhase
  partialTranscript: string
  lastUserUtterance: string
  lastReply: TutorReply | null
  audioLevel: number
  conversationSessionActive: boolean
  errorMessage: string | null
  activeSituation: StudySituation | null
  activeGrammarContext: ActiveGrammarVoiceContext | null
}

export interface AuthUser {
  id: string
  email: string | null
}

export type AuthUiState =
  | { kind: 'not_configured' }
  | { kind: 'loading' }
  | { kind: 'signed_out' }
  | { kind: 'signed_in'; user: AuthUser }

export type AppRoute =
  | 'speak'
  | 'chat'
  | 'games'
  | 'study'
  | 'cards'
  | 'grammar'
  | 'progress'
  | 'settings'
  | 'auth'

export function formatUtcDate(epochMillis = Date.now()): string {
  return new Date(epochMillis).toISOString().slice(0, 10)
}

export function buildCorrectedSentence(challenge: DetectiveChallenge): string {
  const sep = challenge.separator ?? ' '
  const replaced = challenge.fragments.map((part, idx) =>
    idx === challenge.errorIndex ? challenge.options[challenge.correctOptionIndex] : part,
  )
  return replaced
    .join(sep)
    .replaceAll(' ,', ',')
    .replaceAll(' .', '.')
    .replaceAll(' ?', '?')
    .replaceAll(' !', '!')
}
