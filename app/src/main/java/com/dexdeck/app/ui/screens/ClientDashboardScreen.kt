package com.dexdeck.app.ui.screens

import android.graphics.ImageDecoder
import android.os.Build
import android.provider.MediaStore
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Apps
import androidx.compose.material.icons.filled.BatteryChargingFull
import androidx.compose.material.icons.filled.BatteryFull
import androidx.compose.material.icons.filled.ClearAll
import androidx.compose.material.icons.filled.Close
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
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.StarBorder
import androidx.compose.material.icons.filled.TouchApp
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
import androidx.compose.material3.TextButton
import com.dexdeck.app.bluetooth.BluetoothHidController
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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.dexdeck.app.MainViewModel
import com.dexdeck.app.client.ConnectionState
import com.dexdeck.app.data.AppMode
import com.dexdeck.app.data.AppPreferences
import com.dexdeck.app.protocol.ControlAction
import com.dexdeck.app.protocol.TelemetryPayload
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
import com.dexdeck.app.util.QrUtil
import kotlin.math.sqrt

private enum class ClientPanel {
    TRACKPAD, KEYBOARD, MULTIMEDIA, NAV, NOTIFICATIONS, APPS, NUMPAD, PRESENTER
}

@Composable
fun ClientDashboardScreen(vm: MainViewModel) {
    val conn by vm.connectionState.collectAsState()
    val telemetry by vm.telemetry.collectAsState()
    val savedIp by vm.hostIp.collectAsState()
    val savedPort by vm.hostPort.collectAsState()
    val savedPin by vm.lastPin.collectAsState()
    val error by vm.lastError.collectAsState()
    val favorites by vm.favoriteApps.collectAsState()

    var showConnect by remember { mutableStateOf(false) } // Bluetooth-only, no WiFi gate
    var showSettings by remember { mutableStateOf(false) }
    var panel by remember { mutableStateOf(ClientPanel.TRACKPAD) }



    Row(modifier = Modifier.fillMaxSize().background(Bg)) {
        Column(
            modifier = Modifier
                .width(188.dp)
                .fillMaxHeight()
                .verticalScroll(rememberScrollState())
                .padding(10.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text("Controls", color = TextSecondary, fontSize = 11.sp, modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp))
            SideItem("Trackpad", Icons.Default.TouchApp, panel == ClientPanel.TRACKPAD) { panel = ClientPanel.TRACKPAD }
            SideItem("Keyboard", Icons.Default.Keyboard, panel == ClientPanel.KEYBOARD) { panel = ClientPanel.KEYBOARD }
            SideItem("Multimedia", Icons.Default.Tv, panel == ClientPanel.MULTIMEDIA) { panel = ClientPanel.MULTIMEDIA }
            SideItem("Navigation", Icons.Default.Mouse, panel == ClientPanel.NAV) { panel = ClientPanel.NAV }
            SideItem("Notifications", Icons.Default.Notifications, panel == ClientPanel.NOTIFICATIONS) { panel = ClientPanel.NOTIFICATIONS }
            SideItem("Apps", Icons.Default.Apps, panel == ClientPanel.APPS) { panel = ClientPanel.APPS }
            SideItem("Numpad", Icons.Default.Dialpad, panel == ClientPanel.NUMPAD) { panel = ClientPanel.NUMPAD }
            SideItem("Presenter", Icons.Default.PresentToAll, panel == ClientPanel.PRESENTER) { panel = ClientPanel.PRESENTER }
            Spacer(Modifier.height(10.dp))
            Text("System", color = TextSecondary, fontSize = 11.sp, modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp))
            // Reconnect removed — Bluetooth only
            SideItem("Settings", Icons.Default.Settings, false) { showSettings = true }
        }

        Column(
            modifier = Modifier.weight(1f).fillMaxHeight().padding(14.dp)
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
            Spacer(Modifier.height(10.dp))

            when (panel) {
                ClientPanel.TRACKPAD -> TrackpadPanel(vm)
                ClientPanel.KEYBOARD -> KeyboardPanel(vm)
                ClientPanel.MULTIMEDIA -> MultimediaPanel(vm, telemetry)
                ClientPanel.NAV -> NavPanel(vm)
                ClientPanel.NOTIFICATIONS -> NotificationsPanel(vm, telemetry)
                ClientPanel.APPS -> AppsPanel(vm, telemetry, favorites, conn)
                ClientPanel.NUMPAD -> NumpadPanel(vm)
                ClientPanel.PRESENTER -> PresenterPanel(vm)
            }
        }
    }
}

