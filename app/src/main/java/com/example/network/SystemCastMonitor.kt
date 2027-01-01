package com.example.network

import android.content.Context
import android.hardware.display.DisplayManager
import android.media.MediaRouter
import android.os.Handler
import android.os.Looper
import android.util.Log
import android.view.Display
import com.example.model.DeviceInfo
import com.example.model.DeviceType
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.Locale

data class SystemCastSnapshot(
    val isConnected: Boolean = false,
    val activeDevice: DeviceInfo? = null,
    val detailsLabel: String? = null,
    val discoveredRoutes: List<DeviceInfo> = emptyList()
)

/**
 * Monitors Android system-level Wireless Display / Google Cast / Miracast sessions
 * using [DisplayManager] (external/presentation displays) and [MediaRouter]
 * (`ROUTE_TYPE_LIVE_VIDEO`). Zero extra permissions required.
 */
class SystemCastMonitor(context: Context) {

    private val appContext = context.applicationContext
    private val mainHandler = Handler(Looper.getMainLooper())
    private val displayManager = appContext.getSystemService(Context.DISPLAY_SERVICE) as DisplayManager
    @Suppress("DEPRECATION")
    private val mediaRouter = appContext.getSystemService(Context.MEDIA_ROUTER_SERVICE) as? MediaRouter

    private val _snapshot = MutableStateFlow(SystemCastSnapshot())
    val snapshot: StateFlow<SystemCastSnapshot> = _snapshot.asStateFlow()

    private var isStarted = false

    private val displayListener = object : DisplayManager.DisplayListener {
        override fun onDisplayAdded(displayId: Int) {
            Log.d(TAG, "Display added: $displayId")
            refreshNow()
        }

        override fun onDisplayRemoved(displayId: Int) {
            Log.d(TAG, "Display removed: $displayId")
            refreshNow()
        }

        override fun onDisplayChanged(displayId: Int) {
            refreshNow()
        }
    }

    @Suppress("DEPRECATION")
    private val mediaRouterCallback = object : MediaRouter.SimpleCallback() {
        override fun onRouteSelected(router: MediaRouter, type: Int, info: MediaRouter.RouteInfo) {
            Log.d(TAG, "MediaRouter selected: ${info.name} (type=$type)")
            refreshNow()
        }

        override fun onRouteUnselected(router: MediaRouter, type: Int, info: MediaRouter.RouteInfo) {
            Log.d(TAG, "MediaRouter unselected: ${info.name}")
            refreshNow()
        }

        override fun onRouteAdded(router: MediaRouter, info: MediaRouter.RouteInfo) {
            refreshNow()
        }

        override fun onRouteRemoved(router: MediaRouter, info: MediaRouter.RouteInfo) {
            refreshNow()
        }

        override fun onRouteChanged(router: MediaRouter, info: MediaRouter.RouteInfo) {
            refreshNow()
        }

        override fun onRoutePresentationDisplayChanged(router: MediaRouter, info: MediaRouter.RouteInfo) {
            refreshNow()
        }
    }

    fun start() {
        if (isStarted) {
            refreshNow()
            return
        }
        isStarted = true
        try {
            displayManager.registerDisplayListener(displayListener, mainHandler)
        } catch (e: Exception) {
            Log.w(TAG, "Unable to register DisplayListener: ${e.message}")
        }
        try {
            @Suppress("DEPRECATION")
            mediaRouter?.addCallback(
                MediaRouter.ROUTE_TYPE_LIVE_VIDEO,
                mediaRouterCallback,
                MediaRouter.CALLBACK_FLAG_PERFORM_ACTIVE_SCAN or
                    MediaRouter.CALLBACK_FLAG_UNFILTERED_EVENTS
            )
        } catch (e: Exception) {
            Log.w(TAG, "Unable to register MediaRouter callback: ${e.message}")
        }
        refreshNow()
    }

    fun stop() {
        if (!isStarted) return
        isStarted = false
        try {
            displayManager.unregisterDisplayListener(displayListener)
        } catch (_: Exception) {
        }
        try {
            @Suppress("DEPRECATION")
            mediaRouter?.removeCallback(mediaRouterCallback)
        } catch (_: Exception) {
        }
    }

    fun refreshNow() {
        mainHandler.post {
            _snapshot.value = readCurrentState()
        }
    }

