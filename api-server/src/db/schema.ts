import { sql } from "drizzle-orm";
import {
  bigint,
  boolean,
  char,
  check,
  date,
  index,
  integer,
  pgSequence,
  pgTable,
  smallint,
  text,
  timestamp,
  uniqueIndex,
  uuid,
  varchar,
} from "drizzle-orm/pg-core";

/**
 * Shared monotonic sequence across all synced tables so `sinceVersion` pull cursors
 * never skip mutations between tables.
 */
export const syncVersionSeq = pgSequence("sync_version_seq", {
  startWith: 1,
  increment: 1,
});

// 1. Users (Email + Password ONLY; Google OAuth excluded in MVP)
export const users = pgTable(
  "users",
  {
    id: uuid("id").defaultRandom().primaryKey(),
    email: varchar("email", { length: 254 }).notNull().unique(),
    passwordHash: text("password_hash").notNull(),
    displayName: varchar("display_name", { length: 80 }).notNull().default(""),
    preferredLocale: varchar("preferred_locale", { length: 5 }).notNull().default("en"),
    timezone: varchar("timezone", { length: 64 }).notNull().default("UTC"),
    isPro: boolean("is_pro").notNull().default(false),
    proExpiresAt: timestamp("pro_expires_at", { withTimezone: true }),
    proMonthlyFreezesRemaining: smallint("pro_monthly_freezes_remaining").notNull().default(0),
    extraHabitCredits: smallint("extra_habit_credits").notNull().default(0),
    emailVerifiedAt: timestamp("email_verified_at", { withTimezone: true }),
    createdAt: timestamp("created_at", { withTimezone: true }).notNull().defaultNow(),
    updatedAt: timestamp("updated_at", { withTimezone: true }).notNull().defaultNow(),
  },
  (table) => [
    index("idx_users_email").on(table.email),
    check("chk_users_preferred_locale", sql`${table.preferredLocale} IN ('en', 'es', 'pt')`),
  ],
);

// 2. Rotating Refresh Token Sessions
export const authSessions = pgTable(
  "auth_sessions",
  {
    id: uuid("id").defaultRandom().primaryKey(),
    userId: uuid("user_id")
      .notNull()
      .references(() => users.id, { onDelete: "cascade" }),
    refreshTokenHash: char("refresh_token_hash", { length: 64 }).notNull().unique(),
    deviceId: varchar("device_id", { length: 64 }).notNull(),
    deviceName: varchar("device_name", { length: 120 }).notNull().default("Android Device"),
    expiresAt: timestamp("expires_at", { withTimezone: true }).notNull(),
    revokedAt: timestamp("revoked_at", { withTimezone: true }),
    createdAt: timestamp("created_at", { withTimezone: true }).notNull().defaultNow(),
  },
  (table) => [index("idx_auth_sessions_user_device").on(table.userId, table.deviceId)],
);

// 3. Password Reset Tokens
export const passwordResetTokens = pgTable("password_reset_tokens", {
  id: uuid("id").defaultRandom().primaryKey(),
  userId: uuid("user_id")
    .notNull()
    .references(() => users.id, { onDelete: "cascade" }),
  tokenHash: char("token_hash", { length: 64 }).notNull().unique(),
  expiresAt: timestamp("expires_at", { withTimezone: true }).notNull(),
  usedAt: timestamp("used_at", { withTimezone: true }),
  createdAt: timestamp("created_at", { withTimezone: true }).notNull().defaultNow(),
});

