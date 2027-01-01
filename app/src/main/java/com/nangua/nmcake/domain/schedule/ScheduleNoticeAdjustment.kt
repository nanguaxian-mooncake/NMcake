package com.nangua.nmcake.domain.schedule

import com.nangua.nmcake.model.CourseEntity
import com.nangua.nmcake.model.CourseItemType
import com.nangua.nmcake.model.ScheduleConfigEntity
import com.nangua.nmcake.model.WeekParity
import java.time.LocalDate

/** 教务「消息总览」里的一条调课/停课提醒（正方 v9 审批流消息）。 */
internal data class ScheduleNotice(
    val id: String,
    val time: String,
    val text: String,
)

internal sealed interface ScheduleNoticeChange {
    val notice: ScheduleNotice
    val teacher: String
    val weeks: List<Int>
    val weekday: Int
    val periods: List<Int>
    val room: String
    val course: String

    data class Move(
        override val notice: ScheduleNotice,
        override val teacher: String,
        override val weeks: List<Int>,
        override val weekday: Int,
        override val periods: List<Int>,
        override val room: String,
        override val course: String,
        val newTeacher: String,
        val newWeeks: List<Int>,
        val newWeekday: Int,
        val newPeriods: List<Int>,
        val newRoom: String,
    ) : ScheduleNoticeChange

    data class Cancel(
        override val notice: ScheduleNotice,
        override val teacher: String,
        override val weeks: List<Int>,
        override val weekday: Int,
        override val periods: List<Int>,
        override val room: String,
        override val course: String,
    ) : ScheduleNoticeChange
}

internal data class ScheduleNoticeAdjustmentResult(
    val courses: List<CourseEntity>,
    val applied: Int,
    val skipped: Int,
)

private const val NoticeSpace = """[\s\u3000]"""
private const val NoticeRange = """(\d+)(?:${NoticeSpace}*[-~～]${NoticeSpace}*(\d+))?"""
private const val NoticeWeekdayChars = "一二三四五六日天"
private val NoticeChangeRegex = Regex(
    """^调课提醒[:：]${NoticeSpace}*(.+?)老师于第${NoticeRange}周星期([一二三四五六日天])第${NoticeRange}节在(.+?)上的(.+?)课程调课到由(.+?)老师在第${NoticeRange}周星期([一二三四五六日天])第${NoticeRange}节(.*?)上课"""
)
private val NoticeCancelRegex = Regex(
    """^停课提醒[:：]${NoticeSpace}*原定(.+?)老师在第${NoticeRange}周星期([一二三四五六日天])第${NoticeRange}节于(.+?)上的(.+?)课程停上"""
)
private val NoticeDateRegex = Regex("""^(\d{4})-(\d{1,2})-(\d{1,2})""")

private fun expandNoticeRange(startText: String?, endText: String?): List<Int> {
    val start = startText?.toIntOrNull() ?: return emptyList()
    val end = endText?.toIntOrNull() ?: start
    if (start < 1 || end < start || end - start > 60) return emptyList()
    return (start..end).toList()
}

private fun noticeWeekday(char: String): Int {
    val index = NoticeWeekdayChars.indexOf(char)
    return if (index < 0) 0 else index % 7 + 1
}

internal fun parseNoticeDate(time: String): LocalDate? {
    val match = NoticeDateRegex.find(time.trim()) ?: return null
    return runCatching {
        LocalDate.of(match.groupValues[1].toInt(), match.groupValues[2].toInt(), match.groupValues[3].toInt())
    }.getOrNull()
}

/** 解析一条提醒原文；无法识别返回 null（调用方只计数、不改课表）。 */
internal fun parseScheduleNotice(notice: ScheduleNotice): ScheduleNoticeChange? {
    val text = notice.text.trim()
    NoticeChangeRegex.find(text)?.let { match ->
        val weeks = expandNoticeRange(match.groupValues[2], match.groupValues[3])
        val periods = expandNoticeRange(match.groupValues[5], match.groupValues[6])
        val newWeeks = expandNoticeRange(match.groupValues[10], match.groupValues[11])
        val newPeriods = expandNoticeRange(match.groupValues[13], match.groupValues[14])
        val weekday = noticeWeekday(match.groupValues[4])
        val newWeekday = noticeWeekday(match.groupValues[12])
        if (weeks.isNotEmpty() && periods.isNotEmpty() && newWeeks.isNotEmpty() &&
            newPeriods.isNotEmpty() && weekday in 1..7 && newWeekday in 1..7
        ) {
            return ScheduleNoticeChange.Move(
                notice = notice,
                teacher = match.groupValues[1].trim(),
                weeks = weeks,
                weekday = weekday,
                periods = periods,
                room = match.groupValues[7].trim(),
                course = match.groupValues[8].trim(),
                newTeacher = match.groupValues[9].trim(),
                newWeeks = newWeeks,
                newWeekday = newWeekday,
                newPeriods = newPeriods,
                newRoom = match.groupValues[15].trim(),
            )
        }
    }
    NoticeCancelRegex.find(text)?.let { match ->
        val weeks = expandNoticeRange(match.groupValues[2], match.groupValues[3])
        val periods = expandNoticeRange(match.groupValues[5], match.groupValues[6])
        val weekday = noticeWeekday(match.groupValues[4])
        if (weeks.isNotEmpty() && periods.isNotEmpty() && weekday in 1..7) {
            return ScheduleNoticeChange.Cancel(
                notice = notice,
                teacher = match.groupValues[1].trim(),
                weeks = weeks,
                weekday = weekday,
                periods = periods,
                room = match.groupValues[7].trim(),
                course = match.groupValues[8].trim(),
            )
        }
    }
    return null
}

