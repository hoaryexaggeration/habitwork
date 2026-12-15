# Phase 06 — Focus sessions and timers

Read `AGENTS.md`, `docs/IMPLEMENTATION_ROADMAP.md`, `docs/DEVELOPMENT_STATUS.md` and the matching `docs/` architecture documents.

## Scope

Goal: implement Pomodoro, countdown, stopwatch, interval and habit timers.

Tasks: timer presets; start/pause/resume/skip/complete; active session notification; sound/vibration completion; history and statistics; optional task/habit link; recovery after process death/reboot. Use monotonic elapsed realtime for active elapsed duration, with persisted wall-clock checkpoint and reboot reconciliation. Define behavior for device reboot and clock changes.

Acceptance: deterministic timer unit tests, process-death/restart tests, background notification tests and manual device test. No timer should gain/lose arbitrary time due to wall-clock adjustment.

## Required workflow
1. Inspect actual source and propose a plan only.
2. Wait for explicit owner approval.
3. Implement in small approved slices.
4. Add/update tests and run them.
5. Run `./build.sh` when Docker is available and record exact output.
6. Inspect diff; report migration/permission impact and phone test steps.
7. Update `docs/DEVELOPMENT_STATUS.md` only with verified results.

Do not commit, merge, push, delete data or expand scope without explicit authorization.
