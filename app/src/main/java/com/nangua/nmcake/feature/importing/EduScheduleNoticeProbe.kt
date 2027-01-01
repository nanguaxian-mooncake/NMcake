package com.nangua.nmcake.feature.importing

import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.webkit.WebView
import com.nangua.nmcake.ImportDraft
import com.nangua.nmcake.domain.schedule.ScheduleNotice
import com.nangua.nmcake.domain.schedule.applyScheduleNotices
import kotlinx.serialization.Serializable
import kotlinx.serialization.builtins.serializer
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive

/**
 * 正方 v9 教务「消息总览」里的调课/停课提醒探测（与学校适配器无关）。
 * 在已登录的教务 WebView 里执行 [NoticeProbeScript]，轮询读取结果；失败/超时返回空列表，绝不阻塞导入或自动刷新。
 */
internal object EduScheduleNoticeProbe {
    private const val ProbeTimeoutMs = 5_000L
    private const val PollIntervalMs = 150L
    private const val ResultVariable = "window.__nmcakeNoticeProbe"
    private val json = Json { ignoreUnknownKeys = true }

    @Serializable
    private data class ProbeItem(val id: String = "", val time: String = "", val text: String = "")

    @Serializable
    private data class ProbeState(
        val pending: Boolean = false,
        val ok: Boolean = false,
        val items: List<ProbeItem> = emptyList(),
    )

    /** 内置的 gdpi/gziec 适配器已在脚本里应用提醒，避免重复应用。 */
    fun isHandledByAdapter(adapter: EduAdapter): Boolean =
        isHandledByAdapter(adapter.school.id, adapter.adapterId)

    fun isHandledByAdapter(schoolId: String, adapterId: String): Boolean =
        schoolId == "GDPI" || schoolId == "GZIEC" || adapterId == "GDPI_01" || adapterId == "GZIEC_01"

    /** Must be called on the main thread. [onResult] is invoked once on the main thread. */
    fun probe(webView: WebView, timeoutMs: Long = ProbeTimeoutMs, onResult: (List<ScheduleNotice>) -> Unit) {
        val mainLooper = Looper.getMainLooper()
        if (Looper.myLooper() != mainLooper) {
            Handler(mainLooper).post { probe(webView, timeoutMs, onResult) }
            return
        }
        val handler = Handler(mainLooper)
        val startedAt = SystemClock.uptimeMillis()
        var finished = false
        lateinit var poll: Runnable
        fun finish(notices: List<ScheduleNotice>) {
            if (finished) return
            finished = true
            handler.removeCallbacksAndMessages(null)
            onResult(notices)
        }
        poll = Runnable {
            if (finished) return@Runnable
            if (SystemClock.uptimeMillis() - startedAt > timeoutMs) {
                finish(emptyList())
                return@Runnable
            }
            try {
                webView.evaluateJavascript("$ResultVariable ? JSON.stringify($ResultVariable) : ''") { raw ->
                    if (finished) return@evaluateJavascript
                    val state = parseState(raw) ?: return@evaluateJavascript
                    if (!state.pending) {
                        finish(if (state.ok) state.items.map(::toNotice) else emptyList())
                    }
                }
            } catch (_: Exception) {
                finish(emptyList())
                return@Runnable
            }
            if (!finished) handler.postDelayed(poll, PollIntervalMs)
        }
        try {
            webView.evaluateJavascript(NoticeProbeScript, null)
        } catch (_: Exception) {
            onResult(emptyList())
            return
        }
        handler.postDelayed(poll, PollIntervalMs)
    }

    private fun toNotice(item: ProbeItem): ScheduleNotice =
        ScheduleNotice(id = item.id, time = item.time, text = item.text)

    private fun parseState(raw: String?): ProbeState? {
        if (raw.isNullOrBlank() || raw == "null") return null
        val inner = runCatching { json.decodeFromString(String.serializer(), raw) }.getOrNull()
        if (inner.isNullOrBlank()) return null
        return runCatching { json.decodeFromString(ProbeState.serializer(), inner) }.getOrNull()
    }

