package com.dexdeck.app.service

import android.media.MediaMetadata
import android.media.session.MediaController
import android.media.session.MediaSessionManager
import android.media.session.PlaybackState
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification

data class MediaInfo(
    val title: String?,
    val artist: String?,
    val isPlaying: Boolean
)

class DexDeckNotificationListener : NotificationListenerService() {

    override fun onListenerConnected() {
        super.onListenerConnected()
        instance = this
        refreshMedia()
    }

    override fun onListenerDisconnected() {
        if (instance === this) instance = null
        super.onListenerDisconnected()
    }

    override fun onNotificationPosted(sbn: StatusBarNotification?) {
        refreshMedia()
    }

    override fun onNotificationRemoved(sbn: StatusBarNotification?) {
        refreshMedia()
    }

    private fun refreshMedia() {
        try {
            val msm = getSystemService(MEDIA_SESSION_SERVICE) as? MediaSessionManager ?: return
            val controllers = msm.getActiveSessions(android.content.ComponentName(this, DexDeckNotificationListener::class.java))
            val active = controllers.firstOrNull { c ->
                val state = c.playbackState?.state
                state == PlaybackState.STATE_PLAYING || state == PlaybackState.STATE_PAUSED ||
                        state == PlaybackState.STATE_BUFFERING
            } ?: controllers.firstOrNull()

            currentMedia = if (active != null) {
                val meta = active.metadata
                MediaInfo(
                    title = meta?.getString(MediaMetadata.METADATA_KEY_TITLE)
                        ?: meta?.getString(MediaMetadata.METADATA_KEY_DISPLAY_TITLE),
                    artist = meta?.getString(MediaMetadata.METADATA_KEY_ARTIST)
                        ?: meta?.getString(MediaMetadata.METADATA_KEY_ALBUM_ARTIST),
                    isPlaying = active.playbackState?.state == PlaybackState.STATE_PLAYING
                )
            } else {
                null
            }
        } catch (_: Exception) {
            currentMedia = null
        }
    }

    companion object {
        @Volatile
        var instance: DexDeckNotificationListener? = null
            private set

        @Volatile
        var currentMedia: MediaInfo? = null
            private set

        fun isEnabled(): Boolean = instance != null
    }
}
