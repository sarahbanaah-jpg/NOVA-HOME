create table if not exists public.nova_beta_releases (
  id uuid primary key default gen_random_uuid(),
  channel text not null default 'beta' check (channel = 'beta'),
  version_name text not null,
  version_code bigint not null check (version_code > 0),
  package_id text not null default 'com.novahome.launcher' check (package_id = 'com.novahome.launcher'),
  storage_path text not null unique,
  sha256 text not null check (sha256 ~ '^[a-fA-F0-9]{64}$'),
  signing_cert_sha256 text not null check (signing_cert_sha256 ~ '^[a-fA-F0-9]{64}$'),
  release_notes text not null default '',
  rollout_percent integer not null default 1 check (rollout_percent between 0 and 100),
  enabled boolean not null default false,
  created_by uuid references auth.users(id),
  created_at timestamptz not null default now()
);
alter table public.nova_beta_releases enable row level security;
revoke all on public.nova_beta_releases from anon, authenticated;
grant select, insert, update, delete on public.nova_beta_releases to service_role;

insert into storage.buckets (id, name, public, file_size_limit, allowed_mime_types)
values ('grimy-beta-apks', 'grimy-beta-apks', false, 209715200, array['application/vnd.android.package-archive'])
on conflict (id) do update set public = false, file_size_limit = excluded.file_size_limit, allowed_mime_types = excluded.allowed_mime_types;
