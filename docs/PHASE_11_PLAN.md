# Phase 11 — Gaps, safety, features and polish plan

Status: DONE 2026-12-30. Decisions D1–D8 answered by owner. 11A–11S done. Final APK `v11.16`.
Branch: `phase-11`, created from the current `phase-10` tree (Phase 10 changes stay uncommitted).
APKs: `dist/phase-11/` as `v11`, `v11.01`, `v11.02`, ...
Build command per slice: `HABITWORK_API_BASE_URL=https://habitwork.onrender.com ./build.sh`
Source of this plan: `auditreport/GAP_AND_UI_REVIEW.md`.
API changes: `docs/PHASE_11_API_CONTRACT.md`.

## Rules for every slice

- No destructive Room migration. Bump version, add a migration, export the schema JSON, add tests.
- No commit, merge or push unless the owner asks.
- Every slice ends with: the smallest needed tests, lint where relevant, a build and an APK.
- Update `docs/DEVELOPMENT_STATUS.md`, the audit report and this file's checklist after each slice.
- Phone, emulator, manual and visual checks stay **NOT RUN** by owner request. They are listed at the end for later.

## Owner decisions (answered 2026-12-25)

| # | Decision | Answer |
|---|---|---|
| D1 | Email provider for password reset | **Resend** (`RESEND_API_KEY`, `RESEND_FROM_EMAIL` env vars) |
| D2 | Journal encryption approach | **Keystore field encryption** for journal title and body |
| D3 | Push nudges delivery | **WorkManager background check** of `GET /nudges` (no FCM) |
| D4 | Bottom tabs | **5 tabs**: Home, Habits, Plan, Focus, Social |
| D5 | Theme | **Dark-only**, move hardcoded colors to named theme colors |
| D6 | Strings | **Extract all** screen text to `strings.xml` in batches |
| D7 | Habit delete | **Archive by default**; permanent delete only from Archived with a second confirm |
| D8 | Branch and APK names | Branch `phase-11`, APKs `dist/phase-11/habitwork-v11*.apk` |

## Slice table

| Slice | Name | Size | Ends with |
|---|---|---|---|
| 11A | Plan, decisions and contracts | S | `v11` |
| 11B | Habit archive, restore and safe delete (Room v14) | M | `v11.01` |
| 11C | Journal delete confirmation and undo | S | `v11.02` |
| 11D | OS Auto Backup exclusion rules | S | `v11.03` |
| 11E | Tombstone pruning and docs refresh | S | reuse `v11.03` |
| 11F | Home dashboard: next calendar items, review status, quick actions | M | `v11.04` |
| 11G | Settings screen: quiet hours, haptics, motion, journal previews | M | `v11.05` |
| 11H | Task→habit link UI and habit privacy note | S | `v11.06` |
| 11I | Journal export via SAF | M | `v11.07` |
| 11J | Password reset end to end (F11) | L | `v11.08` |
| 11K | Backend hardening and deploy notes | S | reuse `v11.08` |
| 11L | Journal encryption at rest (F8) | L | `v11.09` |
| 11M | Push nudges (F12) | M | `v11.10` |
| 11N | Haptic and motion foundation, reduced motion | M | `v11.11` |
| 11O | Duolingo-style feedback animations | L | `v11.12` |
| 11P | Navigation and discoverability | M | `v11.13` |
| 11Q | Strings extraction and localization | L | `v11.14` |
| 11R | Theme tokens (dark-only) | M | `v11.15` |
| 11S | Release readiness, CI, Robolectric Compose tests, final audit | L | `v11.16` |

## Progress checklist

### 11A — Plan, decisions and contracts
- [x] Owner answered D1–D8 (recorded above).
- [x] Plan approved and updated with decisions.
- [x] `docs/PHASE_11_API_CONTRACT.md` written (password reset, backend hardening).
- [x] `docs/DEVELOPMENT_STATUS.md` has a Phase 11 entry.
- [x] Build baseline APK `v11` (`dist/phase-11/habitwork-v11.apk`, versionCode 110001, 20,787,727 bytes).

