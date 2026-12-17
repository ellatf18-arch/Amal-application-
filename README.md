# AMAL — One Intelligent Platform for Every Food and Hospitality Business

AMAL (أمل — Hope) is being built as a multi-tenant platform for food and hospitality businesses, beginning with a revenue-first Digital Menu + QR product for Jimma, Ethiopia.

## MVP scope
- Business digital presence and public mobile menu.
- Menu categories, products, prices, images and availability.
- QR codes that open a public menu URL without an app or customer account.
- Owner dashboard and platform administration, protected by server-side authorization.

Orders, customer payments, delivery, inventory and advanced automation are not part of this first release.

## Technology
- TypeScript monorepo managed with pnpm.
- Next.js web application in `apps/web`.
- Fastify API in `apps/api`.
- PostgreSQL schema and migrations in `database/migrations`.

## Local development
1. Install Node.js 20.11+ and pnpm 10+.
2. Copy `.env.example` to `.env` and set `DATABASE_URL` to a PostgreSQL database you control.
3. Run `pnpm install`.
4. Apply `database/migrations/0001_initial_schema.sql` to the database.
5. Run `pnpm dev` to start the web app and API.

The API currently exposes a health endpoint and a read-only public menu endpoint. Authentication, owner write operations, QR generation and production deployment are subsequent implementation steps. Do not expose owner data or enable write endpoints until authentication and tenant authorization are implemented and tested.

## Project principles
- PostgreSQL is authoritative; tenant boundaries are enforced in database design and server code.
- Never trust a client-supplied business ID as authorization.
- Do not commit credentials or production secrets.
- AMAL does not collect or hold customers' payments; customers pay the business directly using its own supported methods.
- Subscription pricing and production infrastructure costs remain undecided until verified.
