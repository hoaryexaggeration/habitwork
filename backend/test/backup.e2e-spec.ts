import { INestApplication } from '@nestjs/common';
import { createHash } from 'crypto';
import request from 'supertest';
import { createTestApp } from '../src/test-app';
import { PrismaService } from '../src/prisma/prisma.service';
import { RateLimitService } from '../src/common/rate-limit.service';
import { BACKUP_TABLES, MAX_BACKUP_BYTES } from '../src/backup/backup.service';
import { auth, cleanDb, register, TestUser, resetEnv } from './helpers';

resetEnv();

function snapshot(options: {
  schemaVersion?: unknown;
  appVersion?: string | null;
  tables?: Record<string, unknown>;
  omitTable?: string;
  extraTable?: boolean;
  journalText?: string;
  tombstones?: unknown;
} = {}): string {
  const tables: Record<string, unknown> = {};
  for (const name of BACKUP_TABLES) {
    tables[name] = [];
  }
  if (options.journalText !== undefined) {
    tables.journal_entries = [{ id: 1, day_key: '2026-12-23', text: options.journalText }];
  }
  if (options.omitTable) delete tables[options.omitTable];
  if (options.extraTable) tables.unknown_table = [];
  if (options.tables) Object.assign(tables, options.tables);
  const root: Record<string, unknown> = {
    schemaVersion: options.schemaVersion === undefined ? 1 : options.schemaVersion,
    createdAt: '2026-12-23T12:00:00.000Z',
  };
  if (options.appVersion !== null) root.appVersion = options.appVersion ?? '1.0.1';
  if (options.tombstones !== undefined) root.tombstones = options.tombstones;
  root.tables = tables;
  return JSON.stringify(root);
}

function sha256(raw: string | Buffer): string {
  return createHash('sha256').update(raw).digest('hex');
}

function binaryParser(res: any, callback: (err: Error | null, body: Buffer) => void) {
  const chunks: Buffer[] = [];
  res.on('data', (chunk: Buffer) => chunks.push(Buffer.from(chunk)));
  res.on('end', () => callback(null, Buffer.concat(chunks)));
}

async function upload(
  app: INestApplication,
  user: TestUser,
  raw: string,
  baseRevision: number | string | undefined,
  deviceLabel?: string,
  idempotencyKey?: string,
) {
  let req = request(app.getHttpServer())
    .put('/api/v1/backup')
    .set(auth(user))
    .set('Content-Type', 'application/json');
  if (baseRevision !== undefined) req = req.set('X-Backup-Base-Revision', String(baseRevision));
  if (deviceLabel !== undefined) req = req.set('X-Device-Label', deviceLabel);
  if (idempotencyKey !== undefined) req = req.set('X-Idempotency-Key', idempotencyKey);
  return req.send(raw);
}

