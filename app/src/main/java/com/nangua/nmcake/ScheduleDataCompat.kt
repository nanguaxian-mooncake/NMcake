package com.nangua.nmcake

import com.nangua.nmcake.domain.schedule.switchCourseCardGlassMode as applyCourseCardGlassMode
import com.nangua.nmcake.domain.schedule.withChangesFrom as applyChangedScheduleConfig
import com.nangua.nmcake.domain.schedule.withGeneralSettingsFrom as applyGeneralSettings
import com.nangua.nmcake.domain.schedule.withHomeChromeBlurScale as applyHomeChromeBlurScale
import com.nangua.nmcake.domain.schedule.withNotificationSettingsFrom as applyNotificationSettings
import com.nangua.nmcake.domain.schedule.withPersonalizationFrom as applyPersonalization

import android.content.Context
import androidx.room.migration.Migration

/**
 * Source-compatibility surface for the pre-refactor root package.
 *
 * Implementations live in model/data/domain packages. Keeping these aliases and forwarding
 * functions lets Android entrypoints migrate independently without changing persistence formats,
 * reflection-visible component names, or a large number of call sites in one risky batch.
 */
typealias WeekParity = com.nangua.nmcake.model.WeekParity
typealias NotificationMode = com.nangua.nmcake.model.NotificationMode
typealias DefaultWallpaperStyle = com.nangua.nmcake.model.DefaultWallpaperStyle
typealias DockAlignment = com.nangua.nmcake.model.DockAlignment
typealias HomeStartMode = com.nangua.nmcake.model.HomeStartMode
typealias LiveUpdateChipTextMode = com.nangua.nmcake.model.LiveUpdateChipTextMode
typealias PeriodSchemeMode = com.nangua.nmcake.model.PeriodSchemeMode
typealias ScheduleTermState = com.nangua.nmcake.model.ScheduleTermState
typealias CourseCardColorMode = com.nangua.nmcake.model.CourseCardColorMode
typealias WeekCardTextAlignment = com.nangua.nmcake.model.WeekCardTextAlignment
typealias WeekCardContentLayout = com.nangua.nmcake.model.WeekCardContentLayout
typealias CourseItemType = com.nangua.nmcake.model.CourseItemType

typealias CourseEntity = com.nangua.nmcake.model.CourseEntity
typealias ScheduleProfileEntity = com.nangua.nmcake.model.ScheduleProfileEntity
typealias ScheduleConfigEntity = com.nangua.nmcake.model.ScheduleConfigEntity
typealias PeriodEntity = com.nangua.nmcake.model.PeriodEntity
typealias PeriodSchemeEntity = com.nangua.nmcake.model.PeriodSchemeEntity
typealias PeriodSchemeTimeEntity = com.nangua.nmcake.model.PeriodSchemeTimeEntity
typealias AgentDailySessionEntity = com.nangua.nmcake.model.AgentDailySessionEntity
typealias AgentMessageEntity = com.nangua.nmcake.model.AgentMessageEntity
typealias AppState = com.nangua.nmcake.model.AppState
typealias ImportDraftSource = com.nangua.nmcake.model.ImportDraftSource
typealias ImportDraft = com.nangua.nmcake.model.ImportDraft

typealias ScheduleConverters = com.nangua.nmcake.data.local.ScheduleConverters
typealias CourseDao = com.nangua.nmcake.data.local.CourseDao
typealias ConfigDao = com.nangua.nmcake.data.local.ConfigDao
typealias PeriodSchemeDao = com.nangua.nmcake.data.local.PeriodSchemeDao
typealias ScheduleProfileDao = com.nangua.nmcake.data.local.ScheduleProfileDao
typealias AgentDao = com.nangua.nmcake.data.local.AgentDao
typealias ScheduleRepository = com.nangua.nmcake.data.repository.ScheduleRepository

internal const val DefaultHomeChromeBlurScale =
    com.nangua.nmcake.model.DefaultHomeChromeBlurScale
internal const val MinHomeChromeBlurScale =
    com.nangua.nmcake.model.MinHomeChromeBlurScale
internal const val MaxHomeChromeBlurScale =
    com.nangua.nmcake.model.MaxHomeChromeBlurScale
internal const val DefaultHomeChromeSamplingScale =
    com.nangua.nmcake.model.DefaultHomeChromeSamplingScale
internal const val LiquidCourseCardBlurMax =
    com.nangua.nmcake.model.LiquidCourseCardBlurMax
internal const val SimpleCourseCardBlurMax =
    com.nangua.nmcake.model.SimpleCourseCardBlurMax

internal val APP_DATABASE_MIGRATIONS: List<Migration>
    get() = com.nangua.nmcake.data.local.APP_DATABASE_MIGRATIONS

internal fun createAppDatabase(
    context: Context,
    databaseName: String = "course_schedule.db"
): AppDatabase = com.nangua.nmcake.data.local.createAppDatabase(context, databaseName)

internal fun courseCardBlurMaximum(glassEnabled: Boolean): Float =
    com.nangua.nmcake.model.courseCardBlurMaximum(glassEnabled)

internal fun normalizedHomeChromeBlurScale(value: Float): Float =
    com.nangua.nmcake.model.normalizedHomeChromeBlurScale(value)

internal fun ScheduleConfigEntity.withGeneralSettingsFrom(
    draft: ScheduleConfigEntity
): ScheduleConfigEntity = applyGeneralSettings(draft)

internal fun ScheduleConfigEntity.withHomeChromeBlurScale(value: Float): ScheduleConfigEntity =
    applyHomeChromeBlurScale(value)

internal fun ScheduleConfigEntity.withNotificationSettingsFrom(
    draft: ScheduleConfigEntity
): ScheduleConfigEntity = applyNotificationSettings(draft)

internal fun ScheduleConfigEntity.withChangesFrom(
    original: ScheduleConfigEntity,
    updated: ScheduleConfigEntity
): ScheduleConfigEntity = applyChangedScheduleConfig(original, updated)

internal fun ScheduleConfigEntity.withPersonalizationFrom(
    updated: ScheduleConfigEntity
): ScheduleConfigEntity = applyPersonalization(updated)

internal fun ScheduleConfigEntity.switchCourseCardGlassMode(enabled: Boolean): ScheduleConfigEntity =
    applyCourseCardGlassMode(enabled)

fun defaultConfig(id: Int = 1): ScheduleConfigEntity =
    com.nangua.nmcake.model.defaultConfig(id)

fun defaultPeriods(scheduleId: Int = 1): List<PeriodEntity> =
    com.nangua.nmcake.model.defaultPeriods(scheduleId)