### 11B — Habit archive, restore and safe delete
- [x] Room v14 `archived` column, `MIGRATION_13_14`, exported `14.json`.
- [x] Repository active/archived flows, reminder cancel and reschedule.
- [x] Backup codec accepts old snapshots without the new column.
- [x] Streaks UI: Archive confirm, Archived list, Restore, permanent Delete confirm.
- [x] Tests and build `v11.01`.

### 11C — Journal delete confirmation and undo
- [x] Confirm dialog and Undo snackbar.
- [x] Tests and build `v11.02`.

### 11D — OS Auto Backup exclusion rules
- [x] Backup rules and data extraction rules XML; manifest references.
- [x] Build `v11.03` (shared with 11E).

### 11E — Tombstone pruning and docs refresh
- [x] Prune tombstones after success; tests.
- [x] Refresh stale known issues in `docs/DEVELOPMENT_STATUS.md`.
- [x] Build `v11.03` (shared with 11D).

### 11F — Home dashboard
- [x] Next calendar items, review status, quick check-in and task done.
- [x] `HomeViewModelTest`; build `v11.04`.

### 11G — Settings screen
- [x] `AppSettingsRepository`, Settings screen and route, quiet hours moved.
- [x] Tests; build `v11.05`.

### 11H — Task→habit link UI and privacy note
- [x] Task editor habit picker and task card label.
- [x] Privacy note in `docs/PRODUCT_SPECIFICATION.md`.
- [x] Tests; build `v11.06`.

### 11I — Journal export via SAF
- [x] Exporter, warning dialog, Review action.
- [x] Tests; build `v11.07`.

### 11J — Password reset end to end
- [x] Backend migration, service, controller, email sender, tests.
- [x] Android API client, Account flow, tests.
- [x] Build `v11.08`.

### 11K — Backend hardening
- [x] Security headers, deploy docs, tests. Reuse `v11.08`.

### 11L — Journal encryption at rest
- [x] Keystore encryption, plaintext-to-encrypted migration, search.
- [x] Tests; build `v11.09`.

### 11M — Push nudges via background check
- [x] Worker poll, channel, tap navigation, quiet hours.
- [x] Tests; build `v11.10`.

### 11N — Haptic and motion foundation
- [x] `AppHaptics`, `Motion`, Settings wiring, finite tab pulse.
- [x] Tests; build `v11.11`.

### 11O — Duolingo-style feedback animations
- [x] Check-in, streak number, milestone, task done, focus ring, list items.
- [x] Reduced-motion respected; build `v11.12`.

### 11P — Navigation and discoverability
- [x] 5 tabs Home/Habits/Plan/Focus/Social, labels on Home actions.
- [x] Build `v11.13`.

### 11Q — Strings extraction
- [x] 5 screen batches to `strings.xml`; full tests after each.
- [x] Build `v11.14`.

### 11R — Theme tokens
- [x] Named color tokens; dark-only confirmed and documented; build `v11.15`.

### 11S — Release readiness, CI, tests, audit
- [x] Dependency updates, KSP, release signing config, R8, CI workflows.
- [x] Robolectric Compose UI tests.
- [x] Full verification, audit report, docs, final APK `v11.16`.

## Slice details

### 11A — Plan, decisions and contracts (docs only)
- Answer D1–D8 with the owner.
- Write this plan and a short API contract addendum for password reset (`POST /auth/password/forgot`, `POST /auth/password/reset`) and backend headers.
- Record the acceptance criteria and the manual checklist (NOT RUN for now).
- Build baseline APK `v11`.

### 11B — Habit archive, restore and safe delete (Room v14)
Goal: delete must never wipe history by accident.
- Schema: add `archived` (and `archivedAtEpochMillis`) to `habits`, `MIGRATION_13_14`, export `14.json`.
- Update baseline/migration tests; add a populated v13→v14 test fixture.
- `HabitRepository`: `observeActive`, `observeArchived`; archive cancels reminders, restore reschedules reminders.
- Backup codec: same table, new columns. Old v13 snapshots without the column must still restore (default 0). Add test.
- Streaks UI: Delete becomes "Archive" with confirm text listing what stays. Archived section lists "Restore" and "Delete permanently" (second confirm). Undo snackbar where possible.
- Streak, home, analytics and focus pickers hide archived habits.
- Tests: archive/restore use cases, reminder cancel/reschedule, migration, old snapshot restore.
- Build `v11.01`.

