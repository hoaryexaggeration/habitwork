# Phase 07 — Review, journal, achievements and analytics

Read `AGENTS.md`, `docs/IMPLEMENTATION_ROADMAP.md`, `docs/DEVELOPMENT_STATUS.md` and the matching `docs/` architecture documents.

## Scope

Goal: deepen reflection and provide accurate progress insights.

Tasks: private journal entries; review prompts and templates; historical search; mood trends; habit completion rate; task throughput; focus totals; streak trends; rule-based achievements. Define formulas and missing-data behavior. Keep journal content private and out of social events by default.

Acceptance: formulas have tests and explanatory labels; privacy controls are tested; historical data is not fabricated; UI handles empty/incomplete history.

## Required workflow
1. Inspect actual source and propose a plan only.
2. Wait for explicit owner approval.
3. Implement in small approved slices.
4. Add/update tests and run them.
5. Run `./build.sh` when Docker is available and record exact output.
6. Inspect diff; report migration/permission impact and phone test steps.
7. Update `docs/DEVELOPMENT_STATUS.md` only with verified results.

Do not commit, merge, push, delete data or expand scope without explicit authorization.
