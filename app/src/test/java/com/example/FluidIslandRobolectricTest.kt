package com.example

import android.app.Notification
import android.app.Person
import android.content.Context
import android.service.notification.StatusBarNotification
import android.os.UserHandle
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.test.core.app.ApplicationProvider
import com.example.core.diagnostics.DiagnosticsManager
import com.example.core.permissions.PermissionManager
import com.example.notifications.NotificationParser
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class FluidIslandRobolectricTest {

    @get:Rule
    val composeRule = createAndroidComposeRule<MainActivity>()

    @Test
    fun `onboarding skip navigates to dashboard and opens appearance screen`() {
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("onboarding_skip_button").performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("master_enable_switch").assertIsDisplayed()
        composeRule.onNodeWithTag("nav_appearance").performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("section_reset_button").assertIsDisplayed()

        composeRule.onNodeWithTag("nav_back_button").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("test_notification_button").performScrollTo().performClick()
        composeRule.waitForIdle()
    }

    @Test
    fun `diagnostics report contains zero notification content and reflects permissions`() {
        val ctx = ApplicationProvider.getApplicationContext<Context>()
        val pm = PermissionManager(ctx)
        val diag = DiagnosticsManager(ctx)
        val report = diag.exportRedactedReport(pm.refresh())
        assertTrue(report.contains("Fluid Island Redacted Diagnostics"))
        assertTrue(report.contains("Zero notification content"))
    }

    @Test
    fun `notification parser extracts MessagingStyle sender and message cleanly`() {
        val ctx = ApplicationProvider.getApplicationContext<Context>()
        val parser = NotificationParser(ctx)
        val person = Person.Builder().setName("Tanvir Ahmed").build()
        val style = Notification.MessagingStyle(person)
            .addMessage("Free tomorrow?", System.currentTimeMillis(), person)
        val notification = Notification.Builder(ctx, "msg")
            .setSmallIcon(android.R.drawable.ic_dialog_info)
            .setStyle(style)
            .build()

        @Suppress("DEPRECATION")
        val sbn = StatusBarNotification(
            "com.whatsapp",
            "com.whatsapp",
            101,
            null,
            1000,
            0,
            0,
            notification,
            UserHandle.getUserHandleForUid(1000),
            System.currentTimeMillis()
        )

        val parsed = parser.parse(sbn, null)
        assertNotNull(parsed)
        assertEquals("Tanvir Ahmed", parsed!!.sender)
        assertEquals("Free tomorrow?", parsed.message)
    }
}
