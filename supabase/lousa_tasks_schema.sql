-- =====================================================================
-- Chispa — Tasks / Lousa Espacial (Móveis + Malha Contínua)
-- =====================================================================
-- Cole e execute este script inteiro no Supabase SQL Editor.
-- Idempotente (seguro para executar mais de uma vez).
-- Não altera, apaga ou conflita com nenhuma tabela existente do Chispa
-- (tutor_memories, language_progress, game_sessions, grammar_*,
--  phrasebook_entries, situation_history, reader_documents).
--
-- Segurança:
-- - RLS habilitado em TODAS as tabelas (auth.uid() = user_id).
-- - Em board_tasks, INSERT/UPDATE também validam que board_id e task_id
--   pertencem ao próprio usuário autenticado.
-- - Função de trigger isolada (lousa_set_updated_at) com search_path fixo.
-- =====================================================================

create extension if not exists pgcrypto;

create or replace function public.lousa_set_updated_at()
returns trigger
language plpgsql
set search_path = ''
as $$
begin
  new.updated_at = now();
  return new;
end;
$$;

-- ---------------------------------------------------------------------
-- 1. tasks — Tarefas do usuário
-- ---------------------------------------------------------------------
create table if not exists public.tasks (
    id uuid primary key default gen_random_uuid(),
    user_id uuid not null references auth.users(id) on delete cascade,
    title text not null check (char_length(trim(title)) > 0),
    notes text not null default '',
    priority text not null default 'MEDIUM' check (priority in ('LOW', 'MEDIUM', 'HIGH')),
    color_hex text not null default '#0E9F9A',
    is_completed boolean not null default false,
    due_date_iso text,
    completed_at timestamptz,
    created_at timestamptz not null default now(),
    updated_at timestamptz not null default now()
);

create index if not exists idx_tasks_user_status
    on public.tasks (user_id, is_completed, updated_at desc);

drop trigger if exists trg_tasks_updated_at on public.tasks;
create trigger trg_tasks_updated_at
    before update on public.tasks
    for each row execute function public.lousa_set_updated_at();

alter table public.tasks enable row level security;

drop policy if exists "tasks_select_own" on public.tasks;
create policy "tasks_select_own" on public.tasks
    for select using (auth.uid() = user_id);
drop policy if exists "tasks_insert_own" on public.tasks;
create policy "tasks_insert_own" on public.tasks
    for insert with check (auth.uid() = user_id);
drop policy if exists "tasks_update_own" on public.tasks;
create policy "tasks_update_own" on public.tasks
    for update using (auth.uid() = user_id) with check (auth.uid() = user_id);
drop policy if exists "tasks_delete_own" on public.tasks;
create policy "tasks_delete_own" on public.tasks
    for delete using (auth.uid() = user_id);

-- ---------------------------------------------------------------------
-- 2. boards — Lousas 2D do usuário (móveis + configuração de nível)
-- ---------------------------------------------------------------------
create table if not exists public.boards (
    id uuid primary key default gen_random_uuid(),
    user_id uuid not null references auth.users(id) on delete cascade,
    title text not null default 'Lousa Chispa',
    sphere_count integer not null default 5 check (sphere_count between 0 and 10),
    furniture_count integer not null default 5 check (furniture_count between 0 and 10),
    coherence_strictness text not null default 'MODERATE'
        check (coherence_strictness in ('LENIENT', 'MODERATE', 'STRICT')),
    min_area_to_organize real not null default 0.30
        check (min_area_to_organize >= 0.10 and min_area_to_organize <= 0.90),
    status text not null default 'active' check (status in ('active', 'completed')),
    mask_cleared_ratio real not null default 0 check (mask_cleared_ratio >= 0 and mask_cleared_ratio <= 1),
    is_reveal_locked boolean not null default false,
    completed_at timestamptz,
    created_at timestamptz not null default now(),
    updated_at timestamptz not null default now()
);

