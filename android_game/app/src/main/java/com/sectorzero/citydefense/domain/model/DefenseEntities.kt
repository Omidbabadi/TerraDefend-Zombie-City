package com.sectorzero.citydefense.domain.model

enum class GameScreenPhase {
    TITLE,
    PLAYING,
    PAUSED,
    GAME_OVER
}

enum class AndroidTouchActionMode {
    BUILD_OR_INSPECT,
    MOVE_ARMY_ON_ROADS,
    BOX_SELECT_UNITS
}

enum class UnitOrderType(val shortLabel: String) {
    MOVE("MOVE"),
    ATTACK_MOVE("A-MV"),
    PATROL("PTRL"),
    HOLD("HOLD"),
    FOCUS_TARGET("ATK")
}

enum class SquadStance(val shortLabel: String) {
    ATTACK_MOVE("ADVANCE"),
    HOLD_LINE("HOLD")
}

enum class DockTabCategory(val title: String) {
    DEFENSIVE("1. Defense"),
    ECONOMY("2. Economy & HQ"),
    MILITARY("3. Military"),
    UNITS("4. Units & Army")
}

enum class TrainableUnitType(
    val displayName: String,
    val costScrap: Int,
    val costFuel: Int,
    val supplyCost: Int,
    val requiredBuilding: DeployableBlueprint,
    val requiresTechLab: Boolean = false,
    val visionRadiusNorm: Float = 0.085f,
    val buildTimeSec: Float = 3.5f
) {
    RIFLE_SOLDIER(
        displayName = "Rifle Squad",
        costScrap = 75,
        costFuel = 0,
        supplyCost = 1,
        requiredBuilding = DeployableBlueprint.INFANTRY_BARRACKS,
        visionRadiusNorm = 0.088f,
        buildTimeSec = 2.8f
    ),
    COMBAT_ENGINEER(
        displayName = "Engineer",
        costScrap = 65,
        costFuel = 0,
        supplyCost = 1,
        requiredBuilding = DeployableBlueprint.INFANTRY_BARRACKS,
        visionRadiusNorm = 0.082f,
        buildTimeSec = 3.0f
    ),
    RECON_HUMVEE(
        displayName = "Recon Humvee",
        costScrap = 80,
        costFuel = 12,
        supplyCost = 1,
        requiredBuilding = DeployableBlueprint.INFANTRY_BARRACKS,
        visionRadiusNorm = 0.140f,
        buildTimeSec = 3.4f
    ),
    ROCKET_SQUAD(
        displayName = "Rocket Team",
        costScrap = 120,
        costFuel = 15,
        supplyCost = 2,
        requiredBuilding = DeployableBlueprint.INFANTRY_BARRACKS,
        visionRadiusNorm = 0.092f,
        buildTimeSec = 4.2f
    ),
    SNIPER_TEAM(
        displayName = "Sniper Team",
        costScrap = 115,
        costFuel = 10,
        supplyCost = 1,
        requiredBuilding = DeployableBlueprint.INFANTRY_BARRACKS,
        requiresTechLab = true,
        visionRadiusNorm = 0.128f,
        buildTimeSec = 4.2f
    ),
    FLAME_SQUAD(
        displayName = "Pyro Squad",
        costScrap = 105,
        costFuel = 18,
        supplyCost = 2,
        requiredBuilding = DeployableBlueprint.INFANTRY_BARRACKS,
        requiresTechLab = true,
        visionRadiusNorm = 0.085f,
        buildTimeSec = 4.0f
    ),
    HEAVY_SIEGE_TANK(
        displayName = "Siege Tank",
        costScrap = 145,
        costFuel = 35,
        supplyCost = 3,
        requiredBuilding = DeployableBlueprint.VEHICLE_FACTORY,
        visionRadiusNorm = 0.102f,
        buildTimeSec = 5.8f
    )
}

enum class TechResearchId(
    val title: String,
    val shortLabel: String,
    val description: String,
    val costScrap: Int,
    val costFuel: Int,
    val researchTimeSec: Float
) {
    INCENDIARY_ROUNDS(
        title = "Incendiary Ammo",
        shortLabel = "+25% DMG",
        description = "All infantry, snipers & rotary turrets deal +25% damage",
        costScrap = 140,
        costFuel = 25,
        researchTimeSec = 10f
    ),
    REACTIVE_ARMOR(
        title = "Reactive Armor",
        shortLabel = "+30% HP",
        description = "Reinforces all buildings, barricades & units with +30% Max HP",
        costScrap = 160,
        costFuel = 30,
        researchTimeSec = 12f
    ),
    AUTO_RELOADERS(
        title = "Auto-Reloaders",
        shortLabel = "+22% ROF",
        description = "+22% weapon fire rate across base & army, +35% faster unit training",
        costScrap = 180,
        costFuel = 35,
        researchTimeSec = 12f
    ),
    ORBITAL_SAT_LINK(
        title = "Orbital Sat Link",
        shortLabel = "+30% VIS",
        description = "+30% Fog vision radius everywhere & -40% Radar Scan cooldown",
        costScrap = 200,
        costFuel = 40,
        researchTimeSec = 14f
    )
}

