# Neon database setup for HabitWork

This guide sets up a Neon PostgreSQL database for the HabitWork backend.
The backend uses NestJS, Prisma 6 and PostgreSQL. The schema has three migrations:
`20261222000000_init`, `20261223000000_challenges` and `20261223000100_backup`.
The Android app does not change.

Do not put real connection strings, passwords or `JWT_SECRET` in Git.

## 1. Create the Neon project

1. Sign in at https://console.neon.tech.
2. Click **New Project**.
3. Choose a name, for example `habitwork`, and the region nearest to your backend.
4. Keep the default PostgreSQL version and database name, or note the database name you choose.
5. Create the project. Neon creates a `main` branch and a default database.

## 2. Get two connection strings

Neon gives a pooled string and a direct string.

- The **pooled** string has `-pooler` in the host name. The backend app uses it for normal queries.
- The **direct** string has no `-pooler` in the host name. Prisma CLI uses it for migrations.

In the Neon Console, click **Connect** in the left navigation.

1. Turn **Connection pooling** on. Copy the string. This is `DATABASE_URL`.
2. Turn **Connection pooling** off. Copy the string again. This is `DIRECT_URL`.

Both strings look like this:

```text
postgresql://USER:PASSWORD@HOST/DBNAME?sslmode=require&channel_binding=require
```

Keep `sslmode=require`. Keep `channel_binding=require` if Neon includes it.
Do not share these strings. They contain your database password.

## 3. Configure Prisma

Current source uses one URL in `backend/prisma/schema.prisma`:

```prisma
datasource db {
  provider = "postgresql"
  url      = env("DATABASE_URL")
}
```

To use the pooled string for the app and the direct string for migrations, add
`directUrl`:

```prisma
datasource db {
  provider  = "postgresql"
  url       = env("DATABASE_URL")
  directUrl = env("DIRECT_URL")
}
```

Prisma Client uses `DATABASE_URL`. Prisma Migrate uses `DIRECT_URL`.

Prisma Migrate needs a direct connection. It does not work through the Neon
pooler. If you use a pooled URL in `DATABASE_URL` without `directUrl`, migrate
can fail.

If you run only one small backend instance, you can skip the `directUrl` change.
In that case, set both `DATABASE_URL` and the migration command to the direct
string. The app connects directly, and migrations also connect directly.

## 4. Create the local environment file

In `backend/`, create a file named `.env`. This file is ignored by Git.

```env
DATABASE_URL="postgresql://USER:PASSWORD@ENDPOINT-pooler.REGION.aws.neon.tech/DBNAME?sslmode=require&channel_binding=require"
DIRECT_URL="postgresql://USER:PASSWORD@ENDPOINT.REGION.aws.neon.tech/DBNAME?sslmode=require&channel_binding=require"
JWT_SECRET="PASTE_A_LONG_RANDOM_VALUE_HERE"
PORT=8080
```

Generate a strong JWT secret, for example:

```bash
openssl rand -hex 32
```

Use the full string from Neon for each URL. Do not add or remove characters.
The database name must match the database in the Neon connection details.
`backend/.env.example` holds placeholders only. Never commit `backend/.env`.

If you deploy on a server or hosting service, add the same variables in that
platform's secret or environment settings. Do not upload `.env`.

## 5. Apply the migrations

From the `backend/` folder:

```bash
npm ci
npx prisma migrate deploy
npx prisma migrate status
```

`migrate deploy` applies pending migrations only. It does not reset the database.
Use `DIRECT_URL` or a direct `DATABASE_URL` for this command.

Do not run `npx prisma migrate reset` on the Neon `main` branch. It deletes all
data in the branch.

Expected result: all three migrations are applied:

```text
20261222000000_init
20261223000000_challenges
20261223000100_backup
```

You can check the tables in the Neon SQL Editor:

```sql
SELECT migration_name FROM _prisma_migrations ORDER BY finished_at;

SELECT table_name
FROM information_schema.tables
WHERE table_schema = 'public'
  AND table_name IN (
    'challenges', 'challenge_members', 'challenge_invites',
    'challenge_check_ins', 'activity_events', 'event_reactions',
    'nudges', 'backup_snapshots'
  )
ORDER BY table_name;
```

