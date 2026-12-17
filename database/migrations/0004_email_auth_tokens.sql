-- One-time email verification and password recovery tokens.
create table if not exists email_action_tokens (
  id uuid primary key default gen_random_uuid(),
  user_id uuid not null references app_users(id) on delete cascade,
  purpose varchar(32) not null check (purpose in ('email_verification','password_reset')),
  token_hash char(64) not null unique,
  expires_at timestamptz not null,
  consumed_at timestamptz,
  created_at timestamptz not null default now()
);
create index if not exists email_action_tokens_user_purpose_idx
  on email_action_tokens(user_id,purpose,created_at desc);
create index if not exists email_action_tokens_expiry_idx
  on email_action_tokens(expires_at);
grant select, insert, update, delete on email_action_tokens to amal_app;
grant update (email_verified_at,password_hash,updated_at) on app_users to amal_app;
