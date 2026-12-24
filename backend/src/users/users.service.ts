import { Injectable } from '@nestjs/common';
import { Prisma, UserPrivacy } from '@prisma/client';
import * as argon2 from 'argon2';
import { PrismaService } from '../prisma/prisma.service';
import { badRequest, conflict, forbidden, notFound, unauthenticated } from '../common/errors';
import {
  toMinimalUser,
  toPrivacyView,
  toPrivateUser,
  toPublicUser,
} from '../auth/user-view';
import { BlockDto, DeleteMeDto, ReportDto, UpdateMeDto, UpdatePrivacyDto } from './users.dto';

@Injectable()
export class UsersService {
  constructor(private readonly prisma: PrismaService) {}

  private async privacyFor(userId: string): Promise<UserPrivacy> {
    const existing = await this.prisma.userPrivacy.findUnique({ where: { userId } });
    if (existing) return existing;
    return this.prisma.userPrivacy.create({ data: { userId } });
  }

  async getMe(userId: string) {
    const user = await this.prisma.user.findUniqueOrThrow({ where: { id: userId } });
    return { user: toPrivateUser(user), privacy: toPrivacyView(await this.privacyFor(userId)) };
  }

  async updateMe(userId: string, dto: UpdateMeDto) {
    const data: Prisma.UserUpdateInput = {};
    if (dto.displayName !== undefined) data.displayName = dto.displayName;
    if (dto.bio !== undefined) data.bio = dto.bio.length === 0 ? null : dto.bio;
    if (dto.avatarInitials !== undefined) data.avatarInitials = dto.avatarInitials;
    if (dto.username !== undefined) data.username = dto.username;

    if (dto.username !== undefined) {
      const taken = await this.prisma.user.findFirst({
        where: { username: dto.username, id: { not: userId } },
      });
      if (taken) {
        throw conflict('USERNAME_TAKEN', 'That username is already taken.', 'username');
      }
    }
    try {
      const user = await this.prisma.user.update({ where: { id: userId }, data });
      return { user: toPrivateUser(user) };
    } catch (error) {
      if (error instanceof Prisma.PrismaClientKnownRequestError && error.code === 'P2002') {
        throw conflict('USERNAME_TAKEN', 'That username is already taken.', 'username');
      }
      throw error;
    }
  }

  async getPrivacy(userId: string) {
    return { privacy: toPrivacyView(await this.privacyFor(userId)) };
  }

  async updatePrivacy(userId: string, dto: UpdatePrivacyDto) {
    const data: Prisma.UserPrivacyUpdateInput = {};
    if (dto.discoverable !== undefined) data.discoverable = dto.discoverable;
    if (dto.showBio !== undefined) data.showBio = dto.showBio;
    if (dto.allowRequests !== undefined) data.allowRequests = dto.allowRequests;
    const privacy = await this.prisma.userPrivacy.upsert({
      where: { userId },
      update: data,
      create: {
        userId,
        discoverable: dto.discoverable ?? true,
        showBio: dto.showBio ?? false,
        allowRequests: dto.allowRequests ?? true,
      },
    });
    return { privacy: toPrivacyView(privacy) };
  }

  async deleteMe(userId: string, dto: DeleteMeDto) {
    const user = await this.prisma.user.findUnique({ where: { id: userId } });
    if (!user) throw unauthenticated();
    let valid = false;
    try {
      valid = await argon2.verify(user.passwordHash, dto.password);
    } catch {
      valid = false;
    }
    if (!valid) {
      throw unauthenticated('Password is not correct.');
    }
    const now = new Date();
    const suffix = userId.replace(/-/g, '').slice(0, 16);
    await this.prisma.$transaction([
      this.prisma.backupSnapshot.deleteMany({ where: { userId } }),
      this.prisma.challenge.deleteMany({ where: { creatorId: userId } }),
      this.prisma.nudge.deleteMany({
        where: { OR: [{ fromUserId: userId }, { toUserId: userId }] },
      }),
      this.prisma.eventReaction.deleteMany({ where: { userId } }),
      this.prisma.activityEvent.deleteMany({
        where: { OR: [{ actorId: userId }, { targetUserId: userId }] },
      }),
      this.prisma.challengeCheckIn.deleteMany({ where: { userId } }),
      this.prisma.challengeInvite.deleteMany({
        where: { OR: [{ fromUserId: userId }, { toUserId: userId }] },
      }),
      this.prisma.challengeMember.deleteMany({ where: { userId } }),
      this.prisma.userSession.updateMany({
        where: { userId, revokedAt: null },
        data: { revokedAt: now },
      }),
      this.prisma.friendRequest.deleteMany({
        where: { OR: [{ fromUserId: userId }, { toUserId: userId }] },
      }),
      this.prisma.friendship.deleteMany({
        where: { OR: [{ userAId: userId }, { userBId: userId }] },
      }),
      this.prisma.block.deleteMany({
        where: { OR: [{ blockerId: userId }, { blockedId: userId }] },
      }),
      this.prisma.user.update({
        where: { id: userId },
        data: {
          deletedAt: now,
          email: `deleted+${suffix}@deleted.invalid`,
          passwordHash: '!deleted',
          username: `deleted_${suffix}`,
          displayName: 'Deleted user',
          bio: null,
          avatarInitials: '',
        },
      }),
    ]);
  }

