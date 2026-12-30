# Cloud backup and restore design

Status: draft for owner review. Not implemented.
Scope: opt-in backup of local HabitWork data to the backend (PostgreSQL on Neon), plus restore on a new or reset phone.
Related: `docs/PHASE_08_API_CONTRACT.md`, `docs/UI_UX_GUIDELINES.md`, `docs/PRODUCT_SPECIFICATION.md`.

## 1. Goal

A signed-in user can turn on cloud backup. The app uploads one complete snapshot of local data to the backend. On another phone, the same user signs in and restores that snapshot. The user must know the email and password of the account. Another account cannot see, restore or delete the backup.

This change replaces the Phase 08 rule "never upload habit, task, journal, calendar, focus or review data" with: **never upload this data unless the user turns on cloud backup**.

## 2. Defaults chosen for review

| Topic | Choice |
|---|---|
| Default state | OFF. Every account and every phone starts with backup OFF. |
| Account | Backup needs a signed-in account. No account means no cloud backup. |
| Data scope | Full snapshot of the 18 backed-up Room tables (section 3). |
| Snapshot count | One latest snapshot per account. No history list. |
| Restore rule | Restore always replaces local backed-up data with the cloud copy. No merge. Restore is never automatic. |
| Multiple phones | Only one phone should back up at a time. A revision check blocks silent overwrite. |
| Upload trigger | Manual "Back up now", plus automatic upload 2 minutes after a local change, plus a daily retry while backup is ON. |
| Network | Any connected network. No Wi-Fi-only setting in v1. |
| Size limit | 10 MB per snapshot (JSON, uncompressed). |
| Encryption | HTTPS in transit, account auth, database encryption at rest. Not end-to-end encrypted. |
| New phone | Sign in, restore, then turn backup ON again. Restore does not turn backup ON. |
| Account delete | Deletes the cloud copy with the account. |

## 3. What is backed up

Backed up (18 Room tables, `AppDatabase` version stays 8):

| Area | Tables |
|---|---|
| Habits | `habits`, `habit_recurrences`, `habit_schedules`, `habit_completions`, `habit_relapses`, `streak_freezes`, `habit_streak_snapshots`, `habit_reminders` |
| Tasks | `tasks`, `task_lists`, `task_subtasks`, `task_events` |
| Reviews | `day_reviews`, `review_items`, `review_templates` |
| Calendar | `calendar_events` |
| Focus | `focus_sessions` (only `COMPLETED` and `CANCELLED` rows) |
| Journal | `journal_entries` |

Not backed up:

| Data | Reason |
|---|---|
| `accountability_contacts` (local Allies) | The rows hold another person's name and phone number. They stay on the phone. In-app friends are not affected because they live on the server. |
| `reminder_state` | Snooze and last-trigger times are tied to one phone. |
| `RUNNING` and `PAUSED` focus sessions | They cannot continue on another phone. |
| Account, tokens, social data | Profile, friends, requests, blocks and privacy already live on the server. Tokens never leave the phone keystore. |
| App settings in SharedPreferences | Not user progress. Can be added later if needed. |

The backup consent text must list what is backed up and what stays on the phone. The "What is backed up" row on the Backup screen shows the same list.

## 4. Snapshot format

JSON document, UTF-8, maximum 10 MB:

```json
{
  "schemaVersion": 1,
  "createdAt": "2026-12-22T12:00:00Z",
  "appVersion": "1.0.1",
  "tables": {
    "habits": [ { "id": 1, "name": "...", "kind": "ROUTINE", "...": "..." } ],
    "habit_recurrences": [],
    "...": []
  }
}
```

Rules:
- Each table key must exist even when its array is empty.
- Column names match the Room column names.
- Values use the same forms as the existing Room type converters: enum names as strings, dates as ISO strings.
- Rows keep their local numeric IDs so joins and foreign keys stay valid after restore.
- The app builds and reads the snapshot. The server does not need to know every column.

## 5. Backend changes

### 5.1 Database (PostgreSQL on Neon)

Add one Prisma model and one non-destructive migration:

