package com.sectorzero.citydefense.domain.usecase

import com.sectorzero.citydefense.domain.model.CitySector
import com.sectorzero.citydefense.domain.model.ZombieArchetype
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.sin

data class WaveScalingProfile(
    val waveNumber: Int,
    val hostileCount: Int,
    val hpMultiplier: Float,
    val speedMultiplier: Float,
    val damageMultiplier: Float,
    val spawnIntervalSec: Float,
    val waveClearScrapBonus: Int,
    val waveClearGemsBonus: Int,
    val isBossWave: Boolean = false
)

data class RoadSpawnOrigin(
    val x: Float,
    val y: Float,
    val roadIndex: Int
)

class WaveScalingEngine {
    companion object {
        // Punchier pacing so action starts quickly and keeps momentum high
        const val INITIAL_PREP_BREATHING_SEC = 7f
        const val INTER_WAVE_BREATHING_SEC = 10f
    }

    fun getWaveScaling(waveNumber: Int): WaveScalingProfile {
        val w = max(1, waveNumber)
        val hpMult = (1.20.pow((w - 1).toDouble()) + (w - 1) * 0.18).toFloat()
        val speedMult = min(2.3f, 0.96f + (w - 1) * 0.05f)
        val dmgMult = 1f + (w - 1) * 0.14f
        val hostileCount = (3 + w * 2 + floor(w.toDouble().pow(1.38))).roundToInt()
        val spawnInterval = max(0.20f, (1.55 * 0.88.pow((w - 1).toDouble())).toFloat())
        val bossWave = w % 3 == 0

        return WaveScalingProfile(
            waveNumber = w,
            hostileCount = hostileCount,
            hpMultiplier = hpMult,
            speedMultiplier = speedMult,
            damageMultiplier = dmgMult,
            spawnIntervalSec = spawnInterval,
            waveClearScrapBonus = 50 + w * 18 + if (bossWave) 80 else 0,
            waveClearGemsBonus = 12 + w * 3 + if (bossWave) 15 else 0,
            isBossWave = bossWave
        )
    }

    fun buildWaveComposition(waveNumber: Int): List<ZombieArchetype> {
        val profile = getWaveScaling(waveNumber)
        val w = profile.waveNumber
        val list = MutableList(profile.hostileCount) { idx ->
            when {
                w >= 4 && idx % 9 == 8 -> ZombieArchetype.JUGGERNAUT
                w >= 3 && idx % 5 == 4 -> ZombieArchetype.SPITTER
                w >= 2 && idx % 3 == 2 -> ZombieArchetype.RUNNER
                else -> ZombieArchetype.WALKER
            }
        }
        // Every 3rd wave culminates with a Siege Titan Boss!
        if (profile.isBossWave) {
            list[list.lastIndex] = ZombieArchetype.SIEGE_TITAN
        }
        return list
    }

    /**
     * Spawns zombies strictly on outer perimeter road endpoints of the real city street network.
     */
    fun createOuterRoadZombieSpawn(spawnIndex: Int, sector: CitySector): RoadSpawnOrigin {
        if (sector.roads.isNotEmpty()) {
            // Prefer outer road endpoints (farthest from central HQ (0.5, 0.5))
            val outerCandidates = sector.roads.mapIndexedNotNull { rIdx, road ->
                if (road.waypoints.size < 2) return@mapIndexedNotNull null
                val first = road.waypoints.first()
                val last = road.waypoints.last()
                val dFirst = hypot(first.x - 0.5f, first.y - 0.5f)
                val dLast = hypot(last.x - 0.5f, last.y - 0.5f)
                val chosen = if (dFirst >= dLast) first else last
                val dist = max(dFirst, dLast)
                if (dist >= 0.28f) Triple(chosen.x, chosen.y, rIdx) else null
            }
            if (outerCandidates.isNotEmpty()) {
                val pick = outerCandidates[spawnIndex % outerCandidates.size]
                return RoadSpawnOrigin(x = pick.first, y = pick.second, roadIndex = pick.third)
            }
            val roadIndex = spawnIndex % sector.roads.size
            val road = sector.roads[roadIndex]
            if (road.waypoints.size >= 2) {
                val p0 = road.waypoints[0]
                return RoadSpawnOrigin(x = p0.x, y = p0.y, roadIndex = roadIndex)
            }
        }
        val angle = (spawnIndex % 8) * (Math.PI / 4.0)
        return RoadSpawnOrigin(
            x = (0.5 + cos(angle) * 0.44).toFloat(),
            y = (0.5 + sin(angle) * 0.42).toFloat(),
            roadIndex = 0
        )
    }
}
