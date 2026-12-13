package com.sectorzero.citydefense

import com.sectorzero.citydefense.domain.model.CitySector
import com.sectorzero.citydefense.domain.model.DefenseBuilding
import com.sectorzero.citydefense.domain.model.DeployableBlueprint
import com.sectorzero.citydefense.domain.model.GeoPoint
import com.sectorzero.citydefense.domain.model.MilitaryUnit
import com.sectorzero.citydefense.domain.model.RealRoadCorridor
import com.sectorzero.citydefense.domain.model.ResourceNodeType
import com.sectorzero.citydefense.domain.model.TrainableUnitType
import com.sectorzero.citydefense.domain.usecase.RoadNetworkPathfinder
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class EconomyAndCombatSystemsTest {

    private val pathfinder = RoadNetworkPathfinder()

    private val testSector = CitySector(
        id = "m2_test",
        name = "M2 Sector",
        city = "Test",
        centerLat = 35.7,
        centerLng = 51.3,
        threatRating = "TEST",
        roads = listOf(
            RealRoadCorridor(
                id = "north",
                name = "North Ave",
                waypoints = listOf(GeoPoint(0.5f, 0.05f), GeoPoint(0.5f, 0.5f))
            ),
            RealRoadCorridor(
                id = "east",
                name = "East Blvd",
                waypoints = listOf(GeoPoint(0.95f, 0.5f), GeoPoint(0.5f, 0.5f))
            )
        )
    )

    @Test
    fun resourceNodesGenerateSixOffRoadNodesAndCaptureWithRefineryBoost() {
        val nodes = pathfinder.generateResourceNodesForSector(testSector.id, testSector.roads)
        assertEquals(6, nodes.size)
        assertEquals(2, nodes.count { it.type == ResourceNodeType.SCRAPYARD })
        assertEquals(2, nodes.count { it.type == ResourceNodeType.FUEL_DEPOT })
        assertEquals(2, nodes.count { it.type == ResourceNodeType.SUBSTATION })

        // Every generated node should be safely off-road
        for (n in nodes) {
            val proj = pathfinder.projectPointToNearestRoad(n.normX, n.normY, testSector.roads)
            assertTrue("Node ${n.label} overlapped road", proj.distance >= 0.028f)
        }

        val zones = pathfinder.getPlayerSquareHqZones(emptyList(), true)
        val centralScrap = nodes.first { it.type == ResourceNodeType.SCRAPYARD }
        val refineryNearNode = DefenseBuilding(
            id = 10L,
            blueprint = DeployableBlueprint.SCRAP_REFINERY,
            normX = centralScrap.normX + 0.04f,
            normY = centralScrap.normY,
            buildProgress = 1f
        )
        val evaluated = pathfinder.evaluateResourceNodes(nodes, zones, listOf(refineryNearNode))
        val evalCentral = evaluated.first { it.id == centralScrap.id }
        assertTrue(evalCentral.captured)
        assertTrue(evalCentral.boostedByRefinery)
    }

    @Test
    fun powerGridDetectsLowPowerAndScalesWithGeneratorsAndSubstations() {
        val heavyDrain = List(4) { i ->
            DefenseBuilding(
                id = i.toLong() + 1L,
                blueprint = DeployableBlueprint.RAIL_SNIPER_TOWER, // -4 PWR each -> 16 consumed > 12 base
                normX = 0.35f,
                normY = 0.35f,
                buildProgress = 1f
            )
        }
        val overloaded = pathfinder.computePowerGrid(heavyDrain, emptyList())
        assertEquals(12, overloaded.produced)
        assertEquals(16, overloaded.consumed)
        assertTrue(overloaded.isLowPower)
        assertEquals(0.55f, overloaded.efficiencyMultiplier, 0.001f)

        val plant = DefenseBuilding(
            id = 99L,
            blueprint = DeployableBlueprint.POWER_PLANT,
            normX = 0.38f,
            normY = 0.42f,
            level = 2, // 18 + 6 = +24 PWR
            buildProgress = 1f
        )
        val powered = pathfinder.computePowerGrid(heavyDrain + plant, emptyList())
        assertEquals(36, powered.produced)
        assertFalse(powered.isLowPower)
        assertEquals(1.0f, powered.efficiencyMultiplier, 0.001f)
    }

    @Test
    fun unitSupplyTracksBuildingsAndUnitTypes() {
        val barracks = DefenseBuilding(
            id = 1L,
            blueprint = DeployableBlueprint.INFANTRY_BARRACKS,
            normX = 0.35f,
            normY = 0.35f,
            buildProgress = 1f
        )
        val tank = MilitaryUnit(
            id = 2L,
            unitType = TrainableUnitType.HEAVY_SIEGE_TANK,
            ownerBuildingId = 1L,
            normX = 0.5f,
            normY = 0.4f,
            rallyX = 0.5f,
            rallyY = 0.4f,
            roadPath = emptyList(),
            hp = 400f,
            maxHp = 400f,
            rangePx = 150f,
            damage = 50f,
            fireRatePerSec = 1f,
            speedNormPerSec = 0.05f
        )
        val (used, cap) = pathfinder.computeUnitSupply(listOf(barracks), listOf(tank))
        assertEquals(3, used)
        assertEquals(10, cap) // 6 HQ + 4 Barracks
    }

    @Test
    fun roadBarricadeRequiresRoadAndSnapsToRoadAsphalt() {
        val onRoad = pathfinder.validateOffRoadBuildingPlacement(
            normX = 0.515f,
            normY = 0.35f,
            blueprint = DeployableBlueprint.ROAD_BARRICADE,
            sector = testSector,
            buildings = emptyList(),
            units = emptyList(),
            maxBuildingSlots = 8
        )
        assertTrue(onRoad.valid)
        assertNotNull(onRoad.snappedX)
        assertEquals(0.5f, onRoad.snappedX!!, 0.002f)

        val offRoad = pathfinder.validateOffRoadBuildingPlacement(
            normX = 0.32f,
            normY = 0.32f,
            blueprint = DeployableBlueprint.ROAD_BARRICADE,
            sector = testSector,
            buildings = emptyList(),
            units = emptyList(),
            maxBuildingSlots = 8
        )
        assertFalse(offRoad.valid)
        assertTrue(offRoad.reason.contains("ROAD"))
    }
}
