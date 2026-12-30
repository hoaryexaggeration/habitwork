# Phase 11 API contract changes — password reset and backend hardening

Base path: `/api/v1`. This document extends `docs/PHASE_09_API_CONTRACT.md` and `docs/PHASE_10_API_CONTRACT.md`. Existing calls stay valid.

Related plan: `docs/PHASE_11_PLAN.md` (slices 11J and 11K).
Status: contract agreed in 11A. Password reset (section 1) implemented in 11J. Backend hardening (section 2) implemented in 11K.

## 1. Password reset (slice 11J, F11)

Goal: a signed-out user who forgot the password can set a new password from the app, then sign in and restore the cloud backup on a new phone.

The server sends a short one-time code by email through **Resend**. The Android app never gets a reset link; the user types the code in the app.

### 1.1 `POST /auth/password/forgot`

Request body:

```json
{ "email": "user@example.com" }
```

Rules:
- Email must be a valid email address (same rule as login/register).
- Response is always `202 Accepted` with the same body, whether or not the account exists. This avoids telling strangers which emails are registered.
- Rate limited with the auth bucket plus a per-email bucket: at most 3 requests per email per 15 minutes. Over the limit returns `429 RATE_LIMITED`.
- On an existing account:
  - Invalidate earlier unused codes for that user (only the newest code works).
  - Create a random 6-digit numeric code.
  - Store only a SHA-256 hash of the code with `userId`, `expiresAt`, `attempts = 0`, `usedAt = null`.
  - TTL: 30 minutes by default (`RESET_CODE_TTL_MINUTES`).
  - Send an email through Resend with the code. Never log the code in production.
- On an unknown email: do the same timing shape and return the same body. Send nothing.

Success response `202`:

```json
{ "message": "If an account exists for that email, a reset code has been sent." }
```

### 1.2 `POST /auth/password/reset`

Request body:

```json
{ "email": "user@example.com", "code": "123456", "newPassword": "new password here" }
```

Rules:
- `newPassword`: at least 8 characters (same rule as register).
- `code`: 6 digits.
- Look up the newest unused code row for the account.
  - Missing row, wrong code, expired row, used row, or too many attempts all return the same `400 INVALID_RESET_CODE` with message "That reset code is not valid. Request a new code." (No detail that helps guessing.)
  - Increment `attempts` on a wrong code. After 5 wrong attempts the code is dead and the user must request a new one.
- On success:
  - Hash the new password with argon2id (same as register).
  - Mark the code row `usedAt` and delete all other codes for the user.
  - Revoke all refresh sessions for the user (same rule as password change). All devices must sign in again.
  - Return `200`:

```json
{ "message": "Password updated. Sign in with your new password." }
```

- Rate limited: at most 10 reset attempts per email per 15 minutes (`429 RATE_LIMITED`).

### 1.3 Error codes added

| Status | Code | Field | Meaning |
|---|---|---|---|
| 400 | `INVALID_RESET_CODE` | `code` | Code is wrong, expired, used or locked. |
| 429 | `RATE_LIMITED` | — | Existing code; more requests than allowed. |

Existing codes stay: `VALIDATION_ERROR`, `UNAUTHENTICATED`, `RATE_LIMITED`, etc.

### 1.4 Database change (additive)

New Prisma model `PasswordResetCode` mapped to table `password_reset_codes`:

| Column | Type | Notes |
|---|---|---|
| `id` | text UUID | primary key |
| `userId` | text | FK to `users.id`, `ON DELETE CASCADE`, indexed |
| `codeHash` | text | SHA-256 hex of the 6-digit code |
| `expiresAt` | timestamptz | now + TTL |
| `attempts` | int | default 0 |
| `usedAt` | timestamptz nullable | set on success |
| `createdAt` | timestamptz | default now |

Migration: additive only. No change to existing tables.

### 1.5 Environment variables

| Variable | Required | Notes |
|---|---|---|
| `RESEND_API_KEY` | Yes in production | Resend API key. |
| `RESEND_FROM_EMAIL` | Yes in production | Verified sender, e.g. `HabitWork <no-reply@yourdomain>`. |
| `RESET_CODE_TTL_MINUTES` | No | Default `30`. |

If `RESEND_API_KEY` is missing in non-production, the server must not pretend to send mail. It logs a startup warning. Tests inject a fake mail sender.

### 1.6 Android app flow (no new permission)

- Account screen: add a "Forgot password?" link.
- Step 1: enter email, call `POST /auth/password/forgot`. Show "Check your email for a 6-digit code" and a resend timer (60 s).
- Step 2: enter the 6-digit code and the new password (twice or with show toggle). Call `POST /auth/password/reset`.
- Step 3: on success, return to sign-in with the email filled in and a success message.
- Error states: offline, rate limited, invalid code, expired code, validation errors.
- No new Android permission. No changes to token storage.

## 2. Backend hardening (slice 11K)

No request or response shape changes.

- Add security response headers (`X-Content-Type-Options: nosniff`, `X-Frame-Options: DENY`, `Referrer-Policy: no-referrer`, remove `X-Powered-By`). Keep them on all routes including `/api/v1`.
- Keep the existing 11 MB JSON cap and the 10 MB backup cap.
- Rate limiter stays the in-memory store for one instance. Document this limit and the single-instance expectation for Render. No distributed store in this phase.
- Document the trust boundary: the app is not a browser client, so no CORS allow-list is needed. Document it in the deploy notes.
- Add deploy env checklist to `backend/README.md`: `DATABASE_URL`, `DIRECT_URL`, `JWT_SECRET`, `RESEND_API_KEY`, `RESEND_FROM_EMAIL`, `RATE_LIMIT_*`.
- Implemented in 11K: custom Express middleware `backend/src/common/security.ts` (no helmet dependency), optional `TRUST_PROXY_HOPS` (default `1` for the Render proxy), deploy notes and live smoke steps in `backend/README.md`, e2e tests in `backend/test/security.e2e-spec.ts`.

## 3. No API changes in other slices

- 11B–11I, 11L, 11M, 11N–11S change Android only, unless 11L's backup note is changed by the owner.
  - Journal encryption at rest (11L) does not change the cloud snapshot format in this round. The snapshot stays plain JSON. This is documented in the backup screen copy and the audit.
- Push nudges (11M) use the existing `GET /nudges`, `POST /nudges/:id/read` and `POST /nudges/read-all` endpoints.
