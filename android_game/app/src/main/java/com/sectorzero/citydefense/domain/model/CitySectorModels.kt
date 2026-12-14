package com.sectorzero.citydefense.domain.model

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.ln
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.tan

enum class MapTileStyle(val shortLabel: String, val displayName: String) {
    SATELLITE_ESRI("SAT", "Satellite Imagery"),
    HYBRID_GOOGLE("HYB", "Hybrid Satellite + Streets"),
    DARK_TACTICAL("DARK", "Dark Tactical Streets"),
    OSM_STREETS("OSM", "OpenStreetMap"),
    OFFLINE_GRID("GRID", "Offline Tactical Grid");

    fun next(): MapTileStyle {
        val list = entries
        return list[(ordinal + 1) % list.size]
    }
}

enum class DistrictBonusType(
    val shortBadge: String,
    val description: String
) {
    SCRAP_SURGE("+30% SCRAP", "Industrial salvage machinery boosts all Scrap output by 30%"),
    POWER_SURGE("+16 PWR", "Substation backbone adds +16 free Power to your grid"),
    FIELD_MEDIC("+8 HP/s", "City Hospital auto-repairs squads and base structures"),
    FUEL_SURGE("+3.5 FUEL/s", "Refinery pipeline supplies +3.5 Fuel every second"),
    ARMORY_BUFF("+20% DMG", "Military depot boosts all turret & squad firepower by 20%"),
    RAPID_SUPPLY("+6 SUP", "Transit hub adds +6 Supply Cap and +15% squad speed")
}

data class ZombieHive(
    val id: String,
    val normX: Float,
    val normY: Float,
    val hp: Float,
    val maxHp: Float,
    val tier: Int = 1,
    val spawnCooldownSec: Float = 8f,
    val destroyed: Boolean = false
)

data class ZombieOutpostBase(
    val id: String,
    val name: String,
    val normX: Float,
    val normY: Float,
    val hp: Float,
    val maxHp: Float,
    val tier: Int = 1,
    val spawnCooldownSec: Float = 16f,
    val destroyed: Boolean = false
)

data class CityDistrict(
    val id: String,
    val name: String,
    val bonusType: DistrictBonusType,
    val centerX: Float,
    val centerY: Float,
    val halfSpanX: Float,
    val halfSpanY: Float,
    val hive: ZombieHive,
    val liberated: Boolean = false
) {
    fun contains(px: Float, py: Float): Boolean {
        return abs(px - centerX) <= halfSpanX && abs(py - centerY) <= halfSpanY
    }
}

enum class DayNightPhase(val label: String) {
    DAY("DAY"),
    NIGHT("BLOOD MOON")
}

data class DayNightState(
    val dayNumber: Int = 1,
    val phase: DayNightPhase = DayNightPhase.DAY,
    val phaseElapsedSec: Float = 0f,
    val phaseDurationSec: Float = DAY_DURATION_SEC
) {
    companion object {
        const val DAY_DURATION_SEC = 40f
        const val NIGHT_DURATION_SEC = 25f
    }

    val secondsRemaining: Int
        get() = max(0, (phaseDurationSec - phaseElapsedSec).toInt())

    val nightIntensity: Float
        get() = when (phase) {
            DayNightPhase.DAY -> {
                // Smooth dusk ramp during last 5s of day
                val rem = phaseDurationSec - phaseElapsedSec
                if (rem < 5f) ((5f - rem) / 5f) * 0.45f else 0f
            }
            DayNightPhase.NIGHT -> {
                // Smooth dawn fade during last 4s of night
                val rem = phaseDurationSec - phaseElapsedSec
                if (rem < 4f) 0.45f + (rem / 4f) * 0.55f else 1f
            }
        }
}

data class GeoPoint(
    val x: Float,
    val y: Float,
    val latitude: Double? = null,
    val longitude: Double? = null
)

data class RealRoadCorridor(
    val id: String,
    val name: String,
    val widthPx: Float = 24f,
    val waypoints: List<GeoPoint>
)

data class SquareTerritoryZone(
    val id: String,
    val label: String,
    val centerX: Float,
    val centerY: Float,
    val halfSpan: Float,
    val isHqZone: Boolean = true
) {
    /** Square zone containment using Chebyshev (L-infinity) norm */
    fun containsSquare(px: Float, py: Float): Boolean {
        return max(abs(px - centerX), abs(py - centerY)) <= halfSpan
    }
}

