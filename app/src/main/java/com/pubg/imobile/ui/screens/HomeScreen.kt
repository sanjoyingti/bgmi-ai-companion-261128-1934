package com.pubg.imobile.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.pubg.imobile.ui.MainViewModel
import com.pubg.imobile.ui.Routes
import com.pubg.imobile.ui.components.Caption
import com.pubg.imobile.ui.components.CompanionScreen
import com.pubg.imobile.ui.components.PanelCard
import com.pubg.imobile.ui.components.StatePill
import com.pubg.imobile.ui.theme.AccentGreen
import com.pubg.imobile.ui.theme.DangerRed

@Composable
fun HomeScreen(
    viewModel: MainViewModel,
    onRequestCapture: () -> Unit,
    onNavigate: (String) -> Unit
) {
    val state by viewModel.engine.collectAsState()
    val gameInstalled by viewModel.gameInstalled.collectAsState()
    val accessibility by viewModel.accessibility.collectAsState()
    val overlay by viewModel.overlay.collectAsState()

    CompanionScreen(
        title = "BGMI AI Companion",
        subtitle = "Runs beside the game, never inside it"
    ) {
        PanelCard(title = "Live status") {
            Row(verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
                Text(
                    if (state.running) "AI running" else state.status,
                    style = MaterialTheme.typography.titleMedium,
                    color = if (state.running) AccentGreen else MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.weight(1f)
                )
                StatePill(ok = state.running, onText = "LIVE", offText = "IDLE")
            }
            Row(verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
                Text("Capture", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.weight(1f))
                StatePill(ok = state.captureActive, onText = "ON", offText = "OFF")
            }
            Row(verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
                Text("Game installed", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.weight(1f))
                StatePill(ok = gameInstalled, onText = "YES", offText = "NO")
            }
            Row(verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
                Text("Accessibility", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.weight(1f))
                StatePill(ok = accessibility, onText = "ON", offText = "OFF")
            }
            Row(verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
                Text("Floating window", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.weight(1f))
                StatePill(ok = overlay, onText = "ALLOWED", offText = "OFF")
            }
            if (!gameInstalled) {
                Caption("BGMI is not installed on this phone, so Open BGMI will not find it.", color = DangerRed)
            }
        }

        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Button(
                onClick = { viewModel.requestStart(onRequestCapture) },
                enabled = !state.running,
                modifier = Modifier.weight(1f).height(54.dp)
            ) { Text("Start AI") }
            OutlinedButton(
                onClick = { viewModel.stop() },
                modifier = Modifier.weight(1f).height(54.dp)
            ) { Text("Stop AI") }
        }
        Button(
            onClick = { viewModel.openGame() },
            modifier = Modifier.fillMaxWidth().height(54.dp)
        ) { Text("Open BGMI") }
        if (!gameInstalled) {
            Caption("BGMI not found on this phone", color = DangerRed)
        }

        PanelCard(title = "Setup and tuning") {
            NavRow("Permissions", "Overlay, accessibility, battery, notifications, capture") { onNavigate(Routes.PERMISSIONS) }
            NavRow("Dashboard", "Big start/stop, live readout, event log, floating window") { onNavigate(Routes.DASHBOARD) }
            NavRow("Panel", "Size, transparency, colours, readouts, snapping") { onNavigate(Routes.PANEL) }
            NavRow("Detection", "Confidence per class, small-target pass, occlusion") { onNavigate(Routes.DETECTION) }
            NavRow("Performance", "Target rate, provider, thermal and battery guards") { onNavigate(Routes.PERFORMANCE) }
            NavRow("Aim and recoil", "Mode, sensitivities, radius, crosshair, pull") { onNavigate(Routes.AIM) }
            NavRow("Spray recorder", "Three takes per weapon, stored curve") { onNavigate(Routes.RECORDER) }
            NavRow("Models", "Download, verify, choose, delete a detector") { onNavigate(Routes.MODELS) }
            NavRow("Log", "Typed events with timestamps and levels") { onNavigate(Routes.LOG) }
            NavRow("About", "What it is, what it is not, what is estimated") { onNavigate(Routes.ABOUT) }
        }
    }
}

@Composable
fun NavRow(title: String, subtitle: String, onClick: () -> Unit) {
    Row(verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
        Text(
            title,
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onSurface
        )
        TextButton(onClick = onClick, modifier = Modifier.weight(1f)) {
            Text(subtitle, style = MaterialTheme.typography.bodyMedium)
        }
    }
}
