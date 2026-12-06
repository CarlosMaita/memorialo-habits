import { timingSafeEqual } from "node:crypto";
import { sql } from "drizzle-orm";
import type { FastifyInstance } from "fastify";
import { z } from "zod";
import type { AppEnv } from "../../config/env.js";
import type { MemorialoDb } from "../../db/client.js";

export interface BlogModuleDeps {
  db: MemorialoDb;
  env: AppEnv;
}

const BlogLangSchema = z.enum(["en", "es", "pt"]);
const BlogCategorySchema = z.enum([
  "habit-science",
  "memory",
  "methodologies",
  "productivity",
  "career-growth",
  "guides",
]);

const UpsertBlogPostSchema = z.object({
  lang: BlogLangSchema,
  slug: z.string().trim().min(2).max(160),
  translationKey: z.string().trim().min(2).max(120).nullable().optional(),
  title: z.string().trim().min(5).max(140),
  description: z.string().trim().min(40).max(240),
  contentMarkdown: z.string().trim().min(80),
  author: z.string().trim().min(2).max(80).default("Memorialo Editorial"),
  category: BlogCategorySchema.default("habit-science"),
  tags: z.array(z.string().trim().min(1).max(48)).min(1).max(12).default(["habits"]),
  targetKeyword: z.string().trim().min(2).max(120).default(""),
  readingTimeMinutes: z.number().int().min(1).max(60).optional(),
  faqs: z
    .array(
      z.object({
        question: z.string().trim().min(3).max(240),
        answer: z.string().trim().min(5).max(1000),
      }),
    )
    .max(10)
    .optional(),
  status: z.enum(["PUBLISHED", "DRAFT"]).default("PUBLISHED"),
  publishedAt: z.string().datetime().optional(),
});

function slugify(raw: string): string {
  return raw
    .normalize("NFD")
    .replace(/[\u0300-\u036f]/g, "")
    .toLowerCase()
    .replace(/[^a-z0-9]+/g, "-")
    .replace(/^-+|-+$/g, "")
    .slice(0, 140);
}

function estimateReadingMinutes(markdown: string): number {
  const words = markdown.trim().split(/\s+/).filter(Boolean).length;
  return Math.max(1, Math.round(words / 200));
}

function verifyBlogApiKey(provided: string | undefined, expected: string): boolean {
  if (!expected || !provided) return false;
  const a = Buffer.from(provided, "utf8");
  const b = Buffer.from(expected, "utf8");
  if (a.length !== b.length) return false;
  return timingSafeEqual(a, b);
}

