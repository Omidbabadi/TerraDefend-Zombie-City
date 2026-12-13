package com.sectorzero.citydefense

import com.sectorzero.citydefense.domain.model.CityScreenBounds
import com.sectorzero.citydefense.domain.model.CitySector
import com.sectorzero.citydefense.domain.model.WorldCamera
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class WorldProjectionAndCameraTest {

    private val tehranSector = CitySector(
        id = "tehran_test",
        name = "Tehran Test",
        city = "Tehran, Iran",
        centerLat = 35.6997,
        centerLng = 51.3380,
        zoom = 15.2,
        threatRating = "TEST",
        roads = emptyList()
    )

    @Test
    fun esriTileUrlUsesZoomYBeforeXWithoutExtension() {
        val url = WorldCamera.formatEsriSatelliteTileUrl(z = 15, x = 19842, y = 12839)
        assertEquals(
            "https://server.arcgisonline.com/ArcGIS/rest/services/World_Imagery/MapServer/tile/15/12839/19842",
            url
        )
    }

    @Test
    fun geoToWorldAndWorldToGeoRoundTripAccurately() {
        val (cx, cy) = tehranSector.geoToWorld(tehranSector.centerLat, tehranSector.centerLng)
        assertEquals(0.5f, cx, 0.0001f)
        assertEquals(0.5f, cy, 0.0001f)

        val (lat, lng) = tehranSector.worldToGeo(0.25f, 0.75f)
        val (nx, ny) = tehranSector.geoToWorld(lat, lng)
        assertEquals(0.25f, nx, 0.0005f)
        assertEquals(0.75f, ny, 0.0005f)
        assertTrue(tehranSector.halfSpanLng() > tehranSector.halfSpanLat)
    }

    @Test
    fun cityScreenBoundsMapsWorldAndScreenInversely() {
        val bounds = CityScreenBounds(leftPx = -120f, topPx = 80f, rightPx = 1080f, bottomPx = 1280f)
        assertTrue(bounds.isValid)
        val (sx, sy) = bounds.worldToScreen(0.35f, 0.65f)
        val (wx, wy) = bounds.screenToWorld(sx, sy)
        assertEquals(0.35f, wx, 0.0001f)
        assertEquals(0.65f, wy, 0.0001f)
    }

    @Test
    fun cameraZoomAndPanStayClampedWithinBounds() {
        val initial = WorldCamera.forSector(tehranSector)
        val zoomedIn = initial.zoomByScale(100f)
        val zoomedOut = initial.zoomByScale(0.01f)
        assertEquals(WorldCamera.MAX_ZOOM, zoomedIn.zoom, 0.0001)
        assertEquals(WorldCamera.MIN_ZOOM, zoomedOut.zoom, 0.0001)

        val bounds = CityScreenBounds(0f, 0f, 1000f, 1000f)
        val pannedFar = initial.panByScreenDelta(dxPx = 50_000f, dyPx = -50_000f, bounds = bounds, sector = tehranSector)
        assertTrue(pannedFar.centerLat <= tehranSector.centerLat + tehranSector.halfSpanLat * 1.15 + 1e-6)
        assertTrue(pannedFar.centerLng >= tehranSector.centerLng - tehranSector.halfSpanLng() * 1.15 - 1e-6)
    }
}
