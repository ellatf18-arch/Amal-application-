# AMAL production launch readiness

This checklist is intentionally separate from the code implementation. Do not mark AMAL as commercially launched until every required item is verified in the production environment.

## Product acceptance

- [ ] Register a real business account and verify its email using delivered SMTP mail.
- [ ] Sign in with email/password; confirm an unverified account cannot access the owner workspace.
- [ ] If Google sign-in is enabled, test with the production OAuth Web client ID and exact authorized origins.
- [ ] Create a business, add categories and products, and verify prices are stored in minor currency units (ETB cents).
- [ ] Verify a pending business is not publicly visible.
- [ ] Approve the business from a separately provisioned platform-admin account.
- [ ] Scan a printed QR code with at least two Android phones and verify it opens the public menu in a browser without an app or customer account.
- [ ] Verify hidden categories and unavailable products are not shown publicly.
- [ ] Verify an unrelated business account cannot read or change another tenant's data.
- [ ] Test password recovery, single-use token behavior, expiry, and session revocation.
- [ ] Verify public menus remain readable on a low-bandwidth mobile connection.

## Required production configuration

### Web application

- `NEXT_PUBLIC_SITE_URL=https://amal.et`
- `NEXT_PUBLIC_API_BASE_URL=https://<public-api-host>`
- HTTPS enabled, domain DNS configured, and correct production build deployed.

### API

- `NODE_ENV=production`
- `WEB_ORIGIN=https://amal.et` (exact browser origin; no trailing slash)
- `API_PORT` set by the hosting platform
- `DATABASE_URL` uses a dedicated restricted runtime database role, not the schema owner
- `COOKIE_SECURE=true` (production mode also forces Secure cookies)
- SMTP: `SMTP_HOST`, `SMTP_PORT`, `SMTP_SECURE`, `SMTP_USER`, `SMTP_PASS`, and a verified `EMAIL_FROM`
- Optional Google Identity: same OAuth Web client ID in `GOOGLE_CLIENT_ID` and `NEXT_PUBLIC_GOOGLE_CLIENT_ID`; configure authorized JavaScript origins and verify production callback behavior.

### Database

1. Provision PostgreSQL only after reviewing provider pricing, backups, connection limits, and data location.
2. Apply migrations in order: `0001` through `0005`, using the schema-owner/migration connection.
3. Create a separate runtime role with no `SUPERUSER`, no `BYPASSRLS`, and no ownership of application tables.
4. Apply the runtime grants and verify the role cannot alter schema or read across tenants.
5. Create the first platform administrator account through the normal registration flow, verify its email, then set `is_platform_admin=true` for that exact account using the database owner. Never expose this permission through the public API.
6. Configure automated backups and test a restore before accepting real business data.

## Operational safeguards

- [ ] Configure uptime checks for `/health` and alert on repeated failures.
- [ ] Keep secrets in the hosting provider's secret manager; never commit production credentials.
- [ ] Restrict production database network access and rotate all credentials before launch.
- [ ] Confirm TLS for the web, API, database connections, and SMTP.
- [ ] Establish a support contact and a documented process for business approval, suspension, and account recovery.
- [ ] Review privacy notice, terms of service, data retention, and local legal/tax obligations.
- [ ] Confirm no customer checkout, delivery, or AMAL-held customer payments are exposed in this MVP.
- [ ] Run the full CI workflow against the exact commit selected for release.

## Current known boundaries

- QR generation creates a QR code from a business slug and configured domain; owners should use the dashboard's prefilled QR link.
- Business and product images currently use externally hosted HTTP(S) image URLs. Managed uploads, storage access controls, image transformations, and retention are not implemented.
- Real SMTP delivery and Google sign-in remain disabled until valid provider credentials are configured.
- Production hosting, DNS, database provisioning, monitoring, backups, and restore verification are not performed by repository commits.
- AMAL's initial release is Digital Menu + QR only. Customer ordering, delivery, and payment processing are intentionally outside this MVP.
