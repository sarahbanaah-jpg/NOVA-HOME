create or replace function public.grimy_device_community_stats()
returns table (
  manufacturer text,
  model text,
  device_count bigint
)
language sql
stable
set search_path = pg_catalog, public
as $$
  select
    coalesce(nullif(trim(d.manufacturer), ''), 'Unknown') as manufacturer,
    coalesce(nullif(trim(d.model), ''), 'Android device') as model,
    count(*)::bigint as device_count
  from public.device_directory d
  where d.last_seen >= now() - interval '90 days'
  group by 1, 2
  order by count(*) desc, 1 asc, 2 asc;
$$;

revoke all on function public.grimy_device_community_stats() from public, anon, authenticated;
grant execute on function public.grimy_device_community_stats() to service_role;