```prisma
model BackupSnapshot {
  userId        String   @id
  user          User     @relation(fields: [userId], references: [id], onDelete: Cascade)
  revision      Int
  schemaVersion Int
  appVersion    String?
  payload       Bytes
  payloadSha256 String
  sizeBytes     Int
  deviceLabel   String?
  createdAt     DateTime @default(now())
  updatedAt     DateTime @updatedAt
}
```

- One row per user. `payload` stores the exact JSON bytes from the app.
- The server computes `payloadSha256` on the stored bytes.
- On account delete, the row is removed with the user. The existing delete flow also removes it explicitly.
- Set the backend `DATABASE_URL` to the Neon connection string with TLS. Use a local PostgreSQL container or a Neon branch for tests. Do not run `prisma migrate reset` on the Neon main branch.

### 5.2 API endpoints

All endpoints require a valid access token. All errors use the Phase 08 error shape. Base path: `/api/v1`.

| Method | Path | Result |
|---|---|---|
| `GET` | `/backup` | Metadata only. `200 { exists: false }` or `200 { exists: true, revision, schemaVersion, appVersion, sizeBytes, updatedAt, deviceLabel }`. |
| `PUT` | `/backup` | Upload and replace the snapshot. |
| `GET` | `/backup/download` | Raw snapshot JSON plus headers `X-Backup-Revision`, `X-Backup-SHA256`, `X-Backup-Updated-At`, `X-Device-Label`. `404 BACKUP_NOT_FOUND` when none exists. |
| `DELETE` | `/backup` | Delete the snapshot. `204`, also when none exists. |

`PUT /backup`:
- Request header `X-Backup-Base-Revision` is required. Use `0` when the client thinks no snapshot exists. Header `X-Device-Label` is optional and reuses the Phase 08 label.
- Request body is the snapshot JSON with `Content-Type: application/json`.
- Server checks, in order:
  1. Valid access token.
  2. Body size is 10 MB or less; else `413 BACKUP_TOO_LARGE`.
  3. Valid JSON object with `schemaVersion` and `tables`; else `422 BACKUP_INVALID`.
  4. `schemaVersion` is supported (currently `1`); else `422 BACKUP_INVALID` with a message that the app needs an update.
  5. `schemaVersion` is an integer, the table keys match the allowed set and each value is an array. Unknown table keys are rejected.
  6. Base revision equals the current revision (`0` when no row exists); else `409 BACKUP_CHANGED`.
- In one transaction: upsert the row with `revision = baseRevision + 1`, `payload`, `payloadSha256`, `sizeBytes`, `schemaVersion`, `appVersion`, `deviceLabel`, and a new `updatedAt`.
- `200` with the same metadata shape as `GET /backup`.
- Limit: 10 uploads per minute per user (configurable with `RATE_LIMIT_BACKUP_PER_MINUTE`). `429 RATE_LIMITED` with `Retry-After` as in Phase 08.
- No endpoint lets user A read, restore or delete user B's backup. The server derives the owner from the token and never accepts a user ID in the body.

Cross-user test is required for each endpoint.

### 5.3 Existing endpoint changes

- `DELETE /me` deletes the backup snapshot before it anonymizes the user.
- Update the delete account dialog text: "Your cloud backup is deleted. Local data on this phone stays as it is."

## 6. Android structure

New code (follows existing package layout):

- `domain/backup/BackupModels.kt`: snapshot metadata, upload/restore results, backup status.
- `domain/repository/BackupRepository.kt`: interface for status, upload, download, delete, enable/disable.
- `data/backup/BackupPayloadCodec.kt`: reads and writes the snapshot JSON; validates all rows before restore.
- `data/backup/RoomBackupDataSource.kt`: reads all backed-up tables in one transaction; replaces them in one transaction.
- `data/backup/BackupPreferences.kt`: local backup flags in SharedPreferences, keyed by account user ID (existing app pattern).
- `data/backup/BackupApi.kt`: metadata, upload, download, delete calls. Reuse the Phase 08 authenticated client and token refresh path. Do not add a second token store.
- `data/backup/BackupUploadWorker.kt`: WorkManager worker (WorkManager is already used for `DailyWorker`).
- `data/repository/RemoteBackupRepository.kt`: combines the local data source, preferences, API and worker scheduler.
- `backup/ui/BackupViewModel.kt`, `backup/ui/BackupScreen.kt`, `backup/ui/RestoreScreen.kt`.