-- Migração segura e idempotente para quem já rodou a versão anterior
alter table public.boards
    add column if not exists furniture_count integer not null default 5;
alter table public.boards
    add column if not exists coherence_strictness text not null default 'MODERATE';
alter table public.boards
    add column if not exists min_area_to_organize real not null default 0.30;

do $$
begin
    alter table public.boards
        add constraint chk_boards_furniture_count check (furniture_count between 0 and 10);
exception when duplicate_object then null;
end $$;

do $$
begin
    alter table public.boards
        add constraint chk_boards_coherence_strictness check (coherence_strictness in ('LENIENT', 'MODERATE', 'STRICT'));
exception when duplicate_object then null;
end $$;

do $$
begin
    alter table public.boards
        add constraint chk_boards_min_area check (min_area_to_organize >= 0.10 and min_area_to_organize <= 0.90);
exception when duplicate_object then null;
end $$;

create index if not exists idx_boards_user_status
    on public.boards (user_id, status, updated_at desc);

drop trigger if exists trg_boards_updated_at on public.boards;
create trigger trg_boards_updated_at
    before update on public.boards
    for each row execute function public.lousa_set_updated_at();

alter table public.boards enable row level security;

drop policy if exists "boards_select_own" on public.boards;
create policy "boards_select_own" on public.boards
    for select using (auth.uid() = user_id);
drop policy if exists "boards_insert_own" on public.boards;
create policy "boards_insert_own" on public.boards
    for insert with check (auth.uid() = user_id);
drop policy if exists "boards_update_own" on public.boards;
create policy "boards_update_own" on public.boards
    for update using (auth.uid() = user_id) with check (auth.uid() = user_id);
drop policy if exists "boards_delete_own" on public.boards;
create policy "boards_delete_own" on public.boards
    for delete using (auth.uid() = user_id);

-- ---------------------------------------------------------------------
-- 3. board_tasks — Relação N:N entre Lousa e Tasks (móveis 2D)
-- ---------------------------------------------------------------------
create table if not exists public.board_tasks (
    id uuid primary key default gen_random_uuid(),
    user_id uuid not null references auth.users(id) on delete cascade,
    board_id uuid not null references public.boards(id) on delete cascade,
    task_id uuid not null references public.tasks(id) on delete cascade,
    sphere_color_hex text not null default '#0E9F9A',
    furniture_type text not null default 'TABLE',
    pos_x real not null default 0.5 check (pos_x >= 0 and pos_x <= 1),
    pos_y real not null default 0.5 check (pos_y >= 0 and pos_y <= 1),
    reveal_ratio real not null default 0 check (reveal_ratio >= 0 and reveal_ratio <= 1),
    is_revealed boolean not null default false,
    is_coherent boolean not null default false,
    coherence_hint text not null default '',
    is_completed boolean not null default false,
    created_at timestamptz not null default now(),
    updated_at timestamptz not null default now(),
    unique (board_id, task_id)
);

alter table public.board_tasks
    add column if not exists furniture_type text not null default 'TABLE';
alter table public.board_tasks
    add column if not exists is_coherent boolean not null default false;
alter table public.board_tasks
    add column if not exists coherence_hint text not null default '';

do $$
begin
    alter table public.board_tasks
        add constraint chk_board_tasks_furniture_type check (
            furniture_type in (
                'SOFA', 'TV', 'TABLE', 'CHAIR', 'FRIDGE',
                'BED', 'NIGHTSTAND', 'STOVE', 'DESK', 'LAMP'
            )
        );
exception when duplicate_object then null;
end $$;

create index if not exists idx_board_tasks_board
    on public.board_tasks (board_id);
create index if not exists idx_board_tasks_user
    on public.board_tasks (user_id, board_id);

drop trigger if exists trg_board_tasks_updated_at on public.board_tasks;
create trigger trg_board_tasks_updated_at
    before update on public.board_tasks
    for each row execute function public.lousa_set_updated_at();

