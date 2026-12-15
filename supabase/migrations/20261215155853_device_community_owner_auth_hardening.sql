create table if not exists public.grimy_device_owner_login_attempts (
  ip_hash text primary key check (length(ip_hash) = 64),
  window_started_at timestamptz not null default now(),
  attempts integer not null default 0 check (attempts >= 0),
  locked_until timestamptz
);
alter table public.grimy_device_owner_login_attempts enable row level security;
revoke all on public.grimy_device_owner_login_attempts from anon, authenticated;
grant all on public.grimy_device_owner_login_attempts to service_role;

drop policy if exists directory_read_authenticated on public.device_directory;

create index if not exists grimy_device_owner_sessions_expires_idx
  on public.grimy_device_owner_sessions (expires_at);

create or replace function public.grimy_device_owner_login_guard(p_ip_hash text, p_success boolean default false)
returns boolean
language plpgsql
security definer
set search_path = pg_catalog, public
as $$
declare
  attempt_row public.grimy_device_owner_login_attempts%rowtype;
begin
  if p_ip_hash is null or length(p_ip_hash) <> 64 then
    return true;
  end if;
  if p_success then
    delete from public.grimy_device_owner_login_attempts where ip_hash = p_ip_hash;
    return false;
  end if;
  insert into public.grimy_device_owner_login_attempts(ip_hash, window_started_at, attempts)
  values (p_ip_hash, now(), 0)
  on conflict (ip_hash) do nothing;
  select * into attempt_row
  from public.grimy_device_owner_login_attempts
  where ip_hash = p_ip_hash
  for update;
  if attempt_row.locked_until is not null and attempt_row.locked_until > now() then
    return true;
  end if;
  if attempt_row.window_started_at < now() - interval '15 minutes' then
    update public.grimy_device_owner_login_attempts
       set window_started_at = now(), attempts = 1, locked_until = null
     where ip_hash = p_ip_hash;
    return false;
  end if;
  if attempt_row.attempts >= 4 then
    update public.grimy_device_owner_login_attempts
       set attempts = attempts + 1, locked_until = now() + interval '15 minutes'
     where ip_hash = p_ip_hash;
    return true;
  end if;
  update public.grimy_device_owner_login_attempts
     set attempts = attempts + 1
   where ip_hash = p_ip_hash;
  return false;
end;
$$;
revoke all on function public.grimy_device_owner_login_guard(text, boolean) from public, anon, authenticated;
grant execute on function public.grimy_device_owner_login_guard(text, boolean) to service_role;