enum class ResourceNodeType(
    val displayName: String,
    val shortLabel: String,
    val baseYieldPerSec: Float,
    val powerBonus: Int = 0
) {
    SCRAPYARD(
        displayName = "Abandoned Scrapyard",
        shortLabel = "SCRAP",
        baseYieldPerSec = 7f
    ),
    FUEL_DEPOT(
        displayName = "Fuel Depot",
        shortLabel = "FUEL",
        baseYieldPerSec = 4f
    ),
    SUBSTATION(
        displayName = "Power Substation",
        shortLabel = "POWER",
        baseYieldPerSec = 0f,
        powerBonus = 12
    )
}

data class MapResourceNode(
    val id: String,
    val type: ResourceNodeType,
    val label: String,
    val normX: Float,
    val normY: Float,
    val captured: Boolean = false,
    val boostedByRefinery: Boolean = false
)

data class CitySearchResult(
    val placeId: String,
    val name: String,
    val region: String,
    val lat: Double,
    val lng: Double
)

data class CitySector(
    val id: String,
    val name: String,
    val city: String,
    val centerLat: Double,
    val centerLng: Double,
    val zoom: Double = 15.0,
    val halfSpanLat: Double = DEFAULT_HALF_SPAN_LAT,
    val cachedTimestampMs: Long? = null,
    val tilePackageSizeKb: Int = 6420,
    val threatRating: String,
    val roads: List<RealRoadCorridor>,
    val resourceNodes: List<MapResourceNode> = emptyList(),
    val districts: List<CityDistrict> = emptyList(),
    val zombieBases: List<ZombieOutpostBase> = emptyList()
) {
    companion object {
        // Whole metropolitan city scale (~18.2 km x 18.2 km per city)
        const val DEFAULT_HALF_SPAN_LAT = 0.082
    }

    /** True 1:1 ground-meter square longitude span at this sector's latitude */
    fun halfSpanLng(): Double {
        val cosLat = max(0.2, cos(Math.toRadians(centerLat)))
        return halfSpanLat / cosLat
    }

    fun topLat(): Double = centerLat + halfSpanLat
    fun bottomLat(): Double = centerLat - halfSpanLat
    fun leftLng(): Double = centerLng - halfSpanLng()
    fun rightLng(): Double = centerLng + halfSpanLng()

    fun geoToWorld(lat: Double, lng: Double): Pair<Float, Float> {
        val hLng = halfSpanLng()
        val nx = (0.5 + (lng - centerLng) / (2.0 * hLng)).toFloat()
        val ny = (0.5 - (lat - centerLat) / (2.0 * halfSpanLat)).toFloat()
        return Pair(nx, ny)
    }

    fun worldToGeo(normX: Float, normY: Float): Pair<Double, Double> {
        val hLng = halfSpanLng()
        val lat = centerLat + (0.5 - normY.toDouble()) * (2.0 * halfSpanLat)
        val lng = centerLng + (normX.toDouble() - 0.5) * (2.0 * hLng)
        return Pair(lat, lng)
    }
}

/**
 * Exact screen-space bounding box of the normalized [0..1] x [0..1] city world,
 * computed directly from OsmDroid's MapView projection so buildings, roads,
 * squads, and zombies remain pixel-locked to map streets on any screen.
 */
data class CityScreenBounds(
    val leftPx: Float,
    val topPx: Float,
    val rightPx: Float,
    val bottomPx: Float
) {
    val widthPx: Float get() = rightPx - leftPx
    val heightPx: Float get() = bottomPx - topPx
    val isValid: Boolean get() = widthPx > 32f && heightPx > 32f

    fun worldToScreen(normX: Float, normY: Float): Pair<Float, Float> {
        return Pair(leftPx + normX * widthPx, topPx + normY * heightPx)
    }

    fun screenToWorld(screenX: Float, screenY: Float): Pair<Float, Float> {
        if (!isValid) return Pair(0.5f, 0.5f)
        return Pair((screenX - leftPx) / widthPx, (screenY - topPx) / heightPx)
    }

    fun worldDistanceToPx(normDist: Float): Float {
        return normDist * ((widthPx + heightPx) * 0.5f)
    }

    companion object {
        fun fallback(viewportW: Float, viewportH: Float): CityScreenBounds {
            val side = max(viewportW, viewportH) * 0.92f
            val cx = viewportW * 0.5f
            val cy = viewportH * 0.5f
            return CityScreenBounds(
                leftPx = cx - side * 0.5f,
                topPx = cy - side * 0.5f,
                rightPx = cx + side * 0.5f,
                bottomPx = cy + side * 0.5f
            )
        }
    }
}

/**
 * Geographic camera controlling both OsmDroid's MapView and the tactical overlay.
 */
