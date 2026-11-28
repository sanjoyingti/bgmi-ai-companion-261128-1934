package com.pubg.imobile.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.pubg.imobile.data.DownloadState
import com.pubg.imobile.model.MODEL_CATALOG
import com.pubg.imobile.model.ModelInfo
import com.pubg.imobile.ui.MainViewModel
import com.pubg.imobile.ui.components.Caption
import com.pubg.imobile.ui.components.CompanionScreen
import com.pubg.imobile.ui.components.PanelCard
import com.pubg.imobile.ui.theme.DangerRed

@Composable
fun ModelsScreen(viewModel: MainViewModel, onBack: () -> Unit) {
    val downloads by viewModel.downloads.collectAsState()
    val settings by viewModel.settings.collectAsState()
    val refresh = remember { mutableStateOf(0) }
    val checksums = remember(downloads, settings.activeModelId, refresh.value) {
        MODEL_CATALOG.associate { info -> info.id to viewModel.checksumOf(info.id) }
    }
    val installed = remember(downloads, settings.activeModelId, refresh.value) {
        MODEL_CATALOG.associate { info -> info.id to (viewModel.isModelInstalled(info.id) == true) }
    }
    val anyInstalled = installed.values.any { it }

    CompanionScreen(
        title = "Detection models",
        subtitle = "The AI brain files, downloaded once",
        onBack = onBack
    ) {
        if (!anyInstalled) {
            PanelCard {
                Text("No model installed", style = MaterialTheme.typography.titleMedium, color = DangerRed)
                Caption("The AI cannot start until one detector is downloaded and verified.")
            }
        }
        if (installed[settings.activeModelId] != true) {
            PanelCard {
                Caption("The selected model is not on disk. Pick an installed one.", color = DangerRed)
            }
        }

        MODEL_CATALOG.forEach { info ->
            ModelCard(
                info = info,
                installed = installed[info.id] == true,
                active = settings.activeModelId == info.id,
                state = downloads[info.id],
                checksum = checksums[info.id],
                sizeBytes = viewModel.modelSize(info.id),
                onDownload = { viewModel.downloadModel(info.id) },
                onVerify = { viewModel.verifyModel(info.id) },
                onSelect = { viewModel.selectModel(info.id) },
                onDelete = {
                    viewModel.deleteModel(info.id)
                    refresh.value++
                }
            )
        }
        Caption("Checksums are SHA-256 of the file actually on disk, recorded at download time. A mismatch blocks loading.")
    }
}

@Composable
private fun ModelCard(
    info: ModelInfo,
    installed: Boolean,
    active: Boolean,
    state: DownloadState?,
    checksum: String?,
    sizeBytes: Long,
    onDownload: () -> Unit,
    onVerify: () -> Unit,
    onSelect: () -> Unit,
    onDelete: () -> Unit
) {
    PanelCard(title = info.name) {
        Caption(info.description)
        Caption("Approx ${info.approxBytes / 1_000_000} MB · input ${info.inputSize}×${info.inputSize} · ${info.labels.size} labels")
        Caption(if (installed) "On disk: ${sizeBytes / 1_000_000} MB" else "Not installed")
        Caption("SHA-256: ${checksum?.take(24) ?: "—"}")
        when (state) {
            is DownloadState.Running -> {
                val fraction = if (state.total > 0) state.bytes.toFloat() / state.total else 0f
                Caption("Downloading ${(fraction * 100).toInt()}%")
            }
            is DownloadState.Failed -> Caption("Failed: ${state.message}", color = DangerRed)
            else -> Unit
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
            Button(onClick = onDownload, modifier = Modifier.weight(1f)) {
                Text(if (installed) "Re-download" else "Download")
            }
            OutlinedButton(onClick = onVerify, enabled = installed, modifier = Modifier.weight(1f)) {
                Text("Verify")
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
            FilterChip(
                selected = active,
                onClick = onSelect,
                label = { Text(if (active) "Active model" else "Use this") }
            )
            OutlinedButton(onClick = onDelete, enabled = installed) { Text("Delete") }
        }
    }
}
