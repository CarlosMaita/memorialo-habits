# Memorialo — Habit Builder Monorepo

**Memorialo** is a trilingual (**English**, **Español**, **Português**) habit-building platform built around four foundational pillars: **Desire + Habit + Intensity (`TIME` stopwatch or `QUANTITY`) + Frequency**, featuring a **21-day consolidation grid -> 365-day GitHub contribution heatmap**, offline-first Android performance, email-based cloud sync, hybrid monetization (`AdMob` rewarded video gates + `Memorialo Pro` at **$2.99/mo** or **$24.99/yr (-30% OFF)**), and a GeoIP-localized Astro SEO landing page + multilingual blog.

---

## Repository Structure

```text
memorialo/
├── docker-compose.yml              # PostgreSQL 16 + Fastify API (:4000) + Astro Web (:4321)
├── packages/
│   └── shared-contracts/           # Zod schemas, GeoIP country-to-locale resolver, pricing & intensity math
├── api-server/                     # Node.js 22 + TypeScript + Fastify + Drizzle ORM + PostgreSQL (Neon-ready)
├── landing-blog/                   # Astro 5 + MDX trilingual (EN/ES/PT) Landing, GeoIP middleware & 15 SEO posts
├── android-app/                    # Kotlin 2.0 + Jetpack Compose + Room + WorkManager + Foreground Stopwatch
├── docs/specs/                     # Architecture & domain specifications
├── sql/                            # Reference PostgreSQL and Room SQLite DDLs
└── scripts/verify-all.sh           # End-to-end build, test, SEO, guardrail & APK size gate
```

---

## Quick Start (Local Development)

### 1. Run Shared Contracts, API Server, and Web Locally
```bash
pnpm install
pnpm --filter @memorialo/shared-contracts build
pnpm --filter api-server test
pnpm --filter landing-blog build && pnpm --filter landing-blog test
```

### 2. Run Full Stack with Docker Compose (PostgreSQL + API + Web)
```bash
cp .env.example .env
docker compose up --build
```
- **Web (GeoIP auto-routed to `/en/`, `/es/`, `/pt/`):** `http://localhost:4321`
- **API Health:** `http://localhost:4000/health`

### 3. Production Database (Neon Serverless Postgres)
Set `DATABASE_URL` in `.env` to your Neon Postgres connection string (`sslmode=require`) and run:
```bash
pnpm --filter api-server build && pnpm --filter api-server db:migrate
```

### 4. Build & Test Android App
```bash
./android-app/gradlew -p android-app testDebugUnitTest assembleRelease
```
- **Supported locales (`resourceConfigurations`):** `en`, `es`, `pt` (`values/`, `values-es/`, `values-pt/`).
- **Auth scope:** Offline anonymous SQLite (`Room`) + Email & Password (`Argon2id` + rotating JWT refresh), explicitly asking the user's preferred app language (`English`, `Español`, `Português`) during first-time registration.
- **Release APK output:** `android-app/app/build/outputs/apk/release/app-release.apk`

---

## Master Verification Gate
```bash
bash ./scripts/verify-all.sh
```