Existing files touched at implementation time:
- `AppContainer.kt` wiring.
- `MainActivity.kt` routes `backup` and `backup/restore`.
- `ProfileScreen.kt` entry card ("Cloud backup").
- `AccountScreen.kt` sign-in note when opened from backup; privacy and delete-account text updates.
- Backend `prisma/schema.prisma`, new migration, `src/backup/*`, `src/app.module.ts`, `src/users/*` (delete cleanup).

Local settings, keyed by signed-in user ID:
- `backup_enabled_<userId>`: boolean, default false.
- `last_revision_<userId>`, `last_backup_at_<userId>`: from the last successful upload or restore.
- `dirty_<userId>`: set when a backed-up table changes and cleared on successful upload.

Automatic upload:
- Observe all backed-up tables with Room `InvalidationTracker`. On a change, set dirty and schedule unique one-time work for that user with a 2-minute delay and network constraint.
- Also schedule a unique periodic worker every 24 hours as a fallback. Cancel both when backup is OFF, on sign out, and before a restore.
- The worker checks: signed in, backup ON for the current user, not restoring. It cancels work if the account changed.
- Retry on network failure. On `401`, stop and show "Session ended. Sign in again." On `409`, stop auto upload and show a conflict state. Do not retry a conflict blindly.
- On success, store revision and time, clear dirty.
- If a retry gets `409` and the server's `payloadSha256` equals the uploaded snapshot hash, treat it as a success. This handles a lost response after the server already stored the upload.

Restore:
- Cancel pending backup work, then download the snapshot and check the hash and `schemaVersion`.
- Validate every table and row shape before any write. On a newer `schemaVersion`, stop and say "This backup needs a newer app version."
- Replace the 18 backed-up tables inside one Room transaction, keeping row IDs, then reset auto-increment counters to the largest ID in each table. The transaction keeps local Allies contacts and the rest of the database.
- After commit, reschedule habit reminders (cancel old alarms first), refresh widgets and notifications. Do not restore active focus timers.
- If the transaction fails, roll back. Show "Nothing changed on this phone."

## 7. Screens and flows

Entry points: a "Cloud backup" card on Profile and a row in Account. The flow has three screens: sign-in (reused Account screen), Cloud backup / upload, and Restore.

### 7.1 Sign-in screen (existing Account screen, reused)

Purpose: get the account that owns the backup. Do not build a second login form.

- When opened from Cloud backup while signed out, show a note above the existing form: "Sign in to turn on cloud backup. Only this account can restore your data."
- Keep the existing email and password fields, "Sign in" / "Create account" chips, validation and error messages.
- After success, return to the Cloud backup screen. If the user is already signed in, skip this screen.
- If the user cancels, return to the signed-out Cloud backup view. No upload starts.
- Session expiry during backup: the backup screen shows "Session ended. Sign in again." The user signs in again as the same account to continue. If another account signs in, backup stays OFF.
- Password reset (added in Phase 11, slice 11J): a signed-out user can request a 6-digit code by email and set a new password from the Account screen. After that, sign in on the new phone and restore. The server revokes all sessions on reset, so all devices sign in again.

### 7.2 Cloud backup screen

Header: "Cloud backup" with a back arrow. Not a bottom navigation tab.

Signed-out state:
- Short text: "Cloud backup saves your habits, tasks, journal and history to your account. It is off until you turn it on."
- Main button: "Sign in to set up backup" → Account sign-in screen.
- Link: "What is backed up".
- Text: "Your data stays on this phone unless you turn on cloud backup."

Signed-in state, backup OFF (default):
- Account row: avatar initials, display name, `@username`.
- Switch "Cloud backup", OFF. Label under it: "Off. Your data stays on this phone."
- Button "Restore from backup" (shown; disabled with "No backup found" when none exists).
- "What is backed up" list and "Manage account" link.
- No "Back up now" button while OFF. Turning the switch ON opens the consent dialog first.

Consent dialog on turning ON:
- Title: "Turn on cloud backup?"
- Text: "HabitWork will upload this phone's habits, tasks, journal, reviews, calendar and focus history to your account on the server. It will not upload your local Allies contacts. Only your account can restore this data. You can turn backup off and delete the cloud copy at any time."
- Buttons: "Cancel" / "Turn on and back up". On confirm: enable for this user, start the upload screen, schedule automatic upload.

