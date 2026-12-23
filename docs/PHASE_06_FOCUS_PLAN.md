# Phase 06 — Focus Sessions and Timers Plan

Status: implemented on 2026-12-20. Slices 06A to 06E are done and verified on JVM/Docker. Phone checks are NOT RUN. Uncommitted.
Branch: `phase-06-focus`, created from `phase-05-calendar`. Phase 05 changes are still uncommitted on the same tree.

## Owner choices (2026-12-20)

1. **Focus entry:** Add a Focus bottom tab and remove Allies from the bottom bar. Keep five tabs: Streaks, Planner, Calendar, Focus, Review. Add an Allies link in the Streaks header so Allies stays reachable.
2. **Linked item at completion:** Record the link with the session. When the session completes, show a prompt to mark the linked task done or check in the linked routine habit. Never complete the linked item without the prompt.
3. **Reboot:** Pause the running session at its last saved elapsed time. On the next app open, show a recovery banner so the user can resume, skip or finish it. Do not count reboot time as focus time.
4. **Presets:** Classic set.
   - Pomodoro: 25 min focus, 5 min break, 4 rounds.
   - Countdown: 5, 15, 25 and 45 min.
   - Stopwatch: count up with no target.
   - Interval: 30 s work, 15 s rest, 8 rounds.
   - Habit timer: 10 min.

## Scope from `prompts/phases/PHASE_06_FOCUS_TIMER.md`

- Pomodoro, countdown, stopwatch, interval and habit timers.
- Timer presets.
- Start, pause, resume, skip and complete.
- Active session notification and sound/vibration on completion.
- History and statistics.
- Optional task or habit link.
- Recovery after process death and device reboot.
- Monotonic elapsed realtime for active elapsed time. Persisted wall-clock checkpoint.
- Deterministic timer unit tests, process-death/restart tests, background notification tests and manual device steps.

## Defaults and rules

1. **No new permission and no foreground service.** The app already has notification, exact-alarm and vibration permissions. The active timer uses an ongoing low-importance notification with a live chronometer. A manifest `FocusTimerReceiver` runs from an exact alarm at each phase end. If exact-alarm access is missing, it falls back to an inexact alarm and the UI shows a short note.
2. **Completion alert.** New channels:
   - `habit_focus_v1`: low importance, silent, for the active timer notification.
   - `habit_focus_alerts_v1`: high importance, default sound and vibration, for phase and session completion.
   Existing alarm and reminder channels stay unchanged.
3. **Session shape.**
   - `POMODORO`: `rounds` focus phases. A short break follows every focus phase except the last. Session completes after the last focus phase.
   - `COUNTDOWN`: one focus phase. Session completes when time reaches zero.
   - `STOPWATCH`: one open focus phase. Session completes only when the user taps Complete. Time counts up.
   - `INTERVAL`: `rounds` work phases. A rest phase follows every work phase except the last. Session completes after the last work phase.
   - `HABIT`: one focus phase. Session completes when time reaches zero. Can link a habit.
