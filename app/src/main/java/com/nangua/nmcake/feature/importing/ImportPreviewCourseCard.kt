package com.nangua.nmcake.feature.importing

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.kyant.shapes.RoundedRectangle
import com.nangua.nmcake.CourseEntity
import com.nangua.nmcake.PeriodEntity
import com.nangua.nmcake.R
import com.nangua.nmcake.ScheduleConfigEntity
import com.nangua.nmcake.core.locale.parityLabel
import com.nangua.nmcake.core.locale.periodsLabel
import com.nangua.nmcake.core.locale.weekdayName
import com.nangua.nmcake.core.locale.weeksLabel
import com.nangua.nmcake.ui.scaffold.settingsVisualConfig
import com.nangua.nmcake.ui.designsystem.sleepDownPanelForegroundColor
import com.nangua.nmcake.core.ui.text.readableAccentColor
import com.nangua.nmcake.courseTimeLabel
import com.nangua.nmcake.defaultConfig
import com.nangua.nmcake.domain.schedule.captureOriginalPeriodTimes
import com.nangua.nmcake.domain.schedule.isHiddenByPeriodAlignment
import com.nangua.nmcake.domain.schedule.projectCourseArrangement
import com.nangua.nmcake.domain.schedule.effectiveArrangementOrNull
import com.nangua.nmcake.glass.ui.courseCardBaseColor
import com.nangua.nmcake.hasCustomTime

@Composable
fun ImportPreviewCourseCard(
    course: CourseEntity,
    periods: List<PeriodEntity>,
    config: ScheduleConfigEntity = defaultConfig()
) {
    val resources = LocalContext.current.resources
    val effective = remember(course, periods, config.periodAlignmentMode) {
        if (course.effectiveArrangementOrNull() != null) course else projectCourseArrangement(captureOriginalPeriodTimes(course, periods), config, periods)
    }
    // A preview is an artifact on a known page surface, independent of live wallpaper materials.
    val visualConfig = settingsVisualConfig(config)
    val seed = courseCardBaseColor(visualConfig, course)
    val surface = androidx.compose.ui.graphics.lerp(MaterialTheme.colorScheme.surface, seed, 0.04f).copy(alpha = 1f)
    val textColor = readableAccentColor(sleepDownPanelForegroundColor(visualConfig), surface)
    val titleColor = if (visualConfig.courseCardColoredTextEnabled) readableAccentColor(seed, surface) else textColor
    Box(Modifier.fillMaxWidth().background(surface, RoundedRectangle(16.dp))
        .border(1.dp, textColor.copy(alpha = 0.10f), RoundedRectangle(16.dp))) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Box(Modifier.size(7.dp).background(titleColor, androidx.compose.foundation.shape.CircleShape))
                Text(course.name, style = MaterialTheme.typography.titleMedium, color = titleColor, fontWeight = FontWeight.SemiBold)
            }
            val periodsText = resources.periodsLabel(course.periods)
            Text(
                text = "${resources.weekdayName(course.weekday)} · " +
                    if (effective.isHiddenByPeriodAlignment()) stringResource(R.string.import_course_hidden_periods, periodsText)
                    else if (effective.hasCustomTime()) courseTimeLabel(effective, periods)
                    else "${courseTimeLabel(effective, periods)} · $periodsText",
                color = textColor, style = MaterialTheme.typography.bodyMedium
            )
            if (!course.location.isNullOrBlank()) Text(stringResource(R.string.course_room_label, course.location), color = textColor, style = MaterialTheme.typography.bodyMedium)
            if (!course.teacher.isNullOrBlank()) Text(stringResource(R.string.course_teacher_label, course.teacher), color = textColor, style = MaterialTheme.typography.bodyMedium)
            Text(
                stringResource(
                    R.string.import_course_weeks,
                    resources.weeksLabel(course.weeks, resources.getString(R.string.course_no_weeks)),
                    resources.parityLabel(course.weekParity)
                ),
                color = textColor,
                style = MaterialTheme.typography.bodyMedium
            )
            if (!course.note.isNullOrBlank()) Text(stringResource(R.string.course_note_label, course.note), color = textColor, style = MaterialTheme.typography.bodyMedium)
        }
    }
}