Signed-in state, backup ON:
- Account row.
- Switch ON, with status line:
  - "Never backed up"
  - "Last backup: [local date and time] · [size]"
  - "Pending changes — waiting to upload"
  - "Offline — changes will upload when the internet returns"
  - "Uploading..."
  - "Paused — sign in again"
  - "Paused — the cloud copy is newer. Restore it or overwrite it."
- Primary button "Back up now" → upload screen (or shows "Everything is up to date" and offers upload anyway).
- Secondary button "Restore from backup" (disabled if no cloud copy).
- Text link / button "Delete cloud copy" (red, shown when a cloud copy exists).
- "What is backed up" list and "Manage account" link.

Turning OFF:
- Switch turns off immediately. Automatic uploads stop. The cloud copy stays.
- Status line: "Backup is off. Your last cloud copy from [date] is still on the server. Delete it any time."
- No upload starts while OFF. Restore remains available.

Delete cloud copy:
- Risk dialog: "Delete the cloud copy? Your data on this phone stays. You cannot restore this copy after it is deleted."
- Buttons: "Cancel" / "Delete cloud copy" (red). On success: "Cloud copy deleted." "Restore from backup" becomes disabled.

Conflict state:
- Text: "The cloud copy is newer. It was backed up from [device] on [date]."
- Buttons: "Restore cloud copy" (goes to Restore screen) and "Overwrite cloud copy" (red, needs a second confirmation: "Replace the cloud copy with this phone's data? You will lose the newer cloud copy."). Do not auto-overwrite.

Offline state:
- Banner: "No internet. You can keep using the app. Back up and restore need a connection."
- Disable "Back up now" and "Restore from backup" while offline, with the banner as the reason.

### 7.3 Upload screen

Header: "Back up to cloud". Opened when backup is turned on, when "Back up now" is tapped, or when "Overwrite cloud copy" is confirmed.

Preparing state:
- Shows counts: "X habits · Y tasks · Z journal entries · ..." and the estimated size from the last snapshot (or "Calculating...").
- Text: "This uploads all data shown above. It replaces the previous cloud copy."

Uploading state:
- Linear progress bar. If size is not known, use an indeterminate bar.
- Text: "Uploading your backup... You can leave this screen. The upload continues in the background."
- No cancel button. Leaving the screen keeps the upload running; the Cloud backup screen shows "Uploading...".

Done state:
- Check icon, "Backup complete."
- Details: "[size] · [local date and time] · revision N".
- Button "Done" → Cloud backup screen.

Error states:

| Case | Message | Action |
|---|---|---|
| No internet | "No internet. Connect and try again." | "Try again" |
| Session ended | "Your session ended. Sign in again to keep backing up." | "Sign in" |
| Rate limited | "Too many backups. Try again in [Retry-After] seconds." | Wait; auto retry later |
| Snapshot too large | "Your data is larger than the 10 MB limit. The cloud copy did not change." | "Close"; offer to shorten journals or contact support |
| Invalid snapshot | "HabitWork could not prepare this backup. The cloud copy did not change." | "Close" |
| Cloud copy newer (`409`) | "The cloud copy is newer." | "Restore cloud copy" / "Overwrite cloud copy" (second confirm) |
| Server error | "The server had a problem. The cloud copy did not change." | "Try again" |

A failed upload never changes the existing cloud copy. The server swaps the row in one transaction only after all checks pass.

### 7.4 Restore screen

Header: "Restore backup". Opened from "Restore from backup" or from the conflict state.

Step 1 — Check:
- Requires sign-in and internet. If missing, show sign-in or offline state. If no snapshot exists, show "No cloud backup found for this account." with a back button. If cloud metadata is empty, load it first.

Step 2 — Confirm:
- Show card: "Backup from [local date and time]", "Size: [size]", "Device: [device label]".
- Warning: "This replaces the habits, tasks, journal, reviews, calendar, focus history and reminders on this phone with the cloud copy. Local Allies contacts stay. This cannot be undone."
- If the phone has any rows in backed-up tables, show a text field "Type RESTORE to replace this phone's data" and enable the button only when it matches. On an empty, fresh install, no typing is needed.
- Buttons: "Cancel" / "Replace and restore" (red or primary destructive style).
- If conflict came from a newer cloud copy, keep the "Overwrite cloud copy" path separate and confirm it first.

