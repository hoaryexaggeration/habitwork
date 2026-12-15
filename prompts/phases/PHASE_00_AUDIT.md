# Phase 00 — Baseline audit and safety

Read `AGENTS.md`, `docs/IMPLEMENTATION_ROADMAP.md`, `docs/DEVELOPMENT_STATUS.md` and the matching `docs/` architecture documents.

## Scope

Goal: establish a verified baseline without changing product behavior.

Tasks:
1. Confirm repository/Git state and create no branch/commit unless owner directs.
2. Run the existing `./build.sh` on the owner's Docker environment and capture output/exit status.
3. Install the resulting debug APK on a test phone and record the existing four tabs and alarm behavior.
4. Add a regression checklist; do not add source changes unless separately approved.
5. Reproduce the stale generated habit ID alarm issue with a controlled test or code-level proof.
6. Confirm whether recurrence rows are created/used and how the UI exposes them.
7. Record Android OS/device, notification permission, exact-alarm access and alarm results.

Acceptance: verified build status; Git backup/branch agreed; existing behavior documented; all high-risk issues prioritized. Do not proceed to schema refactoring until the owner approves.

## Required workflow
1. Inspect actual source and propose a plan only.
2. Wait for explicit owner approval.
3. Implement in small approved slices.
4. Add/update tests and run them.
5. Run `./build.sh` when Docker is available and record exact output.
6. Inspect diff; report migration/permission impact and phone test steps.
7. Update `docs/DEVELOPMENT_STATUS.md` only with verified results.

Do not commit, merge, push, delete data or expand scope without explicit authorization.
