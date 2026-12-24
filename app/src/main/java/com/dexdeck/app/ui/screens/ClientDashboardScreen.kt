package com.dexdeck.app.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.material.icons.filled.Dialpad
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Keyboard
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Mouse
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.PresentToAll
import androidx.compose.material.icons.filled.QrCodeScanner
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.SettingsSuggest
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.SkipPrevious
import androidx.compose.material.icons.filled.Tv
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
import androidx.compose.ui.graphics.Color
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
import com.dexdeck.app.ui.theme.Bg
import com.dexdeck.app.ui.theme.Border
import com.dexdeck.app.ui.theme.CardBg
import com.dexdeck.app.ui.theme.Danger
import com.dexdeck.app.ui.theme.Success
import com.dexdeck.app.ui.theme.TextPrimary
import com.dexdeck.app.ui.theme.TextSecondary
import com.dexdeck.app.ui.theme.Warning

private enum class ClientPanel {
    MULTIMEDIA, NAV, NUMPAD, PRESENTER, APPS
}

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
    var panel by remember { mutableStateOf(ClientPanel.MULTIMEDIA) }

    LaunchedEffect(conn) {
        if (conn == ConnectionState.CONNECTED) showConnect = false
    }

    if (showSettings) {
        SettingsOverlay(
            currentMode = AppMode.CLIENT,
            onSwitchMode = {
                try { vm.setMode(it) } catch (_: Exception) {}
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
                try { vm.connectClient(ip, port, pin) } catch (_: Exception) {}
            },
            onOpenSettings = { showSettings = true }
        )
        if (conn != ConnectionState.CONNECTED) return
    }

    Row(modifier = Modifier.fillMaxSize().background(Bg)) {
        // Side menu (like the reference controls list)
        Column(
            modifier = Modifier
                .width(200.dp)
                .fillMaxHeight()
                .verticalScroll(rememberScrollState())
                .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Text("Controls", color = TextSecondary, fontSize = 12.sp, modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp))
            SideItem("Multimedia", Icons.Default.Tv, panel == ClientPanel.MULTIMEDIA) { panel = ClientPanel.MULTIMEDIA }
            SideItem("Navigation", Icons.Default.Mouse, panel == ClientPanel.NAV) { panel = ClientPanel.NAV }
            SideItem("Numpad", Icons.Default.Dialpad, panel == ClientPanel.NUMPAD) { panel = ClientPanel.NUMPAD }
            SideItem("Presenter", Icons.Default.PresentToAll, panel == ClientPanel.PRESENTER) { panel = ClientPanel.PRESENTER }
            SideItem("Apps", Icons.Default.Apps, panel == ClientPanel.APPS) { panel = ClientPanel.APPS }
            Spacer(Modifier.height(12.dp))
            Text("System", color = TextSecondary, fontSize = 12.sp, modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp))
            SideItem("Reconnect", Icons.Default.SettingsSuggest, false) { showConnect = true }
            SideItem("Settings", Icons.Default.Settings, false) { showSettings = true }
        }

        Column(
            modifier = Modifier
                .weight(1f)
                .fillMaxHeight()
                .padding(16.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                val (statusText, statusColor) = when (conn) {
                    ConnectionState.CONNECTED -> "Connected" to Success
                    ConnectionState.CONNECTING -> "Connecting…" to Warning
                    ConnectionState.RECONNECTING -> "Reconnecting…" to Warning
                    ConnectionState.DISCONNECTED -> "Disconnected" to Danger
                }
                StatusPill(text = statusText, color = statusColor)
                Spacer(Modifier.width(10.dp))
                Text("$savedIp:$savedPort", color = TextSecondary, fontSize = 12.sp, modifier = Modifier.weight(1f))
                Icon(
                    if (telemetry.isCharging) Icons.Default.BatteryChargingFull else Icons.Default.BatteryFull,
                    null,
                    tint = if (telemetry.batteryPercent < 20) Danger else Success,
                    modifier = Modifier.size(18.dp)
                )
                Text(" ${telemetry.batteryPercent}%", color = TextPrimary, fontSize = 13.sp)
            }

            Spacer(Modifier.height(12.dp))

            when (panel) {
                ClientPanel.MULTIMEDIA -> MultimediaPanel(vm, telemetry)
                ClientPanel.NAV -> NavPanel(vm)
                ClientPanel.NUMPAD -> NumpadPanel(vm)
                ClientPanel.PRESENTER -> PresenterPanel(vm)
                ClientPanel.APPS -> AppsPanel(vm, telemetry, conn)
            }
        }
    }
}

