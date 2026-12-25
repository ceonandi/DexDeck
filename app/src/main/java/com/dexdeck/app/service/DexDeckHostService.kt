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
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class DexDeckHostService : Service() {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var server: HostWebSocketServer? = null
    private var telemetryJob: Job? = null
    private var startJob: Job? = null
    private lateinit var collector: TelemetryCollector
    private lateinit var executor: CommandExecutor
    private lateinit var prefs: AppPreferences

    @Volatile
    private var connectedClients = 0

    override fun onCreate() {
        super.onCreate()
        try {
            prefs = AppPreferences(applicationContext)
            collector = TelemetryCollector(applicationContext)
            executor = CommandExecutor(applicationContext)
            instance = this
        } catch (e: Exception) {
            Log.e(TAG, "onCreate failed", e)
        }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_STOP -> {
                startJob?.cancel()
                stopServer()
                stopSelf()
                return START_NOT_STICKY
            }
            else -> {
                // Must call startForeground quickly (within ~5s) on the main thread
                try {
                    startForegroundWithNotification()
                } catch (e: Exception) {
                    Log.e(TAG, "startForeground failed", e)
                    try {
                        // Last resort: plain notification without type
                        val n = NotificationCompat.Builder(this, CHANNEL_ID)
                            .setContentTitle("DeXDeck Host")
                            .setContentText("Starting…")
                            .setSmallIcon(R.drawable.ic_stat_host)
                            .setOngoing(true)
                            .build()
                        startForeground(NOTIFICATION_ID, n)
                    } catch (e2: Exception) {
                        Log.e(TAG, "Fallback startForeground failed", e2)
                        stopSelf()
                        return START_NOT_STICKY
                    }
                }

                // Never block the main thread (runBlocking was crashing Start Server)
                startJob?.cancel()
                startJob = scope.launch {
                    try {
                        val pin = withContext(Dispatchers.IO) {
                            try {
                                prefs.ensurePin()
                            } catch (e: Exception) {
                                Log.e(TAG, "ensurePin failed", e)
                                "0000"
                            }
                        }
                        withContext(Dispatchers.IO) {
                            startServer(pin)
                        }
                    } catch (e: Exception) {
                        Log.e(TAG, "startServer failed", e)
                        stopSelf()
                    }
                }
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
        val notification = buildNotification(
            getString(R.string.host_notification_text),
            pending
        )

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            try {
                startForeground(
                    NOTIFICATION_ID,
                    notification,
                    ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC
                )
                return
            } catch (e: Exception) {
                Log.w(TAG, "Typed startForeground failed", e)
            }
        }
        startForeground(NOTIFICATION_ID, notification)
    }

    private fun buildNotification(text: String, pending: PendingIntent? = null): Notification {
        val builder = NotificationCompat.Builder(this, CHANNEL_ID)
            .setContentTitle(getString(R.string.host_notification_title))
            .setContentText(text)
            .setSmallIcon(R.drawable.ic_stat_host)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setCategory(Notification.CATEGORY_SERVICE)
            .setPriority(NotificationCompat.PRIORITY_LOW)
        if (pending != null) builder.setContentIntent(pending)
        return builder.build()
    }

    private fun createChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                getString(R.string.host_notification_channel),
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = "DeXDeck Host WebSocket server"
                setShowBadge(false)
            }
            getSystemService(NotificationManager::class.java).createNotificationChannel(channel)
        }
    }

    private fun startServer(pin: String) {
        synchronized(this) {
            if (server != null) return

            try {
                collector.start()
            } catch (e: Exception) {
                Log.e(TAG, "TelemetryCollector.start failed", e)
            }

            val ws = HostWebSocketServer(
                port = PORT,
                expectedToken = pin,
                onCommand = { cmd ->
                    try {
                        val ok = executor.execute(cmd)
                        Log.i(TAG, "Command ${cmd.action} executed=$ok")
                        if (!ok && executor.lastError != null) {
                            // Surface a11y / gesture failures to the client
                            try {
                                // Find the connection that sent this? We don't have it here.
                                // Broadcast a simple error via telemetry or just log for now.
                            } catch (_: Exception) {}
                        }
                        collector.refresh(
                            includeApps = cmd.action == ControlAction.REFRESH_STATE ||
                                cmd.action == ControlAction.LAUNCH_APP
                        )
                        server?.broadcastTelemetry(collector.telemetry.value)
                    } catch (e: Exception) {
                        Log.e(TAG, "Command handling failed", e)
                    }
                },
                onClientCountChanged = { count ->
                    connectedClients = count
                    try {
                        updateNotification(count)
                    } catch (_: Exception) {
                    }
                }
            )

            try {
                ws.start()
                server = ws
                scope.launch(Dispatchers.IO) {
                    try {
                        prefs.setServerRunning(true)
                    } catch (_: Exception) {
                    }
                }
                telemetryJob?.cancel()
                telemetryJob = scope.launch(Dispatchers.IO) {
                    while (isActive) {
                        try {
                            collector.refresh(includeApps = false)
                            server?.broadcastTelemetry(collector.telemetry.value)
                        } catch (e: Exception) {
                            Log.w(TAG, "Telemetry tick failed", e)
                        }
                        delay(2000L)
                    }
                }
                try {
                    collector.refresh(includeApps = true)
                    ws.broadcastTelemetry(collector.telemetry.value)
                } catch (_: Exception) {
                }
                Log.i(TAG, "Server started on port $PORT pin=$pin")
            } catch (e: Exception) {
                Log.e(TAG, "Failed to start WS server", e)
                try {
                    collector.stop()
                } catch (_: Exception) {
                }
                server = null
                throw e
            }
        }
    }

    private fun stopServer() {
        telemetryJob?.cancel()
        telemetryJob = null
        synchronized(this) {
            try {
                server?.stop(1000)
            } catch (_: Exception) {
            }
            server = null
        }
        try {
            collector.stop()
        } catch (_: Exception) {
        }
        scope.launch(Dispatchers.IO) {
            try {
                prefs.setServerRunning(false)
            } catch (_: Exception) {
            }
        }
        connectedClients = 0
    }

    private fun updateNotification(clientCount: Int) {
        val text = if (clientCount > 0) {
            "Connected clients: $clientCount"
        } else {
            getString(R.string.host_notification_text)
        }
        getSystemService(NotificationManager::class.java)
            .notify(NOTIFICATION_ID, buildNotification(text))
    }

    override fun onDestroy() {
        startJob?.cancel()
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