Step 3 — Progress:
- "Downloading backup...", "Checking backup...", "Restoring data...". Show a linear progress indicator.
- Back is blocked during restore. Do not leave partial data.

Step 4 — Done:
- Check icon, "Restore complete."
- Summary counts: "X habits · Y tasks · Z journal entries · ... restored."
- Note: "Reminders are set again. Cloud backup is still off on this phone."
- Primary button "Turn on cloud backup" (opens the consent dialog) and secondary button "Done" → Profile.
- If the user turns backup ON here, the upload flow starts and replaces the cloud copy with the restored phone's data under a new revision.

Error states:
- Offline before download starts: "No internet. Connect and try again."
- Download failed: "Could not download the backup. Nothing changed on this phone." → "Try again".
- Hash mismatch or invalid rows: "This backup is damaged and cannot be restored. Nothing changed on this phone." No upload is attempted.
- Newer `schemaVersion`: "This backup needs a newer version of HabitWork. Nothing changed on this phone." → "Close".
- Snapshot deleted mid-flow (`404`): "The cloud backup was deleted. Nothing changed on this phone."
- Session ended: "Sign in again to restore." After sign-in, reload metadata and return to confirm.
- Local write error: transaction rolls back, "Nothing changed on this phone." → "Try again".

## 8. Multiple phones and conflicts

- Cloud revision starts at 1. Each successful upload sets `revision = baseRevision + 1`.
- The app stores the revision it last uploaded or restored. Each upload sends that number as `X-Backup-Base-Revision`.
- If another phone uploaded first, the server returns `409 BACKUP_CHANGED`. The old phone must not retry silently. It fetches metadata and shows the conflict state.
- Cloud wins only after the user picks "Restore cloud copy". Phone wins only after the user picks "Overwrite cloud copy" and confirms.
- There is no merge. If two phones have different local changes, the user keeps one copy. Merging is out of scope for v1.
- Restoring on a phone makes the cloud revision the baseline for that phone. Backup stays OFF until the user opts in on that phone.

## 9. Security and privacy rules

- HTTPS only for backup calls. A signed-in access token is required for every endpoint.
- Ownership comes from the token. Friends, search, profile and report endpoints never return backup data.
- Data is stored as plain JSON bytes in PostgreSQL on Neon. The backend and database administrators can read it. This is not end-to-end encryption. If end-to-end encryption is added later, it needs a user-held passphrase and an explicit "lost passphrase means lost backup" warning.
- Tokens and passwords never go into a snapshot. The existing Android Keystore token storage stays unchanged.
- Account delete deletes the cloud copy. The delete-account text and docs must say so.
- Sign out cancels automatic upload and keeps the cloud copy. A different account that signs in starts with backup OFF and must give fresh consent. The consent text says "all data on this phone" because local data is not split by account.
- Turning backup off stops uploads. Deleting the cloud copy removes the snapshot row from the live database. Neon point-in-time backups can keep old data for the provider's retention window; check your Neon plan before promising instant purge from all backups.
- Update `docs/PRODUCT_SPECIFICATION.md` and `docs/PHASE_08_API_CONTRACT.md` at implementation time: the old "never upload" rule applies only when cloud backup is OFF (or was never turned on).
- Rate limit and 10 MB cap limit abuse.
- Account recovery: email-based password reset is available from the Account screen (Phase 11, slice 11J). The reset code is sent through Resend and expires after 30 minutes.

## 10. Edge cases