// 4. Habits (4 Core Pillars: Desire + Habit Title + Intensity + Frequency)
export const habits = pgTable(
  "habits",
  {
    id: uuid("id").primaryKey(),
    userId: uuid("user_id")
      .notNull()
      .references(() => users.id, { onDelete: "cascade" }),
    desire: text("desire").notNull(),
    title: text("title").notNull(),
    intensityType: varchar("intensity_type", { length: 16 }).notNull(),
    targetIntensity: integer("target_intensity").notNull(),
    intensityUnit: varchar("intensity_unit", { length: 24 }).notNull(),
    frequencyType: varchar("frequency_type", { length: 20 }).notNull(),
    frequencyValue: integer("frequency_value").notNull().default(127),
    startedOn: date("started_on").notNull(),
    consolidationGoalDays: smallint("consolidation_goal_days").notNull().default(21),
    consolidatedDaysCount: integer("consolidated_days_count").notNull().default(0),
    consolidatedAt: timestamp("consolidated_at", { withTimezone: true }),
    currentStreak: integer("current_streak").notNull().default(0),
    bestStreak: integer("best_streak").notNull().default(0),
    colorHex: char("color_hex", { length: 7 }).notNull().default("#10B981"),
    isArchived: boolean("is_archived").notNull().default(false),
    clientUpdatedAt: timestamp("client_updated_at", { withTimezone: true }).notNull(),
    serverVersion: bigint("server_version", { mode: "number" })
      .notNull()
      .default(sql`nextval('sync_version_seq')`),
    createdAt: timestamp("created_at", { withTimezone: true }).notNull().defaultNow(),
    deletedAt: timestamp("deleted_at", { withTimezone: true }),
  },
  (table) => [
    index("idx_habits_user_version").on(table.userId, table.serverVersion),
    check("chk_habits_intensity_type", sql`${table.intensityType} IN ('TIME', 'QUANTITY')`),
    check(
      "chk_habits_frequency_type",
      sql`${table.frequencyType} IN ('DAILY', 'SPECIFIC_DAYS', 'TIMES_PER_WEEK')`,
    ),
    check("chk_habits_target_positive", sql`${table.targetIntensity} > 0`),
    check("chk_habits_frequency_value", sql`${table.frequencyValue} BETWEEN 1 AND 127`),
  ],
);

// 5. Daily Habit Intensity Logs (21-day consolidation & 365-day GitHub heatmap)
export const habitDailyLogs = pgTable(
  "habit_daily_logs",
  {
    id: uuid("id").primaryKey(),
    habitId: uuid("habit_id")
      .notNull()
      .references(() => habits.id, { onDelete: "cascade" }),
    userId: uuid("user_id")
      .notNull()
      .references(() => users.id, { onDelete: "cascade" }),
    logDate: date("log_date").notNull(),
    loggedIntensity: integer("logged_intensity").notNull().default(0),
    manualIntensity: integer("manual_intensity").notNull().default(0),
    timerIntensitySeconds: integer("timer_intensity_seconds").notNull().default(0),
    targetSnapshot: integer("target_snapshot").notNull(),
    intensityLevel: smallint("intensity_level").notNull(),
    status: varchar("status", { length: 16 }).notNull(),
    unlockSource: varchar("unlock_source", { length: 24 }).notNull().default("LIVE"),
    notes: text("notes"),
    clientUpdatedAt: timestamp("client_updated_at", { withTimezone: true }).notNull(),
    serverVersion: bigint("server_version", { mode: "number" })
      .notNull()
      .default(sql`nextval('sync_version_seq')`),
  },
  (table) => [
    uniqueIndex("uq_daily_logs_habit_date").on(table.habitId, table.logDate),
    index("idx_daily_logs_user_version").on(table.userId, table.serverVersion),
    index("idx_daily_logs_habit_date").on(table.habitId, table.logDate),
    check("chk_daily_logs_level", sql`${table.intensityLevel} BETWEEN 0 AND 4`),
    check("chk_daily_logs_status", sql`${table.status} IN ('COMPLETED', 'PARTIAL', 'FROZEN', 'MISSED')`),
    check(
      "chk_daily_logs_unlock_source",
      sql`${table.unlockSource} IN ('LIVE', 'REWARDED_AD_WEEK', 'PRO_EDIT')`,
    ),
  ],
);

// 6. Stopwatch / Timer Sessions (Append-only idempotent sync)
export const habitTimerSessions = pgTable(
  "habit_timer_sessions",
  {
    id: uuid("id").primaryKey(),
    habitId: uuid("habit_id")
      .notNull()
      .references(() => habits.id, { onDelete: "cascade" }),
    userId: uuid("user_id")
      .notNull()
      .references(() => users.id, { onDelete: "cascade" }),
    logDate: date("log_date").notNull(),
    startedAt: timestamp("started_at", { withTimezone: true }).notNull(),
    endedAt: timestamp("ended_at", { withTimezone: true }).notNull(),
    durationSeconds: integer("duration_seconds").notNull(),
    clientUpdatedAt: timestamp("client_updated_at", { withTimezone: true }).notNull(),
    serverVersion: bigint("server_version", { mode: "number" })
      .notNull()
      .default(sql`nextval('sync_version_seq')`),
  },
  (table) => [
    index("idx_timer_sessions_user_version").on(table.userId, table.serverVersion),
    index("idx_timer_sessions_habit_date").on(table.habitId, table.logDate),
    check("chk_timer_duration_positive", sql`${table.durationSeconds} > 0`),
  ],
);

