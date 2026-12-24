package com.dexdeck.app.host

import android.content.Context
import android.content.Intent
import android.media.AudioManager
import android.media.session.MediaController
import android.media.session.MediaSessionManager
import android.os.Build
import android.view.KeyEvent
import com.dexdeck.app.protocol.ControlAction
import com.dexdeck.app.protocol.ControlCommand
import com.dexdeck.app.service.DexDeckAccessibilityService
import com.dexdeck.app.service.DexDeckNotificationListener

class CommandExecutor(private val context: Context) {

    private val audioManager = context.getSystemService(Context.AUDIO_SERVICE) as AudioManager

    fun execute(cmd: ControlCommand): Boolean {
        return try {
            when (cmd.action) {
                ControlAction.MEDIA_PLAY_PAUSE -> dispatchMediaKey(KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE)
                ControlAction.MEDIA_NEXT -> dispatchMediaKey(KeyEvent.KEYCODE_MEDIA_NEXT)
                ControlAction.MEDIA_PREV -> dispatchMediaKey(KeyEvent.KEYCODE_MEDIA_PREVIOUS)
                ControlAction.VOLUME_UP -> {
                    audioManager.adjustStreamVolume(
                        AudioManager.STREAM_MUSIC,
                        AudioManager.ADJUST_RAISE,
                        AudioManager.FLAG_SHOW_UI
                    )
                    true
                }
                ControlAction.VOLUME_DOWN -> {
                    audioManager.adjustStreamVolume(
                        AudioManager.STREAM_MUSIC,
                        AudioManager.ADJUST_LOWER,
                        AudioManager.FLAG_SHOW_UI
                    )
                    true
                }
                ControlAction.VOLUME_MUTE -> {
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                        audioManager.adjustStreamVolume(
                            AudioManager.STREAM_MUSIC,
                            AudioManager.ADJUST_TOGGLE_MUTE,
                            0
                        )
                    } else {
                        @Suppress("DEPRECATION")
                        audioManager.setStreamMute(
                            AudioManager.STREAM_MUSIC,
                            !audioManager.isStreamMute(AudioManager.STREAM_MUSIC)
                        )
                    }
                    true
                }
                ControlAction.SET_VOLUME -> {
                    val percent = (cmd.intValue ?: 50).coerceIn(0, 100)
                    val max = audioManager.getStreamMaxVolume(AudioManager.STREAM_MUSIC)
                    val target = ((percent / 100f) * max).toInt().coerceIn(0, max)
                    audioManager.setStreamVolume(AudioManager.STREAM_MUSIC, target, 0)
                    true
                }
                ControlAction.GLOBAL_HOME -> performGlobal(android.accessibilityservice.AccessibilityService.GLOBAL_ACTION_HOME)
                ControlAction.GLOBAL_BACK -> performGlobal(android.accessibilityservice.AccessibilityService.GLOBAL_ACTION_BACK)
                ControlAction.GLOBAL_RECENTS -> performGlobal(android.accessibilityservice.AccessibilityService.GLOBAL_ACTION_RECENTS)
                ControlAction.GLOBAL_NOTIFICATIONS -> performGlobal(android.accessibilityservice.AccessibilityService.GLOBAL_ACTION_NOTIFICATIONS)
                ControlAction.GLOBAL_QUICK_SETTINGS -> performGlobal(android.accessibilityservice.AccessibilityService.GLOBAL_ACTION_QUICK_SETTINGS)
                ControlAction.LOCK_SCREEN -> {
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                        performGlobal(android.accessibilityservice.AccessibilityService.GLOBAL_ACTION_LOCK_SCREEN)
                    } else false
                }
                ControlAction.LAUNCH_APP -> {
                    val pkg = cmd.stringValue ?: return false
                    val intent = context.packageManager.getLaunchIntentForPackage(pkg) ?: return false
                    intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    context.startActivity(intent)
                    true
                }
                ControlAction.REFRESH_STATE -> true
                ControlAction.TYPE_TEXT -> {
                    val text = cmd.stringValue ?: return false
                    DexDeckAccessibilityService.instance?.typeText(text) ?: false
                }
                ControlAction.GESTURE_TAP -> {
                    val parts = parseNorms(cmd.stringValue, 2) ?: return false
                    DexDeckAccessibilityService.instance?.gestureTap(parts[0], parts[1]) ?: false
                }
                ControlAction.GESTURE_LONG_PRESS -> {
                    val parts = parseNorms(cmd.stringValue, 2) ?: return false
                    DexDeckAccessibilityService.instance?.gestureLongPress(parts[0], parts[1]) ?: false
                }
                ControlAction.GESTURE_SWIPE -> {
                    val parts = parseNorms(cmd.stringValue, 4) ?: return false
                    val duration = cmd.intValue ?: 280
                    DexDeckAccessibilityService.instance?.gestureSwipe(
                        parts[0], parts[1], parts[2], parts[3], duration
                    ) ?: false
                }
                ControlAction.DISMISS_NOTIFICATION -> {
                    val key = cmd.stringValue ?: return false
                    DexDeckNotificationListener.instance?.dismissByKey(key) ?: false
                }
                ControlAction.CLEAR_NOTIFICATIONS -> {
                    DexDeckNotificationListener.instance?.dismissAll() ?: false
                }
            }
        } catch (_: Exception) {
            false
        }
    }

    private fun parseNorms(raw: String?, count: Int): List<Float>? {
        if (raw.isNullOrBlank()) return null
        val parts = raw.split(',').mapNotNull { it.trim().toFloatOrNull() }
        if (parts.size < count) return null
        return parts.take(count)
    }

    private fun dispatchMediaKey(keyCode: Int): Boolean {
        try {
            val msm = context.getSystemService(Context.MEDIA_SESSION_SERVICE) as? MediaSessionManager
            val controllers: List<MediaController>? = msm?.getActiveSessions(null)
            val active = controllers?.firstOrNull()
            if (active != null) {
                when (keyCode) {
                    KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE -> {
                        val state = active.playbackState
                        if (state != null && state.state == android.media.session.PlaybackState.STATE_PLAYING) {
                            active.transportControls.pause()
                        } else {
                            active.transportControls.play()
                        }
                        return true
                    }
                    KeyEvent.KEYCODE_MEDIA_NEXT -> {
                        active.transportControls.skipToNext()
                        return true
                    }
                    KeyEvent.KEYCODE_MEDIA_PREVIOUS -> {
                        active.transportControls.skipToPrevious()
                        return true
                    }
                }
            }
        } catch (_: SecurityException) {
        } catch (_: Exception) {
        }

        val down = KeyEvent(KeyEvent.ACTION_DOWN, keyCode)
        val up = KeyEvent(KeyEvent.ACTION_UP, keyCode)
        audioManager.dispatchMediaKeyEvent(down)
        audioManager.dispatchMediaKeyEvent(up)
        return true
    }

    private fun performGlobal(action: Int): Boolean {
        val service = DexDeckAccessibilityService.instance ?: return false
        return service.performGlobalAction(action)
    }
}
