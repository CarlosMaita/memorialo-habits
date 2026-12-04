import {
  ForgotPasswordSchema,
  LoginByEmailSchema,
  LogoutSchema,
  RefreshTokenSchema,
  RegisterByEmailSchema,
  ResetPasswordSchema,
  UpdateLocaleSchema,
  type SupportedLocale,
} from "@memorialo/shared-contracts";
import { and, eq, gt, isNull } from "drizzle-orm";
import type { FastifyInstance } from "fastify";
import type { AppEnv } from "../../config/env.js";
import type { MemorialoDb } from "../../db/client.js";
import { authSessions, passwordResetTokens, users } from "../../db/schema.js";
import { buildPasswordResetEmail, type EmailSender } from "../../i18n/emails.js";
import { makeRequireAuth, signAccessToken } from "./jwt.js";
import {
  generateRefreshToken,
  generateSixDigitCode,
  hashPassword,
  sha256Hex,
  verifyPassword,
} from "./password.js";

export interface AuthModuleDeps {
  db: MemorialoDb;
  env: AppEnv;
  emailSender: EmailSender;
}

function serializeUser(row: typeof users.$inferSelect) {
  return {
    id: row.id,
    email: row.email,
    displayName: row.displayName,
    preferredLocale: row.preferredLocale as SupportedLocale,
    timezone: row.timezone,
    isPro: row.isPro,
    proExpiresAt: row.proExpiresAt?.toISOString() ?? null,
    proMonthlyFreezesRemaining: row.proMonthlyFreezesRemaining,
    extraHabitCredits: row.extraHabitCredits,
  };
}

