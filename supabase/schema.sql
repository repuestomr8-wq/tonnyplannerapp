-- Tonny Planner - Initial Supabase Schema (Offline-First Cloud Backup)
-- Apply this migration via Supabase Dashboard SQL Editor or Supabase CLI.
-- Security rules:
--   * Every user-scoped table enables Row Level Security (RLS).
--   * Policies target `TO authenticated` and check `(select auth.uid()) = user_id`.
--   * UPDATE policies always define both USING and WITH CHECK.
--   * No OAuth tokens, refresh tokens, or service_role keys are stored in client tables.

create extension if not exists pgcrypto;

-- ---------------------------------------------------------------------------
-- Shared trigger function for updated_at (SECURITY INVOKER, empty search_path)
-- ---------------------------------------------------------------------------
create or replace function public.handle_updated_at()
returns trigger
language plpgsql
security invoker
set search_path = ''
as $$
begin
  new.updated_at = timezone('utc', now());
  return new;
end;
$$;

-- ---------------------------------------------------------------------------
-- 1. User Profile, Onboarding, Preferences & XP Backup
--    Mirrors: UserProfileState, UserPreferences, OnboardingAnswers, StoredXpStats
-- ---------------------------------------------------------------------------
create table if not exists public.user_profiles (
  user_id uuid primary key references auth.users (id) on delete cascade,
  display_name text not null default 'Explorador Tonny',
  email text not null default '',

  -- OnboardingAnswers
  onboarding_completed boolean not null default false,
  main_goal text not null default '',
  daily_minutes integer not null default 15 check (daily_minutes >= 1 and daily_minutes <= 480),
  capture_preference text not null default '',
  discovery_source text not null default '',

  -- UserPreferences
  use_24_hour_format boolean not null default true,
  voice_auto_listen_enabled boolean not null default true,
  morning_bonus_tips_enabled boolean not null default true,
  calendar_notifications_enabled boolean not null default false,

  -- Focus & StoredXpStats
  focused_minutes_bonus integer not null default 0 check (focused_minutes_bonus >= 0),
  total_xp integer not null default 0 check (total_xp >= 0),
  xp_initialized boolean not null default false,
  last_habit_reset_date date null,
  archived_morning_completions integer not null default 0 check (archived_morning_completions >= 0),
  archived_base_completions integer not null default 0 check (archived_base_completions >= 0),
  archived_morning_xp integer not null default 0 check (archived_morning_xp >= 0),
  archived_base_xp integer not null default 0 check (archived_base_xp >= 0),

  created_at timestamptz not null default timezone('utc', now()),
  updated_at timestamptz not null default timezone('utc', now())
);

drop trigger if exists trg_user_profiles_updated_at on public.user_profiles;
create trigger trg_user_profiles_updated_at
  before update on public.user_profiles
  for each row execute function public.handle_updated_at();

alter table public.user_profiles enable row level security;

drop policy if exists "user_profiles_select_own" on public.user_profiles;
create policy "user_profiles_select_own"
  on public.user_profiles for select
  to authenticated
  using ((select auth.uid()) = user_id);

drop policy if exists "user_profiles_insert_own" on public.user_profiles;
create policy "user_profiles_insert_own"
  on public.user_profiles for insert
  to authenticated
  with check ((select auth.uid()) = user_id);

drop policy if exists "user_profiles_update_own" on public.user_profiles;
create policy "user_profiles_update_own"
  on public.user_profiles for update
  to authenticated
  using ((select auth.uid()) = user_id)
  with check ((select auth.uid()) = user_id);

drop policy if exists "user_profiles_delete_own" on public.user_profiles;
create policy "user_profiles_delete_own"
  on public.user_profiles for delete
  to authenticated
  using ((select auth.uid()) = user_id);

-- ---------------------------------------------------------------------------
-- 2. Calendar Items (Tasks & Habits + CalendarSyncRecord metadata)
--    Mirrors: TaskOrHabit + CalendarSyncRecord
--    Existing field names preserved:
--      localId -> local_id
--      googleEventId -> google_event_id
--      calendarId -> calendar_id
--      etag -> etag
--      updatedAt -> updated_at
--      origin -> origin ('LOCAL' | 'GOOGLE')
--      syncStatus -> sync_status ('PENDING' | 'SYNCED' | 'CONFLICT' | 'ERROR')
--      syncToken -> sync_token
-- ---------------------------------------------------------------------------
create table if not exists public.calendar_items (
  id uuid primary key default gen_random_uuid(),
  user_id uuid not null references auth.users (id) on delete cascade,

  -- TaskOrHabit fields
  local_id text not null,
  title text not null check (char_length(trim(title)) > 0),
  type text not null default 'task' check (type in ('task', 'habit')),
  scheduled_date date not null,
  start_time text null, -- HH:mm
  end_time text null,   -- HH:mm
  completed boolean not null default false,
  completed_at timestamptz null,
  xp_awarded integer not null default 0 check (xp_awarded >= 0),
  deleted_at timestamptz null, -- soft delete tombstone for offline sync

  -- CalendarSyncRecord metadata
  google_event_id text null,
  calendar_id text null,
  etag text null,
  origin text not null default 'LOCAL' check (origin in ('LOCAL', 'GOOGLE')),
  sync_status text not null default 'PENDING' check (sync_status in ('PENDING', 'SYNCED', 'CONFLICT', 'ERROR')),
  sync_token text null,

  created_at timestamptz not null default timezone('utc', now()),
  updated_at timestamptz not null default timezone('utc', now()),

  constraint calendar_items_user_local_id_uniq unique (user_id, local_id)
);

