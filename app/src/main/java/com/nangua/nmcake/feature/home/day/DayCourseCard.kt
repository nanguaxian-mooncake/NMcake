package com.nangua.nmcake.feature.home.day

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color as ComposeColor
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import androidx.core.graphics.get
import com.sleepdown.backdrop.Backdrop
import com.sleepdown.backdrop.effects.blur
import com.kyant.shapes.Capsule
import com.kyant.shapes.RoundedRectangle
import com.nangua.nmcake.core.ui.interaction.CardForeground
import com.nangua.nmcake.CourseEntity
import com.nangua.nmcake.PeriodEntity
import com.nangua.nmcake.ScheduleConfigEntity
import com.nangua.nmcake.core.ui.chrome.LocalEditingCourseId
import com.nangua.nmcake.core.ui.text.CourseCardText
import com.nangua.nmcake.courseTimeLabel
import com.nangua.nmcake.defaultConfig
import com.nangua.nmcake.feature.agent.homeCountdownShockwave
import com.nangua.nmcake.feature.course.editor.CourseEditorDayAppearance
import com.nangua.nmcake.feature.course.editor.LocalCourseEditorFlightRegistry
import com.nangua.nmcake.feature.course.card.CourseAdjustmentBadge
import com.nangua.nmcake.feature.course.card.LocalAdjustedCourseEditor
import com.nangua.nmcake.feature.course.card.courseBadgeCornerAnchor
import com.nangua.nmcake.feature.home.homeSwitchGroup
import com.nangua.nmcake.feature.home.overlay.CourseBoundsSource
import com.nangua.nmcake.feature.home.overlay.courseRemovalMotion
import com.nangua.nmcake.glass.ui.CourseGlassCard
import com.nangua.nmcake.glass.ui.MutedCourseLightColor
import com.nangua.nmcake.glass.ui.courseCardBaseColor
import com.nangua.nmcake.glass.ui.courseCardUsesAssignments
import java.time.LocalDate
import com.nangua.nmcake.feature.course.card.DayCourseCardContent
import com.nangua.nmcake.feature.course.card.DayCourseCardCornerRadius
import com.nangua.nmcake.feature.course.card.homeCourseTextColor
import com.nangua.nmcake.feature.course.card.homeForegroundColor

@Composable
internal fun DayTimelineCourse(
    course: CourseEntity,
    currentWeek: Int,
    periods: List<PeriodEntity>,
    cardColor: ComposeColor,
    backdrop: Backdrop?,
    config: ScheduleConfigEntity,
    onCourseClick: (CourseEntity, Int, Rect?) -> Unit,
    tabletFontScale: Float = 1f,
    readOnly: Boolean,
    muted: Boolean,
    occurrenceDate: LocalDate,
) {
    val adjustedEditor = LocalAdjustedCourseEditor.current
    val pageForeground = homeForegroundColor(config)
    val foreground = homeCourseTextColor(config, course, pageForeground, muted)
    Column(
        modifier = Modifier.homeSwitchGroup().homeCountdownShockwave(),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        CourseGlassCard(
            backdrop = backdrop,
            config = config,
            course = course,
            modifier = Modifier.wrapContentWidth(),
            shape = Capsule(),
            expandedOutlineLight = true,
            muted = muted
        ) {
            CourseCardText(
                courseTimeLabel(course, periods),
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                style = MaterialTheme.typography.labelLarge,
                color = foreground,
                coloredText = !muted && config.courseCardColoredTextEnabled,
                fontWeight = if (!muted && config.courseCardColoredTextEnabled) FontWeight.Bold else null
            )
        }
        CourseCard(course, periods, showTime = false, showWeeks = false, cardColor = cardColor, backdrop = backdrop, config = config,
            onClick = { sourceBounds ->
                if (readOnly) adjustedEditor?.invoke(course.id, occurrenceDate, sourceBounds)
                else onCourseClick(course, currentWeek, sourceBounds)
            }, tabletFontScale = tabletFontScale, displayedWeek = currentWeek, muted = muted,
            adjustmentLabel = if (readOnly) { if (muted) "停" else "补" } else null)
    }
}

