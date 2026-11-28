package com.pubg.imobile.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import com.pubg.imobile.ui.screens.AboutScreen
import com.pubg.imobile.ui.screens.AimScreen
import com.pubg.imobile.ui.screens.DashboardScreen
import com.pubg.imobile.ui.screens.DetectionScreen
import com.pubg.imobile.ui.screens.HomeScreen
import com.pubg.imobile.ui.screens.LogScreen
import com.pubg.imobile.ui.screens.ModelsScreen
import com.pubg.imobile.ui.screens.OnboardingScreen
import com.pubg.imobile.ui.screens.PanelSettingsScreen
import com.pubg.imobile.ui.screens.PerformanceScreen
import com.pubg.imobile.ui.screens.PermissionsScreen
import com.pubg.imobile.ui.screens.RecorderScreen
import kotlinx.coroutines.delay

@Composable
fun AppNavHost(
    viewModel: MainViewModel,
    startRoute: String,
    onRequestCapture: () -> Unit,
    onOpenOverlaySettings: () -> Unit,
    onOpenAccessibilitySettings: () -> Unit,
    onOpenBatterySettings: () -> Unit
) {
    val nav = rememberNavController()
    val notice by viewModel.notice.collectAsState()

    LaunchedEffect(notice) {
        if (notice != null) {
            delay(3800)
            viewModel.dismissNotice()
        }
    }

    Box(Modifier.fillMaxSize()) {
        NavHost(navController = nav, startDestination = startRoute) {
            composable(Routes.ONBOARDING) {
                OnboardingScreen(
                    onAccept = {
                        viewModel.markOnboardingDone()
                        nav.navigate(Routes.PERMISSIONS) { popUpTo(Routes.ONBOARDING) { inclusive = true } }
                    }
                )
            }
            composable(Routes.HOME) {
                HomeScreen(
                    viewModel = viewModel,
                    onRequestCapture = onRequestCapture,
                    onNavigate = { nav.navigate(it) }
                )
            }
            composable(Routes.PERMISSIONS) {
                PermissionsScreen(
                    viewModel = viewModel,
                    onBack = { nav.popBackStack() },
                    onOpenOverlaySettings = onOpenOverlaySettings,
                    onOpenAccessibilitySettings = onOpenAccessibilitySettings,
                    onOpenBatterySettings = onOpenBatterySettings,
                    onRequestCapture = onRequestCapture
                )
            }
            composable(Routes.DASHBOARD) {
                DashboardScreen(
                    viewModel = viewModel,
                    onBack = { nav.popBackStack() },
                    onRequestCapture = onRequestCapture,
                    onOpenOverlaySettings = onOpenOverlaySettings
                )
            }
            composable(Routes.PANEL) {
                PanelSettingsScreen(viewModel = viewModel, onBack = { nav.popBackStack() })
            }
            composable(Routes.DETECTION) {
                DetectionScreen(viewModel = viewModel, onBack = { nav.popBackStack() })
            }
            composable(Routes.PERFORMANCE) {
                PerformanceScreen(viewModel = viewModel, onBack = { nav.popBackStack() })
            }
            composable(Routes.AIM) {
                AimScreen(viewModel = viewModel, onBack = { nav.popBackStack() })
            }
            composable(Routes.RECORDER) {
                RecorderScreen(viewModel = viewModel, onBack = { nav.popBackStack() })
            }
            composable(Routes.MODELS) {
                ModelsScreen(viewModel = viewModel, onBack = { nav.popBackStack() })
            }
            composable(Routes.LOG) {
                LogScreen(viewModel = viewModel, onBack = { nav.popBackStack() })
            }
            composable(Routes.ABOUT) {
                AboutScreen(viewModel = viewModel, onBack = { nav.popBackStack() })
            }
        }

        if (notice != null) {
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.surfaceVariant,
                modifier = Modifier.align(Alignment.BottomCenter).padding(16.dp)
            ) {
                Text(
                    notice.orEmpty(),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)
                )
            }
        }
    }
}
