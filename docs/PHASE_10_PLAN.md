# Phase 10 — Offline sync and backup plan

Branch: `phase-10` (created from `follow_up` commit `5206bd3` after F0–F7 were committed).
Status: In progress.
Related: `prompts/phases/PHASE_10_SYNC.md`, `docs/CLOUD_BACKUP_AND_RESTORE_DESIGN.md`, `docs/PHASE_09_API_CONTRACT.md`, `docs/SYSTEM_ARCHITECTURE.md`, `docs/DATABASE_DESIGN.md`, `docs/PRODUCT_SPECIFICATION.md`.

## Owner answers recorded before coding (2026-12-24)

1. Sync model: **snapshot sync** (one cloud copy per account, full replace on restore, no per-row merge), extended with a durable transactional outbox, sync queue, idempotency keys, retry/backoff, server revisioning, deletion tombstones and explicit conflict choice.
2. Consent: **one explicit opt-in covers all progress**, including journal text and habit names. Sync is OFF by default. The consent dialog lists what uploads and what stays device-only.
3. Cross-phone recovery: a user who signs in on another phone must be able to recover every progress record from the account cloud copy.
4. Branch/APK naming: branch `phase-10`, APKs under `dist/phase-10/` as `v10`, `v10.01`, `v10.02`, ...
5. F0–F7 follow-up work was committed first on `follow_up` (`5206bd3`), then `phase-10` was created from that commit.

## Scope

Deliver reliable opt-in sync and cross-phone restore for local HabitWork data.

In scope:
- Durable Room-backed transactional outbox filled by SQLite triggers in the same transaction as local data changes.
- Durable Room sync queue with one coalesced snapshot upload job, stable idempotency key per pending upload, attempt count and next retry time.
- Retry with exponential backoff for network, rate-limit and server errors. Stop and surface state on 401/409.
- Server revisioning (existing `revision` / `X-Backup-Base-Revision`) plus idempotency handling on `PUT /backup`.
- Deletion tombstones for synced tables.
- Selective consent by one explicit opt-in covering all progress; clear device-only list.
- Local snapshot export to a file and restore from a file, in addition to cloud restore.
- Journal backup and restore coverage (deferred F10 item) and focus preset coverage.
- Local-first UI states: off, pending, offline, uploading, retry, conflict, session ended, never backed up, up to date, restore available.
- Cross-phone restore prompt after sign-in when local data is empty and a cloud copy exists.

Out of scope for this phase (documented follow-ups):
- Per-row / per-entity merge between two phones with different offline edits. Conflict choice stays restore cloud copy or overwrite cloud copy.
- Password reset (release blocker for restore-based recovery).
- End-to-end encryption.
- Push nudges.

## Data categories

### Synced (with explicit opt-in, one consent for all progress)
| Area | Synced tables / data |
|---|---|
| Habits | `habits`, `habit_schedules`, `habit_completions`, `habit_relapses`, `streak_freezes`, `habit_streak_snapshots`, `habit_reminders` |
| Tasks | `tasks`, `task_lists`, `task_subtasks`, `task_events` |
| Reviews | `day_reviews`, `review_items`, `review_templates` |
| Calendar | `calendar_events` |
| Focus | `focus_sessions` (only `COMPLETED` and `CANCELLED`), `focus_presets` |
| Journal | `journal_entries` |

### Device-only (never uploaded)
| Data | Reason |
|---|---|
| `accountability_contacts` (local Allies) | Holds another person's name and phone number. |
| `reminder_state` | Snooze and last-trigger times are tied to one phone. |
| `RUNNING` and `PAUSED` focus sessions | Cannot continue on another phone. |
| Account tokens, social profile/friends/challenges/feed | Tokens stay in Android Keystore; social data already lives on the server. |
| App settings in SharedPreferences | Not user progress. |
| Local sync bookkeeping (`sync_outbox`, `sync_queue`, `sync_tombstones`, `sync_control`) | Device transport state. |

## Conflict and deletion policy

- Conflict unit: the account cloud snapshot, split into the data categories above. Every synced category follows the same rule: **server copy is never overwritten silently**.
- When another phone uploaded first, the server returns `409 BACKUP_CHANGED`. The phone stops automatic upload and shows a conflict state with two explicit choices:
  1. Restore the cloud copy (phone data replaced after confirmation).
  2. Overwrite the cloud copy (after a second confirmation).
