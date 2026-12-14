-- NEXORA 4.0: groups, group chat, and expiring status foundation.
create schema if not exists private;

create table if not exists public.grimy_groups (
  id uuid primary key default gen_random_uuid(),
  owner_id uuid not null references auth.users(id) on delete cascade,
  name text not null check (char_length(name) between 2 and 60),
  description text not null default '' check (char_length(description) <= 240),
  visibility text not null default 'public' check (visibility in ('public','private')),
  created_at timestamptz not null default now(),
  updated_at timestamptz not null default now()
);
create index if not exists grimy_groups_created_idx on public.grimy_groups(created_at desc);

create table if not exists public.grimy_group_members (
  group_id uuid not null references public.grimy_groups(id) on delete cascade,
  user_id uuid not null references auth.users(id) on delete cascade,
  role text not null default 'member' check (role in ('owner','admin','member')),
  joined_at timestamptz not null default now(),
  primary key (group_id,user_id)
);
create index if not exists grimy_group_members_user_idx on public.grimy_group_members(user_id,joined_at desc);

create table if not exists public.grimy_group_messages (
  id uuid primary key default gen_random_uuid(),
  group_id uuid not null references public.grimy_groups(id) on delete cascade,
  sender_id uuid not null references auth.users(id) on delete cascade,
  body text not null check (char_length(body) between 1 and 4000),
  created_at timestamptz not null default now()
);
create index if not exists grimy_group_messages_group_created_idx on public.grimy_group_messages(group_id,created_at desc);

create table if not exists public.grimy_statuses (
  id uuid primary key default gen_random_uuid(),
  user_id uuid not null references auth.users(id) on delete cascade,
  content text not null default '' check (char_length(content) <= 700),
  media_path text,
  media_type text not null default 'text' check (media_type in ('text','image','video')),
  created_at timestamptz not null default now(),
  expires_at timestamptz not null default (now() + interval '24 hours'),
  check (char_length(content) > 0 or media_path is not null)
);
create index if not exists grimy_statuses_expiry_idx on public.grimy_statuses(expires_at desc);
create index if not exists grimy_statuses_user_expiry_idx on public.grimy_statuses(user_id,expires_at desc);

alter table public.grimy_groups enable row level security;
alter table public.grimy_group_members enable row level security;
alter table public.grimy_group_messages enable row level security;
alter table public.grimy_statuses enable row level security;
revoke all on public.grimy_groups, public.grimy_group_members, public.grimy_group_messages, public.grimy_statuses from anon;
grant select, insert, update, delete on public.grimy_groups to authenticated;
grant select, insert, delete on public.grimy_group_members to authenticated;
grant select, insert on public.grimy_group_messages to authenticated;
grant select, insert, delete on public.grimy_statuses to authenticated;

-- SECURITY DEFINER is confined to the private schema, checks auth.uid(), and is
-- not executable by PUBLIC/anon. This avoids recursive RLS on group membership.
create or replace function private.is_grimy_group_member(target_group uuid)
returns boolean language sql stable security definer set search_path = ''
as $$
  select exists (
    select 1 from public.grimy_group_members m
    where m.group_id = target_group and m.user_id = (select auth.uid())
  );
$$;
grant usage on schema private to authenticated;
revoke all on function private.is_grimy_group_member(uuid) from public, anon;
grant execute on function private.is_grimy_group_member(uuid) to authenticated;

drop policy if exists "Users can discover public and joined groups" on public.grimy_groups;
create policy "Users can discover public and joined groups" on public.grimy_groups
for select to authenticated using (
  visibility = 'public' or owner_id = (select auth.uid())
  or (select private.is_grimy_group_member(id))
);
drop policy if exists "Users create groups as owner" on public.grimy_groups;
create policy "Users create groups as owner" on public.grimy_groups
for insert to authenticated with check (owner_id = (select auth.uid()));
drop policy if exists "Owners update groups" on public.grimy_groups;
create policy "Owners update groups" on public.grimy_groups
for update to authenticated using (owner_id = (select auth.uid())) with check (owner_id = (select auth.uid()));
drop policy if exists "Owners delete groups" on public.grimy_groups;
create policy "Owners delete groups" on public.grimy_groups
for delete to authenticated using (owner_id = (select auth.uid()));

