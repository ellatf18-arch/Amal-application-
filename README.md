# AMAL — Digital Menu + QR

AMAL (أمل — Hope) is a multi-tenant digital platform for food and hospitality businesses. The first commercial release focuses on Jimma, Ethiopia: digital menus and QR codes.

## Current implementation
- Next.js public marketing page, public menu route and QR Studio in `apps/web`.
- Fastify API in `apps/api` for accounts, sessions, business registration and menu operations.
- PostgreSQL schema and migrations in `database/migrations`.
- GitHub Actions CI for type-checking and builds.

## Local setup
Requirements: Node.js 20.11+, pnpm 10+, PostgreSQL 15+.

1. Copy `.env.example` to `.env` and configure `DATABASE_URL`.
2. Run `pnpm install`.
3. Apply the SQL migration using a migration/owner database role.
4. Configure the application database role as a non-owner with the required table privileges. RLS is not a substitute for a restricted runtime role.
5. Run `pnpm dev`.

The web application runs on port 3000 and the API on port 4000. Configure `API_INTERNAL_URL` for server-side web requests.

## Security notes
- Passwords are hashed with bcrypt; raw passwords are never stored.
- Sessions use random opaque tokens. Only SHA-256 token hashes are stored in PostgreSQL; cookies are HttpOnly and SameSite=Lax.
- Mutating browser requests require a matching Origin header.
- Tenant access is checked against business memberships on the server and reinforced with PostgreSQL row-level security.
- Set `COOKIE_SECURE=true` behind HTTPS. Do not use production credentials in development.
- Email verification, password recovery, Google Sign-In, admin approval workflows and production hardening remain future work.

## MVP boundaries
Customers browse public menus without accounts. The MVP does not process or hold customer payments and does not include customer ordering or delivery.
