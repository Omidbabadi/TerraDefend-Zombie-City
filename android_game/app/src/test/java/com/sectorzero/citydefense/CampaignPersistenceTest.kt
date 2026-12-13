package com.sectorzero.citydefense

import com.sectorzero.citydefense.data.local.CampaignSerializer
import com.sectorzero.citydefense.domain.model.ActiveCampaignSnapshot
import com.sectorzero.citydefense.domain.model.SavedBuildingState
import com.sectorzero.citydefense.domain.model.SavedDistrictState
import com.sectorzero.citydefense.domain.model.SavedUnitState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class CampaignPersistenceTest {

    @Test
    fun campaignSnapshotRoundTripsCleanlyThroughSerializer() {
        val original = ActiveCampaignSnapshot(
            sectorId = "tehran_azadi",
            sectorName = "Tehran Central (Azadi & Valiasr)",
            savedAtMs = 1765651000000L,
            scrap = 825,
            fuel = 142,
            primaryHqHp = 910.5f,
            primaryHqMaxHp = 1250f,
            waveNumber = 5,
            dayNumber = 3,
            dayNightPhaseName = "NIGHT",
            dayNightElapsedSec = 11.25f,
            zombiesEliminated = 64,
            runScore = 2480,
            gemsEarnedThisRun = 85,
            mapTileStyleName = "HYBRID_GOOGLE",
            squadStanceName = "ATTACK_MOVE",
            buildings = listOf(
                SavedBuildingState(1L, "ROTARY_TURRET", 0.42f, 0.44f, 3, 280f, 374f, 1f),
                SavedBuildingState(2L, "ROAD_BARRICADE", 0.50f, 0.32f, 1, 410f, 520f, 1f),
                SavedBuildingState(3L, "TECH_LAB", 0.58f, 0.54f, 1, 280f, 280f, 0.65f)
            ),
            units = listOf(
                SavedUnitState(10L, "HEAVY_SIEGE_TANK", 0.35f, 0.35f, 0.20f, 0.22f, 440f, 490f),
                SavedUnitState(11L, "FLAME_SQUAD", 0.48f, 0.28f, 0.50f, 0.14f, 210f, 245f)
            ),
            districts = listOf(
                SavedDistrictState("tehran_azadi_dist_0", liberated = true, hiveHp = 0f, hiveDestroyed = true),
                SavedDistrictState("tehran_azadi_dist_1", liberated = false, hiveHp = 295.5f, hiveDestroyed = false)
            )
        )

        val encoded = CampaignSerializer.encode(original)
        val decoded = CampaignSerializer.decode(encoded)

        assertNotNull(decoded)
        assertEquals(original, decoded)
        assertEquals(1, decoded!!.liberatedCount)
        assertEquals(2, decoded.totalDistricts)
    }

    @Test
    fun handlesEmptyCollectionsAndCorruptedInputGracefully() {
        val minimal = ActiveCampaignSnapshot(
            sectorId = "berlin_alexanderplatz",
            sectorName = "Berlin Fortress",
            savedAtMs = 1L,
            scrap = 450,
            fuel = 65,
            primaryHqHp = 1000f,
            primaryHqMaxHp = 1000f,
            waveNumber = 1,
            dayNumber = 1,
            dayNightPhaseName = "DAY",
            dayNightElapsedSec = 0f,
            zombiesEliminated = 0,
            runScore = 0,
            gemsEarnedThisRun = 0,
            mapTileStyleName = "SATELLITE_ESRI",
            squadStanceName = "HOLD_LINE",
            buildings = emptyList(),
            units = emptyList(),
            districts = emptyList()
        )
        val roundTripped = CampaignSerializer.decode(CampaignSerializer.encode(minimal))
        assertNotNull(roundTripped)
        assertTrue(roundTripped!!.buildings.isEmpty())
        assertTrue(roundTripped.units.isEmpty())

        assertNull(CampaignSerializer.decode(""))
        assertNull(CampaignSerializer.decode("corrupted-payload-without-headers"))
    }
}
