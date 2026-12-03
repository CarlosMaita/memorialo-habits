import type { SupportedLocale } from "@memorialo/shared-contracts";
import type { FastifyReply, FastifyRequest } from "fastify";
import { SignJWT, jwtVerify } from "jose";

export interface AccessTokenClaims {
  sub: string;
  isPro: boolean;
  locale: SupportedLocale;
}

declare module "fastify" {
  interface FastifyRequest {
    authUser?: AccessTokenClaims;
  }
}

export async function signAccessToken(
  claims: AccessTokenClaims,
  secret: string,
  ttlSeconds: number,
): Promise<string> {
  const key = new TextEncoder().encode(secret);
  return new SignJWT({
    isPro: claims.isPro,
    locale: claims.locale,
  })
    .setProtectedHeader({ alg: "HS256" })
    .setSubject(claims.sub)
    .setIssuedAt()
    .setExpirationTime(`${ttlSeconds}s`)
    .sign(key);
}

export async function verifyAccessToken(
  token: string,
  secret: string,
): Promise<AccessTokenClaims | null> {
  try {
    const key = new TextEncoder().encode(secret);
    const { payload } = await jwtVerify(token, key, { algorithms: ["HS256"] });
    if (typeof payload.sub !== "string") return null;
    const locale =
      payload.locale === "es" || payload.locale === "pt" || payload.locale === "en"
        ? payload.locale
        : "en";
    return {
      sub: payload.sub,
      isPro: Boolean(payload.isPro),
      locale,
    };
  } catch {
    return null;
  }
}

export function makeRequireAuth(secret: string) {
  return async function requireAuth(request: FastifyRequest, reply: FastifyReply) {
    const header = request.headers.authorization;
    if (!header || !header.startsWith("Bearer ")) {
      return reply.status(401).send({ error: "UNAUTHORIZED", message: "Missing bearer token" });
    }
    const token = header.slice("Bearer ".length).trim();
    const claims = await verifyAccessToken(token, secret);
    if (!claims) {
      return reply.status(401).send({ error: "UNAUTHORIZED", message: "Invalid or expired token" });
    }
    request.authUser = claims;
  };
}
