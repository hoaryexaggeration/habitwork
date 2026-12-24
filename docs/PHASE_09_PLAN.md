# Phase 09 — Challenges, social engagement and cloud backup plan

Branch: `phase-08-social` (new work stays uncommitted until the owner orders a commit).
Status: Implemented (uncommitted, not pushed). Slices 09A to 09J.

## Goal

Add server-backed social challenges, shared streaks, an activity feed, reactions
and in-app nudges. Then add the opt-in cloud backup and restore flow designed
in `docs/CLOUD_BACKUP_AND_RESTORE_DESIGN.md`.

All local features keep working with no account and no network. Local Allies
contacts stay separate from in-app friends and are never uploaded.

## Owner answers recorded before coding (2026-12-23)

1. Order: challenges and social first, then cloud backup and restore.
2. Stop after the chosen Phase 09 work (all slices below).
3. Git: commit phases 05 to 08 as four separate commits on four branches, push
   the branches only, do not change `main`. Done. No AI footer in commits.
4. Backend database for tests: local Docker PostgreSQL as in Phase 08. Keep
   `DATABASE_URL` ready for Neon later.
5. Navigation: the Social tab replaces the Review bottom tab. Review stays
   reachable from Home and Profile.
6. Challenges: a public list lets any signed-in user find and join a public
   challenge. Private challenges are invite-only for friends.
7. Streaks: show a group shared streak and a personal challenge streak for
   each participant.
8. Check-ins: server uses UTC dates. A participant can check in for today or
   yesterday, once per day, only inside an active challenge.
9. Nudges: in-app only. No push service and no new permission.
10. Cloud backup: include journal entries in the single backup snapshot when
    the user turns backup on.
11. Password reset: deferred. Document it as a release blocker for restore-based
    recovery.

## Phase 09A — Plan and API contract (docs only)

- Write this plan and `docs/PHASE_09_API_CONTRACT.md`.
- Record challenge rules, privacy rules, endpoints, error codes and test plan.
- No app or backend code in this slice.

## Phase 09B — Backend challenge schema and lifecycle

- Add Prisma models and one additive migration for `challenges`,
  `challenge_members`, `challenge_invites`, `challenge_check_ins`,
  `activity_events`, `event_reactions` and `nudges`.
- Endpoints: create, list mine, discover public, detail, invite friend,
  list incoming invites, accept/decline invite, join public, leave, delete as
  creator.
- Rules: creator is an active member from startDay (UTC date of creation).
  Challenge window is `startDay` to `startDay + durationDays - 1` in UTC.
  Public list shows active public challenges only. Private challenges are
  hidden from non-members and non-invitees. Invites need an active friendship.
  Blocked pairs cannot invite, join or see each other's activity.
- Tests: lifecycle, authorization, block rules, private visibility, public
  discovery, leave/delete, expired challenge.

## Phase 09C — Backend check-ins, streaks, feed, reactions and nudges

- Check-in endpoint: active member, active challenge, day is today or
  yesterday in UTC, within challenge window and not before joinDay. One row
  per member per day, safe to retry. Server stamps time.
- Server-computed streaks: personal streak per member and group shared streak
  (consecutive UTC days where every member active on that day checked in).
  Today stays pending until checked in, like the habit streak rule. Client
  never sends a streak or group total.
- Activity feed events for challenge created, joined, check-in and milestone.
  Feed is visible to challenge members and to friends for public challenges.
  Blocked users are hidden. Private data never enters the feed.
- Reactions: fixed set `THUMBS_UP`, `HEART`, `FLEX`, `CELEBRATE`; one reaction
  per user per event; change or remove.
- Nudges: sender and recipient must be active members of the same challenge.
  One nudge per sender, recipient and challenge per UTC day. Mark read.
- Rate limits: challenge/feed/nudge writes use the social write bucket.
- Tests: check-in validation, yesterday grace, duplicate safety, streak math
  (late join, leave), tampered client, feed privacy, block hiding, cross-user
  isolation, reactions, nudges, rate limit, auth required.

## Phase 09D — Android remote layer for challenges, feed and nudges

- Extend `SocialModels.kt`, `SocialRepository.kt`, `SocialDtos.kt`,
  `SocialApiClient.kt` and `RemoteSocialRepository.kt` with challenge, invite,
  check-in, feed, reaction and nudge calls. Reuse the existing token store and
  refresh path. No second client or secret.
- Tests with MockWebServer: request shapes, response parsing, streak and
  reaction mapping, 401 refresh, offline mapping, signed-out no-call.

## Phase 09E — Android Social UI and Review relocation

- Bottom tabs become Home, Planner, Focus, Social (Review removed from tabs).
  Review opens from Home and Profile cards/buttons.
- New `social/ui/SocialScreen.kt` and `SocialViewModel.kt` with sections:
  My challenges, Discover public, Invites, Feed, Nudges badge. Create
  challenge dialog with title, description, duration presets 7/21/30 and
  visibility.
- New challenge detail screen: participants with personal streaks, group
  streak, check-in for today/yesterday, invite friend, nudge, leave/delete,
  report/block actions. Feed cards show reactions and actions.
- Signed-out state with sign-in link. Loading, empty, offline and error states.
  No fake data.
- Tests: SocialViewModel tests for signed-out state, create/join/check-in,
  feed load, reactions, nudge read, error mapping.

## Phase 09F — Backend cloud backup endpoints

- Implement `docs/CLOUD_BACKUP_AND_RESTORE_DESIGN.md` sections 5 and 12 for the
  backend: `BackupSnapshot` model, additive migration, `GET/PUT/DELETE
  /backup`, `GET /backup/download`, 10 MB cap, JSON and table whitelist
  validation, revision check (`409 BACKUP_CHANGED`), SHA-256, own-user
  isolation, upload rate limit, cleanup on `DELETE /me`.
