import { INestApplication } from '@nestjs/common';
import request from 'supertest';
import { createTestApp } from '../src/test-app';
import { RateLimitService } from '../src/common/rate-limit.service';
import { cleanDb, register, resetEnv } from './helpers';

resetEnv();

function expectSecurityHeaders(res: request.Response) {
  expect(res.headers['x-content-type-options']).toBe('nosniff');
  expect(res.headers['x-frame-options']).toBe('DENY');
  expect(res.headers['referrer-policy']).toBe('no-referrer');
  expect(res.headers['x-powered-by']).toBeUndefined();
}

describe('Backend hardening', () => {
  let app: INestApplication;

  beforeAll(async () => {
    app = await createTestApp();
  });

  beforeEach(async () => {
    await cleanDb(app);
    app.get(RateLimitService).reset();
  });

  afterAll(async () => {
    await app.close();
  });

  it('sets security headers on API, auth, error and unknown routes', async () => {
    const unauth = await request(app.getHttpServer()).get('/api/v1/me').expect(401);
    expectSecurityHeaders(unauth);

    const validation = await request(app.getHttpServer())
      .post('/api/v1/auth/register')
      .send({ email: 'bad', username: 'A', password: 'short', displayName: '' })
      .expect(400);
    expectSecurityHeaders(validation);

    const forgot = await request(app.getHttpServer())
      .post('/api/v1/auth/password/forgot')
      .send({ email: 'nobody@example.com' })
      .expect(202);
    expectSecurityHeaders(forgot);

    const unknownApi = await request(app.getHttpServer()).get('/api/v1/not-a-route').expect(404);
    expectSecurityHeaders(unknownApi);

    const root = await request(app.getHttpServer()).get('/').expect(404);
    expectSecurityHeaders(root);
  });

  it('sets security headers on a successful authenticated response', async () => {
    const user = await register(app);
    app.get(RateLimitService).reset();
    const res = await request(app.getHttpServer())
      .get('/api/v1/me')
      .set('Authorization', `Bearer ${user.accessToken}`)
      .expect(200);
    expectSecurityHeaders(res);
    expect(res.body.user.email).toBe(user.email);
  });

  it('keeps the 11 MB JSON body cap', async () => {
    const huge = JSON.stringify({ email: 'x'.repeat(11 * 1024 * 1024 + 1024) });
    const res = await request(app.getHttpServer())
      .post('/api/v1/auth/login')
      .set('Content-Type', 'application/json')
      .send(huge)
      .expect(413);
    expect(res.body.error.code).toBe('BACKUP_TOO_LARGE');
    expectSecurityHeaders(res);
  });

  it('rate limits by the forwarded client IP behind one proxy hop', async () => {
    const user = await register(app);
    app.get(RateLimitService).reset();
    for (let i = 0; i < 10; i += 1) {
      await request(app.getHttpServer())
        .post('/api/v1/auth/login')
        .set('X-Forwarded-For', '203.0.113.10')
        .send({ email: user.email, password: 'wrong-password' })
        .expect(401);
    }
    const blocked = await request(app.getHttpServer())
      .post('/api/v1/auth/login')
      .set('X-Forwarded-For', '203.0.113.10')
      .send({ email: user.email, password: 'wrong-password' })
      .expect(429);
    expect(blocked.body.error.code).toBe('RATE_LIMITED');

    const otherIp = await request(app.getHttpServer())
      .post('/api/v1/auth/login')
      .set('X-Forwarded-For', '203.0.113.20')
      .send({ email: user.email, password: 'wrong-password' })
      .expect(401);
    expect(otherIp.body.error.code).toBe('UNAUTHENTICATED');
  });
});
