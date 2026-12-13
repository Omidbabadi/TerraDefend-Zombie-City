package com.sectorzero.citydefense.domain.model

import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.ln
import kotlin.math.max
import kotlin.math.min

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
    val zoom: Double = 15.2,
    val halfSpanLat: Double = DEFAULT_HALF_SPAN_LAT,
    val cachedTimestampMs: Long? = null,
    val tilePackageSizeKb: Int = 6420,
    val threatRating: String,
    val roads: List<RealRoadCorridor>,
    val resourceNodes: List<MapResourceNode> = emptyList()
) {
    companion object {
        const val DEFAULT_HALF_SPAN_LAT = 0.0065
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
 * squads, and zombies remain pixel-locked to Esri satellite streets on any screen.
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
 * Geographic camera controlling both OsmDroid's Satellite MapView and the tactical overlay.
 */
data class WorldCamera(
    val centerLat: Double,
    val centerLng: Double,
    val zoom: Double = 15.2
) {
    companion object {
        const val MIN_ZOOM = 13.5
        const val MAX_ZOOM = 18.0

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

    fun zoomByScale(scaleFactor: Float): WorldCamera {
        if (!scaleFactor.isFinite() || scaleFactor <= 0f) return this
        val deltaZoom = ln(scaleFactor.toDouble()) / ln(2.0)
        val nextZoom = min(MAX_ZOOM, max(MIN_ZOOM, zoom + deltaZoom))
        return copy(zoom = nextZoom)
    }
}