### 11C — Journal delete confirmation and undo
- Review screen: deleting a journal entry opens a confirm dialog.
- On confirm, keep the full entry in the ViewModel. Show a snackbar "Entry deleted · Undo". Undo re-inserts the same entry with the same id.
- Tests: undo restores fields and id; no data loss.
- Build `v11.02`.

### 11D — OS Auto Backup exclusion rules
Goal: Android Auto Backup must not upload the journal without in-app consent.
- Add `res/xml/backup_rules.xml` (Android 11 and below) and `res/xml/data_extraction_rules.xml` (Android 12+).
- Exclude the Room database and backup SharedPreferences. Keep or exclude tokens as needed; Keystore keys are never backed up anyway.
- Reference both files in `AndroidManifest.xml` (`fullBackupContent`, `dataExtractionRules`).
- Check the merged manifest after build. Tests: none for XML; build and lint check.
- Build `v11.03`.

### 11E — Tombstone pruning and docs refresh
- Call `pruneTombstones()` in `RemoteBackupRepository` after a successful upload. Keep a 90-day window, documented.
- Add repository test: tombstones older than the window are pruned after success; recent ones stay.
- Refresh `docs/DEVELOPMENT_STATUS.md` "Known issues" (remove stale items: legacy recurrence, presets, focus blocks, focus notification tap).
- Build `v11.04`.

### 11F — Home dashboard: next items, review status, quick actions
- `HomeViewModel`: add next calendar items (today and next few days, limited count) and today's review status (done, pending, none).
- `HomeScreen`:
  - "Next up" calendar card with item title, time and type. Tapping opens Calendar.
  - "Day review" row showing status, tap opens Review.
  - Routine rows get a quick check-in button. It calls the complete use case and offers Undo in a snackbar.
  - Pending task rows get a quick done toggle.
- Tests: new `HomeViewModelTest` (next items order and limit, review status, quick complete, quick task done). Use case tests already exist.
- Build `v11.04`.

### 11G — Settings screen
- New `AppSettingsRepository` (SharedPreferences) for: haptics on/off, reduce motion override (follow system / always reduce), journal previews default.
- New `SettingsScreen` + route from Profile (and Profile backup card stays).
- Move quiet hours controls into Settings. Keep a link from Reminders dialog to Settings and show the current quiet-hours summary there.
- Exact-alarm and notification permission status rows with links.
- Tests: repository defaults and persistence, Settings ViewModel.
- Build `v11.05`.

### 11H — Task→habit link UI and habit privacy note
- Planner `TaskEditorDialog`: "Linked habit" dropdown (optional). Show the linked habit name on the task card.
- `PlannerViewModel`: load habits for the picker and expose linked name. Add validate behavior on save.
- Habit privacy: no sharing feature exists, so habits stay private. Document this explicitly in `docs/PRODUCT_SPECIFICATION.md`. Revisit a privacy field only if sharing is approved later.
- Tests: new `PlannerViewModel` tests for link saving and display.
- Build `v11.06`.

### 11I — Journal export via SAF (F9)
- Add "Export journal" in Review screen (overflow). Uses `CreateDocument`, no storage permission.
- Format: JSON file with journal entries and day reviews, schema version, timestamp. Unencrypted warning dialog first.
- Pure serializer in domain, review ViewModel export state, error handling.
- Tests: serializer round trip and malformed guard; ViewModel export bytes.
- Build `v11.07`.

