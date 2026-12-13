package com.sectorzero.citydefense

import com.sectorzero.citydefense.domain.model.CitySector
import com.sectorzero.citydefense.domain.model.DayNightPhase
import com.sectorzero.citydefense.domain.model.DayNightState
import com.sectorzero.citydefense.domain.model.DistrictBonusType
import com.sectorzero.citydefense.domain.model.GeoPoint
import com.sectorzero.citydefense.domain.model.MapTileStyle
import com.sectorzero.citydefense.domain.model.RealRoadCorridor
import com.sectorzero.citydefense.domain.model.WorldCamera
import com.sectorzero.citydefense.domain.usecase.RoadNetworkPathfinder
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class DistrictConquestAndDayNightTest {

    private val pathfinder = RoadNetworkPathfinder()

    private val roads = listOf(
        RealRoadCorridor("nw", "NW", waypoints = listOf(GeoPoint(0.15f, 0.15f), GeoPoint(0.5f, 0.5f))),
        RealRoadCorridor("ne", "NE", waypoints = listOf(GeoPoint(0.85f, 0.15f), GeoPoint(0.5f, 0.5f))),
        RealRoadCorridor("se", "SE", waypoints = listOf(GeoPoint(0.85f, 0.85f), GeoPoint(0.5f, 0.5f))),
        RealRoadCorridor("sw", "SW", waypoints = listOf(GeoPoint(0.15f, 0.85f), GeoPoint(0.5f, 0.5f)))
    )

    @Test
    fun generatesSixUniqueDistrictsWithRaidableHivesAndBonuses() {
        val districts = pathfinder.generateDistrictsForSector("m3_city", roads)
        assertEquals(6, districts.size)
        assertEquals(6, districts.map { it.bonusType }.toSet().size)
        assertTrue(districts.all { !it.liberated && !it.hive.destroyed && it.hive.hp > 0f })

        // Liberate Power Grid and Transit Terminal and verify live power + supply bonuses
        val partiallyLiberated = districts.map { d ->
            if (d.bonusType == DistrictBonusType.POWER_SURGE || d.bonusType == DistrictBonusType.RAPID_SUPPLY) {
                d.copy(liberated = true, hive = d.hive.copy(hp = 0f, destroyed = true))
            } else d
        }
        val power = pathfinder.computePowerGrid(emptyList(), emptyList(), partiallyLiberated)
        assertEquals(28, power.produced) // 12 HQ + 16 Power Grid District
        assertFalse(power.isLowPower)

        val (_, supplyCap) = pathfinder.computeUnitSupply(emptyList(), emptyList(), partiallyLiberated)
        assertEquals(12, supplyCap) // 6 HQ + 6 Transit Terminal District
    }

    @Test
    fun dayNightIntensityTransitionsSmoothlyBetweenDayAndBloodMoon() {
        val noon = DayNightState(dayNumber = 1, phase = DayNightPhase.DAY, phaseElapsedSec = 10f)
        assertEquals(0f, noon.nightIntensity, 0.001f)
        assertEquals(30, noon.secondsRemaining)

        val dusk = DayNightState(dayNumber = 1, phase = DayNightPhase.DAY, phaseElapsedSec = 38f)
        assertTrue(dusk.nightIntensity > 0.15f)

        val midnight = DayNightState(
            dayNumber = 1,
            phase = DayNightPhase.NIGHT,
            phaseElapsedSec = 10f,
            phaseDurationSec = DayNightState.NIGHT_DURATION_SEC
        )
        assertEquals(1f, midnight.nightIntensity, 0.001f)
    }

    @Test
    fun mapTileStyleCyclesAndCameraJumpsAccurately() {
        var style = MapTileStyle.SATELLITE_ESRI
        style = style.next()
        assertEquals(MapTileStyle.HYBRID_GOOGLE, style)
        style = style.next()
        assertEquals(MapTileStyle.DARK_TACTICAL, style)
        style = style.next()
        assertEquals(MapTileStyle.OSM_STREETS, style)
        style = style.next()
        assertEquals(MapTileStyle.OFFLINE_GRID, style)
        style = style.next()
        assertEquals(MapTileStyle.SATELLITE_ESRI, style)

        val darkUrl = WorldCamera.formatDarkTacticalTileUrl(16, 100, 200)
        assertTrue(darkUrl.endsWith("/16/100/200.png"))

        val sector = CitySector("t", "T", "C", 35.7, 51.3, 16.0, threatRating = "T", roads = roads)
        val cam = WorldCamera.forSector(sector).focusOnWorldPoint(0.25f, 0.25f, sector)
        assertTrue(cam.centerLat > sector.centerLat)
        assertTrue(cam.centerLng < sector.centerLng)
    }
}
