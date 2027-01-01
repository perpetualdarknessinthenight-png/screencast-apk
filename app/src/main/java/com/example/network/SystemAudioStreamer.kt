package com.example.network

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.media.AudioFormat
import android.media.AudioRecord
import android.media.MediaRecorder
import android.os.Build
import android.util.Log
import androidx.core.content.ContextCompat
import java.io.OutputStream
import java.net.InetSocketAddress
import java.net.Socket
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.util.concurrent.atomic.AtomicBoolean

/**
 * Handles real-time synchronized system audio streaming from Android (via [AudioRecord])
 * to TV Box / PC Host over TCP when [audioEnabled] is true.
 */
class SystemAudioStreamer(private val context: Context) {
    private val isStreaming = AtomicBoolean(false)
    private var streamThread: Thread? = null
    private var targetSocket: Socket? = null

    val isRunning: Boolean
        get() = isStreaming.get()

    fun startStreaming(host: String, port: Int) {
        if (isStreaming.get()) return
        if (ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) {
            Log.w(TAG, "RECORD_AUDIO permission not granted. System audio streaming skipped.")
            return
        }

        isStreaming.set(true)
        streamThread = Thread({
            var socket: Socket? = null
            var audioRecord: AudioRecord? = null
            try {
                socket = Socket()
                socket.tcpNoDelay = true
                socket.connect(InetSocketAddress(host, port), 3000)
                targetSocket = socket
                val out: OutputStream = socket.getOutputStream()

                val sampleRate = 44100
                val channelConfig = AudioFormat.CHANNEL_IN_MONO
                val audioFormat = AudioFormat.ENCODING_PCM_16BIT
                val minBufferSize = AudioRecord.getMinBufferSize(sampleRate, channelConfig, audioFormat)
                val bufferSize = maxOf(minBufferSize, 4096 * 2)

                audioRecord = AudioRecord(
                    MediaRecorder.AudioSource.DEFAULT,
                    sampleRate,
                    channelConfig,
                    audioFormat,
                    bufferSize
                )

                if (audioRecord.state != AudioRecord.STATE_INITIALIZED) {
                    Log.e(TAG, "AudioRecord initialization failed.")
                    return@Thread
                }

                audioRecord.startRecording()
                val data = ByteArray(bufferSize)
                val lengthPrefix = ByteArray(4)

                while (isStreaming.get() && socket.isConnected && !socket.isClosed) {
                    val read = audioRecord.read(data, 0, data.size)
                    if (read > 0) {
                        // Write 4-byte big-endian length prefix
                        lengthPrefix[0] = (read shr 24).toByte()
                        lengthPrefix[1] = (read shr 16).toByte()
                        lengthPrefix[2] = (read shr 8).toByte()
                        lengthPrefix[3] = read.toByte()

                        out.write(lengthPrefix, 0, 4)
                        out.write(data, 0, read)
                        out.flush()
                    }
                }
            } catch (e: Exception) {
                Log.w(TAG, "Audio streaming exception: ${e.message}")
            } finally {
                try { audioRecord?.stop(); audioRecord?.release() } catch (_: Exception) {}
                try { targetSocket?.close() } catch (_: Exception) {}
                targetSocket = null
                isStreaming.set(false)
            }
        }, "StreamSyncAudioStreamer")
        streamThread?.start()
    }

    fun stopStreaming() {
        isStreaming.set(false)
        try {
            targetSocket?.close()
        } catch (_: Exception) {
        }
        targetSocket = null
        streamThread?.interrupt()
        streamThread = null
    }

    companion object {
        private const val TAG = "SystemAudioStreamer"
    }
}
