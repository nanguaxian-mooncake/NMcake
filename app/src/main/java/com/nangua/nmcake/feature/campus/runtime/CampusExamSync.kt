package com.nangua.nmcake.feature.campus.runtime

import android.content.Context
import com.nangua.nmcake.AppState
import com.nangua.nmcake.CourseEntity
import com.nangua.nmcake.CourseItemType
import com.nangua.nmcake.PeriodEntity
import com.nangua.nmcake.ScheduleConfigEntity
import com.nangua.nmcake.TodayCoursesWidgetProvider
import com.nangua.nmcake.WeekParity
import com.nangua.nmcake.data.campus.CampusCredentialStore
import com.nangua.nmcake.data.repository.scheduleDataOrNull
import com.nangua.nmcake.domain.campus.CampusCrypto
import com.nangua.nmcake.domain.campus.CampusExamEntry
import com.nangua.nmcake.domain.campus.sanitizeExamNote
import com.nangua.nmcake.domain.schedule.parseScheduleDate
import com.nangua.nmcake.domain.schedule.scheduleCalendarWeekStart
import com.nangua.nmcake.feature.reminder.NotificationScheduler
import com.nangua.nmcake.scheduleWeekStartDate
import java.time.LocalDate
import java.time.LocalTime
import java.time.temporal.ChronoUnit
import java.util.concurrent.atomic.AtomicReference

/**
 * Pure mapper converting Campus Life exams into Home schedule [CourseEntity] items with
 * [CourseItemType.EXAM] and stable `campus_exam:<packId>:<examId>` keys for idempotent sync.
 */
internal fun campusExamAccountKey(credentials: Map<String, String>): String {
    if (credentials.isEmpty()) return "default"
    val identity = credentials.toSortedMap().entries.joinToString("\n") { "${it.key}=${it.value}" }
    return "acc" + CampusCrypto.md5Hex(identity.toByteArray(Charsets.UTF_8)).take(12)
}

internal fun campusExamExternalKey(
    packId: String,
    accountKey: String,
    entry: CampusExamEntry,
): String = "campus_exam:$packId:${accountKey.ifBlank { "default" }}:${entry.date}:${entry.id}"

internal fun mapCampusExamsToCourses(
    packId: String,
    entries: List<CampusExamEntry>,
    config: ScheduleConfigEntity,
    periods: List<PeriodEntity>,
    accountKey: String = "default",
): List<CourseEntity> {
    if (entries.isEmpty()) return emptyList()
    // Anchor on the configured term start when present so the week grid stays stable across days
    // and does not depend on autoCurrentWeek; otherwise fall back to the displayed week 1.
    val termStart = parseScheduleDate(config.termStartDate)
    val week1Start = if (termStart != null) {
        scheduleCalendarWeekStart(config.weekStartsOnSunday, termStart)
    } else {
        scheduleWeekStartDate(config, 1)
    }
    val maxWeek = config.totalWeeks.coerceAtLeast(1)
    val sortedPeriods = periods.sortedBy { it.periodIndex }
    val parsedPeriods = sortedPeriods.mapNotNull { period ->
        val start = runCatching { LocalTime.parse(period.startTime) }.getOrNull() ?: return@mapNotNull null
        val end = runCatching { LocalTime.parse(period.endTime) }.getOrNull() ?: return@mapNotNull null
        Triple(period.periodIndex, start, end)
    }
    val earliestBell = parsedPeriods.minByOrNull { it.second }?.second

    return entries.mapNotNull { entry ->
        val date = parseScheduleDate(entry.date) ?: return@mapNotNull null
        val daysSinceStart = ChronoUnit.DAYS.between(week1Start, date)
        if (daysSinceStart < 0L) return@mapNotNull null
        val week = (daysSinceStart / 7L).toInt() + 1
        if (week !in 1..maxWeek) return@mapNotNull null

        val rawStart = runCatching { LocalTime.parse(entry.startTime) }.getOrNull()
        val rawEnd = runCatching { LocalTime.parse(entry.endTime) }.getOrNull()
        val validClock = rawStart != null && rawEnd != null && rawEnd.isAfter(rawStart)
        val clampedStart = if (validClock && earliestBell != null && rawStart!!.isBefore(earliestBell)) earliestBell else rawStart
        val useCustomClock = validClock && clampedStart != null && rawEnd!!.isAfter(clampedStart)

        val matchedPeriods = if (rawStart != null && parsedPeriods.isNotEmpty()) {
            val overlapping = if (validClock) {
                parsedPeriods.filter { (_, pStart, pEnd) ->
                    pStart.isBefore(rawEnd) && pEnd.isAfter(rawStart)
                }.map { it.first }
            } else emptyList()
            overlapping.ifEmpty {
                val startMin = rawStart.hour * 60 + rawStart.minute
                val nearest = parsedPeriods.minByOrNull { (_, pStart, _) ->
                    kotlin.math.abs((pStart.hour * 60 + pStart.minute) - startMin)
                }?.first
                listOfNotNull(nearest)
            }
        } else {
            listOf(sortedPeriods.firstOrNull()?.periodIndex ?: 1)
        }.ifEmpty { listOf(1) }

        val location = listOfNotNull(
            entry.location.trim().takeIf { it.isNotEmpty() },
            entry.seat.trim().takeIf { it.isNotEmpty() }?.let { if (it.contains("座")) it else "${it}座" },
        ).joinToString(" · ").ifBlank { null }

        CourseEntity(
            id = 0L,
            name = entry.title.trim().ifBlank { return@mapNotNull null },
            teacher = null,
            location = location,
            weekday = date.dayOfWeek.value,
            periods = matchedPeriods,
            weeks = listOf(week),
            weekParity = WeekParity.ALL,
            note = sanitizeExamNote(entry.note).trim().ifBlank { null },
            customStartTime = if (useCustomClock) clampedStart.toString().take(5) else null,
            customEndTime = if (useCustomClock) rawEnd.toString().take(5) else null,
            scheduleId = config.id,
            itemType = CourseItemType.EXAM,
            externalKey = campusExamExternalKey(packId, accountKey, entry),
        )
    }
}