### 11J — Password reset end to end (F11)
Status: DONE. Implemented as agreed in `docs/PHASE_11_API_CONTRACT.md` section 1 (6-digit code, `password_reset_codes` table).
Goal: a user who forgets the password can recover their account and cloud progress on a new phone.
- Backend:
  - Additive Prisma migration: `password_reset_codes` (SHA-256 hash of the 6-digit code, user, expiry, attempts, usedAt).
  - `POST /auth/password/forgot`: always returns 202 (no account enumeration), rate limited (3 per email per 15 minutes plus auth bucket).
  - `POST /auth/password/reset`: validates single-use code, expiry (30 min), 5-attempt limit and password rules; updates hash; revokes all sessions. Rate limited (10 per email per 15 minutes).
  - Email sender via Resend (D1) with `RESEND_API_KEY`, `RESEND_FROM_EMAIL`, `RESET_CODE_TTL_MINUTES`. Test mode uses the in-memory mail outbox; the code is never logged.
  - Tests: forgot/reset happy path, expired code, reused code, unknown email, weak password, session revoke, rate limit, no enumeration.
- Android:
  - Account screen "Forgot password?" flow: email entry, code + new password with confirm and show toggle, 60 s resend timer, success and error states, back to sign in with the email filled in.
  - API client methods and mapping; Account ViewModel state. No new permission.
  - Tests: API client with MockWebServer, ViewModel state tests.
- Docs: API contract, deploy env vars.
- Build `v11.08`.

### 11K — Backend hardening (backend-only)
Status: DONE (2026-12-26). No Android change; APK stays `v11.08`.
- Add security headers (helmet or equivalent), body limits already present, document rate limiter as single-instance memory store; add trusted proxy handling if deployed behind a proxy.
- Document `JWT_SECRET`, `DATABASE_URL`, email provider env vars, and live smoke steps for `habitwork.onrender.com`.
- Tests: header test in e2e; existing suites stay green.
- No Android change; reuse `v11.08`.

### 11L — Journal encryption at rest (F8)
Status: DONE (2026-12-28). Keystore field encryption; no Room schema change (database stays v14).
- Confirm D2 in 11A.
- Recommended path (Keystore field encryption):
  - AES-GCM key in Android Keystore; encrypt journal `title` and `body` at write time; decrypt on read.
  - Store encrypted value with a version prefix. Add a `encrypted` flag or prefix check for old plaintext rows.
  - Search: decrypt then filter (journal is small). Keep search tests.
  - Migration step: encrypt existing plaintext rows once (Room migration 14→15 or an app-start migration job with progress flag). Non-destructive; keep row ids and timestamps.
  - Tests: encrypt/decrypt round trip, migration of plaintext rows, search still works, backup payload/restore behavior (snapshot stays plaintext JSON unless owner also wants encrypted backup files; note the limit).
- Alternative if D2 chooses SQLCipher: separate slice plan with DB passphrase in Keystore.
- Build `v11.09`.
- Implemented: `JournalCipher` (`enc:v1:<base64 iv>:<base64 ciphertext>`), `AesGcmJournalCipher` and `KeystoreJournalCipher` (AES-256-GCM key `habitwork_journal_aes_v1` in Android Keystore); `RoomJournalRepository` encrypts on write, decrypts on read and searches decrypt-then-filter; `JournalEncryptionMigrator` encrypts old plain text rows once at app start in one transaction and keeps ids/timestamps (progress flag in journal settings); damaged or foreign ciphertext shows an empty title and the `UNDECRYPTABLE_NOTE` body. Backups keep journal fields encrypted in the snapshot; an old plain text snapshot is encrypted again on restore. Limit: a cloud backup from one phone cannot be decrypted on another phone because the key is device-bound. Keystore key use on a real device is NOT RUN.

### 11M — Push nudges (F12)
Status: DONE (2026-12-28). WorkManager background check; no FCM, no Room change.
- Confirm D3 in 11A.
- Recommended path: WorkManager periodic check of `GET /nudges` (existing endpoint). Needs no new vendor. Local notification channel `social_nudges`; tap opens Social tab → Nudges.
- Mark read on server as today. Respect quiet hours and notification permission. Do not notify if signed out.
- FCM path is optional later; it needs a Firebase project, `google-services.json`, and a backend sender.
- Tests: worker parses unread nudges and builds notification data; no notification when signed out or zero unread; tap intent opens social.
- Build `v11.10`.
- Implemented: `NudgeNotificationPolicy` selects unread nudges that were not notified before and builds the notification title/text; `NudgeChecker` skips signed-out sessions, blocked notifications and quiet hours before calling `GET /nudges`, then shows and records notified ids (`NudgeNotificationStore`, last 100 ids). `NudgeCheckWorker` runs every 15 minutes with a network constraint and is scheduled from `HabitWorkApp.onCreate`; `NudgeNotifications` creates channel `social_nudges` and the notification with a tap intent (`MainActivity` extra `open_social_nudges`) that opens the Social tab and selects Nudges. Mark-read stays server-side in the Social screen as today. Notification permission is checked with `POST_NOTIFICATIONS` on Android 13+ and `areNotificationsEnabled()`. Tests: `NudgeNotificationPolicyTest` (6), `NudgeCheckerTest` (7), `NudgeNotificationsTest` (4), `NudgeNotificationStoreTest` (4).

