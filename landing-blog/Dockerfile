FROM node:22-alpine AS base
RUN corepack enable && corepack prepare pnpm@12.21.0 --activate
WORKDIR /app

COPY pnpm-workspace.yaml package.json ./
COPY packages/shared-contracts/package.json packages/shared-contracts/
COPY landing-blog/package.json landing-blog/
RUN pnpm install --filter landing-blog... --frozen-lockfile=false

COPY packages/shared-contracts packages/shared-contracts
COPY landing-blog landing-blog

ARG PUBLIC_SITE_URL=https://memorialo.com
ARG PUBLIC_PLAY_STORE_URL=/downloads/memorialo-demo.apk
ENV PUBLIC_SITE_URL=$PUBLIC_SITE_URL
ENV PUBLIC_PLAY_STORE_URL=$PUBLIC_PLAY_STORE_URL

RUN pnpm --filter @memorialo/shared-contracts build && pnpm --filter landing-blog build

ENV HOST=0.0.0.0
ENV PORT=4321
EXPOSE 4321
CMD ["node", "landing-blog/dist/server/entry.mjs"]
