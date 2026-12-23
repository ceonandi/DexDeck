package com.dexdeck.app.client

import android.util.Log
import com.dexdeck.app.protocol.ControlCommand
import com.dexdeck.app.protocol.TelemetryPayload
import com.dexdeck.app.protocol.WsEnvelope
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import okhttp3.WebSocket
import okhttp3.WebSocketListener
import okio.ByteString
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean

enum class ConnectionState {
    DISCONNECTED, CONNECTING, CONNECTED, RECONNECTING
}

class ClientWebSocket(
    private val scope: CoroutineScope
) {
    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
        classDiscriminator = "type"
    }

    private val client = OkHttpClient.Builder()
        .readTimeout(0, TimeUnit.MILLISECONDS)
        .pingInterval(20, TimeUnit.SECONDS)
        .retryOnConnectionFailure(true)
        .build()

    private var webSocket: WebSocket? = null
    private var reconnectJob: Job? = null
    private val intentionalClose = AtomicBoolean(false)

    private var hostIp: String = ""
    private var hostPort: Int = 8765
    private var token: String = ""

    private val _state = MutableStateFlow(ConnectionState.DISCONNECTED)
    val state: StateFlow<ConnectionState> = _state.asStateFlow()

    private val _telemetry = MutableStateFlow(TelemetryPayload())
    val telemetry: StateFlow<TelemetryPayload> = _telemetry.asStateFlow()

    private val _lastError = MutableStateFlow<String?>(null)
    val lastError: StateFlow<String?> = _lastError.asStateFlow()

    fun connect(ip: String, port: Int, pin: String) {
        hostIp = ip.trim()
        hostPort = port
        token = pin
        intentionalClose.set(false)
        reconnectJob?.cancel()
        doConnect()
    }

    fun disconnect() {
        intentionalClose.set(true)
        reconnectJob?.cancel()
        reconnectJob = null
        webSocket?.close(1000, "Client disconnect")
        webSocket = null
        _state.value = ConnectionState.DISCONNECTED
    }

    fun sendCommand(action: com.dexdeck.app.protocol.ControlAction, intValue: Int? = null, stringValue: String? = null) {
        val cmd = ControlCommand(
            action = action,
            intValue = intValue,
            stringValue = stringValue,
            token = token
        )
        val envelope = WsEnvelope.Command(cmd)
        val text = json.encodeToString(envelope)
        val ws = webSocket
        if (ws != null && _state.value == ConnectionState.CONNECTED) {
            ws.send(text)
        }
    }

    private fun doConnect() {
        if (hostIp.isBlank()) {
            _lastError.value = "Host IP is empty"
            _state.value = ConnectionState.DISCONNECTED
            return
        }
        _state.value = if (_state.value == ConnectionState.DISCONNECTED) {
            ConnectionState.CONNECTING
        } else {
            ConnectionState.RECONNECTING
        }
        webSocket?.cancel()
        val url = "ws://$hostIp:$hostPort"
        val request = Request.Builder().url(url).build()
        webSocket = client.newWebSocket(request, listener)
    }

    private fun scheduleReconnect() {
        if (intentionalClose.get()) return
        reconnectJob?.cancel()
        reconnectJob = scope.launch(Dispatchers.IO) {
            var attempt = 0
            while (isActive && !intentionalClose.get()) {
                attempt++
                val delayMs = (1000L * (1 shl (attempt - 1).coerceAtMost(5))).coerceAtMost(30_000L)
                _state.value = ConnectionState.RECONNECTING
                delay(delayMs)
                if (intentionalClose.get()) break
                Log.i(TAG, "Reconnect attempt $attempt")
                doConnect()
                delay(3000L)
                if (_state.value == ConnectionState.CONNECTED) break
            }
        }
    }

    private val listener = object : WebSocketListener() {
        override fun onOpen(webSocket: WebSocket, response: Response) {
            Log.i(TAG, "Connected to host")
            _state.value = ConnectionState.CONNECTED
            _lastError.value = null
            reconnectJob?.cancel()
            sendCommand(com.dexdeck.app.protocol.ControlAction.REFRESH_STATE)
        }

        override fun onMessage(webSocket: WebSocket, text: String) {
            try {
                when (val envelope = json.decodeFromString<WsEnvelope>(text)) {
                    is WsEnvelope.Telemetry -> _telemetry.value = envelope.payload
                    is WsEnvelope.Ack -> Log.d(TAG, "Ack: ${envelope.message}")
                    is WsEnvelope.Error -> _lastError.value = envelope.message
                    else -> {}
                }
            } catch (e: Exception) {
                Log.w(TAG, "Parse error: ${e.message}")
            }
        }

        override fun onMessage(webSocket: WebSocket, bytes: ByteString) {}

        override fun onClosing(webSocket: WebSocket, code: Int, reason: String) {
            webSocket.close(1000, null)
        }

        override fun onClosed(webSocket: WebSocket, code: Int, reason: String) {
            Log.i(TAG, "Closed: $code $reason")
            _state.value = ConnectionState.DISCONNECTED
            if (!intentionalClose.get()) scheduleReconnect()
        }

        override fun onFailure(webSocket: WebSocket, t: Throwable, response: Response?) {
            Log.w(TAG, "Failure: ${t.message}")
            _lastError.value = t.message
            _state.value = ConnectionState.DISCONNECTED
            if (!intentionalClose.get()) scheduleReconnect()
        }
    }

    companion object {
        private const val TAG = "DexDeckClientWs"
    }
}