data class WorldCamera(
    val centerLat: Double,
    val centerLng: Double,
    val zoom: Double = 15.0
) {
    companion object {
        // Zoom 10.6 shows the entire metropolitan city; 17.8 zooms down to street junctions
        const val MIN_ZOOM = 10.6
        const val MAX_ZOOM = 17.8

        fun forSector(sector: CitySector): WorldCamera {
            return WorldCamera(
                centerLat = sector.centerLat,
                centerLng = sector.centerLng,
                zoom = sector.zoom.coerceIn(MIN_ZOOM, MAX_ZOOM)
            )
        }

        /**
         * Esri ArcGIS World Imagery requires /tile/{z}/{y}/{x} (Y before X, no extension).
         */
        fun formatEsriSatelliteTileUrl(z: Int, x: Int, y: Int): String {
            return "https://server.arcgisonline.com/ArcGIS/rest/services/World_Imagery/MapServer/tile/$z/$y/$x"
        }

        /**
         * CartoDB Dark Matter tactical street tiles use standard /{z}/{x}/{y}.png.
         */
        fun formatDarkTacticalTileUrl(z: Int, x: Int, y: Int): String {
            val sub = arrayOf("a", "b", "c")[abs(x + y) % 3]
            return "https://$sub.basemaps.cartocdn.com/dark_all/$z/$x/$y.png"
        }

        /**
         * Google Satellite / Hybrid tile URLs (reliable global CDN fallback).
         */
        fun formatGoogleTileUrl(lyrs: String, z: Int, x: Int, y: Int): String {
            val sub = abs(x + y) % 4
            return "https://mt$sub.google.com/vt/lyrs=$lyrs&x=$x&y=$y&z=$z"
        }

        fun formatOsmTileUrl(z: Int, x: Int, y: Int): String {
            return "https://tile.openstreetmap.org/$z/$x/$y.png"
        }

        /**
         * Ordered provider URL fallback chain per MapTileStyle so if one tile host is blocked
         * or throttled on the user's network, the next host loads seamlessly.
         */
        fun tileUrlsForStyle(style: MapTileStyle, z: Int, x: Int, y: Int): List<String> {
            return when (style) {
                MapTileStyle.SATELLITE_ESRI -> listOf(
                    formatEsriSatelliteTileUrl(z, x, y),
                    formatGoogleTileUrl("s", z, x, y),
                    formatOsmTileUrl(z, x, y)
                )
                MapTileStyle.HYBRID_GOOGLE -> listOf(
                    formatGoogleTileUrl("y", z, x, y),
                    formatEsriSatelliteTileUrl(z, x, y),
                    formatOsmTileUrl(z, x, y)
                )
                MapTileStyle.DARK_TACTICAL -> listOf(
                    formatDarkTacticalTileUrl(z, x, y),
                    formatOsmTileUrl(z, x, y),
                    formatGoogleTileUrl("m", z, x, y)
                )
                MapTileStyle.OSM_STREETS -> listOf(
                    formatOsmTileUrl(z, x, y),
                    formatDarkTacticalTileUrl(z, x, y),
                    formatGoogleTileUrl("m", z, x, y)
                )
                MapTileStyle.OFFLINE_GRID -> emptyList()
            }
        }
    }

    fun panByScreenDelta(
        dxPx: Float,
        dyPx: Float,
        bounds: CityScreenBounds,
        sector: CitySector
    ): WorldCamera {
        if (!bounds.isValid) return this
        val dNormX = -dxPx / bounds.widthPx
        val dNormY = -dyPx / bounds.heightPx
        val dLng = dNormX.toDouble() * (2.0 * sector.halfSpanLng())
        val dLat = -dNormY.toDouble() * (2.0 * sector.halfSpanLat)

        val maxPanLat = sector.halfSpanLat * 1.15
        val maxPanLng = sector.halfSpanLng() * 1.15
        val nextLat = (centerLat + dLat).coerceIn(sector.centerLat - maxPanLat, sector.centerLat + maxPanLat)
        val nextLng = (centerLng + dLng).coerceIn(sector.centerLng - maxPanLng, sector.centerLng + maxPanLng)
        return copy(centerLat = nextLat, centerLng = nextLng)
    }

    fun focusOnWorldPoint(normX: Float, normY: Float, sector: CitySector): WorldCamera {
        val (lat, lng) = sector.worldToGeo(normX.coerceIn(0.05f, 0.95f), normY.coerceIn(0.05f, 0.95f))
        return copy(centerLat = lat, centerLng = lng)
    }

    fun zoomByScale(scaleFactor: Float): WorldCamera {
        if (!scaleFactor.isFinite() || scaleFactor <= 0f) return this
        val deltaZoom = ln(scaleFactor.toDouble()) / ln(2.0)
        val nextZoom = min(MAX_ZOOM, max(MIN_ZOOM, zoom + deltaZoom))
        return copy(zoom = nextZoom)
    }
}
