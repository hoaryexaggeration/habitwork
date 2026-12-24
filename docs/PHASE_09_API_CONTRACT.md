# Phase 09 API contract

Status: implemented in `backend/` (09B, 09C, 09F).
Base path: `/api/v1`. JSON bodies. All timestamps ISO-8601 UTC. IDs are UUIDs.
All endpoints need `Authorization: Bearer <accessToken>` unless marked public.
Errors use the Phase 08 error shape: `{ "error": { "code", "message", "field" } }`.

## Challenge rules

- Challenge days are UTC calendar days (`yyyy-MM-dd`).
- `startDay` is the UTC date of creation. `endDay = startDay + durationDays - 1`.
- Active window: `startDay <= todayUtc <= endDay`.
- Visibility: `PUBLIC` or `PRIVATE`.
  - Public: visible to all signed-in users in discovery and detail; any
    signed-in user can join while active.
  - Private: visible only to the creator, active members and invited users.
    Users join only by accepting an invite.
- Creator is an active member from creation. Invites are for friends only.
- Blocked pairs cannot invite each other, join a challenge created by the
  other side or see the other side's feed events.
- Check-in: active member, active challenge, `dayKey` is today or yesterday in
  UTC, `startDay <= dayKey <= endDay`, and `dayKey >= joinDay`. One check-in
  per member per day. Retry returns the same check-in.
- Streaks are computed on the server:
  - Personal streak: consecutive check-in days for one member, ending today or
    yesterday if present. Today stays open until checked in.
  - Group shared streak: consecutive UTC days where every member active on
    that day (`joinDay <= day`) checked in. Today stays open until all active
    members check in. Leaving removes the member and their check-ins.
- Milestone events: group or personal streak reaching 7, 14, 21, 30 days.

## Challenge endpoints

| Method | Path | Result |
|---|---|---|
| `POST` | `/challenges` | `201` create challenge. Body: `title` (1–80), `description` (0–280, optional), `durationDays` (1–365), `visibility` (`PUBLIC` or `PRIVATE`). |
| `GET` | `/challenges/mine` | `200 { items: [summary] }` challenges the caller has joined (active and ended), newest first. Each summary has `isActive`. |
| `GET` | `/challenges/discover?q=` | `200 { items: [summary] }` active public challenges, max 20. Optional title search. |
| `GET` | `/challenges/invites` | `200 { items: [invite] }` pending incoming invites. |
| `GET` | `/challenges/:id` | `200` detail. `404` if hidden, deleted or blocked. |
| `POST` | `/challenges/:id/join` | `200` detail. Public active challenge only. `409 ALREADY_MEMBER`. |
| `DELETE` | `/challenges/:id/membership` | `204` leave. Creator cannot leave. Deletes own check-ins. |
| `DELETE` | `/challenges/:id` | `204` delete challenge. Creator only. |
| `POST` | `/challenges/:id/invites` | `201` invite friend. Body `{ username }`. |
| `POST` | `/challenges/invites/:id/accept` | `200` detail. Invite recipient only. |
| `POST` | `/challenges/invites/:id/decline` | `200 { id, status }`. Invite recipient only. |
| `DELETE` | `/challenges/invites/:id` | `204` creator cancels pending invite. |
| `POST` | `/challenges/:id/check-ins` | `200 { created, checkIn: { dayKey, createdAt }, challenge: detail }`. `created` is `false` for a duplicate day. Body `{ dayKey }` (today or yesterday UTC). |
| `POST` | `/challenges/:id/nudges` | `201` nudge. Body `{ toUserId }`. |

Summary shape:

```json
{
  "id": "uuid",
  "title": "7-day walk",
  "description": "...",
  "visibility": "PUBLIC",
  "durationDays": 7,
  "startDay": "2026-12-23",
  "endDay": "2026-12-29",
  "memberCount": 3,
  "groupStreak": 2,
  "myPersonalStreak": 4,
  "myCheckedDays": ["2026-12-22", "2026-12-23"],
  "isCreator": true,
  "isActive": true
}
```

Detail adds:

```json
{
  "members": [
    {
      "userId": "uuid",
      "username": "alice",
      "displayName": "Alice",
      "avatarInitials": "A",
      "isCreator": true,
      "joinedDay": "2026-12-23",
      "personalStreak": 1,
      "bestPersonalStreak": 1,
      "checkedToday": true,
      "checkedYesterday": false
    }
  ],
  "bestGroupStreak": 2,
  "myMembership": "ACTIVE",
  "myInvite": null,
  "todayUtc": "2026-12-23",
  "yesterdayUtc": "2026-12-22",
  "canCheckInToday": true,
  "canCheckInYesterday": false
}
```

Invite shape: `{ id, challenge: summary, from: minimalUser, status, createdAt }`.
`myMembership` is `ACTIVE`, `INVITED` or `NONE`. Invitees can read the detail.

## Feed, reactions and nudges

Feed event types: `CHALLENGE_CREATED`, `CHALLENGE_JOINED`, `CHECK_IN`,
`STREAK_MILESTONE`, `NUDGE`.

