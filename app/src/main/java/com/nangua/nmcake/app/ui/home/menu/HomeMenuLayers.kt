package com.nangua.nmcake.app.ui.home.menu

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.ui.Alignment
import androidx.compose.ui.unit.dp
import androidx.compose.ui.platform.LocalContext
import com.nangua.nmcake.core.ui.chrome.homeActionIconPainter
import com.nangua.nmcake.feature.home.HomeMenuMotion
import com.nangua.nmcake.glass.ui.LocalAdaptiveGlass
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.zIndex
import com.sleepdown.backdrop.Backdrop
import com.nangua.nmcake.R
import com.nangua.nmcake.app.ui.Screen
import com.nangua.nmcake.core.ui.designsystem.AddMenuAction
import com.nangua.nmcake.core.ui.interaction.RetainedMorphLayer
import com.nangua.nmcake.core.ui.layout.HomeAdaptiveMetrics
import com.nangua.nmcake.feature.home.overlay.HomeAnchoredMorphOverlayHost
import com.nangua.nmcake.feature.home.overlay.HomeAnchoredOverlayKind
import com.nangua.nmcake.feature.home.overlay.HomeAnchoredOverlayPhase
import com.nangua.nmcake.model.HomeMode
import com.nangua.nmcake.model.ScheduleConfigEntity
import com.nangua.nmcake.ui.chrome.HomeIconButtonVisual

@Composable
internal fun HomeMenuLayers(
    menu: HomeMenuState,
    screen: Screen,
    config: ScheduleConfigEntity,
    backdrop: Backdrop?,
    legacyOverflowActions: List<AddMenuAction>,
    parallelPhoneNavigation: Boolean,
    homeMode: HomeMode,
    onHomeModeChange: (HomeMode) -> Unit,
    homeAdaptiveMetrics: HomeAdaptiveMetrics,
    awaitHomeBackgroundFrame: suspend () -> Unit,
    personalizationPreviewProgress: Float,
    personalizeContent: @Composable (Modifier) -> Unit,
    jumpWeek: @Composable () -> Unit
) {
    val strings = LocalContext.current.resources
    RetainedMorphLayer(
        returning = menu.motion.phase == HomeAnchoredOverlayPhase.Closing,
        zIndex = 24f,
        moving = menu.motion.phase != HomeAnchoredOverlayPhase.Open
    ) { anchoredFlightModifier ->
        HomeAnchoredMorphOverlayHost(
            request = if (screen is Screen.Home) menu.request else null,
            motionState = menu.motion,
            backdrop = backdrop,
            config = config,
            addActions = legacyOverflowActions,
            showModeSwitch = !parallelPhoneNavigation,
            homeMode = homeMode,
            onHomeModeChange = onHomeModeChange,
            adaptiveMetrics = homeAdaptiveMetrics,
            modifier = anchoredFlightModifier
                .graphicsLayer { alpha = if (menu.sourceHidden) 0f else 1f },
            awaitOpeningGate = awaitHomeBackgroundFrame,
            onDismissRequest = {
                menu.request = null
            },
            onAddMenuBoundsChanged = { menu.menuBoundsInRoot = it },
            suppressClose = menu.destinationOwnsButtonReturn,
            personalizePreviewProgress = personalizationPreviewProgress,
            sourceContent = { kind, sourceModifier ->
                val personalize = kind == HomeAnchoredOverlayKind.Personalize
                if (!personalize && menu.motion.menuMotion == HomeMenuMotion.Liquid && backdrop != null) {
                    // The morphing surface already paints the button. Only the glyph fades out.
                    Box(sourceModifier, contentAlignment = Alignment.Center) {
                        Icon(homeActionIconPainter(R.drawable.ic_more_horizontal), null, Modifier.size(20.dp),
                            tint = LocalAdaptiveGlass.current.contentColor)
                    }
                } else HomeIconButtonVisual(
                    backdrop = backdrop,
                    config = config,
                    iconRes = if (personalize) R.drawable.ic_edit else R.drawable.ic_more_horizontal,
                    contentDescription = if (personalize) strings.getString(R.string.home_customize) else strings.getString(R.string.home_more),
                    modifier = sourceModifier,
                    isInteractive = false
                )
            },
            personalizeContent = personalizeContent
        )

        jumpWeek()
    }
}
