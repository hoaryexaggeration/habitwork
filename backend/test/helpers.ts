import { INestApplication } from '@nestjs/common';
import request from 'supertest';
import { PrismaService } from '../src/prisma/prisma.service';
import { RateLimitService } from '../src/common/rate-limit.service';
import { MailService } from '../src/auth/mail.service';

export interface TestUser {
  id: string;
  username: string;
  email: string;
  password: string;
  accessToken: string;
  refreshToken: string;
}

let counter = 0;

export function resetEnv() {
  process.env.NODE_ENV = 'test';
  process.env.JWT_SECRET = process.env.JWT_SECRET || 'test-secret-for-habitwork-phase-08-1234567890';
  process.env.DATABASE_URL =
    process.env.DATABASE_URL ||
    'postgresql://habitwork:habitwork@localhost:55432/habitwork_test';
}

export async function cleanDb(app: INestApplication) {
  const prisma = app.get(PrismaService);
  await prisma.backupSnapshot.deleteMany();
  await prisma.nudge.deleteMany();
  await prisma.eventReaction.deleteMany();
  await prisma.activityEvent.deleteMany();
  await prisma.challengeCheckIn.deleteMany();
  await prisma.challengeInvite.deleteMany();
  await prisma.challengeMember.deleteMany();
  await prisma.challenge.deleteMany();
  await prisma.report.deleteMany();
  await prisma.block.deleteMany();
  await prisma.friendship.deleteMany();
  await prisma.friendRequest.deleteMany();
  await prisma.userSession.deleteMany();
  await prisma.passwordResetCode.deleteMany();
  await prisma.userPrivacy.deleteMany();
  await prisma.user.deleteMany();
  app.get(RateLimitService).reset();
  app.get(MailService).clearOutbox();
}

export async function register(
  app: INestApplication,
  overrides: Partial<{ email: string; username: string; password: string; displayName: string }> = {},
): Promise<TestUser> {
  counter += 1;
  const tag = `${Date.now().toString(36)}${counter}`;
  const email = overrides.email ?? `user_${tag}@example.com`;
  const username = overrides.username ?? `user_${tag}`;
  const password = overrides.password ?? 'correct-horse-battery';
  const displayName = overrides.displayName ?? `User ${tag}`;
  const res = await request(app.getHttpServer())
    .post('/api/v1/auth/register')
    .send({ email, username, password, displayName })
    .expect(201);
  return {
    id: res.body.user.id,
    username,
    email,
    password,
    accessToken: res.body.accessToken,
    refreshToken: res.body.refreshToken,
  };
}

export function auth(user: TestUser) {
  return { Authorization: `Bearer ${user.accessToken}` };
}
