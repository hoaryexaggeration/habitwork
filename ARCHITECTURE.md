# HabitWork — App Summary and Architecture

## What the app does

HabitWork is a local-first Android habit tracker. It has four tabs:

- **Streaks**: track abstinence habits (stop a bad habit) and routine habits (build a good one). Each habit has a counter, a longest streak, a relapse count, and an optional daily alarm time.
- **Planner**: a simple day planner. Add tasks for a date, with optional time and notes. Mark tasks as pending, done, or skipped.
- **Review**: a daily end-of-day review. Pick a mood, check off default and custom review items. Undone items from yesterday are marked as missed.
- **Allies**: save accountability contacts with an optional daily check-in time and a message template. (The app stores the contacts only; it does not send SMS.)

Habits can ring a full-screen alarm with sound and vibration. Alarms support snooze. Alarms are rescheduled after reboot, time change, or time zone change. All data stays on the device in a local database.

## Tech stack

- Language: Kotlin, Java 17 target
- UI: Jetpack Compose, Material 3, Navigation Compose (single activity)
- State: ViewModel + Kotlin `StateFlow` / `Flow`
- Data: Room (SQLite) with KAPT, repositories over DAOs
- Background: WorkManager (daily worker), `AlarmManager` + broadcast receivers, foreground service
- Android: `minSdk 26`, `targetSdk 34`, version `1.0.1` (`versionCode 2`)

## Architecture, top to bottom

The app uses a one-way layered design: **UI → ViewModel → Repository → DAO → Room database**. UI never touches the database directly. There is no backend server or network layer.

### 1. Frontend (Compose UI)

- `MainActivity.kt` sets the theme (`HabitWorkTheme`) and hosts a bottom `NavigationBar` with four routes: streaks, planner, review, contacts (`Allies`).
- Each feature lives in its own package:
  - `streaks/ui/StreaksScreen.kt`
  - `planner/ui/PlannerScreen.kt`
  - `review/ui/ReviewScreen.kt`
  - `contacts/ui/ContactsScreen.kt`
  - `alarm/ui/AlarmActivity.kt` — full-screen alarm screen, separate from the main tabs
- Shared UI: `ui/TimePickerDialog.kt` (24-hour time picker), `ui/theme/Theme.kt`, `ui/theme/Color.kt`.
- Screens collect `StateFlow` state and call ViewModel functions. They read colors from the theme.

### 2. ViewModel (state and actions)

One ViewModel per screen. Each builds its own state with `viewModelScope`:

- `StreaksViewModel`: loads habits as a flow, computes current/longest streak via `HabitUtils`. Actions: add, delete, relapse, restart, update. Schedules or cancels alarms after each action.
- `PlannerViewModel`: observes tasks for the selected day. Actions: select day, add, update, delete task.
- `ReviewViewModel`: loads the day review and review items. Actions: set mood, toggle/add/delete item, finish review.
- `ContactsViewModel`: loads contacts. Actions: add, update, delete, toggle daily.
- `AlarmViewModel` (in `AlarmActivity`): loads the habit, handles dismiss, snooze, and relapse.

Most ViewModels get dependencies from `HabitWorkApp.getDatabase()` through a factory.

### 3. Data layer (repositories)

Thin wrappers in `data/repository/` over the Room DAOs. They expose `Flow` for UI observation and `suspend` functions for writes.

- `HabitRepository`
- `TaskRepository`
- `ReviewRepository` (also creates default review items for a day)
- `ContactRepository`

### 4. Database (Room / SQLite)

- `AppDatabase.kt`: one singleton (`getInstance()`), versioned Room database with type converters. No destructive migration fallback.
- `Entities.kt`: tables
  - `habits`: name, kind (`ABSTINENCE` or `ROUTINE`), state (`ACTIVE` or `RELAPSED`), streak start, current and longest streak, relapse count, optional alarm time, created time.
  - `habit_recurrences`: trigger time and optional day of week for a habit.
  - `tasks`: title, notes, `dayKey` (date string), optional time, status (`PENDING`, `DONE`, `SKIPPED`).
  - `day_reviews`: one row per `dayKey` with mood and completion time.
  - `review_items`: per-day checklist items with status (`PENDING`, `DONE`, `MISSED`) and order.
  - `accountability_contacts`: name, phone, message, daily flag and time.
- `Daos.kt`: `HabitDao`, `TaskDao`, `ReviewDao`, `ContactDao`.
- `Converters.kt`: converts `LocalDateTime` and enums for Room, using the system time zone.

### 5. Background work and alarms

- `HabitWorkApp.kt` (Application): creates the database lazily and schedules `DailyWorker` every 24 hours through WorkManager.
- `work/DailyWorker.kt`: marks yesterday's pending tasks as `SKIPPED`, marks yesterday's pending review items as `MISSED`, and creates today's default review items if missing.
- `alarm/AlarmManagerHelper` (in `AlarmManager.kt`): schedules one alarm per habit, schedules and cancels snoozes, and uses exact alarms when allowed (inexact fallback otherwise).
- `alarm/AlarmReceiver.kt`: receives alarm and snooze broadcasts. Starts `AlarmActivity` and `AlarmRingService`.
- `alarm/AlarmRingService.kt`: foreground service that plays the alarm sound and vibration.
- `alarm/BootReceiver.kt`: reschedules all habit alarms after boot, time change, or time zone change.
- `alarm/ui/AlarmActivity.kt`: full-screen alarm screen that shows over the lock screen.

### 6. Utilities

- `util/DateUtils.kt`: day keys (`yyyy-MM-dd`), 24-hour time format, date math, streak days (system time zone).
- `util/HabitUtils.kt`: streak calculation, relapse and restart logic, next alarm time.

## Permissions

Manifest requests only alarm and notification related permissions: notifications, exact alarm, full-screen intent, boot completed, wake lock, vibrate, and foreground service (media playback). No contacts, SMS, or network permission. The app has no internet access.

## Build and run

- `./build.sh` builds the debug APK with Docker (`habitwork-builder` image).
- APK output: `app/build/outputs/apk/debug/app-debug.apk`.
- The app was built, not installed or run in this environment.
