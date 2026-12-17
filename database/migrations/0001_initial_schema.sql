-- AMAL foundation schema. Apply with a migration runner or psql.
-- PostgreSQL 15+. Tenant ownership is explicit in every business-owned table.
create extension if not exists pgcrypto;

create type business_status as enum ('pending', 'active', 'suspended', 'archived');

create table businesses (
  id uuid primary key default gen_random_uuid(),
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

create table app_users (
  id uuid primary key default gen_random_uuid(),
  email varchar(320) not null unique,
  password_hash text,
  display_name varchar(160) not null,
  email_verified_at timestamptz,
  created_at timestamptz not null default now(),
  updated_at timestamptz not null default now()
);

create table business_memberships (
  id uuid primary key default gen_random_uuid(),
  business_id uuid not null references businesses(id) on delete cascade,
  user_id uuid not null references app_users(id) on delete cascade,
  role varchar(24) not null check (role in ('owner', 'manager', 'editor', 'viewer')),
  created_at timestamptz not null default now(),
  unique (business_id, user_id)
);
create index business_memberships_user_idx on business_memberships(user_id, business_id);

create table menu_categories (
  id uuid primary key default gen_random_uuid(),
  business_id uuid not null references businesses(id) on delete cascade,
  name varchar(100) not null,
  description text,
  sort_order integer not null default 0,
  is_visible boolean not null default true,
  created_at timestamptz not null default now(),
  updated_at timestamptz not null default now(),
  unique (business_id, id),
  unique (business_id, name)
);
create index menu_categories_business_order_idx on menu_categories(business_id, sort_order);

create table menu_products (
  id uuid primary key default gen_random_uuid(),
  business_id uuid not null references businesses(id) on delete cascade,
  category_id uuid not null,
  name varchar(160) not null,
  description text,
  price_minor integer not null check (price_minor >= 0),
  image_url text,
  is_available boolean not null default true,
  sort_order integer not null default 0,
  created_at timestamptz not null default now(),
  updated_at timestamptz not null default now(),
  constraint menu_products_category_tenant_fk
    foreign key (business_id, category_id)
    references menu_categories(business_id, id) on delete cascade
);
create index menu_products_business_category_idx on menu_products(business_id, category_id, sort_order);

-- RLS policies are fail-closed for memberships and tenant-scoped for public menu reads.
-- The API must set app.user_id transaction-locally after authenticating a user before
-- it performs any membership lookup. Never accept this setting from an untrusted client.
alter table business_memberships enable row level security;
alter table menu_categories enable row level security;
alter table menu_products enable row level security;

create policy membership_self_read on business_memberships
  for select
  using (user_id = nullif(current_setting('app.user_id', true), '')::uuid);

create policy public_read_visible_categories on menu_categories
  for select
  using (
    is_visible and exists (
      select 1 from businesses b
      where b.id = menu_categories.business_id and b.status = 'active'
    )
  );

create policy public_read_available_products on menu_products
  for select
  using (
    is_available and exists (
      select 1 from businesses b
      join menu_categories c on c.business_id = b.id
      where b.id = menu_products.business_id
        and c.id = menu_products.category_id
        and b.status = 'active'
        and c.is_visible = true
    )
  );

-- No owner write policies are defined in this foundation migration. Add them only
-- after authenticated sessions, transaction-scoped app.user_id, role checks and
-- cross-tenant authorization tests are in place.
