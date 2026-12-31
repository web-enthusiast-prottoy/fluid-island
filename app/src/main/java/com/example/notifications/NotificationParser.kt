package com.example.notifications

import android.app.Notification
import android.app.PendingIntent
import android.content.Context
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.drawable.BitmapDrawable
import android.graphics.drawable.Drawable
import android.graphics.drawable.Icon
import android.os.Build
import android.service.notification.NotificationListenerService.Ranking
import android.service.notification.NotificationListenerService.RankingMap
import android.service.notification.StatusBarNotification
import androidx.core.app.NotificationCompat
import androidx.core.app.Person
import com.example.core.model.ActivityModel
import com.example.core.model.IslandAction
import com.example.core.model.IslandNotification
import java.text.BreakIterator
import java.util.concurrent.ConcurrentHashMap

class NotificationParser(private val context: Context) {

    private val appNameCache = ConcurrentHashMap<String, String>()
    private val appIconCache = object : LinkedHashMap<String, Bitmap>(32, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, Bitmap>?): Boolean = size > 48
    }

    fun parse(sbn: StatusBarNotification, rankingMap: RankingMap?): IslandNotification? {
        val notification = sbn.notification ?: return null
        val packageName = sbn.packageName ?: return null
        if (packageName == context.packageName) return null

        val extras = notification.extras
        val appName = resolveAppName(packageName)
        val appIcon = resolveAppIcon(packageName, notification)
        val largeIcon = extractLargeIcon(notification)

        val messagingStyle = NotificationCompat.MessagingStyle.extractMessagingStyleFromNotification(notification)
        var sender: String? = null
        var message: String? = null
        val title = extras?.getCharSequence(Notification.EXTRA_TITLE)?.toString()?.trim()?.takeIf { it.isNotEmpty() }

        if (messagingStyle != null) {
            val latestMsg = messagingStyle.messages.lastOrNull()
            val msgText = latestMsg?.text?.toString()?.trim()
            val msgSender = latestMsg?.person?.name?.toString()?.trim()
            val convTitle = messagingStyle.conversationTitle?.toString()?.trim()
            sender = when {
                !convTitle.isNullOrBlank() && !msgSender.isNullOrBlank() && convTitle != msgSender ->
                    "$msgSender ($convTitle)"
                !msgSender.isNullOrBlank() -> msgSender
                !convTitle.isNullOrBlank() -> convTitle
                else -> title
            }
            message = msgText
        }

        if (message.isNullOrBlank()) {
            val bigText = extras?.getCharSequence(Notification.EXTRA_BIG_TEXT)?.toString()?.trim()
            val plainText = extras?.getCharSequence(Notification.EXTRA_TEXT)?.toString()?.trim()
            val subText = extras?.getCharSequence(Notification.EXTRA_SUB_TEXT)?.toString()?.trim()
            message = bigText?.takeIf { it.isNotEmpty() }
                ?: plainText?.takeIf { it.isNotEmpty() }
                ?: subText?.takeIf { it.isNotEmpty() }
        }

        if (sender.isNullOrBlank()) {
            val personList = extractPersons(extras)
            sender = personList.firstOrNull()?.name?.toString()?.trim()?.takeIf { it.isNotEmpty() } ?: title
        }

        val isGroupSummary = (notification.flags and Notification.FLAG_GROUP_SUMMARY) != 0
        val isOngoing = (notification.flags and Notification.FLAG_ONGOING_EVENT) != 0

        val ranking = Ranking()
        val hasRanking = rankingMap?.getRanking(sbn.key, ranking) == true
        val importance = if (hasRanking) ranking.importance else 3
        val isSilent = importance <= android.app.NotificationManager.IMPORTANCE_LOW ||
            (notification.flags and Notification.FLAG_ONLY_ALERT_ONCE) != 0 && importance <= 2

        val isSensitive = detectSensitivity(notification, ranking, hasRanking, packageName, message)

        val actions = extractActions(notification)
        val conversationId = if (Build.VERSION.SDK_INT >= 29) {
            notification.shortcutId
        } else null

        val channelId = if (Build.VERSION.SDK_INT >= 26) notification.channelId else null
        val fingerprint = computeFingerprint(packageName, sender, message, sbn.key)

        return IslandNotification(
            key = sbn.key,
            packageName = packageName,
            appName = appName,
            sender = sender,
            title = title,
            message = message,
            postedAt = sbn.postTime,
            conversationId = conversationId,
            channelId = channelId,
            groupKey = sbn.groupKey,
            priority = importance,
            category = notification.category,
            isSensitive = isSensitive,
            isOngoing = isOngoing,
            isGroupSummary = isGroupSummary,
            isSilent = isSilent,
            appIconBitmap = appIcon,
            largeIconBitmap = largeIcon,
            accentColor = notification.color.takeIf { it != Notification.COLOR_DEFAULT && it != 0 },
            contentIntent = notification.contentIntent,
            actions = actions,
            fingerprint = fingerprint
        )
    }

    fun extractLiveActivity(sbn: StatusBarNotification, parsed: IslandNotification): ActivityModel? {
        val notification = sbn.notification ?: return null
        val category = notification.category
        val pkg = sbn.packageName

        if (category == Notification.CATEGORY_CALL && parsed.isOngoing) {
            val isIncoming = notification.fullScreenIntent != null ||
                parsed.actions.any { it.title.contains("answer", ignoreCase = true) || it.title.contains("accept", ignoreCase = true) }
            val elapsed = ((System.currentTimeMillis() - parsed.postedAt) / 1000L).coerceAtLeast(0L)
            return ActivityModel.Call(
                id = "call_${sbn.key}",
                callerName = parsed.sender ?: parsed.appName,
                isIncoming = isIncoming,
                elapsedSeconds = elapsed,
                notificationKey = sbn.key,
                actions = parsed.actions,
                contentIntent = parsed.contentIntent
            )
        }

        if (category == Notification.CATEGORY_NAVIGATION || pkg.contains("maps", ignoreCase = true) && parsed.isOngoing) {
            return ActivityModel.Navigation(
                id = "nav_${sbn.key}",
                directionText = parsed.sender ?: parsed.appName,
                distanceText = parsed.message ?: "",
                packageName = pkg,
                contentIntent = parsed.contentIntent
            )
        }

        val extras = notification.extras
        val maxProgress = extras?.getInt(Notification.EXTRA_PROGRESS_MAX, 0) ?: 0
        val progress = extras?.getInt(Notification.EXTRA_PROGRESS, 0) ?: 0
        val indeterminate = extras?.getBoolean(Notification.EXTRA_PROGRESS_INDETERMINATE, false) ?: false
        if (parsed.isOngoing && (maxProgress > 0 || indeterminate || category == Notification.CATEGORY_PROGRESS)) {
            val percent = if (maxProgress > 0) ((progress * 100f) / maxProgress).toInt().coerceIn(0, 100) else null
            val kind = when {
                pkg.contains("foodpanda", true) || pkg.contains("ubereats", true) -> ActivityModel.Progress.Kind.DELIVERY
                pkg.contains("uber", true) || pkg.contains("pathao", true) -> ActivityModel.Progress.Kind.RIDE
                pkg.contains("screenrecord", true) -> ActivityModel.Progress.Kind.SCREEN_RECORDING
                else -> ActivityModel.Progress.Kind.DOWNLOAD
            }
            return ActivityModel.Progress(
                id = "prog_${sbn.key}",
                kind = kind,
                title = parsed.sender ?: parsed.appName,
                subtitle = parsed.message,
                progressPercent = percent,
                packageName = pkg,
                contentIntent = parsed.contentIntent,
                actions = parsed.actions
            )
        }

        return null
    }

    private fun resolveAppName(packageName: String): String {
        appNameCache[packageName]?.let { return it }
        val resolved = runCatching {
            val pm = context.packageManager
            val appInfo = pm.getApplicationInfo(packageName, 0)
            pm.getApplicationLabel(appInfo).toString()
        }.getOrElse { packageName.substringAfterLast('.') }
        appNameCache[packageName] = resolved
        return resolved
    }

    private fun resolveAppIcon(packageName: String, notification: Notification): Bitmap? {
        synchronized(appIconCache) {
            appIconCache[packageName]?.let { return it }
        }
        val bitmap = runCatching {
            val drawable = context.packageManager.getApplicationIcon(packageName)
            drawableToBitmap(drawable, 96)
        }.getOrNull() ?: iconToBitmap(notification.smallIcon, 96)

        if (bitmap != null) {
            synchronized(appIconCache) {
                appIconCache[packageName] = bitmap
            }
        }
        return bitmap
    }

    private fun extractLargeIcon(notification: Notification): Bitmap? {
        val large: Icon? = notification.getLargeIcon()
        return iconToBitmap(large, 128)
    }

    private fun iconToBitmap(icon: Icon?, sizePx: Int): Bitmap? {
        icon ?: return null
        return runCatching {
            val drawable = icon.loadDrawable(context) ?: return null
            drawableToBitmap(drawable, sizePx)
        }.getOrNull()
    }

    private fun drawableToBitmap(drawable: Drawable, targetSize: Int): Bitmap {
        if (drawable is BitmapDrawable && drawable.bitmap != null) {
            val bmp = drawable.bitmap
            if (bmp.width <= targetSize * 2 && bmp.height <= targetSize * 2) return bmp
        }
        val bitmap = Bitmap.createBitmap(targetSize, targetSize, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        drawable.setBounds(0, 0, targetSize, targetSize)
        drawable.draw(canvas)
        return bitmap
    }

    @Suppress("DEPRECATION")
    private fun extractPersons(extras: android.os.Bundle?): List<Person> {
        extras ?: return emptyList()
        return runCatching {
            if (Build.VERSION.SDK_INT >= 28) {
                val list = extras.getParcelableArrayList<android.app.Person>(Notification.EXTRA_PEOPLE_LIST)
                list?.map { Person.fromAndroidPerson(it) } ?: emptyList()
            } else emptyList()
        }.getOrElse { emptyList() }
    }

    private fun extractActions(notification: Notification): List<IslandAction> {
        val rawActions = notification.actions ?: return emptyList()
        return rawActions.mapIndexedNotNull { index, action ->
            val title = action.title?.toString()?.trim()?.takeIf { it.isNotEmpty() } ?: return@mapIndexedNotNull null
            val remoteInput = action.remoteInputs?.firstOrNull()
            val destructive = title.contains("delete", true) ||
                title.contains("block", true) ||
                title.contains("decline", true)
            IslandAction(
                id = "act_${index}_${title.hashCode()}",
                title = title,
                actionIntent = action.actionIntent,
                supportsInlineReply = remoteInput != null,
                remoteInputResultKey = remoteInput?.resultKey,
                isDestructive = destructive
            )
        }
    }

    private fun detectSensitivity(
        notification: Notification,
        ranking: Ranking,
        hasRanking: Boolean,
        packageName: String,
        message: String?
    ): Boolean {
        if (notification.visibility == Notification.VISIBILITY_SECRET) return true
        if (Build.VERSION.SDK_INT >= 35 && hasRanking) {
            val isSensitiveOtp = runCatching {
                val method = ranking.javaClass.getMethod("isSensitiveContent")
                method.invoke(ranking) as? Boolean ?: false
            }.getOrDefault(false)
            if (isSensitiveOtp) return true
        }
        if (isLikelyBankingPackage(packageName)) return true
        if (!message.isNullOrBlank() && otpRegex.containsMatchIn(message)) return true
        return false
    }

    companion object {
        private val otpRegex = Regex("""(?i)\b(otp|verification code|security code|passcode|pin)\b.*\b\d{4,8}\b|\b\d{4,8}\b.*\b(otp|verification|code)\b""")

        private val bankingKeywords = listOf(
            "bank", "bkash", "nagad", "rocket", "upay", "paypal", "wallet", "pay", "chase", "revolut", "wise"
        )

        fun isLikelyBankingPackage(packageName: String): Boolean {
            val lower = packageName.lowercase()
            return bankingKeywords.any { lower.contains(it) } &&
                !lower.contains("whatsapp") &&
                !lower.contains("messenger")
        }

        fun truncateGraphemes(text: String, maxChars: Int): String {
            if (maxChars <= 0) return ""
            val iterator = BreakIterator.getCharacterInstance()
            iterator.setText(text)
            var count = 0
            var end = 0
            var next = iterator.next()
            while (next != BreakIterator.DONE) {
                if (count >= maxChars) {
                    return text.substring(0, end).trimEnd() + "…"
                }
                end = next
                count++
                next = iterator.next()
            }
            return text
        }

        fun computeFingerprint(
            packageName: String,
            sender: String?,
            message: String?,
            key: String
        ): String = "$packageName|${sender.orEmpty()}|${message.orEmpty()}|$key"
    }
}
