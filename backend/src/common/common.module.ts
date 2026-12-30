import { Global, Module } from '@nestjs/common';
import { RateLimitService } from './rate-limit.service';

/** One shared in-memory rate limiter per process. */
@Global()
@Module({
  providers: [RateLimitService],
  exports: [RateLimitService],
})
export class CommonModule {}
