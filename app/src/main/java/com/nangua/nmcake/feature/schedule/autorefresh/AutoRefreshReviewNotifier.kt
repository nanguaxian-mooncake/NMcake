package com.nangua.nmcake.feature.schedule.autorefresh

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.nangua.nmcake.MainActivity
import com.nangua.nmcake.OpenAutoRefreshReviewExtra
import com.nangua.nmcake.R
import com.nangua.nmcake.core.identity.currentLiveUpdateIconResId

/** 后台检测到新的课表变更时提醒用户核对；确认/清除待核对内容后取消。 */
internal object AutoRefreshReviewNotifier {
    private const val ChannelId = "schedule_refresh_review"
    private const val NotificationId = 20260721

    @Volatile private var foreground = false

    fun onProcessStart() {
        foreground = true
    }

    fun onProcessStop() {
        foreground = false
    }

    fun notifyPending(context: Context, review: PendingScheduleRefresh) {
        val app = context.applicationContext
        if (foreground) return
        val count = review.count
        if (count <= 0) return
        if (!canPost(app)) return
        ensureChannel(app)
        val intent = Intent(app, MainActivity::class.java).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP)
            putExtra(OpenAutoRefreshReviewExtra, true)
        }
        val pendingIntent = PendingIntent.getActivity(
            app,
            NotificationId,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val notification = NotificationCompat.Builder(app, ChannelId)
            .setSmallIcon(currentLiveUpdateIconResId(app))
            .setContentTitle(app.getString(R.string.auto_refresh_notify_title))
            .setContentText(app.getString(R.string.auto_refresh_notify_text, review.schoolName, count))
            .setContentIntent(pendingIntent)
            .setAutoCancel(true)
            .setOnlyAlertOnce(true)
            .setCategory(NotificationCompat.CATEGORY_STATUS)
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .build()
        try {
            NotificationManagerCompat.from(app).notify(NotificationId, notification)
        } catch (_: SecurityException) {
            // 用户未授权通知时静默忽略，核对面板仍会在打开 App 时出现。
        }
    }

    fun cancel(context: Context) {
        runCatching { NotificationManagerCompat.from(context.applicationContext).cancel(NotificationId) }
    }

    private fun canPost(context: Context): Boolean {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) !=
            PackageManager.PERMISSION_GRANTED
        ) return false
        return NotificationManagerCompat.from(context).areNotificationsEnabled()
    }

    private fun ensureChannel(context: Context) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val manager = context.getSystemService(NotificationManager::class.java) ?: return
        if (manager.getNotificationChannel(ChannelId) != null) return
        manager.createNotificationChannel(
            NotificationChannel(
                ChannelId,
                context.getString(R.string.auto_refresh_notify_channel),
                NotificationManager.IMPORTANCE_DEFAULT,
            ).apply {
                description = context.getString(R.string.auto_refresh_notify_channel_desc)
                setShowBadge(true)
            }
        )
    }
}
