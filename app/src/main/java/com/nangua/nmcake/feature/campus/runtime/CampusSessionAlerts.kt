package com.nangua.nmcake.feature.campus.runtime

import android.content.Context
import com.nangua.nmcake.data.campus.CampusCacheStore
import com.nangua.nmcake.data.campus.CampusCredentialStore
import com.nangua.nmcake.data.campus.CampusSessionStatusStore
import com.nangua.nmcake.domain.campus.CampusPack
import com.nangua.nmcake.feature.campus.pack.CampusPackRepository
import com.nangua.nmcake.feature.schedule.autorefresh.AutoRefreshScheduleStore
import com.nangua.nmcake.feature.schedule.autorefresh.RefreshConnection

/** Reads and clears the persisted "school session expired" marker for UI and reminders. */
internal object CampusSessionAlerts {
    fun reminderEnabled(context: Context): Boolean = CampusCacheStore.isSessionReminderEnabled(context)

    fun setReminderEnabled(context: Context, enabled: Boolean) =
        CampusCacheStore.setSessionReminderEnabled(context, enabled)

    fun packExpired(context: Context, pack: CampusPack?, credentials: Map<String, String>): Boolean =
        pack != null && credentials.isNotEmpty() &&
            CampusSessionStatusStore.isExpired(context, pack.id, credentials)

    fun autoRefreshExpired(context: Context): Boolean =
        AutoRefreshScheduleStore.load(context)?.connection == RefreshConnection.SignInRequired

    fun anyExpired(context: Context): Boolean {
        val app = context.applicationContext
        val pack = CampusPackRepository.shared.activePack(app)
        if (pack != null) {
            val credentials = CampusCredentialStore.load(app, pack.id)
            if (CampusCredentialStore.isConfigured(pack, credentials) &&
                packExpired(app, pack, credentials)
            ) return true
        }
        return autoRefreshExpired(app)
    }
}

/** Campus pack runtime that records session expiry/recovery for the active school account. */
internal fun campusPackRuntime(context: Context): CampusPackRuntime {
    val app = context.applicationContext
    return CampusPackRuntime(
        onSessionState = { pack, credentials, expired ->
            if (expired) CampusSessionStatusStore.markExpired(app, pack.id, credentials)
            else CampusSessionStatusStore.markValid(app, pack.id, credentials)
        },
    )
}
