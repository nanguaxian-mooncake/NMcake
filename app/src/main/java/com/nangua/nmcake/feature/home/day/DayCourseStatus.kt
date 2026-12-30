package com.nangua.nmcake.feature.home.day

import com.nangua.nmcake.domain.schedule.courseEndTime
import com.nangua.nmcake.domain.schedule.courseTimeSegments
import com.nangua.nmcake.domain.schedule.customTimeRangeOrNull
import com.nangua.nmcake.domain.schedule.effectiveArrangementOrNull
import com.nangua.nmcake.domain.schedule.periodRange
import com.nangua.nmcake.model.CourseEntity
import com.nangua.nmcake.domain.schedule.PeriodDayPart
import com.nangua.nmcake.model.ScheduleConfigEntity
import com.nangua.nmcake.model.PeriodEntity
import java.time.LocalDate
import java.time.LocalDateTime

/** Use the displayed occurrence date, including make-up classes and the second day pane. */
internal fun hasDayCourseEnded(
    course: CourseEntity,
    periods: List<PeriodEntity>,
    occurrenceDate: LocalDate,
    now: LocalDateTime
): Boolean {
    if (occurrenceDate != now.toLocalDate()) return false
    val segments = courseTimeSegments(course, periods)
    val wholeCourseClock = course.customPeriodTimes.isNullOrBlank() && course.customTimeRangeOrNull() != null
    if (!wholeCourseClock && course.effectiveArrangementOrNull() == null) {
        val lastPeriod = course.periods.maxOrNull() ?: return false
        // Missing final bells must not turn an earlier, known segment into the course's end.
        if (segments.none { it.index == lastPeriod }) return false
    }
    return segments.maxOfOrNull { it.end }?.let { !now.toLocalTime().isBefore(it) } == true
}

internal fun shouldShowSecondaryDay(
    displayDayCount: Int,
    targetDate: LocalDate,
    now: LocalDateTime,
    dayCourses: List<CourseEntity>,
    periods: List<PeriodEntity>
): Boolean {
    if (displayDayCount >= 2) return true
    if (displayDayCount != 1 || targetDate != now.toLocalDate()) return false
    if (dayCourses.isEmpty()) return true
    val lastCourseEnd = dayCourses.mapNotNull { courseEndTime(it, periods) }.maxOrNull()
        ?: return false
    return !now.toLocalTime().isBefore(lastCourseEnd)
}

internal fun shouldRenderSecondaryDay(
    displayDayCount: Int,
    secondaryCourses: List<CourseEntity>
): Boolean = displayDayCount >= 2 || secondaryCourses.isNotEmpty()

internal fun courseDayPart(
    config: ScheduleConfigEntity,
    course: CourseEntity
): PeriodDayPart? {
    val firstPeriod = course.periods.minOrNull() ?: return null
    return PeriodDayPart.entries.firstOrNull { firstPeriod in config.periodRange(it) }
}

/** Every course must remain reachable even when its periods have no configured day part. */
internal fun groupDayCourses(
    config: ScheduleConfigEntity,
    courses: List<CourseEntity>
): List<Pair<PeriodDayPart?, List<CourseEntity>>> {
    val byPart = courses.groupBy { courseDayPart(config, it) }
    return (PeriodDayPart.entries + null).mapNotNull { part ->
        byPart[part]?.let { part to it }
    }
}
