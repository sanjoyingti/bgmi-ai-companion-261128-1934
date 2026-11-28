package com.pubg.imobile.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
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
import com.pubg.imobile.ui.theme.DangerRed
import com.pubg.imobile.ui.theme.WarnAmber
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun LogScreen(viewModel: MainViewModel, onBack: () -> Unit) {
    val events by viewModel.events.collectAsState()
    val format = SimpleDateFormat("HH:mm:ss", Locale.US)

    CompanionScreen(title = "Event log", subtitle = "${events.size} stored (newest first)", onBack = onBack) {
        OutlinedButton(onClick = { viewModel.clearLog() }, modifier = Modifier.fillMaxWidth()) { Text("Clear log") }
        if (events.isEmpty()) {
            PanelCard { Caption("Nothing logged yet.") }
        } else {
            PanelCard {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    events.forEach { event ->
                        val colour = when (event.level) {
                            "ERROR" -> DangerRed
                            "WARN" -> WarnAmber
                            else -> MaterialTheme.colorScheme.onSurface
                        }
                        Text(
                            "${format.format(Date(event.timestamp))}  ${event.level}  ${event.type}",
                            style = MaterialTheme.typography.labelSmall,
                            color = colour
                        )
                        if (event.fields.isNotEmpty()) {
                            Caption(event.fields.entries.joinToString("  ") { "${it.key}=${it.value}" })
                        }
                    }
                }
            }
        }
    }
}
