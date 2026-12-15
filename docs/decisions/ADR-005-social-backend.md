# ADR-005: Backend authority for social relationships and shared streaks

- Status: Proposed.
- Decision: Use a backend for account identity, friend relationships, challenges, shared streaks, feed and social privacy. Backend validates shared progress.
- Rationale: Multi-user state cannot be trusted to a single client database.
- Consequences: Android remains local-first; remote records are cached and syncable. Do not build fake friend data or accept client counters as authoritative.
