import { randomBytes } from 'crypto';

let cachedDevSecret: string | null = null;

export function jwtSecret(): string {
  const fromEnv = process.env.JWT_SECRET;
  if (fromEnv && fromEnv.length >= 16) return fromEnv;
  if (process.env.NODE_ENV === 'production') {
    throw new Error('JWT_SECRET must be set to a long random value in production.');
  }
  if (!cachedDevSecret) {
    cachedDevSecret = randomBytes(48).toString('hex');
  }
  return cachedDevSecret;
}

export function rateLimits() {
  const num = (name: string, fallback: number) => {
    const v = Number(process.env[name]);
    return Number.isFinite(v) && v > 0 ? v : fallback;
  };
  return {
    authPerMinute: num('RATE_LIMIT_AUTH_PER_MINUTE', 10),
    socialPerMinute: num('RATE_LIMIT_SOCIAL_PER_MINUTE', 30),
    backupPerMinute: num('RATE_LIMIT_BACKUP_PER_MINUTE', 10),
    defaultPerMinute: num('RATE_LIMIT_DEFAULT_PER_MINUTE', 120),
  };
}

export function resendApiKey(): string | null {
  const value = process.env.RESEND_API_KEY?.trim();
  return value ? value : null;
}

export function resendFromEmail(): string | null {
  const value = process.env.RESEND_FROM_EMAIL?.trim();
  return value ? value : null;
}

export function resetCodeTtlMinutes(): number {
  const value = Number(process.env.RESET_CODE_TTL_MINUTES);
  return Number.isFinite(value) && value > 0 ? value : 30;
}

export const ACCESS_TOKEN_TTL = '15m';
export const REFRESH_TOKEN_DAYS = 30;
