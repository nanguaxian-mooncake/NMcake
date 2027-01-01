package com.nangua.nmcake.domain.schedule

import com.nangua.nmcake.model.PeriodEntity
import com.nangua.nmcake.model.ScheduleConfigEntity
import com.nangua.nmcake.model.ImportDraft
import com.nangua.nmcake.model.WeekParity
import com.nangua.nmcake.model.ImportedTimetablePlan
import com.nangua.nmcake.model.defaultPeriods

internal fun normalizedFetchedPeriods(periods: List<PeriodEntity>, scheduleId: Int): List<PeriodEntity> =
    periods.filter { it.periodIndex > 0 }
        .distinctBy { it.periodIndex }
        .sortedBy { it.periodIndex }
        .map { it.copy(scheduleId = scheduleId) }

/**
 * Adopt the imported timetable's own bells when they are a real school timetable rather than
 * the app default or the current scheme echoed back. Date-rule combos stay user-managed.
 */
internal fun shouldAdoptFetchedPeriods(
    currentConfig: ScheduleConfigEntity,
    currentPeriods: List<PeriodEntity>,
    fetched: ImportDraft,
    fetchedPeriods: List<PeriodEntity>,
): Boolean = fetchedPeriods.isNotEmpty() &&
    currentConfig.activeTimetableComboId == null &&
    fetched.timetablePlan.dateTimetables.isEmpty() &&
    fetchedPeriods != currentPeriods.sortedBy { it.periodIndex } &&
    fetchedPeriods != defaultPeriods(currentConfig.id)

internal fun preserveTimingForAutoRefresh(
    currentConfig: ScheduleConfigEntity,
    currentPeriods: List<PeriodEntity>,
    fetched: ImportDraft
): ImportDraft {
    require(currentPeriods.isNotEmpty()) { "当前课表没有作息节次，请手动导入并核对作息" }
    val preview = fetched.timingPreviewState()
    val courses = fetched.courses.flatMap { value ->
        val source = captureOriginalPeriodTimes(value, fetched.periods)
        val byClock = source.weeks.filter { parityMatches(source.weekParity,it) }.groupBy { week ->
            val date = scheduleWeekStartDate(fetched.config,week).plusDays(scheduleWeekdayOffset(fetched.config,source.weekday))
            val actual = resolveCourseOccurrence(source,preview.config,preview.periods,preview.timetableCatalog,date)
            require(actual.reviewReason == null) { actual.reviewReason.orEmpty() }
            actual.segments
        }
        byClock.map { (times,weeks) ->
            val old = courseTimeSegments(source.copy(independentPeriodSchemeId=null),currentPeriods)
            if (source.independentPeriodSchemeId == null && times == old && fetched.timetablePlan.dateTimetables.isEmpty())
                source.copy(weeks=weeks,weekParity=WeekParity.ALL)
            else source.copy(weeks=weeks,weekParity=WeekParity.ALL,independentPeriodSchemeId=null,
                customStartTime=times.minOf { it.start }.toString(),customEndTime=times.maxOf { it.end }.toString(),
                customPeriodTimes=encodeCoursePeriodTimes(times).takeIf { source.periods.isNotEmpty() &&
                    !(source.customPeriodTimes.isNullOrBlank() && source.customStartTime != null) })
        }
    }
    val fetchedPeriods = normalizedFetchedPeriods(fetched.periods, currentConfig.id)
    val adoptPeriods = shouldAdoptFetchedPeriods(currentConfig, currentPeriods, fetched, fetchedPeriods)
    val updatedConfig = currentConfig.copy(totalWeeks=fetched.config.totalWeeks,
        currentWeek=currentConfig.currentWeek.coerceIn(1,fetched.config.totalWeeks),
        termStartDate=fetched.config.termStartDate ?: currentConfig.termStartDate)
    return fetched.copy(courses=courses,
        config=if (adoptPeriods) updatedConfig.withPeriodCounts(fetchedPeriods) else updatedConfig,
        periods=if (adoptPeriods) fetchedPeriods else currentPeriods,
        timetablePlan=ImportedTimetablePlan())
}
