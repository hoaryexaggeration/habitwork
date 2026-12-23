import { INestApplication } from '@nestjs/common';
import request from 'supertest';
import { createTestApp } from '../src/test-app';
import { auth, cleanDb, register, resetEnv } from './helpers';

resetEnv();

describe('Profiles, privacy, blocks, reports and account delete', () => {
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

  it('updates own profile and privacy, and requires auth for all profile calls', async () => {
    const alice = await register(app, { username: 'alice_one', displayName: 'Alice One' });
    const bob = await register(app, { username: 'bob_one', displayName: 'Bob One' });

    await request(app.getHttpServer()).get('/api/v1/me').expect(401);
    await request(app.getHttpServer()).patch('/api/v1/me').send({ displayName: 'X' }).expect(401);
    await request(app.getHttpServer()).patch('/api/v1/me/privacy').send({}).expect(401);

    const updated = await request(app.getHttpServer())
      .patch('/api/v1/me')
      .set(auth(alice))
      .send({ displayName: 'Alice Updated', bio: 'Hello there', avatarInitials: 'AU' })
      .expect(200);
    expect(updated.body.user.displayName).toBe('Alice Updated');
    expect(updated.body.user.bio).toBe('Hello there');
    expect(updated.body.user.avatarInitials).toBe('AU');

    const privacy = await request(app.getHttpServer())
      .patch('/api/v1/me/privacy')
      .set(auth(alice))
      .send({ showBio: true, discoverable: false })
      .expect(200);
    expect(privacy.body.privacy).toEqual({
      discoverable: false,
      showBio: true,
      allowRequests: true,
    });

    // Alice changed nothing about Bob.
    const bobMe = await request(app.getHttpServer()).get('/api/v1/me').set(auth(bob)).expect(200);
    expect(bobMe.body.user.displayName).toBe('Bob One');
    expect(bobMe.body.privacy.discoverable).toBe(true);
  });

  it('rejects taking another user username and invalid input', async () => {
    const alice = await register(app, { username: 'alice_two' });
    const bob = await register(app, { username: 'bob_two' });
    const res = await request(app.getHttpServer())
      .patch('/api/v1/me')
      .set(auth(bob))
      .send({ username: alice.username })
      .expect(409);
    expect(res.body.error.code).toBe('USERNAME_TAKEN');
    const bad = await request(app.getHttpServer())
      .patch('/api/v1/me')
      .set(auth(bob))
      .send({ username: 'Bad Name!' })
      .expect(400);
    expect(bad.body.error.code).toBe('VALIDATION_ERROR');
  });

  it('search hides self, short queries, hidden users, bio when showBio is off, and blocked users', async () => {
    const seeker = await register(app, { username: 'seeker_1' });
    const target = await register(app, { username: 'target_1', displayName: 'Target One' });
    const hidden = await register(app, { username: 'target_hidden' });

    await request(app.getHttpServer())
      .patch('/api/v1/me')
      .set(auth(target))
      .send({ bio: 'Private bio' })
      .expect(200);
    await request(app.getHttpServer())
      .patch('/api/v1/me/privacy')
      .set(auth(hidden))
      .send({ discoverable: false })
      .expect(200);

    const short = await request(app.getHttpServer())
      .get('/api/v1/users/search?q=t')
      .set(auth(seeker))
      .expect(200);
    expect(short.body.items).toEqual([]);

    const found = await request(app.getHttpServer())
      .get('/api/v1/users/search?q=target')
      .set(auth(seeker))
      .expect(200);
    const names = found.body.items.map((u: any) => u.username);
    expect(names).toContain('target_1');
    expect(names).not.toContain('target_hidden');
    expect(names).not.toContain('seeker_1');
    expect(found.body.items[0].bio).toBeNull();
    expect(found.body.items[0].email).toBeUndefined();

    await request(app.getHttpServer())
      .patch('/api/v1/me/privacy')
      .set(auth(target))
      .send({ showBio: true })
      .expect(200);
    const found2 = await request(app.getHttpServer())
      .get('/api/v1/users/search?q=target')
      .set(auth(seeker))
      .expect(200);
    expect(found2.body.items[0].bio).toBe('Private bio');

    // Block hides target from seeker and seeker from target.
    await request(app.getHttpServer())
      .post('/api/v1/blocks')
      .set(auth(seeker))
      .send({ userId: target.id })
      .expect(201);
    const afterBlock = await request(app.getHttpServer())
      .get('/api/v1/users/search?q=target')
      .set(auth(seeker))
      .expect(200);
    expect(afterBlock.body.items.map((u: any) => u.username)).not.toContain('target_1');

    await request(app.getHttpServer())
      .patch('/api/v1/me/privacy')
      .set(auth(seeker))
      .send({ discoverable: true })
      .expect(200);
    const reverse = await request(app.getHttpServer())
      .get('/api/v1/users/search?q=seeker')
      .set(auth(target))
      .expect(200);
    expect(reverse.body.items.map((u: any) => u.username)).not.toContain('seeker_1');

    await request(app.getHttpServer())
      .get('/api/v1/users/target_1')
      .set(auth(seeker))
      .expect(404);
    await request(app.getHttpServer())
      .get('/api/v1/users/target_hidden')
      .set(auth(seeker))
      .expect(404);
  });

  it('blocks remove pending requests and friendships and can be undone', async () => {
    const alice = await register(app, { username: 'alice_block' });
    const bob = await register(app, { username: 'bob_block' });

    const sent = await request(app.getHttpServer())
      .post('/api/v1/friends/requests')
      .set(auth(alice))
      .send({ username: bob.username })
      .expect(201);
    const block = await request(app.getHttpServer())
      .post('/api/v1/blocks')
      .set(auth(bob))
      .send({ userId: alice.id })
      .expect(201);
    expect(block.body.userId).toBe(alice.id);
    // Block is idempotent.
    await request(app.getHttpServer())
      .post('/api/v1/blocks')
      .set(auth(bob))
      .send({ userId: alice.id })
      .expect(201);

    const requests = await request(app.getHttpServer())
      .get('/api/v1/friends/requests')
      .set(auth(alice))
      .expect(200);
    expect(requests.body.outgoing).toEqual([]);
    expect(sent.body.id).toBeTruthy();

    const list = await request(app.getHttpServer()).get('/api/v1/blocks').set(auth(bob)).expect(200);
    expect(list.body.items.map((u: any) => u.id)).toContain(alice.id);

    await request(app.getHttpServer())
      .post('/api/v1/friends/requests')
      .set(auth(alice))
      .send({ username: bob.username })
      .expect(403);

    await request(app.getHttpServer())
      .delete(`/api/v1/blocks/${alice.id}`)
      .set(auth(bob))
      .expect(204);
    // Unblock is safe to retry.
    await request(app.getHttpServer())
      .delete(`/api/v1/blocks/${alice.id}`)
      .set(auth(bob))
      .expect(204);
    await request(app.getHttpServer())
      .post('/api/v1/friends/requests')
      .set(auth(alice))
      .send({ username: bob.username })
      .expect(201);
  });

  it('block removes an active friendship', async () => {
    const alice = await register(app, { username: 'alice_f' });
    const bob = await register(app, { username: 'bob_f' });
    const req = await request(app.getHttpServer())
      .post('/api/v1/friends/requests')
      .set(auth(alice))
      .send({ username: bob.username })
      .expect(201);
    await request(app.getHttpServer())
      .post(`/api/v1/friends/requests/${req.body.id}/accept`)
      .set(auth(bob))
      .expect(200);
    await request(app.getHttpServer())
      .post('/api/v1/blocks')
      .set(auth(alice))
      .send({ userId: bob.id })
      .expect(201);
    const aliceFriends = await request(app.getHttpServer())
      .get('/api/v1/friends')
      .set(auth(alice))
      .expect(200);
    expect(aliceFriends.body.items).toEqual([]);
    const bobFriends = await request(app.getHttpServer())
      .get('/api/v1/friends')
      .set(auth(bob))
      .expect(200);
    expect(bobFriends.body.items).toEqual([]);
  });

  it('deletes an account: sessions revoked, social rows gone, login fails, search hides user', async () => {
    const alice = await register(app, { username: 'alice_del' });
    const bob = await register(app, { username: 'bob_del' });
    const carol = await register(app, { username: 'carol_del' });

    const req = await request(app.getHttpServer())
      .post('/api/v1/friends/requests')
      .set(auth(alice))
      .send({ username: bob.username })
      .expect(201);
    await request(app.getHttpServer())
      .post(`/api/v1/friends/requests/${req.body.id}/accept`)
      .set(auth(bob))
      .expect(200);
    await request(app.getHttpServer())
      .post('/api/v1/friends/requests')
      .set(auth(alice))
      .send({ username: carol.username })
      .expect(201);
    await request(app.getHttpServer())
      .post('/api/v1/blocks')
      .set(auth(alice))
      .send({ userId: carol.id })
      .expect(201);
    await request(app.getHttpServer())
      .post('/api/v1/reports')
      .set(auth(alice))
      .send({ userId: bob.id, reason: 'SPAM', note: 'test report' })
      .expect(201);

    const wrongConfirm = await request(app.getHttpServer())
      .delete('/api/v1/me')
      .set(auth(alice))
      .send({ password: alice.password, confirm: 'delete' })
      .expect(400);
    expect(wrongConfirm.body.error.field).toBe('confirm');

    const wrongPassword = await request(app.getHttpServer())
      .delete('/api/v1/me')
      .set(auth(alice))
      .send({ password: 'wrong-password', confirm: 'DELETE' })
      .expect(401);
    expect(wrongPassword.body.error.code).toBe('UNAUTHENTICATED');

    await request(app.getHttpServer())
      .delete('/api/v1/me')
      .set(auth(alice))
      .send({ password: alice.password, confirm: 'DELETE' })
      .expect(204);

    // Access token no longer works.
    await request(app.getHttpServer()).get('/api/v1/me').set(auth(alice)).expect(401);
    // Refresh token no longer works.
    await request(app.getHttpServer())
      .post('/api/v1/auth/refresh')
      .send({ refreshToken: alice.refreshToken })
      .expect(401);
    // Login fails with the same error.
    await request(app.getHttpServer())
      .post('/api/v1/auth/login')
      .send({ email: alice.email, password: alice.password })
      .expect(401);

    const search = await request(app.getHttpServer())
      .get('/api/v1/users/search?q=alice_del')
      .set(auth(bob))
      .expect(200);
    expect(search.body.items).toEqual([]);

    const bobFriends = await request(app.getHttpServer())
      .get('/api/v1/friends')
      .set(auth(bob))
      .expect(200);
    expect(bobFriends.body.items).toEqual([]);
    const bobRequests = await request(app.getHttpServer())
      .get('/api/v1/friends/requests')
      .set(auth(bob))
      .expect(200);
    expect(bobRequests.body.incoming).toEqual([]);
    const carolBlocks = await request(app.getHttpServer())
      .get('/api/v1/blocks')
      .set(auth(carol))
      .expect(200);
    expect(carolBlocks.body.items).toEqual([]);

    // Report kept for server records (via direct check).
    const prisma = app.get(require('../src/prisma/prisma.service').PrismaService);
    const reports = await prisma.report.findMany();
    expect(reports.length).toBe(1);
  });

  it('reports users and rejects self-blocks and self-reports', async () => {
    const alice = await register(app, { username: 'alice_rep' });
    const bob = await register(app, { username: 'bob_rep' });
    await request(app.getHttpServer())
      .post('/api/v1/blocks')
      .set(auth(alice))
      .send({ userId: alice.id })
      .expect(400);
    await request(app.getHttpServer())
      .post('/api/v1/reports')
      .set(auth(alice))
      .send({ userId: alice.id, reason: 'OTHER' })
      .expect(400);
    const report = await request(app.getHttpServer())
      .post('/api/v1/reports')
      .set(auth(alice))
      .send({ userId: bob.id, reason: 'HARASSMENT' })
      .expect(201);
    expect(report.body.status).toBe('OPEN');
    expect(report.body.id).toBeTruthy();
    const badReason = await request(app.getHttpServer())
      .post('/api/v1/reports')
      .set(auth(alice))
      .send({ userId: bob.id, reason: 'NOT_A_REASON' })
      .expect(400);
    expect(badReason.body.error.code).toBe('VALIDATION_ERROR');
  });

  it('returns a relation for a visible profile', async () => {
    const alice = await register(app, { username: 'alice_rel' });
    const bob = await register(app, { username: 'bob_rel' });
    const before = await request(app.getHttpServer())
      .get('/api/v1/users/bob_rel')
      .set(auth(alice))
      .expect(200);
    expect(before.body.relation).toBe('NONE');
    const req = await request(app.getHttpServer())
      .post('/api/v1/friends/requests')
      .set(auth(alice))
      .send({ username: bob.username })
      .expect(201);
    const sentView = await request(app.getHttpServer())
      .get('/api/v1/users/bob_rel')
      .set(auth(alice))
      .expect(200);
    expect(sentView.body.relation).toBe('REQUEST_SENT');
    const receivedView = await request(app.getHttpServer())
      .get('/api/v1/users/alice_rel')
      .set(auth(bob))
      .expect(200);
    expect(receivedView.body.relation).toBe('REQUEST_RECEIVED');
    await request(app.getHttpServer())
      .post(`/api/v1/friends/requests/${req.body.id}/accept`)
      .set(auth(bob))
      .expect(200);
    const friendView = await request(app.getHttpServer())
      .get('/api/v1/users/bob_rel')
      .set(auth(alice))
      .expect(200);
    expect(friendView.body.relation).toBe('FRIEND');
  });
});
