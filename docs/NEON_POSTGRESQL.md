# Neon PostgreSQL setup for AMAL

## Provider decision

Neon PostgreSQL is the authoritative database for the AMAL Digital Menu + QR MVP. The application uses the standard PostgreSQL `pg` driver; no proprietary query layer is required.

## Existing connected Neon project inspected

A read-only inspection found an existing project:

- Project: `amal-clean-validation`
- Project ID: `flat-wave-45431158`
- Region: `aws-us-east-1`
- PostgreSQL version: 18
- Plan: Free
- Default branch: `amal-validation`
- Database: `neondb`
- The default branch currently has no application tables.
- Three non-default validation branches contain a previous, broader AMAL schema. They are validation artifacts and must not be used for the new Digital Menu + QR MVP without a deliberate schema review.

The project currently reports 0.25 CU minimum/maximum compute, immediate auto-suspend, a 1 GiB branch logical-size limit, and six-hour history retention. The project is in US East; assess latency from Ethiopia before choosing it for customer-facing production. These are current observations, not a guarantee of future pricing or capacity.

## Connection configuration

1. Use a dedicated Neon project and branch for the AMAL MVP. Do not connect the application to the old broad validation branches.
2. Copy the **pooled** connection string from Neon Console for the API runtime. Its hostname contains `-pooler`; include `sslmode=require`.
3. Keep a separate **direct** connection string for migrations and database-owner operations.
4. Create a dedicated runtime role named `amal_app`. It must not be a superuser, must not have `BYPASSRLS`, and must not own application tables.
5. Apply migrations `0001_initial_schema.sql` through `0005_google_signin.sql` in numeric order using the migration/owner role. Apply `0002_runtime_grants.sql` only after the `amal_app` role exists.
6. Set the deployed API's `DATABASE_URL` to the pooled `amal_app` connection string, not the owner string.
7. Keep all connection strings and passwords in the hosting platform's secret manager. Never commit real credentials to GitHub, `.env.example`, build logs, or chat.

## Pooling and application behavior

- AMAL uses the Node.js `pg` connection pool. Neon pooled endpoints are compatible with this access pattern.
- The API currently caps its pool at 10 connections.
- Use a direct connection for migrations and operations requiring session-level behavior.
- Validate tenant isolation, transaction-scoped tenant context, authentication sessions, and business approval against the exact Neon branch before release.

## Current status and safety

No production schema has been applied, no database role or password has been created, and no production connection string has been retrieved or stored in the repository. The existing default branch was inspected read-only and is empty. Project and branch selection must be confirmed before any schema migration or application connection is made.

For a Jimma launch, consider a Neon region closer to Ethiopia if a new project is approved and pricing is acceptable. Do not create or upgrade projects until the user has reviewed plan, region, compute limits, retention, and costs.
