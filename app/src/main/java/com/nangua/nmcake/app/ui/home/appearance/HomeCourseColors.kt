package com.nangua.nmcake.app.ui.home.appearance

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import com.nangua.nmcake.CourseCardColorMode
import com.nangua.nmcake.model.CourseEntity
import com.nangua.nmcake.glass.ui.buildCourseCardColorAssignments
import com.nangua.nmcake.glass.ui.courseCardColorKey
import com.nangua.nmcake.glass.ui.resolvedCourseCardPalette
import com.nangua.nmcake.model.ScheduleConfigEntity

internal class HomeCourseColors(
    val signature: List<String>,
    val palette: List<Long>,
    val assignments: Map<String, Long>
)

@Composable
internal fun rememberHomeCourseColors(
    config: ScheduleConfigEntity,
    courses: List<CourseEntity>,
    representativeColors: List<Long>
): HomeCourseColors {
    val homeCourseColorSignature = remember(config.id, courses) {
        courses
            .map(::courseCardColorKey)
            .distinct()
            .sorted()
    }
    val homeCoursePalette = remember(
        config.courseCardColorMode,
        config.cardColorArgb,
        config.courseCardPalette,
        representativeColors
    ) {
        resolvedCourseCardPalette(config, representativeColors)
    }
    val homeCourseColorAssignments = remember(
        config.id,
        config.courseCardColorMode,
        config.cardColorArgb,
        config.courseCardPalette,
        homeCourseColorSignature,
        homeCoursePalette
    ) {
        // Card movement and resizing must not recolor the whole grid.
        // The semantic color-key set changes only when the actual course identities do.
        buildCourseCardColorAssignments(
            courses,
            homeCoursePalette,
            tonalFamily = config.courseCardColorMode == CourseCardColorMode.GRADIENT
        )
    }
    return remember(homeCourseColorSignature, homeCoursePalette, homeCourseColorAssignments) {
        HomeCourseColors(homeCourseColorSignature, homeCoursePalette, homeCourseColorAssignments)
    }
}
