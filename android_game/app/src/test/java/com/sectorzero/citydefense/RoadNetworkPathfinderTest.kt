package com.sectorzero.citydefense

import com.sectorzero.citydefense.domain.model.CitySector
import com.sectorzero.citydefense.domain.model.DefenseBuilding
import com.sectorzero.citydefense.domain.model.DeployableBlueprint
import com.sectorzero.citydefense.domain.model.GeoPoint
import com.sectorzero.citydefense.domain.model.RealRoadCorridor
import com.sectorzero.citydefense.domain.usecase.RoadNetworkPathfinder
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class RoadNetworkPathfinderTest {

    private val pathfinder = RoadNetworkPathfinder()

    private val sampleSector = CitySector(
        id = "test_sector",
        name = "Test Sector",
        city = "Test",
        centerLat = 35.7,
        centerLng = 51.3,
        threatRating = "TEST",
        roads = listOf(
            RealRoadCorridor(
                id = "north",
                name = "North Ave",
                waypoints = listOf(GeoPoint(0.5f, 0.05f), GeoPoint(0.5f, 0.25f), GeoPoint(0.5f, 0.5f))
            ),
            RealRoadCorridor(
                id = "east",
                name = "East Blvd",
                waypoints = listOf(GeoPoint(0.95f, 0.5f), GeoPoint(0.75f, 0.5f), GeoPoint(0.5f, 0.5f))
            )
        )
    )

    @Test
    fun projectPointToNearestRoadSnapsOntoRoadSegment() {
        val proj = pathfinder.projectPointToNearestRoad(0.60f, 0.25f, sampleSector.roads)
        assertEquals(0, proj.roadIndex)
        assertEquals(0.5f, proj.x, 0.001f)
        assertEquals(0.25f, proj.y, 0.001f)
        assertEquals(0.10f, proj.distance, 0.001f)
    }

    @Test
    fun computeRoadNetworkPathRoutesAcrossConnectedCorridors() {
        val path = pathfinder.computeRoadNetworkPath(0.55f, 0.20f, 0.80f, 0.48f, sampleSector.roads)
        assertTrue(path.size >= 3)
        assertEquals(0.5f, path.first().x, 0.005f)
        assertEquals(0.80f, path.last().x, 0.005f)
        assertEquals(0.5f, path.last().y, 0.005f)
    }

    @Test
    fun onlyCompletedForwardHqsExpandCityControlPercentage() {
        val baseCtrl = pathfinder.calculateMapControlPercentage(emptyList(), true)
        val withFortress = pathfinder.calculateMapControlPercentage(
            listOf(
                DefenseBuilding(
                    id = 1L,
                    blueprint = DeployableBlueprint.HEAVY_FORTRESS,
                    normX = 0.20f,
                    normY = 0.20f,
                    buildProgress = 1f
                )
            ),
            true
        )
        assertEquals(baseCtrl.playerPercent, withFortress.playerPercent)

        val withForwardHq = pathfinder.calculateMapControlPercentage(
            listOf(
                DefenseBuilding(
                    id = 2L,
                    blueprint = DeployableBlueprint.FORWARD_HQ_BASE,
                    normX = 0.20f,
                    normY = 0.20f,
                    buildProgress = 1f
                )
            ),
            true
        )
        assertTrue(withForwardHq.playerPercent > baseCtrl.playerPercent)
        assertEquals(2, withForwardHq.hqCount)
    }

    @Test
    fun placementValidationBlocksRoadAsphaltAndAllowsOffRoadInsideHqZone() {
        val onRoad = pathfinder.validateOffRoadBuildingPlacement(
            normX = 0.50f,
            normY = 0.35f,
            blueprint = DeployableBlueprint.ROTARY_TURRET,
            sector = sampleSector,
            buildings = emptyList(),
            units = emptyList(),
            maxBuildingSlots = 8
        )
        assertFalse(onRoad.valid)
        assertTrue(onRoad.reason.contains("ROAD"))

        val validOffRoad = pathfinder.validateOffRoadBuildingPlacement(
            normX = 0.38f,
            normY = 0.38f,
            blueprint = DeployableBlueprint.ROTARY_TURRET,
            sector = sampleSector,
            buildings = emptyList(),
            units = emptyList(),
            maxBuildingSlots = 8
        )
        assertTrue(validOffRoad.valid)
    }
}