drop policy if exists "Members see their group roster" on public.grimy_group_members;
create policy "Members see their group roster" on public.grimy_group_members
for select to authenticated using (
  user_id = (select auth.uid()) or (select private.is_grimy_group_member(group_id))
);
drop policy if exists "Owners add group members and users join public groups" on public.grimy_group_members;
create policy "Owners add group members and users join public groups" on public.grimy_group_members
for insert to authenticated with check (
  (user_id = (select auth.uid()) and role = 'member' and exists (
    select 1 from public.grimy_groups g where g.id = group_id and g.visibility = 'public'
  ))
  or exists (
    select 1 from public.grimy_groups g where g.id = group_id and g.owner_id = (select auth.uid())
  )
);
drop policy if exists "Users leave groups and owners remove members" on public.grimy_group_members;
create policy "Users leave groups and owners remove members" on public.grimy_group_members
for delete to authenticated using (
  user_id = (select auth.uid())
  or exists (select 1 from public.grimy_groups g where g.id = group_id and g.owner_id = (select auth.uid()))
);

drop policy if exists "Group members read group messages" on public.grimy_group_messages;
create policy "Group members read group messages" on public.grimy_group_messages
for select to authenticated using ((select private.is_grimy_group_member(group_id)));
drop policy if exists "Group members send messages as themselves" on public.grimy_group_messages;
create policy "Group members send messages as themselves" on public.grimy_group_messages
for insert to authenticated with check (
  sender_id = (select auth.uid()) and (select private.is_grimy_group_member(group_id))
);

drop policy if exists "Users see own and accepted friends active statuses" on public.grimy_statuses;
create policy "Users see own and accepted friends active statuses" on public.grimy_statuses
for select to authenticated using (
  expires_at > now() and (
    user_id = (select auth.uid())
    or exists (
      select 1 from public.grimy_friendships f
      where f.status = 'accepted'
      and ((f.requester_id = (select auth.uid()) and f.addressee_id = grimy_statuses.user_id)
        or (f.addressee_id = (select auth.uid()) and f.requester_id = grimy_statuses.user_id))
    )
  )
);
drop policy if exists "Users publish their own statuses" on public.grimy_statuses;
create policy "Users publish their own statuses" on public.grimy_statuses
for insert to authenticated with check (
  user_id = (select auth.uid())
  and expires_at <= now() + interval '24 hours 5 minutes'
  and expires_at > now()
);
drop policy if exists "Users delete their own statuses" on public.grimy_statuses;
create policy "Users delete their own statuses" on public.grimy_statuses
for delete to authenticated using (user_id = (select auth.uid()));

create or replace function private.notify_grimy_group_message()
returns trigger language plpgsql security definer set search_path = ''
as $$
declare group_name text;
begin
  select g.name into group_name from public.grimy_groups g where g.id = new.group_id;
  insert into public.grimy_notifications(user_id,title,body,kind)
  select m.user_id, 'New message in ' || coalesce(group_name,'your group'), left(new.body,180), 'group_message'
  from public.grimy_group_members m
  where m.group_id = new.group_id and m.user_id <> new.sender_id;
  return new;
end;
$$;
revoke all on function private.notify_grimy_group_message() from public, anon, authenticated;
drop trigger if exists grimy_group_message_notification on public.grimy_group_messages;
create trigger grimy_group_message_notification after insert on public.grimy_group_messages
for each row execute function private.notify_grimy_group_message();

do $$
begin
  if not exists (select 1 from pg_publication_tables where pubname='supabase_realtime' and schemaname='public' and tablename='grimy_group_messages') then
    alter publication supabase_realtime add table public.grimy_group_messages;
  end if;
  if not exists (select 1 from pg_publication_tables where pubname='supabase_realtime' and schemaname='public' and tablename='grimy_notifications') then
    alter publication supabase_realtime add table public.grimy_notifications;
  end if;
end $$;