| Case | Expected behavior |
|---|---|
| Uninstall app, cloud copy exists | Local data lost. Install again, sign in, restore. |
| Lost phone, backup was ON | Install on new phone, sign in, restore, then turn backup ON. Needs email and password. |
| Lost phone, backup was never ON | No cloud copy. Local data is lost. |
| User forgets password | Use "Forgot password?" on the Account screen: request a 6-digit code by email, set a new password, then sign in and restore. |
| Phone has local data, user restores | Local backed-up data is replaced after confirmation. Allies contacts stay. |
| Restore on a fresh install | No typing needed; one confirmation. |
| Two phones with backup ON | Later upload gets `409`. User picks restore or overwrite. No silent overwrite. |
| Sign out, then another account signs in | Backup is OFF for the new account. No automatic upload. |
| Backup ON, internet lost | Local app works. Upload waits for network. |
| Token expires during automatic upload | Work stops. Status shows "Session ended." After sign-in, it resumes. |
| Snapshot schema is newer than the app | Restore refuses and asks for an app update. |
| Backup exceeds 10 MB | Upload refused with clear message. Existing cloud copy stays. |
| Account deleted on server | Cloud copy deleted. Phone keeps local data. Session ends at next call. |
| Backup empty local phone | Allowed; uploads empty tables. Restore replaces local data with empty tables after confirmation. |

## 11. Implementation slices

| Slice | Work | Exit check |
|---|---|---|
| 09A | Approve this design. Add API contract section. | Owner signs off on defaults. |
| 09B | Backend: `BackupSnapshot` migration, endpoints, validation, rate limit, account-delete cleanup, tests. | Backend build and tests pass, including cross-user isolation and revision conflict. |
| 09C | Android data: codec, local read/replace, API client, repository, preferences. Unit tests. | Round-trip tests pass for every backed-up table; rollback test passes. |
| 09D | Android background: WorkManager worker, invalidation trigger, conflict handling. Unit tests. | Worker skips when OFF/signed out; retry and conflict tests pass. |
| 09E | Android UI: Profile/Account entry, Cloud backup screen, upload and restore screens, sign-in note, copy and privacy text updates. ViewModel/UI tests. | Unit tests, lint and build pass. |
| 09F | Phone checks, docs, audit report, debug APK. | Manual checklist on two phones passes; docs match verified results. |

## 12. Test plan

Backend:
- Auth required for all endpoints.
- First upload (`baseRevision = 0`), second upload, wrong base revision → `409`.
- Overwrite path via restore metadata then upload.
- Size over limit → `413`; bad JSON or unknown table → `422`; unsupported schemaVersion → `422`.
- Download returns the exact bytes and matching SHA-256.
- Delete is idempotent; download after delete → `404`.
- Account delete removes the backup row.
- User A cannot read, download or delete user B's backup.
- Upload rate limit returns `429` with `Retry-After`.
- Tests run against a local PostgreSQL test database or a Neon test branch.

Android unit tests:
- Codec read/write round trip for every backed-up table, with empty and populated tables.
- Restore rejects bad hash, bad row shape and newer schemaVersion before writing.
- Restore replaces all 18 tables and leaves `accountability_contacts` and social data untouched.
- Failed restore transaction leaves prior data in place.
- Revision conflict maps to the conflict state; 409 with matching SHA-256 maps to success.
- Worker does nothing when backup is OFF or when signed out; cancels on account switch.
- Sign-in reused flow returns to backup screen; expired session pauses upload.
- Delete cloud copy and account delete UI text.

Manual phone checklist (two devices, if possible):
1. Fresh install: backup OFF by default; no network call made for backup.
2. Sign in, turn backup ON, read consent, confirm, upload; check status and timestamp.
3. Make changes; wait; check cloud metadata and revision increase.
4. Fresh install on a second phone; sign in as same account; restore; check habits, history, tasks, journal, reviews, calendar, focus history and reminders.
5. Confirm Allies contacts are absent after restore on the new phone and untouched on a phone that had local contacts.
6. Check reminders ring on the new phone.
7. Turn backup ON on the second phone; make a change on the first phone; confirm conflict appears and no silent overwrite occurs.
8. Test offline: local use works; upload waits; restore is blocked with a clear message.
9. Turn OFF, confirm cloud copy stays, delete cloud copy, confirm restore is disabled.
10. Sign in as a different account; confirm the first account's backup is not shown.
11. Delete account; confirm cloud copy is removed and local data stays.
12. Visual review of sign-in note, Cloud backup screen, upload screen and restore screen with large font and screen reader.

Not covered by this design: challenges, feed, shared streaks, multi-device merge, background sync of social data, end-to-end encryption. Password reset is covered by `docs/PHASE_11_API_CONTRACT.md` section 1.