export async function registerBlogRoutes(
  app: FastifyInstance,
  deps: BlogModuleDeps,
): Promise<void> {
  const { db, env } = deps;

  // Idempotent table creation so zero manual SQL migration is required on deploy
  await db.execute(sql`
    CREATE TABLE IF NOT EXISTS blog_posts (
      id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
      lang VARCHAR(5) NOT NULL CHECK (lang IN ('en', 'es', 'pt')),
      slug VARCHAR(160) NOT NULL,
      translation_key VARCHAR(120),
      title VARCHAR(140) NOT NULL,
      description VARCHAR(240) NOT NULL,
      content_markdown TEXT NOT NULL,
      author VARCHAR(80) NOT NULL DEFAULT 'Memorialo Editorial',
      category VARCHAR(32) NOT NULL DEFAULT 'habit-science',
      tags_json TEXT NOT NULL DEFAULT '[]',
      target_keyword VARCHAR(120) NOT NULL DEFAULT '',
      reading_time_minutes INTEGER NOT NULL DEFAULT 5,
      faqs_json TEXT NOT NULL DEFAULT '[]',
      status VARCHAR(16) NOT NULL DEFAULT 'PUBLISHED',
      published_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
      created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
      updated_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
      UNIQUE (lang, slug)
    );
  `);

  await db.execute(sql`
    CREATE INDEX IF NOT EXISTS idx_blog_posts_lang_status_pub
    ON blog_posts (lang, status, published_at DESC);
  `);

  // Public list endpoint (used by landing-blog SSR & n8n anti-duplication check)
  app.get("/api/v1/blog/posts", async (request, reply) => {
    const query = request.query as { lang?: string; limit?: string; includeDrafts?: string };
    const limit = Math.min(Math.max(Number(query.limit ?? 50) || 50, 1), 200);
    const langParsed = query.lang ? BlogLangSchema.safeParse(query.lang) : null;
    if (query.lang && !langParsed?.success) {
      return reply.status(400).send({ error: "INVALID_LANG" });
    }

    const langFilter = langParsed?.success ? langParsed.data : null;
    const rows = langFilter
      ? await db.execute(sql`
          SELECT id, lang, slug, translation_key, title, description, author, category,
                 tags_json, target_keyword, reading_time_minutes, faqs_json, status,
                 published_at, updated_at
          FROM blog_posts
          WHERE status = 'PUBLISHED' AND lang = ${langFilter}
          ORDER BY published_at DESC
          LIMIT ${limit}
        `)
      : await db.execute(sql`
          SELECT id, lang, slug, translation_key, title, description, author, category,
                 tags_json, target_keyword, reading_time_minutes, faqs_json, status,
                 published_at, updated_at
          FROM blog_posts
          WHERE status = 'PUBLISHED'
          ORDER BY published_at DESC
          LIMIT ${limit}
        `);

    const items = (rows.rows as Array<Record<string, unknown>>).map((r) => ({
      id: r.id,
      lang: r.lang,
      slug: r.slug,
      translationKey: r.translation_key ?? null,
      title: r.title,
      description: r.description,
      author: r.author,
      category: r.category,
      tags: safeParseJsonArray<string>(r.tags_json),
      targetKeyword: r.target_keyword,
      readingTimeMinutes: Number(r.reading_time_minutes ?? 5),
      faqs: safeParseJsonArray<{ question: string; answer: string }>(r.faqs_json),
      status: r.status,
      publishedAt: new Date(String(r.published_at)).toISOString(),
      updatedAt: new Date(String(r.updated_at)).toISOString(),
      url: `https://memorialo.com/${r.lang}/blog/${r.slug}/`,
    }));

    return reply.status(200).send({ posts: items });
  });

  // Public single-post endpoint
  app.get("/api/v1/blog/posts/:lang/:slug", async (request, reply) => {
    const params = request.params as { lang: string; slug: string };
    const langParsed = BlogLangSchema.safeParse(params.lang);
    if (!langParsed.success) {
      return reply.status(400).send({ error: "INVALID_LANG" });
    }

    const res = await db.execute(sql`
      SELECT id, lang, slug, translation_key, title, description, content_markdown,
             author, category, tags_json, target_keyword, reading_time_minutes,
             faqs_json, status, published_at, updated_at
      FROM blog_posts
      WHERE lang = ${langParsed.data} AND slug = ${params.slug} AND status = 'PUBLISHED'
      LIMIT 1
    `);

    const row = res.rows[0] as Record<string, unknown> | undefined;
    if (!row) {
      return reply.status(404).send({ error: "POST_NOT_FOUND" });
    }

    return reply.status(200).send({
      post: {
        id: row.id,
        lang: row.lang,
        slug: row.slug,
        translationKey: row.translation_key ?? null,
        title: row.title,
        description: row.description,
        contentMarkdown: row.content_markdown,
        author: row.author,
        category: row.category,
        tags: safeParseJsonArray<string>(row.tags_json),
        targetKeyword: row.target_keyword,
        readingTimeMinutes: Number(row.reading_time_minutes ?? 5),
        faqs: safeParseJsonArray<{ question: string; answer: string }>(row.faqs_json),
        status: row.status,
        publishedAt: new Date(String(row.published_at)).toISOString(),
        updatedAt: new Date(String(row.updated_at)).toISOString(),
        url: `https://memorialo.com/${row.lang}/blog/${row.slug}/`,
      },
    });
  });

  // Protected n8n publish/upsert endpoint (single-language article)
  app.post("/api/v1/blog/posts", async (request, reply) => {
    const providedKey = request.headers["x-blog-api-key"];
    const keyStr = Array.isArray(providedKey) ? providedKey[0] : providedKey;
    if (!verifyBlogApiKey(keyStr, env.blogApiKey)) {
      return reply.status(401).send({ error: "INVALID_BLOG_API_KEY" });
    }

    const parsed = UpsertBlogPostSchema.safeParse(request.body);
    if (!parsed.success) {
      return reply.status(400).send({
        error: "VALIDATION_ERROR",
        details: parsed.error.flatten(),
      });
    }

    const data = parsed.data;
    const cleanSlug = slugify(data.slug || data.title);
    if (cleanSlug.length < 2) {
      return reply.status(400).send({ error: "INVALID_SLUG" });
    }

    const readingMins = data.readingTimeMinutes ?? estimateReadingMinutes(data.contentMarkdown);
    const pubDate = data.publishedAt ? new Date(data.publishedAt) : new Date();
    const tagsJson = JSON.stringify(data.tags);
    const faqsJson = JSON.stringify(data.faqs ?? []);
    const translationKey = data.translationKey ?? null;

    const result = await db.execute(sql`
      INSERT INTO blog_posts (
        lang, slug, translation_key, title, description, content_markdown,
        author, category, tags_json, target_keyword, reading_time_minutes,
        faqs_json, status, published_at, updated_at
      )
      VALUES (
        ${data.lang}, ${cleanSlug}, ${translationKey}, ${data.title}, ${data.description},
        ${data.contentMarkdown}, ${data.author}, ${data.category}, ${tagsJson},
        ${data.targetKeyword}, ${readingMins}, ${faqsJson}, ${data.status},
        ${pubDate.toISOString()}::timestamptz, NOW()
      )
      ON CONFLICT (lang, slug) DO UPDATE SET
        translation_key = EXCLUDED.translation_key,
        title = EXCLUDED.title,
        description = EXCLUDED.description,
        content_markdown = EXCLUDED.content_markdown,
        author = EXCLUDED.author,
        category = EXCLUDED.category,
        tags_json = EXCLUDED.tags_json,
        target_keyword = EXCLUDED.target_keyword,
        reading_time_minutes = EXCLUDED.reading_time_minutes,
        faqs_json = EXCLUDED.faqs_json,
        status = EXCLUDED.status,
        updated_at = NOW()
      RETURNING id, lang, slug, status, published_at
    `);

    const saved = result.rows[0] as Record<string, unknown>;
    return reply.status(201).send({
      ok: true,
      id: saved.id,
      lang: saved.lang,
      slug: saved.slug,
      status: saved.status,
      url: `https://memorialo.com/${saved.lang}/blog/${saved.slug}/`,
    });
  });

  // Protected delete endpoint
  app.delete("/api/v1/blog/posts/:lang/:slug", async (request, reply) => {
    const providedKey = request.headers["x-blog-api-key"];
    const keyStr = Array.isArray(providedKey) ? providedKey[0] : providedKey;
    if (!verifyBlogApiKey(keyStr, env.blogApiKey)) {
      return reply.status(401).send({ error: "INVALID_BLOG_API_KEY" });
    }

    const params = request.params as { lang: string; slug: string };
    const langParsed = BlogLangSchema.safeParse(params.lang);
    if (!langParsed.success) {
      return reply.status(400).send({ error: "INVALID_LANG" });
    }

    await db.execute(sql`
      DELETE FROM blog_posts
      WHERE lang = ${langParsed.data} AND slug = ${params.slug}
    `);

    return reply.status(200).send({ ok: true });
  });
}

function safeParseJsonArray<T>(raw: unknown): T[] {
  if (typeof raw !== "string") return [];
  try {
    const parsed = JSON.parse(raw);
    return Array.isArray(parsed) ? (parsed as T[]) : [];
  } catch {
    return [];
  }
}
