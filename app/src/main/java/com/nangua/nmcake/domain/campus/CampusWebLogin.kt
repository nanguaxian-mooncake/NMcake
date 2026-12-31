package com.nangua.nmcake.domain.campus

import java.net.URI
import java.util.Locale

/** The pack owns its portal. A similarly named timetable importer may use a different system. */
internal fun CampusPack.portalField(): CampusPackField? =
    fields.firstOrNull { it.key.equals("baseUrl", ignoreCase = true) }
        ?: fields.firstOrNull { it.kind == CampusFieldKind.URL }

internal fun CampusPack.browserEntry(draft: Map<String, String>): String? {
    if (!usesCookieField) return null
    val field = portalField() ?: return null
    val input = draft[field.key]?.trim().orEmpty().ifEmpty { field.defaultValue.trim() }
    if (input.isBlank()) return null
    val url = if ("://" in input) input else "https://$input"
    return url.takeIf { portalOrigin(it) != null }
}

private fun portalOrigin(url: String): String? {
    val uri = runCatching { URI(url) }.getOrNull() ?: return null
    if (uri.userInfo != null || !(uri.scheme.equals("https", true) || uri.scheme.equals("http", true))) return null
    val host = uri.host?.lowercase(Locale.ROOT) ?: return null
    val scheme = uri.scheme.lowercase(Locale.ROOT)
    val port = if (uri.port != -1) uri.port else if (scheme == "https") 443 else 80
    return "$scheme://$host:$port"
}

/** Keep portal cookies, adding path-specific values only after the browser returns from SSO. */
internal fun campusPortalCookies(entry: String, page: String, read: (String) -> String?): String? {
    val origin = portalOrigin(entry) ?: return null
    val values = linkedMapOf<String, String>()
    fun collect(url: String, overrideExisting: Boolean) {
        val seen = mutableSetOf<String>()
        for (item in read(url).orEmpty().split(';')) {
            val name = item.substringBefore('=', "").trim()
            if (name.isEmpty() || !seen.add(name)) continue
            // Chromium lists a URL's cookies from the longest path to the shortest, so the first
            // occurrence is the most specific value; a trailing root-path cookie must not win.
            if (overrideExisting || name !in values) values[name] = item.trim()
        }
    }
    collect(entry, overrideExisting = false)
    if (page != entry && portalOrigin(page) == origin) collect(page, overrideExisting = true)
    return values.values.joinToString("; ").ifBlank { null }
}

// Match complete school names only. Keep distinct colleges, campuses and similarly named schools.
private val portalSuffix = Regex(
    """(?:教务一体化系统|教务管理系统|教学管理服务平台|本科教务|研究生教务|综合教务|教务系统|教务处|统一身份认证|融合门户|信息门户|教务|[（(][^（）()]*[）)])+$"""
)

internal fun campusSchoolKey(name: String): String =
    name.lowercase(Locale.ROOT).filterNot(Char::isWhitespace).replace(portalSuffix, "")
