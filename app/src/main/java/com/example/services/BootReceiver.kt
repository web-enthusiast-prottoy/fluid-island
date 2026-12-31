package com.example.services

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.example.FluidIslandApplication

class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent?) {
        val action = intent?.action ?: return
        if (action == Intent.ACTION_BOOT_COMPLETED || action == Intent.ACTION_MY_PACKAGE_REPLACED) {
            val app = context.applicationContext as? FluidIslandApplication ?: return
            val settings = app.container.settingsRepository.settings.value
            val health = app.container.permissionManager.refresh()
            if (settings.enabled && health.coreOverlayReady) {
                IslandOverlayService.start(context)
            }
        }
    }
}
