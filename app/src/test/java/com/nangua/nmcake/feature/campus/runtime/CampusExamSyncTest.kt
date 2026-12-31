package com.nangua.nmcake.feature.campus.runtime

import com.nangua.nmcake.CourseItemType
import com.nangua.nmcake.PeriodEntity
import com.nangua.nmcake.defaultConfig
import com.nangua.nmcake.domain.campus.CampusCreditsCalculator
import com.nangua.nmcake.domain.campus.CampusExamEntry
import com.nangua.nmcake.domain.campus.CampusRecord
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class CampusExamSyncTest {
    @Test
    fun mapsCampusExamToHomeScheduleWithItemTypeAndExternalKey() {
        val config = defaultConfig().copy(
            id = 3,
            totalWeeks = 20,
            termStartDate = "2026-03-02", // Monday, week 1
        )
        val periods = listOf(
            PeriodEntity(1, "08:00", "08:45", 3),
            PeriodEntity(2, "08:55", "09:40", 3),
            PeriodEntity(3, "10:00", "10:45", 3),
            PeriodEntity(4, "10:55", "11:40", 3),
        )
        val entries = listOf(
            CampusExamEntry(
                id = "ex_math",
                title = "高等数学",
                date = "2026-03-11", // Wednesday, week 2
                startTime = "09:00",
                endTime = "11:00",
                location = "32-201",
                seat = "15",
                note = "期末考试",
            ),
            CampusExamEntry(
                id = "ex_old",
                title = "过期考试",
                date = "2026-02-01", // before term start
                startTime = "09:00",
                endTime = "11:00",
                location = "10-101",
                seat = "",
                note = "",
            ),
        )

        val mapped = mapCampusExamsToCourses("demo_pack", entries, config, periods)
        assertEquals(1, mapped.size)
        val exam = mapped.single()
        assertEquals("高等数学", exam.name)
        assertEquals(CourseItemType.EXAM, exam.itemType)
        assertNull(exam.teacher)
        assertEquals("32-201 · 15座", exam.location)
        assertEquals(3, exam.weekday)
        assertEquals(listOf(2), exam.weeks)
        assertEquals(listOf(2, 3, 4), exam.periods)
        assertEquals("09:00", exam.customStartTime)
        assertEquals("11:00", exam.customEndTime)
        assertEquals("campus_exam:demo_pack:default:2026-03-11:ex_math", exam.externalKey)
        assertEquals(3, exam.scheduleId)
    }

    @Test
    fun examKeysBindAccountAndDateAndWeekGridUsesTheTermStartDate() {
        val config = defaultConfig().copy(
            id = 3,
            totalWeeks = 20,
            termStartDate = "2026-03-02",
            autoCurrentWeek = false,
        )
        val periods = listOf(PeriodEntity(1, "08:00", "08:45", 3))
        val entry = CampusExamEntry(
            id = "ex_1",
            title = "大学英语",
            date = "2026-03-05",
            startTime = "09:00",
            endTime = "",
            location = "",
            seat = "",
            note = "",
        )
        val mapped = mapCampusExamsToCourses("demo_pack", listOf(entry), config, periods, accountKey = "acc123")
        val exam = mapped.single()
        assertEquals(listOf(1), exam.weeks)
        assertEquals(4, exam.weekday)
        assertEquals("campus_exam:demo_pack:acc123:2026-03-05:ex_1", exam.externalKey)
        // A single clock is kept as the start; the end is not invented.
        assertNull(exam.customStartTime)
        assertNull(exam.customEndTime)
        assertEquals(listOf(1), exam.periods)
        // Weeks beyond totalWeeks are not synced.
        val farExam = entry.copy(id = "ex_far", date = "2026-12-01")
        assertEquals(0, mapCampusExamsToCourses("demo_pack", listOf(farExam), config, periods).size)
        // Account hashing is stable and never exposes credentials.
        val key = campusExamAccountKey(mapOf("username" to "2024001", "password" to "secret"))
        assertEquals(key, campusExamAccountKey(mapOf("password" to "secret", "username" to "2024001")))
        assertEquals(false, key.contains("secret"))
        assertEquals("default", campusExamAccountKey(emptyMap()))
    }

    @Test
    fun weightedGpaAndAverageScoreComputeProperly() {
        val records = listOf(
            CampusRecord("数据结构", fields = mapOf("score" to "94", "gpa" to "4.0", "credits" to "4")),
            CampusRecord("线性代数", fields = mapOf("score" to "86", "gpa" to "3.6", "credits" to "2")),
        )
        val gpa = CampusCreditsCalculator.weightedGpa(records)!!
        val avg = CampusCreditsCalculator.averageScore(records)!!
        assertEquals((4.0 * 4 + 3.6 * 2) / 6.0, gpa, 1e-6)
        assertEquals((94.0 * 4 + 86.0 * 2) / 6.0, avg, 1e-6)
    }
}
