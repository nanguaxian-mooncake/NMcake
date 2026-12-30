package com.nangua.nmcake.app.entrypoints

import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.view.View
import android.widget.Toast
import com.nangua.nmcake.core.locale.LocalizedActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.toArgb
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.lifecycle.lifecycleScope
import com.nangua.nmcake.AppState
import com.nangua.nmcake.R
import com.nangua.nmcake.data.repository.scheduleData
import com.nangua.nmcake.feature.schedule.GlobalSettingsSaveOwner
import com.nangua.nmcake.MainActivity
import com.nangua.nmcake.OpenOnboardingImportExtra
import com.nangua.nmcake.app.state.ScheduleViewModel
import com.nangua.nmcake.app.state.ScheduleViewModelFactory
import com.nangua.nmcake.app.ui.launchOnboardingEduAdapter
import com.nangua.nmcake.core.performance.rememberHomeWallpaperImages
import com.nangua.nmcake.feature.importing.PendingImportSetupStore
import com.nangua.nmcake.feature.onboarding.VersionWelcomeEntry
import com.nangua.nmcake.feature.onboarding.WelcomeContinueColors
import com.nangua.nmcake.feature.onboarding.VersionWelcomeScreen
import com.nangua.nmcake.glass.captureGlassWindowRegion
import com.nangua.nmcake.transition.ActivityTransitionCoordinator
import com.nangua.nmcake.transition.TransitionAnchorFrame
import com.nangua.nmcake.transition.TransitionLaunchResult
import com.nangua.nmcake.transition.TransitionPayload
import com.nangua.nmcake.transition.TransitionPayloadStore
import com.nangua.nmcake.transition.TransitionRouteId
import com.nangua.nmcake.transition.TransitionSession
import com.nangua.nmcake.transition.TransitionSessionId
import com.nangua.nmcake.transition.TransitionSessionState
import com.nangua.nmcake.transition.liveTransitionBoundsInActivity
import com.nangua.nmcake.transition.transitionSurfaceColor
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class VersionWelcomeActivity : LocalizedActivity() {
    private var opening by mutableStateOf(false)
    private var sessionId: TransitionSessionId? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val bars = WindowCompat.getInsetsController(window, window.decorView)
        bars.hide(WindowInsetsCompat.Type.statusBars())
        bars.isAppearanceLightNavigationBars = false
        if (Build.VERSION.SDK_INT >= 29) window.isNavigationBarContrastEnforced = false
        val restoredId = savedInstanceState?.getString(OpeningSessionState)?.let(::TransitionSessionId)
        TransitionPayloadStore.session(restoredId)?.let(::waitForHome)
        setContent {
            val dataOwner = application.scheduleData
            val globalSettingsSaver = (application as GlobalSettingsSaveOwner).globalSettingsSaver
            val viewModel: ScheduleViewModel = viewModel(
                factory = ScheduleViewModelFactory(application, dataOwner.repository),
            )
            LaunchedEffect(dataOwner) {
                withContext(Dispatchers.IO) { dataOwner.repository.ensureDefaults() }
            }
            val schedulesState by dataOwner.repository.allSchedulesState.collectAsStateWithLifecycle(initialValue = AppState())
            val welcomeMode = VersionWelcomeEntry.modeForIntent(this@VersionWelcomeActivity, intent)
            VersionWelcomeScreen(
                opening = opening,
                onLightBackground = { bars.isAppearanceLightNavigationBars = it },
                onContinue = { source -> openHome(source, openImport = false) },
                onContinueAndImport = { source -> openHome(source, openImport = true) },
                importState = schedulesState,
                onCommitImportDraft = { draft, createNew, onFailure, onSuccess ->
                    viewModel.importDraft(draft, createNew, schedulesState.config.id, onFailure = onFailure) { scheduleId ->
                        PendingImportSetupStore.put(this@VersionWelcomeActivity, scheduleId)
                        onSuccess(scheduleId)
                    }
                },
                onLaunchEduAdapter = { adapter -> launchOnboardingEduAdapter(this@VersionWelcomeActivity, adapter) },
                onDecline = { finishAffinity() },
                mode = welcomeMode,
                prepareFirstLaunch = VersionWelcomeEntry.preparesFirstLaunch(intent),
                initialConfig = if (schedulesState.loaded) schedulesState.config else com.nangua.nmcake.model.defaultConfig(),
                hasExistingCourses = schedulesState.loaded && schedulesState.allCourses.isNotEmpty(),
                onSaveGeneralConfig = { globalSettingsSaver.enqueueGeneral(it, baseline = schedulesState.config) },
                onSaveNotificationConfig = { globalSettingsSaver.enqueueNotification(it, baseline = schedulesState.config) },
            )
        }
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putString(OpeningSessionState, sessionId?.value)
    }

    private fun openHome(source: View?, openImport: Boolean = false) {
        if (opening) return
        opening = true
        lifecycleScope.launch {
            val destination = Intent(this@VersionWelcomeActivity, MainActivity::class.java).apply {
                if (openImport) putExtra(OpenOnboardingImportExtra, true)
            }
            val bounds = source?.liveTransitionBoundsInActivity(this@VersionWelcomeActivity)
            try {
                if (bounds == null) {
                    startActivity(destination.addFlags(Intent.FLAG_ACTIVITY_NO_ANIMATION))
                    finishWelcome()
                    return@launch
                }
                val anchor = TransitionAnchorFrame(bounds, bounds.height / 2f, bitmap = null)
                val result = ActivityTransitionCoordinator.open(
                    this@VersionWelcomeActivity, TransitionRouteId.WelcomeToHome, destination,
                    TransitionPayload(openingAnchor = anchor, returnAnchorProvider = null, openingSourceView = source),
                    prepareLegacy = { payload ->
                        val frame = captureGlassWindowRegion(window, bounds)
                        val underlay = if (Build.VERSION.SDK_INT < 30) {
                            val decor = window.decorView
                            captureGlassWindowRegion(window, Rect(0f, 0f, decor.width.toFloat(), decor.height.toFloat()))
                        } else null
                        val fill = frame?.let { transitionSurfaceColor(it, WelcomeContinueColors.surface.toArgb()) }
                        payload.copy(openingAnchor = anchor.copy(bitmap = frame, surfaceColor = fill), backgroundBitmap = underlay)
                    },
                )
                if (result is TransitionLaunchResult.Failed) {
                    showLaunchError()
                } else {
                    val session = TransitionPayloadStore.session(result.sessionId)
                    if (session == null) finishWelcome() else waitForHome(session)
                }
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: RuntimeException) {
                showLaunchError()
            }
        }
    }

    private fun waitForHome(session: TransitionSession) {
        sessionId = session.id
        opening = true
        lifecycleScope.launch {
            val terminal = session.state.first { it.terminal }
            sessionId = null
            if (terminal == TransitionSessionState.Finished) finishWelcome() else opening = false
        }
    }

    private fun showLaunchError() {
        opening = false
        Toast.makeText(this, getString(R.string.welcome_open_failed), Toast.LENGTH_SHORT).show()
    }

    @Suppress("DEPRECATION")
    private fun finishWelcome() {
        VersionWelcomeEntry.markSeen(this)
        if (Build.VERSION.SDK_INT >= 34) overrideActivityTransition(OVERRIDE_TRANSITION_CLOSE, 0, 0)
        finish()
        overridePendingTransition(0, 0)
    }

    private companion object {
        const val OpeningSessionState = "welcome_opening_session"
    }
}
