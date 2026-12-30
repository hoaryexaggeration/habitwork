# HabitWork Testing Strategy

## Current state (Phase 11, 2026-12-30)
- Android JVM and Robolectric suite: 535 tests in 90 suites, including 7 Robolectric Compose UI test classes (home quick actions, check-in dialog, archive/delete/journal-delete dialogs, Settings, backup status card and restore prompts).
- Lint runs with 0 errors. Backend e2e tests run in Docker against PostgreSQL (7 suites, 55 tests).
- Android instrumented device tests are not present; phone, emulator, manual and visual checks are NOT RUN by owner request.
- CI: `.github/workflows/android.yml` runs `assembleDebug`, `testDebugUnitTest` and `lintDebug`; `.github/workflows/backend.yml` runs backend tests and build against a PostgreSQL service. The workflows have not yet run on GitHub.

## Test layers
1. Domain unit tests: streaks, recurrence, date boundaries, timer calculations, achievements.
2. Repository/Room tests: CRUD, transaction behavior, query ordering and legacy compatibility.
3. Migration tests: populated v1 database upgraded without data loss.
4. ViewModel tests: state transitions, loading/error handling and action dispatch.
5. Compose UI tests: navigation, form validation, completion, empty states and accessibility semantics.
6. Android instrumentation/manual tests: alarms, notification permissions, reboot/timezone, calendar/contact intents, background timer.
7. Backend contract/integration tests: authentication, friend requests, challenge rules, privacy, idempotency and shared streak validation.
8. End-to-end tests: offline use, reconnect/sync, process death and multi-device conflict cases.

## Baseline regression checklist
- Launch app and navigate all five tabs (Home, Habits, Plan, Focus, Social).
- Create/edit/delete both habit kinds.
- Relapse and restart habit; verify streak display.
- Create/update/complete/skip/delete tasks on current and future dates.
- Set mood, add/toggle/delete review items, finish review.
- Add/edit/delete accountability contact.
- Schedule, ring, snooze and dismiss an alarm.
- Reboot/timezone/time-change behavior where device testing is available.
- Verify app data remains after app upgrade.

## Commands
Primary APK build:
```bash
./build.sh
```
Suggested Gradle test commands inside the existing Docker builder environment (verify task availability):
```bash
gradle :app:testDebugUnitTest --no-daemon
gradle :app:lintDebug --no-daemon
gradle :app:assembleDebug --no-daemon
gradle :app:assembleRelease --no-daemon   # R8 build; sign with local/env keystore
```
Backend tests:
```bash
cd backend
npm test
```
Do not assume connected or instrumented tests can run in a container without a configured emulator/device. Record unavailable tests as not run, not passed.

## Phase exit gate
A phase is complete only when acceptance criteria are met, tests pass or exceptions are documented, the APK build is verified, manual phone testing is recorded, and the development status is updated.
