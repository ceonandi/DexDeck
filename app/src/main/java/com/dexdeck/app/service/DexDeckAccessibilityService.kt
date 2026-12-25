package com.dexdeck.app.service

import android.accessibilityservice.AccessibilityService
import android.accessibilityservice.GestureDescription
import android.graphics.Path
import android.os.Bundle
import android.util.Log
import android.view.WindowManager
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo

class DexDeckAccessibilityService : AccessibilityService() {

    override fun onServiceConnected() {
        super.onServiceConnected()
        instance = this
        Log.i(TAG, "AccessibilityService connected")
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {}

    override fun onInterrupt() {}

    override fun onDestroy() {
        if (instance === this) instance = null
        Log.i(TAG, "AccessibilityService destroyed")
        super.onDestroy()
    }

    private fun screenSize(): Pair<Int, Int> {
        return try {
            val wm = getSystemService(WINDOW_SERVICE) as WindowManager
            val bounds = wm.currentWindowMetrics.bounds
            bounds.width() to bounds.height()
        } catch (_: Exception) {
            val dm = resources.displayMetrics
            dm.widthPixels to dm.heightPixels
        }
    }

    /** x,y in 0..1 relative to screen */
    fun gestureTap(xNorm: Float, yNorm: Float): Boolean {
        val (w, h) = screenSize()
        val x = xNorm.coerceIn(0f, 1f) * w
        val y = yNorm.coerceIn(0f, 1f) * h
        Log.i(TAG, "gestureTap norm=($xNorm,$yNorm) px=($x,$y) screen=${w}x$h")
        val path = Path().apply { moveTo(x, y) }
        val stroke = GestureDescription.StrokeDescription(path, 0, 80)
        val gesture = GestureDescription.Builder().addStroke(stroke).build()
        return dispatchGesture(gesture, null, null)
    }

    fun gestureLongPress(xNorm: Float, yNorm: Float): Boolean {
        val (w, h) = screenSize()
        val x = xNorm.coerceIn(0f, 1f) * w
        val y = yNorm.coerceIn(0f, 1f) * h
        Log.i(TAG, "gestureLongPress norm=($xNorm,$yNorm) px=($x,$y)")
        val path = Path().apply { moveTo(x, y) }
        val stroke = GestureDescription.StrokeDescription(path, 0, 700)
        val gesture = GestureDescription.Builder().addStroke(stroke).build()
        return dispatchGesture(gesture, null, null)
    }

    fun gestureSwipe(
        x1: Float, y1: Float, x2: Float, y2: Float, durationMs: Int = 300
    ): Boolean {
        val (w, h) = screenSize()
        val path = Path().apply {
            moveTo(x1.coerceIn(0f, 1f) * w, y1.coerceIn(0f, 1f) * h)
            lineTo(x2.coerceIn(0f, 1f) * w, y2.coerceIn(0f, 1f) * h)
        }
        Log.i(TAG, "gestureSwipe ($x1,$y1)->($x2,$y2) dur=$durationMs")
        val stroke = GestureDescription.StrokeDescription(
            path, 0, durationMs.coerceIn(100, 2000).toLong()
        )
        val gesture = GestureDescription.Builder().addStroke(stroke).build()
        return dispatchGesture(gesture, null, null)
    }

    fun typeText(text: String): Boolean {
        if (text.isEmpty()) return false
        return try {
            val root = rootInActiveWindow ?: return false
            val focused = root.findFocus(AccessibilityNodeInfo.FOCUS_INPUT)
                ?: findEditable(root)
            if (focused == null) {
                Log.w(TAG, "No editable focus for TYPE_TEXT")
                return false
            }
            if (focused.isEditable) {
                val args = Bundle()
                args.putCharSequence(
                    AccessibilityNodeInfo.ACTION_ARGUMENT_SET_TEXT_CHARSEQUENCE,
                    text
                )
                val ok = focused.performAction(AccessibilityNodeInfo.ACTION_SET_TEXT, args)
                if (ok) return true
            }
            false
        } catch (e: Exception) {
            Log.w(TAG, "typeText failed", e)
            false
        }
    }

    private fun findEditable(node: AccessibilityNodeInfo?): AccessibilityNodeInfo? {
        if (node == null) return null
        if (node.isEditable && node.isFocused) return node
        if (node.isEditable) return node
        for (i in 0 until node.childCount) {
            val found = findEditable(node.getChild(i))
            if (found != null) return found
        }
        return null
    }

    companion object {
        private const val TAG = "DexDeckA11y"

        @Volatile
        var instance: DexDeckAccessibilityService? = null
            private set

        fun isEnabled(): Boolean = instance != null
    }
}