4. **Units.** Store durations in seconds in the session so interval presets can use 30 s and 15 s. Presets use minutes in the UI for Pomodoro, countdown and habit timer.
5. **Monotonic time.** Add `ElapsedRealtimeProvider` for `SystemClock.elapsedRealtime()` and boot count (`Settings.Global.BOOT_COUNT`). Active elapsed time uses only this provider. Wall clock is stored for display and checkpoints, never to measure active time.
6. **Process death, same boot:** A running session stores `elapsedMillis`, `phaseElapsedMillis`, `lastResumedElapsedRealtime` and `lastBootCount`. On reopen, active time adds `nowElapsedRealtime - lastResumedElapsedRealtime`. Pausing and resuming re-anchors the checkpoint. While the Focus screen is open, a checkpoint is saved every 5 seconds. A checkpoint is also saved when the app goes to the background.
7. **Device reboot:** Boot count changes or elapsed realtime goes backwards. The session becomes `PAUSED` at the saved elapsed time. The timer alarm is cancelled. Reboot time adds zero focus time.
8. **Clock or timezone change:** Active elapsed time does not change. The phase-end alarm is rescheduled from the monotonic remaining time. The device timezone is saved with the session for display.
9. **Phase end in the background.** `FocusTimerReceiver` loads the active running session, reconciles elapsed time, advances to the next phase or completes the session, persists the change, schedules the next phase alarm and updates or posts notifications. The UI refreshes from Room when opened.
10. **Skip.**
    - During a focus or work phase: skip moves to the next break, or completes the session if it is the last focus phase. Skipped focus time is not counted as completed phase time, but elapsed focus time already done stays in the session total.
    - During a break or rest phase: skip moves to the next focus phase, or completes the session if no focus phase remains.
    - Skip is not an interruption.
11. **Pause.** Each pause from a running state adds one to `interruptionCount`. Pause stops the phase-end alarm. Resume re-anchors and schedules the alarm again.
12. **Cancel.** Cancel ends the active session and saves it as `CANCELLED`. Cancelled sessions stay in history but do not count in completed-session statistics. Focus time from cancelled sessions is shown separately.
13. **Completion prompt.** When a session completes, save it with linked task or habit IDs. The Focus tab shows a prompt to mark the task done or check in the routine habit. The prompt calls the existing task or habit use cases. If the item was deleted, the link is `NULL` through the database foreign key.
14. **Statistics.** Show:
    - today's completed focus minutes and session count,
    - this week's completed focus minutes,
    - total completed sessions and total focus minutes,
    - average completed session length,
    - total interruptions (pause count),
    - recent history list with type, status, duration, time and linked item.
    Completed stats use `COMPLETED` sessions only. Cancelled time is not mixed into completed totals.
15. **No saved custom presets.** Presets are built in. The user can adjust the duration, break and rounds for the next session before start. Saving custom presets is deferred.
16. **Schema v6:** one new table `focus_sessions`. No old table or old row changes. No rows are added by the migration.

## Schema v6 draft

`focus_sessions`:

| Column | Type | Notes |
|---|---|---|
| `id` | INTEGER PK autoincrement | |
| `kind` | TEXT NOT NULL | `POMODORO`, `COUNTDOWN`, `STOPWATCH`, `INTERVAL`, `HABIT` |
| `status` | TEXT NOT NULL | `RUNNING`, `PAUSED`, `COMPLETED`, `CANCELLED` |
| `focusSeconds` | INTEGER NOT NULL | focus/work phase length |
| `breakSeconds` | INTEGER NOT NULL | break/rest phase length; 0 when unused |
| `rounds` | INTEGER NOT NULL | 1 for single-phase timers |
| `currentRound` | INTEGER NOT NULL | 1-based |
| `currentPhase` | TEXT NOT NULL | `FOCUS` or `BREAK` |
| `elapsedMillis` | INTEGER NOT NULL | total active time in finished phases, including breaks |
| `focusElapsedMillis` | INTEGER NOT NULL | focus/work time in finished focus phases only |
| `phaseElapsedMillis` | INTEGER NOT NULL | saved active time in current phase before run checkpoint |
| `interruptionCount` | INTEGER NOT NULL | pause count |
| `pausedAfterReboot` | INTEGER NOT NULL | default 0; true when reboot recovery paused the session |
| `promptResolved` | INTEGER NOT NULL | default 0; true after the completion prompt is resolved |
| `linkedTaskId` | INTEGER NULL | FK to `tasks.id`, `ON DELETE SET NULL` |
| `linkedHabitId` | INTEGER NULL | FK to `habits.id`, `ON DELETE SET NULL` |
| `timezoneId` | TEXT NOT NULL | IANA zone at start |
| `startedAtEpochMillis` | INTEGER NOT NULL | wall-clock checkpoint for display |
| `lastResumedAtEpochMillis` | INTEGER NULL | wall-clock checkpoint when running |
| `lastResumedElapsedRealtime` | INTEGER NULL | monotonic checkpoint when running |
| `lastBootCount` | INTEGER NULL | boot count when running |
| `endedAtEpochMillis` | INTEGER NULL | completion or cancel time |
| `createdAtEpochMillis` | INTEGER NOT NULL | |

