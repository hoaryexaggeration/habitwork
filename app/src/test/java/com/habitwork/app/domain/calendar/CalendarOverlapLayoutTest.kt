package com.habitwork.app.domain.calendar

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class CalendarOverlapLayoutTest {

    private fun block(
        key: String,
        startDayKey: String,
        startHour: Int,
        startMinute: Int,
        endDayKey: String = startDayKey,
        endHour: Int,
        endMinute: Int,
        allDay: Boolean = false,
        itemType: CalendarItemType = CalendarItemType.EVENT,
    ): CalendarItem = CalendarItem(
        key = key,
        itemType = itemType,
        title = key,
        startDayKey = startDayKey,
        startHour = if (allDay) null else startHour,
        startMinute = if (allDay) null else startMinute,
        endDayKey = endDayKey,
        endHour = if (allDay) null else endHour,
        endMinute = if (allDay) null else endMinute,
        allDay = allDay,
    )

    @Test
    fun nonOverlappingBlocksUseFullWidth() {
        val items = listOf(
            block("a", "2026-12-20", 9, 0, endHour = 10, endMinute = 0),
            block("b", "2026-12-20", 10, 0, endHour = 11, endMinute = 0),
        )
        val laidOut = CalendarOverlapLayout.layout(items, "2026-12-20")
        assertEquals(2, laidOut.size)
        assertTrue(laidOut.all { it.column == 0 && it.columnCount == 1 })
    }

    @Test
    fun twoOverlappingBlocksGetTwoColumns() {
        val items = listOf(
            block("a", "2026-12-20", 9, 0, endHour = 10, endMinute = 0),
            block("b", "2026-12-20", 9, 30, endHour = 10, endMinute = 30),
        )
        val laidOut = CalendarOverlapLayout.layout(items, "2026-12-20")
        assertEquals(listOf(0, 1), laidOut.map { it.column })
        assertEquals(listOf(2, 2), laidOut.map { it.columnCount })
    }

    @Test
    fun threeOverlappingBlocksGetThreeColumns() {
        val items = listOf(
            block("a", "2026-12-20", 9, 0, endHour = 10, endMinute = 0),
            block("b", "2026-12-20", 9, 15, endHour = 10, endMinute = 15),
            block("c", "2026-12-20", 9, 30, endHour = 10, endMinute = 30),
        )
        val laidOut = CalendarOverlapLayout.layout(items, "2026-12-20")
        assertEquals(listOf(0, 1, 2), laidOut.map { it.column })
        assertEquals(listOf(3, 3, 3), laidOut.map { it.columnCount })
    }

    @Test
    fun chainedBlocksReuseFreeColumns() {
        val items = listOf(
            block("a", "2026-12-20", 9, 0, endHour = 10, endMinute = 0),
            block("b", "2026-12-20", 9, 30, endHour = 10, endMinute = 30),
            block("c", "2026-12-20", 10, 0, endHour = 11, endMinute = 0),
        )
        val laidOut = CalendarOverlapLayout.layout(items, "2026-12-20")
        assertEquals(listOf("a", "b", "c"), laidOut.map { it.item.key })
        assertEquals(listOf(0, 1, 0), laidOut.map { it.column })
        assertEquals(listOf(2, 2, 2), laidOut.map { it.columnCount })
    }

    @Test
    fun allDayTasksAndHabitsAreExcluded() {
        val items = listOf(
            block("all-day", "2026-12-20", 0, 0, endHour = 0, endMinute = 0, allDay = true),
            CalendarItem(
                key = "task-1",
                itemType = CalendarItemType.TASK,
                title = "Task",
                startDayKey = "2026-12-20",
                startHour = 9,
                startMinute = 0,
                endDayKey = "2026-12-20",
                endHour = 9,
                endMinute = 0,
            ),
            CalendarItem(
                key = "habit-1",
                itemType = CalendarItemType.HABIT,
                title = "Habit",
                startDayKey = "2026-12-20",
                startHour = 9,
                startMinute = 0,
                endDayKey = "2026-12-20",
                endHour = 9,
                endMinute = 30,
            ),
        )
        assertTrue(CalendarOverlapLayout.layout(items, "2026-12-20").isEmpty())
    }

    @Test
    fun multiDayBlockIsClampedToTheDay() {
        val items = listOf(
            block("night", "2026-12-19", 22, 0, endDayKey = "2026-12-20", endHour = 2, endMinute = 0),
            block("early", "2026-12-20", 1, 0, endHour = 3, endMinute = 0),
        )
        val laidOut = CalendarOverlapLayout.layout(items, "2026-12-20")
        assertEquals(2, laidOut.size)
        assertEquals(listOf(0, 1), laidOut.map { it.column })
        assertEquals(listOf(2, 2), laidOut.map { it.columnCount })
    }

    @Test
    fun zeroLengthBlockDoesNotCrash() {
        val items = listOf(
            block("point", "2026-12-20", 10, 0, endHour = 10, endMinute = 0),
        )
        val laidOut = CalendarOverlapLayout.layout(items, "2026-12-20")
        assertEquals(1, laidOut.size)
        assertEquals(0, laidOut[0].column)
        assertEquals(1, laidOut[0].columnCount)
    }

    @Test
    fun blockFromAnotherDayIsIgnored() {
        val items = listOf(
            block("other", "2026-12-21", 9, 0, endHour = 10, endMinute = 0),
        )
        assertTrue(CalendarOverlapLayout.layout(items, "2026-12-20").isEmpty())
    }
}
