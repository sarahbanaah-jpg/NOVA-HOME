create table if not exists public.nexora_push_tokens (
  id uuid primary key default gen_random_uuid(),
  user_id uuid not null references auth.users(id) on delete cascade,
  fcm_token text not null unique,
  platform text not null default 'android' check (platform = 'android'),
  device_label text not null default 'Android device',
  created_at timestamptz not null default now(),
  updated_at timestamptz not null default now()
);
create index if not exists nexora_push_tokens_user_id_idx on public.nexora_push_tokens(user_id);
alter table public.nexora_push_tokens enable row level security;
grant select, insert, update, delete on public.nexora_push_tokens to authenticated;
create policy "Users can read their own push tokens" on public.nexora_push_tokens for select to authenticated using ((select auth.uid()) = user_id);
create policy "Users can register their own push tokens" on public.nexora_push_tokens for insert to authenticated with check ((select auth.uid()) = user_id);
create policy "Users can update their own push tokens" on public.nexora_push_tokens for update to authenticated using ((select auth.uid()) = user_id) with check ((select auth.uid()) = user_id);
create policy "Users can remove their own push tokens" on public.nexora_push_tokens for delete to authenticated using ((select auth.uid()) = user_id);
