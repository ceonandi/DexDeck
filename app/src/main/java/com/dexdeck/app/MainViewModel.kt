package com.dexdeck.app

import android.app.Application
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import android.text.TextUtils
import androidx.core.app.NotificationManagerCompat
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.dexdeck.app.client.ClientWebSocket
import com.dexdeck.app.client.ConnectionState
import com.dexdeck.app.data.AppMode
import com.dexdeck.app.data.AppPreferences
import com.dexdeck.app.host.NetworkUtils
import com.dexdeck.app.protocol.ControlAction
import com.dexdeck.app.protocol.TelemetryPayload
import com.dexdeck.app.service.DexDeckAccessibilityService
import com.dexdeck.app.service.DexDeckHostService
import com.dexdeck.app.service.DexDeckNotificationListener
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class MainViewModel(application: Application) : AndroidViewModel(application) {

    private val prefs = AppPreferences(application)

    val mode = prefs.modeFlow.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), AppMode.UNSET)
    val pin = prefs.pinFlow.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), "0000")
    val hostIp = prefs.hostIpFlow.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), "")
    val hostPort = prefs.hostPortFlow.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), 8765)
    val lastPin = prefs.lastPinFlow.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), "")
    val serverRunning = prefs.serverRunningFlow.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), false)

    private val clientWs = ClientWebSocket(viewModelScope)
    val connectionState: StateFlow<ConnectionState> = clientWs.state
    val telemetry: StateFlow<TelemetryPayload> = clientWs.telemetry
    val lastError: StateFlow<String?> = clientWs.lastError

    private val _localIp = MutableStateFlow(NetworkUtils.getLocalWifiIpv4() ?: "—")
    val localIp: StateFlow<String> = _localIp.asStateFlow()

    private val _connectedClients = MutableStateFlow(0)
    val connectedClients: StateFlow<Int> = _connectedClients.asStateFlow()

    private val _permAccessibility = MutableStateFlow(false)
    private val _permNotificationListener = MutableStateFlow(false)
    private val _permNotifications = MutableStateFlow(false)
    val permAccessibility: StateFlow<Boolean> = _permAccessibility.asStateFlow()
    val permNotificationListener: StateFlow<Boolean> = _permNotificationListener.asStateFlow()
    val permNotifications: StateFlow<Boolean> = _permNotifications.asStateFlow()

    init {
        refreshPermissions()
        refreshLocalIp()

        // Only poll while in HOST mode; keep interval gentle to avoid UI jank
        viewModelScope.launch {
            mode.collectLatest { current ->
                if (current != AppMode.HOST) {
                    _connectedClients.value = 0
                    return@collectLatest
                }
                var tick = 0
                while (mode.value == AppMode.HOST) {
                    _connectedClients.value =
                        DexDeckHostService.instance?.getConnectedClients() ?: 0
                    // Permissions & IP: every ~15s
                    if (tick % 3 == 0) {
                        refreshPermissions()
                        refreshLocalIp()
                    }
                    tick++
                    delay(5_000)
                }
            }
        }
    }

    fun setMode(m: AppMode) {
        viewModelScope.launch {
            prefs.setMode(m)
            if (m != AppMode.HOST) stopHostService()
            if (m != AppMode.CLIENT) clientWs.disconnect()
        }
    }

    fun setPin(newPin: String) {
        viewModelScope.launch { prefs.setPin(newPin) }
    }

    fun regeneratePin() {
        setPin(AppPreferences.generateDefaultPin())
    }

    fun refreshLocalIp() {
        _localIp.value = NetworkUtils.getLocalWifiIpv4() ?: "—"
    }

    fun startHostService() {
        val ctx = getApplication<Application>()
        val intent = Intent(ctx, DexDeckHostService::class.java)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            ctx.startForegroundService(intent)
        } else {
            ctx.startService(intent)
        }
        viewModelScope.launch { prefs.setServerRunning(true) }
    }

    fun stopHostService() {
        val ctx = getApplication<Application>()
        val intent = Intent(ctx, DexDeckHostService::class.java).apply {
            action = DexDeckHostService.ACTION_STOP
        }
        ctx.startService(intent)
        ctx.stopService(Intent(ctx, DexDeckHostService::class.java))
        viewModelScope.launch { prefs.setServerRunning(false) }
    }

    fun connectClient(ip: String, port: Int, pin: String) {
        viewModelScope.launch {
            prefs.setHostConnection(ip, port, pin)
            clientWs.connect(ip, port, pin)
        }
    }

    fun disconnectClient() {
        clientWs.disconnect()
    }

    fun sendCommand(action: ControlAction, intValue: Int? = null, stringValue: String? = null) {
        clientWs.sendCommand(action, intValue, stringValue)
    }

    fun refreshPermissions() {
        val ctx = getApplication<Application>()
        _permAccessibility.value = isAccessibilityEnabled(ctx)
        _permNotificationListener.value = isNotificationListenerEnabled(ctx)
        _permNotifications.value = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            NotificationManagerCompat.from(ctx).areNotificationsEnabled()
        } else true
    }

    fun openAccessibilitySettings() {
        val ctx = getApplication<Application>()
        val intent = Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        ctx.startActivity(intent)
    }

    fun openNotificationListenerSettings() {
        val ctx = getApplication<Application>()
        val intent = Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        ctx.startActivity(intent)
    }

    fun openNotificationSettings() {
        val ctx = getApplication<Application>()
        val intent = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).apply {
                putExtra(Settings.EXTRA_APP_PACKAGE, ctx.packageName)
            }
        } else {
            Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
                data = Uri.parse("package:${ctx.packageName}")
            }
        }.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        ctx.startActivity(intent)
    }

    private fun isAccessibilityEnabled(context: Context): Boolean {
        if (DexDeckAccessibilityService.isEnabled()) return true
        val expected = ComponentName(context, DexDeckAccessibilityService::class.java).flattenToString()
        val enabled = Settings.Secure.getString(
            context.contentResolver,
            Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES
        ) ?: return false
        val splitter = TextUtils.SimpleStringSplitter(':')
        splitter.setString(enabled)
        while (splitter.hasNext()) {
            if (splitter.next().equals(expected, ignoreCase = true)) return true
        }
        return false
    }

    private fun isNotificationListenerEnabled(context: Context): Boolean {
        if (DexDeckNotificationListener.isEnabled()) return true
        val flat = Settings.Secure.getString(context.contentResolver, "enabled_notification_listeners")
            ?: return false
        val expected = ComponentName(context, DexDeckNotificationListener::class.java).flattenToString()
        return flat.split(':').any { it.equals(expected, ignoreCase = true) }
    }
}
