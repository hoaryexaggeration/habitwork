import { CanActivate, ExecutionContext, Injectable } from '@nestjs/common';
import { Reflector } from '@nestjs/core';
import { TokenExpiredError } from 'jsonwebtoken';
import { PrismaService } from '../prisma/prisma.service';
import { TokenService } from '../auth/token.service';
import { IS_PUBLIC_KEY } from './public.decorator';
import { unauthenticated } from './errors';

@Injectable()
export class AuthGuard implements CanActivate {
  constructor(
    private readonly reflector: Reflector,
    private readonly tokens: TokenService,
    private readonly prisma: PrismaService,
  ) {}

  async canActivate(context: ExecutionContext): Promise<boolean> {
    const isPublic = this.reflector.getAllAndOverride<boolean>(IS_PUBLIC_KEY, [
      context.getHandler(),
      context.getClass(),
    ]);
    if (isPublic) return true;

    const req = context.switchToHttp().getRequest();
    const header: string | undefined = req.headers?.authorization;
    if (!header || !header.startsWith('Bearer ')) {
      throw unauthenticated();
    }
    const token = header.slice('Bearer '.length).trim();
    let userId: string;
    try {
      userId = this.tokens.verifyAccessToken(token);
    } catch (error) {
      if (error instanceof TokenExpiredError) {
        throw unauthenticated('Your session expired. Sign in again.', 'TOKEN_EXPIRED');
      }
      throw unauthenticated();
    }
    const user = await this.prisma.user.findUnique({ where: { id: userId } });
    if (!user || user.deletedAt) {
      throw unauthenticated();
    }
    req.userId = user.id;
    req.user = user;
    return true;
  }
}
