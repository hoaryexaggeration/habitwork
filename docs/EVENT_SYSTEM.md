# HabitWork Domain Events and Cross-Feature Coordination

## Purpose
Avoid feature packages directly manipulating one another's DAOs. A completed habit can update streak projections, achievements, analytics, reminders and sync without making the habit screen know about those features.

## Event envelope
Each event should have a stable event ID, event type/version, occurrence instant, local date/timezone context, aggregate ID, optional account ID and minimal payload. Do not place private journal text or unnecessary personal data in events.

Example conceptual event:
```kotlin
data class HabitCompletedEvent(
    val eventId: String,
    val habitId: String,
    val completedAtEpochMillis: Long,
    val localDate: String,
    val timeZoneId: String,
    val source: CompletionSource,
)
```

## Initial event types
- HabitCreated, HabitUpdated, HabitArchived
- HabitCompleted, HabitCompletionReverted, HabitRelapsed
- TaskCreated, TaskUpdated, TaskCompleted, TaskSkipped
- FocusSessionStarted, FocusSessionPaused, FocusSessionCompleted, FocusSessionInterrupted
- ReviewCompleted, JournalEntryCreated (metadata only)
- ChallengeJoined, ChallengeProgressAccepted (server-owned)

## Delivery semantics
- Local domain changes and outbox insertion must be atomic in one Room transaction when the event must survive process death.
- Handlers must be idempotent using eventId/aggregate version.
- Do not assume exactly-once delivery. Design at-least-once delivery with deduplication.
- Event ordering must be explicit per aggregate when order matters.
- Background handler failure should be retryable and observable.

## Avoid premature complexity
Start with typed domain events/use cases in-process for local feature coordination. Add durable outbox persistence when sync or crash-safe cross-feature processing is introduced. Do not add a message broker inside Android.

## Shared streak boundary
The Android client may calculate and display a provisional personal streak from local data. Shared streak/challenge state must be validated and finalized by the backend using accepted participant records, challenge rules and server time. Client events are evidence submissions, not authoritative shared counters.
