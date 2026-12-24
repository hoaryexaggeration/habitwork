import { Injectable } from '@nestjs/common';
import {
  ActivityType,
  Challenge,
  ChallengeMember,
  ChallengeMemberRole,
  ChallengeVisibility,
  Prisma,
  User,
} from '@prisma/client';
import { PrismaService } from '../prisma/prisma.service';
import { AppError, badRequest, conflict, forbidden, notFound } from '../common/errors';
import { toMinimalUser } from '../auth/user-view';
import {
  addDays,
  groupStreak,
  isValidDayKey,
  personalStreak,
  STREAK_MILESTONES,
  utcDay,
} from './challenge-rules';
import {
  CheckInDto,
  CreateChallengeDto,
  InviteChallengeDto,
  NudgeDto,
} from './challenges.dto';

type ChallengeWithMembers = Challenge & {
  members: (ChallengeMember & { user: User })[];
  checkIns: { userId: string; dayKey: string }[];
};

type InviteWithRelations = Prisma.ChallengeInviteGetPayload<{
  include: { challenge: true; fromUser: true };
}>;

@Injectable()
export class ChallengesService {
  constructor(private readonly prisma: PrismaService) {}

  private today(): string {
    return utcDay(new Date());
  }

  private isActive(challenge: Pick<Challenge, 'startDay' | 'endDay'>, today = this.today()): boolean {
    return today >= challenge.startDay && today <= challenge.endDay;
  }

  private async blockEither(a: string, b: string): Promise<boolean> {
    if (a === b) return false;
    const count = await this.prisma.block.count({
      where: {
        OR: [
          { blockerId: a, blockedId: b },
          { blockerId: b, blockedId: a },
        ],
      },
    });
    return count > 0;
  }

  private async areFriends(a: string, b: string): Promise<boolean> {
    const [userAId, userBId] = a < b ? [a, b] : [b, a];
    const row = await this.prisma.friendship.findUnique({
      where: { userAId_userBId: { userAId, userBId } },
    });
    return !!row && !row.removedAt;
  }

  private loadChallenge(id: string): Promise<ChallengeWithMembers | null> {
    return this.prisma.challenge.findUnique({
      where: { id },
      include: {
        members: { include: { user: true } },
        checkIns: { select: { userId: true, dayKey: true } },
      },
    });
  }

  private checkInsByUser(challenge: ChallengeWithMembers): Map<string, Set<string>> {
    const map = new Map<string, Set<string>>();
    for (const row of challenge.checkIns) {
      const set = map.get(row.userId) ?? new Set<string>();
      set.add(row.dayKey);
      map.set(row.userId, set);
    }
    return map;
  }

  private summary(challenge: ChallengeWithMembers, viewerId: string) {
    const today = this.today();
    const byUser = this.checkInsByUser(challenge);
    const group = groupStreak(
      challenge.members.map((m) => ({ userId: m.userId, joinedDay: m.joinedDay })),
      byUser,
      challenge.startDay,
      challenge.endDay,
      today,
    );
    const me = challenge.members.find((m) => m.userId === viewerId);
    const myDays = Array.from(byUser.get(viewerId) ?? []).sort();
    const mine = me
      ? personalStreak(myDays, me.joinedDay, challenge.startDay, challenge.endDay, today)
      : { current: 0, best: 0 };
    return {
      id: challenge.id,
      title: challenge.title,
      description: challenge.description,
      visibility: challenge.visibility,
      durationDays: challenge.durationDays,
      startDay: challenge.startDay,
      endDay: challenge.endDay,
      memberCount: challenge.members.length,
      groupStreak: group.current,
      myPersonalStreak: mine.current,
      myCheckedDays: myDays,
      isCreator: challenge.creatorId === viewerId,
      isActive: this.isActive(challenge, today),
    };
  }

