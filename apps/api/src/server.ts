import "dotenv/config";
import { createHash, randomBytes } from "node:crypto";
import Fastify, { type FastifyReply, type FastifyRequest } from "fastify";
import cookie from "@fastify/cookie";
import cors from "@fastify/cors";
import rateLimit from "@fastify/rate-limit";
import bcrypt from "bcryptjs";
import nodemailer from "nodemailer";
import { OAuth2Client } from "google-auth-library";
import pg from "pg";
import { z } from "zod";

const app = Fastify({ logger: true, trustProxy: false, bodyLimit: 1_048_576 });
const pool = process.env.DATABASE_URL
  ? new pg.Pool({ connectionString: process.env.DATABASE_URL, max: 10, idleTimeoutMillis: 30_000 })
  : null;
const port = Number(process.env.API_PORT ?? 4000);
const webOrigin = process.env.WEB_ORIGIN ?? "http://localhost:3000";
const cookieName = "amal_session";
const cookieSecure = process.env.NODE_ENV === "production" || process.env.COOKIE_SECURE === "true";
const sessionDays = 14;

await app.register(cookie);
await app.register(cors, { origin: webOrigin, credentials: true, methods: ["GET", "POST", "PATCH", "DELETE", "OPTIONS"] });
await app.register(rateLimit, { max: 120, timeWindow: "1 minute" });

app.addHook("preHandler", async (request, reply) => {
  if (["POST", "PUT", "PATCH", "DELETE"].includes(request.method) && request.url.startsWith("/v1/")) {
    if (request.headers.origin !== webOrigin) {
      return reply.code(403).send({ error: "Request origin is not allowed" });
    }
  }
});

type AuthUser = { id: string; email: string; displayName: string; isPlatformAdmin: boolean; emailVerified: boolean };
type DbClient = pg.PoolClient;

function requirePool(): pg.Pool {
  if (!pool) throw new Error("DATABASE_URL is not configured");
  return pool;
}
function tokenHash(token: string): string {
  return createHash("sha256").update(token).digest("hex");
}
function setSessionCookie(reply: FastifyReply, token: string): void {
  reply.setCookie(cookieName, token, {
    httpOnly: true, secure: cookieSecure, sameSite: "lax", path: "/",
    maxAge: sessionDays * 24 * 60 * 60,
  });
}
function clearSessionCookie(reply: FastifyReply): void {
  reply.clearCookie(cookieName, { httpOnly: true, secure: cookieSecure, sameSite: "lax", path: "/" });
}
async function issueSession(client: DbClient, userId: string, reply: FastifyReply): Promise<void> {
  const token = randomBytes(32).toString("base64url");
  const expires = new Date(Date.now() + sessionDays * 86400_000);
  await client.query(
    "insert into auth_sessions(user_id, token_hash, expires_at) values ($1, $2, $3)",
    [userId, tokenHash(token), expires],
  );
  setSessionCookie(reply, token);
}
async function authenticate(request: FastifyRequest): Promise<AuthUser | null> {
  const token = request.cookies[cookieName];
  if (!token || !pool) return null;
  const result = await pool.query(
    `select u.id, u.email, u.display_name, u.is_platform_admin, u.email_verified_at
     from auth_sessions s join app_users u on u.id = s.user_id
     where s.token_hash = $1 and s.expires_at > now()
     limit 1`,
    [tokenHash(token)],
  );
  if (!result.rowCount) return null;
  return { id: result.rows[0].id, email: result.rows[0].email, displayName: result.rows[0].display_name, isPlatformAdmin: result.rows[0].is_platform_admin, emailVerified: Boolean(result.rows[0].email_verified_at) };
}

const googleOAuthClient = new OAuth2Client(process.env.GOOGLE_CLIENT_ID);

const mailTransport = process.env.SMTP_HOST ? nodemailer.createTransport({
  host: process.env.SMTP_HOST,
  port: Number(process.env.SMTP_PORT ?? 587),
  secure: process.env.SMTP_SECURE === "true",
  auth: process.env.SMTP_USER ? { user: process.env.SMTP_USER, pass: process.env.SMTP_PASS ?? "" } : undefined,
}) : null;

async function sendActionEmail(to: string, subject: string, textBody: string, htmlBody: string): Promise<boolean> {
  if (mailTransport) {
    await mailTransport.sendMail({
      from: process.env.EMAIL_FROM ?? "AMAL <no-reply@amal.et>",
      to, subject, text: textBody, html: htmlBody,
    });
    return true;
  }
  if (process.env.NODE_ENV === "production") throw new Error("SMTP email delivery is not configured");
  app.log.info({ to, subject, textBody }, "AMAL development email (configure SMTP for delivery)");
  return false;
}

async function createActionToken(client: DbClient, userId: string, purpose: "email_verification" | "password_reset", minutes: number): Promise<string> {
  const token = randomBytes(32).toString("base64url");
  await client.query(
    "update email_action_tokens set consumed_at=now() where user_id=$1 and purpose=$2 and consumed_at is null",
    [userId, purpose],
  );
  await client.query(
    "insert into email_action_tokens(user_id,purpose,token_hash,expires_at) values($1,$2,$3,now()+($4::text || ' minutes')::interval)",
    [userId, purpose, tokenHash(token), minutes],
  );
  return token;
}