@Composable
fun CourseCard(course: CourseEntity, periods: List<PeriodEntity>, showTime: Boolean = true, showWeeks: Boolean = true, cardColor: ComposeColor = MaterialTheme.colorScheme.surfaceVariant, backdrop: Backdrop? = null, config: ScheduleConfigEntity = defaultConfig(), onClick: ((Rect?) -> Unit)? = null, tabletFontScale: Float = 1f, displayedWeek: Int? = null, muted: Boolean = false, adjustmentLabel: String? = null) {
    val resolvedCardColor = if (muted) MutedCourseLightColor else if (courseCardUsesAssignments(config)) courseCardBaseColor(config, course) else cardColor
    val ownBounds = remember(course.id) { arrayOfNulls<Rect>(1) }
    val visibleBounds = remember(course.id) { arrayOfNulls<Rect>(1) }
    val flightRegistry = LocalCourseEditorFlightRegistry.current
    val foreground = remember(course, displayedWeek, adjustmentLabel) { CardForeground() }
    val openEditor by androidx.compose.runtime.rememberUpdatedState<() -> Unit> {
        val bounds = ownBounds[0]
        val visible = visibleBounds[0]
        if (bounds != null && visible != null) flightRegistry?.captureSource(
            bounds, visible, foreground, CourseEditorDayAppearance(course, periods, showTime, showWeeks,
                tabletFontScale, muted, adjustmentLabel, cornerRadius = DayCourseCardCornerRadius, backdrop = backdrop))
        onClick?.invoke(bounds)
    }
    val editorTapOwner = remember(course.id, displayedWeek, adjustmentLabel) { Any() }
    androidx.compose.runtime.DisposableEffect(flightRegistry, editorTapOwner, onClick != null) {
        if (onClick != null) flightRegistry?.registerTarget(editorTapOwner, displayedWeek, day = true,
            bounds = { visibleBounds[0] }, open = { openEditor() })
        onDispose { flightRegistry?.removeTarget(editorTapOwner) }
    }
    val editId = LocalEditingCourseId.current
    val boundsModifier = Modifier
        .onGloballyPositioned { coordinates ->
            // boundsInRoot intersects LazyColumn's clip. Morph the complete card, including
            // a partially scrolled title, rather than stretching its visible fragment.
            val topLeft = coordinates.localToRoot(Offset.Zero)
            val bottomRight = coordinates.localToRoot(
                Offset(coordinates.size.width.toFloat(), coordinates.size.height.toFloat())
            )
            ownBounds[0] = Rect(topLeft, bottomRight)
            visibleBounds[0] = coordinates.boundsInRoot()
        }
    CourseBoundsSource(
        visible = editId != course.id && course.id !in
            com.nangua.nmcake.core.ui.chrome.LocalEditingCourseIds.current,
        modifier = Modifier.fillMaxWidth(),
    ) { sharedModifier ->
    Box(
        modifier = sharedModifier.then(boundsModifier).then(
            if (displayedWeek != null) Modifier.courseRemovalMotion(course, displayedWeek, resolvedCardColor) else Modifier
        )
    ) {
        CourseGlassCard(
            backdrop = backdrop,
            config = config,
            course = course,
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedRectangle(DayCourseCardCornerRadius),
            // Lazy rows are detached/reused while scrolling and paging. Share the wallpaper
            // blur, but record each visible row's current sample on draw instead of retaining
            // its position-dependent display list across those lifecycle transitions.
            expandedOutlineLight = true,
            muted = muted,
            onClick = if (onClick != null) ({ openEditor() }) else null
        ) {
            DayCourseCardContent(
                modifier = foreground.record(Modifier),
                course = course,
                periods = periods,
                showTime = showTime,
                showWeeks = showWeeks,
                tabletFontScale = tabletFontScale,
                config = config,
                muted = muted,
                adjustmentLabel = adjustmentLabel
            )
        }
        adjustmentLabel?.let {
            CourseAdjustmentBadge(it, config,
                Modifier.align(Alignment.BottomEnd).courseBadgeCornerAnchor(DayCourseCardCornerRadius).zIndex(7f))
        }
    }
    }
}
