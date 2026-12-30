package com.nangua.nmcake.app.ui.home.scene

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.layer.GraphicsLayer
import androidx.compose.ui.graphics.rememberGraphicsLayer
import com.itos.coui.backdrop.CouiBackdrop
import com.sleepdown.backdrop.Backdrop
import com.sleepdown.backdrop.backdrops.LayerBackdrop
import com.nangua.nmcake.glass.GlassBackdropDomain
import com.nangua.nmcake.glass.GlassBackendPolicy
import com.nangua.nmcake.glass.GlassSamplingLink
import com.nangua.nmcake.glass.GlassSceneState
import com.nangua.nmcake.glass.GlassTopologyNode
import com.nangua.nmcake.glass.GlassTopologyNodeRole
import com.nangua.nmcake.glass.rememberGlassCombinedBackdrop
import com.nangua.nmcake.glass.rememberGlassLayerBackdrop
import com.nangua.nmcake.glass.rememberGlassSceneState
import com.nangua.nmcake.backdrop.rememberHomeToolbarBackdrop
import com.nangua.nmcake.ui.designsystem.rememberCenteredDialogSceneBackdrop

/** All backdrop producers for one Home composition. Consumers must stay outside their source. */
internal class HomeSceneSources(
    val state: GlassSceneState,
    val layer: GraphicsLayer,
    val cachedWeek: LayerBackdrop,
    val background: LayerBackdrop,
    val courseWallpaper: LayerBackdrop,
    val content: LayerBackdrop,
    val picker: LayerBackdrop,
    val centeredDialog: LayerBackdrop,
    val chrome: Backdrop,
    val toolbar: CouiBackdrop,
    val campusPanel: LayerBackdrop,
)

@Composable
internal fun rememberHomeSceneSources(): HomeSceneSources {
    val glassBackendPolicy = remember { GlassBackendPolicy.LargeGlass }
    val glassSceneState = rememberGlassSceneState(
        sceneId = "home",
        backendPolicy = glassBackendPolicy
    )
    val screenGraphicsLayer = rememberGraphicsLayer()
    // The week grid is already recorded into this layer for Morph motion. Reuse that GPU layer
    // as the personalization backdrop producer so the glass does not traverse every live
    // week-card RenderNode again on each animation frame.
    val cachedWeekHomeBackdrop = rememberGlassLayerBackdrop(
        domain = GlassBackdropDomain.Content,
        providerId = "home-cached-week-scene",
        sceneState = glassSceneState,
        graphicsLayer = screenGraphicsLayer
    )
    val backgroundBackdrop = rememberGlassLayerBackdrop(
        domain = GlassBackdropDomain.Background,
        providerId = "home-background",
        sceneState = glassSceneState
    )
    // Record before page translation/rounding. Course cards compare their relative position
    // with this moving origin; the wallpaper pixels and shared blur stay unchanged on a tab switch.
    val courseWallpaperBackdrop = rememberGlassLayerBackdrop(
        domain = GlassBackdropDomain.Background,
        providerId = "home-course-wallpaper",
        sceneState = glassSceneState
    )
    val contentBackdrop = rememberGlassLayerBackdrop(
        domain = GlassBackdropDomain.Content,
        providerId = "home-content",
        sceneState = glassSceneState
    )
    val pickerSceneBackdrop = rememberGlassLayerBackdrop(
        domain = GlassBackdropDomain.PickerScene,
        providerId = "home-picker-scene",
        sceneState = glassSceneState
    )
    val centeredDialogSceneBackdrop = rememberCenteredDialogSceneBackdrop(
        providerId = "home-centered-dialog-scene"
    )
    val chromeBackdrop = rememberGlassCombinedBackdrop(backgroundBackdrop, contentBackdrop)
    val homeToolbarBackdrop = rememberHomeToolbarBackdrop()
    val campusPanelBackdrop = rememberGlassLayerBackdrop(
        domain = GlassBackdropDomain.Background,
        providerId = "home-campus-panel",
        sceneState = glassSceneState
    )
    remember(glassSceneState) {
        glassSceneState.requireValidTopology(
            nodes = listOf(
                GlassTopologyNode("home-background", GlassBackdropDomain.Background, GlassTopologyNodeRole.Producer),
                GlassTopologyNode("home-content", GlassBackdropDomain.Content, GlassTopologyNodeRole.Producer),
                GlassTopologyNode("home-chrome", GlassBackdropDomain.ChromeCombined, GlassTopologyNodeRole.Consumer),
                GlassTopologyNode("home-picker", GlassBackdropDomain.PickerScene, GlassTopologyNodeRole.Producer),
                GlassTopologyNode("home-dialog", GlassBackdropDomain.DialogBridge, GlassTopologyNodeRole.Consumer),
                GlassTopologyNode("home-cached-week", GlassBackdropDomain.Content, GlassTopologyNodeRole.Producer),
                GlassTopologyNode("home-campus-panel", GlassBackdropDomain.Background, GlassTopologyNodeRole.Producer),
                GlassTopologyNode(
                    "home-personalization",
                    GlassBackdropDomain.ChromeCombined,
                    GlassTopologyNodeRole.Consumer
                )
            ),
            links = listOf(
                GlassSamplingLink("home-background", "home-chrome"),
                GlassSamplingLink("home-content", "home-chrome"),
                GlassSamplingLink("home-background", "home-dialog"),
                GlassSamplingLink("home-content", "home-dialog"),
                GlassSamplingLink("home-cached-week", "home-personalization")
            )
        )
    }
    return remember(
        glassSceneState, screenGraphicsLayer, cachedWeekHomeBackdrop, backgroundBackdrop,
        courseWallpaperBackdrop, contentBackdrop, pickerSceneBackdrop, centeredDialogSceneBackdrop,
        chromeBackdrop, homeToolbarBackdrop, campusPanelBackdrop
    ) {
        HomeSceneSources(
            glassSceneState, screenGraphicsLayer, cachedWeekHomeBackdrop, backgroundBackdrop,
            courseWallpaperBackdrop, contentBackdrop, pickerSceneBackdrop, centeredDialogSceneBackdrop,
            chromeBackdrop, homeToolbarBackdrop, campusPanelBackdrop
        )
    }
}
