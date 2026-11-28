package com.pubg.imobile.ui.screens

import android.os.SystemClock
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.pubg.imobile.CompanionApp
import com.pubg.imobile.data.SprayProfileRepository
import com.pubg.imobile.model.AppSettings
import com.pubg.imobile.model.SpraySample
import com.pubg.imobile.ui.MainViewModel
import com.pubg.imobile.ui.components.Panel
import com.pubg.imobile.ui.components.ScreenScaffold
import com.pubg.imobile.ui.components.SectionTitle
import com.pubg.imobile.ui.theme.AccentGreen
import kotlinx.coroutines.launch

@Composable
fun SprayRecorderScreen(
    settings: AppSettings,
    viewModel: MainViewModel,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val container = remember { (context.applicationContext as CompanionApp).container }
    val scope = rememberCoroutineScope()
    val profiles by container.sprays.profiles.collectAsStateWithLifecycle()

    var weapon by remember { mutableStateOf(settings.activeWeapon.ifBlank { "M416" }) }
    var recording by remember { mutableStateOf(false) }
    var samples by remember { mutableStateOf<List<SpraySample>>(emptyList()) }
    var dragStart by remember { mutableLongStateOf(0L) }
    var savedMessage by remember { mutableStateOf<String?>(null) }

    ScreenScaffold(
        title = "Record a spray",
        subtitle = "Three recordings per weapon replace the generic curve",
        onBack = onBack
    ) {
        Panel {
            SectionTitle("Weapon")
            OutlinedTextField(
                value = weapon,
                onValueChange = { weapon = it.take(24) },
                label = { Text("Weapon name") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            Row(
                Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                SprayProfileRepository.COMMON_WEAPONS.forEach { preset ->
                    val selected = preset == weapon
                    Text(
                        text = preset,
                        style = MaterialTheme.typography.labelSmall,
                        color = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier
                            .background(
                                if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant,
                                RoundedCornerShape(8.dp)
                            )
                            .clickable {
                                weapon = preset
                                scope.launch { container.settings.update { it.copy(activeWeapon = preset) } }
                            }
                            .padding(horizontal = 10.dp, vertical = 6.dp)
                    )
                }
            }
        }

        Panel {
            SectionTitle("Recording pad")
            Text(
                "Hold Record, then drag on the pad the way you pull down",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Box(
                Modifier
                    .fillMaxWidth()
                    .height(190.dp)
                    .background(MaterialTheme.colorScheme.surfaceVariant, RoundedCornerShape(14.dp))
                    .border(
                        width = if (recording) 2.dp else 1.dp,
                        color = if (recording) AccentGreen else MaterialTheme.colorScheme.outline,
                        shape = RoundedCornerShape(14.dp)
                    )
                    .pointerInput(recording) {
                        if (recording) {
                            detectDragGestures(
                                onDragStart = { dragStart = SystemClock.elapsedRealtime() },
                                onDrag = { change, amount ->
                                    change.consume()
                                    if (samples.size < 120) {
                                        samples = samples + SpraySample(
                                            t = (SystemClock.elapsedRealtime() - dragStart).toFloat(),
                                            dy = amount.y
                                        )
                                    }
                                }
                            )
                        }
                    },
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = if (recording) "Recording — ${samples.size} samples" else "Press Record first",
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center
                )
            }
            SprayPrimaryButton(
                text = if (recording) "Stop recording" else "Record",
                onClick = {
                    if (recording) {
                        recording = false
                    } else {
                        samples = emptyList()
                        savedMessage = null
                        recording = true
                    }
                }
            )
            SprayPrimaryButton(
                text = "Save spray for $weapon",
                enabled = samples.size >= 3 && weapon.isNotBlank() && !recording,
                onClick = {
                    val name = weapon.trim().ifBlank { "generic" }
                    val maxT = samples.maxOf { it.t }.coerceAtLeast(1f)
                    val normalized = samples.map { SpraySample(t = it.t / maxT, dy = it.dy) }
                    container.sprays.record(name, normalized)
                    scope.launch { container.settings.update { it.copy(activeWeapon = name) } }
                    samples = emptyList()
                    savedMessage = "Saved ${normalized.size} samples for $name"
                }
            )
            if (samples.isNotEmpty() && !recording) {
                SprayDangerButton(text = "Discard ${samples.size} samples") { samples = emptyList() }
            }
            savedMessage?.let {
                Text(it, style = MaterialTheme.typography.bodyMedium, color = AccentGreen)
            }
        }

        Panel {
            SectionTitle("Saved profiles")
            if (profiles.isEmpty()) {
                Text(
                    "Nothing recorded yet — every weapon replays the generic curve.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            } else {
                profiles.values.forEach { profile ->
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .padding(vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            profile.weapon,
                            style = MaterialTheme.typography.bodyLarge,
                            color = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.weight(1f)
                        )
                        SprayTag("${profile.recordings}×", AccentGreen)
                        Text(
                            "✕",
                            style = MaterialTheme.typography.bodyLarge,
                            color = MaterialTheme.colorScheme.error,
                            modifier = Modifier
                                .padding(start = 10.dp)
                                .clickable { container.sprays.clearWeapon(profile.weapon) }
                        )
                    }
                }
            }
            SprayStatRow("Active weapon", settings.activeWeapon)
            SprayStatRow("Sample buffer", "${samples.size} of 120")
        }

        Text(
            "Recordings are stored on the device as a downward sample curve and replayed with a slight per-shot rescale.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(bottom = 8.dp)
        )
    }
}

// ---------------------------------------------------------------- local widgets

@Composable
private fun SprayPrimaryButton(
    text: String,
    enabled: Boolean = true,
    onClick: () -> Unit
) {
    Button(
        onClick = onClick,
        enabled = enabled,
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 10.dp)
    ) {
        Text(text)
    }
}

@Composable
private fun SprayDangerButton(
    text: String,
    onClick: () -> Unit
) {
    OutlinedButton(
        onClick = onClick,
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 8.dp)
    ) {
        Text(text, color = MaterialTheme.colorScheme.error)
    }
}

@Composable
private fun SprayTag(text: String, colour: Color) {
    Text(
        text = text,
        style = MaterialTheme.typography.labelSmall,
        color = colour,
        modifier = Modifier
            .background(colour.copy(alpha = 0.14f), RoundedCornerShape(6.dp))
            .padding(horizontal = 7.dp, vertical = 2.dp)
    )
}

@Composable
private fun SprayStatRow(label: String, value: String) {
    Row(
        Modifier
            .fillMaxWidth()
            .padding(vertical = 2.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.weight(1f)
        )
        Text(
            text = value,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurface
        )
    }
}
