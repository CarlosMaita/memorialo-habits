import { z } from "zod";

// ============================================================================
// 1. Internationalization (EN / ES / PT) & GeoIP Country Resolution
// ============================================================================

export const SUPPORTED_LOCALES = ["en", "es", "pt"] as const;
export const SupportedLocaleSchema = z.enum(SUPPORTED_LOCALES);
export type SupportedLocale = z.infer<typeof SupportedLocaleSchema>;

export const LOCALE_COOKIE_NAME = "memorialo_locale" as const;

export const LUSOPHONE_COUNTRIES = new Set([
  "BR",
  "PT",
  "AO",
  "MZ",
  "CV",
  "GW",
  "ST",
  "TL",
  "MO",
]);

export const HISPANOPHONE_COUNTRIES = new Set([
  "ES",
  "MX",
  "AR",
  "CO",
  "CL",
  "PE",
  "VE",
  "EC",
  "GT",
  "CU",
  "BO",
  "DO",
  "HN",
  "PY",
  "SV",
  "NI",
  "CR",
  "PA",
  "UY",
  "PR",
  "GQ",
]);

export interface LocaleDetectionInput {
  cookieLocale?: string | null;
  countryCode?: string | null;
  acceptLanguage?: string | null;
}

/**
 * Resolves the active locale ('en' | 'es' | 'pt') with strict priority:
 * 1. Explicit user manual choice via cookie ('memorialo_locale').
 * 2. Country ISO-3166-1 alpha-2 code (GeoIP header): Lusophone -> 'pt', Hispanophone -> 'es', Other -> 'en'.
 * 3. Fallback when countryCode is absent (e.g., localhost): Accept-Language header -> 'pt' | 'es' | 'en'.
 */
export function resolveLocaleFromGeoAndHeaders(input: LocaleDetectionInput): SupportedLocale {
  const normalizedCookie = input.cookieLocale?.trim().toLowerCase();
  if (normalizedCookie === "en" || normalizedCookie === "es" || normalizedCookie === "pt") {
    return normalizedCookie;
  }

  const normalizedCountry = input.countryCode?.trim().toUpperCase();
  if (normalizedCountry && /^[A-Z]{2}$/.test(normalizedCountry) && normalizedCountry !== "XX") {
    if (LUSOPHONE_COUNTRIES.has(normalizedCountry)) return "pt";
    if (HISPANOPHONE_COUNTRIES.has(normalizedCountry)) return "es";
    return "en";
  }

  if (input.acceptLanguage) {
    const primary = input.acceptLanguage
      .split(",")
      .map((part) => part.split(";")[0]?.trim().toLowerCase() ?? "")
      .find((tag) => tag.startsWith("pt") || tag.startsWith("es") || tag.startsWith("en"));
    if (primary?.startsWith("pt")) return "pt";
    if (primary?.startsWith("es")) return "es";
  }

  return "en";
}

// ============================================================================
// 2. Core Domain: 4-Pillar Habit Model & 21d -> 365d Consolidation Rules
// ============================================================================

export const CONSOLIDATION_GOAL_DAYS = 21 as const;
export const FREE_HABIT_SLOTS = 2 as const;

export const IntensityTypeSchema = z.enum(["TIME", "QUANTITY"]);
export type IntensityType = z.infer<typeof IntensityTypeSchema>;

export const FrequencyTypeSchema = z.enum(["DAILY", "SPECIFIC_DAYS", "TIMES_PER_WEEK"]);
export type FrequencyType = z.infer<typeof FrequencyTypeSchema>;

export const DailyLogStatusSchema = z.enum(["COMPLETED", "PARTIAL", "FROZEN", "MISSED"]);
export type DailyLogStatus = z.infer<typeof DailyLogStatusSchema>;

export const UnlockSourceSchema = z.enum(["LIVE", "REWARDED_AD_WEEK", "PRO_EDIT"]);
export type UnlockSource = z.infer<typeof UnlockSourceSchema>;

export const LocalDateStringSchema = z.string().regex(/^\d{4}-\d{2}-\d{2}$/, "Expected YYYY-MM-DD local date");

