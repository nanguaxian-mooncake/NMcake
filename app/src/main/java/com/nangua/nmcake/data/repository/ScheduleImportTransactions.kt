package com.nangua.nmcake.data.repository

import androidx.room.withTransaction
import com.nangua.nmcake.AppDatabase
import com.nangua.nmcake.model.CourseItemType
import com.nangua.nmcake.data.local.LocalCommitReceipt
import com.nangua.nmcake.domain.schedule.RefreshCourse
import com.nangua.nmcake.domain.schedule.RefreshTerm
import com.nangua.nmcake.domain.schedule.ScheduleRefreshStaleException
import com.nangua.nmcake.domain.schedule.inferPeriodCounts
import com.nangua.nmcake.domain.schedule.normalizeImportMajorityBaseline
import com.nangua.nmcake.domain.schedule.normalizedAgainstBaseline
import com.nangua.nmcake.domain.schedule.projectCourseArrangements
import com.nangua.nmcake.domain.schedule.refreshTimingKey
import com.nangua.nmcake.domain.schedule.validateRefreshedCourse
import com.nangua.nmcake.domain.schedule.validateResolvedPeriodTimes
import com.nangua.nmcake.domain.schedule.withCompatiblePeriodGrid
import com.nangua.nmcake.domain.schedule.withCustomCourseTimetables
import com.nangua.nmcake.model.CourseEntity
import com.nangua.nmcake.model.ImportDraft
import com.nangua.nmcake.model.ImportedTimetable
import com.nangua.nmcake.model.PeriodEntity
import com.nangua.nmcake.model.PeriodSchemeEntity
import com.nangua.nmcake.model.PeriodSchemeTimeEntity
import com.nangua.nmcake.model.ScheduleProfileEntity
import com.nangua.nmcake.model.TimetableCatalog
import com.nangua.nmcake.model.TimetableComboEntity
import com.nangua.nmcake.model.TimetableDateRuleEntity
import com.nangua.nmcake.model.defaultConfig
import com.nangua.nmcake.model.withImportedCourseCardDefaults
import java.util.UUID