Indexes on `linkedTaskId` and `linkedHabitId`.

`MIGRATION_5_6` runs `CREATE TABLE` and `CREATE INDEX` only. `6.json` is exported. No destructive fallback.

## Slices

### 06A — Timer domain, presets and pure state machine
- New `domain/focus/` models: session kind, phase, status, config, session, presets, start request and history statistics.
- Pure `FocusTimerEngine`:
  - remaining phase time from saved elapsed and monotonic delta,
  - phase end, skip, pause, resume, cancel, complete rules,
  - next phase and round selection,
  - process-death recovery on the same boot and paused recovery after reboot,
  - linked-item resolution rules.
- Classic preset list.
- `ElapsedRealtimeProvider` interface and fake-friendly `RecoverySnapshot` input.
- Unit tests for all five timer types, presets, pause/resume, skip, cancel, clamps, zero-length guards, clock jump immunity, same-boot process death and reboot recovery.
- No Room change in 06A.

### 06B — Schema v6, migration, repository and use cases
- `FocusSessionEntity`, `FocusDao`, `FocusRepository` interface and Room implementation, entity mapping.
- `AppDatabase` version 6, `MIGRATION_5_6`, `6.json`.
- Use cases: start, pause, resume, skip, complete, cancel, recover active session, update link, get/observe history and statistics.
- Validate links: linked task must exist and not be archived; linked habit must exist and be `ROUTINE` (habit timers only).
- Persist each transition. One active session at a time; starting a new session while one is active is rejected.
- Tests: populated v5 to v6 migration keeps old rows and opens the new table; cascade `SET NULL` on task and habit delete; repository CRUD and active lookup; start/pause/resume/skip/complete/cancel; active-session conflict; recovery after simulated process death and reboot; history and stats; baseline and old migration tests updated to version 6.

### 06C — Platform scheduler, notifications and recovery
- `AndroidElapsedRealtimeProvider` and `FocusTimerScheduler` interface with `AndroidFocusTimerScheduler`.
- Ongoing timer notification with live chronometer for running and paused states; silent low-importance channel.
- Completion notification on high-importance focus alert channel with default sound and vibration.
- `FocusTimerReceiver`: advances phase or completes session, reschedules next phase, updates notifications.
- `BootReceiver`: handle focus session recovery on boot, time change and timezone change; cancel timer alarm on reboot and mark paused.
- Start, pause, resume, skip, complete and cancel use cases update notifications and alarms.
- `AppContainer` wiring and manifest receiver. No new permission.
- Tests with Robolectric: channel creation, notification content and IDs, alarm scheduling and cancel, phase-end receiver advances to break and then next round, session completion alert, skip handling, reboot pauses session and cancels alarm, time change reschedules from monotonic remaining time, fallback when exact alarm is unavailable.

### 06D — Focus UI, navigation and completion prompt
- New `focus/ui/FocusScreen.kt` and `focus/ui/FocusViewModel.kt`.
- New `Tab.FOCUS` in the bottom bar. Remove `Tab.CONTACTS` from the bottom bar; add an Allies button in the Streaks header that opens Allies and a Back button to return.
- Focus screen:
  - timer type selector with classic presets,
  - editable duration, break and rounds before start,
  - optional task link and optional routine habit link,
  - active timer card with large time, phase label, round progress and a live tick from monotonic time,
  - controls: Start, Pause, Resume, Skip, Complete (stopwatch), Cancel (with confirm),
  - recovery banner for a session paused by reboot,
  - completion prompt to mark linked task done or check in linked routine habit,
  - history and statistics section with empty and loading states.
