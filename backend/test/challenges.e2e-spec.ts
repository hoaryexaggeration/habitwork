import { INestApplication } from '@nestjs/common';
import request from 'supertest';
import { createTestApp } from '../src/test-app';
import { PrismaService } from '../src/prisma/prisma.service';
import { RateLimitService } from '../src/common/rate-limit.service';
import { auth, cleanDb, register, TestUser, resetEnv } from './helpers';
import { addDays, groupStreak, personalStreak, utcDay } from '../src/challenges/challenge-rules';

resetEnv();

async function befriend(app: INestApplication, from: TestUser, to: TestUser) {
  const sent = await request(app.getHttpServer())
    .post('/api/v1/friends/requests')
    .set(auth(from))
    .send({ username: to.username })
    .expect(201);
  await request(app.getHttpServer())
    .post(`/api/v1/friends/requests/${sent.body.id}/accept`)
    .set(auth(to))
    .expect(200);
}

async function createChallenge(
  app: INestApplication,
  user: TestUser,
  overrides: Partial<{
    title: string;
    description: string;
    durationDays: number;
    visibility: 'PUBLIC' | 'PRIVATE';
  }> = {},
) {
  const res = await request(app.getHttpServer())
    .post('/api/v1/challenges')
    .set(auth(user))
    .send({
      title: overrides.title ?? '7-day walk',
      description: overrides.description ?? 'Walk each day.',
      durationDays: overrides.durationDays ?? 7,
      visibility: overrides.visibility ?? 'PUBLIC',
    })
    .expect(201);
  return res.body;
}

