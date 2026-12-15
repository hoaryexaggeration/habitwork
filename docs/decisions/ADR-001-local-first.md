# ADR-001: Local-first personal workflows

- Status: Accepted as product direction; implementation details pending.
- Decision: Core personal habits, tasks, planning, timers, reviews and local analytics remain usable offline. Cloud/social functions are optional and sync when connected.
- Rationale: Reliability, user ownership and usefulness without connectivity.
- Consequences: Room remains central for personal records; sync requires outbox/idempotency/conflict rules; UI represents sync state without blocking local work.
