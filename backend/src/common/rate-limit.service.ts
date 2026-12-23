import { Injectable } from '@nestjs/common';
import { rateLimited } from './errors';

interface Bucket {
  count: number;
  resetAt: number;
}

@Injectable()
export class RateLimitService {
  private readonly buckets = new Map<string, Bucket>();

  consume(key: string, limit: number, windowMs = 60_000): void {
    const now = Date.now();
    const existing = this.buckets.get(key);
    if (!existing || existing.resetAt <= now) {
      this.buckets.set(key, { count: 1, resetAt: now + windowMs });
      return;
    }
    if (existing.count >= limit) {
      throw rateLimited((existing.resetAt - now) / 1000);
    }
    existing.count += 1;
  }

  reset(): void {
    this.buckets.clear();
  }
}
