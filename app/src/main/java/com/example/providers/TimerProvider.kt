package com.example.providers

import com.example.core.model.ActivityModel
import kotlinx.coroutines.*

class TimerProvider(
    private val onTimerUpdated: (ActivityModel.Timer?) -> Unit
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var tickJob: Job? = null
    private var activeTimer: ActivityModel.Timer? = null

    fun current(): ActivityModel.Timer? = activeTimer

    fun startTimer(title: String = "Timer", totalSeconds: Long) {
        val safeTotal = totalSeconds.coerceIn(5L, 86_400L)
        tickJob?.cancel()
        val initial = ActivityModel.Timer(
            title = title,
            remainingSeconds = safeTotal,
            totalSeconds = safeTotal,
            isRunning = true
        )
        activeTimer = initial
        onTimerUpdated(initial)
        launchTicker()
    }

    fun togglePauseResume() {
        val current = activeTimer ?: return
        if (current.isRunning) {
            tickJob?.cancel()
            val paused = current.copy(isRunning = false)
            activeTimer = paused
            onTimerUpdated(paused)
        } else if (current.remainingSeconds > 0L) {
            val resumed = current.copy(isRunning = true)
            activeTimer = resumed
            onTimerUpdated(resumed)
            launchTicker()
        }
    }

    fun stopTimer() {
        tickJob?.cancel()
        tickJob = null
        activeTimer = null
        onTimerUpdated(null)
    }

    private fun launchTicker() {
        tickJob?.cancel()
        tickJob = scope.launch {
            while (isActive) {
                delay(1000L)
                val current = activeTimer ?: break
                if (!current.isRunning) break
                val nextRemaining = (current.remainingSeconds - 1L).coerceAtLeast(0L)
                if (nextRemaining == 0L) {
                    activeTimer = null
                    onTimerUpdated(null)
                    break
                } else {
                    val updated = current.copy(remainingSeconds = nextRemaining)
                    activeTimer = updated
                    onTimerUpdated(updated)
                }
            }
        }
    }
}
