package com.pubg.imobile.ui.screens

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.unit.dp
import com.pubg.imobile.model.SprayProfile
import com.pubg.imobile.ui.MainViewModel
import com.pubg.imobile.ui.components.Caption
import com.pubg.imobile.ui.components.CompanionScreen
import com.pubg.imobile.ui.components.PanelCard

@Composable
fun RecorderScreen(viewModel: MainViewModel, onBack: () -> Unit) {
    val recorder by viewModel.recorder.collectAsState()
    val profiles by viewModel.sprays.collectAsState()

    val stored: SprayProfile? = profiles[recorder.weapon]
    val curve = stored?.takeIf { !it.generic }?.samples.orEmpty()
    val pending = recorder.pending

    CompanionScreen(title = "Spray recorder", subtitle = "Three takes per weapon, then the curve is yours", onBack = onBack) {

        PanelCard(title = "How to record") {
            Caption("Stand still, aim at a wall, press Record, then hold fire and do not drag. The companion samples the pull it applies and stores the shape. Repeats are rescaled per shot so it never looks machine-perfect.")
            Caption("A weapon with no takes falls back to the generic default curve.")
        }

        PanelCard(title = "Weapon") {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                viewModel.weapons().take(4).forEach { weapon ->
                    FilterChip(
                        selected = recorder.weapon == weapon,
                        onClick = { viewModel.setWeapon(weapon) },
                        label = { Text(weapon) }
                    )
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                viewModel.weapons().drop(4).forEach { weapon ->
                    FilterChip(
                        selected = recorder.weapon == weapon,
                        onClick = { viewModel.setWeapon(weapon) },
                        label = { Text(weapon) }
                    )
                }
            }
        }

        PanelCard(title = "Curve — ${recorder.weapon}") {
            Caption(
                when {
                    stored == null || stored.generic -> "Generic default curve in use."
                    else -> "Your curve, ${stored.recordings} take(s) stored, ${stored.samples.size} samples."
                }
            )
            Plot(points = if (pending.isNotEmpty()) pending.map { it.dy } else curve.map { it.dy })
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                Button(
                    onClick = { if (recorder.recording) viewModel.stopRecording() else viewModel.startRecording() },
                    modifier = Modifier.weight(1f)
                ) { Text(if (recorder.recording) "Stop take" else "Record take ${recorder.takes + 1}") }
                OutlinedButton(onClick = { viewModel.clearWeapon(recorder.weapon) }, modifier = Modifier.weight(1f)) {
                    Text("Clear weapon")
                }
            }
            recorder.message?.let { Caption(it, MaterialTheme.colorScheme.primary) }
        }
    }
}

@Composable
private fun Plot(points: List<Float>) {
    val accent = MaterialTheme.colorScheme.primary
    Canvas(
        Modifier
            .fillMaxWidth()
            .height(120.dp)
    ) {
        if (points.size < 2) {
            drawLine(Color.DarkGray, Offset(0f, size.height / 2), Offset(size.width, size.height / 2), 2f)
            return@Canvas
        }
        val max = points.max().coerceAtLeast(1f)
        val path = Path()
        points.forEachIndexed { index, value ->
            val x = size.width * index / (points.size - 1).toFloat()
            val y = size.height - (value / max) * size.height
            if (index == 0) path.moveTo(x, y) else path.lineTo(x, y)
        }
        drawPath(path, accent, style = androidx.compose.ui.graphics.drawscope.Stroke(width = 4f))
    }
}