  private async detail(challenge: ChallengeWithMembers, viewerId: string) {
    const today = this.today();
    const yesterday = addDays(today, -1);
    const byUser = this.checkInsByUser(challenge);
    const group = groupStreak(
      challenge.members.map((m) => ({ userId: m.userId, joinedDay: m.joinedDay })),
      byUser,
      challenge.startDay,
      challenge.endDay,
      today,
    );
    const me = challenge.members.find((m) => m.userId === viewerId);
    const invite = await this.prisma.challengeInvite.findFirst({
      where: { challengeId: challenge.id, toUserId: viewerId, status: 'PENDING' },
    });
    const activeToday = this.isActive(challenge, today);
    const canCheck = (dayKey: string): boolean => {
      if (!me) return false;
      if (!activeToday) return false;
      if (dayKey !== today && dayKey !== yesterday) return false;
      if (dayKey < challenge.startDay || dayKey > challenge.endDay) return false;
      if (dayKey < me.joinedDay) return false;
      return byUser.get(viewerId)?.has(dayKey) !== true;
    };
    return {
      ...this.summary(challenge, viewerId),
      members: challenge.members.map((member) => {
        const days = Array.from(byUser.get(member.userId) ?? []);
        const mine = personalStreak(
          days,
          member.joinedDay,
          challenge.startDay,
          challenge.endDay,
          today,
        );
        return {
          userId: member.userId,
          username: member.user.username,
          displayName: member.user.displayName,
          avatarInitials: member.user.avatarInitials,
          isCreator: member.role === 'CREATOR',
          joinedDay: member.joinedDay,
          personalStreak: mine.current,
          bestPersonalStreak: mine.best,
          checkedToday: days.includes(today),
          checkedYesterday: days.includes(yesterday),
        };
      }),
      bestGroupStreak: group.best,
      myMembership: me ? 'ACTIVE' : invite ? 'INVITED' : 'NONE',
      myInvite: invite
        ? {
            id: invite.id,
            status: invite.status,
            createdAt: invite.createdAt,
          }
        : null,
      todayUtc: today,
      yesterdayUtc: yesterday,
      canCheckInToday: canCheck(today),
      canCheckInYesterday: canCheck(yesterday),
    };
  }

  private async canView(challenge: ChallengeWithMembers, viewerId: string): Promise<boolean> {
    const isMember = challenge.members.some((m) => m.userId === viewerId);
    if (isMember) return true;
    if (await this.blockEither(viewerId, challenge.creatorId)) return false;
    if (challenge.visibility === 'PUBLIC') return true;
    const invite = await this.prisma.challengeInvite.findFirst({
      where: { challengeId: challenge.id, toUserId: viewerId, status: 'PENDING' },
    });
    return !!invite;
  }

  private async challengeForViewer(id: string, viewerId: string): Promise<ChallengeWithMembers> {
    const challenge = await this.loadChallenge(id);
    if (!challenge) throw notFound('Challenge not found.');
    if (!(await this.canView(challenge, viewerId))) throw notFound('Challenge not found.');
    return challenge;
  }

  async create(userId: string, dto: CreateChallengeDto) {
    const today = this.today();
    const startDay = today;
    const endDay = addDays(startDay, dto.durationDays - 1);
    const challenge = await this.prisma.challenge.create({
      data: {
        creatorId: userId,
        title: dto.title.trim(),
        description: dto.description?.trim() || null,
        durationDays: dto.durationDays,
        visibility: dto.visibility,
        startDay,
        endDay,
        members: {
          create: {
            userId,
            role: ChallengeMemberRole.CREATOR,
            joinedDay: startDay,
          },
        },
      },
    });
    await this.prisma.activityEvent.create({
      data: {
        actorId: userId,
        challengeId: challenge.id,
        type: ActivityType.CHALLENGE_CREATED,
      },
    });
    const loaded = await this.loadChallenge(challenge.id);
    return this.detail(loaded!, userId);
  }

