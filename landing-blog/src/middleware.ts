import { defineMiddleware } from "astro:middleware";
import { resolveRedirectForUnprefixedPath } from "./i18n/geo";

export const onRequest = defineMiddleware(async (context, next) => {
  const { pathname } = context.url;
  if (
    pathname !== "/" &&
    pathname !== "" &&
    pathname !== "/blog" &&
    pathname !== "/blog/"
  ) {
    return next();
  }

  const match = resolveRedirectForUnprefixedPath(pathname, context.request.headers);
  if (match) {
    return new Response(null, {
      status: 302,
      headers: {
        Location: match.targetPath,
        Vary: "Cookie, CF-IPCountry, X-Vercel-IP-Country, X-Country-Code, Accept-Language",
        "Cache-Control": "private, no-store",
      },
    });
  }

  return next();
});
