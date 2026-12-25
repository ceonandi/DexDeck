package com.dexdeck.app.host

import android.content.Context
import android.content.Intent
import android.media.AudioManager
import android.media.session.MediaController
import android.media.session.MediaSessionManager
import android.os.Build
import android.util.Log
import android.view.KeyEvent
import com.dexdeck.app.protocol.ControlAction
import com.dexdeck.app.protocol.ControlCommand
import com.dexdeck.app.service.DexDeckAccessibilityService
import com.dexdeck.app.service.DexDeckNotificationListener

class CommandExecutor(private val context: Context) {

    private val audioManager = context.getSystemService(Context.AUDIO_SERVICE) as AudioManager

    var lastError: String? = null
        private set

    fun execute(cmd: ControlCommand): Boolean {
        lastError = null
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
                    val svc = DexDeckAccessibilityService.instance
                    if (svc == null) {
                        lastError = "Accessibility is OFF on the tablet"
                        Log.w(TAG, "TYPE_TEXT failed: a11y null")
                        return false
                    }
                    svc.typeText(text)
                }
                ControlAction.GESTURE_TAP -> {
                    val parts = parseNorms(cmd.stringValue, 2) ?: return false
                    val svc = DexDeckAccessibilityService.instance
                    if (svc == null) {
                        lastError = "Accessibility is OFF — enable it for trackpad"
                        Log.w(TAG, "GESTURE_TAP failed: a11y null")
                        return false
                    }
                    svc.gestureTap(parts[0], parts[1])
                }
                ControlAction.GESTURE_LONG_PRESS -> {
                    val parts = parseNorms(cmd.stringValue, 2) ?: return false
                    val svc = DexDeckAccessibilityService.instance
                    if (svc == null) {
                        lastError = "Accessibility is OFF — enable it for trackpad"
                        Log.w(TAG, "GESTURE_LONG_PRESS failed: a11y null")
                        return false
                    }
                    svc.gestureLongPress(parts[0], parts[1])
                }
                ControlAction.GESTURE_SWIPE -> {
                    val parts = parseNorms(cmd.stringValue, 4) ?: return false
                    val duration = cmd.intValue ?: 280
                    val svc = DexDeckAccessibilityService.instance
                    if (svc == null) {
                        lastError = "Accessibility is OFF — enable it for trackpad"
                        Log.w(TAG, "GESTURE_SWIPE failed: a11y null")
                        return false
                    }
                    svc.gestureSwipe(parts[0], parts[1], parts[2], parts[3], duration)
                }
                ControlAction.DISMISS_NOTIFICATION -> {
                    val key = cmd.stringValue ?: return false
                    DexDeckNotificationListener.instance?.dismissByKey(key) ?: false
                }
                ControlAction.CLEAR_NOTIFICATIONS -> {
                    DexDeckNotificationListener.instance?.dismissAll() ?: false
                }
            }
        } catch (e: Exception) {
            Log.e(TAG, "execute failed", e)
            lastError = e.message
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
        val service = DexDeckAccessibilityService.instance
        if (service == null) {
            lastError = "Accessibility is OFF — enable it for Home/Back"
            Log.w(TAG, "performGlobal failed: a11y null")
            return false
        }
        return service.performGlobalAction(action)
    }

    companion object {
        private const val TAG = "DexDeckExecutor"
    }
}
