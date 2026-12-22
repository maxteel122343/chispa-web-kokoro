import type {
  ConversationEntity,
  FlashcardEntity,
  GameSessionEntity,
  GrammarPracticeSessionEntity,
  GrammarTopicEntity,
  MessageEntity,
  PhrasebookEntryEntity,
  SituationHistoryEntity,
  StudyLessonEntity,
  TutorMemoryEntity,
  UserLanguageEntity,
  UserPreferences,
} from '../data/models'

const STORAGE_KEY = 'chispa_web_db_v1'

export interface ChispaDatabaseSnapshot {
  nextId: number
  preferences: UserPreferences
  languages: UserLanguageEntity[]
  lessons: StudyLessonEntity[]
  flashcards: FlashcardEntity[]
  conversations: ConversationEntity[]
  messages: MessageEntity[]
  memories: TutorMemoryEntity[]
  gameSessions: GameSessionEntity[]
  grammarTopics: GrammarTopicEntity[]
  grammarSessions: GrammarPracticeSessionEntity[]
  phrasebookEntries: PhrasebookEntryEntity[]
  situationHistory: SituationHistoryEntity[]
}

export const DEFAULT_PREFERENCES: UserPreferences = {
  nativeLanguage: 'en',
  roastIntensity: 'SPICY',
  autoSpeakEnabled: true,
  conversationModeEnabled: false,
  ttsVoiceMode: 'KOKORO_FASTAPI',
  kokoroVoiceIds: {},
  onboardingCompleted: false,
}

export function createEmptySnapshot(): ChispaDatabaseSnapshot {
  return {
    nextId: 1,
    preferences: { ...DEFAULT_PREFERENCES, kokoroVoiceIds: {} },
    languages: [],
    lessons: [],
    flashcards: [],
    conversations: [],
    messages: [],
    memories: [],
    gameSessions: [],
    grammarTopics: [],
    grammarSessions: [],
    phrasebookEntries: [],
    situationHistory: [],
  }
}

export function loadSnapshot(): ChispaDatabaseSnapshot {
  if (typeof window === 'undefined') return createEmptySnapshot()
  try {
    const raw = window.localStorage.getItem(STORAGE_KEY)
    if (!raw) return createEmptySnapshot()
    const parsed = JSON.parse(raw) as Partial<ChispaDatabaseSnapshot>
    const rawPrefs = (parsed.preferences ?? {}) as Partial<UserPreferences> & { ttsVoiceMode?: string }
    const voiceMode =
      rawPrefs.ttsVoiceMode === 'SYSTEM' ? 'SYSTEM' : 'KOKORO_FASTAPI'

    return {
      nextId: typeof parsed.nextId === 'number' && parsed.nextId > 0 ? parsed.nextId : 1,
      preferences: {
        ...DEFAULT_PREFERENCES,
        ...rawPrefs,
        ttsVoiceMode: voiceMode,
        kokoroVoiceIds:
          rawPrefs.kokoroVoiceIds && typeof rawPrefs.kokoroVoiceIds === 'object'
            ? rawPrefs.kokoroVoiceIds
            : {},
      },
      languages: Array.isArray(parsed.languages) ? parsed.languages : [],
      lessons: Array.isArray(parsed.lessons) ? parsed.lessons : [],
      flashcards: Array.isArray(parsed.flashcards) ? parsed.flashcards : [],
      conversations: Array.isArray(parsed.conversations) ? parsed.conversations : [],
      messages: Array.isArray(parsed.messages) ? parsed.messages : [],
      memories: Array.isArray(parsed.memories) ? parsed.memories : [],
      gameSessions: Array.isArray(parsed.gameSessions) ? parsed.gameSessions : [],
      grammarTopics: Array.isArray(parsed.grammarTopics) ? parsed.grammarTopics : [],
      grammarSessions: Array.isArray(parsed.grammarSessions) ? parsed.grammarSessions : [],
      phrasebookEntries: Array.isArray(parsed.phrasebookEntries) ? parsed.phrasebookEntries : [],
      situationHistory: Array.isArray(parsed.situationHistory) ? parsed.situationHistory : [],
    }
  } catch {
    return createEmptySnapshot()
  }
}

export function saveSnapshot(snapshot: ChispaDatabaseSnapshot): void {
  if (typeof window === 'undefined') return
  try {
    window.localStorage.setItem(STORAGE_KEY, JSON.stringify(snapshot))
  } catch {
    // Ignore quota failures gracefully
  }
}