describe('Cloud backup', () => {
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

  it('requires auth for every backup endpoint', async () => {
    await request(app.getHttpServer()).get('/api/v1/backup').expect(401);
    await request(app.getHttpServer())
      .put('/api/v1/backup')
      .set('Content-Type', 'application/json')
      .set('X-Backup-Base-Revision', '0')
      .send(snapshot())
      .expect(401);
    await request(app.getHttpServer()).get('/api/v1/backup/download').expect(401);
    await request(app.getHttpServer()).delete('/api/v1/backup').expect(401);
  });

  it('uploads, reports metadata, downloads exact bytes and checks revision conflicts', async () => {
    const alice = await register(app);
    const firstRaw = snapshot({ journalText: 'First entry' });
    const firstHash = sha256(firstRaw);

    const emptyMeta = await request(app.getHttpServer())
      .get('/api/v1/backup')
      .set(auth(alice))
      .expect(200);
    expect(emptyMeta.body).toEqual({ exists: false });

    const first = await upload(app, alice, firstRaw, 0, 'Pixel 9');
    expect(first.status).toBe(200);
    expect(first.body.exists).toBe(true);
    expect(first.body.revision).toBe(1);
    expect(first.body.schemaVersion).toBe(1);
    expect(first.body.appVersion).toBe('1.0.1');
    expect(first.body.sizeBytes).toBe(Buffer.byteLength(firstRaw));
    expect(first.body.deviceLabel).toBe('Pixel 9');
    expect(first.body.updatedAt).toBeTruthy();

    const meta = await request(app.getHttpServer())
      .get('/api/v1/backup')
      .set(auth(alice))
      .expect(200);
    expect(meta.body.revision).toBe(1);
    expect(meta.body.sizeBytes).toBe(Buffer.byteLength(firstRaw));

    const download = await request(app.getHttpServer())
      .get('/api/v1/backup/download')
      .set(auth(alice))
      .buffer(true)
      .parse(binaryParser as any)
      .expect(200);
    const downloaded: Buffer = download.body;
    expect(Buffer.isBuffer(downloaded)).toBe(true);
    expect(downloaded.equals(Buffer.from(firstRaw, 'utf8'))).toBe(true);
    expect(download.headers['x-backup-revision']).toBe('1');
    expect(download.headers['x-backup-sha256']).toBe(firstHash);
    expect(download.headers['x-backup-updated-at']).toBe(meta.body.updatedAt);
    expect(download.headers['x-device-label']).toBe('Pixel 9');

    // A stale base revision fails, does not overwrite, and returns the stored hash.
    const conflict = await upload(app, alice, snapshot({ journalText: 'Stale' }), 0);
    expect(conflict.status).toBe(409);
    expect(conflict.body.error.code).toBe('BACKUP_CHANGED');
    expect(conflict.body.error.payloadSha256).toBe(firstHash);
    expect(conflict.body.error.revision).toBe(1);
    const afterConflict = await request(app.getHttpServer())
      .get('/api/v1/backup')
      .set(auth(alice))
      .expect(200);
    expect(afterConflict.body.revision).toBe(1);

    // After reading metadata, the client can replace the copy.
    const secondRaw = snapshot({ journalText: 'Second entry' });
    const second = await upload(app, alice, secondRaw, afterConflict.body.revision);
    expect(second.status).toBe(200);
    expect(second.body.revision).toBe(2);
    expect(second.body.deviceLabel).toBeNull();
    expect(second.body.sizeBytes).toBe(Buffer.byteLength(secondRaw));
    const download2 = await request(app.getHttpServer())
      .get('/api/v1/backup/download')
      .set(auth(alice))
      .buffer(true)
      .parse(binaryParser as any)
      .expect(200);
    expect(download2.body.equals(Buffer.from(secondRaw, 'utf8'))).toBe(true);
    expect(download2.headers['x-backup-sha256']).toBe(sha256(secondRaw));
  });

  it('deduplicates idempotent retries and rejects a key reused with different bytes', async () => {
    const alice = await register(app);
    const firstRaw = snapshot({ journalText: 'Idempotent entry' });
    const first = await upload(app, alice, firstRaw, 0, 'Pixel 9', 'retry-key-1');
    expect(first.status).toBe(200);
    expect(first.body.revision).toBe(1);

    // Lost-response retry: same key and same bytes, even with a stale base revision, returns current metadata.
    const retry = await upload(app, alice, firstRaw, 0, 'Pixel 9', 'retry-key-1');
    expect(retry.status).toBe(200);
    expect(retry.body.revision).toBe(1);
    expect(retry.body.sizeBytes).toBe(Buffer.byteLength(firstRaw));

    // Same key with different bytes is an idempotency conflict, not a silent overwrite.
    const different = await upload(app, alice, snapshot({ journalText: 'Different' }), 1, 'Pixel 9', 'retry-key-1');
    expect(different.status).toBe(409);
    expect(different.body.error.code).toBe('BACKUP_IDEMPOTENCY_CONFLICT');

    // A new key still needs the current base revision.
    const stale = await upload(app, alice, snapshot({ journalText: 'Next' }), 0, 'Pixel 9', 'retry-key-2');
    expect(stale.status).toBe(409);
    expect(stale.body.error.code).toBe('BACKUP_CHANGED');
    const next = await upload(app, alice, snapshot({ journalText: 'Next' }), 1, 'Pixel 9', 'retry-key-2');
    expect(next.status).toBe(200);
    expect(next.body.revision).toBe(2);

    // A request without the header keeps Phase 09 behavior.
    const noHeader = await upload(app, alice, snapshot({ journalText: 'No header' }), 2);
    expect(noHeader.status).toBe(200);
    expect(noHeader.body.revision).toBe(3);
    const oldKeyNow = await upload(app, alice, firstRaw, 0, 'Pixel 9', 'retry-key-1');
    expect(oldKeyNow.status).toBe(409);
    expect(oldKeyNow.body.error.code).toBe('BACKUP_CHANGED');
  });

  it('accepts tombstones and focus presets and rejects bad tombstone shapes', async () => {
    const alice = await register(app);
    const withPresets = snapshot({
      tables: {
        focus_presets: [
          {
            id: 1,
            title: 'Deep work',
            kind: 'POMODORO',
            focusSeconds: 1500,
            breakSeconds: 300,
            rounds: 4,
            createdAtEpochMillis: 1,
          },
        ],
      },
      tombstones: [
        { tableName: 'habits', rowKey: '12', deletedAtEpochMillis: 1790000000000 },
        { tableName: 'habit_recurrences', rowKey: '3', deletedAtEpochMillis: 0 },
      ],
    });
    const ok = await upload(app, alice, withPresets, 0);
    expect(ok.status).toBe(200);
    expect(ok.body.revision).toBe(1);

    const base = snapshot({ tables: { focus_presets: [] } });
    expect((await upload(app, alice, base, 1)).status).toBe(200);

    const notArray = snapshot({ tombstones: {} });
    const badArray = await upload(app, alice, notArray, 2);
    expect(badArray.status).toBe(422);
    expect(badArray.body.error.code).toBe('BACKUP_INVALID');

    const badItem = snapshot({ tombstones: [{ tableName: 'habits', rowKey: '1' }] });
    expect((await upload(app, alice, badItem, 2)).status).toBe(422);

    const unknownTable = snapshot({
      tombstones: [{ tableName: 'unknown_table', rowKey: '1', deletedAtEpochMillis: 1 }],
    });
    expect((await upload(app, alice, unknownTable, 2)).status).toBe(422);

    const negativeTime = snapshot({
      tombstones: [{ tableName: 'habits', rowKey: '1', deletedAtEpochMillis: -1 }],
    });
    expect((await upload(app, alice, negativeTime, 2)).status).toBe(422);
  });

  it('validates base revision header, JSON, schema version and table whitelist', async () => {
    const alice = await register(app);

    const missingBase = await upload(app, alice, snapshot(), undefined);
    expect(missingBase.status).toBe(400);
    expect(missingBase.body.error.code).toBe('VALIDATION_ERROR');
    expect((await upload(app, alice, snapshot(), 'abc')).status).toBe(400);
    expect((await upload(app, alice, snapshot(), '-1')).status).toBe(400);

    const badJson = await upload(app, alice, '{"schemaVersion":1,"tables":', 0);
    expect(badJson.status).toBe(422);
    expect(badJson.body.error.code).toBe('BACKUP_INVALID');

    const arrayBody = await upload(app, alice, '[]', 0);
    expect(arrayBody.status).toBe(422);

    const missingFields = await upload(app, alice, '{"title":"x"}', 0);
    expect(missingFields.status).toBe(422);

    const newer = await upload(app, alice, snapshot({ schemaVersion: 2 }), 0);
    expect(newer.status).toBe(422);
    expect(newer.body.error.code).toBe('BACKUP_INVALID');
    expect(newer.body.error.message).toContain('newer');

    const badSchemaType = await upload(app, alice, snapshot({ schemaVersion: '1' }), 0);
    expect(badSchemaType.status).toBe(422);

    const unknownTable = await upload(app, alice, snapshot({ extraTable: true }), 0);
    expect(unknownTable.status).toBe(422);
    expect(unknownTable.body.error.code).toBe('BACKUP_INVALID');

    const missingTable = await upload(app, alice, snapshot({ omitTable: 'journal_entries' }), 0);
    expect(missingTable.status).toBe(422);

    // Reset the upload limiter so more validation checks can run in this test.
    app.get(RateLimitService).reset();

    const notArray = await upload(app, alice, snapshot({ tables: { tasks: {} } }), 0);
    expect(notArray.status).toBe(422);

    // Nothing was stored by the rejected uploads.
    const meta = await request(app.getHttpServer())
      .get('/api/v1/backup')
      .set(auth(alice))
      .expect(200);
    expect(meta.body).toEqual({ exists: false });

    // appVersion is optional.
    const noVersion = await upload(app, alice, snapshot({ appVersion: null }), 0);
    expect(noVersion.status).toBe(200);
    expect(noVersion.body.appVersion).toBeNull();
  });

  it('rejects snapshots over 10 MB and keeps the previous copy', async () => {
    const alice = await register(app);
    const good = await upload(app, alice, snapshot({ journalText: 'keep' }), 0);
    expect(good.status).toBe(200);

    const tooLargeRaw = snapshot({ journalText: 'x'.repeat(MAX_BACKUP_BYTES + 10) });
    expect(Buffer.byteLength(tooLargeRaw)).toBeGreaterThan(MAX_BACKUP_BYTES);
    const tooLarge = await upload(app, alice, tooLargeRaw, 1);
    expect(tooLarge.status).toBe(413);
    expect(tooLarge.body.error.code).toBe('BACKUP_TOO_LARGE');

    const meta = await request(app.getHttpServer())
      .get('/api/v1/backup')
      .set(auth(alice))
      .expect(200);
    expect(meta.body.revision).toBe(1);
    expect(meta.body.sizeBytes).toBe(Buffer.byteLength(snapshot({ journalText: 'keep' })));
  });

  it('deletes idempotently and reports 404 download after delete', async () => {
    const alice = await register(app);
    await upload(app, alice, snapshot(), 0).then((r) => expect(r.status).toBe(200));

    await request(app.getHttpServer())
      .delete('/api/v1/backup')
      .set(auth(alice))
      .expect(204);
    const meta = await request(app.getHttpServer())
      .get('/api/v1/backup')
      .set(auth(alice))
      .expect(200);
    expect(meta.body).toEqual({ exists: false });

    const missing = await request(app.getHttpServer())
      .get('/api/v1/backup/download')
      .set(auth(alice))
      .expect(404);
    expect(missing.body.error.code).toBe('BACKUP_NOT_FOUND');

    await request(app.getHttpServer())
      .delete('/api/v1/backup')
      .set(auth(alice))
      .expect(204);
  });

  it('isolates backups between users for metadata, download, delete and upload', async () => {
    const alice = await register(app);
    const bob = await register(app);
    const aliceRaw = snapshot({ journalText: 'Alice private journal' });
    const aliceUpload = await upload(app, alice, aliceRaw, 0, 'Alice phone');
    expect(aliceUpload.status).toBe(200);
    const aliceHash = sha256(aliceRaw);

    const bobMeta = await request(app.getHttpServer())
      .get('/api/v1/backup')
      .set(auth(bob))
      .expect(200);
    expect(bobMeta.body).toEqual({ exists: false });

    const bobDownload = await request(app.getHttpServer())
      .get('/api/v1/backup/download')
      .set(auth(bob))
      .expect(404);
    expect(bobDownload.body.error.code).toBe('BACKUP_NOT_FOUND');

    const bobDelete = await request(app.getHttpServer())
      .delete('/api/v1/backup')
      .set(auth(bob))
      .expect(204);

    const aliceAfter = await request(app.getHttpServer())
      .get('/api/v1/backup')
      .set(auth(alice))
      .expect(200);
    expect(aliceAfter.body.revision).toBe(1);
    const aliceDownload = await request(app.getHttpServer())
      .get('/api/v1/backup/download')
      .set(auth(alice))
      .buffer(true)
      .parse(binaryParser as any)
      .expect(200);
    expect(aliceDownload.headers['x-backup-sha256']).toBe(aliceHash);
    expect(aliceDownload.body.equals(Buffer.from(aliceRaw, 'utf8'))).toBe(true);
    expect(aliceDownload.body.toString('utf8')).toContain('Alice private journal');

    // Bob has his own copy and cannot collide with Alice's revision.
    const bobRaw = snapshot({ journalText: 'Bob journal' });
    const bobUpload = await upload(app, bob, bobRaw, 0);
    expect(bobUpload.status).toBe(200);
    expect(bobUpload.body.revision).toBe(1);
    const aliceStill = await request(app.getHttpServer())
      .get('/api/v1/backup')
      .set(auth(alice))
      .expect(200);
    expect(aliceStill.body.revision).toBe(1);
  });

  it('removes the cloud backup when the account is deleted', async () => {
    const alice = await register(app);
    await upload(app, alice, snapshot({ journalText: 'Delete me' }), 0).then((r) =>
      expect(r.status).toBe(200),
    );
    expect(await prisma.backupSnapshot.count({ where: { userId: alice.id } })).toBe(1);

    await request(app.getHttpServer())
      .delete('/api/v1/me')
      .set(auth(alice))
      .send({ password: alice.password, confirm: 'DELETE' })
      .expect(204);
    expect(await prisma.backupSnapshot.count({ where: { userId: alice.id } })).toBe(0);
  });

  it('rate limits backup uploads with Retry-After', async () => {
    const alice = await register(app);
    process.env.RATE_LIMIT_BACKUP_PER_MINUTE = '2';
    try {
      app.get(RateLimitService).reset();
      const first = await upload(app, alice, snapshot({ journalText: 'one' }), 0);
      expect(first.status).toBe(200);
      const second = await upload(app, alice, snapshot({ journalText: 'two' }), 1);
      expect(second.status).toBe(200);
      const third = await upload(app, alice, snapshot({ journalText: 'three' }), 2);
      expect(third.status).toBe(429);
      expect(third.body.error.code).toBe('RATE_LIMITED');
      expect(Number(third.headers['retry-after'])).toBeGreaterThan(0);
    } finally {
      delete process.env.RATE_LIMIT_BACKUP_PER_MINUTE;
    }
  });
});