  async listMine(userId: string) {
    const rows = await this.prisma.challenge.findMany({
      where: { members: { some: { userId } } },
      include: {
        members: { include: { user: true } },
        checkIns: { select: { userId: true, dayKey: true } },
      },
      orderBy: { createdAt: 'desc' },
    });
    return { items: rows.map((row) => this.summary(row, userId)) };
  }

  async discover(userId: string, rawQuery?: string) {
    const today = this.today();
    const q = (rawQuery ?? '').trim();
    const blocks = await this.prisma.block.findMany({
      where: { OR: [{ blockerId: userId }, { blockedId: userId }] },
    });
    const blockedIds = blocks.map((b) => (b.blockerId === userId ? b.blockedId : b.blockerId));
    const rows = await this.prisma.challenge.findMany({
      where: {
        visibility: ChallengeVisibility.PUBLIC,
        endDay: { gte: today },
        creatorId: { notIn: [userId, ...blockedIds] },
        ...(q ? { title: { contains: q, mode: 'insensitive' } } : {}),
      },
      include: {
        members: { include: { user: true } },
        checkIns: { select: { userId: true, dayKey: true } },
      },
      orderBy: { createdAt: 'desc' },
      take: 20,
    });
    return { items: rows.map((row) => this.summary(row, userId)) };
  }

  async detailForUser(userId: string, challengeId: string) {
    const challenge = await this.challengeForViewer(challengeId, userId);
    return this.detail(challenge, userId);
  }

  private inviteView(invite: InviteWithRelations, viewerId: string) {
    const challenge = invite.challenge;
    return {
      id: invite.id,
      status: invite.status,
      createdAt: invite.createdAt,
      from: toMinimalUser(invite.fromUser),
      challenge: {
        id: challenge.id,
        title: challenge.title,
        description: challenge.description,
        visibility: challenge.visibility,
        durationDays: challenge.durationDays,
        startDay: challenge.startDay,
        endDay: challenge.endDay,
        isActive: this.isActive(challenge),
      },
    };
  }

  async listInvites(userId: string) {
    const rows = await this.prisma.challengeInvite.findMany({
      where: { toUserId: userId, status: 'PENDING' },
      include: { challenge: true, fromUser: true },
      orderBy: { createdAt: 'desc' },
    });
    return { items: rows.map((row) => this.inviteView(row, userId)) };
  }

  async invite(userId: string, challengeId: string, dto: InviteChallengeDto) {
    const challenge = await this.prisma.challenge.findUnique({ where: { id: challengeId } });
    if (!challenge) throw notFound('Challenge not found.');
    if (challenge.creatorId !== userId) {
      throw forbidden('FORBIDDEN', 'Only the creator can invite friends.');
    }
    if (!this.isActive(challenge)) {
      throw conflict('CHALLENGE_ENDED', 'This challenge is not active.');
    }
    const target = await this.prisma.user.findUnique({ where: { username: dto.username } });
    if (!target || target.deletedAt) throw notFound('User not found.');
    if (target.id === userId) throw badRequest('You cannot invite yourself.', 'username');
    if (await this.blockEither(userId, target.id)) {
      throw forbidden('BLOCKED', 'You cannot invite this user.');
    }
    if (!(await this.areFriends(userId, target.id))) {
      throw forbidden('NOT_FRIENDS', 'You can only invite friends.');
    }
    const member = await this.prisma.challengeMember.findUnique({
      where: { challengeId_userId: { challengeId, userId: target.id } },
    });
    if (member) throw conflict('ALREADY_MEMBER', 'This user is already in the challenge.');
    const pending = await this.prisma.challengeInvite.findFirst({
      where: { challengeId, toUserId: target.id, status: 'PENDING' },
    });
    if (pending) throw conflict('INVITE_EXISTS', 'An invite is already pending.');
    const created = await this.prisma.challengeInvite.create({
      data: { challengeId, fromUserId: userId, toUserId: target.id },
      include: { challenge: true, fromUser: true },
    });
    return this.inviteView(created, userId);
  }

