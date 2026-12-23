package com.habitwork.app.domain.calendar

import java.time.DayOfWeek
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class CalendarItemProjectorTest {

    @Test
    fun timedTaskBecomesTimedItem() {
        val tasks = listOf(
            CalendarTaskInput(
                id = 1,
                title = "Pay bill",
                dayKey = "2026-12-20",
                hour = 14,
                minute = 30,
                listName = "Home",
            )
        )
        val items = CalendarItemProjector.itemsFromTasks(tasks, "2026-12-18", "2026-12-20")
        assertEquals(1, items.size)
        assertEquals(CalendarItemType.TASK, items[0].itemType)
        assertFalse(items[0].allDay)
        assertEquals(14, items[0].startHour)
        assertEquals(30, items[0].startMinute)
        assertEquals("Home", items[0].listName)
    }

    @Test
    fun taskWithoutTimeBecomesAllDayItem() {
        val tasks = listOf(CalendarTaskInput(id = 2, title = "Clean", dayKey = "2026-12-20"))
        val items = CalendarItemProjector.itemsFromTasks(tasks, "2026-12-18", "2026-12-20")
        assertEquals(1, items.size)
        assertTrue(items[0].allDay)
        assertNull(items[0].startHour)
    }

    @Test
    fun archivedAndOutOfRangeTasksAreExcluded() {
        val tasks = listOf(
            CalendarTaskInput(id = 1, title = "Archived", dayKey = "2026-12-20", archived = true),
            CalendarTaskInput(id = 2, title = "Later", dayKey = "2026-12-25"),
            CalendarTaskInput(id = 3, title = "Shown", dayKey = "2026-12-20"),
        )
        val items = CalendarItemProjector.itemsFromTasks(tasks, "2026-12-18", "2026-12-20")
        assertEquals(listOf("Shown"), items.map { it.title })
    }

    @Test
    fun habitReminderRepeatsDailyAndHonorsWeekdays() {
        val daily = CalendarHabitInput(reminderId = 1, habitId = 10, title = "Stretch", hour = 8, minute = 0)
        val weekdaysOnly = CalendarHabitInput(
            reminderId = 2,
            habitId = 11,
            title = "Gym",
            hour = 18,
            minute = 0,
            weekdays = setOf(DayOfWeek.MONDAY, DayOfWeek.WEDNESDAY),
        )
        // 2026-12-18 Friday, 2026-12-19 Saturday, 2026-12-21 Monday.
        val items = CalendarItemProjector.itemsFromHabitReminders(
            listOf(daily, weekdaysOnly),
            "2026-12-18",
            "2026-12-21",
        )
        assertEquals(4, items.count { it.title == "Stretch" })
        assertEquals(listOf("2026-12-21"), items.filter { it.title == "Gym" }.map { it.startDayKey })
    }

    @Test
    fun disabledHabitReminderIsExcluded() {
        val habits = listOf(
            CalendarHabitInput(
                reminderId = 1,
                habitId = 10,
                title = "Off",
                hour = 8,
                minute = 0,
                enabled = false,
            )
        )
        assertTrue(
            CalendarItemProjector.itemsFromHabitReminders(habits, "2026-12-18", "2026-12-20").isEmpty()
        )
    }

    @Test
    fun habitReminderPastMidnightKeepsValidEnd() {
        val habits = listOf(
            CalendarHabitInput(reminderId = 1, habitId = 10, title = "Late", hour = 23, minute = 45)
        )
        val items = CalendarItemProjector.itemsFromHabitReminders(habits, "2026-12-20", "2026-12-20")
        assertEquals(1, items.size)
        assertEquals("2026-12-20", items[0].startDayKey)
        assertEquals(23, items[0].startHour)
        assertEquals(45, items[0].startMinute)
        assertEquals("2026-12-21", items[0].endDayKey)
        assertEquals(0, items[0].endHour)
        assertEquals(15, items[0].endMinute)
    }

    @Test
    fun linkedTaskTitleIsAttachedToEventOccurrence() {
        val event = CalendarEvent(
            id = 5,
            title = "Work on report",
            startDayKey = "2026-12-20",
            startHour = 10,
            startMinute = 0,
            endDayKey = "2026-12-20",
            endHour = 11,
            endMinute = 0,
            timezoneId = "UTC",
            taskId = 42,
        )
        val occurrences = CalendarOccurrenceExpander.expand(
            event,
            "2026-12-20",
            "2026-12-20",
            java.time.ZoneId.of("UTC"),
        )
        val items = CalendarItemProjector.itemsFromOccurrences(occurrences, mapOf(42L to "Report"))
        assertEquals(1, items.size)
        assertEquals(42L, items[0].taskId)
        assertEquals("Report", items[0].linkedTaskTitle)
    }

    @Test
    fun multiDayItemCoversEachDayInSpan() {
        val item = CalendarItem(
            key = "event-1",
            itemType = CalendarItemType.EVENT,
            title = "Trip",
            startDayKey = "2026-12-30",
            endDayKey = "2027-01-02",
            allDay = true,
        )
        assertTrue(item.spansMultipleDays)
        assertEquals(
            listOf("2026-12-30", "2026-12-31", "2027-01-01", "2027-01-02"),
            item.coveredDayKeys(),
        )
        assertTrue(item.coversDay("2026-12-31"))
        assertTrue(item.coversDay("2027-01-02"))
        assertFalse(item.coversDay("2026-12-29"))
        assertFalse(item.coversDay("2027-01-03"))
    }

    @Test
    fun singleDayItemCoversOnlyItsDay() {
        val item = CalendarItem(
            key = "task-1",
            itemType = CalendarItemType.TASK,
            title = "Pay bill",
            startDayKey = "2026-12-20",
            endDayKey = "2026-12-20",
        )
        assertFalse(item.spansMultipleDays)
        assertEquals(listOf("2026-12-20"), item.coveredDayKeys())
        assertTrue(item.coversDay("2026-12-20"))
        assertFalse(item.coversDay("2026-12-21"))
    }

    @Test
    fun projectMergesDistinctTypesInTimeOrder() {
        val event = CalendarEvent(
            id = 1,
            title = "Meeting",
            startDayKey = "2026-12-20",
            startHour = 10,
            startMinute = 0,
            endDayKey = "2026-12-20",
            endHour = 11,
            endMinute = 0,
            timezoneId = "UTC",
        )
        val occurrences = CalendarOccurrenceExpander.expand(
            event,
            "2026-12-20",
            "2026-12-20",
            java.time.ZoneId.of("UTC"),
        )
        val tasks = listOf(CalendarTaskInput(id = 1, title = "Task", dayKey = "2026-12-20", hour = 9, minute = 0))
        val habits = listOf(CalendarHabitInput(reminderId = 1, habitId = 1, title = "Habit", hour = 8, minute = 0))
        val items = CalendarItemProjector.project(
            occurrences = occurrences,
            tasks = tasks,
            habitReminders = habits,
            rangeStartDayKey = "2026-12-20",
            rangeEndDayKey = "2026-12-20",
        )
        assertEquals(listOf("Habit", "Task", "Meeting"), items.map { it.title })
        assertEquals(
            listOf(CalendarItemType.HABIT, CalendarItemType.TASK, CalendarItemType.EVENT),
            items.map { it.itemType },
        )
    }
}
