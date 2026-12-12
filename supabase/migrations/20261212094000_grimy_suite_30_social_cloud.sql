-- GRIMY MOVIES 3.0 social, cloud, and notification foundations.
create schema if not exists private;

create table if not exists public.grimy_profiles (
  id uuid primary key references auth.users(id) on delete cascade,
  username text not null unique check (username ~ '^[a-zA-Z0-9_]{3,24}$'),
  display_name text not null check (char_length(display_name) between 1 and 40),
  created_at timestamptz not null default now()
);
alter table public.grimy_profiles enable row level security;
revoke all on public.grimy_profiles from anon;
grant select, insert, update on public.grimy_profiles to authenticated;
drop policy if exists "Authenticated users can discover profiles" on public.grimy_profiles;
create policy "Authenticated users can discover profiles" on public.grimy_profiles for select to authenticated using (true);
drop policy if exists "Users create their own profile" on public.grimy_profiles;
create policy "Users create their own profile" on public.grimy_profiles for insert to authenticated with check ((select auth.uid()) = id);
drop policy if exists "Users update their own profile" on public.grimy_profiles;
create policy "Users update their own profile" on public.grimy_profiles for update to authenticated using ((select auth.uid()) = id) with check ((select auth.uid()) = id);

create table if not exists public.grimy_friendships (
  id uuid primary key default gen_random_uuid(),
  requester_id uuid not null references auth.users(id) on delete cascade,
  addressee_id uuid not null references auth.users(id) on delete cascade,
  status text not null default 'pending' check (status in ('pending','accepted','declined')),
  created_at timestamptz not null default now(),
  unique(requester_id, addressee_id),
  check (requester_id <> addressee_id)
);
alter table public.grimy_friendships enable row level security;
revoke all on public.grimy_friendships from anon;
grant select, insert on public.grimy_friendships to authenticated;
grant update(status) on public.grimy_friendships to authenticated;
drop policy if exists "Participants can view friendship requests" on public.grimy_friendships;
create policy "Participants can view friendship requests" on public.grimy_friendships for select to authenticated using ((select auth.uid()) in (requester_id, addressee_id));
drop policy if exists "Users can send their own requests" on public.grimy_friendships;
create policy "Users can send their own requests" on public.grimy_friendships for insert to authenticated with check ((select auth.uid()) = requester_id);
drop policy if exists "Addressees can respond to requests" on public.grimy_friendships;
create policy "Addressees can respond to requests" on public.grimy_friendships for update to authenticated using ((select auth.uid()) = addressee_id) with check ((select auth.uid()) = addressee_id);

create table if not exists public.grimy_messages (
  id uuid primary key default gen_random_uuid(),
  sender_id uuid not null references auth.users(id) on delete cascade,
  recipient_id uuid not null references auth.users(id) on delete cascade,
  body text not null check (char_length(body) between 1 and 4000),
  created_at timestamptz not null default now(),
  read_at timestamptz,
  check (sender_id <> recipient_id)
);
create index if not exists grimy_messages_pair_created_idx on public.grimy_messages(sender_id, recipient_id, created_at desc);
alter table public.grimy_messages enable row level security;
revoke all on public.grimy_messages from anon;
grant select, insert on public.grimy_messages to authenticated;
grant update(read_at) on public.grimy_messages to authenticated;
drop policy if exists "Chat participants can read messages" on public.grimy_messages;
create policy "Chat participants can read messages" on public.grimy_messages for select to authenticated using ((select auth.uid()) in (sender_id, recipient_id));
drop policy if exists "Users send messages as themselves" on public.grimy_messages;
create policy "Users send messages as themselves" on public.grimy_messages for insert to authenticated with check (
  (select auth.uid()) = sender_id
  and exists (
    select 1 from public.grimy_friendships f
    where f.status = 'accepted'
      and ((f.requester_id = sender_id and f.addressee_id = recipient_id)
        or (f.requester_id = recipient_id and f.addressee_id = sender_id))
  )
);
drop policy if exists "Recipients mark messages read" on public.grimy_messages;
create policy "Recipients mark messages read" on public.grimy_messages for update to authenticated using ((select auth.uid()) = recipient_id) with check ((select auth.uid()) = recipient_id);

create table if not exists public.grimy_notifications (
  id uuid primary key default gen_random_uuid(),
  user_id uuid not null references auth.users(id) on delete cascade,
  title text not null,
  body text not null,
  kind text not null default 'system',
  created_at timestamptz not null default now(),
  read_at timestamptz
);
create index if not exists grimy_notifications_user_created_idx on public.grimy_notifications(user_id, created_at desc);
alter table public.grimy_notifications enable row level security;
revoke all on public.grimy_notifications from anon;
grant select on public.grimy_notifications to authenticated;
grant update(read_at) on public.grimy_notifications to authenticated;
drop policy if exists "Users read their notifications" on public.grimy_notifications;
create policy "Users read their notifications" on public.grimy_notifications for select to authenticated using ((select auth.uid()) = user_id);
drop policy if exists "Users mark their notifications read" on public.grimy_notifications;
create policy "Users mark their notifications read" on public.grimy_notifications for update to authenticated using ((select auth.uid()) = user_id) with check ((select auth.uid()) = user_id);

create or replace function private.notify_grimy_message()
returns trigger language plpgsql security definer set search_path = ''
as $$
begin
  insert into public.grimy_notifications(user_id, title, body, kind)
  values (new.recipient_id, 'New GRIMY message', left(new.body, 180), 'message');
  return new;
end;
$$;
revoke all on function private.notify_grimy_message() from public, anon, authenticated;
drop trigger if exists grimy_message_notification on public.grimy_messages;
create trigger grimy_message_notification after insert on public.grimy_messages
for each row execute function private.notify_grimy_message();

insert into storage.buckets (id,name,public,file_size_limit,allowed_mime_types)
values ('grimy-cloud','grimy-cloud',false,104857600,array['image/*','audio/*','video/*','application/pdf','text/plain','application/octet-stream'])
on conflict (id) do update set public=false,file_size_limit=104857600,allowed_mime_types=excluded.allowed_mime_types;

drop policy if exists "Users upload to their own GRIMY cloud folder" on storage.objects;
create policy "Users upload to their own GRIMY cloud folder" on storage.objects for insert to authenticated with check (bucket_id='grimy-cloud' and (storage.foldername(name))[1]=(select auth.uid())::text);
drop policy if exists "Users read their own GRIMY cloud files" on storage.objects;
create policy "Users read their own GRIMY cloud files" on storage.objects for select to authenticated using (bucket_id='grimy-cloud' and (storage.foldername(name))[1]=(select auth.uid())::text);
drop policy if exists "Users delete their own GRIMY cloud files" on storage.objects;
create policy "Users delete their own GRIMY cloud files" on storage.objects for delete to authenticated using (bucket_id='grimy-cloud' and (storage.foldername(name))[1]=(select auth.uid())::text);
