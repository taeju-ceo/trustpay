package com.trustpay.chargingreward

import android.content.Intent
import android.content.IntentFilter
import android.net.Uri
import android.os.BatteryManager
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.view.View
import android.widget.Button
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity

/**
 * Main activity that displays:
 * - Current point balance and earning statistics
 * - Overlay permission status and request button
 * - Service activation status
 * - Quick action buttons
 */
class MainActivity : AppCompatActivity() {

    companion object {
        private const val REQUEST_OVERLAY_PERMISSION = 1001
    }

    private lateinit var tvBalance: TextView
    private lateinit var tvTotalEarned: TextView
    private lateinit var tvChargeCount: TextView
    private lateinit var tvPermissionStatus: TextView
    private lateinit var tvServiceStatus: TextView
    private lateinit var tvChargingInfo: TextView
    private lateinit var btnRequestPermission: Button
    private lateinit var btnTestOverlay: Button

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        initViews()
        setupButtons()
    }

    override fun onResume() {
        super.onResume()
        updateUI()
    }

    private fun initViews() {
        tvBalance = findViewById(R.id.tvBalance)
        tvTotalEarned = findViewById(R.id.tvTotalEarned)
        tvChargeCount = findViewById(R.id.tvChargeCount)
        tvPermissionStatus = findViewById(R.id.tvPermissionStatus)
        tvServiceStatus = findViewById(R.id.tvServiceStatus)
        tvChargingInfo = findViewById(R.id.tvChargingInfo)
        btnRequestPermission = findViewById(R.id.btnRequestPermission)
        btnTestOverlay = findViewById(R.id.btnTestOverlay)
    }

    private fun setupButtons() {
        btnRequestPermission.setOnClickListener {
            requestOverlayPermission()
        }

        btnTestOverlay.setOnClickListener {
            testOverlay()
        }
    }

    private fun updateUI() {
        // Update point balance
        val balance = PointManager.getBalance(this)
        val totalEarned = PointManager.getTotalEarned(this)
        val chargeCount = PointManager.getChargeCount(this)

        tvBalance.text = "${balance}원"
        tvTotalEarned.text = "총 적립: ${totalEarned}원"
        tvChargeCount.text = "충전 횟수: ${chargeCount}회"

        // Update permission status
        val hasOverlayPermission = Settings.canDrawOverlays(this)
        if (hasOverlayPermission) {
            tvPermissionStatus.text = "오버레이 권한: 허용됨 ✓"
            tvPermissionStatus.setTextColor(getColor(R.color.status_active))
            btnRequestPermission.visibility = View.GONE
        } else {
            tvPermissionStatus.text = "오버레이 권한: 허용 필요"
            tvPermissionStatus.setTextColor(getColor(R.color.status_inactive))
            btnRequestPermission.visibility = View.VISIBLE
        }

        // Update service status
        tvServiceStatus.text = if (hasOverlayPermission) {
            "서비스 상태: 활성화 ✓"
        } else {
            "서비스 상태: 권한 필요"
        }

        // Update charging info
        val batteryStatus = registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
        if (batteryStatus != null) {
            val level = batteryStatus.getIntExtra(BatteryManager.EXTRA_LEVEL, -1)
            val scale = batteryStatus.getIntExtra(BatteryManager.EXTRA_SCALE, -1)
            val batteryPct = if (level >= 0 && scale > 0) (level * 100 / scale) else 0

            val status = batteryStatus.getIntExtra(BatteryManager.EXTRA_STATUS, -1)
            val isCharging = status == BatteryManager.BATTERY_STATUS_CHARGING ||
                status == BatteryManager.BATTERY_STATUS_FULL

            tvChargingInfo.text = if (isCharging) {
                "현재 상태: 충전 중 ⚡ ($batteryPct%)"
            } else {
                "현재 상태: 충전 중 아님 ($batteryPct%)"
            }
        }

        // Enable/disable test button
        btnTestOverlay.isEnabled = hasOverlayPermission
    }

    private fun requestOverlayPermission() {
        val intent = Intent(
            Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
            Uri.parse("package:$packageName")
        )
        startActivityForResult(intent, REQUEST_OVERLAY_PERMISSION)
    }

    private fun testOverlay() {
        if (!Settings.canDrawOverlays(this)) {
            Toast.makeText(this, "오버레이 권한이 필요합니다", Toast.LENGTH_SHORT).show()
            return
        }

        val serviceIntent = Intent(this, ChargingOverlayService::class.java).apply {
            action = ChargingOverlayService.ACTION_SHOW_OVERLAY
        }

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            startForegroundService(serviceIntent)
        } else {
            startService(serviceIntent)
        }

        Toast.makeText(this, "충전 오버레이를 표시합니다", Toast.LENGTH_SHORT).show()
    }

    @Deprecated("Use registerForActivityResult")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (requestCode == REQUEST_OVERLAY_PERMISSION) {
            updateUI()
            if (Settings.canDrawOverlays(this)) {
                Toast.makeText(this, "오버레이 권한이 허용되었습니다!", Toast.LENGTH_SHORT).show()
            }
        }
    }
}
