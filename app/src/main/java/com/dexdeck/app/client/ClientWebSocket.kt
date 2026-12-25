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
import java.net.ConnectException
import java.net.InetSocketAddress
import java.net.Socket
import java.net.SocketTimeoutException
import java.net.UnknownHostException
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicReference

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
        .connectTimeout(10, TimeUnit.SECONDS)
        .readTimeout(0, TimeUnit.MILLISECONDS)
        .writeTimeout(10, TimeUnit.SECONDS)
        .pingInterval(20, TimeUnit.SECONDS)
        .retryOnConnectionFailure(true)
        .build()

    private val webSocketRef = AtomicReference<WebSocket?>(null)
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
        val parsed = parseHostAndPort(ip, port)
        if (parsed == null) {
            _lastError.value = "Invalid IP. Use full address like 192.168.1.10"
            _state.value = ConnectionState.DISCONNECTED
            return
        }
        hostIp = parsed.first
        hostPort = parsed.second
        token = pin.trim()
        intentionalClose.set(false)
        reconnectJob?.cancel()
        doConnect()
    }

    private fun parseHostAndPort(raw: String, defaultPort: Int): Pair<String, Int>? {
        var s = raw.trim()
            .replace('\u3002', '.')
            .replace('\uFF0E', '.')
            .replace(',', '.')
            .removePrefix("ws://")
            .removePrefix("wss://")
            .removePrefix("http://")
            .removePrefix("https://")
        s = s.substringBefore("/").trim()

        var port = defaultPort.coerceIn(1, 65535)

        // ip:port
        val withPort = Regex("""^(\d{1,3}(?:\.\d{1,3}){3}):(\d{1,5})$""").matchEntire(s)
        if (withPort != null) {
            s = withPort.groupValues[1]
            port = withPort.groupValues[2].toIntOrNull()?.coerceIn(1, 65535) ?: defaultPort
        }

        s = s.filter { it.isDigit() || it == '.' }

        val ipv4 = Regex("""^(\d{1,3})\.(\d{1,3})\.(\d{1,3})\.(\d{1,3})$""").matchEntire(s)
            ?: return null
        val octets = listOf(
            ipv4.groupValues[1].toIntOrNull() ?: return null,
            ipv4.groupValues[2].toIntOrNull() ?: return null,
            ipv4.groupValues[3].toIntOrNull() ?: return null,
            ipv4.groupValues[4].toIntOrNull() ?: return null
        )
        if (octets.any { it !in 0..255 }) return null
        if (octets.all { it == 0 }) return null

        return s to port
    }

    fun disconnect() {
        intentionalClose.set(true)
        reconnectJob?.cancel()
        reconnectJob = null
        webSocketRef.getAndSet(null)?.close(1000, "Client disconnect")
        _state.value = ConnectionState.DISCONNECTED
    }

    fun sendCommand(
        action: com.dexdeck.app.protocol.ControlAction,
        intValue: Int? = null,
        stringValue: String? = null
    ) {
        val cmd = ControlCommand(
            action = action,
            intValue = intValue,
            stringValue = stringValue,
            token = token
        )
        val envelope = WsEnvelope.Command(cmd)
        val text = json.encodeToString(envelope)
        val ws = webSocketRef.get()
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
        _lastError.value = null

        webSocketRef.getAndSet(null)?.cancel()

        // Quick TCP probe first so we fail fast with a clear message
        scope.launch(Dispatchers.IO) {
            val reachable = try {
                Socket().use { sock ->
                    sock.connect(InetSocketAddress(hostIp, hostPort), 4000)
                    true
                }
            } catch (e: Exception) {
                Log.w(TAG, "TCP probe failed: ${e.message}")
                false
            }

            if (!reachable) {
                _lastError.value = "Cannot reach $hostIp:$hostPort. Is the Host server ON? Same Wi-Fi?"
                _state.value = ConnectionState.DISCONNECTED
                if (!intentionalClose.get()) scheduleReconnect()
                return@launch
            }

            val url = "ws://$hostIp:$hostPort"
            Log.i(TAG, "Connecting to $url")
            try {
                val request = Request.Builder().url(url).build()
                val ws = client.newWebSocket(request, listener)
                webSocketRef.set(ws)
            } catch (e: Exception) {
                Log.e(TAG, "newWebSocket failed", e)
                _lastError.value = e.message ?: "Connect failed"
                _state.value = ConnectionState.DISCONNECTED
            }
        }
    }

    private fun scheduleReconnect() {
        if (intentionalClose.get()) return
        reconnectJob?.cancel()
        reconnectJob = scope.launch(Dispatchers.IO) {
            var attempt = 0
            while (isActive && !intentionalClose.get()) {
                attempt++
                val delayMs = (1500L * (1 shl (attempt - 1).coerceAtMost(4))).coerceAtMost(20_000L)
                _state.value = ConnectionState.RECONNECTING
                delay(delayMs)
                if (intentionalClose.get()) break
                Log.i(TAG, "Reconnect attempt $attempt → $hostIp:$hostPort")
                doConnect()
                delay(4000L)
                if (_state.value == ConnectionState.CONNECTED) break
            }
        }
    }

    private fun humanError(t: Throwable): String {
        return when (t) {
            is ConnectException ->
                "Cannot reach $hostIp:$hostPort — is Host server ON and same Wi‑Fi?"
            is SocketTimeoutException ->
                "Timeout to $hostIp:$hostPort — check IP / AP isolation"
            is UnknownHostException ->
                "Unknown host: $hostIp — enter full IP (e.g. 192.168.1.10)"
            else -> t.message ?: t.javaClass.simpleName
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
            if (webSocketRef.compareAndSet(webSocket, null)) {
                _state.value = ConnectionState.DISCONNECTED
                if (!intentionalClose.get()) scheduleReconnect()
            }
        }

        override fun onFailure(webSocket: WebSocket, t: Throwable, response: Response?) {
            Log.w(TAG, "Failure: ${t.message}", t)
            _lastError.value = humanError(t)
            if (webSocketRef.compareAndSet(webSocket, null) || webSocketRef.get() == webSocket) {
                webSocketRef.set(null)
                _state.value = ConnectionState.DISCONNECTED
                if (!intentionalClose.get()) scheduleReconnect()
            }
        }
    }

    companion object {
        private const val TAG = "DexDeckClientWs"
    }
}
