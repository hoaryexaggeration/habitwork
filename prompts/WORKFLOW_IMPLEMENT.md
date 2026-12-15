# Prompt — Implement one approved task

Implement only the exact task and approved plan supplied by the owner. Re-read `AGENTS.md` and the relevant docs. Inspect the current source before editing. Keep the change as small as possible. Do not refactor unrelated code or add dependencies unless approved.

Protect existing user data. If a schema change is needed, implement explicit Room migration and tests. Do not use destructive migration. Add/adjust tests for changed behavior. Run relevant tests, then `./build.sh` if Docker is available. Inspect `git diff --check` and the complete diff. Do not commit, merge or push unless explicitly authorized.

Report exact files changed, migration details, test/build commands and results, APK path only if confirmed, manual phone test steps, known gaps and status update proposal.
