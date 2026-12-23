package com.dexdeck.app.service

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import android.util.Log
import androidx.core.app.NotificationCompat
import com.dexdeck.app.MainActivity
import com.dexdeck.app.R
import com.dexdeck.app.data.AppPreferences
import com.dexdeck.app.host.CommandExecutor
import com.dexdeck.app.host.HostWebSocketServer
import com.dexdeck.app.host.TelemetryCollector
import com.dexdeck.app.protocol.ControlAction
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking

class DexDeckHostService : Service() {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private var server: HostWebSocketServer? = null
    private var telemetryJob: Job? = null
    private lateinit var collector: TelemetryCollector
    private lateinit var executor: CommandExecutor
    private lateinit var prefs: AppPreferences

    @Volatile
    private var connectedClients = 0

    override fun onCreate() {
        super.onCreate()
        prefs = AppPreferences(applicationContext)
        collector = TelemetryCollector(applicationContext)
        executor = CommandExecutor(applicationContext)
        instance = this
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_STOP -> {
                stopServer()
                stopSelf()
                return START_NOT_STICKY
            }
            else -> {
                startForegroundWithNotification()
                startServer()
            }
        }
        return START_STICKY
    }

    private fun startForegroundWithNotification() {
        createChannel()
        val pending = PendingIntent.getActivity(
            this, 0,
            Intent(this, MainActivity::class.java),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val notification: Notification = NotificationCompat.Builder(this, CHANNEL_ID)
            .setContentTitle(getString(R.string.host_notification_title))
            .setContentText(getString(R.string.host_notification_text))
            .setSmallIcon(R.drawable.ic_launcher)
            .setContentIntent(pending)
            .setOngoing(true)
            .setCategory(Notification.CATEGORY_SERVICE)
            .build()

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            startForeground(NOTIFICATION_ID, notification, ServiceInfo.FOREGROUND_SERVICE_TYPE_CONNECTED_DEVICE)
        } else {
            startForeground(NOTIFICATION_ID, notification)
        }
    }

    private fun createChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                getString(R.string.host_notification_channel),
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = "DeXDeck Host WebSocket server"
            }
            val nm = getSystemService(NotificationManager::class.java)
            nm.createNotificationChannel(channel)
        }
    }

    private fun startServer() {
        if (server != null) return
        val pin = runBlocking { prefs.pinFlow.first() }
        collector.start()

        val ws = HostWebSocketServer(
            port = PORT,
            expectedToken = pin,
            onCommand = { cmd ->
                val ok = executor.execute(cmd)
                Log.i(TAG, "Command ${cmd.action} executed=$ok")
                collector.refresh(includeApps = cmd.action == ControlAction.REFRESH_STATE || cmd.action == ControlAction.LAUNCH_APP)
                server?.broadcastTelemetry(collector.telemetry.value)
            },
            onClientCountChanged = { count ->
                connectedClients = count
                updateNotification(count)
            }
        )
        try {
            ws.start()
            server = ws
            scope.launch { prefs.setServerRunning(true) }
            telemetryJob = scope.launch {
                while (isActive) {
                    collector.refresh(includeApps = false)
                    server?.broadcastTelemetry(collector.telemetry.value)
                    delay(2000L)
                }
            }
            collector.refresh(includeApps = true)
            ws.broadcastTelemetry(collector.telemetry.value)
        } catch (e: Exception) {
            Log.e(TAG, "Failed to start WS server", e)
            stopSelf()
        }
    }

    private fun stopServer() {
        telemetryJob?.cancel()
        telemetryJob = null
        try {
            server?.stop(1000)
        } catch (_: Exception) {
        }
        server = null
        collector.stop()
        scope.launch { prefs.setServerRunning(false) }
        connectedClients = 0
    }

    private fun updateNotification(clientCount: Int) {
        val text = if (clientCount > 0) {
            "Connected clients: $clientCount"
        } else {
            getString(R.string.host_notification_text)
        }
        val notification = NotificationCompat.Builder(this, CHANNEL_ID)
            .setContentTitle(getString(R.string.host_notification_title))
            .setContentText(text)
            .setSmallIcon(R.drawable.ic_launcher)
            .setOngoing(true)
            .build()
        val nm = getSystemService(NotificationManager::class.java)
        nm.notify(NOTIFICATION_ID, notification)
    }

    override fun onDestroy() {
        stopServer()
        scope.cancel()
        if (instance === this) instance = null
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    fun getConnectedClients(): Int = connectedClients
    fun isServerRunning(): Boolean = server != null

    companion object {
        private const val TAG = "DexDeckHostService"
        const val PORT = 8765
        private const val CHANNEL_ID = "dexdeck_host"
        private const val NOTIFICATION_ID = 1001
        const val ACTION_STOP = "com.dexdeck.app.STOP_HOST"

        @Volatile
        var instance: DexDeckHostService? = null
            private set
    }
}
