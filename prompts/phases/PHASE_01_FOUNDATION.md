# Phase 01 — Test, schema and architecture foundation

Read `AGENTS.md`, `docs/IMPLEMENTATION_ROADMAP.md`, `docs/DEVELOPMENT_STATUS.md` and the matching `docs/` architecture documents.

## Scope

Goal: establish safe foundations while preserving the existing app and all v1 data.

Tasks (plan first):
1. Add unit-test infrastructure and test clock/date utilities.
2. Enable Room schema export and commit schema snapshots.
3. Add a populated-v1 migration test harness before changing schema.
4. Centralize Clock/timezone/date-key access behind a testable abstraction.
5. Introduce domain repository interfaces/use-case boundaries incrementally; preserve current screens.
6. Centralize dependency composition without adding a DI framework unless approved.
7. Add baseline tests for current repositories and date utilities.

Acceptance: current app builds; tests pass; v1 data migration path is proven; no destructive fallback; all four tabs remain functional. No large package move or multi-module conversion in this phase.

## Required workflow
1. Inspect actual source and propose a plan only.
2. Wait for explicit owner approval.
3. Implement in small approved slices.
4. Add/update tests and run them.
5. Run `./build.sh` when Docker is available and record exact output.
6. Inspect diff; report migration/permission impact and phone test steps.
7. Update `docs/DEVELOPMENT_STATUS.md` only with verified results.

Do not commit, merge, push, delete data or expand scope without explicit authorization.
