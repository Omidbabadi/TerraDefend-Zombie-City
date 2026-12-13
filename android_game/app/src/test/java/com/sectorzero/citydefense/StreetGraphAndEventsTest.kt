package com.sectorzero.citydefense

import com.sectorzero.citydefense.domain.model.CitySector
import com.sectorzero.citydefense.domain.model.DefenseBuilding
import com.sectorzero.citydefense.domain.model.DeployableBlueprint
import com.sectorzero.citydefense.domain.model.GeoPoint
import com.sectorzero.citydefense.domain.model.MilitaryUnit
import com.sectorzero.citydefense.domain.model.RealRoadCorridor
import com.sectorzero.citydefense.domain.model.TrainableUnitType
import com.sectorzero.citydefense.domain.model.ZombieArchetype
import com.sectorzero.citydefense.domain.usecase.RoadNetworkPathfinder
import com.sectorzero.citydefense.domain.usecase.StreetGraphPathfinder
import com.sectorzero.citydefense.domain.usecase.WaveScalingEngine
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs

class StreetGraphAndEventsTest {

    private val roadPathfinder = RoadNetworkPathfinder()
    private val waveEngine = WaveScalingEngine()

    private val gridSector = CitySector(
        id = "grid_city",
        name = "Grid City",
        city = "Testopolis",
        centerLat = 35.7,
        centerLng = 51.3,
        threatRating = "HIGH",
        roads = listOf(
            // Direct central north-south avenue: x=0.5 from y=0.1 to y=0.5
            RealRoadCorridor(
                id = "main_st",
                name = "Main Ave",
                waypoints = listOf(
                    GeoPoint(0.50f, 0.10f),
                    GeoPoint(0.50f, 0.30f),
                    GeoPoint(0.50f, 0.50f)
                )
            ),
            // West flanking side street: (0.5, 0.1) -> (0.35, 0.1) -> (0.35, 0.5) -> (0.5, 0.5)
            RealRoadCorridor(
                id = "west_bypass",
                name = "West Bypass",
                waypoints = listOf(
                    GeoPoint(0.50f, 0.10f),
                    GeoPoint(0.35f, 0.10f),
                    GeoPoint(0.35f, 0.30f),
                    GeoPoint(0.35f, 0.50f),
                    GeoPoint(0.50f, 0.50f)
                )
            )
        )
    )

    @Test
    fun streetGraphBridgesDisconnectedIslands() {
        val disconnectedRoads = listOf(
            RealRoadCorridor("a", "A", waypoints = listOf(GeoPoint(0.1f, 0.1f), GeoPoint(0.2f, 0.2f))),
            RealRoadCorridor("b", "B", waypoints = listOf(GeoPoint(0.8f, 0.8f), GeoPoint(0.9f, 0.9f)))
        )
        val graph = StreetGraphPathfinder.buildGraph(disconnectedRoads)
        val path = StreetGraphPathfinder.findStreetPath(graph, 0.1f, 0.1f, 0.9f, 0.9f)
        assertTrue(path.size >= 3)
        assertEquals(0.1f, path.first().x, 0.02f)
        assertEquals(0.9f, path.last().x, 0.02f)
    }

    @Test
    fun streetGraphDynamicallyFlanksAroundRoadBarricade() {
        val graph = StreetGraphPathfinder.buildGraph(gridSector.roads)

        // Without barricades, shortest route goes straight down Main Ave (x = 0.50)
        val directPath = StreetGraphPathfinder.findStreetPath(
            graph = graph,
            startX = 0.50f,
            startY = 0.10f,
            targetX = 0.50f,
            targetY = 0.50f,
            barricades = emptyList(),
            avoidBarricades = true
        )
        assertTrue(directPath.all { abs(it.x - 0.50f) < 0.03f })

        // Place a Road Barricade on Main Ave at (0.50, 0.30) -> zombies flank via West Bypass (x = 0.35)
        val barricade = DefenseBuilding(
            id = 10L,
            blueprint = DeployableBlueprint.ROAD_BARRICADE,
            normX = 0.50f,
            normY = 0.30f,
            buildProgress = 1f
        )
        val flankedPath = StreetGraphPathfinder.findStreetPath(
            graph = graph,
            startX = 0.50f,
            startY = 0.10f,
            targetX = 0.50f,
            targetY = 0.50f,
            barricades = listOf(barricade),
            avoidBarricades = true
        )
        assertTrue(
            "Expected A* to flank via x=0.35 side street, got: $flankedPath",
            flankedPath.any { it.x < 0.40f }
        )
    }

