package com.pubg.imobile.engine

import com.pubg.imobile.model.HudMap
import com.pubg.imobile.model.HudRegion
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.json.Json

/**
 * HUD cloak. Regions are stored per resolution in fractions of the screen, so a rotation or
 * capture-size change forces a rebuild instead of silently drifting.
 */
object HudCloak {

    private val json = Json { ignoreUnknownKeys = true; encodeDefaults = true }
    private val serializer = ListSerializer(HudMap.serializer())

    fun load(raw: String): List<HudMap> {
        if (raw.isBlank()) return emptyList()
        return runCatching { json.decodeFromString(serializer, raw) }.getOrDefault(emptyList())
    }

    fun encode(maps: List<HudMap>): String = json.encodeToString(serializer, maps)

    fun forScreen(maps: List<HudMap>, width: Int, height: Int): HudMap =
        maps.firstOrNull { it.widthPx == width && it.heightPx == height } ?: default(width, height)

    fun withMap(maps: List<HudMap>, map: HudMap): List<HudMap> =
        (maps.filterNot { it.widthPx == map.widthPx && it.heightPx == map.heightPx } + map)
            .takeLast(6)

    /**
     * Default layout for a portrait-rotated game screen: compass strip on top, minimap top-right,
     * kill feed under it, teammate bars on the left, health/ammo strip along the bottom.
     */
    fun default(width: Int, height: Int): HudMap = HudMap(
        widthPx = width,
        heightPx = height,
        regions = listOf(
            HudRegion("compass", 0.20f, 0.00f, 0.80f, 0.055f),
            HudRegion("minimap", 0.72f, 0.045f, 1.00f, 0.245f),
            HudRegion("kill_feed", 0.62f, 0.25f, 1.00f, 0.40f),
            HudRegion("teammates", 0.00f, 0.20f, 0.22f, 0.55f),
            HudRegion("health_ammo", 0.22f, 0.90f, 0.80f, 1.00f),
            HudRegion("movement", 0.00f, 0.72f, 0.30f, 0.98f)
        )
    )

    fun isInside(map: HudMap?, fx: Float, fy: Float): Boolean = map?.containsFraction(fx, fy) == true
}