data class ActiveTechResearch(
    val tech: TechResearchId,
    val remainingSec: Float,
    val totalSec: Float
) {
    val progress: Float get() = (1f - remainingSec / totalSec.coerceAtLeast(0.1f)).coerceIn(0f, 1f)
}

data class ProductionQueueItem(
    val id: Long,
    val unitType: TrainableUnitType,
    val producerBuildingId: Long,
    val remainingSec: Float,
    val totalSec: Float
) {
    val progress: Float get() = (1f - remainingSec / totalSec.coerceAtLeast(0.1f)).coerceIn(0f, 1f)
}

data class RadarSweepPulse(
    val id: Long,
    val normX: Float,
    val normY: Float,
    val radiusNorm: Float = 0.22f,
    val secondsRemaining: Float = 12f,
    val maxSeconds: Float = 12f
)

data class UnderAttackAlert(
    val normX: Float,
    val normY: Float,
    val label: String,
    val secondsRemaining: Float = 7f
)

enum class DeployableBlueprint(
    val displayName: String,
    val tab: DockTabCategory,
    val flatCostScrap: Int,
    val costFuel: Int = 0,
    val powerDelta: Int = 0,
    val supplyBonus: Int = 0,
    val baseHp: Float,
    val baseRangePx: Float,
    val baseDamage: Float,
    val fireRatePerSec: Float,
    val splashRadiusNorm: Float = 0f,
    val squareZoneHalfSpan: Float? = null,
    val requiresRoadPlacement: Boolean = false,
    val roleSummary: String
) {
    ROAD_BARRICADE(
        displayName = "Barricade",
        tab = DockTabCategory.DEFENSIVE,
        flatCostScrap = 65,
        powerDelta = 0,
        baseHp = 540f,
        baseRangePx = 0f,
        baseDamage = 0f,
        fireRatePerSec = 0f,
        requiresRoadPlacement = true,
        roleSummary = "ON ROADS ONLY · Blocks & funnels hordes"
    ),
    ROAD_MINEFIELD(
        displayName = "C4 Mines",
        tab = DockTabCategory.DEFENSIVE,
        flatCostScrap = 85,
        costFuel = 15,
        powerDelta = 0,
        baseHp = 120f,
        baseRangePx = 0f,
        baseDamage = 240f,
        fireRatePerSec = 0f,
        splashRadiusNorm = 0.024f,
        requiresRoadPlacement = true,
        roleSummary = "ON ROADS ONLY · Explosive ambush trap"
    ),
    ROAD_CHECKPOINT(
        displayName = "Checkpoint",
        tab = DockTabCategory.DEFENSIVE,
        flatCostScrap = 145,
        costFuel = 10,
        powerDelta = -2,
        baseHp = 700f,
        baseRangePx = 128f,
        baseDamage = 18f,
        fireRatePerSec = 3.0f,
        requiresRoadPlacement = true,
        roleSummary = "ON ROADS ONLY · Armored MG roadblock"
    ),
    ROTARY_TURRET(
        displayName = "Rotary Turret",
        tab = DockTabCategory.DEFENSIVE,
        flatCostScrap = 100,
        powerDelta = -2,
        baseHp = 220f,
        baseRangePx = 140f,
        baseDamage = 15f,
        fireRatePerSec = 3.2f,
        roleSummary = "Off-Road · Rapid Point-Defense (-2 PWR)"
    ),
    RAIL_SNIPER_TOWER(
        displayName = "Rail Sniper",
        tab = DockTabCategory.DEFENSIVE,
        flatCostScrap = 160,
        powerDelta = -4,
        baseHp = 190f,
        baseRangePx = 250f,
        baseDamage = 78f,
        fireRatePerSec = 0.72f,
        roleSummary = "Off-Road · Long-Range Piercer (-4 PWR)"
    ),
    CRYO_EMP_PYLON(
        displayName = "Cryo EMP",
        tab = DockTabCategory.DEFENSIVE,
        flatCostScrap = 145,
        powerDelta = -3,
        baseHp = 210f,
        baseRangePx = 125f,
        baseDamage = 12f,
        fireRatePerSec = 1.15f,
        splashRadiusNorm = 0.016f,
        roleSummary = "Off-Road · AoE Slow & Shock (-3 PWR)"
    ),
    MORTAR_BATTERY(
        displayName = "Mortar",
        tab = DockTabCategory.DEFENSIVE,
        flatCostScrap = 185,
        costFuel = 15,
        powerDelta = -4,
        baseHp = 240f,
        baseRangePx = 225f,
        baseDamage = 58f,
        fireRatePerSec = 0.55f,
        splashRadiusNorm = 0.020f,
        roleSummary = "Off-Road · Heavy AoE Artillery (-4 PWR)"
    ),
    HEAVY_FORTRESS(
        displayName = "Fortress",
        tab = DockTabCategory.DEFENSIVE,
        flatCostScrap = 190,
        powerDelta = -5,
        baseHp = 680f,
        baseRangePx = 185f,
        baseDamage = 44f,
        fireRatePerSec = 1.95f,
        squareZoneHalfSpan = 0.16f,
        roleSummary = "Off-Road · Armored Bastion (-5 PWR)"
    ),
    POWER_PLANT(
        displayName = "Generator",
        tab = DockTabCategory.ECONOMY,
        flatCostScrap = 110,
        powerDelta = 18,
        baseHp = 240f,
        baseRangePx = 0f,
        baseDamage = 0f,
        fireRatePerSec = 0f,
        roleSummary = "Off-Road · +18 Power (+6/lvl)"
    ),
    SCRAP_REFINERY(
        displayName = "Refinery",
        tab = DockTabCategory.ECONOMY,
        flatCostScrap = 120,
        powerDelta = -2,
        baseHp = 230f,
        baseRangePx = 60f,
        baseDamage = 0f,
        fireRatePerSec = 0f,
        roleSummary = "Off-Road · +5 Scrap/s + 2x Node Boost"
    ),
    FORWARD_HQ_BASE(
        displayName = "Forward HQ",
        tab = DockTabCategory.ECONOMY,
        flatCostScrap = 260,
        powerDelta = 8,
        supplyBonus = 4,
        baseHp = 620f,
        baseRangePx = 165f,
        baseDamage = 26f,
        fireRatePerSec = 2.2f,
        squareZoneHalfSpan = 0.25f,
        roleSummary = "Off-Road · Expands Zone +8 PWR +4 SUP"
    ),
    INFANTRY_BARRACKS(
        displayName = "Barracks",
        tab = DockTabCategory.MILITARY,
        flatCostScrap = 150,
        powerDelta = -2,
        supplyBonus = 4,
        baseHp = 260f,
        baseRangePx = 115f,
        baseDamage = 14f,
        fireRatePerSec = 1.5f,
        roleSummary = "Off-Road · Unlocks Squads & Humvee"
    ),
    VEHICLE_FACTORY(
        displayName = "Tank Plant",
        tab = DockTabCategory.MILITARY,
        flatCostScrap = 210,
        costFuel = 20,
        powerDelta = -4,
        supplyBonus = 4,
        baseHp = 340f,
        baseRangePx = 125f,
        baseDamage = 20f,
        fireRatePerSec = 1.2f,
        roleSummary = "Off-Road · Builds Siege Tanks (+4 SUP)"
    ),
    TECH_LAB(
        displayName = "Tech Lab",
        tab = DockTabCategory.MILITARY,
        flatCostScrap = 220,
        costFuel = 25,
        powerDelta = -5,
        baseHp = 280f,
        baseRangePx = 0f,
        baseDamage = 0f,
        fireRatePerSec = 0f,
        roleSummary = "Off-Road · +15% Fire Rate & Pyro Squad"
    ),
    ORBITAL_AIRSTRIKE(
        displayName = "Airstrike",
        tab = DockTabCategory.MILITARY,
        flatCostScrap = 200,
        costFuel = 30,
        powerDelta = 0,
        baseHp = 1f,
        baseRangePx = 145f,
        baseDamage = 290f,
        fireRatePerSec = 1f,
        splashRadiusNorm = 0.045f,
        roleSummary = "Instant Napalm Bombardment (200S 30F)"
    );

    fun rangeNorm(): Float = baseRangePx / WORLD_RANGE_DIVISOR

    companion object {
        // Calibrated for ~18 km whole-city normalized coordinates so turret & unit ranges match street-block scale
        const val WORLD_RANGE_DIVISOR = 4500f
    }
}

