package com.sectorzero.citydefense.domain.model

import kotlin.math.pow
import kotlin.math.roundToInt

data class DefenseUpgrade(
    val id: String,
    val name: String,
    val description: String,
    val level: Int = 1,
    val maxLevel: Int = 10,
    val baseCostGems: Int,
    val baseCostScrap: Int,
    val bonusPerLevel: Float,
    val unitLabel: String
) {
    fun nextScrapCost(): Int = (baseCostScrap * 1.38.pow((level - 1).toDouble())).roundToInt()
    fun nextGemsCost(): Int = (baseCostGems * 1.38.pow((level - 1).toDouble())).roundToInt()
}

data class StoreSupplyPack(
    val id: String,
    val name: String,
    val subtitle: String,
    val gemsReward: Int,
    val scrapReward: Int,
    val badgeText: String
)

enum class CampaignDifficulty(
    val shortLabel: String,
    val displayName: String,
    val enemyHpMult: Float,
    val enemyDamageMult: Float,
    val rewardMult: Float,
    val summary: String
) {
    STANDARD(
        shortLabel = "STD",
        displayName = "Standard",
        enemyHpMult = 1.0f,
        enemyDamageMult = 1.0f,
        rewardMult = 1.0f,
        summary = "Balanced tactical threat · 1.0x rewards"
    ),
    VETERAN(
        shortLabel = "VET",
        displayName = "Veteran",
        enemyHpMult = 1.30f,
        enemyDamageMult = 1.20f,
        rewardMult = 1.35f,
        summary = "+30% Enemy HP, +20% DMG · 1.35x Gems & Score"
    ),
    APOCALYPSE(
        shortLabel = "APOC",
        displayName = "Apocalypse",
        enemyHpMult = 1.65f,
        enemyDamageMult = 1.40f,
        rewardMult = 1.75f,
        summary = "+65% Enemy HP, +40% DMG · 1.75x Gems & Score"
    );

    companion object {
        fun fromNameOrDefault(raw: String?): CampaignDifficulty {
            return entries.firstOrNull { it.name == raw } ?: STANDARD
        }
    }
}

enum class CommanderRank(
    val title: String,
    val insignia: String,
    val minPoints: Int
) {
    CORPORAL("Corporal", "»", 0),
    SERGEANT("Sergeant", "»»", 200),
    CAPTAIN("Captain", "★", 500),
    MAJOR("Major", "★»", 950),
    COLONEL("Colonel", "★★", 1500),
    GENERAL("General", "★★★", 2300),
    SUPREME_MARSHAL("Supreme Marshal", "✦★★★✦", 3400);

    companion object {
        fun pointsForWallet(wallet: CommanderWallet): Int {
            return wallet.totalStars * 120 +
                wallet.conqueredCityIds.size * 180 +
                wallet.totalDistrictsLiberated * 25 +
                (wallet.totalCampaignKills / 4) +
                wallet.bestWave * 15
        }

        fun forWallet(wallet: CommanderWallet): CommanderRank {
            val pts = pointsForWallet(wallet)
            return entries.lastOrNull { pts >= it.minPoints } ?: CORPORAL
        }

        fun nextRankOrNull(rank: CommanderRank): CommanderRank? {
            return entries.getOrNull(rank.ordinal + 1)
        }
    }
}

