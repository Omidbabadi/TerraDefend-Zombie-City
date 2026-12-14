package com.sectorzero.citydefense.domain.usecase

import com.sectorzero.citydefense.domain.model.CityDistrict
import com.sectorzero.citydefense.domain.model.CitySector
import com.sectorzero.citydefense.domain.model.DefenseBuilding
import com.sectorzero.citydefense.domain.model.DeployableBlueprint
import com.sectorzero.citydefense.domain.model.DistrictBonusType
import com.sectorzero.citydefense.domain.model.GeoPoint
import com.sectorzero.citydefense.domain.model.MapResourceNode
import com.sectorzero.citydefense.domain.model.MilitaryUnit
import com.sectorzero.citydefense.domain.model.PowerGridStatus
import com.sectorzero.citydefense.domain.model.RealRoadCorridor
import com.sectorzero.citydefense.domain.model.ResourceNodeType
import com.sectorzero.citydefense.domain.model.SquareTerritoryZone
import com.sectorzero.citydefense.domain.model.ZombieHive
import com.sectorzero.citydefense.domain.model.ZombieOutpostBase
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

data class RoadProjection(
    val x: Float,
    val y: Float,
    val roadIndex: Int,
    val segmentIndex: Int,
    val segmentT: Float,
    val distance: Float,
    val roadAngleRad: Float = 0f
)

data class MapControlSummary(
    val playerPercent: Int,
    val zombiePercent: Int,
    val hqCount: Int,
    val squareHqZones: List<SquareTerritoryZone>
)

data class PlacementCheckResult(
    val valid: Boolean,
    val reason: String,
    val snappedX: Float? = null,
    val snappedY: Float? = null,
    val snappedAngleRad: Float = 0f
)

class RoadNetworkPathfinder {

    /**
     * Projects any normalized city coordinate (px, py) onto the closest point on the real road network.
     */
    fun projectPointToNearestRoad(
        px: Float,
        py: Float,
        roads: List<RealRoadCorridor>
    ): RoadProjection {
        if (roads.isEmpty()) {
            return RoadProjection(px, py, 0, 0, 0f, 0f)
        }

        var bestX = px
        var bestY = py
        var bestRoadIdx = 0
        var bestSegIdx = 0
        var bestT = 0f
        var bestDist = Float.MAX_VALUE
        var bestAngle = 0f

        roads.forEachIndexed { rIdx, road ->
            val pts = road.waypoints
            for (sIdx in 0 until (pts.size - 1)) {
                val p1 = pts[sIdx]
                val p2 = pts[sIdx + 1]
                val dx = p2.x - p1.x
                val dy = p2.y - p1.y
                val lenSq = dx * dx + dy * dy
                val t = if (lenSq <= 0f) {
                    0f
                } else {
                    (((px - p1.x) * dx + (py - p1.y) * dy) / lenSq).coerceIn(0f, 1f)
                }
                val projX = p1.x + t * dx
                val projY = p1.y + t * dy
                val d = hypot(px - projX, py - projY)
                if (d < bestDist) {
                    bestDist = d
                    bestX = projX
                    bestY = projY
                    bestRoadIdx = rIdx
                    bestSegIdx = sIdx
                    bestT = t
                    bestAngle = atan2(dy, dx)
                }
            }
        }

        return RoadProjection(
            x = bestX,
            y = bestY,
            roadIndex = bestRoadIdx,
            segmentIndex = bestSegIdx,
            segmentT = bestT,
            distance = bestDist,
            roadAngleRad = bestAngle
        )
    }

