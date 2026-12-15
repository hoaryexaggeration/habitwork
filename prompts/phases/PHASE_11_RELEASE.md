# Phase 11 — Quality, accessibility and release readiness

Read `AGENTS.md`, `docs/IMPLEMENTATION_ROADMAP.md`, `docs/DEVELOPMENT_STATUS.md` and the matching `docs/` architecture documents.

## Scope

Goal: prepare a stable release candidate.

Tasks: full regression; accessibility/font scaling/contrast; performance and battery; database migration audit; permission and privacy review; secure storage and network review; crash-free alarm/timer behavior; backup/export/delete; release signing instructions kept out of repository; dependency/license review; target SDK and Play policy review.

Acceptance: signed-off release checklist, clean build, automated tests, physical-device matrix and documented known limitations. Never commit signing keys or secrets.

## Required workflow
1. Inspect actual source and propose a plan only.
2. Wait for explicit owner approval.
3. Implement in small approved slices.
4. Add/update tests and run them.
5. Run `./build.sh` when Docker is available and record exact output.
6. Inspect diff; report migration/permission impact and phone test steps.
7. Update `docs/DEVELOPMENT_STATUS.md` only with verified results.

Do not commit, merge, push, delete data or expand scope without explicit authorization.
