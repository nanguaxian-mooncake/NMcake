package com.nangua.nmcake.feature.schedule.autorefresh

internal object AutoRefreshFrequency {
    const val SixHourMinutes = 6L * 60L
    const val TwelveHourMinutes = 12L * 60L
    const val DailyMinutes = 24L * 60L
    const val WeeklyMinutes = 7L * DailyMinutes

    fun normalize(minutes: Long): Long = when {
        minutes >= WeeklyMinutes -> WeeklyMinutes
        minutes >= DailyMinutes -> DailyMinutes
        minutes >= TwelveHourMinutes -> TwelveHourMinutes
        else -> SixHourMinutes
    }

    fun selectedIndex(automatic: Boolean, minutes: Long): Int = when {
        !automatic -> 0
        normalize(minutes) == WeeklyMinutes -> 4
        normalize(minutes) == DailyMinutes -> 3
        normalize(minutes) == TwelveHourMinutes -> 2
        else -> 1
    }

    fun minutesForIndex(index: Int): Long = when (index) {
        1 -> SixHourMinutes
        2 -> TwelveHourMinutes
        3 -> DailyMinutes
        4 -> WeeklyMinutes
        else -> DailyMinutes
    }
}
