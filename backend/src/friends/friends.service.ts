import { Injectable } from '@nestjs/common';
import { FriendRequest, Prisma } from '@prisma/client';
import { PrismaService } from '../prisma/prisma.service';
import { badRequest, conflict, forbidden, notFound } from '../common/errors';
import { toMinimalUser } from '../auth/user-view';
import { SendRequestDto } from './friends.dto';

function pair(a: string, b: string): [string, string] {
  return a < b ? [a, b] : [b, a];
}

@Injectable()
export class FriendsService {
  constructor(private readonly prisma: PrismaService) {}

  private async blockEither(a: string, b: string): Promise<boolean> {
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

  async listFriends(userId: string) {
    const rows = await this.prisma.friendship.findMany({
      where: {
        removedAt: null,
        OR: [{ userAId: userId }, { userBId: userId }],
      },
      include: { userA: true, userB: true },
      orderBy: { createdAt: 'desc' },
    });
    const items = rows
      .map((row) => ({ row, other: row.userAId === userId ? row.userB : row.userA }))
      .filter(({ other }) => !other.deletedAt)
      .map(({ row, other }) => ({
        ...toMinimalUser(other),
        friendsSince: row.createdAt,
      }));
    return { items };
  }

  async listRequests(userId: string) {
    const [incoming, outgoing] = await Promise.all([
      this.prisma.friendRequest.findMany({
        where: { toUserId: userId, status: 'PENDING' },
        include: { fromUser: true },
        orderBy: { createdAt: 'desc' },
      }),
      this.prisma.friendRequest.findMany({
        where: { fromUserId: userId, status: 'PENDING' },
        include: { toUser: true },
        orderBy: { createdAt: 'desc' },
      }),
    ]);
    return {
      incoming: incoming
        .filter((r) => !r.fromUser.deletedAt)
        .map((r) => ({ id: r.id, user: toMinimalUser(r.fromUser), createdAt: r.createdAt })),
      outgoing: outgoing
        .filter((r) => !r.toUser.deletedAt)
        .map((r) => ({ id: r.id, user: toMinimalUser(r.toUser), createdAt: r.createdAt })),
    };
  }

  async send(userId: string, dto: SendRequestDto) {
    if (!dto.username && !dto.userId) {
      throw badRequest('Enter a username.', 'username');
    }
    const target = dto.userId
      ? await this.prisma.user.findUnique({ where: { id: dto.userId } })
      : await this.prisma.user.findUnique({ where: { username: dto.username! } });
    if (!target || target.deletedAt) throw notFound('User not found.');
    if (target.id === userId) {
      throw badRequest('You cannot send a request to yourself.', 'username');
    }
    if (await this.blockEither(userId, target.id)) {
      throw forbidden('BLOCKED', 'You cannot send a request to this user.');
    }
    const [a, b] = pair(userId, target.id);
    const friendship = await this.prisma.friendship.findUnique({
      where: { userAId_userBId: { userAId: a, userBId: b } },
    });
    if (friendship && !friendship.removedAt) {
      throw conflict('ALREADY_FRIENDS', 'You are already friends.');
    }
    const pending = await this.prisma.friendRequest.findFirst({
      where: {
        status: 'PENDING',
        OR: [
          { fromUserId: userId, toUserId: target.id },
          { fromUserId: target.id, toUserId: userId },
        ],
      },
    });
    if (pending) {
      throw conflict('REQUEST_EXISTS', 'A request already exists between you.');
    }
    const privacy = await this.prisma.userPrivacy.findUnique({ where: { userId: target.id } });
    if (privacy && !privacy.allowRequests) {
      throw forbidden('REQUESTS_DISABLED', 'This user does not accept friend requests.');
    }
    const request = await this.prisma.friendRequest.create({
      data: { fromUserId: userId, toUserId: target.id },
    });
    return {
      id: request.id,
      status: request.status,
      user: toMinimalUser(target),
      createdAt: request.createdAt,
    };
  }

  private async friendshipView(userId: string, row: { id: string; createdAt: Date }, other: any) {
    return {
      id: row.id,
      ...toMinimalUser(other),
      friendsSince: row.createdAt,
    };
  }

  async accept(userId: string, requestId: string) {
    const request = await this.prisma.friendRequest.findUnique({
      where: { id: requestId },
      include: { fromUser: true, toUser: true },
    });
    if (!request) throw notFound('Request not found.');
    if (request.toUserId !== userId) {
      throw forbidden('FORBIDDEN', 'Only the recipient can accept this request.');
    }
    const other = request.fromUser;
    if (request.status === 'ACCEPTED') {
      const [a, b] = pair(userId, request.fromUserId);
      const existing = await this.prisma.friendship.findUnique({
        where: { userAId_userBId: { userAId: a, userBId: b } },
      });
      if (existing && !existing.removedAt) {
        return this.friendshipView(userId, existing, other);
      }
    }
    if (request.status !== 'PENDING') {
      throw conflict('REQUEST_EXISTS', 'This request is no longer pending.');
    }
    if (await this.blockEither(userId, request.fromUserId)) {
      await this.prisma.friendRequest.update({
        where: { id: request.id },
        data: { status: 'CANCELLED', respondedAt: new Date() },
      });
      throw forbidden('BLOCKED', 'You cannot accept a request from a blocked user.');
    }
    const [a, b] = pair(userId, request.fromUserId);
    const now = new Date();
    const [, friendship] = await this.prisma.$transaction([
      this.prisma.friendRequest.update({
        where: { id: request.id },
        data: { status: 'ACCEPTED', respondedAt: now },
      }),
      this.prisma.friendship.upsert({
        where: { userAId_userBId: { userAId: a, userBId: b } },
        update: { removedAt: null, createdAt: now },
        create: { userAId: a, userBId: b },
      }),
    ]);
    return this.friendshipView(userId, friendship, other);
  }

  async reject(userId: string, requestId: string) {
    const request = await this.prisma.friendRequest.findUnique({ where: { id: requestId } });
    if (!request) throw notFound('Request not found.');
    if (request.toUserId !== userId) {
      throw forbidden('FORBIDDEN', 'Only the recipient can reject this request.');
    }
    if (request.status === 'REJECTED') {
      return { id: request.id, status: 'REJECTED' };
    }
    if (request.status !== 'PENDING') {
      throw conflict('REQUEST_EXISTS', 'This request is no longer pending.');
    }
    const updated = await this.prisma.friendRequest.update({
      where: { id: request.id },
      data: { status: 'REJECTED', respondedAt: new Date() },
    });
    return { id: updated.id, status: updated.status };
  }

  async cancel(userId: string, requestId: string) {
    const request = await this.prisma.friendRequest.findUnique({ where: { id: requestId } });
    if (!request) throw notFound('Request not found.');
    if (request.fromUserId !== userId) {
      throw forbidden('FORBIDDEN', 'Only the sender can cancel this request.');
    }
    if (request.status === 'CANCELLED') return;
    if (request.status !== 'PENDING') {
      throw conflict('REQUEST_EXISTS', 'This request is no longer pending.');
    }
    await this.prisma.friendRequest.update({
      where: { id: request.id },
      data: { status: 'CANCELLED', respondedAt: new Date() },
    });
  }

  async removeFriend(userId: string, otherId: string): Promise<void> {
    const [a, b] = pair(userId, otherId);
    await this.prisma.friendship.updateMany({
      where: { userAId: a, userBId: b, removedAt: null },
      data: { removedAt: new Date() },
    });
  }
}
