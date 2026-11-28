package com.pubg.imobile

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.media.projection.MediaProjectionManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.core.content.ContextCompat
import com.pubg.imobile.capture.CaptureService
import com.pubg.imobile.ui.AppNavHost
import com.pubg.imobile.ui.MainViewModel
import com.pubg.imobile.ui.Routes
import com.pubg.imobile.ui.theme.CompanionTheme

class MainActivity : ComponentActivity() {

    private val viewModel: MainViewModel by viewModels()
    private val consentVisible = mutableStateOf(false)

    private val captureLauncher =
        registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
            val data = result.data
            if (result.resultCode == RESULT_OK && data != null) {
                CaptureService.startContext(this, result.resultCode, data)
            } else {
                viewModel.noteCaptureDeclined()
            }
        }

    private val notificationLauncher =
        registerForActivityResult(ActivityResultContracts.RequestPermission()) {
            beginConsent()
        }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            CompanionTheme {
                val ready by viewModel.ready.collectAsState()
                val settings by viewModel.settings.collectAsState()
                Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
                    if (!ready) {
                        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                            CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
                        }
                    } else {
                        AppNavHost(
                            viewModel = viewModel,
                            startRoute = if (settings.onboardingDone) Routes.HOME else Routes.ONBOARDING,
                            onRequestCapture = ::requestCapture,
                            onOpenOverlaySettings = ::openOverlaySettings,
                            onOpenAccessibilitySettings = ::openAccessibilitySettings,
                            onOpenBatterySettings = ::openBatterySettings
                        )
                    }
                }
                if (consentVisible.value) {
                    AlertDialog(
                        onDismissRequest = { consentVisible.value = false },
                        title = { Text("Screen capture consent") },
                        text = {
                            Text(
                                "Android will now ask whether this app may record your screen. " +
                                    "The companion needs that to see the game. Frames stay in memory, " +
                                    "nothing is uploaded and nothing is written inside BGMI."
                            )
                        },
                        confirmButton = {
                            TextButton(onClick = ::launchProjectionPrompt) { Text("Continue") }
                        },
                        dismissButton = {
                            TextButton(onClick = { consentVisible.value = false }) { Text("Cancel") }
                        }
                    )
                }
            }
        }
    }

    private fun requestCapture() {
        val needsNotification = Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS) !=
            PackageManager.PERMISSION_GRANTED
        if (needsNotification) {
            notificationLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        } else {
            beginConsent()
        }
    }

    private fun beginConsent() {
        consentVisible.value = true
    }

    private fun launchProjectionPrompt() {
        consentVisible.value = false
        val manager = getSystemService(MediaProjectionManager::class.java)
        val intent = runCatching { manager?.createScreenCaptureIntent() }.getOrNull()
        if (intent == null) {
            viewModel.noteCaptureUnavailable()
            return
        }
        captureLauncher.launch(intent)
    }

    private fun openOverlaySettings() {
        runCatching {
            startActivity(
                Intent(
                    Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                    Uri.parse("package:$packageName")
                )
            )
        }
    }

    private fun openAccessibilitySettings() {
        runCatching { startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)) }
    }

    private fun openBatterySettings() {
        runCatching {
            startActivity(
                Intent(
                    Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS,
                    Uri.parse("package:$packageName")
                )
            )
        }
    }
}
