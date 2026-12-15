# Phase 08 — Backend, accounts and friends

Read `AGENTS.md`, `docs/IMPLEMENTATION_ROADMAP.md`, `docs/DEVELOPMENT_STATUS.md` and the matching `docs/` architecture documents.

## Scope

Goal: introduce secure account-backed social relationships without making local features require connectivity.

First propose backend architecture/API contracts and get approval. A NestJS + PostgreSQL backend is a candidate, not an assumed requirement. Define auth/session/token storage, username discovery, friend request lifecycle, accept/reject/remove/block, profile visibility, rate limits, abuse reporting and data deletion. Local accountability contacts remain separate from registered friends. Do not use mock friend data as production behavior.

Acceptance: backend tests for authorization, request lifecycle, blocking, privacy and rate limiting; Android offline core remains fully usable; secrets are not embedded in APK.

## Required workflow
1. Inspect actual source and propose a plan only.
2. Wait for explicit owner approval.
3. Implement in small approved slices.
4. Add/update tests and run them.
5. Run `./build.sh` when Docker is available and record exact output.
6. Inspect diff; report migration/permission impact and phone test steps.
7. Update `docs/DEVELOPMENT_STATUS.md` only with verified results.

Do not commit, merge, push, delete data or expand scope without explicit authorization.
