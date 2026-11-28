package com.pubg.imobile.data

import android.content.Context
import com.pubg.imobile.model.SprayProfile
import com.pubg.imobile.model.SpraySample
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.json.Json
import java.io.File

class SprayProfileRepository(context: Context, private val scope: CoroutineScope) {

    private val json = Json { ignoreUnknownKeys = true; encodeDefaults = true }
    private val file = File(context.filesDir, "spray_profiles.json")

    private val _profiles = MutableStateFlow<Map<String, SprayProfile>>(emptyMap())
    val profiles: StateFlow<Map<String, SprayProfile>> = _profiles.asStateFlow()

    init {
        scope.launch(Dispatchers.IO) { load() }
    }

    fun profileFor(weapon: String): SprayProfile {
        val stored = _profiles.value[weapon]
        if (stored != null && stored.samples.size >= 3 && !stored.generic) return stored
        return genericProfile(weapon)
    }

    fun isGeneric(weapon: String): Boolean {
        val stored = _profiles.value[weapon]
        return stored == null || stored.samples.size < 3 || stored.generic
    }

    fun record(weapon: String, samples: List<SpraySample>) {
        if (samples.size < 3) return
        val existing = _profiles.value[weapon]
        val merged = existing?.takeIf { !it.generic }?.samples.orEmpty() + samples
        val trimmed = if (merged.size > MAX_SAMPLES) merged.takeLast(MAX_SAMPLES) else merged
        val profile = SprayProfile(
            weapon = weapon,
            samples = trimmed,
            generic = false,
            recordings = (existing?.recordings ?: 0) + 1
        )
        _profiles.value = _profiles.value + (weapon to profile)
        persist()
    }

    fun clearWeapon(weapon: String) {
        _profiles.value = _profiles.value - weapon
        persist()
    }

    /** Deterministic generic curve — shape of a typical assault-rifle climb, then a settle. */
    private fun genericProfile(weapon: String): SprayProfile {
        val samples = ArrayList<SpraySample>(24)
        for (i in 0 until 24) {
            val t = i / 23f
            val climb = 1f - (1f - t) * (1f - t)
            val wobble = kotlin.math.sin(t * 9.1f) * 0.12f
            samples.add(SpraySample(t = t, dy = (climb * 26f) + wobble * 6f))
        }
        return SprayProfile(weapon = weapon, samples = samples, generic = true, recordings = 0)
    }

    private fun persist() {
        val snapshot = _profiles.value.values.toList()
        scope.launch(Dispatchers.IO) {
            runCatching {
                file.writeText(json.encodeToString(ListSerializer(SprayProfile.serializer()), snapshot))
            }
        }
    }

    private fun load() {
        if (!file.exists()) return
        val parsed = runCatching {
            json.decodeFromString(ListSerializer(SprayProfile.serializer()), file.readText())
        }.getOrDefault(emptyList())
        _profiles.value = parsed.associateBy { it.weapon }
    }

    companion object {
        private const val MAX_SAMPLES = 180
        val COMMON_WEAPONS = listOf("M416", "AKM", "Beryl M762", "M249", "UMP45", "Vector", "groza", "generic")
    }
}
