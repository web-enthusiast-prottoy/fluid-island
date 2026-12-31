package com.example.providers

import android.content.ComponentName
import android.content.Context
import android.graphics.Bitmap
import android.media.MediaMetadata
import android.media.session.MediaController
import android.media.session.MediaSessionManager
import android.media.session.PlaybackState
import com.example.core.model.ActivityModel
import com.example.services.IslandNotificationService

class MediaProvider(
    private val context: Context,
    private val onMediaUpdated: (ActivityModel.Music?) -> Unit
) {
    private val sessionManager = context.getSystemService(MediaSessionManager::class.java)
    private var activeController: MediaController? = null
    private var started = false

    private val controllerCallback = object : MediaController.Callback() {
        override fun onMetadataChanged(metadata: MediaMetadata?) = publishActive()
        override fun onPlaybackStateChanged(state: PlaybackState?) = publishActive()
        override fun onSessionDestroyed() {
            activeController = null
            onMediaUpdated(null)
        }
    }

    private val sessionsListener = MediaSessionManager.OnActiveSessionsChangedListener { controllers ->
        attachPrimaryController(controllers)
    }

    fun start() {
        if (started || sessionManager == null) return
        val component = ComponentName(context, IslandNotificationService::class.java)
        runCatching {
            sessionManager.addOnActiveSessionsChangedListener(sessionsListener, component)
            val current = sessionManager.getActiveSessions(component)
            attachPrimaryController(current)
            started = true
        }
    }

    fun stop() {
        if (!started) return
        started = false
        runCatching { sessionManager?.removeOnActiveSessionsChangedListener(sessionsListener) }
        activeController?.unregisterCallback(controllerCallback)
        activeController = null
        onMediaUpdated(null)
    }

    fun togglePlayPause() {
        val ctrl = activeController ?: return
        val isPlaying = ctrl.playbackState?.state == PlaybackState.STATE_PLAYING
        if (isPlaying) ctrl.transportControls.pause() else ctrl.transportControls.play()
    }

    fun skipToPrevious() {
        activeController?.transportControls?.skipToPrevious()
    }

    fun skipToNext() {
        activeController?.transportControls?.skipToNext()
    }

    private fun attachPrimaryController(controllers: List<MediaController>?) {
        activeController?.unregisterCallback(controllerCallback)
        val chosen = controllers
            ?.firstOrNull { it.playbackState?.state == PlaybackState.STATE_PLAYING }
            ?: controllers?.firstOrNull()

        activeController = chosen
        if (chosen == null) {
            onMediaUpdated(null)
            return
        }
        chosen.registerCallback(controllerCallback)
        publishActive()
    }

    private fun publishActive() {
        val ctrl = activeController ?: run {
            onMediaUpdated(null)
            return
        }
        val meta = ctrl.metadata
        val pb = ctrl.playbackState
        val isPlaying = pb?.state == PlaybackState.STATE_PLAYING
        val title = meta?.getString(MediaMetadata.METADATA_KEY_TITLE)?.takeIf { it.isNotBlank() }
        if (title == null && !isPlaying) {
            onMediaUpdated(null)
            return
        }

        val artist = meta?.getString(MediaMetadata.METADATA_KEY_ARTIST)
            ?: meta?.getString(MediaMetadata.METADATA_KEY_ALBUM_ARTIST)
            ?: ""
        val art: Bitmap? = meta?.getBitmap(MediaMetadata.METADATA_KEY_ALBUM_ART)
            ?: meta?.getBitmap(MediaMetadata.METADATA_KEY_ART)
        val duration = meta?.getLong(MediaMetadata.METADATA_KEY_DURATION) ?: 0L
        val position = pb?.position ?: 0L
        val actions = pb?.actions ?: 0L

        onMediaUpdated(
            ActivityModel.Music(
                packageName = ctrl.packageName,
                trackTitle = title ?: "Playing audio",
                artist = artist,
                isPlaying = isPlaying,
                positionMs = position.coerceAtLeast(0L),
                durationMs = duration.coerceAtLeast(0L),
                albumArt = art,
                canSkipPrevious = (actions and PlaybackState.ACTION_SKIP_TO_PREVIOUS) != 0L,
                canSkipNext = (actions and PlaybackState.ACTION_SKIP_TO_NEXT) != 0L
            )
        )
    }
}
