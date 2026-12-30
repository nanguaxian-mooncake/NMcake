package com.nangua.nmcake.feature.schedule.autorefresh

import com.nangua.nmcake.feature.importing.web.eduWebOrigin
import com.nangua.nmcake.feature.importing.web.shouldRememberEduUrl
import java.net.URI
import java.util.Locale

internal object AutoRefreshLoginRoutes {
    fun isSessionPage(url: String?): Boolean {
        val value = url?.takeIf(::shouldRememberEduUrl) ?: return false
        val uri = runCatching { URI(value) }.getOrNull() ?: return false
        if (eduWebOrigin(value) == null || uri.userInfo != null) return false
        val path = uri.path.orEmpty().lowercase(Locale.ROOT)
        val firstRoute = uri.fragment.orEmpty().lowercase(Locale.ROOT)
        return !LoginRoute.containsMatchIn(path) && !LoginRoute.containsMatchIn(firstRoute) &&
            path.substringAfterLast('/') != "default2.aspx"
    }

    fun isVerifiedOrigin(verifiedUrl: String, currentUrl: String?): Boolean =
        isSessionPage(currentUrl) && eduWebOrigin(currentUrl) == eduWebOrigin(verifiedUrl)

    private val LoginRoute = Regex("(^|/)(login|slogin|logon|signin|authserver|authorize)([/.?_]|$)")
}
