package com.nangua.nmcake.domain.schedule

import com.nangua.nmcake.model.CourseEntity
import com.nangua.nmcake.model.WeekParity
import com.nangua.nmcake.model.defaultConfig
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ScheduleNoticeAdjustmentTest {
    private val config = defaultConfig().copy(totalWeeks = 20, termStartDate = "2026-09-07")

    private fun course(
        name: String,
        teacher: String,
        location: String,
        weekday: Int,
        periods: List<Int>,
        weeks: List<Int> = (1..16).toList(),
    ) = CourseEntity(
        name = name,
        teacher = teacher,
        location = location,
        weekday = weekday,
        periods = periods,
        weeks = weeks,
        weekParity = WeekParity.ALL,
        note = null,
    )

    private fun notice(id: String, time: String, text: String) = ScheduleNotice(id, time, text)

    private val moveText = "调课提醒:李炳武老师于第4周星期二第7-8节在E202上的软件测试基础课程调课到由李炳武老师在第8周星期四第7-8节E205上课，请各位同学相互告知！"
    private val cancelText = "停课提醒:原定宋波老师在第9周星期四第5-6节于体育馆主馆上的思政课实践教学(走在前列的广东实践)课程停上，请各位同学相互告知！"
    private val rangeText = "调课提醒:薛云兰老师于第3-4周星期四第1-4节在E402上的python程序设计课程调课到由薛云兰老师在第6-7周星期五第1-4节E503B上课，请各位同学相互告知！"
    private val substituteText = "调课提醒:邹国霞老师于第18周星期三第5-6节在E503B上的网页制作技术课程调课到由杨远冬老师在第18周星期三第5-6节E503B上课，请各位同学相互告知！"

    @Test fun parsesMoveNotice() {
        val change = parseScheduleNotice(notice("n1", "2026-09-17 08:37:41", moveText)) as ScheduleNoticeChange.Move
        assertEquals("李炳武", change.teacher)
        assertEquals(listOf(4), change.weeks)
        assertEquals(2, change.weekday)
        assertEquals(listOf(7, 8), change.periods)
        assertEquals("E202", change.room)
        assertEquals("软件测试基础", change.course)
        assertEquals("李炳武", change.newTeacher)
        assertEquals(listOf(8), change.newWeeks)
        assertEquals(4, change.newWeekday)
        assertEquals(listOf(7, 8), change.newPeriods)
        assertEquals("E205", change.newRoom)
    }

    @Test fun parsesCancelNotice() {
        val change = parseScheduleNotice(notice("n2", "2026-10-27 10:36:40", cancelText)) as ScheduleNoticeChange.Cancel
        assertEquals("宋波", change.teacher)
        assertEquals(listOf(9), change.weeks)
        assertEquals(4, change.weekday)
        assertEquals(listOf(5, 6), change.periods)
        assertEquals("体育馆主馆", change.room)
        assertEquals("思政课实践教学(走在前列的广东实践)", change.course)
    }

    @Test fun parsesWeekAndSectionRanges() {
        val change = parseScheduleNotice(notice("n3", "2026-09-10 09:29:04", rangeText)) as ScheduleNoticeChange.Move
        assertEquals(listOf(3, 4), change.weeks)
        assertEquals(listOf(1, 2, 3, 4), change.periods)
        assertEquals(listOf(6, 7), change.newWeeks)
        assertEquals(listOf(1, 2, 3, 4), change.newPeriods)
        assertEquals(5, change.newWeekday)
        assertEquals("E503B", change.newRoom)
    }

    @Test fun parsesSubstituteTeacherNotice() {
        val change = parseScheduleNotice(notice("n4", "2026-11-19 17:23:56", substituteText)) as ScheduleNoticeChange.Move
        assertEquals("邹国霞", change.teacher)
        assertEquals("杨远冬", change.newTeacher)
        assertEquals(listOf(18), change.weeks)
        assertEquals(listOf(18), change.newWeeks)
        assertEquals(3, change.newWeekday)
        assertEquals(listOf(5, 6), change.newPeriods)
    }

    @Test fun unknownNoticeTextIsNotParsed() {
        assertNull(parseScheduleNotice(notice("x", "2026-10-01 00:00:00", "补课提醒:某某老师于第5周星期三第7-8节在E101上的大学英语课程补课到由某某老师在第6周星期三第7-8节E102上课，请各位同学相互告知！")))
        assertNull(parseScheduleNotice(notice("y", "2026-10-01 00:00:00", "这是一条普通通知")))
    }

    @Test fun moveRemovesOriginalWeekAndAddsSingleWeekCourseWithNoticeNote() {
        val courses = listOf(
            course("软件测试基础", "李炳武", "E202", 2, listOf(7, 8)),
            course("大学英语", "李四", "B202", 2, listOf(3, 4)),
        )
        val result = applyScheduleNotices(courses, config, listOf(notice("n1", "2026-09-17 08:37:41", moveText)))
        assertEquals(1, result.applied)
        assertEquals(0, result.skipped)
        assertEquals(3, result.courses.size)
        val original = result.courses.single { it.name == "软件测试基础" && it.location == "E202" }
        assertEquals((1..16).filterNot { it == 4 }, original.weeks)
        val moved = result.courses.single { it.location == "E205" }
        assertEquals("软件测试基础", moved.name)
        assertEquals("李炳武", moved.teacher)
        assertEquals(4, moved.weekday)
        assertEquals(listOf(7, 8), moved.periods)
        assertEquals(listOf(8), moved.weeks)
        assertEquals(moveText, moved.note)
    }

    @Test fun cancelRemovesWeekAndDropsEmptyCourse() {
        val courses = listOf(
            course("思政课实践教学(走在前列的广东实践)", "宋波", "体育馆主馆", 4, listOf(5, 6), (1..9).toList()),
            course("大学英语", "李四", "B202", 2, listOf(3, 4)),
        )
        val result = applyScheduleNotices(courses, config, listOf(notice("n2", "2026-10-27 10:36:40", cancelText)))
        assertEquals(1, result.applied)
        assertEquals(0, result.skipped)
        assertEquals(2, result.courses.size)
        val cancelled = result.courses.single { it.name == "思政课实践教学(走在前列的广东实践)" }
        assertEquals((1..8).toList(), cancelled.weeks)

        val onlyWeek = listOf(course("思政课实践教学(走在前列的广东实践)", "宋波", "体育馆主馆", 4, listOf(5, 6), listOf(9)))
        val dropped = applyScheduleNotices(onlyWeek, config, listOf(notice("n2", "2026-10-27 10:36:40", cancelText)))
        assertEquals(1, dropped.applied)
        assertTrue(dropped.courses.isEmpty())
    }

    @Test fun rangeMoveRemovesBothWeeksAndAddsNewWeekRange() {
        val courses = listOf(course("python程序设计", "薛云兰", "E402", 4, listOf(1, 2, 3, 4)))
        val result = applyScheduleNotices(courses, config, listOf(notice("n3", "2026-09-10 09:29:04", rangeText)))
        assertEquals(1, result.applied)
        val original = result.courses.single { it.location == "E402" }
        assertEquals((1..16).filterNot { it == 3 || it == 4 }, original.weeks)
        val moved = result.courses.single { it.location == "E503B" }
        assertEquals(5, moved.weekday)
        assertEquals(listOf(1, 2, 3, 4), moved.periods)
        assertEquals(listOf(6, 7), moved.weeks)
    }

    @Test fun substituteTeacherKeepsSlotAndSplitsWeek() {
        val courses = listOf(course("网页制作技术", "邹国霞", "E503B", 3, listOf(5, 6), (1..18).toList()))
        val result = applyScheduleNotices(courses, config, listOf(notice("n4", "2026-11-19 17:23:56", substituteText)))
        assertEquals(1, result.applied)
        val original = result.courses.single { it.teacher == "邹国霞" }
        assertEquals((1..17).toList(), original.weeks)
        val substitute = result.courses.single { it.teacher == "杨远冬" }
        assertEquals(3, substitute.weekday)
        assertEquals(listOf(5, 6), substitute.periods)
        assertEquals(listOf(18), substitute.weeks)
        assertEquals(substituteText, substitute.note)
    }

    @Test fun ignoresNoticesOutsideSemesterAndCountsUnrecognizedOrUnmatched() {
        val courses = listOf(course("大学英语", "李四", "B202", 2, listOf(3, 4)))
        val notices = listOf(
            notice("old", "2026-07-06 15:41:20", substituteText),
            notice("miss", "2026-10-01 10:00:00", "调课提醒:某某老师于第5周星期三第7-8节在E101上的不存在课程课程调课到由某某老师在第6周星期三第7-8节E102上课，请各位同学相互告知！"),
            notice("unknown", "2026-10-02 10:00:00", "补课提醒:某某老师于第5周星期三第7-8节在E101上的大学英语课程补课到由某某老师在第6周星期三第7-8节E102上课，请各位同学相互告知！"),
            notice("far", "2026-10-03 10:00:00", "调课提醒:李四老师于第25周星期二第3-4节在B202上的大学英语课程调课到由李四老师在第26周星期二第3-4节B205上课，请各位同学相互告知！"),
        )
        val result = applyScheduleNotices(courses, config, notices)
        assertEquals(0, result.applied)
        assertEquals(2, result.skipped)
        assertEquals(courses, result.courses)
    }

    @Test fun skipsWhenTermStartDateMissing() {
        val courses = listOf(course("软件测试基础", "李炳武", "E202", 2, listOf(7, 8)))
        val result = applyScheduleNotices(
            courses,
            config.copy(termStartDate = null),
            listOf(notice("n1", "2026-09-17 08:37:41", moveText)),
        )
        assertEquals(0, result.applied)
        assertEquals(0, result.skipped)
        assertEquals(courses, result.courses)
    }

    @Test fun appliesNoticesInTimeOrder() {
        val first = moveText
        val second = "调课提醒:李炳武老师于第8周星期四第7-8节在E205上的软件测试基础课程调课到由李炳武老师在第10周星期五第1-2节E301上课，请各位同学相互告知！"
        val courses = listOf(course("软件测试基础", "李炳武", "E202", 2, listOf(7, 8)))
        val result = applyScheduleNotices(
            courses,
            config,
            listOf(
                notice("later", "2026-10-01 08:00:00", second),
                notice("earlier", "2026-09-17 08:00:00", first),
            ),
        )
        assertEquals(2, result.applied)
        assertEquals(0, result.skipped)
        assertEquals((1..16).filterNot { it == 4 }, result.courses.single { it.location == "E202" }.weeks)
        assertTrue(result.courses.none { it.location == "E205" })
        val finalRow = result.courses.single { it.location == "E301" }
        assertEquals(listOf(10), finalRow.weeks)
        assertEquals(5, finalRow.weekday)
        assertEquals(listOf(1, 2), finalRow.periods)
    }
}
