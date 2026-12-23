import { INestApplication } from '@nestjs/common';
import request from 'supertest';
import { createTestApp } from '../src/test-app';
import { auth, cleanDb, register, resetEnv } from './helpers';

resetEnv();

describe('Friend requests and blocking rules', () => {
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

  it('runs the full request lifecycle: send, list, accept, list friends, remove', async () => {
    const alice = await register(app, { username: 'alice_life' });
    const bob = await register(app, { username: 'bob_life' });

    const sent = await request(app.getHttpServer())
      .post('/api/v1/friends/requests')
      .set(auth(alice))
      .send({ username: 'BOB_LIFE' })
      .expect(201);
    expect(sent.body.user.username).toBe('bob_life');

    const bobRequests = await request(app.getHttpServer())
      .get('/api/v1/friends/requests')
      .set(auth(bob))
      .expect(200);
    expect(bobRequests.body.incoming.length).toBe(1);
    expect(bobRequests.body.incoming[0].user.username).toBe('alice_life');
    expect(bobRequests.body.outgoing).toEqual([]);

    const aliceRequests = await request(app.getHttpServer())
      .get('/api/v1/friends/requests')
      .set(auth(alice))
      .expect(200);
    expect(aliceRequests.body.outgoing.length).toBe(1);

    const accepted = await request(app.getHttpServer())
      .post(`/api/v1/friends/requests/${sent.body.id}/accept`)
      .set(auth(bob))
      .expect(200);
    expect(accepted.body.username).toBe('alice_life');
    expect(accepted.body.friendsSince).toBeTruthy();

    const aliceFriends = await request(app.getHttpServer())
      .get('/api/v1/friends')
      .set(auth(alice))
      .expect(200);
    expect(aliceFriends.body.items.map((u: any) => u.username)).toEqual(['bob_life']);

    const afterAccept = await request(app.getHttpServer())
      .get('/api/v1/friends/requests')
      .set(auth(alice))
      .expect(200);
    expect(afterAccept.body.outgoing).toEqual([]);

    await request(app.getHttpServer())
      .delete(`/api/v1/friends/${bob.id}`)
      .set(auth(alice))
      .expect(204);
    const removed = await request(app.getHttpServer())
      .get('/api/v1/friends')
      .set(auth(alice))
      .expect(200);
    expect(removed.body.items).toEqual([]);
    // Removing again is safe.
    await request(app.getHttpServer())
      .delete(`/api/v1/friends/${bob.id}`)
      .set(auth(alice))
      .expect(204);
  });

  it('rejects self requests, duplicates, and friends sending again', async () => {
    const alice = await register(app, { username: 'alice_dup' });
    const bob = await register(app, { username: 'bob_dup' });

    const self = await request(app.getHttpServer())
      .post('/api/v1/friends/requests')
      .set(auth(alice))
      .send({ username: alice.username })
      .expect(400);
    expect(self.body.error.code).toBe('VALIDATION_ERROR');

    const missing = await request(app.getHttpServer())
      .post('/api/v1/friends/requests')
      .set(auth(alice))
      .send({})
      .expect(400);
    expect(missing.body.error.field).toBe('username');

    const sent = await request(app.getHttpServer())
      .post('/api/v1/friends/requests')
      .set(auth(alice))
      .send({ username: bob.username })
      .expect(201);

    const dupSame = await request(app.getHttpServer())
      .post('/api/v1/friends/requests')
      .set(auth(alice))
      .send({ username: bob.username })
      .expect(409);
    expect(dupSame.body.error.code).toBe('REQUEST_EXISTS');

    const dupReverse = await request(app.getHttpServer())
      .post('/api/v1/friends/requests')
      .set(auth(bob))
      .send({ userId: alice.id })
      .expect(409);
    expect(dupReverse.body.error.code).toBe('REQUEST_EXISTS');

    await request(app.getHttpServer())
      .post(`/api/v1/friends/requests/${sent.body.id}/accept`)
      .set(auth(bob))
      .expect(200);

    const already = await request(app.getHttpServer())
      .post('/api/v1/friends/requests')
      .set(auth(alice))
      .send({ username: bob.username })
      .expect(409);
    expect(already.body.error.code).toBe('ALREADY_FRIENDS');
  });

  it('only the recipient can accept or reject, and only the sender can cancel', async () => {
    const alice = await register(app, { username: 'alice_auth' });
    const bob = await register(app, { username: 'bob_auth' });
    const carol = await register(app, { username: 'carol_auth' });

    const sent = await request(app.getHttpServer())
      .post('/api/v1/friends/requests')
      .set(auth(alice))
      .send({ username: bob.username })
      .expect(201);

    // Sender cannot accept own request.
    await request(app.getHttpServer())
      .post(`/api/v1/friends/requests/${sent.body.id}/accept`)
      .set(auth(alice))
      .expect(403);
    // Third user cannot accept.
    await request(app.getHttpServer())
      .post(`/api/v1/friends/requests/${sent.body.id}/accept`)
      .set(auth(carol))
      .expect(403);
    // Recipient cannot cancel.
    await request(app.getHttpServer())
      .delete(`/api/v1/friends/requests/${sent.body.id}`)
      .set(auth(bob))
      .expect(403);
    // Third user cannot reject.
    await request(app.getHttpServer())
      .post(`/api/v1/friends/requests/${sent.body.id}/reject`)
      .set(auth(carol))
      .expect(403);
    // Unknown request.
    await request(app.getHttpServer())
      .post('/api/v1/friends/requests/00000000-0000-0000-0000-000000000000/accept')
      .set(auth(bob))
      .expect(404);

    // Sender cancels, cancel is safe to retry.
    await request(app.getHttpServer())
      .delete(`/api/v1/friends/requests/${sent.body.id}`)
      .set(auth(alice))
      .expect(204);
    await request(app.getHttpServer())
      .delete(`/api/v1/friends/requests/${sent.body.id}`)
      .set(auth(alice))
      .expect(204);
    // Accept after cancel fails.
    await request(app.getHttpServer())
      .post(`/api/v1/friends/requests/${sent.body.id}/accept`)
      .set(auth(bob))
      .expect(409);

    // New request, then reject. Reject is safe to retry.
    const sent2 = await request(app.getHttpServer())
      .post('/api/v1/friends/requests')
      .set(auth(alice))
      .send({ username: bob.username })
      .expect(201);
    const rejected = await request(app.getHttpServer())
      .post(`/api/v1/friends/requests/${sent2.body.id}/reject`)
      .set(auth(bob))
      .expect(200);
    expect(rejected.body.status).toBe('REJECTED');
    await request(app.getHttpServer())
      .post(`/api/v1/friends/requests/${sent2.body.id}/reject`)
      .set(auth(bob))
      .expect(200);
    // A rejected pair may send a new request later.
    await request(app.getHttpServer())
      .post('/api/v1/friends/requests')
      .set(auth(alice))
      .send({ username: bob.username })
      .expect(201);
  });

  it('respects allowRequests=false and block in both directions', async () => {
    const alice = await register(app, { username: 'alice_priv' });
    const bob = await register(app, { username: 'bob_priv' });

    await request(app.getHttpServer())
      .patch('/api/v1/me/privacy')
      .set(auth(bob))
      .send({ allowRequests: false })
      .expect(200);

    const disabled = await request(app.getHttpServer())
      .post('/api/v1/friends/requests')
      .set(auth(alice))
      .send({ username: bob.username })
      .expect(403);
    expect(disabled.body.error.code).toBe('REQUESTS_DISABLED');

    await request(app.getHttpServer())
      .patch('/api/v1/me/privacy')
      .set(auth(bob))
      .send({ allowRequests: true })
      .expect(200);

    // Bob blocks Alice: Alice cannot request Bob, Bob cannot request Alice.
    await request(app.getHttpServer())
      .post('/api/v1/blocks')
      .set(auth(bob))
      .send({ userId: alice.id })
      .expect(201);
    const aliceToBob = await request(app.getHttpServer())
      .post('/api/v1/friends/requests')
      .set(auth(alice))
      .send({ username: bob.username })
      .expect(403);
    expect(aliceToBob.body.error.code).toBe('BLOCKED');
    const bobToAlice = await request(app.getHttpServer())
      .post('/api/v1/friends/requests')
      .set(auth(bob))
      .send({ username: alice.username })
      .expect(403);
    expect(bobToAlice.body.error.code).toBe('BLOCKED');
  });

  it('block removes the pending request so it cannot be accepted', async () => {
    const alice = await register(app, { username: 'alice_blk' });
    const bob = await register(app, { username: 'bob_blk' });
    const sent = await request(app.getHttpServer())
      .post('/api/v1/friends/requests')
      .set(auth(alice))
      .send({ username: bob.username })
      .expect(201);
    await request(app.getHttpServer())
      .post('/api/v1/blocks')
      .set(auth(alice))
      .send({ userId: bob.id })
      .expect(201);
    // Blocking removes the pending request, so accept fails as not found.
    await request(app.getHttpServer())
      .post(`/api/v1/friends/requests/${sent.body.id}/accept`)
      .set(auth(bob))
      .expect(404);
  });

  it('requires authentication for friend endpoints', async () => {
    await request(app.getHttpServer()).get('/api/v1/friends').expect(401);
    await request(app.getHttpServer()).get('/api/v1/friends/requests').expect(401);
    await request(app.getHttpServer())
      .post('/api/v1/friends/requests')
      .send({ username: 'someone' })
      .expect(401);
    await request(app.getHttpServer()).get('/api/v1/users/search?q=ab').expect(401);
  });

  it('rate limits friend requests and reports with 429', async () => {
    const alice = await register(app, { username: 'alice_rl' });
    const bob = await register(app, { username: 'bob_rl' });
    process.env.RATE_LIMIT_SOCIAL_PER_MINUTE = '3';
    try {
      app.get(require('../src/common/rate-limit.service').RateLimitService).reset();
      let limited = false;
      for (let i = 0; i < 6; i += 1) {
        const res = await request(app.getHttpServer())
          .post('/api/v1/friends/requests')
          .set(auth(alice))
          .send({ username: bob.username });
        if (res.status === 429) {
          expect(res.body.error.code).toBe('RATE_LIMITED');
          expect(Number(res.headers['retry-after'])).toBeGreaterThan(0);
          limited = true;
          break;
        }
      }
      expect(limited).toBe(true);
    } finally {
      delete process.env.RATE_LIMIT_SOCIAL_PER_MINUTE;
    }
  });
});
