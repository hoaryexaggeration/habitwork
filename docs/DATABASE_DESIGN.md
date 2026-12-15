# HabitWork Database Design

## Existing Room schema (version 1)
- `habits`: generated Long ID, name, kind, state, streak timestamps/durations, relapse count, optional alarm hour/minute, createdAt.
- `habit_recurrences`: generated Long ID, habitId, trigger type, hour/minute, optional dayOfWeek.
- `tasks`: generated Long ID, title, notes, dayKey, optional hour/minute, status, createdAt.
- `day_reviews`: dayKey primary key, mood, completedAt.
- `review_items`: generated Long ID, dayKey, title, isCustom, status, position.
- `accountability_contacts`: generated Long ID, name, phone, message, daily flag and time.

Room database is `habitwork.db`, version 1, `exportSchema = false`. No destructive migration fallback is configured. Current LocalDateTime converter stores epoch seconds interpreted through the current system timezone.

## Target logical entities
This is a conceptual model; validate field types, nullability, constraints and migration mapping before coding.

### Habit domain
- `habits`: stable UUID, legacyId nullable, name, description, kind, lifecycle status, privacy, createdAt, archivedAt.
- `habit_schedules`: habitId, recurrence rule, timezone policy, effectiveFrom/effectiveUntil.
- `habit_completions`: stable ID, habitId, scheduledLocalDate, completedAtInstant, timezoneId, completionSource, optional note/evidence reference, sync state.
- `habit_relapses`: habitId, occurredAt, localDate, optional note.
- `habit_streak_snapshots`: optional cached projection only; completion history remains source of truth.
- `streak_freezes`: habitId, localDate, reason/source.

### Tasks and calendar
- `task_lists`, `tasks`, `subtasks`, `task_tags`, `task_tag_links`, `task_reminders`, `task_history`.
- `calendar_events`, `event_recurrences`, `event_reminders`, optional provider mapping table.
- Task-habit links are explicit and typed; task completion does not implicitly complete a habit.

### Focus and reflection
- `focus_sessions`, `timer_presets`, `focus_session_events`.
- `day_reviews`, `review_items` (retain legacy mapping), `journal_entries`, optional attachments metadata.

### Engagement and sync
- `achievements`, `user_achievements`, `achievement_progress`.
- `accountability_contacts` (retain local-only semantics).
- `outbox_events`, `sync_queue`, `sync_metadata`, remote cache tables for friends/challenges/feed.

## Migration strategy
1. Enable Room schema export and commit schema JSON snapshots.
2. Keep version 1 as the legacy starting point; increment version for each schema change.
3. Add explicit `Migration(1, 2)` etc. Never use destructive fallback.
4. Preserve every existing row and map legacy numeric IDs to stable IDs through a migration map table or deterministic migration strategy.
5. Do not reinterpret `currentStreakMillis` or `longestStreakMillis` as completion history. Preserve them as legacy values until a verified reconciliation policy is approved.
6. Backfill new completion history only where the old data supports it. Do not invent historical completions from a current streak counter.
7. Test migration from a populated v1 database, including null alarms, both habit kinds, relapsed state, tasks, reviews and contacts.
8. Test rollback/reopen behavior and interrupted upgrade where practical.

## Date/time storage rules
- Store instants as epoch milliseconds or ISO-8601 UTC consistently; document one canonical choice.
- Store calendar dates as ISO `yyyy-MM-dd` plus timezone context when required.
- Store local wall-clock times separately from instants for recurring schedules.
- Store IANA timezone IDs for schedules/events whose meaning is tied to a timezone.
- Use monotonic elapsed realtime for in-progress timer measurement, alongside persisted wall-clock/session recovery metadata.

## Integrity
Use foreign keys and indices where relationships and query patterns justify them. Use transactions for multi-row domain operations. Define delete behavior explicitly (cascade, restrict, archive); do not rely on accidental orphan rows. Add uniqueness constraints for per-habit/per-day completion and idempotency keys where appropriate.
