package com.example.network

import android.content.Context
import android.net.Uri
import android.util.Log
import java.io.File
import java.io.InputStream
import java.io.OutputStream
import java.net.Socket
import java.nio.charset.StandardCharsets

/**
 * Handles fast bidirectional file sharing between Android and Screencast Studio Client over TCP.
 */
class FileTransferWorker(private val context: Context) {

    fun sendFile(socket: Socket, uri: Uri, customName: String? = null) {
        try {
            val resolver = context.contentResolver
            val fileName = customName ?: queryFileName(uri) ?: "StreamSync_File.dat"
            val inputStream = resolver.openInputStream(uri) ?: return
            val fileBytes = inputStream.readBytes()
            inputStream.close()

            val nameBytes = fileName.toByteArray(StandardCharsets.UTF_8)
            val totalLen = 4 + nameBytes.size + fileBytes.size
            val packet = ByteArray(8 + totalLen)

            // Type 3 = File transfer packet
            packet[0] = 0; packet[1] = 0; packet[2] = 0; packet[3] = 3
            // Length
            packet[4] = (totalLen shr 24).toByte()
            packet[5] = (totalLen shr 16).toByte()
            packet[6] = (totalLen shr 8).toByte()
            packet[7] = totalLen.toByte()

            // NameLen
            packet[8] = (nameBytes.size shr 24).toByte()
            packet[9] = (nameBytes.size shr 16).toByte()
            packet[10] = (nameBytes.size shr 8).toByte()
            packet[11] = nameBytes.size.toByte()

            System.arraycopy(nameBytes, 0, packet, 12, nameBytes.size)
            System.arraycopy(fileBytes, 0, packet, 12 + nameBytes.size, fileBytes.size)

            val out: OutputStream = socket.getOutputStream()
            synchronized(out) {
                out.write(packet, 0, packet.size)
                out.flush()
            }
            Log.d(TAG, "File sent successfully: $fileName (${fileBytes.size} bytes)")
        } catch (e: Exception) {
            Log.e(TAG, "Error sending file: ${e.message}")
        }
    }

    private fun queryFileName(uri: Uri): String? {
        var name: String? = null
        try {
            val cursor = context.contentResolver.query(uri, null, null, null, null)
            cursor?.use {
                if (it.moveToFirst()) {
                    val idx = it.getColumnIndex(android.provider.OpenableColumns.DISPLAY_NAME)
                    if (idx >= 0) name = it.getString(idx)
                }
            }
        } catch (_: Exception) {
        }
        return name ?: uri.lastPathSegment
    }

    companion object {
        private const val TAG = "FileTransferWorker"
    }
}
