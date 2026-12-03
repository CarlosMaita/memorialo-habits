#!/usr/bin/env bash
set -euo pipefail

ROOT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
cd "$ROOT_DIR"

echo "=== [1/5] Guardrail Checks (No Google Auth, Trilingual Resources, Docker Compose) ==="
if grep -rnE "play-services-auth|/api/v1/auth/google|GoogleSignIn" \
  packages/*/src/ api-server/src/ landing-blog/src/ android-app/app/src/ android-app/app/build.gradle.kts android-app/gradle/ >/dev/null 2>&1; then
  echo "ERROR: Forbidden Google Auth / OAuth reference detected!"
  exit 1
fi

for res_file in \
  android-app/app/src/main/res/values/strings.xml \
  android-app/app/src/main/res/values-es/strings.xml \
  android-app/app/src/main/res/values-pt/strings.xml; do
  if [[ ! -f "$res_file" ]]; then
    echo "ERROR: Missing Android locale resource: $res_file"
    exit 1
  fi
done

docker compose config -q
echo "[PASS] Guardrails & Docker Compose config verified."

echo "=== [2/5] Shared Contracts (@memorialo/shared-contracts) ==="
pnpm --filter @memorialo/shared-contracts build
pnpm --filter @memorialo/shared-contracts test

echo "=== [3/5] Backend API Server (api-server) ==="
pnpm --filter api-server build
pnpm --filter api-server test

echo "=== [4/5] Trilingual Landing & SEO Blog (landing-blog) ==="
pnpm --filter landing-blog build
pnpm --filter landing-blog test

for expected in \
  landing-blog/dist/client/sitemap-index.xml \
  landing-blog/dist/client/robots.txt \
  landing-blog/dist/client/en/index.html \
  landing-blog/dist/client/es/index.html \
  landing-blog/dist/client/pt/index.html; do
  if [[ ! -f "$expected" ]]; then
    echo "ERROR: Missing expected web build output: $expected"
    exit 1
  fi
done

echo "=== [5/5] Android Native App (Unit Tests + R8 Release APK < 15 MB) ==="
./android-app/gradlew -p android-app testDebugUnitTest assembleRelease --no-daemon

APK_PATH="$(find android-app/app/build/outputs/apk/release -name '*.apk' | head -n 1)"
if [[ -z "$APK_PATH" || ! -f "$APK_PATH" ]]; then
  echo "ERROR: Release APK not found under android-app/app/build/outputs/apk/release"
  exit 1
fi

APK_BYTES="$(stat -c%s "$APK_PATH")"
MAX_BYTES=$((15 * 1024 * 1024))
APK_MB="$(awk "BEGIN { printf \"%.2f\", $APK_BYTES / (1024 * 1024) }")"
echo "Release APK: $APK_PATH ($APK_MB MB / $APK_BYTES bytes)"

if (( APK_BYTES >= MAX_BYTES )); then
  echo "ERROR: Release APK exceeds 15 MB budget ($APK_MB MB)"
  exit 1
fi

echo ""
echo "================================================================"
echo "ALL MEMORIALO VERIFICATION GATES PASSED (APK: ${APK_MB} MB)"
echo "================================================================"
