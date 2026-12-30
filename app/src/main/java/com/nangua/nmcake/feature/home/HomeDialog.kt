package com.nangua.nmcake.feature.home

import android.graphics.Bitmap
import android.net.Uri
import com.nangua.nmcake.feature.importing.AiEduImportProgress
import com.nangua.nmcake.CourseEntity
import com.nangua.nmcake.ImportDraft

sealed interface HomeDialog {
    data class ConfirmImport(
        val draft: ImportDraft,
        val errorMessage: String? = null,
        val sourceProgress: AiEduImportProgress? = null,
        val expectedScheduleId: Int? = null,
    ) : HomeDialog
    data class EditWallpaper(val uri: Uri, val entrySnapshot: Bitmap?) : HomeDialog
    data class ApplyCourseEdit(
        val original: CourseEntity,
        val edited: CourseEntity,
        val targetWeek: Int,
        val originals: List<CourseEntity> = listOf(original),
        val editedCourses: List<CourseEntity> = listOf(edited)
    ) : HomeDialog
    data class ApplyCourseDelete(
        val course: CourseEntity,
        val targetWeek: Int,
        val allOccurrences: List<CourseEntity> = listOf(course)
    ) : HomeDialog
}
