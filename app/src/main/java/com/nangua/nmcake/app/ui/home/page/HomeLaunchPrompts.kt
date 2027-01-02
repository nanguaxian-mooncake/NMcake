package com.nangua.nmcake.app.ui.home.page

import android.Manifest
import android.app.Activity
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.core.content.ContextCompat
import androidx.core.net.toUri
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.nangua.nmcake.app.ui.Screen
import com.nangua.nmcake.app.ui.openHomeSettingsDetail
import com.nangua.nmcake.core.lifecycle.ApplicationScopeOwner
import com.nangua.nmcake.core.remoteconfig.RemoteExperienceState
import com.nangua.nmcake.core.remoteconfig.RemoteNotice
import com.nangua.nmcake.core.remoteconfig.SleepDownRemoteConfig
import com.nangua.nmcake.data.campus.CampusCacheStore
import com.nangua.nmcake.data.campus.CampusSessionStatusStore
import com.nangua.nmcake.data.festive.FestiveThemeRepository
import com.nangua.nmcake.data.preferences.FestiveThemePreferences
import com.nangua.nmcake.domain.schedule.formatScheduleDate
import com.nangua.nmcake.feature.campus.runtime.CampusSessionAlerts
import com.nangua.nmcake.feature.course.editor.CourseEditorOverlayRequest
import com.nangua.nmcake.feature.onboarding.VersionWelcomeEntry
import com.nangua.nmcake.feature.schedule.autorefresh.AutoRefreshScheduleStore
import com.nangua.nmcake.feature.settings.HolidayReminder
import com.nangua.nmcake.feature.settings.ScheduleAdjustmentsActivity
import com.nangua.nmcake.feature.settings.UpcomingHoliday
import com.nangua.nmcake.feature.update.AppUpdateDialog
import com.nangua.nmcake.model.AppState
import com.nangua.nmcake.model.ScheduleConfigEntity
import com.nangua.nmcake.model.festive.FestiveConsentState
import com.nangua.nmcake.model.navigation.SettingsPage
import com.nangua.nmcake.transition.TransitionRouteId
import com.nangua.nmcake.transition.openRegisteredActivity
import com.nangua.nmcake.ui.designsystem.LiquidAlertAction
import com.nangua.nmcake.ui.designsystem.LiquidAlertActionStyle
import com.nangua.nmcake.ui.designsystem.LiquidAlertDialog
import com.nangua.nmcake.ui.designsystem.LiquidAlertOverlay
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** The holiday prompt and the assistant both edit the same schedule adjustments. */
@Composable
internal fun rememberOpenScheduleAdjustments(
    onSave: (Int, String, String) -> Unit
): (ScheduleConfigEntity) -> Unit {
    val context = LocalContext.current
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
        val data = result.data ?: return@rememberLauncherForActivityResult
        if (result.resultCode != Activity.RESULT_OK ||
            data.getBooleanExtra(ScheduleAdjustmentsActivity.SavedExtra, false)
        ) return@rememberLauncherForActivityResult
        val id = data.getIntExtra(ScheduleAdjustmentsActivity.ScheduleIdExtra, -1)
        val original = data.getStringExtra(ScheduleAdjustmentsActivity.OriginalArrangementsExtra)
        val edited = data.getStringExtra(ScheduleAdjustmentsActivity.ArrangementsExtra)
        if (id > 0 && original != null && edited != null) onSave(id, original, edited)
    }
    return { config ->
        context.openRegisteredActivity(
            TransitionRouteId.SettingsToScheduleAdjustments,
            ScheduleAdjustmentsActivity.intent(context, config, config.scheduleAdjustmentsJson),
            launchActivity = { launcher.launch(it) }
        )
    }
}

internal class HomeLaunchPrompts(
    val ready: Boolean,
    val experience: RemoteExperienceState,
    val showFestiveOffer: Boolean,
    val holiday: UpcomingHoliday?,
    val sessionReminder: Boolean,
    val dismissFestiveOffer: () -> Unit,
    val dismissHoliday: () -> Unit,
    val editHoliday: () -> Unit,
    val dismissSessionReminder: () -> Unit
) {
    val remotePending get() = experience.agreement != null || experience.notice != null
    val allowLocalPrompts get() = ready && !remotePending
}

