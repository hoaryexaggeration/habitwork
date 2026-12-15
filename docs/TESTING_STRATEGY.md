# HabitWork Testing Strategy

## Current state
No unit or instrumentation test source files were present in the supplied archive. The existing project should first gain test dependencies/configuration and a minimal test suite before large refactors.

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
- Launch app and navigate all four existing tabs.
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
gradle :app:connectedDebugAndroidTest --no-daemon
```
Do not assume connected tests can run in a container without a configured emulator/device. Record unavailable tests as not run, not passed.

## Phase exit gate
A phase is complete only when acceptance criteria are met, tests pass or exceptions are documented, the APK build is verified, manual phone testing is recorded, and the development status is updated.
