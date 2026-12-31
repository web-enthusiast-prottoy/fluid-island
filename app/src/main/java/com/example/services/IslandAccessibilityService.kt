package com.example.services

import android.accessibilityservice.AccessibilityService
import android.view.WindowManager
import android.view.accessibility.AccessibilityEvent
import com.example.FluidIslandApplication

/**
 * Optional TYPE_ACCESSIBILITY_OVERLAY backend used strictly for overlay placement
 * when explicitly enabled by the user. Never scrapes or retrieves window content.
 */
class IslandAccessibilityService : AccessibilityService() {

    private val appContainer
        get() = (application as FluidIslandApplication).container

    override fun onServiceConnected() {
        super.onServiceConnected()
        val wm = getSystemService(WindowManager::class.java)
        appContainer.overlayWindowController.registerAccessibilityWindowManager(wm)
        appContainer.permissionManager.refresh()
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        // Intentionally no screen scraping. Only used to keep optional overlay backend attached.
    }

    override fun onInterrupt() = Unit

    override fun onDestroy() {
        super.onDestroy()
        appContainer.overlayWindowController.registerAccessibilityWindowManager(null)
        appContainer.permissionManager.refresh()
    }
}
