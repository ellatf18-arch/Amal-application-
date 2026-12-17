-- AMAL MVP schema — PostgreSQL 15+
create extension if not exists pgcrypto;
create type business_status as enum ('pending','active','suspended','archived');

create table app_users (
  id uuid primary key default gen_random_uuid(),
  email varchar(320) not null unique,
  password_hash text not null,
  display_name varchar(160) not null,
  email_verified_at timestamptz,
  created_at timestamptz not null default now(),
  updated_at timestamptz not null default now(),
  constraint app_users_email_lowercase check (email=lower(email))
);
create table auth_sessions (
  id uuid primary key default gen_random_uuid(),
  user_id uuid not null references app_users(id) on delete cascade,
  token_hash char(64) not null unique,
  expires_at timestamptz not null,
  created_at timestamptz not null default now(),
  last_seen_at timestamptz not null default now()
);
create index auth_sessions_user_idx on auth_sessions(user_id);
create index auth_sessions_expiry_idx on auth_sessions(expires_at);

create table businesses (
  id uuid primary key default gen_random_uuid(),
  created_by uuid not null references app_users(id),
  name varchar(160) not null,
  slug varchar(80) not null unique,
  description text,
  logo_url text,
  cover_url text,
  phone varchar(40),
  address text,
  currency char(3) not null default 'ETB',
  status business_status not null default 'pending',
  created_at timestamptz not null default now(),
  updated_at timestamptz not null default now(),
  constraint businesses_slug_format check (slug ~ '^[a-z0-9]+(-[a-z0-9]+)*$')
);
create table business_memberships (
  id uuid primary key default gen_random_uuid(),
  business_id uuid not null references businesses(id) on delete cascade,
  user_id uuid not null references app_users(id) on delete cascade,
  role varchar(24) not null check (role in ('owner','manager','editor','viewer')),
  created_at timestamptz not null default now(),
  unique (business_id,user_id)
);
create index business_memberships_user_idx on business_memberships(user_id,business_id);

create table menu_categories (
  id uuid primary key default gen_random_uuid(),
  business_id uuid not null references businesses(id) on delete cascade,
  name varchar(100) not null,
  description text,
  sort_order integer not null default 0,
  is_visible boolean not null default true,
  created_at timestamptz not null default now(),
  updated_at timestamptz not null default now(),
  unique (business_id,id),
  unique (business_id,name)
);
create index menu_categories_business_order_idx on menu_categories(business_id,sort_order);

create table menu_products (
  id uuid primary key default gen_random_uuid(),
  business_id uuid not null references businesses(id) on delete cascade,
  category_id uuid not null,
  name varchar(160) not null,
  description text,
  price_minor integer not null check (price_minor>=0),
  image_url text,
  is_available boolean not null default true,
  sort_order integer not null default 0,
  created_at timestamptz not null default now(),
  updated_at timestamptz not null default now(),
  constraint menu_products_category_tenant_fk foreign key (business_id,category_id)
    references menu_categories(business_id,id) on delete cascade
);
create index menu_products_business_category_idx on menu_products(business_id,category_id,sort_order);

-- Application context is set transaction-locally by the API after session validation.
alter table businesses enable row level security;
alter table businesses force row level security;
alter table business_memberships enable row level security;
alter table business_memberships force row level security;
alter table menu_categories enable row level security;
alter table menu_categories force row level security;
alter table menu_products enable row level security;
alter table menu_products force row level security;

create policy businesses_read_public_or_member on businesses for select using (
  status='active' or created_by=nullif(current_setting('app.user_id',true),'')::uuid or exists (
    select 1 from business_memberships m where m.business_id=businesses.id
      and m.user_id=nullif(current_setting('app.user_id',true),'')::uuid
  )
);
create policy businesses_insert_creator on businesses for insert
with check (created_by=nullif(current_setting('app.user_id',true),'')::uuid);
create policy businesses_update_managers on businesses for update
using (exists (select 1 from business_memberships m where m.business_id=businesses.id
  and m.user_id=nullif(current_setting('app.user_id',true),'')::uuid and m.role in ('owner','manager')))
with check (exists (select 1 from business_memberships m where m.business_id=businesses.id
  and m.user_id=nullif(current_setting('app.user_id',true),'')::uuid and m.role in ('owner','manager')));

create policy memberships_read_self on business_memberships for select
using (user_id=nullif(current_setting('app.user_id',true),'')::uuid);
create policy memberships_insert_creator_owner on business_memberships for insert
with check (user_id=nullif(current_setting('app.user_id',true),'')::uuid and role='owner'
  and exists (select 1 from businesses b where b.id=business_id
    and b.created_by=nullif(current_setting('app.user_id',true),'')::uuid));

create policy categories_read_public_or_member on menu_categories for select using (
  (is_visible and exists (select 1 from businesses b where b.id=business_id and b.status='active'))
  or exists (select 1 from business_memberships m where m.business_id=business_id
    and m.user_id=nullif(current_setting('app.user_id',true),'')::uuid)
);
create policy categories_member_write on menu_categories for all
using (exists (select 1 from business_memberships m where m.business_id=business_id
  and m.user_id=nullif(current_setting('app.user_id',true),'')::uuid and m.role in ('owner','manager','editor')))
with check (exists (select 1 from business_memberships m where m.business_id=business_id
  and m.user_id=nullif(current_setting('app.user_id',true),'')::uuid and m.role in ('owner','manager','editor')));

create policy products_read_public_or_member on menu_products for select using (
  (is_available and exists (select 1 from businesses b join menu_categories c on c.business_id=b.id
    where b.id=business_id and c.id=category_id and b.status='active' and c.is_visible=true))
  or exists (select 1 from business_memberships m where m.business_id=business_id
    and m.user_id=nullif(current_setting('app.user_id',true),'')::uuid)
);
create policy products_member_write on menu_products for all
using (exists (select 1 from business_memberships m where m.business_id=business_id
  and m.user_id=nullif(current_setting('app.user_id',true),'')::uuid and m.role in ('owner','manager','editor')))
with check (exists (select 1 from business_memberships m where m.business_id=business_id
  and m.user_id=nullif(current_setting('app.user_id',true),'')::uuid and m.role in ('owner','manager','editor')));

-- Run migrations with a schema-owner role. The runtime connection must use a separate
-- non-owner role without BYPASSRLS. Grant that role only required table privileges.
