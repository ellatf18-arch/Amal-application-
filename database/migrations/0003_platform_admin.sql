-- AMAL platform administration and business approval.
-- Apply as the schema owner after migrations 0001 and 0002.
alter table app_users add column if not exists is_platform_admin boolean not null default false;

drop policy if exists businesses_read_public_or_member on businesses;
create policy businesses_read_public_or_member on businesses for select using (
  status='active'
  or created_by=nullif(current_setting('app.user_id',true),'')::uuid
  or exists (
    select 1 from business_memberships m
    where m.business_id=businesses.id
      and m.user_id=nullif(current_setting('app.user_id',true),'')::uuid
  )
  or exists (
    select 1 from app_users u
    where u.id=nullif(current_setting('app.user_id',true),'')::uuid
      and u.is_platform_admin=true
  )
);

drop policy if exists businesses_update_managers on businesses;
create policy businesses_update_managers on businesses for update
using (
  exists (
    select 1 from business_memberships m
    where m.business_id=businesses.id
      and m.user_id=nullif(current_setting('app.user_id',true),'')::uuid
      and m.role in ('owner','manager')
  )
  or exists (
    select 1 from app_users u
    where u.id=nullif(current_setting('app.user_id',true),'')::uuid
      and u.is_platform_admin=true
  )
)
with check (
  exists (
    select 1 from business_memberships m
    where m.business_id=businesses.id
      and m.user_id=nullif(current_setting('app.user_id',true),'')::uuid
      and m.role in ('owner','manager')
  )
  or exists (
    select 1 from app_users u
    where u.id=nullif(current_setting('app.user_id',true),'')::uuid
      and u.is_platform_admin=true
  )
);

create table if not exists platform_audit_events (
  id uuid primary key default gen_random_uuid(),
  actor_user_id uuid references app_users(id),
  action varchar(80) not null,
  target_type varchar(80) not null,
  target_id uuid,
  details jsonb not null default '{}'::jsonb,
  created_at timestamptz not null default now()
);
create index if not exists platform_audit_events_created_idx
  on platform_audit_events(created_at desc);
revoke update on app_users from amal_app;
grant insert on platform_audit_events to amal_app;