### 11N — Haptic and motion foundation
Status: DONE (2026-12-28). No Room change.
- New `ui/components/AppHaptics.kt` with actions: tap, confirm, reject, tick, longPress, celebrate. Uses `View.performHapticFeedback`; optional `Vibrator` burst only for celebrate.
- Respect the haptics toggle in Settings (11G) and the system touch-sound setting.
- New `ui/motion/Motion.kt`: spring/tween tokens and a `reduceMotion` check from system animator scale plus the Settings override.
- Replace the inline haptic in `DuolingoButton` with the helper.
- Fix `AnimatedTabIcon`: remove the infinite `while (true)` pulse; replace with a one-shot bounce. Pause Home fire pulse when reduced motion is on or the screen is not resumed.
- Tests: reduced-motion and haptic-enabled decision helpers (pure functions).
- Build `v11.11`.
- Implemented: `Motion` holds shared spring/tween tokens and `shouldReduceMotion(mode, systemAnimatorScale)` (true for `ALWAYS_REDUCE` or scale <= 0); `rememberReduceMotion()` reads the phone animator scale and refreshes on resume. `AppSettingsRepository.observe()` exposes settings changes; `MainActivity` provides `LocalAppSettings` to all screens. `AppHaptics` maps TAP/CONFIRM/REJECT/TICK/LONG_PRESS/CELEBRATE to Android constants with API 30 fallbacks, gates on the Settings haptics toggle and the system touch-sound setting, and adds a 60 ms vibration burst only for celebrate. `DuolingoButton` uses `rememberAppHaptics().tap()`. `AnimatedTabIcon` bounces once and rests; reduced motion skips it. Home fire pulse is paused when reduced motion is on or the screen is not resumed. Tests: `MotionTest` (4), `AppHapticsTest` (3), one new `AppSettingsRepositoryTest` observe test. Android JVM suite **509 tests in 79 suites passed**; lint 0 errors, 22 warnings. APK `dist/phase-11/habitwork-v11.11.apk` (v11.11, versionCode 110012, 21,012,636 bytes, SHA-256 `e30274a63631e850bfcee6fe5387bf96e9835dc0a0dbcbdb40627c105446b256`). Haptic and motion feel on a device is NOT RUN.

