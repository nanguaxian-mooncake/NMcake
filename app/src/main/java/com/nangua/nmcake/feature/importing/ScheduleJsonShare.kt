package com.nangua.nmcake.feature.importing

import android.content.Context
import com.nangua.nmcake.CourseEntity
import com.nangua.nmcake.PeriodEntity
import com.nangua.nmcake.ScheduleConfigEntity
import com.nangua.nmcake.model.TimetableCatalog
import java.io.File

/** Shares the same canonical document that ICS embeds; readers import it without AI repair. */
object ScheduleJsonShare {
    fun writeShareFile(
        context: Context,
        scheduleName: String,
        config: ScheduleConfigEntity,
        periods: List<PeriodEntity>,
        courses: List<CourseEntity>,
        catalog: TimetableCatalog = TimetableCatalog()
    ): File {
        val directory = File(context.cacheDir, "shared_schedules").apply { mkdirs() }
        val safeName = scheduleName.replace(Regex("[\\\\/:*?\"<>|]"), "_").ifBlank { "NMcake课表" }
        return File(directory, "$safeName.json").apply {
            writeText(buildCanonicalScheduleJson(config, periods, courses, catalog), Charsets.UTF_8)
        }
    }
}
