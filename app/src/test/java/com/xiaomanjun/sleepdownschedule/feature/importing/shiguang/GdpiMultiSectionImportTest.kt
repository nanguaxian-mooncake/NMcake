package com.xiaomanjun.sleepdownschedule.feature.importing.shiguang

import com.xiaomanjun.sleepdownschedule.PeriodEntity
import com.xiaomanjun.sleepdownschedule.defaultConfig
import com.xiaomanjun.sleepdownschedule.domain.schedule.displayPeriodIndices
import com.xiaomanjun.sleepdownschedule.domain.schedule.projectCourseArrangement
import com.xiaomanjun.sleepdownschedule.domain.schedule.withCompatiblePeriodGrid
import org.junit.Assert.assertEquals
import org.junit.Test

/** GDPI adapter payload: every multi-section course must keep its whole range in preview and grid. */
class GdpiMultiSectionImportTest {
    private val gdpiPeriods = listOf(
        PeriodEntity(1, "08:40", "09:20"),
        PeriodEntity(2, "09:30", "10:10"),
        PeriodEntity(3, "10:25", "11:05"),
        PeriodEntity(4, "11:15", "11:55"),
        PeriodEntity(5, "14:30", "15:10"),
        PeriodEntity(6, "15:20", "16:00"),
        PeriodEntity(7, "16:15", "16:55"),
        PeriodEntity(8, "17:05", "17:45"),
        PeriodEntity(9, "18:30", "19:10"),
        PeriodEntity(10, "19:50", "20:30")
    )

    private val timeSlotsJson = gdpiPeriods.joinToString(",", "[", "]") { slot ->
        """{"number":${slot.periodIndex},"startTime":"${slot.startTime}","endTime":"${slot.endTime}"}"""
    }

    @Test
    fun gdpiMultiSectionCoursesKeepTheirWholeRange() {
        val session = ShiguangImportSession()
        session.begin(defaultConfig(), gdpiPeriods, allowImportedBellTimes = true)
        session.stageTimeSlots(timeSlotsJson)
        session.stageCourseConfig(
            """{"semesterStartDate":"2026-09-03","semesterTotalWeeks":21,
                "defaultClassDuration":40,"defaultBreakDuration":10,"firstDayOfWeek":1}"""
        )
        session.stageCourses(
            """[
                {"name":"毛泽东思想和中国特色社会主义理论体系概论","teacher":"李斌","position":"A303","day":1,"startSection":1,"endSection":2,"weeks":[2,3,4,5,6,8,9,10,11,12,13,14,15,16,17,18]},
                {"name":"python程序设计","teacher":"薛云兰","position":"E402","day":4,"startSection":1,"endSection":4,"weeks":[2,5,6,7,8,9,10,11,12,13,14,15,16,17,18]},
                {"name":"软件测试基础","teacher":"","position":"E202","day":1,"startSection":3,"endSection":4,"weeks":[5,6,7,8,9,10,11,12,13,14,15,16,17,18]},
                {"name":"软件测试基础","teacher":"","position":"E202","day":2,"startSection":7,"endSection":8,"weeks":[5,7,9,11,13,15,17,8,9,10,11,12,13,14,15,16,17,18]},
                {"name":"艺术欣赏(公共艺术)","teacher":"","position":"A104","day":1,"startSection":5,"endSection":6,"weeks":[2,3,4,5,6,7,8,9,10,11,12,13,14,15,16,17,18]},
                {"name":"数据结构","teacher":"","position":"","day":3,"startSection":5,"endSection":8,"weeks":[4,5,7,8,9,10,11,12,14,15,16]},
                {"name":"数据结构","teacher":"","position":"","day":3,"startSection":7,"endSection":8,"weeks":[3]}
            ]"""
        )

        val draft = session.complete().withCompatiblePeriodGrid()
        val expected = mapOf(
            "毛泽东思想和中国特色社会主义理论体系概论" to listOf(1, 2),
            "python程序设计" to listOf(1, 2, 3, 4),
            "艺术欣赏(公共艺术)" to listOf(5, 6)
        )
        draft.courses.forEach { course ->
            expected[course.name]?.let { assertEquals("${course.name} periods", it, course.periods) }
            assertEquals(
                "${course.name} weekday ${course.weekday} grid",
                course.periods,
                projectCourseArrangement(course, draft.config, draft.periods).displayPeriodIndices()
            )
        }
        val softwareTest = draft.courses.filter { it.name == "软件测试基础" }.map { it.weekday to it.periods }.toSet()
        assertEquals(setOf(1 to listOf(3, 4), 2 to listOf(7, 8)), softwareTest)
        val dataStructure = draft.courses.filter { it.name == "数据结构" }.map { it.periods }.toSet()
        assertEquals(setOf(listOf(5, 6, 7, 8), listOf(7, 8)), dataStructure)
    }
}