export async function registerAuthRoutes(app: FastifyInstance, deps: AuthModuleDeps): Promise<void> {
  const { db, env, emailSender } = deps;
  const requireAuth = makeRequireAuth(env.jwtAccessSecret);

  const issueTokens = async (
    userRow: typeof users.$inferSelect,
    deviceId: string,
    deviceName: string,
  ) => {
    const refreshToken = generateRefreshToken();
    const refreshTokenHash = sha256Hex(refreshToken);
    const expiresAt = new Date(Date.now() + env.refreshTokenTtlDays * 24 * 60 * 60 * 1000);

    await db.insert(authSessions).values({
      userId: userRow.id,
      refreshTokenHash,
      deviceId,
      deviceName,
      expiresAt,
    });

    const accessToken = await signAccessToken(
      {
        sub: userRow.id,
        isPro: userRow.isPro,
        locale: userRow.preferredLocale as SupportedLocale,
      },
      env.jwtAccessSecret,
      env.accessTokenTtlSeconds,
    );

    return { accessToken, refreshToken };
  };

  app.post(
    "/api/v1/auth/register",
    {
      config: { rateLimit: { max: env.rateLimitMax, timeWindow: "15 minutes" } },
    },
    async (request, reply) => {
      const parsed = RegisterByEmailSchema.safeParse(request.body);
      if (!parsed.success) {
        return reply.status(400).send({
          error: "VALIDATION_ERROR",
          details: parsed.error.flatten(),
        });
      }

      const { email, password, displayName, preferredLocale, timezone, deviceId, deviceName } =
        parsed.data;

      const existing = await db.select().from(users).where(eq(users.email, email)).limit(1);
      if (existing.length > 0) {
        return reply.status(409).send({
          error: "EMAIL_ALREADY_REGISTERED",
          message: "An account with this email already exists",
        });
      }

      const passwordHash = await hashPassword(password);
      const [created] = await db
        .insert(users)
        .values({
          email,
          passwordHash,
          displayName,
          preferredLocale,
          timezone,
        })
        .returning();

      const tokens = await issueTokens(created, deviceId, deviceName);
      return reply.status(201).send({
        user: serializeUser(created),
        ...tokens,
      });
    },
  );

  app.post(
    "/api/v1/auth/login",
    {
      config: { rateLimit: { max: env.rateLimitMax, timeWindow: "15 minutes" } },
    },
    async (request, reply) => {
      const parsed = LoginByEmailSchema.safeParse(request.body);
      if (!parsed.success) {
        return reply.status(400).send({
          error: "VALIDATION_ERROR",
          details: parsed.error.flatten(),
        });
      }

      const { email, password, deviceId, deviceName } = parsed.data;
      const [userRow] = await db.select().from(users).where(eq(users.email, email)).limit(1);
      if (!userRow) {
        return reply.status(401).send({
          error: "INVALID_CREDENTIALS",
          message: "Invalid email or password",
        });
      }

      const ok = await verifyPassword(userRow.passwordHash, password);
      if (!ok) {
        return reply.status(401).send({
          error: "INVALID_CREDENTIALS",
          message: "Invalid email or password",
        });
      }

      const tokens = await issueTokens(userRow, deviceId, deviceName);
      return reply.status(200).send({
        user: serializeUser(userRow),
        ...tokens,
      });
    },
  );

  app.post("/api/v1/auth/refresh", async (request, reply) => {
    const parsed = RefreshTokenSchema.safeParse(request.body);
    if (!parsed.success) {
      return reply.status(400).send({ error: "VALIDATION_ERROR" });
    }

    const { refreshToken, deviceId } = parsed.data;
    const tokenHash = sha256Hex(refreshToken);

    const [session] = await db
      .select()
      .from(authSessions)
      .where(eq(authSessions.refreshTokenHash, tokenHash))
      .limit(1);

    if (!session) {
      return reply.status(401).send({ error: "INVALID_REFRESH_TOKEN" });
    }

    // Reuse detection: if already revoked, revoke all sessions for this user + device
    if (session.revokedAt !== null) {
      await db
        .update(authSessions)
        .set({ revokedAt: new Date() })
        .where(and(eq(authSessions.userId, session.userId), eq(authSessions.deviceId, session.deviceId)));
      return reply.status(401).send({ error: "REFRESH_TOKEN_REUSED" });
    }

    if (session.expiresAt.getTime() <= Date.now() || session.deviceId !== deviceId) {
      return reply.status(401).send({ error: "REFRESH_TOKEN_EXPIRED" });
    }

    const [userRow] = await db.select().from(users).where(eq(users.id, session.userId)).limit(1);
    if (!userRow) {
      return reply.status(401).send({ error: "USER_NOT_FOUND" });
    }

    await db
      .update(authSessions)
      .set({ revokedAt: new Date() })
      .where(eq(authSessions.id, session.id));

    const rotated = await issueTokens(userRow, session.deviceId, session.deviceName);
    return reply.status(200).send(rotated);
  });

  app.post("/api/v1/auth/logout", async (request, reply) => {
    const parsed = LogoutSchema.safeParse(request.body);
    if (!parsed.success) {
      return reply.status(400).send({ error: "VALIDATION_ERROR" });
    }
    const tokenHash = sha256Hex(parsed.data.refreshToken);
    await db
      .update(authSessions)
      .set({ revokedAt: new Date() })
      .where(eq(authSessions.refreshTokenHash, tokenHash));
    return reply.status(200).send({ ok: true });
  });

  app.post(
    "/api/v1/auth/forgot-password",
    {
      config: { rateLimit: { max: env.rateLimitMax, timeWindow: "15 minutes" } },
    },
    async (request, reply) => {
      const parsed = ForgotPasswordSchema.safeParse(request.body);
      if (!parsed.success) {
        return reply.status(400).send({ error: "VALIDATION_ERROR" });
      }

      const [userRow] = await db
        .select()
        .from(users)
        .where(eq(users.email, parsed.data.email))
        .limit(1);

      if (userRow) {
        const code = generateSixDigitCode();
        const tokenHash = sha256Hex(`${userRow.email}:${code}`);
        const expiresAt = new Date(Date.now() + 15 * 60 * 1000);
        await db.insert(passwordResetTokens).values({
          userId: userRow.id,
          tokenHash,
          expiresAt,
        });
        const emailMsg = buildPasswordResetEmail(
          userRow.email,
          userRow.preferredLocale as SupportedLocale,
          code,
        );
        await emailSender.send(emailMsg);
      }

      return reply.status(200).send({ ok: true });
    },
  );

  app.post(
    "/api/v1/auth/reset-password",
    {
      config: { rateLimit: { max: env.rateLimitMax, timeWindow: "15 minutes" } },
    },
    async (request, reply) => {
      const parsed = ResetPasswordSchema.safeParse(request.body);
      if (!parsed.success) {
        return reply.status(400).send({ error: "VALIDATION_ERROR" });
      }

      const { email, code, newPassword } = parsed.data;
      const [userRow] = await db.select().from(users).where(eq(users.email, email)).limit(1);
      if (!userRow) {
        return reply.status(400).send({ error: "INVALID_RESET_CODE" });
      }

      const tokenHash = sha256Hex(`${email}:${code}`);
      const now = new Date();
      const [resetRow] = await db
        .select()
        .from(passwordResetTokens)
        .where(
          and(
            eq(passwordResetTokens.userId, userRow.id),
            eq(passwordResetTokens.tokenHash, tokenHash),
            isNull(passwordResetTokens.usedAt),
            gt(passwordResetTokens.expiresAt, now),
          ),
        )
        .limit(1);

      if (!resetRow) {
        return reply.status(400).send({ error: "INVALID_OR_EXPIRED_CODE" });
      }

      const newHash = await hashPassword(newPassword);
      await db.transaction(async (tx) => {
        await tx
          .update(users)
          .set({ passwordHash: newHash, updatedAt: now })
          .where(eq(users.id, userRow.id));
        await tx
          .update(passwordResetTokens)
          .set({ usedAt: now })
          .where(eq(passwordResetTokens.id, resetRow.id));
        await tx
          .update(authSessions)
          .set({ revokedAt: now })
          .where(eq(authSessions.userId, userRow.id));
      });

      return reply.status(200).send({ ok: true });
    },
  );

  app.get("/api/v1/users/me", { preHandler: [requireAuth] }, async (request, reply) => {
    const [userRow] = await db
      .select()
      .from(users)
      .where(eq(users.id, request.authUser!.sub))
      .limit(1);
    if (!userRow) {
      return reply.status(404).send({ error: "USER_NOT_FOUND" });
    }
    return reply.status(200).send({ user: serializeUser(userRow) });
  });

  app.patch("/api/v1/users/me/locale", { preHandler: [requireAuth] }, async (request, reply) => {
    const parsed = UpdateLocaleSchema.safeParse(request.body);
    if (!parsed.success) {
      return reply.status(400).send({ error: "VALIDATION_ERROR" });
    }
    const [updated] = await db
      .update(users)
      .set({
        preferredLocale: parsed.data.preferredLocale,
        updatedAt: new Date(),
      })
      .where(eq(users.id, request.authUser!.sub))
      .returning();

    if (!updated) {
      return reply.status(404).send({ error: "USER_NOT_FOUND" });
    }
    return reply.status(200).send({
      ok: true,
      preferredLocale: updated.preferredLocale as SupportedLocale,
    });
  });

  app.delete("/api/v1/users/me", { preHandler: [requireAuth] }, async (request, reply) => {
    const deleted = await db
      .delete(users)
      .where(eq(users.id, request.authUser!.sub))
      .returning({ id: users.id });

    if (deleted.length === 0) {
      return reply.status(404).send({ error: "USER_NOT_FOUND" });
    }
    return reply.status(200).send({ ok: true });
  });
}
