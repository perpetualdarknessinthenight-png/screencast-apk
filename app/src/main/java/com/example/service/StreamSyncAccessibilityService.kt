package com.example.service

import android.accessibilityservice.AccessibilityService
import android.accessibilityservice.GestureDescription
import android.content.Context
import android.content.Intent
import android.graphics.Path
import android.media.AudioManager
import android.os.Build
import android.os.Bundle
import android.util.DisplayMetrics
import android.util.Log
import android.view.KeyEvent
import android.view.WindowManager
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo
import com.example.model.RemoteCommand
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * AccessibilityService enabling system-wide touch, scroll, navigation, and keyboard
 * injection from commands received over the local StreamSync TCP session.
 *
 * NOTE: Declaring BIND_ACCESSIBILITY_SERVICE opts this build out of the
 * Google Play Creator Program.
 */
class StreamSyncAccessibilityService : AccessibilityService() {

    override fun onServiceConnected() {
        super.onServiceConnected()
        instance = this
        _isServiceRunning.value = true
        Log.d(TAG, "StreamSyncAccessibilityService connected")
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        // Commands are driven strictly by incoming LAN RemoteCommand frames.
    }

    override fun onInterrupt() {
        Log.d(TAG, "StreamSyncAccessibilityService interrupted")
    }

    override fun onUnbind(intent: Intent?): Boolean {
        clearInstance()
        return super.onUnbind(intent)
    }

    override fun onDestroy() {
        clearInstance()
        super.onDestroy()
    }

    private fun clearInstance() {
        if (instance === this) {
            instance = null
            _isServiceRunning.value = false
        }
    }

    fun executeCommand(command: RemoteCommand): Boolean {
        return when (command) {
            is RemoteCommand.Tap -> dispatchTapOrPress(
                nx = command.nx,
                ny = command.ny,
                isLongPress = command.isRightClick,
                isDoubleTap = command.isDoubleTap
            )
            is RemoteCommand.Scroll -> dispatchScroll(command.deltaY)
            is RemoteCommand.NavAction -> dispatchNavAction(command.action)
            is RemoteCommand.TextInput -> injectText(command.text)
            is RemoteCommand.KeyPress -> dispatchKey(command.key)
            is RemoteCommand.MediaAction -> dispatchMediaAction(this, command.action)
            else -> false
        }
    }

