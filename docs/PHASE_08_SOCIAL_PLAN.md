# Phase 08 — Accounts, profiles and friends plan

Branch: `phase-08-social` (from the Phase 07 working tree on `phase-07-analytics`).
Status: Owner approved the plan and all six default decisions ("do all slices"). Slices 08A to 08G implemented.

## Goal

Add optional HabitWork accounts and friend relationships with a server that
owns identity, friend requests, blocking and privacy. All local features
(habits, tasks, calendar, focus, review, journal, analytics, local Allies)
must keep working with no account and no network.

Local allies stay local. A phone contact in Allies is never an in-app friend.
No fake friend data is shown in the app.

## Scope of Phase 08

- Backend service, authentication, profiles, username discovery.
- Friend request lifecycle: send, accept, reject, cancel, remove.
- Block and unblock. Block removes pending requests and blocks new ones.
- Privacy settings and account delete.
- Android sign-in, account and friends UI, opened from Profile.
- Backend tests and Android tests use no real network or real secrets.

Not in Phase 08: challenges, shared streaks, activity feed, reactions,
nudges, offline sync, backup and restore. These belong to Phases 09 and 10.

## Decisions (approved defaults)

| # | Decision | Proposed default |
|---|---|---|
| 1 | Backend stack | NestJS + PostgreSQL + Prisma migrations in a new `backend/` folder in this repository. |
| 2 | Where the backend runs | Local Docker Compose for development and testing first. No hosted server until the owner gives one. |
| 3 | Sign-in method | Email + password. Short-lived access token (15 min) and refresh token (30 days). Passwords hashed with argon2. |
| 4 | Repo layout | `backend/` in this same repository, separate Docker Compose file. The Android `./build.sh` flow stays unchanged. |
| 5 | Android network libraries | OkHttp 4 + kotlinx-serialization-json. No Retrofit, no Ktor. |
| 6 | API address in the app | Debug build reads `HABITWORK_API_BASE_URL` from a Gradle property or local file. Default for emulator: `http://10.0.2.2:8080`. A real phone needs a LAN or HTTPS URL. No URL or secret is hard-coded in source. |

The owner approved all six defaults before 08B started. `build.sh` also passes
the `HABITWORK_API_BASE_URL` environment variable into the build container.
The Gradle build reads the property, the environment variable, the
`habitwork.api.baseUrl` entry in `local.properties`, then the emulator default.

## Server data model (planned)

- `users`: id (UUID), email (unique, lowercased), passwordHash, username
  (unique, lowercased, 3–20 chars, `a-z0-9_`), displayName, bio (optional),
  avatarInitials, createdAt, updatedAt, deletedAt (null when active).
- `user_sessions`: id, userId, refreshTokenHash, createdAt, expiresAt,
  revokedAt, lastUsedAt, deviceLabel (optional).
- `user_privacy`: userId PK, discoverable (default true), showBio (default
  false), allowRequests (default true).
- `friend_requests`: id, fromUserId, toUserId, status
  (`PENDING`, `ACCEPTED`, `REJECTED`, `CANCELLED`), createdAt, respondedAt.
  One pending request per unordered pair.
- `friendships`: id, userAId, userBId (stored in sorted id order, unique
  pair), createdAt, removedAt (null when active).
- `blocks`: id, blockerId, blockedId, createdAt. Unique pair.
- `reports`: id, reporterId, reportedUserId, reason, note (optional),
  createdAt, status. Server-only; no user can read other reports.

No habit, task, journal, calendar, focus or review data exists on the server.
Phase 08 uploads identity and social graph data only.

## API outline

Full contract: `docs/PHASE_08_API_CONTRACT.md`.

- Auth: register, login, refresh, logout, logout all sessions.
- Account: get my profile, update profile and privacy, delete account.
- Discovery: search active users by exact or prefix username.
- Friends: list friends, list incoming and outgoing requests, send, accept,
  reject, cancel, remove.
- Safety: block, unblock, list blocked, report user.

All endpoints except register and login need a valid access token. All
responses use one error shape. Every write is idempotent or safe to retry.

## Slices

