import { Injectable } from '@nestjs/common';
import { ActivityEvent, Challenge, Prisma, User } from '@prisma/client';
import { PrismaService } from '../prisma/prisma.service';
import { badRequest, forbidden, notFound } from '../common/errors';
import { toMinimalUser } from '../auth/user-view';
import { ReactionDto } from './challenges.dto';

const EVENT_INCLUDE = {
  actor: true,
  challenge: true,
  targetUser: true,
  reactions: true,
} satisfies Prisma.ActivityEventInclude;

type EventWithRelations = Prisma.ActivityEventGetPayload<{ include: typeof EVENT_INCLUDE }>;

type NudgeWithRelations = Prisma.NudgeGetPayload<{
  include: { challenge: true; fromUser: true };
}>;

@Injectable()
export class FeedService {
  constructor(private readonly prisma: PrismaService) {}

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
    if (a === b) return false;
    const [userAId, userBId] = a < b ? [a, b] : [b, a];
    const row = await this.prisma.friendship.findUnique({
      where: { userAId_userBId: { userAId, userBId } },
    });
    return !!row && !row.removedAt;
  }

  private async friendIds(userId: string): Promise<string[]> {
    const rows = await this.prisma.friendship.findMany({
      where: {
        removedAt: null,
        OR: [{ userAId: userId }, { userBId: userId }],
      },
    });
    return rows.map((row) => (row.userAId === userId ? row.userBId : row.userAId));
  }

  private async blockedIds(userId: string): Promise<string[]> {
    const rows = await this.prisma.block.findMany({
      where: { OR: [{ blockerId: userId }, { blockedId: userId }] },
    });
    return rows.map((row) => (row.blockerId === userId ? row.blockedId : row.blockerId));
  }

  private async isMember(userId: string, challengeId: string): Promise<boolean> {
    const count = await this.prisma.challengeMember.count({
      where: { challengeId, userId },
    });
    return count > 0;
  }

  private async canViewEvent(userId: string, event: EventWithRelations): Promise<boolean> {
    if (event.actor.deletedAt) return false;
    if (event.actorId !== userId && (await this.blockEither(userId, event.actorId))) {
      return false;
    }
    if (event.type === 'NUDGE') {
      return event.actorId === userId || event.targetUserId === userId;
    }
    if (await this.isMember(userId, event.challengeId)) return true;
    if (event.challenge.visibility === 'PUBLIC' && event.actorId !== userId) {
      return this.areFriends(userId, event.actorId);
    }
    return false;
  }

  private eventView(event: EventWithRelations, viewerId: string) {
    const counts = new Map<string, number>();
    let myReaction: string | null = null;
    for (const row of event.reactions) {
      counts.set(row.reaction, (counts.get(row.reaction) ?? 0) + 1);
      if (row.userId === viewerId) myReaction = row.reaction;
    }
    return {
      id: event.id,
      type: event.type,
      createdAt: event.createdAt,
      actor: toMinimalUser(event.actor),
      challenge: {
        id: event.challenge.id,
        title: event.challenge.title,
        visibility: event.challenge.visibility,
      },
      dayKey: event.dayKey,
      streakDays: event.streakDays,
      targetUser: event.targetUser ? toMinimalUser(event.targetUser) : null,
      reactions: Array.from(counts.entries()).map(([reaction, count]) => ({
        reaction,
        count,
        mine: reaction === myReaction,
      })),
      myReaction,
    };
  }

  private nudgeView(nudge: NudgeWithRelations) {
    return {
      id: nudge.id,
      challenge: { id: nudge.challenge.id, title: nudge.challenge.title },
      from: toMinimalUser(nudge.fromUser),
      createdAt: nudge.createdAt,
      readAt: nudge.readAt,
    };
  }

  async listFeed(userId: string, rawLimit?: string, before?: string) {
    let limit = 50;
    if (rawLimit !== undefined && rawLimit !== '') {
      const parsed = Number(rawLimit);
      if (!Number.isFinite(parsed) || parsed < 1) {
        throw badRequest('limit must be a positive number.', 'limit');
      }
      limit = Math.min(50, Math.floor(parsed));
    }
    let beforeDate: Date | undefined;
    if (before) {
      const parsed = new Date(before);
      if (Number.isNaN(parsed.getTime())) {
        throw badRequest('before must be a date.', 'before');
      }
      beforeDate = parsed;
    }
    const friends = await this.friendIds(userId);
    const blocked = await this.blockedIds(userId);
    const rows = await this.prisma.activityEvent.findMany({
      where: {
        ...(beforeDate ? { createdAt: { lt: beforeDate } } : {}),
        actor: { deletedAt: null, id: { notIn: blocked } },
        OR: [
          { challenge: { members: { some: { userId } } } },
          {
            actorId: { in: friends },
            challenge: { visibility: 'PUBLIC' },
          },
        ],
      },
      include: EVENT_INCLUDE,
      orderBy: { createdAt: 'desc' },
      take: Math.min(limit * 3, 150),
    });
    const visible = rows
      .filter((row) => row.type !== 'NUDGE' || row.actorId === userId || row.targetUserId === userId)
      .slice(0, limit);
    return { items: visible.map((row) => this.eventView(row, userId)) };
  }

  private async loadEvent(eventId: string): Promise<EventWithRelations> {
    const event = await this.prisma.activityEvent.findUnique({
      where: { id: eventId },
      include: EVENT_INCLUDE,
    });
    if (!event) throw notFound('Event not found.');
    return event;
  }

  async react(userId: string, eventId: string, dto: ReactionDto) {
    const event = await this.loadEvent(eventId);
    if (!(await this.canViewEvent(userId, event))) {
      throw notFound('Event not found.');
    }
    await this.prisma.eventReaction.upsert({
      where: { eventId_userId: { eventId, userId } },
      update: { reaction: dto.reaction },
      create: { eventId, userId, reaction: dto.reaction },
    });
    const refreshed = await this.loadEvent(eventId);
    return this.eventView(refreshed, userId);
  }

  async removeReaction(userId: string, eventId: string) {
    const event = await this.loadEvent(eventId);
    if (!(await this.canViewEvent(userId, event))) {
      throw notFound('Event not found.');
    }
    await this.prisma.eventReaction.deleteMany({ where: { eventId, userId } });
  }

  async listNudges(userId: string) {
    const rows = await this.prisma.nudge.findMany({
      where: { toUserId: userId },
      include: { challenge: true, fromUser: true },
      orderBy: { createdAt: 'desc' },
      take: 50,
    });
    const unreadCount = await this.prisma.nudge.count({
      where: { toUserId: userId, readAt: null },
    });
    return {
      items: rows.filter((row) => !row.fromUser.deletedAt).map((row) => this.nudgeView(row)),
      unreadCount,
    };
  }

  async markNudgeRead(userId: string, nudgeId: string) {
    const nudge = await this.prisma.nudge.findUnique({ where: { id: nudgeId } });
    if (!nudge) throw notFound('Nudge not found.');
    if (nudge.toUserId !== userId) {
      throw forbidden('FORBIDDEN', 'Only the recipient can mark this nudge read.');
    }
    if (nudge.readAt) return { id: nudge.id, readAt: nudge.readAt };
    const updated = await this.prisma.nudge.update({
      where: { id: nudge.id },
      data: { readAt: new Date() },
    });
    return { id: updated.id, readAt: updated.readAt };
  }

  async markAllNudgesRead(userId: string): Promise<void> {
    await this.prisma.nudge.updateMany({
      where: { toUserId: userId, readAt: null },
      data: { readAt: new Date() },
    });
  }
}