@Composable
private fun SideItem(label: String, icon: ImageVector, selected: Boolean, onClick: () -> Unit) {
    val bg = if (selected) Accent.copy(alpha = 0.25f) else Color.Transparent
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(bg, RoundedCornerShape(22.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(icon, null, tint = if (selected) Accent else TextSecondary, modifier = Modifier.size(18.dp))
        Spacer(Modifier.width(10.dp))
        Text(label, color = if (selected) TextPrimary else TextSecondary, fontSize = 13.sp)
    }
}

@Composable
private fun TrackpadPanel(vm: MainViewModel) {
    var padSize by remember { mutableStateOf(IntSize.Zero) }
    var last by remember { mutableStateOf<Offset?>(null) }
    var accum by remember { mutableStateOf(Offset.Zero) }
    var feedback by remember { mutableStateOf("Touch surface") }

    Column(modifier = Modifier.fillMaxSize()) {
        SectionLabel(text = "Trackpad")
        val hidState by vm.hid.state.collectAsState()
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(
                when (hidState) {
                    is BluetoothHidController.HidState.Connected -> "BT: ${(hidState as BluetoothHidController.HidState.Connected).name}"
                    is BluetoothHidController.HidState.WaitingForConnection -> "BT: waiting for pair"
                    is BluetoothHidController.HidState.Error -> "BT: ${(hidState as BluetoothHidController.HidState.Error).message}"
                    else -> "BT: off"
                },
                color = TextSecondary, fontSize = 12.sp
            )
            val permLauncher = rememberLauncherForActivityResult(
                ActivityResultContracts.RequestMultiplePermissions()
            ) { granted ->
                if (granted.values.all { it }) vm.hid.start()
                else vm.hid  // state already shows error
            }
            TextButton(onClick = {
                if (hidState is BluetoothHidController.HidState.Idle || hidState is BluetoothHidController.HidState.Error) {
                    if (vm.hid.hasPermissions()) {
                        vm.hid.start()
                    } else {
                        permLauncher.launch(arrayOf(
                            android.Manifest.permission.BLUETOOTH_CONNECT,
                            android.Manifest.permission.BLUETOOTH_ADVERTISE
                        ))
                    }
                } else {
                    vm.hid.stop()
                }
            }) { Text(if (hidState is BluetoothHidController.HidState.Idle || hidState is BluetoothHidController.HidState.Error) "Start BT" else "Stop BT") }
        }
        Text("Drag to move cursor · Tap to click · Long-press for right click", color = TextSecondary, fontSize = 12.sp)
        Spacer(Modifier.height(10.dp))
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
                .background(CardBg, RoundedCornerShape(16.dp))
                .onSizeChanged { padSize = it }
                .pointerInput(Unit) {
                    detectTapGestures(
                        onTap = { offset ->
                            if (padSize.width > 0 && padSize.height > 0) {
                                val x = offset.x / padSize.width
                                val y = offset.y / padSize.height
                                if (vm.hid.isConnected) {
                                    vm.hid.sendMouseClick(1)
                                    feedback = "BT click"
                                } else {
                                    feedback = "Connect BT first"
                                }
                            }
                        },
                        onLongPress = { offset ->
                            if (padSize.width > 0 && padSize.height > 0) {
                                val x = offset.x / padSize.width
                                val y = offset.y / padSize.height
                                if (vm.hid.isConnected) {
                                    vm.hid.sendMouseClick(2)
                                    feedback = "BT right-click"
                                } else {
                                    feedback = "Connect BT first"
                                }
                            }
                        }
                    )
                }
                .pointerInput(Unit) {
                    detectDragGestures(
                        onDragStart = { offset ->
                            last = offset
                            accum = Offset.Zero
                            feedback = "Dragging…"
                        },
                        onDragEnd = {
                            val start = last
                            if (start != null && padSize.width > 0 && padSize.height > 0) {
                                val end = start + accum
                                val x1 = start.x / padSize.width
                                val y1 = start.y / padSize.height
                                val x2 = end.x.coerceIn(0f, padSize.width.toFloat()) / padSize.width
                                val y2 = end.y.coerceIn(0f, padSize.height.toFloat()) / padSize.height
                                val dist = sqrt((x2 - x1) * (x2 - x1) + (y2 - y1) * (y2 - y1))
                                if (dist > 0.01f) {
                                    if (vm.hid.isConnected) {
                                        val dx = ((x2 - x1) * 80).toInt()
                                        val dy = ((y2 - y1) * 80).toInt()
                                        vm.hid.sendMouse(dx, dy)
                                        feedback = "BT move"
                                    } else {
                                        feedback = "Connect BT first"
                                    }
                                } else {
                                    feedback = "Tap sent"
                                    vm.sendCommand(ControlAction.GESTURE_TAP, stringValue = "$x1,$y1")
                                }
                            }
                            last = null
                            accum = Offset.Zero
                        },
                        onDragCancel = {
                            last = null
                            accum = Offset.Zero
                            feedback = "Touch surface"
                        },
                        onDrag = { change, dragAmount ->
                            change.consume()
                            accum += dragAmount
                            if (vm.hid.isConnected) {
                                // Continuous relative movement for smooth trackpad
                                val sens = 1.8f
                                val dx = (dragAmount.x * sens).toInt()
                                val dy = (dragAmount.y * sens).toInt()
                                if (dx != 0 || dy != 0) {
                                    vm.hid.sendMouse(dx, dy)
                                }
                            }
                        }
                    )
                },
            contentAlignment = Alignment.Center
        ) {
            Text(feedback, color = TextSecondary, fontSize = 14.sp)
        }
        Spacer(Modifier.height(10.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
            PanelBtn("Home", Modifier.weight(1f)) { if (vm.hid.isConnected) vm.hid.sendConsumer(0x0223) }
            PanelBtn("Back", Modifier.weight(1f)) { if (vm.hid.isConnected) vm.hid.sendConsumer(0x0224) }
            PanelBtn("Recents", Modifier.weight(1f)) { if (vm.hid.isConnected) vm.hid.sendConsumer(0x0221) }
        }
    }
}

