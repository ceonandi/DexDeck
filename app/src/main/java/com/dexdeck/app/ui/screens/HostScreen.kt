package com.dexdeck.app.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Error
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.dexdeck.app.MainViewModel
import com.dexdeck.app.data.AppMode
import com.dexdeck.app.service.DexDeckHostService
import com.dexdeck.app.ui.components.DexCard
import com.dexdeck.app.ui.components.SectionLabel
import com.dexdeck.app.ui.components.StatusPill
import com.dexdeck.app.ui.theme.Accent
import com.dexdeck.app.ui.theme.Border
import com.dexdeck.app.ui.theme.Danger
import com.dexdeck.app.ui.theme.Success
import com.dexdeck.app.ui.theme.TextPrimary
import com.dexdeck.app.ui.theme.TextSecondary
import com.dexdeck.app.ui.theme.Warning

@Composable
fun HostScreen(vm: MainViewModel) {
    val pin by vm.pin.collectAsState()
    val localIp by vm.localIp.collectAsState()
    val serverRunning by vm.serverRunning.collectAsState()
    val clients by vm.connectedClients.collectAsState()
    val permA11y by vm.permAccessibility.collectAsState()
    val permNl by vm.permNotificationListener.collectAsState()
    val permNotif by vm.permNotifications.collectAsState()

    var pinEdit by remember(pin) { mutableStateOf(pin) }
    var showSettings by remember { mutableStateOf(false) }

    if (showSettings) {
        SettingsOverlay(
            currentMode = AppMode.HOST,
            onSwitchMode = { vm.setMode(it); showSettings = false },
            onClose = { showSettings = false }
        )
        return
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(24.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("DeXDeck Host", color = TextPrimary, fontSize = 24.sp, fontWeight = FontWeight.Bold)
            Spacer(Modifier.weight(1f))
            StatusPill(
                text = if (serverRunning) "Server ON · $clients client(s)" else "Server OFF",
                color = if (serverRunning) Success else TextSecondary
            )
            IconButton(onClick = { showSettings = true }) {
                Icon(Icons.Default.Settings, contentDescription = "Settings", tint = TextSecondary)
            }
        }

        Spacer(Modifier.height(20.dp))

        DexCard(modifier = Modifier.fillMaxWidth()) {
            SectionLabel("Connection")
            Spacer(Modifier.height(12.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("Local address", color = TextSecondary, fontSize = 12.sp)
                    Text(
                        text = "ws://$localIp:${DexDeckHostService.PORT}",
                        color = TextPrimary,
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Medium
                    )
                }
                IconButton(onClick = { vm.refreshLocalIp() }) {
                    Icon(Icons.Default.Refresh, null, tint = Accent)
                }
            }
            Spacer(Modifier.height(16.dp))
            Text("Pairing PIN", color = TextSecondary, fontSize = 12.sp)
            Row(verticalAlignment = Alignment.CenterVertically) {
                OutlinedTextField(
                    value = pinEdit,
                    onValueChange = { if (it.length <= 4 && it.all { c -> c.isDigit() }) pinEdit = it },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                    singleLine = true,
                    modifier = Modifier.width(120.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = Accent,
                        unfocusedBorderColor = Border,
                        focusedTextColor = TextPrimary,
                        unfocusedTextColor = TextPrimary
                    )
                )
                Spacer(Modifier.width(12.dp))
                OutlinedButton(
                    onClick = { if (pinEdit.length == 4) vm.setPin(pinEdit) },
                    shape = RoundedCornerShape(10.dp)
                ) { Text("Save") }
                Spacer(Modifier.width(8.dp))
                OutlinedButton(
                    onClick = {
                        vm.regeneratePin()
                        pinEdit = vm.pin.value
                    },
                    shape = RoundedCornerShape(10.dp)
                ) { Text("Regenerate") }
            }
            Spacer(Modifier.height(20.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                if (serverRunning) {
                    Button(
                        onClick = { vm.stopHostService() },
                        colors = ButtonDefaults.buttonColors(containerColor = Danger),
                        shape = RoundedCornerShape(12.dp)
                    ) { Text("Stop Server") }
                } else {
                    Button(
                        onClick = { vm.startHostService() },
                        colors = ButtonDefaults.buttonColors(containerColor = Accent),
                        shape = RoundedCornerShape(12.dp)
                    ) { Text("Start Server") }
                }
            }
        }

        Spacer(Modifier.height(20.dp))

        DexCard(modifier = Modifier.fillMaxWidth()) {
            SectionLabel("Host Setup Checklist")
            Spacer(Modifier.height(12.dp))
            ChecklistRow(
                title = "Accessibility Service",
                subtitle = "Required for Home / Back / Recents / Lock",
                ok = permA11y,
                onFix = { vm.openAccessibilitySettings() }
            )
            Spacer(Modifier.height(10.dp))
            ChecklistRow(
                title = "Notification Access",
                subtitle = "Required for Now Playing metadata",
                ok = permNl,
                onFix = { vm.openNotificationListenerSettings() }
            )
            Spacer(Modifier.height(10.dp))
            ChecklistRow(
                title = "Notifications (POST_NOTIFICATIONS)",
                subtitle = "Required for foreground service on Android 13+",
                ok = permNotif,
                onFix = { vm.openNotificationSettings() }
            )
            Spacer(Modifier.height(8.dp))
            OutlinedButton(
                onClick = { vm.refreshPermissions() },
                shape = RoundedCornerShape(10.dp)
            ) {
                Icon(Icons.Default.Refresh, null, tint = Accent)
                Spacer(Modifier.width(8.dp))
                Text("Refresh status")
            }
        }
    }
}

@Composable
private fun ChecklistRow(
    title: String,
    subtitle: String,
    ok: Boolean,
    onFix: () -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = if (ok) Icons.Default.CheckCircle else Icons.Default.Error,
            contentDescription = null,
            tint = if (ok) Success else Warning
        )
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(title, color = TextPrimary, fontWeight = FontWeight.Medium)
            Text(subtitle, color = TextSecondary, fontSize = 12.sp)
        }
        if (!ok) {
            Button(
                onClick = onFix,
                colors = ButtonDefaults.buttonColors(containerColor = Accent),
                shape = RoundedCornerShape(10.dp)
            ) { Text("Open") }
        }
    }
}

