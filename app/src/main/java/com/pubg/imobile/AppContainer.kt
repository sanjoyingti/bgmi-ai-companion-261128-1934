package com.pubg.imobile

import android.app.Application
import com.pubg.imobile.data.ModelRepository
import com.pubg.imobile.data.SecurityLogRepository
import com.pubg.imobile.data.SettingsRepository
import com.pubg.imobile.data.SprayProfileRepository
import com.pubg.imobile.engine.CompanionEngine
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

class AppContainer(private val app: Application) {

    val appScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    val settings = SettingsRepository(app)
    val securityLog = SecurityLogRepository(app, CoroutineScope(SupervisorJob() + Dispatchers.IO))
    val models = ModelRepository(app, securityLog, CoroutineScope(SupervisorJob() + Dispatchers.IO))
    val sprays = SprayProfileRepository(app, CoroutineScope(SupervisorJob() + Dispatchers.IO))

    val engine = CompanionEngine(app, settings, securityLog, models, sprays, appScope)

    fun logCrashRecoveryIfNeeded() {
        val flag = runCatching {
            java.io.File(app.filesDir, "engine_running.flag").exists()
        }.getOrDefault(false)
        if (flag) {
            securityLog.log(
                com.pubg.imobile.model.SecurityEventType.CRASH_RECOVERED,
                "WARN",
                "reason" to "Engine flag found at startup"
            )
            runCatching { java.io.File(app.filesDir, "engine_running.flag").delete() }
        }
    }

    fun markEngineRunning(running: Boolean) {
        appScope.launch(Dispatchers.IO) {
            val file = java.io.File(app.filesDir, "engine_running.flag")
            runCatching {
                if (running) file.writeText("1") else if (file.exists()) file.delete()
            }
        }
    }
}