@Composable
internal fun rememberHomeLaunchPrompts(
    state: AppState,
    versionWelcomeVisible: Boolean,
    screen: Screen,
    homeDialogVisible: Boolean,
    updateDialog: AppUpdateDialog?,
    courseEditorRequest: CourseEditorOverlayRequest?,
    openAdjustments: (ScheduleConfigEntity) -> Unit,
    campusOverlayVisible: Boolean = false,
): HomeLaunchPrompts {
    val context = LocalContext.current
    val remoteExperience by SleepDownRemoteConfig.experience.collectAsStateWithLifecycle()
    var launchPromptsReady by remember { mutableStateOf(!versionWelcomeVisible) }
    LaunchedEffect(versionWelcomeVisible) {
        if (versionWelcomeVisible) launchPromptsReady = false
        else if (!launchPromptsReady) {
            // Let Home and window insets settle before opening a separate window.
            withFrameNanos { }
            delay(260)
            launchPromptsReady = true
        }
    }
    val canShowLaunchPrompts = !versionWelcomeVisible && launchPromptsReady
    val remotePromptPending = remoteExperience.agreement != null || remoteExperience.notice != null
    val festiveSettings by remember(context) { FestiveThemePreferences.get(context).settings }
        .collectAsStateWithLifecycle()
    var showFestiveConsentOffer by remember(context) { mutableStateOf(false) }
    LaunchedEffect(remoteExperience) {
        if (remotePromptPending) {
            showFestiveConsentOffer = false
        }
    }
    LaunchedEffect(festiveSettings.consentState) {
        if (festiveSettings.consentState != FestiveConsentState.UNDECIDED) {
            showFestiveConsentOffer = false
        }
    }
    // Daily "a holiday is coming" prompt. It asks at most once a day, stays quiet for holidays the
    // user already planned, and never competes with the agreement/notice surfaces.
    var upcomingHoliday by remember { mutableStateOf<UpcomingHoliday?>(null) }
    val latestHomeConfig by rememberUpdatedState(state.config)
    LaunchedEffect(canShowLaunchPrompts, remotePromptPending, state.loaded, state.config.id, state.config.scheduleAdjustmentsJson) {
        if (!canShowLaunchPrompts || !state.loaded || remotePromptPending) return@LaunchedEffect
        val holiday = HolidayReminder.upcomingHoliday(context, state.config) ?: return@LaunchedEffect
        if (HolidayReminder.claimDailyPrompt(context)) upcomingHoliday = holiday
    }
    LaunchedEffect(
        canShowLaunchPrompts,
        remotePromptPending,
        state.loaded,
        screen,
        homeDialogVisible,
        updateDialog,
        courseEditorRequest,
        upcomingHoliday,
        festiveSettings.consentState,
    ) {
        if (
            canShowLaunchPrompts &&
            state.loaded &&
            screen is Screen.Home &&
            !homeDialogVisible &&
            updateDialog == null &&
            courseEditorRequest == null &&
            !remotePromptPending &&
            upcomingHoliday == null &&
            festiveSettings.consentState == FestiveConsentState.UNDECIDED
        ) {
            delay(320)
            if (FestiveThemePreferences.get(context).current.consentState == FestiveConsentState.UNDECIDED) {
                showFestiveConsentOffer = true
            }
        }
    }
    val permissionLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {}
    var notificationPermissionRequested by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(canShowLaunchPrompts, remotePromptPending) {
        if (canShowLaunchPrompts && !remotePromptPending && !notificationPermissionRequested &&
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) {
            withFrameNanos { }
            notificationPermissionRequested = true
            permissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }
    // School session expiry reminder: only once per app launch, only when the user is idle on Home
    // and no other prompt is competing, and only while the user keeps the reminder enabled.
    val sessionExpiredState by CampusSessionStatusStore.observe(context).collectAsStateWithLifecycle()
    val autoRefreshProfile by AutoRefreshScheduleStore.observe(context).collectAsStateWithLifecycle()
    var campusSessionExpired by remember(context) { mutableStateOf(false) }
    LaunchedEffect(sessionExpiredState, autoRefreshProfile?.connection) {
        campusSessionExpired = withContext(Dispatchers.IO) { CampusSessionAlerts.anyExpired(context) }
    }
    var sessionReminderShown by rememberSaveable { mutableStateOf(false) }
    var sessionReminderVisible by remember { mutableStateOf(false) }
    LaunchedEffect(
        canShowLaunchPrompts,
        state.loaded,
        screen,
        homeDialogVisible,
        updateDialog,
        courseEditorRequest,
        remotePromptPending,
        upcomingHoliday,
        showFestiveConsentOffer,
        festiveSettings.consentState,
        campusOverlayVisible,
        campusSessionExpired,
        sessionReminderShown,
    ) {
        if (
            !canShowLaunchPrompts ||
            !state.loaded ||
            screen !is Screen.Home ||
            homeDialogVisible ||
            updateDialog != null ||
            courseEditorRequest != null ||
            remotePromptPending ||
            upcomingHoliday != null ||
            showFestiveConsentOffer ||
            campusOverlayVisible ||
            festiveSettings.consentState == FestiveConsentState.UNDECIDED ||
            !campusSessionExpired ||
            sessionReminderShown
        ) return@LaunchedEffect
        if (!CampusCacheStore.isSessionReminderEnabled(context)) return@LaunchedEffect
        delay(320)
        if (CampusCacheStore.isSessionReminderEnabled(context)) {
            sessionReminderShown = true
            sessionReminderVisible = true
        }
    }
    return HomeLaunchPrompts(
        ready = canShowLaunchPrompts,
        experience = remoteExperience,
        showFestiveOffer = showFestiveConsentOffer,
        holiday = upcomingHoliday,
        sessionReminder = sessionReminderVisible,
        dismissFestiveOffer = { showFestiveConsentOffer = false },
        dismissHoliday = {
            upcomingHoliday?.let { HolidayReminder.dismissHoliday(context, it) }
            upcomingHoliday = null
        },
        editHoliday = {
            upcomingHoliday = null
            openAdjustments(latestHomeConfig)
        },
        dismissSessionReminder = { sessionReminderVisible = false }
    )
}

@Composable
internal fun HomeLaunchPrompts.Dialogs(
    config: ScheduleConfigEntity,
    scriptDialog: @Composable () -> Unit
) {
    val context = LocalContext.current
    val fallbackScope = rememberCoroutineScope()
    val festiveScope = remember(context, fallbackScope) {
        (context.applicationContext as? ApplicationScopeOwner)?.applicationScope ?: fallbackScope
    }
    if (allowLocalPrompts && holiday == null && showFestiveOffer) {
        LiquidAlertDialog(
            title = stringResource(com.nangua.nmcake.R.string.festive_consent_title),
            message = stringResource(com.nangua.nmcake.R.string.festive_consent_message),
            actions = listOf(
                LiquidAlertAction(
                    stringResource(com.nangua.nmcake.R.string.festive_consent_decline),
                    LiquidAlertActionStyle.Cancel,
                ) {
                    FestiveThemePreferences.get(context).decline()
                    FestiveThemeRepository.shared.clearActiveState()
                    dismissFestiveOffer()
                },
                LiquidAlertAction(
                    stringResource(com.nangua.nmcake.R.string.festive_consent_accept),
                    LiquidAlertActionStyle.Primary,
                ) {
                    FestiveThemePreferences.get(context).acceptAndEnable()
                    dismissFestiveOffer()
                    festiveScope.launch {
                        FestiveThemeRepository.shared.syncIfAllowed(context, force = true)
                    }
                },
            ),
            config = config,
            onDismissRequest = {
                FestiveThemePreferences.get(context).decline()
                FestiveThemeRepository.shared.clearActiveState()
                dismissFestiveOffer()
            },
        )
    }

    scriptDialog()

    experience.agreement?.takeIf { ready }?.let { agreement ->
        LiquidAlertDialog(
            title = agreement.title,
            message = if (agreement.forceReaccept) {
                stringResource(com.nangua.nmcake.R.string.ui_agreement_updated, agreement.title)
            } else {
                stringResource(com.nangua.nmcake.R.string.ui_agreement_first_use, agreement.title)
            },
            actions = listOf(
                LiquidAlertAction(stringResource(com.nangua.nmcake.R.string.ui_view_text), LiquidAlertActionStyle.Secondary) {
                    runCatching {
                        context.startActivity(Intent(Intent.ACTION_VIEW, agreement.url.toUri()))
                    }
                },
                LiquidAlertAction(stringResource(com.nangua.nmcake.R.string.ui_agree), LiquidAlertActionStyle.Primary) {
                    SleepDownRemoteConfig.acceptAgreement(context, agreement)
                }
            ),
            config = config,
            onDismissRequest = {}
        )
    }

    if (allowLocalPrompts) {
        holiday?.let { holiday ->
            LiquidAlertDialog(
                title = stringResource(com.nangua.nmcake.R.string.ui_holiday_near, holiday.name),
                message = stringResource(
                    com.nangua.nmcake.R.string.ui_holiday_prompt,
                    holiday.name,
                    formatScheduleDate(holiday.start),
                    if (holiday.end != holiday.start) " – ${formatScheduleDate(holiday.end)}" else ""
                ),
                actions = listOf(
                    LiquidAlertAction(stringResource(com.nangua.nmcake.R.string.ui_later), LiquidAlertActionStyle.Cancel) {
                        dismissHoliday()
                    },
                    LiquidAlertAction(stringResource(com.nangua.nmcake.R.string.ui_go_to_settings), LiquidAlertActionStyle.Primary, onClick = editHoliday)
                ),
                config = config,
                onDismissRequest = { dismissHoliday() }
            )
        }
    }

    if (allowLocalPrompts && holiday == null && !showFestiveOffer && sessionReminder) {
        LiquidAlertDialog(
            title = stringResource(com.nangua.nmcake.R.string.campus_session_expired_dialog_title),
            message = stringResource(com.nangua.nmcake.R.string.campus_session_expired_dialog_message),
            actions = listOf(
                LiquidAlertAction(stringResource(com.nangua.nmcake.R.string.ui_later), LiquidAlertActionStyle.Cancel) {
                    dismissSessionReminder()
                },
                LiquidAlertAction(
                    stringResource(com.nangua.nmcake.R.string.campus_session_relogin_action),
                    LiquidAlertActionStyle.Primary,
                    onClick = {
                        dismissSessionReminder()
                        context.openHomeSettingsDetail(SettingsPage.AutoRefreshSchedule, config.id)
                    },
                ),
            ),
            config = config,
            onDismissRequest = { dismissSessionReminder() },
        )
    }
}

@Composable
internal fun HomeNotice(
    notice: RemoteNotice?,
    config: ScheduleConfigEntity,
    inlineWelcomeUsed: Boolean
) {
    val context = LocalContext.current
    notice ?: return
    key(notice.id) {
        val dismissNotice = { SleepDownRemoteConfig.markNoticeShown(context, notice) }
        val action = LiquidAlertAction(stringResource(com.nangua.nmcake.R.string.ui_got_it), LiquidAlertActionStyle.Primary, onClick = dismissNotice)
        if (inlineWelcomeUsed) {
            LiquidAlertOverlay(notice.title, notice.content, action, config, dismissNotice)
        } else {
            LiquidAlertDialog(
                title = notice.title,
                message = notice.content,
                actions = listOf(action),
                config = config,
                useWindowBackdrop = false,
                onDismissRequest = dismissNotice,
            )
        }
    }
}