describe('Challenges, streaks, feed and nudges', () => {
  let app: INestApplication;
  let prisma: PrismaService;

  beforeAll(async () => {
    app = await createTestApp();
    prisma = app.get(PrismaService);
  });

  beforeEach(async () => {
    await cleanDb(app);
  });

  afterAll(async () => {
    await app.close();
  });

  it('runs a public challenge lifecycle with joins, check-ins and streaks', async () => {
    const alice = await register(app, { username: 'chal_alice' });
    const bob = await register(app, { username: 'chal_bob' });
    const carol = await register(app, { username: 'chal_carol' });

    const created = await createChallenge(app, alice);
    expect(created.memberCount).toBe(1);
    expect(created.isCreator).toBe(true);
    expect(created.groupStreak).toBe(0);
    expect(created.startDay).toBe(utcDay());

    const discover = await request(app.getHttpServer())
      .get('/api/v1/challenges/discover?q=walk')
      .set(auth(bob))
      .expect(200);
    expect(discover.body.items.map((c: any) => c.id)).toContain(created.id);

    const joined = await request(app.getHttpServer())
      .post(`/api/v1/challenges/${created.id}/join`)
      .set(auth(bob))
      .expect(200);
    expect(joined.body.memberCount).toBe(2);
    expect(joined.body.myMembership).toBe('ACTIVE');
    expect(joined.body.members.length).toBe(2);
    expect(joined.body.members.find((m: any) => m.userId === bob.id).personalStreak).toBe(0);

    await request(app.getHttpServer())
      .post(`/api/v1/challenges/${created.id}/join`)
      .set(auth(bob))
      .expect(409);

    const mine = await request(app.getHttpServer())
      .get('/api/v1/challenges/mine')
      .set(auth(bob))
      .expect(200);
    expect(mine.body.items.length).toBe(1);
    expect(mine.body.items[0].groupStreak).toBe(0);

    const today = utcDay();
    const aliceCheck = await request(app.getHttpServer())
      .post(`/api/v1/challenges/${created.id}/check-ins`)
      .set(auth(alice))
      .send({ dayKey: today })
      .expect(200);
    expect(aliceCheck.body.created).toBe(true);
    expect(aliceCheck.body.challenge.myPersonalStreak).toBe(1);
    expect(aliceCheck.body.challenge.groupStreak).toBe(0);

    const duplicate = await request(app.getHttpServer())
      .post(`/api/v1/challenges/${created.id}/check-ins`)
      .set(auth(alice))
      .send({ dayKey: today })
      .expect(200);
    expect(duplicate.body.created).toBe(false);

    const bobCheck = await request(app.getHttpServer())
      .post(`/api/v1/challenges/${created.id}/check-ins`)
      .set(auth(bob))
      .send({ dayKey: today })
      .expect(200);
    expect(bobCheck.body.challenge.groupStreak).toBe(1);
    expect(bobCheck.body.challenge.myPersonalStreak).toBe(1);

    // Carol is not a member and not a friend, so the feed stays empty.
    const carolFeed = await request(app.getHttpServer())
      .get('/api/v1/feed')
      .set(auth(carol))
      .expect(200);
    expect(carolFeed.body.items).toEqual([]);

    // After Carol becomes Bob's friend, only Bob's public events appear.
    await befriend(app, bob, carol);
    const friendFeed = await request(app.getHttpServer())
      .get('/api/v1/feed')
      .set(auth(carol))
      .expect(200);
    const actors = new Set(friendFeed.body.items.map((e: any) => e.actor.username));
    expect(actors.has('chal_bob')).toBe(true);
    expect(actors.has('chal_alice')).toBe(false);
  });

  it('keeps private challenges hidden and requires a friends invite to join', async () => {
    const alice = await register(app, { username: 'priv_alice' });
    const bob = await register(app, { username: 'priv_bob' });
    const carol = await register(app, { username: 'priv_carol' });

    const created = await createChallenge(app, alice, {
      title: 'Private reading',
      visibility: 'PRIVATE',
    });

    const discover = await request(app.getHttpServer())
      .get('/api/v1/challenges/discover')
      .set(auth(bob))
      .expect(200);
    expect(discover.body.items.map((c: any) => c.id)).not.toContain(created.id);

    await request(app.getHttpServer())
      .get(`/api/v1/challenges/${created.id}`)
      .set(auth(bob))
      .expect(404);
    await request(app.getHttpServer())
      .post(`/api/v1/challenges/${created.id}/join`)
      .set(auth(bob))
      .expect(404);

    const notFriend = await request(app.getHttpServer())
      .post(`/api/v1/challenges/${created.id}/invites`)
      .set(auth(alice))
      .send({ username: bob.username })
      .expect(403);
    expect(notFriend.body.error.code).toBe('NOT_FRIENDS');

    await befriend(app, alice, bob);
    const invited = await request(app.getHttpServer())
      .post(`/api/v1/challenges/${created.id}/invites`)
      .set(auth(alice))
      .send({ username: bob.username.toUpperCase() })
      .expect(201);
    expect(invited.body.challenge.id).toBe(created.id);

    const dupInvite = await request(app.getHttpServer())
      .post(`/api/v1/challenges/${created.id}/invites`)
      .set(auth(alice))
      .send({ username: bob.username })
      .expect(409);
    expect(dupInvite.body.error.code).toBe('INVITE_EXISTS');

    const invites = await request(app.getHttpServer())
      .get('/api/v1/challenges/invites')
      .set(auth(bob))
      .expect(200);
    expect(invites.body.items.length).toBe(1);

    // Invitee can view the detail, Carol still cannot.
    await request(app.getHttpServer())
      .get(`/api/v1/challenges/${created.id}`)
      .set(auth(bob))
      .expect(200);
    await request(app.getHttpServer())
      .get(`/api/v1/challenges/${created.id}`)
      .set(auth(carol))
      .expect(404);

    const accepted = await request(app.getHttpServer())
      .post(`/api/v1/challenges/invites/${invited.body.id}/accept`)
      .set(auth(bob))
      .expect(200);
    expect(accepted.body.memberCount).toBe(2);
    expect(accepted.body.myMembership).toBe('ACTIVE');

    // A non-recipient cannot accept or decline.
    const created2 = await createChallenge(app, alice, { visibility: 'PRIVATE' });
    const invite2 = await request(app.getHttpServer())
      .post(`/api/v1/challenges/${created2.id}/invites`)
      .set(auth(alice))
      .send({ username: bob.username })
      .expect(201);
    await request(app.getHttpServer())
      .post(`/api/v1/challenges/invites/${invite2.body.id}/accept`)
      .set(auth(carol))
      .expect(403);
    const declined = await request(app.getHttpServer())
      .post(`/api/v1/challenges/invites/${invite2.body.id}/decline`)
      .set(auth(bob))
      .expect(200);
    expect(declined.body.status).toBe('DECLINED');
  });

  it('validates check-in days in UTC and allows yesterday only inside the challenge', async () => {
    const alice = await register(app, { username: 'day_alice' });
    const bob = await register(app, { username: 'day_bob' });
    const created = await createChallenge(app, alice, { durationDays: 7 });
    const today = utcDay();
    const yesterday = addDays(today, -1);
    const threeDaysAgo = addDays(today, -3);

    // Extend the challenge back to yesterday for the grace test.
    await prisma.challenge.update({
      where: { id: created.id },
      data: { startDay: yesterday },
    });
    await prisma.challengeMember.updateMany({
      where: { challengeId: created.id, userId: alice.id },
      data: { joinedDay: yesterday },
    });

    await request(app.getHttpServer())
      .post(`/api/v1/challenges/${created.id}/check-ins`)
      .set(auth(alice))
      .send({ dayKey: threeDaysAgo })
      .expect(400);
    await request(app.getHttpServer())
      .post(`/api/v1/challenges/${created.id}/check-ins`)
      .set(auth(alice))
      .send({ dayKey: addDays(today, 1) })
      .expect(400);
    const bad = await request(app.getHttpServer())
      .post(`/api/v1/challenges/${created.id}/check-ins`)
      .set(auth(alice))
      .send({ dayKey: '2026-13-40' })
      .expect(400);
    expect(bad.body.error.code).toBe('VALIDATION_ERROR');

    const yesterdayCheck = await request(app.getHttpServer())
      .post(`/api/v1/challenges/${created.id}/check-ins`)
      .set(auth(alice))
      .send({ dayKey: yesterday })
      .expect(200);
    expect(yesterdayCheck.body.challenge.myPersonalStreak).toBe(1);
    expect(yesterdayCheck.body.challenge.myCheckedDays).toEqual([yesterday]);

    // Bob joins today, so he cannot check in for yesterday.
    await request(app.getHttpServer())
      .post(`/api/v1/challenges/${created.id}/join`)
      .set(auth(bob))
      .expect(200);
    await request(app.getHttpServer())
      .post(`/api/v1/challenges/${created.id}/check-ins`)
      .set(auth(bob))
      .send({ dayKey: yesterday })
      .expect(400);

    // Non-members cannot check in.
    const carol = await register(app, { username: 'day_carol' });
    const notMember = await request(app.getHttpServer())
      .post(`/api/v1/challenges/${created.id}/check-ins`)
      .set(auth(carol))
      .send({ dayKey: today })
      .expect(409);
    expect(notMember.body.error.code).toBe('NOT_MEMBER');
  });

  it('computes streaks on the server, ignores tampered totals and dedupes milestones', async () => {
    const alice = await register(app, { username: 'str_alice' });
    const bob = await register(app, { username: 'str_bob' });
    const created = await createChallenge(app, alice, { durationDays: 7 });
    await request(app.getHttpServer())
      .post(`/api/v1/challenges/${created.id}/join`)
      .set(auth(bob))
      .expect(200);

    const today = utcDay();
    const startDay = addDays(today, -6);
    const endDay = addDays(startDay, 6);
    await prisma.challenge.update({
      where: { id: created.id },
      data: { startDay, endDay },
    });
    await prisma.challengeMember.updateMany({
      where: { challengeId: created.id },
      data: { joinedDay: startDay },
    });
    for (let i = 6; i >= 1; i -= 1) {
      const day = addDays(today, -i);
      await prisma.challengeCheckIn.createMany({
        data: [
          { challengeId: created.id, userId: alice.id, dayKey: day },
          { challengeId: created.id, userId: bob.id, dayKey: day },
        ],
      });
    }

    const aliceCheck = await request(app.getHttpServer())
      .post(`/api/v1/challenges/${created.id}/check-ins`)
      .set(auth(alice))
      .send({ dayKey: today, personalStreak: 99, groupStreak: 99 })
      .expect(200);
    expect(aliceCheck.body.challenge.myPersonalStreak).toBe(7);
    expect(aliceCheck.body.challenge.groupStreak).toBe(6);

    const bobCheck = await request(app.getHttpServer())
      .post(`/api/v1/challenges/${created.id}/check-ins`)
      .set(auth(bob))
      .send({ dayKey: today, groupStreak: 99 })
      .expect(200);
    expect(bobCheck.body.challenge.myPersonalStreak).toBe(7);
    expect(bobCheck.body.challenge.groupStreak).toBe(7);
    expect(bobCheck.body.challenge.bestGroupStreak).toBe(7);

    // Repeat check-in does not add duplicate milestones.
    await request(app.getHttpServer())
      .post(`/api/v1/challenges/${created.id}/check-ins`)
      .set(auth(bob))
      .send({ dayKey: today })
      .expect(200);
    const milestones = await prisma.activityEvent.findMany({
      where: { challengeId: created.id, type: 'STREAK_MILESTONE' },
    });
    expect(milestones.length).toBe(3);
    expect(milestones.every((m) => m.streakDays === 7)).toBe(true);

    // Leaking a client streak field cannot change stored data.
    const detail = await request(app.getHttpServer())
      .get(`/api/v1/challenges/${created.id}`)
      .set(auth(alice))
      .expect(200);
    expect(detail.body.groupStreak).toBe(7);
  });

  it('handles leaving, creator delete, ended challenges and account delete cleanup', async () => {
    const alice = await register(app, { username: 'end_alice' });
    const bob = await register(app, { username: 'end_bob' });
    const created = await createChallenge(app, alice, { durationDays: 7 });
    await request(app.getHttpServer())
      .post(`/api/v1/challenges/${created.id}/join`)
      .set(auth(bob))
      .expect(200);
    const today = utcDay();
    await request(app.getHttpServer())
      .post(`/api/v1/challenges/${created.id}/check-ins`)
      .set(auth(alice))
      .send({ dayKey: today })
      .expect(200);
    await request(app.getHttpServer())
      .post(`/api/v1/challenges/${created.id}/check-ins`)
      .set(auth(bob))
      .send({ dayKey: today })
      .expect(200);

    const creatorLeave = await request(app.getHttpServer())
      .delete(`/api/v1/challenges/${created.id}/membership`)
      .set(auth(alice))
      .expect(403);
    expect(creatorLeave.body.error.code).toBe('FORBIDDEN');

    await request(app.getHttpServer())
      .delete(`/api/v1/challenges/${created.id}/membership`)
      .set(auth(bob))
      .expect(204);
    const afterLeave = await request(app.getHttpServer())
      .get(`/api/v1/challenges/${created.id}`)
      .set(auth(bob))
      .expect(200);
    expect(afterLeave.body.myMembership).toBe('NONE');
    expect(afterLeave.body.memberCount).toBe(1);
    expect(
      await prisma.challengeCheckIn.count({
        where: { challengeId: created.id, userId: bob.id },
      }),
    ).toBe(0);

    // Ended challenge rejects new joins and check-ins.
    await prisma.challenge.update({
      where: { id: created.id },
      data: { startDay: addDays(today, -10), endDay: addDays(today, -1) },
    });
    const endedJoin = await request(app.getHttpServer())
      .post(`/api/v1/challenges/${created.id}/join`)
      .set(auth(bob))
      .expect(409);
    expect(endedJoin.body.error.code).toBe('CHALLENGE_ENDED');
    await request(app.getHttpServer())
      .post(`/api/v1/challenges/${created.id}/check-ins`)
      .set(auth(alice))
      .send({ dayKey: addDays(today, -1) })
      .expect(409);

    // Non-creators cannot delete.
    await request(app.getHttpServer())
      .delete(`/api/v1/challenges/${created.id}`)
      .set(auth(bob))
      .expect(403);
    await request(app.getHttpServer())
      .delete(`/api/v1/challenges/${created.id}`)
      .set(auth(alice))
      .expect(204);
    await request(app.getHttpServer())
      .get(`/api/v1/challenges/${created.id}`)
      .set(auth(alice))
      .expect(404);

    // Account delete removes challenge data.
    const second = await createChallenge(app, alice, { durationDays: 7 });
    await request(app.getHttpServer())
      .post(`/api/v1/challenges/${second.id}/join`)
      .set(auth(bob))
      .expect(200);
    await request(app.getHttpServer())
      .post(`/api/v1/challenges/${second.id}/nudges`)
      .set(auth(bob))
      .send({ toUserId: alice.id })
      .expect(201);
    await request(app.getHttpServer())
      .delete('/api/v1/me')
      .set(auth(alice))
      .send({ password: alice.password, confirm: 'DELETE' })
      .expect(204);
    expect(await prisma.challenge.count({ where: { creatorId: alice.id } })).toBe(0);
    expect(
      await prisma.challengeMember.count({ where: { userId: alice.id } }),
    ).toBe(0);
    expect(await prisma.activityEvent.count({ where: { actorId: alice.id } })).toBe(0);
    expect(await prisma.challengeCheckIn.count({ where: { userId: alice.id } })).toBe(0);
    expect(await prisma.nudge.count({ where: { toUserId: alice.id } })).toBe(0);
  });

  it('hides blocked users from feed and rejects invites, nudges and reactions across a block', async () => {
    const alice = await register(app, { username: 'blk_alice' });
    const bob = await register(app, { username: 'blk_bob' });
    const carol = await register(app, { username: 'blk_carol' });
    await befriend(app, bob, carol);
    const created = await createChallenge(app, alice);
    await request(app.getHttpServer())
      .post(`/api/v1/challenges/${created.id}/join`)
      .set(auth(bob))
      .expect(200);
    const today = utcDay();
    await request(app.getHttpServer())
      .post(`/api/v1/challenges/${created.id}/check-ins`)
      .set(auth(bob))
      .send({ dayKey: today })
      .expect(200);

    // Bob blocks Carol after she could see his public events.
    await request(app.getHttpServer())
      .post('/api/v1/blocks')
      .set(auth(bob))
      .send({ userId: carol.id })
      .expect(201);
    const feed = await request(app.getHttpServer())
      .get('/api/v1/feed')
      .set(auth(carol))
      .expect(200);
    expect(feed.body.items).toEqual([]);

    // Alice cannot invite Bob after Bob blocks Alice (even if friends).
    await befriend(app, alice, bob);
    await request(app.getHttpServer())
      .post('/api/v1/blocks')
      .set(auth(bob))
      .send({ userId: alice.id })
      .expect(201);
    const invite = await request(app.getHttpServer())
      .post(`/api/v1/challenges/${created.id}/invites`)
      .set(auth(alice))
      .send({ username: bob.username })
      .expect(403);
    expect(invite.body.error.code).toBe('BLOCKED');

    // Existing membership stays, but a blocked member cannot nudge the other side.
    await request(app.getHttpServer())
      .get(`/api/v1/challenges/${created.id}`)
      .set(auth(bob))
      .expect(200);
    const blockedNudge = await request(app.getHttpServer())
      .post(`/api/v1/challenges/${created.id}/nudges`)
      .set(auth(bob))
      .send({ toUserId: alice.id })
      .expect(403);
    expect(blockedNudge.body.error.code).toBe('BLOCKED');
  });

  it('supports reactions and nudges with read state', async () => {
    const alice = await register(app, { username: 'rea_alice' });
    const bob = await register(app, { username: 'rea_bob' });
    const carol = await register(app, { username: 'rea_carol' });
    const created = await createChallenge(app, alice);
    await request(app.getHttpServer())
      .post(`/api/v1/challenges/${created.id}/join`)
      .set(auth(bob))
      .expect(200);
    const today = utcDay();
    await request(app.getHttpServer())
      .post(`/api/v1/challenges/${created.id}/check-ins`)
      .set(auth(alice))
      .send({ dayKey: today })
      .expect(200);

    const aliceFeed = await request(app.getHttpServer())
      .get('/api/v1/feed')
      .set(auth(alice))
      .expect(200);
    const event = aliceFeed.body.items.find((e: any) => e.type === 'CHECK_IN');
    expect(event).toBeTruthy();

    const reaction = await request(app.getHttpServer())
      .put(`/api/v1/feed/${event.id}/reaction`)
      .set(auth(bob))
      .send({ reaction: 'HEART' })
      .expect(200);
    expect(reaction.body.myReaction).toBe('HEART');
    expect(reaction.body.reactions).toContainEqual({ reaction: 'HEART', count: 1, mine: true });

    const changed = await request(app.getHttpServer())
      .put(`/api/v1/feed/${event.id}/reaction`)
      .set(auth(bob))
      .send({ reaction: 'FLEX' })
      .expect(200);
    expect(changed.body.myReaction).toBe('FLEX');
    expect(changed.body.reactions.some((r: any) => r.reaction === 'HEART')).toBe(false);

    const aliceView = await request(app.getHttpServer())
      .get('/api/v1/feed')
      .set(auth(alice))
      .expect(200);
    const seen = aliceView.body.items.find((e: any) => e.id === event.id);
    expect(seen.reactions).toContainEqual({ reaction: 'FLEX', count: 1, mine: false });

    // Carol cannot react to an event she cannot see.
    await request(app.getHttpServer())
      .put(`/api/v1/feed/${event.id}/reaction`)
      .set(auth(carol))
      .send({ reaction: 'HEART' })
      .expect(404);
    const badReaction = await request(app.getHttpServer())
      .put(`/api/v1/feed/${event.id}/reaction`)
      .set(auth(bob))
      .send({ reaction: 'ANGRY' })
      .expect(400);
    expect(badReaction.body.error.code).toBe('VALIDATION_ERROR');

    await request(app.getHttpServer())
      .delete(`/api/v1/feed/${event.id}/reaction`)
      .set(auth(bob))
      .expect(204);
    await request(app.getHttpServer())
      .delete(`/api/v1/feed/${event.id}/reaction`)
      .set(auth(bob))
      .expect(204);

    // Nudges: one per day, recipient inbox, read state.
    await request(app.getHttpServer())
      .post(`/api/v1/challenges/${created.id}/nudges`)
      .set(auth(alice))
      .send({ toUserId: alice.id })
      .expect(400);
    const selfless = await request(app.getHttpServer())
      .post(`/api/v1/challenges/${created.id}/nudges`)
      .set(auth(bob))
      .send({ toUserId: alice.id })
      .expect(201);
    expect(selfless.body.from.username).toBe('rea_bob');
    const duplicate = await request(app.getHttpServer())
      .post(`/api/v1/challenges/${created.id}/nudges`)
      .set(auth(bob))
      .send({ toUserId: alice.id })
      .expect(201);
    expect(duplicate.body.id).toBe(selfless.body.id);

    const inbox = await request(app.getHttpServer())
      .get('/api/v1/nudges')
      .set(auth(alice))
      .expect(200);
    expect(inbox.body.unreadCount).toBe(1);
    expect(inbox.body.items[0].id).toBe(selfless.body.id);
    const bobInbox = await request(app.getHttpServer())
      .get('/api/v1/nudges')
      .set(auth(bob))
      .expect(200);
    expect(bobInbox.body.items).toEqual([]);

    await request(app.getHttpServer())
      .post(`/api/v1/nudges/${selfless.body.id}/read`)
      .set(auth(bob))
      .expect(403);
    const read = await request(app.getHttpServer())
      .post(`/api/v1/nudges/${selfless.body.id}/read`)
      .set(auth(alice))
      .expect(200);
    expect(read.body.readAt).toBeTruthy();
    const secondRead = await request(app.getHttpServer())
      .post(`/api/v1/nudges/${selfless.body.id}/read`)
      .set(auth(alice))
      .expect(200);
    expect(secondRead.body.readAt).toBe(read.body.readAt);
    const inboxAfter = await request(app.getHttpServer())
      .get('/api/v1/nudges')
      .set(auth(alice))
      .expect(200);
    expect(inboxAfter.body.unreadCount).toBe(0);

    // Non-member cannot nudge.
    const nonMemberNudge = await request(app.getHttpServer())
      .post(`/api/v1/challenges/${created.id}/nudges`)
      .set(auth(carol))
      .send({ toUserId: alice.id })
      .expect(409);
    expect(nonMemberNudge.body.error.code).toBe('NOT_MEMBER');

    // Nudge events are only shown to sender and recipient in the feed.
    const carolFeed = await request(app.getHttpServer())
      .get('/api/v1/feed')
      .set(auth(carol))
      .expect(200);
    expect(carolFeed.body.items.some((e: any) => e.type === 'NUDGE')).toBe(false);
  });

  it('requires auth and rate limits challenge writes', async () => {
    await request(app.getHttpServer()).get('/api/v1/challenges/mine').expect(401);
    await request(app.getHttpServer()).get('/api/v1/feed').expect(401);
    await request(app.getHttpServer()).get('/api/v1/nudges').expect(401);

    const alice = await register(app, { username: 'rl_chal' });
    process.env.RATE_LIMIT_SOCIAL_PER_MINUTE = '3';
    try {
      app.get(RateLimitService).reset();
      let limited = false;
      for (let i = 0; i < 6; i += 1) {
        const res = await request(app.getHttpServer())
          .post('/api/v1/challenges')
          .set(auth(alice))
          .send({
            title: `Challenge ${i}`,
            durationDays: 7,
            visibility: 'PUBLIC',
          });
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

  it('validates pure UTC streak rules (late join and today pending)', () => {
    const today = '2026-12-23';
    const start = '2026-12-20';
    const end = '2026-12-26';
    // Personal: today not checked yet but yesterday stamped -> streak stays alive.
    expect(personalStreak(['2026-12-21', '2026-12-22'], '2026-12-20', start, end, today)).toEqual(
      { current: 2, best: 2 },
    );
    // Personal: joining late excludes earlier days.
    expect(
      personalStreak(['2026-12-21', '2026-12-22', '2026-12-23'], '2026-12-22', start, end, today),
    ).toEqual({ current: 2, best: 2 });

    // Group: late joiner is only required from their join day.
    const members = [
      { userId: 'a', joinedDay: '2026-12-20' },
      { userId: 'b', joinedDay: '2026-12-22' },
    ];
    const checkIns = new Map([
      ['a', new Set(['2026-12-20', '2026-12-21', '2026-12-22'])],
      ['b', new Set(['2026-12-22'])],
    ]);
    expect(groupStreak(members, checkIns, start, end, today)).toEqual({
      current: 3,
      best: 3,
      sharedToday: false,
    });
    // Today stays open if all active members checked in today.
    checkIns.get('a')!.add(today);
    checkIns.get('b')!.add(today);
    expect(groupStreak(members, checkIns, start, end, today)).toEqual({
      current: 4,
      best: 4,
      sharedToday: true,
    });
  });
});
