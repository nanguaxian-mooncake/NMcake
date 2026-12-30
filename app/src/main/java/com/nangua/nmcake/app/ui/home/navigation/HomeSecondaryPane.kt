package com.nangua.nmcake.app.ui.home.navigation

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.saveable.SaveableStateHolder
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import com.sleepdown.backdrop.Backdrop
import com.nangua.nmcake.app.state.ScheduleViewModel
import com.nangua.nmcake.app.ui.UnifiedImportPage
import com.nangua.nmcake.app.ui.openHomeSettingsDetail
import com.nangua.nmcake.core.ui.interaction.LandscapePageTransition
import com.nangua.nmcake.feature.course.management.LandscapeCourseManagementPane
import com.nangua.nmcake.feature.home.HomeSidebarDestination
import com.nangua.nmcake.feature.home.LocalHomePaneVisible
import com.nangua.nmcake.feature.settings.SettingsScreen
import com.nangua.nmcake.model.AppState
import com.nangua.nmcake.ui.settings.DetailActivityFloatingOverlayHost
import com.nangua.nmcake.ui.settings.LocalDetailActivityFloatingOverlayHost

@Composable
internal fun HomeSecondaryPane(
    navigation: HomePaneNavigation,
    state: AppState,
    viewModel: ScheduleViewModel,
    rootPageStateHolder: SaveableStateHolder,
    backgroundBackdrop: Backdrop,
    importFloatingOverlayHost: DetailActivityFloatingOverlayHost,
    onImported: (Int) -> Unit
) {
    val context = LocalContext.current
    LandscapePageTransition(
        navigation.destination,
        modifier = Modifier.fillMaxSize(),
        onMovingChange = { navigation.moving = it }
    ) { destination ->
        when (destination) {
            HomeSidebarDestination.Courses -> LandscapeCourseManagementPane(
                visible = LocalHomePaneVisible.current.value,
                state = state, onSave = viewModel::saveManagedCourseGroup,
                onDelete = { viewModel.deleteManagedCourses(state.config.id, it) },
                onExitHandlerChange = { navigation.courseExitHandler = it }
            )
            HomeSidebarDestination.EduImport -> CompositionLocalProvider(
                LocalDetailActivityFloatingOverlayHost provides importFloatingOverlayHost
            ) {
                rootPageStateHolder.SaveableStateProvider("unified-import") {
                    UnifiedImportPage(
                        state = state,
                        viewModel = viewModel,
                        form = navigation.importForm,
                        embedded = true,
                        active = navigation.activeDestination == destination,
                        onBack = { navigation.requestExit(navigation::showHome) },
                        onImported = onImported
                    )
                }
            }
            else -> rootPageStateHolder.SaveableStateProvider("settings") {
                SettingsScreen(
                    active = navigation.activeDestination == destination,
                    onExitStateChange = { navigation.settingsExit = it },
                    state = state,
                    backdrop = backgroundBackdrop,
                    onPageChange = { context.openHomeSettingsDetail(it, state.config.id) },
                    onSave = { _, _ -> viewModel.refreshNotificationsAfterSave() },
                    onSaveAdjustments = viewModel::commitScheduleAdjustments,
                    onUpdateConfig = viewModel::saveNotificationSettings,
                    onUpdateGeneralConfig = viewModel::saveGeneralSettings,
                    onUpdateHomeChromeBlurScale = viewModel::saveHomeChromeBlurScale,
                    onPreviewLiveUpdate = viewModel::previewLiveUpdate
                )
            }
        }
    }
}
