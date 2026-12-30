package com.nangua.nmcake

import com.nangua.nmcake.feature.reminder.LiveUpdateDnd
import com.nangua.nmcake.feature.reminder.NotificationScheduler

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent

class LiveUpdateActionReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        when (intent.action) {
            NotificationScheduler.ACTION_CANCEL_LIVE_UPDATE -> {
                NotificationScheduler.cancelCurrentLiveUpdate(
                    context,
                    intent.getStringExtra("muteKey"),
                    intent.getStringExtra("muteUntil")
                )
            }
            NotificationScheduler.ACTION_TOGGLE_DND -> {
                LiveUpdateDnd.toggle(context) { NotificationScheduler.requestRefresh(context) }
            }
        }
    }
}
