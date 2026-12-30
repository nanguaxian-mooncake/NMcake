package com.nangua.nmcake.app.ui.home.course

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.unit.Dp
import com.nangua.nmcake.app.ui.Screen
import com.nangua.nmcake.feature.home.overlay.CourseCopyController
import com.nangua.nmcake.feature.home.overlay.HomeAnchoredOverlayRequest
import com.nangua.nmcake.feature.home.week.resolveLiveOverlapEntriesForDay
import com.nangua.nmcake.model.CourseEntity
import com.nangua.nmcake.model.HomeMode
import com.nangua.nmcake.model.PeriodEntity
import com.nangua.nmcake.model.ScheduleConfigEntity

private data class EditingContext(
    val screen: Screen, val mode: HomeMode, val schedule: Int,
    val menu: HomeAnchoredOverlayRequest?, val pickerVisible: Boolean
)

private data class GridViewport(val week: Int, val width: Dp, val height: Dp)

/** An editor owns its add preview. Navigation drops copy mode, paging only drops its destination. */
@Composable
internal fun HomeCourseEditing.BindCourseContext(
    copy: CourseCopyController,
    screen: Screen, mode: HomeMode, visibleSchedule: Int,
    menu: HomeAnchoredOverlayRequest?, pickerVisible: Boolean,
    week: Int, width: Dp, height: Dp,
    config: ScheduleConfigEntity, periods: List<PeriodEntity>, courses: List<CourseEntity>,
    canSelectSlot: Boolean
) {
    val context = EditingContext(screen, mode, visibleSchedule, menu, pickerVisible)
    val viewport = GridViewport(week, width, height)
    LaunchedEffect(viewport, config.id, periods, courses) { addition.clear() }
    val creating = registry.sessions.any { it.visible && it.retainedRequest?.creating == true }
    LaunchedEffect(canSelectSlot, creating) {
        if (!canSelectSlot && !creating) addition.clear()
    }

    val session = overlap.session
    if (session != null) {
        LaunchedEffect(courses, periods, config, session.week, session.weekday) {
            val active = overlap.session ?: return@LaunchedEffect
            overlap.syncWithLiveEntries(resolveLiveOverlapEntriesForDay(
                courses = courses, periods = periods, config = config,
                week = active.week, weekday = active.weekday,
                anchorCourseIds = active.entries.map { it.course.id }.toSet()
            ))
        }
    }
    LaunchedEffect(context, viewport) {
        shortcuts.reset()
        overlap.reset()
    }
    LaunchedEffect(context) { copy.reset() }
    LaunchedEffect(viewport) {
        if (copy.busy) copy.reset() else copy.clearSelection()
    }
}
