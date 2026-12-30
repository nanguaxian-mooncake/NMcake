package com.nangua.nmcake.app.ui

import android.content.ClipData
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.view.View
import android.view.WindowManager
import com.nangua.nmcake.core.locale.LocalizedActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.movableContentOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.sleepdown.backdrop.Backdrop
import com.nangua.nmcake.AiImportHistoryActivity
import com.nangua.nmcake.AppState
import com.nangua.nmcake.data.repository.scheduleData
import com.nangua.nmcake.CourseScheduleTheme
import com.nangua.nmcake.EduImportActivity
import com.nangua.nmcake.ImportDraft
import com.nangua.nmcake.R
import com.nangua.nmcake.app.state.ScheduleViewModel
import com.nangua.nmcake.app.state.ScheduleViewModelFactory
import com.nangua.nmcake.ui.chrome.TopGlassIconButton
import com.nangua.nmcake.ui.designsystem.LiquidAlertAction
import com.nangua.nmcake.ui.designsystem.LiquidAlertActionStyle
import com.nangua.nmcake.ui.designsystem.LiquidAlertDialog
import com.nangua.nmcake.ui.designsystem.SleepDownDesignTokens
import com.nangua.nmcake.core.ui.interaction.findActivity
import com.nangua.nmcake.ui.scaffold.DetailActivityScaffold
import com.nangua.nmcake.ui.scaffold.detailContentTopPadding
import com.nangua.nmcake.ui.scaffold.settingsVisualConfig
import com.nangua.nmcake.ui.settings.CouiSettingsTabletDetailPaneScaffold
import com.nangua.nmcake.core.ui.theme.appUsesDarkTheme
import com.nangua.nmcake.feature.course.management.HomeMenuActivitySourceFallback
import com.nangua.nmcake.feature.importing.AiEduImportProgress
import com.nangua.nmcake.feature.importing.EduSchoolPickerScreen
import com.nangua.nmcake.feature.importing.AiImportHistoryBackgroundCapture
import com.nangua.nmcake.feature.importing.ConfirmScheduleScreen
import com.nangua.nmcake.feature.importing.NormalizedAiManualImportScreen
import com.nangua.nmcake.feature.importing.PendingImportSetupStore
import com.nangua.nmcake.feature.importing.UnifiedImportTabs
import com.nangua.nmcake.feature.importing.cropToAiHistorySource
import com.nangua.nmcake.feature.importing.history.AiImportHistoryPage
import com.nangua.nmcake.feature.importing.history.AiImportHistoryRecordPane
import com.nangua.nmcake.feature.importing.ShiguangWarehouse
import com.nangua.nmcake.feature.importing.shiguang.ShiguangWarehouseUpdater
import com.nangua.nmcake.feature.importing.shiguang.describeAdapterRefresh
import com.nangua.nmcake.feature.importing.toIntentKey
import com.nangua.nmcake.glass.captureGlassWindowRegion
import com.nangua.nmcake.glass.withRecordingDensity
import com.nangua.nmcake.transition.ActivityTransitionCoordinator
import com.nangua.nmcake.transition.CrossActivityTransitionHost
import com.nangua.nmcake.transition.LiveTransitionButton
import com.nangua.nmcake.transition.liveTransitionBoundsInActivity
import com.nangua.nmcake.transition.TransitionAnchorFrame
import com.nangua.nmcake.transition.TransitionAnchorProvider
import com.nangua.nmcake.transition.TransitionLaunchResult
import com.nangua.nmcake.transition.TransitionPayload
import com.nangua.nmcake.transition.TransitionRouteId
import com.nangua.nmcake.transition.attachOpeningSourceSnapshotHandoff
import kotlinx.coroutines.launch

private const val InitialImportTextExtra = "initial_import_text"

