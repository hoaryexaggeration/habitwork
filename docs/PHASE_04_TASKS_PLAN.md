# Phase 04 — Advanced Task Management and Alarm Stabilization Plan

Status: in progress on `phase-04-tasks`. Phase 3 was committed as `0e4b984` and pushed to `origin/phase-03-alarms`.

## First slice

### 04A — Alarm service concurrency and lifecycle review

The owner supplied the Phase 03A review as the first slice of Phase 04. It covers overlapping urgent reminders and alarm activity lifecycle.

Implementation:
- `AlarmSessionQueue` is a pure policy object for urgent alarm sessions.
- `AlarmRingService` keeps all active urgent sessions, one notification per reminder and one audible session at a time.
- The newest urgent reminder becomes the audible session. Earlier sessions stay queued with their own notifications.
- Dismiss, snooze, check-in and relapse stop only the session for that reminder.
- Stopping the active session promotes the newest remaining queued session.
- `AlarmActivity` no longer stops the shared service in `onDestroy()`. Closing or recreating the activity does not stop any alarm. A missing reminder stops only that reminder.
- Queued notifications are re-posted without a full-screen intent and with `setOnlyAlertOnce(true)`.

Documented concurrency policy:
- One urgent reminder plays sound and vibration at a time.
- A newly delivered urgent reminder takes audio focus from the previous urgent reminder.
- The previous urgent reminder remains active in the queue and keeps its notification.
- When the audible reminder is dismissed, snoozed, checked in or relapsed, the newest remaining queued reminder starts playing.
- Dismissing or snoozing a queued reminder removes only that reminder. The audible reminder is not changed.
- No schema change. Quiet hours, snooze options, scheduling and informational reminders are unchanged.

Known Android platform limits:
- The system can still kill the process or foreground service. On service destroy, all sessions and notifications are cleared. Pending alarms are not changed.
- Device-level Do Not Disturb and full-screen intent restrictions still apply.

## Phase 04 slices after 04A

### 04B — Task schema v4 and domain models

Add schema v4 and `MIGRATION_3_4` without changing old rows:
- New `task_lists` table for projects/lists. A task with `listId = NULL` is in the built-in Inbox.
- New `task_subtasks` table with parent task index and cascade delete.
- New `task_events` table for completion, skip, defer, reopen and archive history.
- Add task columns: `listId`, `priority`, `startDayKey`, `startHour`, `startMinute`, `tags`, `archived`, `completedAtEpochMillis`, `skippedAtEpochMillis`, recurrence fields and optional task reminder time.

Chosen defaults:
- Priority values: `NONE`, `LOW`, `MEDIUM`, `HIGH`. Legacy tasks get `NONE`.
- Overdue is derived: a `PENDING` task with `dayKey` before today is overdue. It stays `PENDING`. The daily worker stops auto-skipping past tasks.
- Recurrence values: `NONE`, `DAILY`, `WEEKDAYS`, `EVERY_N_DAYS`, `MONTHLY`. Recurrence uses the task's local day key and the device timezone at the time of generation.
- On completion or skip of a recurring task, the next occurrence is created once. Defer moves the current occurrence and does not create the next one.
- A parent task can be completed with open subtasks. Subtasks keep their state.
- Deleting a list moves its tasks to Inbox. Deleting a task deletes its subtasks. Archive keeps the task and hides it from normal lists.
- Legacy `tasks` rows stay visible with their existing IDs and `PENDING`, `DONE` and `SKIPPED` statuses.
- Reminder time is optional and uses a normal habit reminder notification.
- Task-habit links are deferred. Task-focus links are deferred to Phase 06.

### 04C — Task use cases, history and recurrence

- Repository and use cases for lists, tasks, subtasks and history.
- State transitions: pending, done, skipped, reopen, defer and archive.
- Recurrence next-date calculation and single-generation guard.
- Task reminder scheduling and cancellation.
- Unit tests for recurrence (including leap day, month end, weekdays and timezone), state transitions, subtasks, archive/delete and migration.

### 04D — Planner UI

- Default view shows all non-archived tasks, grouped as Overdue, Today, Tomorrow, Later and Earlier.
- One Filter menu holds All, Today, Tomorrow, Yesterday, Overdue, Archived and the list filter (`All lists`, `Inbox`, custom lists). Archived tasks show only in Archived. This replaces the earlier chip rows and day selector after owner phone review (v4.02).
- Add list filter and Inbox, list create/edit/delete, priority, start/due time, tags and notes.
- Add task editor with subtasks and recurrence.
- Show overdue marker, history, archive action and restore.
- Keep existing legacy task cards and actions working.

### 04E — Verification and audit

- Run full JVM unit tests.
- Build the Phase 04 APK with `./build.sh`.
- Update `docs/DEVELOPMENT_STATUS.md`.
- Create `auditreport/PHASE_04_IMPLEMENTATION_AUDIT.md` and update `auditreport/README.md`.
- Phone alarm concurrency matrix and UI visual review are manual and will be marked NOT RUN until the owner reports results.

### 04F — UI fixes from phone screenshot review (v4.03)

Owner sent 7 screenshots of v4.02. Phase 05 is paused and its uncommitted work is stashed. This slice is on `phase-04-tasks` and does not mix Phase 05 code.

Planned fixes:
1. **Streaks action row fits all labels.** Replace the horizontally scrolling row of action links with equal-width icon-over-label buttons. `History`, `Schedule`, `Reminders` and `Stats` stay visible without a hidden scroll. Abstinence cards keep two links in the same style.
2. **New habit no longer covers card actions.** Move `New habit` from the wide floating button to a button in the Streaks header row. Remove the floating button. Reduce list bottom padding to 24 dp.
3. **Task card details are consistent.** Remove the red `Overdue` text from the title row. Put the overdue marker with the date in the details row: `Overdue · Yesterday` in error color when the task is pending and overdue. Show the reminder line only for pending tasks, because skip and complete cancel the reminder.
4. **Streaks statistics grammar.** Use `1 day` for one day and `N days` for other values in current streak, longest streak, next milestone and milestone lines.
5. **Reminder box summary is compact.** Show `1 reminder · HH:mm` or `N reminders · HH:mm, HH:mm` for enabled reminders, add `· M off` when some are disabled, and `All off · HH:mm` when all are disabled. Reminder detail stays in the Reminders dialog.
6. **Clearer Filter label.** Use `All tasks` instead of `All` for the scope part of the Filter label, for example `Filter: All tasks · Inbox`. The menu item stays `All`.

Not changed:
- No schema, migration, permission or notification change.
- Task, habit, alarm and reminder behavior stay the same.

Verification:
- Run the full JVM test suite.
- Run `./build.sh` to produce `dist/phase-04/habitwork-v4.03.apk`.
- Update `docs/DEVELOPMENT_STATUS.md` and the Phase 04 audit.
- Owner phone review of the new APK is manual and marked NOT RUN until reported.
