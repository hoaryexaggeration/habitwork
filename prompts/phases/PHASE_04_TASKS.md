# Phase 04 — Advanced task management

Read `AGENTS.md`, `docs/IMPLEMENTATION_ROADMAP.md`, `docs/DEVELOPMENT_STATUS.md` and the matching `docs/` architecture documents.

## Scope

Goal: evolve the daily planner into a flexible task manager.

Tasks: task lists/projects; priorities; start/due date/time; subtasks; tags; notes; recurrence; reminders; completion/skip/defer history; optional task-habit and task-focus links. Define recurrence and overdue semantics before schema implementation. Migrate legacy `tasks` rows without loss and preserve existing day planner behavior.

Acceptance: tests for recurrence generation, timezones, task state transitions, subtasks, deletion/archive behavior and migration. Existing task rows and statuses remain visible.

## Required workflow
1. Inspect actual source and propose a plan only.
2. Wait for explicit owner approval.
3. Implement in small approved slices.
4. Add/update tests and run them.
5. Run `./build.sh` when Docker is available and record exact output.
6. Inspect diff; report migration/permission impact and phone test steps.
7. Update `docs/DEVELOPMENT_STATUS.md` only with verified results.

Do not commit, merge, push, delete data or expand scope without explicit authorization.
