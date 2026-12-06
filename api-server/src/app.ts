import cors from "@fastify/cors";
import helmet from "@fastify/helmet";
import rateLimit from "@fastify/rate-limit";
import Fastify, { type FastifyInstance } from "fastify";
import { loadEnv, type AppEnv } from "./config/env.js";
import type { MemorialoDb } from "./db/client.js";
import { ConsoleEmailSender, ResendEmailSender, type EmailSender } from "./i18n/emails.js";
import { registerAuthRoutes } from "./modules/auth/auth.routes.js";
import { registerBlogRoutes } from "./modules/blog/blog.routes.js";
import { registerMonetizationRoutes } from "./modules/monetization/monetization.routes.js";
import { registerSyncRoutes } from "./modules/sync/sync.routes.js";

export interface CreateAppOptions {
  db: MemorialoDb;
  env?: Partial<AppEnv>;
  emailSender?: EmailSender;
  logger?: boolean;
}

export async function createApp(options: CreateAppOptions): Promise<FastifyInstance> {
  const env = loadEnv(options.env);
  const emailSender =
    options.emailSender ??
    (env.resendApiKey.trim().length > 0
      ? new ResendEmailSender(env.resendApiKey.trim(), env.emailFrom)
      : new ConsoleEmailSender());

  const app = Fastify({
    logger: options.logger ?? false,
  });

  await app.register(helmet);
  await app.register(cors, {
    origin: env.corsOrigin === "*" ? true : env.corsOrigin.split(",").map((s) => s.trim()),
    credentials: true,
  });
  await app.register(rateLimit, {
    global: false,
  });

  app.get("/health", async () => ({
    status: "ok",
    service: "memorialo-api",
    authMode: "EMAIL_PASSWORD_ONLY",
    locales: ["en", "es", "pt"],
  }));

  await registerAuthRoutes(app, { db: options.db, env, emailSender });
  await registerBlogRoutes(app, { db: options.db, env });
  await registerSyncRoutes(app, { db: options.db, env });
  await registerMonetizationRoutes(app, { db: options.db, env });

  return app;
}
