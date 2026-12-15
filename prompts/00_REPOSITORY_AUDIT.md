# Prompt 00 — Read-only repository audit

You are operating inside the existing HabitWork repository. Read `AGENTS.md`, `AUDIT_REPORT.md` and all relevant `docs/` files first.

## Strict mode: READ ONLY
Do not create, edit, move, delete or format files. Do not run destructive commands. Do not change dependencies, Gradle configuration, Room schema, manifest or navigation.

## Tasks
1. Inspect the actual repository and compare it with `AUDIT_REPORT.md`.
2. Report the real Git branch, working-tree status and recent commit (do not change Git state).
3. Inspect the Docker build configuration and `build.sh`; identify exact commands and expected output.
4. Determine whether Docker is available in this terminal. If available, run the existing baseline build only if the user has authorized builds; otherwise ask.
5. Verify the reported alarm ID issue, recurrence usage, worker catch-up behavior, schema export/migration status and test presence against current source.
6. Identify any differences between this documentation and the repository.
7. Produce a prioritized audit table: finding, file/line, impact, proposed safe correction, tests required.
8. Identify risks that require a product decision rather than guessing.

## Output
Return:
- Repository identity and Git status
- Actual stack and file map
- Existing features verified
- Findings confirmed / findings not confirmed
- Build/test status (never claim success without output)
- Proposed Phase 00 action plan
- Questions requiring the owner

Do not implement anything. Wait for explicit approval.
