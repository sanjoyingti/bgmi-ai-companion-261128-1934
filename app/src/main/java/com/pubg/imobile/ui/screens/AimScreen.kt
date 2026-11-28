package com.pubg.imobile.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.pubg.imobile.model.AimMode
import com.pubg.imobile.ui.MainViewModel
import com.pubg.imobile.ui.components.Caption
import com.pubg.imobile.ui.components.CompanionScreen
import com.pubg.imobile.ui.components.PanelCard
import com.pubg.imobile.ui.components.SliderSetting
import com.pubg.imobile.ui.components.SwitchSetting

@Composable
fun AimScreen(viewModel: MainViewModel, onBack: () -> Unit) {
    val settings by viewModel.settings.collectAsState()

    CompanionScreen(
        title = "Aim and recoil",
        subtitle = "Head-lock by default, human delay on purpose",
        onBack = onBack
    ) {
        PanelCard(title = "Mode") {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                FilterChip(
                    selected = settings.aimMode == AimMode.OFF,
                    onClick = { viewModel.updateSettings { s -> s.copy(aimMode = AimMode.OFF) } },
                    label = { Text("Off") }
                )
                FilterChip(
                    selected = settings.aimMode == AimMode.ASSIST,
                    onClick = { viewModel.updateSettings { s -> s.copy(aimMode = AimMode.ASSIST) } },
                    label = { Text("Assist") }
                )
                FilterChip(
                    selected = settings.aimMode == AimMode.HEADLOCK,
                    onClick = { viewModel.updateSettings { s -> s.copy(aimMode = AimMode.HEADLOCK) } },
                    label = { Text("Head-lock") }
                )
            }
            Caption("Head-lock targets the head point. Assist targets centre mass. Every move waits 60–110 ms, eases across and slightly overshoots once.")
        }

        SwitchSetting(
            title = "Master switch",
            subtitle = "Turns both aim and recoil off without stopping the AI",
            checked = settings.masterEnabled,
            onChange = { v -> viewModel.updateSettings { it.copy(masterEnabled = v) } }
        )

        PanelCard(title = "Reaction delay") {
            SliderSetting(
                title = "Fastest wait",
                value = settings.assistDelayMinMs.toFloat(),
                range = 40f..120f,
                readout = "${settings.assistDelayMinMs} ms",
                onChange = { v -> viewModel.updateSettings { it.copy(assistDelayMinMs = v.toInt()) } }
            )
            SliderSetting(
                title = "Slowest wait",
                value = settings.assistDelayMaxMs.toFloat(),
                range = 60f..160f,
                readout = "${settings.assistDelayMaxMs} ms",
                onChange = { v -> viewModel.updateSettings { it.copy(assistDelayMaxMs = v.toInt()) } }
            )
        }

        SliderSetting(
            title = "Aim sensitivity",
            value = settings.aimSensitivity,
            range = 0.3f..2.0f,
            readout = "%.2fx".format(settings.aimSensitivity),
            onChange = { v -> viewModel.updateSettings { it.copy(aimSensitivity = v) } }
        )
        SliderSetting(
            title = "Aim radius",
            value = settings.aimRadiusPx,
            range = 120f..900f,
            readout = "${settings.aimRadiusPx.toInt()} px",
            onChange = { v -> viewModel.updateSettings { it.copy(aimRadiusPx = v) } }
        )

        SwitchSetting(
            title = "Recoil control",
            subtitle = "Replays your recorded spray curve, rescaled every shot",
            checked = settings.recoilEnabled,
            onChange = { v -> viewModel.updateSettings { it.copy(recoilEnabled = v) } }
        )
        SliderSetting(
            title = "Recoil sensitivity",
            value = settings.recoilSensitivity,
            range = 0.3f..2.0f,
            readout = "%.2fx".format(settings.recoilSensitivity),
            onChange = { v -> viewModel.updateSettings { it.copy(recoilSensitivity = v) } }
        )
        SliderSetting(
            title = "Recoil pull",
            value = settings.recoilPull,
            range = 0.3f..2.5f,
            readout = "%.2fx".format(settings.recoilPull),
            onChange = { v -> viewModel.updateSettings { it.copy(recoilPull = v) } }
        )

        PanelCard(title = "Crosshair") {
            SliderSetting(
                title = "Size",
                value = settings.crosshairSize,
                range = 0.5f..3f,
                readout = "%.1fx".format(settings.crosshairSize),
                onChange = { v -> viewModel.updateSettings { it.copy(crosshairSize = v) } }
            )
            SliderSetting(
                title = "Horizontal offset",
                value = settings.crosshairX,
                range = 0.2f..0.8f,
                readout = "${(settings.crosshairX * 100).toInt()}%",
                onChange = { v -> viewModel.updateSettings { it.copy(crosshairX = v) } }
            )
            SliderSetting(
                title = "Vertical offset",
                value = settings.crosshairY,
                range = 0.2f..0.8f,
                readout = "${(settings.crosshairY * 100).toInt()}%",
                onChange = { v -> viewModel.updateSettings { it.copy(crosshairY = v) } }
            )
            SliderSetting(
                title = "Colour (ARGB)",
                value = settings.crosshairColor.toFloat(),
                range = 0f..2.1474836E9f,
                readout = "#%08X".format(settings.crosshairColor),
                onChange = { v -> viewModel.updateSettings { it.copy(crosshairColor = v.toLong().toInt()) } }
            )
        }
    }
}
