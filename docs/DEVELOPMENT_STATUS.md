# HabitWork Development Status

## Baseline
- Source archive reviewed: `habitwork-v1.0.1.zip`
- Package: `com.habitwork.app`, version 1.0.1 (versionCode 2), minSdk 26, target/compile 34.
- Phase 00 branch: `phase-00-baseline`, commit `60d5018` (pushed to `origin/phase-00-baseline`). Based on `main` at `aba2b3a`.
- Phase 01 branch: `phase-01-foundation`, created from `phase-00-baseline`. Phase 01 changes are uncommitted on this branch.
- Build verification (Phase 01): **PASSED** on 2026-12-16. `./build.sh` (Docker Compose, `gradle :app:assembleDebug --no-daemon`) exited 0. Container build: `BUILD SUCCESSFUL in 1m 54s`. Docker image build: `BUILD SUCCESSFUL in 8m 18s`. APK: `app/build/outputs/apk/debug/app-debug.apk`, 18,083,271 bytes. Log: `auditreport/build-phase01.log` (git-ignored). Only pre-existing deprecation warnings; no code errors.
- Phone installation/manual regression for the rebuilt APK: **NOT verified**. Checklist is in `auditreport/PHASE_01_IMPLEMENTATION_AUDIT.md`.
- Automated tests: 31 JVM unit tests **PASSED** in Docker on 2026-12-16. 0 failures, 0 skipped. Tests cover clock/date/streak utilities, Room v1 baseline and populated migration harness, repository behavior and habit use cases. Instrumented `androidTest` tests: none; NOT RUN.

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

## Phase 01 changes (built and unit-tested, not phone-verified)
1. **Time and date foundation** — New `core/time/TimeProvider.kt`, `SystemTimeProvider` and `AppClock` holder. `DateUtils`, `HabitUtils`, `Converters`, `PlannerViewModel`, `ReviewViewModel`, `StreaksViewModel`, `AlarmManager` and entity `createdAt` defaults now read time/zone through `TimeProvider`/`AppClock`. No direct system time or zone calls remain outside `TimeProvider.kt` (verified by grep). Storage format and streak formulas are unchanged.
2. **Test foundation** — Test-only dependencies added: `kotlinx-coroutines-test:1.7.3`, `androidx.test:core:1.5.0`, `androidx.room:room-testing:2.6.1`, `org.robolectric:robolectric:4.12.2`. Robolectric runs Room tests on the JVM in Docker; the `androidTest` fallback was not needed.
3. **Room schema export and baseline harness** — `exportSchema = true`; `room.schemaLocation` points to `app/schemas`; `app/schemas/com.habitwork.app.data.db.AppDatabase/1.json` is generated and tracked. New `DatabaseBaselineTest` creates a populated v1 SQLite file from the exact `1.json` DDL, opens it through Room and verifies all six tables, `PRAGMA user_version` and field values. No schema version change, no migration and no destructive fallback.
4. **Repository and alarm boundaries** — Interfaces added in `domain/repository` (`HabitRepository`, `TaskRepository`, `ReviewRepository`, `ContactRepository`) and `domain/alarm/HabitAlarmScheduler`. Existing `data/repository` classes implement the interfaces without renaming. `AndroidHabitAlarmScheduler` wraps `AlarmManagerHelper` with unchanged request codes, actions and PendingIntent identity.
5. **Habit use cases** — `AddHabitUseCase`, `DeleteHabitUseCase`, `RelapseHabitUseCase`, `RestartHabitUseCase` and `UpdateHabitUseCase` in `domain/usecase/habit`. Behavior matches Phase 00. `StreaksViewModel` now calls use cases.
6. **Composition root** — New `AppContainer` holds the database, `TimeProvider`, repositories (interface types), alarm scheduler and habit use cases. `HabitWorkApp.container` is lazy. ViewModel factories, `AlarmReceiver` and `BootReceiver` use the container; `AlarmActivity` gets its repository from the container.
7. **Tests** — `DateUtilsTest` (8), `HabitUtilsTest` (12), `DatabaseBaselineTest` (1), `RepositoryBaselineTest` (4), `HabitUseCasesTest` (6). Total 31 passed.