@Composable
fun SettingsOverlay(
    currentMode: AppMode,
    onSwitchMode: (AppMode) -> Unit,
    onClose: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(24.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onClose) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, null, tint = TextPrimary)
            }
            Text("Settings", color = TextPrimary, fontSize = 22.sp, fontWeight = FontWeight.Bold)
        }
        Spacer(Modifier.height(24.dp))
        DexCard(modifier = Modifier.fillMaxWidth()) {
            SectionLabel("Mode")
            Spacer(Modifier.height(12.dp))
            Text(
                text = "Current: ${currentMode.name}",
                color = TextPrimary,
                fontWeight = FontWeight.Medium
            )
            Spacer(Modifier.height(16.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                if (currentMode != AppMode.HOST) {
                    Button(
                        onClick = { onSwitchMode(AppMode.HOST) },
                        colors = ButtonDefaults.buttonColors(containerColor = Accent),
                        shape = RoundedCornerShape(12.dp)
                    ) { Text("Switch to HOST") }
                }
                if (currentMode != AppMode.CLIENT) {
                    Button(
                        onClick = { onSwitchMode(AppMode.CLIENT) },
                        colors = ButtonDefaults.buttonColors(containerColor = Accent),
                        shape = RoundedCornerShape(12.dp)
                    ) { Text("Switch to CLIENT") }
                }
            }
            Spacer(Modifier.height(12.dp))
            OutlinedButton(
                onClick = { onSwitchMode(AppMode.UNSET) },
                shape = RoundedCornerShape(12.dp)
            ) { Text("Reset mode selection") }
        }
    }
}
