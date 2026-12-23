# Phase 05 — Internal Calendar and Time Blocking Plan

Status: planned on 2026-12-19. Plan only in this step. Implementation starts after owner answers the open question at the end.

Owner instruction: "phase 4 is done plan phase 5 and start".

Phase 04 changes are on branch `phase-04-tasks` and are still uncommitted. The branch and commit handling for Phase 05 is recorded after the owner answers.

## Scope from `prompts/phases/PHASE_05_CALENDAR.md`

- Internal calendar with month, week, day and agenda views.
- Event model and recurrence rules.
- Tasks, events, habit commitments and focus blocks shown as distinct types.
- Create, edit and delete events; time blocking.
- Timezone handling and all-day events.
- Optional Android Calendar provider integration with just-in-time permission or `ACTION_INSERT` fallback. Do not ask for calendar permission on launch.
- Tests for all-day and timed events, recurrence, timezone changes, overlap display and task/event links. Permission-denied fallback works.

## Proposed defaults (owner can change)

1. **Internal calendar first. No calendar permission in Phase 05.** The app never asks for `READ_CALENDAR` or `WRITE_CALENDAR`. "Add to system calendar" opens the phone calendar app with `ACTION_INSERT` and the event fields filled in. The user saves the event in that app. If there is no calendar app, the app shows a short message.
2. **New bottom tab "Calendar".** Bottom bar becomes: Streaks, Planner, Calendar, Review, Allies. Planner stays for tasks. Existing tabs, routes and saved state stay.
3. **Event types.** `EVENT` for a general event and `TIME_BLOCK` for planned work time. Each type has its own color and icon.
4. **Other items on the calendar (read-only):**
   - `TASK`: Planner tasks on their due day. Timed when `hour` is set, all-day when no time is set.
   - `HABIT`: enabled habit reminders at their reminder time and weekday rule.
   - `FOCUS`: reserved type for Phase 06 focus blocks. No rows in Phase 05.
   - Tasks and habits are not edited from the calendar. Tap shows a small details dialog only.
5. **Recurrence for events:** `NONE`, `DAILY`, `WEEKDAYS` (Monday to Friday), `EVERY_N_DAYS` (1 to 365), `MONTHLY` (day of month clamped to month end) with an optional end date. Occurrences are calculated on read and are not stored per day. Edit and delete apply to the whole series. Single-occurrence exceptions are deferred.
6. **All-day events** use inclusive start and end day keys and do not depend on timezone. **Timed events** store local date and time plus an IANA timezone ID. Display converts timed events to the device's current timezone. A timezone change moves a timed event; an all-day event keeps its date.
7. **Event reminders.** Timed events can have an optional reminder: 0, 5, 15, 30 or 60 minutes before start. The reminder uses the existing `habit_reminders_v1` notification channel. It is rescheduled on boot, time and timezone changes. All-day events have no reminder in Phase 05.
8. **Task link.** An event can link to one task with `taskId`. Deleting the task sets the link to `NULL` and keeps the event. Deleting an event does not change the task.
9. **Delete event** deletes the row after a confirm dialog. There is no event archive.
10. **Views:**
    - **Month:** month grid with markers for days that have items; tap a day to open Day view.
    - **Week:** 7 day headings with all items for the week, grouped by day.
    - **Day:** all-day items at the top, then timed items in time order with side-by-side columns for overlapping items.
    - **Agenda:** upcoming items from today, grouped by day.
    - A view switch in the top bar holds Month, Week, Day and Agenda. One Add button creates an event.
11. **Schema v5:** one new table `calendar_events` and one index on `taskId`. No change to old tables or old rows.
12. **No change** to alarm behavior, task behavior, habit behavior or existing notifications. No new permissions.
13. Two-way Android calendar provider sync and a provider mapping table are **not** in Phase 05.

## Schema v5 draft

`calendar_events`:

