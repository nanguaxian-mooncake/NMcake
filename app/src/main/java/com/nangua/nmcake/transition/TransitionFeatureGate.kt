package com.nangua.nmcake.transition

import com.nangua.nmcake.core.remoteconfig.SleepDownRemoteConfig
import com.nangua.nmcake.core.remoteconfig.*
import com.nangua.nmcake.BuildConfig

internal object TransitionFeatureGate {
    fun allowsSharedViewKit(route: TransitionRouteSpec): Boolean =
        BuildConfig.SLEEPDOWN_EXPERIMENTAL_FEATURES &&
            !BuildConfig.SLEEPDOWN_SHARED_VIEW_KIT_DISABLED_FOR_BUILD &&
            TransitionFeaturePolicy.allowsSharedViewKit(route,
                SleepDownRemoteConfig.state.value.bootstrap?.transitions,
                localPilot = BuildConfig.SLEEPDOWN_SHARED_VIEW_KIT_TEST)
}

internal object TransitionFeaturePolicy {
    fun allowsSharedViewKit(route: TransitionRouteSpec, config: RemoteTransitionConfig?, localPilot: Boolean = false): Boolean =
        route.nativePolicy == TransitionNativePolicy.SharedViewKitAllowlisted &&
            (localPilot || config?.sharedViewKitEnabled == true && route.id.wireName in config.sharedViewKitRouteAllowlist)
}
