package com.nangua.nmcake

import android.content.Context
import com.nangua.nmcake.feature.widget.providers.ScheduleWidgetProvider
import com.nangua.nmcake.feature.widget.providers.WidgetUpdates
import com.nangua.nmcake.model.widget.WidgetAppearanceVariant

class TodayCoursesWidgetProvider : ScheduleWidgetProvider(WidgetAppearanceVariant.COURSES_LARGE) {
    companion object {
        fun refreshAll(context: Context) {
            refreshAllAsync(context)
        }

        internal fun refreshAllAsync(context: Context) = WidgetUpdates.refreshAllAsync(context)
    }
}
