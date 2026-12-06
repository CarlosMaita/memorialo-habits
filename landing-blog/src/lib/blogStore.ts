import type { SupportedLocale } from "@memorialo/shared-contracts";
import { getCollection, type CollectionEntry } from "astro:content";

export interface BlogFaq {
  question: string;
  answer: string;
}

export interface TocHeading {
  depth: number;
  slug: string;
  text: string;
}

export interface UnifiedBlogPost {
  source: "mdx" | "db";
  lang: SupportedLocale;
  slug: string;
  translationKey: string | null;
  title: string;
  description: string;
  pubDate: Date;
  updatedDate?: Date;
  author: string;
  category: string;
  tags: string[];
  targetKeyword: string;
  readingTimeMinutes: number;
  faqs: BlogFaq[];
  contentMarkdown?: string;
  mdxEntry?: CollectionEntry<"blog">;
}

interface ApiBlogPostDto {
  id: string;
  lang: SupportedLocale;
  slug: string;
  translationKey?: string | null;
  title: string;
  description: string;
  contentMarkdown?: string;
  author: string;
  category: string;
  tags: string[];
  targetKeyword: string;
  readingTimeMinutes: number;
  faqs?: BlogFaq[];
  publishedAt: string;
  updatedAt?: string;
}

function getApiBaseUrl(): string {
  return (process.env.MEMORIALO_API_URL || "https://memorialo.com").replace(/\/$/, "");
}

function fromMdxEntry(entry: CollectionEntry<"blog">): UnifiedBlogPost {
  return {
    source: "mdx",
    lang: entry.data.lang,
    slug: entry.data.slug,
    translationKey: entry.data.translationKey ?? null,
    title: entry.data.title,
    description: entry.data.description,
    pubDate: entry.data.pubDate,
    updatedDate: entry.data.updatedDate,
    author: entry.data.author,
    category: entry.data.category,
    tags: entry.data.tags,
    targetKeyword: entry.data.targetKeyword,
    readingTimeMinutes: entry.data.readingTimeMinutes,
    faqs: entry.data.faqs ?? [],
    mdxEntry: entry,
  };
}

function fromApiDto(dto: ApiBlogPostDto): UnifiedBlogPost {
  return {
    source: "db",
    lang: dto.lang,
    slug: dto.slug,
    translationKey: dto.translationKey ?? null,
    title: dto.title,
    description: dto.description,
    pubDate: new Date(dto.publishedAt),
    updatedDate: dto.updatedAt ? new Date(dto.updatedAt) : undefined,
    author: dto.author || "Memorialo Editorial",
    category: dto.category || "habit-science",
    tags: Array.isArray(dto.tags) && dto.tags.length > 0 ? dto.tags : ["habits"],
    targetKeyword: dto.targetKeyword || "",
    readingTimeMinutes: dto.readingTimeMinutes || 5,
    faqs: Array.isArray(dto.faqs) ? dto.faqs : [],
    contentMarkdown: dto.contentMarkdown,
  };
}

async function fetchDbPosts(lang?: SupportedLocale): Promise<UnifiedBlogPost[]> {
  const controller = new AbortController();
  const timer = setTimeout(() => controller.abort(), 3500);
  try {
    const query = lang ? `?lang=${encodeURIComponent(lang)}&limit=100` : "?limit=200";
    const res = await fetch(`${getApiBaseUrl()}/api/v1/blog/posts${query}`, {
      signal: controller.signal,
      headers: { Accept: "application/json" },
    });
    if (!res.ok) return [];
    const data = (await res.json()) as { posts?: ApiBlogPostDto[] };
    return (data.posts ?? []).map(fromApiDto);
  } catch {
    return [];
  } finally {
    clearTimeout(timer);
  }
}

async function fetchDbPostBySlug(
  lang: SupportedLocale,
  slug: string,
): Promise<UnifiedBlogPost | null> {
  const controller = new AbortController();
  const timer = setTimeout(() => controller.abort(), 3500);
  try {
    const res = await fetch(
      `${getApiBaseUrl()}/api/v1/blog/posts/${encodeURIComponent(lang)}/${encodeURIComponent(slug)}`,
      {
        signal: controller.signal,
        headers: { Accept: "application/json" },
      },
    );
    if (!res.ok) return null;
    const data = (await res.json()) as { post?: ApiBlogPostDto };
    return data.post ? fromApiDto(data.post) : null;
  } catch {
    return null;
  } finally {
    clearTimeout(timer);
  }
}

export async function getUnifiedPostsByLang(lang: SupportedLocale): Promise<UnifiedBlogPost[]> {
  const [mdxEntries, dbPosts] = await Promise.all([
    getCollection("blog", ({ data }) => data.lang === lang),
    fetchDbPosts(lang),
  ]);

  const bySlug = new Map<string, UnifiedBlogPost>();
  for (const entry of mdxEntries) {
    bySlug.set(entry.data.slug, fromMdxEntry(entry));
  }
  for (const dbPost of dbPosts) {
    bySlug.set(dbPost.slug, dbPost);
  }

  return Array.from(bySlug.values()).sort(
    (a, b) => b.pubDate.valueOf() - a.pubDate.valueOf(),
  );
}

