import { Injectable } from '@nestjs/common';
import { Prisma, User } from '@prisma/client';
import * as argon2 from 'argon2';
import { PrismaService } from '../prisma/prisma.service';
import { ACCESS_TOKEN_TTL, REFRESH_TOKEN_DAYS } from '../common/config';
import { conflict, unauthenticated } from '../common/errors';
import { TokenService } from './token.service';
import { LoginDto, RegisterDto } from './auth.dto';
import { initialsFromName, toPrivateUser } from './user-view';

export interface AuthResult {
  user: ReturnType<typeof toPrivateUser>;
  accessToken: string;
  refreshToken: string;
}

@Injectable()
export class AuthService {
  constructor(
    private readonly prisma: PrismaService,
    private readonly tokens: TokenService,
  ) {}

  private refreshExpiry(): Date {
    return new Date(Date.now() + REFRESH_TOKEN_DAYS * 24 * 60 * 60 * 1000);
  }

  private async createSession(userId: string, deviceLabel?: string | null) {
    const refreshToken = this.tokens.newRefreshToken();
    await this.prisma.userSession.create({
      data: {
        userId,
        refreshTokenHash: this.tokens.hashRefreshToken(refreshToken),
        deviceLabel: deviceLabel ? deviceLabel.slice(0, 60) : null,
        expiresAt: this.refreshExpiry(),
      },
    });
    return refreshToken;
  }

  private authResult(user: User, refreshToken: string): AuthResult {
    return {
      user: toPrivateUser(user),
      accessToken: this.tokens.signAccessToken(user.id),
      refreshToken,
    };
  }

  async register(dto: RegisterDto, deviceLabel?: string): Promise<AuthResult> {
    const existing = await this.prisma.user.findFirst({
      where: { OR: [{ email: dto.email }, { username: dto.username }] },
    });
    if (existing) {
      if (existing.email === dto.email) {
        throw conflict('EMAIL_TAKEN', 'That email is already in use.', 'email');
      }
      throw conflict('USERNAME_TAKEN', 'That username is already taken.', 'username');
    }
    const passwordHash = await argon2.hash(dto.password, { type: argon2.argon2id });
    let user: User;
    try {
      user = await this.prisma.user.create({
        data: {
          email: dto.email,
          passwordHash,
          username: dto.username,
          displayName: dto.displayName,
          avatarInitials: initialsFromName(dto.displayName),
          privacy: { create: {} },
        },
      });
    } catch (error) {
      if (error instanceof Prisma.PrismaClientKnownRequestError && error.code === 'P2002') {
        const target = String((error.meta as any)?.target ?? '');
        if (target.includes('email')) {
          throw conflict('EMAIL_TAKEN', 'That email is already in use.', 'email');
        }
        throw conflict('USERNAME_TAKEN', 'That username is already taken.', 'username');
      }
      throw error;
    }
    const refreshToken = await this.createSession(user.id, deviceLabel);
    return this.authResult(user, refreshToken);
  }

  async login(dto: LoginDto, deviceLabel?: string): Promise<AuthResult> {
    const user = await this.prisma.user.findUnique({ where: { email: dto.email } });
    if (!user || user.deletedAt) {
      throw unauthenticated('Email or password is not correct.');
    }
    let valid = false;
    try {
      valid = await argon2.verify(user.passwordHash, dto.password);
    } catch {
      valid = false;
    }
    if (!valid) {
      throw unauthenticated('Email or password is not correct.');
    }
    const refreshToken = await this.createSession(user.id, deviceLabel);
    return this.authResult(user, refreshToken);
  }

  async refresh(refreshToken: string): Promise<AuthResult> {
    const hash = this.tokens.hashRefreshToken(refreshToken);
    const session = await this.prisma.userSession.findUnique({
      where: { refreshTokenHash: hash },
      include: { user: true },
    });
    if (!session) {
      throw unauthenticated('Session is not valid. Sign in again.');
    }
    if (session.revokedAt) {
      // Re-use of an old refresh token: revoke all sessions of this user.
      await this.prisma.userSession.updateMany({
        where: { userId: session.userId, revokedAt: null },
        data: { revokedAt: new Date() },
      });
      throw unauthenticated('Session is not valid. Sign in again.');
    }
    if (session.expiresAt.getTime() <= Date.now()) {
      throw unauthenticated('Session expired. Sign in again.');
    }
    if (!session.user || session.user.deletedAt) {
      throw unauthenticated('Session is not valid. Sign in again.');
    }
    const newToken = this.tokens.newRefreshToken();
    await this.prisma.$transaction([
      this.prisma.userSession.update({
        where: { id: session.id },
        data: { revokedAt: new Date(), lastUsedAt: new Date() },
      }),
      this.prisma.userSession.create({
        data: {
          userId: session.userId,
          refreshTokenHash: this.tokens.hashRefreshToken(newToken),
          deviceLabel: session.deviceLabel,
          expiresAt: this.refreshExpiry(),
        },
      }),
    ]);
    return this.authResult(session.user, newToken);
  }

  async logout(refreshToken: string): Promise<void> {
    const hash = this.tokens.hashRefreshToken(refreshToken);
    await this.prisma.userSession.updateMany({
      where: { refreshTokenHash: hash, revokedAt: null },
      data: { revokedAt: new Date() },
    });
  }

  async logoutAll(userId: string): Promise<void> {
    await this.prisma.userSession.updateMany({
      where: { userId, revokedAt: null },
      data: { revokedAt: new Date() },
    });
  }
}
