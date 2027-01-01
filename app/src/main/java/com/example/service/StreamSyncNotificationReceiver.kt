package com.example.service

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.example.integration.HubExternalAction
import com.example.integration.StreamSyncHubBridge

/**
 * Handles quick action taps from the HyperOS Super Island / notification shade.
 */
class StreamSyncNotificationReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val prefs = context.getSharedPreferences(StreamSyncHubBridge.PREFS_NAME, Context.MODE_PRIVATE)
        when (intent.action) {
            ACTION_TOGGLE_ECO -> {
                val current = prefs.getBoolean(StreamSyncHubBridge.KEY_BATTERY_SAVER, false)
                val next = !current
                prefs.edit().putBoolean(StreamSyncHubBridge.KEY_BATTERY_SAVER, next).apply()
                StreamSyncHubBridge.emitAction(HubExternalAction.ToggleBatterySaver(next))
            }
            ACTION_DISCONNECT -> {
                StreamSyncHubBridge.emitAction(HubExternalAction.Disconnect)
            }
        }
    }

    companion object {
        const val ACTION_TOGGLE_ECO = "com.example.ACTION_TOGGLE_ECO"
        const val ACTION_DISCONNECT = "com.example.ACTION_DISCONNECT"
    }
}