- No automatic merge. A lost response with the same snapshot SHA-256 is treated as success (existing rule).
- Deletions: SQLite delete triggers write a tombstone row `(tableName, rowKey, deletedAtEpochMillis)` and an outbox `DELETE` event. Snapshot payload includes a `tombstones` array. Restore replaces local tombstones from the snapshot. Because restore replaces all synced tables, deleted rows stay deleted on every phone.
- Social data remains server-authoritative under Phase 08/09 rules.

## Idempotency and retry policy

- Client queue row stores one `idempotencyKey` (UUID) for the pending snapshot upload. Every retry reuses the same key.
- Client sends `X-Idempotency-Key` on `PUT /backup`. Server stores the last key and snapshot hash with the backup row. A retry with the same key and same payload bytes returns `200` with current metadata and does not bump the revision. Same key with different bytes returns `409 BACKUP_IDEMPOTENCY_CONFLICT`.
- Requests without the header keep Phase 09 behavior.
- Client backoff: 15 s × 2^(attempt-1), capped at 5 minutes. WorkManager also uses exponential backoff and a connected-network constraint.
- Offline/rate-limited/server errors keep the queue row and retry. `401` stops work and marks session ended. `409` stops automatic upload and marks conflict. Restore cancels pending work.

## Phase 10 slices and to-do lists

### 10A — Plan, contracts and policies (docs only)
- [x] Write this plan with slices, decisions, policies and acceptance tests.
- [x] Write `docs/PHASE_10_API_CONTRACT.md` for idempotency, tombstones, focus presets and error codes.
- [x] Record branch base, owner answers and device-only list.
- [x] Build phase-10 baseline APK `v10`.

### 10B — Room schema v13, outbox, queue, tombstones and triggers
- [x] Add Room entities: `sync_outbox`, `sync_queue`, `sync_tombstones`, `sync_control`.
- [x] Add `SyncDao` and `RoomSyncStore`/data-source support for outbox count, queue CRUD, tombstones, capture control and drain.
- [x] Add explicit `MIGRATION_12_13` (non-destructive): create tables, default control row, install triggers. Bump Room to 13, export `13.json`.
- [x] Install the same triggers and control row for fresh databases through a Room callback.
- [x] Add focus presets to the backup snapshot tables as an optional table for old backups.
- [x] Tests: migration chain version 13, trigger capture on insert/update/delete, tombstone creation, capture disabled no-op, backup table count/focus presets round trip.
- [x] Build APK `v10.01`.

### 10C — Backend sync support
- [x] Add additive Prisma migration for idempotency fields on `backup_snapshots`.
- [x] Accept optional `tombstones` array and optional `focus_presets` table; keep rejecting unknown tables and bad shapes.
- [x] Handle `X-Idempotency-Key` on `PUT /backup` (dedupe same key + same bytes; conflict same key + different bytes).
- [x] Keep account delete cleanup, cross-user isolation, 10 MB cap, rate limit and 409 revision conflict.
- [x] Tests: idempotent retry, idempotency conflict, tombstones accepted/rejected, focus_presets accepted, missing header compatibility, existing backup suite.
- [x] Build check after backend-only slice: Android source unchanged, so the build reused `v10.01`.

### 10D — Android sync engine
- [x] Extend `BackupLocalDataSource` with outbox count, queue state, tombstones, capture control, clear/drain and max outbox id.
- [x] Update `BackupPayloadCodec` for optional tombstones and optional focus presets while staying compatible with schemaVersion 1 backups.
- [x] Update `RoomBackupDataSource.replaceTables` to replace tombstones and clear outbox/queue/control inside the restore transaction.
- [x] Update `BackupApi`/remote data source to send `X-Idempotency-Key` and map new conflict code.
- [x] Update `RemoteBackupRepository`: enable/disable capture, queue creation, stable idempotency key, backoff, drain on success, conflict/session/offline handling, restore cancels and clears sync state, delete resets queue.
- [x] Update worker/scheduler for retry/backoff.
- [x] Tests: outbox capture and drain, queue persistence across reopen, offline retry keeps queue, reconnect success drains, duplicate request reuses key, conflict stops auto upload, session expiry stops, logout cancels and disables capture, restore clears sync state and replaces tombstones, focus presets and journal round trip.
- [x] Build APK `v10.03`.

