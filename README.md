# HabitWork

A habit tracking Android app rebuilt from the original HabitForge APK. Built with modern Android development practices.

## Features

- **Streaks**: Track abstinence and routine habits with streak counters
- **Planner**: Daily task management with time-based scheduling
- **Review**: End-of-day review with mood tracking and customizable items
- **Allies**: Accountability contacts with daily check-in messages
- **Alarms**: Full-screen habit alarms with snooze and relapse options
- **WorkManager**: Daily background tasks for missed task cleanup and review initialization

## Architecture

- **Language**: Kotlin
- **UI**: Jetpack Compose with Material3
- **Database**: Room (SQLite)
- **Async**: Coroutines + Flow
- **DI**: Manual (ViewModel factories)
- **Background**: WorkManager
- **Alarms**: Exact alarms with BootReceiver for persistence

## Project Structure

```
habitwork/
├── app/
│   ├── src/main/
│   │   ├── java/com/habitwork/app/
│   │   │   ├── alarm/           # Alarm system (receiver, service, activity)
│   │   │   ├── contacts/ui/     # Allies/Contacts screen
│   │   │   ├── data/
│   │   │   │   ├── db/          # Room entities, DAOs, database
│   │   │   │   └── repository/  # Repository layer
│   │   │   ├── planner/ui/      # Daily task planner
│   │   │   ├── review/ui/       # Day review screen
│   │   │   ├── streaks/ui/      # Habit streaks screen
│   │   │   ├── work/            # WorkManager workers
│   │   │   ├── util/            # Utilities (date, habit calculations)
│   │   │   ├── HabitWorkApp.kt  # Application class
│   │   │   └── MainActivity.kt  # Main activity with navigation
│   │   └── res/                 # Resources (strings, colors, themes, drawables)
│   └── build.gradle.kts
├── build.gradle.kts
├── settings.gradle.kts
├── gradle.properties
├── Dockerfile
├── docker-compose.yml
├── .dockerignore
└── build.sh
```

## Building

Docker is the only supported build route. The image pins everything needed, so no
local JDK, Android SDK or Gradle install is required.

```bash
# Build the APK
./build.sh

# Or manually with docker-compose
docker compose build habitwork-builder
docker compose run --rm habitwork-builder
```

The debug APK will be at `app/build/outputs/apk/debug/app-debug.apk`. Gradle caches
live in the `habitwork-gradle` named volume, so rebuilds only redo what changed.

Toolchain inside the image: JDK 17, Android SDK platform 34, build-tools 34.0.0,
Gradle 8.7, matching `compileSdk = 34` in `app/build.gradle.kts`.

## Installation

```bash
adb install app/build/outputs/apk/debug/app-debug.apk
```

## Permissions Required

- `POST_NOTIFICATIONS` - For habit alarms and reminders
- `SCHEDULE_EXACT_ALARM` / `USE_EXACT_ALARM` - For precise habit alarms
- `USE_FULL_SCREEN_INTENT` - For full-screen alarm activity
- `RECEIVE_BOOT_COMPLETED` - To reschedule alarms after reboot
- `WAKE_LOCK` / `VIBRATE` - For alarm service
- `FOREGROUND_SERVICE` / `FOREGROUND_SERVICE_MEDIA_PLAYBACK` - For alarm ring service
- `READ_CONTACTS` - For picking allies from contacts
- `SEND_SMS` - For sending accountability messages
- `ACCESS_NETWORK_STATE` - For network checks

## Key Components

### Database Entities

- `HabitEntity` - Habits with kind (abstinence/routine), state, streak tracking
- `HabitRecurrenceEntity` - Recurring alarms for habits
- `TaskEntity` - Daily tasks with status (pending/done/skipped)
- `DayReviewEntity` - Daily review with mood
- `ReviewItemEntity` - Review checklist items
- `AccountabilityContactEntity` - Allies with phone, message, daily schedule

### Alarm System

- `AlarmReceiver` - BroadcastReceiver for alarm triggers
- `AlarmRingService` - Foreground service for sound/vibration
- `AlarmActivity` - Full-screen lock screen activity
- `BootReceiver` - Reschedules alarms on boot/time changes
- `AlarmManagerHelper` - Schedules/cancels exact alarms

### Screens

1. **Streaks** - Habit list with streak counters, relapse/restart actions
2. **Planner** - Daily tasks with time, notes, status toggles
3. **Review** - Mood slider, review items, completion tracking
4. **Allies** - Contact management with daily check-in scheduling

## Improvements Over Original

1. **Modern Architecture** - Clean separation with Repository pattern
2. **Material3 Design** - Updated theming and components
3. **Better State Management** - Flow-based reactive UI
4. **WorkManager Integration** - Reliable daily background tasks
5. **Improved Alarm System** - Proper exact alarms with boot persistence
6. **Compose Navigation** - Type-safe navigation with bottom tabs
7. **Docker Build** - Reproducible builds in containers

## License

Personal project - rebuilt from original HabitForge APK.