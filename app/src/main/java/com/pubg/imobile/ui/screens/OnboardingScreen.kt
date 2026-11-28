package com.pubg.imobile.ui.screens

import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.pubg.imobile.ui.components.Caption
import com.pubg.imobile.ui.components.CompanionScreen
import com.pubg.imobile.ui.components.PanelCard
import com.pubg.imobile.ui.theme.WarnAmber

@Composable
fun OnboardingScreen(onAccept: () -> Unit) {
    CompanionScreen(
        title = "Before you start",
        subtitle = "Read once, then accept"
    ) {
        PanelCard(title = "What this app is") {
            Caption(
                "A separate companion app that watches the screen the way your eyes do. It reads the " +
                    "picture Android already hands out, finds players and bots, and moves your aim with " +
                    "real Android touches. Nothing is installed inside BGMI and no game file is edited."
            )
        }
        PanelCard(title = "What it does not do") {
            Caption("• No root, no memory reading, no game-file patching.")
            Caption("• It cannot see players behind walls — only what is on screen.")
            Caption("• Enemy health is read from the bar on screen. If the bar is not visible it shows —.")
            Caption("• Numbers like latency, FPS and temperature are measured, never guessed.")
        }
        PanelCard(title = "Consent") {
            Caption("Screen capture is required. Frames stay in memory; only the AI model download uses the internet.")
            Caption("The touch layer uses Android's accessibility service, limited to the game's package.")
        }
        PanelCard(title = "Ban risk, honestly") {
            Caption(
                "No anti-cheat publishes what it checks, so nobody can promise invisibility. This app is " +
                    "built to be as quiet as possible: gestures go through Android's own accessibility route, " +
                    "and aim waits a human 60–110 ms before sliding instead of snapping.",
                color = WarnAmber
            )
        }
        Spacer(Modifier.height(4.dp))
        Button(onClick = onAccept, modifier = Modifier.height(52.dp)) {
            Text("I understand — continue", style = MaterialTheme.typography.titleMedium)
        }
    }
}