  async acceptInvite(userId: string, inviteId: string) {
    const invite = await this.prisma.challengeInvite.findUnique({
      where: { id: inviteId },
      include: { challenge: true },
    });
    if (!invite) throw notFound('Invite not found.');
    if (invite.toUserId !== userId) {
      throw forbidden('FORBIDDEN', 'Only the invited user can accept this invite.');
    }
    if (invite.status === 'ACCEPTED') {
      return this.detailForUser(userId, invite.challengeId);
    }
    if (invite.status !== 'PENDING') {
      throw conflict('INVITE_EXISTS', 'This invite is no longer pending.');
    }
    const today = this.today();
    if (!this.isActive(invite.challenge, today)) {
      throw conflict('CHALLENGE_ENDED', 'This challenge is not active.');
    }
    if (await this.blockEither(userId, invite.challenge.creatorId)) {
      throw forbidden('BLOCKED', 'You cannot join this challenge.');
    }
    const existing = await this.prisma.challengeMember.findUnique({
      where: { challengeId_userId: { challengeId: invite.challengeId, userId } },
    });
    await this.prisma.$transaction([
      this.prisma.challengeInvite.update({
        where: { id: invite.id },
        data: { status: 'ACCEPTED', respondedAt: new Date() },
      }),
      ...(existing
        ? []
        : [
            this.prisma.challengeMember.create({
              data: {
                challengeId: invite.challengeId,
                userId,
                role: 'MEMBER',
                joinedDay: today,
              },
            }),
          ]),
    ]);
    if (!existing) {
      await this.prisma.activityEvent.create({
        data: {
          actorId: userId,
          challengeId: invite.challengeId,
          type: ActivityType.CHALLENGE_JOINED,
        },
      });
    }
    return this.detailForUser(userId, invite.challengeId);
  }

  async declineInvite(userId: string, inviteId: string) {
    const invite = await this.prisma.challengeInvite.findUnique({ where: { id: inviteId } });
    if (!invite) throw notFound('Invite not found.');
    if (invite.toUserId !== userId) {
      throw forbidden('FORBIDDEN', 'Only the invited user can decline this invite.');
    }
    if (invite.status === 'DECLINED') return { id: invite.id, status: invite.status };
    if (invite.status !== 'PENDING') {
      throw conflict('INVITE_EXISTS', 'This invite is no longer pending.');
    }
    const updated = await this.prisma.challengeInvite.update({
      where: { id: invite.id },
      data: { status: 'DECLINED', respondedAt: new Date() },
    });
    return { id: updated.id, status: updated.status };
  }

  async cancelInvite(userId: string, inviteId: string) {
    const invite = await this.prisma.challengeInvite.findUnique({
      where: { id: inviteId },
      include: { challenge: true },
    });
    if (!invite) throw notFound('Invite not found.');
    if (invite.challenge.creatorId !== userId) {
      throw forbidden('FORBIDDEN', 'Only the creator can cancel this invite.');
    }
    if (invite.status === 'CANCELLED') return;
    if (invite.status !== 'PENDING') {
      throw conflict('INVITE_EXISTS', 'This invite is no longer pending.');
    }
    await this.prisma.challengeInvite.update({
      where: { id: invite.id },
      data: { status: 'CANCELLED', respondedAt: new Date() },
    });
  }

