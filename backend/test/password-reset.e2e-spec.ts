import { INestApplication } from '@nestjs/common';
import request from 'supertest';
import { createTestApp } from '../src/test-app';
import { PrismaService } from '../src/prisma/prisma.service';
import { MailService } from '../src/auth/mail.service';
import { RateLimitService } from '../src/common/rate-limit.service';
import { cleanDb, register, resetEnv } from './helpers';

resetEnv();

describe('Password reset', () => {
  let app: INestApplication;

  beforeAll(async () => {
    app = await createTestApp();
  });

  beforeEach(async () => {
    await cleanDb(app);
  });

  afterAll(async () => {
    await app.close();
  });

  const forgot = (email: string) =>
    request(app.getHttpServer()).post('/api/v1/auth/password/forgot').send({ email });

  const reset = (email: string, code: string, newPassword: string) =>
    request(app.getHttpServer())
      .post('/api/v1/auth/password/reset')
      .send({ email, code, newPassword });

  const codesFor = (email: string) =>
    app.get(MailService).outbox.filter((m) => m.to === email).map((m) => m.code);

  const lastCodeFor = (email: string): string => {
    const codes = codesFor(email);
    return codes[codes.length - 1];
  };

  const outbox = () => app.get(MailService).outbox;

  it('returns the same 202 body for known and unknown emails without leaking accounts', async () => {
    const user = await register(app);
    const known = await forgot(user.email).expect(202);
    const unknown = await forgot('nobody@example.com').expect(202);
    expect(known.body).toEqual({
      message: 'If an account exists for that email, a reset code has been sent.',
    });
    expect(known.body).toEqual(unknown.body);

    const sent = outbox();
    expect(sent).toHaveLength(1);
    expect(sent[0].to).toBe(user.email);
    expect(sent[0].code).toMatch(/^\d{6}$/);
    expect(sent[0].ttlMinutes).toBe(30);
  });

  it('stores only a hash of the code, resets the password, and revokes sessions', async () => {
    const user = await register(app);
    const second = await request(app.getHttpServer())
      .post('/api/v1/auth/login')
      .send({ email: user.email, password: user.password })
      .expect(200);

    await forgot(user.email).expect(202);
    const code = codesFor(user.email)[0];

    const prisma = app.get(PrismaService);
    const stored = await prisma.passwordResetCode.findMany({ where: { userId: user.id } });
    expect(stored).toHaveLength(1);
    expect(stored[0].codeHash).not.toBe(code);
    expect(stored[0].codeHash).toMatch(/^[0-9a-f]{64}$/);
    expect(stored[0].usedAt).toBeNull();
    expect(stored[0].attempts).toBe(0);
    expect(stored[0].expiresAt.getTime()).toBeGreaterThan(Date.now() + 25 * 60 * 1000);

    const done = await reset(user.email.toUpperCase(), code, 'new-password-123').expect(200);
    expect(done.body).toEqual({
      message: 'Password updated. Sign in with your new password.',
    });

    // All earlier sessions are revoked (re-use of an old token also revokes the rest).
    await request(app.getHttpServer())
      .post('/api/v1/auth/refresh')
      .send({ refreshToken: user.refreshToken })
      .expect(401);
    await request(app.getHttpServer())
      .post('/api/v1/auth/refresh')
      .send({ refreshToken: second.body.refreshToken })
      .expect(401);

    // Old password fails, new password works.
    await request(app.getHttpServer())
      .post('/api/v1/auth/login')
      .send({ email: user.email, password: user.password })
      .expect(401);
    const login = await request(app.getHttpServer())
      .post('/api/v1/auth/login')
      .send({ email: user.email, password: 'new-password-123' })
      .expect(200);
    await request(app.getHttpServer())
      .post('/api/v1/auth/refresh')
      .send({ refreshToken: login.body.refreshToken })
      .expect(200);

    // The code is single use.
    await reset(user.email, code, 'another-password-456').expect(400);
    const rows = await prisma.passwordResetCode.findMany({ where: { userId: user.id } });
    expect(rows).toHaveLength(1);
    expect(rows[0].usedAt).not.toBeNull();
  });

  it('rejects reused, unknown and expired codes with the same error', async () => {
    const user = await register(app);
    await forgot(user.email).expect(202);
    const code = codesFor(user.email)[0];

    const wrong = await reset(user.email, code === '000000' ? '111111' : '000000', 'new-password-123').expect(400);
    expect(wrong.body.error.code).toBe('INVALID_RESET_CODE');
    expect(wrong.body.error.field).toBe('code');
    expect(wrong.body.error.message).toBe('That reset code is not valid. Request a new code.');

    const expiredCode = codesFor(user.email)[0];
    await app
      .get(PrismaService)
      .passwordResetCode.updateMany({
        where: { userId: user.id },
        data: { expiresAt: new Date(Date.now() - 1000) },
      });
    await reset(user.email, expiredCode, 'new-password-123').expect(400);

    await forgot(user.email).expect(202);
    const fresh = lastCodeFor(user.email);
    await reset(user.email, fresh, 'new-password-123').expect(200);
    await reset(user.email, fresh, 'new-password-456').expect(400);

    // Unknown account gets the same error.
    const unknown = await reset('nobody@example.com', '123456', 'new-password-123').expect(400);
    expect(unknown.body.error.code).toBe('INVALID_RESET_CODE');
    expect(unknown.body.error.message).toBe(wrong.body.error.message);
  });

  it('invalidates an earlier code when a new one is requested', async () => {
    const user = await register(app);
    await forgot(user.email).expect(202);
    const first = codesFor(user.email)[0];
    await forgot(user.email).expect(202);
    const second = lastCodeFor(user.email);

    const prisma = app.get(PrismaService);
    const rows = await prisma.passwordResetCode.findMany({ where: { userId: user.id } });
    expect(rows).toHaveLength(1);

    // The newest code works. (Skip when the random codes happen to be equal.)
    if (first !== second) {
      await reset(user.email, first, 'new-password-123').expect(400);
    }
    await reset(user.email, second, 'new-password-123').expect(200);
  });

  it('kills the code after 5 wrong attempts', async () => {
    const user = await register(app);
    await forgot(user.email).expect(202);
    const code = codesFor(user.email)[0];
    const wrongCode = code === '000000' ? '111111' : '000000';

    for (let i = 0; i < 5; i += 1) {
      await reset(user.email, wrongCode, 'new-password-123').expect(400);
    }
    const prisma = app.get(PrismaService);
    const row = await prisma.passwordResetCode.findFirst({ where: { userId: user.id } });
    expect(row?.attempts).toBe(5);

    // Even the correct code is refused now.
    await reset(user.email, code, 'new-password-123').expect(400);

    // A new request gives a usable code again.
    app.get(RateLimitService).reset();
    await forgot(user.email).expect(202);
    const fresh = lastCodeFor(user.email);
    await reset(user.email, fresh, 'new-password-123').expect(200);
  });

  it('validates input with the uniform error shape', async () => {
    const user = await register(app);
    const weak = await reset(user.email, '123456', 'short').expect(400);
    expect(weak.body.error.code).toBe('VALIDATION_ERROR');
    expect(weak.body.error.field).toBe('newPassword');

    const badCode = await reset(user.email, 'abc', 'new-password-123').expect(400);
    expect(badCode.body.error.code).toBe('VALIDATION_ERROR');
    expect(badCode.body.error.field).toBe('code');

    const badEmail = await forgot('not-an-email').expect(400);
    expect(badEmail.body.error.code).toBe('VALIDATION_ERROR');
    expect(badEmail.body.error.field).toBe('email');
  });

  it('rate limits forgot requests per email with 3 per 15 minutes', async () => {
    const user = await register(app);
    await forgot(user.email).expect(202);
    await forgot(user.email).expect(202);
    await forgot(user.email).expect(202);
    const limited = await forgot(user.email).expect(429);
    expect(limited.body.error.code).toBe('RATE_LIMITED');
    expect(Number(limited.headers['retry-after'])).toBeGreaterThan(0);

    // A different email (even unknown) still has its own bucket.
    await forgot('nobody@example.com').expect(202);
    await forgot('other@example.com').expect(202);
    await forgot('third@example.com').expect(202);
    await forgot('third@example.com').expect(202);
    await forgot('third@example.com').expect(202);
    await forgot('third@example.com').expect(429);
  });

  it('rate limits reset attempts per email', async () => {
    const user = await register(app);
    await forgot(user.email).expect(202);
    const code = codesFor(user.email)[0];
    const wrongCode = code === '000000' ? '111111' : '000000';

    let limitedStatus = 0;
    for (let i = 0; i < 11; i += 1) {
      const res = await reset(user.email, wrongCode, 'new-password-123');
      if (res.status === 429) {
        expect(res.body.error.code).toBe('RATE_LIMITED');
        limitedStatus = 429;
        break;
      }
      expect(res.status).toBe(400);
    }
    expect(limitedStatus).toBe(429);
  });
});