    /** 在教务页面同源执行：推导正方 v9 基址，拉待阅+已阅提醒并写入全局变量。 */
    val NoticeProbeScript: String = """
(function() {
  var w = window;
  var state = { pending: true, ok: false, items: [] };
  w.__nmcakeNoticeProbe = state;
  var timer = setTimeout(function() {
    if (state.pending) { state.pending = false; state.ok = false; state.items = []; }
  }, 6000);
  function done(ok, items) {
    clearTimeout(timer);
    state.ok = ok;
    state.items = items || [];
    state.pending = false;
  }
  function trim(v) {
    return String(v == null ? '' : v).replace(/^[\s\u3000]+|[\s\u3000]+$/g, '');
  }
  try {
    var path = location.pathname || '';
    var prefix = null;
    var idx = path.indexOf('/jwglxt/');
    if (idx >= 0) prefix = path.slice(0, idx + '/jwglxt'.length);
    else if ((idx = path.indexOf('/xtgl/')) >= 0) prefix = path.slice(0, idx);
    else if ((idx = path.indexOf('/kbcx/')) >= 0) prefix = path.slice(0, idx);
    if (prefix === null) { done(false, []); return; }
    var origin = location.origin;
    var candidates = [];
    var seenUrl = {};
    function addUrl(url) { if (!seenUrl[url]) { seenUrl[url] = true; candidates.push(url); } }
    addUrl(origin + prefix + '/xtgl/index_cxDbsy.html?doType=query');
    addUrl(origin + '/xtgl/index_cxDbsy.html?doType=query');
    addUrl(origin + '/jwglxt/xtgl/index_cxDbsy.html?doType=query');
    function post(url, body) {
      return fetch(url, {
        method: 'POST',
        credentials: 'include',
        headers: {
          'Content-Type': 'application/x-www-form-urlencoded;charset=UTF-8',
          'X-Requested-With': 'XMLHttpRequest',
          'Accept': 'application/json, text/javascript, */*; q=0.01'
        },
        body: body
      }).then(function(response) {
        if (!response.ok) return null;
        return response.json().catch(function() { return null; });
      }).catch(function() { return null; });
    }
    function pageChain(url, sfyy, page, fetched, items, seenId) {
      var body = 'flag=1&sfyy=' + sfyy + '&queryModel.currentPage=' + page + '&queryModel.pageSize=100';
      return post(url, body).then(function(json) {
        if (!json || !Array.isArray(json.items)) {
          return (page === 1 && sfyy === 1) ? null : items;
        }
        var list = json.items;
        var added = 0;
        for (var i = 0; i < list.length; i++) {
          var item = list[i] || {};
          var text = trim(item.xxnr || item.xxbt || '');
          if (!text) continue;
          var time = trim(item.cjsj || '');
          var id = trim(item.zjxx || item.id || '') || (time + '|' + text);
          if (seenId[id]) continue;
          seenId[id] = true;
          items.push({ id: id, time: time, text: text });
          added++;
        }
        fetched += list.length;
        var total = Number(json.totalResult);
        var echoed = Number(json.currentPage);
        if (list.length === 0 || added === 0) return items;
        if (total > 0 && fetched >= total) return items;
        if (echoed > 0 && echoed !== page) return items;
        if (page >= 10) return items;
        return pageChain(url, sfyy, page + 1, fetched, items, seenId);
      });
    }
    function collect(url) {
      var items = [];
      var seenId = {};
      return pageChain(url, 1, 1, 0, items, seenId).then(function(first) {
        if (first === null) return null;
        return pageChain(url, 2, 1, 0, items, seenId).then(function() { return items; });
      });
    }
    function tryAt(index) {
      if (index >= candidates.length) { done(false, []); return; }
      collect(candidates[index]).then(function(items) {
        if (items === null) { tryAt(index + 1); return; }
        done(true, items);
      });
    }
    tryAt(0);
  } catch (e) {
    done(false, []);
  }
})();
""".trimIndent()
}

