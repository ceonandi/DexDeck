package com.dexdeck.app.service

import android.app.Notification
import android.media.MediaMetadata
import android.media.session.MediaSessionManager
import android.media.session.PlaybackState
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import com.dexdeck.app.protocol.NotificationEntry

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
        refreshNotifications()
    }

    override fun onListenerDisconnected() {
        if (instance === this) instance = null
        super.onListenerDisconnected()
    }

    override fun onNotificationPosted(sbn: StatusBarNotification?) {
        refreshMedia()
        refreshNotifications()
    }

    override fun onNotificationRemoved(sbn: StatusBarNotification?) {
        refreshMedia()
        refreshNotifications()
    }

    private fun refreshMedia() {
        try {
            val msm = getSystemService(MEDIA_SESSION_SERVICE) as? MediaSessionManager ?: return
            val controllers = msm.getActiveSessions(
                android.content.ComponentName(this, DexDeckNotificationListener::class.java)
            )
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
            } else null
        } catch (_: Exception) {
            currentMedia = null
        }
    }

    private fun refreshNotifications() {
        try {
            val list = activeNotifications
                ?.filter { !it.isOngoing && it.packageName != packageName }
                ?.mapNotNull { sbn ->
                    val n = sbn.notification ?: return@mapNotNull null
                    val extras = n.extras
                    val title = extras?.getCharSequence(Notification.EXTRA_TITLE)?.toString()
                        ?: sbn.packageName
                    val text = extras?.getCharSequence(Notification.EXTRA_TEXT)?.toString()
                        ?: extras?.getCharSequence(Notification.EXTRA_BIG_TEXT)?.toString()
                        ?: ""
                    NotificationEntry(
                        key = sbn.key,
                        packageName = sbn.packageName,
                        title = title.take(120),
                        text = text.take(200),
                        postTimeMs = sbn.postTime
                    )
                }
                ?.sortedByDescending { it.postTimeMs }
                ?.take(30)
                ?: emptyList()
            currentNotifications = list
        } catch (_: Exception) {
            currentNotifications = emptyList()
        }
    }

    fun dismissByKey(key: String): Boolean {
        return try {
            cancelNotification(key)
            true
        } catch (_: Exception) {
            false
        }
    }

    fun dismissAll(): Boolean {
        return try {
            cancelAllNotifications()
            true
        } catch (_: Exception) {
            false
        }
    }

    companion object {
        @Volatile
        var instance: DexDeckNotificationListener? = null
            private set

        @Volatile
        var currentMedia: MediaInfo? = null
            private set

        @Volatile
        var currentNotifications: List<NotificationEntry> = emptyList()
            private set

        fun isEnabled(): Boolean = instance != null
    }
}
