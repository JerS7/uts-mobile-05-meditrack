package com.example.meditrack.reminders

import java.util.Calendar
import java.util.TimeZone

/**
 * Next occurrence in local wall-clock time, supporting one-time, daily, and selected-weekdays
 * schedules (for example twice a week on Monday and Thursday).
 */
fun nextReminderTime(
    hour: Int,
    minute: Int,
    now: Long = System.currentTimeMillis(),
    zone: TimeZone = TimeZone.getDefault(),
    repeat: ReminderRepeat = ReminderRepeat.DAILY,
    daysMask: Int = WeekdayBit.ALL_DAYS_MASK,
): Long {
    require(hour in 0..23 && minute in 0..59)
    val effectiveMask = if (repeat == ReminderRepeat.WEEKLY) {
        (daysMask and WeekdayBit.ALL_DAYS_MASK).also {
            require(it != 0) { "Weekly reminder must select at least one day" }
        }
    } else {
        WeekdayBit.ALL_DAYS_MASK
    }
    val calendar = Calendar.getInstance(zone).apply {
        timeInMillis = now
        set(Calendar.HOUR_OF_DAY, hour)
        set(Calendar.MINUTE, minute)
        set(Calendar.SECOND, 0)
        set(Calendar.MILLISECOND, 0)
        while (timeInMillis <= now || !WeekdayBit.isSelected(effectiveMask, WeekdayBit.fromCalendarDay(get(Calendar.DAY_OF_WEEK)))) {
            add(Calendar.DAY_OF_YEAR, 1)
            set(Calendar.HOUR_OF_DAY, hour)
            set(Calendar.MINUTE, minute)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
    }
    return calendar.timeInMillis
}
