package com.dexdeck.app.host

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.media.AudioManager
import android.os.BatteryManager
import android.os.Build
import com.dexdeck.app.protocol.AppEntry
import com.dexdeck.app.protocol.TelemetryPayload
import com.dexdeck.app.service.DexDeckNotificationListener
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

class TelemetryCollector(private val context: Context) {

    private val audioManager = context.getSystemService(Context.AUDIO_SERVICE) as AudioManager
    private val _telemetry = MutableStateFlow(buildPayload(includeApps = false))
    val telemetry: StateFlow<TelemetryPayload> = _telemetry.asStateFlow()

    private val batteryReceiver = object : BroadcastReceiver() {
        override fun onReceive(c: Context?, intent: Intent?) {
            refresh(includeApps = false)
        }
    }

    fun start() {
        val filter = IntentFilter().apply {
            addAction(Intent.ACTION_BATTERY_CHANGED)
            addAction(Intent.ACTION_POWER_CONNECTED)
            addAction(Intent.ACTION_POWER_DISCONNECTED)
            addAction("android.media.VOLUME_CHANGED_ACTION")
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            context.registerReceiver(batteryReceiver, filter, Context.RECEIVER_NOT_EXPORTED)
        } else {
            @Suppress("UnspecifiedRegisterReceiverFlag")
            context.registerReceiver(batteryReceiver, filter)
        }
        refresh(includeApps = true)
    }

    fun stop() {
        try {
            context.unregisterReceiver(batteryReceiver)
        } catch (_: Exception) {
        }
    }

    fun refresh(includeApps: Boolean = false) {
        _telemetry.value = buildPayload(includeApps)
    }

    private fun buildPayload(includeApps: Boolean): TelemetryPayload {
        val batteryStatus = context.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
        val level = batteryStatus?.getIntExtra(BatteryManager.EXTRA_LEVEL, -1) ?: -1
        val scale = batteryStatus?.getIntExtra(BatteryManager.EXTRA_SCALE, -1) ?: -1
        val percent = if (level >= 0 && scale > 0) (level * 100) / scale else 0
        val status = batteryStatus?.getIntExtra(BatteryManager.EXTRA_STATUS, -1) ?: -1
        val isCharging = status == BatteryManager.BATTERY_STATUS_CHARGING ||
            status == BatteryManager.BATTERY_STATUS_FULL

        val maxVol = audioManager.getStreamMaxVolume(AudioManager.STREAM_MUSIC).coerceAtLeast(1)
        val curVol = audioManager.getStreamVolume(AudioManager.STREAM_MUSIC)
        val volPercent = ((curVol * 100f) / maxVol).toInt().coerceIn(0, 100)
        val isMuted = audioManager.isStreamMute(AudioManager.STREAM_MUSIC)

        val media = DexDeckNotificationListener.currentMedia
        val notifs = DexDeckNotificationListener.currentNotifications

        val apps = if (includeApps) queryLaunchableApps() else _telemetry.value.installedApps

        return TelemetryPayload(
            batteryPercent = percent,
            isCharging = isCharging,
            volumePercent = volPercent,
            isMuted = isMuted,
            mediaTitle = media?.title,
            mediaArtist = media?.artist,
            isPlaying = media?.isPlaying ?: false,
            installedApps = apps,
            notifications = notifs,
            timestampMs = System.currentTimeMillis()
        )
    }

    private fun queryLaunchableApps(): List<AppEntry> {
        return try {
            val pm = context.packageManager
            val intent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
            val resolveList = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                pm.queryIntentActivities(intent, android.content.pm.PackageManager.ResolveInfoFlags.of(0))
            } else {
                @Suppress("DEPRECATION")
                pm.queryIntentActivities(intent, 0)
            }
            resolveList
                .mapNotNull { ri ->
                    val label = ri.loadLabel(pm)?.toString() ?: return@mapNotNull null
                    val pkg = ri.activityInfo?.packageName ?: return@mapNotNull null
                    AppEntry(label = label, packageName = pkg)
                }
                .distinctBy { it.packageName }
                .sortedBy { it.label.lowercase() }
                .take(80)
        } catch (_: Exception) {
            emptyList()
        }
    }
}
