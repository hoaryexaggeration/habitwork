package com.habitwork.app.domain.calendar

/**
 * Side-by-side column layout for timed event and time-block items on one day.
 * All-day items, tasks and habit reminders are not laid out here.
 */
object CalendarOverlapLayout {

    data class PositionedItem(
        val item: CalendarItem,
        val column: Int,
        val columnCount: Int,
    )

    fun layout(items: List<CalendarItem>, dayKey: String): List<PositionedItem> {
        val blocks = items.mapNotNull { item ->
            if (!item.isBlock || item.allDay) return@mapNotNull null
            val startMinute = startMinuteOnDay(item, dayKey) ?: return@mapNotNull null
            val endMinute = endMinuteOnDay(item, dayKey) ?: return@mapNotNull null
            val safeEnd = if (endMinute > startMinute) {
                endMinute
            } else {
                minOf(1440, startMinute + 1)
            }
            Block(item, startMinute, safeEnd)
        }.sortedWith(
            compareBy<Block>(
                { it.startMinute },
                { -it.endMinute },
                { it.item.key },
            )
        )

        val positioned = mutableMapOf<String, PositionedItem>()
        var index = 0
        while (index < blocks.size) {
            val cluster = mutableListOf<Block>()
            var clusterEnd = blocks[index].endMinute
            cluster.add(blocks[index])
            var next = index + 1
            while (next < blocks.size && blocks[next].startMinute < clusterEnd) {
                cluster.add(blocks[next])
                if (blocks[next].endMinute > clusterEnd) clusterEnd = blocks[next].endMinute
                next++
            }
            val columnEnds = mutableListOf<Int>()
            for (block in cluster) {
                var column = -1
                for (candidate in columnEnds.indices) {
                    if (columnEnds[candidate] <= block.startMinute) {
                        column = candidate
                        break
                    }
                }
                if (column == -1) {
                    columnEnds.add(block.endMinute)
                    column = columnEnds.size - 1
                } else {
                    columnEnds[column] = block.endMinute
                }
                positioned[block.item.key] = PositionedItem(
                    item = block.item,
                    column = column,
                    columnCount = 0,
                )
            }
            val columnCount = columnEnds.size
            for (block in cluster) {
                val current = positioned.getValue(block.item.key)
                positioned[block.item.key] = current.copy(columnCount = columnCount)
            }
            index = next
        }
        return blocks.map { positioned.getValue(it.item.key) }
    }

    private fun startMinuteOnDay(item: CalendarItem, dayKey: String): Int? {
        if (item.startDayKey > dayKey || item.endDayKey < dayKey) return null
        if (item.startDayKey < dayKey) return 0
        val hour = item.startHour ?: return null
        val minute = item.startMinute ?: return null
        return hour * 60 + minute
    }

    private fun endMinuteOnDay(item: CalendarItem, dayKey: String): Int? {
        if (item.startDayKey > dayKey || item.endDayKey < dayKey) return null
        if (item.endDayKey > dayKey) return 1440
        val hour = item.endHour ?: return null
        val minute = item.endMinute ?: return null
        return hour * 60 + minute
    }

    private data class Block(
        val item: CalendarItem,
        val startMinute: Int,
        val endMinute: Int,
    )
}