enum class CampaignObjectiveId(
    val title: String,
    val description: String,
    val target: Int,
    val scrapReward: Int,
    val fuelReward: Int,
    val gemsReward: Int
) {
    ESTABLISH_PERIMETER(
        title = "Establish Perimeter",
        description = "Construct 2 defense structures & field 2 squads",
        target = 4,
        scrapReward = 120,
        fuelReward = 10,
        gemsReward = 15
    ),
    RECON_THE_FOG(
        title = "Recon the City",
        description = "Explore 35% of the metropolitan Fog of War",
        target = 35,
        scrapReward = 140,
        fuelReward = 20,
        gemsReward = 20
    ),
    BREACH_STRONGHOLD(
        title = "Breach Outpost Base",
        description = "Destroy 1 fortified Zombie Outpost Base",
        target = 1,
        scrapReward = 160,
        fuelReward = 25,
        gemsReward = 25
    ),
    RESEARCH_FIELD_TECH(
        title = "Tech Lab Doctrine",
        description = "Complete 1 Tech Lab research upgrade",
        target = 1,
        scrapReward = 180,
        fuelReward = 30,
        gemsReward = 30
    ),
    LIBERATE_HALF_CITY(
        title = "Split the Horde",
        description = "Liberate 3 of 6 City Districts",
        target = 3,
        scrapReward = 240,
        fuelReward = 40,
        gemsReward = 40
    ),
    TOTAL_LIBERATION(
        title = "Total City Liberation",
        description = "Destroy all 6 District Hives to reclaim the city",
        target = 6,
        scrapReward = 0,
        fuelReward = 0,
        gemsReward = 60
    )
}

data class CampaignObjectiveProgress(
    val id: CampaignObjectiveId,
    val current: Int,
    val target: Int = id.target,
    val claimed: Boolean = false
) {
    val completed: Boolean get() = current >= target || claimed
    val ratio: Float get() = if (target <= 0) 1f else (current.toFloat() / target.toFloat()).coerceIn(0f, 1f)
}

object CampaignStarEvaluator {
    /**
     * Awards 1-3 tactical campaign stars upon city liberation:
     * 1★ = City Liberated
     * 2★ = HQ integrity >= 60% OR liberated by Day 6 OR Veteran+ difficulty
     * 3★ = HQ integrity >= 80% AND (basesDestroyed >= 3 OR difficulty >= VETERAN)
     */
    fun computeVictoryStars(
        hqHpRatio: Float,
        dayNumber: Int,
        basesDestroyed: Int,
        difficulty: CampaignDifficulty
    ): Int {
        val threeStar = hqHpRatio >= 0.80f &&
            (basesDestroyed >= 3 || difficulty != CampaignDifficulty.STANDARD)
        if (threeStar) return 3
        val twoStar = hqHpRatio >= 0.60f || dayNumber <= 6 || difficulty != CampaignDifficulty.STANDARD
        return if (twoStar) 2 else 1
    }

    fun evaluateObjectives(
        operationalBuildingsCount: Int,
        activeUnitsCount: Int,
        exploredPercent: Int,
        basesDestroyed: Int,
        completedTechCount: Int,
        liberatedDistricts: Int,
        claimedIds: Set<CampaignObjectiveId>
    ): List<CampaignObjectiveProgress> {
        val perimProgress = operationalBuildingsCount.coerceAtMost(2) + activeUnitsCount.coerceAtMost(2)
        return listOf(
            CampaignObjectiveProgress(
                id = CampaignObjectiveId.ESTABLISH_PERIMETER,
                current = perimProgress.coerceAtMost(CampaignObjectiveId.ESTABLISH_PERIMETER.target),
                claimed = CampaignObjectiveId.ESTABLISH_PERIMETER in claimedIds
            ),
            CampaignObjectiveProgress(
                id = CampaignObjectiveId.RECON_THE_FOG,
                current = exploredPercent.coerceAtMost(CampaignObjectiveId.RECON_THE_FOG.target),
                claimed = CampaignObjectiveId.RECON_THE_FOG in claimedIds
            ),
            CampaignObjectiveProgress(
                id = CampaignObjectiveId.BREACH_STRONGHOLD,
                current = basesDestroyed.coerceAtMost(CampaignObjectiveId.BREACH_STRONGHOLD.target),
                claimed = CampaignObjectiveId.BREACH_STRONGHOLD in claimedIds
            ),
            CampaignObjectiveProgress(
                id = CampaignObjectiveId.RESEARCH_FIELD_TECH,
                current = completedTechCount.coerceAtMost(CampaignObjectiveId.RESEARCH_FIELD_TECH.target),
                claimed = CampaignObjectiveId.RESEARCH_FIELD_TECH in claimedIds
            ),
            CampaignObjectiveProgress(
                id = CampaignObjectiveId.LIBERATE_HALF_CITY,
                current = liberatedDistricts.coerceAtMost(CampaignObjectiveId.LIBERATE_HALF_CITY.target),
                claimed = CampaignObjectiveId.LIBERATE_HALF_CITY in claimedIds
            ),
            CampaignObjectiveProgress(
                id = CampaignObjectiveId.TOTAL_LIBERATION,
                current = liberatedDistricts.coerceAtMost(CampaignObjectiveId.TOTAL_LIBERATION.target),
                claimed = CampaignObjectiveId.TOTAL_LIBERATION in claimedIds
            )
        )
    }
}

