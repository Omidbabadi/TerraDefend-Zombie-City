package com.sectorzero.citydefense.domain.model

enum class GameScreenPhase {
    TITLE,
    PLAYING,
    PAUSED,
    GAME_OVER
}

enum class AndroidTouchActionMode {
    BUILD_OR_INSPECT,
    MOVE_ARMY_ON_ROADS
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
    val requiresTechLab: Boolean = false
) {
    RIFLE_SOLDIER(
        displayName = "Rifle Squad",
        costScrap = 75,
        costFuel = 0,
        supplyCost = 1,
        requiredBuilding = DeployableBlueprint.INFANTRY_BARRACKS
    ),
    FLAME_SQUAD(
        displayName = "Pyro Flame Squad",
        costScrap = 105,
        costFuel = 18,
        supplyCost = 2,
        requiredBuilding = DeployableBlueprint.INFANTRY_BARRACKS,
        requiresTechLab = true
    ),
    HEAVY_SIEGE_TANK(
        displayName = "Heavy Siege Tank",
        costScrap = 145,
        costFuel = 35,
        supplyCost = 3,
        requiredBuilding = DeployableBlueprint.VEHICLE_FACTORY
    )
}

enum class DeployableBlueprint(
    val displayName: String,
    val tab: DockTabCategory,
    val flatCostScrap: Int,
    val costFuel: Int = 0,
    val powerDelta: Int = 0, // positive = generates power, negative = consumes power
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
        displayName = "Road Barricade",
        tab = DockTabCategory.DEFENSIVE,
        flatCostScrap = 65,
        powerDelta = 0,
        baseHp = 520f,
        baseRangePx = 0f,
        baseDamage = 0f,
        fireRatePerSec = 0f,
        requiresRoadPlacement = true,
        roleSummary = "Placed ON roads · Blocks & stalls zombie hordes"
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
        roleSummary = "Rapid Point-Defense · -2 PWR"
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
        roleSummary = "Long-Range Piercer · -4 PWR"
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
        splashRadiusNorm = 0.045f,
        roleSummary = "AoE Slow & Shock Pulse · -3 PWR"
    ),
    MORTAR_BATTERY(
        displayName = "Mortar Battery",
        tab = DockTabCategory.DEFENSIVE,
        flatCostScrap = 185,
        costFuel = 15,
        powerDelta = -4,
        baseHp = 240f,
        baseRangePx = 225f,
        baseDamage = 58f,
        fireRatePerSec = 0.55f,
        splashRadiusNorm = 0.068f,
        roleSummary = "Heavy AoE Artillery · -4 PWR"
    ),
    HEAVY_FORTRESS(
        displayName = "Heavy Fortress",
        tab = DockTabCategory.DEFENSIVE,
        flatCostScrap = 190,
        powerDelta = -5,
        baseHp = 680f,
        baseRangePx = 185f,
        baseDamage = 44f,
        fireRatePerSec = 1.95f,
        squareZoneHalfSpan = 0.16f,
        roleSummary = "Armored Bastion · 680 HP · -5 PWR"
    ),
    POWER_PLANT(
        displayName = "Power Generator",
        tab = DockTabCategory.ECONOMY,
        flatCostScrap = 110,
        powerDelta = 18,
        baseHp = 240f,
        baseRangePx = 0f,
        baseDamage = 0f,
        fireRatePerSec = 0f,
        roleSummary = "Generates +18 Power (+6/lvl)"
    ),
    SCRAP_REFINERY(
        displayName = "Scrap Refinery",
        tab = DockTabCategory.ECONOMY,
        flatCostScrap = 120,
        powerDelta = -2,
        baseHp = 230f,
        baseRangePx = 60f,
        baseDamage = 0f,
        fireRatePerSec = 0f,
        roleSummary = "+5 Scrap/s · Boosts nearby Resource Nodes"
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
        roleSummary = "Expands City Zone · +8 PWR · +4 Supply"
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
        roleSummary = "Trains Infantry · +4 Supply · -2 PWR"
    ),
    VEHICLE_FACTORY(
        displayName = "Vehicle Factory",
        tab = DockTabCategory.MILITARY,
        flatCostScrap = 210,
        costFuel = 20,
        powerDelta = -4,
        supplyBonus = 4,
        baseHp = 340f,
        baseRangePx = 125f,
        baseDamage = 20f,
        fireRatePerSec = 1.2f,
        roleSummary = "Builds Siege Tanks · +4 Supply · -4 PWR"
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
        roleSummary = "+15% Global Fire Rate · Unlocks Pyro Squad"
    ),
    ORBITAL_AIRSTRIKE(
        displayName = "Orbital Strike",
        tab = DockTabCategory.MILITARY,
        flatCostScrap = 200,
        costFuel = 30,
        powerDelta = 0,
        baseHp = 1f,
        baseRangePx = 145f,
        baseDamage = 280f,
        fireRatePerSec = 1f,
        splashRadiusNorm = 0.145f,
        roleSummary = "Instant Napalm Bombardment (200S + 30F)"
    )
}

enum class ZombieArchetype {
    WALKER,
    RUNNER,
    SPITTER,
    JUGGERNAUT
}

enum class ProjectileStyle {
    BULLET,
    RAIL_BEAM,
    CRYO_PULSE,
    MORTAR_SHELL,
    FLAME_STREAM,
    ZOMBIE_ACID
}

data class VisualProjectile(
    val id: Long,
    val startX: Float,
    val startY: Float,
    val endX: Float,
    val endY: Float,
    val progress: Float = 0f, // 0..1
    val durationSec: Float = 0.16f,
    val style: ProjectileStyle
)

data class VisualExplosion(
    val id: Long,
    val normX: Float,
    val normY: Float,
    val maxRadiusNorm: Float,
    val progress: Float = 0f, // 0..1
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
    val level: Int = 1,
    val hp: Float = blueprint.baseHp,
    val maxHp: Float = blueprint.baseHp,
    val buildProgress: Float = 0f,
    val heat: Float = 0f,
    val overheated: Boolean = false,
    val cooldown: Float = 0f,
    val economyTimer: Float = 0f,
    val turretAngleRad: Float = 0f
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
    val headingRad: Float = 0f
)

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
    val slowTimer: Float = 0f,
    val attackCooldown: Float = 0f
)
