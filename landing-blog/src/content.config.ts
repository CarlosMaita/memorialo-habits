import { glob } from "astro/loaders";
import { defineCollection, z } from "astro:content";

const blog = defineCollection({
  loader: glob({ pattern: "**/*.mdx", base: "./src/content/blog" }),
  schema: z.object({
    lang: z.enum(["en", "es", "pt"]),
    translationKey: z.string().min(2).optional(),
    slug: z.string().min(2),
    title: z.string().max(120),
    description: z.string().min(40).max(200),
    pubDate: z.coerce.date(),
    updatedDate: z.coerce.date().optional(),
    author: z.string().default("Memorialo Editorial"),
    category: z.enum([
      "habit-science",
      "memory",
      "methodologies",
      "productivity",
      "career-growth",
      "guides",
    ]),
    tags: z.array(z.string()).min(1),
    targetKeyword: z.string(),
    readingTimeMinutes: z.number().int().positive(),
    faqs: z
      .array(
        z.object({
          question: z.string(),
          answer: z.string(),
        }),
      )
      .optional(),
  }),
});

export const collections = { blog };
