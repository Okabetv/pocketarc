-- "Players online now" counter (applied on the gram-the-gap project, 18/12/2026).
-- One row per running copy of the app, keyed by a random id made at each app
-- start (never stored on the phone, not linked to error reports).
-- No IP, phone model or other data is kept; rows older than 3 hours are deleted.
create table if not exists retrodex.presence (
  session_id uuid primary key,
  in_game boolean not null default false,
  last_seen timestamptz not null default now()
);
alter table retrodex.presence enable row level security;
revoke all on retrodex.presence from anon, authenticated;

-- In the app: seen in the last 150 s (heartbeat every 60 s).
-- In a game: the app is paused while the game runs, so a game counts for up
-- to 3 hours from its start unless the app says it is back.
create or replace function public.retrodex_online()
returns jsonb language sql stable security definer set search_path to '' as $$
  select jsonb_build_object(
    'online', count(*) filter (where (not p.in_game and p.last_seen > now() - interval '150 seconds')
                                  or (p.in_game and p.last_seen > now() - interval '3 hours')),
    'playing', count(*) filter (where p.in_game and p.last_seen > now() - interval '3 hours'))
  from retrodex.presence p;
$$;

create or replace function public.retrodex_heartbeat(session_id uuid, in_game boolean default false)
returns jsonb language plpgsql security definer set search_path to '' as $$
begin
  if session_id is null then
    raise exception 'invalid session';
  end if;
  -- Flood limit: ignore new sessions past 5000 live rows.
  if exists (select 1 from retrodex.presence p where p.session_id = retrodex_heartbeat.session_id)
     or (select count(*) from retrodex.presence) < 5000 then
    insert into retrodex.presence as p (session_id, in_game, last_seen)
    values (retrodex_heartbeat.session_id, coalesce(retrodex_heartbeat.in_game, false), now())
    on conflict on constraint presence_pkey
    do update set in_game = excluded.in_game, last_seen = now();
  end if;
  return public.retrodex_online();
end;
$$;

-- Leaving the app: remove the row at once.
create or replace function public.retrodex_bye(session_id uuid)
returns void language sql security definer set search_path to '' as $$
  delete from retrodex.presence p where p.session_id = retrodex_bye.session_id;
$$;

revoke execute on function public.retrodex_online(), public.retrodex_heartbeat(uuid, boolean), public.retrodex_bye(uuid) from public;
grant execute on function public.retrodex_online(), public.retrodex_heartbeat(uuid, boolean), public.retrodex_bye(uuid) to anon, authenticated;

select cron.schedule('retrodex-presence-cleanup', '*/15 * * * *',
  $$delete from retrodex.presence where last_seen < now() - interval '3 hours'$$);

-- 18/12/2026 (for 0.2.15): "live" sessions. From 0.2.15 the engine sends
-- heartbeats during a game (live = true), so those count only while seen in
-- the last 150 s. Older apps' games still count for up to 3 hours.
alter table retrodex.presence add column if not exists live boolean not null default false;

create or replace function public.retrodex_online()
returns jsonb language sql stable security definer set search_path to '' as $$
  with c as (
    select p.in_game,
           (p.last_seen > now() - interval '150 seconds')
           or (p.in_game and not p.live and p.last_seen > now() - interval '3 hours') as counted
    from retrodex.presence p)
  select jsonb_build_object(
    'online', count(*) filter (where c.counted),
    'playing', count(*) filter (where c.counted and c.in_game))
  from c;
$$;

drop function if exists public.retrodex_heartbeat(uuid, boolean);
create or replace function public.retrodex_heartbeat(session_id uuid, in_game boolean default false, live boolean default false)
returns jsonb language plpgsql security definer set search_path to '' as $$
begin
  if session_id is null then
    raise exception 'invalid session';
  end if;
  if exists (select 1 from retrodex.presence p where p.session_id = retrodex_heartbeat.session_id)
     or (select count(*) from retrodex.presence) < 5000 then
    insert into retrodex.presence as p (session_id, in_game, live, last_seen)
    values (retrodex_heartbeat.session_id, coalesce(retrodex_heartbeat.in_game, false),
            coalesce(retrodex_heartbeat.live, false), now())
    on conflict on constraint presence_pkey
    do update set in_game = excluded.in_game, live = excluded.live, last_seen = now();
  end if;
  return public.retrodex_online();
end;
$$;

revoke execute on function public.retrodex_heartbeat(uuid, boolean, boolean) from public;
grant execute on function public.retrodex_heartbeat(uuid, boolean, boolean) to anon, authenticated;
