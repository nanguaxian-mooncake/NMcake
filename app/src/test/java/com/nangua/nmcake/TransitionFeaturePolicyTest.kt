package com.nangua.nmcake

import com.nangua.nmcake.core.remoteconfig.*

import com.nangua.nmcake.transition.TransitionFeaturePolicy
import com.nangua.nmcake.transition.TransitionRouteCatalog
import com.nangua.nmcake.transition.TransitionRouteId
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class TransitionFeaturePolicyTest {
    @Test fun explicitLocalPilotKeepsUnadaptedRoutesOnLegacy() {
        val pilot = setOf(
            TransitionRouteId.CourseManagementToDetail,
            TransitionRouteId.AiHistoryToDetail,
            TransitionRouteId.ManualImportToHistory,
            TransitionRouteId.AiProgressToHistory,
            TransitionRouteId.HomeToEduImport,
            TransitionRouteId.HomeDockToImport,
            TransitionRouteId.HomeToCourseManagement,
            TransitionRouteId.QuickSheetToSettingsDetail,
            TransitionRouteId.SpecialCourseToEditor,
            TransitionRouteId.FeedbackToEditor,
            TransitionRouteId.WelcomeToHome,
        )
        for (id in TransitionRouteId.entries) {
            val route = TransitionRouteCatalog.get(id)
            assertTrue(
                (id in pilot) ==
                    TransitionFeaturePolicy.allowsSharedViewKit(route, null, localPilot = true)
            )
        }
    }

    private val nativeRoute = TransitionRouteCatalog.get(TransitionRouteId.CourseManagementToDetail)
    private val legacyOnlyRoute = TransitionRouteCatalog.get(TransitionRouteId.HomeToSettingsDetail)

    @Test
    fun missingOrDisabledConfigurationAlwaysUsesLegacy() {
        assertFalse(TransitionFeaturePolicy.allowsSharedViewKit(nativeRoute, null))
        assertFalse(
            TransitionFeaturePolicy.allowsSharedViewKit(
                nativeRoute,
                RemoteTransitionConfig(sharedViewKitEnabled = false)
            )
        )
    }

    @Test
    fun globalAndExactRouteSwitchesAreBothRequired() {
        assertFalse(
            TransitionFeaturePolicy.allowsSharedViewKit(
                nativeRoute,
                RemoteTransitionConfig(sharedViewKitEnabled = true)
            )
        )
        assertTrue(
            TransitionFeaturePolicy.allowsSharedViewKit(
                nativeRoute,
                RemoteTransitionConfig(
                    sharedViewKitEnabled = true,
                    sharedViewKitRouteAllowlist = setOf(nativeRoute.id.wireName)
                )
            )
        )
    }

    @Test
    fun aLegacyOnlyRouteCannotBeEnabledByRemoteConfiguration() {
        assertFalse(
            TransitionFeaturePolicy.allowsSharedViewKit(
                legacyOnlyRoute,
                RemoteTransitionConfig(
                    sharedViewKitEnabled = true,
                    sharedViewKitRouteAllowlist = setOf(legacyOnlyRoute.id.wireName)
                )
            )
        )
    }
}
