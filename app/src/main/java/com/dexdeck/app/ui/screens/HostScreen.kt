package com.dexdeck.app.ui.screens

import androidx.compose.foundation.layout.Arrangement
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

    var pinEdit by remember { mutableStateOf(pin) }
    LaunchedEffect(pin) { pinEdit = pin }

    var showSettings by remember { mutableStateOf(false) }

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
            .padding(horizontal = 28.dp, vertical = 20.dp)
    ) {
        // Header
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "DeXDeck Host",
                    color = TextPrimary,
                    fontSize = 26.sp,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = "Run this on the DeX tablet",
                    color = TextSecondary,
                    fontSize = 13.sp
                )
            }
            StatusPill(text = statusText, color = statusColor)
            Spacer(modifier = Modifier.width(8.dp))
            IconButton(
                onClick = { showSettings = true },
                modifier = Modifier.size(44.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.Settings,
                    contentDescription = "Settings",
                    tint = TextSecondary,
                    modifier = Modifier.size(22.dp)
                )
            }
        }

        Spacer(modifier = Modifier.height(20.dp))

        // Two columns
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f),
            horizontalArrangement = Arrangement.spacedBy(20.dp)
        ) {
            // Left: connection
            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                DexCard(modifier = Modifier.fillMaxWidth()) {
                    SectionLabel(text = "Connection")
                    Spacer(modifier = Modifier.height(14.dp))

                    Text("Local address", color = TextSecondary, fontSize = 12.sp)
                    Spacer(modifier = Modifier.height(4.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = "ws://$localIp:${DexDeckHostService.PORT}",
                            color = TextPrimary,
                            fontSize = 20.sp,
                            fontWeight = FontWeight.SemiBold,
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
                                tint = Accent,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(18.dp))
                    HorizontalDivider(color = Border)
                    Spacer(modifier = Modifier.height(18.dp))

                    Text("Pairing PIN", color = TextSecondary, fontSize = 12.sp)
                    Spacer(modifier = Modifier.height(8.dp))
                    Row(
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
                            modifier = Modifier.width(110.dp),
                            textStyle = TextStyle(
                                fontSize = 22.sp,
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
                        ) {
                            Text("Save", fontSize = 14.sp)
                        }
                        OutlinedButton(
                            onClick = { vm.regeneratePin() },
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.height(48.dp)
                        ) {
                            Text("Regenerate", fontSize = 14.sp)
                        }
                    }

                    Spacer(modifier = Modifier.height(22.dp))

                    if (serverRunning) {
                        Button(
                            onClick = { vm.stopHostService() },
                            colors = ButtonDefaults.buttonColors(containerColor = Danger),
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(52.dp)
                        ) {
                            Text("Stop Server", fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
                        }
                    } else {
                        Button(
                            onClick = { vm.startHostService() },
                            colors = ButtonDefaults.buttonColors(containerColor = Accent),
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(52.dp)
                        ) {
                            Text("Start Server", fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
                        }
                    }
                }
            }

            // Right: checklist
            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                DexCard(modifier = Modifier.fillMaxWidth()) {
                    SectionLabel(text = "Setup checklist")
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = "Grant these once on the tablet so the host can control DeX.",
                        color = TextSecondary,
                        fontSize = 13.sp
                    )
                    Spacer(modifier = Modifier.height(16.dp))

                    ChecklistRow(
                        title = "Accessibility",
                        subtitle = "Home, Back, Recents, Notifications, Lock",
                        ok = permA11y,
                        onFix = { vm.openAccessibilitySettings() }
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    HorizontalDivider(color = Border.copy(alpha = 0.6f))
                    Spacer(modifier = Modifier.height(12.dp))

                    ChecklistRow(
                        title = "Notification access",
                        subtitle = "Now Playing title & artist",
                        ok = permNl,
                        onFix = { vm.openNotificationListenerSettings() }
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    HorizontalDivider(color = Border.copy(alpha = 0.6f))
                    Spacer(modifier = Modifier.height(12.dp))

                    ChecklistRow(
                        title = "App notifications",
                        subtitle = "Foreground service on Android 13+",
                        ok = permNotif,
                        onFix = { vm.openNotificationSettings() }
                    )

                    Spacer(modifier = Modifier.height(18.dp))
                    OutlinedButton(
                        onClick = { vm.refreshPermissions() },
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Refresh,
                            contentDescription = null,
                            tint = Accent,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Refresh status", fontSize = 14.sp)
                    }
                }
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
            contentDescription = if (ok) "Granted" else "Missing",
            tint = if (ok) Success else Warning,
            modifier = Modifier.size(28.dp)
        )
        Spacer(modifier = Modifier.width(14.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                color = TextPrimary,
                fontWeight = FontWeight.SemiBold,
                fontSize = 16.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = subtitle,
                color = TextSecondary,
                fontSize = 13.sp,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        }
        Spacer(modifier = Modifier.width(12.dp))
        if (!ok) {
            Button(
                onClick = onFix,
                colors = ButtonDefaults.buttonColors(containerColor = Accent),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .height(44.dp)
                    .widthIn(min = 88.dp)
            ) {
                Text("Open", fontSize = 14.sp, fontWeight = FontWeight.Medium)
            }
        } else {
            Text(
                text = "OK",
                color = Success,
                fontWeight = FontWeight.Medium,
                fontSize = 13.sp,
                modifier = Modifier.padding(horizontal = 12.dp)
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
            .padding(28.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onClose, modifier = Modifier.size(44.dp)) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                    contentDescription = "Back",
                    tint = TextPrimary
                )
            }
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = "Settings",
                color = TextPrimary,
                fontSize = 24.sp,
                fontWeight = FontWeight.Bold
            )
        }
        Spacer(modifier = Modifier.height(28.dp))
        DexCard(modifier = Modifier.widthIn(max = 480.dp)) {
            SectionLabel(text = "Mode")
            Spacer(modifier = Modifier.height(10.dp))
            Text(
                text = "Current: ${currentMode.name}",
                color = TextPrimary,
                fontWeight = FontWeight.Medium,
                fontSize = 16.sp
            )
            Spacer(modifier = Modifier.height(18.dp))
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                if (currentMode != AppMode.HOST) {
                    Button(
                        onClick = { onSwitchMode(AppMode.HOST) },
                        colors = ButtonDefaults.buttonColors(containerColor = Accent),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                    ) { Text("Switch to HOST") }
                }
                if (currentMode != AppMode.CLIENT) {
                    Button(
                        onClick = { onSwitchMode(AppMode.CLIENT) },
                        colors = ButtonDefaults.buttonColors(containerColor = Accent),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                    ) { Text("Switch to CLIENT") }
                }
                OutlinedButton(
                    onClick = { onSwitchMode(AppMode.UNSET) },
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                ) { Text("Reset mode selection") }
            }
        }
    }
}