  async join(userId: string, challengeId: string) {
    const challenge = await this.prisma.challenge.findUnique({ where: { id: challengeId } });
    if (!challenge || challenge.visibility !== ChallengeVisibility.PUBLIC) {
      throw notFound('Challenge not found.');
    }
    if (await this.blockEither(userId, challenge.creatorId)) {
      throw forbidden('BLOCKED', 'You cannot join this challenge.');
    }
    const today = this.today();
    if (!this.isActive(challenge, today)) {
      throw conflict('CHALLENGE_ENDED', 'This challenge is not active.');
    }
    const existing = await this.prisma.challengeMember.findUnique({
      where: { challengeId_userId: { challengeId, userId } },
    });
    if (existing) throw conflict('ALREADY_MEMBER', 'You are already in this challenge.');
    await this.prisma.challengeMember.create({
      data: { challengeId, userId, role: 'MEMBER', joinedDay: today },
    });
    await this.prisma.activityEvent.create({
      data: { actorId: userId, challengeId, type: ActivityType.CHALLENGE_JOINED },
    });
    return this.detailForUser(userId, challengeId);
  }

  async leave(userId: string, challengeId: string) {
    const challenge = await this.loadChallenge(challengeId);
    if (!challenge) throw notFound('Challenge not found.');
    const member = challenge.members.find((m) => m.userId === userId);
    if (!member) {
      if (!(await this.canView(challenge, userId))) throw notFound('Challenge not found.');
      throw conflict('NOT_MEMBER', 'You are not in this challenge.');
    }
    if (member.role === 'CREATOR') {
      throw forbidden('FORBIDDEN', 'The creator must delete the challenge instead.');
    }
    await this.prisma.$transaction([
      this.prisma.challengeCheckIn.deleteMany({ where: { challengeId, userId } }),
      this.prisma.activityEvent.deleteMany({ where: { challengeId, actorId: userId } }),
      this.prisma.nudge.deleteMany({
        where: { challengeId, OR: [{ fromUserId: userId }, { toUserId: userId }] },
      }),
      this.prisma.challengeMember.delete({
        where: { challengeId_userId: { challengeId, userId } },
      }),
    ]);
  }

  async remove(userId: string, challengeId: string) {
    const challenge = await this.prisma.challenge.findUnique({ where: { id: challengeId } });
    if (!challenge) throw notFound('Challenge not found.');
    if (challenge.creatorId !== userId) {
      throw forbidden('FORBIDDEN', 'Only the creator can delete this challenge.');
    }
    await this.prisma.challenge.delete({ where: { id: challengeId } });
  }

  async checkIn(userId: string, challengeId: string, dto: CheckInDto) {
    if (!isValidDayKey(dto.dayKey)) {
      throw badRequest('Day must use yyyy-MM-dd.', 'dayKey');
    }
    const today = this.today();
    const yesterday = addDays(today, -1);
    if (dto.dayKey !== today && dto.dayKey !== yesterday) {
      throw new AppError(
        400,
        'INVALID_CHECK_IN_DAY',
        'You can only check in for today or yesterday.',
        'dayKey',
      );
    }
    const challenge = await this.challengeForViewer(challengeId, userId);
    const member = challenge.members.find((m) => m.userId === userId);
    if (!member) throw conflict('NOT_MEMBER', 'You are not in this challenge.');
    if (!this.isActive(challenge, today)) {
      throw conflict('CHALLENGE_ENDED', 'This challenge is not active.');
    }
    if (dto.dayKey < challenge.startDay || dto.dayKey > challenge.endDay) {
      throw badRequest('That day is outside the challenge.', 'dayKey');
    }
    if (dto.dayKey < member.joinedDay) {
      throw badRequest('You can only check in from the day you joined.', 'dayKey');
    }
    const existing = await this.prisma.challengeCheckIn.findUnique({
      where: {
        challengeId_userId_dayKey: { challengeId, userId, dayKey: dto.dayKey },
      },
    });
    if (existing) {
      const loaded = await this.loadChallenge(challengeId);
      return {
        created: false,
        checkIn: {
          dayKey: existing.dayKey,
          createdAt: existing.createdAt,
        },
        challenge: await this.detail(loaded!, userId),
      };
    }

    const created = await this.prisma.challengeCheckIn.create({
      data: { challengeId, userId, dayKey: dto.dayKey },
    });
    await this.prisma.activityEvent.create({
      data: {
        actorId: userId,
        challengeId,
        type: ActivityType.CHECK_IN,
        dayKey: dto.dayKey,
      },
    });

    const loaded = await this.loadChallenge(challengeId);
    await this.recordMilestones(loaded!, userId, today);
    const detail = await this.detail(loaded!, userId);
    return {
      created: true,
      checkIn: {
        dayKey: created.dayKey,
        createdAt: created.createdAt,
      },
      challenge: detail,
    };
  }

