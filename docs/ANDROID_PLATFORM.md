# Android Platform Integration Plan

## Existing declarations
The manifest currently declares POST_NOTIFICATIONS, SCHEDULE_EXACT_ALARM, USE_EXACT_ALARM, USE_FULL_SCREEN_INTENT, RECEIVE_BOOT_COMPLETED, WAKE_LOCK, VIBRATE, FOREGROUND_SERVICE and FOREGROUND_SERVICE_MEDIA_PLAYBACK. It registers MainActivity, AlarmActivity, AlarmRingService, AlarmReceiver and BootReceiver.

## Alarms vs reminders
- Urgent user-configured alarms: AlarmManager where exact timing is genuinely core; notification/full-screen behavior must comply with Android version and eligibility rules.
- Informational reminders: notification channels and WorkManager where timing tolerance allows.
- Never treat WorkManager as an exact clock.
- Each alarm needs stable identity, cancellation/update behavior, recurrence policy, snooze policy and recovery strategy.
- Android notification channel settings belong to the user; changing channel sound/importance after channel creation may not take effect. Version channel IDs deliberately when a meaningful new channel is needed.

## Alarm acceptance tests
- Create habit and verify alarm uses generated database ID.
- Multiple habits at same minute remain distinct.
- Update/delete/relapse/restart cancels or replaces the correct pending intent.
- Weekday recurrence fires only on configured days.
- Snooze is unique per habit and cancellation works.
- Reboot, time set and timezone change reschedule without duplicates.
- Denied exact-alarm access follows documented fallback and UI messaging.
- Notification permission denied path is handled.
- Test Android 8, 12, 13, 14+ behavior as available; current minSdk is 26 and targetSdk is 34.
- Validate full-screen intent eligibility and background activity launch restrictions.

## Notification taxonomy
Proposed channels: urgent alarms, habit reminders, task reminders, calendar events, focus timer, social activity, streak milestones and daily review. Keep user controls for sound, vibration, importance and quiet hours. Avoid creating many channels without a real user-facing distinction.

## Contacts
Prefer Android system contact picker. Store only selected contact details required for the local accountability feature. Explain that local contacts are not HabitWork accounts. Use ACTION_DIAL, ACTION_SENDTO or supported share intents; do not send messages silently.

## Calendar
Offer internal calendar first. For external provider integration, request READ_CALENDAR/WRITE_CALENDAR only when the user invokes a feature requiring it. Provide an ACTION_INSERT fallback to let the user save an event without granting broad calendar access.

## Audio and vibration
Use user-selected audio URI with persisted URI permission where supported; handle deleted/moved files and unavailable providers. Respect ringer/DND behavior and system settings. Vibration patterns should be configurable but not disruptive by default.

## Focus timer background behavior
Persist session state and timestamps. Use elapsedRealtime for active elapsed measurement while process is alive; store wall-clock checkpoint and reboot/session metadata to reconcile after process death or reboot. Show a foreground notification only when the active use case and Android foreground-service requirements justify it.

## Permissions
Request at the point of use, explain benefit and offer a functional fallback. Do not request contacts/calendar/media access at app launch. Re-check platform policy before target SDK changes.
