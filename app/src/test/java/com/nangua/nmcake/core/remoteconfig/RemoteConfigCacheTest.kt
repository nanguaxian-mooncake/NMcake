package com.nangua.nmcake.core.remoteconfig

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class RemoteConfigCacheTest {
    @Test
    fun bootstrapCacheRoundTripsAndRejectsCorruption() {
        val original = RemoteBootstrap(
            schemaVersion = 1,
            serverTime = 1_787_000_000,
            notices = listOf(
                RemoteNotice(7, "维护通知", "正文", "warning", "dialog", 1_786_000_000)
            ),
            agreements = RemoteAgreementSet(
                privacy = RemoteAgreementSummary(1, "隐私政策", "https://nmcake.pwapi.cn/public/agreements/privacy/1", true, true)
            ),
            transitions = RemoteTransitionConfig(sharedViewKitEnabled = true)
        )

        val encoded = RemoteConfigCacheCodec.encode(original)
        assertEquals(original, RemoteConfigCacheCodec.decode(encoded))
        assertNull(RemoteConfigCacheCodec.decode("{not-json"))
    }
}
