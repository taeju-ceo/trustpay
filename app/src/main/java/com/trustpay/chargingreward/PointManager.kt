package com.trustpay.chargingreward

import android.content.Context
import android.content.SharedPreferences

/**
 * Manages the user's point balance using SharedPreferences.
 * Each charging event credits 10 won to the user's account.
 */
object PointManager {

    private const val PREFS_NAME = "charging_reward_prefs"
    private const val KEY_BALANCE = "point_balance"
    private const val KEY_TOTAL_EARNED = "total_earned"
    private const val KEY_CHARGE_COUNT = "charge_count"
    private const val KEY_LAST_CREDIT_TIME = "last_credit_time"

    private const val CREDIT_AMOUNT = 10 // 10 won per charge event
    private const val MIN_CREDIT_INTERVAL_MS = 60_000L // Minimum 1 minute between credits

    private fun getPrefs(context: Context): SharedPreferences {
        return context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    }

    /**
     * Credits 10 won to the user's account for a charging event.
     * Returns true if the credit was applied, false if it was too soon since last credit.
     */
    fun creditForCharging(context: Context): Boolean {
        val prefs = getPrefs(context)
        val now = System.currentTimeMillis()
        val lastCreditTime = prefs.getLong(KEY_LAST_CREDIT_TIME, 0L)

        // Prevent rapid repeated credits (e.g., from cable wiggling)
        if (now - lastCreditTime < MIN_CREDIT_INTERVAL_MS) {
            return false
        }

        val currentBalance = prefs.getInt(KEY_BALANCE, 0)
        val totalEarned = prefs.getInt(KEY_TOTAL_EARNED, 0)
        val chargeCount = prefs.getInt(KEY_CHARGE_COUNT, 0)

        prefs.edit()
            .putInt(KEY_BALANCE, currentBalance + CREDIT_AMOUNT)
            .putInt(KEY_TOTAL_EARNED, totalEarned + CREDIT_AMOUNT)
            .putInt(KEY_CHARGE_COUNT, chargeCount + 1)
            .putLong(KEY_LAST_CREDIT_TIME, now)
            .apply()

        return true
    }

    /** Returns the current point balance in won. */
    fun getBalance(context: Context): Int {
        return getPrefs(context).getInt(KEY_BALANCE, 0)
    }

    /** Returns the total amount ever earned in won. */
    fun getTotalEarned(context: Context): Int {
        return getPrefs(context).getInt(KEY_TOTAL_EARNED, 0)
    }

    /** Returns the total number of charge events credited. */
    fun getChargeCount(context: Context): Int {
        return getPrefs(context).getInt(KEY_CHARGE_COUNT, 0)
    }

    /** Returns the credit amount per charge event. */
    fun getCreditAmount(): Int {
        return CREDIT_AMOUNT
    }
}
