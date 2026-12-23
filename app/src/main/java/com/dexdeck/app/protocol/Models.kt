package com.dexdeck.app.protocol

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
data class AppEntry(
    val label: String,
    val packageName: String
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
    @SerialName("REFRESH_STATE") REFRESH_STATE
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