function escapeHtml(value: string): string {
  return value.replace(/[&<>"']/g, character => ({
    "&": "&amp;", "<": "&lt;", ">": "&gt;", '"': "&quot;", "'": "&#39;",
  })[character] ?? character);
}

async function deliverVerificationEmail(user: { email: string; displayName: string }, token: string): Promise<boolean> {
  const url = `${webOrigin}/verify-email?token=${encodeURIComponent(token)}`;
  const name = escapeHtml(user.displayName);
  return sendActionEmail(
    user.email,
    "Verify your AMAL email address",
    `Hello ${user.displayName}, verify your AMAL account by opening: ${url}`,
    `<p>Hello ${name},</p><p>Verify your AMAL account:</p><p><a href="${url}">Verify email address</a></p><p>This link expires in 30 minutes.</p>`,
  );
}

async function deliverPasswordResetEmail(user: { email: string; displayName: string }, token: string): Promise<boolean> {
  const url = `${webOrigin}/reset-password?token=${encodeURIComponent(token)}`;
  const name = escapeHtml(user.displayName);
  return sendActionEmail(
    user.email,
    "Reset your AMAL password",
    `Hello ${user.displayName}, reset your AMAL password by opening: ${url}`,
    `<p>Hello ${name},</p><p>Reset your AMAL password:</p><p><a href="${url}">Reset password</a></p><p>This link expires in 20 minutes. If you did not request this, ignore this email.</p>`,
  );
}

async function requireUser(request: FastifyRequest, reply: FastifyReply): Promise<AuthUser | null> {
  const user = await authenticate(request);
  if (!user) {
    reply.code(401).send({ error: "Please sign in to continue" });
    return null;
  }
  if (!user.emailVerified) {
    reply.code(403).send({ error: "Verify your email address before using the business workspace" });
    return null;
  }
  return user;
}
async function withUser<T>(userId: string, work: (client: DbClient) => Promise<T>): Promise<T> {
  const db = requirePool();
  const client = await db.connect();
  try {
    await client.query("begin");
    await client.query("select set_config('app.user_id', $1, true)", [userId]);
    const value = await work(client);
    await client.query("commit");
    return value;
  } catch (error) {
    await client.query("rollback");
    throw error;
  } finally {
    client.release();
  }
}
async function membership(client: DbClient, userId: string, businessId: string, roles: string[] = ["owner", "manager", "editor"]): Promise<boolean> {
  const result = await client.query(
    "select 1 from business_memberships where user_id=$1 and business_id=$2 and role = any($3::text[]) limit 1",
    [userId, businessId, roles],
  );
  return result.rows.length > 0;
}
function safeError(error: unknown): string {
  if (error instanceof Error && error.message === "DATABASE_URL is not configured") return error.message;
  return "The request could not be completed";
}

app.get("/health", async (_request, reply) => {
  if (!pool) return reply.code(503).send({ status: "not_ready", database: "not configured" });
  try {
    await pool.query("select 1");
    return { status: "ok", database: "connected" };
  } catch (error) {
    app.log.error(error);
    return reply.code(503).send({ status: "not_ready", database: "unavailable" });
  }
});

const credentialsSchema = z.object({
  email: z.string().email().max(320).transform(v => v.trim().toLowerCase()),
  password: z.string().min(10).max(72),
  displayName: z.string().trim().min(2).max(160),
});
app.post("/v1/auth/register", { config: { rateLimit: { max: 5, timeWindow: "15 minutes" } } }, async (request, reply) => {
  const parsed = credentialsSchema.safeParse(request.body);
  if (!parsed.success) return reply.code(400).send({ error: "Enter a valid email, name and password (10–72 characters)." });
  const db = requirePool();
  const passwordHash = await bcrypt.hash(parsed.data.password, 12);
  const client = await db.connect();
  try {
    await client.query("begin");
    const inserted = await client.query(
      "insert into app_users(email,password_hash,display_name) values($1,$2,$3) returning id,email,display_name",
      [parsed.data.email, passwordHash, parsed.data.displayName],
    );
    const user = inserted.rows[0];
    const verificationToken = await createActionToken(client, user.id, "email_verification", 30);
    await issueSession(client, user.id, reply);
    await client.query("commit");
    let emailSent = true;
    try { emailSent = await deliverVerificationEmail({ email: user.email, displayName: user.display_name }, verificationToken); }
    catch (mailError) { emailSent = false; request.log.error(mailError); }
    return reply.code(201).send({
      user: { id: user.id, email: user.email, displayName: user.display_name, emailVerified: false },
      verificationRequired: true,
      emailSent,
      ...(process.env.NODE_ENV === "test" ? { verificationToken } : {}),
    });
  } catch (error) {
    await client.query("rollback");
    if ((error as { code?: string }).code === "23505") return reply.code(409).send({ error: "An account with this email already exists" });
    request.log.error(error);
    clearSessionCookie(reply);
    return reply.code(503).send({ error: safeError(error) });
  } finally { client.release(); }
});