    /**
     * Computes a strict real-road path for a Soldier Squad, Pyro Squad, or Heavy Siege Tank.
     */
    fun computeRoadNetworkPath(
        startX: Float,
        startY: Float,
        targetX: Float,
        targetY: Float,
        roads: List<RealRoadCorridor>
    ): List<GeoPoint> {
        if (roads.isEmpty()) {
            return listOf(GeoPoint(targetX, targetY))
        }

        val startProj = projectPointToNearestRoad(startX, startY, roads)
        val endProj = projectPointToNearestRoad(targetX, targetY, roads)
        val raw = mutableListOf<GeoPoint>()

        raw.add(GeoPoint(startProj.x, startProj.y))

        if (startProj.roadIndex == endProj.roadIndex) {
            val pts = roads[startProj.roadIndex].waypoints
            val posA = startProj.segmentIndex + startProj.segmentT
            val posB = endProj.segmentIndex + endProj.segmentT

            if (posA < posB) {
                for (i in (startProj.segmentIndex + 1)..endProj.segmentIndex) {
                    raw.add(pts[i])
                }
            } else if (posA > posB) {
                for (i in startProj.segmentIndex downTo (endProj.segmentIndex + 1)) {
                    raw.add(pts[i])
                }
            }
        } else {
            val ptsA = roads[startProj.roadIndex].waypoints
            for (i in (startProj.segmentIndex + 1) until ptsA.size) {
                raw.add(ptsA[i])
            }
            val ptsB = roads[endProj.roadIndex].waypoints
            for (i in (ptsB.size - 2) downTo (endProj.segmentIndex + 1)) {
                raw.add(ptsB[i])
            }
        }

        raw.add(GeoPoint(endProj.x, endProj.y))

        val cleaned = mutableListOf<GeoPoint>()
        for (pt in raw) {
            val prev = cleaned.lastOrNull()
            if (prev == null || hypot(pt.x - prev.x, pt.y - prev.y) >= 0.004f) {
                cleaned.add(pt)
            }
        }
        return if (cleaned.isNotEmpty()) cleaned else listOf(GeoPoint(endProj.x, endProj.y))
    }

    /**
     * Deterministically generates 6 strategic off-road resource nodes (Scrapyards, Fuel Depots,
     * Power Substations) safely clear of all real road corridors.
     */
    fun generateResourceNodesForSector(
        sectorId: String,
        roads: List<RealRoadCorridor>
    ): List<MapResourceNode> {
        val templates = listOf(
            Triple(ResourceNodeType.SCRAPYARD, "Central Scrapyard", Pair(0.31f, 0.34f)),
            Triple(ResourceNodeType.FUEL_DEPOT, "North Fuel Depot", Pair(0.52f, 0.16f)),
            Triple(ResourceNodeType.SUBSTATION, "East Grid Substation", Pair(0.83f, 0.44f)),
            Triple(ResourceNodeType.SCRAPYARD, "South Salvage Yard", Pair(0.68f, 0.80f)),
            Triple(ResourceNodeType.FUEL_DEPOT, "West Refinery Tanks", Pair(0.17f, 0.64f)),
            Triple(ResourceNodeType.SUBSTATION, "NW Relay Station", Pair(0.20f, 0.21f))
        )

        return templates.mapIndexed { idx, (type, label, anchor) ->
            var nx = anchor.first
            var ny = anchor.second
            if (roads.isNotEmpty()) {
                // Nudge away from nearby road asphalt if needed
                repeat(4) {
                    val proj = projectPointToNearestRoad(nx, ny, roads)
                    if (proj.distance < 0.048f) {
                        val dx = nx - proj.x
                        val dy = ny - proj.y
                        val len = hypot(dx, dy).coerceAtLeast(0.001f)
                        nx = (nx + (dx / len) * 0.045f).coerceIn(0.10f, 0.90f)
                        ny = (ny + (dy / len) * 0.045f).coerceIn(0.10f, 0.90f)
                    }
                }
            }
            MapResourceNode(
                id = "${sectorId}_node_$idx",
                type = type,
                label = label,
                normX = nx,
                normY = ny
            )
        }
    }

