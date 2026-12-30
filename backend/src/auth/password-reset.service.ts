import { Injectable } from '@nestjs/common';
import * as argon2 from 'argon2';
import { PrismaService } from '../prisma/prisma.service';
import { RateLimitService } from '../common/rate-limit.service';
import { resetCodeTtlMinutes } from '../common/config';
import { AppError } from '../common/errors';
import { TokenService } from './token.service';
import { MailService } from './mail.service';

const FORGOT_MESSAGE = 'If an account exists for that email, a reset code has been sent.';
const RESET_SUCCESS_MESSAGE = 'Password updated. Sign in with your new password.';
const INVALID_CODE_MESSAGE = 'That reset code is not valid. Request a new code.';
const RATE_WINDOW_MS = 15 * 60 * 1000;
const MAX_FORGOT_PER_EMAIL = 3;
const MAX_RESET_PER_EMAIL = 10;
const MAX_ATTEMPTS = 5;

@Injectable()
export class PasswordResetService {
  constructor(
    private readonly prisma: PrismaService,
    private readonly tokens: TokenService,
    private readonly mail: MailService,
    private readonly limiter: RateLimitService,
  ) {}

  private invalidCode(): AppError {
    return new AppError(400, 'INVALID_RESET_CODE', INVALID_CODE_MESSAGE, 'code');
  }

  async requestReset(email: string): Promise<{ message: string }> {
    const normalized = email.trim().toLowerCase();
    this.limiter.consume(`password-forgot:${normalized}`, MAX_FORGOT_PER_EMAIL, RATE_WINDOW_MS);
    const user = await this.prisma.user.findUnique({ where: { email: normalized } });
    // Same work and response for known and unknown emails (no enumeration).
    const code = this.tokens.newResetCode();
    const codeHash = this.tokens.hashResetCode(code);
    const ttl = resetCodeTtlMinutes();
    if (user && !user.deletedAt) {
      const expiresAt = new Date(Date.now() + ttl * 60 * 1000);
      await this.prisma.$transaction([
        this.prisma.passwordResetCode.deleteMany({
          where: { userId: user.id, usedAt: null },
        }),
        this.prisma.passwordResetCode.create({
          data: { userId: user.id, codeHash, expiresAt },
        }),
      ]);
      try {
        await this.mail.sendPasswordResetCode(user.email, code, ttl);
      } catch {
        // Never reveal account existence or mail failure through the response.
      }
    }
    return { message: FORGOT_MESSAGE };
  }

  async resetPassword(
    email: string,
    code: string,
    newPassword: string,
  ): Promise<{ message: string }> {
    const normalized = email.trim().toLowerCase();
    this.limiter.consume(`password-reset:${normalized}`, MAX_RESET_PER_EMAIL, RATE_WINDOW_MS);
    const user = await this.prisma.user.findUnique({ where: { email: normalized } });
    if (!user || user.deletedAt) throw this.invalidCode();
    const row = await this.prisma.passwordResetCode.findFirst({
      where: { userId: user.id, usedAt: null },
      orderBy: { createdAt: 'desc' },
    });
    const now = new Date();
    if (!row || row.expiresAt.getTime() <= now.getTime() || row.attempts >= MAX_ATTEMPTS) {
      throw this.invalidCode();
    }
    const candidateHash = this.tokens.hashResetCode(code);
    if (!this.tokens.resetCodeMatches(candidateHash, row.codeHash)) {
      await this.prisma.passwordResetCode.update({
        where: { id: row.id },
        data: { attempts: { increment: 1 } },
      });
      throw this.invalidCode();
    }
    const passwordHash = await argon2.hash(newPassword, { type: argon2.argon2id });
    await this.prisma.$transaction([
      this.prisma.user.update({ where: { id: user.id }, data: { passwordHash } }),
      this.prisma.passwordResetCode.update({ where: { id: row.id }, data: { usedAt: now } }),
      this.prisma.passwordResetCode.deleteMany({
        where: { userId: user.id, id: { not: row.id } },
      }),
      this.prisma.userSession.updateMany({
        where: { userId: user.id, revokedAt: null },
        data: { revokedAt: now },
      }),
    ]);
    return { message: RESET_SUCCESS_MESSAGE };
  }
}
