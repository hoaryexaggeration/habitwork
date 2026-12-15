# ADR-004: Separate exact alarms from flexible reminders

- Status: Proposed.
- Decision: Use AlarmManager for user-visible exact alarms where platform policy permits; use WorkManager/notifications for flexible reminders. A central scheduler owns stable IDs, cancellation and rescheduling.
- Rationale: Different timing guarantees and Android restrictions.
- Consequences: Test exact-alarm access, notification permission, full-screen eligibility, reboot/timezone and background launch behavior. Keep the current alarm implementation until a reviewed migration plan exists.