    /**
     * Updates resource node capture state (inside any Square HQ Zone) and Refinery adjacency bonus.
     */
    fun evaluateResourceNodes(
        nodes: List<MapResourceNode>,
        hqZones: List<SquareTerritoryZone>,
        buildings: List<DefenseBuilding>
    ): List<MapResourceNode> {
        val refineries = buildings.filter {
            it.blueprint == DeployableBlueprint.SCRAP_REFINERY && it.buildProgress >= 1f && it.hp > 0f
        }
        return nodes.map { node ->
            val captured = hqZones.any { it.containsSquare(node.normX, node.normY) }
            val boosted = captured &&
                (node.type == ResourceNodeType.SCRAPYARD || node.type == ResourceNodeType.FUEL_DEPOT) &&
                refineries.any { hypot(it.normX - node.normX, it.normY - node.normY) <= 0.13f }
            node.copy(captured = captured, boostedByRefinery = boosted)
        }
    }

    /**
     * Generates 6 Named City Districts surrounding the Central HQ, each guarded by a destroyable
     * Zombie Hive positioned within road-assault range so player squads can raid and liberate them.
     */
    fun generateDistrictsForSector(
        sectorId: String,
        roads: List<RealRoadCorridor>
    ): List<CityDistrict> {
        data class DistrictSpec(
            val name: String,
            val bonus: DistrictBonusType,
            val cx: Float,
            val cy: Float,
            val tier: Int,
            val hp: Float
        )

        val cityDistrictNames = when (sectorId) {
            "tehran_city" -> listOf("Chitgar West", "Tajrish & Vanak", "Tehranpars", "Azadi & Mehrabad", "Shahr-e-Rey", "Narmak & Resalat")
            "new_york_city" -> listOf("Harlem & Bronx", "Midtown East", "Queens Hub", "Lower Manhattan", "Brooklyn Yard", "Jersey Docks")
            "tokyo_city" -> listOf("Ikebukuro", "Asakusa", "Shibuya", "Shinagawa", "Odaiba Port", "Shinjuku West")
            "london_city" -> listOf("Camden", "Hackney", "Kensington", "Westminster", "Canary Wharf", "Greenwich")
            "istanbul_city" -> listOf("Levent", "Besiktas", "Fatih", "Bakirkoy", "Kadikoy", "Uskudar")
            "berlin_city" -> listOf("Spandau", "Prenzlauer Berg", "Charlottenburg", "Kreuzberg", "Tempelhof", "Lichtenberg")
            else -> listOf("Industrial Zone", "General Hospital", "Power Grid", "Fuel Refinery", "Transit Terminal", "Military Armory")
        }

        val specs = listOf(
            DistrictSpec(cityDistrictNames[0], DistrictBonusType.SCRAP_SURGE, 0.20f, 0.22f, 1, 480f),
            DistrictSpec(cityDistrictNames[1], DistrictBonusType.FIELD_MEDIC, 0.50f, 0.14f, 1, 520f),
            DistrictSpec(cityDistrictNames[2], DistrictBonusType.POWER_SURGE, 0.82f, 0.22f, 2, 680f),
            DistrictSpec(cityDistrictNames[3], DistrictBonusType.FUEL_SURGE, 0.18f, 0.78f, 2, 720f),
            DistrictSpec(cityDistrictNames[4], DistrictBonusType.RAPID_SUPPLY, 0.50f, 0.86f, 2, 760f),
            DistrictSpec(cityDistrictNames[5], DistrictBonusType.ARMORY_BUFF, 0.82f, 0.78f, 3, 980f)
        )

        return specs.mapIndexed { idx, spec ->
            // Place each Hive near its district center, pulled close enough to the nearest road for squad raids
            var hx = spec.cx
            var hy = spec.cy
            if (roads.isNotEmpty()) {
                val proj = projectPointToNearestRoad(hx, hy, roads)
                if (proj.distance > 0.065f) {
                    val t = ((proj.distance - 0.055f) / proj.distance).coerceIn(0f, 0.75f)
                    hx = (hx + (proj.x - hx) * t).coerceIn(0.09f, 0.91f)
                    hy = (hy + (proj.y - hy) * t).coerceIn(0.09f, 0.91f)
                }
            }
            CityDistrict(
                id = "${sectorId}_dist_$idx",
                name = spec.name,
                bonusType = spec.bonus,
                centerX = spec.cx,
                centerY = spec.cy,
                halfSpanX = 0.16f,
                halfSpanY = 0.14f,
                hive = ZombieHive(
                    id = "${sectorId}_hive_$idx",
                    normX = hx,
                    normY = hy,
                    hp = spec.hp,
                    maxHp = spec.hp,
                    tier = spec.tier,
                    spawnCooldownSec = 10f + idx * 2.5f
                ),
                liberated = false
            )
        }
    }

