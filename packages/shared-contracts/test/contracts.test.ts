import { describe, expect, it } from "vitest";
import {
  CONSOLIDATION_GOAL_DAYS,
  FREE_HABIT_SLOTS,
  HabitPayloadSchema,
  PRICING,
  RegisterByEmailSchema,
  computeDailyLogStatus,
  computeIntensityLevel,
  qualifiesFor21DayConsolidation,
  resolveLocaleFromGeoAndHeaders,
} from "../src/index.js";

describe("@memorialo/shared-contracts", () => {
  it("resolves web locale from Country GeoIP and respects manual cookie override", () => {
    expect(resolveLocaleFromGeoAndHeaders({ countryCode: "BR" })).toBe("pt");
    expect(resolveLocaleFromGeoAndHeaders({ countryCode: "PT" })).toBe("pt");
    expect(resolveLocaleFromGeoAndHeaders({ countryCode: "MX" })).toBe("es");
    expect(resolveLocaleFromGeoAndHeaders({ countryCode: "ES" })).toBe("es");
    expect(resolveLocaleFromGeoAndHeaders({ countryCode: "CO" })).toBe("es");
    expect(resolveLocaleFromGeoAndHeaders({ countryCode: "US" })).toBe("en");
    expect(resolveLocaleFromGeoAndHeaders({ countryCode: "DE" })).toBe("en");

    // Manual cookie always overrides GeoIP country
    expect(resolveLocaleFromGeoAndHeaders({ cookieLocale: "en", countryCode: "BR" })).toBe("en");
    expect(resolveLocaleFromGeoAndHeaders({ cookieLocale: "pt", countryCode: "US" })).toBe("pt");
    expect(resolveLocaleFromGeoAndHeaders({ cookieLocale: "es", countryCode: "GB" })).toBe("es");

    // Localhost fallback to Accept-Language
    expect(resolveLocaleFromGeoAndHeaders({ acceptLanguage: "pt-BR,pt;q=0.9,en;q=0.8" })).toBe("pt");
    expect(resolveLocaleFromGeoAndHeaders({ acceptLanguage: "es-419,es;q=0.9" })).toBe("es");
    expect(resolveLocaleFromGeoAndHeaders({ acceptLanguage: "fr-FR,fr;q=0.9" })).toBe("en");
  });

  it("validates the canonical 4-pillar Sr. Developer habit", () => {
    const parsed = HabitPayloadSchema.parse({
      desire: "Ser un Sr. Developer",
      title: "Estudiar todos los días sobre programación",
      intensityType: "TIME",
      targetIntensity: 7200,
      intensityUnit: "hr",
      frequencyType: "DAILY",
      frequencyValue: 127,
      startedOn: "2026-12-03",
    });
    expect(parsed.targetIntensity).toBe(7200);
    expect(CONSOLIDATION_GOAL_DAYS).toBe(21);
    expect(FREE_HABIT_SLOTS).toBe(2);
  });

  it("computes intensity levels 0..4 and 21-day consolidation qualification", () => {
    expect(computeIntensityLevel(0, 7200)).toBe(0);
    expect(computeIntensityLevel(1800, 7200)).toBe(1); // 25%
    expect(computeIntensityLevel(3600, 7200)).toBe(2); // 50%
    expect(computeIntensityLevel(5400, 7200)).toBe(3); // 75%
    expect(computeIntensityLevel(7200, 7200)).toBe(4); // 100%

    expect(qualifiesFor21DayConsolidation(3600, 7200, "PARTIAL")).toBe(true);
    expect(qualifiesFor21DayConsolidation(1800, 7200, "PARTIAL")).toBe(false);
    expect(qualifiesFor21DayConsolidation(7200, 7200, "FROZEN")).toBe(false);
    expect(computeDailyLogStatus(0, 7200, true)).toBe("FROZEN");
  });

  it("requires preferredLocale ('en' | 'es' | 'pt') on first-time email registration and locks $24.99 annual pricing", () => {
    const valid = RegisterByEmailSchema.safeParse({
      email: "User@Memorialo.app ",
      password: "securePassword123",
      displayName: "Ana",
      preferredLocale: "pt",
      deviceId: "device-01",
    });
    expect(valid.success).toBe(true);
    if (valid.success) {
      expect(valid.data.email).toBe("user@memorialo.app");
      expect(valid.data.preferredLocale).toBe("pt");
    }

    const missingLocale = RegisterByEmailSchema.safeParse({
      email: "user@memorialo.app",
      password: "securePassword123",
      deviceId: "device-01",
    });
    expect(missingLocale.success).toBe(false);

    expect(PRICING.monthlyUsd).toBe(2.99);
    expect(PRICING.yearlyUsd).toBe(24.99);
    expect(PRICING.yearlyPromoDiscountPercent).toBe(30);
  });
});
