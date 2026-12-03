import fs from "node:fs";
import path from "node:path";
import { fileURLToPath } from "node:url";
import { describe, expect, it } from "vitest";
import { resolveRedirectForUnprefixedPath } from "../src/i18n/geo.js";

const ROOT = path.resolve(path.dirname(fileURLToPath(import.meta.url)), "..");

function parseFrontmatter(raw: string): Record<string, string> {
  const match = raw.match(/^---\r?\n([\s\S]*?)\r?\n---/);
  if (!match) return {};
  const map: Record<string, string> = {};
  for (const line of match[1].split(/\r?\n/)) {
    const kv = line.match(/^([A-Za-z0-9_]+):\s*(.+)$/);
    if (kv) {
      map[kv[1]] = kv[2].replace(/^["']|["']$/g, "").trim();
    }
  }
  return map;
}

describe("Memorialo Trilingual Web & SEO Blog", () => {
  it("routes visitors by Country GeoIP and respects manual memorialo_locale cookie override", () => {
    const brHeaders = new Headers({ "cf-ipcountry": "BR" });
    expect(resolveRedirectForUnprefixedPath("/", brHeaders)?.targetPath).toBe("/pt/");

    const mxHeaders = new Headers({ "x-vercel-ip-country": "MX" });
    expect(resolveRedirectForUnprefixedPath("/", mxHeaders)?.targetPath).toBe("/es/");
    expect(resolveRedirectForUnprefixedPath("/blog", mxHeaders)?.targetPath).toBe("/es/blog/");

    const usHeaders = new Headers({ "x-country-code": "US" });
    expect(resolveRedirectForUnprefixedPath("/", usHeaders)?.targetPath).toBe("/en/");

    // User in Brazil manually switched to English -> cookie wins
    const overrideHeaders = new Headers({
      "cf-ipcountry": "BR",
      cookie: "foo=bar; memorialo_locale=en",
    });
    expect(resolveRedirectForUnprefixedPath("/", overrideHeaders)?.targetPath).toBe("/en/");

    // Localhost without CDN GeoIP headers falls back to Accept-Language
    const localPt = new Headers({ "accept-language": "pt-BR,pt;q=0.9,en;q=0.8" });
    expect(resolveRedirectForUnprefixedPath("/", localPt)?.targetPath).toBe("/pt/");
  });

  it("delivers 15 MDX blog posts (5 translationKeys x 3 locales: en, es, pt)", () => {
    const byKey = new Map<string, Set<string>>();
    let totalFiles = 0;

    for (const locale of ["en", "es", "pt"]) {
      const dir = path.join(ROOT, "src/content/blog", locale);
      const files = fs.readdirSync(dir).filter((f) => f.endsWith(".mdx"));
      expect(files).toHaveLength(5);

      for (const file of files) {
        totalFiles += 1;
        const fm = parseFrontmatter(fs.readFileSync(path.join(dir, file), "utf8"));
        expect(fm.lang).toBe(locale);
        expect(fm.translationKey).toBeTruthy();
        expect(fm.slug).toBeTruthy();
        if (!byKey.has(fm.translationKey)) {
          byKey.set(fm.translationKey, new Set());
        }
        byKey.get(fm.translationKey)!.add(locale);
      }
    }

    expect(totalFiles).toBe(15);
    expect(byKey.size).toBe(5);
    for (const [, locales] of byKey) {
      expect(Array.from(locales).sort()).toEqual(["en", "es", "pt"]);
    }
  });

  it("verifies built static output contains hreflang, canonical, JSON-LD, $2.99/$24.99, sitemap, and robots.txt", () => {
    const clientDir = path.join(ROOT, "dist/client");
    expect(fs.existsSync(path.join(clientDir, "sitemap-index.xml"))).toBe(true);
    expect(fs.existsSync(path.join(clientDir, "robots.txt"))).toBe(true);

    for (const locale of ["en", "es", "pt"]) {
      const htmlPath = path.join(clientDir, locale, "index.html");
      expect(fs.existsSync(htmlPath)).toBe(true);
      const html = fs.readFileSync(htmlPath, "utf8");
      expect(html).toContain(`lang="${locale}"`);
      expect(html).toContain('rel="canonical"');
      expect(html).toContain('hreflang="en"');
      expect(html).toContain('hreflang="es"');
      expect(html).toContain('hreflang="pt"');
      expect(html).toContain('hreflang="x-default"');
      expect(html).toContain("application/ld+json");
      expect(html).toContain("$2.99");
      expect(html).toContain("$24.99");
      expect(fs.existsSync(path.join(clientDir, locale, "rss.xml"))).toBe(true);
      expect(fs.existsSync(path.join(clientDir, locale, "blog/index.html"))).toBe(true);
    }

    // Verify all 15 localized blog post HTML files exist
    const slugsByLocale: Record<string, string[]> = {
      en: [
        "how-to-consolidate-a-habit-in-21-days",
        "desire-habit-intensity-frequency-framework",
        "daily-2-hour-study-habits-senior-developer",
        "tracking-habits-stopwatch-time-vs-quantity",
        "protect-your-habit-streak-without-quitting",
      ],
      es: [
        "como-consolidar-un-habito-en-21-dias",
        "metodo-deseo-habito-intensidad-frecuencia",
        "habitos-de-estudio-diario-senior-developer",
        "medir-habitos-con-cronometro-vs-cantidad",
        "como-proteger-tu-racha-de-habitos",
      ],
      pt: [
        "como-consolidar-um-habito-em-21-dias",
        "metodo-desejo-habito-intensidade-frequencia",
        "habitos-de-estudo-diario-senior-developer",
        "medir-habitos-com-cronometro-vs-quantidade",
        "como-proteger-sua-ofensiva-de-habitos",
      ],
    };

    for (const [locale, slugs] of Object.entries(slugsByLocale)) {
      for (const slug of slugs) {
        const postHtml = path.join(clientDir, locale, "blog", slug, "index.html");
        expect(fs.existsSync(postHtml)).toBe(true);
        const content = fs.readFileSync(postHtml, "utf8");
        expect(content).toContain("BlogPosting");
        expect(content).toContain('hreflang="en"');
        expect(content).toContain('hreflang="es"');
        expect(content).toContain('hreflang="pt"');
      }
    }
  });
});
