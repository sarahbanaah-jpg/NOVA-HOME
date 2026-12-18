-- NEXORA browser chat shares the existing authenticated GRIMY/NEXORA
-- private-message tables. No service-role key is exposed to the browser.
-- Existing RLS policies on grimy_messages continue to enforce accepted contacts.

do $$
begin
  if not exists (
    select 1 from pg_publication_tables
    where pubname = 'supabase_realtime'
      and schemaname = 'public'
      and tablename = 'grimy_messages'
  ) then
    alter publication supabase_realtime add table public.grimy_messages;
  end if;

  if not exists (
    select 1 from pg_publication_tables
    where pubname = 'supabase_realtime'
      and schemaname = 'public'
      and tablename = 'grimy_notifications'
  ) then
    alter publication supabase_realtime add table public.grimy_notifications;
  end if;
end
$$;
