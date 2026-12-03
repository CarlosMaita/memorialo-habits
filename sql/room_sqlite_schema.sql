-- ============================================================================
-- Memorialo Local Offline-First Schema (Android Room / SQLite 3)
-- Works 100% offline without login; merges seamlessly upon Email registration
-- ============================================================================

PRAGMA foreign_keys = ON;

-- 1. Singleton Local App & Monetization State
CREATE TABLE IF NOT EXISTS local_app_state (
    id INTEGER PRIMARY KEY CHECK (id = 1),
    local_device_id TEXT NOT NULL,
    logged_in_user_id TEXT,                  -- NULL when operating anonymously offline
    logged_in_email TEXT,
    preferred_locale TEXT NOT NULL DEFAULT 'en' CHECK (preferred_locale IN ('en', 'es', 'pt')),
    locale_confirmed_on_register INTEGER NOT NULL DEFAULT 0 CHECK (locale_confirmed_on_register IN (0, 1)),
    last_pull_server_version INTEGER NOT NULL DEFAULT 0,
    is_pro_cached INTEGER NOT NULL DEFAULT 0 CHECK (is_pro_cached IN (0, 1)),
    pro_entitlement_until_ms INTEGER,
    pro_monthly_freezes_remaining INTEGER NOT NULL DEFAULT 0,
    extra_habit_credits INTEGER NOT NULL DEFAULT 0,
    week_edit_unlocked_until_ms INTEGER NOT NULL DEFAULT 0,
    updated_at_ms INTEGER NOT NULL
);

-- 2. Habits (4 Core Pillars: Desire + Habit Title + Intensity + Frequency)
CREATE TABLE IF NOT EXISTS habits (
    id TEXT PRIMARY KEY NOT NULL,            -- UUIDv7 generated locally
    user_id TEXT,                            -- NULL until user registers/logs in via Email
    desire TEXT NOT NULL CHECK (length(trim(desire)) > 0),
    title TEXT NOT NULL CHECK (length(trim(title)) > 0),
    intensity_type TEXT NOT NULL CHECK (intensity_type IN ('TIME', 'QUANTITY')),
    target_intensity INTEGER NOT NULL CHECK (target_intensity > 0),
    intensity_unit TEXT NOT NULL,
    frequency_type TEXT NOT NULL CHECK (frequency_type IN ('DAILY', 'SPECIFIC_DAYS', 'TIMES_PER_WEEK')),
    frequency_value INTEGER NOT NULL DEFAULT 127 CHECK (frequency_value BETWEEN 1 AND 127),
    started_on TEXT NOT NULL,                -- ISO LocalDate YYYY-MM-DD
    consolidation_goal_days INTEGER NOT NULL DEFAULT 21 CHECK (consolidation_goal_days = 21),
    consolidated_days_count INTEGER NOT NULL DEFAULT 0 CHECK (consolidated_days_count >= 0),
    consolidated_at_ms INTEGER,              -- Populated once consolidated_days_count reaches 21
    current_streak INTEGER NOT NULL DEFAULT 0 CHECK (current_streak >= 0),
    best_streak INTEGER NOT NULL DEFAULT 0 CHECK (best_streak >= 0),
    color_hex TEXT NOT NULL DEFAULT '#10B981',
    is_archived INTEGER NOT NULL DEFAULT 0 CHECK (is_archived IN (0, 1)),
    client_updated_at_ms INTEGER NOT NULL,
    server_version INTEGER NOT NULL DEFAULT 0,
    deleted_at_ms INTEGER
);

CREATE INDEX IF NOT EXISTS idx_local_habits_active
    ON habits (is_archived, deleted_at_ms);