data class CommanderWallet(
    val gems: Int = 250,
    val bestScore: Int = 0,
    val bestWave: Int = 1,
    val conqueredCityIds: Set<String> = emptySet(),
    val upgrades: List<DefenseUpgrade> = defaultDefenseUpgrades(),
    val cityStarRatings: Map<String, Int> = emptyMap(),
    val totalCampaignKills: Int = 0,
    val totalDistrictsLiberated: Int = 0,
    val preferredDifficultyName: String = CampaignDifficulty.STANDARD.name,
    val soundMuted: Boolean = false
) {
    val totalStars: Int get() = cityStarRatings.values.sum()
    val preferredDifficulty: CampaignDifficulty get() = CampaignDifficulty.fromNameOrDefault(preferredDifficultyName)
    val rank: CommanderRank get() = CommanderRank.forWallet(this)
    val rankPoints: Int get() = CommanderRank.pointsForWallet(this)
}

fun defaultDefenseUpgrades(): List<DefenseUpgrade> = listOf(
    DefenseUpgrade(
        id = "turret_damage",
        name = "Tungsten Core Rounds",
        description = "Increases all deployed tower & heavy tank ballistic damage.",
        baseCostGems = 50,
        baseCostScrap = 150,
        bonusPerLevel = 0.15f,
        unitLabel = "+15% Tower & Tank DMG"
    ),
    DefenseUpgrade(
        id = "troop_training",
        name = "Exoskeleton Squad Rig",
        description = "Boosts Barracks Soldier & Heavy Siege Tank armor HP and speed.",
        baseCostGems = 60,
        baseCostScrap = 180,
        bonusPerLevel = 0.18f,
        unitLabel = "+18% Unit Power"
    ),
    DefenseUpgrade(
        id = "base_fortification",
        name = "Titanium Command Bulkhead",
        description = "Reinforces HQ bunker HP, expands Power Grid slots, and upgrades the HQ Auto-Cannon.",
        baseCostGems = 40,
        baseCostScrap = 120,
        bonusPerLevel = 250f,
        unitLabel = "+250 HP & HQ Cannon"
    ),
    DefenseUpgrade(
        id = "salvage_scanner",
        name = "Automated Drone Salvage",
        description = "Increases Scrap Refinery output and Scrap harvested per eliminated zombie.",
        baseCostGems = 75,
        baseCostScrap = 200,
        bonusPerLevel = 0.20f,
        unitLabel = "+20% Scrap Economy"
    )
)

fun defaultStoreSupplyPacks(): List<StoreSupplyPack> = listOf(
    StoreSupplyPack(
        id = "starter_drop",
        name = "Tactical Supply Drop",
        subtitle = "Instant emergency Scrap & Bio-Core Gems for field deployment",
        gemsReward = 150,
        scrapReward = 400,
        badgeText = "Instant Supply"
    ),
    StoreSupplyPack(
        id = "commander_crate",
        name = "Sector Commander Crate",
        subtitle = "High-grade Bio-Core Gems & heavy fortification salvage bundle",
        gemsReward = 500,
        scrapReward = 1200,
        badgeText = "Most Popular"
    ),
    StoreSupplyPack(
        id = "orbital_vault",
        name = "Aegis Orbital Warchest",
        subtitle = "Massive reserve of Bio-Core Gems to max out sector upgrades",
        gemsReward = 1500,
        scrapReward = 3500,
        badgeText = "Best Value"
    )
)
