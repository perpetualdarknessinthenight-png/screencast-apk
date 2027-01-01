package com.example.integration

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.drawable.Icon
import android.media.MediaMetadata
import android.media.session.MediaSession
import android.media.session.PlaybackState
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.util.Log
import androidx.core.content.ContextCompat
import com.example.MainActivity
import com.example.R
import com.example.model.ConnectionState
import com.example.service.StreamSyncNotificationReceiver
import org.json.JSONObject
import java.util.Locale

data class HyperOsCapabilities(
    val isXiaomiDevice: Boolean = false,
    val isHyperOs: Boolean = false,
    val osVersionLabel: String = "Android",
    val hasFocusPermission: Boolean = false,
    val notificationsAllowed: Boolean = false
)

/**
 * Publishes live casting / remote-control status as:
 * 1. Xiaomi HyperOS Focus Notification / Super Island (`miui.focus.param` param_v2 JSON + pics bundle).
 * 2. Android 16+ Promoted Ongoing / Live Updates hint (`android.requestPromotedOngoing`).
 * 3. Active [MediaSession] so Xiaomi Smart Hub's media carousel and HyperOS media pill
 *    can display live session telemetry and forward Play/Pause/Next/Previous actions.
 */
class HyperOsIslandHelper(context: Context) {

    private val appContext = context.applicationContext
    private val notificationManager =
        appContext.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
    private var mediaSession: MediaSession? = null

    init {
        ensureChannel()
    }

