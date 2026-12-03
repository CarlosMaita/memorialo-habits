import {
  DailyLogMutationPayloadSchema,
  HabitPayloadSchema,
  StreakFreezeMutationPayloadSchema,
  SyncPullQuerySchema,
  SyncPushRequestSchema,
  TimerSessionMutationPayloadSchema,
  computeDailyLogStatus,
  computeIntensityLevel,
  type DailyLogStatus,
  type FrequencyType,
} from "@memorialo/shared-contracts";
import { and, asc, eq, gt, sql } from "drizzle-orm";
import type { FastifyInstance } from "fastify";
import { randomUUID } from "node:crypto";
import type { AppEnv } from "../../config/env.js";
import type { MemorialoDb } from "../../db/client.js";
import {
  habitDailyLogs,
  habitTimerSessions,
  habits,
  streakFreezeEvents,
  syncProcessedMutations,
  users,
} from "../../db/schema.js";
import { makeRequireAuth } from "../auth/jwt.js";
import { recomputeHabitMetrics } from "./streak.js";

export interface SyncModuleDeps {
  db: MemorialoDb;
  env: AppEnv;
}

function clampClientUpdatedAt(rawIso: string): Date {
  const parsed = new Date(rawIso);
  const maxAllowed = new Date(Date.now() + 5 * 60 * 1000);
  return parsed.getTime() > maxAllowed.getTime() ? maxAllowed : parsed;
}

async function nextSyncVersion(tx: any): Promise<number> {
  const res = await tx.execute(sql`SELECT nextval('sync_version_seq')::bigint AS ver`);
  const row = (res.rows?.[0] ?? res[0]) as { ver: string | number };
  return Number(row.ver);
}

async function refreshHabitRollups(tx: any, habitId: string): Promise<void> {
  const [habit] = await tx.select().from(habits).where(eq(habits.id, habitId)).limit(1);
  if (!habit) return;

  const logs = await tx
    .select()
    .from(habitDailyLogs)
    .where(eq(habitDailyLogs.habitId, habitId));

  const metrics = recomputeHabitMetrics(
    habit.frequencyType as FrequencyType,
    habit.frequencyValue,
    logs.map((l: typeof habitDailyLogs.$inferSelect) => ({
      logDate: l.logDate,
      loggedIntensity: l.loggedIntensity,
      targetSnapshot: l.targetSnapshot,
      status: l.status as DailyLogStatus,
    })),
  );

  const nextVer = await nextSyncVersion(tx);
  const consolidatedAt =
    habit.consolidatedAt ?? (metrics.shouldSetConsolidatedAt ? new Date() : null);

  await tx
    .update(habits)
    .set({
      consolidatedDaysCount: metrics.consolidatedDaysCount,
      consolidatedAt,
      currentStreak: metrics.currentStreak,
      bestStreak: Math.max(habit.bestStreak, metrics.bestStreak),
      serverVersion: nextVer,
    })
    .where(eq(habits.id, habitId));
}

