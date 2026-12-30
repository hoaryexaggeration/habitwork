# Phase 10 API contract changes — sync and backup

Base path: `/api/v1`. All backup endpoints require a valid access token.
This document extends `docs/PHASE_09_API_CONTRACT.md`. Existing Phase 09 calls stay valid.

## Snapshot payload additions (schemaVersion 1, backward compatible)

The snapshot root object keeps `schemaVersion`, `createdAt`, `appVersion` and `tables`.
Two optional additions are allowed:

```json
{
  "schemaVersion": 1,
  "createdAt": "2026-12-24T10:00:00Z",
  "appVersion": "1.0.1",
  "tables": {
    "habits": [],
    "habit_schedules": [],
    "habit_completions": [],
    "habit_relapses": [],
    "streak_freezes": [],
    "habit_streak_snapshots": [],
    "habit_reminders": [],
    "tasks": [],
    "task_lists": [],
    "task_subtasks": [],
    "task_events": [],
    "day_reviews": [],
    "review_items": [],
    "review_templates": [],
    "calendar_events": [],
    "focus_sessions": [],
    "focus_presets": [],
    "journal_entries": []
  },
  "tombstones": [
    { "tableName": "habits", "rowKey": "12", "deletedAtEpochMillis": 1790000000000 }
  ]
}
```

Rules:
- Required table keys remain the Phase 09 set of 17 tables. `focus_presets` is an optional table key. Older snapshots without it are accepted and treated as an empty table.
- `habit_recurrences` stays accepted as an optional legacy table key for old snapshots, as in Phase 09.
- Unknown table keys are rejected with `422 BACKUP_INVALID`.
- `tombstones` is optional. When present it must be an array of objects with non-empty string `tableName`, non-empty string `rowKey` and non-negative integer `deletedAtEpochMillis`. Unknown fields inside an object are ignored. Any bad shape returns `422 BACKUP_INVALID`.
- The server stores the exact JSON bytes. It does not merge rows or tombstones.

## `PUT /backup` headers

| Header | Required | Rule |
|---|---|---|
| `X-Backup-Base-Revision` | Yes | Current local known revision. `0` when the client thinks no copy exists. |
| `X-Device-Label` | No | Device label, as Phase 09. |
| `X-Idempotency-Key` | No | Client-generated UUID for one pending snapshot upload. Reused on every retry of that upload. |

## Idempotency behavior on `PUT /backup`

The backup row stores the last idempotency key and the hash of the last snapshot bytes (`last_idempotency_key`, `last_idempotency_sha256`, added by an additive migration).

After validation (token, size, JSON shape, schema version, table and tombstone shape):

1. If `X-Idempotency-Key` is absent or blank: keep Phase 09 behavior.
2. If the stored `last_idempotency_key` equals the request key:
   - If the request snapshot SHA-256 equals `last_idempotency_sha256`, return `200` with the current metadata and the same revision. Do not write or bump the revision.
   - Else return `409 BACKUP_IDEMPOTENCY_CONFLICT` with error code `BACKUP_IDEMPOTENCY_CONFLICT` and message "This retry does not match the original upload."
3. Otherwise apply the normal base-revision check:
   - Base revision must equal current revision (`0` when no row), else `409 BACKUP_CHANGED` with `payloadSha256` and `revision`.
   - On success upsert with `revision = baseRevision + 1`, new payload, hash, size, labels and store the new idempotency key and hash.

The idempotency check runs before the base-revision check so a lost response retry returns success even though the revision already moved.

## Error codes added

| Status | Code | Meaning |
|---|---|---|
| 409 | `BACKUP_IDEMPOTENCY_CONFLICT` | Same idempotency key was used with different snapshot bytes. |
| 422 | `BACKUP_INVALID` | Also used for bad tombstones shape or bad table shape (existing code). |

All other codes stay as in Phase 09: `BACKUP_TOO_LARGE` (413), `BACKUP_CHANGED` (409), `BACKUP_NOT_FOUND` (404), `RATE_LIMITED` (429), auth errors.

## Unchanged endpoints

- `GET /backup` — metadata only.
- `GET /backup/download` — raw snapshot bytes and headers.
- `DELETE /backup` — idempotent `204`.
- `DELETE /me` — deletes the backup row (and its idempotency fields).
- Cross-user isolation: ownership comes only from the token.

## Backend migration

Additive Prisma migration `20261224000000_sync`:

```sql
ALTER TABLE "backup_snapshots" ADD COLUMN "last_idempotency_key" TEXT;
ALTER TABLE "backup_snapshots" ADD COLUMN "last_idempotency_sha256" TEXT;
```

No table drop, no column type change, no data loss.

## Android sync client contract

- Outbox and queue are local Room tables (database version 13). They are not sent as separate endpoints.
- One pending snapshot upload is represented by one `sync_queue` row with a stable idempotency key.
- `PUT /backup` sends `X-Idempotency-Key` equal to the queue key.
- On `200`, the client stores the new revision, clears dirty, clears queue and removes outbox events captured up to the upload start.
- On `409 BACKUP_CHANGED`, automatic upload stops and the UI asks for restore or overwrite.
- On `401`, automatic upload stops and the UI asks to sign in again.
- On `429`, `5xx` or offline, the client retries with backoff and keeps the same idempotency key.
- `GET /backup/download` restore validates hash, schema, every table and row shape, and tombstones before writing in one Room transaction.
