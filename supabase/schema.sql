-- =====================================================================
-- Chispa — Full Shared Supabase Schema (Android + Web PWA)
-- =====================================================================
-- Execute this entire script in the Supabase SQL Editor.
-- Idempotent (safe to re-run). Row Level Security (RLS) is enabled on
-- EVERY table so authenticated users can ONLY access their own rows.
-- NEVER use the service_role key in Android or browser clients.
-- =====================================================================

create extension if not exists pgcrypto;

-- 1. Global Tutor Memories (shared across languages per user)
create table if not exists public.tutor_memories (
    id uuid primary key default gen_random_uuid(),
    user_id uuid not null references auth.users(id) on delete cascade,
    local_id bigint,
    content text not null,
    category text not null check (category in ('RECURRING_ERROR', 'TOPIC', 'PROGRESS', 'PREFERENCE')),
    study_language_code text not null default 'en-GB',
    created_at_epoch_ms bigint not null default (extract(epoch from now()) * 1000)::bigint,
    created_at timestamptz not null default now(),
    unique (user_id, study_language_code, content)
);

create index if not exists idx_tutor_memories_user_created
    on public.tutor_memories (user_id, created_at_epoch_ms desc);

alter table public.tutor_memories enable row level security;

drop policy if exists "Users read own memories" on public.tutor_memories;
create policy "Users read own memories" on public.tutor_memories for select using (auth.uid() = user_id);
drop policy if exists "Users insert own memories" on public.tutor_memories;
create policy "Users insert own memories" on public.tutor_memories for insert with check (auth.uid() = user_id);
drop policy if exists "Users update own memories" on public.tutor_memories;
create policy "Users update own memories" on public.tutor_memories for update using (auth.uid() = user_id) with check (auth.uid() = user_id);
drop policy if exists "Users delete own memories" on public.tutor_memories;
create policy "Users delete own memories" on public.tutor_memories for delete using (auth.uid() = user_id);

-- 2. Isolated Per-Language Progress (CEFR, XP, Streak)
create table if not exists public.language_progress (
    id uuid primary key default gen_random_uuid(),
    user_id uuid not null references auth.users(id) on delete cascade,
    language_code text not null,
    cefr_level text not null default 'A1' check (cefr_level in ('A1', 'A2', 'B1', 'B2', 'C1', 'C2')),
    xp_total integer not null default 0 check (xp_total >= 0),
    streak_days integer not null default 0 check (streak_days >= 0),
    last_active_date text,
    updated_at_epoch_ms bigint not null default (extract(epoch from now()) * 1000)::bigint,
    updated_at timestamptz not null default now(),
    unique (user_id, language_code)
);

create index if not exists idx_language_progress_user
    on public.language_progress (user_id);

alter table public.language_progress enable row level security;

drop policy if exists "Users read own progress" on public.language_progress;
create policy "Users read own progress" on public.language_progress for select using (auth.uid() = user_id);
drop policy if exists "Users insert own progress" on public.language_progress;
create policy "Users insert own progress" on public.language_progress for insert with check (auth.uid() = user_id);
drop policy if exists "Users update own progress" on public.language_progress;
create policy "Users update own progress" on public.language_progress for update using (auth.uid() = user_id) with check (auth.uid() = user_id);
drop policy if exists "Users delete own progress" on public.language_progress;
create policy "Users delete own progress" on public.language_progress for delete using (auth.uid() = user_id);

-- 3. Game Sessions (Error Detective, Sentence Order, Vocabulary Pairs)
create table if not exists public.game_sessions (
    id uuid primary key default gen_random_uuid(),
    user_id uuid not null references auth.users(id) on delete cascade,
    study_language_code text not null default 'en-GB',
    game_type text not null check (game_type in ('detective', 'sentence_order', 'vocabulary_pairs')),
    mode text not null default 'free' check (mode in ('free', 'review', 'prepare')),
    cefr_level text not null default 'A1' check (cefr_level in ('A1', 'A2', 'B1', 'B2', 'C1', 'C2')),
    score integer not null default 0 check (score >= 0),
    max_score integer not null default 5 check (max_score > 0),
    xp_awarded integer not null default 0 check (xp_awarded >= 0),
    utc_date text not null,
    details_json text not null default '{}',
    created_at_epoch_ms bigint not null default (extract(epoch from now()) * 1000)::bigint,
    created_at timestamptz not null default now(),
    unique (user_id, study_language_code, game_type, created_at_epoch_ms)
);

create index if not exists idx_game_sessions_user_created
    on public.game_sessions (user_id, created_at_epoch_ms desc);

alter table public.game_sessions enable row level security;