// 7. Streak Freeze Events
export const streakFreezeEvents = pgTable(
  "streak_freeze_events",
  {
    id: uuid("id").primaryKey(),
    userId: uuid("user_id")
      .notNull()
      .references(() => users.id, { onDelete: "cascade" }),
    habitId: uuid("habit_id")
      .notNull()
      .references(() => habits.id, { onDelete: "cascade" }),
    frozenDate: date("frozen_date").notNull(),
    fundingSource: varchar("funding_source", { length: 20 }).notNull(),
    adGrantId: uuid("ad_grant_id"),
    clientUpdatedAt: timestamp("client_updated_at", { withTimezone: true }).notNull(),
    serverVersion: bigint("server_version", { mode: "number" })
      .notNull()
      .default(sql`nextval('sync_version_seq')`),
  },
  (table) => [
    uniqueIndex("uq_freeze_habit_date").on(table.habitId, table.frozenDate),
    index("idx_freeze_events_user_version").on(table.userId, table.serverVersion),
    check("chk_freeze_funding", sql`${table.fundingSource} IN ('REWARDED_AD', 'PRO_QUOTA')`),
  ],
);

// 8. Rewarded Video Ad Grants (AdMob SSV + Client Nonce Reconciliation)
export const rewardAdGrants = pgTable(
  "reward_ad_grants",
  {
    id: uuid("id").defaultRandom().primaryKey(),
    userId: uuid("user_id").references(() => users.id, { onDelete: "set null" }),
    deviceId: varchar("device_id", { length: 64 }).notNull(),
    actionType: varchar("action_type", { length: 32 }).notNull(),
    clientNonce: varchar("client_nonce", { length: 64 }).notNull().unique(),
    admobTransactionId: varchar("admob_transaction_id", { length: 128 }).unique(),
    ssvVerified: boolean("ssv_verified").notNull().default(false),
    consumedAt: timestamp("consumed_at", { withTimezone: true }),
    expiresAt: timestamp("expires_at", { withTimezone: true }).notNull(),
    createdAt: timestamp("created_at", { withTimezone: true }).notNull().defaultNow(),
  },
  (table) => [
    check(
      "chk_reward_action_type",
      sql`${table.actionType} IN ('CREATE_EXTRA_HABIT', 'UNLOCK_WEEK_LOGS', 'FREEZE_STREAK')`,
    ),
  ],
);

// 9. Subscriptions ($2.99/mo or $24.99/yr -30% via Google Play Billing)
export const subscriptions = pgTable(
  "subscriptions",
  {
    id: uuid("id").defaultRandom().primaryKey(),
    userId: uuid("user_id")
      .notNull()
      .references(() => users.id, { onDelete: "cascade" }),
    provider: varchar("provider", { length: 24 }).notNull().default("GOOGLE_PLAY"),
    productId: varchar("product_id", { length: 64 }).notNull(),
    basePlanId: varchar("base_plan_id", { length: 64 }).notNull(),
    purchaseToken: text("purchase_token").notNull().unique(),
    status: varchar("status", { length: 24 }).notNull(),
    priceMicros: bigint("price_micros", { mode: "number" }).notNull(),
    currencyCode: char("currency_code", { length: 3 }).notNull().default("USD"),
    currentPeriodStart: timestamp("current_period_start", { withTimezone: true }).notNull(),
    currentPeriodEnd: timestamp("current_period_end", { withTimezone: true }).notNull(),
    autoRenewing: boolean("auto_renewing").notNull().default(true),
    updatedAt: timestamp("updated_at", { withTimezone: true }).notNull().defaultNow(),
  },
  (table) => [
    index("idx_subscriptions_user_status").on(table.userId, table.status),
    check(
      "chk_subscription_status",
      sql`${table.status} IN ('ACTIVE', 'GRACE_PERIOD', 'CANCELED', 'EXPIRED', 'PAUSED')`,
    ),
  ],
);

// 10. Idempotency Ledger for Offline Push Sync
export const syncProcessedMutations = pgTable(
  "sync_processed_mutations",
  {
    mutationId: uuid("mutation_id").primaryKey(),
    userId: uuid("user_id")
      .notNull()
      .references(() => users.id, { onDelete: "cascade" }),
    deviceId: varchar("device_id", { length: 64 }).notNull(),
    entityType: varchar("entity_type", { length: 24 }).notNull(),
    processedAt: timestamp("processed_at", { withTimezone: true }).notNull().defaultNow(),
  },
  (table) => [index("idx_sync_mutations_user").on(table.userId, table.processedAt)],
);
