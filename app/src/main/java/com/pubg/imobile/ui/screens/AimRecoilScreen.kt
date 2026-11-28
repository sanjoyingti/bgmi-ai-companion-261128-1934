package com.pubg.imobile.ui.screens

import androidx.compose.foundation.Canvas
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.pubg.imobile.CompanionApp
import com.pubg.imobile.data.SprayProfileRepository
import com.pubg.imobile.model.AimMode
import com.pubg.imobile.model.AppSettings
import com.pubg.imobile.ui.MainViewModel
import com.pubg.imobile.ui.components.Panel
import com.pubg.imobile.ui.components.ScreenScaffold
import com.pubg.imobile.ui.components.SecondaryButton
import com.pubg.imobile.ui.components.SectionTitle
import com.pubg.imobile.ui.theme.AccentGreen
import kotlinx.coroutines.launch

private val AIM_MODES = listOf("Off", "Assist", "Head-lock")

@Composable
fun AimRecoilScreen(
    settings: AppSettings,
    viewModel: MainViewModel,
    onBack: () -> Unit,
    onOpenRecorder: () -> Unit
) {
    val context = LocalContext.current
    val container = remember { (context.applicationContext as CompanionApp).container }
    val scope = rememberCoroutineScope()
    val profiles by container.sprays.profiles.collectAsStateWithLifecycle()

    ScreenScaffold(
        title = "Aim & recoil",
        subtitle = "Synthetic touch only — nothing inside the game is touched",
        onBack = onBack
    ) {
        Panel {
            SectionTitle("Master switch")
            ToggleRow(
                label = "Companion enabled",
                description = "Off leaves the overlay running in view-only mode",
                checked = settings.masterEnabled,
                onChange = { value ->
                    scope.launch { container.settings.update { it.copy(masterEnabled = value) } }
                }
            )
            SectionTitle("Aim mode", "Head-lock holds the head point of the best track")
            SegmentedRow(
                options = AIM_MODES,
                selectedIndex = settings.aimMode.ordinal,
                onSelect = { index ->
                    val mode = AimMode.entries.getOrElse(index) { AimMode.HEADLOCK }
                    scope.launch { container.settings.update { it.copy(aimMode = mode) } }
                }
            )
            ToggleRow(
                label = "Recoil control",
                description = "Independent of the aim mode — replays the recorded spray curve",
                checked = settings.recoilEnabled,
                onChange = { value ->
                    scope.launch { container.settings.update { it.copy(recoilEnabled = value) } }
                }
            )
            ToggleRow(
                label = "Per-shot wobble",
                description = "Varies each drag slightly so lines are not mouse-straight",
                checked = settings.jitterEnabled,
                onChange = { value ->
                    scope.launch { container.settings.update { it.copy(jitterEnabled = value) } }
                }
            )
        }

        Panel {
            SectionTitle("Sensitivity", "Aim and recoil are separate")
            SliderRow(
                label = "Aim sensitivity",
                value = settings.aimSensitivity,
                valueLabel = "%.2f×".format(settings.aimSensitivity),
                range = 0.2f..2f,
                steps = 0,
                onChange = { value ->
                    scope.launch { container.settings.update { it.copy(aimSensitivity = value) } }
                }
            )
            SliderRow(
                label = "Recoil sensitivity",
                value = settings.recoilSensitivity,
                valueLabel = "%.2f×".format(settings.recoilSensitivity),
                range = 0.2f..2f,
                steps = 0,
                onChange = { value ->
                    scope.launch { container.settings.update { it.copy(recoilSensitivity = value) } }
                }
            )
        }

        Panel {
            SectionTitle("Reaction window", "Aim waits inside human reaction time, then eases on")
            SliderRow(
                label = "Delay minimum",
                value = settings.assistDelayMinMs.toFloat(),
                valueLabel = "${settings.assistDelayMinMs} ms",
                range = 40f..140f,
                steps = 0,
                onChange = { value ->
                    scope.launch {
                        container.settings.update {
                            it.copy(
                                assistDelayMinMs = value.toInt(),
                                assistDelayMaxMs = maxOf(it.assistDelayMaxMs, value.toInt() + 10)
                            )
                        }
                    }
                }
            )
            SliderRow(
                label = "Delay maximum",
                value = settings.assistDelayMaxMs.toFloat(),
                valueLabel = "${settings.assistDelayMaxMs} ms",
                range = 60f..200f,
                steps = 0,
                onChange = { value ->
                    scope.launch {
                        container.settings.update {
                            it.copy(assistDelayMaxMs = value.toInt().coerceAtLeast(it.assistDelayMinMs + 10))
                        }
                    }
                }
            )
            SliderRow(
                label = "Engage radius",
                value = settings.aimRadiusPx,
                valueLabel = "${settings.aimRadiusPx.toInt()} px",
                range = 100f..700f,
                steps = 0,
                onChange = { value ->
                    scope.launch { container.settings.update { it.copy(aimRadiusPx = value) } }
                }
            )
        }

        Panel {
            SectionTitle("Spray fingerprint", "Active weapon: ${settings.activeWeapon}")
            val stored = profiles[settings.activeWeapon]
            val samples = stored?.samples.orEmpty()
            Canvas(
                Modifier
                    .fillMaxWidth()
                    .height(120.dp)
                    .background(MaterialTheme.colorScheme.surfaceVariant, RoundedCornerShape(12.dp))
                    .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(12.dp))
            ) {
                if (samples.size >= 2) {
                    val maxDy = samples.maxOf { it.dy }.coerceAtLeast(1f)
                    val path = Path()
                    samples.forEachIndexed { index, sample ->
                        val x = size.width * sample.t.coerceIn(0f, 1f)
                        val y = size.height * (1f - (sample.dy / maxDy).coerceIn(0f, 1f))
                        if (index == 0) path.moveTo(x, y) else path.lineTo(x, y)
                    }
                    drawPath(path, AccentGreen, style = Stroke(width = 3f))
                }
            }
            Text(
                if (stored == null || stored.recordings == 0) "Generic curve — record sprays to make this weapon specific."
                else "${stored.recordings} recording(s), ${stored.samples.size} samples.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        Panel {
            SectionTitle("Weapons", "Three recorded sprays per weapon")
            SprayProfileRepository.COMMON_WEAPONS.forEach { weapon ->
                val profile = profiles[weapon]
                val active = weapon == settings.activeWeapon
                Row(
                    Modifier
                        .fillMaxWidth()
                        .padding(vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = weapon,
                        style = MaterialTheme.typography.bodyLarge,
                        color = if (active) AccentGreen else MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier
                            .weight(1f)
                            .clickable {
                                scope.launch { container.settings.update { it.copy(activeWeapon = weapon) } }
                            }
                    )
                    val recorded = profile != null && profile.recordings > 0
                    Tag(
                        text = if (recorded) "${profile?.recordings ?: 0} recorded" else "generic",
                        colour = if (recorded) AccentGreen else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    if (recorded) {
                        Text(
                            "✕",
                            style = MaterialTheme.typography.bodyLarge,
                            color = MaterialTheme.colorScheme.error,
                            modifier = Modifier
                                .padding(horizontal = 4.dp)
                                .clickable { container.sprays.clearWeapon(weapon) }
                        )
                    }
                }
            }
            SecondaryButton(text = "Record a spray", onClick = onOpenRecorder)
        }

        Text(
            "Aim only engages while a head point is tracked inside the radius. Without the accessibility service no touch is sent.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(bottom = 8.dp)
        )
    }
}

// ---------------------------------------------------------------------------
// Small settings building blocks used above. Declared file-private so the screen
// always compiles even if the shared component file is reorganised.
// ---------------------------------------------------------------------------

@Composable
private fun ToggleRow(
    label: String,
    description: String,
    checked: Boolean,
    onChange: (Boolean) -> Unit
) {
    Row(
        Modifier
            .fillMaxWidth()
            .padding(vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Column(Modifier.weight(1f)) {
            Text(
                text = label,
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = description,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Switch(checked = checked, onCheckedChange = onChange)
    }
}

@Composable
private fun SegmentedRow(
    options: List<String>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit
) {
    Row(
        Modifier
            .fillMaxWidth()
            .padding(vertical = 6.dp)
            .background(MaterialTheme.colorScheme.surfaceVariant, RoundedCornerShape(12.dp))
            .padding(4.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        options.forEachIndexed { index, option ->
            val selected = index == selectedIndex
            Box(
                Modifier
                    .weight(1f)
                    .background(
                        if (selected) AccentGreen.copy(alpha = 0.20f) else Color.Transparent,
                        RoundedCornerShape(9.dp)
                    )
                    .clickable { onSelect(index) }
                    .padding(vertical = 10.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = option,
                    style = MaterialTheme.typography.labelLarge,
                    color = if (selected) AccentGreen else MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
private fun SliderRow(
    label: String,
    value: Float,
    valueLabel: String,
    range: ClosedFloatingPointRange<Float>,
    steps: Int,
    onChange: (Float) -> Unit
) {
    Column(
        Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp)
    ) {
        Row(
            Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.weight(1f)
            )
            Text(
                text = valueLabel,
                style = MaterialTheme.typography.labelSmall,
                color = AccentGreen
            )
        }
        Slider(
            value = value.coerceIn(range.start, range.endInclusive),
            onValueChange = onChange,
            valueRange = range,
            steps = steps
        )
    }
}

@Composable
private fun Tag(text: String, colour: Color) {
    Box(
        Modifier
            .background(colour.copy(alpha = 0.16f), RoundedCornerShape(50))
            .padding(horizontal = 8.dp, vertical = 2.dp)
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall,
            color = colour
        )
    }
}
