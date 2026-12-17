# AMAL — Digital Menu + QR

AMAL (أمل — Hope) is a multi-tenant digital platform for food and hospitality businesses. The first commercial release focuses on Jimma, Ethiopia: digital menus and QR codes.

## Current implementation
- Next.js public marketing page, public menu route and QR Studio in `apps/web`.
- Fastify API in `apps/api` for accounts, sessions, business registration/profile updates, menu category/product create, edit, visibility and delete operations, business branding and product image URLs, and protected platform business approval.
- PostgreSQL schema and migrations in `database/migrations`, including restricted runtime grants, platform admin authorization and an audit log.
- GitHub Actions CI for TypeScript checks, production builds, PostgreSQL-backed email authentication, password recovery, business approval and tenant-isolation tests.

## Local setup
Requirements: Node.js 20.11+, pnpm 10+, and Neon PostgreSQL (or PostgreSQL 15+ for local development and CI).

1. Copy `.env.example` to `.env`. For a deployed API, set `DATABASE_URL` to the pooled Neon connection string (hostname contains `-pooler`) with `sslmode=require`. Use a separate direct connection for migrations.
2. Run `pnpm install`.
3. Apply `database/migrations/0001_initial_schema.sql` using a migration/owner database role.
4. Create a separate restricted runtime role, for example `amal_app`, with no `BYPASSRLS` and no table ownership; apply `database/migrations/0002_runtime_grants.sql` after creating that role.
5. Apply `database/migrations/0003_platform_admin.sql`, `0004_email_auth_tokens.sql`, and `0005_google_signin.sql` as the schema owner.
6. Set `DATABASE_URL` to the restricted runtime role's pooled Neon connection string. Never use the database-owner connection string as the API runtime credential.
7. Configure the SMTP values in `.env` for real verification and password recovery email delivery. Without SMTP, development mode writes the message link to the API log; production requires SMTP.
8. To enable Google sign-in, create a Google OAuth Web client and set the same client ID in `GOOGLE_CLIENT_ID` and `NEXT_PUBLIC_GOOGLE_CLIENT_ID`.
9. Run `pnpm dev`.

Run `pnpm typecheck` and `pnpm build` for validation. The integration suite (`pnpm test`) expects a migrated PostgreSQL database, the restricted runtime role, and a running API.

The web application runs on port 3000 and the API on port 4000. Configure `API_INTERNAL_URL` for server-side web requests.

## Neon deployment notes

- Neon PostgreSQL is the authoritative database provider for AMAL. The application uses the standard PostgreSQL `pg` driver.
- Use a dedicated project and branch for the AMAL MVP; do not reuse old validation branches containing the previous broader AMAL schema.
- Apply migrations with a direct owner connection, then run the API with the restricted `amal_app` role through Neon's pooled endpoint.
- Include `sslmode=require` in the connection string and store credentials only in the hosting provider's secret manager.
- Review region, compute limits, autosuspend, storage, history retention and plan pricing before selecting a production project.

## Security notes
- Passwords are hashed with bcrypt; raw passwords are never stored.
- Email verification uses expiring, one-time tokens. Unverified accounts cannot access business-management endpoints.
- Password recovery uses expiring, one-time tokens and revokes all existing sessions after a successful reset.
- Sessions use random opaque tokens. Only SHA-256 token hashes are stored in PostgreSQL; cookies are HttpOnly and SameSite=Lax.
- Mutating browser requests require a matching Origin header.
- Tenant access is checked against business memberships on the server and reinforced with PostgreSQL row-level security.
- Platform admin access is controlled by the database-owned `app_users.is_platform_admin` flag. To bootstrap the first administrator, create the account normally, then run the following as the database owner (replace the email with the intended administrator):

  ```sql
  update app_users set is_platform_admin=true where email=lower('admin@example.com');
  ```

  Never expose an API endpoint that lets users grant themselves this flag. Admin status changes and business approval actions are recorded in `platform_audit_events`.
- Session cookies are automatically marked `Secure` when `NODE_ENV=production`; local HTTP development uses `COOKIE_SECURE=false`. Always use HTTPS in production. Do not use production credentials in development.
- Google Sign-In is implemented using verified Google ID tokens; configure the same OAuth Web client ID in the API and web environments to enable it.
- Managed file uploads remain future work. The current image fields accept validated external HTTP(S) image URLs; use trusted HTTPS image hosting until managed storage is added.
- Production hosting, SMTP delivery, Google OAuth credentials, backups, monitoring, and security review must be completed before public launch.

## MVP boundaries
Customers browse public menus without accounts. The MVP does not process or hold customer payments and does not include customer ordering or delivery.