enum class ZombieArchetype {
    WALKER,
    RUNNER,
    SPITTER,
    JUGGERNAUT,
    SIEGE_TITAN
}

enum class MapEventType(val shortLabel: String) {
    HELICOPTER_SUPPLY_DROP("SUPPLY DROP"),
    SURVIVOR_SOS("RESCUE SOS")
}

data class MapEventEntity(
    val id: Long,
    val type: MapEventType,
    val normX: Float,
    val normY: Float,
    val secondsRemaining: Float,
    val maxSeconds: Float = 32f
)

data class FloatingPopup(
    val id: Long,
    val normX: Float,
    val normY: Float,
    val text: String,
    val colorArgb: Long,
    val progress: Float = 0f,
    val durationSec: Float = 0.95f
)

enum class ProjectileStyle {
    BULLET,
    RAIL_BEAM,
    CRYO_PULSE,
    MORTAR_SHELL,
    FLAME_STREAM,
    ZOMBIE_ACID,
    REPAIR_BEAM
}

data class VisualProjectile(
    val id: Long,
    val startX: Float,
    val startY: Float,
    val endX: Float,
    val endY: Float,
    val progress: Float = 0f,
    val durationSec: Float = 0.16f,
    val style: ProjectileStyle
)

data class VisualExplosion(
    val id: Long,
    val normX: Float,
    val normY: Float,
    val maxRadiusNorm: Float,
    val progress: Float = 0f,
    val durationSec: Float = 0.36f,
    val colorArgb: Long
)

