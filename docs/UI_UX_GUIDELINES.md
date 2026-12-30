# HabitWork UI/UX Guidelines

## Design direction
A warm, energetic, clear productivity interface with progression feedback inspired by the motivational qualities of Duolingo: visible goals, short feedback loops, streak celebrations, milestones and supportive reminders. Do not copy its mascot, proprietary illustrations, exact screen layouts or branding.

## UX principles
- Make today's next action obvious.
- Show progress with meaningful context, not only gamified numbers.
- Encourage recovery after a missed day; never shame users.
- Use consistent color, typography, spacing, shapes and motion.
- Respect reduced motion, font scaling, contrast and screen readers.
- Keep important actions reachable and confirm destructive actions.
- Support empty, loading, offline, error, permission-denied and sync-pending states.

## Theme
HabitWork is dark-only (owner decision D5). There is no light theme and no theme setting. All colors live in `app/src/main/java/com/habitwork/app/ui/theme/Color.kt` as named tokens:
- `HabitColors`: Material color scheme tokens (primary, surface, error, warning, and so on).
- `HabitAccents`: shared accent colors for gradients, icons, badges and content on accents.
- `HabitTints`: dark panel tints for screen headers and highlight cards.
- `HabitGradients`: reusable gradient pairs built from the accent and tint tokens.

Screens and components must not define their own color literals. Add a named token in `Color.kt` when a new color is needed. `Color.Transparent` stays inline because it is an alpha state, not a palette color.

## Proposed primary navigation
Home / Habits / Plan / Focus / Social. Validate information architecture before changing the existing four-tab navigation. Keep Review, Journal, Analytics, Achievements and Settings discoverable.

## Key screens
- Home: daily summary, due habits/tasks, upcoming blocks, quick focus, review status.
- Habit detail: schedule, completion history, streak explanation, reminders and privacy.
- Plan: tasks plus calendar views, filters and time blocks.
- Focus: timer presets, active session and session history.
- Social: friend requests, friends, challenges, feed and privacy controls.
- Profile/settings: account, sync, notifications, data export and privacy.

## Interaction rules
- Completion and undo are easy but provide clear feedback.
- Relapse actions are deliberate and explain their effect before confirmation.
- Challenge participation and sharing require explicit consent.
- Avoid noisy feeds and excessive notifications; provide granular preferences.
- Never expose private habit names, journal content or sensitive activity in a feed without explicit user selection.
