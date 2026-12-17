import "dotenv/config";
import Fastify from "fastify";
import cors from "@fastify/cors";
import pg from "pg";
import { z } from "zod";

const app = Fastify({ logger: true, trustProxy: false });
const port = Number(process.env.API_PORT ?? 4000);
const webOrigin = process.env.WEB_ORIGIN ?? "http://localhost:3000";
const pool = process.env.DATABASE_URL
  ? new pg.Pool({ connectionString: process.env.DATABASE_URL, max: 10, idleTimeoutMillis: 30_000 })
  : null;

await app.register(cors, { origin: webOrigin, methods: ["GET", "OPTIONS"] });

app.get("/health", async (_request, reply) => {
  if (!pool) return reply.code(503).send({ status: "not_ready", database: "DATABASE_URL is not configured" });
  try {
    await pool.query("select 1");
    return { status: "ok", database: "connected" };
  } catch (error) {
    app.log.error(error);
    return reply.code(503).send({ status: "not_ready", database: "unavailable" });
  }
});

const slugParams = z.object({ slug: z.string().min(2).max(80).regex(/^[a-z0-9]+(?:-[a-z0-9]+)*$/) });

app.get("/v1/public/menus/:slug", async (request, reply) => {
  const parsed = slugParams.safeParse(request.params);
  if (!parsed.success) return reply.code(400).send({ error: "Invalid menu address" });
  if (!pool) return reply.code(503).send({ error: "Database is not configured" });

  try {
    const businessResult = await pool.query(
      `select id, name, slug, description, logo_url, cover_url, phone, address, currency
       from businesses where slug = $1 and status = 'active' limit 1`,
      [parsed.data.slug],
    );
    if (businessResult.rowCount === 0) return reply.code(404).send({ error: "Menu not found" });

    const business = businessResult.rows[0];
    const menuResult = await pool.query(
      `select c.id as category_id, c.name as category_name, c.sort_order as category_sort,
              p.id as product_id, p.name as product_name, p.description as product_description,
              p.price_minor, p.image_url, p.is_available, p.sort_order as product_sort
       from menu_categories c
       left join menu_products p on p.category_id = c.id and p.business_id = c.business_id
       where c.business_id = $1 and c.is_visible = true
       order by c.sort_order, c.name, p.sort_order, p.name`,
      [business.id],
    );

    const categories = new Map<string, { id: string; name: string; products: unknown[] }>();
    for (const row of menuResult.rows) {
      if (!categories.has(row.category_id)) {
        categories.set(row.category_id, { id: row.category_id, name: row.category_name, products: [] });
      }
      if (row.product_id && row.is_available) {
        categories.get(row.category_id)!.products.push({
          id: row.product_id,
          name: row.product_name,
          description: row.product_description,
          priceMinor: row.price_minor,
          imageUrl: row.image_url,
        });
      }
    }

    return {
      business: {
        id: business.id, name: business.name, slug: business.slug,
        description: business.description, logoUrl: business.logo_url,
        coverUrl: business.cover_url, phone: business.phone,
        address: business.address, currency: business.currency,
      },
      categories: [...categories.values()],
    };
  } catch (error) {
    request.log.error(error);
    return reply.code(500).send({ error: "Unable to load menu" });
  }
});

app.addHook("onClose", async () => { await pool?.end(); });

try {
  await app.listen({ host: "0.0.0.0", port });
} catch (error) {
  app.log.error(error);
  process.exit(1);
}
