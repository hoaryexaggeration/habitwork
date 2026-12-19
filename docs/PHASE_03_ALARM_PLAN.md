# Phase 03 — Alarm and Reminder Engine Plan

Status: implemented on `phase-03-alarms` after owner answers and approval. See `docs/DEVELOPMENT_STATUS.md` for slice details, test results and the final APK. Owner decisions: independent reminder recurrence; multiple reminders with urgent and informational types; quiet hours silence informational reminders while urgent alarms still ring unless the separate switch is on; keep both exact-alarm permissions; routine alarm actions Check in, Snooze and Dismiss; snooze default 10 with 5/15/30/60 choices; full custom sound and vibration presets; build after each slice and continue through all slices; final UI polish pass.

Branch: `phase-03-alarms`.

## Current state (from source review)

- `habits` has one daily alarm time via `alarmHour` and `alarmMinute`.
- `habit_recurrences` table exists but no code inserts or reads it.
- `AlarmManagerHelper` uses request code `habitId` for the main alarm and `habitId + 10000` for snooze. Both use `PendingIntent.getBroadcast` to `AlarmReceiver`.
- `AlarmManagerHelper` uses `setExactAndAllowWhileIdle` when exact-alarm access is allowed, otherwise `setAndAllowWhileIdle`.
- `AlarmReceiver` reschedules the next daily alarm before starting `AlarmRingService`. Ignored alarms still repeat.
- `AlarmRingService` creates channel `habit_alarms` once, starts foreground with a full-screen notification and vibrates. Audio comes only from the channel, so a custom sound per habit is not possible now.
- `BootReceiver` reschedules all habits on boot, time change and timezone change. It does not cancel old alarms first.
- `AlarmActivity` shows Relapse for abstinence habits, Snooze (5/15/30/60 minutes) and Dismiss. Relapse calls `HabitUtils` directly and skips the history row added in Phase 02.
- The habit UI has one optional reminder time per habit. There are no weekday, multiple-reminder, sound, vibration or quiet-hour settings.
- Phase 02 routine schedules (daily, weekdays, every N days) are not used by the alarm code.

## Design decisions needed before coding

1. **Reminder recurrence.** Proposal: each reminder has its own daily or selected-weekday rule. It does not change the habit completion schedule. New habits get one daily urgent reminder when a time is set, as today.
2. **Urgent alarms vs reminders.** Proposal: each reminder has a type. `URGENT` keeps the current ringing alarm screen with Snooze, Dismiss and full-screen intent. `INFORMATIONAL` shows a normal notification with no alarm sound or full-screen screen. New reminder defaults to `URGENT`.
3. **Multiple reminders.** Proposal: allow several reminders per habit. Snooze stays unique per reminder. The habit card shows all reminder times.
4. **Quiet hours.** Proposal: global quiet hours default off. During quiet hours, informational reminders use a silent notification. Urgent alarms still ring unless the user turns on "silence urgent alarms in quiet hours". Android Do Not Disturb rules still apply and are explained in UI.
5. **Custom sound and vibration.** Proposal: user picks a system tone or audio URI. Persist URI permission where supported. If the URI is gone, fall back to the default alarm sound and show a notice. Vibration uses named presets: Off, Short, Long, Strong. The ring service plays the chosen sound and vibration directly with alarm audio usage, so per-reminder sound works. Notification channels stay stable.
6. **Snooze duration.** Proposal: keep 5, 15, 30 and 60 minute choices. Add one per-reminder default snooze length used by the alarm screen.
7. **Exact alarms.** Proposal: keep `SCHEDULE_EXACT_ALARM`; review whether `USE_EXACT_ALARM` is allowed for this app category before keeping it. When exact access is denied, use inexact fallback and show a clear status with a settings action. Reschedule when the permission changes.
8. **Legacy columns.** Proposal: keep `alarmHour` and `alarmMinute` unchanged and stop using them after migration to the new reminder table. Migration copies each existing habit with a full alarm time into one daily urgent reminder.

## Proposed data model (schema v3)

Migration must be non-destructive, keep all old tables and columns, export `3.json`, and include populated v2 to v3 migration tests.

### `habit_reminders`

