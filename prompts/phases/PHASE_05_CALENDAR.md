# Phase 05 — Calendar and time blocking

Read `AGENTS.md`, `docs/IMPLEMENTATION_ROADMAP.md`, `docs/DEVELOPMENT_STATUS.md` and the matching `docs/` architecture documents.

## Scope

Goal: add an internal calendar with month/week/day/agenda views.

Tasks: define event model and recurrence rules; show tasks, events, habit commitments and focus blocks as distinct types; support create/edit/delete and time blocking; handle timezone and all-day events; optionally integrate Android Calendar provider with just-in-time permission or ACTION_INSERT fallback. Do not request calendar permission on launch.

Acceptance: calendar tests for all-day/timed events, recurrence, timezone changes, overlap display and task/event links. Permission-denied fallback works.

## Required workflow
1. Inspect actual source and propose a plan only.
2. Wait for explicit owner approval.
3. Implement in small approved slices.
4. Add/update tests and run them.
5. Run `./build.sh` when Docker is available and record exact output.
6. Inspect diff; report migration/permission impact and phone test steps.
7. Update `docs/DEVELOPMENT_STATUS.md` only with verified results.

Do not commit, merge, push, delete data or expand scope without explicit authorization.
