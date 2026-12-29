package com.hy320.agent

import android.accessibilityservice.AccessibilityService
import android.accessibilityservice.GestureDescription
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.graphics.Path
import android.os.Build
import android.os.Bundle
import android.view.KeyEvent
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo

class ProjectorAccessibilityService : AccessibilityService() {

    companion object {
        @Volatile
        var instance: ProjectorAccessibilityService? = null
            private set
    }

    override fun onServiceConnected() {
        super.onServiceConnected()
        instance = this
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) = Unit

    override fun onInterrupt() = Unit

    override fun onDestroy() {
        if (instance == this) instance = null
        super.onDestroy()
    }

    fun performKey(keyCode: Int): Boolean {
        if (Build.VERSION.SDK_INT >= 33) {
            when (keyCode) {
                KeyEvent.KEYCODE_DPAD_UP -> return performGlobalAction(GLOBAL_ACTION_DPAD_UP)
                KeyEvent.KEYCODE_DPAD_DOWN -> return performGlobalAction(GLOBAL_ACTION_DPAD_DOWN)
                KeyEvent.KEYCODE_DPAD_LEFT -> return performGlobalAction(GLOBAL_ACTION_DPAD_LEFT)
                KeyEvent.KEYCODE_DPAD_RIGHT -> return performGlobalAction(GLOBAL_ACTION_DPAD_RIGHT)
                KeyEvent.KEYCODE_DPAD_CENTER, KeyEvent.KEYCODE_ENTER ->
                    return performGlobalAction(GLOBAL_ACTION_DPAD_CENTER)
            }
        }

        return when (keyCode) {
            KeyEvent.KEYCODE_BACK -> performGlobalAction(GLOBAL_ACTION_BACK)
            KeyEvent.KEYCODE_HOME -> performGlobalAction(GLOBAL_ACTION_HOME)
            KeyEvent.KEYCODE_APP_SWITCH -> performGlobalAction(GLOBAL_ACTION_RECENTS)
            KeyEvent.KEYCODE_MENU -> performGlobalAction(GLOBAL_ACTION_QUICK_SETTINGS)
            KeyEvent.KEYCODE_TAB -> moveNextFocus()
            KeyEvent.KEYCODE_DPAD_UP -> tapDirectional(0.5f, 0.25f)
            KeyEvent.KEYCODE_DPAD_DOWN -> tapDirectional(0.5f, 0.75f)
            KeyEvent.KEYCODE_DPAD_LEFT -> tapDirectional(0.25f, 0.5f)
            KeyEvent.KEYCODE_DPAD_RIGHT -> tapDirectional(0.75f, 0.5f)
            KeyEvent.KEYCODE_DPAD_CENTER, KeyEvent.KEYCODE_ENTER -> clickFocusedNode()
            else -> false
        }
    }

    private fun moveNextFocus(): Boolean {
        if (Build.VERSION.SDK_INT >= 33) {
            return performGlobalAction(GLOBAL_ACTION_DPAD_RIGHT) ||
                performGlobalAction(GLOBAL_ACTION_DPAD_DOWN)
        }
        return false
    }

    fun tapAt(x: Float, y: Float): Boolean {
        val path = Path().apply { moveTo(x, y) }
        val stroke = GestureDescription.StrokeDescription(path, 0L, 45L)
        val gesture = GestureDescription.Builder().addStroke(stroke).build()
        return dispatchGesture(gesture, null, null)
    }

    fun scrollAt(x: Float, y: Float, dy: Float): Boolean {
        val clamped = dy.coerceIn(-400f, 400f)
        val dm = resources.displayMetrics
        val startY = y.coerceIn(80f, dm.heightPixels - 80f)
        val endY = (startY + clamped).coerceIn(20f, dm.heightPixels - 20f)
        val path = Path().apply {
            moveTo(x, startY)
            lineTo(x, endY)
        }
        val stroke = GestureDescription.StrokeDescription(path, 0L, 140L)
        val gesture = GestureDescription.Builder().addStroke(stroke).build()
        return dispatchGesture(gesture, null, null)
    }

    fun inputText(text: String): Boolean {
        // Always copy to clipboard so user can paste anywhere if field doesn't accept SET_TEXT
        runCatching {
            val cm = getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
            cm.setPrimaryClip(ClipData.newPlainText("HY320", text))
        }

        val root = rootInActiveWindow ?: return false
        val focused = root.findFocus(AccessibilityNodeInfo.FOCUS_INPUT)
            ?: findFirstEditable(root)
            ?: return false

        val existing = focused.text?.toString().orEmpty()
        val combined = if (existing == focused.hintText?.toString()) text else existing + text
        val args = Bundle().apply {
            putCharSequence(AccessibilityNodeInfo.ACTION_ARGUMENT_SET_TEXT_CHARSEQUENCE, combined)
        }
        if (focused.performAction(AccessibilityNodeInfo.ACTION_SET_TEXT, args)) {
            return true
        }
        return focused.performAction(AccessibilityNodeInfo.ACTION_PASTE)
    }

    private fun findFirstEditable(node: AccessibilityNodeInfo?): AccessibilityNodeInfo? {
        if (node == null) return null
        if (node.isEditable && node.isFocusable) return node
        for (i in 0 until node.childCount) {
            val found = findFirstEditable(node.getChild(i))
            if (found != null) return found
        }
        return null
    }

    private fun clickFocusedNode(): Boolean {
        val root = rootInActiveWindow ?: return false
        val focused = root.findFocus(AccessibilityNodeInfo.FOCUS_ACCESSIBILITY)
            ?: root.findFocus(AccessibilityNodeInfo.FOCUS_INPUT)
            ?: return false
        return focused.performAction(AccessibilityNodeInfo.ACTION_CLICK)
    }

    private fun tapDirectional(nx: Float, ny: Float): Boolean {
        val dm = resources.displayMetrics
        return tapAt(dm.widthPixels * nx, dm.heightPixels * ny)
    }
}