    private fun readCurrentState(): SystemCastSnapshot {
        val presentationDisplays = runCatching {
            displayManager.getDisplays(DisplayManager.DISPLAY_CATEGORY_PRESENTATION).toList()
        }.getOrDefault(emptyList())

        val allExternalDisplays = runCatching {
            displayManager.displays.filter { it.displayId != Display.DEFAULT_DISPLAY }
        }.getOrDefault(emptyList())

        val candidateDisplay = presentationDisplays.firstOrNull { it.displayId != Display.DEFAULT_DISPLAY }
            ?: allExternalDisplays.firstOrNull { display ->
                (display.flags and Display.FLAG_PRESENTATION) != 0 ||
                    display.state != Display.STATE_OFF
            }

        @Suppress("DEPRECATION")
        val defaultRoute = runCatching { mediaRouter?.defaultRoute }.getOrNull()
        @Suppress("DEPRECATION")
        val selectedLiveRoute = runCatching {
            mediaRouter?.getSelectedRoute(MediaRouter.ROUTE_TYPE_LIVE_VIDEO)
        }.getOrNull()

        @Suppress("DEPRECATION")
        val isRouteConnected = selectedLiveRoute != null &&
            selectedLiveRoute != defaultRoute &&
            (selectedLiveRoute.supportedTypes and MediaRouter.ROUTE_TYPE_LIVE_VIDEO) != 0

        val routes = collectLiveVideoRoutes(defaultRoute, selectedLiveRoute, candidateDisplay)

        val activeDevice: DeviceInfo? = when {
            isRouteConnected && selectedLiveRoute != null -> {
                @Suppress("DEPRECATION")
                val routeName = selectedLiveRoute.name?.toString()?.trim().takeUnless { it.isNullOrEmpty() }
                    ?: candidateDisplay?.name?.takeUnless { it.isBlank() }
                    ?: "Pantalla inalámbrica"
                @Suppress("DEPRECATION")
                val disp = selectedLiveRoute.presentationDisplay ?: candidateDisplay
                val res = disp?.let { "${it.mode.physicalWidth}x${it.mode.physicalHeight}" }
                val hz = disp?.mode?.refreshRate
                DeviceInfo(
                    id = "castos-${routeName.lowercase(Locale.ROOT)}",
                    name = routeName,
                    host = "Cast OS · Inalámbrico",
                    protocol = buildCastProtocolLabel(res, hz),
                    deviceType = inferType(routeName),
                    isDiscovered = true,
                    isSimulated = false,
                    isSystemCast = true,
                    resolutionLabel = res,
                    refreshRateHz = hz
                )
            }
            candidateDisplay != null -> {
                val dispName = candidateDisplay.name?.takeUnless { it.isBlank() } ?: "Pantalla externa"
                val res = "${candidateDisplay.mode.physicalWidth}x${candidateDisplay.mode.physicalHeight}"
                val hz = candidateDisplay.mode.refreshRate
                DeviceInfo(
                    id = "display-${candidateDisplay.displayId}",
                    name = dispName,
                    host = "Cast OS · Display #${candidateDisplay.displayId}",
                    protocol = buildCastProtocolLabel(res, hz),
                    deviceType = inferType(dispName),
                    isDiscovered = true,
                    isSimulated = false,
                    isSystemCast = true,
                    resolutionLabel = res,
                    refreshRateHz = hz
                )
            }
            else -> null
        }

        val details = activeDevice?.let { dev ->
            buildList {
                add("Cast OS")
                dev.resolutionLabel?.let { add(it) }
                dev.refreshRateHz?.takeIf { it > 0f }?.let { add("${it.toInt()} Hz") }
            }.joinToString(" · ")
        }

        return SystemCastSnapshot(
            isConnected = activeDevice != null,
            activeDevice = activeDevice,
            detailsLabel = details,
            discoveredRoutes = routes
        )
    }

    @Suppress("DEPRECATION")
    private fun collectLiveVideoRoutes(
        defaultRoute: MediaRouter.RouteInfo?,
        selectedLiveRoute: MediaRouter.RouteInfo?,
        externalDisplay: Display?
    ): List<DeviceInfo> {
        val router = mediaRouter ?: return emptyList()
        val result = mutableListOf<DeviceInfo>()
        val count = runCatching { router.routeCount }.getOrDefault(0)
        for (i in 0 until count) {
            val route = runCatching { router.getRouteAt(i) }.getOrNull() ?: continue
            if (route == defaultRoute) continue
            if ((route.supportedTypes and MediaRouter.ROUTE_TYPE_LIVE_VIDEO) == 0) continue

            val name = route.name?.toString()?.trim().orEmpty()
            if (name.isEmpty()) continue
            val isSelected = selectedLiveRoute != null && route.name == selectedLiveRoute.name
            val statusDesc = route.description?.toString()?.takeIf { it.isNotBlank() }
                ?: route.status?.toString()?.takeIf { it.isNotBlank() }
                ?: "Pantalla inalámbrica"
            val disp = route.presentationDisplay ?: if (isSelected) externalDisplay else null
            val res = disp?.let { "${it.mode.physicalWidth}x${it.mode.physicalHeight}" }
            val hz = disp?.mode?.refreshRate

            if (result.none { it.name.equals(name, ignoreCase = true) }) {
                result.add(
                    DeviceInfo(
                        id = "castos-route-${name.lowercase(Locale.ROOT)}",
                        name = name,
                        host = if (isSelected) "Conectado vía Cast OS" else statusDesc,
                        protocol = buildCastProtocolLabel(res, hz),
                        deviceType = inferType(name),
                        isDiscovered = true,
                        isSimulated = false,
                        isSystemCast = true,
                        resolutionLabel = res,
                        refreshRateHz = hz
                    )
                )
            }
        }
        return result
    }

    private fun buildCastProtocolLabel(res: String?, hz: Float?): String {
        val parts = mutableListOf("Cast OS")
        if (!res.isNullOrBlank()) parts.add(res)
        if (hz != null && hz > 0f) parts.add("${hz.toInt()} Hz")
        return parts.joinToString(" · ")
    }

    private fun inferType(name: String): DeviceType {
        val lower = name.lowercase(Locale.ROOT)
        return when {
            lower.contains("pc") || lower.contains("desktop") || lower.contains("laptop") ||
                lower.contains("windows") || lower.contains("mac") -> DeviceType.PC
            lower.contains("phone") || lower.contains("pixel") || lower.contains("móvil") -> DeviceType.PHONE
            else -> DeviceType.TV
        }
    }

    companion object {
        private const val TAG = "SystemCastMonitor"
    }
}
