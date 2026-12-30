import { Injectable } from '@nestjs/common';
import { createHash } from 'crypto';
import { PrismaService } from '../prisma/prisma.service';
import {
  backupChanged,
  backupIdempotencyConflict,
  backupInvalid,
  backupNotFound,
  backupTooLarge,
  badRequest,
} from '../common/errors';

export const BACKUP_TABLES = [
  'habits',
  'habit_schedules',
  'habit_completions',
  'habit_relapses',
  'streak_freezes',
  'habit_streak_snapshots',
  'habit_reminders',
  'tasks',
  'task_lists',
  'task_subtasks',
  'task_events',
  'day_reviews',
  'review_items',
  'review_templates',
  'calendar_events',
  'focus_sessions',
  'journal_entries',
] as const;

const ALLOWED_TABLES = new Set<string>([
  ...BACKUP_TABLES,
  'habit_recurrences',
  'focus_presets',
]);
export const MAX_BACKUP_BYTES = 10 * 1024 * 1024;
const SUPPORTED_SCHEMA_VERSION = 1;

@Injectable()
export class BackupService {
  constructor(private readonly prisma: PrismaService) {}

  private meta(row: {
    revision: number;
    schemaVersion: number;
    appVersion: string | null;
    sizeBytes: number;
    updatedAt: Date;
    deviceLabel: string | null;
  }) {
    return {
      exists: true,
      revision: row.revision,
      schemaVersion: row.schemaVersion,
      appVersion: row.appVersion,
      sizeBytes: row.sizeBytes,
      updatedAt: row.updatedAt,
      deviceLabel: row.deviceLabel,
    };
  }

  async metadata(userId: string) {
    const row = await this.prisma.backupSnapshot.findUnique({ where: { userId } });
    if (!row) return { exists: false };
    return this.meta(row);
  }

  private parseBaseRevision(raw: string | undefined): number {
    if (raw === undefined || raw === '') {
      throw badRequest('X-Backup-Base-Revision header is required.', 'X-Backup-Base-Revision');
    }
    if (!/^\d+$/.test(raw.trim())) {
      throw badRequest('X-Backup-Base-Revision must be a non-negative integer.', 'X-Backup-Base-Revision');
    }
    const value = Number(raw.trim());
    if (!Number.isSafeInteger(value)) {
      throw badRequest('X-Backup-Base-Revision must be a non-negative integer.', 'X-Backup-Base-Revision');
    }
    return value;
  }

  private validateSnapshot(raw: Buffer): {
    schemaVersion: number;
    appVersion: string | null;
  } {
    let parsed: unknown;
    try {
      parsed = JSON.parse(raw.toString('utf8'));
    } catch {
      throw backupInvalid('HabitWork could not prepare this backup. The cloud copy did not change.');
    }
    if (parsed === null || typeof parsed !== 'object' || Array.isArray(parsed)) {
      throw backupInvalid('HabitWork could not prepare this backup. The cloud copy did not change.');
    }
    const root = parsed as Record<string, unknown>;
    if (!('schemaVersion' in root) || !('tables' in root)) {
      throw backupInvalid('HabitWork could not prepare this backup. The cloud copy did not change.');
    }
    const schemaVersion = root.schemaVersion;
    if (typeof schemaVersion !== 'number' || !Number.isInteger(schemaVersion)) {
      throw backupInvalid('schemaVersion must be an integer.');
    }
    if (schemaVersion !== SUPPORTED_SCHEMA_VERSION) {
      throw backupInvalid('This backup needs a newer app version.');
    }
    const tables = root.tables;
    if (tables === null || typeof tables !== 'object' || Array.isArray(tables)) {
      throw backupInvalid('tables must be an object.');
    }
    const tableObject = tables as Record<string, unknown>;
    const keys = Object.keys(tableObject);
    for (const key of keys) {
      if (!ALLOWED_TABLES.has(key)) {
        throw backupInvalid(`Unknown table in backup: ${key}.`);
      }
      if (!Array.isArray(tableObject[key])) {
        throw backupInvalid(`Table ${key} must be an array.`);
      }
    }
    for (const required of BACKUP_TABLES) {
      if (!(required in tableObject)) {
        throw backupInvalid(`Backup is missing table: ${required}.`);
      }
    }
    if ('tombstones' in root && root.tombstones !== undefined) {
      const tombstones = root.tombstones;
      if (!Array.isArray(tombstones)) {
        throw backupInvalid('tombstones must be an array.');
      }
      for (const item of tombstones) {
        if (item === null || typeof item !== 'object' || Array.isArray(item)) {
          throw backupInvalid('Each tombstone must be an object.');
        }
        const tombstone = item as Record<string, unknown>;
        if (typeof tombstone.tableName !== 'string' || tombstone.tableName.trim() === '') {
          throw backupInvalid('Tombstone tableName must be a non-empty string.');
        }
        if (!ALLOWED_TABLES.has(tombstone.tableName)) {
          throw backupInvalid(`Unknown table in tombstones: ${tombstone.tableName}.`);
        }
        if (typeof tombstone.rowKey !== 'string' || tombstone.rowKey.trim() === '') {
          throw backupInvalid('Tombstone rowKey must be a non-empty string.');
        }
        if (
          typeof tombstone.deletedAtEpochMillis !== 'number' ||
          !Number.isInteger(tombstone.deletedAtEpochMillis) ||
          tombstone.deletedAtEpochMillis < 0
        ) {
          throw backupInvalid('Tombstone deletedAtEpochMillis must be a non-negative integer.');
        }
      }
    }
    const appVersion =
      typeof root.appVersion === 'string' && root.appVersion.trim().length > 0
        ? root.appVersion.trim().slice(0, 64)
        : null;
    return { schemaVersion, appVersion };
  }

