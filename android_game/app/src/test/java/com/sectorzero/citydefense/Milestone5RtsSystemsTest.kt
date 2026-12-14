package com.sectorzero.citydefense

import com.sectorzero.citydefense.data.local.CampaignSerializer
import com.sectorzero.citydefense.domain.model.ActiveCampaignSnapshot
import com.sectorzero.citydefense.domain.model.ActiveTechResearch
import com.sectorzero.citydefense.domain.model.DefenseBuilding
import com.sectorzero.citydefense.domain.model.DeployableBlueprint
import com.sectorzero.citydefense.domain.model.ProductionQueueItem
import com.sectorzero.citydefense.domain.model.RadarSweepPulse
import com.sectorzero.citydefense.domain.model.TechResearchId
import com.sectorzero.citydefense.domain.model.TrainableUnitType
import com.sectorzero.citydefense.domain.usecase.FogOfWarEngine
import com.sectorzero.citydefense.domain.usecase.VisionSource
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class Milestone5RtsSystemsTest {

    @Test
    fun allSevenSpecialistUnitsHaveDistinctRolesAndBuildTimes() {
        assertEquals(7, TrainableUnitType.entries.size)
        assertTrue(TrainableUnitType.entries.all { it.buildTimeSec > 0f })
        assertTrue(TrainableUnitType.SNIPER_TEAM.requiresTechLab)
        assertTrue(TrainableUnitType.SNIPER_TEAM.visionRadiusNorm > TrainableUnitType.RIFLE_SOLDIER.visionRadiusNorm)
        assertEquals(DeployableBlueprint.INFANTRY_BARRACKS, TrainableUnitType.COMBAT_ENGINEER.requiredBuilding)
        assertEquals(DeployableBlueprint.INFANTRY_BARRACKS, TrainableUnitType.ROCKET_SQUAD.requiredBuilding)
    }

    @Test
    fun productionQueueAndTechResearchProgressComputeAccurately() {
        val q = ProductionQueueItem(
            id = 1L,
            unitType = TrainableUnitType.HEAVY_SIEGE_TANK,
            producerBuildingId = 10L,
            remainingSec = 2.9f,
            totalSec = 5.8f
        )
        assertEquals(0.5f, q.progress, 0.01f)

        val tech = ActiveTechResearch(
            tech = TechResearchId.INCENDIARY_ROUNDS,
            remainingSec = 2.5f,
            totalSec = 10f
        )
        assertEquals(0.75f, tech.progress, 0.01f)
    }

    @Test
    fun radarSweepRevealsDeepFogAndTechResearchPersistsInCampaign() {
        val pulse = RadarSweepPulse(id = 1L, normX = 0.80f, normY = 0.20f, radiusNorm = 0.22f)
        val fog = FogOfWarEngine.recomputeVisibility(
            previousGrid = FogOfWarEngine.createEmptyGrid(),
            sources = listOf(VisionSource(pulse.normX, pulse.normY, pulse.radiusNorm))
        )
        assertTrue(FogOfWarEngine.isVisible(fog.grid, 0.80f, 0.20f))

        val barracks = DefenseBuilding(
            id = 5L,
            blueprint = DeployableBlueprint.INFANTRY_BARRACKS,
            normX = 0.42f,
            normY = 0.42f,
            customRallyX = 0.30f,
            customRallyY = 0.30f
        )
        assertEquals(0.30f, barracks.customRallyX ?: 0f, 0.001f)

        val snap = ActiveCampaignSnapshot(
            sectorId = "tehran_city",
            sectorName = "Tehran (Whole City)",
            savedAtMs = 999L,
            scrap = 300,
            fuel = 80,
            primaryHqHp = 1000f,
            primaryHqMaxHp = 1000f,
            waveNumber = 4,
            dayNumber = 2,
            dayNightPhaseName = "DAY",
            dayNightElapsedSec = 5f,
            zombiesEliminated = 42,
            runScore = 2400,
            gemsEarnedThisRun = 30,
            mapTileStyleName = "SATELLITE_ESRI",
            squadStanceName = "ATTACK_MOVE",
            buildings = emptyList(),
            units = emptyList(),
            districts = emptyList(),
            fogExploredMask = "E100U3996",
            destroyedBaseIds = listOf("tehran_city_zbase_0"),
            completedTechIds = listOf(TechResearchId.INCENDIARY_ROUNDS.name, TechResearchId.ORBITAL_SAT_LINK.name)
        )
        val decoded = CampaignSerializer.decode(CampaignSerializer.encode(snap))
        assertNotNull(decoded)
        assertEquals(listOf("tehran_city_zbase_0"), decoded!!.destroyedBaseIds)
        assertEquals(2, decoded.completedTechIds.size)
        assertTrue(TechResearchId.ORBITAL_SAT_LINK.name in decoded.completedTechIds)
    }
}
