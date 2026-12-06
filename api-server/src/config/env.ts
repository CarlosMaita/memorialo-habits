export interface AppEnv {
  port: number;
  host: string;
  databaseUrl: string;
  jwtAccessSecret: string;
  accessTokenTtlSeconds: number;
  refreshTokenTtlDays: number;
  corsOrigin: string;
  rateLimitMax: number;
  admobVerifySignature: boolean;
  googlePlayPackageName: string;
  resendApiKey: string;
  emailFrom: string;
  blogApiKey: string;
}

export function loadEnv(overrides: Partial<AppEnv> = {}): AppEnv {
  const jwtAccessSecret =
    overrides.jwtAccessSecret ??
    process.env.JWT_ACCESS_SECRET ??
    "dev-memorialo-jwt-secret-minimum-32-chars-2026";

  if (jwtAccessSecret.length < 32) {
    throw new Error("JWT_ACCESS_SECRET must be at least 32 characters long");
  }

  return {
    port: overrides.port ?? Number(process.env.PORT ?? 4000),
    host: overrides.host ?? process.env.HOST ?? "0.0.0.0",
    databaseUrl:
      overrides.databaseUrl ??
      process.env.DATABASE_URL ??
      "postgresql://memorialo:memorialo_dev_password@localhost:5432/memorialo",
    jwtAccessSecret,
    accessTokenTtlSeconds:
      overrides.accessTokenTtlSeconds ?? Number(process.env.ACCESS_TOKEN_TTL_SECONDS ?? 900),
    refreshTokenTtlDays:
      overrides.refreshTokenTtlDays ?? Number(process.env.REFRESH_TOKEN_TTL_DAYS ?? 30),
    corsOrigin: overrides.corsOrigin ?? process.env.CORS_ORIGIN ?? "http://localhost:4321",
    rateLimitMax: overrides.rateLimitMax ?? Number(process.env.AUTH_RATE_LIMIT_MAX ?? 60),
    admobVerifySignature:
      overrides.admobVerifySignature ?? process.env.ADMOB_VERIFY_SIGNATURE === "true",
    googlePlayPackageName:
      overrides.googlePlayPackageName ??
      process.env.GOOGLE_PLAY_PACKAGE_NAME ??
      "com.memorialo.app",
    resendApiKey: overrides.resendApiKey ?? process.env.RESEND_API_KEY ?? "",
    emailFrom:
      overrides.emailFrom ??
      process.env.EMAIL_FROM ??
      "Memorialo <no-reply@memorialo.com>",
    blogApiKey: overrides.blogApiKey ?? process.env.BLOG_API_KEY ?? "",
  };
}
