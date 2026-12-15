# HabitWork Development Status

## Baseline
- Source archive reviewed: `habitwork-v1.0.1.zip`
- Package: `com.habitwork.app`, version 1.0.1 (versionCode 2), minSdk 26, target/compile 34.
- Branch: `phase-00-baseline`, based on `main` at `aba2b3a`.
- Existing APK `app/build/outputs/apk/debug/app-debug.apk` is the owner's accepted functional reference. It was not rebuilt, installed, replaced or deleted during Phase 00.
- Build verification: **PASSED** on 2026-12-15. `./build.sh` (Docker Compose, `gradle :app:assembleDebug --no-daemon`) exited 0. Container build: `BUILD SUCCESSFUL in 1m 43s`. Docker image build: `BUILD SUCCESSFUL in 7m 1s`. APK: `app/build/outputs/apk/debug/app-debug.apk`, 18,070,144 bytes. Log: `auditreport/build-phase00.log` (git-ignored). Only pre-existing deprecation warnings; no code errors.
- Phone installation/manual regression: **NOT verified** for the rebuilt APK. Owner phone checklist is in Phase 00 handoff.
- Automated tests: no test source sets exist (`app/src/test`, `app/src/androidTest` absent).

## Current confirmed application features
- Streaks: abstinence/routine habit records, relapse/restart, streak display.
- Planner: per-day tasks with time/notes and pending/done/skipped states.
- Review: mood and checklist items.
- Allies: local accountability contact records; no SMS sending.
- Alarms: AlarmManager, receiver, foreground service, full-screen activity, boot/time/timezone receiver.

## Phase 00 changes (built, not phone-verified)
1. **P00-01** — `StreaksViewModel.addHabit` now uses the persisted row ID from `insertHabit` to schedule the alarm. `AlarmManagerHelper` ignores IDs `<= 0`.
2. **P00-02** — `BootReceiver` and the manifest no longer handle `LOCKED_BOOT_COMPLETED`. Alarm restoration runs on `BOOT_COMPLETED` after unlock, plus time and timezone changes.
3. **P00-03** — `AlarmReceiver` verifies the habit still exists and its alarm is enabled. For a normal alarm it schedules the next daily occurrence before showing the alarm, so ignored alarms still repeat. Snooze no longer cancels the next day's main alarm. Dismiss cancels snooze and reschedules the next daily occurrence (idempotent). Relapse cancels both. Repeat behavior remains daily via `alarmHour`/`alarmMinute`; `habit_recurrences` is not used.
4. **P00-04** — Deleting a habit cancels both the main alarm and the snooze alarm. `AlarmActivity` stops the ring service and closes if the habit is missing or not alarm-enabled.
5. **P00-05** — The alarm screen loads the habit kind. Only abstinence habits show "I Relapsed". Routine habits show Snooze and Dismiss. `AlarmViewModel.handleRelapse` also rejects non-abstinence habits.
6. **P00-06** — On Android 13+, saving a habit with an alarm shows a short explanation before requesting `POST_NOTIFICATIONS`. The prompt is remembered and shown once. Tracking works if permission is denied.
7. **P00-07** — `AlarmReceiver` no longer calls `startActivity` directly. It starts `AlarmRingService`, whose notification uses a full-screen intent with `CATEGORY_ALARM` and falls back to a normal notification.
- `.gitignore` no longer hides Markdown files. Documentation is visible to Git. `auditreport/` added for local audit reports and build logs.

## Known issues and deferred items
1. **P00-D01 — Daily worker catch-up.** `DailyWorker` processes only yesterday's pending tasks and review items. WorkManager runs every 24 hours and is not an exact local-midnight scheduler. If the device is off or work runs late, earlier days are skipped. Proposed later algorithm: persist a last-processed day key. On each run, walk every day from the day after that key through yesterday. For each day, mark pending tasks as SKIPPED and pending review items as MISSED, then initialize today's review items and save the new last-processed day key. Do not implement in Phase 00.
2. **P00-D02 — Recurrence model.** `habit_recurrences` table, entity, DAO and repository methods exist, but no UI, alarm or worker code inserts or reads recurrences. Alarms use only `alarmHour`/`alarmMinute` daily. Redesign is deferred.
3. **P00-D03 — Date/time policy.** Direct `LocalDate.now()` and `LocalDateTime.now()` calls exist in `DateUtils`, `Entities`, `PlannerViewModel`, `StreaksViewModel`, `ReviewViewModel` and `HabitUtils.getNextAlarmTime`. `ZoneId.systemDefault()` is used in `Converters`, `DateUtils.epochMillisToDate` and `AlarmManager`. Fixed 24-hour math is used in `HabitUtils` longest-streak conversion and the 24-hour WorkManager period. These can shift day boundaries around DST and timezone travel. Centralizing the policy is deferred.
4. **P00-D04 — Room migration strategy.** Database version is 1. `exportSchema = false`. No schema JSON, no `room.schemaLocation`, no migrations and no destructive fallback exist. A future version bump without a migration will fail. Migration work is deferred.
5. **P00-D05 — Automated test foundation.** Test dependencies (`junit`, AndroidX test, Espresso, Compose UI test) are declared, but no test source sets or test files exist. Test infrastructure is proposed for Phase 01.
6. Streak logic has no per-day completion history.
7. Social features, cloud sync, accounts, calendar, focus timer and journaling are later-phase features and are not implemented.

## Current phase
Phase 00 — implementation done, static checks done, debug APK rebuilt successfully. Waiting for owner phone testing and review. Phase 01 plan is written in `auditreport/PHASE_01_PLAN.md` and waits for owner approval; no Phase 01 edits made.

## Verification
- Static checks: `git status --short`, `git diff --check`, `git diff --stat`, `git check-ignore -v` (after edits). Passed.
- Build: `./build.sh` passed on 2026-12-15 (exit 0); APK rebuilt at `app/build/outputs/apk/debug/app-debug.apk`.
- Lint, unit tests and instrumented tests: NOT RUN — no test source sets exist yet.
- Manual phone regression checklist: NOT RUN. See the Phase 00 handoff message and `auditreport/PHASE_00_IMPLEMENTATION_AUDIT.md`.

## Change log
- Documentation pack prepared from source archive; no app source files changed by that pack.
- Phase 00: `.gitignore` fixed; P00-01 through P00-07 source fixes applied; deferred items documented; deferred items D01 to D05 recorded; debug APK rebuilt successfully with `./build.sh` on 2026-12-15. Audit reports moved to git-ignored `auditreport/`. No phone testing yet.
- Phase 01: plan only in `auditreport/PHASE_01_PLAN.md`; no edits.
- Update this section after each verified implementation phase.
