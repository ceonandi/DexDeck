package com.dexdeck.app.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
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

    var showConnect by remember {
        mutableStateOf(conn == ConnectionState.DISCONNECTED && savedIp.isBlank())
    }
    var showSettings by remember { mutableStateOf(false) }

    LaunchedEffect(savedIp, savedPort, savedPin) {
        if (savedIp.isNotBlank() && conn == ConnectionState.DISCONNECTED) {
            vm.connectClient(savedIp, savedPort, savedPin.ifBlank { "0000" })
            showConnect = false
        }
    }

    if (showSettings) {
        SettingsOverlay(
            currentMode = AppMode.CLIENT,
            onSwitchMode = { vm.setMode(it); showSettings = false },
            onClose = { showSettings = false }
        )
        return
    }

    if (showConnect || (conn == ConnectionState.DISCONNECTED && savedIp.isBlank())) {
        ConnectionScreen(
            initialIp = savedIp,
            initialPort = savedPort.toString(),
            initialPin = savedPin,
            error = error,
            onConnect = { ip, port, pin ->
                vm.connectClient(ip, port, pin)
                showConnect = false
            },
            onBack = { showSettings = true }
        )
        return
    }

    var now by remember { mutableStateOf(System.currentTimeMillis()) }
    LaunchedEffect(Unit) {
        while (true) {
            now = System.currentTimeMillis()
            delay(1000)
        }
    }
    val timeStr = remember(now) {
        SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date(now))
    }
    val dateStr = remember(now) {
        SimpleDateFormat("EEEE, MMM d", Locale.getDefault()).format(Date(now))
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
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
                fontSize = 12.sp
            )
            Spacer(Modifier.weight(1f))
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
            Spacer(Modifier.width(12.dp))
            Text(timeStr, color = TextSecondary, fontSize = 13.sp)
            IconButton(onClick = { showSettings = true }) {
                Icon(Icons.Default.Settings, null, tint = TextSecondary)
            }
            IconButton(onClick = { showConnect = true }) {
                Icon(Icons.Default.SettingsSuggest, null, tint = TextSecondary)
            }
        }

        Spacer(Modifier.height(12.dp))

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Column(
                modifier = Modifier
                    .weight(1.1f)
                    .fillMaxHeight(),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                DexCard(modifier = Modifier.fillMaxWidth()) {
                    Text(
                        text = timeStr,
                        color = TextPrimary,
                        fontSize = 56.sp,
                        fontWeight = FontWeight.Light,
                        letterSpacing = (-1).sp
                    )
                    Text(dateStr, color = TextSecondary, fontSize = 15.sp)
                }

                DexCard(modifier = Modifier.fillMaxWidth().weight(1f)) {
                    SectionLabel("Now Playing")
                    Spacer(Modifier.height(8.dp))
                    Text(
                        text = telemetry.mediaTitle ?: "Nothing playing",
                        color = TextPrimary,
                        fontSize = 18.sp,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = telemetry.mediaArtist ?: "—",
                        color = TextSecondary,
                        fontSize = 14.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(Modifier.height(12.dp))
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        MediaBtn(Icons.Default.SkipPrevious) {
                            vm.sendCommand(ControlAction.MEDIA_PREV)
                        }
                        MediaBtn(
                            if (telemetry.isPlaying) Icons.Default.Pause else Icons.Default.PlayArrow,
                            large = true
                        ) {
                            vm.sendCommand(ControlAction.MEDIA_PLAY_PAUSE)
                        }
                        MediaBtn(Icons.Default.SkipNext) {
                            vm.sendCommand(ControlAction.MEDIA_NEXT)
                        }
                    }
                    Spacer(Modifier.height(12.dp))
                    SectionLabel("Volume")
                    Spacer(Modifier.height(4.dp))
                    var sliderVal by remember(telemetry.volumePercent) {
                        mutableFloatStateOf(telemetry.volumePercent.toFloat())
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconButton(onClick = { vm.sendCommand(ControlAction.VOLUME_MUTE) }) {
                            Icon(
                                if (telemetry.isMuted) Icons.Default.VolumeOff else Icons.Default.VolumeUp,
                                null,
                                tint = if (telemetry.isMuted) Danger else Accent
                            )
                        }
                        Slider(
                            value = sliderVal,
                            onValueChange = { sliderVal = it },
                            onValueChangeFinished = {
                                vm.sendCommand(ControlAction.SET_VOLUME, intValue = sliderVal.toInt())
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
                            modifier = Modifier.width(36.dp)
                        )
                    }
                }
            }

            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight(),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                DexCard(modifier = Modifier.fillMaxWidth()) {
                    SectionLabel("DeX Navigation")
                    Spacer(Modifier.height(12.dp))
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
                                        vm.sendCommand(action)
                                    }
                                }
                                repeat(3 - row.size) {
                                    Spacer(Modifier.weight(1f))
                                }
                            }
                        }
                    }
                }

                DexCard(modifier = Modifier.fillMaxWidth().weight(1f)) {
                    SectionLabel("Quick Apps")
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
                                    vm.sendCommand(ControlAction.LAUNCH_APP, stringValue = app.packageName)
                                }
                            }
                        }
                    }
                }
            }
        }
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
        border = androidx.compose.foundation.BorderStroke(1.dp, Border)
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
        border = androidx.compose.foundation.BorderStroke(1.dp, Border)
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
    onConnect: (String, Int, String) -> Unit,
    onBack: () -> Unit
) {
    var ip by remember { mutableStateOf(initialIp) }
    var port by remember { mutableStateOf(initialPort.ifBlank { "8765" }) }
    var pin by remember { mutableStateOf(initialPin) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(32.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text("Connect to Host", color = TextPrimary, fontSize = 26.sp, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(8.dp))
        Text("Enter the DeX tablet local IP and pairing PIN", color = TextSecondary)
        Spacer(Modifier.height(28.dp))

        DexCard(modifier = Modifier.width(420.dp)) {
            OutlinedTextField(
                value = ip,
                onValueChange = { ip = it },
                label = { Text("Host IP") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
                colors = fieldColors()
            )
            Spacer(Modifier.height(12.dp))
            OutlinedTextField(
                value = port,
                onValueChange = { port = it.filter { c -> c.isDigit() }.take(5) },
                label = { Text("Port") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                modifier = Modifier.fillMaxWidth(),
                colors = fieldColors()
            )
            Spacer(Modifier.height(12.dp))
            OutlinedTextField(
                value = pin,
                onValueChange = { if (it.length <= 4 && it.all { c -> c.isDigit() }) pin = it },
                label = { Text("4-digit PIN") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                modifier = Modifier.fillMaxWidth(),
                colors = fieldColors()
            )
            if (!error.isNullOrBlank()) {
                Spacer(Modifier.height(8.dp))
                Text(error, color = Danger, fontSize = 13.sp)
            }
            Spacer(Modifier.height(20.dp))
            Button(
                onClick = {
                    val p = port.toIntOrNull() ?: 8765
                    if (ip.isNotBlank() && pin.length == 4) onConnect(ip.trim(), p, pin)
                },
                enabled = ip.isNotBlank() && pin.length == 4,
                colors = ButtonDefaults.buttonColors(containerColor = Accent),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("Connect", fontWeight = FontWeight.Medium)
            }
            Spacer(Modifier.height(8.dp))
            Button(
                onClick = onBack,
                colors = ButtonDefaults.buttonColors(containerColor = Border),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("Settings / Switch mode")
            }
        }
    }
}

@Composable
private fun fieldColors() = OutlinedTextFieldDefaults.colors(
    focusedBorderColor = Accent,
    unfocusedBorderColor = Border,
    focusedTextColor = TextPrimary,
    unfocusedTextColor = TextPrimary,
    focusedLabelColor = Accent,
    unfocusedLabelColor = TextSecondary,
    cursorColor = Accent
)