    private fun getScreenDimensions(): Pair<Int, Int> {
        val wm = getSystemService(Context.WINDOW_SERVICE) as WindowManager
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            val bounds = wm.currentWindowMetrics.bounds
            bounds.width().coerceAtLeast(1) to bounds.height().coerceAtLeast(1)
        } else {
            val metrics = DisplayMetrics()
            @Suppress("DEPRECATION")
            wm.defaultDisplay.getRealMetrics(metrics)
            metrics.widthPixels.coerceAtLeast(1) to metrics.heightPixels.coerceAtLeast(1)
        }
    }

    private fun dispatchTapOrPress(
        nx: Float,
        ny: Float,
        isLongPress: Boolean,
        isDoubleTap: Boolean
    ): Boolean {
        val (w, h) = getScreenDimensions()
        val x = (nx.coerceIn(0.01f, 0.99f) * w)
        val y = (ny.coerceIn(0.01f, 0.99f) * h)

        val path = Path().apply { moveTo(x, y) }
        val builder = GestureDescription.Builder()

        if (isDoubleTap) {
            val firstTap = GestureDescription.StrokeDescription(path, 0L, 45L)
            val secondTap = GestureDescription.StrokeDescription(path, 110L, 45L)
            builder.addStroke(firstTap)
            builder.addStroke(secondTap)
        } else {
            val duration = if (isLongPress) 600L else 50L
            builder.addStroke(GestureDescription.StrokeDescription(path, 0L, duration))
        }

        return dispatchGesture(builder.build(), null, null)
    }

    private fun dispatchScroll(deltaY: Float): Boolean {
        val (w, h) = getScreenDimensions()
        val cx = w / 2f
        val distance = (deltaY * 2.2f).coerceIn(-(h * 0.35f), h * 0.35f)
        val startY = (h * 0.5f).coerceIn(h * 0.15f, h * 0.85f)
        val endY = (startY - distance).coerceIn(h * 0.1f, h * 0.9f)

        val path = Path().apply {
            moveTo(cx, startY)
            lineTo(cx, endY)
        }
        val gesture = GestureDescription.Builder()
            .addStroke(GestureDescription.StrokeDescription(path, 0L, 180L))
            .build()
        return dispatchGesture(gesture, null, null)
    }

    private fun dispatchNavAction(action: String): Boolean {
        return when (action) {
            "BACK" -> performGlobalAction(GLOBAL_ACTION_BACK)
            "HOME" -> performGlobalAction(GLOBAL_ACTION_HOME)
            "MENU" -> performGlobalAction(GLOBAL_ACTION_RECENTS)
            "DPAD_UP" -> dispatchDirectionalSwipe(0f, 1f)
            "DPAD_DOWN" -> dispatchDirectionalSwipe(0f, -1f)
            "DPAD_LEFT" -> dispatchDirectionalSwipe(1f, 0f)
            "DPAD_RIGHT" -> dispatchDirectionalSwipe(-1f, 0f)
            "DPAD_OK" -> {
                val focused = rootInActiveWindow?.findFocus(AccessibilityNodeInfo.FOCUS_ACCESSIBILITY)
                if (focused != null && focused.performAction(AccessibilityNodeInfo.ACTION_CLICK)) {
                    true
                } else {
                    dispatchTapOrPress(0.5f, 0.5f, isLongPress = false, isDoubleTap = false)
                }
            }
            else -> false
        }
    }

    private fun dispatchDirectionalSwipe(dirX: Float, dirY: Float): Boolean {
        val (w, h) = getScreenDimensions()
        val cx = w / 2f
        val cy = h / 2f
        val spanX = w * 0.25f * dirX
        val spanY = h * 0.2f * dirY

        val path = Path().apply {
            moveTo(cx, cy)
            lineTo((cx + spanX).coerceIn(w * 0.1f, w * 0.9f), (cy + spanY).coerceIn(h * 0.1f, h * 0.9f))
        }
        val gesture = GestureDescription.Builder()
            .addStroke(GestureDescription.StrokeDescription(path, 0L, 160L))
            .build()
        return dispatchGesture(gesture, null, null)
    }

    private fun injectText(text: String): Boolean {
        val root = rootInActiveWindow ?: return false
        val focused = root.findFocus(AccessibilityNodeInfo.FOCUS_INPUT) ?: return false
        val existing = focused.text?.toString().orEmpty()
        val updated = existing + text
        val args = Bundle().apply {
            putCharSequence(AccessibilityNodeInfo.ACTION_ARGUMENT_SET_TEXT_CHARSEQUENCE, updated)
        }
        return focused.performAction(AccessibilityNodeInfo.ACTION_SET_TEXT, args)
    }

    private fun dispatchKey(key: String): Boolean {
        val root = rootInActiveWindow
        val focused = root?.findFocus(AccessibilityNodeInfo.FOCUS_INPUT)
        return when (key.uppercase()) {
            "BACKSPACE" -> {
                if (focused == null) return false
                val existing = focused.text?.toString().orEmpty()
                if (existing.isEmpty()) return false
                val args = Bundle().apply {
                    putCharSequence(
                        AccessibilityNodeInfo.ACTION_ARGUMENT_SET_TEXT_CHARSEQUENCE,
                        existing.dropLast(1)
                    )
                }
                focused.performAction(AccessibilityNodeInfo.ACTION_SET_TEXT, args)
            }
            "SPACE" -> injectText(" ")
            "ENTER" -> {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R && focused != null) {
                    focused.performAction(AccessibilityNodeInfo.AccessibilityAction.ACTION_IME_ENTER.id)
                } else {
                    injectText("\n")
                }
            }
            "ESC" -> performGlobalAction(GLOBAL_ACTION_BACK)
            "CTRL+C" -> focused?.performAction(AccessibilityNodeInfo.ACTION_COPY) ?: false
            "CTRL+V" -> focused?.performAction(AccessibilityNodeInfo.ACTION_PASTE) ?: false
            "CTRL+A" -> {
                if (focused == null) return false
                val len = focused.text?.length ?: 0
                val args = Bundle().apply {
                    putInt(AccessibilityNodeInfo.ACTION_ARGUMENT_SELECTION_START_INT, 0)
                    putInt(AccessibilityNodeInfo.ACTION_ARGUMENT_SELECTION_END_INT, len)
                }
                focused.performAction(AccessibilityNodeInfo.ACTION_SET_SELECTION, args)
            }
            else -> false
        }
    }

    companion object {
        private const val TAG = "StreamSyncA11y"

        @Volatile
        var instance: StreamSyncAccessibilityService? = null
            private set

        private val _isServiceRunning = MutableStateFlow(false)
        val isServiceRunning: StateFlow<Boolean> = _isServiceRunning.asStateFlow()

        fun dispatchMediaAction(context: Context, action: String): Boolean {
            val audioManager = context.getSystemService(Context.AUDIO_SERVICE) as AudioManager
            return when (action) {
                "VOL_UP" -> {
                    audioManager.adjustStreamVolume(
                        AudioManager.STREAM_MUSIC,
                        AudioManager.ADJUST_RAISE,
                        AudioManager.FLAG_SHOW_UI
                    )
                    true
                }
                "VOL_DOWN" -> {
                    audioManager.adjustStreamVolume(
                        AudioManager.STREAM_MUSIC,
                        AudioManager.ADJUST_LOWER,
                        AudioManager.FLAG_SHOW_UI
                    )
                    true
                }
                "MUTE" -> {
                    audioManager.adjustStreamVolume(
                        AudioManager.STREAM_MUSIC,
                        AudioManager.ADJUST_TOGGLE_MUTE,
                        AudioManager.FLAG_SHOW_UI
                    )
                    true
                }
                "PLAY_PAUSE" -> sendMediaKey(audioManager, KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE)
                "NEXT" -> sendMediaKey(audioManager, KeyEvent.KEYCODE_MEDIA_NEXT)
                "PREV" -> sendMediaKey(audioManager, KeyEvent.KEYCODE_MEDIA_PREVIOUS)
                else -> false
            }
        }

        private fun sendMediaKey(audioManager: AudioManager, keyCode: Int): Boolean {
            audioManager.dispatchMediaKeyEvent(KeyEvent(KeyEvent.ACTION_DOWN, keyCode))
            audioManager.dispatchMediaKeyEvent(KeyEvent(KeyEvent.ACTION_UP, keyCode))
            return true
        }
    }
}
