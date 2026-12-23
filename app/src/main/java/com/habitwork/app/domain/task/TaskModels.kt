package com.habitwork.app.domain.task

enum class TaskPriority { NONE, LOW, MEDIUM, HIGH }

enum class TaskRecurrenceKind { NONE, DAILY, WEEKDAYS, EVERY_N_DAYS, MONTHLY, WEEKLY }

enum class TaskEventType { COMPLETED, SKIPPED, DEFERRED, REOPENED, ARCHIVED, UNARCHIVED }