internal fun unifiedImportIntent(context: Context, text: String? = null, files: List<Uri> = emptyList()): Intent =
    Intent(context, com.nangua.nmcake.EduSchoolSelectActivity::class.java)
        .putExtra(EduSchoolSelectActivityHost.UnifiedImportExtra, true)
        .apply {
            if (text != null) putExtra(InitialImportTextExtra, text)
            val uris = files.distinct()
            if (uris.isNotEmpty()) {
                clipData = ClipData.newRawUri("Schedule import", uris.first()).also { clip ->
                    uris.drop(1).forEach { clip.addItem(ClipData.Item(it)) }
                }
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
        }

open class EduSchoolSelectActivityHost : LocalizedActivity() {
    companion object {
        const val UnifiedImportExtra = "unified_schedule_import"
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        ActivityTransitionCoordinator.prepareDestinationBeforeOnCreate(this)
        super.onCreate(savedInstanceState)
        ActivityTransitionCoordinator.installDestinationWindowBackground(this)
        enableEdgeToEdge()
        WindowCompat.setDecorFitsSystemWindows(window, false)
        @Suppress("DEPRECATION")
        window.setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_NOTHING)
        val unifiedImport = intent.getBooleanExtra(UnifiedImportExtra, false)
        setContent {
            val dataOwner = application.scheduleData
            val viewModel: ScheduleViewModel = androidx.lifecycle.viewmodel.compose.viewModel(
                factory = ScheduleViewModelFactory(application, dataOwner.repository)
            )
            val state by viewModel.state.collectAsStateWithLifecycle()
            val form: UnifiedImportFormState = androidx.lifecycle.viewmodel.compose.viewModel()
            LaunchedEffect(form, unifiedImport) {
                if (unifiedImport) form.initialize(
                    intent.getStringExtra(InitialImportTextExtra),
                    intent.clipData?.let { clip ->
                        (0 until clip.itemCount).mapNotNull { clip.getItemAt(it).uri }
                    }.orEmpty()
                )
            }
            CourseScheduleTheme(config = state.config) {
                CrossActivityTransitionHost(
                    activity = this@EduSchoolSelectActivityHost,
                    handleSystemBack = !form.submitting,
                    sourceContent = {
                        if (!unifiedImport) HomeMenuActivitySourceFallback(
                            config = state.config,
                            highlightedRowIndex = 4
                        )
                    }
                ) { requestClose ->
                    UnifiedImportPage(
                        state = state,
                        viewModel = viewModel,
                        form = form,
                        unifiedImport = unifiedImport,
                        onBack = requestClose,
                        onImported = { scheduleId ->
                            PendingImportSetupStore.put(this@EduSchoolSelectActivityHost, scheduleId)
                            requestClose()
                        }
                    )
                }
            }
        }
    }
}