@Composable
private fun SideItem(label: String, icon: ImageVector, selected: Boolean, onClick: () -> Unit) {
    val bg = if (selected) Accent.copy(alpha = 0.25f) else Color.Transparent
    val shape = RoundedCornerShape(24.dp)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(bg, shape)
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(icon, null, tint = if (selected) Accent else TextSecondary, modifier = Modifier.size(20.dp))
        Spacer(Modifier.width(12.dp))
        Text(label, color = if (selected) TextPrimary else TextSecondary, fontSize = 14.sp)
    }
}

@Composable
private fun MultimediaPanel(vm: MainViewModel, telemetry: com.dexdeck.app.protocol.TelemetryPayload) {
    Column(modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        DexCard(modifier = Modifier.fillMaxWidth()) {
            SectionLabel(text = "Now Playing")
            Spacer(Modifier.height(8.dp))
            Text(telemetry.mediaTitle ?: "Nothing playing", color = TextPrimary, fontSize = 18.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(telemetry.mediaArtist ?: "—", color = TextSecondary, fontSize = 14.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Spacer(Modifier.height(14.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
                RoundBtn(Icons.Default.SkipPrevious) { vm.sendCommand(ControlAction.MEDIA_PREV) }
                RoundBtn(if (telemetry.isPlaying) Icons.Default.Pause else Icons.Default.PlayArrow, large = true) {
                    vm.sendCommand(ControlAction.MEDIA_PLAY_PAUSE)
                }
                RoundBtn(Icons.Default.SkipNext) { vm.sendCommand(ControlAction.MEDIA_NEXT) }
            }
        }
        DexCard(modifier = Modifier.fillMaxWidth()) {
            SectionLabel(text = "Volume")
            Spacer(Modifier.height(6.dp))
            var sliderVal by remember(telemetry.volumePercent) { mutableFloatStateOf(telemetry.volumePercent.toFloat()) }
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = { vm.sendCommand(ControlAction.VOLUME_MUTE) }) {
                    Icon(if (telemetry.isMuted) Icons.Default.VolumeOff else Icons.Default.VolumeUp, null, tint = if (telemetry.isMuted) Danger else Accent)
                }
                Slider(
                    value = sliderVal,
                    onValueChange = { sliderVal = it },
                    onValueChangeFinished = { vm.sendCommand(ControlAction.SET_VOLUME, intValue = sliderVal.toInt()) },
                    valueRange = 0f..100f,
                    modifier = Modifier.weight(1f),
                    colors = SliderDefaults.colors(thumbColor = Accent, activeTrackColor = Accent, inactiveTrackColor = Border)
                )
                Text("${sliderVal.toInt()}%", color = TextSecondary, fontSize = 12.sp, modifier = Modifier.width(40.dp), textAlign = TextAlign.End)
            }
            Spacer(Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                PanelBtn("Vol −", Modifier.weight(1f)) { vm.sendCommand(ControlAction.VOLUME_DOWN) }
                PanelBtn("Vol +", Modifier.weight(1f)) { vm.sendCommand(ControlAction.VOLUME_UP) }
            }
        }
    }
}

@Composable
private fun NavPanel(vm: MainViewModel) {
    val items = listOf(
        Triple("Home", Icons.Default.Home, ControlAction.GLOBAL_HOME),
        Triple("Back", Icons.AutoMirrored.Filled.ArrowBack, ControlAction.GLOBAL_BACK),
        Triple("Recents", Icons.Default.ViewCarousel, ControlAction.GLOBAL_RECENTS),
        Triple("Notifs", Icons.Default.Notifications, ControlAction.GLOBAL_NOTIFICATIONS),
        Triple("Quick settings", Icons.Default.SettingsSuggest, ControlAction.GLOBAL_QUICK_SETTINGS),
        Triple("Lock", Icons.Default.Lock, ControlAction.LOCK_SCREEN)
    )
    Column(modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        SectionLabel(text = "DeX Navigation")
        items.chunked(2).forEach { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                row.forEach { (label, icon, action) ->
                    Surface(
                        onClick = { vm.sendCommand(action) },
                        shape = RoundedCornerShape(14.dp),
                        color = CardBg,
                        border = BorderStroke(1.dp, Border),
                        modifier = Modifier.weight(1f).height(72.dp)
                    ) {
                        Row(Modifier = Modifier.fillMaxSize().padding(horizontal = 16.dp), verticalAlignment = Alignment.CenterVertically) {
                            Icon(icon, null, tint = Accent)
                            Spacer(Modifier.width(12.dp))
                            Text(label, color = TextPrimary, fontSize = 15.sp)
                        }
                    }
                }
                if (row.size == 1) Spacer(Modifier.weight(1f))
            }
        }
    }
}

