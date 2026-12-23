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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.PhoneAndroid
import androidx.compose.material.icons.filled.TabletAndroid
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.dexdeck.app.MainViewModel
import com.dexdeck.app.data.AppMode
import com.dexdeck.app.ui.components.DexCard
import com.dexdeck.app.ui.theme.Accent
import com.dexdeck.app.ui.theme.CardBg
import com.dexdeck.app.ui.theme.TextPrimary
import com.dexdeck.app.ui.theme.TextSecondary

@Composable
fun ModeSelectScreen(vm: MainViewModel) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(32.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            text = "DeXDeck",
            color = TextPrimary,
            fontSize = 36.sp,
            fontWeight = FontWeight.Bold
        )
        Spacer(Modifier.height(8.dp))
        Text(
            text = "Local desk control panel for Samsung DeX",
            color = TextSecondary,
            fontSize = 15.sp
        )
        Spacer(Modifier.height(40.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(24.dp, Alignment.CenterHorizontally)
        ) {
            ModeCard(
                title = "HOST",
                subtitle = "Run on DeX tablet\nWebSocket server + telemetry",
                icon = { Icon(Icons.Default.TabletAndroid, contentDescription = null, tint = Accent) },
                onClick = { vm.setMode(AppMode.HOST) }
            )
            ModeCard(
                title = "CLIENT",
                subtitle = "Run on controller phone\nFullscreen dashboard",
                icon = { Icon(Icons.Default.PhoneAndroid, contentDescription = null, tint = Accent) },
                onClick = { vm.setMode(AppMode.CLIENT) }
            )
        }
    }
}

@Composable
private fun ModeCard(
    title: String,
    subtitle: String,
    icon: @Composable () -> Unit,
    onClick: () -> Unit
) {
    DexCard(modifier = Modifier.width(280.dp)) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            icon()
            Spacer(Modifier.height(12.dp))
            Text(title, color = TextPrimary, fontSize = 22.sp, fontWeight = FontWeight.SemiBold)
            Spacer(Modifier.height(8.dp))
            Text(
                text = subtitle,
                color = TextSecondary,
                fontSize = 13.sp,
                lineHeight = 18.sp
            )
            Spacer(Modifier.height(20.dp))
            Button(
                onClick = onClick,
                colors = ButtonDefaults.buttonColors(containerColor = Accent),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("Select $title", fontWeight = FontWeight.Medium)
            }
        }
    }
}
