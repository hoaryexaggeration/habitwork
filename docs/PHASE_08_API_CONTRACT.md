# Phase 08 API contract

Status: implemented in `backend/` (08B to 08D). Base path: `/api/v1`.
JSON request and response bodies. All timestamps are ISO-8601 UTC.
All IDs are UUID strings.

## Authentication

- Access token: signed JWT, 15 minute lifetime, `Authorization: Bearer <token>`.
- Refresh token: random opaque token, 30 day lifetime, stored hashed on the
  server, rotated on every refresh. Reuse of an old refresh token revokes the
  session.
- Header `X-Device-Label` optional, short text shown in session list.
- All endpoints except `POST /auth/register` and `POST /auth/login` need a
  valid access token. A missing or bad token returns `401`.

## Error shape

Every error response uses the same body:

```json
{ "error": { "code": "VALIDATION_ERROR", "message": "Username is already taken.", "field": "username" } }
```

| HTTP | Code examples | Meaning |
|---|---|---|
| 400 | `VALIDATION_ERROR` | Missing or invalid input. |
| 401 | `UNAUTHENTICATED`, `TOKEN_EXPIRED` | Missing, bad or expired token. |
| 403 | `FORBIDDEN`, `BLOCKED`, `REQUESTS_DISABLED` | Action not allowed. |
| 404 | `NOT_FOUND` | User, request or friendship does not exist. |
| 409 | `USERNAME_TAKEN`, `EMAIL_TAKEN`, `REQUEST_EXISTS`, `ALREADY_FRIENDS` | Conflict. |
| 429 | `RATE_LIMITED` | Too many requests. |
| 500 | `INTERNAL_ERROR` | Server fault. No private details in message. |

## Endpoints

### Auth

- `POST /auth/register`
  - Body: `email`, `password` (min 8 chars), `username`, `displayName`.
  - `201`: `{ user, accessToken, refreshToken }`.
  - `409` if email or username is taken.
- `POST /auth/login`
  - Body: `email`, `password`.
  - `200`: `{ user, accessToken, refreshToken }`.
  - Same error for wrong email or wrong password: `401 UNAUTHENTICATED`.
- `POST /auth/refresh`
  - Body: `refreshToken`.
  - `200`: `{ user, accessToken, refreshToken }` with a new refresh token.
  - Old refresh token stops working.
- `POST /auth/logout`
  - Body: `refreshToken`. Revokes that session.
  - `204`.
- `POST /auth/logout-all`
  - Revokes all sessions of the current user.
  - `204`.

### Account

- `GET /me` → `{ user, privacy }`.
- `PATCH /me`
  - Body fields (all optional): `displayName`, `bio`, `username`,
    `avatarInitials` (1–2 chars).
  - `200`: `{ user }`.
- `GET /me/privacy` → `{ privacy }`.
  - Fields: `discoverable`, `showBio`, `allowRequests`.
- `PATCH /me/privacy`
  - Body fields (all optional, booleans): `discoverable`, `showBio`,
    `allowRequests`.
  - `200`: `{ privacy }`.
- `DELETE /me`
  - Body: `{ password, confirm: "DELETE" }`.
  - Revokes all sessions, deletes pending requests, friendships and blocks,
    marks account deleted, clears personal fields.
  - `204`.
  - After delete, login fails and search never returns the user.

### Users and discovery

- `GET /users/search?q=<text>`
  - Returns at most 20 users.
  - Returns only active users with `discoverable = true`, excluding self,
    users who blocked the caller and users the caller blocked.
  - Result item: `{ id, username, displayName, avatarInitials, bio }`
    (`bio` only when `showBio = true`, else null).
  - Empty or short query (< 2 chars) returns `200 { items: [] }`.
- `GET /users/:username`
  - Same visibility rules as search. Returns `404` if hidden or blocked.
  - Result: `{ id, username, displayName, avatarInitials, bio, relation }`
    where `relation` is one of `NONE`, `REQUEST_SENT`, `REQUEST_RECEIVED`,
    `FRIEND`, `BLOCKED_BY_ME`.

