package com.sectorzero.citydefense

import com.sectorzero.citydefense.data.local.CampaignSerializer
import com.sectorzero.citydefense.domain.model.ActiveCampaignSnapshot
import com.sectorzero.citydefense.domain.model.CitySector
import com.sectorzero.citydefense.domain.model.MilitaryUnit
import com.sectorzero.citydefense.domain.model.SavedUnitState
import com.sectorzero.citydefense.domain.model.TrainableUnitType
import com.sectorzero.citydefense.domain.model.UnitOrderType
import com.sectorzero.citydefense.domain.model.WorldCamera
import com.sectorzero.citydefense.domain.usecase.FogOfWarEngine
import com.sectorzero.citydefense.domain.usecase.RoadNetworkPathfinder
import com.sectorzero.citydefense.domain.usecase.VisionSource
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class FogOfWarAndRtsControlTest {

    @Test
    fun fogTransitionsThroughUnexploredVisibleAndExploredStates() {
        val empty = FogOfWarEngine.createEmptyGrid()
        assertFalse(FogOfWarEngine.isExplored(empty, 0.5f, 0.5f))
        assertFalse(FogOfWarEngine.isVisible(empty, 0.5f, 0.5f))

        // HQ reveals central circle, leaving outer city shrouded
        val step1 = FogOfWarEngine.recomputeVisibility(
            previousGrid = empty,
            sources = listOf(VisionSource(0.5f, 0.5f, 0.14f))
        )
        assertTrue(FogOfWarEngine.isVisible(step1.grid, 0.5f, 0.5f))
        assertTrue(FogOfWarEngine.isExplored(step1.grid, 0.5f, 0.5f))
        assertFalse(FogOfWarEngine.isExplored(step1.grid, 0.88f, 0.88f))
        assertTrue(step1.exploredPercent in 3..15)
        assertTrue(step1.newlyExploredCells > 100)

        // Recon scout moves north to (0.5, 0.2), then leaves -> (0.5, 0.2) stays EXPLORED but not VISIBLE
        val step2 = FogOfWarEngine.recomputeVisibility(
            previousGrid = step1.grid,
            sources = listOf(VisionSource(0.5f, 0.5f, 0.14f), VisionSource(0.5f, 0.2f, 0.13f))
        )
        assertTrue(FogOfWarEngine.isVisible(step2.grid, 0.5f, 0.2f))
        assertTrue(step2.exploredPercent > step1.exploredPercent)

        val step3 = FogOfWarEngine.recomputeVisibility(
            previousGrid = step2.grid,
            sources = listOf(VisionSource(0.5f, 0.5f, 0.14f))
        )
        assertTrue(FogOfWarEngine.isExplored(step3.grid, 0.5f, 0.2f))
        assertFalse(FogOfWarEngine.isVisible(step3.grid, 0.5f, 0.2f))
    }

    @Test
    fun fogMaskAndControlGroupsPersistThroughCampaignSerializer() {
        val fog = FogOfWarEngine.recomputeVisibility(
            previousGrid = FogOfWarEngine.createEmptyGrid(),
            sources = listOf(VisionSource(0.5f, 0.5f, 0.15f), VisionSource(0.25f, 0.25f, 0.10f))
        ).grid
        val encodedMask = FogOfWarEngine.encodeExploredMask(fog)
        assertTrue(encodedMask.isNotBlank())

        val decodedFog = FogOfWarEngine.decodeExploredMask(encodedMask)
        assertTrue(FogOfWarEngine.isExplored(decodedFog, 0.5f, 0.5f))
        assertTrue(FogOfWarEngine.isExplored(decodedFog, 0.25f, 0.25f))
        assertFalse(FogOfWarEngine.isExplored(decodedFog, 0.92f, 0.92f))

        val snap = ActiveCampaignSnapshot(
            sectorId = "tehran_city",
            sectorName = "Tehran (Whole City)",
            savedAtMs = 123456L,
            scrap = 520,
            fuel = 95,
            primaryHqHp = 1000f,
            primaryHqMaxHp = 1000f,
            waveNumber = 2,
            dayNumber = 1,
            dayNightPhaseName = "DAY",
            dayNightElapsedSec = 15f,
            zombiesEliminated = 14,
            runScore = 900,
            gemsEarnedThisRun = 15,
            mapTileStyleName = "SATELLITE_ESRI",
            squadStanceName = "ATTACK_MOVE",
            buildings = emptyList(),
            units = listOf(
                SavedUnitState(
                    id = 7L,
                    unitTypeName = "RECON_HUMVEE",
                    normX = 0.4f,
                    normY = 0.3f,
                    rallyX = 0.4f,
                    rallyY = 0.3f,
                    hp = 175f,
                    maxHp = 175f,
                    controlGroup = 2,
                    kills = 9
                )
            ),
            districts = emptyList(),
            fogExploredMask = encodedMask
        )
        val raw = CampaignSerializer.encode(snap)
        val restored = CampaignSerializer.decode(raw)
        assertNotNull(restored)
        assertEquals(encodedMask, restored!!.fogExploredMask)
        assertEquals(2, restored.units.first().controlGroup)
        assertEquals(9, restored.units.first().kills)
    }

    @Test
    fun wholeCityScaleDistrictNamesAndReconVisionWorkProperly() {
        val tehran = CitySector(
            id = "tehran_city",
            name = "Tehran (Whole City)",
            city = "Tehran, Iran",
            centerLat = 35.7000,
            centerLng = 51.3900,
            threatRating = "WHOLE CITY",
            roads = emptyList()
        )
        assertTrue(tehran.halfSpanLat >= 0.075)
        assertTrue(WorldCamera.MIN_ZOOM <= 11.0)
        assertTrue(WorldCamera.MAX_ZOOM >= 17.5)

        val districts = RoadNetworkPathfinder().generateDistrictsForSector("tehran_city", emptyList())
        assertEquals(6, districts.size)
        assertTrue(districts.any { it.name.contains("Tajrish") })
        assertTrue(districts.any { it.name.contains("Tehranpars") })
        assertTrue(districts.any { it.name.contains("Azadi") })

        val zombieBases = RoadNetworkPathfinder().generateZombieBasesForSector("tehran_city", emptyList())
        assertEquals(6, zombieBases.size)
        assertTrue(zombieBases.all { !it.destroyed && it.hp >= 300f })

        assertTrue(TrainableUnitType.RECON_HUMVEE.visionRadiusNorm > TrainableUnitType.RIFLE_SOLDIER.visionRadiusNorm)

        val unit = MilitaryUnit(
            id = 1L,
            unitType = TrainableUnitType.RECON_HUMVEE,
            ownerBuildingId = null,
            normX = 0.5f,
            normY = 0.5f,
            rallyX = 0.2f,
            rallyY = 0.2f,
            roadPath = emptyList(),
            hp = 175f,
            maxHp = 175f,
            rangePx = 138f,
            damage = 16f,
            fireRatePerSec = 3.2f,
            speedNormPerSec = 0.14f,
            controlGroup = 1,
            orderType = UnitOrderType.PATROL,
            patrolOriginX = 0.5f,
            patrolOriginY = 0.5f
        )
        assertEquals(1, unit.controlGroup)
        assertEquals(UnitOrderType.PATROL, unit.orderType)
    }
}
