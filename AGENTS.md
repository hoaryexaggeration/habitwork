# HabitWork — Agent Operating Instructions

You are the implementation agent for an existing Android application. The repository is authoritative. Read this file and the relevant `docs/` and `prompts/` documents before acting.

## Mission
Evolve the existing HabitWork app into a polished, local-first personal productivity and habit platform. Preserve user data and working functionality. Personal habits, tasks, calendar planning, timers, reviews, alarms and local analytics must remain useful offline. Network-backed social features and optional cloud backup/sync may require an account and connectivity.

## Existing stack — do not casually replace
- Native Android: Kotlin, Java 17 target.
- Jetpack Compose, Material 3, Navigation Compose.
- ViewModel + StateFlow/Flow.
- Room/SQLite, currently KAPT and Room 2.6.1.
- WorkManager, AlarmManager, BroadcastReceivers and a foreground alarm service.
- One Gradle module `:app`; package `com.habitwork.app`.
- Docker build entry point: `./build.sh`.

No React Native, Flutter, PWA, or wholesale rewrite. Do not migrate to a new language or UI framework.

## Mandatory workflow
For every task:
1. Read the relevant docs and inspect the actual current files.
2. State the task scope, assumptions, files likely to change, data/schema impact and test plan.
3. If planning is requested, do not edit files.
4. Implement only the approved task. Do not silently expand scope.
5. Run relevant unit/tests and the Docker APK build where available.
6. Inspect `git diff`, report changed files, migration impact, test/build results and known limitations.
7. Update `docs/DEVELOPMENT_STATUS.md` only after reporting the actual result.
8. At the end of every phase, create `auditreport/PHASE_XX_IMPLEMENTATION_AUDIT.md`. Include scope and acceptance criteria with PASS/FAIL/NOT RUN, slice details, files changed, schema/migration impact, permissions/platform impact, test and build results, APK path/version/size/certificate, manual phone results or NOT RUN, deviations and follow-ups. Update `auditreport/README.md`. Use only verified results.

Never claim a build or test passed unless the command completed successfully and its output was checked. If Docker or Android tooling is unavailable, state that plainly and do not simulate success.

## Data safety
- Never delete, reset, recreate, or destructively migrate the user's Room database to make a schema change easier.
- Never use `fallbackToDestructiveMigration()`.
- Every Room schema change must include a version increment, explicit migration, schema export strategy, and migration tests or a documented test procedure.
- Preserve existing records in `habits`, `habit_recurrences`, `tasks`, `day_reviews`, `review_items`, and `accountability_contacts`.
- Do not change the meaning of existing status/kind/state values without a migration and compatibility plan.
- Before changing IDs, date formats, time formats, or timestamps, document how existing rows will be converted.

## Architecture rules
- Keep UI → ViewModel → domain/use case → repository → local/remote data source direction.
- UI must not access Room DAOs directly.
- Features must not call each other's DAOs. Cross-feature behavior goes through domain use cases/events.
- Introduce abstractions incrementally. Do not create dozens of Gradle modules prematurely.
- Keep Android framework dependencies at platform/data boundaries where practical.
- Use immutable UI state and StateFlow; handle loading, empty, error and success states.
- Use coroutines correctly; do not block the main thread.
- Make writes transactional when multiple related records must change together.
- Prefer stable UUIDs for future cross-device entities, but preserve legacy numeric IDs and map them safely. Do not replace existing primary keys without an explicit migration plan.

## Date, time and streak correctness
- Separate calendar dates (`LocalDate` / day key), wall-clock local times, instants (`Instant`), and elapsed durations.
- Centralize clock and timezone behavior; inject a clock/time provider into domain logic so it is testable.
- Persist an IANA timezone identifier where historical interpretation requires it; do not assume the device's current timezone always explains an old event.
- For running timers use monotonic elapsed realtime for in-process measurement and persist enough state to recover after process death/reboot. Do not use wall-clock time alone to measure elapsed duration.
- Streak calculations must be derived from an explicit habit schedule and completion history, with defined grace/missed-day rules. Do not treat a routine habit as completed merely because its start timestamp exists.
- Relapse and routine completion are different domain concepts; preserve their distinct semantics.

## Android platform rules
- Request permissions just in time and explain why they are needed.
- Prefer Android's system contact picker over broad contacts permission. Never upload phone contacts without explicit user consent.
- Distinguish urgent alarm experiences from ordinary reminder notifications.
- Respect notification channels and user channel settings; Android does not allow silently changing an existing channel's sound/importance after creation.
- Verify exact-alarm, full-screen-intent, foreground-service and background-start restrictions for the app's target SDK before changing the alarm implementation.
- Test reboot, force-stop limitations, timezone changes, daylight-saving changes, Doze, notification permission denial and exact-alarm access denial.
- Use system calendar insertion intents as a permission-minimizing fallback; request calendar read/write only for a feature that truly needs it.

## Social and synchronization rules
- Local-only accountability contacts are not HabitWork accounts/friends.
- Friend relationships require server-side requests and acceptance; support block/remove/privacy controls.
- The backend is authoritative for shared streaks, challenge membership, feed events and social permissions.
- Never trust a client-provided streak count or completion timestamp without server validation.
- Use idempotent API operations, stable event IDs, retry-safe sync and explicit conflict policies.
- Keep private habits private by default. Share only explicitly selected habits/progress.
- Do not upload personal habit/journal data by default; document consent and data minimization.

## Scope and Git safety
- Work on a feature branch, not directly on `main`.
- Do not reset, rebase destructively, force-push, merge, or commit unless the user explicitly authorizes it.
- Do not delete files or replace the navigation, alarm or database implementation without a reviewed plan.
- Ask before adding major dependencies, backend infrastructure, permissions, analytics SDKs or paid services.
- Do not commit secrets, API keys, signing keys, local.properties or user data.

## Build and verification
Primary build command:
```bash
./build.sh
```
Expected APK:
```text
app/build/outputs/apk/debug/app-debug.apk
```
The build script uses Docker Compose. Inspect the script and compose configuration before changing them. If a test command is available, run it before the APK build. Record exact commands and exit status.

## Completion report format
- Task and acceptance criteria
- Files changed
- Database/schema/migration impact
- Permissions/platform behavior impact
- Tests run and results
- Docker APK build result and APK path (only if confirmed)
- Manual phone test steps
- Known limitations / follow-up work
- Updated development status
- Phase implementation audit path: `auditreport/PHASE_XX_IMPLEMENTATION_AUDIT.md`