private val lastAutoSyncedExamSignature = AtomicReference<String?>(null)
private const val ExamSyncPrefs = "campus_exam_sync_state"

private fun examSyncSignature(
    scheduleId: Int,
    packId: String,
    entries: List<CampusExamEntry>,
    config: ScheduleConfigEntity,
    periods: List<PeriodEntity>,
): String {
    val configPart = listOf(
        config.termStartDate, config.totalWeeks, config.currentWeek, config.autoCurrentWeek, config.weekStartsOnSunday
    ).joinToString(",")
    val periodPart = periods.sortedBy { it.periodIndex }
        .joinToString(",") { "${it.periodIndex}=${it.startTime}-${it.endTime}" }
    return "$scheduleId|$packId|${entries.size}|${entries.hashCode()}|$configPart|$periodPart"
}

private fun persistedExamSyncSignature(context: Context, scheduleId: Int, packId: String): String? =
    context.applicationContext.getSharedPreferences(ExamSyncPrefs, Context.MODE_PRIVATE)
        .getString("$scheduleId|$packId", null)

private fun persistExamSyncSignature(context: Context, scheduleId: Int, packId: String, signature: String) {
    context.applicationContext.getSharedPreferences(ExamSyncPrefs, Context.MODE_PRIVATE)
        .edit().putString("$scheduleId|$packId", signature).apply()
}

/**
 * Syncs cached/fetched Campus Life exams into the active schedule so they appear directly on the
 * Home week & day schedules with custom exam icons.
 */
internal suspend fun syncCampusExamsToSchedule(
    context: Context,
    packId: String,
    entries: List<CampusExamEntry>,
    appState: AppState? = null,
): Int {
    // An empty parse must never wipe already synced exams.
    if (entries.isEmpty()) return 0
    val app = context.applicationContext
    val repository = app.scheduleDataOrNull?.repository ?: return 0
    val snapshot = appState ?: repository.activeSnapshot()
    val accountKey = campusExamAccountKey(CampusCredentialStore.load(app, packId))
    val mapped = mapCampusExamsToCourses(packId, entries, snapshot.config, snapshot.periods, accountKey)
    // Nothing placeable on this schedule: keep the existing synced entries instead of deleting them.
    if (mapped.isEmpty()) return 0
    val count = repository.syncCampusExams(snapshot.config.id, mapped)
    val signature = examSyncSignature(snapshot.config.id, packId, entries, snapshot.config, snapshot.periods)
    lastAutoSyncedExamSignature.set(signature)
    persistExamSyncSignature(app, snapshot.config.id, packId, signature)
    runCatching { NotificationScheduler.refreshToday(app, repository.activeSnapshot()) }
    runCatching { TodayCoursesWidgetProvider.refreshAll(app) }
    return count
}

/**
 * Idempotently auto-syncs Campus Life exams into the active schedule whenever exams or the active
 * schedule change, without requiring any manual button press.
 */
internal suspend fun autoSyncCampusExamsToSchedule(
    context: Context,
    packId: String,
    entries: List<CampusExamEntry>,
    appState: AppState? = null,
): Int {
    if (entries.isEmpty()) return 0
    val app = context.applicationContext
    val repository = app.scheduleDataOrNull?.repository ?: return 0
    val snapshot = appState ?: repository.activeSnapshot()
    val signature = examSyncSignature(snapshot.config.id, packId, entries, snapshot.config, snapshot.periods)
    if (lastAutoSyncedExamSignature.get() == signature) return 0
    // Persisted so a process restart does not replay the same overwrite.
    if (persistedExamSyncSignature(app, snapshot.config.id, packId) == signature) {
        lastAutoSyncedExamSignature.set(signature)
        return 0
    }
    return syncCampusExamsToSchedule(context, packId, entries, snapshot)
}
