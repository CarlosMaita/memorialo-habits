import { loadEnv } from "../config/env.js";
import { MEMORIALO_MIGRATION_SQL, createPoolDatabase } from "./client.js";

async function runMigrate(): Promise<void> {
  const env = loadEnv();
  const { pool, close } = createPoolDatabase(env.databaseUrl);
  try {
    await pool.query("CREATE EXTENSION IF NOT EXISTS pgcrypto;");
    await pool.query(MEMORIALO_MIGRATION_SQL);
    console.log("Memorialo PostgreSQL schema migrated successfully.");
  } finally {
    await close();
  }
}

runMigrate().catch((err) => {
  console.error("Migration failed:", err);
  process.exit(1);
});
