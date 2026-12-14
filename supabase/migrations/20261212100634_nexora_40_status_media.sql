-- NEXORA 4.0: private image/video status media.
insert into storage.buckets (id,name,public,file_size_limit,allowed_mime_types)
values ('nexora-statuses','nexora-statuses',false,52428800,array['image/*','video/*'])
on conflict (id) do update
set public=false,file_size_limit=52428800,allowed_mime_types=excluded.allowed_mime_types;

drop policy if exists "Users upload their own NEXORA status media" on storage.objects;
create policy "Users upload their own NEXORA status media"
on storage.objects for insert to authenticated
with check (
  bucket_id='nexora-statuses'
  and (storage.foldername(name))[1]=(select auth.uid())::text
);

drop policy if exists "Contacts read active NEXORA status media" on storage.objects;
create policy "Contacts read active NEXORA status media"
on storage.objects for select to authenticated
using (
  bucket_id='nexora-statuses'
  and exists (
    select 1 from public.grimy_statuses s
    where s.media_path=storage.objects.name
      and s.expires_at > now()
      and (
        s.user_id=(select auth.uid())
        or exists (
          select 1 from public.grimy_friendships f
          where f.status='accepted'
            and ((f.requester_id=(select auth.uid()) and f.addressee_id=s.user_id)
              or (f.addressee_id=(select auth.uid()) and f.requester_id=s.user_id))
        )
      )
  )
);

drop policy if exists "Users delete their own NEXORA status media" on storage.objects;
create policy "Users delete their own NEXORA status media"
on storage.objects for delete to authenticated
using (
  bucket_id='nexora-statuses'
  and (storage.foldername(name))[1]=(select auth.uid())::text
);
