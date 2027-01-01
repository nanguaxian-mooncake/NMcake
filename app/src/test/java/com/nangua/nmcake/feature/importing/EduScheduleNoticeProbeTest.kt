package com.nangua.nmcake.feature.importing

import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class EduScheduleNoticeProbeTest {
    private fun pageJson(items: List<Triple<String, String, String>>, currentPage: Int = 1, total: Int = items.size): String {
        val itemsJson = items.joinToString(",") { (id, time, text) ->
            """{"zjxx":"$id","cjsj":"$time","xxnr":"$text","xxbt":"$text","xm":"学生","yhm":"2025"}"""
        }
        return """{"currentPage":$currentPage,"totalResult":"$total","items":[$itemsJson]}"""
    }

    @Test fun parsesNoticeQueryPageAndMapsItems() {
        val page = parseNoticeQueryPage(pageJson(listOf(Triple("n1", "2026-09-17 08:37:41", "调课提醒:示例")), total = 3))!!
        assertEquals(1, page.currentPage)
        assertEquals("3", page.totalResult)
        val notice = page.items.single().toScheduleNotice()!!
        assertEquals("n1", notice.id)
        assertEquals("2026-09-17 08:37:41", notice.time)
        assertEquals("调课提醒:示例", notice.text)
    }

    @Test fun fallsBackToTitleAndTimeWhenFieldsMissing() {
        val page = parseNoticeQueryPage(
            """{"currentPage":1,"totalResult":1,"items":[{"cjsj":"2026-10-01 10:00:00","xxbt":"停课提醒:示例"}]}"""
        )!!
        val notice = page.items.single().toScheduleNotice()!!
        assertEquals("2026-10-01 10:00:00|停课提醒:示例", notice.id)
        assertEquals("停课提醒:示例", notice.text)
    }

    @Test fun invalidResponseIsNull() {
        assertNull(parseNoticeQueryPage("<html>login</html>"))
        assertNull(parseNoticeQueryPage("""{"foo":1}"""))
    }

    @Test fun paginatesAndMergesReadStatesWithDedup() = runBlocking {
        val page1 = pageJson(listOf(Triple("a", "2026-09-10 09:00:00", "调课提醒:一")), currentPage = 1, total = 2)
        val page2 = pageJson(listOf(Triple("b", "2026-09-11 09:00:00", "调课提醒:二")), currentPage = 2, total = 2)
        val read = pageJson(listOf(Triple("a", "2026-09-10 09:00:00", "调课提醒:一")), currentPage = 1, total = 1)
        val empty = """{"currentPage":1,"totalResult":0,"items":[]}"""
        val notices = fetchNoticePages { sfyy, page ->
            when {
                sfyy == 1 && page == 1 -> parseNoticeQueryPage(page1)
                sfyy == 1 && page == 2 -> parseNoticeQueryPage(page2)
                sfyy == 2 && page == 1 -> parseNoticeQueryPage(read)
                else -> parseNoticeQueryPage(empty)
            }
        }!!
        assertEquals(listOf("a", "b"), notices.map { it.id })
    }

    @Test fun firstPageFailureReturnsNullForFallback() = runBlocking {
        assertNull(fetchNoticePages { _, _ -> null })
    }
}
