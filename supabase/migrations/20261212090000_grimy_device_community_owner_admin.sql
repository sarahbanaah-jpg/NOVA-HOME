-- Owner-only audit trail for the private Device Community dashboard.
create table if not exists public.grimy_device_admin_audit (
  id bigint generated always as identity primary key,
  action text not null check (action in ('list','delete')),
  installation_id text,
  occurred_at timestamptz not null default now(),
  requester_fingerprint text
);
alter table public.grimy_device_admin_audit enable row level security;
revoke all on public.grimy_device_admin_audit from anon, authenticated;
create index if not exists grimy_device_admin_audit_occurred_at_idx
  on public.grimy_device_admin_audit (occurred_at desc);