const loginSchema = credentialsSchema.pick({ email: true, password: true });
app.post("/v1/auth/login", { config: { rateLimit: { max: 8, timeWindow: "15 minutes" } } }, async (request, reply) => {
  const parsed = loginSchema.safeParse(request.body);
  if (!parsed.success) return reply.code(400).send({ error: "Enter a valid email and password." });
  const db = requirePool();
  const result = await db.query("select id,email,display_name,password_hash from app_users where email=$1 limit 1", [parsed.data.email]);
  const user = result.rows[0];
  if (!user || !(await bcrypt.compare(parsed.data.password, user.password_hash))) {
    return reply.code(401).send({ error: "Email or password is incorrect" });
  }
  const client = await db.connect();
  try {
    await client.query("begin");
    await issueSession(client, user.id, reply);
    await client.query("commit");
    return { user: { id: user.id, email: user.email, displayName: user.display_name } };
  } catch (error) {
    await client.query("rollback");
    request.log.error(error);
    clearSessionCookie(reply);
    return reply.code(503).send({ error: "Unable to create a session" });
  } finally { client.release(); }
});

app.get("/v1/auth/me", async (request, reply) => {
  const user = await authenticate(request);
  if (!user) return reply.code(401).send({ error: "Not signed in" });
  return { user };
});
app.post("/v1/auth/logout", async (request, reply) => {
  const token = request.cookies[cookieName];
  if (token && pool) await pool.query("delete from auth_sessions where token_hash=$1", [tokenHash(token)]);
  clearSessionCookie(reply);
  return { ok: true };
});


app.post("/v1/auth/verify-email", { config: { rateLimit: { max: 10, timeWindow: "15 minutes" } } }, async (request, reply) => {
  const body = z.object({ token: z.string().min(20).max(200) }).safeParse(request.body);
  if (!body.success) return reply.code(400).send({ error: "Verification link is invalid or expired" });
  const db = requirePool();
  const client = await db.connect();
  try {
    await client.query("begin");
    const token = await client.query(
      "select id,user_id from email_action_tokens where token_hash=$1 and purpose='email_verification' and consumed_at is null and expires_at>now() for update",
      [tokenHash(body.data.token)],
    );
    if (!token.rows.length) {
      await client.query("rollback");
      return reply.code(400).send({ error: "Verification link is invalid or expired" });
    }
    await client.query("update app_users set email_verified_at=coalesce(email_verified_at,now()),updated_at=now() where id=$1", [token.rows[0].user_id]);
    await client.query("update email_action_tokens set consumed_at=now() where user_id=$1 and purpose='email_verification' and consumed_at is null", [token.rows[0].user_id]);
    await client.query("commit");
    return { ok: true, message: "Email address verified. You can now use your AMAL workspace." };
  } catch (error) {
    await client.query("rollback");
    request.log.error(error);
    return reply.code(503).send({ error: "Unable to verify email address" });
  } finally { client.release(); }
});

app.post("/v1/auth/resend-verification", { config: { rateLimit: { max: 3, timeWindow: "15 minutes" } } }, async (request, reply) => {
  const user = await authenticate(request);
  if (!user) return reply.code(401).send({ error: "Sign in to request a verification email" });
  if (user.emailVerified) return { ok: true, message: "Your email is already verified" };
  const db = requirePool();
  const client = await db.connect();
  let token = "";
  try {
    await client.query("begin");
    token = await createActionToken(client, user.id, "email_verification", 30);
    await client.query("commit");
  } catch (error) {
    await client.query("rollback");
    request.log.error(error);
    return reply.code(503).send({ error: "Unable to create verification link" });
  } finally { client.release(); }
  try {
    const sent = await deliverVerificationEmail({ email: user.email, displayName: user.displayName }, token);
    return { ok: true, message: sent ? "A new verification email has been sent" : "SMTP is not configured; the development link was written to the API log", ...(process.env.NODE_ENV === "test" ? { verificationToken: token } : {}) };
  } catch (error) {
    request.log.error(error);
    return reply.code(503).send({ error: "Email delivery is unavailable. Please try again later." });
  }
});

