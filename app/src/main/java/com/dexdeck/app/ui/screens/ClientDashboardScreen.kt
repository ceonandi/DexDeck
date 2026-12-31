package com.dexdeck.app.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.dexdeck.app.MainViewModel
import com.dexdeck.app.bluetooth.BluetoothHidController
import com.dexdeck.app.ui.theme.*
import kotlin.math.sqrt

private enum class Panel { TRACKPAD, KEYBOARD, MULTIMEDIA, NUMPAD, PRESENTER, NAV }

@Composable
fun ClientDashboardScreen(vm: MainViewModel) {
    var panel by remember { mutableStateOf(Panel.TRACKPAD) }
    val hidState by vm.hid.state.collectAsState()

    Row(Modifier.fillMaxSize().background(Bg)) {
        Column(
            Modifier.width(180.dp).fillMaxHeight().verticalScroll(rememberScrollState()).padding(8.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Text("DeXDeck", color = TextPrimary, fontSize = 18.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(8.dp))
            SideItem("Trackpad", panel == Panel.TRACKPAD) { panel = Panel.TRACKPAD }
            SideItem("Keyboard", panel == Panel.KEYBOARD) { panel = Panel.KEYBOARD }
            SideItem("Multimedia", panel == Panel.MULTIMEDIA) { panel = Panel.MULTIMEDIA }
            SideItem("Numpad", panel == Panel.NUMPAD) { panel = Panel.NUMPAD }
            SideItem("Presenter", panel == Panel.PRESENTER) { panel = Panel.PRESENTER }
            SideItem("Navigation", panel == Panel.NAV) { panel = Panel.NAV }
            Spacer(Modifier.weight(1f))
            Text(
                when (hidState) {
                    is BluetoothHidController.HidState.Connected -> "BT: ${(hidState as BluetoothHidController.HidState.Connected).name}"
                    is BluetoothHidController.HidState.WaitingForConnection -> "BT: waiting"
                    is BluetoothHidController.HidState.Error -> "BT: ${(hidState as BluetoothHidController.HidState.Error).message}"
                    else -> "BT: off"
                },
                color = TextSecondary, fontSize = 11.sp, modifier = Modifier.padding(8.dp)
            )
            TextButton(onClick = {
                if (hidState is BluetoothHidController.HidState.Idle || hidState is BluetoothHidController.HidState.Error) {
                    if (vm.hid.hasPermissions()) vm.hid.start() else { /* permission handled below */ }
                } else vm.hid.stop()
            }) {
                Text(if (hidState is BluetoothHidController.HidState.Idle || hidState is BluetoothHidController.HidState.Error) "Start BT" else "Stop BT")
            }
        }
        Box(Modifier.weight(1f).fillMaxHeight().padding(12.dp)) {
            when (panel) {
                Panel.TRACKPAD -> TrackpadPanel(vm)
                Panel.KEYBOARD -> KeyboardPanel(vm)
                Panel.MULTIMEDIA -> MultimediaPanel(vm)
                Panel.NUMPAD -> NumpadPanel(vm)
                Panel.PRESENTER -> PresenterPanel(vm)
                Panel.NAV -> NavPanel(vm)
            }
        }
    }
}

@Composable
private fun SideItem(label: String, selected: Boolean, onClick: () -> Unit) {
    TextButton(onClick = onClick, modifier = Modifier.fillMaxWidth()) {
        Text(label, color = if (selected) Accent else TextSecondary)
    }
}

@Composable
private fun TrackpadPanel(vm: MainViewModel) {
    var padSize by remember { mutableStateOf(IntSize.Zero) }
    var feedback by remember { mutableStateOf("Drag to move · Tap click · Long-press right-click") }
    Column(Modifier.fillMaxSize()) {
        Text("Trackpad", color = TextPrimary, fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
        Spacer(Modifier.height(8.dp))
        Box(
            Modifier.fillMaxWidth().weight(1f).background(CardBg, RoundedCornerShape(16.dp))
                .onSizeChanged { padSize = it }
                .pointerInput(Unit) {
                    detectTapGestures(
                        onTap = { if (vm.hid.isConnected) { vm.hid.sendMouseClick(1); feedback = "Click" } },
                        onLongPress = { if (vm.hid.isConnected) { vm.hid.sendMouseClick(2); feedback = "Right click" } }
                    )
                }
                .pointerInput(Unit) {
                    detectDragGestures(
                        onDrag = { change, drag ->
                            change.consume()
                            if (vm.hid.isConnected) {
                                val dx = (drag.x * 1.8f).toInt()
                                val dy = (drag.y * 1.8f).toInt()
                                if (dx != 0 || dy != 0) vm.hid.sendMouse(dx, dy)
                            }
                        }
                    )
                },
            contentAlignment = Alignment.Center
        ) { Text(feedback, color = TextSecondary) }
    }
}

@Composable
private fun KeyboardPanel(vm: MainViewModel) {
    var text by remember { mutableStateOf("") }
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
        Text("Keyboard", color = TextPrimary, fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
        Spacer(Modifier.height(12.dp))
        OutlinedTextField(value = text, onValueChange = { text = it }, modifier = Modifier.fillMaxWidth(), label = { Text("Type on host") })
        Spacer(Modifier.height(8.dp))
        Button(onClick = { if (vm.hid.isConnected && text.isNotEmpty()) { vm.hid.sendText(text); text = "" } }) { Text("Send") }
    }
}

@Composable
private fun MultimediaPanel(vm: MainViewModel) {
    Column(Modifier.fillMaxSize(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
        Text("Multimedia", color = TextPrimary, fontSize = 16.sp)
        Spacer(Modifier.height(16.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Button(onClick = { if (vm.hid.isConnected) vm.hid.sendConsumer(0x00B6) }) { Text("Prev") }
            Button(onClick = { if (vm.hid.isConnected) vm.hid.sendConsumer(0x00CD) }) { Text("Play/Pause") }
            Button(onClick = { if (vm.hid.isConnected) vm.hid.sendConsumer(0x00B5) }) { Text("Next") }
        }
        Spacer(Modifier.height(16.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Button(onClick = { if (vm.hid.isConnected) vm.hid.sendConsumer(0x00EA) }) { Text("Vol−") }
            Button(onClick = { if (vm.hid.isConnected) vm.hid.sendConsumer(0x00E2) }) { Text("Mute") }
            Button(onClick = { if (vm.hid.isConnected) vm.hid.sendConsumer(0x00E9) }) { Text("Vol+") }
        }
    }
}

@Composable
private fun NumpadPanel(vm: MainViewModel) {
    val keys = listOf(listOf("1","2","3"), listOf("4","5","6"), listOf("7","8","9"), listOf("Vol−","0","Vol+"))
    Column(Modifier.fillMaxSize(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
        Text("Numpad", color = TextPrimary, fontSize = 16.sp)
        Spacer(Modifier.height(12.dp))
        keys.forEach { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(vertical = 4.dp)) {
                row.forEach { label ->
                    Button(onClick = {
                        if (!vm.hid.isConnected) return@Button
                        when (label) {
                            "Vol−" -> vm.hid.sendConsumer(0x00EA)
                            "Vol+" -> vm.hid.sendConsumer(0x00E9)
                            "0" -> vm.hid.sendKey(0, 39)
                            else -> {
                                val code = when (label) { "1"->30;"2"->31;"3"->32;"4"->33;"5"->34;"6"->35;"7"->36;"8"->37;"9"->38; else->0 }
                                if (code != 0) vm.hid.sendKey(0, code)
                            }
                        }
                    }, modifier = Modifier.size(64.dp)) { Text(label) }
                }
            }
        }
    }
}

@Composable
private fun PresenterPanel(vm: MainViewModel) {
    Column(Modifier.fillMaxSize().padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text("Presenter", color = TextPrimary, fontSize = 16.sp)
        Button(onClick = { if (vm.hid.isConnected) vm.hid.sendConsumer(0x00B6) }, Modifier.fillMaxWidth().height(56.dp)) { Text("Previous") }
        Button(onClick = { if (vm.hid.isConnected) vm.hid.sendConsumer(0x00B5) }, Modifier.fillMaxWidth().height(56.dp)) { Text("Next") }
        Button(onClick = { if (vm.hid.isConnected) vm.hid.sendConsumer(0x00CD) }, Modifier.fillMaxWidth().height(56.dp)) { Text("Play / Pause") }
    }
}

@Composable
private fun NavPanel(vm: MainViewModel) {
    Column(Modifier.fillMaxSize().padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text("Navigation", color = TextPrimary, fontSize = 16.sp)
        Button(onClick = { if (vm.hid.isConnected) vm.hid.sendConsumer(0x0223) }, Modifier.fillMaxWidth().height(56.dp)) { Text("Home") }
        Button(onClick = { if (vm.hid.isConnected) vm.hid.sendConsumer(0x0224) }, Modifier.fillMaxWidth().height(56.dp)) { Text("Back") }
        Button(onClick = { if (vm.hid.isConnected) vm.hid.sendConsumer(0x0221) }, Modifier.fillMaxWidth().height(56.dp)) { Text("Recents") }
    }
}
