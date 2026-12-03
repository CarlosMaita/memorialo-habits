import { createApp } from "./app.js";
import { loadEnv } from "./config/env.js";
import { MEMORIALO_MIGRATION_SQL, createPoolDatabase } from "./db/client.js";

async function main(): Promise<void> {
  const env = loadEnv();
  const { db, pool, close } = createPoolDatabase(env.databaseUrl);

  await pool.query("CREATE EXTENSION IF NOT EXISTS pgcrypto;");
  await pool.query(MEMORIALO_MIGRATION_SQL);

  const app = await createApp({
    db,
    env,
    logger: true,
  });

  const shutdown = async () => {
    await app.close();
    await close();
    process.exit(0);
  };

  process.on("SIGINT", shutdown);
  process.on("SIGTERM", shutdown);

  await app.listen({ port: env.port, host: env.host });
}

main().catch((err) => {
  console.error("Fatal API startup error:", err);
  process.exit(1);
});