app.post("/v1/auth/forgot-password", { config: { rateLimit: { max: 5, timeWindow: "15 minutes" } } }, async (request, reply) => {
  const body = z.object({ email: z.string().email().max(320).transform(v => v.trim().toLowerCase()) }).safeParse(request.body);
  if (!body.success) return reply.code(400).send({ error: "Enter a valid email address" });
  const db = requirePool();
  const found = await db.query("select id,email,display_name from app_users where email=$1 limit 1", [body.data.email]);
  if (!found.rows.length) return { ok: true, message: "If an account exists, password reset instructions will be sent." };
  const user = found.rows[0];
  const client = await db.connect();
  let token = "";
  try {
    await client.query("begin");
    token = await createActionToken(client, user.id, "password_reset", 20);
    await client.query("commit");
  } catch (error) {
    await client.query("rollback");
    request.log.error(error);
    return reply.code(503).send({ error: "Unable to request password reset" });
  } finally { client.release(); }
  try {
    await deliverPasswordResetEmail({ email: user.email, displayName: user.display_name }, token);
    return { ok: true, message: "If an account exists, password reset instructions will be sent.", ...(process.env.NODE_ENV === "test" ? { resetToken: token } : {}) };
  } catch (error) {
    request.log.error(error);
    return { ok: true, message: "If an account exists, password reset instructions will be sent." };
  }
});

app.post("/v1/auth/reset-password", { config: { rateLimit: { max: 5, timeWindow: "15 minutes" } } }, async (request, reply) => {
  const body = z.object({ token: z.string().min(20).max(200), password: z.string().min(10).max(72) }).safeParse(request.body);
  if (!body.success) return reply.code(400).send({ error: "Reset link or password is invalid" });
  const db = requirePool();
  const passwordHash = await bcrypt.hash(body.data.password, 12);
  const client = await db.connect();
  try {
    await client.query("begin");
    const token = await client.query(
      "select id,user_id from email_action_tokens where token_hash=$1 and purpose='password_reset' and consumed_at is null and expires_at>now() for update",
      [tokenHash(body.data.token)],
    );
    if (!token.rows.length) {
      await client.query("rollback");
      return reply.code(400).send({ error: "Reset link is invalid or expired" });
    }
    const userId = token.rows[0].user_id;
    await client.query("update app_users set password_hash=$2,updated_at=now() where id=$1", [userId, passwordHash]);
    await client.query("delete from auth_sessions where user_id=$1", [userId]);
    await client.query("update email_action_tokens set consumed_at=now() where id=$1", [token.rows[0].id]);
    await client.query("commit");
    clearSessionCookie(reply);
    return { ok: true, message: "Password updated. Sign in with your new password." };
  } catch (error) {
    await client.query("rollback");
    request.log.error(error);
    return reply.code(503).send({ error: "Unable to reset password" });
  } finally { client.release(); }
});


app.post("/v1/auth/google", { config: { rateLimit: { max: 10, timeWindow: "15 minutes" } } }, async (request, reply) => {
  const body = z.object({ idToken: z.string().min(100).max(10_000) }).safeParse(request.body);
  if (!body.success) return reply.code(400).send({ error: "Google sign-in credential is invalid" });
  if (!process.env.GOOGLE_CLIENT_ID) return reply.code(503).send({ error: "Google sign-in is not configured for this AMAL environment" });
  let identity: { subject: string; email: string; name: string };
  try {
    const ticket = await googleOAuthClient.verifyIdToken({
      idToken: body.data.idToken,
      audience: process.env.GOOGLE_CLIENT_ID,
    });
    const payload = ticket.getPayload();
    if (!payload?.sub || !payload.email || payload.email_verified !== true) {
      return reply.code(401).send({ error: "Google account email must be verified" });
    }
    identity = {
      subject: payload.sub,
      email: payload.email.trim().toLowerCase(),
      name: payload.name?.trim().slice(0, 160) || payload.email.split("@")[0],
    };
  } catch {
    return reply.code(401).send({ error: "Google sign-in credential could not be verified" });
  }

  const db = requirePool();
  const client = await db.connect();
  try {
    await client.query("begin");
    const existing = await client.query(
      "select id,email,display_name,google_subject from app_users where google_subject=$1 or email=$2 limit 1 for update",
      [identity.subject, identity.email],
    );
    let user: { id: string; email: string; display_name: string };
    if (existing.rows.length) {
      const account = existing.rows[0];
      if (account.email !== identity.email || (account.google_subject && account.google_subject !== identity.subject)) {
        await client.query("rollback");
        return reply.code(409).send({ error: "This email is already linked to a different Google identity" });
      }
      const updated = await client.query(
        "update app_users set google_subject=$2,email_verified_at=coalesce(email_verified_at,now()),updated_at=now() where id=$1 returning id,email,display_name",
        [account.id, identity.subject],
      );
      user = updated.rows[0];
    } else {
      const randomPasswordHash = await bcrypt.hash(randomBytes(48).toString("base64url"), 12);
      const inserted = await client.query(
        "insert into app_users(email,password_hash,display_name,email_verified_at,google_subject) values($1,$2,$3,now(),$4) returning id,email,display_name",
        [identity.email, randomPasswordHash, identity.name, identity.subject],
      );
      user = inserted.rows[0];
    }
    await issueSession(client, user.id, reply);
    await client.query("commit");
    return { user: { id: user.id, email: user.email, displayName: user.display_name, emailVerified: true } };
  } catch (error) {
    await client.query("rollback");
    if ((error as { code?: string }).code === "23505") return reply.code(409).send({ error: "This Google account is already linked" });
    request.log.error(error);
    clearSessionCookie(reply);
    return reply.code(503).send({ error: "Unable to sign in with Google" });
  } finally { client.release(); }
});