  async search(userId: string, rawQuery: string | undefined) {
    const q = (rawQuery ?? '').trim().toLowerCase();
    if (q.length < 2) return { items: [] };
    const blocks = await this.prisma.block.findMany({
      where: { OR: [{ blockerId: userId }, { blockedId: userId }] },
    });
    const blockedIds = blocks.map((b) => (b.blockerId === userId ? b.blockedId : b.blockerId));
    const hiddenIds = [userId, ...blockedIds];
    const users = await this.prisma.user.findMany({
      where: {
        deletedAt: null,
        id: { notIn: hiddenIds },
        username: { startsWith: q },
        privacy: { is: { discoverable: true } },
      },
      include: { privacy: true },
      orderBy: { username: 'asc' },
      take: 20,
    });
    return { items: users.map((u) => toPublicUser(u, u.privacy)) };
  }

  private async blockBetween(a: string, b: string): Promise<boolean> {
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

  async getUser(userId: string, rawUsername: string) {
    const username = (rawUsername ?? '').trim().toLowerCase();
    if (username === userId) throw notFound('User not found.');
    const target = await this.prisma.user.findUnique({
      where: { username },
      include: { privacy: true },
    });
    if (
      !target ||
      target.deletedAt ||
      !target.privacy?.discoverable ||
      target.id === userId ||
      (await this.blockBetween(userId, target.id))
    ) {
      throw notFound('User not found.');
    }
    const sorted = [userId, target.id].sort();
    const friendship = await this.prisma.friendship.findUnique({
      where: { userAId_userBId: { userAId: sorted[0], userBId: sorted[1] } },
    });
    let relation = 'NONE';
    if (friendship && !friendship.removedAt) {
      relation = 'FRIEND';
    } else {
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
        relation = pending.fromUserId === userId ? 'REQUEST_SENT' : 'REQUEST_RECEIVED';
      }
    }
    return { ...toPublicUser(target, target.privacy), relation };
  }

  async listBlocks(userId: string) {
    const blocks = await this.prisma.block.findMany({
      where: { blockerId: userId, blocked: { deletedAt: null } },
      include: { blocked: true },
      orderBy: { createdAt: 'desc' },
    });
    return {
      items: blocks.map((b) => ({
        id: b.blocked.id,
        username: b.blocked.username,
        displayName: b.blocked.displayName,
        blockedAt: b.createdAt,
      })),
    };
  }

  async block(userId: string, dto: BlockDto) {
    const targetId = dto.userId;
    if (targetId === userId) {
      throw badRequest('You cannot block yourself.', 'userId');
    }
    const target = await this.prisma.user.findUnique({ where: { id: targetId } });
    if (!target || target.deletedAt) throw notFound('User not found.');
    const now = new Date();
    const existing = await this.prisma.block.findUnique({
      where: { blockerId_blockedId: { blockerId: userId, blockedId: targetId } },
    });
    const block = existing
      ? existing
      : await this.prisma.block.create({
          data: { blockerId: userId, blockedId: targetId },
        });
    await this.prisma.$transaction([
      this.prisma.friendRequest.deleteMany({
        where: {
          status: 'PENDING',
          OR: [
            { fromUserId: userId, toUserId: targetId },
            { fromUserId: targetId, toUserId: userId },
          ],
        },
      }),
      this.prisma.friendship.updateMany({
        where: {
          removedAt: null,
          OR: [
            { userAId: userId, userBId: targetId },
            { userAId: targetId, userBId: userId },
          ],
        },
        data: { removedAt: now },
      }),
    ]);
    return { id: block.id, userId: targetId, blockedAt: block.createdAt };
  }

  async unblock(userId: string, targetId: string): Promise<void> {
    await this.prisma.block.deleteMany({ where: { blockerId: userId, blockedId: targetId } });
  }

  async report(userId: string, dto: ReportDto) {
    if (dto.userId === userId) {
      throw badRequest('You cannot report yourself.', 'userId');
    }
    const target = await this.prisma.user.findUnique({ where: { id: dto.userId } });
    if (!target) throw notFound('User not found.');
    const report = await this.prisma.report.create({
      data: {
        reporterId: userId,
        reportedUserId: dto.userId,
        reason: dto.reason,
        note: dto.note && dto.note.length > 0 ? dto.note : null,
      },
    });
    return { id: report.id, status: report.status };
  }
}
