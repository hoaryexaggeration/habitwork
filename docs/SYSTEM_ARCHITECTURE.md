# HabitWork System Architecture

## Current architecture
The source uses a single Android `:app` module and a one-way UI → ViewModel → Repository → DAO → Room path. The database singleton is exposed by `HabitWorkApp`; screen ViewModels construct repositories through factories. There is no domain module, remote data source, authentication or synchronization layer.

## Target logical architecture
Keep one Gradle module initially. Organize by feature and layer; extract Gradle modules only when build times, ownership or dependency boundaries justify it.

```text
Compose UI
  ↓ immutable state / user intents
ViewModels
  ↓
Domain use cases + domain models + domain events
  ↓
Repository interfaces
  ↓
Data implementations
  ├─ Room local data source (source of truth for offline personal data)
  ├─ Remote API data source (optional social/cloud features)
  └─ Sync/outbox data source

Android platform adapters
  ├─ AlarmManager / notifications / foreground services
  ├─ WorkManager
  ├─ CalendarContract / system intents
  ├─ contact picker / share intents
  └─ audio / vibration / boot/time receivers
```

## Suggested package organization (incremental)
```text
com.habitwork.app/
  app/                 # application setup, navigation, DI composition
  core/
    common/            # clock, result, dispatchers, IDs, date/time types
    database/          # Room database, migrations, converters
    designsystem/      # theme and reusable Compose components
    domain/            # shared domain contracts and event primitives
    notifications/     # notification channels and notification facade
    scheduling/        # reminder scheduling contracts
    sync/              # outbox, sync coordinator, conflict policies
  feature/
    home/ habits/ tasks/ calendar/ focus/ review/ journal/
    achievements/ analytics/ social/ contacts/ settings/
  platform/
    alarm/ audio/ calendar/ contacts/ boot/
  data/
    local/ remote/ repository/ mapper/
```

This is a logical target, not a mandate to move every current file at once. Keep current packages working while introducing boundaries through small refactors.

## Dependency rules
- UI depends on ViewModels and presentation models.
- ViewModels depend on use cases, not DAOs.
- Use cases depend on domain repository interfaces.
- Data repositories implement interfaces and coordinate Room/remote sources.
- Platform adapters are called through explicit interfaces/use cases.
- Features do not directly access other feature DAOs.
- Cross-feature effects are explicit domain events or orchestrating use cases.

## Dependency injection
Current code uses manual factories. Introduce a single composition root and typed dependency providers first. Evaluate Hilt/Koin only as a separate decision with migration cost, testing benefit and APK-size impact. Do not add a DI framework incidentally during a feature task.

## Backend boundary
A future NestJS + PostgreSQL backend is a reasonable option, but it is not part of the current archive. Keep the Android client behind repository/API interfaces. Server owns user identity, friend relationships, shared challenges, social feed permissions and authoritative shared streak evaluation. Redis/queue infrastructure is optional and should be introduced only when workload requires it.

## Offline behavior
- Room is authoritative for local personal records.
- Remote-backed records are cached locally with server version/updated timestamp.
- User actions that require sync are stored in a durable outbox in the same transaction as the local change.
- A sync worker retries with backoff and idempotency keys.
- UI must distinguish local saved, pending sync, synced and sync error states when relevant.

## Observability
Use structured, privacy-safe logs for scheduling/sync failures. Never log journal text, phone numbers, access tokens or sensitive habit names. Add crash reporting only after a privacy/consent review and explicit approval.
