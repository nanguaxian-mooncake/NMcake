package com.nangua.nmcake.domain.schedule

import com.nangua.nmcake.CourseEntity

internal fun courseWeeksChanged(original: CourseEntity, edited: CourseEntity): Boolean {
    return original.weeks.sorted() != edited.weeks.sorted() || original.weekParity != edited.weekParity
}
