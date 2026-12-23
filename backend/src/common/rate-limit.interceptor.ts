import { CallHandler, ExecutionContext, Injectable, NestInterceptor } from '@nestjs/common';
import { Observable } from 'rxjs';
import { rateLimits } from './config';
import { RateLimitService } from './rate-limit.service';

const AUTH_PATHS = ['/api/v1/auth/register', '/api/v1/auth/login', '/api/v1/auth/refresh'];

@Injectable()
export class RateLimitInterceptor implements NestInterceptor {
  constructor(private readonly limiter: RateLimitService) {}

  intercept(context: ExecutionContext, next: CallHandler): Observable<any> {
    const req = context.switchToHttp().getRequest();
    const path: string = (req.originalUrl || req.url || '').split('?')[0].replace(/\/+$/, '');
    const limits = rateLimits();

    if (AUTH_PATHS.includes(path)) {
      const ip = req.ip || req.socket?.remoteAddress || 'unknown';
      this.limiter.consume(`ip:${ip}:${path}`, limits.authPerMinute);
    } else if (req.userId) {
      const isSocialWrite =
        (path === '/api/v1/friends/requests' && req.method === 'POST') ||
        (path === '/api/v1/reports' && req.method === 'POST');
      if (isSocialWrite) {
        this.limiter.consume(`user:${req.userId}:social`, limits.socialPerMinute);
      } else {
        this.limiter.consume(`user:${req.userId}:default`, limits.defaultPerMinute);
      }
    }
    return next.handle();
  }
}
