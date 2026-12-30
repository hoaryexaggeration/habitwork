# HabitWork Phase 08 backend

Accounts, profiles, friend requests, blocks and privacy for HabitWork.
The server stores identity and social graph data only. It stores no habit,
task, journal, calendar, focus or review data.

Stack: NestJS + PostgreSQL + Prisma. Base path: `/api/v1`. Contract:
`../docs/PHASE_08_API_CONTRACT.md`.

## Local run

```bash
cd backend
docker compose up --build -d
```

Set `JWT_SECRET` in the environment first. Do not commit real secrets.

## Environment variables

| Variable | Required | Notes |
|---|---|---|
| `DATABASE_URL` | Yes | PostgreSQL connection string. |
| `DIRECT_URL` | Yes | Direct database URL for Prisma. |
| `JWT_SECRET` | Yes in production | Long random value (at least 16 characters). |
| `RESEND_API_KEY` | Yes in production | Resend API key for password reset emails. |
| `RESEND_FROM_EMAIL` | Yes in production | Verified sender, for example `HabitWork <no-reply@yourdomain>`. |
| `RESET_CODE_TTL_MINUTES` | No | Password reset code lifetime. Default `30`. |
| `RATE_LIMIT_*` | No | In-memory rate limit overrides: `RATE_LIMIT_AUTH_PER_MINUTE` (10), `RATE_LIMIT_SOCIAL_PER_MINUTE` (30), `RATE_LIMIT_BACKUP_PER_MINUTE` (10), `RATE_LIMIT_DEFAULT_PER_MINUTE` (120). |
| `TRUST_PROXY_HOPS` | No | Proxy hops in front of the app for client IP lookup. Default `1` (Render proxy). Use `0` only when the app is exposed directly. |

Password reset emails use Resend. In production the server fails at startup if
`RESEND_API_KEY` or `RESEND_FROM_EMAIL` is missing. In non-production it logs a
warning and sends no email. Tests (`NODE_ENV=test`) record emails in an in-memory
outbox and never call the network. Reset codes are never logged.

## Deploy notes (Render)

### Environment checklist

Set these variables in the Render service before the first deploy and after any change:

- [ ] `DATABASE_URL` — PostgreSQL connection string (Neon, with `sslmode=require` if needed).
- [ ] `DIRECT_URL` — direct connection string for Prisma migrations.
- [ ] `JWT_SECRET` — long random value (at least 16 characters). The server refuses to start in production when it is missing or short.
- [ ] `RESEND_API_KEY` — Resend API key. Required in production; startup fails without it.
- [ ] `RESEND_FROM_EMAIL` — verified Resend sender, for example `HabitWork <no-reply@yourdomain>`. Required in production; startup fails without it.
- [ ] `RATE_LIMIT_AUTH_PER_MINUTE`, `RATE_LIMIT_SOCIAL_PER_MINUTE`, `RATE_LIMIT_BACKUP_PER_MINUTE`, `RATE_LIMIT_DEFAULT_PER_MINUTE` — optional overrides; defaults are `10`, `30`, `10`, `120`.
- [ ] `RESET_CODE_TTL_MINUTES` — optional; default `30`.
- [ ] `TRUST_PROXY_HOPS` — optional; default `1` works behind the Render proxy.

After the first deploy, run `npx prisma migrate deploy` (the container start command already does this) and confirm all migrations applied.

### Single instance and rate limiter

The rate limiter and the password reset per-email buckets use an in-memory store.
Run **one** backend instance only. With two or more instances each has its own
counters and limits become looser than configured. A shared store (for example
Redis) is not part of this phase.

### Trust boundary and CORS

The only client is the HabitWork Android app. It is not a browser client, so the
server sends no CORS allow-list headers and does not accept browser cookies.
Auth uses a Bearer access token and a refresh token in the JSON body. Do not add
an `Access-Control-Allow-Origin: *` rule. If a web client is added later, add an
explicit allow-list for that origin only.

### Response headers and body limits

Every route, including `/api/v1`, 404 and error responses, sends:

- `X-Content-Type-Options: nosniff`
- `X-Frame-Options: DENY`
- `Referrer-Policy: no-referrer`
- no `X-Powered-By` header

Body caps stay: JSON requests are limited to 11 MB; `PUT /api/v1/backup` accepts at most 10 MB. Larger uploads get `413 BACKUP_TOO_LARGE`.

The app sets `trust proxy` to one hop by default so the rate limiter uses the
client IP from `X-Forwarded-For` when it runs behind the Render proxy.

### Live smoke steps for `habitwork.onrender.com`

Run these after deploy, with the service awake (free instances may need one warm-up request):

1. `curl -i https://habitwork.onrender.com/api/v1/me` — expect `401`, body code `UNAUTHENTICATED`, plus the three security headers, and no `X-Powered-By` header.
2. `curl -i -X POST https://habitwork.onrender.com/api/v1/auth/register -H 'Content-Type: application/json' -d '{"email":"bad"}'` — expect `400` with `VALIDATION_ERROR` and the security headers.
3. `curl -i -X POST https://habitwork.onrender.com/api/v1/auth/password/forgot -H 'Content-Type: application/json' -d '{"email":"smoke-test@example.com"}'` — expect `202` with the same message for known and unknown emails.
4. If a real test mailbox is allowed, use the app `Forgot password?` flow and confirm the code email arrives through Resend.
5. Sign in from the app, upload a small cloud backup, and confirm the backup screen shows it saved.

## Local tests

Start a PostgreSQL test database first, for example:

```bash
docker run -d --name habitwork-pg-test \
  -e POSTGRES_USER=habitwork -e POSTGRES_PASSWORD=habitwork \
  -e POSTGRES_DB=habitwork_test -p 55432:5432 postgres:16-alpine
cd backend
npm ci
npm test
```

`npm test` runs `prisma migrate deploy` and the Jest end-to-end tests
against `DATABASE_URL` (default local test URL above). Tests use no real
network and no real secrets. Prisma CLI also loads `backend/.env` when the
file exists, so keep `DATABASE_URL` there pointed at a local database or run
tests with an empty `.env` file.
