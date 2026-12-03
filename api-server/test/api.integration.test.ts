import { PGlite } from "@electric-sql/pglite";
import { drizzle } from "drizzle-orm/pglite";
import { randomUUID } from "node:crypto";
import { afterAll, beforeAll, describe, expect, it } from "vitest";
import { createApp } from "../src/app.js";
import { MEMORIALO_MIGRATION_SQL, type MemorialoDb } from "../src/db/client.js";
import * as schema from "../src/db/schema.js";
import { ConsoleEmailSender } from "../src/i18n/emails.js";

describe("Memorialo API Integration Suite", () => {
  let pgLite: PGlite;
  let db: MemorialoDb;
  let app: Awaited<ReturnType<typeof createApp>>;
  let emailSender: ConsoleEmailSender;

  beforeAll(async () => {
    pgLite = new PGlite();
    await pgLite.exec(MEMORIALO_MIGRATION_SQL);
    db = drizzle(pgLite, { schema }) as unknown as MemorialoDb;
    emailSender = new ConsoleEmailSender();
    app = await createApp({
      db,
      emailSender,
      env: {
        jwtAccessSecret: "integration-test-secret-minimum-32-chars",
        rateLimitMax: 500,
      },
    });
  });

  afterAll(async () => {
    await app.close();
    await pgLite.close();
  });

  it("exposes /health and confirms Google OAuth endpoint does not exist", async () => {
    const health = await app.inject({ method: "GET", url: "/health" });
    expect(health.statusCode).toBe(200);
    expect(health.json()).toMatchObject({
      status: "ok",
      authMode: "EMAIL_PASSWORD_ONLY",
      locales: ["en", "es", "pt"],
    });

    const googleAuth = await app.inject({
      method: "POST",
      url: "/api/v1/auth/google",
      payload: { idToken: "fake" },
    });
    expect(googleAuth.statusCode).toBe(404);
  });

  it("handles email registration requiring preferredLocale, login, locale update, refresh rotation, and localized password reset", async () => {
    // Missing preferredLocale must fail validation
    const missingLocaleRes = await app.inject({
      method: "POST",
      url: "/api/v1/auth/register",
      payload: {
        email: "missing-locale@memorialo.app",
        password: "Password123!",
        deviceId: "dev-1",
      },
    });
    expect(missingLocaleRes.statusCode).toBe(400);

    // Register choosing Portuguese ('pt')
    const regRes = await app.inject({
      method: "POST",
      url: "/api/v1/auth/register",
      payload: {
        email: "Dev.User@Memorialo.app ",
        password: "StrongPassword123",
        displayName: "Carlos Dev",
        preferredLocale: "pt",
        timezone: "America/Sao_Paulo",
        deviceId: "android-dev-001",
      },
    });
    expect(regRes.statusCode).toBe(201);
    const regBody = regRes.json();
    expect(regBody.user.email).toBe("dev.user@memorialo.app");
    expect(regBody.user.preferredLocale).toBe("pt");
    expect(regBody.accessToken).toBeTypeOf("string");
    expect(regBody.refreshToken).toBeTypeOf("string");

    // Login returns saved preferredLocale
    const loginRes = await app.inject({
      method: "POST",
      url: "/api/v1/auth/login",
      payload: {
        email: "dev.user@memorialo.app",
        password: "StrongPassword123",
        deviceId: "android-dev-001",
      },
    });
    expect(loginRes.statusCode).toBe(200);
    expect(loginRes.json().user.preferredLocale).toBe("pt");

    // Update user preferred locale to Spanish ('es')
    const patchLocale = await app.inject({
      method: "PATCH",
      url: "/api/v1/users/me/locale",
      headers: { authorization: `Bearer ${regBody.accessToken}` },
      payload: { preferredLocale: "es" },
    });
    expect(patchLocale.statusCode).toBe(200);
    expect(patchLocale.json()).toEqual({ ok: true, preferredLocale: "es" });

    // Forgot password sends Spanish localized reset email
    const forgotRes = await app.inject({
      method: "POST",
      url: "/api/v1/auth/forgot-password",
      payload: { email: "dev.user@memorialo.app" },
    });
    expect(forgotRes.statusCode).toBe(200);
    const lastEmail = emailSender.sent.at(-1);
    expect(lastEmail?.locale).toBe("es");
    expect(lastEmail?.code).toMatch(/^\d{6}$/);

    // Reset password using received code
    const resetRes = await app.inject({
      method: "POST",
      url: "/api/v1/auth/reset-password",
      payload: {
        email: "dev.user@memorialo.app",
        code: lastEmail!.code,
        newPassword: "NewStrongPassword999",
      },
    });
    expect(resetRes.statusCode).toBe(200);

    // Refresh token rotation and reuse revocation test
    const reLogin = await app.inject({
      method: "POST",
      url: "/api/v1/auth/login",
      payload: {
        email: "dev.user@memorialo.app",
        password: "NewStrongPassword999",
        deviceId: "android-dev-002",
      },
    });
    expect(reLogin.statusCode).toBe(200);
    const initialRefresh = reLogin.json().refreshToken;

    const refresh1 = await app.inject({
      method: "POST",
      url: "/api/v1/auth/refresh",
      payload: { refreshToken: initialRefresh, deviceId: "android-dev-002" },
    });
    expect(refresh1.statusCode).toBe(200);
    expect(refresh1.json().refreshToken).not.toBe(initialRefresh);

    // Reusing old refresh token must fail and revoke active family
    const reuseAttempt = await app.inject({
      method: "POST",
      url: "/api/v1/auth/refresh",
      payload: { refreshToken: initialRefresh, deviceId: "android-dev-002" },
    });
    expect(reuseAttempt.statusCode).toBe(401);

    const familyRevokedAttempt = await app.inject({
      method: "POST",
      url: "/api/v1/auth/refresh",
      payload: { refreshToken: refresh1.json().refreshToken, deviceId: "android-dev-002" },
    });
    expect(familyRevokedAttempt.statusCode).toBe(401);
  });

  it("syncs offline 4-pillar habit, 21 timer sessions, streak freeze, idempotency, and pull delta", async () => {
    const reg = await app.inject({
      method: "POST",
      url: "/api/v1/auth/register",
      payload: {
        email: "sync-tester@memorialo.app",
        password: "SyncPassword123",
        displayName: "Sync Tester",
        preferredLocale: "es",
        deviceId: "offline-phone-1",
      },
    });
    expect(reg.statusCode).toBe(201);
    const { accessToken } = reg.json();

    const habitId = randomUUID();
    const habitMutId = randomUUID();

    // Push habit first
    const pushHabit = await app.inject({
      method: "POST",
      url: "/api/v1/sync/push",
      headers: { authorization: `Bearer ${accessToken}` },
      payload: {
        deviceId: "offline-phone-1",
        mutations: [
          {
            mutationId: habitMutId,
            entityType: "HABIT",
            entityId: habitId,
            operation: "UPSERT",
            clientUpdatedAt: "2026-12-01T10:00:00.000Z",
            payload: {
              desire: "Ser un Sr. Developer",
              title: "Estudiar todos los días sobre programación",
              intensityType: "TIME",
              targetIntensity: 7200,
              intensityUnit: "hr",
              frequencyType: "DAILY",
              frequencyValue: 127,
              startedOn: "2026-12-01",
            },
          },
        ],
      },
    });
    expect(pushHabit.statusCode).toBe(200);
    expect(pushHabit.json().ackedMutationIds).toEqual([habitMutId]);

    // Push 21 completed timer days + 1 frozen day (day 10)
    const sessionMutations = [];
    for (let day = 1; day <= 22; day += 1) {
      const logDate = `2026-12-${String(day).padStart(2, "0")}`;
      if (day === 10) {
        sessionMutations.push({
          mutationId: randomUUID(),
          entityType: "STREAK_FREEZE",
          entityId: randomUUID(),
          operation: "INSERT",
          clientUpdatedAt: `${logDate}T21:00:00.000Z`,
          payload: {
            habitId,
            frozenDate: logDate,
            fundingSource: "REWARDED_AD",
            clientNonce: "ad-nonce-day10",
          },
        });
      } else {
        sessionMutations.push({
          mutationId: randomUUID(),
          entityType: "TIMER_SESSION",
          entityId: randomUUID(),
          operation: "INSERT",
          clientUpdatedAt: `${logDate}T22:00:00.000Z`,
          payload: {
            habitId,
            logDate,
            startedAt: `${logDate}T20:00:00.000Z`,
            endedAt: `${logDate}T22:00:00.000Z`,
            durationSeconds: 7200,
          },
        });
      }
    }

    const pushSessions = await app.inject({
      method: "POST",
      url: "/api/v1/sync/push",
      headers: { authorization: `Bearer ${accessToken}` },
      payload: {
        deviceId: "offline-phone-1",
        mutations: sessionMutations,
      },
    });
    expect(pushSessions.statusCode).toBe(200);
    expect(pushSessions.json().ackedMutationIds).toHaveLength(22);

    // Re-send duplicate batch -> must return identical acks idempotently without duplicating timer duration
    const duplicatePush = await app.inject({
      method: "POST",
      url: "/api/v1/sync/push",
      headers: { authorization: `Bearer ${accessToken}` },
      payload: {
        deviceId: "offline-phone-1",
        mutations: sessionMutations.slice(0, 3),
      },
    });
    expect(duplicatePush.statusCode).toBe(200);
    expect(duplicatePush.json().ackedMutationIds).toHaveLength(3);

    // Pull all deltas from cursor 0
    const pullRes = await app.inject({
      method: "GET",
      url: "/api/v1/sync/pull?sinceVersion=0&limit=500",
      headers: { authorization: `Bearer ${accessToken}` },
    });
    expect(pullRes.statusCode).toBe(200);
    const pull = pullRes.json();
    expect(pull.changes.habits).toHaveLength(1);
    expect(pull.changes.habits[0].consolidatedDaysCount).toBe(21);
    expect(pull.changes.habits[0].consolidatedAt).not.toBeNull();
    expect(pull.changes.habits[0].currentStreak).toBe(21);
    expect(pull.changes.habits[0].bestStreak).toBe(21);
    expect(pull.changes.dailyLogs).toHaveLength(22);
    expect(pull.changes.timerSessions).toHaveLength(21);
    expect(pull.changes.streakFreezes).toHaveLength(1);

    // Incremental pull from nextVersion should return empty changes
    const pullEmpty = await app.inject({
      method: "GET",
      url: `/api/v1/sync/pull?sinceVersion=${pull.nextVersion}`,
      headers: { authorization: `Bearer ${accessToken}` },
    });
    expect(pullEmpty.statusCode).toBe(200);
    expect(pullEmpty.json().changes.habits).toHaveLength(0);
  });

  it("verifies AdMob SSV grant and Pro subscriptions ($2.99/mo & $24.99/yr -30%) + RTDN expiration", async () => {
    const reg = await app.inject({
      method: "POST",
      url: "/api/v1/auth/register",
      payload: {
        email: "pro-buyer@memorialo.app",
        password: "ProPassword123",
        preferredLocale: "en",
        deviceId: "pro-device-1",
      },
    });
    expect(reg.statusCode).toBe(201);
    const { user, accessToken } = reg.json();

    // AdMob SSV reward grant
    const ssvRes = await app.inject({
      method: "GET",
      url: "/api/v1/monetization/admob-ssv",
      query: {
        transaction_id: "admob-tx-1001",
        user_id: user.id,
        custom_data: JSON.stringify({
          actionType: "CREATE_EXTRA_HABIT",
          clientNonce: "nonce-extra-habit-1",
          deviceId: "pro-device-1",
        }),
      },
    });
    expect(ssvRes.statusCode).toBe(200);
    expect(ssvRes.json()).toEqual({ ok: true, granted: true });

    const meAfterAd = await app.inject({
      method: "GET",
      url: "/api/v1/users/me",
      headers: { authorization: `Bearer ${accessToken}` },
    });
    expect(meAfterAd.json().user.extraHabitCredits).toBe(1);

    // Verify monthly Pro subscription ($2.99/mo)
    const monthlySubRes = await app.inject({
      method: "POST",
      url: "/api/v1/monetization/verify-subscription",
      headers: { authorization: `Bearer ${accessToken}` },
      payload: {
        productId: "memorialo_pro",
        basePlanId: "pro-monthly",
        purchaseToken: "gp-token-monthly-0001",
      },
    });
    expect(monthlySubRes.statusCode).toBe(200);
    expect(monthlySubRes.json()).toMatchObject({
      isPro: true,
      priceUsd: 2.99,
      discountPercent: 0,
      proMonthlyFreezesRemaining: 4,
    });

    // Verify annual Pro subscription ($24.99/yr -30%)
    const subRes = await app.inject({
      method: "POST",
      url: "/api/v1/monetization/verify-subscription",
      headers: { authorization: `Bearer ${accessToken}` },
      payload: {
        productId: "memorialo_pro",
        basePlanId: "pro-yearly-30off",
        purchaseToken: "gp-token-annual-0001",
      },
    });
    expect(subRes.statusCode).toBe(200);
    expect(subRes.json()).toMatchObject({
      isPro: true,
      priceUsd: 24.99,
      discountPercent: 30,
      proMonthlyFreezesRemaining: 4,
    });

    // RTDN webhook expiration sets isPro back to false
    const rtdnData = Buffer.from(
      JSON.stringify({
        subscriptionNotification: {
          notificationType: 13,
          purchaseToken: "gp-token-annual-0001",
          subscriptionId: "memorialo_pro",
        },
      }),
    ).toString("base64");

    const rtdnRes = await app.inject({
      method: "POST",
      url: "/api/v1/webhooks/google-play",
      payload: { message: { data: rtdnData } },
    });
    expect(rtdnRes.statusCode).toBe(200);
    expect(rtdnRes.json()).toEqual({ ok: true, status: "EXPIRED", isPro: false });
  });
});