You should see the three migrations and all eight Phase 09 tables.

## 6. Run the backend with Neon

From `backend/`:

```bash
npm run build
npm start
```

Or in development mode:

```bash
npm run start:dev
```

The API starts on `http://localhost:8080` with the base path `/api/v1`.

The local Docker Compose file points `DATABASE_URL` to its own
`habitwork-db` container. It does not read Neon by default. To run the API
container with Neon, replace the `DATABASE_URL` value in the API service or use
an environment override. Keep `JWT_SECRET` in the environment. Use the direct
Neon URL for the container's `npx prisma migrate deploy` step.

## 7. Quick smoke test

With the API running against Neon, register a test user and check backup
metadata:

```bash
curl -sS -X POST http://localhost:8080/api/v1/auth/register \
  -H 'Content-Type: application/json' \
  -d '{"email":"neon_test@example.com","username":"neon_test","password":"correct-horse-battery","displayName":"Neon Test"}'
```

Copy `accessToken` from the response. Then run:

```bash
TOKEN="PASTE_ACCESS_TOKEN"
curl -sS http://localhost:8080/api/v1/backup \
  -H "Authorization: Bearer $TOKEN"
```

Expected result: `{"exists":false}` for a new account. Then upload a backup with
`PUT /api/v1/backup`, header `X-Backup-Base-Revision: 0`, and a JSON body with
`schemaVersion` and the 18 table keys. Read `docs/PHASE_09_API_CONTRACT.md` for
the exact body and headers.

The local Docker Compose runtime was verified with 19 backup endpoint checks.
It applied all three migrations in a fresh PostgreSQL 16 container. This does
not replace a check against your Neon project.

## 8. Use a separate Neon branch for tests

Backend tests delete all rows in the test database. Never point `npm test` at
the Neon `main` branch.

1. In Neon, create a branch named `test` from `main`.
2. Get the connection strings for the `test` branch.
3. Run tests with that branch only:

```bash
cd backend
DATABASE_URL="postgresql://...test-branch..." \
DIRECT_URL="postgresql://...test-branch-direct..." \
npm test
```

If your Prisma schema does not have `directUrl`, set both variables to the
branch's direct URL.

## 9. Backups, privacy and limits

- Neon keeps automatic backups and point-in-time history according to your plan.
- HabitWork cloud backup stores one snapshot per account in `backup_snapshots`.
  It stores habit, task, journal, calendar, focus and review data only when the
  user turns cloud backup ON.
- Challenge rows contain no habit names, journal text or private history.
- Do not use Neon's SQL editor to edit `backup_snapshots.payload` by hand.
  The server checks the SHA-256 and revision on every upload.
- Neon computes can sleep when idle. The first request after sleep can be slower.
- Prisma uses prepared statements. If a pooled connection gives a prepared
  statement error, use the direct URL or add the Neon recommended pool settings.
  Migrations must always use the direct URL.

## 10. Troubleshooting

- **`P1001: Can't reach database server`**: check the host name, region and
  `sslmode=require`. Check that the Neon project is not suspended.
- **`P1017: Server has closed the connection`**: check the connection string and
  network. For serverless or short-lived connections, use the pooled string.
- **Migration fails through the pooler**: use the direct string in `DIRECT_URL`
  or in `DATABASE_URL` for the migration command.
- **`Environment variable not found: DIRECT_URL`**: add `DIRECT_URL` to
  `backend/.env`, or remove `directUrl` from the schema and use the direct URL
  for `DATABASE_URL`.
- **Authentication error after deploy**: confirm `JWT_SECRET` is set to the same
  value on every backend instance. Changing it signs out all users.
- **Test data is missing after tests**: tests clean tables. Use a separate test
  branch, not `main`.

## References

- Connect from Prisma to Neon: https://neon.com/docs/guides/prisma
- Prisma migrations with Neon: https://neon.com/docs/guides/prisma-migrations
- Neon connection pooling: https://neon.com/docs/connect/connection-pooling
- HabitWork API contract: `docs/PHASE_09_API_CONTRACT.md`
- HabitWork Phase 08 API contract: `docs/PHASE_08_API_CONTRACT.md`
