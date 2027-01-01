package com.example.model

import org.json.JSONObject
import java.util.Locale
import java.util.UUID

enum class AppMode { SENDER, RECEIVER }

enum class NavTab { HOME, REMOTE, SETTINGS }

enum class DeviceType { TV, PC, PHONE, UNKNOWN }

enum class ConnectionState {
    DISCONNECTED,
    SEARCHING,
    CONNECTING,
    CONNECTED,
    RECONNECTING,
    HOSTING,
    ERROR
}

enum class CommandDirection { OUTBOUND, INBOUND }

data class DeviceInfo(
    val id: String = UUID.randomUUID().toString(),
    val name: String,
    val host: String,
    val port: Int = DEFAULT_PORT,
    val protocol: String = "StreamSync TCP",
    val deviceType: DeviceType = DeviceType.TV,
    val isDiscovered: Boolean = true,
    val isSimulated: Boolean = false,
    val isSystemCast: Boolean = false,
    val resolutionLabel: String? = null,
    val refreshRateHz: Float? = null
) {
    val qrPayload: String
        get() = "StreamSync:$name:$host:$port"

    companion object {
        const val DEFAULT_PORT = 45454
    }
}

sealed class RemoteCommand {
    abstract val type: String
    abstract fun toJson(): String
    abstract fun displaySummary(): String

    data class TouchMove(val dx: Float, val dy: Float, val nx: Float, val ny: Float) : RemoteCommand() {
        override val type = "TOUCH_MOVE"
        override fun toJson(): String = JSONObject().apply {
            put("type", type)
            put("dx", dx.toDouble())
            put("dy", dy.toDouble())
            put("nx", nx.toDouble())
            put("ny", ny.toDouble())
        }.toString()

        override fun displaySummary(): String =
            "MOVE (${formatCoord(nx)}, ${formatCoord(ny)})"
    }

    data class Tap(val nx: Float, val ny: Float, val isRightClick: Boolean = false, val isDoubleTap: Boolean = false) : RemoteCommand() {
        override val type = when {
            isRightClick -> "RIGHT_CLICK"
            isDoubleTap -> "DOUBLE_TAP"
            else -> "TAP"
        }

        override fun toJson(): String = JSONObject().apply {
            put("type", type)
            put("nx", nx.toDouble())
            put("ny", ny.toDouble())
        }.toString()

        override fun displaySummary(): String =
            "$type (${formatCoord(nx)}, ${formatCoord(ny)})"
    }

    data class Scroll(val deltaY: Float) : RemoteCommand() {
        override val type = "SCROLL"
        override fun toJson(): String = JSONObject().apply {
            put("type", type)
            put("dy", deltaY.toDouble())
        }.toString()

        override fun displaySummary(): String =
            if (deltaY >= 0f) "SCROLL ↓ ${String.format(Locale.US, "%.0f", deltaY)}" else "SCROLL ↑ ${String.format(Locale.US, "%.0f", -deltaY)}"
    }

    data class TextInput(val text: String) : RemoteCommand() {
        override val type = "TEXT"
        override fun toJson(): String = JSONObject().apply {
            put("type", type)
            put("text", text.take(500))
        }.toString()

        override fun displaySummary(): String = "TEXT \"${text.take(24)}\""
    }

    data class KeyPress(val key: String) : RemoteCommand() {
        override val type = "KEY"
        override fun toJson(): String = JSONObject().apply {
            put("type", type)
            put("key", key)
        }.toString()

        override fun displaySummary(): String = "KEY $key"
    }

    data class NavAction(val action: String) : RemoteCommand() {
        override val type = "NAV"
        override fun toJson(): String = JSONObject().apply {
            put("type", type)
            put("action", action)
        }.toString()

        override fun displaySummary(): String = "NAV $action"
    }

    data class MediaAction(val action: String) : RemoteCommand() {
        override val type = "MEDIA"
        override fun toJson(): String = JSONObject().apply {
            put("type", type)
            put("action", action)
        }.toString()

        override fun displaySummary(): String = "MEDIA $action"
    }

    data class Ping(val sentAtMs: Long) : RemoteCommand() {
        override val type = "PING"
        override fun toJson(): String = JSONObject().apply {
            put("type", type)
            put("ts", sentAtMs)
        }.toString()

        override fun displaySummary(): String = "PING"
    }

    data class Pong(val sentAtMs: Long) : RemoteCommand() {
        override val type = "PONG"
        override fun toJson(): String = JSONObject().apply {
            put("type", type)
            put("ts", sentAtMs)
        }.toString()

        override fun displaySummary(): String = "PONG"
    }

    companion object {
        fun fromJson(raw: String): RemoteCommand? {
            if (raw.isBlank() || raw.length > 4096) return null
            return try {
                val json = JSONObject(raw)
                when (json.optString("type")) {
                    "TOUCH_MOVE" -> TouchMove(
                        dx = json.optDouble("dx", 0.0).toFloat(),
                        dy = json.optDouble("dy", 0.0).toFloat(),
                        nx = json.optDouble("nx", 0.5).toFloat().coerceIn(0f, 1f),
                        ny = json.optDouble("ny", 0.5).toFloat().coerceIn(0f, 1f)
                    )
                    "TAP" -> Tap(
                        nx = json.optDouble("nx", 0.5).toFloat().coerceIn(0f, 1f),
                        ny = json.optDouble("ny", 0.5).toFloat().coerceIn(0f, 1f)
                    )
                    "DOUBLE_TAP" -> Tap(
                        nx = json.optDouble("nx", 0.5).toFloat().coerceIn(0f, 1f),
                        ny = json.optDouble("ny", 0.5).toFloat().coerceIn(0f, 1f),
                        isDoubleTap = true
                    )
                    "RIGHT_CLICK" -> Tap(
                        nx = json.optDouble("nx", 0.5).toFloat().coerceIn(0f, 1f),
                        ny = json.optDouble("ny", 0.5).toFloat().coerceIn(0f, 1f),
                        isRightClick = true
                    )
                    "SCROLL" -> Scroll(
                        deltaY = json.optDouble("dy", 0.0).toFloat().coerceIn(-500f, 500f)
                    )
                    "TEXT" -> TextInput(json.optString("text", "").take(500))
                    "KEY" -> KeyPress(json.optString("key", "").take(32))
                    "NAV" -> NavAction(json.optString("action", "").take(32))
                    "MEDIA" -> MediaAction(json.optString("action", "").take(32))
                    "PING" -> Ping(json.optLong("ts", System.currentTimeMillis()))
                    "PONG" -> Pong(json.optLong("ts", System.currentTimeMillis()))
                    else -> null
                }
            } catch (_: Exception) {
                null
            }
        }

        private fun formatCoord(v: Float): String = String.format(Locale.US, "%.2f", v.coerceIn(0f, 1f))
    }
}

data class RemoteEventLog(
    val id: Long = System.nanoTime(),
    val summary: String,
    val type: String,
    val direction: CommandDirection,
    val timestampLabel: String,
    val deliveredOverSocket: Boolean
)

data class RemoteCursorState(
    val x: Float = 0.5f,
    val y: Float = 0.5f,
    val lastActionLabel: String = "",
    val rippleCounter: Int = 0,
    val isRightClick: Boolean = false,
    val visible: Boolean = false
)
