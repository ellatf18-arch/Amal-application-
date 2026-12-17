# AMAL architecture — first implementation

## Product boundary
The first commercial release is Digital Menu + QR. Public visitors can view an active business menu without registration. Business owners will manage their own business profile and menu after secure authentication is implemented.

## Runtime
- Web: Next.js App Router, TypeScript, responsive mobile-first UI.
- API: Fastify, TypeScript, Zod request validation, PostgreSQL through node-postgres.
- Database: PostgreSQL migrations in database/migrations.
- Package management: pnpm workspaces.

## Tenant model
A business is the tenant boundary. Users receive access through business_memberships. Menu categories and products carry business_id. Products use a composite foreign key to ensure their category belongs to the same business. Authorization must be checked server-side from the authenticated membership, never from a business ID supplied by the browser.

RLS is enabled on membership and menu tables. Do not treat enabled RLS without policies and transaction-scoped identity as a completed security implementation. Before adding write routes, implement authenticated sessions, role checks, RLS policies, and isolation tests.

## Public menu
GET /v1/public/menus/:slug returns only public business fields and visible categories with available products. It does not expose memberships, account details, internal analytics or subscription information.

## Not in this first commit
Authentication, owner CRUD, image upload, QR generation/download, billing, orders, customer payment collection, delivery and production deployment. These are intentionally not represented as completed features.
