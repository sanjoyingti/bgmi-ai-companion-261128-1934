@file:OptIn(kotlin.ExperimentalStdlibApi::class)

package com.pubg.imobile.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.pubg.imobile.model.AppSettings
import com.pubg.imobile.ui.MainViewModel
import com.pubg.imobile.ui.components.GhostButton
import com.pubg.imobile.ui.components.LabeledSlider
import com.pubg.imobile.ui.components.Note
import com.pubg.imobile.ui.components.ScreenScaffold
import com.pubg.imobile.ui.components.SectionCard
import com.pubg.imobile.ui.components.ToggleRow

private val PLAYER_PALETTE = listOf(-13900918, -14339462, -15011, -663707, -1830414)
private val BOT_PALETTE = listOf(-14043, -18307, -1837287, -1534698, -1051357)
private val BEAST_PALETTE = listOf(-5222913, -57697, -3599300, -7841967, -6038497)
private val SELF_PALETTE = listOf(-12728065, -4251856, -16711936, -1, -729922)

@Composable
fun PanelScreen(viewModel: MainViewModel, settings: AppSettings, onBack: () -> Unit) {
    ScreenScaffold(
        title = "Floating panel",
        subtitle = "Overlay permission is required; nothing is forced without it",
        onBack = onBack
    ) {
        SectionCard("Appearance") {
            LabeledSlider(
                label = "Transparency",
                value = settings.overlayAlpha,
                range = 0.2f..1f,
                valueText = "${(settings.overlayAlpha * 100).toInt()}%"
            ) { value -> viewModel.updateSettings { it.copy(overlayAlpha = value) } }
            LabeledSlider(
                label = "Window size",
                value = settings.overlayScale,
                range = 0.6f..1.6f,
                valueText = "%.2f×".format(settings.overlayScale)
            ) { value -> viewModel.updateSettings { it.copy(overlayScale = value) } }
        }

        SectionCard("Behaviour") {
            ToggleRow(
                label = "Edge snap",
                description = "The panel slides to the nearest side and remembers the last safe spot.",
                checked = settings.edgeSnap
            ) { value -> viewModel.updateSettings { it.copy(edgeSnap = value) } }
            ToggleRow(
                label = "Show bots",
                description = "On by default.",
                checked = settings.showBots
            ) { value -> viewModel.updateSettings { it.copy(showBots = value) } }
            GhostButton("Reset panel position") { viewModel.resetPanelPosition() }
            Note("The panel collapses to a dot by itself when the game covers it, and logs OVERLAY_OBSCURED.")
        }

        SectionCard("Box colours") {
            ColourRow("Player", PLAYER_PALETTE, settings.colorPlayer) { colour ->
                viewModel.updateSettings { it.copy(colorPlayer = colour) }
            }
            ColourRow("Bot", BOT_PALETTE, settings.colorBot) { colour ->
                viewModel.updateSettings { it.copy(colorBot = colour) }
            }
            ColourRow("Beast", BEAST_PALETTE, settings.colorBeast) { colour ->
                viewModel.updateSettings { it.copy(colorBeast = colour) }
            }
            ColourRow("Self (excluded from aim)", SELF_PALETTE, settings.colorSelf) { colour ->
                viewModel.updateSettings { it.copy(colorSelf = colour) }
            }
            Note("Each swatch previews live on the overlay boxes as soon as you tap it.")
        }
    }
}

@Composable
private fun ColourRow(
    label: String,
    palette: List<Int>,
    selected: Int,
    onPick: (Int) -> Unit
) {
    Text(label, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
    Row(
        Modifier
            .padding(vertical = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        palette.forEach { colour ->
            ColourSwatch(colour = colour, selected = colour == selected) { onPick(colour) }
        }
    }
}

@Composable
private fun ColourSwatch(colour: Int, selected: Boolean, onPick: () -> Unit) {
    Box(
        Modifier
            .size(34.dp)
            .clip(CircleShape)
            .background(Color(colour))
            .border(
                width = if (selected) 3.dp else 1.dp,
                color = if (selected) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.outline,
                shape = CircleShape
            )
            .clickable { onPick() }
    )
}
