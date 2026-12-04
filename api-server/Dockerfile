FROM node:22-alpine AS base
RUN apk add --no-cache python3 make g++
RUN corepack enable && corepack prepare pnpm@12.21.0 --activate
WORKDIR /app

COPY pnpm-workspace.yaml package.json ./
COPY packages/shared-contracts/package.json packages/shared-contracts/
COPY api-server/package.json api-server/
RUN pnpm install --filter api-server... --frozen-lockfile=false

COPY packages/shared-contracts packages/shared-contracts
COPY api-server api-server
COPY sql sql

RUN pnpm --filter @memorialo/shared-contracts build && pnpm --filter api-server build

ENV NODE_ENV=production
EXPOSE 4000
CMD ["sh", "-c", "node api-server/dist/db/migrate.js && node api-server/dist/server.js"]
