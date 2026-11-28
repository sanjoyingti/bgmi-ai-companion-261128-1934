package com.pubg.imobile.data

import android.content.Context
import com.pubg.imobile.model.SecurityEvent
import com.pubg.imobile.model.SecurityEventType
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.serialization.json.Json
import java.io.File

class SecurityLogRepository(
    private val context: Context,
    private val scope: CoroutineScope
) {

    private val json = Json { ignoreUnknownKeys = true; encodeDefaults = true }
    private val file = File(context.filesDir, "security_events.log")
    private val lock = Any()

    private val _events = MutableStateFlow<List<SecurityEvent>>(emptyList())
    val events: StateFlow<List<SecurityEvent>> = _events.asStateFlow()

    init {
        scope.launch(Dispatchers.IO) { load() }
    }

    fun log(type: SecurityEventType, level: String = "INFO", vararg fields: Pair<String, String>) {
        val event = SecurityEvent(
            type = type.name,
            level = level,
            timestamp = System.currentTimeMillis(),
            fields = fields.toMap()
        )
        _events.value = (listOf(event) + _events.value).take(MAX_EVENTS)
        scope.launch(Dispatchers.IO) { append(event) }
    }

    fun clear() {
        _events.value = emptyList()
        scope.launch(Dispatchers.IO) { runCatching { file.delete() } }
    }

    private fun append(event: SecurityEvent) {
        synchronized(lock) {
            runCatching {
                file.appendText(json.encodeToString(SecurityEvent.serializer(), event) + "\n")
                val lines = file.readLines()
                if (lines.size > MAX_EVENTS) {
                    file.writeText(lines.takeLast(MAX_EVENTS).joinToString("\n") + "\n")
                }
            }
        }
    }

    private fun load() {
        synchronized(lock) {
            if (!file.exists()) return
            val parsed = runCatching {
                file.readLines()
                    .mapNotNull { line ->
                        if (line.isBlank()) null else
                            runCatching { json.decodeFromString(SecurityEvent.serializer(), line) }.getOrNull()
                    }
                    .sortedByDescending { it.timestamp }
                    .take(MAX_EVENTS)
            }.getOrDefault(emptyList())
            _events.value = parsed
        }
    }

    companion object {
        private const val MAX_EVENTS = 500
    }
}
