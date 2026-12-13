package com.sectorzero.citydefense

import com.sectorzero.citydefense.domain.model.CitySector
import com.sectorzero.citydefense.domain.model.GeoPoint
import com.sectorzero.citydefense.domain.model.RealRoadCorridor
import com.sectorzero.citydefense.domain.model.ZombieArchetype
import com.sectorzero.citydefense.domain.usecase.WaveScalingEngine
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class WaveScalingEngineTest {

    private val engine = WaveScalingEngine()

    @Test
    fun wavesScaleMonotonicallyAndUnlockArchetypes() {
        val w1 = engine.getWaveScaling(1)
        val w4 = engine.getWaveScaling(4)
        val w10 = engine.getWaveScaling(10)

        assertEquals(6, w1.hostileCount)
        assertTrue(w4.hostileCount > w1.hostileCount)
        assertTrue(w10.hpMultiplier > w4.hpMultiplier)
        assertTrue(w10.spawnIntervalSec < w1.spawnIntervalSec)

        val comp1 = engine.buildWaveComposition(1)
        val comp2 = engine.buildWaveComposition(2)
        val comp3 = engine.buildWaveComposition(3)
        val comp4 = engine.buildWaveComposition(4)

        assertTrue(comp1.all { it == ZombieArchetype.WALKER })
        assertTrue(comp2.any { it == ZombieArchetype.RUNNER })
        assertTrue(comp3.any { it == ZombieArchetype.SPITTER })
        assertTrue(comp4.any { it == ZombieArchetype.JUGGERNAUT })
    }

    @Test
    fun spawnsCycleAcrossSectorRoads() {
        val sector = CitySector(
            id = "s",
            name = "S",
            city = "C",
            centerLat = 0.0,
            centerLng = 0.0,
            threatRating = "T",
            roads = listOf(
                RealRoadCorridor("r0", "R0", waypoints = listOf(GeoPoint(0.1f, 0.1f), GeoPoint(0.5f, 0.5f))),
                RealRoadCorridor("r1", "R1", waypoints = listOf(GeoPoint(0.9f, 0.9f), GeoPoint(0.5f, 0.5f)))
            )
        )
        val s0 = engine.createOuterRoadZombieSpawn(0, sector)
        val s1 = engine.createOuterRoadZombieSpawn(1, sector)
        assertEquals(0, s0.roadIndex)
        assertEquals(1, s1.roadIndex)
        assertEquals(0.1f, s0.x, 0.001f)
        assertEquals(0.9f, s1.x, 0.001f)
    }
}
