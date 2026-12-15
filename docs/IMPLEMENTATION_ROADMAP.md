# HabitWork Implementation Roadmap

Each phase is a separate branch/scope and ends with a Docker debug APK for phone testing. Do not start a later phase while a critical defect or data migration issue remains unresolved.

| Phase | Goal | Exit gate |
|---|---|---|
| 00 | Audit repository, baseline build, screenshots and regression checklist | Existing behavior/build status documented |
| 01 | Test foundation, Room schema export, migrations, clock/date abstraction, dependency boundaries | Populated v1 DB upgrades without data loss; tests run |
| 02 | Habit schedules, completion history, relapse records, correct streak engine | Date/schedule/streak tests pass; old habits preserved |
| 03 | Reliable alarm/reminder engine, recurrence, channels, sounds, vibration, snooze and recovery | Alarm matrix tested on physical device |
| 04 | Full task lists, priorities, subtasks, recurrence, tags and reminders | Task flows and migration tests pass |
| 05 | Internal calendar month/week/day/agenda, events and time blocks; optional provider integration | Calendar interactions and timezone tests pass |
| 06 | Pomodoro/countdown/stopwatch/interval/habit timers and recovery | Process-death/background timer tests pass |
| 07 | Journal, daily review improvements, analytics and achievements | Calculations tested; privacy confirmed |
| 08 | Backend foundation, auth/profile, friend requests, block/privacy | API and security tests pass; offline core unaffected |
| 09 | Challenges, shared streaks, activity feed, reactions and nudges | Server-authoritative rules and privacy tests pass |
| 10 | Offline sync, outbox, conflict handling, backup/restore | Multi-device/offline/retry tests pass |
| 11 | Accessibility, performance, security, release readiness | Release checklist and final device regression pass |

## Phase dependencies
- Phase 02 depends on Phase 01 data/time foundation.
- Phase 03 can be started after baseline audit, but must be coordinated with Phase 02 schedule semantics.
- Phase 04/05/06 can proceed after foundational repository/testing patterns exist.
- Phase 07 depends on reliable history from Phases 02/04/06.
- Phases 08/09/10 require stable identity and sync contracts; do not prematurely implement social UI against fake local data.
