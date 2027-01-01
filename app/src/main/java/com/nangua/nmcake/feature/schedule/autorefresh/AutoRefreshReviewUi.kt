package com.nangua.nmcake.feature.schedule.autorefresh

import com.nangua.nmcake.R
import com.nangua.nmcake.domain.schedule.coursesOutsideShortenedTerm
import com.nangua.nmcake.domain.schedule.mergeReviewedRefresh
import com.nangua.nmcake.domain.schedule.parityMatches
import androidx.compose.ui.res.vectorResource
import android.content.Context
import android.content.res.Resources
import android.os.Build
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.itos.coui.checkbox.Checkbox
import com.itos.coui.icons.CouiIcons
import com.itos.coui.menu.rememberCouiWindowBackdrop
import com.itos.coui.sheet.BottomSheet
import com.itos.coui.sheet.CouiSheetDefaults
import com.itos.coui.theme.LocalCouiMaterialEnabled
import com.nangua.nmcake.ScheduleConfigEntity
import com.nangua.nmcake.ScheduleProfileEntity
import com.nangua.nmcake.core.ui.designsystem.*
import com.nangua.nmcake.ui.scaffold.settingsPageBackground
import com.nangua.nmcake.ui.settings.LocalCouiLiquidMaterial
import com.nangua.nmcake.ui.settings.SettingsEditorSheetToolbar
import com.nangua.nmcake.ui.settings.SettingsGroup
import com.nangua.nmcake.ui.settings.SettingsInfoRow
import com.nangua.nmcake.core.ui.theme.appUsesDarkTheme
import com.nangua.nmcake.core.locale.periodsLabel
import com.nangua.nmcake.core.locale.weekdayName
import com.nangua.nmcake.core.locale.weeksLabel
import com.nangua.nmcake.domain.schedule.CoursePeriodTime
import com.nangua.nmcake.domain.schedule.RefreshCourse
import com.nangua.nmcake.domain.schedule.RefreshPeriod
import com.nangua.nmcake.domain.schedule.RefreshTerm
import com.nangua.nmcake.domain.schedule.parseCoursePeriodTimes
import com.nangua.nmcake.glass.GlassBackdropDomain
import com.nangua.nmcake.glass.glassBackdropProducer
import com.nangua.nmcake.glass.rememberGlassLayerBackdrop
import com.nangua.nmcake.glass.ui.ProgressiveBackdropBlur
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import com.nangua.nmcake.ui.designsystem.CardDeleteBottomSpace
import com.nangua.nmcake.ui.designsystem.CardSelectionFloatingAction
import com.nangua.nmcake.ui.designsystem.SleepDownSecondaryPageList
import com.nangua.nmcake.ui.designsystem.SleepDownSecondaryPageStyle
import com.nangua.nmcake.ui.designsystem.sleepDownPanelForegroundColor

private data class ReviewPresentation(val review: PendingScheduleRefresh, val scheduleName: String)

