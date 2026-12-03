import mdx from "@astrojs/mdx";
import node from "@astrojs/node";
import sitemap from "@astrojs/sitemap";
import { defineConfig } from "astro/config";

export default defineConfig({
  site: process.env.PUBLIC_SITE_URL ?? "https://memorialo.app",
  output: "server",
  adapter: node({
    mode: "standalone",
  }),
  i18n: {
    locales: ["en", "es", "pt"],
    defaultLocale: "en",
    routing: {
      prefixDefaultLocale: true,
      redirectToDefaultLocale: false,
    },
  },
  integrations: [
    mdx(),
    sitemap({
      i18n: {
        defaultLocale: "en",
        locales: {
          en: "en-US",
          es: "es-ES",
          pt: "pt-BR",
        },
      },
      filter: (page) =>
        page.includes("/en/") || page.includes("/es/") || page.includes("/pt/"),
    }),
  ],
});
