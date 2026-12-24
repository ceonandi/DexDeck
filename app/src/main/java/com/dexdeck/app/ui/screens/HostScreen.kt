package com.dexdeck.app.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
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
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Error
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.dexdeck.app.MainViewModel
import com.dexdeck.app.data.AppMode
import com.dexdeck.app.host.NetworkUtils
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
import kotlinx.coroutines.delay

@Composable
fun HostScreen(vm: MainViewModel) {
    val pin by vm.pin.collectAsState()
    val localIp by vm.localIp.collectAsState()
    val serverRunningPref by vm.serverRunning.collectAsState()
    val clients by vm.connectedClients.collectAsState()
    val permA11y by vm.permAccessibility.collectAsState()
    val permNl by vm.permNotificationListener.collectAsState()
    val permNotif by vm.permNotifications.collectAsState()
    val hostError by vm.hostError.collectAsState()

    // Prefer live service instance over DataStore flag
    var liveRunning by remember { mutableStateOf(DexDeckHostService.instance?.isServerRunning() == true) }
    LaunchedEffect(Unit) {
        while (true) {
            liveRunning = DexDeckHostService.instance?.isServerRunning() == true
            delay(1000)
        }
    }
    val serverRunning = liveRunning || serverRunningPref

    var pinEdit by remember { mutableStateOf(pin) }
    LaunchedEffect(pin) { pinEdit = pin }

    var showSettings by remember { mutableStateOf(false) }

    val allIps = remember(localIp) { NetworkUtils.listLocalIpv4() }

    if (showSettings) {
        SettingsOverlay(
            currentMode = AppMode.HOST,
            onSwitchMode = { vm.setMode(it); showSettings = false },
            onClose = { showSettings = false }
        )
        return
    }

    val statusText = when {
        !serverRunning -> "OFF"
        clients > 0 -> "ON · $clients client${if (clients == 1) "" else "s"}"
        else -> "ON · waiting"
    }
    val statusColor = if (serverRunning) Success else TextSecondary

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 24.dp, vertical = 16.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "DeXDeck Host",
                    color = TextPrimary,
                    fontSize = 24.sp,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = "Run this on the DeX tablet",
                    color = TextSecondary,
                    fontSize = 13.sp
                )
            }
            StatusPill(text = statusText, color = statusColor)
            Spacer(modifier = Modifier.width(4.dp))
            IconButton(
                onClick = { showSettings = true },
                modifier = Modifier.size(44.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.Settings,
                    contentDescription = "Settings",
                    tint = TextSecondary
                )
            }
        }

        Spacer(modifier = Modifier.height(16.dp))

        DexCard(modifier = Modifier.fillMaxWidth()) {
            SectionLabel(text = "Connection")
            Spacer(modifier = Modifier.height(12.dp))

            Text("Primary IP (type this on the phone)", color = TextSecondary, fontSize = 12.sp)
            Spacer(modifier = Modifier.height(4.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = localIp,
                    color = TextPrimary,
                    fontSize = 22.sp,
                    fontWeight = FontWeight.Bold,
                    fontFamily = FontFamily.Monospace,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                IconButton(
                    onClick = { vm.refreshLocalIp() },
                    modifier = Modifier.size(40.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.Refresh,
                        contentDescription = "Refresh IP",
                        tint = Accent
                    )
                }
            }
            Text(
                text = "Port: ${DexDeckHostService.PORT}",
                color = TextSecondary,
                fontSize = 13.sp,
                fontFamily = FontFamily.Monospace
            )

            if (allIps.size > 1) {
                Spacer(modifier = Modifier.height(10.dp))
                Text("Other addresses on this device:", color = TextSecondary, fontSize = 12.sp)
                allIps.filter { it.ip != localIp }.forEach { addr ->
                    Text(
                        text = "${addr.ip}  (${addr.interfaceName})",
                        color = TextPrimary,
                        fontSize = 13.sp,
                        fontFamily = FontFamily.Monospace
                    )
                }
            }

            if (!hostError.isNullOrBlank()) {
                Spacer(modifier = Modifier.height(8.dp))
                Text(hostError!!, color = Danger, fontSize = 13.sp)
            }

            Spacer(modifier = Modifier.height(16.dp))
            HorizontalDivider(color = Border)
            Spacer(modifier = Modifier.height(16.dp))

            Text("Pairing PIN (must match on phone)", color = TextSecondary, fontSize = 12.sp)
            Spacer(modifier = Modifier.height(8.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedTextField(
                    value = pinEdit,
                    onValueChange = { v ->
                        if (v.length <= 4 && v.all { it.isDigit() }) pinEdit = v
                    },
                    keyboardOptions = KeyboardOptions(
                        keyboardType = KeyboardType.NumberPassword
                    ),
                    singleLine = true,
                    modifier = Modifier.width(100.dp),
                    textStyle = TextStyle(
                        fontSize = 20.sp,
                        fontWeight = FontWeight.Bold,
                        fontFamily = FontFamily.Monospace,
                        color = TextPrimary
                    ),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = Accent,
                        unfocusedBorderColor = Border,
                        focusedTextColor = TextPrimary,
                        unfocusedTextColor = TextPrimary,
                        cursorColor = Accent
                    )
                )
                OutlinedButton(
                    onClick = { if (pinEdit.length == 4) vm.setPin(pinEdit) },
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.height(48.dp)
                ) { Text("Save") }
                OutlinedButton(
                    onClick = { vm.regeneratePin() },
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.height(48.dp)
                ) { Text("New PIN") }
            }

            Spacer(modifier = Modifier.height(20.dp))

            if (serverRunning) {
                Button(
                    onClick = { vm.stopHostService() },
                    colors = ButtonDefaults.buttonColors(containerColor = Danger),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth().height(52.dp)
                ) {
                    Text("Stop Server", fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
                }
            } else {
                Button(
                    onClick = { vm.startHostService() },
                    colors = ButtonDefaults.buttonColors(containerColor = Accent),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth().height(52.dp)
                ) {
                    Text("Start Server", fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
                }
            }

            if (!serverRunning) {
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = "Server must show ON before the phone can connect.",
                    color = Warning,
                    fontSize = 12.sp
                )
            }
        }

        Spacer(modifier = Modifier.height(16.dp))

        DexCard(modifier = Modifier.fillMaxWidth()) {
            SectionLabel(text = "Setup checklist")
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = "Enable these on the tablet once.",
                color = TextSecondary,
                fontSize = 13.sp
            )

            Spacer(modifier = Modifier.height(12.dp))
            HorizontalDivider(color = Border)
            Spacer(modifier = Modifier.height(12.dp))

            ChecklistRow(
                title = "Accessibility",
                subtitle = "Home, Back, Recents, Lock",
                ok = permA11y,
                onFix = { vm.openAccessibilitySettings() }
            )

            Spacer(modifier = Modifier.height(12.dp))
            HorizontalDivider(color = Border)
            Spacer(modifier = Modifier.height(12.dp))

            ChecklistRow(
                title = "Notification access",
                subtitle = "Now Playing title and artist",
                ok = permNl,
                onFix = { vm.openNotificationListenerSettings() }
            )

            Spacer(modifier = Modifier.height(12.dp))
            HorizontalDivider(color = Border)
            Spacer(modifier = Modifier.height(12.dp))

            ChecklistRow(
                title = "App notifications",
                subtitle = "Required on Android 13+",
                ok = permNotif,
                onFix = { vm.openNotificationSettings() }
            )

            Spacer(modifier = Modifier.height(16.dp))

            OutlinedButton(
                onClick = { vm.refreshPermissions() },
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth().height(48.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.Refresh,
                    contentDescription = null,
                    tint = Accent,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text("Refresh status")
            }
        }

        Spacer(modifier = Modifier.height(24.dp))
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
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = if (ok) Icons.Default.CheckCircle else Icons.Default.Error,
            contentDescription = null,
            tint = if (ok) Success else Warning,
            modifier = Modifier.size(26.dp)
        )
        Spacer(modifier = Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                color = TextPrimary,
                fontWeight = FontWeight.SemiBold,
                fontSize = 15.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = subtitle,
                color = TextSecondary,
                fontSize = 12.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        Spacer(modifier = Modifier.width(8.dp))
        if (!ok) {
            Button(
                onClick = onFix,
                colors = ButtonDefaults.buttonColors(containerColor = Accent),
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier.height(40.dp)
            ) {
                Text("Open", fontSize = 13.sp)
            }
        } else {
            Text(
                text = "OK",
                color = Success,
                fontWeight = FontWeight.Medium,
                fontSize = 13.sp,
                modifier = Modifier.padding(horizontal = 10.dp)
            )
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
            .verticalScroll(rememberScrollState())
            .padding(24.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onClose, modifier = Modifier.size(44.dp)) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                    contentDescription = "Back",
                    tint = TextPrimary
                )
            }
            Spacer(modifier = Modifier.width(4.dp))
            Text(
                text = "Settings",
                color = TextPrimary,
                fontSize = 22.sp,
                fontWeight = FontWeight.Bold
            )
        }
        Spacer(modifier = Modifier.height(20.dp))
        DexCard(modifier = Modifier.widthIn(max = 480.dp).fillMaxWidth()) {
            SectionLabel(text = "Mode")
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = "Current: ${currentMode.name}",
                color = TextPrimary,
                fontWeight = FontWeight.Medium,
                fontSize = 15.sp
            )
            Spacer(modifier = Modifier.height(16.dp))
            if (currentMode != AppMode.HOST) {
                Button(
                    onClick = { onSwitchMode(AppMode.HOST) },
                    colors = ButtonDefaults.buttonColors(containerColor = Accent),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth().height(48.dp)
                ) { Text("Switch to HOST") }
                Spacer(modifier = Modifier.height(10.dp))
            }
            if (currentMode != AppMode.CLIENT) {
                Button(
                    onClick = { onSwitchMode(AppMode.CLIENT) },
                    colors = ButtonDefaults.buttonColors(containerColor = Accent),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth().height(48.dp)
                ) { Text("Switch to CLIENT") }
                Spacer(modifier = Modifier.height(10.dp))
            }
            OutlinedButton(
                onClick = { onSwitchMode(AppMode.UNSET) },
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth().height(48.dp)
            ) { Text("Reset mode selection") }
        }
    }
}
