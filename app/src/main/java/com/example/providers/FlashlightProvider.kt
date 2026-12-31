package com.example.providers

import android.content.Context
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraManager
import android.os.Handler
import android.os.Looper

class FlashlightProvider(
    context: Context,
    private val onTorchChanged: (Boolean) -> Unit
) {
    private val cameraManager = context.getSystemService(CameraManager::class.java)
    private var torchCameraId: String? = null
    private var isTorchOn = false
    private var started = false

    private val torchCallback = object : CameraManager.TorchCallback() {
        override fun onTorchModeChanged(cameraId: String, enabled: Boolean) {
            if (torchCameraId == null || cameraId == torchCameraId) {
                isTorchOn = enabled
                onTorchChanged(enabled)
            }
        }

        override fun onTorchModeUnavailable(cameraId: String) {
            if (cameraId == torchCameraId) {
                isTorchOn = false
                onTorchChanged(false)
            }
        }
    }

    fun start() {
        if (started || cameraManager == null) return
        started = true
        torchCameraId = findFlashCameraId()
        runCatching {
            cameraManager.registerTorchCallback(torchCallback, Handler(Looper.getMainLooper()))
        }
    }

    fun stop() {
        if (!started) return
        started = false
        runCatching { cameraManager?.unregisterTorchCallback(torchCallback) }
    }

    fun toggle(): Boolean {
        val id = torchCameraId ?: findFlashCameraId() ?: return false
        torchCameraId = id
        return runCatching {
            cameraManager?.setTorchMode(id, !isTorchOn)
            true
        }.getOrDefault(false)
    }

    private fun findFlashCameraId(): String? {
        val cm = cameraManager ?: return null
        return runCatching {
            cm.cameraIdList.firstOrNull { id ->
                val chars = cm.getCameraCharacteristics(id)
                val hasFlash = chars.get(CameraCharacteristics.FLASH_INFO_AVAILABLE) == true
                val facing = chars.get(CameraCharacteristics.LENS_FACING)
                hasFlash && facing == CameraCharacteristics.LENS_FACING_BACK
            } ?: cm.cameraIdList.firstOrNull { id ->
                cm.getCameraCharacteristics(id).get(CameraCharacteristics.FLASH_INFO_AVAILABLE) == true
            }
        }.getOrNull()
    }
}
