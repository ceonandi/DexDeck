package com.dexdeck.app.host

import android.util.Log
import com.dexdeck.app.protocol.ControlCommand
import com.dexdeck.app.protocol.TelemetryPayload
import com.dexdeck.app.protocol.WsEnvelope
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import org.java_websocket.WebSocket
import org.java_websocket.handshake.ClientHandshake
import org.java_websocket.server.WebSocketServer
import java.net.InetSocketAddress
import java.nio.ByteBuffer
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicInteger

class HostWebSocketServer(
    port: Int,
    private val expectedToken: String,
    private val onCommand: (ControlCommand) -> Unit,
    private val onClientCountChanged: (Int) -> Unit
) : WebSocketServer(InetSocketAddress("0.0.0.0", port)) {

    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
        classDiscriminator = "type"
    }

    private val clients = ConcurrentHashMap.newKeySet<WebSocket>()
    private val clientCount = AtomicInteger(0)

    init {
        isReuseAddr = true
        connectionLostTimeout = 30
    }

    override fun onOpen(conn: WebSocket?, handshake: ClientHandshake?) {
        if (conn == null) return
        clients.add(conn)
        val count = clientCount.incrementAndGet()
        onClientCountChanged(count)
        Log.i(TAG, "Client connected: ${conn.remoteSocketAddress}, total=$count")
    }

    override fun onClose(conn: WebSocket?, code: Int, reason: String?, remote: Boolean) {
        if (conn == null) return
        clients.remove(conn)
        val count = clientCount.decrementAndGet().coerceAtLeast(0)
        onClientCountChanged(count)
        Log.i(TAG, "Client disconnected: code=$code reason=$reason, total=$count")
    }

    override fun onMessage(conn: WebSocket?, message: String?) {
        if (conn == null || message.isNullOrBlank()) return
        try {
            val envelope = json.decodeFromString<WsEnvelope>(message)
            when (envelope) {
                is WsEnvelope.Command -> {
                    val cmd = envelope.payload
                    if (cmd.token != expectedToken) {
                        sendTo(conn, WsEnvelope.Error("Invalid PIN / token"))
                        return
                    }
                    onCommand(cmd)
                    sendTo(conn, WsEnvelope.Ack(ok = true, message = cmd.action.name))
                }
                else -> {
                    // Client should only send commands
                }
            }
        } catch (e: Exception) {
            Log.w(TAG, "Failed to parse message: ${e.message}")
            sendTo(conn, WsEnvelope.Error("Malformed message"))
        }
    }

    override fun onMessage(conn: WebSocket?, message: ByteBuffer?) {
        // ignore binary
    }

    override fun onError(conn: WebSocket?, ex: Exception?) {
        Log.e(TAG, "WebSocket error: ${ex?.message}", ex)
    }

    override fun onStart() {
        Log.i(TAG, "WebSocket server started on 0.0.0.0:$port")
    }

    fun broadcastTelemetry(payload: TelemetryPayload) {
        val envelope = WsEnvelope.Telemetry(payload)
        val text = json.encodeToString(envelope)
        val snapshot = clients.toList()
        for (c in snapshot) {
            if (c.isOpen) {
                try {
                    c.send(text)
                } catch (_: Exception) {
                }
            }
        }
    }

    private fun sendTo(conn: WebSocket, envelope: WsEnvelope) {
        try {
            if (conn.isOpen) {
                conn.send(json.encodeToString(envelope))
            }
        } catch (_: Exception) {
        }
    }

    fun connectedCount(): Int = clientCount.get()

    companion object {
        private const val TAG = "DexDeckWsServer"
    }
}