  async upload(
    userId: string,
    rawBody: Buffer | undefined,
    baseRevisionHeader: string | undefined,
    deviceLabelHeader: string | undefined,
    idempotencyKeyHeader?: string,
  ) {
    const raw = rawBody ?? Buffer.alloc(0);
    if (raw.length > MAX_BACKUP_BYTES) {
      throw backupTooLarge();
    }
    const { schemaVersion, appVersion } = this.validateSnapshot(raw);
    const baseRevision = this.parseBaseRevision(baseRevisionHeader);
    const sha256 = createHash('sha256').update(raw).digest('hex');
    const payload = new Uint8Array(raw);
    const deviceLabel = deviceLabelHeader?.trim() ? deviceLabelHeader.trim().slice(0, 100) : null;
    const idempotencyKey = idempotencyKeyHeader?.trim() || null;

    const result = await this.prisma.$transaction(async (tx) => {
      const existing = await tx.backupSnapshot.findUnique({ where: { userId } });
      if (existing && idempotencyKey && existing.lastIdempotencyKey === idempotencyKey) {
        if (existing.payloadSha256 === sha256) {
          return existing;
        }
        throw backupIdempotencyConflict();
      }
      const currentRevision = existing?.revision ?? 0;
      if (currentRevision !== baseRevision) {
        throw backupChanged(existing?.payloadSha256 ?? '', currentRevision);
      }
      const newRevision = baseRevision + 1;
      const row = await tx.backupSnapshot.upsert({
        where: { userId },
        update: {
          revision: newRevision,
          schemaVersion,
          appVersion,
          payload,
          payloadSha256: sha256,
          sizeBytes: raw.length,
          deviceLabel,
          lastIdempotencyKey: idempotencyKey,
          lastIdempotencySha256: idempotencyKey ? sha256 : null,
        },
        create: {
          userId,
          revision: newRevision,
          schemaVersion,
          appVersion,
          payload,
          payloadSha256: sha256,
          sizeBytes: raw.length,
          deviceLabel,
          lastIdempotencyKey: idempotencyKey,
          lastIdempotencySha256: idempotencyKey ? sha256 : null,
        },
      });
      return row;
    });
    return this.meta(result);
  }

  async download(userId: string) {
    const row = await this.prisma.backupSnapshot.findUnique({ where: { userId } });
    if (!row) throw backupNotFound();
    return row;
  }

  async remove(userId: string): Promise<void> {
    await this.prisma.backupSnapshot.deleteMany({ where: { userId } });
  }
}