export async function registerSyncRoutes(app: FastifyInstance, deps: SyncModuleDeps): Promise<void> {
  const { db, env } = deps;
  const requireAuth = makeRequireAuth(env.jwtAccessSecret);

  app.post("/api/v1/sync/push", { preHandler: [requireAuth] }, async (request, reply) => {
    const parsed = SyncPushRequestSchema.safeParse(request.body);
    if (!parsed.success) {
      return reply.status(400).send({
        error: "VALIDATION_ERROR",
        details: parsed.error.flatten(),
      });
    }

    const userId = request.authUser!.sub;
    const { deviceId, mutations } = parsed.data;
    const ackedMutationIds: string[] = [];
    const touchedHabitIds = new Set<string>();

    const currentServerVersion = await db.transaction(async (tx) => {
      for (const mut of mutations) {
        const [alreadyProcessed] = await tx
          .select({ mutationId: syncProcessedMutations.mutationId })
          .from(syncProcessedMutations)
          .where(eq(syncProcessedMutations.mutationId, mut.mutationId))
          .limit(1);

        if (alreadyProcessed) {
          ackedMutationIds.push(mut.mutationId);
          continue;
        }

        const effectiveUpdatedAt = clampClientUpdatedAt(mut.clientUpdatedAt);

        if (mut.entityType === "HABIT") {
          if (mut.operation === "DELETE") {
            const [existing] = await tx
              .select()
              .from(habits)
              .where(and(eq(habits.id, mut.entityId), eq(habits.userId, userId)))
              .limit(1);
            if (existing && effectiveUpdatedAt >= existing.clientUpdatedAt) {
              const ver = await nextSyncVersion(tx);
              await tx
                .update(habits)
                .set({
                  deletedAt: effectiveUpdatedAt,
                  clientUpdatedAt: effectiveUpdatedAt,
                  serverVersion: ver,
                })
                .where(eq(habits.id, mut.entityId));
            }
          } else {
            const payload = HabitPayloadSchema.parse(mut.payload);
            const [existing] = await tx
              .select()
              .from(habits)
              .where(eq(habits.id, mut.entityId))
              .limit(1);

            if (!existing) {
              const ver = await nextSyncVersion(tx);
              await tx.insert(habits).values({
                id: mut.entityId,
                userId,
                desire: payload.desire,
                title: payload.title,
                intensityType: payload.intensityType,
                targetIntensity: payload.targetIntensity,
                intensityUnit: payload.intensityUnit,
                frequencyType: payload.frequencyType,
                frequencyValue: payload.frequencyValue,
                startedOn: payload.startedOn,
                colorHex: payload.colorHex,
                isArchived: payload.isArchived,
                deletedAt: payload.deletedAt ? new Date(payload.deletedAt) : null,
                clientUpdatedAt: effectiveUpdatedAt,
                serverVersion: ver,
              });
            } else if (
              existing.userId === userId &&
              effectiveUpdatedAt.getTime() >= existing.clientUpdatedAt.getTime()
            ) {
              const ver = await nextSyncVersion(tx);
              await tx
                .update(habits)
                .set({
                  desire: payload.desire,
                  title: payload.title,
                  intensityType: payload.intensityType,
                  targetIntensity: payload.targetIntensity,
                  intensityUnit: payload.intensityUnit,
                  frequencyType: payload.frequencyType,
                  frequencyValue: payload.frequencyValue,
                  startedOn: payload.startedOn,
                  colorHex: payload.colorHex,
                  isArchived: payload.isArchived,
                  deletedAt: payload.deletedAt ? new Date(payload.deletedAt) : null,
                  clientUpdatedAt: effectiveUpdatedAt,
                  serverVersion: ver,
                })
                .where(eq(habits.id, mut.entityId));
            }
          }
        } else if (mut.entityType === "DAILY_LOG") {
          const payload = DailyLogMutationPayloadSchema.parse(mut.payload);
          const [habit] = await tx
            .select()
            .from(habits)
            .where(and(eq(habits.id, payload.habitId), eq(habits.userId, userId)))
            .limit(1);

          if (habit) {
            const [existingLog] = await tx
              .select()
              .from(habitDailyLogs)
              .where(
                and(
                  eq(habitDailyLogs.habitId, payload.habitId),
                  eq(habitDailyLogs.logDate, payload.logDate),
                ),
              )
              .limit(1);

            const [freeze] = await tx
              .select()
              .from(streakFreezeEvents)
              .where(
                and(
                  eq(streakFreezeEvents.habitId, payload.habitId),
                  eq(streakFreezeEvents.frozenDate, payload.logDate),
                ),
              )
              .limit(1);

            const timerSeconds = existingLog?.timerIntensitySeconds ?? 0;
            const loggedIntensity = payload.manualIntensity + timerSeconds;
            const isFrozen = Boolean(freeze) && loggedIntensity === 0;
            const intensityLevel = computeIntensityLevel(loggedIntensity, payload.targetSnapshot);
            const status = computeDailyLogStatus(loggedIntensity, payload.targetSnapshot, isFrozen);
            const ver = await nextSyncVersion(tx);

            if (!existingLog) {
              await tx.insert(habitDailyLogs).values({
                id: mut.entityId,
                habitId: payload.habitId,
                userId,
                logDate: payload.logDate,
                loggedIntensity,
                manualIntensity: payload.manualIntensity,
                timerIntensitySeconds: timerSeconds,
                targetSnapshot: payload.targetSnapshot,
                intensityLevel,
                status,
                unlockSource: payload.unlockSource,
                notes: payload.notes ?? null,
                clientUpdatedAt: effectiveUpdatedAt,
                serverVersion: ver,
              });
            } else if (effectiveUpdatedAt.getTime() >= existingLog.clientUpdatedAt.getTime()) {
              await tx
                .update(habitDailyLogs)
                .set({
                  loggedIntensity,
                  manualIntensity: payload.manualIntensity,
                  targetSnapshot: payload.targetSnapshot,
                  intensityLevel,
                  status,
                  unlockSource: payload.unlockSource,
                  notes: payload.notes ?? existingLog.notes,
                  clientUpdatedAt: effectiveUpdatedAt,
                  serverVersion: ver,
                })
                .where(eq(habitDailyLogs.id, existingLog.id));
            }
            touchedHabitIds.add(payload.habitId);
          }
        } else if (mut.entityType === "TIMER_SESSION") {
          const payload = TimerSessionMutationPayloadSchema.parse(mut.payload);
          const [habit] = await tx
            .select()
            .from(habits)
            .where(and(eq(habits.id, payload.habitId), eq(habits.userId, userId)))
            .limit(1);

          if (habit) {
            const ver = await nextSyncVersion(tx);
            await tx
              .insert(habitTimerSessions)
              .values({
                id: mut.entityId,
                habitId: payload.habitId,
                userId,
                logDate: payload.logDate,
                startedAt: new Date(payload.startedAt),
                endedAt: new Date(payload.endedAt),
                durationSeconds: payload.durationSeconds,
                clientUpdatedAt: effectiveUpdatedAt,
                serverVersion: ver,
              })
              .onConflictDoNothing({ target: habitTimerSessions.id });

            const [sumRow] = await tx
              .select({
                totalSeconds: sql<number>`COALESCE(SUM(${habitTimerSessions.durationSeconds}), 0)::int`,
              })
              .from(habitTimerSessions)
              .where(
                and(
                  eq(habitTimerSessions.habitId, payload.habitId),
                  eq(habitTimerSessions.logDate, payload.logDate),
                ),
              );

            const timerSeconds = Number(sumRow?.totalSeconds ?? payload.durationSeconds);
            const [existingLog] = await tx
              .select()
              .from(habitDailyLogs)
              .where(
                and(
                  eq(habitDailyLogs.habitId, payload.habitId),
                  eq(habitDailyLogs.logDate, payload.logDate),
                ),
              )
              .limit(1);

            const manualIntensity = existingLog?.manualIntensity ?? 0;
            const targetSnapshot =
              payload.targetSnapshot ?? existingLog?.targetSnapshot ?? habit.targetIntensity;
            const loggedIntensity = manualIntensity + timerSeconds;
            const intensityLevel = computeIntensityLevel(loggedIntensity, targetSnapshot);
            const status = computeDailyLogStatus(loggedIntensity, targetSnapshot, false);
            const logVer = await nextSyncVersion(tx);

            if (!existingLog) {
              await tx.insert(habitDailyLogs).values({
                id: randomUUID(),
                habitId: payload.habitId,
                userId,
                logDate: payload.logDate,
                loggedIntensity,
                manualIntensity,
                timerIntensitySeconds: timerSeconds,
                targetSnapshot,
                intensityLevel,
                status,
                unlockSource: "LIVE",
                clientUpdatedAt: effectiveUpdatedAt,
                serverVersion: logVer,
              });
            } else {
              await tx
                .update(habitDailyLogs)
                .set({
                  loggedIntensity,
                  timerIntensitySeconds: timerSeconds,
                  targetSnapshot,
                  intensityLevel,
                  status,
                  clientUpdatedAt: effectiveUpdatedAt,
                  serverVersion: logVer,
                })
                .where(eq(habitDailyLogs.id, existingLog.id));
            }
            touchedHabitIds.add(payload.habitId);
          }
        } else if (mut.entityType === "STREAK_FREEZE") {
          const payload = StreakFreezeMutationPayloadSchema.parse(mut.payload);
          const [habit] = await tx
            .select()
            .from(habits)
            .where(and(eq(habits.id, payload.habitId), eq(habits.userId, userId)))
            .limit(1);

          if (habit) {
            const ver = await nextSyncVersion(tx);
            await tx
              .insert(streakFreezeEvents)
              .values({
                id: mut.entityId,
                userId,
                habitId: payload.habitId,
                frozenDate: payload.frozenDate,
                fundingSource: payload.fundingSource,
                clientUpdatedAt: effectiveUpdatedAt,
                serverVersion: ver,
              })
              .onConflictDoNothing({
                target: [streakFreezeEvents.habitId, streakFreezeEvents.frozenDate],
              });

            const [existingLog] = await tx
              .select()
              .from(habitDailyLogs)
              .where(
                and(
                  eq(habitDailyLogs.habitId, payload.habitId),
                  eq(habitDailyLogs.logDate, payload.frozenDate),
                ),
              )
              .limit(1);

            const logVer = await nextSyncVersion(tx);
            if (!existingLog) {
              await tx.insert(habitDailyLogs).values({
                id: randomUUID(),
                habitId: payload.habitId,
                userId,
                logDate: payload.frozenDate,
                loggedIntensity: 0,
                manualIntensity: 0,
                timerIntensitySeconds: 0,
                targetSnapshot: habit.targetIntensity,
                intensityLevel: 0,
                status: "FROZEN",
                unlockSource: "LIVE",
                clientUpdatedAt: effectiveUpdatedAt,
                serverVersion: logVer,
              });
            } else if (existingLog.loggedIntensity === 0) {
              await tx
                .update(habitDailyLogs)
                .set({
                  status: "FROZEN",
                  intensityLevel: 0,
                  clientUpdatedAt: effectiveUpdatedAt,
                  serverVersion: logVer,
                })
                .where(eq(habitDailyLogs.id, existingLog.id));
            }

            if (payload.fundingSource === "PRO_QUOTA") {
              await tx
                .update(users)
                .set({
                  proMonthlyFreezesRemaining: sql`GREATEST(0, ${users.proMonthlyFreezesRemaining} - 1)`,
                })
                .where(eq(users.id, userId));
            }
            touchedHabitIds.add(payload.habitId);
          }
        }

        await tx.insert(syncProcessedMutations).values({
          mutationId: mut.mutationId,
          userId,
          deviceId,
          entityType: mut.entityType,
        });
        ackedMutationIds.push(mut.mutationId);
      }

      for (const habitId of touchedHabitIds) {
        await refreshHabitRollups(tx, habitId);
      }

      const verRes = (await tx.execute(
        sql`SELECT last_value::bigint AS ver FROM sync_version_seq`,
      )) as unknown as { rows?: Array<{ ver: string | number }> } | Array<{ ver: string | number }>;
      const verRow = Array.isArray(verRes) ? verRes[0] : verRes.rows?.[0];
      return Number(verRow?.ver ?? 0);
    });

    return reply.status(200).send({
      ackedMutationIds,
      currentServerVersion,
    });
  });

  app.get("/api/v1/sync/pull", { preHandler: [requireAuth] }, async (request, reply) => {
    const parsed = SyncPullQuerySchema.safeParse(request.query);
    if (!parsed.success) {
      return reply.status(400).send({ error: "VALIDATION_ERROR" });
    }

    const userId = request.authUser!.sub;
    const { sinceVersion, limit } = parsed.data;

    const [habitRows, logRows, timerRows, freezeRows, userRows] = await Promise.all([
      db
        .select()
        .from(habits)
        .where(and(eq(habits.userId, userId), gt(habits.serverVersion, sinceVersion)))
        .orderBy(asc(habits.serverVersion))
        .limit(limit),
      db
        .select()
        .from(habitDailyLogs)
        .where(and(eq(habitDailyLogs.userId, userId), gt(habitDailyLogs.serverVersion, sinceVersion)))
        .orderBy(asc(habitDailyLogs.serverVersion))
        .limit(limit),
      db
        .select()
        .from(habitTimerSessions)
        .where(
          and(eq(habitTimerSessions.userId, userId), gt(habitTimerSessions.serverVersion, sinceVersion)),
        )
        .orderBy(asc(habitTimerSessions.serverVersion))
        .limit(limit),
      db
        .select()
        .from(streakFreezeEvents)
        .where(
          and(eq(streakFreezeEvents.userId, userId), gt(streakFreezeEvents.serverVersion, sinceVersion)),
        )
        .orderBy(asc(streakFreezeEvents.serverVersion))
        .limit(limit),
      db.select().from(users).where(eq(users.id, userId)).limit(1),
    ]);

    const maxVersions = [
      sinceVersion,
      ...habitRows.map((r) => r.serverVersion),
      ...logRows.map((r) => r.serverVersion),
      ...timerRows.map((r) => r.serverVersion),
      ...freezeRows.map((r) => r.serverVersion),
    ];
    const nextVersion = Math.max(...maxVersions);
    const hasMore =
      habitRows.length === limit ||
      logRows.length === limit ||
      timerRows.length === limit ||
      freezeRows.length === limit;

    const userRow = userRows[0];

    return reply.status(200).send({
      nextVersion,
      hasMore,
      userProfile: userRow
        ? {
            id: userRow.id,
            email: userRow.email,
            displayName: userRow.displayName,
            preferredLocale: userRow.preferredLocale,
            isPro: userRow.isPro,
            proExpiresAt: userRow.proExpiresAt?.toISOString() ?? null,
            proMonthlyFreezesRemaining: userRow.proMonthlyFreezesRemaining,
            extraHabitCredits: userRow.extraHabitCredits,
          }
        : null,
      changes: {
        habits: habitRows,
        dailyLogs: logRows,
        timerSessions: timerRows,
        streakFreezes: freezeRows,
      },
    });
  });
}
