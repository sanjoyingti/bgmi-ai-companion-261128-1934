package com.pubg.imobile.ui.screens

import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import com.pubg.imobile.ui.MainViewModel
import com.pubg.imobile.ui.components.Caption
import com.pubg.imobile.ui.components.CompanionScreen
import com.pubg.imobile.ui.components.PanelCard
import com.pubg.imobile.ui.components.SliderSetting
import com.pubg.imobile.ui.components.SwitchSetting

@Composable
fun DetectionScreen(viewModel: MainViewModel, onBack: () -> Unit) {
    val settings by viewModel.settings.collectAsState()

    CompanionScreen(title = "Detection", subtitle = "Confidence is set per class", onBack = onBack) {
        PanelCard(title = "How it works") {
            Caption("A lower value finds more targets but adds false boxes. Bots are kept stricter than players because the bot silhouette is much easier to confuse with scenery.")
        }

        SliderSetting(
            title = "Player confidence",
            value = settings.confPlayer,
            range = 0.10f..0.90f,
            readout = "${(settings.confPlayer * 100).toInt()}%",
            onChange = { v -> viewModel.updateSettings { it.copy(confPlayer = v) } }
        )
        SliderSetting(
            title = "Bot confidence (kept higher)",
            value = settings.confBot,
            range = 0.10f..0.95f,
            readout = "${(settings.confBot * 100).toInt()}%",
            onChange = { v -> viewModel.updateSettings { it.copy(confBot = v) } }
        )
        SliderSetting(
            title = "Beast confidence",
            value = settings.confBeast,
            range = 0.10f..0.95f,
            readout = "${(settings.confBeast * 100).toInt()}%",
            onChange = { v -> viewModel.updateSettings { it.copy(confBeast = v) } }
        )
        SliderSetting(
            title = "Snow particle confidence",
            value = settings.confSnow,
            range = 0.10f..0.95f,
            readout = "${(settings.confSnow * 100).toInt()}%",
            onChange = { v -> viewModel.updateSettings { it.copy(confSnow = v) } }
        )
        SliderSetting(
            title = "Duplicate suppression (IoU)",
            value = settings.nmsIou,
            range = 0.20f..0.80f,
            readout = "%.2f".format(settings.nmsIou),
            onChange = { v -> viewModel.updateSettings { it.copy(nmsIou = v) } }
        )

        SwitchSetting(
            title = "Small-target upscale pass",
            subtitle = "A second pass on the centre of the frame finds far-away players",
            checked = settings.upscalePass,
            onChange = { v -> viewModel.updateSettings { it.copy(upscalePass = v) } }
        )
        SwitchSetting(
            title = "Occlusion dimming",
            subtitle = "Partly hidden and tiny targets are drawn faint instead of dropped",
            checked = settings.occlusionDim,
            onChange = { v -> viewModel.updateSettings { it.copy(occlusionDim = v) } }
        )
        SwitchSetting(
            title = "Enemy health reading",
            subtitle = "Reads the shield and health bar above the target",
            checked = settings.healthEnabled,
            onChange = { v -> viewModel.updateSettings { it.copy(healthEnabled = v) } }
        )

        OutlinedButton(onClick = {
            viewModel.updateSettings {
                it.copy(confPlayer = 0.35f, confBot = 0.55f, confBeast = 0.45f, confSnow = 0.50f, nmsIou = 0.45f)
            }
        }) { Text("Restore defaults") }
    }
}
