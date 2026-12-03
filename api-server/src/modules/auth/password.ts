import argon2 from "argon2";
import { createHash, randomBytes, randomInt } from "node:crypto";

export async function hashPassword(plainPassword: string): Promise<string> {
  return argon2.hash(plainPassword, {
    type: argon2.argon2id,
    memoryCost: 65536,
    timeCost: 3,
    parallelism: 4,
  });
}

export async function verifyPassword(hash: string, plainPassword: string): Promise<boolean> {
  try {
    return await argon2.verify(hash, plainPassword);
  } catch {
    return false;
  }
}

export function generateRefreshToken(): string {
  return randomBytes(32).toString("base64url");
}

export function generateSixDigitCode(): string {
  return String(randomInt(100000, 1000000));
}

export function sha256Hex(value: string): string {
  return createHash("sha256").update(value).digest("hex");
}