/** Explicit import can replace a schedule. Background refresh commits only reviewed differences. */
internal class ScheduleImportTransactions(
    private val database: AppDatabase,
    private val queries: ScheduleQueries,
    private val schemeEdits: PeriodSchemeTransactions,
    private val courseEdits: CourseTransactions,
) {
    private val configDao = database.configDao()
    private val courseDao = database.courseDao()
    private val profileDao = database.scheduleProfileDao()
    private val periodSchemeDao = database.periodSchemeDao()
    private val timetableDao = database.timetableDao()

    suspend fun importDraft(draft: ImportDraft, createNewSchedule: Boolean, expectedScheduleId: Int): Int {
        val compatible = normalizeImportMajorityBaseline(
            draft.withCompatiblePeriodGrid(),
            requireZeroBaselineFollowers = true,
        )
        return database.withTransaction {
            val oldActiveId = queries.activeScheduleId()
            require(createNewSchedule || oldActiveId == expectedScheduleId) { "当前课表已切换，请重新确认导入目标" }
            val globalConfig = configDao.getConfig(oldActiveId) ?: defaultConfig(oldActiveId)
            val scheduleId = if (createNewSchedule) {
                profileDao.upsertProfile(ScheduleProfileEntity(name = "\u5BFC\u5165\u8BFE\u8868", isActive = false)).toInt().also {
                    profileDao.activateProfile(it)
                }
            } else {
                oldActiveId
            }
            val importedPeriods = normalizePeriodsForSchedule(compatible.periods, scheduleId)
            val importedConfig = configWithCountsFromPeriods(
                compatible.config.withImportedCourseCardDefaults().withGlobalSettingsFrom(globalConfig), importedPeriods)
            configDao.upsertConfig(normalizeConfigForSchedule(importedConfig, scheduleId))
            schemeEdits.replaceSchemesWithPeriods(scheduleId, importedConfig, importedPeriods, "导入作息", reuseIdentical = true)
            courseDao.deleteBySchedule(scheduleId)
            val importedCourses = courseEdits.normalizeImportedCoursesForSchedule(installImportedTimetables(scheduleId, compatible), scheduleId)
            val projected = projectCourseArrangements(importedCourses, importedConfig, importedPeriods)
            require(projected.none { it.timingReviewReason == null && it.arrangementProjection?.reviewReason != null }) {
                "导入课程时间不完整，请核对节次和作息"
            }
            courseDao.insertCourses(importedCourses)
            if (!createNewSchedule) schemeEdits.retireUnusedCombo(globalConfig.activeTimetableComboId)
            scheduleId
        }
    }

    private suspend fun installImportedTimetables(scheduleId: Int, draft: ImportDraft): List<CourseEntity> {
        suspend fun save(table: ImportedTimetable): Long {
            val counts = inferPeriodCounts(table.periods)
            val id = periodSchemeDao.upsertScheme(PeriodSchemeEntity(scheduleId = 0, name = table.name,
                publicId = UUID.randomUUID().toString(), classDurationMinutes = table.classDuration,
                breakDurationMinutes = table.breakDuration, morningPeriodCount = counts.morning,
                noonPeriodCount = counts.noon, afternoonPeriodCount = counts.afternoon, eveningPeriodCount = counts.evening))
            periodSchemeDao.upsertTimes(table.periods.map { PeriodSchemeTimeEntity(id,it.periodIndex,it.startTime,it.endTime,it.alias) })
            return id
        }
        val config = requireNotNull(configDao.getConfig(scheduleId))
        val customCourses = draft.withCustomCourseTimetables(queries.readTimetableCatalog()).courses
        val dateTables = draft.timetablePlan.dateTimetables
        val comboId = if (dateTables.isEmpty()) null else {
            val id = timetableDao.putCombo(TimetableComboEntity(
                name = draft.timetablePlan.comboName ?: "导入的组合作息", baseSchemeId = requireNotNull(config.activePeriodSchemeId)))
            timetableDao.putRules(dateTables.mapIndexed { index, table ->
                TimetableDateRuleEntity(id,index,save(table),requireNotNull(table.startDate),requireNotNull(table.endDate))
            })
            id
        }
        configDao.upsertConfig(config.copy(activeTimetableComboId = comboId))
        return customCourses
    }

    /** Review is guarded in the same transaction as the write; unchanged rows keep their IDs. */
    internal suspend fun applyReviewedRefresh(
        scheduleId: Int,
        before: List<RefreshCourse>,
        timingKey: String,
        selected: List<RefreshCourse>,
        term: RefreshTerm?,
        reviewId: String,
        periods: List<PeriodEntity>? = null,
    ): Boolean = database.withTransaction {
        val receipts = database.commitReceiptDao()
        if (receipts.lastCommit(LocalCommitReceipt.REFRESH_REVIEW) == reviewId) return@withTransaction false
        require(profileDao.getProfiles().any { it.id == scheduleId }) { "自动刷新绑定的课表已不存在" }
        val config = requireNotNull(configDao.getConfig(scheduleId)) { "课表配置已不存在" }
        val currentPeriods = configDao.getPeriods(scheduleId)
        val current = courseDao.getCourses(scheduleId).filter { it.itemType == CourseItemType.COURSE }
        val catalog = queries.readTimetableCatalog()
        if (current.map(RefreshCourse::from).sortedBy { it.id } !=
            before.sortedBy { it.id } ||
            refreshTimingKey(config, currentPeriods, catalog) != timingKey) {
            throw ScheduleRefreshStaleException()
        }
        val incomingPeriods = periods?.let { normalizePeriodsForSchedule(it, scheduleId) }?.takeIf { it.isNotEmpty() }
        if (incomingPeriods != null) {
            validateResolvedPeriodTimes(incomingPeriods.map {
                PeriodSchemeTimeEntity(0, it.periodIndex, it.startTime, it.endTime, it.alias)
            })?.let { throw IllegalArgumentException(it) }
        }
        val effectivePeriods = incomingPeriods ?: currentPeriods
        val previous = current.associateBy { it.id }
        val retainedIds = mutableSetOf<Long>()
        for (row in selected) {
            if (row.id == 0L) continue
            require(row.id in previous && retainedIds.add(row.id)) { "课表差异选择已失效" }
        }
        val updatedConfig = (if (term == null) config else config.copy(totalWeeks = term.totalWeeks,
            currentWeek = config.currentWeek.coerceIn(1, term.totalWeeks), termStartDate = term.startDate))
            .let { if (incomingPeriods == null) it else configWithCountsFromPeriods(it, incomingPeriods) }
        val adoptedBaseline = incomingPeriods?.associateBy { it.periodIndex }
        val selectedEntities = selected.map { row ->
            val entity = row.entity(scheduleId)
            if (adoptedBaseline == null) entity else entity.normalizedAgainstBaseline(adoptedBaseline).second
        }
        val changed = selectedEntities.filter { it.id == 0L || it != previous[it.id] }
        if (changed.isNotEmpty()) {
            changed.forEach { validateRefreshedCourse(it, updatedConfig, effectivePeriods, catalog) }
        }
        current.filterNot { it.id in retainedIds }.forEach { courseDao.deleteCourse(it.id) }
        courseDao.insertCourses(changed)
        if (incomingPeriods != null) {
            schemeEdits.replaceSchemesWithPeriods(scheduleId, updatedConfig, incomingPeriods, "导入作息", reuseIdentical = true)
        } else if (updatedConfig != config) configDao.upsertConfig(updatedConfig)
        receipts.record(LocalCommitReceipt(LocalCommitReceipt.REFRESH_REVIEW, reviewId))
        true
    }
}
