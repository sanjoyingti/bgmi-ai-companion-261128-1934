package com.pubg.imobile.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.pubg.imobile.ui.MainViewModel
import com.pubg.imobile.ui.components.Caption
import com.pubg.imobile.ui.components.CompanionScreen
import com.pubg.imobile.ui.components.PanelCard
import com.pubg.imobile.ui.components.StatTile
import com.pubg.imobile.ui.components.SwitchSetting

@Composable
fun DashboardScreen(
    viewModel: MainViewModel,
    onBack: () -> Unit,
    onRequestCapture: () -> Unit,
    onOpenOverlaySettings: () -> Unit
) {
    val state by viewModel.engine.collectAsState()
    val settings by viewModel.settings.collectAsState()
    val events by viewModel.events.collectAsState()

    CompanionScreen(
        title = "Dashboard",
        subtitle = "Everything the engine is doing, right now",
        onBack = onBack
    ) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Button(
                onClick = { viewModel.requestStart(onRequestCapture) },
                enabled = !state.running,
                modifier = Modifier.weight(1f).height(72.dp)
            ) { Text("START AI", style = MaterialTheme.typography.titleMedium) }
            OutlinedButton(
                onClick = { viewModel.stop() },
                modifier = Modifier.weight(1f).height(72.dp)
            ) { Text("STOP AI", style = MaterialTheme.typography.titleMedium) }
        }

        PanelCard(title = "Live AI readout") {
            Caption(state.status)
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                StatTile("FPS", "%.1f".format(state.fps), Modifier.weight(1f))
                StatTile("Visible", state.playerCount.toString(), Modifier.weight(1f))
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                StatTile("Latency", "%.1f ms".format(state.latencyMs), Modifier.weight(1f))
                StatTile("Best conf", "${(state.avgConfidence * 100).toInt()}%", Modifier.weight(1f))
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                StatTile("Dropped/s", state.dropsPerSecond.toString(), Modifier.weight(1f))
                StatTile("Capture", if (state.captureActive) "ON" else "OFF", Modifier.weight(1f))
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                StatTile("Battery", "${state.battery}%", Modifier.weight(1f))
                StatTile("Thermal", state.thermal, Modifier.weight(1f))
            }
            Caption("Enemy HP: ${state.health?.takeIf { it.hasValue }?.let { "${it.summary()} (${it.label})" } ?: "—"}")
        }

        SwitchSetting(
            title = "Floating window",
            subtitle = "Separate toggle for the overlay panel and boxes.",
            checked = settings.showHudOverlay,
            onChange = { viewModel.toggleOverlay(onOpenOverlaySettings) }
        )

        PanelCard(title = "Recent events") {
            if (events.isEmpty()) {
                Caption("No events yet.")
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    events.take(12).forEach { event ->
                        Caption("${event.level} · ${event.type} · ${event.fields.entries.joinToString(" ") { "${it.key}=${it.value}" }}")
                    }
                }
            }
        }
    }
}
