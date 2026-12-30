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
import com.nangua.nmcake.feature.feedback.FeedbackClient
import com.nangua.nmcake.feature.feedback.FeedbackDetailPage
import com.nangua.nmcake.feature.feedback.FeedbackEditorAccentExtra
import com.nangua.nmcake.feature.feedback.FeedbackEditorDarkExtra
import com.nangua.nmcake.feature.feedback.feedbackDetailItem

open class FeedbackDetailActivityHost : LocalizedActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val item = intent.feedbackDetailItem()
        if (item == null) {
            finish()
            return
        }
        enableEdgeToEdge()
        val dark = intent.getBooleanExtra(FeedbackEditorDarkExtra, false)
        val accent = Color(intent.getIntExtra(FeedbackEditorAccentExtra, 0xFF007AFF.toInt()))
        val config = defaultConfig().copy(followSystemDarkMode = false, darkMode = dark)
        val client = FeedbackClient(applicationContext)
        setContent {
            CourseScheduleTheme(config) {
                MaterialTheme(colorScheme = MaterialTheme.colorScheme.copy(primary = accent)) {
                    FeedbackDetailPage(item, config, client, onBack = ::finish, onDeleted = {
                        setResult(Activity.RESULT_OK)
                        finish()
                    })
                }
            }
        }
    }
}
