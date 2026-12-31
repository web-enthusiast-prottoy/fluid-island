package com.example.providers

import android.Manifest
import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothManager
import android.bluetooth.BluetoothProfile
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.content.ContextCompat
import com.example.core.model.BluetoothState

class BluetoothProvider(
    private val context: Context,
    private val onBluetoothChanged: (BluetoothState) -> Unit
) {
    private val btManager = context.getSystemService(BluetoothManager::class.java)
    private var started = false
    private var latestState = BluetoothState()

    private val receiver = object : BroadcastReceiver() {
        override fun onReceive(ctx: Context?, intent: Intent?) {
            val action = intent?.action ?: return
            when (action) {
                BluetoothAdapter.ACTION_STATE_CHANGED -> refreshConnectedDevices()
                BluetoothDevice.ACTION_ACL_CONNECTED,
                BluetoothDevice.ACTION_ACL_DISCONNECTED -> {
                    val device = if (Build.VERSION.SDK_INT >= 33) {
                        intent.getParcelableExtra(BluetoothDevice.EXTRA_DEVICE, BluetoothDevice::class.java)
                    } else {
                        @Suppress("DEPRECATION")
                        intent.getParcelableExtra(BluetoothDevice.EXTRA_DEVICE)
                    }
                    if (action == BluetoothDevice.ACTION_ACL_CONNECTED) {
                        val name = safeDeviceName(device)
                        latestState = latestState.copy(
                            isEnabled = true,
                            connectedDeviceName = name ?: latestState.connectedDeviceName,
                            connectedCount = (latestState.connectedCount + 1).coerceAtLeast(1)
                        )
                        onBluetoothChanged(latestState)
                    } else {
                        refreshConnectedDevices()
                    }
                }
                "android.bluetooth.device.action.BATTERY_LEVEL_CHANGED" -> {
                    val level = intent.getIntExtra("android.bluetooth.device.extra.BATTERY_LEVEL", -1)
                    if (level in 0..100) {
                        latestState = latestState.copy(connectedBatteryPercent = level)
                        onBluetoothChanged(latestState)
                    }
                }
            }
        }
    }

    fun start() {
        if (started) return
        started = true
        val filter = IntentFilter().apply {
            addAction(BluetoothAdapter.ACTION_STATE_CHANGED)
            addAction(BluetoothDevice.ACTION_ACL_CONNECTED)
            addAction(BluetoothDevice.ACTION_ACL_DISCONNECTED)
            addAction("android.bluetooth.device.action.BATTERY_LEVEL_CHANGED")
        }
        ContextCompat.registerReceiver(context, receiver, filter, ContextCompat.RECEIVER_EXPORTED)
        refreshConnectedDevices()
    }

    fun stop() {
        if (!started) return
        started = false
        runCatching { context.unregisterReceiver(receiver) }
    }

    @Suppress("MissingPermission")
    fun refreshConnectedDevices() {
        if (!hasPermission()) {
            latestState = BluetoothState(isEnabled = false)
            onBluetoothChanged(latestState)
            return
        }
        val adapter = btManager?.adapter
        val enabled = adapter?.isEnabled == true
        if (!enabled) {
            latestState = BluetoothState(isEnabled = false)
            onBluetoothChanged(latestState)
            return
        }

        val a2dp = runCatching { btManager.getConnectedDevices(BluetoothProfile.A2DP) }.getOrDefault(emptyList())
        val headset = runCatching { btManager.getConnectedDevices(BluetoothProfile.HEADSET) }.getOrDefault(emptyList())
        val combined = (a2dp + headset).distinctBy { it.address }
        val first = combined.firstOrNull()
        val name = safeDeviceName(first)

        latestState = latestState.copy(
            isEnabled = true,
            connectedDeviceName = name,
            connectedCount = combined.size,
            connectedBatteryPercent = if (combined.isEmpty()) null else latestState.connectedBatteryPercent
        )
        onBluetoothChanged(latestState)
    }

    @Suppress("MissingPermission")
    private fun safeDeviceName(device: BluetoothDevice?): String? {
        if (device == null || !hasPermission()) return null
        return runCatching { device.name }.getOrNull()
    }

    private fun hasPermission(): Boolean {
        return if (Build.VERSION.SDK_INT >= 31) {
            ContextCompat.checkSelfPermission(context, Manifest.permission.BLUETOOTH_CONNECT) == PackageManager.PERMISSION_GRANTED
        } else true
    }
}
