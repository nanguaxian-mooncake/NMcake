package com.nangua.nmcake.feature.campus.runtime

import com.nangua.nmcake.domain.schedule.ScheduleNotice
import com.nangua.nmcake.feature.importing.fetchNoticePages
import com.nangua.nmcake.feature.importing.parseNoticeQueryPage
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** 校园功能包（Cookie 模式）拉取正方 v9「消息总览」里的调课/停课提醒；失败返回空列表。 */
internal object CampusScheduleNoticeProbe {
    private const val QueryPath = "/xtgl/index_cxDbsy.html?doType=query"

    suspend fun fetch(baseUrl: String, cookie: String): List<ScheduleNotice> = withContext(Dispatchers.IO) {
        val root = baseUrl.trim().trimEnd('/')
        if (root.isEmpty() || cookie.isBlank()) return@withContext emptyList()
        val client = CampusHttpClient(connectTimeoutSeconds = 8L, readTimeoutSeconds = 8L)
        val candidates = listOf(root + QueryPath, root + "/jwglxt" + QueryPath).distinct()
        for (url in candidates) {
            val notices = runCatching {
                fetchNoticePages { sfyy, page ->
                    val body = "flag=1&sfyy=$sfyy&queryModel.currentPage=$page&queryModel.pageSize=100"
                    val result = client.execute(
                        method = "POST",
                        url = url,
                        headers = listOf(
                            "Cookie" to cookie.trim(),
                            "X-Requested-With" to "XMLHttpRequest",
                            "Accept" to "application/json, text/javascript, */*; q=0.01",
                        ),
                        bodyBytes = body.toByteArray(Charsets.UTF_8),
                        contentType = "application/x-www-form-urlencoded;charset=UTF-8",
                        cookieJar = CampusCookieJar(),
                        manualRedirect = false,
                        acceptHttpError = true,
                    )
                    if (result.status !in 200..299) {
                        null
                    } else {
                        parseNoticeQueryPage(String(result.bytes, Charsets.UTF_8))
                    }
                }
            }.getOrNull()
            if (notices != null) return@withContext notices
        }
        emptyList()
    }
}