### 10E — Local snapshot export and import
- [x] Add `exportSnapshot()` and `importSnapshot(raw)` to backup repository using the same codec and restore transaction.
- [x] Add UI actions on Cloud backup screen: export backup file and import backup file (SAF), with replace confirmation and post-import reminder reschedule.
- [x] Tests: file export/import round trip with journal, focus presets and tombstones; invalid/damaged file rejected before write; import cancels auto upload and leaves backup off.
- [x] Build APK `v10.03`.

### 10F — Local-first UI states and cross-phone restore prompt
- [x] Extend repository/ViewModel with pending change count and queue retry state.
- [x] Show status lines: pending count, retrying, offline waiting, uploading, session paused, conflict, up to date.
- [x] Update consent text and "What is backed up" copy to include focus presets and explicit journal upload.
- [x] Add restore prompt on Profile/Home after sign-in when local data is empty and a cloud copy exists.
- [x] Tests: ViewModel state flows for pending/retry/offline/conflict/restore prompt, repository pending count.
- [x] Build APK `v10.04`.

### 10G — Final verification, docs, audit and APK
- [x] Run full Android JVM unit tests in Docker.
- [x] Run `:app:lintDebug` in Docker (report if environment blocks it).
- [x] Run backend build and full backend tests against local PostgreSQL.
- [x] Build final APK with `./build.sh` on `phase-10` and record version, size and certificate. Final: `v10.05` (versionCode 100006, 20,787,671 bytes).
- [x] Update `docs/DEVELOPMENT_STATUS.md`, `docs/FOLLOW_UP_PLAN.md`, `docs/PRODUCT_SPECIFICATION.md`, `docs/PHASE_08_API_CONTRACT.md` as needed with verified results only.
- [x] Write `auditreport/PHASE_10_IMPLEMENTATION_AUDIT.md` and update `auditreport/README.md`.
- [x] List manual phone test steps. State phone/device checks as NOT RUN.

## Acceptance test plan

Android unit tests:
- Airplane mode: local writes succeed; outbox captures events; worker returns retry; reconnect upload clears outbox and queue.
- Duplicate request: retry after lost response reuses idempotency key; server duplicate returns same revision.
- Process kill: outbox and queue survive database close/reopen.
- Partial failure: failed restore rolls back all tables and sync state.
- Multi-device edits: second phone upload gets conflict; no silent overwrite; explicit overwrite works.
- Account logout: work cancelled, capture disabled, queue cleared, no upload while signed out.
- Backup restore: all synced tables restored (including journal and focus presets), device-only tables kept, tombstones replaced, reminders rescheduled.
- Data deletion: delete trigger creates tombstone and outbox event; restore removes deleted rows; account delete removes cloud copy.

Backend tests (local PostgreSQL):
- Auth required on all backup endpoints.
- Idempotent retry with same key and same bytes returns current revision.
- Same key with different bytes returns `409 BACKUP_IDEMPOTENCY_CONFLICT`.
- Request without idempotency header still works as Phase 09.
- Tombstones array accepted and validated; bad shape rejected.
- `focus_presets` accepted; old snapshots without it still accepted; unknown table rejected.
- Account delete cleans up backup and idempotency fields.
- Cross-user isolation and rate limit unchanged.

Manual phone checklist (two devices if possible):
1. Fresh install: backup OFF by default; no backup network call.
2. Sign in, turn on backup, read consent listing all progress including journal, confirm, upload.
3. Create habit, task, journal entry, focus preset, completed focus session, review and calendar event; wait for automatic upload.
4. Install on phone 2, sign in, open restore prompt, restore; confirm every progress record is present.
5. Confirm local Allies contacts are not restored and reminder snooze state is not carried.
6. Confirm reminders ring after restore.
7. Turn on backup on phone 2, change data on phone 1; confirm conflict and explicit choice.
8. Airplane mode: keep using app, confirm pending count, reconnect and confirm upload.
9. Export backup file, install fresh, import file, confirm data restored.
10. Sign out and sign in as another account; confirm cloud copy is not shown and backup starts OFF.
11. Delete cloud copy; confirm restore disabled. Delete account; confirm cloud copy removed and local data stays.
12. Visual review of consent, status states, export/import dialogs and restore prompt.

## Rules kept
- No `fallbackToDestructiveMigration()`. No destructive Room migration.
- Existing rows and legacy tables are preserved.
- No upload without explicit opt-in. No silent journal or habit data upload.
- No new Android permission for this phase (SAF file pickers need no storage permission).
- Do not commit, merge or push Phase 10 changes without owner order.
