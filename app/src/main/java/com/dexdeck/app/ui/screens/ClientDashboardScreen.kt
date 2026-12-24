package com.dexdeck.app.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Apps
import androidx.compose.material.icons.filled.BatteryChargingFull
import androidx.compose.material.icons.filled.BatteryFull
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.SettingsSuggest
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.SkipPrevious
import androidx.compose.material.icons.filled.ViewCarousel
import androidx.compose.material.icons.filled.VolumeOff
import androidx.compose.material.icons.filled.VolumeUp
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.dexdeck.app.MainViewModel
import com.dexdeck.app.client.ConnectionState
import com.dexdeck.app.data.AppMode
import com.dexdeck.app.protocol.ControlAction
import com.dexdeck.app.ui.components.DexCard
import com.dexdeck.app.ui.components.SectionLabel
import com.dexdeck.app.ui.components.StatusPill
import com.dexdeck.app.ui.theme.Accent
import com.dexdeck.app.ui.theme.Border
import com.dexdeck.app.ui.theme.CardBg
import com.dexdeck.app.ui.theme.Danger
import com.dexdeck.app.ui.theme.Success
import com.dexdeck.app.ui.theme.TextPrimary
import com.dexdeck.app.ui.theme.TextSecondary
import com.dexdeck.app.ui.theme.Warning
import kotlinx.coroutines.delay
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun ClientDashboardScreen(vm: MainViewModel) {
    val conn by vm.connectionState.collectAsState()
    val telemetry by vm.telemetry.collectAsState()
    val savedIp by vm.hostIp.collectAsState()
    val savedPort by vm.hostPort.collectAsState()
    val savedPin by vm.lastPin.collectAsState()
    val error by vm.lastError.collectAsState()

    var showConnect by remember { mutableStateOf(true) }
    var showSettings by remember { mutableStateOf(false) }

    // Auto-hide connect form once linked
    LaunchedEffect(conn) {
        if (conn == ConnectionState.CONNECTED) {
            showConnect = false
        }
    }

    // Optional auto-reconnect if we already have saved host
    LaunchedEffect(savedIp) {
        if (savedIp.isNotBlank() && conn == ConnectionState.DISCONNECTED) {
            try {
                vm.connectClient(savedIp, savedPort, savedPin.ifBlank { "0000" })
            } catch (_: Exception) {
            }
        }
    }

    if (showSettings) {
        SettingsOverlay(
            currentMode = AppMode.CLIENT,
            onSwitchMode = {
                try {
                    vm.setMode(it)
                } catch (_: Exception) {
                }
                showSettings = false
            },
            onClose = { showSettings = false }
        )
        return
    }

    if (showConnect || conn != ConnectionState.CONNECTED) {
        ConnectionScreen(
            initialIp = savedIp,
            initialPort = if (savedPort > 0) savedPort.toString() else "8765",
            initialPin = savedPin,
            error = error,
            connecting = conn == ConnectionState.CONNECTING || conn == ConnectionState.RECONNECTING,
            onConnect = { ip, port, pin ->
                try {
                    vm.connectClient(ip, port, pin)
                } catch (_: Exception) {
                }
            },
            onOpenSettings = { showSettings = true }
        )
        // If connected, user can still leave form next frame via LaunchedEffect
        if (conn != ConnectionState.CONNECTED) return
    }

    var now by remember { mutableStateOf(System.currentTimeMillis()) }
    LaunchedEffect(Unit) {
        while (true) {
            now = System.currentTimeMillis()
            delay(30_000)
        }
    }
    val timeStr = remember(now) {
        SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date(now))
    }
    val dateStr = remember(now) {
        SimpleDateFormat("EEE, MMM d", Locale.getDefault()).format(Date(now))
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            val (statusText, statusColor) = when (conn) {
                ConnectionState.CONNECTED -> "Connected" to Success
                ConnectionState.CONNECTING -> "Connecting…" to Warning
                ConnectionState.RECONNECTING -> "Reconnecting…" to Warning
                ConnectionState.DISCONNECTED -> "Disconnected" to Danger
            }
            StatusPill(text = statusText, color = statusColor)
            Spacer(Modifier.width(10.dp))
            Text(
                text = if (savedIp.isNotBlank()) "$savedIp:$savedPort" else "",
                color = TextSecondary,
                fontSize = 12.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            Icon(
                imageVector = if (telemetry.isCharging) Icons.Default.BatteryChargingFull else Icons.Default.BatteryFull,
                contentDescription = null,
                tint = if (telemetry.batteryPercent < 20) Danger else Success,
                modifier = Modifier.size(18.dp)
            )
            Spacer(Modifier.width(4.dp))
            Text(
                text = "${telemetry.batteryPercent}%",
                color = TextPrimary,
                fontSize = 13.sp,
                fontWeight = FontWeight.Medium
            )
            IconButton(onClick = { showConnect = true }) {
                Icon(Icons.Default.SettingsSuggest, contentDescription = "Reconnect", tint = TextSecondary)
            }
            IconButton(onClick = { showSettings = true }) {
                Icon(Icons.Default.Settings, contentDescription = "Settings", tint = TextSecondary)
            }
        }

        Spacer(Modifier.height(12.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            DexCard(modifier = Modifier.weight(1f)) {
                Text(
                    text = timeStr,
                    color = TextPrimary,
                    fontSize = 48.sp,
                    fontWeight = FontWeight.Light
                )
                Text(dateStr, color = TextSecondary, fontSize = 14.sp)
            }
            DexCard(modifier = Modifier.weight(1.2f)) {
                SectionLabel(text = "Now Playing")
                Spacer(Modifier.height(6.dp))
                Text(
                    text = telemetry.mediaTitle ?: "Nothing playing",
                    color = TextPrimary,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = telemetry.mediaArtist ?: "—",
                    color = TextSecondary,
                    fontSize = 13.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(Modifier.height(10.dp))
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    MediaBtn(Icons.Default.SkipPrevious) {
                        try {
                            vm.sendCommand(ControlAction.MEDIA_PREV)
                        } catch (_: Exception) {
                        }
                    }
                    MediaBtn(
                        if (telemetry.isPlaying) Icons.Default.Pause else Icons.Default.PlayArrow,
                        large = true
                    ) {
                        try {
                            vm.sendCommand(ControlAction.MEDIA_PLAY_PAUSE)
                        } catch (_: Exception) {
                        }
                    }
                    MediaBtn(Icons.Default.SkipNext) {
                        try {
                            vm.sendCommand(ControlAction.MEDIA_NEXT)
                        } catch (_: Exception) {
                        }
                    }
                }
            }
        }

        Spacer(Modifier.height(12.dp))

        DexCard(modifier = Modifier.fillMaxWidth()) {
            SectionLabel(text = "Volume")
            Spacer(Modifier.height(4.dp))
            var sliderVal by remember(telemetry.volumePercent) {
                mutableFloatStateOf(telemetry.volumePercent.toFloat())
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = {
                    try {
                        vm.sendCommand(ControlAction.VOLUME_MUTE)
                    } catch (_: Exception) {
                    }
                }) {
                    Icon(
                        if (telemetry.isMuted) Icons.Default.VolumeOff else Icons.Default.VolumeUp,
                        contentDescription = "Mute",
                        tint = if (telemetry.isMuted) Danger else Accent
                    )
                }
                Slider(
                    value = sliderVal,
                    onValueChange = { sliderVal = it },
                    onValueChangeFinished = {
                        try {
                            vm.sendCommand(ControlAction.SET_VOLUME, intValue = sliderVal.toInt())
                        } catch (_: Exception) {
                        }
                    },
                    valueRange = 0f..100f,
                    modifier = Modifier.weight(1f),
                    colors = SliderDefaults.colors(
                        thumbColor = Accent,
                        activeTrackColor = Accent,
                        inactiveTrackColor = Border
                    )
                )
                Text(
                    text = "${sliderVal.toInt()}%",
                    color = TextSecondary,
                    fontSize = 12.sp,
                    modifier = Modifier.width(40.dp),
                    textAlign = TextAlign.End
                )
            }
        }

        Spacer(Modifier.height(12.dp))

        DexCard(modifier = Modifier.fillMaxWidth()) {
            SectionLabel(text = "DeX Navigation")
            Spacer(Modifier.height(10.dp))
            val navItems = listOf(
                Triple("Home", Icons.Default.Home, ControlAction.GLOBAL_HOME),
                Triple("Back", Icons.AutoMirrored.Filled.ArrowBack, ControlAction.GLOBAL_BACK),
                Triple("Recents", Icons.Default.ViewCarousel, ControlAction.GLOBAL_RECENTS),
                Triple("Notifs", Icons.Default.Notifications, ControlAction.GLOBAL_NOTIFICATIONS),
                Triple("QS", Icons.Default.SettingsSuggest, ControlAction.GLOBAL_QUICK_SETTINGS),
                Triple("Lock", Icons.Default.Lock, ControlAction.LOCK_SCREEN)
            )
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                navItems.chunked(3).forEach { row ->
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        row.forEach { (label, icon, action) ->
                            NavButton(
                                label = label,
                                icon = icon,
                                modifier = Modifier.weight(1f)
                            ) {
                                try {
                                    vm.sendCommand(action)
                                } catch (_: Exception) {
                                }
                            }
                        }
                        repeat(3 - row.size) { Spacer(Modifier.weight(1f)) }
                    }
                }
            }
        }

        Spacer(Modifier.height(12.dp))

        DexCard(modifier = Modifier.fillMaxWidth()) {
            SectionLabel(text = "Quick Apps")
            Spacer(Modifier.height(10.dp))
            if (telemetry.installedApps.isEmpty()) {
                Text(
                    text = if (conn == ConnectionState.CONNECTED) "No apps received yet" else "Connect to load apps",
                    color = TextSecondary,
                    fontSize = 13.sp
                )
            } else {
                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    contentPadding = PaddingValues(end = 8.dp)
                ) {
                    items(telemetry.installedApps, key = { it.packageName }) { app ->
                        AppChip(label = app.label) {
                            try {
                                vm.sendCommand(ControlAction.LAUNCH_APP, stringValue = app.packageName)
                            } catch (_: Exception) {
                            }
                        }
                    }
                }
            }
        }

        Spacer(Modifier.height(16.dp))
    }
}