const businessSchema = z.object({
  name: z.string().trim().min(2).max(160),
  slug: z.string().trim().toLowerCase().min(2).max(80).regex(/^[a-z0-9]+(?:-[a-z0-9]+)*$/),
  description: z.string().trim().max(2000).optional(),
  phone: z.string().trim().max(40).optional(),
  address: z.string().trim().max(300).optional(),
});
app.post("/v1/owner/businesses", async (request, reply) => {
  const user = await requireUser(request, reply);
  if (!user) return;
  const parsed = businessSchema.safeParse(request.body);
  if (!parsed.success) return reply.code(400).send({ error: "Check the business name and menu address." });
  try {
    const business = await withUser(user.id, async client => {
      const created = await client.query(
        `insert into businesses(name,slug,description,phone,address,created_by)
         values($1,$2,$3,$4,$5,$6)
         returning id,name,slug,status,currency`,
        [parsed.data.name, parsed.data.slug, parsed.data.description ?? null, parsed.data.phone ?? null, parsed.data.address ?? null, user.id],
      );
      await client.query(
        "insert into business_memberships(business_id,user_id,role) values($1,$2,'owner')",
        [created.rows[0].id, user.id],
      );
      return created.rows[0];
    });
    return reply.code(201).send({ business });
  } catch (error) {
    if ((error as { code?: string }).code === "23505") return reply.code(409).send({ error: "That menu address is already in use" });
    request.log.error(error);
    return reply.code(503).send({ error: "Unable to register the business" });
  }
});

app.get("/v1/owner/businesses", async (request, reply) => {
  const user = await requireUser(request, reply);
  if (!user) return;
  try {
    return await withUser(user.id, async client => {
      const result = await client.query(
        `select b.id,b.name,b.slug,b.status,b.currency,b.description,b.phone,b.address,b.logo_url,b.cover_url,m.role
         from businesses b join business_memberships m on m.business_id=b.id
         where m.user_id=$1 order by b.created_at desc`,
        [user.id],
      );
      return { businesses: result.rows };
    });
  } catch (error) {
    request.log.error(error);
    return reply.code(503).send({ error: "Unable to load businesses" });
  }
});