  private async recordMilestones(challenge: ChallengeWithMembers, actorId: string, today: string) {
    const byUser = this.checkInsByUser(challenge);
    const group = groupStreak(
      challenge.members.map((m) => ({ userId: m.userId, joinedDay: m.joinedDay })),
      byUser,
      challenge.startDay,
      challenge.endDay,
      today,
    );
    const events: Prisma.ActivityEventCreateManyInput[] = [];
    for (const milestone of STREAK_MILESTONES) {
      if (group.current >= milestone) {
        events.push({
          actorId,
          challengeId: challenge.id,
          type: ActivityType.STREAK_MILESTONE,
          streakDays: milestone,
          dedupeKey: `group:${challenge.id}:${milestone}`,
        });
      }
    }
    for (const member of challenge.members) {
      const days = byUser.get(member.userId) ?? new Set<string>();
      const mine = personalStreak(
        days,
        member.joinedDay,
        challenge.startDay,
        challenge.endDay,
        today,
      );
      for (const milestone of STREAK_MILESTONES) {
        if (mine.current >= milestone) {
          events.push({
            actorId: member.userId,
            challengeId: challenge.id,
            type: ActivityType.STREAK_MILESTONE,
            streakDays: milestone,
            dedupeKey: `personal:${challenge.id}:${member.userId}:${milestone}`,
          });
        }
      }
    }
    if (events.length > 0) {
      await this.prisma.activityEvent.createMany({ data: events, skipDuplicates: true });
    }
  }

  async nudge(userId: string, challengeId: string, dto: NudgeDto) {
    const challenge = await this.challengeForViewer(challengeId, userId);
    const from = challenge.members.find((m) => m.userId === userId);
    if (!from) throw conflict('NOT_MEMBER', 'You are not in this challenge.');
    if (dto.toUserId === userId) {
      throw badRequest('You cannot nudge yourself.', 'toUserId');
    }
    const to = challenge.members.find((m) => m.userId === dto.toUserId);
    if (!to || to.user.deletedAt) {
      throw notFound('That member is not in this challenge.');
    }
    if (await this.blockEither(userId, dto.toUserId)) {
      throw forbidden('BLOCKED', 'You cannot nudge this user.');
    }
    const dayKey = this.today();
    const existing = await this.prisma.nudge.findUnique({
      where: {
        challengeId_fromUserId_toUserId_dayKey: {
          challengeId,
          fromUserId: userId,
          toUserId: dto.toUserId,
          dayKey,
        },
      },
      include: { challenge: true, fromUser: true, toUser: true },
    });
    if (existing) return this.nudgeView(existing);
    const created = await this.prisma.nudge.create({
      data: { challengeId, fromUserId: userId, toUserId: dto.toUserId, dayKey },
      include: { challenge: true, fromUser: true, toUser: true },
    });
    await this.prisma.activityEvent.create({
      data: {
        actorId: userId,
        challengeId,
        type: ActivityType.NUDGE,
        targetUserId: dto.toUserId,
      },
    });
    return this.nudgeView(created);
  }

  private nudgeView(nudge: {
    id: string;
    challenge: { id: string; title: string };
    fromUser: User;
    createdAt: Date;
    readAt: Date | null;
  }) {
    return {
      id: nudge.id,
      challenge: { id: nudge.challenge.id, title: nudge.challenge.title },
      from: toMinimalUser(nudge.fromUser),
      createdAt: nudge.createdAt,
      readAt: nudge.readAt,
    };
  }
}
