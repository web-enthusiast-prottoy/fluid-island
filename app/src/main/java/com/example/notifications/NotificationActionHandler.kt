package com.example.notifications

import android.app.ActivityOptions
import android.app.PendingIntent
import android.app.RemoteInput
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.Bundle
import com.example.core.model.IslandAction
import com.example.core.model.IslandNotification

class NotificationActionHandler(private val context: Context) {

    sealed interface ActionOutcome {
        data object Success : ActionOutcome
        data class RequiresReplyText(val notification: IslandNotification, val action: IslandAction) : ActionOutcome
        data class Failed(val reason: String) : ActionOutcome
    }

    fun openNotification(notification: IslandNotification): ActionOutcome {
        val intent = notification.contentIntent
            ?: return launchPackageFallback(notification.packageName)
        return sendPendingIntent(intent)
    }

    fun executeAction(notification: IslandNotification, action: IslandAction): ActionOutcome {
        if (action.supportsInlineReply && action.remoteInputResultKey != null) {
            return ActionOutcome.RequiresReplyText(notification, action)
        }
        val intent = action.actionIntent
            ?: return ActionOutcome.Failed("Action intent unavailable")
        return sendPendingIntent(intent)
    }

    fun sendInlineReply(action: IslandAction, replyText: String): ActionOutcome {
        val intent = action.actionIntent ?: return ActionOutcome.Failed("Reply intent unavailable")
        val resultKey = action.remoteInputResultKey ?: return ActionOutcome.Failed("RemoteInput key missing")
        if (replyText.isBlank()) return ActionOutcome.Failed("Reply text is empty")

        return runCatching {
            val fillIn = Intent()
            val bundle = Bundle().apply { putCharSequence(resultKey, replyText.trim()) }
            val remoteInput = RemoteInput.Builder(resultKey).build()
            RemoteInput.addResultsToIntent(arrayOf(remoteInput), fillIn, bundle)
            sendPendingIntentWithFillIn(intent, fillIn)
        }.getOrElse { err ->
            ActionOutcome.Failed(err.message ?: "Reply failed")
        }
    }

    private fun launchPackageFallback(packageName: String): ActionOutcome {
        val launchIntent = context.packageManager.getLaunchIntentForPackage(packageName)
            ?: return ActionOutcome.Failed("App cannot be opened directly")
        launchIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        return runCatching {
            context.startActivity(launchIntent)
            ActionOutcome.Success
        }.getOrElse { ActionOutcome.Failed(it.message ?: "Failed to launch app") }
    }

    private fun sendPendingIntent(pendingIntent: PendingIntent): ActionOutcome {
        return sendPendingIntentWithFillIn(pendingIntent, null)
    }

    private fun sendPendingIntentWithFillIn(pendingIntent: PendingIntent, fillIn: Intent?): ActionOutcome {
        return try {
            if (Build.VERSION.SDK_INT >= 34) {
                val options = ActivityOptions.makeBasic()
                options.pendingIntentBackgroundActivityStartMode =
                    ActivityOptions.MODE_BACKGROUND_ACTIVITY_START_ALLOWED
                if (fillIn != null) {
                    pendingIntent.send(context, 0, fillIn, null, null, null, options.toBundle())
                } else {
                    pendingIntent.send(context, 0, null, null, null, null, options.toBundle())
                }
            } else {
                if (fillIn != null) {
                    pendingIntent.send(context, 0, fillIn)
                } else {
                    pendingIntent.send()
                }
            }
            ActionOutcome.Success
        } catch (_: PendingIntent.CanceledException) {
            ActionOutcome.Failed("Notification action expired")
        } catch (se: SecurityException) {
            ActionOutcome.Failed(se.message ?: "Permission denied")
        }
    }
}
