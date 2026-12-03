-- ============================================================================
-- Memorialo Server Database Schema (PostgreSQL 16+ / Neon Serverless Postgres)
-- Auth Scope: Email + Password ONLY (Google OAuth excluded in MVP)
-- ============================================================================

CREATE EXTENSION IF NOT EXISTS pgcrypto;

-- 1. Users (Email + Password authentication; no social OAuth required in MVP)
CREATE TABLE users (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    email VARCHAR(254) NOT NULL UNIQUE,
    password_hash TEXT NOT NULL,
    display_name VARCHAR(80) NOT NULL DEFAULT '',
    preferred_locale VARCHAR(5) NOT NULL DEFAULT 'en' CHECK (preferred_locale IN ('en', 'es', 'pt')),
    timezone VARCHAR(64) NOT NULL DEFAULT 'UTC',
    is_pro BOOLEAN NOT NULL DEFAULT FALSE,
    pro_expires_at TIMESTAMPTZ,
    pro_monthly_freezes_remaining SMALLINT NOT NULL DEFAULT 0,
    extra_habit_credits SMALLINT NOT NULL DEFAULT 0,
    email_verified_at TIMESTAMPTZ,
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    updated_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE INDEX idx_users_email ON users (email);

-- 2. Rotating Refresh Token Sessions
CREATE TABLE auth_sessions (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    user_id UUID NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    refresh_token_hash CHAR(64) NOT NULL UNIQUE,
    device_id VARCHAR(64) NOT NULL,
    device_name VARCHAR(120) NOT NULL DEFAULT 'Android Device',
    expires_at TIMESTAMPTZ NOT NULL,
    revoked_at TIMESTAMPTZ,
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE INDEX idx_auth_sessions_user_device ON auth_sessions (user_id, device_id);

-- 3. Password Reset Tokens (Email recovery flow)
CREATE TABLE password_reset_tokens (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    user_id UUID NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    token_hash CHAR(64) NOT NULL UNIQUE,
    expires_at TIMESTAMPTZ NOT NULL,
    used_at TIMESTAMPTZ,
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

-- 4. Habits (4 Core Pillars: Desire + Habit Title + Intensity + Frequency)
CREATE TABLE habits (
    id UUID PRIMARY KEY, -- Client-generated UUIDv7 for offline-first creation
    user_id UUID NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    desire TEXT NOT NULL CHECK (char_length(trim(desire)) > 0),
    title TEXT NOT NULL CHECK (char_length(trim(title)) > 0),
    intensity_type VARCHAR(16) NOT NULL CHECK (intensity_type IN ('TIME', 'QUANTITY')),
    target_intensity INTEGER NOT NULL CHECK (target_intensity > 0), -- Seconds if TIME, units if QUANTITY
    intensity_unit VARCHAR(24) NOT NULL,                            -- e.g. 'hr', 'min', 'paginas', 'reps'
    frequency_type VARCHAR(20) NOT NULL CHECK (frequency_type IN ('DAILY', 'SPECIFIC_DAYS', 'TIMES_PER_WEEK')),
    frequency_value INTEGER NOT NULL DEFAULT 127 CHECK (frequency_value BETWEEN 1 AND 127),
    started_on DATE NOT NULL,
    consolidation_goal_days SMALLINT NOT NULL DEFAULT 21 CHECK (consolidation_goal_days = 21),
    consolidated_days_count INTEGER NOT NULL DEFAULT 0 CHECK (consolidated_days_count >= 0),
    consolidated_at TIMESTAMPTZ,
    current_streak INTEGER NOT NULL DEFAULT 0 CHECK (current_streak >= 0),
    best_streak INTEGER NOT NULL DEFAULT 0 CHECK (best_streak >= 0),
    color_hex CHAR(7) NOT NULL DEFAULT '#10B981',
    is_archived BOOLEAN NOT NULL DEFAULT FALSE,
    client_updated_at TIMESTAMPTZ NOT NULL,
    server_version BIGSERIAL NOT NULL,
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    deleted_at TIMESTAMPTZ
);

CREATE INDEX idx_habits_user_version ON habits (user_id, server_version);
CREATE INDEX idx_habits_user_active ON habits (user_id) WHERE deleted_at IS NULL AND is_archived = FALSE;

-- 5. Daily Habit Intensity Logs (Drives 21-day consolidation & 365-day GitHub heatmap)
CREATE TABLE habit_daily_logs (
    id UUID PRIMARY KEY,
    habit_id UUID NOT NULL REFERENCES habits(id) ON DELETE CASCADE,
    user_id UUID NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    log_date DATE NOT NULL, -- User's local calendar date (YYYY-MM-DD)
    logged_intensity INTEGER NOT NULL DEFAULT 0 CHECK (logged_intensity >= 0),
    manual_intensity INTEGER NOT NULL DEFAULT 0 CHECK (manual_intensity >= 0),
    timer_intensity_seconds INTEGER NOT NULL DEFAULT 0 CHECK (timer_intensity_seconds >= 0),
    target_snapshot INTEGER NOT NULL CHECK (target_snapshot > 0),
    intensity_level SMALLINT NOT NULL CHECK (intensity_level BETWEEN 0 AND 4),
    status VARCHAR(16) NOT NULL CHECK (status IN ('COMPLETED', 'PARTIAL', 'FROZEN', 'MISSED')),
    unlock_source VARCHAR(24) NOT NULL DEFAULT 'LIVE' CHECK (unlock_source IN ('LIVE', 'REWARDED_AD_WEEK', 'PRO_EDIT')),
    notes TEXT,
    client_updated_at TIMESTAMPTZ NOT NULL,
    server_version BIGSERIAL NOT NULL,
    UNIQUE (habit_id, log_date)
);

CREATE INDEX idx_daily_logs_user_version ON habit_daily_logs (user_id, server_version);
CREATE INDEX idx_daily_logs_habit_date ON habit_daily_logs (habit_id, log_date DESC);

-- 6. Stopwatch / Timer Sessions (Append-only idempotent sync for TIME habits)
CREATE TABLE habit_timer_sessions (
    id UUID PRIMARY KEY, -- Client-generated UUIDv7
    habit_id UUID NOT NULL REFERENCES habits(id) ON DELETE CASCADE,
    user_id UUID NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    log_date DATE NOT NULL,
    started_at TIMESTAMPTZ NOT NULL,
    ended_at TIMESTAMPTZ NOT NULL,
    duration_seconds INTEGER NOT NULL CHECK (duration_seconds > 0),
    client_updated_at TIMESTAMPTZ NOT NULL,
    server_version BIGSERIAL NOT NULL
);

CREATE INDEX idx_timer_sessions_user_version ON habit_timer_sessions (user_id, server_version);
CREATE INDEX idx_timer_sessions_habit_date ON habit_timer_sessions (habit_id, log_date);

-- 7. Streak Freeze Events
CREATE TABLE streak_freeze_events (
    id UUID PRIMARY KEY,
    user_id UUID NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    habit_id UUID NOT NULL REFERENCES habits(id) ON DELETE CASCADE,
    frozen_date DATE NOT NULL,
    funding_source VARCHAR(20) NOT NULL CHECK (funding_source IN ('REWARDED_AD', 'PRO_QUOTA')),
    ad_grant_id UUID,
    client_updated_at TIMESTAMPTZ NOT NULL,
    server_version BIGSERIAL NOT NULL,
    UNIQUE (habit_id, frozen_date)
);

CREATE INDEX idx_freeze_events_user_version ON streak_freeze_events (user_id, server_version);

-- 8. Rewarded Video Ad Grants (AdMob SSV + Client Nonce Reconciliation)
CREATE TABLE reward_ad_grants (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    user_id UUID REFERENCES users(id) ON DELETE SET NULL,
    device_id VARCHAR(64) NOT NULL,
    action_type VARCHAR(32) NOT NULL CHECK (action_type IN ('CREATE_EXTRA_HABIT', 'UNLOCK_WEEK_LOGS', 'FREEZE_STREAK')),
    client_nonce VARCHAR(64) NOT NULL UNIQUE,
    admob_transaction_id VARCHAR(128) UNIQUE,
    ssv_verified BOOLEAN NOT NULL DEFAULT FALSE,
    consumed_at TIMESTAMPTZ,
    expires_at TIMESTAMPTZ NOT NULL,
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

-- 9. Subscriptions ($2.99/mo or Yearly 30% Promo via Google Play Billing)
CREATE TABLE subscriptions (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    user_id UUID NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    provider VARCHAR(24) NOT NULL DEFAULT 'GOOGLE_PLAY',
    product_id VARCHAR(64) NOT NULL,     -- 'memorialo_pro'
    base_plan_id VARCHAR(64) NOT NULL,   -- 'pro-monthly' ($2.99) | 'pro-yearly-30off' ($24.99 / -30%)
    purchase_token TEXT NOT NULL UNIQUE,
    status VARCHAR(24) NOT NULL CHECK (status IN ('ACTIVE', 'GRACE_PERIOD', 'CANCELED', 'EXPIRED', 'PAUSED')),
    price_micros BIGINT NOT NULL,
    currency_code CHAR(3) NOT NULL DEFAULT 'USD',
    current_period_start TIMESTAMPTZ NOT NULL,
    current_period_end TIMESTAMPTZ NOT NULL,
    auto_renewing BOOLEAN NOT NULL DEFAULT TRUE,
    updated_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE INDEX idx_subscriptions_user_status ON subscriptions (user_id, status);

-- 10. Idempotency Ledger for Offline Push Sync
CREATE TABLE sync_processed_mutations (
    mutation_id UUID PRIMARY KEY,
    user_id UUID NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    device_id VARCHAR(64) NOT NULL,
    entity_type VARCHAR(24) NOT NULL,
    processed_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE INDEX idx_sync_mutations_user ON sync_processed_mutations (user_id, processed_at DESC);