    private fun ensureChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val existing = notificationManager.getNotificationChannel(CHANNEL_ID)
            if (existing == null) {
                val channel = NotificationChannel(
                    CHANNEL_ID,
                    "ScreenCast · Isla HyperOS",
                    NotificationManager.IMPORTANCE_LOW
                ).apply {
                    description = "Estado en vivo de transmisión, Cast OS y control remoto"
                    setShowBadge(false)
                    lockscreenVisibility = Notification.VISIBILITY_PUBLIC
                }
                notificationManager.createNotificationChannel(channel)
            }
        }
    }

    fun detectCapabilities(): HyperOsCapabilities {
        val manufacturer = Build.MANUFACTURER.orEmpty().lowercase(Locale.ROOT)
        val brand = Build.BRAND.orEmpty().lowercase(Locale.ROOT)
        val isXiaomi = manufacturer.contains("xiaomi") ||
            manufacturer.contains("redmi") ||
            manufacturer.contains("poco") ||
            brand.contains("xiaomi") ||
            brand.contains("redmi") ||
            brand.contains("poco")

        val hyperOsName = getSystemProperty("ro.mi.os.version.name")
        val miuiName = getSystemProperty("ro.miui.ui.version.name")
        val isHyperOs = !hyperOsName.isNullOrBlank()
        val osLabel = when {
            !hyperOsName.isNullOrBlank() -> "HyperOS $hyperOsName"
            !miuiName.isNullOrBlank() -> "MIUI $miuiName"
            else -> "Android ${Build.VERSION.RELEASE}"
        }

        val canFocus = queryCanShowFocus(isXiaomi, isHyperOs)
        val notifAllowed = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
            notificationManager.areNotificationsEnabled()
        } else {
            true
        }

        return HyperOsCapabilities(
            isXiaomiDevice = isXiaomi,
            isHyperOs = isHyperOs,
            osVersionLabel = osLabel,
            hasFocusPermission = canFocus,
            notificationsAllowed = notifAllowed
        )
    }

    private fun queryCanShowFocus(isXiaomi: Boolean, isHyperOs: Boolean): Boolean {
        if (!isXiaomi && !isHyperOs) return false
        return try {
            val uri = Uri.parse("content://miui.statusbar.notification.public")
            val extras = Bundle().apply {
                putString("package", appContext.packageName)
            }
            val result = appContext.contentResolver.call(uri, "canShowFocus", null, extras)
            result?.getBoolean("canShowFocus", false) ?: false
        } catch (_: Exception) {
            false
        }
    }

    private fun getSystemProperty(key: String): String? {
        return try {
            val clazz = Class.forName("android.os.SystemProperties")
            val method = clazz.getMethod("get", String::class.java)
            (method.invoke(null, key) as? String)?.takeIf { it.isNotBlank() }
        } catch (_: Exception) {
            null
        }
    }

    fun updateIsland(summary: LiveSessionSummary, forcePreview: Boolean = false) {
        if (!forcePreview && !summary.isActive) {
            dismiss()
            return
        }

        ensureChannel()
        updateMediaSession(summary, forcePreview)

        val title = when {
            forcePreview && !summary.isActive -> "ScreenCast · Isla HyperOS"
            summary.connectionState == ConnectionState.CONNECTED && summary.isSystemCast ->
                "Cast OS · ${summary.targetLabel}"
            summary.connectionState == ConnectionState.CONNECTED ->
                "Conectado · ${summary.targetLabel}"
            summary.connectionState == ConnectionState.HOSTING ->
                "Receptor TV activo"
            summary.connectionState == ConnectionState.CONNECTING ->
                "Enlazando ${summary.targetLabel}..."
            summary.connectionState == ConnectionState.RECONNECTING ->
                "Reconectando..."
            else -> "ScreenCast"
        }

        val rightBadge = when {
            summary.batterySaverEnabled -> "ECO ${summary.fpsLabel}"
            summary.pingMs != null -> "${summary.pingMs} ms"
            summary.isSystemCast -> "CAST OS"
            summary.isSocketActive -> "TCP"
            else -> summary.fpsLabel
        }

        val subtitle = buildList {
            if (forcePreview && !summary.isActive) {
                add("Vista previa de cápsula activa")
            } else if (summary.isSystemCast) {
                add("Pantalla inalámbrica")
                summary.resolutionLabel?.let { add(it) }
            } else if (summary.isSocketActive) {
                add("Control remoto TCP")
            }
            add("${summary.fpsLabel} / ${summary.bitrateLabel}")
        }.joinToString(" · ")

        val contentIntent = PendingIntent.getActivity(
            appContext,
            10,
            Intent(appContext, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
                putExtra(StreamSyncHubBridge.EXTRA_OPEN_TAB, StreamSyncHubBridge.TAB_REMOTE)
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val ecoIntent = actionPendingIntent(
            StreamSyncNotificationReceiver.ACTION_TOGGLE_ECO,
            requestCode = 11
        )
        val disconnectIntent = actionPendingIntent(
            StreamSyncNotificationReceiver.ACTION_DISCONNECT,
            requestCode = 12
        )

        val builder = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            Notification.Builder(appContext, CHANNEL_ID)
        } else {
            @Suppress("DEPRECATION")
            Notification.Builder(appContext)
        }

        builder
            .setSmallIcon(R.drawable.ic_stat_screencast)
            .setContentTitle(title)
            .setContentText(subtitle)
            .setSubText(rightBadge)
            .setContentIntent(contentIntent)
            .setOngoing(summary.isActive)
            .setOnlyAlertOnce(true)
            .setVisibility(Notification.VISIBILITY_PUBLIC)
            .setCategory(Notification.CATEGORY_SERVICE)
            .setShowWhen(true)
            .addAction(
                Notification.Action.Builder(
                    Icon.createWithResource(appContext, R.drawable.ic_stat_screencast),
                    "Control",
                    contentIntent
                ).build()
            )
            .addAction(
                Notification.Action.Builder(
                    Icon.createWithResource(appContext, R.drawable.ic_stat_screencast),
                    if (summary.batterySaverEnabled) "60 fps" else "ECO 30",
                    ecoIntent
                ).build()
            )

        if (summary.isActive) {
            builder.addAction(
                Notification.Action.Builder(
                    Icon.createWithResource(appContext, R.drawable.ic_stat_screencast),
                    "Desconectar",
                    disconnectIntent
                ).build()
            )
        }

        // Attach MediaSession style token when active so Smart Hub & HyperOS Media Island can control it
        mediaSession?.sessionToken?.let { token ->
            builder.setStyle(
                Notification.MediaStyle()
                    .setMediaSession(token)
                    .setShowActionsInCompactView(0, 1)
            )
        }

        val notification = builder.build()

        // HyperOS Focus Notification / Super Island structured param_v2 payload
        val islandJson = buildHyperOsIslandJson(
            title = title,
            content = subtitle,
            badgeText = rightBadge,
            isConnected = summary.connectionState == ConnectionState.CONNECTED || forcePreview,
            isEco = summary.batterySaverEnabled
        )

        notification.extras.apply {
            putString("miui.focus.param", islandJson)
            putString("miui.focus.ticker", "$title · $rightBadge")
            putBoolean("android.requestPromotedOngoing", true)
            putBundle("miui.focus.pics", buildPicsBundle())
        }

        try {
            notificationManager.notify(NOTIFICATION_ID, notification)
        } catch (e: SecurityException) {
            Log.w(TAG, "POST_NOTIFICATIONS permission not granted: ${e.message}")
        }
    }

    private fun buildHyperOsIslandJson(
        title: String,
        content: String,
        badgeText: String,
        isConnected: Boolean,
        isEco: Boolean
    ): String {
        val statusColor = when {
            isEco -> "#22C55E"
            isConnected -> "#38BDF8"
            else -> "#F59E0B"
        }

        val paramV2 = JSONObject().apply {
            put("protocol", 1)
            put("business", "screencast")
            put("enableFloat", true)
            put("updatable", true)
            put("showSmallIcon", true)
            put("ticker", "$title · $badgeText")
            put(
                "baseInfo",
                JSONObject().apply {
                    put("type", 1)
                    put("title", title.take(40))
                    put("content", content.take(80))
                    put("subTitle", badgeText.take(20))
                }
            )
            put(
                "param_island",
                JSONObject().apply {
                    put("islandProperty", 1)
                    put(
                        "smallIslandArea",
                        JSONObject().apply {
                            put(
                                "picInfo",
                                JSONObject().apply {
                                    put("type", 1)
                                    put("pic", "miui.focus.pic_app")
                                }
                            )
                        }
                    )
                    put(
                        "bigIslandArea",
                        JSONObject().apply {
                            put(
                                "imageTextInfoLeft",
                                JSONObject().apply {
                                    put("type", 1)
                                    put(
                                        "picInfo",
                                        JSONObject().apply {
                                            put("type", 1)
                                            put("pic", "miui.focus.pic_app")
                                        }
                                    )
                                    put(
                                        "textInfo",
                                        JSONObject().apply {
                                            put("title", title.take(28))
                                            put("content", content.take(48))
                                            put("showHighlightColor", true)
                                        }
                                    )
                                }
                            )
                            put(
                                "textInfo",
                                JSONObject().apply {
                                    put("title", badgeText.take(14))
                                    put("frontTitle", if (isEco) "ECO" else "LIVE")
                                    put("color", statusColor)
                                }
                            )
                        }
                    )
                }
            )
        }

        return JSONObject().put("param_v2", paramV2).toString()
    }

    private fun buildPicsBundle(): Bundle {
        return Bundle().apply {
            val icon = createAppBadgeIcon()
            putParcelable("miui.focus.pic_app", icon)
        }
    }

    private fun createAppBadgeIcon(): Icon {
        return try {
            val drawable = ContextCompat.getDrawable(appContext, R.drawable.ic_stat_screencast)
            if (drawable != null) {
                val size = 96
                val bitmap = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
                val canvas = Canvas(bitmap)
                drawable.setBounds(12, 12, size - 12, size - 12)
                drawable.draw(canvas)
                Icon.createWithBitmap(bitmap)
            } else {
                Icon.createWithResource(appContext, R.drawable.ic_stat_screencast)
            }
        } catch (_: Exception) {
            Icon.createWithResource(appContext, R.drawable.ic_stat_screencast)
        }
    }

    private fun updateMediaSession(summary: LiveSessionSummary, forcePreview: Boolean) {
        val session = mediaSession ?: MediaSession(appContext, "StreamSyncSession").apply {
            setCallback(object : MediaSession.Callback() {
                override fun onPlay() {
                    StreamSyncHubBridge.emitAction(HubExternalAction.SendMedia("PLAY_PAUSE"))
                }

                override fun onPause() {
                    StreamSyncHubBridge.emitAction(HubExternalAction.SendMedia("PLAY_PAUSE"))
                }

                override fun onSkipToNext() {
                    StreamSyncHubBridge.emitAction(HubExternalAction.SendMedia("NEXT"))
                }

                override fun onSkipToPrevious() {
                    StreamSyncHubBridge.emitAction(HubExternalAction.SendMedia("PREV"))
                }

                override fun onStop() {
                    StreamSyncHubBridge.emitAction(HubExternalAction.Disconnect)
                }
            })
            mediaSession = this
        }

        val stateCode = if (summary.connectionState == ConnectionState.CONNECTED || forcePreview) {
            PlaybackState.STATE_PLAYING
        } else {
            PlaybackState.STATE_BUFFERING
        }

        val playbackState = PlaybackState.Builder()
            .setActions(
                PlaybackState.ACTION_PLAY_PAUSE or
                    PlaybackState.ACTION_PLAY or
                    PlaybackState.ACTION_PAUSE or
                    PlaybackState.ACTION_SKIP_TO_NEXT or
                    PlaybackState.ACTION_SKIP_TO_PREVIOUS or
                    PlaybackState.ACTION_STOP
            )
            .setState(stateCode, PlaybackState.PLAYBACK_POSITION_UNKNOWN, 1.0f)
            .build()

        val metadata = MediaMetadata.Builder()
            .putString(MediaMetadata.METADATA_KEY_TITLE, "ScreenCast · ${summary.targetLabel}")
            .putString(
                MediaMetadata.METADATA_KEY_ARTIST,
                "${summary.fpsLabel} · ${summary.bitrateLabel}"
            )
            .putString(
                MediaMetadata.METADATA_KEY_ALBUM,
                if (summary.isSystemCast) "Cast OS" else "StreamSync LAN"
            )
            .build()

        session.setPlaybackState(playbackState)
        session.setMetadata(metadata)
        session.isActive = true
    }

    private fun actionPendingIntent(action: String, requestCode: Int): PendingIntent {
        val intent = Intent(appContext, StreamSyncNotificationReceiver::class.java).apply {
            this.action = action
        }
        return PendingIntent.getBroadcast(
            appContext,
            requestCode,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    fun dismiss() {
        notificationManager.cancel(NOTIFICATION_ID)
        mediaSession?.isActive = false
    }

    fun release() {
        dismiss()
        mediaSession?.release()
        mediaSession = null
    }

    companion object {
        private const val TAG = "HyperOsIsland"
        private const val CHANNEL_ID = "streamsync_live_island"
        private const val NOTIFICATION_ID = 4501
    }
}