- Link calls existing task/habit use cases through the ViewModel; no direct DAO use.
- UI compiled and unit-tested. Visual review on a phone is manual and marked NOT RUN.

### 06E — Verification, build and audit
- Run the full JVM test suite and `:app:lintDebug`.
- Run `./build.sh` and record APK version, size and certificate.
- Update `docs/DEVELOPMENT_STATUS.md`.
- Create `auditreport/PHASE_06_IMPLEMENTATION_AUDIT.md` and update `auditreport/README.md`.
- Phone checks and manual device timer matrix marked NOT RUN until the owner reports results.

## Acceptance test list

1. Classic presets match the owner choices.
2. Pure timer math produces the same remaining time before and after a wall-clock jump.
3. Same-boot process death recovers running elapsed time from monotonic elapsed time.
4. Reboot recovery pauses at saved elapsed time with zero time added.
5. Pomodoro: 4 focus phases with 3 short breaks; completion after phase 4 focus.
6. Interval: 8 work phases with 7 rests; completion after phase 8 work.
7. Countdown and habit timer complete at zero; stopwatch completes only on user action.
8. Pause adds one interruption, stops alarm and stops elapsed growth until resume.
9. Skip from focus/break moves to the correct next phase or completes.
10. Cancel saves a cancelled session and stops notifications and alarms.
11. One active session only; a second start is rejected.
12. Completion prompt marks the linked task done or checks in the linked routine habit only after user confirmation.
13. Deleting a linked task or habit keeps the session with a null link.
14. Statistics count completed sessions only and show interruptions.
15. Migration from a populated v5 database keeps all old rows.

## Files likely to change

- New: `domain/focus/`, `domain/repository/FocusRepository.kt`, `domain/usecase/focus/`, `data/db/FocusEntities.kt`, `data/db/FocusDao.kt`, `data/repository/FocusRepository.kt`, `domain/focus/FocusTimerScheduler.kt`, `alarm/AndroidFocusTimerScheduler.kt`, `alarm/FocusTimerReceiver.kt`, `alarm/FocusNotifications.kt`, `core/time/ElapsedRealtimeProvider.kt`, `focus/ui/FocusScreen.kt`, `focus/ui/FocusViewModel.kt`, `app/schemas/.../6.json`.
- Changed: `AppDatabase.kt`, `Migrations.kt`, `AppContainer.kt`, `BootReceiver.kt`, `MainActivity.kt`, `AndroidManifest.xml` (new receiver only, no new permission), `StreaksScreen.kt` (Allies link), baseline and old migration tests, `docs/DEVELOPMENT_STATUS.md`.
- Tests: new domain, migration 5 to 6, repository, use case and scheduler/notification tests.

## Manual phone test steps (to run after 06D)

1. Open Focus. Check all five timer types and the classic presets.
2. Start a short countdown, lock the phone, wait, and check the active notification and completion sound/vibration.
3. Pause and resume a timer. Check the interruption count and that the timer does not tick while paused.
4. Force-stop the app during a running countdown, reopen it, and check the time stays correct.
5. Start a timer, reboot the phone, reopen the app, and check the paused recovery banner and zero added time.
6. Change the device clock forward and back during a running timer. Check active elapsed time does not jump.
7. Run a Pomodoro with 1-minute phases. Check focus and break phases advance and the round count updates.
8. Run an interval with short phases. Check work and rest phases advance and the round count updates.
9. Link a task and complete a session. Check the completion prompt and mark the task done.
10. Link a routine habit and complete a session. Check the prompt and check in the habit.
11. Skip, cancel and complete sessions. Check history and statistics.
12. Open Allies from the Streaks header and return with Back.
13. Check no new permission prompt appears.