| Column | Type | Notes |
|---|---|---|
| `id` | INTEGER PK autoincrement | |
| `title` | TEXT NOT NULL | 1 to 120 characters |
| `notes` | TEXT NOT NULL | default `''` |
| `location` | TEXT NOT NULL | default `''` |
| `eventType` | TEXT NOT NULL | `EVENT` or `TIME_BLOCK` |
| `startDayKey` | TEXT NOT NULL | ISO `yyyy-MM-dd` in event timezone |
| `startHour`, `startMinute` | INTEGER NULL | NULL for all-day |
| `endDayKey` | TEXT NOT NULL | inclusive for all-day |
| `endHour`, `endMinute` | INTEGER NULL | NULL for all-day |
| `allDay` | INTEGER NOT NULL | 0 or 1 |
| `timezoneId` | TEXT NOT NULL | IANA zone at creation or last edit |
| `taskId` | INTEGER NULL | FK to `tasks.id`, `ON DELETE SET NULL` |
| `recurrenceKind` | TEXT NOT NULL | default `NONE` |
| `recurrenceIntervalDays` | INTEGER NOT NULL | default 1 |
| `recurrenceWeekdays` | TEXT NOT NULL | default `''`, same codec as reminders |
| `recurrenceUntilDayKey` | TEXT NULL | inclusive last allowed start day |
| `recurrenceSeriesId` | TEXT NULL | reserved for future exceptions |
| `reminderMinutesBefore` | INTEGER NULL | NULL = no reminder |
| `createdAtEpochMillis` | INTEGER NOT NULL | |
| `updatedAtEpochMillis` | INTEGER NOT NULL | |

`MIGRATION_4_5` runs `CREATE TABLE` and `CREATE INDEX` only. It does not touch old tables. `5.json` is exported.

## Slices

### 05A — Calendar domain and pure rules
- New `domain/calendar/` models: `CalendarEvent`, `CalendarEventType`, `CalendarRecurrenceKind`, `CalendarItemType`, `CalendarOccurrence`, `CalendarDay`, timezone-aware date/time helpers.
- Pure `CalendarRecurrenceCalculator`: next start day for each recurrence kind, end date, month-end clamp, weekday rule, leap day.
- Pure `CalendarOccurrenceExpander`: expands one event over a day range; handles all-day, timed, multi-day, recurrence and timezone conversion; returns occurrences in the display zone.
- Pure `CalendarOverlapLayout`: assigns columns to overlapping timed items in one day. All-day items are excluded.
- Pure `CalendarItemProjector`: merges event occurrences, Planner tasks and habit reminders into display items with distinct types.
- Tests for all-day, timed, multi-day, recurrence, DST gap and overlap, timezone change, month-end, leap day, overlap columns and task/habit projection.
- No Room change in 05A.

### 05B — Schema v5, migration and repository
- `CalendarEventEntity`, `CalendarDao`, `CalendarRepository` interface and Room implementation.
- `AppDatabase` version 5, `MIGRATION_4_5`, `5.json`.
- `CalendarEventMapping` entity to domain and back.
- Tests: populated v4 to v5 migration keeps all old rows and fields and opens the new table; repository CRUD, task link cascade to `NULL`, event survives task delete; baseline and old migration tests updated to version 5.

### 05C — Use cases and event reminders
- `CreateCalendarEventUseCase`, `UpdateCalendarEventUseCase`, `DeleteCalendarEventUseCase` with validation: title, positive duration for timed events, end not before start, valid recurrence, valid timezone, linked task must exist, reminder 0 to 60 minutes and timed only.
- `CalendarReminderScheduler` interface, `AndroidCalendarReminderScheduler`, `CalendarReminderReceiver`, and `BootReceiver` reschedule. Uses `habit_reminders_v1` channel. Schedules the next upcoming occurrence only.
- `AppContainer` wiring.
- Tests: use case validation and persistence, next occurrence reminder, cancel on delete, reschedule after timezone change, cancelled reminder for past/ended series.

