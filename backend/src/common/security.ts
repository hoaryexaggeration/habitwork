import type { INestApplication } from '@nestjs/common';

// Fixed security response headers for every route, including /api/v1 and 404/error responses.
const SECURITY_HEADERS: Record<string, string> = {
  'X-Content-Type-Options': 'nosniff',
  'X-Frame-Options': 'DENY',
  'Referrer-Policy': 'no-referrer',
};

// Number of proxy hops in front of the app. One hop is right for Render, where the
// platform proxy adds one X-Forwarded-For entry, so the rate limiter sees the real client IP.
export function trustedProxyHops(): number {
  const raw = process.env.TRUST_PROXY_HOPS;
  if (raw === undefined || raw.trim() === '') return 1;
  const value = Number(raw);
  return Number.isFinite(value) && value >= 0 ? Math.floor(value) : 1;
}

export function applySecurity(app: INestApplication): void {
  const express = app.getHttpAdapter().getInstance();
  express.disable('x-powered-by');
  express.set('trust proxy', trustedProxyHops());
  express.use((_req: any, res: any, next: any) => {
    for (const [name, value] of Object.entries(SECURITY_HEADERS)) {
      res.setHeader(name, value);
    }
    next();
  });
}