@Composable
internal fun UnifiedImportPage(
    state: AppState,
    viewModel: ScheduleViewModel,
    form: UnifiedImportFormState,
    onBack: () -> Unit,
    onImported: (Int) -> Unit,
    unifiedImport: Boolean = true,
    embedded: Boolean = false,
    active: Boolean = true,
) {
    val context = LocalContext.current
    val scheduleProfiles by viewModel.scheduleProfiles.collectAsStateWithLifecycle()
    BackHandler(enabled = active && form.submitting) { }
    val schoolSelected = !unifiedImport || form.selectedTab == 1
    val dark by rememberUpdatedState(appUsesDarkTheme(state.config))
    val retainedTabs = rememberSaveableStateHolder()
    val focus = LocalFocusManager.current
    val keyboard = LocalSoftwareKeyboardController.current
    val selectTab by rememberUpdatedState<(Int) -> Unit> { index ->
        if (index != form.selectedTab) {
            focus.clearFocus(force = true)
            keyboard?.hide()
            form.selectTab(index)
        }
    }
    val recordingDensity = LocalDensity.current
    val refreshScope = rememberCoroutineScope()
    var showHistoryPane by rememberSaveable(form.openRequestVersion) { mutableStateOf(false) }
    var historyEntryId by rememberSaveable(form.openRequestVersion) { mutableStateOf<String?>(null) }
    fun backFromHistory() {
        if (historyEntryId != null) historyEntryId = null
        else showHistoryPane = false
    }
    BackHandler(enabled = active && embedded && showHistoryPane, onBack = ::backFromHistory)
    var historyBounds by remember { mutableStateOf(Rect.Zero) }
    var historyOpening by remember { mutableStateOf(false) }
    var historyHidden by remember { mutableStateOf(false) }
    val historyScene = if (embedded) null else rememberGraphicsLayer()
    fun openHistory(sourceView: View?) {
        if (form.submitting || historyOpening || showHistoryPane) return
        if (embedded) {
            focus.clearFocus(force = true)
            keyboard?.hide()
            showHistoryPane = true
            return
        }
        val scene = historyScene ?: return
        val activity = context.findActivity() ?: return
        historyOpening = true
        refreshScope.launch {
            var removeCover: (() -> Unit)? = null
            var sessionOwnsSource = false
            try {
                focus.clearFocus(force = true)
                keyboard?.hide()
                val bounds = sourceView?.liveTransitionBoundsInActivity(activity)
                    ?: historyBounds
                val anchor = TransitionAnchorFrame(bounds, minOf(bounds.width, bounds.height) / 2f, bitmap = null)
                fun returnAnchor(frame: TransitionAnchorFrame) = TransitionAnchorProvider {
                    val current = sourceView?.liveTransitionBoundsInActivity(
                        activity, coveredWindow = true
                    ) ?: historyBounds
                    frame.copy(boundsInWindow = current).takeIf { it.hasBounds }
                }
                val result = ActivityTransitionCoordinator.open(
                    activity,
                    TransitionRouteId.ManualImportToHistory,
                    Intent(activity, AiImportHistoryActivity::class.java),
                    TransitionPayload(
                        openingAnchor = anchor,
                        returnAnchorProvider = returnAnchor(anchor),
                        onOpeningSourceHandoff = { removeCover?.invoke() },
                        onSourceReleased = { historyHidden = false; historyOpening = false },
                        openingSourceView = sourceView
                    ),
                    prepareLegacy = { pending ->
                        withFrameNanos { }
                        val window = activity.window
                        val decor = window.decorView
                        val windowBounds = Rect(0f, 0f, decor.width.toFloat(), decor.height.toFloat())
                        val fullFrame = captureGlassWindowRegion(window, windowBounds)
                        val snapshot = fullFrame?.let {
                            AiImportHistoryBackgroundCapture(it, 0f, 0f).cropToAiHistorySource(bounds)
                        }
                        val captured = anchor.copy(bitmap = snapshot)
                        removeCover = activity.attachOpeningSourceSnapshotHandoff(captured)
                        if (removeCover != null) {
                            historyHidden = true
                            withFrameNanos { }
                            withFrameNanos { }
                        }
                        val background = if (historyHidden) {
                            runCatching { scene.toImageBitmap().asAndroidBitmap() }.getOrNull()
                        } else fullFrame
                        pending.copy(openingAnchor = captured, returnAnchorProvider = returnAnchor(captured),
                            backgroundBitmap = background)
                    }
                )
                sessionOwnsSource = result !is TransitionLaunchResult.Failed
            } finally {
                if (!sessionOwnsSource) {
                    removeCover?.invoke()
                    historyHidden = false
                    historyOpening = false
                }
            }
        }
    }
    var warehouseGeneration by remember { mutableIntStateOf(0) }
    var warehouseRefreshing by remember { mutableStateOf(false) }
    var warehouseManualRefreshing by remember { mutableStateOf(false) }
    var warehouseAutoError by remember { mutableStateOf<String?>(null) }
    var warehouseRefreshResultMessage by remember { mutableStateOf<String?>(null) }
    fun refreshWarehouse(manual: Boolean) {
        if (warehouseRefreshing) return
        warehouseRefreshing = true
        warehouseManualRefreshing = manual
        warehouseAutoError = null
        refreshScope.launch {
            val beforeAdapters = if (manual) ShiguangWarehouse.loadAdapters(context)
                else emptyList()
            runCatching {
                if (manual) {
                    ShiguangWarehouseUpdater.refresh(context)
                } else {
                    ShiguangWarehouseUpdater.refreshIfStale(context)
                }
            }.onSuccess { result ->
                if (result == null) return@onSuccess
                if (result.changed || result.adapterCount > 0) warehouseGeneration += 1
                if (manual) {
                    val afterAdapters = ShiguangWarehouse.loadAdapters(context)
                    warehouseRefreshResultMessage = describeAdapterRefresh(
                        beforeAdapters, afterAdapters, result.changed
                    )
                }
            }.onFailure { error ->
                val message = error.message ?: context.getString(R.string.ui_network_request_failed)
                warehouseAutoError = message
                if (manual) {
                    warehouseRefreshResultMessage =
                        context.getString(R.string.ui_refresh_failed_keep_current, message)
                }
            }
            warehouseRefreshing = false
            warehouseManualRefreshing = false
        }
    }
    LaunchedEffect(schoolSelected) {
        if (schoolSelected && ShiguangWarehouseUpdater.isRefreshStale(context)) {
            refreshWarehouse(manual = false)
        }
    }
    val topBarActions: @Composable (Backdrop?) -> Unit = { topBackdrop ->
        Row(verticalAlignment = Alignment.CenterVertically) {
            if (schoolSelected) TopGlassIconButton(
                backdrop = topBackdrop,
                config = settingsVisualConfig(state.config),
                iconRes = R.drawable.ic_refresh,
                contentDescription = if (warehouseRefreshing) stringResource(R.string.ui_refreshing_adapter) else stringResource(R.string.ui_refresh_adapter),
                onClick = { refreshWarehouse(manual = true) },
                modifier = Modifier.size(SleepDownDesignTokens.SecondaryPage.BackButtonSize),
                buttonHeight = 42.dp
            )
            if (unifiedImport) {
                val historyButton: @Composable (View?) -> Unit = { sourceView ->
                    TopGlassIconButton(
                        backdrop = topBackdrop,
                        config = settingsVisualConfig(state.config),
                        iconRes = R.drawable.ic_history,
                        contentDescription = stringResource(R.string.ui_import_history),
                        onClick = { openHistory(sourceView) },
                        modifier = Modifier.size(SleepDownDesignTokens.SecondaryPage.BackButtonSize)
                    )
                }
                if (embedded) historyButton(null)
                else LiveTransitionButton(
                    modifier = Modifier.onGloballyPositioned { historyBounds = it.boundsInWindow() },
                    show = !historyHidden,
                    content = historyButton
                )
            }
        }
    }
    val pageContent: @Composable (Backdrop?) -> Unit = { backdrop ->
        val topPadding = detailContentTopPadding()
        val tabBackdrop by rememberUpdatedState(backdrop)
        val importTabs = remember {
            movableContentOf {
                Box(Modifier.fillMaxWidth().padding(vertical = 6.dp), contentAlignment = Alignment.Center) {
                    UnifiedImportTabs(
                        selectedIndex = form.selectedTab,
                        onSelected = selectTab,
                        dark = dark,
                        enabled = !form.submitting,
                        backdrop = tabBackdrop,
                    )
                }
            }
        }
        Box(Modifier.fillMaxSize()) {
            if (schoolSelected) retainedTabs.SaveableStateProvider("school-import") {
                EduSchoolPickerScreen(
                    state = state,
                    backdrop = backdrop,
                    warehouseGeneration = warehouseGeneration,
                    warehouseRefreshing = warehouseRefreshing,
                    warehouseRefreshError = warehouseAutoError,
                    listHeader = importTabs.takeIf { unifiedImport },
                    onRequestRefresh = { refreshWarehouse(manual = true) },
                    repoSourceEnabled = !warehouseRefreshing,
                    onSelect = { adapter ->
                        context.findActivity()?.let { activity ->
                            ActivityTransitionCoordinator.openImmediate(
                                activity,
                                TransitionRouteId.SchoolSelectToEduImport,
                                Intent(context, EduImportActivity::class.java).putExtra(EduAdapterExtra, adapter.toIntentKey())
                            )
                        }
                    }
                )
            } else Box(Modifier.fillMaxSize().padding(top = topPadding)) {
                NormalizedAiManualImportScreen(
                    state = state, backdrop = backdrop, onCancel = onBack,
                    initialText = form.input,
                    initialFileUris = form.initialFiles,
                    onInitialFileConsumed = { form.initialFiles = emptyList() },
                    inlineHeader = { Box(Modifier.padding(bottom = 10.dp)) { importTabs() } },
                    inlineHasPreview = form.draft != null,
                    inlineSubmitting = form.submitting,
                    onInlineTextChange = { form.input = it; form.replaceDraft(null) },
                    onParsed = { form.replaceDraft(it) },
                    inlinePreview = { header ->
                        form.draft?.let { draft ->
                            val targetSnapshot = remember(form.draft != null) {
                                val activeName = scheduleProfiles.firstOrNull { it.id == state.config.id }?.name
                                    ?: context.getString(R.string.import_current_schedule_fallback)
                                com.nangua.nmcake.feature.importing.ImportOverwriteTarget(
                                    scheduleId = state.config.id,
                                    scheduleName = activeName,
                                    existingCourseCount = state.courses.size,
                                    existingPeriodCount = state.periods.size,
                                    hasCustomTimetable = state.config.activeTimetableComboId != null,
                                    currentScheduleId = state.config.id,
                                )
                            }
                            val overwriteTarget = targetSnapshot.copy(currentScheduleId = state.config.id)
                            ConfirmScheduleScreen(
                                draft = draft, backdrop = backdrop, submitting = form.submitting,
                                errorMessage = form.saveError,
                                overwriteTarget = overwriteTarget,
                                onCancel = { if (!form.submitting) form.replaceDraft(null) },
                                sourceProgress = form.revision,
                                onDraftChanged = form::replaceDraft,
                                onConfirm = confirm@{ createNew ->
                                    if (form.submitting) return@confirm
                                    form.submitting = true
                                    form.saveError = null
                                    viewModel.importDraft(draft, createNew, overwriteTarget.scheduleId, onFailure = {
                                        form.submitting = false
                                        form.saveError = it.message ?: context.getString(R.string.ui_save_failed_retry)
                                    }) { scheduleId ->
                                        form.submitting = false
                                        form.reset()
                                        onImported(scheduleId)
                                    }
                                },
                                listHeader = header
                            )
                        }
                    }
                )
            }
        }
        if (warehouseManualRefreshing) {
            LiquidAlertDialog(
                title = stringResource(R.string.ui_adapter_refreshing_title),
                message = stringResource(R.string.ui_adapter_refreshing_message),
                actions = listOf(
                    LiquidAlertAction(
                        stringResource(R.string.ui_continue_in_background),
                        LiquidAlertActionStyle.Secondary,
                        onClick = { warehouseManualRefreshing = false }
                    )
                ),
                config = state.config,
                onDismissRequest = { warehouseManualRefreshing = false }
            )
        }
        warehouseRefreshResultMessage?.let { result ->
            LiquidAlertDialog(
                title = stringResource(R.string.ui_adapter_refresh_result),
                message = result,
                actions = listOf(LiquidAlertAction(stringResource(R.string.ui_got_it), LiquidAlertActionStyle.Primary) {
                    warehouseRefreshResultMessage = null
                }),
                config = state.config,
                onDismissRequest = { warehouseRefreshResultMessage = null }
            )
        }
    }
    val title = if (unifiedImport) stringResource(R.string.ui_schedule_import) else stringResource(R.string.ui_school_select)
    if (embedded) {
        Crossfade(
            targetState = showHistoryPane to historyEntryId,
            modifier = Modifier.fillMaxSize().padding(horizontal = 16.dp).clipToBounds(),
            animationSpec = tween(220),
            label = "ImportPane"
        ) { (history, entryId) ->
            when {
                !history -> retainedTabs.SaveableStateProvider("import-page") {
                    CouiSettingsTabletDetailPaneScaffold(
                        title, state.config, topBarActions = topBarActions, content = pageContent
                    )
                }
                entryId == null -> retainedTabs.SaveableStateProvider("history-page") {
                    AiImportHistoryPage(
                        config = state.config, onBack = { if (historyEntryId == null) showHistoryPane = false },
                        onOpenInPane = {
                            if (showHistoryPane && historyEntryId == null) historyEntryId = it.id
                        }
                    )
                }
                else -> AiImportHistoryRecordPane(
                    config = state.config, entryId = entryId, onBack = { historyEntryId = null },
                    onImportSubmitted = {
                        historyEntryId = null
                        showHistoryPane = false
                        onBack()
                    }
                )
            }
        }
    } else Box(Modifier.fillMaxSize().drawWithContent {
        if (historyHidden && historyScene != null) {
            historyScene.record {
                withRecordingDensity(recordingDensity) { this@drawWithContent.drawContent() }
            }
            drawLayer(historyScene)
        } else {
            drawContent()
        }
    }) {
        DetailActivityScaffold(
            title = title, config = state.config, onBack = { if (!form.submitting) onBack() },
            topBarActions = topBarActions, content = pageContent
        )
    }
}

