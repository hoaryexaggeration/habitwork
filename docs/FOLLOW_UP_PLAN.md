# HabitWork Follow-Up Plan (deferred items)

Branch: `follow_up`. APKs build as phase 0 (`v0`, `v0.01`, ...).

Deferred items split into slices. Each slice ends with a build.

| Slice | Item | Origin |
|---|---|---|
| F0 | Daily worker catch-up for missed days | Phase 04 (P00-D01) |
| F1 | Legacy recurrence cleanup | Phase 00/03 (P00-D02) |
| F2 | Focus notification tap opens Focus tab | Phase 06 |
| F3 | Custom saved focus presets | Phase 06 |
| F4 | Focus blocks on calendar | Phase 06 |
| F5 | Exact-alarm fallback (doc + UI note) | Phase 06 (doc only) |
| F6 | Task links to habits | Phase 04/06 |
| F7 | Task links to focus sessions | Phase 04/06 |
| F8 | Journal encryption | Phase 07 |
| F9 | Journal export | Phase 07 |
| F10 | Journal backup and restore | Phase 10 (DONE) |
| F11 | Password reset | Phase 08/09 |
| F12 | Push nudges | New capability |

Rules: no destructive migrations. Keep legacy rows. No new permission for nudges unless push is added.

## F0 — Daily worker catch-up (DONE)
Implemented in `DailyWorker.kt` and `DailyCatchUp.kt`. Persisted last-processed day key in SharedPreferences `daily_worker_state`. On each run, walks every day from the day after that key through yesterday (capped at 30 days), marks pending review items as MISSED, initializes today's review items if missing, and saves the new key. Unit tests in `DailyCatchUpTest` (4 tests). APK: dist/phase-00/habitwork-v0.apk.

## F2 — Focus notification tap opens Focus tab (DONE)
`FocusNotifications` already attached `EXTRA_OPEN_FOCUS`. `MainActivity` now reads the extra in onCreate/onNewIntent and sets `pendingOpenFocus`; `HabitWorkNavHost` observes it and navigates to the Focus tab. APK: dist/phase-00/habitwork-v0.01.apk.

## F6 — Task links to habits (PARTIAL: data layer DONE)
Added `linkedHabitId: Long?` to `TaskEntity`, bumped Room schema to v9, added `MIGRATION_8_9`, exported `9.json`, updated migration/baseline tests. UI picker and display deferred. APK: dist/phase-00/habitwork-v0.02.apk.
## Remaining slices (not yet implemented)

- F1 Legacy recurrence cleanup: DONE. Removed `habit_recurrences` table/entity/DAO/TriggerType and legacy `alarmHour`/`alarmMinute` columns (Room v9 -> v10, MIGRATION_9_10). Alarm authority is `habit_reminders`. Legacy alarm cancel path in AlarmReceiver kept for stale alarms. Removed dead AndroidHabitAlarmScheduler/HabitAlarmScheduler and alarm helpers in HabitUtils/AlarmManagerHelper. Backup codec/backend updated (habit_recurrences now optional for backward compat). APK: dist/phase-00/habitwork-v0.03.apk.
- F3 Custom saved focus presets: DONE. Added `focus_presets` table (Room v10 -> v11, MIGRATION_10_11), `FocusPresetRepository`, save/delete use cases, ViewModel integration and UI (save dialog, saved presets in preset row with delete). APK: dist/phase-00/habitwork-v0.04.apk.
- F4 Focus blocks on calendar: DONE. Focus sessions are projected as FOCUS items in calendar views via CalendarFocusInput and CalendarItemProjector.itemsFromFocusSessions; CalendarViewModel observes focusRepository. APK: dist/phase-00/habitwork-v0.05.apk.
- F5 Exact-alarm fallback: DONE. Code path verified (AndroidFocusTimerScheduler uses setExactAndAllowWhileIdle with setAndAllowWhileIdle fallback); RemindersDialog and FocusScreen show exact-alarm status with a settings link. Device check NOT RUN. APK: dist/phase-00/habitwork-v0.06.apk.
- F7 Task links to focus sessions: DONE. Added `linkedFocusSessionId` column on `tasks` (Room v11 -> v12, MIGRATION_11_12), exported `12.json`, updated migration/baseline tests. Completing a focus session linked to a task now records `linkedFocusSessionId` on that task; Planner shows the linked focus session id. APK: dist/phase-00/habitwork-v0.07.apk.
- F8 Journal encryption: needs a crypto library decision and key storage. Deferred.
- F9 Journal export: file export + share. Deferred.
- F10 Journal backup and restore: DONE in Phase 10. Backup snapshots now include journal entries, focus presets, tombstones and all existing synced tables; opt-in consent includes journal text and habit names. Local backup file export/import also works without an account. Room v13 with MIGRATION_12_13; backend additive sync migration. APK: dist/phase-10/habitwork-v10.04.apk. Phone restore check NOT RUN.
- F11 Password reset: backend token endpoint + email service + UI. Deferred.
- F12 Push nudges: needs FCM and a push service. Deferred.
