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
network and no real secrets.
