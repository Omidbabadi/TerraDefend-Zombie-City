package com.sectorzero.citydefense

import com.sectorzero.citydefense.domain.model.CitySector
import com.sectorzero.citydefense.domain.model.MapTileStyle
import com.sectorzero.citydefense.domain.model.MercatorProjection
import com.sectorzero.citydefense.domain.model.WorldCamera
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class MercatorProjectionTest {

    private val tehran = CitySector(
        id = "tehran_merc",
        name = "Tehran",
        city = "Tehran, Iran",
        centerLat = 35.6997,
        centerLng = 51.3380,
        zoom = 16.0,
        threatRating = "TEST",
        roads = emptyList()
    )

    @Test
    fun computesExactTehranSlippyTileCoordinatesAtZoom16() {
        val cam = WorldCamera.forSector(tehran)
        val tiles = MercatorProjection.computeVisibleTiles(
            camera = cam,
            viewportWidthPx = 1080f,
            viewportHeightPx = 2200f,
            baseTileSizePx = 512.0
        )
        assertTrue(tiles.isNotEmpty())
        assertTrue(tiles.all { it.z == 16 })
        // Center tile for Tehran (35.6997, 51.3380) at z=16 is x=42113, y=25802
        assertTrue(tiles.any { it.x == 42113 && it.y == 25802 })
    }

    @Test
    fun cityScreenBoundsCentersExactlyOnViewportWhenCameraAtSectorCenter() {
        val cam = WorldCamera.forSector(tehran)
        val bounds = MercatorProjection.computeCityScreenBounds(
            sector = tehran,
            camera = cam,
            viewportWidthPx = 1080f,
            viewportHeightPx = 2200f,
            baseTileSizePx = 512.0
        )
        assertTrue(bounds.isValid)
        val (cx, cy) = bounds.worldToScreen(0.5f, 0.5f)
        assertEquals(540f, cx, 1.5f)
        assertEquals(1100f, cy, 1.5f)
        // True 1:1 square ground meters -> width and height match closely
        assertEquals(bounds.widthPx, bounds.heightPx, bounds.widthPx * 0.03f)
    }

    @Test
    fun tileFallbackChainProvidesMultipleProvidersForEveryOnlineStyle() {
        val satUrls = WorldCamera.tileUrlsForStyle(MapTileStyle.SATELLITE_ESRI, 16, 42113, 25802)
        assertEquals(3, satUrls.size)
        assertTrue(satUrls[0].contains("arcgisonline.com") && satUrls[0].endsWith("/16/25802/42113"))
        assertTrue(satUrls[1].contains("google.com") && satUrls[1].contains("lyrs=s"))
        assertTrue(satUrls[2].contains("openstreetmap.org"))

        val hybUrls = WorldCamera.tileUrlsForStyle(MapTileStyle.HYBRID_GOOGLE, 16, 42113, 25802)
        assertTrue(hybUrls[0].contains("lyrs=y"))

        val offlineUrls = WorldCamera.tileUrlsForStyle(MapTileStyle.OFFLINE_GRID, 16, 42113, 25802)
        assertTrue(offlineUrls.isEmpty())
    }
}