@Composable
private fun KeyboardPanel(vm: MainViewModel) {
    var text by remember { mutableStateOf("") }
    Column(modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
        SectionLabel(text = "Type on host")
        Text(
            "Focus a text field on the tablet first, then send.",
            color = TextSecondary,
            fontSize = 12.sp
        )
        Spacer(Modifier.height(12.dp))
        OutlinedTextField(
            value = text,
            onValueChange = { text = it },
            label = { Text("Text to insert") },
            modifier = Modifier.fillMaxWidth().height(140.dp),
            colors = fieldColors()
        )
        Spacer(Modifier.height(12.dp))
        Button(
            onClick = {
                if (text.isNotEmpty()) {
                    if (vm.hid.isConnected) { vm.hid.sendText(text) } else { /* BT only */ }
                }
            },
            enabled = text.isNotEmpty(),
            colors = ButtonDefaults.buttonColors(containerColor = Accent),
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier.fillMaxWidth().height(52.dp)
        ) {
            Text("Send to host", fontWeight = FontWeight.SemiBold)
        }
        Spacer(Modifier.height(8.dp))
        OutlinedButton(
            onClick = { text = "" },
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier.fillMaxWidth().height(44.dp)
        ) { Text("Clear") }
    }
}

@Composable
private fun NotificationsPanel(vm: MainViewModel, telemetry: TelemetryPayload) {
    Column(modifier = Modifier.fillMaxSize()) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
            SectionLabel(text = "Notifications")
            Spacer(Modifier.weight(1f))
            IconButton(onClick = { vm.sendCommand(ControlAction.CLEAR_NOTIFICATIONS) }) {
                Icon(Icons.Default.ClearAll, null, tint = Accent)
            }
            IconButton(onClick = { vm.sendCommand(ControlAction.REFRESH_STATE) }) {
                Icon(Icons.Default.SettingsSuggest, null, tint = TextSecondary)
            }
        }
        Spacer(Modifier.height(8.dp))
        if (telemetry.notifications.isEmpty()) {
            Text("No notifications (enable Notification access on host)", color = TextSecondary, fontSize = 13.sp)
        } else {
            Column(modifier = Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                telemetry.notifications.forEach { n ->
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = CardBg,
                        border = BorderStroke(1.dp, Border),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(12.dp),
                            verticalAlignment = Alignment.Top
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(n.title, color = TextPrimary, fontWeight = FontWeight.SemiBold, fontSize = 14.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                if (n.text.isNotBlank()) {
                                    Text(n.text, color = TextSecondary, fontSize = 12.sp, maxLines = 3, overflow = TextOverflow.Ellipsis)
                                }
                                Text(n.packageName, color = TextSecondary, fontSize = 10.sp, maxLines = 1)
                            }
                            IconButton(onClick = {
                                vm.sendCommand(ControlAction.DISMISS_NOTIFICATION, stringValue = n.key)
                            }) {
                                Icon(Icons.Default.Close, null, tint = TextSecondary)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun MultimediaPanel(vm: MainViewModel, telemetry: TelemetryPayload) {
    Column(modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        DexCard(modifier = Modifier.fillMaxWidth()) {
            SectionLabel(text = "Now Playing")
            Spacer(Modifier.height(8.dp))
            Text(telemetry.mediaTitle ?: "Nothing playing", color = TextPrimary, fontSize = 18.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(telemetry.mediaArtist ?: "—", color = TextSecondary, fontSize = 14.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Spacer(Modifier.height(14.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
                RoundBtn(Icons.Default.SkipPrevious) { if (vm.hid.isConnected) vm.hid.sendConsumer(0x00B6) else {} }
                RoundBtn(if (telemetry.isPlaying) Icons.Default.Pause else Icons.Default.PlayArrow, large = true) {
                    if (vm.hid.isConnected) vm.hid.sendConsumer(0x00CD)
                }
                RoundBtn(Icons.Default.SkipNext) { if (vm.hid.isConnected) vm.hid.sendConsumer(0x00B5) else {} }
            }
        }
        DexCard(modifier = Modifier.fillMaxWidth()) {
            SectionLabel(text = "Volume")
            Spacer(Modifier.height(6.dp))
            var sliderVal by remember(telemetry.volumePercent) { mutableFloatStateOf(telemetry.volumePercent.toFloat()) }
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = { if (vm.hid.isConnected) vm.hid.sendConsumer(0x00E2) }) {
                    Icon(if (telemetry.isMuted) Icons.Default.VolumeOff else Icons.Default.VolumeUp, null, tint = if (telemetry.isMuted) Danger else Accent)
                }
                Slider(
                    value = sliderVal,
                    onValueChange = { sliderVal = it },
                    onValueChangeFinished = { if (vm.hid.isConnected) { if (sliderVal > 50) vm.hid.sendConsumer(0x00E9) else vm.hid.sendConsumer(0x00EA) } },
                    valueRange = 0f..100f,
                    modifier = Modifier.weight(1f),
                    colors = SliderDefaults.colors(thumbColor = Accent, activeTrackColor = Accent, inactiveTrackColor = Border)
                )
                Text("${sliderVal.toInt()}%", color = TextSecondary, fontSize = 12.sp, modifier = Modifier.width(40.dp), textAlign = TextAlign.End)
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
                        onClick = {
                            if (vm.hid.isConnected) {
                                when (action) {
                                    ControlAction.GLOBAL_HOME -> vm.hid.sendConsumer(0x0223)
                                    ControlAction.GLOBAL_BACK -> vm.hid.sendConsumer(0x0224)
                                    ControlAction.GLOBAL_RECENTS -> vm.hid.sendConsumer(0x0221)
                                    ControlAction.GLOBAL_NOTIFICATIONS -> vm.hid.sendConsumer(0x00B4)
                                    ControlAction.GLOBAL_QUICK_SETTINGS -> vm.hid.sendConsumer(0x00B3)
                                    ControlAction.LOCK_SCREEN -> vm.hid.sendConsumer(0x0030)
                                    else -> {}
                                }
                            }
                        },
                        shape = RoundedCornerShape(14.dp),
                        color = CardBg,
                        border = BorderStroke(1.dp, Border),
                        modifier = Modifier.weight(1f).height(72.dp)
                    ) {
                        Row(modifier = Modifier.fillMaxSize().padding(horizontal = 16.dp), verticalAlignment = Alignment.CenterVertically) {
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
    val keys = listOf(
        listOf("1", "2", "3"),
        listOf("4", "5", "6"),
        listOf("7", "8", "9"),
        listOf("Vol−", "0", "Vol+")
    )
    Column(modifier = Modifier.fillMaxSize(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
        SectionLabel(text = "Numpad")
        Spacer(Modifier.height(16.dp))
        keys.forEach { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.padding(vertical = 4.dp)) {
                row.forEach { label ->
                    Surface(
                        onClick = {
                            when (label) {
                                "Vol−" -> if (vm.hid.isConnected) vm.hid.sendConsumer(0x00EA)
                                "Vol+" -> if (vm.hid.isConnected) vm.hid.sendConsumer(0x00E9)
                                "0" -> if (vm.hid.isConnected) vm.hid.sendKey(0, 39)
                                else -> if (vm.hid.isConnected) {
                                    val code = when (label) {
                                        "1" -> 30; "2" -> 31; "3" -> 32
                                        "4" -> 33; "5" -> 34; "6" -> 35
                                        "7" -> 36; "8" -> 37; "9" -> 38
                                        else -> 0
                                    }
                                    if (code != 0) vm.hid.sendKey(0, code)
                                }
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
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
            PanelBtn("Previous", Modifier.weight(1f).height(56.dp)) { if (vm.hid.isConnected) vm.hid.sendConsumer(0x00B6) }
            PanelBtn("Next", Modifier.weight(1f).height(56.dp)) { if (vm.hid.isConnected) vm.hid.sendConsumer(0x00B5) }
        }
        PanelBtn("Play / Pause", Modifier.fillMaxWidth().height(56.dp)) { if (vm.hid.isConnected) vm.hid.sendConsumer(0x00CD) }
        PanelBtn("Back", Modifier.fillMaxWidth().height(56.dp)) { if (vm.hid.isConnected) vm.hid.sendConsumer(0x0224) }
        PanelBtn("Home", Modifier.fillMaxWidth().height(56.dp)) { if (vm.hid.isConnected) vm.hid.sendConsumer(0x0223) }
    }
}

@Composable
private fun AppsPanel(
    vm: MainViewModel,
    telemetry: TelemetryPayload,
    favorites: Set<String>,
    conn: ConnectionState
) {
    Column(modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
        val favApps = telemetry.installedApps.filter { it.packageName in favorites }
        if (favApps.isNotEmpty()) {
            SectionLabel(text = "Favorites")
            Spacer(Modifier.height(8.dp))
            favApps.chunked(2).forEach { row ->
                AppRow(row, favorites, vm)
            }
            Spacer(Modifier.height(14.dp))
        }
        SectionLabel(text = "All apps")
        Spacer(Modifier.height(8.dp))
        if (telemetry.installedApps.isEmpty()) {
            Text(
                if (conn == ConnectionState.CONNECTED) "No apps received yet" else "Connect to load apps",
                color = TextSecondary,
                fontSize = 13.sp
            )
        } else {
            telemetry.installedApps.chunked(2).forEach { row ->
                AppRow(row, favorites, vm)
            }
        }
    }
}

@Composable
private fun AppRow(
    row: List<com.dexdeck.app.protocol.AppEntry>,
    favorites: Set<String>,
    vm: MainViewModel
) {
    Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp)) {
        row.forEach { app ->
            val isFav = app.packageName in favorites
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = CardBg,
                border = BorderStroke(1.dp, Border),
                modifier = Modifier.weight(1f)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(
                        onClick = { vm.sendCommand(ControlAction.LAUNCH_APP, stringValue = app.packageName) },
                        modifier = Modifier.weight(1f)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Default.Apps, null, tint = Accent, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(app.label, color = TextPrimary, fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                    }
                    IconButton(onClick = { vm.toggleFavorite(app.packageName) }) {
                        Icon(
                            if (isFav) Icons.Default.Star else Icons.Default.StarBorder,
                            null,
                            tint = if (isFav) Warning else TextSecondary,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
            }
        }
        if (row.size == 1) Spacer(Modifier.weight(1f))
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
    ) { Text(label) }
}

@Composable
private fun fieldColors() = OutlinedTextFieldDefaults.colors(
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
    var pairLink by remember { mutableStateOf("") }
    val context = LocalContext.current

    val pickQr = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        try {
            val bmp = if (Build.VERSION.SDK_INT >= 28) {
                ImageDecoder.decodeBitmap(ImageDecoder.createSource(context.contentResolver, uri))
            } else {
                @Suppress("DEPRECATION")
                MediaStore.Images.Media.getBitmap(context.contentResolver, uri)
            }
            val text = QrUtil.decode(bmp) ?: return@rememberLauncherForActivityResult
            AppPreferences.parsePairingUri(text)?.let { (i, p, n) ->
                ip = i
                port = p.toString()
                pin = n
                pairLink = text
            } ?: run { pairLink = text }
        } catch (_: Exception) {
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 24.dp, vertical = 20.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text("Connect to Host", color = TextPrimary, fontSize = 24.sp, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(6.dp))
        Text("Full IP, QR photo, or pairing link", color = TextSecondary, fontSize = 14.sp, textAlign = TextAlign.Center)
        Spacer(Modifier.height(16.dp))

        Column(modifier = Modifier.widthIn(max = 480.dp).fillMaxWidth()) {
            OutlinedButton(
                onClick = { pickQr.launch("image/*") },
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth().height(48.dp)
            ) {
                Icon(Icons.Default.QrCodeScanner, null, tint = Accent)
                Spacer(Modifier.width(8.dp))
                Text("Scan QR from gallery")
            }
            Spacer(Modifier.height(10.dp))
            OutlinedTextField(
                value = pairLink,
                onValueChange = {
                    pairLink = it
                    AppPreferences.parsePairingUri(it)?.let { (i, p, n) ->
                        ip = i
                        port = p.toString()
                        pin = n
                    }
                },
                label = { Text("Or paste dexdeck:// link") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
                colors = fieldColors()
            )
            Spacer(Modifier.height(14.dp))
            OutlinedTextField(
                value = ip,
                onValueChange = { raw ->
                    ip = raw.filter { it.isDigit() || it == '.' || it == ':' }.take(21)
                },
                label = { Text("Host IP") },
                placeholder = { Text("192.168.1.10") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
                colors = fieldColors()
            )
            Spacer(modifier = Modifier.height(12.dp))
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
                label = { Text("PIN") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                modifier = Modifier.fillMaxWidth(),
                colors = fieldColors()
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
                Text("Enter all 4 parts of the IP (e.g. 192.168.1.10)", color = Warning, fontSize = 12.sp)
            }
            Spacer(Modifier.height(10.dp))
            OutlinedButton(
                onClick = onOpenSettings,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth().height(48.dp)
            ) { Text("Settings / Switch mode") }
        }
    }
}
