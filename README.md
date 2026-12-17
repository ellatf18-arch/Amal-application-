# AMAL — Digital Menu + QR

AMAL (أمل — Hope) is a multi-tenant digital platform for food and hospitality businesses. The first commercial release focuses on Jimma, Ethiopia: digital menus and QR codes.

## Current implementation
- Next.js public marketing page, public menu route and QR Studio in `apps/web`.
- Fastify API in `apps/api` for accounts, sessions, business registration/profile updates, and menu category/product create, edit, visibility and delete operations.
- PostgreSQL schema and migrations in `database/migrations`.
- GitHub Actions CI for TypeScript checks, production builds, PostgreSQL-backed authentication tests and tenant-isolation tests.

## Local setup
Requirements: Node.js 20.11+, pnpm 10+, PostgreSQL 15+.

1. Copy `.env.example` to `.env` and configure `DATABASE_URL`.
2. Run `pnpm install`.
3. Apply `database/migrations/0001_initial_schema.sql` using a migration/owner database role.
4. Create a separate restricted runtime role, for example `amal_app`, with no `BYPASSRLS` and no table ownership; apply `database/migrations/0002_runtime_grants.sql` after creating that role.
5. Set `DATABASE_URL` to the restricted runtime role's connection string.
6. Run `pnpm dev`.

Run `pnpm typecheck` and `pnpm build` for validation. The integration suite (`pnpm test`) expects a migrated PostgreSQL database, the restricted runtime role, and a running API.

The web application runs on port 3000 and the API on port 4000. Configure `API_INTERNAL_URL` for server-side web requests.

## Security notes
- Passwords are hashed with bcrypt; raw passwords are never stored.
- Sessions use random opaque tokens. Only SHA-256 token hashes are stored in PostgreSQL; cookies are HttpOnly and SameSite=Lax.
- Mutating browser requests require a matching Origin header.
- Tenant access is checked against business memberships on the server and reinforced with PostgreSQL row-level security.
- Session cookies are automatically marked `Secure` when `NODE_ENV=production`; local HTTP development uses `COOKIE_SECURE=false`. Always use HTTPS in production. Do not use production credentials in development.
- Email verification, password recovery, Google Sign-In, admin approval workflows, image storage and production hardening remain future work.

## MVP boundaries
Customers browse public menus without accounts. The MVP does not process or hold customer payments and does not include customer ordering or delivery.
