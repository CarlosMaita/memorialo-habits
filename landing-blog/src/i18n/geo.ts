import {
  LOCALE_COOKIE_NAME,
  resolveLocaleFromGeoAndHeaders,
  type SupportedLocale,
} from "@memorialo/shared-contracts";

export function detectCountryFromHeaders(headers: Headers): string | null {
  return (
    headers.get("cf-ipcountry") ??
    headers.get("x-vercel-ip-country") ??
    headers.get("cloudfront-viewer-country") ??
    headers.get("x-country-code") ??
    headers.get("x-geoip-country") ??
    null
  );
}

export function extractCookieLocale(cookieHeader: string | null): string | null {
  if (!cookieHeader) return null;
  const pairs = cookieHeader.split(";");
  for (const pair of pairs) {
    const [rawKey, ...rest] = pair.trim().split("=");
    if (rawKey === LOCALE_COOKIE_NAME) {
      return decodeURIComponent(rest.join("="));
    }
  }
  return null;
}

export function resolveRedirectForUnprefixedPath(
  pathname: string,
  headers: Headers,
): { targetPath: string; locale: SupportedLocale } | null {
  const cookieLocale = extractCookieLocale(headers.get("cookie"));
  const countryCode = detectCountryFromHeaders(headers);
  const acceptLanguage = headers.get("accept-language");
  const locale = resolveLocaleFromGeoAndHeaders({
    cookieLocale,
    countryCode,
    acceptLanguage,
  });

  if (pathname === "/" || pathname === "") {
    return { targetPath: `/${locale}/`, locale };
  }
  if (pathname === "/blog" || pathname === "/blog/") {
    return { targetPath: `/${locale}/blog/`, locale };
  }
  if (pathname === "/privacy" || pathname === "/privacy/") {
    return { targetPath: `/${locale}/privacy/`, locale };
  }
  if (pathname === "/terms" || pathname === "/terms/") {
    return { targetPath: `/${locale}/terms/`, locale };
  }
  if (pathname === "/delete-account" || pathname === "/delete-account/") {
    return { targetPath: `/${locale}/delete-account/`, locale };
  }
  return null;
}