create index if not exists idx_calendar_items_user_date
  on public.calendar_items (user_id, scheduled_date);

create index if not exists idx_calendar_items_user_google_event
  on public.calendar_items (user_id, google_event_id)
  where google_event_id is not null;

create index if not exists idx_calendar_items_user_sync_status
  on public.calendar_items (user_id, sync_status);

drop trigger if exists trg_calendar_items_updated_at on public.calendar_items;
create trigger trg_calendar_items_updated_at
  before update on public.calendar_items
  for each row execute function public.handle_updated_at();

alter table public.calendar_items enable row level security;

drop policy if exists "calendar_items_select_own" on public.calendar_items;
create policy "calendar_items_select_own"
  on public.calendar_items for select
  to authenticated
  using ((select auth.uid()) = user_id);

drop policy if exists "calendar_items_insert_own" on public.calendar_items;
create policy "calendar_items_insert_own"
  on public.calendar_items for insert
  to authenticated
  with check ((select auth.uid()) = user_id);

drop policy if exists "calendar_items_update_own" on public.calendar_items;
create policy "calendar_items_update_own"
  on public.calendar_items for update
  to authenticated
  using ((select auth.uid()) = user_id)
  with check ((select auth.uid()) = user_id);

drop policy if exists "calendar_items_delete_own" on public.calendar_items;
create policy "calendar_items_delete_own"
  on public.calendar_items for delete
  to authenticated
  using ((select auth.uid()) = user_id);

-- ---------------------------------------------------------------------------
-- 3. Calendar Sync State (per-user / per-calendar cursor & connection state)
--    Mirrors: CalendarSyncUiState
-- ---------------------------------------------------------------------------
create table if not exists public.calendar_sync_state (
  id uuid primary key default gen_random_uuid(),
  user_id uuid not null references auth.users (id) on delete cascade,
  calendar_id text not null default 'primary',
  is_enabled boolean not null default false,
  connection_state text not null default 'DISCONNECTED'
    check (connection_state in ('DISCONNECTED', 'SYNCING', 'CONNECTED', 'ERROR')),
  sync_token text null, -- Google Calendar incremental sync cursor (NOT an OAuth token)
  last_synced_at timestamptz null,
  last_error text null,

  created_at timestamptz not null default timezone('utc', now()),
  updated_at timestamptz not null default timezone('utc', now()),

  constraint calendar_sync_state_user_calendar_uniq unique (user_id, calendar_id)
);

create index if not exists idx_calendar_sync_state_user
  on public.calendar_sync_state (user_id);

drop trigger if exists trg_calendar_sync_state_updated_at on public.calendar_sync_state;
create trigger trg_calendar_sync_state_updated_at
  before update on public.calendar_sync_state
  for each row execute function public.handle_updated_at();

alter table public.calendar_sync_state enable row level security;

drop policy if exists "calendar_sync_state_select_own" on public.calendar_sync_state;
create policy "calendar_sync_state_select_own"
  on public.calendar_sync_state for select
  to authenticated
  using ((select auth.uid()) = user_id);

drop policy if exists "calendar_sync_state_insert_own" on public.calendar_sync_state;
create policy "calendar_sync_state_insert_own"
  on public.calendar_sync_state for insert
  to authenticated
  with check ((select auth.uid()) = user_id);

drop policy if exists "calendar_sync_state_update_own" on public.calendar_sync_state;
create policy "calendar_sync_state_update_own"
  on public.calendar_sync_state for update
  to authenticated
  using ((select auth.uid()) = user_id)
  with check ((select auth.uid()) = user_id);

drop policy if exists "calendar_sync_state_delete_own" on public.calendar_sync_state;
create policy "calendar_sync_state_delete_own"
  on public.calendar_sync_state for delete
  to authenticated
  using ((select auth.uid()) = user_id);

-- ---------------------------------------------------------------------------
-- 4. Explicit Data API Grants (no anonymous access to private user tables)
-- ---------------------------------------------------------------------------
revoke all on public.user_profiles from anon;
revoke all on public.calendar_items from anon;
revoke all on public.calendar_sync_state from anon;

grant usage on schema public to authenticated;
grant select, insert, update, delete on public.user_profiles to authenticated;
grant select, insert, update, delete on public.calendar_items to authenticated;
grant select, insert, update, delete on public.calendar_sync_state to authenticated;