| Column | Type | Notes |
| --- | --- | --- |
| `id` | INTEGER | Primary key, auto-generated. Stable alarm identity. |
| `habitId` | INTEGER | Not null. Foreign key to `habits.id`, delete cascade. Indexed. |
| `hour` | INTEGER | Not null. 0 to 23. |
| `minute` | INTEGER | Not null. 0 to 59. |
| `weekdays` | TEXT | Not null. Sorted ISO day numbers `1` to `7`. Empty means every day. |
| `type` | TEXT | Not null. `URGENT` or `INFORMATIONAL`. |
| `enabled` | INTEGER | Not null. Default true. |
| `snoozeMinutes` | INTEGER | Not null. Default 10. Must be in 1 to 240. |
| `soundUri` | TEXT | Nullable. Null means default alarm sound. |
| `vibration` | TEXT | Not null. `SHORT`, `LONG`, `STRONG` or `OFF`. |
| `createdAtEpochMillis` | INTEGER | Not null. |

Migration 2 to 3 adds one daily `URGENT` reminder for each habit where `alarmHour` and `alarmMinute` are not null. Other habits get no reminder row. No other table changes.

### Snooze and reminder state

Proposal: table `reminder_state` keyed by `reminderId` with `snoozeUntilEpochMillis` and `lastTriggeredAtEpochMillis`. A row is cleared on dismiss or when the snooze passes. This survives process death and reboot. No row is needed for reminders without active snooze.

## Central scheduler

Replace direct `AlarmManagerHelper` use with a central scheduler behind a small interface so tests can use a fake:

- `schedule(reminder, habitName)`: cancel the same PendingIntent first, then set one next occurrence. Idempotent.
- `cancel(reminderId)`: cancel main and snooze PendingIntents. Idempotent.
- `snooze(reminder, habitName, minutes)`: cancel old snooze, set one new snooze PendingIntent, save state.
- `dismiss(reminder)`: cancel snooze, clear state, schedule next main occurrence.
- `rescheduleAll()`: read all enabled reminders, cancel each, then schedule one next occurrence. Used after boot, time set, timezone change and exact-alarm permission change.
- `cancelOrphan(alarmId)`: clean rows for removed or disabled reminders.

PendingIntent identity:

- Action constants for main and snooze.
- Data URI `habitwork://reminder/{reminderId}/main` or `/snooze`. Unique per reminder and type.
- Request code derived from reminder ID. No habit ID collision.
- `AlarmReceiver` carries `reminder_id`. If the row is missing or disabled, cancel and stop. It must not reschedule from a stale intent.

Next occurrence calculation:

- Pure function on `LocalDateTime`, reminder weekdays and timezone. Uses device timezone at scheduling time.
- Empty weekdays means daily.
- Returns the next local date and time strictly after now.
- Handles leap day, month ends, daylight-saving gaps and overlaps, and timezone changes.
- Unit tests cover daily, weekdays, same-day passed time, leap day, DST spring gap, DST autumn overlap and timezone switch.

## Notification and alarm behavior

- Keep existing channel `habit_alarms` untouched to preserve user settings.
- Add a new urgent channel `habit_alarms_v2` (high importance, silent channel because the ring service plays sound and vibration directly). Add informational channel `habit_reminders_v1` (default importance, no full-screen intent).
- Check `NotificationManager.canUseFullScreenIntent()` on Android 14+. If allowed for an urgent alarm, attach the full-screen intent. If not, show a high-priority notification that opens `AlarmActivity` on tap. Do not call `startActivity` from a receiver.
- Start `AlarmRingService` as a foreground service with a valid foreground-service type and a notification within the platform time limit.
- Ring service loads reminder settings, plays the sound via `MediaPlayer`/`Ringtone` with `USAGE_ALARM`, starts the selected vibration pattern, and stops both on dismiss, snooze, relapse or service destroy. Handle missing sound URI with a default fallback.
- Snooze must not cancel the next main occurrence. Dismiss clears snooze and keeps the next main occurrence. Relapse uses `RelapseHabitUseCase` so Phase 02 history stays correct, then cancels both.
- `AlarmActivity` loads the reminder and habit. For routine habits, add a Check in action that uses `CompleteHabitDayUseCase` where the reminder date is scheduled. Keep Relapse only for abstinence.
- `BootReceiver` handles `BOOT_COMPLETED`, `TIME_SET`, `TIMEZONE_CHANGED`, and exact-alarm permission state change. It calls `rescheduleAll()` once.

## UI changes (no navigation changes)

- Habit card: show reminder summary (times, weekdays or Every day, urgent or reminder). Add a Reminders button for routine and abstinence habits.
- Reminders dialog: list reminders with enable toggle, edit and delete; add reminder with time picker, weekday chips, type chips, snooze length, sound picker, vibration choice.
- Settings area inside the reminders dialog: quiet hours on/off and range, plus exact-alarm permission status and a settings action when denied.
- Notification permission explanation stays just-in-time before saving a reminder.
- Add/Edit habit dialog: keep the optional first reminder time and create a default daily urgent reminder for it.