### 11O — Duolingo-style feedback animations
Status: DONE (2026-12-28). No Room change.
- Habit check-in (detail and history): check icon spring, ring burst Canvas, confirm haptic, streak number roll-up.
- Milestone reached: first-time detection in ViewModel; confetti-style particle burst overlay + celebrate haptic; reached milestones get filled icons.
- Task done toggle: checkbox fill spring + title fade + confirm haptic.
- Focus timer: circular progress ring driven by the 1 s tick plus `animateFloatAsState`; phase color transition; completion haptic.
- Lists: `Modifier.animateItem()` on task and habit rows.
- Journal save, backup done, restore done: small success feedback.
- All bursts and loops respect reduced motion.
- Tests: pure animation helpers; Robolectric Compose smoke test if feasible (else documented gap).
- Build `v11.12`.
- Implemented: new `ui/components/FeedbackAnimations.kt` with pure helpers (`confettiParticles`, `confettiOffset`, `confettiAlpha`, `isSuccessFeedbackMessage`) and composables (`RingBurst`, `ConfettiOverlay`, `BounceOnTrigger`, `SuccessFlashBadge`, `AnimatedStreakNumber`). New `MilestoneCelebrationDetector.newlyReached` and `FocusProgress.phaseFraction`. `StreaksViewModel` detects a new milestone per habit from best-streak growth and emits a one-shot celebration; `StreaksScreen` shows a confetti overlay, milestone pill and celebrate haptic, and dismisses it after 1.6 s. Habit detail and history add ring burst, spring check icon, confirm haptic and roll-up streak number. Milestone list in stats uses filled check icons for reached milestones. `PlannerScreen` `TaskCard` animates checkbox fill and title fade with confirm haptic; task and habit lists use `Modifier.animateItemPlacement()` (the available API in Compose 1.6; `animateItem()` arrives with the dependency update in 11S) and skip list animation under reduced motion. `FocusScreen` adds the circular progress ring, animated phase color, tick haptic in the last 3 seconds and celebrate haptic on session completion. Journal save, backup file success, upload done and restore done show confirm haptic and a small spring check badge or bounce. All animations respect reduced motion. Tests: `MilestoneCelebrationTest` (4), `FocusProgressTest` (4), `FeedbackAnimationsTest` (4); Android JVM suite **521 tests in 82 suites passed**; lint 0 errors, 22 warnings. APK `dist/phase-11/habitwork-v11.12.apk` (v11.12, versionCode 110013, 21,064,580 bytes, SHA-256 `945b29b17756117aae2ab07cfa83cbf2a66104ce648b1ebda9a209c340e026ca`). Gap: no Robolectric Compose UI smoke test was added because the Compose test dependency and harness are planned for 11S; visual motion and haptic feel on a device are NOT RUN.

### 11P — Navigation and discoverability
Status: DONE (2026-12-28). No Room change.
- Confirm D4. Default: 5 bottom tabs Home / Habits / Plan / Focus / Social per spec.
- Rename Planner tab label to "Plan" or keep "Planner" (owner choice in 11A).
- Streaks becomes the Habits tab root; no back arrow in tab mode.
- Home top bar actions (Calendar, Review) get visible labels or move to cards with text.
- Keep Review, Analytics, Calendar, Profile, Backup reachable.
- Tests: compile; route constants; update any test that depends on routes.
- Build `v11.13`.
- Implemented: `Tab` now has 5 entries: Home, Habits, Plan, Focus, Social. The Planner tab is labelled "Plan" with route `plan`, and the old `STREAKS_ROUTE` and `Tab.PLANNER` are removed. The Habits tab root is `StreaksScreen` with no back arrow; all Home streak/routine links go to the Habits tab, and the Settings link from the Streaks header stays. Home top bar actions are now labeled pills (`Review`, `Calendar`, `Habits` with the streak count) instead of icon-only circles; the profile avatar stays as the Profile entry, and Review, Analytics, Calendar, Profile, Backup and Settings stay reachable from Home/Profile/Social. New `NavigationTest` (3 tests: tab labels/routes, unique tab routes, secondary routes unique and not tab routes). Android JVM suite **524 tests in 83 suites passed**, lint 0 errors, 22 warnings. APK `dist/phase-11/habitwork-v11.13.apk` (v11.13, versionCode 110014, 21,064,796 bytes, SHA-256 `724c7cb8148df506de3118cbf55462477ae3c82b0d7e2bce647932ff26bfad62`). Visual check of the 5-tab bar and labeled top bar on a phone is NOT RUN.