const safeImageUrl = z.string().url().max(2048).refine(value => /^https?:\/\//i.test(value), "Image URL must use HTTP or HTTPS");
const businessUpdateSchema = z.object({
  logoUrl: safeImageUrl.nullable().optional(),
  coverUrl: safeImageUrl.nullable().optional(),
  name: z.string().trim().min(2).max(160).optional(),
  description: z.string().trim().max(2000).nullable().optional(),
  phone: z.string().trim().max(40).nullable().optional(),
  address: z.string().trim().max(300).nullable().optional(),
});
app.patch("/v1/owner/businesses/:businessId", async (request, reply) => {
  const user = await requireUser(request, reply);
  if (!user) return;
  const params = z.object({ businessId: z.string().uuid() }).safeParse(request.params);
  const body = businessUpdateSchema.safeParse(request.body);
  if (!params.success || !body.success || Object.keys(body.data).length === 0) return reply.code(400).send({ error: "Invalid business profile update" });
  try {
    const business = await withUser(user.id, async client => {
      if (!(await membership(client, user.id, params.data.businessId, ["owner", "manager"]))) throw new Error("FORBIDDEN");
      const columns = { name: "name", description: "description", phone: "phone", address: "address", logoUrl: "logo_url", coverUrl: "cover_url" } as const;
      const values: unknown[] = [params.data.businessId];
      const updates: string[] = [];
      for (const key of Object.keys(body.data) as (keyof typeof columns)[]) {
        values.push(body.data[key]);
        updates.push(columns[key] + "=$" + values.length);
      }
      updates.push("updated_at=now()");
      const result = await client.query(
        "update businesses set " + updates.join(",") + " where id=$1 returning id,name,slug,status,currency,description,phone,address,logo_url,cover_url",
        values,
      );
      if (!result.rows.length) throw new Error("NOT_FOUND");
      return result.rows[0];
    });
    return { business };
  } catch (error) {
    if (error instanceof Error && error.message === "FORBIDDEN") return reply.code(403).send({ error: "Only a business owner or manager can update its profile" });
    if (error instanceof Error && error.message === "NOT_FOUND") return reply.code(404).send({ error: "Business not found" });
    request.log.error(error);
    return reply.code(503).send({ error: "Unable to update business profile" });
  }
});

const categorySchema = z.object({ name: z.string().trim().min(1).max(100), description: z.string().trim().max(500).optional() });
app.post("/v1/owner/businesses/:businessId/categories", async (request, reply) => {
  const user = await requireUser(request, reply);
  if (!user) return;
  const params = z.object({ businessId: z.string().uuid() }).safeParse(request.params);
  const body = categorySchema.safeParse(request.body);
  if (!params.success || !body.success) return reply.code(400).send({ error: "Invalid category details" });
  try {
    const category = await withUser(user.id, async client => {
      if (!(await membership(client, user.id, params.data.businessId))) throw new Error("FORBIDDEN");
      const result = await client.query(
        "insert into menu_categories(business_id,name,description) values($1,$2,$3) returning id,name,description,sort_order,is_visible",
        [params.data.businessId, body.data.name, body.data.description ?? null],
      );
      return result.rows[0];
    });
    return reply.code(201).send({ category });
  } catch (error) {
    if (error instanceof Error && error.message === "FORBIDDEN") return reply.code(403).send({ error: "You do not have permission to edit this business" });
    if ((error as { code?: string }).code === "23505") return reply.code(409).send({ error: "This category already exists" });
    request.log.error(error);
    return reply.code(503).send({ error: "Unable to create category" });
  }
});

const productSchema = z.object({
  categoryId: z.string().uuid(),
  name: z.string().trim().min(1).max(160),
  description: z.string().trim().max(1000).optional(),
  priceMinor: z.number().int().min(0).max(2_000_000_000),
  imageUrl: safeImageUrl.optional(),
});
app.post("/v1/owner/businesses/:businessId/products", async (request, reply) => {
  const user = await requireUser(request, reply);
  if (!user) return;
  const params = z.object({ businessId: z.string().uuid() }).safeParse(request.params);
  const body = productSchema.safeParse(request.body);
  if (!params.success || !body.success) return reply.code(400).send({ error: "Invalid product details" });
  try {
    const product = await withUser(user.id, async client => {
      if (!(await membership(client, user.id, params.data.businessId))) throw new Error("FORBIDDEN");
      const result = await client.query(
        `insert into menu_products(business_id,category_id,name,description,price_minor,image_url)
         values($1,$2,$3,$4,$5,$6)
         returning id,category_id,name,description,price_minor,image_url,is_available`,
        [params.data.businessId, body.data.categoryId, body.data.name, body.data.description ?? null, body.data.priceMinor, body.data.imageUrl ?? null],
      );
      return result.rows[0];
    });
    return reply.code(201).send({ product });
  } catch (error) {
    if (error instanceof Error && error.message === "FORBIDDEN") return reply.code(403).send({ error: "You do not have permission to edit this business" });
    if ((error as { code?: string }).code === "23503") return reply.code(400).send({ error: "The selected category does not belong to this business" });
    request.log.error(error);
    return reply.code(503).send({ error: "Unable to create product" });
  }
});


app.get("/v1/owner/businesses/:businessId/menu", async (request, reply) => {
  const user = await requireUser(request, reply);
  if (!user) return;
  const params = z.object({ businessId: z.string().uuid() }).safeParse(request.params);
  if (!params.success) return reply.code(400).send({ error: "Invalid business" });
  try {
    return await withUser(user.id, async client => {
      if (!(await membership(client, user.id, params.data.businessId, ["owner","manager","editor","viewer"]))) {
        throw new Error("FORBIDDEN");
      }
      const categories = await client.query(
        "select id,name,description,sort_order,is_visible from menu_categories where business_id=$1 order by sort_order,name",
        [params.data.businessId],
      );
      const products = await client.query(
        "select id,category_id,name,description,price_minor,image_url,is_available,sort_order from menu_products where business_id=$1 order by sort_order,name",
        [params.data.businessId],
      );
      return { categories: categories.rows, products: products.rows };
    });
  } catch (error) {
    if (error instanceof Error && error.message === "FORBIDDEN") return reply.code(403).send({ error: "You do not have access to this business" });
    request.log.error(error);
    return reply.code(503).send({ error: "Unable to load menu editor" });
  }
});

const productUpdateSchema = z.object({
  name: z.string().trim().min(1).max(160).optional(),
  description: z.string().trim().max(1000).nullable().optional(),
  priceMinor: z.number().int().min(0).max(2_000_000_000).optional(),
  imageUrl: safeImageUrl.nullable().optional(),
  isAvailable: z.boolean().optional(),
});
app.patch("/v1/owner/businesses/:businessId/products/:productId", async (request, reply) => {
  const user = await requireUser(request, reply);
  if (!user) return;
  const params = z.object({ businessId: z.string().uuid(), productId: z.string().uuid() }).safeParse(request.params);
  const body = productUpdateSchema.safeParse(request.body);
  if (!params.success || !body.success || Object.keys(body.data).length === 0) return reply.code(400).send({ error: "Invalid product update" });
  try {
    const product = await withUser(user.id, async client => {
      if (!(await membership(client, user.id, params.data.businessId))) throw new Error("FORBIDDEN");
      const fields: string[] = [];
      const values: unknown[] = [params.data.businessId, params.data.productId];
      const map = { name: "name", description: "description", priceMinor: "price_minor", imageUrl: "image_url", isAvailable: "is_available" } as const;
      for (const key of Object.keys(body.data) as (keyof typeof map)[]) {
        values.push(body.data[key]);
        fields.push(map[key] + "=$" + values.length);
      }
      fields.push("updated_at=now()");
      const result = await client.query(
        "update menu_products set " + fields.join(",") + " where business_id=$1 and id=$2 returning id,category_id,name,description,price_minor,image_url,is_available",
        values,
      );
      if (!result.rowCount) throw new Error("NOT_FOUND");
      return result.rows[0];
    });
    return { product };
  } catch (error) {
    if (error instanceof Error && error.message === "FORBIDDEN") return reply.code(403).send({ error: "You do not have permission to edit this business" });
    if (error instanceof Error && error.message === "NOT_FOUND") return reply.code(404).send({ error: "Product not found" });
    request.log.error(error);
    return reply.code(503).send({ error: "Unable to update product" });
  }
});


const categoryUpdateSchema = z.object({
  name: z.string().trim().min(1).max(100).optional(),
  description: z.string().trim().max(500).nullable().optional(),
  isVisible: z.boolean().optional(),
});
app.patch("/v1/owner/businesses/:businessId/categories/:categoryId", async (request, reply) => {
  const user = await requireUser(request, reply);
  if (!user) return;
  const params = z.object({ businessId: z.string().uuid(), categoryId: z.string().uuid() }).safeParse(request.params);
  const body = categoryUpdateSchema.safeParse(request.body);
  if (!params.success || !body.success || Object.keys(body.data).length === 0) return reply.code(400).send({ error: "Invalid category update" });
  try {
    const category = await withUser(user.id, async client => {
      if (!(await membership(client, user.id, params.data.businessId))) throw new Error("FORBIDDEN");
      const columns = { name: "name", description: "description", isVisible: "is_visible" } as const;
      const values: unknown[] = [params.data.businessId, params.data.categoryId];
      const updates: string[] = [];
      for (const key of Object.keys(body.data) as (keyof typeof columns)[]) {
        values.push(body.data[key]);
        updates.push(columns[key] + "=$" + values.length);
      }
      updates.push("updated_at=now()");
      const result = await client.query(
        "update menu_categories set " + updates.join(",") + " where business_id=$1 and id=$2 returning id,name,description,sort_order,is_visible",
        values,
      );
      if (!result.rows.length) throw new Error("NOT_FOUND");
      return result.rows[0];
    });
    return { category };
  } catch (error) {
    if (error instanceof Error && error.message === "FORBIDDEN") return reply.code(403).send({ error: "You do not have permission to edit this business" });
    if (error instanceof Error && error.message === "NOT_FOUND") return reply.code(404).send({ error: "Category not found" });
    if ((error as { code?: string }).code === "23505") return reply.code(409).send({ error: "This category name already exists" });
    request.log.error(error);
    return reply.code(503).send({ error: "Unable to update category" });
  }
});

app.delete("/v1/owner/businesses/:businessId/categories/:categoryId", async (request, reply) => {
  const user = await requireUser(request, reply);
  if (!user) return;
  const params = z.object({ businessId: z.string().uuid(), categoryId: z.string().uuid() }).safeParse(request.params);
  if (!params.success) return reply.code(400).send({ error: "Invalid category" });
  try {
    await withUser(user.id, async client => {
      if (!(await membership(client, user.id, params.data.businessId))) throw new Error("FORBIDDEN");
      const result = await client.query(
        "delete from menu_categories where business_id=$1 and id=$2 returning id",
        [params.data.businessId, params.data.categoryId],
      );
      if (!result.rows.length) throw new Error("NOT_FOUND");
    });
    return { ok: true };
  } catch (error) {
    if (error instanceof Error && error.message === "FORBIDDEN") return reply.code(403).send({ error: "You do not have permission to edit this business" });
    if (error instanceof Error && error.message === "NOT_FOUND") return reply.code(404).send({ error: "Category not found" });
    request.log.error(error);
    return reply.code(503).send({ error: "Unable to delete category" });
  }
});

app.delete("/v1/owner/businesses/:businessId/products/:productId", async (request, reply) => {
  const user = await requireUser(request, reply);
  if (!user) return;
  const params = z.object({ businessId: z.string().uuid(), productId: z.string().uuid() }).safeParse(request.params);
  if (!params.success) return reply.code(400).send({ error: "Invalid product" });
  try {
    await withUser(user.id, async client => {
      if (!(await membership(client, user.id, params.data.businessId))) throw new Error("FORBIDDEN");
      const result = await client.query(
        "delete from menu_products where business_id=$1 and id=$2 returning id",
        [params.data.businessId, params.data.productId],
      );
      if (!result.rows.length) throw new Error("NOT_FOUND");
    });
    return { ok: true };
  } catch (error) {
    if (error instanceof Error && error.message === "FORBIDDEN") return reply.code(403).send({ error: "You do not have permission to edit this business" });
    if (error instanceof Error && error.message === "NOT_FOUND") return reply.code(404).send({ error: "Product not found" });
    request.log.error(error);
    return reply.code(503).send({ error: "Unable to delete product" });
  }
});


async function requirePlatformAdmin(request: FastifyRequest, reply: FastifyReply): Promise<AuthUser | null> {
  const user = await requireUser(request, reply);
  if (!user) return null;
  if (!user.isPlatformAdmin) {
    reply.code(403).send({ error: "Platform administrator access is required" });
    return null;
  }
  return user;
}

app.get("/v1/platform/businesses", async (request, reply) => {
  const admin = await requirePlatformAdmin(request, reply);
  if (!admin) return;
  const query = z.object({ status: z.enum(["pending", "active", "suspended", "archived"]).default("pending") }).safeParse(request.query);
  if (!query.success) return reply.code(400).send({ error: "Invalid business status filter" });
  try {
    return await withUser(admin.id, async client => {
      const result = await client.query(
        `select b.id,b.name,b.slug,b.status,b.phone,b.address,b.description,b.created_at,
                u.email as owner_email,u.display_name as owner_name
         from businesses b join app_users u on u.id=b.created_by
         where b.status=$1 order by b.created_at asc`,
        [query.data.status],
      );
      return { businesses: result.rows };
    });
  } catch (error) {
    request.log.error(error);
    return reply.code(503).send({ error: "Unable to load platform businesses" });
  }
});

app.patch("/v1/platform/businesses/:businessId/status", async (request, reply) => {
  const admin = await requirePlatformAdmin(request, reply);
  if (!admin) return;
  const params = z.object({ businessId: z.string().uuid() }).safeParse(request.params);
  const body = z.object({ status: z.enum(["active", "suspended", "archived"]) }).safeParse(request.body);
  if (!params.success || !body.success) return reply.code(400).send({ error: "Invalid business status change" });
  try {
    const business = await withUser(admin.id, async client => {
      const updated = await client.query(
        "update businesses set status=$2,updated_at=now() where id=$1 returning id,name,slug,status",
        [params.data.businessId, body.data.status],
      );
      if (!updated.rows.length) throw new Error("NOT_FOUND");
      await client.query(
        "insert into platform_audit_events(actor_user_id,action,target_type,target_id,details) values($1,$2,'business',$3,$4::jsonb)",
        [admin.id, "business.status." + body.data.status, params.data.businessId, JSON.stringify({ status: body.data.status })],
      );
      return updated.rows[0];
    });
    return { business };
  } catch (error) {
    if (error instanceof Error && error.message === "NOT_FOUND") return reply.code(404).send({ error: "Business not found" });
    request.log.error(error);
    return reply.code(503).send({ error: "Unable to update business status" });
  }
});

const slugParams = z.object({ slug: z.string().min(2).max(80).regex(/^[a-z0-9]+(?:-[a-z0-9]+)*$/) });
app.get("/v1/public/menus/:slug", async (request, reply) => {
  const parsed = slugParams.safeParse(request.params);
  if (!parsed.success) return reply.code(400).send({ error: "Invalid menu address" });
  const db = requirePool();
  try {
    const businessResult = await db.query(
      "select id,name,slug,description,logo_url,cover_url,phone,address,currency from businesses where slug=$1 and status='active' limit 1",
      [parsed.data.slug],
    );
    if (!businessResult.rowCount) return reply.code(404).send({ error: "Menu not found" });
    const business = businessResult.rows[0];
    const menuResult = await db.query(
      `select c.id as category_id,c.name as category_name,c.sort_order as category_sort,
              p.id as product_id,p.name as product_name,p.description as product_description,
              p.price_minor,p.image_url,p.is_available,p.sort_order as product_sort
       from menu_categories c
       left join menu_products p on p.category_id=c.id and p.business_id=c.business_id
       where c.business_id=$1 and c.is_visible=true
       order by c.sort_order,c.name,p.sort_order,p.name`,
      [business.id],
    );
    const categories = new Map<string, { id: string; name: string; products: unknown[] }>();
    for (const row of menuResult.rows) {
      if (!categories.has(row.category_id)) categories.set(row.category_id, { id: row.category_id, name: row.category_name, products: [] });
      if (row.product_id && row.is_available) categories.get(row.category_id)!.products.push({
        id: row.product_id, name: row.product_name, description: row.product_description,
        priceMinor: row.price_minor, imageUrl: row.image_url,
      });
    }
    return {
      business: { id: business.id, name: business.name, slug: business.slug, description: business.description,
        logoUrl: business.logo_url, coverUrl: business.cover_url, phone: business.phone,
        address: business.address, currency: business.currency },
      categories: [...categories.values()],
    };
  } catch (error) {
    request.log.error(error);
    return reply.code(503).send({ error: "Unable to load menu" });
  }
});

app.setErrorHandler((error, request, reply) => {
  request.log.error(error);
  if (typeof error === "object" && error !== null && "validation" in error && error.validation) return reply.code(400).send({ error: "Invalid request" });
  return reply.code(500).send({ error: "Internal server error" });
});
app.addHook("onClose", async () => { await pool?.end(); });

try {
  await app.listen({ host: "0.0.0.0", port });
} catch (error) {
  app.log.error(error);
  process.exit(1);
}
