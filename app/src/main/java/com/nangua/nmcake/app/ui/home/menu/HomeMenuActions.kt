package com.nangua.nmcake.app.ui.home.menu

import android.content.Intent
import androidx.compose.runtime.Composable
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.platform.LocalContext
import com.nangua.nmcake.CourseManagementActivity
import com.nangua.nmcake.R
import com.nangua.nmcake.app.ui.home.navigation.HomePaneNavigation
import com.nangua.nmcake.app.ui.unifiedImportIntent
import com.nangua.nmcake.core.ui.designsystem.AddMenuAction
import com.nangua.nmcake.core.ui.interaction.findActivity
import com.nangua.nmcake.core.ui.layout.HomeAdaptiveMetrics
import com.nangua.nmcake.feature.course.management.putCourseManagementInitialState
import com.nangua.nmcake.feature.experimental.colorosui.ColorOsCourseManagementActivity
import com.nangua.nmcake.feature.home.HomeSidebarDestination
import com.nangua.nmcake.model.AppState
import com.nangua.nmcake.transition.ActivityTransitionCoordinator
import com.nangua.nmcake.transition.TransitionRouteId

internal class HomeMenuActions(
    val overflow: List<AddMenuAction>,
    val openCourses: () -> Unit
)

/** Menu lists outlive recompositions. Launch with the latest context, schedule and pane state. */
@Composable
internal fun rememberHomeMenuActions(
    currentSchedule: State<AppState>,
    homeAdaptiveMetrics: HomeAdaptiveMetrics,
    panes: HomePaneNavigation,
    requests: HomeMenuRequests,
    latestOpenHomeActivityDestination: State<(TransitionRouteId, Intent) -> Unit>,
    parallelPhoneNavigation: Boolean,
    glowSystemMenus: Boolean,
    overflowActions: MutableState<List<AddMenuAction>>,
    openUnifiedImportPage: () -> Unit
): HomeMenuActions {
    val strings = LocalContext.current.resources
    val context = LocalContext.current
    val state by currentSchedule
    val latestOpenCourseManagement = rememberUpdatedState<() -> Unit> {
        if (homeAdaptiveMetrics.isTabletLandscape) {
            panes.requestExit { panes.showPane(HomeSidebarDestination.Courses) }
        } else {
            latestOpenHomeActivityDestination.value(
                TransitionRouteId.HomeToCourseManagement,
                Intent(context, CourseManagementActivity::class.java)
                    .putCourseManagementInitialState(state)
            )
        }
    }
    val latestOpenImport = rememberUpdatedState<() -> Unit> {
        if (homeAdaptiveMetrics.isLargeScreen) {
            openUnifiedImportPage()
        } else {
            latestOpenHomeActivityDestination.value(TransitionRouteId.HomeToEduImport, unifiedImportIntent(context))
        }
    }
    val homeAddActions = remember(requests) {
        listOf(
            AddMenuAction(R.drawable.ic_ai_import, strings.getString(R.string.home_import)) {
                latestOpenImport.value()
            },
            AddMenuAction(R.drawable.ic_courses, strings.getString(R.string.home_courses)) {
                latestOpenCourseManagement.value()
            },
            AddMenuAction(R.drawable.ic_material_event, strings.getString(R.string.home_jump)) {
                requests.jumpWeek()
            },
            AddMenuAction(R.drawable.ic_settings, strings.getString(R.string.settings_schedule)) {
                requests.quickSettings()
            },
            AddMenuAction(R.drawable.ic_schedule_layers, strings.getString(R.string.home_schedules)) {
                requests.scheduleManager()
            }
        )
    }

    val latestNativeCourseManagement = rememberUpdatedState<() -> Unit> {
        val activity = context.findActivity()
        if (activity != null && !activity.isFinishing) {
            ActivityTransitionCoordinator.openImmediate(activity, TransitionRouteId.HomeMenuToCourseManagement,
                Intent(context, ColorOsCourseManagementActivity::class.java)
                    .putCourseManagementInitialState(state))
        }
    }
    val nativeOverflowActions = remember(homeAddActions) {
        listOf(AddMenuAction(R.drawable.ic_courses, strings.getString(R.string.home_courses)) { latestNativeCourseManagement.value() }) +
            homeAddActions.takeLast(3)
    }
    val legacyOverflowActions = remember(homeAddActions, parallelPhoneNavigation) {
        if (parallelPhoneNavigation) homeAddActions.drop(1) else homeAddActions
    }
    SideEffect {
        overflowActions.value = if (glowSystemMenus && !parallelPhoneNavigation) homeAddActions else nativeOverflowActions
    }
    return remember(legacyOverflowActions) {
        HomeMenuActions(legacyOverflowActions) { latestOpenCourseManagement.value() }
    }
}