data class PowerGridStatus(
    val produced: Int = 12,
    val consumed: Int = 0
) {
    val isLowPower: Boolean get() = consumed > produced
    val efficiencyMultiplier: Float get() = if (isLowPower) 0.55f else 1.0f
}

data class DefenseBuilding(
    val id: Long,
    val blueprint: DeployableBlueprint,
    val normX: Float,
    val normY: Float,
    val roadAngleRad: Float = 0f,
    val level: Int = 1,
    val hp: Float = blueprint.baseHp,
    val maxHp: Float = blueprint.baseHp,
    val buildProgress: Float = 0f,
    val heat: Float = 0f,
    val overheated: Boolean = false,
    val cooldown: Float = 0f,
    val economyTimer: Float = 0f,
    val turretAngleRad: Float = 0f,
    val customRallyX: Float? = null,
    val customRallyY: Float? = null
) {
    val upgradeCostScrap: Int
        get() = (blueprint.flatCostScrap * 0.8f * level).toInt()

    fun effectivePowerDelta(): Int {
        return if (blueprint == DeployableBlueprint.POWER_PLANT) {
            blueprint.powerDelta + (level - 1) * 6
        } else {
            blueprint.powerDelta
        }
    }

    fun visionRadiusNorm(): Float = when (blueprint) {
        DeployableBlueprint.TECH_LAB -> 0.185f // Long-range tactical radar
        DeployableBlueprint.FORWARD_HQ_BASE -> 0.125f
        DeployableBlueprint.HEAVY_FORTRESS,
        DeployableBlueprint.RAIL_SNIPER_TOWER,
        DeployableBlueprint.MORTAR_BATTERY -> 0.090f
        DeployableBlueprint.ROAD_MINEFIELD -> 0.045f
        else -> 0.072f
    }
}

data class MilitaryUnit(
    val id: Long,
    val unitType: TrainableUnitType,
    val ownerBuildingId: Long?,
    val selected: Boolean = true,
    val normX: Float,
    val normY: Float,
    val rallyX: Float,
    val rallyY: Float,
    val roadPath: List<GeoPoint>,
    val roadPathIndex: Int = 0,
    val hp: Float,
    val maxHp: Float,
    val rangePx: Float,
    val damage: Float,
    val fireRatePerSec: Float,
    val speedNormPerSec: Float,
    val cooldown: Float = 0f,
    val headingRad: Float = 0f,
    val kills: Int = 0,
    val controlGroup: Int = 0, // 0 = unassigned, 1..3 = persistent RTS control group G1..G3
    val orderType: UnitOrderType = UnitOrderType.ATTACK_MOVE,
    val patrolOriginX: Float? = null,
    val patrolOriginY: Float? = null,
    val patrolHeadingToTarget: Boolean = true,
    val focusHiveId: String? = null,
    val focusZombieId: Long? = null
) {
    val veteranRank: Int
        get() = when {
            kills >= 16 -> 3
            kills >= 8 -> 2
            kills >= 3 -> 1
            else -> 0
        }

    fun effectiveDamage(): Float = damage * (1f + veteranRank * 0.15f)

    fun rangeNorm(): Float = rangePx / DeployableBlueprint.WORLD_RANGE_DIVISOR
}

data class ZombieHostile(
    val id: Long,
    val archetype: ZombieArchetype,
    val normX: Float,
    val normY: Float,
    val hp: Float,
    val maxHp: Float,
    val speedNormPerSec: Float,
    val damage: Float,
    val scrapReward: Int,
    val roadIndex: Int,
    val waypointIndex: Int = 1,
    val streetPath: List<GeoPoint> = emptyList(),
    val streetPathIndex: Int = 0,
    val slowTimer: Float = 0f,
    val attackCooldown: Float = 0f
)
