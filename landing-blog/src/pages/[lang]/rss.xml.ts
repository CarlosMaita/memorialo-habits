import rss from "@astrojs/rss";
import { SUPPORTED_LOCALES, type SupportedLocale } from "@memorialo/shared-contracts";
import type { APIContext } from "astro";
import { getCollection } from "astro:content";
import { getUiCopy } from "../../i18n/translations";

export const prerender = true;

export function getStaticPaths() {
  return SUPPORTED_LOCALES.map((lang) => ({
    params: { lang },
  }));
}

export async function GET(context: APIContext) {
  const lang = context.params.lang as SupportedLocale;
  const copy = getUiCopy(lang);
  const posts = (await getCollection("blog", ({ data }) => data.lang === lang)).sort(
    (a, b) => b.data.pubDate.valueOf() - a.data.pubDate.valueOf(),
  );

  return rss({
    title: copy.seo.blogTitle,
    description: copy.seo.blogDescription,
    site: context.site ?? "https://memorialo.com",
    items: posts.map((post) => ({
      title: post.data.title,
      pubDate: post.data.pubDate,
      description: post.data.description,
      link: `/${lang}/blog/${post.data.slug}/`,
    })),
  });
}
