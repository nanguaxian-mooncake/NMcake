package com.nangua.nmcake.core.remoteconfig

import kotlinx.serialization.Serializable

@Serializable
data class RemoteBootstrap(
    val schemaVersion: Int,
    val serverTime: Long,
    val notices: List<RemoteNotice> = emptyList(),
    val agreements: RemoteAgreementSet = RemoteAgreementSet(),
    val transitions: RemoteTransitionConfig = RemoteTransitionConfig()
)

/** Server-side kill switches. Missing or stale configuration always keeps native transitions off. */
@Serializable
data class RemoteTransitionConfig(
    val sharedViewKitEnabled: Boolean = false,
    val sharedViewKitRouteAllowlist: Set<String> = emptySet()
)

@Serializable
data class RemoteNotice(
    val id: Long,
    val title: String,
    val content: String,
    val severity: String,
    val displayMode: String,
    val startAt: Long,
    val endAt: Long? = null,
    val minVersionCode: Long? = null,
    val maxVersionCode: Long? = null,
    val enabled: Boolean = true
)

@Serializable
data class RemoteAgreementSet(
    val privacy: RemoteAgreementSummary? = null,
    val terms: RemoteAgreementSummary? = null
)

@Serializable
data class RemoteAgreementSummary(
    val version: Long,
    val title: String,
    val url: String,
    val required: Boolean,
    val forceReaccept: Boolean
)

data class RemoteExperienceState(
    val agreement: RemoteAgreementSummary? = null,
    val notice: RemoteNotice? = null
)

data class RemoteConfigState(
    val bootstrap: RemoteBootstrap? = null,
    val lastFetchTimeMillis: Long = 0L,
    val lastError: String? = null,
    val isRefreshing: Boolean = false
)
