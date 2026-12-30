package com.nangua.nmcake

import androidx.room.Database
import androidx.room.RoomDatabase
import androidx.room.TypeConverters

internal const val APP_DATABASE_VERSION = 53

@Database(
    entities = [
        com.nangua.nmcake.data.local.LocalCommitReceipt::class,
        com.nangua.nmcake.model.StoredCourseEntity::class,
        com.nangua.nmcake.model.CourseSectionEntity::class,
        com.nangua.nmcake.model.CourseWeekEntity::class,
        com.nangua.nmcake.model.CourseClockSegmentEntity::class,
        com.nangua.nmcake.model.TimetableComboEntity::class,
        com.nangua.nmcake.model.TimetableDateRuleEntity::class,
        com.nangua.nmcake.model.ScheduleProfileEntity::class,
        com.nangua.nmcake.model.ScheduleConfigEntity::class,
        com.nangua.nmcake.model.PeriodSchemeEntity::class,
        com.nangua.nmcake.model.PeriodSchemeTimeEntity::class,
        com.nangua.nmcake.model.PeriodSchemeLibraryMigrationEntity::class,
        com.nangua.nmcake.model.AgentDailySessionEntity::class,
        com.nangua.nmcake.model.AgentMessageEntity::class,
        com.nangua.nmcake.model.widget.WidgetAppearanceEntity::class
    ],
    views = [com.nangua.nmcake.model.PeriodEntity::class],
    version = APP_DATABASE_VERSION,
    exportSchema = true
)
@TypeConverters(com.nangua.nmcake.data.local.ScheduleConverters::class)
abstract class AppDatabase : RoomDatabase() {
    abstract fun commitReceiptDao(): com.nangua.nmcake.data.local.LocalCommitReceiptDao
    abstract fun timetableDao(): com.nangua.nmcake.data.local.TimetableDao
    abstract fun courseDao(): com.nangua.nmcake.data.local.CourseDao
    abstract fun configDao(): com.nangua.nmcake.data.local.ConfigDao
    abstract fun periodSchemeDao(): com.nangua.nmcake.data.local.PeriodSchemeDao
    abstract fun scheduleProfileDao(): com.nangua.nmcake.data.local.ScheduleProfileDao
    abstract fun widgetAppearanceDao(): com.nangua.nmcake.data.local.WidgetAppearanceDao
    abstract fun agentDao(): com.nangua.nmcake.data.local.AgentDao
}