export const HabitPayloadSchema = z.object({
  desire: z.string().trim().min(1).max(240),
  title: z.string().trim().min(1).max(160),
  intensityType: IntensityTypeSchema,
  targetIntensity: z.number().int().positive().max(86400 * 7),
  intensityUnit: z.string().trim().min(1).max(24),
  frequencyType: FrequencyTypeSchema,
  frequencyValue: z.number().int().min(1).max(127).default(127),
  startedOn: LocalDateStringSchema,
  colorHex: z.string().regex(/^#[0-9A-Fa-f]{6}$/).default("#10B981"),
  isArchived: z.boolean().default(false),
  deletedAt: z.string().datetime().nullable().optional(),
});
export type HabitPayload = z.infer<typeof HabitPayloadSchema>;

/**
 * Computes GitHub heatmap intensity level 0..4 from loggedIntensity / targetSnapshot.
 */
export function computeIntensityLevel(loggedIntensity: number, targetSnapshot: number): 0 | 1 | 2 | 3 | 4 {
  if (loggedIntensity <= 0 || targetSnapshot <= 0) return 0;
  const ratio = loggedIntensity / targetSnapshot;
  if (ratio >= 1.0) return 4;
  if (ratio >= 0.7) return 3;
  if (ratio >= 0.4) return 2;
  return 1;
}

export function computeDailyLogStatus(
  loggedIntensity: number,
  targetSnapshot: number,
  isFrozen: boolean,
): DailyLogStatus {
  if (isFrozen) return "FROZEN";
  if (loggedIntensity >= targetSnapshot && targetSnapshot > 0) return "COMPLETED";
  if (loggedIntensity > 0) return "PARTIAL";
  return "MISSED";
}

/**
 * A day advances the 21-day consolidation counter if it is NOT frozen
 * and achieves at least 50% of the day's target intensity.
 */
export function qualifiesFor21DayConsolidation(
  loggedIntensity: number,
  targetSnapshot: number,
  status: DailyLogStatus,
): boolean {
  if (status === "FROZEN" || targetSnapshot <= 0) return false;
  return loggedIntensity >= Math.ceil(targetSnapshot * 0.5);
}

// ============================================================================
// 3. Authentication Schemas (Email + Password ONLY — Zero Google OAuth in MVP)
// ============================================================================

export const RegisterByEmailSchema = z.object({
  email: z.string().trim().toLowerCase().email().max(254),
  password: z.string().min(8).max(128),
  displayName: z.string().trim().max(80).default(""),
  preferredLocale: SupportedLocaleSchema,
  timezone: z.string().trim().min(1).max(64).default("UTC"),
  deviceId: z.string().trim().min(1).max(64),
  deviceName: z.string().trim().min(1).max(120).default("Android Device"),
});
export type RegisterByEmailInput = z.infer<typeof RegisterByEmailSchema>;

export const LoginByEmailSchema = z.object({
  email: z.string().trim().toLowerCase().email().max(254),
  password: z.string().min(8).max(128),
  deviceId: z.string().trim().min(1).max(64),
  deviceName: z.string().trim().min(1).max(120).default("Android Device"),
});
export type LoginByEmailInput = z.infer<typeof LoginByEmailSchema>;

export const RefreshTokenSchema = z.object({
  refreshToken: z.string().min(20).max(256),
  deviceId: z.string().trim().min(1).max(64),
});

export const LogoutSchema = z.object({
  refreshToken: z.string().min(20).max(256),
});

export const UpdateLocaleSchema = z.object({
  preferredLocale: SupportedLocaleSchema,
});

export const ForgotPasswordSchema = z.object({
  email: z.string().trim().toLowerCase().email().max(254),
});

export const ResetPasswordSchema = z.object({
  email: z.string().trim().toLowerCase().email().max(254),
  code: z.string().trim().min(6).max(64),
  newPassword: z.string().min(8).max(128),
});

// ============================================================================
// 4. Monetization & Official Pricing ($2.99/mo & $24.99/yr -30% OFF)
// ============================================================================

export const PRICING = {
  productId: "memorialo_pro",
  lifetimeProductId: "memorialo_lifetime",
  monthlyBasePlanId: "pro-monthly",
  yearlyBasePlanId: "pro-yearly-30off",
  lifetimeBasePlanId: "pro-lifetime",
  biennialBasePlanId: "pro-2years-50off",
  monthlyUsd: 2.99,
  yearlyUsd: 24.99,
  lifetimeUsd: 35.99,
  biennialUsd: 35.99,
  yearlyPromoDiscountPercent: 30,
  biennialPromoDiscountPercent: 50,
  yearlyEquivalentMonthlyUsd: 2.08,
  biennialEquivalentMonthlyUsd: 1.5,
  proMonthlyFreezesIncluded: 4,
  weekUnlockDurationMinutes: 15,
} as const;

export const RewardedActionTypeSchema = z.enum([
  "CREATE_EXTRA_HABIT",
  "UNLOCK_WEEK_LOGS",
  "FREEZE_STREAK",
]);
export type RewardedActionType = z.infer<typeof RewardedActionTypeSchema>;

export const VerifySubscriptionRequestSchema = z.object({
  productId: z
    .enum([PRICING.productId, PRICING.lifetimeProductId])
    .default(PRICING.productId),
  basePlanId: z.enum([
    PRICING.monthlyBasePlanId,
    PRICING.yearlyBasePlanId,
    PRICING.lifetimeBasePlanId,
    PRICING.biennialBasePlanId,
  ]),
  purchaseToken: z.string().trim().min(8).max(512),
});

export const AdMobSsvQuerySchema = z.object({
  ad_network: z.string().optional(),
  ad_unit: z.string().optional(),
  custom_data: z.string().min(2),
  key_id: z.string().optional(),
  reward_amount: z.string().optional(),
  reward_item: z.string().optional(),
  signature: z.string().optional(),
  timestamp: z.string().optional(),
  transaction_id: z.string().min(4),
  user_id: z.string().optional(),
});

// ============================================================================
// 5. Offline-First Delta Sync Schemas (Push & Pull)
// ============================================================================

export const MutationEntityTypeSchema = z.enum([
  "HABIT",
  "DAILY_LOG",
  "TIMER_SESSION",
  "STREAK_FREEZE",
]);
export type MutationEntityType = z.infer<typeof MutationEntityTypeSchema>;

export const MutationOperationSchema = z.enum(["INSERT", "UPSERT", "DELETE"]);

export const DailyLogMutationPayloadSchema = z.object({
  habitId: z.string().uuid(),
  logDate: LocalDateStringSchema,
  manualIntensity: z.number().int().min(0),
  targetSnapshot: z.number().int().positive(),
  unlockSource: UnlockSourceSchema.default("LIVE"),
  notes: z.string().max(500).nullable().optional(),
});

export const TimerSessionMutationPayloadSchema = z.object({
  habitId: z.string().uuid(),
  logDate: LocalDateStringSchema,
  startedAt: z.string().datetime(),
  endedAt: z.string().datetime(),
  durationSeconds: z.number().int().positive().max(86400),
  targetSnapshot: z.number().int().positive().optional(),
});

export const StreakFreezeMutationPayloadSchema = z.object({
  habitId: z.string().uuid(),
  frozenDate: LocalDateStringSchema,
  fundingSource: z.enum(["REWARDED_AD", "PRO_QUOTA"]),
  clientNonce: z.string().max(64).optional(),
});

export const SyncMutationSchema = z.object({
  mutationId: z.string().uuid(),
  entityType: MutationEntityTypeSchema,
  entityId: z.string().uuid(),
  operation: MutationOperationSchema,
  clientUpdatedAt: z.string().datetime(),
  payload: z.record(z.unknown()),
});
export type SyncMutation = z.infer<typeof SyncMutationSchema>;

export const SyncPushRequestSchema = z.object({
  deviceId: z.string().trim().min(1).max(64),
  mutations: z.array(SyncMutationSchema).max(100),
});
export type SyncPushRequest = z.infer<typeof SyncPushRequestSchema>;

export const SyncPullQuerySchema = z.object({
  sinceVersion: z.coerce.number().int().min(0).default(0),
  limit: z.coerce.number().int().min(1).max(500).default(250),
});
