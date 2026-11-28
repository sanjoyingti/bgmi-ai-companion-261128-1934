package com.pubg.imobile.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.pubg.imobile.ui.MainViewModel
import com.pubg.imobile.ui.components.Caption
import com.pubg.imobile.ui.components.CompanionScreen
import com.pubg.imobile.ui.components.PanelCard
import com.pubg.imobile.ui.components.SliderSetting
import com.pubg.imobile.ui.components.SwitchSetting

private val SWATCHES = listOf(
    0xFF2BE38A, 0xFFFFC53D, 0xFFFF5B5B, 0xFF3DC8FF,
    0xFFB04DFF, 0xFFFFFFFF, 0xFF8DA0B3, 0xFF00E5C0
).map { it.toInt() }

@Composable
fun PanelSettingsScreen(viewModel: MainViewModel, onBack: () -> Unit) {
    val settings by viewModel.settings.collectAsState()

    CompanionScreen(title = "Floating panel", subtitle = "Everything about the on-screen sheet", onBack = onBack) {

        PanelCard(title = "Preview") {
            Box(
                Modifier
                    .fillMaxWidth()
                    .height(64.dp)
                    .background(
                        Color.Black.copy(alpha = settings.overlayAlpha.coerceIn(0.2f, 1f)),
                        RoundedCornerShape(10.dp)
                    )
                    .border(1.dp, Color(settings.colorPlayer), RoundedCornerShape(10.dp)),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    "BGMI COMPANION",
                    style = MaterialTheme.typography.labelSmall,
                    color = Color(settings.colorPlayer)
                )
            }
        }

        SliderSetting(
            title = "Transparency",
            value = settings.overlayAlpha,
            range = 0.2f..1f,
            readout = "${(settings.overlayAlpha * 100).toInt()}%",
            onChange = { value -> viewModel.updateSettings { it.copy(overlayAlpha = value) } }
        )
        SliderSetting(
            title = "Window size",
            value = settings.overlayScale,
            range = 0.6f..1.8f,
            readout = "%.2fx".format(settings.overlayScale),
            onChange = { value -> viewModel.updateSettings { it.copy(overlayScale = value) } }
        )

        PanelCard(title = "Box colours") {
            Caption("Player boxes")
            SwatchRow(settings.colorPlayer) { colour -> viewModel.updateSettings { it.copy(colorPlayer = colour) } }
            Caption("Bot boxes")
            SwatchRow(settings.colorBot) { colour -> viewModel.updateSettings { it.copy(colorBot = colour) } }
            Caption("Beast boxes")
            SwatchRow(settings.colorBeast) { colour -> viewModel.updateSettings { it.copy(colorBeast = colour) } }
            Caption("Your own box")
            SwatchRow(settings.colorSelf) { colour -> viewModel.updateSettings { it.copy(colorSelf = colour) } }
        }

        PanelCard(title = "Which readouts show") {
            SwitchSetting("Processed FPS", "Measured, never claimed", settings.showFps) { v -> viewModel.updateSettings { it.copy(showFps = v) } }
            SwitchSetting("Visible players", "Live count", settings.showPlayers) { v -> viewModel.updateSettings { it.copy(showPlayers = v) } }
            SwitchSetting("Confidence", "Best confidence this frame", settings.showConfidence) { v -> viewModel.updateSettings { it.copy(showConfidence = v) } }
            SwitchSetting("Latency", "Per-frame processing time", settings.showLatency) { v -> viewModel.updateSettings { it.copy(showLatency = v) } }
            SwitchSetting("Capture state", "On or off", settings.showCapture) { v -> viewModel.updateSettings { it.copy(showCapture = v) } }
            SwitchSetting("Battery", "Phone battery percent", settings.showBattery) { v -> viewModel.updateSettings { it.copy(showBattery = v) } }
            SwitchSetting("Temperature", "Thermal status", settings.showThermal) { v -> viewModel.updateSettings { it.copy(showThermal = v) } }
            SwitchSetting("Vision profile", "Which normalisation is active", settings.showProfile) { v -> viewModel.updateSettings { it.copy(showProfile = v) } }
            SwitchSetting("Enemy HP", "Shield / health split", settings.showHealth) { v -> viewModel.updateSettings { it.copy(showHealth = v) } }
        }

        SwitchSetting(
            title = "Edge snapping",
            subtitle = "Panel jumps to the nearest side after a drag",
            checked = settings.edgeSnap,
            onChange = { v -> viewModel.updateSettings { it.copy(edgeSnap = v) } }
        )
        SwitchSetting(
            title = "Show bots",
            subtitle = "Bots are marked separately from players",
            checked = settings.showBots,
            onChange = { v -> viewModel.updateSettings { it.copy(showBots = v) } }
        )
        SwitchSetting(
            title = "HUD guide",
            subtitle = "Draw the masked HUD regions on the overlay",
            checked = settings.showHudOverlay,
            onChange = { v -> viewModel.updateSettings { it.copy(showHudOverlay = v) } }
        )

        PanelCard(title = "Position") {
            Caption("Remembered position: x=${settings.panelX}, y=${settings.panelY}. It is restored after reopening.")
            OutlinedButton(onClick = { viewModel.resetPanelPosition() }) { Text("Reset to the default corner") }
        }
    }
}

@Composable
private fun SwatchRow(selected: Int, onPick: (Int) -> Unit) {
    Row(Modifier.fillMaxWidth().padding(vertical = 4.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        SWATCHES.forEach { colour ->
            Box(
                Modifier
                    .size(30.dp)
                    .background(Color(colour), RoundedCornerShape(8.dp))
                    .border(
                        BorderStroke(if (colour == selected) 2.dp else 1.dp, if (colour == selected) Color.White else Color.DarkGray),
                        RoundedCornerShape(8.dp)
                    )
                    .clickable { onPick(colour) }
            )
        }
    }
}