-- 3. Daily Habit Logs (Powers 21-day Consolidation Grid & 365-day GitHub Heatmap)
CREATE TABLE IF NOT EXISTS habit_daily_logs (
    id TEXT PRIMARY KEY NOT NULL,
    habit_id TEXT NOT NULL REFERENCES habits(id) ON DELETE CASCADE,
    user_id TEXT,
    log_date TEXT NOT NULL,                  -- YYYY-MM-DD in device local timezone
    logged_intensity INTEGER NOT NULL DEFAULT 0 CHECK (logged_intensity >= 0),
    manual_intensity INTEGER NOT NULL DEFAULT 0 CHECK (manual_intensity >= 0),
    timer_intensity_seconds INTEGER NOT NULL DEFAULT 0 CHECK (timer_intensity_seconds >= 0),
    target_snapshot INTEGER NOT NULL CHECK (target_snapshot > 0),
    intensity_level INTEGER NOT NULL CHECK (intensity_level BETWEEN 0 AND 4),
    status TEXT NOT NULL CHECK (status IN ('COMPLETED', 'PARTIAL', 'FROZEN', 'MISSED')),
    unlock_source TEXT NOT NULL DEFAULT 'LIVE' CHECK (unlock_source IN ('LIVE', 'REWARDED_AD_WEEK', 'PRO_EDIT')),
    notes TEXT,
    client_updated_at_ms INTEGER NOT NULL,
    server_version INTEGER NOT NULL DEFAULT 0,
    UNIQUE (habit_id, log_date)
);

CREATE INDEX IF NOT EXISTS idx_local_logs_habit_date
    ON habit_daily_logs (habit_id, log_date DESC);

-- 4. Stopwatch / Timer Sessions (For TIME habits)
CREATE TABLE IF NOT EXISTS habit_timer_sessions (
    id TEXT PRIMARY KEY NOT NULL,
    habit_id TEXT NOT NULL REFERENCES habits(id) ON DELETE CASCADE,
    user_id TEXT,
    log_date TEXT NOT NULL,
    started_at_ms INTEGER NOT NULL,
    ended_at_ms INTEGER NOT NULL,
    duration_seconds INTEGER NOT NULL CHECK (duration_seconds > 0),
    client_updated_at_ms INTEGER NOT NULL,
    server_version INTEGER NOT NULL DEFAULT 0
);

CREATE INDEX IF NOT EXISTS idx_local_timer_habit_date
    ON habit_timer_sessions (habit_id, log_date);

-- 5. Active Foreground Service Timer State (Survives screen lock & process death)
CREATE TABLE IF NOT EXISTS active_timer_state (
    habit_id TEXT PRIMARY KEY NOT NULL REFERENCES habits(id) ON DELETE CASCADE,
    state TEXT NOT NULL CHECK (state IN ('RUNNING', 'PAUSED')),
    started_wall_clock_ms INTEGER NOT NULL,
    started_elapsed_realtime_ms INTEGER NOT NULL,
    accumulated_seconds_before_pause INTEGER NOT NULL DEFAULT 0 CHECK (accumulated_seconds_before_pause >= 0),
    updated_at_ms INTEGER NOT NULL
);

-- 6. Streak Freeze Events
CREATE TABLE IF NOT EXISTS streak_freeze_events (
    id TEXT PRIMARY KEY NOT NULL,
    habit_id TEXT NOT NULL REFERENCES habits(id) ON DELETE CASCADE,
    user_id TEXT,
    frozen_date TEXT NOT NULL,
    funding_source TEXT NOT NULL CHECK (funding_source IN ('REWARDED_AD', 'PRO_QUOTA')),
    ad_nonce TEXT,
    client_updated_at_ms INTEGER NOT NULL,
    server_version INTEGER NOT NULL DEFAULT 0,
    UNIQUE (habit_id, frozen_date)
);

-- 7. Offline Mutation Outbox Queue (Drained by WorkManager when online & authenticated)
CREATE TABLE IF NOT EXISTS sync_outbox (
    mutation_id TEXT PRIMARY KEY NOT NULL,   -- UUIDv7
    entity_type TEXT NOT NULL CHECK (entity_type IN ('HABIT', 'DAILY_LOG', 'TIMER_SESSION', 'STREAK_FREEZE')),
    entity_id TEXT NOT NULL,
    operation TEXT NOT NULL CHECK (operation IN ('INSERT', 'UPSERT', 'DELETE')),
    payload_json TEXT NOT NULL,
    created_at_ms INTEGER NOT NULL,
    retry_count INTEGER NOT NULL DEFAULT 0,
    last_error TEXT
);

CREATE INDEX IF NOT EXISTS idx_sync_outbox_fifo
    ON sync_outbox (created_at_ms ASC);
