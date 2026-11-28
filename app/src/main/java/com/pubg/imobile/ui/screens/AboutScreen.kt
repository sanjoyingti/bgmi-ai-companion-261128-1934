package com.pubg.imobile.ui.screens

import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.pubg.imobile.CompanionApp
import com.pubg.imobile.ui.MainViewModel
import com.pubg.imobile.ui.components.Caption
import com.pubg.imobile.ui.components.CompanionScreen
import com.pubg.imobile.ui.components.PanelCard
import com.pubg.imobile.ui.theme.WarnAmber

@Composable
fun AboutScreen(viewModel: MainViewModel, onBack: () -> Unit) {
    val context = LocalContext.current
    CompanionScreen(title = "About", subtitle = "Straight answers", onBack = onBack) {
        PanelCard(title = "What this is") {
            Caption("An independent companion that runs beside BGMI. It never installs anything inside the game and never edits a game file.")
            Caption("It reads the screen through Android's own capture permission, finds visible characters, and moves your aim with the accessibility service.")
        }
        PanelCard(title = "What this is not") {
            Caption("• Not a wallhack — hidden players stay hidden.")
            Caption("• Not a memory reader — no root, no hooks.")
            Caption("• Not a guaranteed-invisible mod. Krafton publishes no anti-cheat rules, so the promise is only 'hardest to spot'.")
        }
        PanelCard(title = "Which numbers are estimates") {
            Caption(
                "Every head marker is an estimate, drawn as the top band of the body box; there is no keypoint model. " +
                    "Enemy health is a reading of the bar on screen and is greyed out or shown as — when it is unsure. " +
                    "FPS, latency, drops, battery and temperature are measured, never invented.",
                color = WarnAmber
            )
        }
        PanelCard(title = "Identity") {
            Caption("Our own package: ${context.packageName}")
            Caption("The game's package: ${CompanionApp.BGMI_PACKAGE}")
            Caption("Namespace stays com.pubg.imobile; only the application id differs.")
        }
        Text(
            "BGMI itself cannot run on an emulator, so in-game detection, the installed check and real gestures can only be confirmed on a phone.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(Modifier.height(8.dp))
    }
}