    /**
     * Generates 6 fortified mid-ring Zombie Outpost Bases scattered around the city so players
     * encounter raidable enemy strongholds right beyond their starting perimeter while exploring.
     */
    fun generateZombieBasesForSector(
        sectorId: String,
        roads: List<RealRoadCorridor>
    ): List<ZombieOutpostBase> {
        data class BaseSpec(val name: String, val x: Float, val y: Float, val tier: Int, val hp: Float)
        val specs = listOf(
            BaseSpec("Infested Precinct", 0.38f, 0.39f, 1, 320f),
            BaseSpec("Overrun Metro Hub", 0.62f, 0.40f, 1, 340f),
            BaseSpec("Infected Mall Ruins", 0.36f, 0.61f, 1, 360f),
            BaseSpec("Bio-Lab Outpost", 0.64f, 0.62f, 2, 420f),
            BaseSpec("North Overpass Nest", 0.50f, 0.31f, 2, 440f),
            BaseSpec("South Rail Stronghold", 0.50f, 0.69f, 2, 460f)
        )
        return specs.mapIndexed { idx, spec ->
            var bx = spec.x
            var by = spec.y
            if (roads.isNotEmpty()) {
                val proj = projectPointToNearestRoad(bx, by, roads)
                if (proj.distance > 0.032f) {
                    val t = ((proj.distance - 0.018f) / proj.distance).coerceIn(0f, 0.72f)
                    bx = (bx + (proj.x - bx) * t).coerceIn(0.12f, 0.88f)
                    by = (by + (proj.y - by) * t).coerceIn(0.12f, 0.88f)
                } else if (proj.distance < 0.008f) {
                    val dx = bx - proj.x
                    val dy = by - proj.y
                    val len = hypot(dx, dy).coerceAtLeast(0.001f)
                    bx = (bx + (dx / len) * 0.012f).coerceIn(0.12f, 0.88f)
                    by = (by + (dy / len) * 0.012f).coerceIn(0.12f, 0.88f)
                }
            }
            ZombieOutpostBase(
                id = "${sectorId}_zbase_$idx",
                name = spec.name,
                normX = bx,
                normY = by,
                hp = spec.hp,
                maxHp = spec.hp,
                tier = spec.tier,
                spawnCooldownSec = 18f + idx * 3.5f,
                destroyed = false
            )
        }
    }

    /**
     * Computes live base Power Grid production vs consumption.
     * Primary HQ provides +12 base power; Power Generators, Forward HQs, Substations,
     * and a liberated Power Grid District (+16) add more.
     */
    fun computePowerGrid(
        buildings: List<DefenseBuilding>,
        nodes: List<MapResourceNode>,
        districts: List<CityDistrict> = emptyList()
    ): PowerGridStatus {
        var produced = 12 // Primary HQ reactor
        var consumed = 0

        for (b in buildings) {
            if (b.hp <= 0f) continue
            val delta = b.effectivePowerDelta()
            if (delta > 0) {
                if (b.buildProgress >= 1f) produced += delta
            } else if (delta < 0) {
                consumed += abs(delta)
            }
        }
        for (n in nodes) {
            if (n.captured && n.type == ResourceNodeType.SUBSTATION) {
                produced += n.type.powerBonus
            }
        }
        if (districts.any { it.liberated && it.bonusType == DistrictBonusType.POWER_SURGE }) {
            produced += 16
        }
        return PowerGridStatus(produced = produced, consumed = consumed)
    }

