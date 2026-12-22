import { createClient, type SupabaseClient } from '@supabase/supabase-js'
import type {
  AuthUiState,
  GameSessionEntity,
  GrammarPracticeSessionEntity,
  GrammarTopicEntity,
  PhrasebookEntryEntity,
  SituationHistoryEntity,
  TutorMemoryEntity,
  UserLanguageEntity,
} from '../data/models'

let client: SupabaseClient | null = null
let activeUrl = ''
let activeKey = ''

function isValidCred(v?: string): boolean {
  if (!v) return false
  const t = v.trim()
  return (
    t.length > 0 &&
    t.startsWith('https://') &&
    !t.toUpperCase().includes('DEFAULT_VALUE') &&
    !t.toUpperCase().startsWith('YOUR_')
  )
}

export function initSupabase(url?: string, anonKey?: string): SupabaseClient | null {
  const cleanUrl = (url || import.meta.env.VITE_SUPABASE_URL || '').trim()
  const cleanKey = (anonKey || import.meta.env.VITE_SUPABASE_ANON_KEY || '').trim()
  if (!isValidCred(cleanUrl) || !cleanKey || cleanKey.toUpperCase().includes('DEFAULT_VALUE')) {
    return null
  }
  if (client && activeUrl === cleanUrl && activeKey === cleanKey) {
    return client
  }
  activeUrl = cleanUrl
  activeKey = cleanKey
  client = createClient(cleanUrl, cleanKey)
  return client
}

export function getSupabaseClient(): SupabaseClient | null {
  return client
}

export async function fetchInitialAuthState(): Promise<AuthUiState> {
  if (!client) return { kind: 'not_configured' }
  const { data } = await client.auth.getSession()
  const user = data.session?.user
  if (user) {
    return { kind: 'signed_in', user: { id: user.id, email: user.email ?? null } }
  }
  return { kind: 'signed_out' }
}

export async function syncTablesToSupabase(payload: {
  languages: UserLanguageEntity[]
  memories: TutorMemoryEntity[]
  gameSessions: GameSessionEntity[]
  grammarTopics: GrammarTopicEntity[]
  grammarSessions: GrammarPracticeSessionEntity[]
  phrasebookEntries: PhrasebookEntryEntity[]
  situationHistory: SituationHistoryEntity[]
}): Promise<{ pushed: number; pulled: number }> {
  if (!client) throw new Error('Supabase não configurado')
  const { data: sessionData } = await client.auth.getSession()
  const userId = sessionData.session?.user?.id
  if (!userId) throw new Error('Faça login para sincronizar.')

  let pushed = 0
  if (payload.languages.length > 0) {
    const rows = payload.languages.map((l) => ({
      user_id: userId,
      code: l.code,
      cefr_level: l.cefrLevel,
      plan_weeks: l.planWeeks,
      days_per_week: l.daysPerWeek,
      current_day: l.currentDay,
      xp_total: l.xpTotal,
      streak_days: l.streakDays,
      last_active_date: l.lastActiveDate,
      is_active: l.isActive,
    }))
    const { error } = await client.from('language_progress').upsert(rows, { onConflict: 'user_id,code' })
    if (!error) pushed += rows.length
  }

  if (payload.memories.length > 0) {
    const rows = payload.memories.map((m) => ({
      user_id: userId,
      content: m.content,
      category: m.category,
      study_language_code: m.studyLanguageCode,
    }))
    const { error } = await client.from('tutor_memories').insert(rows)
    if (!error) pushed += rows.length
  }

  if (payload.grammarTopics.length > 0) {
    const rows = payload.grammarTopics.map((t) => ({
      user_id: userId,
      study_language_code: t.studyLanguageCode,
      slug: t.slug,
      title: t.title,
      category: t.category,
      cefr_level: t.cefrLevel,
      summary: t.summary,
      attempts_count: t.attemptsCount,
      correct_count: t.correctCount,
      completed_sessions: t.completedSessions,
    }))
    const { error } = await client
      .from('grammar_topics')
      .upsert(rows, { onConflict: 'user_id,study_language_code,slug' })
    if (!error) pushed += rows.length
  }

  if (payload.gameSessions.length > 0) {
    const rows = payload.gameSessions.slice(0, 20).map((g) => ({
      user_id: userId,
      study_language_code: g.studyLanguageCode,
      game_type: g.gameType,
      mode: g.mode,
      cefr_level: g.cefrLevel,
      score: g.score,
      max_score: g.maxScore,
      xp_awarded: g.xpAwarded,
      utc_date: g.utcDate,
      details_json: g.detailsJson,
    }))
    const { error } = await client.from('game_sessions').insert(rows)
    if (!error) pushed += rows.length
  }

  if (payload.phrasebookEntries.length > 0) {
    const rows = payload.phrasebookEntries.slice(0, 30).map((p) => ({
      user_id: userId,
      study_language_code: p.studyLanguageCode,
      phrase: p.phrase,
      translation: p.translation,
      category: p.category,
      note: p.note,
      cefr_level: p.cefrLevel,
    }))
    const { error } = await client.from('phrasebook_entries').insert(rows)
    if (!error) pushed += rows.length
  }

  if (payload.situationHistory.length > 0) {
    const rows = payload.situationHistory.slice(0, 20).map((s) => ({
      user_id: userId,
      study_language_code: s.studyLanguageCode,
      situation_id: s.situationId,
      situation_title: s.situationTitle,
      category: s.category,
      turns_count: s.turnsCount,
    }))
    const { error } = await client.from('situation_history').insert(rows)
    if (!error) pushed += rows.length
  }

  const { data: remoteLangs } = await client
    .from('language_progress')
    .select('code')
    .eq('user_id', userId)

  return { pushed, pulled: remoteLangs?.length ?? 0 }
}
