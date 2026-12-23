import { INestApplication } from '@nestjs/common';
import request from 'supertest';
import { createTestApp } from '../src/test-app';
import { auth, cleanDb, register, resetEnv } from './helpers';

resetEnv();

describe('Auth and sessions', () => {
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

  it('registers, logs in, and reads /me', async () => {
    const res = await request(app.getHttpServer())
      .post('/api/v1/auth/register')
      .send({
        email: 'Alice@Example.com',
        username: 'Alice_1',
        password: 'password123',
        displayName: 'Alice A',
      })
      .expect(201);
    expect(res.body.user.email).toBe('alice@example.com');
    expect(res.body.user.username).toBe('alice_1');
    expect(res.body.user.avatarInitials).toBe('AA');
    expect(res.body.accessToken).toBeTruthy();
    expect(res.body.refreshToken).toBeTruthy();
    expect(res.body.user.passwordHash).toBeUndefined();

    const login = await request(app.getHttpServer())
      .post('/api/v1/auth/login')
      .send({ email: 'alice@example.com', password: 'password123' })
      .expect(200);
    expect(login.body.accessToken).toBeTruthy();

    const me = await request(app.getHttpServer())
      .get('/api/v1/me')
      .set(auth({
        id: res.body.user.id,
        username: 'alice_1',
        email: 'alice@example.com',
        password: 'password123',
        accessToken: res.body.accessToken,
        refreshToken: res.body.refreshToken,
      }))
      .expect(200);
    expect(me.body.user.email).toBe('alice@example.com');
    expect(me.body.privacy).toEqual({ discoverable: true, showBio: false, allowRequests: true });
  });

  it('rejects a wrong password with the same error for unknown email', async () => {
    const user = await register(app);
    const wrong = await request(app.getHttpServer())
      .post('/api/v1/auth/login')
      .send({ email: user.email, password: 'wrong-password' })
      .expect(401);
    expect(wrong.body.error.code).toBe('UNAUTHENTICATED');
    const unknown = await request(app.getHttpServer())
      .post('/api/v1/auth/login')
      .send({ email: 'nobody@example.com', password: 'wrong-password' })
      .expect(401);
    expect(unknown.body.error.code).toBe('UNAUTHENTICATED');
    expect(unknown.body.error.message).toBe(wrong.body.error.message);
  });

  it('rejects duplicate email and duplicate username', async () => {
    const user = await register(app);
    const dupEmail = await request(app.getHttpServer())
      .post('/api/v1/auth/register')
      .send({
        email: user.email,
        username: 'other_name',
        password: 'password123',
        displayName: 'Other',
      })
      .expect(409);
    expect(dupEmail.body.error.code).toBe('EMAIL_TAKEN');
    expect(dupEmail.body.error.field).toBe('email');

    const dupUsername = await request(app.getHttpServer())
      .post('/api/v1/auth/register')
      .send({
        email: 'other@example.com',
        username: user.username,
        password: 'password123',
        displayName: 'Other',
      })
      .expect(409);
    expect(dupUsername.body.error.code).toBe('USERNAME_TAKEN');
    expect(dupUsername.body.error.field).toBe('username');
  });

  it('validates input with the uniform error shape', async () => {
    const res = await request(app.getHttpServer())
      .post('/api/v1/auth/register')
      .send({ email: 'bad', username: 'A', password: 'short', displayName: '' })
      .expect(400);
    expect(res.body.error.code).toBe('VALIDATION_ERROR');
    expect(typeof res.body.error.message).toBe('string');
    expect(res.body.error.field).toBeTruthy();
  });

  it('requires a valid access token and returns TOKEN_EXPIRED for an expired token', async () => {
    const noToken = await request(app.getHttpServer()).get('/api/v1/me').expect(401);
    expect(noToken.body.error.code).toBe('UNAUTHENTICATED');

    const badToken = await request(app.getHttpServer())
      .get('/api/v1/me')
      .set('Authorization', 'Bearer not-a-jwt')
      .expect(401);
    expect(badToken.body.error.code).toBe('UNAUTHENTICATED');

    const jwt = require('jsonwebtoken');
    const expired = jwt.sign({}, process.env.JWT_SECRET, {
      subject: '00000000-0000-0000-0000-000000000000',
      expiresIn: -10,
    });
    const res = await request(app.getHttpServer())
      .get('/api/v1/me')
      .set('Authorization', `Bearer ${expired}`)
      .expect(401);
    expect(res.body.error.code).toBe('TOKEN_EXPIRED');
  });

  it('rotates refresh tokens and rejects re-use of an old token', async () => {
    const user = await register(app);
    const first = await request(app.getHttpServer())
      .post('/api/v1/auth/refresh')
      .send({ refreshToken: user.refreshToken })
      .expect(200);
    expect(first.body.refreshToken).not.toBe(user.refreshToken);
    expect(first.body.accessToken).toBeTruthy();

    const replay = await request(app.getHttpServer())
      .post('/api/v1/auth/refresh')
      .send({ refreshToken: user.refreshToken })
      .expect(401);
    expect(replay.body.error.code).toBe('UNAUTHENTICATED');

    // Re-use revokes all sessions, including the newly issued token.
    await request(app.getHttpServer())
      .post('/api/v1/auth/refresh')
      .send({ refreshToken: first.body.refreshToken })
      .expect(401);
  });

  it('rejects unknown and revoked refresh tokens', async () => {
    const unknown = await request(app.getHttpServer())
      .post('/api/v1/auth/refresh')
      .send({ refreshToken: 'this-token-does-not-exist-anywhere' })
      .expect(401);
    expect(unknown.body.error.code).toBe('UNAUTHENTICATED');

    const user = await register(app);
    await request(app.getHttpServer())
      .post('/api/v1/auth/logout')
      .send({ refreshToken: user.refreshToken })
      .expect(204);
    await request(app.getHttpServer())
      .post('/api/v1/auth/refresh')
      .send({ refreshToken: user.refreshToken })
      .expect(401);
    // Logout is safe to retry.
    await request(app.getHttpServer())
      .post('/api/v1/auth/logout')
      .send({ refreshToken: user.refreshToken })
      .expect(204);
  });

  it('logout-all revokes every session of the user only', async () => {
    const user = await register(app);
    const second = await request(app.getHttpServer())
      .post('/api/v1/auth/login')
      .send({ email: user.email, password: user.password })
      .expect(200);
    const other = await register(app);
    await request(app.getHttpServer())
      .post('/api/v1/auth/logout-all')
      .set(auth(user))
      .expect(204);
    await request(app.getHttpServer())
      .post('/api/v1/auth/refresh')
      .send({ refreshToken: user.refreshToken })
      .expect(401);
    await request(app.getHttpServer())
      .post('/api/v1/auth/refresh')
      .send({ refreshToken: second.body.refreshToken })
      .expect(401);
    await request(app.getHttpServer())
      .post('/api/v1/auth/refresh')
      .send({ refreshToken: other.refreshToken })
      .expect(200);
  });

  it('rate limits login attempts with 429 and Retry-After', async () => {
    const user = await register(app);
    app.get(require('../src/common/rate-limit.service').RateLimitService).reset();
    let limited: request.Response | null = null;
    for (let i = 0; i < 11; i += 1) {
      const res = await request(app.getHttpServer())
        .post('/api/v1/auth/login')
        .send({ email: user.email, password: 'wrong-password' });
      if (res.status === 429) {
        limited = res;
        break;
      }
    }
    expect(limited).not.toBeNull();
    expect(limited!.body.error.code).toBe('RATE_LIMITED');
    expect(Number(limited!.headers['retry-after'])).toBeGreaterThan(0);
  });
});
