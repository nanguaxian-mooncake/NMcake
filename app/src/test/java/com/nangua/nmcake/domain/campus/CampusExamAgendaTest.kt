package com.nangua.nmcake.domain.campus

import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Test

class CampusExamAgendaTest {
    @Test fun schoolTermWinsAndOldDatesStayInAcademicOrder() {
        val records = listOf(
            "2025-09-02 09:00", "2026-01-08 10:00", "2026-06-15 13:00",
            "2026-09-02 14:00", "2026-09-02 08:00", "2026-10-01 12:00",
        ).map { time -> CampusRecord(time, fields = mapOf("time" to time)) } +
            CampusRecord("补考", details = listOf("学期：短学期", "考试时间：2026-08-15 09:00"))
        val agenda = CampusExamAgenda(CampusExamParser.toEntries("fixture", records), LocalDate.of(2026, 9, 2).atStartOfDay())
        assertEquals(listOf("短学期", "2025-2026-2", "2025-2026-1"), agenda.pastByTerm.keys.toList())
        assertEquals(listOf("2026-01-08", "2025-09-02"),
            agenda.pastByTerm.getValue("2025-2026-1").map { it.entry.date })
        assertEquals(listOf("08:00", "14:00", "12:00"), agenda.upcoming.map { it.entry.startTime })
        assertEquals(listOf(0, 0, 29), agenda.upcoming.map { it.daysLeft })
    }

    @Test fun atTheEndMinuteOnlyTheFinishedExamMovesToHistory() {
        val date = LocalDate.of(2026, 12, 29)
        val exams = CampusExamParser.toEntries("fixture", listOf(
            CampusRecord("上午", fields = mapOf("time" to "$date 09:00-11:07")),
            CampusRecord("下午", fields = mapOf("time" to "$date 14:00-16:00")),
        ))
        val before = CampusExamAgenda(exams, date.atTime(11, 6, 59))
        assertEquals(2, before.upcoming.size)
        assertEquals(false, before.isCurrentAt(date.atTime(11, 7)))
        val atEnd = CampusExamAgenda(exams, date.atTime(11, 7))
        assertEquals(listOf("下午"), atEnd.upcoming.map { it.entry.title })
        val finished = atEnd.pastByTerm.values.single().single()
        assertEquals("上午", finished.entry.title)
        assertEquals(true, finished.finished)
        assertEquals(0, finished.daysLeft)
        assertEquals(false, atEnd.isCurrentAt(date.atTime(11, 6)))
        assertEquals(true, atEnd.isCurrentAt(date.atTime(15, 59)))
        assertEquals(false, atEnd.isCurrentAt(date.atTime(16, 0)))
        val after = CampusExamAgenda(exams, date.atTime(16, 0))
        assertEquals(emptyList<CampusDatedExam>(), after.upcoming)
        assertEquals(false, after.isCurrentAt(date.plusDays(1).atStartOfDay()))
    }

    @Test fun unusableEndDoesNotFinishAnExamPrematurely() {
        val date = LocalDate.of(2026, 12, 29)
        val exam = CampusExamEntry("1", "补考", date.toString(), "12:00", "", "", "", "")
        assertEquals(1, CampusExamAgenda(listOf(exam), date.atTime(23, 59)).upcoming.size)
        assertEquals(0, CampusExamAgenda(listOf(exam), date.plusDays(1).atStartOfDay()).upcoming.size)
    }

    @Test fun pendingAndInvalidExamTimesStayListedWithoutGuessedClocks() {
        val entries = CampusExamParser.toEntries("fixture", listOf(
            CampusRecord("待定考试", fields = mapOf("time" to "待定")),
            CampusRecord("单时间考试", fields = mapOf("time" to "2026-12-30 14:00")),
            CampusRecord("非法时间考试", fields = mapOf("time" to "2026-12-30 25:99")),
        ))
        assertEquals(3, entries.size)
        val pending = entries.first { it.title == "待定考试" }
        assertEquals("", pending.date)
        assertEquals("", pending.startTime)
        val single = entries.first { it.title == "单时间考试" }
        assertEquals("14:00", single.startTime)
        assertEquals("", single.endTime)
        val invalid = entries.first { it.title == "非法时间考试" }
        assertEquals("2026-12-30", invalid.date)
        assertEquals("", invalid.startTime)
        assertEquals("", invalid.endTime)
    }

    @Test fun weeklyClassTimeInExamNoteIsDropped() {
        assertEquals(
            "2026-2027学年第一学期“非毕业班”期末考试",
            sanitizeExamNote("2026-2027学年第一学期“非毕业班”期末考试 · 星期一第3-4节{5-6周,12-18周};星期二第7-8节{5-7周(单),8-18周}"),
        )
        assertEquals("闭卷", sanitizeExamNote("闭卷"))
        assertEquals("", sanitizeExamNote("星期一第1-2节{2-6周,8-18周}"))
        val entries = CampusExamParser.toEntries("gdpi", listOf(
            CampusRecord(
                "软件测试基础",
                fields = mapOf(
                    "time" to "2026-01-04(08:40-10:10)",
                    "examName" to "期末考试",
                    "note" to "星期一第3-4节{5-6周,12-18周}",
                ),
            ),
        ))
        assertEquals("期末考试", entries.single().note)
        assertEquals("08:40", entries.single().startTime)
    }
}