### 05D — Calendar UI
- New `calendar/ui/CalendarScreen.kt` and `CalendarViewModel.kt`.
- New `Tab.CALENDAR` in `MainActivity` with icon.
- View switch: Month, Week, Day, Agenda. Weekday and month labels use the device locale.
- Event editor dialog: title, notes, location, type, all-day switch, start and end date/time, recurrence, recurrence end, reminder, linked task.
- Event details dialog with Edit, "Add to system calendar" (`ACTION_INSERT`) and Delete with confirm.
- Empty, loading and error states. Timezone label shown when the event timezone differs from the device zone.
- UI compiled and unit-tested. Visual review on a phone is manual and marked NOT RUN until the owner reports results.

### 05E — Verification and audit
- Run the full JVM test suite.
- Run `./build.sh` and record the APK version, size and certificate.
- Update `docs/DEVELOPMENT_STATUS.md`.
- Create `auditreport/PHASE_05_IMPLEMENTATION_AUDIT.md` and update `auditreport/README.md`.
- Phone calendar checks and Android calendar app insert are manual and marked NOT RUN until owner reports results.

## Acceptance test list

1. All-day event keeps its date after a timezone change.
2. Timed event moves to the converted time after a timezone change.
3. Timed event in a DST gap moves forward; DST overlap uses the earlier valid offset.
4. Multi-day all-day event appears on every day from start to end.
5. Daily, weekdays, every N days, monthly, month-end and leap-day recurrence produce the expected start days.
6. Recurrence end date stops the series.
7. Two and three overlapping timed items get separate side-by-side columns; non-overlapping items keep full width.
8. Task and habit items appear with their own type; a linked event shows the linked task.
9. Migration from a populated v4 database keeps all old rows.
10. Deleting a linked task keeps the event with `taskId = NULL`.
11. Validation rejects a blank title, an end before start, a bad recurrence and a blank location is allowed.
12. Event reminder schedules the next occurrence and cancels when the event is deleted.
13. `ACTION_INSERT` intent is built with the event fields and a missing calendar app is handled without a crash.

## Files likely to change

- New: `app/src/main/java/com/habitwork/app/domain/calendar/`, `domain/repository/CalendarRepository.kt`, `domain/usecase/calendar/`, `data/db/CalendarEntities.kt` or `Entities.kt` additions, `data/repository/CalendarRepository.kt`, `alarm/AndroidCalendarReminderScheduler.kt`, `alarm/CalendarReminderReceiver.kt`, `calendar/ui/CalendarScreen.kt`, `calendar/ui/CalendarViewModel.kt`, `app/schemas/.../5.json`.
- Changed: `AppDatabase.kt`, `Daos.kt`, `Migrations.kt`, `AppContainer.kt`, `BootReceiver.kt`, `MainActivity.kt`, `AndroidManifest.xml` (new receiver only, no new permission), existing baseline and migration tests, `docs/DEVELOPMENT_STATUS.md`.
- Tests: new calendar domain, migration 4 to 5, repository, use case and reminder tests.

## Manual phone test steps (to run after 05D)

1. Open the Calendar tab. Check Month, Week, Day and Agenda views switch without losing the date.
2. Add an all-day event. Check it shows on the selected day in all views.
3. Add a timed event with a reminder. Check the reminder notification and the event on the calendar.
4. Add two overlapping timed events. Check both are readable side by side.
5. Add a daily event and check it repeats on the next days. Edit it and check all days change.
6. Link an event to a task. Delete the task and check the event still exists without the link.
7. Change the device timezone and check a timed event moves and an all-day event keeps its date.
8. Tap "Add to system calendar". Check the phone calendar app opens with filled fields. Deny or have no calendar app and check the app shows a message and does not crash.
9. Open the app fresh and confirm no calendar permission prompt appears.
10. Open Planner, Streaks, Review and Allies and check nothing changed.

## Open question for the owner

Phase 04 is done but its changes are not committed. Commit Phase 04 on `phase-04-tasks` before starting Phase 05, or carry the uncommitted changes into the Phase 05 branch?
