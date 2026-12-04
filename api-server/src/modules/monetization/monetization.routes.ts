import {
  AdMobSsvQuerySchema,
  PRICING,
  RewardedActionTypeSchema,
  VerifySubscriptionRequestSchema,
} from "@memorialo/shared-contracts";
import { eq, sql } from "drizzle-orm";
import type { FastifyInstance } from "fastify";
import { z } from "zod";
import type { AppEnv } from "../../config/env.js";
import type { MemorialoDb } from "../../db/client.js";
import { rewardAdGrants, subscriptions, users } from "../../db/schema.js";
import { makeRequireAuth } from "../auth/jwt.js";

export interface MonetizationModuleDeps {
  db: MemorialoDb;
  env: AppEnv;
}

const PlayRtdnWebhookSchema = z.object({
  message: z.object({
    data: z.string(), // base64 JSON { subscriptionNotification: { notificationType, purchaseToken, subscriptionId } }
  }),
});

export async function registerMonetizationRoutes(
  app: FastifyInstance,
  deps: MonetizationModuleDeps,
): Promise<void> {
  const { db, env } = deps;
  const requireAuth = makeRequireAuth(env.jwtAccessSecret);

  app.get("/api/v1/monetization/admob-ssv", async (request, reply) => {
    const parsed = AdMobSsvQuerySchema.safeParse(request.query);
    if (!parsed.success) {
      return reply.status(400).send({ error: "INVALID_SSV_QUERY" });
    }

    const q = parsed.data;
    if (env.admobVerifySignature && !q.signature) {
      return reply.status(403).send({ error: "MISSING_ADMOB_SIGNATURE" });
    }

    let customData: { actionType?: unknown; clientNonce?: unknown; deviceId?: unknown };
    try {
      customData = JSON.parse(q.custom_data);
    } catch {
      return reply.status(400).send({ error: "INVALID_CUSTOM_DATA_JSON" });
    }

    const actionParsed = RewardedActionTypeSchema.safeParse(customData.actionType);
    if (!actionParsed.success || typeof customData.clientNonce !== "string") {
      return reply.status(400).send({ error: "INVALID_REWARD_PAYLOAD" });
    }

    const deviceId =
      typeof customData.deviceId === "string" && customData.deviceId.length > 0
        ? customData.deviceId
        : "unknown-device";
    const userId =
      q.user_id && /^[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}$/i.test(q.user_id)
        ? q.user_id
        : null;

    const expiresAt = new Date(Date.now() + 24 * 60 * 60 * 1000);

    const inserted = await db
      .insert(rewardAdGrants)
      .values({
        userId,
        deviceId,
        actionType: actionParsed.data,
        clientNonce: customData.clientNonce,
        admobTransactionId: q.transaction_id,
        ssvVerified: true,
        expiresAt,
      })
      .onConflictDoNothing({ target: rewardAdGrants.clientNonce })
      .returning();

    if (inserted.length > 0 && userId && actionParsed.data === "CREATE_EXTRA_HABIT") {
      await db
        .update(users)
        .set({
          extraHabitCredits: sql`${users.extraHabitCredits} + 1`,
          updatedAt: new Date(),
        })
        .where(eq(users.id, userId));
    }

    return reply.status(200).send({ ok: true, granted: inserted.length > 0 });
  });

  app.post(
    "/api/v1/monetization/verify-subscription",
    { preHandler: [requireAuth] },
    async (request, reply) => {
      const parsed = VerifySubscriptionRequestSchema.safeParse(request.body);
      if (!parsed.success) {
        return reply.status(400).send({
          error: "VALIDATION_ERROR",
          details: parsed.error.flatten(),
        });
      }

      const { productId, basePlanId, purchaseToken } = parsed.data;
      const userId = request.authUser!.sub;
      const isLifetime =
        basePlanId === PRICING.lifetimeBasePlanId || productId === PRICING.lifetimeProductId;
      const isBiennial = basePlanId === PRICING.biennialBasePlanId;
      const isYearly = basePlanId === PRICING.yearlyBasePlanId;
      const priceUsd = isLifetime
        ? PRICING.lifetimeUsd
        : isBiennial
          ? PRICING.biennialUsd
          : isYearly
            ? PRICING.yearlyUsd
            : PRICING.monthlyUsd;
      const priceMicros = Math.round(priceUsd * 1_000_000);
      const durationDays = isLifetime ? 365 * 100 : isBiennial ? 730 : isYearly ? 365 : 30;
      const durationMs = durationDays * 24 * 60 * 60 * 1000;
      const now = new Date();
      const periodEnd = new Date(now.getTime() + durationMs);
      const autoRenewing = !isLifetime;

      await db.transaction(async (tx) => {
        await tx
          .insert(subscriptions)
          .values({
            userId,
            provider: "GOOGLE_PLAY",
            productId,
            basePlanId,
            purchaseToken,
            status: "ACTIVE",
            priceMicros,
            currencyCode: "USD",
            currentPeriodStart: now,
            currentPeriodEnd: periodEnd,
            autoRenewing,
            updatedAt: now,
          })
          .onConflictDoUpdate({
            target: subscriptions.purchaseToken,
            set: {
              userId,
              basePlanId,
              status: "ACTIVE",
              priceMicros,
              currentPeriodStart: now,
              currentPeriodEnd: periodEnd,
              autoRenewing,
              updatedAt: now,
            },
          });

        await tx
          .update(users)
          .set({
            isPro: true,
            proExpiresAt: periodEnd,
            proMonthlyFreezesRemaining: PRICING.proMonthlyFreezesIncluded,
            updatedAt: now,
          })
          .where(eq(users.id, userId));
      });

      return reply.status(200).send({
        isPro: true,
        productId,
        basePlanId,
        priceUsd,
        discountPercent: isYearly ? PRICING.yearlyPromoDiscountPercent : isLifetime ? 50 : 0,
        proExpiresAt: periodEnd.toISOString(),
        proMonthlyFreezesRemaining: PRICING.proMonthlyFreezesIncluded,
      });
    },
  );

  app.post("/api/v1/webhooks/google-play", async (request, reply) => {
    const parsed = PlayRtdnWebhookSchema.safeParse(request.body);
    if (!parsed.success) {
      return reply.status(400).send({ error: "INVALID_RTDN_PAYLOAD" });
    }

    let decoded: {
      subscriptionNotification?: {
        notificationType: number;
        purchaseToken: string;
        subscriptionId: string;
      };
    };
    try {
      decoded = JSON.parse(Buffer.from(parsed.data.message.data, "base64").toString("utf8"));
    } catch {
      return reply.status(400).send({ error: "INVALID_BASE64_JSON" });
    }

    const notif = decoded.subscriptionNotification;
    if (!notif?.purchaseToken) {
      return reply.status(200).send({ ok: true, ignored: true });
    }

    const [sub] = await db
      .select()
      .from(subscriptions)
      .where(eq(subscriptions.purchaseToken, notif.purchaseToken))
      .limit(1);

    if (!sub) {
      return reply.status(200).send({ ok: true, matched: false });
    }

    // Google Play RTDN notificationType codes:
    // 2=RENEWED, 3=CANCELED, 6=IN_GRACE_PERIOD, 12=REVOKED, 13=EXPIRED
    const type = notif.notificationType;
    const now = new Date();
    let status: "ACTIVE" | "GRACE_PERIOD" | "CANCELED" | "EXPIRED" = "ACTIVE";
    let isPro = true;
    let autoRenewing = sub.autoRenewing;

    if (type === 2 || type === 4 || type === 7) {
      status = "ACTIVE";
      isPro = true;
      autoRenewing = true;
    } else if (type === 6) {
      status = "GRACE_PERIOD";
      isPro = true;
    } else if (type === 3) {
      status = "CANCELED";
      isPro = sub.currentPeriodEnd.getTime() > now.getTime();
      autoRenewing = false;
    } else if (type === 12 || type === 13) {
      status = "EXPIRED";
      isPro = false;
      autoRenewing = false;
    }

    await db.transaction(async (tx) => {
      await tx
        .update(subscriptions)
        .set({ status, autoRenewing, updatedAt: now })
        .where(eq(subscriptions.id, sub.id));

      await tx
        .update(users)
        .set({ isPro, updatedAt: now })
        .where(eq(users.id, sub.userId));
    });

    return reply.status(200).send({ ok: true, status, isPro });
  });
}
