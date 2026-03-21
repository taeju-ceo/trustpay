package com.trustpay.chargingreward

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.Build
import android.provider.Settings
import android.util.Log

/**
 * BroadcastReceiver that detects power connection and disconnection events.
 * When power is connected, it starts the ChargingOverlayService to show
 * the charging info overlay with scrolling ads and credits 10 won.
 */
class ChargingReceiver : BroadcastReceiver() {

    companion object {
        private const val TAG = "ChargingReceiver"
    }

    override fun onReceive(context: Context, intent: Intent) {
        when (intent.action) {
            Intent.ACTION_POWER_CONNECTED -> {
                Log.d(TAG, "Power connected detected")
                startOverlayService(context)
            }
            Intent.ACTION_POWER_DISCONNECTED -> {
                Log.d(TAG, "Power disconnected detected")
                stopOverlayService(context)
            }
        }
    }

    private fun startOverlayService(context: Context) {
        // Check if overlay permission is granted
        if (!Settings.canDrawOverlays(context)) {
            Log.w(TAG, "Overlay permission not granted, cannot show charging overlay")
            return
        }

        val serviceIntent = Intent(context, ChargingOverlayService::class.java).apply {
            action = ChargingOverlayService.ACTION_SHOW_OVERLAY
        }

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            context.startForegroundService(serviceIntent)
        } else {
            context.startService(serviceIntent)
        }
    }

    private fun stopOverlayService(context: Context) {
        val serviceIntent = Intent(context, ChargingOverlayService::class.java).apply {
            action = ChargingOverlayService.ACTION_HIDE_OVERLAY
        }
        context.startService(serviceIntent)
    }
}