## Known issues and deferred items
1. **P00-D01 — Daily worker catch-up.** `DailyWorker` processes only yesterday's pending tasks and review items. WorkManager runs every 24 hours and is not an exact local-midnight scheduler. If the device is off or work runs late, earlier days are skipped. Proposed later algorithm: persist a last-processed day key. On each run, walk every day from the day after that key through yesterday. For each day, mark pending tasks as SKIPPED and pending review items as MISSED, then initialize today's review items and save the new last-processed day key. Not implemented.
2. **P00-D02 — Recurrence model.** `habit_recurrences` table, entity, DAO and repository methods exist, but no UI, alarm or worker code inserts or reads recurrences. Alarms use only `alarmHour`/`alarmMinute` daily. Redesign is deferred.
3. **P00-D03 — Date/time policy (partly resolved in Phase 01).** Time and zone reads now go through `TimeProvider`/`AppClock`. Fixed 24-hour math remains in `HabitUtils` longest-streak conversion and the 24-hour WorkManager period. Historical `LocalDateTime` values are still stored as epoch seconds using the read-time device zone in `Converters`. Formula and storage changes are deferred to a later phase.
4. **P00-D04 — Room migration strategy (partly resolved in Phase 01).** Schema export and v1 snapshot exist, and the populated-v1 baseline harness is ready. Database version is still 1; no migration exists yet. Phase 02 must add `Migration(1, 2)` and extend the harness with a populated 1 to 2 upgrade test. No destructive fallback.
5. **P00-D05 — Automated test foundation (resolved in Phase 01).** JVM unit tests and the Room Robolectric harness exist and pass in Docker. Instrumented tests still do not exist.
6. Streak logic has no per-day completion history.
7. Social features, cloud sync, accounts, calendar, focus timer and journaling are later-phase features and are not implemented.

## Current phase
Phase 01 — implemented on branch `phase-01-foundation`: slices A to D done, 31 unit tests pass, `./build.sh` passes. Phase 01 changes are uncommitted. Waiting for owner review, commit approval and phone regression testing.

## Build script and phase APKs
- `./build.sh` accepts an optional phase number: `./build.sh [phase-number]`. Without an argument, it reads the phase from the current branch name (for example `phase-01-foundation` gives phase 1).
- Version rule: the first successful build of a phase is `vN` (phase 01 gives `v1`). Each later build of that phase with changed source files is `vN.01`, `vN.02`, and so on. A rebuild with no source change keeps the same version. Version files are stored per phase in git-ignored `.build-state/`.
- Output APKs are saved per phase in git-ignored `dist/phase-NN/habitwork-vN.apk` (for example `dist/phase-01/habitwork-v1.apk`). The script passes `habitwork.versionName` and `habitwork.versionCode` to Gradle, so the APK metadata shows the same version (`v1`, versionCode 10001 for phase 01 base).
- Speed: the Docker build image now only provides JDK 17, Android SDK and Gradle. Source and Gradle files are mounted, dependency cache is kept in the `habitwork-gradle` volume, project cache is kept in `./.gradle`, and the image is rebuilt only when missing or when `Dockerfile` changes. Android build-tools 33.0.1 is in the image to stop a repeated download.
- Verified on 2026-12-16: `./build.sh` built `dist/phase-01/habitwork-v1.apk` (v1, versionCode 10001, 18,083,275 bytes). First run after the Dockerfile change took 3m 11s; a cached rebuild took 23s. Logs: `auditreport/build-phase01-v1*.log` (git-ignored).

## Verification
- Static checks: `git status --short`, `git diff --check` (exit 0), `git diff --stat`, grep for direct system time/zone calls (only `TimeProvider.kt`), grep for `fallbackToDestructiveMigration` (none), `git check-ignore` on schema JSON (not ignored). Passed.
- Unit tests: `docker compose run --rm habitwork-builder gradle :app:testDebugUnitTest --no-daemon` passed on 2026-12-16 (exit 0; 31 tests, 0 failures, 0 skipped). Logs: `auditreport/slice-a-tests.log`, `slice-b-tests.log`, `slice-c-tests.log` (git-ignored).
- Build: `./build.sh` passed on 2026-12-16 (exit 0); APK rebuilt at `app/build/outputs/apk/debug/app-debug.apk`, 18,083,271 bytes. Log: `auditreport/build-phase01.log`.
- Lint and instrumented tests: NOT RUN.
- Manual phone regression checklist: NOT RUN. See `auditreport/PHASE_01_IMPLEMENTATION_AUDIT.md`.

## Change log
- Documentation pack prepared from source archive; no app source files changed by that pack.
- Phase 00: `.gitignore` fixed; P00-01 through P00-07 source fixes applied; deferred items documented; deferred items D01 to D05 recorded; debug APK rebuilt successfully with `./build.sh` on 2026-12-15. Audit reports moved to git-ignored `auditreport/`. Committed as `60d5018` and pushed to `origin/phase-00-baseline`.
- Phase 01: plan approved; branch `phase-01-foundation` created; slices A to D implemented; schema snapshot generated; 31 unit tests and `./build.sh` passed on 2026-12-16. Not committed yet.
- Build tooling: `build.sh`, `Dockerfile`, `docker-compose.yml`, `app/build.gradle.kts`, `.gitignore` and `.dockerignore` updated for cached builds and versioned per-phase APKs. Verified `v1` build and 23s cached rebuild on 2026-12-16.
- Update this section after each verified implementation phase.