    /**
     * Computes (usedSupply, supplyCap) for player military units.
     */
    fun computeUnitSupply(
        buildings: List<DefenseBuilding>,
        units: List<MilitaryUnit>,
        districts: List<CityDistrict> = emptyList()
    ): Pair<Int, Int> {
        var cap = 6 + buildings
            .filter { it.hp > 0f && it.buildProgress >= 1f }
            .sumOf { it.blueprint.supplyBonus }
        if (districts.any { it.liberated && it.bonusType == DistrictBonusType.RAPID_SUPPLY }) {
            cap += 6
        }
        val used = units.filter { it.hp > 0f }.sumOf { it.unitType.supplyCost }
        return Pair(used, cap)
    }

    /**
     * Returns all active Player-Controlled SQUARE HQ territory zones.
     */
    fun getPlayerSquareHqZones(
        buildings: List<DefenseBuilding>,
        primaryHqAlive: Boolean = true
    ): List<SquareTerritoryZone> {
        val zones = mutableListOf<SquareTerritoryZone>()
        if (primaryHqAlive) {
            zones.add(
                SquareTerritoryZone(
                    id = "primary_hq",
                    label = "PRIMARY HQ COMMAND",
                    centerX = 0.5f,
                    centerY = 0.5f,
                    halfSpan = 0.25f,
                    isHqZone = true
                )
            )
        }

        var idx = 2
        for (b in buildings) {
            if (b.hp <= 0f || b.buildProgress < 1f) continue
            if (b.blueprint == DeployableBlueprint.FORWARD_HQ_BASE) {
                val baseSpan = b.blueprint.squareZoneHalfSpan ?: 0.28f
                zones.add(
                    SquareTerritoryZone(
                        id = "forward_hq_${b.id}",
                        label = "FORWARD HQ 0${idx++}",
                        centerX = b.normX,
                        centerY = b.normY,
                        halfSpan = baseSpan + (b.level - 1) * 0.025f,
                        isHqZone = true
                    )
                )
            }
        }
        return zones
    }

    fun calculateMapControlPercentage(
        buildings: List<DefenseBuilding>,
        primaryHqAlive: Boolean = true
    ): MapControlSummary {
        val squares = getPlayerSquareHqZones(buildings, primaryHqAlive)
        if (squares.isEmpty()) {
            return MapControlSummary(0, 100, 0, emptyList())
        }

        val gridN = 20
        var controlledCells = 0
        val totalCells = gridN * gridN

        for (gx in 0 until gridN) {
            val px = 0.04f + (gx.toFloat() / (gridN - 1)) * 0.92f
            for (gy in 0 until gridN) {
                val py = 0.06f + (gy.toFloat() / (gridN - 1)) * 0.88f
                if (squares.any { it.containsSquare(px, py) }) {
                    controlledCells++
                }
            }
        }

        val rawRatio = controlledCells.toFloat() / totalCells.toFloat()
        val playerPercent = min(100, ((rawRatio / 0.88f) * 100f).roundToInt())
        return MapControlSummary(
            playerPercent = playerPercent,
            zombiePercent = max(0, 100 - playerPercent),
            hqCount = squares.size,
            squareHqZones = squares
        )
    }

