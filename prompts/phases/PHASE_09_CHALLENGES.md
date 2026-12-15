# Phase 09 — Challenges and social engagement

Read `AGENTS.md`, `docs/IMPLEMENTATION_ROADMAP.md`, `docs/DEVELOPMENT_STATUS.md` and the matching `docs/` architecture documents.

## Scope

Goal: build private/public challenges, shared streaks, activity feed, reactions and nudges.

Tasks: challenge templates (e.g. 7/21/30 days); invitation and join/leave lifecycle; participant-specific progress; opt-in habit sharing; server-validated shared streaks; privacy-aware feed; reactions; mute/report/block; notification preferences. Backend owns shared progress and challenge rules. A client submits evidence; it never sets the authoritative shared counter.

Acceptance: multi-user integration tests, tampered-client tests, privacy tests and offline retry/idempotency tests. Private habits never leak into feed.

## Required workflow
1. Inspect actual source and propose a plan only.
2. Wait for explicit owner approval.
3. Implement in small approved slices.
4. Add/update tests and run them.
5. Run `./build.sh` when Docker is available and record exact output.
6. Inspect diff; report migration/permission impact and phone test steps.
7. Update `docs/DEVELOPMENT_STATUS.md` only with verified results.

Do not commit, merge, push, delete data or expand scope without explicit authorization.
