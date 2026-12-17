# Phase 02 Habit History Design (schema v2)

This document describes the Phase 02 data design for habit schedules, completion history, relapse history, streak freezes and streak snapshot cache. It is part of slice 02A. Slice 02B adds these tables to Room as version 2.

## Rules

- Existing version 1 tables and columns stay unchanged.
- Legacy streak columns (`streakStartEpochMillis`, `currentStreakMillis`, `longestStreakMillis`, `relapseCount`) stay for compatibility. Phase 02 does not reinterpret them as completion history.
- Migration from version 1 to version 2 does not invent completion, relapse or freeze history.
- Completion history is the source of truth. A streak snapshot is a cache only.
- Calendar dates are stored as ISO `yyyy-MM-dd` text. Instants are stored as epoch milliseconds in new tables. Legacy `createdAt` and `completedAt` stay as epoch seconds via the existing converter.
- New tables store the IANA timezone ID that gives the local meaning of a date.
- Foreign keys use `ON DELETE CASCADE` from `habits.id`. Deleting a habit removes its schedules, completions, relapses, freezes and snapshot.
- Room schema export stays enabled. No destructive migration fallback is allowed.

## Entities

### `habit_schedules`

One or more schedules can exist per habit. Each row has an effective date range. `effectiveUntil` is null for an open-ended schedule.

| Column | Type | Notes |
| --- | --- | --- |
| `id` | INTEGER | Primary key, auto-generated. |
| `habitId` | INTEGER | Not null. Foreign key to `habits.id`, delete cascade. Indexed. |
| `kind` | TEXT | Not null. `DAILY`, `WEEKDAYS` or `EVERY_N_DAYS`. |
| `intervalDays` | INTEGER | Not null. `1` for `DAILY` and `WEEKDAYS`. `N >= 1` for `EVERY_N_DAYS`. |
| `weekdays` | TEXT | Not null. Comma-separated ISO day numbers (`1` = Monday to `7` = Sunday), sorted. Empty for `DAILY` and `EVERY_N_DAYS`. |
| `timezoneId` | TEXT | Not null. IANA timezone ID, for example `Europe/Berlin`. |
| `effectiveFrom` | TEXT | Not null. First local date, `yyyy-MM-dd`. |
| `effectiveUntil` | TEXT | Nullable. Last local date, `yyyy-MM-dd`. |
| `createdAtEpochMillis` | INTEGER | Not null. Row creation instant. |

### `habit_completions`

One completion row per habit and scheduled local date.

| Column | Type | Notes |
| --- | --- | --- |
| `id` | INTEGER | Primary key, auto-generated. |
| `habitId` | INTEGER | Not null. Foreign key to `habits.id`, delete cascade. |
| `scheduledLocalDate` | TEXT | Not null. Local date of the scheduled occurrence, `yyyy-MM-dd`. |
| `completedAtEpochMillis` | INTEGER | Not null. Instant of the check-in. |
| `timezoneId` | TEXT | Not null. Timezone used for the check-in. |
| `source` | TEXT | Not null. `MANUAL`, `IMPORTED` or `SYSTEM`. Phase 02 writes only `MANUAL`. |
| `note` | TEXT | Nullable. Optional user note. |

Unique index on (`habitId`, `scheduledLocalDate`). A second completion for the same habit and date is rejected. Undo deletes the row.

### `habit_relapses`

Relapse records apply to abstinence habits only. The legacy `habits.state`, `habits.relapseCount` and streak columns stay in use.

| Column | Type | Notes |
| --- | --- | --- |
| `id` | INTEGER | Primary key, auto-generated. |
| `habitId` | INTEGER | Not null. Foreign key to `habits.id`, delete cascade. Indexed. |
| `occurredAtEpochMillis` | INTEGER | Not null. Relapse instant. |
| `localDate` | TEXT | Not null. Local date of the relapse, `yyyy-MM-dd`. |
| `timezoneId` | TEXT | Not null. Timezone of the relapse. |
| `note` | TEXT | Nullable. Optional user note. |
| `recoveredAtEpochMillis` | INTEGER | Nullable. Instant of restart or recovery. Null while the relapse is open. |

### `streak_freezes`

One freeze row per habit and local date. A freeze protects the streak for one scheduled day. It does not count as a completion.

| Column | Type | Notes |
| --- | --- | --- |
| `id` | INTEGER | Primary key, auto-generated. |
| `habitId` | INTEGER | Not null. Foreign key to `habits.id`, delete cascade. |
| `localDate` | TEXT | Not null. Frozen local date, `yyyy-MM-dd`. |
| `reason` | TEXT | Not null. `MANUAL`, `ILLNESS`, `TRAVEL`, `REST` or `OTHER`. |
| `note` | TEXT | Nullable. Optional user note. |
| `createdAtEpochMillis` | INTEGER | Not null. Row creation instant. |

Unique index on (`habitId`, `localDate`).

### `habit_streak_snapshots`

Optional cache row. One row per habit. A missing or stale row is rebuilt from history.

| Column | Type | Notes |
| --- | --- | --- |
| `habitId` | INTEGER | Primary key. Foreign key to `habits.id`, delete cascade. |
| `currentStreakDays` | INTEGER | Not null. Routine habits count scheduled days; abstinence habits count elapsed calendar days. |
| `longestStreakDays` | INTEGER | Not null. Same unit as `currentStreakDays`. |
| `lastComputedForDay` | TEXT | Not null. Local date of the calculation, `yyyy-MM-dd`. |
| `computedAtEpochMillis` | INTEGER | Not null. Calculation instant. |

## Schedule rule semantics

- A rule applies only between `effectiveFrom` and `effectiveUntil`, both inclusive.
- `DAILY`: every active date.
- `WEEKDAYS`: active dates whose `DayOfWeek` is in `weekdays`.
- `EVERY_N_DAYS`: active dates whose day distance from `effectiveFrom` is a multiple of `intervalDays`. The first active date is `effectiveFrom`.
- A rule must be canonical:
  - `DAILY` has `intervalDays == 1` and no weekdays.
  - `WEEKDAYS` has `intervalDays == 1` and at least one weekday.
  - `EVERY_N_DAYS` has `intervalDays >= 1` and no weekdays.
  - `effectiveUntil` is not before `effectiveFrom`.
- Dates are local calendar dates. Rules use `LocalDate` and do not depend on daylight-saving hours.

## Migration 1 to 2

1. Create the five new tables and their indices and constraints.
2. For every existing `habits` row, insert one default schedule:
   - `kind = DAILY`, `intervalDays = 1`, `weekdays = ''`
   - `timezoneId` = device timezone at migration time (`AppClock.provider.zoneId().id`)
   - `effectiveFrom` = local date of `habits.createdAt` (legacy epoch seconds) in that timezone
   - `effectiveUntil = NULL`
   - `createdAtEpochMillis = habits.createdAt * 1000` (legacy seconds to milliseconds)
3. Do not change any row in `habits`, `habit_recurrences`, `tasks`, `day_reviews`, `review_items` or `accountability_contacts`.
4. Do not insert completion, relapse, freeze or snapshot rows.
5. Bump the Room database version to 2 and export `2.json`.

## Phase 02 slice boundaries

- 02A: this design document, pure domain models and `ScheduleRule` evaluator with tests. No Room change.
- 02B: Room entities, converters, DAO, repository boundary, `Migration(1, 2)`, schema `2.json` and migration tests.
- 02C: completion engine use cases and habit completion/history UI.
- 02D: streak engine, relapse and recovery use cases, freeze rules, schedule editor.
- 02E: statistics, progress and milestones.