alter table public.board_tasks enable row level security;

drop policy if exists "board_tasks_select_own" on public.board_tasks;
create policy "board_tasks_select_own" on public.board_tasks
    for select using (auth.uid() = user_id);
drop policy if exists "board_tasks_insert_own" on public.board_tasks;
create policy "board_tasks_insert_own" on public.board_tasks
    for insert with check (
        auth.uid() = user_id
        and exists (
            select 1 from public.boards b
            where b.id = board_id and b.user_id = auth.uid()
        )
        and exists (
            select 1 from public.tasks t
            where t.id = task_id and t.user_id = auth.uid()
        )
    );
drop policy if exists "board_tasks_update_own" on public.board_tasks;
create policy "board_tasks_update_own" on public.board_tasks
    for update using (auth.uid() = user_id)
    with check (
        auth.uid() = user_id
        and exists (
            select 1 from public.boards b
            where b.id = board_id and b.user_id = auth.uid()
        )
        and exists (
            select 1 from public.tasks t
            where t.id = task_id and t.user_id = auth.uid()
        )
    );
drop policy if exists "board_tasks_delete_own" on public.board_tasks;
create policy "board_tasks_delete_own" on public.board_tasks
    for delete using (auth.uid() = user_id);

-- ---------------------------------------------------------------------
-- 4. user_progress — Progresso e preferências de nível do usuário
-- ---------------------------------------------------------------------
create table if not exists public.user_progress (
    user_id uuid primary key references auth.users(id) on delete cascade,
    boards_completed integer not null default 0 check (boards_completed >= 0),
    tasks_completed integer not null default 0 check (tasks_completed >= 0),
    total_xp integer not null default 0 check (total_xp >= 0),
    streak_days integer not null default 0 check (streak_days >= 0),
    preferred_sphere_count integer not null default 5 check (preferred_sphere_count between 0 and 10),
    preferred_coherence_strictness text not null default 'MODERATE'
        check (preferred_coherence_strictness in ('LENIENT', 'MODERATE', 'STRICT')),
    preferred_min_area real not null default 0.30
        check (preferred_min_area >= 0.10 and preferred_min_area <= 0.90),
    last_completed_date text,
    created_at timestamptz not null default now(),
    updated_at timestamptz not null default now()
);

alter table public.user_progress
    add column if not exists preferred_coherence_strictness text not null default 'MODERATE';
alter table public.user_progress
    add column if not exists preferred_min_area real not null default 0.30;

do $$
begin
    alter table public.user_progress
        add constraint chk_user_progress_strictness check (preferred_coherence_strictness in ('LENIENT', 'MODERATE', 'STRICT'));
exception when duplicate_object then null;
end $$;

do $$
begin
    alter table public.user_progress
        add constraint chk_user_progress_min_area check (preferred_min_area >= 0.10 and preferred_min_area <= 0.90);
exception when duplicate_object then null;
end $$;

drop trigger if exists trg_user_progress_updated_at on public.user_progress;
create trigger trg_user_progress_updated_at
    before update on public.user_progress
    for each row execute function public.lousa_set_updated_at();

alter table public.user_progress enable row level security;

drop policy if exists "user_progress_select_own" on public.user_progress;
create policy "user_progress_select_own" on public.user_progress
    for select using (auth.uid() = user_id);
drop policy if exists "user_progress_insert_own" on public.user_progress;
create policy "user_progress_insert_own" on public.user_progress
    for insert with check (auth.uid() = user_id);
drop policy if exists "user_progress_update_own" on public.user_progress;
create policy "user_progress_update_own" on public.user_progress
    for update using (auth.uid() = user_id) with check (auth.uid() = user_id);
drop policy if exists "user_progress_delete_own" on public.user_progress;
create policy "user_progress_delete_own" on public.user_progress
    for delete using (auth.uid() = user_id);
