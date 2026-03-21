package com.trustpay.chargingreward

import android.animation.ObjectAnimator
import android.animation.ValueAnimator
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.graphics.PixelFormat
import android.os.BatteryManager
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.util.Log
import android.view.Gravity
import android.view.LayoutInflater
import android.view.View
import android.view.WindowManager
import android.view.animation.LinearInterpolator
import android.widget.ImageButton
import android.widget.ProgressBar
import android.widget.TextView

/**
 * Foreground service that displays a full-screen charging info overlay.
 *
 * The overlay shows:
 * - Current battery level and charging status
 * - Scrolling advertisement text (marquee)
 * - "+10 won" credit notification
 * - Close button to dismiss the overlay
 *
 * The service automatically credits 10 won to the user's account
 * when the overlay is shown (once per charging event).
 */
class ChargingOverlayService : Service() {

    companion object {
        private const val TAG = "ChargingOverlayService"
        private const val NOTIFICATION_ID = 1001
        private const val CHANNEL_ID = "charging_overlay_channel"
        const val ACTION_SHOW_OVERLAY = "com.trustpay.chargingreward.SHOW_OVERLAY"
        const val ACTION_HIDE_OVERLAY = "com.trustpay.chargingreward.HIDE_OVERLAY"
    }

    private var windowManager: WindowManager? = null
    private var overlayView: View? = null
    private val handler = Handler(Looper.getMainLooper())
    private var batteryUpdateRunnable: Runnable? = null

