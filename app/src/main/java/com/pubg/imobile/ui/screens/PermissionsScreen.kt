package com.pubg.imobile.ui.screens

import android.content.Intent
import android.provider.Settings
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import android.net.Uri
import com.pubg.imobile.ui.MainViewModel
import com.pubg.imobile.ui.components.Caption
import com.pubg.imobile.ui.components.CompanionScreen
import com.pubg.imobile.ui.components.PanelCard
import com.pubg.imobile.ui.components.PermissionRow
import com.pubg.imobile.ui.components.StatePill
import com.pubg.imobile.ui.theme.WarnAmber

@Composable
fun PermissionsScreen(
    viewModel: MainViewModel,
    onBack: () -> Unit,
    onOpenOverlaySettings: () -> Unit,
    onOpenAccessibilitySettings: () -> Unit,
    onOpenBatterySettings: () -> Unit,
    onRequestCapture: () -> Unit
) {
    val context = LocalContext.current
    val overlay by viewModel.overlay.collectAsState()
    val accessibility by viewModel.accessibility.collectAsState()
    val battery by viewModel.batteryExempt.collectAsState()
    val notifications by viewModel.notifications.collectAsState()
    val capture by viewModel.engine.collectAsState()
    val gameInstalled by viewModel.gameInstalled.collectAsState()

    CompanionScreen(
        title = "Permissions",
        subtitle = "Each row shows its real live state",
        onBack = onBack
    ) {
        PanelCard(title = "Game") {
            androidx.compose.foundation.layout.Row(verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
                Text(
                    "Game installed",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.weight(1f)
                )
                StatePill(ok = gameInstalled, onText = "YES", offText = "NO")
            }
            Caption("Checked against the game's own package (com.pubg.imobile).")
        }

        PermissionRow(
            title = "Draw over other apps",
            subtitle = "Needed for the floating panel and the boxes over the game.",
            granted = overlay,
            actionLabel = "Open overlay settings",
            onAction = onOpenOverlaySettings
        )

        PermissionRow(
            title = "Accessibility service",
            subtitle = "Lets the companion move your aim with real touches.",
            granted = accessibility,
            actionLabel = "Open accessibility settings",
            onAction = onOpenAccessibilitySettings
        )
        PanelCard {
            androidx.compose.foundation.layout.Row(verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
                Text(
                    "Accessibility: ${if (accessibility) "on" else "off"}",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.weight(1f)
                )
                StatePill(ok = accessibility)
            }
            Caption(
                "Samsung / Android 13+ requires App info → ⋮ → Allow restricted settings before the toggle stays on.",
                color = WarnAmber
            )
            Caption("This app is its own separate app and does not replace BGMI.")
        }

        PermissionRow(
            title = "Battery exemption",
            subtitle = "Stops Android freezing the companion mid-match.",
            granted = battery,
            actionLabel = "Open battery settings",
            onAction = onOpenBatterySettings
        )

        PermissionRow(
            title = "Notifications",
            subtitle = "The permanent notice with its Stop action.",
            granted = notifications,
            actionLabel = "Open notification settings",
            onAction = {
                runCatching {
                    context.startActivity(
                        Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS)
                            .putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
                            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    )
                }
            }
        )

        PermissionRow(
            title = "Screen capture",
            subtitle = "Android's own prompt. Needs re-granting after a reboot.",
            granted = capture.captureActive,
            actionLabel = "Request capture",
            onAction = onRequestCapture
        )

        PanelCard(title = "Capture consent") {
            Caption("Android shows its own record-screen dialog. Frames never leave the phone.")
            TextButton(onClick = {
                runCatching {
                    context.startActivity(
                        Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:${context.packageName}"))
                            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    )
                }
            }) { Text("Re-check overlay permission") }
        }
        Spacer(Modifier.height(8.dp))
    }
}
