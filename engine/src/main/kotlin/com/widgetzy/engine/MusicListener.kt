package com.widgetzy.engine

import android.content.ComponentName
import android.media.MediaMetadata
import android.media.session.MediaController
import android.media.session.MediaSessionManager
import android.media.session.PlaybackState
import android.os.PowerManager
import android.service.notification.NotificationListenerService
import com.widgetzy.catalog.Source
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

/** Android ties "what is playing" to notification access. This service never looks at notifications. */
class MusicListener : NotificationListenerService() {
    private val sessions by lazy { getSystemService(MediaSessionManager::class.java) }
    private var watched = emptyList<MediaController>()
    private var redraw: Job? = null
    private var ticking: Job? = null

    private val callback = object : MediaController.Callback() {
        override fun onPlaybackStateChanged(state: PlaybackState?) = changed()

        override fun onMetadataChanged(metadata: MediaMetadata?) = changed()

        override fun onSessionDestroyed() = changed()
    }

    private val onSessions = MediaSessionManager.OnActiveSessionsChangedListener { watch(it.orEmpty()) }

    override fun onListenerConnected() {
        val self = ComponentName(this, MusicListener::class.java)
        try {
            sessions.addOnActiveSessionsChangedListener(onSessions, self)
            watch(sessions.getActiveSessions(self))
        } catch (_: SecurityException) {
            // Access was withdrawn while the service was starting.
            changed()
        }
        val engine = Engine.of(this)
        ticking?.cancel()
        ticking = engine.scope.launch {
            // Progress bars move twice a minute, and only while someone could see them.
            while (isActive) {
                delay(30_000)
                val playing = watched.any { it.playbackState?.state == PlaybackState.STATE_PLAYING }
                if (playing && getSystemService(PowerManager::class.java).isInteractive) engine.updater.updateAll(setOf(Source.MUSIC))
            }
        }
    }

    override fun onListenerDisconnected() = release()

    override fun onDestroy() {
        release()
        super.onDestroy()
    }

    private fun release() {
        sessions.removeOnActiveSessionsChangedListener(onSessions)
        watch(emptyList())
        ticking?.cancel()
    }

    private fun watch(controllers: List<MediaController>) {
        watched.forEach { it.unregisterCallback(callback) }
        controllers.forEach { it.registerCallback(callback) }
        watched = controllers
        changed()
    }

    /** Players send several changes for one song; the last one within a moment is enough. */
    private fun changed() {
        val engine = Engine.of(this)
        redraw?.cancel()
        redraw = engine.scope.launch {
            delay(250)
            engine.updater.updateAll(setOf(Source.MUSIC))
        }
    }
}
