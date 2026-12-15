# Phase 10 — Offline sync and backup

Read `AGENTS.md`, `docs/IMPLEMENTATION_ROADMAP.md`, `docs/DEVELOPMENT_STATUS.md` and the matching `docs/` architecture documents.

## Scope

Goal: reliable opt-in synchronization and cross-device restore.

Tasks: durable transactional outbox; sync queue; idempotency; retry/backoff; conflict policy by entity; server versioning; deletion tombstones; selective sync consent; export/restore; local-first UI states. Define which data categories sync and which remain device-only. Do not silently upload journal or sensitive habit data.

Acceptance: airplane-mode workflows; reconnect; duplicate request; process kill; partial failure; multi-device edits; account logout; backup restore; data deletion tests. No data loss or duplicate records.

## Required workflow
1. Inspect actual source and propose a plan only.
2. Wait for explicit owner approval.
3. Implement in small approved slices.
4. Add/update tests and run them.
5. Run `./build.sh` when Docker is available and record exact output.
6. Inspect diff; report migration/permission impact and phone test steps.
7. Update `docs/DEVELOPMENT_STATUS.md` only with verified results.

Do not commit, merge, push, delete data or expand scope without explicit authorization.