@Composable
internal fun AutoRefreshReviewHost(
    config: ScheduleConfigEntity,
    schedules: List<ScheduleProfileEntity>,
    enabled: Boolean = true,
    openRequest: Int = 0,
    confirmReview: suspend (Context, String, Set<Int>, Boolean, Boolean) -> String = AutoRefreshScheduleCoordinator::confirmReview,
) {
    val context = LocalContext.current
    val pending by AutoRefreshReviewStore.observe(context).collectAsState()
    val deferredId by AutoRefreshReviewStore.deferredReviewId.collectAsState()
    val profile by AutoRefreshScheduleStore.observe(context).collectAsState()
    val lifecycle by LocalLifecycleOwner.current.lifecycle.currentStateFlow.collectAsState()
    val scope = rememberCoroutineScope()
    var error by remember { mutableStateOf<String?>(null) }
    var seenRequest by remember { mutableIntStateOf(openRequest) }
    var retained by remember { mutableStateOf<ReviewPresentation?>(null) }
    LaunchedEffect(openRequest) {
        if (openRequest != seenRequest) {
            AutoRefreshReviewStore.reopenReview()
            seenRequest = openRequest
        }
    }
    val current = pending?.takeIf { it.belongsTo(profile) }?.let { review ->
        schedules.firstOrNull { it.id == review.scheduleId }?.let { ReviewPresentation(review, it.name) }
    }
    val presentation = current ?: retained ?: return
    val review = presentation.review
    val visible = current != null && enabled && lifecycle == Lifecycle.State.RESUMED && deferredId != review.id
    if (visible) SideEffect { retained = current }
    key(review.id, "weekly-review-v2") {
        val differences = remember(review) { review.differences }
        var selected by rememberSaveable(stateSaver = listSaver(
            save = { it.toList() }, restore = { it.toSet() },
        )) { mutableStateOf(differences.indices.toSet()) }
        var useTerm by rememberSaveable { mutableStateOf(review.termChanged) }
        var usePeriods by rememberSaveable { mutableStateOf(review.periodsChanged) }
        var saving by remember { mutableStateOf(false) }
        val interactive = visible && !saving
        val dark = appUsesDarkTheme(config)
        val foreground = sleepDownPanelForegroundColor(config)
        val pageColor = settingsPageBackground(config)
        val windowBackdrop = rememberCouiWindowBackdrop()
        val material = if (Build.VERSION.SDK_INT >= 33 && windowBackdrop != null &&
            LocalCouiMaterialEnabled.current && !LocalCouiLiquidMaterial.current
        ) CouiSheetDefaults.material(dark) else null
        val totalCount = differences.size + (if (review.termChanged) 1 else 0) + (if (review.periodsChanged) 1 else 0)
        val selectedCount = selected.size + (if (useTerm) 1 else 0) + (if (usePeriods) 1 else 0)
        val allSelected = totalCount > 0 && selectedCount == totalCount
        val hiddenTermSummary = remember(review, differences, selected, useTerm) {
            if (!review.termChanged || !useTerm || review.afterTerm.totalWeeks >= review.beforeTerm.totalWeeks) {
                null
            } else {
                val projected = mergeReviewedRefresh(review.before, differences, selected, review.allowRemovals)
                    .map { it.entity(review.scheduleId) }
                val hidden = coursesOutsideShortenedTerm(
                    projected,
                    review.scheduleId,
                    review.beforeTerm.totalWeeks,
                    review.afterTerm.totalWeeks,
                )
                if (hidden.isEmpty()) null else {
                    val weeks = hidden.flatMap { course ->
                        course.weeks.filter {
                            it > review.afterTerm.totalWeeks && parityMatches(course.weekParity, it)
                        }
                    }.distinct().sorted()
                    weeks to hidden.size
                }
            }
        }
        val dismiss = {
            if (interactive) {
                selected = differences.indices.toSet()
                useTerm = review.termChanged
                usePeriods = review.periodsChanged
                error = null
                AutoRefreshReviewStore.deferReview(review.id)
            }
        }
        val sheetVisibleState = remember { mutableStateOf(visible) }
        SideEffect {
            if (sheetVisibleState.value != visible) {
                sheetVisibleState.value = visible
            }
        }
        BottomSheet(
            visible = sheetVisibleState,
            onDismissRequest = dismiss,
            onDismissFinished = { if (!visible) retained = null },
            dismissDescription = stringResource(R.string.auto_refresh_cancel_review),
            dark = dark,
            draggable = !saving,
            dismissOnClickOutside = !saving,
            showDragHandle = false,
            scrollableContent = false,
            contentDrawsBehindNavigationBar = true,
            colors = CouiSheetDefaults.colors(dark).copy(surface = pageColor),
            material = material,
            backdrop = windowBackdrop,
            themeTint = Color.Transparent,
        ) {
            val listBackdrop = rememberGlassLayerBackdrop(GlassBackdropDomain.Content, "auto-refresh-review-list") {
                drawRect(pageColor)
                drawContent()
            }
            val density = LocalDensity.current
            val navigationBarPadding = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
            var toolbarHeightPx by remember { mutableIntStateOf(0) }
            val toolbarHeight = if (toolbarHeightPx > 0) with(density) { toolbarHeightPx.toDp() }
                else CouiSheetDefaults.toolbarTopSpacing + CouiSheetDefaults.toolbarHeight
            Box(Modifier.fillMaxSize()) {
                SleepDownSecondaryPageList(
                    contentTopPadding = toolbarHeight + 4.dp,
                    contentBottomPadding = 16.dp + navigationBarPadding +
                        (if (totalCount > 0) CardDeleteBottomSpace else 0.dp),
                    modifier = Modifier.fillMaxSize().glassBackdropProducer(listBackdrop),
                    style = SleepDownSecondaryPageStyle.Content,
                    sectionSpacing = 10.dp,
                ) {
                    item("summary") {
                        SettingsGroup(null, config) {
                            SettingsInfoRow("${presentation.scheduleName} · ${review.schoolName}",
                                stringResource(R.string.auto_refresh_change_summary, totalCount, selectedCount))
                        }
                    }
                    error?.let { message -> item("error") {
                        Text(message, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                    } }
                    if (review.termChanged) {
                        item("term") {
                            ReviewCard(stringResource(R.string.auto_refresh_term_info), ReviewChange.Updated, foreground,
                                termFields(review.beforeTerm, review.afterTerm, context.resources), useTerm, interactive) { useTerm = it }
                        }
                        if (hiddenTermSummary != null) {
                            val (weeks, count) = hiddenTermSummary
                            item("term_shorten_warning") {
                                ChangePreviewSurface(
                                    foreground = MaterialTheme.colorScheme.error,
                                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
                                    spacing = 4.dp,
                                    cornerRadius = 16.dp,
                                ) {
                                    Text(
                                        text = stringResource(
                                            R.string.auto_refresh_shorten_warning,
                                            review.afterTerm.totalWeeks,
                                            context.resources.weeksLabel(weeks),
                                            count,
                                        ),
                                        color = MaterialTheme.colorScheme.error,
                                        style = MaterialTheme.typography.bodySmall,
                                    )
                                }
                            }
                        }
                    }
                    if (review.periodsChanged) {
                        item("periods") {
                            ReviewCard(stringResource(R.string.auto_refresh_periods_info), ReviewChange.Updated, foreground,
                                periodFields(review.beforePeriods, review.afterPeriods, context.resources), usePeriods, interactive) { usePeriods = it }
                        }
                    }
                    itemsIndexed(differences, key = { index, _ -> index }) { index, change ->
                        val before = change.displayedBefore
                        val after = change.after
                        val kind = when {
                            before == null -> ReviewChange.Added
                            after == null -> ReviewChange.Removed
                            else -> ReviewChange.Updated
                        }
                        val fields = remember(change) { courseFields(before, after, context.resources) }
                        ReviewCard(checkNotNull(before ?: after).name, kind, foreground,
                            fields, index in selected, interactive) {
                            selected = if (it) selected + index else selected - index
                        }
                    }
                }
                ProgressiveBackdropBlur(
                    backdrop = listBackdrop,
                    modifier = Modifier.align(Alignment.TopCenter),
                    tintColor = pageColor,
                    height = toolbarHeight + 11.dp,
                    fallbackTintStops = listOf(
                        0f to pageColor.copy(alpha = 0.42f),
                        0.68f to pageColor.copy(alpha = 0.18f),
                        1f to Color.Transparent,
                    ),
                )
                Box(Modifier.fillMaxWidth().onSizeChanged { toolbarHeightPx = it.height }) {
                    SettingsEditorSheetToolbar(
                        title = stringResource(R.string.auto_refresh_review_title),
                        dark = dark,
                        backdrop = listBackdrop,
                        enabled = interactive,
                        onCancel = dismiss,
                        actionLabel = if (saving) stringResource(R.string.auto_refresh_saving) else stringResource(R.string.auto_refresh_confirm),
                        onAction = {
                            if (!saving) {
                                saving = true
                                error = null
                                scope.launch {
                                    try {
                                        confirmReview(context, review.id, selected, useTerm, usePeriods)
                                    } catch (cancelled: CancellationException) {
                                        throw cancelled
                                    } catch (failure: Exception) {
                                        error = failure.message ?: context.getString(R.string.ui_save_failed_retry)
                                    } finally {
                                        saving = false
                                    }
                                }
                            }
                        },
                    )
                }
                CardSelectionFloatingAction(
                    visible = totalCount > 0,
                    label = if (allSelected) stringResource(R.string.auto_refresh_select_none) else stringResource(R.string.ui_select_all),
                    icon = if (allSelected) CouiIcons.Close else CouiIcons.Check,
                    ink = foreground,
                    enabled = interactive && (totalCount > 0),
                    backdrop = listBackdrop,
                ) {
                    selected = if (allSelected) emptySet() else differences.indices.toSet()
                    useTerm = !allSelected && review.termChanged
                    usePeriods = !allSelected && review.periodsChanged
                }
            }
        }
    }
}

private enum class ReviewField(val labelRes: Int) {
    Name(R.string.auto_refresh_name), Arrangement(R.string.auto_refresh_arrangement), Weeks(R.string.auto_refresh_weeks), Time(R.string.auto_refresh_time),
    Location(R.string.auto_refresh_location), Teacher(R.string.auto_refresh_teacher), Credit(R.string.auto_refresh_credit), Note(R.string.auto_refresh_note),
    TermStart(R.string.auto_refresh_term_start), TermWeeks(R.string.auto_refresh_term_weeks), Record(R.string.auto_refresh_record),
    Periods(R.string.auto_refresh_periods_info);

    val icon: ImageVector
        @Composable get() = when (this) {
            Arrangement -> Icons.Outlined.Schedule
            Time, Periods -> CouiIcons.Time
            Weeks, TermStart, TermWeeks -> CouiIcons.Calendar
            Location -> CouiIcons.Filled.Location
            Teacher -> CouiIcons.Filled.UserCircle
            Credit -> ImageVector.vectorResource(R.drawable.ic_review_credit)
            Name, Note, Record -> CouiIcons.Info
        }
}

private data class RefreshField(val kind: ReviewField, val before: String?, val after: String?)

private enum class ReviewChange(val labelRes: Int, val tone: ChangePreviewTone) {
    Added(R.string.auto_refresh_added, ChangePreviewTone.Add),
    Removed(R.string.auto_refresh_removed, ChangePreviewTone.Remove),
    Updated(R.string.auto_refresh_changed, ChangePreviewTone.Edit),
}

@Composable
private fun ReviewCard(
    title: String,
    change: ReviewChange,
    foreground: Color,
    fields: List<RefreshField>,
    selected: Boolean,
    enabled: Boolean,
    onSelect: (Boolean) -> Unit,
) {
    ChangePreviewSurface(
        foreground,
        contentPadding = PaddingValues(start = 14.dp, end = 14.dp, top = 3.dp, bottom = 12.dp),
        spacing = 3.dp,
        cornerRadius = 20.dp,
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().toggleable(
                value = selected,
                interactionSource = null,
                indication = null,
                enabled = enabled,
                role = Role.Checkbox,
                onValueChange = onSelect,
            ).padding(top = 7.dp),
            verticalAlignment = Alignment.Top,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(
                modifier = Modifier.weight(1f),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(title, color = foreground, modifier = Modifier.weight(1f, fill = false),
                    style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                ChangePreviewBadge(stringResource(change.labelRes), change.tone, foreground, shape = RoundedCornerShape(50))
            }
            Checkbox(checked = selected, enabled = enabled)
        }
        val hasBefore = fields.any { it.before != null }
        val hasAfter = fields.any { it.after != null }
        if (hasBefore) ReviewSnapshot(fields, before = true, foreground = foreground)
        if (hasBefore && hasAfter) HorizontalDivider(color = foreground.copy(alpha = 0.12f))
        if (hasAfter) ReviewSnapshot(fields, before = false, foreground = foreground)
    }
}

@Composable
private fun ReviewSnapshot(fields: List<RefreshField>, before: Boolean, foreground: Color) {
    val ink = if (before) foreground.copy(alpha = 0.72f) else foreground
    val description = stringResource(if (before) R.string.auto_refresh_original_info else R.string.auto_refresh_updated_info)
    val values = fields.mapNotNull { field ->
        val value = if (before) field.before else field.after
        value?.let { field.kind to it.lineSequence().joinToString(" ") }
    }
    Column(
        modifier = Modifier.fillMaxWidth().semantics { contentDescription = description },
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        values.chunked(2).forEach { row ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                row.forEach { (field, value) ->
                    Row(
                        modifier = Modifier.weight(1f),
                        horizontalArrangement = Arrangement.spacedBy(5.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(field.icon, contentDescription = stringResource(field.labelRes),
                            tint = ink.copy(alpha = 0.75f), modifier = Modifier.size(15.dp))
                        Text(
                            text = value,
                            modifier = Modifier.weight(1f),
                            color = ink,
                            style = MaterialTheme.typography.bodySmall,
                            fontWeight = if (before) FontWeight.Normal else FontWeight.Medium,
                        )
                    }
                }
                if (row.size == 1) Spacer(Modifier.weight(1f))
            }
        }
    }
}

private fun termFields(before: RefreshTerm, after: RefreshTerm, resources: Resources) = listOfNotNull(
    changedField(ReviewField.TermStart, before.startDate, after.startDate, resources),
    changedField(ReviewField.TermWeeks, resources.getString(R.string.auto_refresh_week_count, before.totalWeeks), resources.getString(R.string.auto_refresh_week_count, after.totalWeeks), resources),
)

private fun periodFields(before: List<RefreshPeriod>, after: List<RefreshPeriod>, resources: Resources): List<RefreshField> {
    val beforeByIndex = before.associateBy { it.index }
    val afterByIndex = after.associateBy { it.index }
    val fields = (beforeByIndex.keys + afterByIndex.keys).sorted().mapNotNull { index ->
        val old = beforeByIndex[index]
        val new = afterByIndex[index]
        if (old == new) return@mapNotNull null
        RefreshField(
            ReviewField.Periods,
            old?.let { periodLabel(it, resources) } ?: resources.getString(R.string.auto_refresh_unset),
            new?.let { periodLabel(it, resources) } ?: resources.getString(R.string.auto_refresh_unset),
        )
    }
    return fields.ifEmpty {
        listOf(RefreshField(ReviewField.Periods, null, resources.getString(R.string.auto_refresh_record_updated)))
    }
}

private fun periodLabel(period: RefreshPeriod, resources: Resources): String {
    val alias = period.alias?.trim()?.takeIf(String::isNotEmpty)
    return if (alias == null) {
        resources.getString(R.string.auto_refresh_period_clock, period.index, period.start, period.end)
    } else {
        resources.getString(R.string.auto_refresh_period_clock_alias, period.index, period.start, period.end, alias)
    }
}

private fun courseFields(before: RefreshCourse?, after: RefreshCourse?, resources: Resources): List<RefreshField> {
    val original = before?.details(resources).orEmpty()
    val updated = after?.details(resources).orEmpty()
    if (before == null) return updated.mapNotNull { (kind, value) ->
        value?.let { RefreshField(kind, null, it) }
    }
    if (after == null) return original.mapNotNull { (kind, value) ->
        value?.let { RefreshField(kind, it, null) }
    }
    return buildList {
        changedField(ReviewField.Name, before.name, after.name, resources)?.let(::add)
        updated.forEach { (kind, value) ->
            val previous = original[kind]
            if (previous != value) {
                add(RefreshField(kind, previous ?: resources.getString(R.string.auto_refresh_unset), value ?: resources.getString(R.string.auto_refresh_unset)))
            } else if (value != null && kind != ReviewField.Credit && kind != ReviewField.Note) {
                add(RefreshField(kind, value, value))
            }
        }
        if (none { it.before != it.after }) add(RefreshField(ReviewField.Record, null, resources.getString(R.string.auto_refresh_record_updated)))
    }
}

private fun changedField(kind: ReviewField, before: String?, after: String?, resources: Resources): RefreshField? =
    if (before == after) null else RefreshField(kind, before ?: resources.getString(R.string.auto_refresh_unset), after ?: resources.getString(R.string.auto_refresh_unset))

private fun RefreshCourse.details(resources: Resources): Map<ReviewField, String?> {
    val explicitTime = if (!start.isNullOrBlank() && !end.isNullOrBlank()) "$start–$end" else null
    val periodClock = periodTimes?.takeUnless(String::isBlank) ?: originalTimes.takeIf { explicitTime == null }
    val clock = runCatching { parseCoursePeriodTimes(periodClock) }.getOrDefault(emptyList())
    val day = resources.weekdayName(weekday)
    val arrangement = if (clock.isEmpty()) "$day · ${resources.periodsLabel(periods)}" else day
    val time = if (clock.isNotEmpty()) reviewTimeLabel(resources, periods, clock) else explicitTime
    val parityLabel = when (parity) {
        "ODD" -> resources.getString(R.string.auto_refresh_odd_week)
        "EVEN" -> resources.getString(R.string.auto_refresh_even_week)
        else -> ""
    }
    return linkedMapOf(
        ReviewField.Arrangement to arrangement,
        ReviewField.Weeks to (resources.weeksLabel(weeks) + parityLabel),
        ReviewField.Time to time,
        ReviewField.Location to location?.trim()?.takeIf(String::isNotEmpty),
        ReviewField.Teacher to teacher?.trim()?.takeIf(String::isNotEmpty),
        ReviewField.Credit to credit?.toString(),
        ReviewField.Note to note?.trim()?.takeIf(String::isNotEmpty),
    )
}

private fun reviewTimeLabel(resources: Resources, periods: List<Int>, clock: List<CoursePeriodTime>): String {
    val times = clock.associateBy(CoursePeriodTime::index)
    val indices = (periods + times.keys).distinct().sorted()
    return buildList {
        var first = indices.first()
        indices.forEachIndexed { index, last ->
            val next = indices.getOrNull(index + 1)
            val end = times[last]?.end
            if (next != null && next == last + 1 && (next in times) == (end != null)) return@forEachIndexed
            val label = if (first == last) {
                resources.getString(R.string.auto_refresh_period_single, first)
            } else {
                resources.getString(R.string.auto_refresh_period_range, first, last)
            }
            add(if (end == null) label else "$label ${times.getValue(first).start}–$end")
            if (next != null) first = next
        }
    }.joinToString(" · ")
}