### 11Q — Strings extraction and localization
- Confirm D6.
- Move hardcoded UI text from Kotlin to `res/values/strings.xml` with `stringResource`/`pluralStringResource`. Batch by screen (Home/Streaks, Planner/Calendar, Focus/Review, Social/Account/Backup/Settings, alarms/dialogs).
- Handle dynamic strings with format args and plurals; keep state-driven text (errors, labels) in the right layer.
- Remove stale `strings.xml` gaps; check `HardcodedText` lint where Compose allows.
- Tests: full JVM suite after each batch. No behavior change.
- Build `v11.14`.
- Implemented in 5 batches: Home/Streaks/Reminders; Planner/Calendar; Focus/Review; Account/Analytics/Backup/Restore/Social/ChallengeDetail/Contacts/Friends/Profile/Settings; `AlarmActivity`, `TimePickerDialog` and notification channels/receivers. Static UI text now uses `res/values/strings.xml` with `stringResource`/`pluralStringResource`; dynamic text uses format args and `<plurals>`, label helpers used only from composables are `@Composable`, snackbar text is hoisted before `LaunchedEffect`, and notification text uses `Context.getString`. Remaining literal strings are non-UI keys, file names, date patterns and validation keywords; ViewModel/state error messages and domain labels (`FocusSessionKind.title`, `ChallengeVisibility.label`) still hold English text. No behavior change expected. Android JVM suite **524 tests in 83 suites passed**, lint 0 errors, 56 warnings (22 `PluralsCandidate`, 12 typography, 22 baseline). APK `dist/phase-11/habitwork-v11.14.apk` (v11.14, versionCode 110015, 21,388,872 bytes, SHA-256 `729e64ba9d6d0fa2842e913cf630b9ca49650ad536c606919edb6ec20a6703`). Visual check of localized layouts on a phone is NOT RUN.

### 11R — Theme tokens and optional light theme
- Move the 113 hardcoded color literals from screens into named tokens (`HabitColors` / screen palette objects).
- Confirm D5. Default: keep dark-only and document it. If light theme is chosen, add `lightColorScheme` and a theme setting.
- Tests: compile and existing suite.
- Build `v11.15`.
- Implemented: D5 confirmed dark-only. `Color.kt` now holds all named tokens: `HabitColors` (Material scheme and status colors), `HabitAccents` (shared accents and content colors on accents), `HabitTints` (dark header panel tints) and `HabitGradients` (reusable gradient pairs). Removed the per-screen private palettes from all 15 screens and replaced every hardcoded `Color(0x...)`, `Color.White` and `Color.Black` in screens and components with tokens; `Color.Transparent` stays inline as an alpha state. Dark-only rule is documented in `docs/UI_UX_GUIDELINES.md` (no light scheme or theme setting). Android JVM suite **524 tests in 83 suites passed** (`auditreport/phase11-11r-test.log`). APK `dist/phase-11/habitwork-v11.15.apk` (v11.15, versionCode 110016, 21,385,004 bytes, SHA-256 `dabd78636f323d5560732cf5a6cd955e8f5fdaa12330747c5a6809ac8cce16a5`). Visual check on a phone is NOT RUN.

### 11S — Release readiness, CI, tests, final audit
Status: DONE. Implemented with explicit Compose 1.6.8 / material3 1.2.1, KSP for Room, release signing hooks and R8, two GitHub Actions workflows, 7 Robolectric Compose UI test classes, full verification and final APK `v11.16`. See `auditreport/PHASE_11_IMPLEMENTATION_AUDIT.md` section 11S for results and NOT RUN items.

## Not in this plan (deferred by request)
- Emulator, device, adb and instrumented test runs.
- Visual review and screenshots.
- Phone alarm, notification, focus and two-phone restore matrix.
- Per-row sync merge, end-to-end encrypted cloud backup, iOS.

## Manual checks to keep on the list for later (NOT RUN for now)
1. Archive and restore a habit; confirm history and reminders behave.
2. Journal delete, confirm and Undo.
3. Confirm Auto Backup does not include the database.
4. Home quick check-in, quick task done, next calendar item, review status.
5. Settings: haptic toggle, reduce motion, quiet hours.
6. Password reset on a second phone, then restore cloud copy.
7. Journal encryption and search after upgrade.
8. Push nudge notification and tap navigation.
9. Motion and haptic feel on check-in, milestone, task done, focus ring.
10. Five-tab navigation on a small screen; delete dialogs fit.
11. Localization text and plurals on one non-English locale.
12. Release APK install over debug? (different signing key, so not over debug).

## Definition of done for Phase 11
- Every slice built an APK and its checks passed.
- No skipped items from the gap review remain open except the device/visual list above.
- `docs/DEVELOPMENT_STATUS.md` has no stale known issues.
- Final audit lists all slices, APKs, test counts, lint result and the NOT RUN list.