internal data class NoticeQueryItem(
    val zjxx: String = "",
    val id: String = "",
    val cjsj: String = "",
    val xxnr: String = "",
    val xxbt: String = "",
)

internal data class NoticeQueryPage(
    val currentPage: Int = 1,
    val totalResult: String = "",
    val items: List<NoticeQueryItem> = emptyList(),
)

private val noticeQueryJson = Json { ignoreUnknownKeys = true }

/** 解析正方 v9「消息总览」查询响应；字段类型容错（数字/字符串都可）。 */
internal fun parseNoticeQueryPage(text: String): NoticeQueryPage? {
    val root = runCatching { noticeQueryJson.parseToJsonElement(text) as? JsonObject }.getOrNull() ?: return null
    val itemsElement = root["items"] as? JsonArray ?: return null
    val items = itemsElement.mapNotNull { element ->
        val obj = element as? JsonObject ?: return@mapNotNull null
        fun str(key: String): String {
            val primitive = obj[key] as? JsonPrimitive ?: return ""
            return primitive.content
        }
        NoticeQueryItem(
            zjxx = str("zjxx"),
            id = str("id"),
            cjsj = str("cjsj"),
            xxnr = str("xxnr"),
            xxbt = str("xxbt"),
        )
    }
    val currentPage = (root["currentPage"] as? JsonPrimitive)?.content?.trim()?.toIntOrNull() ?: 1
    val totalResult = (root["totalResult"] as? JsonPrimitive)?.content.orEmpty()
    return NoticeQueryPage(currentPage = currentPage, totalResult = totalResult, items = items)
}

internal fun NoticeQueryItem.toScheduleNotice(): ScheduleNotice? {
    val body = xxnr.ifBlank { xxbt }.trim()
    if (body.isEmpty()) return null
    val time = cjsj.trim()
    val noticeId = zjxx.trim().ifEmpty { id.trim() }.ifEmpty { time + "|" + body }
    return ScheduleNotice(id = noticeId, time = time, text = body)
}

/**
 * 按 待阅(1)+已阅(2) 分页拉取提醒并去重；首栏首页就失败时返回 null（调用方可换下一个候选地址）。
 */
internal suspend fun fetchNoticePages(
    fetchPage: suspend (sfyy: Int, page: Int) -> NoticeQueryPage?,
): List<ScheduleNotice>? {
    val seen = HashMap<String, Boolean>()
    val notices = ArrayList<ScheduleNotice>()
    for (sfyy in listOf(1, 2)) {
        var fetched = 0
        for (page in 1..10) {
            val response = fetchPage(sfyy, page)
            if (response == null) {
                if (sfyy == 1 && page == 1) return null
                break
            }
            val items = response.items
            if (items.isEmpty()) break
            var added = 0
            for (item in items) {
                val notice = item.toScheduleNotice() ?: continue
                if (seen.put(notice.id, true) != null) continue
                notices += notice
                added++
            }
            fetched += items.size
            val total = response.totalResult.trim().toIntOrNull() ?: 0
            if (added == 0) break
            if (total > 0 && fetched >= total) break
            if (response.currentPage > 0 && response.currentPage != page) break
        }
    }
    return notices
}

/** 把探测到的提醒应用到导入草稿；导入预览会多出两行提示。 */
internal fun ImportDraft.withScheduleNotices(notices: List<ScheduleNotice>): ImportDraft {
    if (notices.isEmpty()) return this
    val result = applyScheduleNotices(courses, config, notices)
    if (result.applied == 0 && result.skipped == 0) return this
    val extra = buildList {
        if (result.applied > 0) add("已应用 ${result.applied} 条教务调课/停课提醒。")
        if (result.skipped > 0) add("另有 ${result.skipped} 条教务提醒需到教务核对。")
    }
    return copy(courses = result.courses, notices = this.notices + extra)
}