drop policy if exists "Users read own game sessions" on public.game_sessions;
create policy "Users read own game sessions" on public.game_sessions for select using (auth.uid() = user_id);
drop policy if exists "Users insert own game sessions" on public.game_sessions;
create policy "Users insert own game sessions" on public.game_sessions for insert with check (auth.uid() = user_id);
drop policy if exists "Users update own game sessions" on public.game_sessions;
create policy "Users update own game sessions" on public.game_sessions for update using (auth.uid() = user_id) with check (auth.uid() = user_id);
drop policy if exists "Users delete own game sessions" on public.game_sessions;
create policy "Users delete own game sessions" on public.game_sessions for delete using (auth.uid() = user_id);

-- 4. Grammar Topic Library & Aggregated Stats
create table if not exists public.grammar_topics (
    id uuid primary key default gen_random_uuid(),
    user_id uuid not null references auth.users(id) on delete cascade,
    study_language_code text not null default 'en-GB',
    slug text not null,
    title text not null,
    category text not null default 'General',
    cefr_level text not null default 'A1' check (cefr_level in ('A1', 'A2', 'B1', 'B2', 'C1', 'C2')),
    summary text not null default '',
    attempts_count integer not null default 0 check (attempts_count >= 0),
    correct_count integer not null default 0 check (correct_count >= 0),
    completed_sessions integer not null default 0 check (completed_sessions >= 0),
    last_practiced_at_epoch_ms bigint,
    updated_at timestamptz not null default now(),
    unique (user_id, study_language_code, slug)
);

create index if not exists idx_grammar_topics_user
    on public.grammar_topics (user_id, study_language_code);

alter table public.grammar_topics enable row level security;

drop policy if exists "Users read own grammar topics" on public.grammar_topics;
create policy "Users read own grammar topics" on public.grammar_topics for select using (auth.uid() = user_id);
drop policy if exists "Users insert own grammar topics" on public.grammar_topics;
create policy "Users insert own grammar topics" on public.grammar_topics for insert with check (auth.uid() = user_id);
drop policy if exists "Users update own grammar topics" on public.grammar_topics;
create policy "Users update own grammar topics" on public.grammar_topics for update using (auth.uid() = user_id) with check (auth.uid() = user_id);
drop policy if exists "Users delete own grammar topics" on public.grammar_topics;
create policy "Users delete own grammar topics" on public.grammar_topics for delete using (auth.uid() = user_id);

-- 5. Grammar Practice Sessions (5-question quizzes)
create table if not exists public.grammar_practice_sessions (
    id uuid primary key default gen_random_uuid(),
    user_id uuid not null references auth.users(id) on delete cascade,
    study_language_code text not null default 'en-GB',
    topic_slug text not null,
    topic_title text not null,
    cefr_level text not null default 'A1' check (cefr_level in ('A1', 'A2', 'B1', 'B2', 'C1', 'C2')),
    score integer not null default 0 check (score >= 0),
    total_questions integer not null default 5 check (total_questions > 0),
    answers_json text not null default '[]',
    created_at_epoch_ms bigint not null default (extract(epoch from now()) * 1000)::bigint,
    created_at timestamptz not null default now(),
    unique (user_id, study_language_code, topic_slug, created_at_epoch_ms)
);

create index if not exists idx_grammar_sessions_user_created
    on public.grammar_practice_sessions (user_id, created_at_epoch_ms desc);

alter table public.grammar_practice_sessions enable row level security;

drop policy if exists "Users read own grammar sessions" on public.grammar_practice_sessions;
create policy "Users read own grammar sessions" on public.grammar_practice_sessions for select using (auth.uid() = user_id);
drop policy if exists "Users insert own grammar sessions" on public.grammar_practice_sessions;
create policy "Users insert own grammar sessions" on public.grammar_practice_sessions for insert with check (auth.uid() = user_id);
drop policy if exists "Users update own grammar sessions" on public.grammar_practice_sessions;
create policy "Users update own grammar sessions" on public.grammar_practice_sessions for update using (auth.uid() = user_id) with check (auth.uid() = user_id);
drop policy if exists "Users delete own grammar sessions" on public.grammar_practice_sessions;
create policy "Users delete own grammar sessions" on public.grammar_practice_sessions for delete using (auth.uid() = user_id);

-- 6. Personal Phrasebook Entries
create table if not exists public.phrasebook_entries (
    id uuid primary key default gen_random_uuid(),
    user_id uuid not null references auth.users(id) on delete cascade,
    study_language_code text not null default 'en-GB',
    phrase text not null,
    translation text not null default '',
    category text not null default 'Everyday',
    note text not null default '',
    cefr_level text not null default 'A1' check (cefr_level in ('A1', 'A2', 'B1', 'B2', 'C1', 'C2')),
    created_at_epoch_ms bigint not null default (extract(epoch from now()) * 1000)::bigint,
    created_at timestamptz not null default now(),
    unique (user_id, study_language_code, phrase)
);

