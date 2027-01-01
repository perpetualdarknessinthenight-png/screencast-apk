package com.example.network

import android.graphics.Bitmap
import android.graphics.Canvas
import android.os.Handler
import android.os.Looper
import android.util.Log
import android.view.View
import java.io.ByteArrayOutputStream
import java.io.OutputStream
import java.net.Socket
import java.util.concurrent.atomic.AtomicBoolean

/**
 * Captures root view / activity frames in real time, compresses them to JPEG,
 * and streams them over the active TCP socket to the Screencast Studio Client desktop app.
 */
class ScreenStreamer(private val rootViewProvider: () -> View?) {
    private val isStreaming = AtomicBoolean(false)
    private var streamThread: Thread? = null
    private var targetSocket: Socket? = null
    private val mainHandler = Handler(Looper.getMainLooper())

    val isRunning: Boolean
        get() = isStreaming.get()

    fun startStreaming(socket: Socket, fps: Int = 15) {
        if (isStreaming.get()) return
        targetSocket = socket
        isStreaming.set(true)
        val intervalMs = (1000 / fps.coerceIn(5, 30)).toLong()

        streamThread = Thread({
            val headerBuf = ByteArray(8)
            while (isStreaming.get() && socket.isConnected && !socket.isClosed) {
                val start = System.currentTimeMillis()
                try {
                    val view = rootViewProvider()
                    if (view != null && view.width > 0 && view.height > 0) {
                        val bitmap = captureViewBitmap(view)
                        if (bitmap != null) {
                            val stream = ByteArrayOutputStream()
                            bitmap.compress(Bitmap.CompressFormat.JPEG, 70, stream)
                            val jpgBytes = stream.toByteArray()
                            bitmap.recycle()

                            val len = jpgBytes.size
                            // Type 2 = Screen frame
                            headerBuf[0] = 0; headerBuf[1] = 0; headerBuf[2] = 0; headerBuf[3] = 2;
                            headerBuf[4] = (len shr 24).toByte()
                            headerBuf[5] = (len shr 16).toByte()
                            headerBuf[6] = (len shr 8).toByte()
                            headerBuf[7] = len.toByte()

                            val out: OutputStream = socket.getOutputStream()
                            synchronized(out) {
                                out.write(headerBuf, 0, 8)
                                out.write(jpgBytes, 0, len)
                                out.flush()
                            }
                        }
                    }
                } catch (e: Exception) {
                    Log.w(TAG, "Screen streaming error: ${e.message}")
                    break
                }

                val elapsed = System.currentTimeMillis() - start
                val sleepTime = intervalMs - elapsed
                if (sleepTime > 0) {
                    try { Thread.sleep(sleepTime) } catch (_: Exception) {}
                }
            }
            isStreaming.set(false)
        }, "StreamSyncScreenStreamer")
        streamThread?.start()
    }

    private fun captureViewBitmap(view: View): Bitmap? {
        return try {
            val w = view.width.coerceAtLeast(2)
            val h = view.height.coerceAtLeast(2)
            // Scale down for ultra low latency over Wi-Fi
            val sw = (w / 2).coerceAtLeast(320)
            val sh = (h / 2).coerceAtLeast(240)
            val bitmap = Bitmap.createBitmap(sw, sh, Bitmap.Config.RGB_565)
            val canvas = Canvas(bitmap)
            val scaleX = sw.toFloat() / w.toFloat()
            val scaleY = sh.toFloat() / h.toFloat()
            canvas.scale(scaleX, scaleY)
            view.draw(canvas)
            bitmap
        } catch (_: Exception) {
            null
        }
    }

    fun stopStreaming() {
        isStreaming.set(false)
        try {
            targetSocket = null
        } catch (_: Exception) {
        }
        streamThread?.interrupt()
        streamThread = null
    }

    companion object {
        private const val TAG = "ScreenStreamer"
    }
}
