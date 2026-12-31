package com.example.notifications

import com.example.core.model.IslandNotification

class NotificationQueue(
    private var maxCapacity: Int = 30,
    private val staleThresholdMs: Long = 30 * 60 * 1000L
) {
    private val items = mutableListOf<IslandNotification>()
    private val historyBrowse = mutableListOf<IslandNotification>()

    @Synchronized
    fun setMaxCapacity(limit: Int) {
        maxCapacity = limit.coerceIn(5, 50)
        trimToCapacity()
    }

    @Synchronized
    fun enqueue(notification: IslandNotification, nowMs: Long = System.currentTimeMillis()) {
        pruneExpired(nowMs)
        val existingIdx = items.indexOfFirst { it.key == notification.key }
        if (existingIdx >= 0) {
            items[existingIdx] = notification
        } else {
            items.add(notification)
        }
        items.sortWith(compareByDescending<IslandNotification> { it.priority }.thenByDescending { it.postedAt })
        trimToCapacity()
    }

    @Synchronized
    fun recordDisplayed(notification: IslandNotification) {
        historyBrowse.removeAll { it.key == notification.key }
        historyBrowse.add(0, notification)
        if (historyBrowse.size > maxCapacity) {
            historyBrowse.removeAt(historyBrowse.lastIndex)
        }
    }

    @Synchronized
    fun pollNext(nowMs: Long = System.currentTimeMillis()): IslandNotification? {
        pruneExpired(nowMs)
        return if (items.isNotEmpty()) items.removeAt(0) else null
    }

    @Synchronized
    fun previousFrom(current: IslandNotification): IslandNotification? {
        val currentIndex = historyBrowse.indexOfFirst { it.key == current.key }
        return if (currentIndex >= 0 && currentIndex + 1 < historyBrowse.size) {
            historyBrowse[currentIndex + 1]
        } else historyBrowse.lastOrNull()?.takeIf { it.key != current.key }
    }

    @Synchronized
    fun removeByKey(key: String): Boolean {
        historyBrowse.removeAll { it.key == key }
        return items.removeAll { it.key == key }
    }

    @Synchronized
    fun snapshot(): List<IslandNotification> = items.toList()

    @Synchronized
    fun size(): Int = items.size

    @Synchronized
    fun clear() {
        items.clear()
        historyBrowse.clear()
    }

    private fun pruneExpired(nowMs: Long) {
        items.removeAll { (nowMs - it.postedAt) > staleThresholdMs }
    }

    private fun trimToCapacity() {
        while (items.size > maxCapacity) {
            items.removeAt(items.lastIndex)
        }
    }
}