internal class UnifiedImportFormState(private val savedState: SavedStateHandle) : ViewModel() {
    private var initialized = false
    var openRequestVersion by mutableIntStateOf(0)
        private set
    var selectedTab by mutableIntStateOf(savedState.get<Int>("import_tab") ?: 0)
        private set
    var input by mutableStateOf("")
    var initialFiles by mutableStateOf<List<Uri>>(emptyList())
    var draft by mutableStateOf<ImportDraft?>(null)
        private set
    var revision by mutableStateOf<AiEduImportProgress?>(null)
        private set
    var submitting by mutableStateOf(false)
    var saveError by mutableStateOf<String?>(null)

    fun replaceDraft(value: ImportDraft?, source: AiEduImportProgress? = null) {
        draft = value
        revision = source
        saveError = null
    }
    fun selectTab(index: Int) {
        selectedTab = index
        savedState["import_tab"] = index
    }

    fun initialize(text: String?, files: List<Uri>) {
        if (initialized) return
        initialized = true
        if (text != null || files.isNotEmpty()) openWith(text, files)
    }

    fun openWith(text: String?, files: List<Uri>) {
        reset()
        input = text.orEmpty()
        initialFiles = files.distinct()
        openRequestVersion++
    }

    fun reset() {
        selectTab(0)
        input = ""
        initialFiles = emptyList()
        replaceDraft(null)
    }
}