Implementation result: 08B–08D backend (`backend/`) built and 24 e2e tests passed; 08E–08F Android layer built with 393 JVM tests (55 classes), lint 0 errors / 22 warnings; 08G APK `dist/phase-08/habitwork-v8.apk` (v8, 80001, 20,122,728 bytes). Phone and emulator checks NOT RUN. Details in `auditreport/PHASE_08_IMPLEMENTATION_AUDIT.md`.

### 08A — Contracts and decisions (docs only) — DONE
- Write this plan and `docs/PHASE_08_API_CONTRACT.md`.
- Record decisions, endpoints, server tables, token rules, rate limits,
  privacy rules, error codes, test plan and manual phone checklist.
- No app code, no schema change, no build.

### 08B — Backend base and authentication — DONE
- New `backend/` NestJS service, PostgreSQL, Prisma migration setup.
- Endpoints: register, login, refresh, logout, logout all.
- Argon2 password hash, token rotation, refresh token stored hashed.
- Validation, uniform error shape, rate limit on register and login.
- Tests: valid flow, wrong password, duplicate email or username, expired
  and revoked refresh token, rate limit returns 429.

### 08C — Server profiles, privacy and account delete — DONE
- Profile read and update (displayName, bio, username, avatar initials).
- Privacy read and update: discoverable, showBio, allowRequests.
- Account delete: revoke sessions, remove pending requests and friendships,
  remove blocks, anonymize or delete personal fields, keep only what is
  needed for report records. Confirm the user is deleted from search and
  friend lists.
- Block and unblock, list blocked users. Block removes pending requests.
- Tests: a user cannot read or edit another user's private data; blocked
  users cannot find or request the blocker; deleted account cannot log in.

### 08D — Friend requests and blocking rules — DONE
- List friends, incoming requests, outgoing requests.
- Send, accept, reject, cancel and remove.
- Server rules: no self requests, no duplicate pending pair, cannot accept
  another user's request, cannot request while either side is blocked,
  cannot request when target has `allowRequests = false`.
- Blocking removes friendship and pending requests between the pair.
- Discovery hides blocked users in both directions and hides users with
  `discoverable = false`.
- Tests: full lifecycle, duplicate request safety, block in both directions,
  privacy rules, authorization failures.

### 08E — Android remote layer — DONE
- Add OkHttp 4 and kotlinx-serialization-json dependencies.
- Add `INTERNET` permission only. No contacts permission.
- `domain/social/` models and repository interface, `data/remote/` API
  client, DTO mapping and error mapping.
- Token storage in Android Keystore-backed encrypted storage. Refresh on
  401 once, then sign out on failure.
- Base URL from build property. No credentials in source or logs.
- Room schema stays at v8. No database migration in Phase 08.
- Tests: fake HTTP server with OkHttp MockWebServer tests request shape,
  token refresh, error mapping and offline failure. Android local features
  are untouched when signed out or offline.

### 08F — Android account and friends UI — DONE
- Profile screen gains Account (sign in / create account / sign out) and
  Friends entries. Local Allies stays separate and unchanged.
- Sign-in and register screen with validation and clear error messages.
- Friends screen: search by username, incoming and outgoing requests,
  accept, reject, cancel, remove, block and unblock list.
- Privacy settings and account delete with confirmation.
- Signed-out state: all local screens work as before. No fake friend data.
- Loading, offline, error and empty states everywhere.
- UI compiles and tests pass. Visual check on a phone is NOT RUN until the
  owner checks the APK.

### 08G — Verification, docs and APK — DONE (phone checks NOT RUN)
- Run backend tests, Android JVM tests and lint.
- Run `./build.sh` and verify the stable debug certificate.
- Write `auditreport/PHASE_08_IMPLEMENTATION_AUDIT.md`, update
  `auditreport/README.md` and `docs/DEVELOPMENT_STATUS.md` with verified
  results only.
- Give the owner manual phone test steps.

## Rules kept

- No `fallbackToDestructiveMigration`. No Room schema change unless an
  approved slice needs one.
- No commit, merge or push without owner order.
- No habit, journal or personal history uploads.
- No friend data or social writes when signed out or offline.
- Private habits stay private by default.
- Never trust a client streak count or completion timestamp. Phase 08 has
  no shared progress at all.
- No secret, password or private key in the Android APK or repository.
