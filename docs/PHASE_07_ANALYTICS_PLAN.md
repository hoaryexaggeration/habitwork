# Phase 07 — Review, journal, achievements and analytics plan

Branch: `phase-07-analytics` (from the Phase 06 working tree on `phase-06-focus`).

## Owner choices recorded before coding

1. Journal privacy: hide/reveal toggle in the UI, journal stays local only, and
   a setting can hide journal previews. Tests confirm journal text never goes
   into social, task or calendar data.
2. Achievements: computed from real history only. No unlock table and no
   invented unlock dates.
3. Review prompts: editable templates with built-in defaults.
4. Journal shape: several timestamped entries per day.
5. Entry point: separate Analytics screen opened from Home and Profile. The
   five bottom tabs stay the same. Achievements are a section in Analytics.
6. Charts: custom Compose drawing. No chart dependency.

## Schema v8

New tables only. Old tables and rows stay unchanged. No destructive migration.

- `journal_entries`: `id` PK, `dayKey` TEXT (yyyy-MM-dd), `title` TEXT,
  `body` TEXT, `createdAtEpochMillis` INTEGER, `updatedAtEpochMillis` INTEGER,
  `timezoneId` TEXT. Index on `dayKey` and `createdAtEpochMillis`.
- `review_templates`: `id` PK, `name` TEXT, `prompts` TEXT (newline separated),
  `createdAtEpochMillis` INTEGER, `updatedAtEpochMillis` INTEGER.

`MIGRATION_7_8` creates both tables. Default templates are seeded once by the
repository with a stored flag, so fresh installs and migrated databases both
get the defaults and a deleted template does not come back.

## Slices

- **07A — Analytics domain and formulas.** Pure models and calculators for
  range, mood trend, habit completion rate and streak trend, task throughput,
  focus totals, achievements and plain-language formula labels. Unit tests for
  formulas, empty history and incomplete history.
- **07B — Schema v8, journal repository and use cases.** Entities, DAO,
  repository, journal settings repository, migration 7 to 8, v6 and v7 test
  fixtures, migration 6 to 7 and 7 to 8 tests, journal CRUD/search tests,
  template CRUD and apply-template tests, privacy tests.
- **07C — Review and journal UI.** Day navigation, journal entries with add,
  edit, delete and reveal toggle, hidden previews by default, global preview
  setting, history search across journal and review items, template picker and
  template editor.
- **07D — Analytics and achievements UI.** Separate screen with range chips,
  mood trend, habit completion rate, streak trend, task throughput, focus
  totals, achievements list, custom Compose charts, formula labels and empty
  or incomplete-history states. Home and Profile get an Analytics button.
- **07E — Verification, docs and audit.** Full tests, lint, `./build.sh`,
  `auditreport/PHASE_07_IMPLEMENTATION_AUDIT.md`, `auditreport/README.md`,
  `docs/DEVELOPMENT_STATUS.md`.
- **07F — UI beautify pass.** Consistent polish across all main screens, with
  builds after each batch.

## Rules kept

- No `fallbackToDestructiveMigration`.
- Journal content is private and local. No journal text is added to task,
  calendar or ally data.
- Missing data is never filled with guesses. Tasks without a completion date
  are counted separately and labelled.
- Every slice adds tests and a build.