@Composable
private fun NumpadPanel(vm: MainViewModel) {
    // Volume / media mapped numpad-style controls (no OS key injection without special perms)
    val keys = listOf(
        listOf("1", "2", "3"),
        listOf("4", "5", "6"),
        listOf("7", "8", "9"),
        listOf("Vol−", "0", "Vol+")
    )
    Column(modifier = Modifier.fillMaxSize(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
        SectionLabel(text = "Numpad")
        Spacer(Modifier.height(8.dp))
        Text("Sends volume / media shortcuts to the host", color = TextSecondary, fontSize = 12.sp)
        Spacer(Modifier.height(16.dp))
        keys.forEach { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.padding(vertical = 4.dp)) {
                row.forEach { label ->
                    Surface(
                        onClick = {
                            when (label) {
                                "Vol−" -> vm.sendCommand(ControlAction.VOLUME_DOWN)
                                "Vol+" -> vm.sendCommand(ControlAction.VOLUME_UP)
                                "0" -> vm.sendCommand(ControlAction.VOLUME_MUTE)
                                else -> vm.sendCommand(ControlAction.MEDIA_PLAY_PAUSE)
                            }
                        },
                        shape = RoundedCornerShape(12.dp),
                        color = CardBg,
                        border = BorderStroke(1.dp, Border),
                        modifier = Modifier.size(72.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center, modifier = Modifier.fillMaxSize()) {
                            Text(label, color = TextPrimary, fontSize = 18.sp, fontWeight = FontWeight.Medium)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun PresenterPanel(vm: MainViewModel) {
    Column(modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        SectionLabel(text = "Presenter")
        Text("Slide / media style controls for DeX presentations", color = TextSecondary, fontSize = 13.sp)
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
            PanelBtn("Previous", Modifier.weight(1f).height(56.dp)) { vm.sendCommand(ControlAction.MEDIA_PREV) }
            PanelBtn("Next", Modifier.weight(1f).height(56.dp)) { vm.sendCommand(ControlAction.MEDIA_NEXT) }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
            PanelBtn("Play / Pause", Modifier.weight(1f).height(56.dp)) { vm.sendCommand(ControlAction.MEDIA_PLAY_PAUSE) }
            PanelBtn("Back", Modifier.weight(1f).height(56.dp)) { vm.sendCommand(ControlAction.GLOBAL_BACK) }
        }
        PanelBtn("Home", Modifier.fillMaxWidth().height(56.dp)) { vm.sendCommand(ControlAction.GLOBAL_HOME) }
        PanelBtn("Lock screen", Modifier.fillMaxWidth().height(56.dp)) { vm.sendCommand(ControlAction.LOCK_SCREEN) }
    }
}

@Composable
private fun AppsPanel(vm: MainViewModel, telemetry: com.dexdeck.app.protocol.TelemetryPayload, conn: ConnectionState) {
    Column(modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
        SectionLabel(text = "Quick Apps")
        Spacer(Modifier.height(10.dp))
        if (telemetry.installedApps.isEmpty()) {
            Text(
                if (conn == ConnectionState.CONNECTED) "No apps received yet" else "Connect to load apps",
                color = TextSecondary,
                fontSize = 13.sp
            )
        } else {
            telemetry.installedApps.chunked(2).forEach { row ->
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp)) {
                    row.forEach { app ->
                        Surface(
                            onClick = { vm.sendCommand(ControlAction.LAUNCH_APP, stringValue = app.packageName) },
                            shape = RoundedCornerShape(12.dp),
                            color = CardBg,
                            border = BorderStroke(1.dp, Border),
                            modifier = Modifier.weight(1f)
                        ) {
                            Row(modifier = Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Default.Apps, null, tint = Accent, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(8.dp))
                                Text(app.label, color = TextPrimary, fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                        }
                    }
                    if (row.size == 1) Spacer(Modifier.weight(1f))
                }
            }
        }
    }
}

@Composable
private fun RoundBtn(icon: ImageVector, large: Boolean = false, onClick: () -> Unit) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(12.dp),
        color = if (large) Accent else CardBg,
        modifier = Modifier.size(if (large) 56.dp else 48.dp)
    ) {
        Box(contentAlignment = Alignment.Center) {
            Icon(icon, null, tint = if (large) TextPrimary else Accent, modifier = Modifier.size(if (large) 28.dp else 22.dp))
        }
    }
}

@Composable
private fun PanelBtn(label: String, modifier: Modifier = Modifier, onClick: () -> Unit) {
    Button(
        onClick = onClick,
        colors = ButtonDefaults.buttonColors(containerColor = CardBg, contentColor = TextPrimary),
        shape = RoundedCornerShape(12.dp),
        border = BorderStroke(1.dp, Border),
        modifier = modifier.height(48.dp)
    ) {
        Text(label)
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
        Text("Connect to Host", color = TextPrimary, fontSize = 24.sp, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(6.dp))
        Text("Full IP required, e.g. 192.168.1.10", color = TextSecondary, fontSize = 14.sp, textAlign = TextAlign.Center)
        Spacer(Modifier.height(20.dp))

        Column(modifier = Modifier.widthIn(max = 480.dp).fillMaxWidth().padding(16.dp)) {
            OutlinedTextField(
                value = ip,
                onValueChange = { raw ->
                    // Only digits, dots, optional single colon for ip:port paste
                    ip = raw.filter { it.isDigit() || it == '.' || it == ':' }.take(21)
                },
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
                Text(error, color = Danger, fontSize = 13.sp)
            }

            Spacer(Modifier.height(18.dp))

            val ipOk = Regex("^\\d{1,3}\\.\\d{1,3}\\.\\d{1,3}\\.\\d{1,3}$").matches(ip.substringBefore(":"))
            Button(
                onClick = {
                    val p = port.toIntOrNull() ?: 8765
                    onConnect(ip, p, pin.ifBlank { "0000" })
                },
                enabled = !connecting && ipOk,
                colors = ButtonDefaults.buttonColors(containerColor = Accent),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth().height(52.dp)
            ) {
                Text(if (connecting) "Connecting…" else "Connect", fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
            }

            if (!ipOk && ip.isNotBlank()) {
                Spacer(Modifier.height(8.dp))
                Text("Enter all 4 parts of the IP (example: 192.168.1.10)", color = Warning, fontSize = 12.sp)
            }

            Spacer(Modifier.height(10.dp))
            OutlinedButton(
                onClick = onOpenSettings,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth().height(48.dp)
            ) {
                Text("Settings / Switch mode")
            }
        }
    }
}