- Tests: first/next upload, conflict, overwrite after restore metadata, size
  and shape errors, exact download bytes and hash, delete idempotency, account
  delete cleanup, cross-user isolation, rate limit, auth required.

## Phase 09G — Android backup data layer

- New `domain/backup/BackupModels.kt`, `domain/repository/BackupRepository.kt`,
  `data/backup/BackupPayloadCodec.kt`, `RoomBackupDataSource.kt`,
  `BackupPreferences.kt`, `BackupApi.kt` and `RemoteBackupRepository.kt`.
- Snapshot has 18 backed-up tables, including journal; `accountability_contacts`
  and `reminder_state` are excluded; only completed or cancelled focus
  sessions. Row IDs kept. Restore validates every table and row before write
  and replaces data in one Room transaction, leaving excluded tables intact.
- Tests: round trip for every backed-up table, empty and populated; bad hash,
  bad row and newer schema rejected; restore replaces 18 tables and leaves
  Allies/social data; failed transaction rolls back; revision conflict and 409
  with matching SHA-256 success; preferences.

## Phase 09H — Android backup worker and automatic upload

- WorkManager worker + unique one-time upload 2 minutes after a change using
  Room `InvalidationTracker`, plus daily periodic fallback. Cancel on backup
  OFF, sign out and before restore. Worker checks signed-in user and that
  backup is ON for that user; retries network errors; stops on 401 and 409.
- Tests: worker skips when OFF or signed out; cancels on account switch; retry
  behavior; conflict stops auto upload; success clears dirty and stores
  revision.

## Phase 09I — Android backup/restore UI and Account updates

- Cloud backup card on Profile and row in Account. `backup/ui/BackupScreen.kt`,
  `RestoreScreen.kt`, `BackupViewModel.kt`.
- States and copy from the design: signed out, OFF, consent dialog, ON with
  status lines, conflict state, offline banner, delete cloud copy, upload
  screen, restore confirm/progress/done/error states.
- Reuse the existing Account sign-in screen with a note when opened from
  backup. Update Account privacy note and delete-account text. Update
  `docs/PRODUCT_SPECIFICATION.md` and `docs/PHASE_08_API_CONTRACT.md` to say
  data uploads only when cloud backup is ON.
- Tests: ViewModel state flows for consent, upload success/error, conflict,
  delete copy, restore confirm text field, sign-in return, signed-out state.

## Phase 09J — Verification, docs, audit and APK

- Run backend build and full backend tests (including new challenge and backup
  suites) against local PostgreSQL.
- Run full Android JVM tests and lint in Docker.
- Run `./build.sh` and verify the stable debug certificate and APK hash.
- Write `auditreport/PHASE_09_IMPLEMENTATION_AUDIT.md`, update
  `auditreport/README.md`, `docs/DEVELOPMENT_STATUS.md`, and mark plan slices
  done with verified results only.
- Give the owner manual phone test steps. State phone/device checks as NOT RUN.

## Completion status (2026-12-23)

All slices 09A to 09J are implemented in the working tree on `phase-08-social` and are not committed or pushed.

- **09A** — Done: plan, API contract and backup design docs written.
- **09B–09C** — Done: backend challenge, feed and nudge models, endpoints and rules. Verified by `backend/test/challenges.e2e-spec.ts`; full backend run: 5 suites, 41 tests passed against local PostgreSQL (`habitwork-pg-test`, port 55432).
- **09D–09E** — Done: Android remote challenge layer, Social tab, Challenge detail, Review relocation and Home/Profile Review entries. Verified by `ChallengeApiTest.kt` and the full Android test run.
- **09F** — Done: backend backup endpoints, raw snapshot bytes, conflict details, 10 MB cap, rate limit and cleanup. Verified by `backend/test/backup.e2e-spec.ts`.
- **09G–09I** — Done: Android backup data layer, worker, routes, Profile/Account updates, backup and restore screens. Verified by `BackupDataTest.kt` (10 tests), `BackupViewModelTest.kt` (7 tests) and the full Android run.
- **09J** — Done: full Android check passed (417 tests across 58 suites, 0 failed; lint 0 errors, 22 warnings). APK `dist/phase-09/habitwork-v9.apk` (v9, versionCode 90001, 20,681,027 bytes, SHA-256 `a3e9af14651efd0cd6ac7672d58240efa8b9d0b79997828e1b8c8abef9410c4a`). Stable debug certificate SHA-256 `0244c84e53d39178781f3e95f2b555da0a4f45582bd6e3913f06515fc2c7c433`. Audit written at `auditreport/PHASE_09_IMPLEMENTATION_AUDIT.md`.
- **Runtime verified** — Backend Docker Compose build/run passed: all 3 migrations applied to a fresh PostgreSQL 16 container and 19 live backup endpoint checks passed (logs `auditreport/phase09-docker-compose-up.log` and `auditreport/phase09-runtime-backup-check.log`). Neon setup guide added at `docs/NEON_DATABASE_SETUP.md`.
- **Not run** — Android device/emulator UI and phone checks: NOT RUN. Phase 09 changes are uncommitted and not pushed.

## Rules kept

- No `fallbackToDestructiveMigration`. No destructive database migration.
- Phase 09 adds Prisma/PostgreSQL tables and migrations only; Android Room
  schema stays at version 8.
- Never upload habit, task, journal, calendar, focus or review data unless the
  user turns cloud backup ON; challenge data contains no habit names, journal
  text or private history.
- No fake social data. Feature works offline only for local features.
- No commit, merge or push of Phase 09 changes without owner order.
- No AI-attribution footer in commit messages.
