package com.trustpay.chargingreward

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.util.Log

/**
 * Receives BOOT_COMPLETED broadcast to ensure the charging detection
 * system is active after device reboot.
 *
 * The ChargingReceiver is registered in the manifest with intent filters,
 * so it will automatically receive power events. This receiver simply
 * logs the boot event for debugging purposes.
 */
class BootReceiver : BroadcastReceiver() {

    companion object {
        private const val TAG = "BootReceiver"
    }

    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action == Intent.ACTION_BOOT_COMPLETED) {
            Log.d(TAG, "Boot completed - charging reward system is active")
        }
    }
}
