package com.dexdeck.app.protocol

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
data class AppEntry(
    val label: String,
    val packageName: String
)

@Serializable
data class NotificationEntry(
    val key: String,
    val packageName: String,
    val title: String,
    val text: String,
    val postTimeMs: Long = 0L
)

@Serializable
data class TelemetryPayload(
    val batteryPercent: Int = 0,
    val isCharging: Boolean = false,
    val volumePercent: Int = 0,
    val isMuted: Boolean = false,
    val mediaTitle: String? = null,
    val mediaArtist: String? = null,
    val isPlaying: Boolean = false,
    val installedApps: List<AppEntry> = emptyList(),
    val notifications: List<NotificationEntry> = emptyList(),
    val timestampMs: Long = System.currentTimeMillis()
)

@Serializable
enum class ControlAction {
    @SerialName("MEDIA_PLAY_PAUSE") MEDIA_PLAY_PAUSE,
    @SerialName("MEDIA_NEXT") MEDIA_NEXT,
    @SerialName("MEDIA_PREV") MEDIA_PREV,
    @SerialName("VOLUME_UP") VOLUME_UP,
    @SerialName("VOLUME_DOWN") VOLUME_DOWN,
    @SerialName("VOLUME_MUTE") VOLUME_MUTE,
    @SerialName("SET_VOLUME") SET_VOLUME,
    @SerialName("GLOBAL_HOME") GLOBAL_HOME,
    @SerialName("GLOBAL_BACK") GLOBAL_BACK,
    @SerialName("GLOBAL_RECENTS") GLOBAL_RECENTS,
    @SerialName("GLOBAL_NOTIFICATIONS") GLOBAL_NOTIFICATIONS,
    @SerialName("GLOBAL_QUICK_SETTINGS") GLOBAL_QUICK_SETTINGS,
    @SerialName("LOCK_SCREEN") LOCK_SCREEN,
    @SerialName("LAUNCH_APP") LAUNCH_APP,
    @SerialName("REFRESH_STATE") REFRESH_STATE,
    /** stringValue = text to insert into focused field on host */
    @SerialName("TYPE_TEXT") TYPE_TEXT,
    /** stringValue = "x,y" normalized 0..1 screen coords */
    @SerialName("GESTURE_TAP") GESTURE_TAP,
    /** stringValue = "x1,y1,x2,y2" normalized; intValue = durationMs optional */
    @SerialName("GESTURE_SWIPE") GESTURE_SWIPE,
    /** stringValue = "x,y" normalized */
    @SerialName("GESTURE_LONG_PRESS") GESTURE_LONG_PRESS,
    /** stringValue = notification key */
    @SerialName("DISMISS_NOTIFICATION") DISMISS_NOTIFICATION,
    @SerialName("CLEAR_NOTIFICATIONS") CLEAR_NOTIFICATIONS
}

@Serializable
data class ControlCommand(
    val action: ControlAction,
    val intValue: Int? = null,
    val stringValue: String? = null,
    val token: String
)

@Serializable
sealed interface WsEnvelope {
    @Serializable
    @SerialName("telemetry")
    data class Telemetry(val payload: TelemetryPayload) : WsEnvelope

    @Serializable
    @SerialName("command")
    data class Command(val payload: ControlCommand) : WsEnvelope

    @Serializable
    @SerialName("ack")
    data class Ack(val ok: Boolean, val message: String = "") : WsEnvelope

    @Serializable
    @SerialName("error")
    data class Error(val message: String) : WsEnvelope
}
