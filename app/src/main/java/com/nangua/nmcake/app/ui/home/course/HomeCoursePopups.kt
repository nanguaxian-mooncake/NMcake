package com.nangua.nmcake.app.ui.home.course

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.ui.platform.LocalContext
import com.nangua.nmcake.CourseEntity
import com.nangua.nmcake.app.ui.home.scene.HomeOverlayBackdrops
import com.nangua.nmcake.app.ui.home.scene.HomeSceneSources
import com.nangua.nmcake.core.ui.layout.HomeAdaptiveMetrics
import com.nangua.nmcake.feature.course.editor.CourseEditorSourceHandoff
import com.nangua.nmcake.feature.home.HomeSidebarState
import com.nangua.nmcake.feature.home.overlay.CourseCopyController
import com.nangua.nmcake.feature.home.overlay.CourseCopyOverlay
import com.nangua.nmcake.feature.home.overlay.CourseOverlapOverlay
import com.nangua.nmcake.feature.home.overlay.CourseShortcutOverlay
import com.nangua.nmcake.feature.home.overlay.CourseShortcutRequest
import com.nangua.nmcake.feature.home.overlay.OverlapEditorTarget
import com.nangua.nmcake.model.AppState

/** Keep the shortcut above the copy layer, with the overlap preview drawn last. */
@Composable
internal fun HomeCoursePopups(
    currentSchedule: State<AppState>,
    visualState: AppState,
    scene: HomeSceneSources,
    overlays: HomeOverlayBackdrops,
    homeAdaptiveMetrics: HomeAdaptiveMetrics,
    homeSidebarState: HomeSidebarState,
    courseCopy: CourseCopyController,
    editing: HomeCourseEditing,
    onEdit: (CourseShortcutRequest, CourseEditorSourceHandoff?) -> Boolean,
    onSave: (List<CourseEntity>, List<CourseEntity>, Int?) -> Unit,
    onDelete: (List<CourseEntity>, Int?) -> Unit
) {
    val state by currentSchedule
    val resources = LocalContext.current.resources
    CourseCopyOverlay(courseCopy, visualState.config, scene.centeredDialog, scene.background)
    CourseShortcutOverlay(
        controller = editing.shortcuts,
        config = visualState.config,
        backdrop = scene.centeredDialog,
        cardBackdrop = scene.background,
        onEdit = onEdit,
        onCopy = { source, draft -> courseCopy.begin(source, draft) },
        onRemove = { course, week -> onDelete(listOf(course), week) }
    )
    CourseOverlapOverlay(
        controller = editing.overlap,
        state = state,
        periods = visualState.periods,
        config = visualState.config,
        adaptiveMetrics = homeAdaptiveMetrics,
        contentInsets = PaddingValues(
            start = homeSidebarState.targetContentInset,
            top = homeSidebarState.targetContentTopInset,
            end = homeSidebarState.endInset
        ),
        backdrop = overlays.overlap,
        cardBackdrop = overlays.overlapCard,
        resolveEditorTarget = { entry ->
            if (entry.editingAllowed) {
                OverlapEditorTarget(
                    course = entry.course,
                    targetWeek = entry.week,
                    contextMessage = null
                )
            } else {
                entry.adjustedOccurrenceDate?.let { date ->
                    adjustedEditorTarget(state, entry.course.id, date, entry.week, resources)?.let { target ->
                        OverlapEditorTarget(target.course, target.week, target.message)
                    }
                }
            }
        },
        onSaveCourse = onSave,
        onDeleteCourse = onDelete
    )
}