    private val batteryReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            updateBatteryInfo(intent)
        }
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        windowManager = getSystemService(WINDOW_SERVICE) as WindowManager
        createNotificationChannel()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_SHOW_OVERLAY -> {
                startForeground(NOTIFICATION_ID, createNotification())
                showOverlay()
            }
            ACTION_HIDE_OVERLAY -> {
                removeOverlay()
                stopForeground(STOP_FOREGROUND_REMOVE)
                stopSelf()
            }
        }
        return START_NOT_STICKY
    }

    override fun onDestroy() {
        removeOverlay()
        super.onDestroy()
    }

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                "충전 리워드 알림",
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = "충전 중 오버레이 표시 알림"
                setShowBadge(false)
            }
            val notificationManager = getSystemService(NotificationManager::class.java)
            notificationManager.createNotificationChannel(channel)
        }
    }

    private fun createNotification(): Notification {
        val pendingIntent = PendingIntent.getActivity(
            this,
            0,
            Intent(this, MainActivity::class.java),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        return Notification.Builder(this, CHANNEL_ID)
            .setContentTitle("충전 리워드 활성화")
            .setContentText("충전 중 광고를 보고 포인트를 적립하세요!")
            .setSmallIcon(android.R.drawable.ic_lock_idle_charging)
            .setContentIntent(pendingIntent)
            .setOngoing(true)
            .build()
    }

    private fun showOverlay() {
        if (overlayView != null) {
            Log.d(TAG, "Overlay already showing")
            return
        }

        // Credit 10 won to the user's account
        val credited = PointManager.creditForCharging(this)
        if (credited) {
            Log.d(TAG, "Credited 10 won for charging event")
        }

        val inflater = LayoutInflater.from(this)
        overlayView = inflater.inflate(R.layout.overlay_charging, null)

        val layoutParams = WindowManager.LayoutParams(
            WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
                WindowManager.LayoutParams.FLAG_SHOW_WHEN_LOCKED,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.CENTER
        }

        // Set up UI elements
        setupOverlayUI(credited)

        // Add overlay to window
        windowManager?.addView(overlayView, layoutParams)

        // Register battery receiver for live updates
        val filter = IntentFilter(Intent.ACTION_BATTERY_CHANGED)
        registerReceiver(batteryReceiver, filter)

        // Start periodic battery updates
        startBatteryUpdates()

        Log.d(TAG, "Overlay shown")
    }

    private fun setupOverlayUI(credited: Boolean) {
        val view = overlayView ?: return

        // Close button
        val btnClose = view.findViewById<ImageButton>(R.id.btnCloseOverlay)
        btnClose.setOnClickListener {
            removeOverlay()
            stopForeground(STOP_FOREGROUND_REMOVE)
            stopSelf()
        }

        // Credit notification
        val tvCredit = view.findViewById<TextView>(R.id.tvCreditNotification)
        if (credited) {
            tvCredit.text = "+10원 적립 완료!"
            tvCredit.visibility = View.VISIBLE
            // Fade out credit notification after 3 seconds
            handler.postDelayed({
                tvCredit.animate()
                    .alpha(0f)
                    .setDuration(1000)
                    .withEndAction { tvCredit.visibility = View.GONE }
                    .start()
            }, 3000)
        } else {
            tvCredit.visibility = View.GONE
        }

        // Current balance
        val tvBalance = view.findViewById<TextView>(R.id.tvOverlayBalance)
        val balance = PointManager.getBalance(this)
        tvBalance.text = "보유 포인트: ${balance}원"

        // Scrolling ad text - set up marquee
        val tvAd = view.findViewById<TextView>(R.id.tvScrollingAd)
        tvAd.isSelected = true // Required for marquee to work

        // Secondary scrolling ad
        val tvAd2 = view.findViewById<TextView>(R.id.tvScrollingAd2)
        tvAd2.isSelected = true

        // Initial battery info
        val batteryStatus = registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
        if (batteryStatus != null) {
            updateBatteryInfo(batteryStatus)
        }
    }

    private fun updateBatteryInfo(intent: Intent) {
        val view = overlayView ?: return

        val level = intent.getIntExtra(BatteryManager.EXTRA_LEVEL, -1)
        val scale = intent.getIntExtra(BatteryManager.EXTRA_SCALE, -1)
        val batteryPct = if (level >= 0 && scale > 0) (level * 100 / scale) else 0

        val status = intent.getIntExtra(BatteryManager.EXTRA_STATUS, -1)
        val isCharging = status == BatteryManager.BATTERY_STATUS_CHARGING ||
            status == BatteryManager.BATTERY_STATUS_FULL

        val plugged = intent.getIntExtra(BatteryManager.EXTRA_PLUGGED, -1)
        val chargingSource = when (plugged) {
            BatteryManager.BATTERY_PLUGGED_USB -> "USB"
            BatteryManager.BATTERY_PLUGGED_AC -> "AC 충전기"
            BatteryManager.BATTERY_PLUGGED_WIRELESS -> "무선 충전"
            else -> "알 수 없음"
        }

        val temperature = intent.getIntExtra(BatteryManager.EXTRA_TEMPERATURE, 0) / 10.0

        // Update UI
        val tvBatteryLevel = view.findViewById<TextView>(R.id.tvBatteryLevel)
        tvBatteryLevel.text = "${batteryPct}%"

        val tvChargingStatus = view.findViewById<TextView>(R.id.tvChargingStatus)
        tvChargingStatus.text = if (isCharging) "충전 중 ⚡" else "연결됨"

        val tvChargingSource = view.findViewById<TextView>(R.id.tvChargingSource)
        tvChargingSource.text = "충전 방식: $chargingSource"

        val tvTemperature = view.findViewById<TextView>(R.id.tvBatteryTemperature)
        tvTemperature.text = "배터리 온도: ${temperature}°C"

        val progressBattery = view.findViewById<ProgressBar>(R.id.progressBattery)
        progressBattery.progress = batteryPct
    }

    private fun startBatteryUpdates() {
        batteryUpdateRunnable = object : Runnable {
            override fun run() {
                val batteryStatus = registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
                if (batteryStatus != null) {
                    updateBatteryInfo(batteryStatus)
                }
                handler.postDelayed(this, 10000) // Update every 10 seconds
            }
        }
        handler.postDelayed(batteryUpdateRunnable!!, 10000)
    }

    private fun removeOverlay() {
        batteryUpdateRunnable?.let { handler.removeCallbacks(it) }
        batteryUpdateRunnable = null

        overlayView?.let {
            try {
                windowManager?.removeView(it)
            } catch (e: IllegalArgumentException) {
                Log.w(TAG, "Overlay view already removed")
            }
        }
        overlayView = null

        try {
            unregisterReceiver(batteryReceiver)
        } catch (e: IllegalArgumentException) {
            // Receiver not registered
        }

        Log.d(TAG, "Overlay removed")
    }
}
