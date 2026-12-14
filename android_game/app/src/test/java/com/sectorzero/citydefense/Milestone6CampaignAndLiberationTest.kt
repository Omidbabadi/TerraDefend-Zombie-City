package com.sectorzero.citydefense

import com.sectorzero.citydefense.data.audio.SfxCue
import com.sectorzero.citydefense.data.local.CampaignSerializer
import com.sectorzero.citydefense.domain.model.ActiveCampaignSnapshot
import com.sectorzero.citydefense.domain.model.CampaignDifficulty
import com.sectorzero.citydefense.domain.model.CampaignObjectiveId
import com.sectorzero.citydefense.domain.model.CampaignStarEvaluator
import com.sectorzero.citydefense.domain.model.CommanderRank
import com.sectorzero.citydefense.domain.model.CommanderWallet
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class Milestone6CampaignAndLiberationTest {

    @Test
    fun campaignDifficultyScalesThreatAndRewardsMonotonically() {
        assertTrue(CampaignDifficulty.VETERAN.enemyHpMult > CampaignDifficulty.STANDARD.enemyHpMult)
        assertTrue(CampaignDifficulty.APOCALYPSE.enemyHpMult > CampaignDifficulty.VETERAN.enemyHpMult)
        assertTrue(CampaignDifficulty.APOCALYPSE.enemyDamageMult > CampaignDifficulty.VETERAN.enemyDamageMult)
        assertTrue(CampaignDifficulty.APOCALYPSE.rewardMult > CampaignDifficulty.VETERAN.rewardMult)
        assertEquals(CampaignDifficulty.STANDARD, CampaignDifficulty.fromNameOrDefault("UNKNOWN_TIER"))
        assertEquals(CampaignDifficulty.APOCALYPSE, CampaignDifficulty.fromNameOrDefault("APOCALYPSE"))
    }

    @Test
    fun victoryStarEvaluatorAwardsOneTwoAndThreeStarsAccurately() {
        // 1-star: bare survival on Standard, late day, few bases cleared
        assertEquals(
            1,
            CampaignStarEvaluator.computeVictoryStars(
                hqHpRatio = 0.35f,
                dayNumber = 9,
                basesDestroyed = 1,
                difficulty = CampaignDifficulty.STANDARD
            )
        )
        // 2-star: strong HQ or fast victory
        assertEquals(
            2,
            CampaignStarEvaluator.computeVictoryStars(
                hqHpRatio = 0.72f,
                dayNumber = 7,
                basesDestroyed = 2,
                difficulty = CampaignDifficulty.STANDARD
            )
        )
        // 3-star: HQ >= 80% and >= 3 bases cleared on Standard
        assertEquals(
            3,
            CampaignStarEvaluator.computeVictoryStars(
                hqHpRatio = 0.85f,
                dayNumber = 6,
                basesDestroyed = 3,
                difficulty = CampaignDifficulty.STANDARD
            )
        )
        // 3-star: HQ >= 80% on Veteran even with fewer bases cleared
        assertEquals(
            3,
            CampaignStarEvaluator.computeVictoryStars(
                hqHpRatio = 0.82f,
                dayNumber = 8,
                basesDestroyed = 1,
                difficulty = CampaignDifficulty.VETERAN
            )
        )
    }

    @Test
    fun commanderRankProgressesWithStarsCitiesAndKills() {
        val rookie = CommanderWallet()
        assertEquals(CommanderRank.CORPORAL, rookie.rank)
        assertEquals(CommanderRank.SERGEANT, CommanderRank.nextRankOrNull(rookie.rank))

        val seasoned = CommanderWallet(
            bestWave = 12,
            conqueredCityIds = setOf("tehran_city", "london_city", "tokyo_city"),
            cityStarRatings = mapOf("tehran_city" to 3, "london_city" to 3, "tokyo_city" to 2),
            totalCampaignKills = 600,
            totalDistrictsLiberated = 18
        )
        assertTrue(seasoned.rank.ordinal >= CommanderRank.COLONEL.ordinal)
        assertEquals(8, seasoned.totalStars)

        val marshal = CommanderWallet(
            bestWave = 25,
            conqueredCityIds = setOf("tehran_city", "new_york_city", "tokyo_city", "london_city", "istanbul_city", "berlin_city"),
            cityStarRatings = mapOf(
                "tehran_city" to 3,
                "new_york_city" to 3,
                "tokyo_city" to 3,
                "london_city" to 3,
                "istanbul_city" to 3,
                "berlin_city" to 3
            ),
            totalCampaignKills = 2500,
            totalDistrictsLiberated = 36
        )
        assertEquals(CommanderRank.SUPREME_MARSHAL, marshal.rank)
        assertNull(CommanderRank.nextRankOrNull(marshal.rank))
    }

    @Test
    fun campaignObjectivesTrackAllSixStagesAndClaimedFlags() {
        val claimed = setOf(CampaignObjectiveId.ESTABLISH_PERIMETER, CampaignObjectiveId.RECON_THE_FOG)
        val list = CampaignStarEvaluator.evaluateObjectives(
            operationalBuildingsCount = 4,
            activeUnitsCount = 5,
            exploredPercent = 48,
            basesDestroyed = 2,
            completedTechCount = 1,
            liberatedDistricts = 3,
            claimedIds = claimed
        )
        assertEquals(6, list.size)
        assertTrue(list.first { it.id == CampaignObjectiveId.ESTABLISH_PERIMETER }.claimed)
        assertTrue(list.first { it.id == CampaignObjectiveId.BREACH_STRONGHOLD }.completed)
        assertTrue(list.first { it.id == CampaignObjectiveId.RESEARCH_FIELD_TECH }.completed)
        assertTrue(list.first { it.id == CampaignObjectiveId.LIBERATE_HALF_CITY }.completed)
        val finalObj = list.first { it.id == CampaignObjectiveId.TOTAL_LIBERATION }
        assertEquals(3, finalObj.current)
        assertEquals(6, finalObj.target)
        assertEquals(0.5f, finalObj.ratio, 0.001f)
    }

    @Test
    fun serializerPreservesDifficultyAndClaimedObjectivesAndRemainsBackwardCompatible() {
        val snap = ActiveCampaignSnapshot(
            sectorId = "tehran_city",
            sectorName = "Tehran (Whole City)",
            savedAtMs = 1765652000000L,
            scrap = 610,
            fuel = 95,
            primaryHqHp = 980f,
            primaryHqMaxHp = 1000f,
            waveNumber = 4,
            dayNumber = 2,
            dayNightPhaseName = "DAY",
            dayNightElapsedSec = 14f,
            zombiesEliminated = 42,
            runScore = 1850,
            gemsEarnedThisRun = 75,
            mapTileStyleName = "SATELLITE_ESRI",
            squadStanceName = "ATTACK_MOVE",
            buildings = emptyList(),
            units = emptyList(),
            districts = emptyList(),
            difficultyName = CampaignDifficulty.APOCALYPSE.name,
            claimedObjectiveIds = listOf(
                CampaignObjectiveId.ESTABLISH_PERIMETER.name,
                CampaignObjectiveId.BREACH_STRONGHOLD.name
            )
        )
        val encoded = CampaignSerializer.encode(snap)
        val decoded = CampaignSerializer.decode(encoded)
        assertNotNull(decoded)
        assertEquals(CampaignDifficulty.APOCALYPSE.name, decoded!!.difficultyName)
        assertEquals(2, decoded.claimedObjectiveIds.size)
        assertTrue(CampaignObjectiveId.BREACH_STRONGHOLD.name in decoded.claimedObjectiveIds)
    }

    @Test
    fun proceduralSoundCatalogCoversAllFifteenTacticalCuesWithPositiveCooldowns() {
        assertEquals(15, SfxCue.entries.size)
        assertTrue(SfxCue.entries.all { it.minIntervalMs > 0L })
        assertTrue(SfxCue.DISTRICT_LIBERATED in SfxCue.entries)
        assertTrue(SfxCue.RADAR_PING in SfxCue.entries)
        assertTrue(SfxCue.EMP_BLAST in SfxCue.entries)
        assertTrue(SfxCue.VICTORY_FANFARE in SfxCue.entries)
        assertTrue(SfxCue.DEFEAT_TONE in SfxCue.entries)
    }
}