export async function getUnifiedPostAndSiblings(
  lang: SupportedLocale,
  slug: string,
): Promise<{ post: UnifiedBlogPost | null; siblings: UnifiedBlogPost[] }> {
  const [dbPost, allMdx] = await Promise.all([
    fetchDbPostBySlug(lang, slug),
    getCollection("blog"),
  ]);

  const mdxMatch = allMdx.find((p) => p.data.lang === lang && p.data.slug === slug);
  const post = dbPost ?? (mdxMatch ? fromMdxEntry(mdxMatch) : null);
  if (!post) return { post: null, siblings: [] };

  if (!post.translationKey) {
    return { post, siblings: [post] };
  }

  const allDb = await fetchDbPosts();
  const allCombined = [...allMdx.map(fromMdxEntry), ...allDb];
  const siblingMap = new Map<string, UnifiedBlogPost>();
  for (const p of allCombined) {
    if (p.translationKey && p.translationKey === post.translationKey) {
      siblingMap.set(`${p.lang}:${p.slug}`, p);
    }
  }
  siblingMap.set(`${post.lang}:${post.slug}`, post);

  return { post, siblings: Array.from(siblingMap.values()) };
}

function escapeHtml(text: string): string {
  return text
    .replace(/&/g, "&amp;")
    .replace(/</g, "&lt;")
    .replace(/>/g, "&gt;")
    .replace(/"/g, "&quot;");
}

function slugifyHeading(text: string): string {
  return text
    .normalize("NFD")
    .replace(/[\u0300-\u036f]/g, "")
    .toLowerCase()
    .replace(/[^a-z0-9]+/g, "-")
    .replace(/^-+|-+$/g, "");
}

function formatInline(raw: string): string {
  let out = escapeHtml(raw);
  out = out.replace(
    /\[([^\]]+)\]\((https?:\/\/[^)\s]+|\/[^)\s]*)\)/g,
    '<a href="$2" rel="noopener">$1</a>',
  );
  out = out.replace(/`([^`]+)`/g, "<code>$1</code>");
  out = out.replace(/\*\*([^*]+)\*\*/g, "<strong>$1</strong>");
  out = out.replace(/\*([^*]+)\*/g, "<em>$1</em>");
  return out;
}

export function renderMarkdownWithHeadings(markdown: string): {
  html: string;
  headings: TocHeading[];
} {
  const lines = markdown.replace(/\r\n/g, "\n").split("\n");
  const headings: TocHeading[] = [];
  const htmlParts: string[] = [];

  let inUl = false;
  let inOl = false;
  let paragraphBuf: string[] = [];

  const flushParagraph = () => {
    if (paragraphBuf.length > 0) {
      htmlParts.push(`<p>${formatInline(paragraphBuf.join(" "))}</p>`);
      paragraphBuf = [];
    }
  };
  const closeLists = () => {
    if (inUl) {
      htmlParts.push("</ul>");
      inUl = false;
    }
    if (inOl) {
      htmlParts.push("</ol>");
      inOl = false;
    }
  };

  for (const rawLine of lines) {
    const line = rawLine.trim();
    if (!line) {
      flushParagraph();
      closeLists();
      continue;
    }

    const h3 = line.match(/^###\s+(.+)$/);
    if (h3) {
      flushParagraph();
      closeLists();
      const text = h3[1].trim();
      const slug = slugifyHeading(text);
      headings.push({ depth: 3, slug, text });
      htmlParts.push(`<h3 id="${slug}">${formatInline(text)}</h3>`);
      continue;
    }

    const h2 = line.match(/^##\s+(.+)$/);
    if (h2) {
      flushParagraph();
      closeLists();
      const text = h2[1].trim();
      const slug = slugifyHeading(text);
      headings.push({ depth: 2, slug, text });
      htmlParts.push(`<h2 id="${slug}">${formatInline(text)}</h2>`);
      continue;
    }

    const bq = line.match(/^>\s*(.+)$/);
    if (bq) {
      flushParagraph();
      closeLists();
      htmlParts.push(`<blockquote><p>${formatInline(bq[1])}</p></blockquote>`);
      continue;
    }

    const ul = line.match(/^[-*]\s+(.+)$/);
    if (ul) {
      flushParagraph();
      if (inOl) {
        htmlParts.push("</ol>");
        inOl = false;
      }
      if (!inUl) {
        htmlParts.push("<ul>");
        inUl = true;
      }
      htmlParts.push(`<li>${formatInline(ul[1])}</li>`);
      continue;
    }

    const ol = line.match(/^\d+\.\s+(.+)$/);
    if (ol) {
      flushParagraph();
      if (inUl) {
        htmlParts.push("</ul>");
        inUl = false;
      }
      if (!inOl) {
        htmlParts.push("<ol>");
        inOl = true;
      }
      htmlParts.push(`<li>${formatInline(ol[1])}</li>`);
      continue;
    }

    paragraphBuf.push(line);
  }

  flushParagraph();
  closeLists();

  return {
    html: htmlParts.join("\n"),
    headings,
  };
}
