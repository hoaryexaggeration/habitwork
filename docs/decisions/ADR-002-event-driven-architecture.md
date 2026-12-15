# ADR-002: Explicit domain events for cross-feature coordination

- Status: Proposed.
- Decision: Introduce typed domain events and use cases incrementally. Add durable outbox only when crash-safe processing or remote sync is required.
- Rationale: Avoid direct feature-to-feature DAO coupling.
- Consequences: Event schemas need versioning, IDs, idempotent handlers and tests. Do not introduce an in-app message broker.