@Composable
private fun MediaBtn(icon: ImageVector, large: Boolean = false, onClick: () -> Unit) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(12.dp),
        color = if (large) Accent else CardBg,
        modifier = Modifier.size(if (large) 52.dp else 44.dp)
    ) {
        Box(contentAlignment = Alignment.Center) {
            Icon(
                icon,
                contentDescription = null,
                tint = if (large) TextPrimary else Accent,
                modifier = Modifier.size(if (large) 28.dp else 22.dp)
            )
        }
    }
}

@Composable
private fun NavButton(
    label: String,
    icon: ImageVector,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(12.dp),
        color = CardBg,
        modifier = modifier.height(64.dp),
        border = BorderStroke(1.dp, Border)
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
            modifier = Modifier.fillMaxSize()
        ) {
            Icon(icon, null, tint = Accent, modifier = Modifier.size(22.dp))
            Spacer(Modifier.height(4.dp))
            Text(label, color = TextSecondary, fontSize = 11.sp)
        }
    }
}

@Composable
private fun AppChip(label: String, onClick: () -> Unit) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(12.dp),
        color = CardBg,
        border = BorderStroke(1.dp, Border)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)
        ) {
            Icon(Icons.Default.Apps, null, tint = Accent, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(8.dp))
            Text(
                text = label,
                color = TextPrimary,
                fontSize = 13.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
fun ConnectionScreen(
    initialIp: String,
    initialPort: String,
    initialPin: String,
    error: String?,
    connecting: Boolean,
    onConnect: (String, Int, String) -> Unit,
    onOpenSettings: () -> Unit
) {
    var ip by remember { mutableStateOf(initialIp) }
    var port by remember { mutableStateOf(initialPort.ifBlank { "8765" }) }
    var pin by remember { mutableStateOf(initialPin) }

    val fieldColors = OutlinedTextFieldDefaults.colors(
        focusedBorderColor = Accent,
        unfocusedBorderColor = Border,
        focusedTextColor = TextPrimary,
        unfocusedTextColor = TextPrimary,
        focusedLabelColor = Accent,
        unfocusedLabelColor = TextSecondary,
        cursorColor = Accent,
        focusedContainerColor = CardBg,
        unfocusedContainerColor = CardBg
    )

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 24.dp, vertical = 20.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Spacer(Modifier.height(12.dp))
        Text(
            text = "Connect to Host",
            color = TextPrimary,
            fontSize = 24.sp,
            fontWeight = FontWeight.Bold
        )
        Spacer(Modifier.height(6.dp))
        Text(
            text = "Enter the DeX tablet local IP and pairing PIN",
            color = TextSecondary,
            fontSize = 14.sp,
            textAlign = TextAlign.Center
        )
        Spacer(Modifier.height(20.dp))

        Column(
            modifier = Modifier
                .widthIn(max = 480.dp)
                .fillMaxWidth()
                .padding(16.dp)
        ) {
            OutlinedTextField(
                value = ip,
                onValueChange = { ip = it.trim() },
                label = { Text("Host IP") },
                placeholder = { Text("192.168.1.10") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
                colors = fieldColors
            )
            Spacer(Modifier.height(12.dp))
            OutlinedTextField(
                value = port,
                onValueChange = { port = it.filter { c -> c.isDigit() }.take(5) },
                label = { Text("Port") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                modifier = Modifier.fillMaxWidth(),
                colors = fieldColors
            )
            Spacer(Modifier.height(12.dp))
            OutlinedTextField(
                value = pin,
                onValueChange = { if (it.length <= 4 && it.all { c -> c.isDigit() }) pin = it },
                label = { Text("PIN") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                modifier = Modifier.fillMaxWidth(),
                colors = fieldColors
            )

            if (!error.isNullOrBlank()) {
                Spacer(Modifier.height(10.dp))
                Text(text = error, color = Danger, fontSize = 13.sp)
            }

            Spacer(Modifier.height(18.dp))

            Button(
                onClick = {
                    val p = port.toIntOrNull() ?: 8765
                    if (ip.isNotBlank()) onConnect(ip, p, pin.ifBlank { "0000" })
                },
                enabled = !connecting && ip.isNotBlank(),
                colors = ButtonDefaults.buttonColors(containerColor = Accent),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
            ) {
                Text(
                    text = if (connecting) "Connecting…" else "Connect",
                    fontSize = 16.sp,
                    fontWeight = FontWeight.SemiBold
                )
            }

            Spacer(Modifier.height(10.dp))

            OutlinedButton(
                onClick = onOpenSettings,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
            ) {
                Text("Settings / Switch mode")
            }
        }

        Spacer(Modifier.height(24.dp))
    }
}
