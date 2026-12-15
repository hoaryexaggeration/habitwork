# ADR-003: Streaks derived from schedules and completion history

- Status: Proposed; business rules require product approval.
- Decision: New streak calculations must derive from scheduled local dates and completion evidence, not merely elapsed time from a start timestamp.
- Rationale: Flexible schedules, missed days, freezes, relapse, analytics and shared challenges need auditable daily history.
- Consequences: Add non-destructive completion-history migration. Do not fabricate old completions. Define grace days, timezone behavior, skipped schedules and abstinence semantics before implementation.