create index if not exists idx_phrasebook_user_lang
    on public.phrasebook_entries (user_id, study_language_code);

alter table public.phrasebook_entries enable row level security;

drop policy if exists "Users read own phrasebook" on public.phrasebook_entries;
create policy "Users read own phrasebook" on public.phrasebook_entries for select using (auth.uid() = user_id);
drop policy if exists "Users insert own phrasebook" on public.phrasebook_entries;
create policy "Users insert own phrasebook" on public.phrasebook_entries for insert with check (auth.uid() = user_id);
drop policy if exists "Users update own phrasebook" on public.phrasebook_entries;
create policy "Users update own phrasebook" on public.phrasebook_entries for update using (auth.uid() = user_id) with check (auth.uid() = user_id);
drop policy if exists "Users delete own phrasebook" on public.phrasebook_entries;
create policy "Users delete own phrasebook" on public.phrasebook_entries for delete using (auth.uid() = user_id);

-- 7. Situation Role-Play History
create table if not exists public.situation_history (
    id uuid primary key default gen_random_uuid(),
    user_id uuid not null references auth.users(id) on delete cascade,
    study_language_code text not null default 'en-GB',
    situation_id text not null,
    situation_title text not null,
    category text not null,
    turns_count integer not null default 0 check (turns_count >= 0),
    started_at_epoch_ms bigint not null default (extract(epoch from now()) * 1000)::bigint,
    created_at timestamptz not null default now(),
    unique (user_id, study_language_code, situation_id, started_at_epoch_ms)
);

create index if not exists idx_situation_history_user_started
    on public.situation_history (user_id, started_at_epoch_ms desc);

alter table public.situation_history enable row level security;

drop policy if exists "Users read own situation history" on public.situation_history;
create policy "Users read own situation history" on public.situation_history for select using (auth.uid() = user_id);
drop policy if exists "Users insert own situation history" on public.situation_history;
create policy "Users insert own situation history" on public.situation_history for insert with check (auth.uid() = user_id);
drop policy if exists "Users update own situation history" on public.situation_history;
create policy "Users update own situation history" on public.situation_history for update using (auth.uid() = user_id) with check (auth.uid() = user_id);
drop policy if exists "Users delete own situation history" on public.situation_history;
create policy "Users delete own situation history" on public.situation_history for delete using (auth.uid() = user_id);

-- 8. Reader PDF & Translation History (manual backup)
create table if not exists public.reader_documents (
    id uuid primary key default gen_random_uuid(),
    user_id uuid not null references auth.users(id) on delete cascade,
    document_key text not null,
    file_name text not null,
    file_size_bytes bigint not null default 0 check (file_size_bytes >= 0),
    pdf_page_count integer not null default 0 check (pdf_page_count >= 0),
    total_source_chars integer not null default 0 check (total_source_chars >= 0),
    chars_per_part_limit integer not null default 2500 check (chars_per_part_limit >= 100),
    target_language_code text not null default 'en-GB',
    parts_json text not null default '[]',
    translated_part_count integer not null default 0 check (translated_part_count >= 0),
    total_part_count integer not null default 0 check (total_part_count >= 0),
    active_line_index integer not null default 0 check (active_line_index >= 0),
    current_page_index integer not null default 0 check (current_page_index >= 0),
    created_at_epoch_ms bigint not null default (extract(epoch from now()) * 1000)::bigint,
    updated_at_epoch_ms bigint not null default (extract(epoch from now()) * 1000)::bigint,
    updated_at timestamptz not null default now(),
    unique (user_id, document_key)
);

create index if not exists idx_reader_documents_user_updated
    on public.reader_documents (user_id, updated_at_epoch_ms desc);

alter table public.reader_documents enable row level security;

drop policy if exists "Users read own reader documents" on public.reader_documents;
create policy "Users read own reader documents" on public.reader_documents for select using (auth.uid() = user_id);
drop policy if exists "Users insert own reader documents" on public.reader_documents;
create policy "Users insert own reader documents" on public.reader_documents for insert with check (auth.uid() = user_id);
drop policy if exists "Users update own reader documents" on public.reader_documents;
create policy "Users update own reader documents" on public.reader_documents for update using (auth.uid() = user_id) with check (auth.uid() = user_id);
drop policy if exists "Users delete own reader documents" on public.reader_documents;
create policy "Users delete own reader documents" on public.reader_documents for delete using (auth.uid() = user_id);
