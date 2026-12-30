package com.nangua.nmcake.app.ui.home.scene

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import com.nangua.nmcake.app.ui.Screen
import com.nangua.nmcake.core.performance.PerformanceAnimationState
import com.nangua.nmcake.core.performance.RefreshCadenceDiagnostics
import com.nangua.nmcake.core.performance.StartupJankStats
import com.nangua.nmcake.core.performance.StartupPhase
import com.nangua.nmcake.core.ui.material.PersonalizeCardAlphaSlider
import com.nangua.nmcake.core.ui.material.PersonalizeCardBlurSlider
import com.nangua.nmcake.core.ui.material.PersonalizeCardFontSlider
import com.nangua.nmcake.core.ui.material.PersonalizeCardRefractionSlider
import com.nangua.nmcake.core.ui.material.PersonalizeWallpaperBlurSlider
import com.nangua.nmcake.core.ui.material.PersonalizeWallpaperBrightnessSlider
import com.nangua.nmcake.core.ui.material.PersonalizeWeekHeightSlider
import com.nangua.nmcake.feature.course.editor.CourseEditorOverlayPhase
import com.nangua.nmcake.feature.home.overlay.HomeAnchoredMorphState
import com.nangua.nmcake.feature.home.overlay.HomeAnchoredOverlayKind
import com.nangua.nmcake.feature.home.overlay.HomeAnchoredOverlayPhase
import com.nangua.nmcake.glass.GlassPerformanceDiagnostics
import com.nangua.nmcake.glass.GlassRenderPhase
import com.nangua.nmcake.glass.GlassSceneState
import com.nangua.nmcake.model.HomeMode

/** Keep animation labels, the render phase and frame diagnostics in sync. */
@Composable
internal fun trackHomeScene(
    glassSceneState: GlassSceneState,
    startupPhase: StartupPhase,
    screen: Screen,
    homeMode: HomeMode,
    activeHomeAnchoredOverlay: HomeAnchoredOverlayKind?,
    homeAnchoredMorphState: HomeAnchoredMorphState,
    sliderKey: String?,
    courseEditorOverlayPhase: CourseEditorOverlayPhase,
    homeDialogVisible: Boolean
): String {
    val homeAnchoredKindLabel = when (homeAnchoredMorphState.renderedKind) {
        HomeAnchoredOverlayKind.Add -> "AddMenu"
        HomeAnchoredOverlayKind.Personalize -> "Personalize"
        null -> "Unknown"
    }
    val startupAnimation = when {
        sliderKey != null -> "PersonalizeSliderDrag"
        homeAnchoredMorphState.phase != HomeAnchoredOverlayPhase.Idle -> when (homeAnchoredMorphState.phase) {
            HomeAnchoredOverlayPhase.Preparing -> if (homeAnchoredKindLabel == "Personalize") {
                "PersonalizePrepare"
            } else "HomeAnchoredPrepare:$homeAnchoredKindLabel"
            HomeAnchoredOverlayPhase.Opening -> if (homeAnchoredKindLabel == "Personalize") {
                "PersonalizeOpen"
            } else "HomeAnchoredOpen:$homeAnchoredKindLabel"
            HomeAnchoredOverlayPhase.Closing,
            HomeAnchoredOverlayPhase.Disposing -> if (homeAnchoredKindLabel == "Personalize") {
                "PersonalizeClose"
            } else "HomeAnchoredClose:$homeAnchoredKindLabel"
            HomeAnchoredOverlayPhase.Open -> "Idle"
            HomeAnchoredOverlayPhase.Idle -> "Idle"
        }
        courseEditorOverlayPhase == CourseEditorOverlayPhase.Preparing -> "CourseEditorPrepare"
        courseEditorOverlayPhase == CourseEditorOverlayPhase.Opening -> "CourseEditorOpen"
        courseEditorOverlayPhase == CourseEditorOverlayPhase.Closing ||
            courseEditorOverlayPhase == CourseEditorOverlayPhase.Disposing -> "CourseEditorClose"
        homeDialogVisible -> "DialogOpen"
        else -> "Idle"
    }
    val glassRenderPhase = when {
        startupAnimation.contains("Prepare", ignoreCase = true) -> GlassRenderPhase.Preparing
        startupAnimation.contains("Close", ignoreCase = true) -> GlassRenderPhase.Closing
        startupAnimation != "Idle" -> GlassRenderPhase.Moving
        else -> GlassRenderPhase.Live
    }
    LaunchedEffect(glassRenderPhase) {
        glassSceneState.synchronizePhase(glassRenderPhase)
    }
    PerformanceAnimationState(startupAnimation, startupAnimation != "Idle")
    GlassPerformanceDiagnostics(glassSceneState, startupAnimation)
    RefreshCadenceDiagnostics(
        enabled = startupAnimation != "Idle"
    )
    StartupJankStats(
        phase = startupPhase,
        screen = if (screen is Screen.Home) "Home" else if (screen is Screen.Config) "Settings" else "Other",
        animation = startupAnimation,
        personalizeMode = if (activeHomeAnchoredOverlay == HomeAnchoredOverlayKind.Personalize) {
            homeMode.name
        } else {
            "Idle"
        },
        personalizeSlider = when (sliderKey) {
            PersonalizeWallpaperBlurSlider -> "WallpaperBlur"
            PersonalizeWallpaperBrightnessSlider -> "WallpaperBrightness"
            PersonalizeWeekHeightSlider -> "WeekHeight"
            PersonalizeCardAlphaSlider -> "CardAlpha"
            PersonalizeCardBlurSlider -> "CardBlur"
            PersonalizeCardRefractionSlider -> "CardRefraction"
            PersonalizeCardFontSlider -> "CardFont"
            else -> "Idle"
        }
    )
    return startupAnimation
}