- `GET /feed?limit=50&before=<iso>` → `{ items: [event] }`.
  Visible events: events of challenges the caller is active in, plus events by
  the caller's friends for PUBLIC challenges. Blocked users are hidden.
  Private challenge events never go to non-members.
- Event shape:

```json
{
  "id": "uuid",
  "type": "CHECK_IN",
  "createdAt": "2026-12-23T10:00:00.000Z",
  "actor": { "id": "uuid", "username": "alice", "displayName": "Alice", "avatarInitials": "A" },
  "challenge": { "id": "uuid", "title": "7-day walk", "visibility": "PUBLIC" },
  "dayKey": "2026-12-23",
  "streakDays": 3,
  "targetUser": null,
  "reactions": [
    { "reaction": "HEART", "count": 2, "mine": true }
  ],
  "myReaction": "HEART"
}
```

- `PUT /feed/:eventId/reaction` body `{ reaction }` where `reaction` is one of
  `THUMBS_UP`, `HEART`, `FLEX`, `CELEBRATE`. One reaction per user per event;
  a new value replaces the old one. Returns the event.
- `DELETE /feed/:eventId/reaction` → `204`. Removing a missing reaction is safe.
- `GET /nudges` → `{ items: [nudge], unreadCount }`. Incoming nudges only.
- `POST /nudges/:id/read` → `200 { id, readAt }`. Recipient only.
- `POST /nudges/read-all` → `204` marks all incoming nudges read.
- Nudge shape: `{ id, challenge: { id, title }, from: minimalUser, createdAt, readAt }`.
- Nudge rules: sender and recipient are active members of the same challenge,
  sender is not the recipient, neither blocks the other. One nudge per sender,
  recipient and challenge per UTC day. The event appears in the feed to
  challenge members but the nudge itself is only in the recipient's inbox.
- Rate limit: challenge, check-in, invite, reaction and nudge writes use the
  social write bucket (30/min per user by default). Reads use the default
  bucket (120/min).

## Error codes added in Phase 09

| HTTP | Code | Meaning |
|---|---|---|
| 400 | `VALIDATION_ERROR` | Bad title, duration, day or body. |
| 400 | `INVALID_CHECK_IN_DAY` | The day is not today or yesterday in UTC. |
| 403 | `FORBIDDEN` | Not the creator, recipient, member or friend. |
| 403 | `BLOCKED` | A block exists between the users. |
| 403 | `NOT_FRIENDS` | Invite target is not an active friend. |
| 404 | `NOT_FOUND` | Challenge, invite, event or nudge not found or hidden. |
| 409 | `ALREADY_MEMBER` | User is already an active member. |
| 409 | `NOT_MEMBER` | User is not an active member. |
| 409 | `INVITE_EXISTS` | A pending invite already exists. |
| 409 | `CHALLENGE_ENDED` | Challenge is not active. |
| 429 | `RATE_LIMITED` | Too many requests. `Retry-After` header is set. |

## Cloud backup endpoints

All require auth. See `docs/CLOUD_BACKUP_AND_RESTORE_DESIGN.md` for full rules.

| Method | Path | Result |
|---|---|---|
| `GET` | `/backup` | `200 { exists: false }` or `200 { exists: true, revision, schemaVersion, appVersion, sizeBytes, updatedAt, deviceLabel }`. |
| `PUT` | `/backup` | Upload and replace. Required header `X-Backup-Base-Revision` (`0` when no copy exists). Optional `X-Device-Label`. Body is snapshot JSON. `200` metadata. |
| `GET` | `/backup/download` | Raw snapshot JSON with headers `X-Backup-Revision`, `X-Backup-SHA256`, `X-Backup-Updated-At`, `X-Device-Label`. `404 BACKUP_NOT_FOUND` when none. |
| `DELETE` | `/backup` | `204`, also when none exists. |

Validation order for `PUT /backup`:
1. Valid access token.
2. Body 10 MB or less; else `413 BACKUP_TOO_LARGE`.
3. Valid JSON object with `schemaVersion` and `tables`; else `422 BACKUP_INVALID`.
4. Supported `schemaVersion` (currently `1`); else `422 BACKUP_INVALID`.
5. `schemaVersion` integer, table keys equal the allowed 18-table set and each
   value is an array; else `422 BACKUP_INVALID`.
6. Header base revision equals current revision (`0` when no row); else
   `409 BACKUP_CHANGED`.
7. Upsert in one transaction with `revision = baseRevision + 1`, `payload`,
   `payloadSha256`, `sizeBytes`, `schemaVersion`, `appVersion`, `deviceLabel`.

Allowed snapshot table keys (18): `habits`, `habit_recurrences`,
`habit_schedules`, `habit_completions`, `habit_relapses`, `streak_freezes`,
`habit_streak_snapshots`, `habit_reminders`, `tasks`, `task_lists`,
`task_subtasks`, `task_events`, `day_reviews`, `review_items`,
`review_templates`, `calendar_events`, `focus_sessions`, `journal_entries`.

Backup upload rate limit: 10 per minute per user (configurable with
`RATE_LIMIT_BACKUP_PER_MINUTE`). `429 RATE_LIMITED` with `Retry-After`.
Account delete (`DELETE /me`) deletes the backup snapshot row.