/**
 * 把本学期提醒按发布时间顺序应用到课程列表。
 * 只应用发布时间落在本学期附近、且周次在学期范围内的提醒；解析不了或匹配不到只计数，不改课表。
 */
internal fun applyScheduleNotices(
    courses: List<CourseEntity>,
    config: ScheduleConfigEntity,
    notices: List<ScheduleNotice>,
): ScheduleNoticeAdjustmentResult {
    val termStart = parseScheduleDate(config.termStartDate)
    val totalWeeks = config.totalWeeks
    if (termStart == null || totalWeeks <= 0) {
        return ScheduleNoticeAdjustmentResult(courses, applied = 0, skipped = 0)
    }
    val earliest = termStart.minusDays(45)
    val latest = termStart.plusDays(totalWeeks * 7L - 1 + 14)
    val working = courses.toMutableList()
    var applied = 0
    var skipped = 0
    val ordered = notices.sortedWith(compareBy({ it.time }, { it.id }))
    for (notice in ordered) {
        val published = parseNoticeDate(notice.time) ?: continue
        if (published.isBefore(earliest) || published.isAfter(latest)) continue
        val change = parseScheduleNotice(notice)
        if (change == null) {
            skipped++
            continue
        }
        val inTerm = change.weeks.all { it in 1..totalWeeks } &&
            (change !is ScheduleNoticeChange.Move || change.newWeeks.all { it in 1..totalWeeks })
        if (!inTerm) continue
        val ok = when (change) {
            is ScheduleNoticeChange.Move -> applyNoticeMove(working, change)
            is ScheduleNoticeChange.Cancel -> applyNoticeCancel(working, change)
        }
        if (ok) applied++ else skipped++
    }
    return ScheduleNoticeAdjustmentResult(working.toList(), applied, skipped)
}

private fun matchNoticeCourses(courses: List<CourseEntity>, change: ScheduleNoticeChange): List<Int> {
    val exact = mutableListOf<Int>()
    val byName = mutableListOf<Int>()
    val byTeacher = mutableListOf<Int>()
    for (index in courses.indices) {
        val course = courses[index]
        if (course.itemType != CourseItemType.COURSE) continue
        if (course.weekday != change.weekday) continue
        if (course.periods.minOrNull() != change.periods.first() ||
            course.periods.maxOrNull() != change.periods.last()
        ) continue
        if (!course.weeks.containsAll(change.weeks)) continue
        val sameName = course.name == change.course
        val sameTeacher = course.teacher.orEmpty().trim() == change.teacher
        when {
            sameName && sameTeacher -> exact += index
            sameName -> byName += index
            sameTeacher -> byTeacher += index
        }
    }
    if (exact.size == 1) return exact
    if (exact.size > 1) {
        val sameRoom = exact.filter { courses[it].location.orEmpty().trim() == change.room }
        return if (sameRoom.size == 1) sameRoom else emptyList()
    }
    if (byName.size == 1) return byName
    if (byTeacher.size == 1) return byTeacher
    return emptyList()
}

private fun applyNoticeCancel(courses: MutableList<CourseEntity>, change: ScheduleNoticeChange.Cancel): Boolean {
    val indices = matchNoticeCourses(courses, change)
    if (indices.isEmpty()) return false
    val indexSet = indices.toSet()
    val updated = mutableListOf<CourseEntity>()
    for (index in courses.indices) {
        val course = courses[index]
        if (index !in indexSet) {
            updated += course
            continue
        }
        val weeks = course.weeks.filterNot { it in change.weeks }
        if (weeks.isNotEmpty()) updated += course.copy(weeks = weeks)
    }
    courses.clear()
    courses.addAll(updated)
    return true
}

private fun applyNoticeMove(courses: MutableList<CourseEntity>, change: ScheduleNoticeChange.Move): Boolean {
    val indices = matchNoticeCourses(courses, change)
    if (indices.isEmpty()) return false
    val primary = courses[indices.first()]
    val name = primary.name
    val teacher = change.newTeacher.ifBlank { primary.teacher.orEmpty().trim() }.ifBlank { null }
    val room = change.newRoom.ifBlank { primary.location.orEmpty().trim() }.ifBlank { null }
    val indexSet = indices.toSet()
    val updated = mutableListOf<CourseEntity>()
    for (index in courses.indices) {
        val course = courses[index]
        if (index !in indexSet) {
            updated += course
            continue
        }
        val weeks = course.weeks.filterNot { it in change.weeks }
        if (weeks.isNotEmpty()) updated += course.copy(weeks = weeks)
    }
    val newWeeks = change.newWeeks.distinct().sorted()
    val existingIndex = updated.indexOfFirst { course ->
        course.itemType == CourseItemType.COURSE &&
            course.name == name &&
            course.teacher.orEmpty().trim() == teacher.orEmpty() &&
            course.location.orEmpty().trim() == room.orEmpty() &&
            course.weekday == change.newWeekday &&
            course.periods.minOrNull() == change.newPeriods.first() &&
            course.periods.maxOrNull() == change.newPeriods.last()
    }
    if (existingIndex >= 0) {
        val existing = updated[existingIndex]
        updated[existingIndex] = existing.copy(
            weeks = (existing.weeks + newWeeks).distinct().sorted(),
            note = existing.note ?: change.notice.text,
        )
    } else {
        updated += CourseEntity(
            name = name,
            teacher = teacher,
            location = room,
            weekday = change.newWeekday,
            periods = change.newPeriods,
            weeks = newWeeks,
            weekParity = WeekParity.ALL,
            note = change.notice.text,
            scheduleId = primary.scheduleId,
        )
    }
    courses.clear()
    courses.addAll(updated)
    return true
}
