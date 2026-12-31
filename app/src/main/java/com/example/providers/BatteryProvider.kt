package com.example.providers

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.BatteryManager
import android.os.Build
import android.os.PowerManager
import androidx.core.content.ContextCompat
import com.example.core.model.BatteryState

class BatteryProvider(
    private val context: Context,
    private val onBatteryChanged: (BatteryState) -> Unit
) {
    private var started = false
    private val batteryManager = context.getSystemService(BatteryManager::class.java)
    private val powerManager = context.getSystemService(PowerManager::class.java)

    private val receiver = object : BroadcastReceiver() {
        override fun onReceive(ctx: Context?, intent: Intent?) {
            when (intent?.action) {
                Intent.ACTION_BATTERY_CHANGED -> publishFromIntent(intent)
                PowerManager.ACTION_POWER_SAVE_MODE_CHANGED -> readStickyAndPublish()
            }
        }
    }

    fun start() {
        if (started) return
        started = true
        val filter = IntentFilter().apply {
            addAction(Intent.ACTION_BATTERY_CHANGED)
            addAction(PowerManager.ACTION_POWER_SAVE_MODE_CHANGED)
        }
        val sticky = ContextCompat.registerReceiver(
            context,
            receiver,
            filter,
            ContextCompat.RECEIVER_NOT_EXPORTED
        )
        if (sticky != null) {
            publishFromIntent(sticky)
        } else {
            readStickyAndPublish()
        }
    }

    fun stop() {
        if (!started) return
        started = false
        runCatching { context.unregisterReceiver(receiver) }
    }

    private fun readStickyAndPublish() {
        val sticky = context.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
        if (sticky != null) {
            publishFromIntent(sticky)
        }
    }

    private fun publishFromIntent(intent: Intent) {
        val level = intent.getIntExtra(BatteryManager.EXTRA_LEVEL, -1)
        val scale = intent.getIntExtra(BatteryManager.EXTRA_SCALE, 100).coerceAtLeast(1)
        val pct = if (level >= 0) ((level * 100f) / scale).toInt().coerceIn(0, 100) else -1
        val status = intent.getIntExtra(BatteryManager.EXTRA_STATUS, -1)
        val isCharging = status == BatteryManager.BATTERY_STATUS_CHARGING ||
            status == BatteryManager.BATTERY_STATUS_FULL
        val isFull = status == BatteryManager.BATTERY_STATUS_FULL
        val rawTemp = intent.getIntExtra(BatteryManager.EXTRA_TEMPERATURE, Int.MIN_VALUE)
        val tempC = if (rawTemp != Int.MIN_VALUE && rawTemp > 0) rawTemp / 10f else null

        val remainingMinutes = if (isCharging && !isFull && Build.VERSION.SDK_INT >= 28) {
            val ms = batteryManager?.computeChargeTimeRemaining() ?: -1L
            if (ms > 0L) (ms / 60_000L).toInt().coerceAtLeast(1) else null
        } else null

        val saver = powerManager?.isPowerSaveMode ?: false

        onBatteryChanged(
            BatteryState(
                percentage = pct,
                isCharging = isCharging,
                isFull = isFull,
                temperatureCelsius = tempC,
                remainingChargeMinutes = remainingMinutes,
                isBatterySaver = saver
            )
        )
    }
}
