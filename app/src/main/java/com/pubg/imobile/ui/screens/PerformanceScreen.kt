package com.pubg.imobile.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.pubg.imobile.model.Provider
import com.pubg.imobile.ui.MainViewModel
import com.pubg.imobile.ui.components.Caption
import com.pubg.imobile.ui.components.CompanionScreen
import com.pubg.imobile.ui.components.PanelCard
import com.pubg.imobile.ui.components.SliderSetting
import com.pubg.imobile.ui.components.StatTile
import com.pubg.imobile.ui.components.SwitchSetting

@Composable
fun PerformanceScreen(viewModel: MainViewModel, onBack: () -> Unit) {
    val settings by viewModel.settings.collectAsState()
    val state by viewModel.engine.collectAsState()
    val perf by viewModel.perf.collectAsState()

    CompanionScreen(title = "Performance", subtitle = "Display rate and AI rate are separate things", onBack = onBack) {
        PanelCard(title = "Measured readout") {
            Caption("Only values actually measured are shown. Nothing here is a promise.")
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                StatTile("Processed FPS", "%.1f".format(state.fps), Modifier.weight(1f))
                StatTile("Latency", "%.1f ms".format(state.latencyMs), Modifier.weight(1f))
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                StatTile("Dropped/s", state.dropsPerSecond.toString(), Modifier.weight(1f))
                StatTile("Battery", "${state.battery}%", Modifier.weight(1f))
            }
            Caption("Thermal: ${state.thermal}")
            Caption("Session samples held: ${perf.size}")
        }

        PanelCard(title = "Processing target") {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                listOf(30, 60, 90, 120).forEach { rate ->
                    FilterChip(
                        selected = settings.targetFps == rate,
                        onClick = { viewModel.updateSettings { it.copy(targetFps = rate) } },
                        label = { Text("$rate") }
                    )
                }
            }
            Caption(
                if (settings.targetFps == 120) "120 is experimental — expect heat and drops on long matches."
                else "Default is 30 for maximum accuracy."
            )
        }

        PanelCard(title = "Provider") {
            Caption("Auto tries the hardware path (NNAPI) first and always falls back to CPU.")
            Provider.ALL.forEach { option ->
                FilterChip(
                    selected = settings.provider == option,
                    onClick = { viewModel.updateSettings { it.copy(provider = option) } },
                    label = { Text(Provider.label(option), style = MaterialTheme.typography.bodyMedium) },
                    modifier = Modifier.fillMaxWidth()
                )
            }
            Caption("Active backend: ${state.backend}")
        }

        SwitchSetting(
            title = "Thermal step-down",
            subtitle = "Drops the target rate when the phone gets severe",
            checked = settings.thermalStepDown,
            onChange = { v -> viewModel.updateSettings { it.copy(thermalStepDown = v) } }
        )
        SwitchSetting(
            title = "Natural aim jitter",
            subtitle = "A fraction of a pixel of noise so motion is never perfectly robotic",
            checked = settings.jitterEnabled,
            onChange = { v -> viewModel.updateSettings { it.copy(jitterEnabled = v) } }
        )
        SliderSetting(
            title = "Battery guard",
            value = settings.batteryStopPercent.toFloat(),
            range = 5f..40f,
            readout = "warn under ${settings.batteryStopPercent}%",
            onChange = { v -> viewModel.updateSettings { it.copy(batteryStopPercent = v.toInt()) } }
        )
    }
}
