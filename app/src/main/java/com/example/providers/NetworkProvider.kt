package com.example.providers

import android.Manifest
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.net.TrafficStats
import android.net.wifi.WifiManager
import android.os.Build
import android.provider.Settings
import android.telephony.SignalStrength
import android.telephony.TelephonyCallback
import android.telephony.TelephonyDisplayInfo
import android.telephony.TelephonyManager
import androidx.annotation.RequiresApi
import androidx.core.content.ContextCompat
import com.example.core.model.NetworkGeneration
import com.example.core.model.NetworkState
import kotlinx.coroutines.*

class NetworkProvider(
    private val context: Context,
    private val onNetworkChanged: (NetworkState) -> Unit
) {
    private val connectivityManager = context.getSystemService(ConnectivityManager::class.java)
    private val wifiManager = context.getSystemService(WifiManager::class.java)
    private val telephonyManager = context.getSystemService(TelephonyManager::class.java)

    private var started = false
    private var current = NetworkState()
    private var telephonyCallback: Any? = null
    private var speedPollingJob: Job? = null
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private var speedIndicatorActive = false
    private var screenVisible = true

    private var lastRxBytes = -1L
    private var lastTxBytes = -1L
    private var lastSampleMs = 0L

    private val networkCallback = object : ConnectivityManager.NetworkCallback() {
        override fun onAvailable(network: Network) = refreshConnectivity()
        override fun onLost(network: Network) = refreshConnectivity()
        override fun onCapabilitiesChanged(network: Network, caps: NetworkCapabilities) = refreshConnectivity()
    }

    private val airplaneReceiver = object : BroadcastReceiver() {
        override fun onReceive(ctx: Context?, intent: Intent?) {
            refreshConnectivity()
        }
    }

    fun start() {
        if (started) return
        started = true
        runCatching { connectivityManager?.registerDefaultNetworkCallback(networkCallback) }
        ContextCompat.registerReceiver(
            context,
            airplaneReceiver,
            IntentFilter(Intent.ACTION_AIRPLANE_MODE_CHANGED),
            ContextCompat.RECEIVER_NOT_EXPORTED
        )
        registerTelephonyIfPermitted()
        refreshConnectivity()
    }

    fun stop() {
        if (!started) return
        started = false
        speedPollingJob?.cancel()
        speedPollingJob = null
        runCatching { connectivityManager?.unregisterNetworkCallback(networkCallback) }
        runCatching { context.unregisterReceiver(airplaneReceiver) }
        unregisterTelephony()
    }

    fun updateSpeedMonitoring(enabled: Boolean, screenOn: Boolean, intervalMs: Long) {
        speedIndicatorActive = enabled
        screenVisible = screenOn
        speedPollingJob?.cancel()
        if (!started || !enabled || !screenOn) {
            if (!enabled && current.downloadBytesPerSec >= 0L) {
                current = current.copy(downloadBytesPerSec = -1L, uploadBytesPerSec = -1L)
                onNetworkChanged(current)
            }
            return
        }
        lastRxBytes = TrafficStats.getTotalRxBytes()
        lastTxBytes = TrafficStats.getTotalTxBytes()
        lastSampleMs = System.currentTimeMillis()
        speedPollingJob = scope.launch {
            while (isActive) {
                delay(intervalMs.coerceIn(1000L, 10_000L))
                val now = System.currentTimeMillis()
                val elapsedSec = ((now - lastSampleMs) / 1000.0).coerceAtLeast(0.5)
                val rx = TrafficStats.getTotalRxBytes()
                val tx = TrafficStats.getTotalTxBytes()
                if (rx != TrafficStats.UNSUPPORTED.toLong() && lastRxBytes >= 0L) {
                    val dlRate = ((rx - lastRxBytes).coerceAtLeast(0L) / elapsedSec).toLong()
                    val ulRate = ((tx - lastTxBytes).coerceAtLeast(0L) / elapsedSec).toLong()
                    current = current.copy(downloadBytesPerSec = dlRate, uploadBytesPerSec = ulRate)
                    onNetworkChanged(current)
                }
                lastRxBytes = rx
                lastTxBytes = tx
                lastSampleMs = now
            }
        }
    }

    fun refreshTelephonyIfPermitted() {
        unregisterTelephony()
        registerTelephonyIfPermitted()
    }

    private fun refreshConnectivity() {
        val airplane = Settings.Global.getInt(context.contentResolver, Settings.Global.AIRPLANE_MODE_ON, 0) == 1
        val activeNetwork = connectivityManager?.activeNetwork
        val caps = connectivityManager?.getNetworkCapabilities(activeNetwork)

        val wifiConnected = caps?.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) == true
        val mobileActive = caps?.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR) == true
        val vpnActive = checkVpnActive()

        val wifiLevel = if (wifiConnected) {
            readWifiLevel(caps)
        } else -1

        val hasPhonePerm = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.READ_PHONE_STATE
        ) == PackageManager.PERMISSION_GRANTED

        val fallbackGen = if (!airplane && hasPhonePerm && current.generation == NetworkGeneration.NONE) {
            readLegacyNetworkGeneration()
        } else current.generation

        val fallbackCellLevel = if (!airplane && hasPhonePerm && current.cellularLevel < 0 && Build.VERSION.SDK_INT >= 28) {
            telephonyManager?.signalStrength?.level?.coerceIn(0, 4) ?: -1
        } else current.cellularLevel

        current = current.copy(
            isAirplaneMode = airplane,
            isWifiConnected = wifiConnected,
            wifiLevel = wifiLevel,
            isMobileDataActive = mobileActive,
            isVpnActive = vpnActive,
            isCellularRegistered = !airplane && (mobileActive || fallbackCellLevel >= 0),
            cellularLevel = if (airplane) -1 else fallbackCellLevel,
            generation = if (airplane) NetworkGeneration.NONE else fallbackGen
        )
        onNetworkChanged(current)
    }

    private fun checkVpnActive(): Boolean {
        val cm = connectivityManager ?: return false
        val all = cm.allNetworks
        return all.any { net ->
            cm.getNetworkCapabilities(net)?.hasTransport(NetworkCapabilities.TRANSPORT_VPN) == true
        }
    }

    @Suppress("DEPRECATION")
    private fun readWifiLevel(caps: NetworkCapabilities?): Int {
        if (Build.VERSION.SDK_INT >= 29 && caps != null) {
            val rssi = caps.signalStrength
            if (rssi != Int.MIN_VALUE && rssi < 0) {
                return if (Build.VERSION.SDK_INT >= 30 && wifiManager != null) {
                    wifiManager.calculateSignalLevel(rssi).coerceIn(0, 4)
                } else {
                    WifiManager.calculateSignalLevel(rssi, 5).coerceIn(0, 4)
                }
            }
        }
        return runCatching {
            val info = wifiManager?.connectionInfo
            if (info != null && info.rssi != -127) {
                if (Build.VERSION.SDK_INT >= 30 && wifiManager != null) {
                    wifiManager.calculateSignalLevel(info.rssi).coerceIn(0, 4)
                } else {
                    WifiManager.calculateSignalLevel(info.rssi, 5).coerceIn(0, 4)
                }
            } else -1
        }.getOrDefault(-1)
    }

    @Suppress("MissingPermission", "DEPRECATION")
    private fun readLegacyNetworkGeneration(): NetworkGeneration {
        val type = runCatching {
            telephonyManager?.dataNetworkType ?: TelephonyManager.NETWORK_TYPE_UNKNOWN
        }.getOrDefault(TelephonyManager.NETWORK_TYPE_UNKNOWN)
        return mapNetworkType(type, 0)
    }

    private fun registerTelephonyIfPermitted() {
        val hasPerm = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.READ_PHONE_STATE
        ) == PackageManager.PERMISSION_GRANTED
        if (!hasPerm || telephonyManager == null) return

        if (Build.VERSION.SDK_INT >= 31) {
            registerApi31Telephony(telephonyManager)
        }
    }

    @RequiresApi(31)
    private fun registerApi31Telephony(tm: TelephonyManager) {
        val cb = object : TelephonyCallback(),
            TelephonyCallback.SignalStrengthsListener,
            TelephonyCallback.DisplayInfoListener {
            override fun onSignalStrengthsChanged(signalStrength: SignalStrength) {
                val lvl = signalStrength.level.coerceIn(0, 4)
                current = current.copy(
                    cellularLevel = lvl,
                    isCellularRegistered = !current.isAirplaneMode
                )
                onNetworkChanged(current)
            }

            override fun onDisplayInfoChanged(displayInfo: TelephonyDisplayInfo) {
                val gen = mapNetworkType(displayInfo.networkType, displayInfo.overrideNetworkType)
                current = current.copy(generation = if (current.isAirplaneMode) NetworkGeneration.NONE else gen)
                onNetworkChanged(current)
            }
        }
        runCatching {
            tm.registerTelephonyCallback(context.mainExecutor, cb)
            telephonyCallback = cb
        }
    }

    private fun unregisterTelephony() {
        val cb = telephonyCallback ?: return
        if (Build.VERSION.SDK_INT >= 31 && cb is TelephonyCallback) {
            runCatching { telephonyManager?.unregisterTelephonyCallback(cb) }
        }
        telephonyCallback = null
    }

    private fun mapNetworkType(networkType: Int, overrideType: Int): NetworkGeneration {
        if (Build.VERSION.SDK_INT >= 30) {
            when (overrideType) {
                TelephonyDisplayInfo.OVERRIDE_NETWORK_TYPE_NR_ADVANCED -> return NetworkGeneration.G5_PLUS
                TelephonyDisplayInfo.OVERRIDE_NETWORK_TYPE_NR_NSA -> return NetworkGeneration.G5
                TelephonyDisplayInfo.OVERRIDE_NETWORK_TYPE_LTE_ADVANCED_PRO,
                TelephonyDisplayInfo.OVERRIDE_NETWORK_TYPE_LTE_CA -> return NetworkGeneration.G4
            }
        }
        return when (networkType) {
            TelephonyManager.NETWORK_TYPE_NR -> NetworkGeneration.G5
            TelephonyManager.NETWORK_TYPE_LTE -> NetworkGeneration.G4
            TelephonyManager.NETWORK_TYPE_HSPAP,
            TelephonyManager.NETWORK_TYPE_HSPA,
            TelephonyManager.NETWORK_TYPE_HSDPA,
            TelephonyManager.NETWORK_TYPE_HSUPA,
            TelephonyManager.NETWORK_TYPE_UMTS -> NetworkGeneration.G3
            TelephonyManager.NETWORK_TYPE_EDGE,
            TelephonyManager.NETWORK_TYPE_GPRS -> NetworkGeneration.G2
            else -> NetworkGeneration.NONE
        }
    }
}