### Friends

- `GET /friends` → `{ items: [{ id, username, displayName, avatarInitials,
  friendsSince }] }`.
- `GET /friends/requests`
  - `{ incoming: [...], outgoing: [...] }`.
  - Item: `{ id, user: { id, username, displayName, avatarInitials }, createdAt }`.
- `POST /friends/requests`
  - Body: `{ username }` (or `{ userId }`).
  - `201`: request object.
  - `409 REQUEST_EXISTS` for a pending pair in either direction.
  - `409 ALREADY_FRIENDS`.
  - `403 BLOCKED` if either side blocks the other.
  - `403 REQUESTS_DISABLED` if target has `allowRequests = false`.
  - `400` for self request.
- `POST /friends/requests/:id/accept`
  - Only the recipient can accept. Creates friendship, marks request accepted.
  - `200`: friendship object.
- `POST /friends/requests/:id/reject`
  - Only the recipient can reject. `200`.
- `DELETE /friends/requests/:id`
  - Sender cancels a pending request. `204`.
- `DELETE /friends/:userId`
  - Remove a friend. `204`. Safe if already removed.

### Safety

- `GET /blocks` → `{ items: [{ id, username, displayName, blockedAt }] }`.
- `POST /blocks`
  - Body: `{ userId }`.
  - Creates block, removes friendship and pending requests between the pair,
    cancels any pending request in either direction.
  - `201`. Safe if already blocked.
- `DELETE /blocks/:userId` → `204`. Safe if not blocked.
- `POST /reports`
  - Body: `{ userId, reason, note? }`.
  - Reason: `HARASSMENT`, `SPAM`, `IMPERSONATION`, `OTHER`.
  - `201`: `{ id, status: "OPEN" }`.
  - Reports are server-only.

## Rate limits (implemented defaults)

- Register, login, refresh: 10 requests per minute per IP.
- Friend requests and reports: 30 per minute per user.
- Other authenticated endpoints: 120 per minute per user.
- `429 RATE_LIMITED` response includes `Retry-After` in seconds.
- Limits can be changed with `RATE_LIMIT_AUTH_PER_MINUTE`,
  `RATE_LIMIT_SOCIAL_PER_MINUTE` and `RATE_LIMIT_DEFAULT_PER_MINUTE`.
- Blocking removes pending requests between the pair. An accept or reject
  for a removed request returns `404 NOT_FOUND`.

## Privacy rules

- No habit, task, calendar, focus, review or journal data is sent to or
  stored on the server unless the user turns on cloud backup (Phase 09).
  Cloud backup is off by default, opt-in per account and stored only in the
  user's own backup snapshot. Local Allies contacts are never uploaded.
- Search never returns hidden or blocked users.
- Block works in both directions: neither user can find or request the other.
- Profile bio is hidden unless the owner enables `showBio`.
- Account delete removes the user from search and friends immediately.

## Test plan

- Backend unit tests: validation, password hashing, token issue/refresh/
  revoke, privacy checks, block rules, request state machine.
- Backend integration tests against a test PostgreSQL database: full auth
  flow, friend request lifecycle, block in both directions, account delete,
  rate limit, authorization failures.
- Android unit tests: DTO JSON mapping, error mapping, one-time token refresh
  on 401, offline failure, no network call when signed out.

## Phase 10 backup extension (2026-12-24)
See `docs/PHASE_10_API_CONTRACT.md` for full details. The backup endpoints now accept:
- Optional `X-Idempotency-Key` header. Same key with same bytes returns the current
  revision. Same key with different bytes returns `409 BACKUP_IDEMPOTENCY_CONFLICT`.
- Optional `tombstones` array, validated for known table name, row key and
  deletion time.
- Optional `focus_presets` table. Old snapshots without `focus_presets` or
  `tombstones` remain valid; unknown table names are rejected.
Backend migration `20261224000000_sync` is additive and keeps existing snapshots.
