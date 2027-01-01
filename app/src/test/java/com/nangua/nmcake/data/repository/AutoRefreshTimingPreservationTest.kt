package com.nangua.nmcake.data.repository

import com.nangua.nmcake.CourseEntity
import com.nangua.nmcake.ImportDraft
import com.nangua.nmcake.PeriodEntity
import com.nangua.nmcake.WeekParity
import com.nangua.nmcake.defaultConfig
import com.nangua.nmcake.defaultPeriods
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test
import com.nangua.nmcake.domain.schedule.preserveTimingForAutoRefresh

class AutoRefreshTimingPreservationTest {
    private val currentPeriods = listOf(
        PeriodEntity(1, "08:30", "09:15", 1),
        PeriodEntity(2, "09:25", "10:10", 1)
    )

    private fun course(period: Int) = CourseEntity(
        name = "课程", teacher = null, location = null, weekday = 1,
        periods = listOf(period), weeks = listOf(1), weekParity = WeekParity.ALL, note = null
    )

    @Test
    fun refreshKeepsUserTimesAndSchemesWhileUpdatingTerm() {
        val current = defaultConfig().copy(
            totalWeeks = 16, currentWeek = 6, termStartDate = "2025-09-08",
            autoCurrentWeek = false, classDurationMinutes = 50, breakDurationMinutes = 5
        )
        val fetched = ImportDraft(
            config = current.copy(totalWeeks = 20, termStartDate = null,
                autoCurrentWeek = true, classDurationMinutes = 45, breakDurationMinutes = 10),
            periods = defaultPeriods(),
            courses = listOf(course(1))
        )

        val result = preserveTimingForAutoRefresh(current, currentPeriods, fetched)

        assertEquals(currentPeriods, result.periods)
        assertEquals(20, result.config.totalWeeks)
        assertEquals(6, result.config.currentWeek)
        assertEquals("2025-09-08", result.config.termStartDate)
        assertEquals(false, result.config.autoCurrentWeek)
        assertEquals(50, result.config.classDurationMinutes)
        assertEquals(5, result.config.breakDurationMinutes)
    }

    @Test
    fun newSectionRetainsImportedSourceWithoutReplacingTheSelectedScheme() {
        val current = defaultConfig()
        val fetched = ImportDraft(current, defaultPeriods(), listOf(course(3)))

        val result = preserveTimingForAutoRefresh(current, currentPeriods, fetched)
        assertEquals(currentPeriods, result.periods)
        assertEquals(listOf(3), result.courses.single().periods)
        assertEquals("3,${fetched.periods[2].startTime}-${fetched.periods[2].endTime}", result.courses.single().originalPeriodTimes)
    }

    @Test
    fun importedSchoolBellsReplaceTheOldGrid() {
        val current = defaultConfig()
        val schoolPeriods = listOf(
            PeriodEntity(1, "08:20", "09:05", 1),
            PeriodEntity(2, "09:15", "10:00", 1),
            PeriodEntity(3, "10:20", "11:05", 1)
        )
        val fetched = ImportDraft(current, schoolPeriods, listOf(course(1).copy(scheduleId = 1)))

        val result = preserveTimingForAutoRefresh(current, defaultPeriods(), fetched)

        assertEquals(schoolPeriods, result.periods)
        assertEquals("1,08:20-09:05", result.courses.single().originalPeriodTimes)
        assertEquals("08:20", result.courses.single().customStartTime)
    }

    @Test
    fun selectedComboGridIsNotReplacedByFetchedBells() {
        val current = defaultConfig().copy(activeTimetableComboId = 7L)
        val schoolPeriods = listOf(
            PeriodEntity(1, "08:20", "09:05", 1),
            PeriodEntity(2, "09:15", "10:00", 1)
        )
        val fetched = ImportDraft(current, schoolPeriods, listOf(course(1).copy(scheduleId = 1)))

        val result = preserveTimingForAutoRefresh(current, currentPeriods, fetched)

        assertEquals(currentPeriods, result.periods)
    }
}