## Proposed slices

Implement only after owner approval. Run unit tests after each slice and report before the next slice.

- **03A — Reminder domain and schema v3.** Pure reminder models, next-occurrence calculator, weekday codec reuse, validation. Room entities, DAO, repository, `Migration(2, 3)`, `3.json`, container wiring. Tests: next occurrence (daily, weekdays, DST, leap day, timezone), reminder repository CRUD and cascade, populated v2 to v3 migration with legacy alarm copy and old data preserved. No UI change.
- **03B — Central scheduler and alarm delivery core.** Scheduler interface and Android implementation with stable identity, cancel/replace/snooze/dismiss/rescheduleAll, alarm receiver/service/activity refactor, channels, full-screen intent check, exact alarm fallback, relapse via use case. Tests: fake scheduler and pure scheduling rules; Robolectric tests for receiver missing/disabled reminder and PendingIntent identity where feasible. Manual alarm checks start here.
- **03C — Recurrence, multiple reminders and habit UI.** Reminder use cases, Reminders dialog, habit card summary, add/edit dialog integration, weekday and type support, legacy field compatibility. Tests: use cases for add/update/delete/toggle, validation, migration compatibility; compile/unit test UI. Manual: multiple reminders, weekday selection, enable/disable.
- **03D — Sound, vibration, snooze and quiet hours.** Sound picker with persisted URI permission and fallback, vibration presets, per-reminder snooze length, quiet-hours settings and DND messaging, ring service audio and vibration implementation. Tests: pure quiet-hours decision table, vibration/pattern mapping, missing URI fallback; manual sound and vibration matrix.
- **03E — Recovery and full verification.** Boot/time/timezone/exact-alarm permission recovery, orphan cleanup, idempotency tests, full unit suite, populated migration test, phase 03 APK (`./build.sh` on `phase-03-alarms` gives `dist/phase-03/habitwork-v3.apk`), manual alarm matrix report, docs update.

## Test plan

Automated JVM tests:

- Reminder rule and next-occurrence tests, including DST and timezone cases.
- Migration 2 to 3 on a populated v2 database with legacy alarms; assert every old row, new reminder rows and reopen behavior.
- Repository CRUD, unique constraints, cascade delete and snooze state.
- Use cases: add/update/delete/toggle reminder; validation; snooze/dismiss actions; relapse history integration; reschedule source data.
- Scheduler contract tests with a fake scheduler: one main and one snooze alarm per reminder, cancel then set, no orphans, idempotent boot reschedule.
- Quiet hours and notification decision tests.

Manual device matrix (to run on the phone and record per row):

1. Create habit with alarm; reminder uses the new database ID.
2. Create two habits at the same time; both ring separately.
3. Edit time; old time does not ring and new time rings.
4. Delete, relapse and restart; pending alarms are cancelled or kept as specified.
5. Weekday reminder rings only on selected days.
6. Multiple reminders for one habit ring at each time.
7. Snooze rings once at the chosen time and the next main alarm still rings.
8. Dismiss and check-in actions update Phase 02 history.
9. Custom sound and vibration presets work; deleted sound falls back to default.
10. Quiet hours behavior matches the chosen rule.
11. Reboot, time change, timezone change and exact-alarm permission change leave no duplicates or orphans.
12. Notification permission denied and full-screen intent denied fallback paths work.
13. Android 8, 12, 13 and 14+ behavior as devices are available.

## Risks and limits

- Android channel sound and importance cannot change after creation. Versioned channel IDs avoid this limit; the old channel can remain on the device but is unused.
- Full-screen intent access on Android 14+ can be denied by the system or user. Tap-to-open notification is the fallback.
- Exact alarm permission may be denied. Inexact fallback can be late, and UI must say so.
- Do not use WorkManager as an exact alarm clock.
- Original app used `USE_EXACT_ALARM`; check Play policy and device behavior before keeping it.
- Physical device tests are required for the acceptance gate. They cannot be replaced by JVM tests.

## Approval checklist

Please confirm before implementation starts:

- Reminder recurrence independent from habit schedule.
- Urgent and informational reminder types.
- Multiple reminders per habit.
- Quiet hours rule for informational and urgent reminders.
- Sound and vibration approach.
- Legacy columns kept unchanged with one-time migration to reminders.
- Exact-alarm manifest policy (`USE_EXACT_ALARM` keep or remove).
- Slice order 03A to 03E and stop for review after each slice.
