# Phase 02 — Habit history and reliable streak engine

Read `AGENTS.md`, `docs/IMPLEMENTATION_ROADMAP.md`, `docs/DEVELOPMENT_STATUS.md` and the matching `docs/` architecture documents.

## Scope

Goal: evolve habits from start-time counters to schedule-aware, auditable completion history.

Before coding, request owner decisions on: what counts as completion for routine habits; whether abstinence habits require daily check-in or track elapsed clean time; grace/missed days; schedule edits; travel/timezone policy; relapse/restart behavior; freeze/skip rules.

Tasks:
1. Design and review schema for schedules, completion records and relapse history.
2. Implement explicit non-destructive Room migrations from current v1.
3. Preserve legacy streak values; do not invent past completion records.
4. Implement pure/testable streak calculator using schedule and history.
5. Add completion, undo/reversal and relapse domain use cases.
6. Add history/detail UI and explain streak calculations.
7. Ensure existing habits and screens remain compatible.

Acceptance: unit tests cover daily/weekday schedules, gaps, leap days, timezone changes, same-day duplicate completion, undo, relapse and longest streak. Migration tests prove old records preserved.

## Required workflow
1. Inspect actual source and propose a plan only.
2. Wait for explicit owner approval.
3. Implement in small approved slices.
4. Add/update tests and run them.
5. Run `./build.sh` when Docker is available and record exact output.
6. Inspect diff; report migration/permission impact and phone test steps.
7. Update `docs/DEVELOPMENT_STATUS.md` only with verified results.

Do not commit, merge, push, delete data or expand scope without explicit authorization.
