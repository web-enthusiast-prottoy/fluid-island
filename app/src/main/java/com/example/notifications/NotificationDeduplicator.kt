package com.example.notifications

import com.example.core.model.IslandNotification
import com.example.core.model.RepeatedUpdateBehavior

enum class DeduplicationOutcome {
    NEW_ITEM,
    UPDATE_IN_PLACE,
    MERGED_WITH_EXISTING,
    DUPLICATE_IGNORE
}

data class DeduplicationResult(
    val outcome: DeduplicationOutcome,
    val notification: IslandNotification
)

class NotificationDeduplicator(
    private val duplicateWindowMs: Long = 2_500L
) {
    private val recentFingerprints = LinkedHashMap<String, Long>(64, 0.75f, true)

    fun process(
        incoming: IslandNotification,
        currentActive: IslandNotification?,
        queuedItems: List<IslandNotification>,
        repeatedBehavior: RepeatedUpdateBehavior,
        nowMs: Long = System.currentTimeMillis()
    ): DeduplicationResult {
        pruneOld(nowMs)

        // Exact content fingerprint within short burst window
        val lastSeen = recentFingerprints[incoming.fingerprint]
        if (lastSeen != null && (nowMs - lastSeen) < duplicateWindowMs && incoming.key == currentActive?.key) {
            return DeduplicationResult(DeduplicationOutcome.DUPLICATE_IGNORE, incoming)
        }
        recentFingerprints[incoming.fingerprint] = nowMs

        // Same notification key updated in place
        if (currentActive != null && currentActive.key == incoming.key) {
            return DeduplicationResult(DeduplicationOutcome.UPDATE_IN_PLACE, incoming)
        }

        // Same sender / conversation repeated message merge
        if (repeatedBehavior == RepeatedUpdateBehavior.MERGE && currentActive != null) {
            val sameApp = currentActive.packageName == incoming.packageName
            val sameSender = !incoming.sender.isNullOrBlank() &&
                incoming.sender == currentActive.sender
            val sameConversation = !incoming.conversationId.isNullOrBlank() &&
                incoming.conversationId == currentActive.conversationId

            if (sameApp && (sameConversation || sameSender)) {
                val combinedMsg = listOfNotNull(
                    currentActive.message?.takeIf { it.isNotBlank() },
                    incoming.message?.takeIf { it.isNotBlank() && it != currentActive.message }
                ).joinToString(" • ")

                val merged = incoming.copy(
                    message = combinedMsg.ifBlank { incoming.message }
                )
                return DeduplicationResult(DeduplicationOutcome.MERGED_WITH_EXISTING, merged)
            }
        }

        if (queuedItems.any { it.key == incoming.key }) {
            return DeduplicationResult(DeduplicationOutcome.UPDATE_IN_PLACE, incoming)
        }

        return DeduplicationResult(DeduplicationOutcome.NEW_ITEM, incoming)
    }

    fun clear() {
        recentFingerprints.clear()
    }

    private fun pruneOld(nowMs: Long) {
        val iterator = recentFingerprints.entries.iterator()
        while (iterator.hasNext()) {
            val entry = iterator.next()
            if (nowMs - entry.value > 60_000L || recentFingerprints.size > 128) {
                iterator.remove()
            }
        }
    }
}