    /**
     * Validates building placement:
     * - ROAD_BARRICADE requires road placement and snaps onto the road asphalt.
     * - All other static buildings require off-road placement inside Square HQ zones or near friendly units.
     */
    fun validateOffRoadBuildingPlacement(
        normX: Float,
        normY: Float,
        blueprint: DeployableBlueprint,
        sector: CitySector,
        buildings: List<DefenseBuilding>,
        units: List<MilitaryUnit>,
        maxBuildingSlots: Int
    ): PlacementCheckResult {
        val nonBarricadeCount = buildings.count { !it.blueprint.requiresRoadPlacement }
        if (blueprint != DeployableBlueprint.FORWARD_HQ_BASE &&
            blueprint != DeployableBlueprint.ORBITAL_AIRSTRIKE &&
            !blueprint.requiresRoadPlacement &&
            nonBarricadeCount >= maxBuildingSlots
        ) {
            return PlacementCheckResult(
                valid = false,
                reason = "BASE SLOTS FULL ($nonBarricadeCount/$maxBuildingSlots) · BUILD FORWARD HQ"
            )
        }

        if (normX !in 0.04f..0.96f || normY !in 0.06f..0.92f) {
            return PlacementCheckResult(false, "OUTSIDE CITY SATELLITE PERIMETER")
        }

        val hqSquares = getPlayerSquareHqZones(buildings, true)
        val expansionReach = when (blueprint) {
            DeployableBlueprint.FORWARD_HQ_BASE -> 0.16f
            DeployableBlueprint.HEAVY_FORTRESS -> 0.10f
            DeployableBlueprint.ROAD_BARRICADE,
            DeployableBlueprint.ROAD_MINEFIELD,
            DeployableBlueprint.ROAD_CHECKPOINT -> 0.14f
            else -> 0f
        }
        val insideSquareHq = hqSquares.any {
            max(abs(normX - it.centerX), abs(normY - it.centerY)) <= (it.halfSpan + expansionReach)
        }
        val unitVanguardSpan = if (
            blueprint == DeployableBlueprint.FORWARD_HQ_BASE ||
            blueprint == DeployableBlueprint.HEAVY_FORTRESS ||
            blueprint.requiresRoadPlacement
        ) 0.18f else 0.12f
        val nearRoadUnit = units.any {
            max(abs(normX - it.normX), abs(normY - it.normY)) <= unitVanguardSpan
        }

        if (!insideSquareHq && !nearRoadUnit) {
            return PlacementCheckResult(
                valid = false,
                reason = "ZOMBIE ZONE: MOVE UNITS ALONG ROADS OR BUILD FORWARD HQ"
            )
        }

        val nearestRoad = projectPointToNearestRoad(normX, normY, sector.roads)
        val targetX: Float
        val targetY: Float

        if (blueprint.requiresRoadPlacement) {
            if (sector.roads.isEmpty() || nearestRoad.distance > 0.020f) {
                return PlacementCheckResult(
                    valid = false,
                    reason = "ROAD BLOCKAGES MUST BE PLACED DIRECTLY ON A ROAD"
                )
            }
            targetX = nearestRoad.x
            targetY = nearestRoad.y
        } else {
            if (nearestRoad.distance < 0.0024f) {
                return PlacementCheckResult(
                    valid = false,
                    reason = "ROAD FORBIDDEN: ONLY BLOCKAGES ALLOWED ON ROADS"
                )
            }
            targetX = normX
            targetY = normY
        }

        if (hypot(targetX - 0.5f, targetY - 0.5f) < 0.0055f) {
            return PlacementCheckResult(false, "BLOCKED: PRIMARY HQ BUNKER")
        }

        for (existing in buildings) {
            val minSpacing = when {
                blueprint == DeployableBlueprint.FORWARD_HQ_BASE &&
                    existing.blueprint == DeployableBlueprint.FORWARD_HQ_BASE -> 0.045f
                blueprint.requiresRoadPlacement && existing.blueprint.requiresRoadPlacement -> 0.0045f
                else -> 0.0045f
            }
            if (hypot(targetX - existing.normX, targetY - existing.normY) < minSpacing) {
                return PlacementCheckResult(false, "BLOCKED: TOO CLOSE TO BUILDING")
            }
        }

        return PlacementCheckResult(
            valid = true,
            reason = if (blueprint.requiresRoadPlacement) "ROAD CHOKEPOINT LOCKED" else "OFF-ROAD BUILDING SITE CLEAR",
            snappedX = targetX,
            snappedY = targetY,
            snappedAngleRad = if (blueprint.requiresRoadPlacement) nearestRoad.roadAngleRad else 0f
        )
    }
}
