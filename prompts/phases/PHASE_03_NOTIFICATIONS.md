# Phase 03 — Alarm and reminder engine

Read `AGENTS.md`, `docs/IMPLEMENTATION_ROADMAP.md`, `docs/DEVELOPMENT_STATUS.md` and the matching `docs/` architecture documents.

## Scope

Goal: reliable configurable alarms and reminders using native Android APIs.

Tasks:
1. Fix and test new-habit generated ID handling before further alarm features.
2. Define one central scheduler with stable per-alarm PendingIntent identity and cancellation.
3. Make recurrence records authoritative and define migration from legacy alarmHour/alarmMinute.
4. Support selected weekdays, multiple reminders, snooze, dismiss, custom sound URI, vibration pattern and quiet hours where platform allows.
5. Separate urgent alarm channel from informational reminders.
6. Review direct background activity launch and full-screen intent eligibility; use compliant notification path.
7. Implement idempotent rescheduling after boot/time/timezone changes and exact-alarm permission changes.
8. Make all scheduling actions recoverable and testable.

Acceptance: alarm matrix in `docs/ANDROID_PLATFORM.md` passes on physical device. No duplicate or orphan alarms. Existing alarm behavior preserved or migration documented.

## Required workflow
1. Inspect actual source and propose a plan only.
2. Wait for explicit owner approval.
3. Implement in small approved slices.
4. Add/update tests and run them.
5. Run `./build.sh` when Docker is available and record exact output.
6. Inspect diff; report migration/permission impact and phone test steps.
7. Update `docs/DEVELOPMENT_STATUS.md` only with verified results.

Do not commit, merge, push, delete data or expand scope without explicit authorization.
