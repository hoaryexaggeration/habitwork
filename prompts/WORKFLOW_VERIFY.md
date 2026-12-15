# Prompt — Independent verification and code review

Do not make changes initially. Review the current diff against the approved plan and acceptance criteria.

Check for: unrelated edits, broken existing flows, data loss/migration errors, missing tests, timezone/streak edge cases, Android permission/background restrictions, resource leaks, coroutine misuse, accessibility regressions, insecure logging/secrets and build configuration drift.

Run relevant tests and `./build.sh` only if available/authorized. Report PASS/FAIL/NOT RUN for every acceptance criterion. If fixes are needed, list them and wait for approval before editing. Never describe a not-run check as passed.
