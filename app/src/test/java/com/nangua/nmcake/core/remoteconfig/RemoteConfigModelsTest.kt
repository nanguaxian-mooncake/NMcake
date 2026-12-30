package com.nangua.nmcake.core.remoteconfig

import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Test

class RemoteConfigModelsTest {
    private val json = Json { ignoreUnknownKeys = true }

    @Test
    fun bootstrapParsesUnknownFieldsAndOptionalSections() {
        val bootstrap = json.decodeFromString<RemoteBootstrap>(
            """{"schemaVersion":1,"serverTime":1787000000,"notices":[],"agreements":{"privacy":null,"terms":null},"ai":null,"future":true}"""
        )
        assertEquals(1, bootstrap.schemaVersion)
        assertEquals(1787000000L, bootstrap.serverTime)
        assertFalse(bootstrap.notices.isNotEmpty())
        assertFalse(bootstrap.transitions.sharedViewKitEnabled)
    }

    @Test
    fun retiredVendorSwitchesCannotEnableTheNewBackendAndOldCachesStillParse() {
        val old = json.decodeFromString<RemoteBootstrap>(
            """{"schemaVersion":1,"serverTime":10,"transitions":{"oplusViewSeamlessEnabled":true,"oplusRouteAllowlist":["course_management_to_detail"]}}"""
        )
        assertFalse(old.transitions.sharedViewKitEnabled)
        assertEquals(emptySet<String>(), old.transitions.sharedViewKitRouteAllowlist)
    }

    @Test
    fun bootstrapRoundTripsTransitionsAndAgreements() {
        val original = RemoteBootstrap(
            schemaVersion = 1,
            serverTime = 1794900000,
            agreements = RemoteAgreementSet(
                privacy = RemoteAgreementSummary(2, "隐私政策", "https://nmcake.pwapi.cn/a/privacy", true, false)
            ),
            transitions = RemoteTransitionConfig(
                sharedViewKitEnabled = true,
                sharedViewKitRouteAllowlist = setOf("home_to_settings")
            )
        )
        val encoded = json.encodeToString(RemoteBootstrap.serializer(), original)
        assertEquals(original, json.decodeFromString<RemoteBootstrap>(encoded))
        assertNull(json.decodeFromString<RemoteBootstrap>("""{"schemaVersion":1,"serverTime":1}""").bootstrapNotice())
    }
}

private fun RemoteBootstrap.bootstrapNotice(): RemoteNotice? = notices.firstOrNull()
