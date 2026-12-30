package com.nangua.nmcake.app.ui

import android.app.Activity
import android.os.Bundle
import com.nangua.nmcake.core.locale.LocalizedActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.graphics.Color
import com.nangua.nmcake.CourseScheduleTheme
import com.nangua.nmcake.defaultConfig
import com.nangua.nmcake.feature.feedback.FeedbackEditor
import com.nangua.nmcake.feature.feedback.FeedbackEditorAccentExtra
import com.nangua.nmcake.feature.feedback.FeedbackEditorDarkExtra
import com.nangua.nmcake.feature.feedback.FeedbackClient
import com.nangua.nmcake.transition.ActivityTransitionCoordinator
import com.nangua.nmcake.transition.CrossActivityTransitionHost

open class FeedbackEditorActivityHost : LocalizedActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        ActivityTransitionCoordinator.prepareDestinationBeforeOnCreate(this)
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        ActivityTransitionCoordinator.installDestinationWindowBackground(this)
        val dark = intent.getBooleanExtra(FeedbackEditorDarkExtra, false)
        val accent = Color(intent.getIntExtra(FeedbackEditorAccentExtra, 0xFF007AFF.toInt()))
        val config = defaultConfig().copy(followSystemDarkMode = false, darkMode = dark)
        val client = FeedbackClient(applicationContext)
        setContent {
            CourseScheduleTheme(config) {
                MaterialTheme(colorScheme = MaterialTheme.colorScheme.copy(primary = accent)) {
                    CrossActivityTransitionHost(
                        activity = this,
                        sourceContent = {},
                        handleSystemBack = false,
                    ) { requestClose ->
                        FeedbackEditor(config, client) { submitted ->
                            if (submitted) setResult(Activity.RESULT_OK)
                            requestClose()
                        }
                    }
                }
            }
        }
    }
}
