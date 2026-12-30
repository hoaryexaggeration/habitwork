# HabitWork Product Specification

## Product vision
HabitWork is a local-first Android personal development and productivity application combining habit formation, streak accountability, task planning, calendar scheduling, focus sessions, daily reflection and optional social motivation. Its engagement can be inspired by the motivating progression and feedback loops of language-learning apps, without copying proprietary branding or UI assets.

## Product principles
1. Offline-first: core personal workflows work without an account or network.
2. User ownership: personal data remains local unless the user explicitly enables a cloud feature.
3. Trustworthy progress: streaks and analytics are calculated from transparent history and schedules.
4. Low-friction capture: adding a task, habit or reflection should be quick.
5. Encouraging, not punitive: missed days and relapse are handled constructively.
6. Privacy by default: private habits and journal entries are not social by default. Cloud backup of local data is opt-in and off by default.
7. Native Android: use Kotlin and Android platform APIs.

## User capabilities — target state

### Home / dashboard
- Today's overview: habits due, tasks due, next calendar items, focus shortcut, streak summaries and review status.
- Daily progress indicator with accessible labels and clear distinction between planned and completed work.
- Quick actions for habit completion, task capture and focus start.

### Habits
- Create routine and abstinence habits; edit, archive and restore.
- Flexible schedules: daily, selected weekdays, intervals and custom recurrence where supported.
- Completion history, notes/evidence, missed days, relapse events and optional recovery notes.
- Current and longest streak, completion rate and milestones.
- Optional reminders, multiple reminder times, sound/vibration preferences and quiet hours.
- Explicit habit privacy: private by default. No habit sharing feature exists, so habits, names, streaks and history stay private on this phone. The only choices that send habit names or history off the phone are the opt-in cloud backup and the local backup file export, both started by the user. Revisit a share or privacy field only if sharing is approved later.

### Tasks
- Lists/projects, priorities, subtasks, tags, notes, due date/time, start date, recurrence and reminders.
- Statuses with history; overdue and deferred task handling.
- Optional explicit links to habits, focus sessions or calendar blocks.
- Task completion must not automatically count as a habit completion unless a user-defined rule explicitly says so.

### Calendar and planner
- Internal month, week, day and agenda views.
- Display events, tasks, habit commitments and focus blocks with distinct visual types.
- Recurring events and reminders; timezone-aware event storage.
- Optional Android Calendar provider read/write integration. Offer system calendar insertion as a permission-minimizing alternative.

### Focus and timers
- Pomodoro, countdown, stopwatch, interval and habit-specific timers.
- Presets, pause/resume, interruption tracking, background notification and completion alarm.
- Recover active session after process death/reboot using persisted state and monotonic elapsed-time accounting.
- Session history, statistics and optional links to a task/habit.

### Daily review and journal
- Mood, customizable prompts/checklists, free-text journal and completion state.
- Historical review access and search/filtering.
- Private by default; no automatic social sharing.

### Achievements and analytics
- Rule-based milestones for consistency, completion, focus and reflection.
- Completion rates, streak trends, focus time, task throughput and habit history.
- Explain calculations and avoid misleading metrics when history is incomplete.

### Accountability and social
- Local phone contacts may be stored as accountability contacts with user-selected actions (call, SMS/WhatsApp deep link); no silent message sending.
- Separate account-backed friend relationships: username/profile discovery, requests, accept/reject, remove/block, privacy and visibility controls.
- Challenges (e.g. 7/21/30 days), activity feed, reactions, nudges and shared streaks.
- Shared streaks require independent evidence from each participant and server-side validation.
- Never equate a phone contact with an in-app friend.

### Account and synchronization
- Optional sign-in for social functions and cross-device sync.
- Local app remains functional when signed out/offline.
- Cloud backup is one opt-in switch per account and is off by default. One consent covers all progress: habits and routines, tasks and lists, journal entries, day reviews, calendar events, focus history and saved focus presets. It includes journal text and habit names. Local Allies contacts, reminder snooze state and active focus timers are not uploaded.
- Sync uses one snapshot per account (no per-row merge). A fresh phone can restore the full snapshot and keeps its local Allies contacts. Automatic uploads use a durable outbox, retry with backoff, idempotency keys and server revisions. Deletions use tombstones.
- Conflict handling is explicit: when both phones changed data, upload stops and the user chooses to restore the cloud copy or overwrite it. There is no silent overwrite.
- Local backup file export and import work without an account (system file picker, no storage permission). The file is not encrypted.
- The user can inspect backup state, export data, and delete the cloud copy or account data. Sync retries safely and resolves conflicts predictably.

## Navigation proposal
Five primary destinations: Home, Habits, Plan, Focus, Social. Review, Journal, Analytics, Achievements, Notifications and Settings can be reached from Home/profile or contextual destinations. Validate this with prototypes before implementation; do not replace current navigation until a complete migration plan is approved.

## Non-functional requirements
- No data loss on upgrades or interrupted migrations.
- Responsive Compose UI and accessible touch targets/content descriptions.
- Battery-conscious scheduling and background work.
- Clear permission explanations and graceful denial paths.
- Local database encryption decision documented before storing sensitive journal/social cache data; do not invent cryptography.
- No secrets in the Android client.
- Automated tests for date/streak rules, migration, sync idempotency and scheduling.
- Debug APK built and manually tested at every approved phase.

## Out of scope until separately approved
- iOS application implementation.
- Public leaderboards exposing private behavior by default.
- Automatic SMS sending or uploading all phone contacts.
- AI coaching that transmits journal/habit data without explicit consent.
- Monetization/subscriptions or third-party analytics SDKs.