    @Test
    fun onlyRoadBlockagesAllowedOnRoadsAndSnapWithAngle() {
        // Regular turret strictly forbidden on road
        val turretOnRoad = roadPathfinder.validateOffRoadBuildingPlacement(
            normX = 0.50f,
            normY = 0.30f,
            blueprint = DeployableBlueprint.ROTARY_TURRET,
            sector = gridSector,
            buildings = emptyList(),
            units = emptyList(),
            maxBuildingSlots = 8
        )
        assertFalse(turretOnRoad.valid)
        assertTrue(turretOnRoad.reason.contains("BLOCKAGES"))

        // C4 Minefield & Checkpoint must be on road and snap cleanly
        val mineOffRoad = roadPathfinder.validateOffRoadBuildingPlacement(
            normX = 0.20f,
            normY = 0.30f,
            blueprint = DeployableBlueprint.ROAD_MINEFIELD,
            sector = gridSector,
            buildings = emptyList(),
            units = emptyList(),
            maxBuildingSlots = 8
        )
        assertFalse(mineOffRoad.valid)

        val checkpointOnRoad = roadPathfinder.validateOffRoadBuildingPlacement(
            normX = 0.51f,
            normY = 0.30f,
            blueprint = DeployableBlueprint.ROAD_CHECKPOINT,
            sector = gridSector,
            buildings = emptyList(),
            units = emptyList(),
            maxBuildingSlots = 8
        )
        assertTrue(checkpointOnRoad.valid)
        assertEquals(0.50f, checkpointOnRoad.snappedX ?: -1f, 0.005f)
        assertTrue(checkpointOnRoad.snappedAngleRad != null)

        // Roadside block (0.005 away from road centerline) is ALLOWED while directly on road (0.001) is FORBIDDEN
        val roadsideBlock = roadPathfinder.validateOffRoadBuildingPlacement(
            normX = 0.495f,
            normY = 0.30f,
            blueprint = DeployableBlueprint.ROTARY_TURRET,
            sector = gridSector,
            buildings = emptyList(),
            units = emptyList(),
            maxBuildingSlots = 8
        )
        assertTrue("Expected roadside off-road lot to be buildable: ${roadsideBlock.reason}", roadsideBlock.valid)

        // Compact whole-city spacing allows side-by-side turrets (0.006 apart) while blocking true overlap (0.0025)
        val existingTurret = DefenseBuilding(
            id = 55L,
            blueprint = DeployableBlueprint.ROTARY_TURRET,
            normX = 0.42f,
            normY = 0.30f,
            buildProgress = 1f
        )
        val sideBySide = roadPathfinder.validateOffRoadBuildingPlacement(
            normX = 0.426f,
            normY = 0.30f,
            blueprint = DeployableBlueprint.ROTARY_TURRET,
            sector = gridSector,
            buildings = listOf(existingTurret),
            units = emptyList(),
            maxBuildingSlots = 8
        )
        assertTrue("Expected compact side-by-side placement to succeed: ${sideBySide.reason}", sideBySide.valid)

        val overlapped = roadPathfinder.validateOffRoadBuildingPlacement(
            normX = 0.4225f,
            normY = 0.30f,
            blueprint = DeployableBlueprint.ROTARY_TURRET,
            sector = gridSector,
            buildings = listOf(existingTurret),
            units = emptyList(),
            maxBuildingSlots = 8
        )
        assertFalse(overlapped.valid)

        // Tower range is calibrated to whole-city street scale (not 2.5km old neighborhood scale)
        assertTrue(DeployableBlueprint.ROTARY_TURRET.rangeNorm() in 0.020f..0.040f)
        assertTrue(DeployableBlueprint.RAIL_SNIPER_TOWER.rangeNorm() > DeployableBlueprint.ROTARY_TURRET.rangeNorm())
    }

    @Test
    fun unitVeterancyAndSiegeTitanBossWavesWorkCorrectly() {
        val baseUnit = MilitaryUnit(
            id = 1L,
            unitType = TrainableUnitType.RECON_HUMVEE,
            ownerBuildingId = 1L,
            normX = 0.5f,
            normY = 0.4f,
            rallyX = 0.5f,
            rallyY = 0.4f,
            roadPath = emptyList(),
            hp = 150f,
            maxHp = 150f,
            rangePx = 140f,
            damage = 20f,
            fireRatePerSec = 3f,
            speedNormPerSec = 0.14f,
            kills = 0
        )
        assertEquals(0, baseUnit.veteranRank)
        assertEquals(20f, baseUnit.effectiveDamage(), 0.01f)
        assertEquals(1, baseUnit.copy(kills = 3).veteranRank)
        assertEquals(23f, baseUnit.copy(kills = 3).effectiveDamage(), 0.01f)
        assertEquals(2, baseUnit.copy(kills = 8).veteranRank)
        assertEquals(3, baseUnit.copy(kills = 16).veteranRank)
        assertEquals(29f, baseUnit.copy(kills = 16).effectiveDamage(), 0.01f)

        val wave3 = waveEngine.getWaveScaling(3)
        val wave6 = waveEngine.getWaveScaling(6)
        val wave4 = waveEngine.getWaveScaling(4)
        assertTrue(wave3.isBossWave)
        assertTrue(wave6.isBossWave)
        assertFalse(wave4.isBossWave)
        assertTrue(waveEngine.buildWaveComposition(3).any { it == ZombieArchetype.SIEGE_TITAN })
        assertTrue(waveEngine.buildWaveComposition(6).any { it == ZombieArchetype.SIEGE_TITAN })
    }
}
