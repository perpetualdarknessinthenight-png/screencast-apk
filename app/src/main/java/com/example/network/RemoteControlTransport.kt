package com.example.network

import android.util.Log
import com.example.model.RemoteCommand
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.BufferedReader
import java.io.BufferedWriter
import java.io.InputStreamReader
import java.io.OutputStreamWriter
import java.net.Inet4Address
import java.net.InetSocketAddress
import java.net.NetworkInterface
import java.net.ServerSocket
import java.net.Socket

/**
 * Bidirectional TCP socket transport for StreamSync remote control.
 * Uses newline-delimited JSON frames validated by [RemoteCommand.fromJson].
 */
class RemoteControlTransport(
    private val scope: CoroutineScope,
    private val onCommandReceived: (RemoteCommand) -> Unit,
    private val onClientConnected: (String) -> Unit,
    private val onConnectionLost: (String?) -> Unit,
    private val onLatencyMeasured: (Long) -> Unit
) {
    private var serverSocket: ServerSocket? = null
    private var activeSocket: Socket? = null
    private var writer: BufferedWriter? = null
    private var acceptJob: Job? = null
    private var readJob: Job? = null
    private var heartbeatJob: Job? = null
    private val writeLock = Any()

    val isConnected: Boolean
        get() = activeSocket?.let { it.isConnected && !it.isClosed } == true

    fun startServer(preferredPort: Int): Int {
        stopAll()
        val server = try {
            ServerSocket(preferredPort).apply { reuseAddress = true }
        } catch (_: Exception) {
            ServerSocket(0).apply { reuseAddress = true }
        }
        serverSocket = server
        val assignedPort = server.localPort

        acceptJob = scope.launch(Dispatchers.IO) {
            while (isActive && !server.isClosed) {
                try {
                    val client = server.accept()
                    attachSocket(client, notifyClient = true)
                } catch (e: Exception) {
                    if (!server.isClosed) {
                        Log.w(TAG, "Server accept error: ${e.message}")
                    }
                    break
                }
            }
        }
        return assignedPort
    }

    suspend fun connectClient(host: String, port: Int, timeoutMs: Int = 3000): Result<Unit> =
        withContext(Dispatchers.IO) {
            runCatching {
                closeActiveSocket()
                val socket = Socket()
                socket.tcpNoDelay = true
                socket.connect(InetSocketAddress(host, port), timeoutMs)
                attachSocket(socket, notifyClient = false)
            }
        }

    private fun attachSocket(socket: Socket, notifyClient: Boolean) {
        closeActiveSocket()
        activeSocket = socket
        writer = BufferedWriter(OutputStreamWriter(socket.getOutputStream(), Charsets.UTF_8))

        if (notifyClient) {
            val remoteAddress = socket.inetAddress?.hostAddress ?: "Equipo LAN"
            scope.launch(Dispatchers.Main) {
                onClientConnected(remoteAddress)
            }
        }

        readJob = scope.launch(Dispatchers.IO) {
            try {
                val reader = BufferedReader(InputStreamReader(socket.getInputStream(), Charsets.UTF_8))
                while (isActive && !socket.isClosed) {
                    val line = reader.readLine() ?: break
                    val command = RemoteCommand.fromJson(line) ?: continue
                    when (command) {
                        is RemoteCommand.Ping -> sendRaw(RemoteCommand.Pong(command.sentAtMs))
                        is RemoteCommand.Pong -> {
                            val rtt = (System.currentTimeMillis() - command.sentAtMs).coerceAtLeast(1L)
                            withContext(Dispatchers.Main) { onLatencyMeasured(rtt) }
                        }
                        else -> withContext(Dispatchers.Main) { onCommandReceived(command) }
                    }
                }
                if (activeSocket === socket) {
                    withContext(Dispatchers.Main) { onConnectionLost("El dispositivo cerró la sesión.") }
                }
            } catch (e: Exception) {
                if (activeSocket === socket && !socket.isClosed) {
                    withContext(Dispatchers.Main) { onConnectionLost(e.message) }
                }
            } finally {
                if (activeSocket === socket) {
                    closeActiveSocket()
                }
            }
        }

        heartbeatJob?.cancel()
        heartbeatJob = scope.launch(Dispatchers.IO) {
            while (isActive && activeSocket === socket && !socket.isClosed) {
                delay(2500L)
                sendRaw(RemoteCommand.Ping(System.currentTimeMillis()))
            }
        }
    }

    fun send(command: RemoteCommand): Boolean {
        if (!isConnected) return false
        scope.launch(Dispatchers.IO) {
            sendRaw(command)
        }
        return true
    }

    private fun sendRaw(command: RemoteCommand) {
        synchronized(writeLock) {
            val currentWriter = writer ?: return
            try {
                currentWriter.write(command.toJson())
                currentWriter.newLine()
                currentWriter.flush()
            } catch (e: Exception) {
                Log.w(TAG, "Write error: ${e.message}")
            }
        }
    }

    private fun closeActiveSocket() {
        heartbeatJob?.cancel()
        heartbeatJob = null
        readJob?.cancel()
        readJob = null
        synchronized(writeLock) {
            try {
                writer?.close()
            } catch (_: Exception) {
            }
            writer = null
        }
        try {
            activeSocket?.close()
        } catch (_: Exception) {
        }
        activeSocket = null
    }

    fun disconnectClient() {
        closeActiveSocket()
    }

    fun stopAll() {
        closeActiveSocket()
        acceptJob?.cancel()
        acceptJob = null
        try {
            serverSocket?.close()
        } catch (_: Exception) {
        }
        serverSocket = null
    }

    companion object {
        private const val TAG = "RemoteTransport"

        fun getLocalIpv4Address(): String {
            return try {
                val interfaces = NetworkInterface.getNetworkInterfaces() ?: return "127.0.0.1"
                val candidates = mutableListOf<String>()
                while (interfaces.hasMoreElements()) {
                    val netIf = interfaces.nextElement()
                    if (!netIf.isUp || netIf.isLoopback) continue
                    val addresses = netIf.inetAddresses
                    while (addresses.hasMoreElements()) {
                        val addr = addresses.nextElement()
                        if (addr is Inet4Address && !addr.isLoopbackAddress && !addr.isLinkLocalAddress) {
                            val host = addr.hostAddress ?: continue
                            if (netIf.name.startsWith("wlan") || netIf.name.startsWith("eth")) {
                                return host
                            }
                            candidates.add(host)
                        }
                    }
                }
                candidates.firstOrNull() ?: "127.0.0.1"
            } catch (_: Exception) {
                "127.0.0.1"
            }
        }

        fun isValidIpv4(ip: String): Boolean {
            val parts = ip.trim().split(".")
            if (parts.size != 4) return false
            return parts.all { part ->
                val num = part.toIntOrNull() ?: return false
                num in 0..255
            }
        }
    }
}
