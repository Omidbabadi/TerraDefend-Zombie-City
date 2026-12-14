package com.sectorzero.citydefense.data.local

import com.sectorzero.citydefense.domain.model.ActiveCampaignSnapshot
import com.sectorzero.citydefense.domain.model.SavedBuildingState
import com.sectorzero.citydefense.domain.model.SavedDistrictState
import com.sectorzero.citydefense.domain.model.SavedUnitState

/**
 * Pure Kotlin zero-dependency serializer for ActiveCampaignSnapshot.
 * Works identically on JVM unit tests and Android runtime (no org.json Android stub issues in unit tests).
 */
object CampaignSerializer {

    private const val FIELD_SEP = "\u001F"
    private const val ITEM_SEP = "\u001E"
    private const val SECTION_SEP = "\u001D"

    private fun clean(s: String): String {
        return s.replace(FIELD_SEP, " ").replace(ITEM_SEP, " ").replace(SECTION_SEP, " ")
    }

    fun encode(snapshot: ActiveCampaignSnapshot): String {
        val header = listOf(
            "V1",
            clean(snapshot.sectorId),
            clean(snapshot.sectorName),
            snapshot.savedAtMs.toString(),
            snapshot.scrap.toString(),
            snapshot.fuel.toString(),
            snapshot.primaryHqHp.toString(),
            snapshot.primaryHqMaxHp.toString(),
            snapshot.waveNumber.toString(),
            snapshot.dayNumber.toString(),
            clean(snapshot.dayNightPhaseName),
            snapshot.dayNightElapsedSec.toString(),
            snapshot.zombiesEliminated.toString(),
            snapshot.runScore.toString(),
            snapshot.gemsEarnedThisRun.toString(),
            clean(snapshot.mapTileStyleName),
            clean(snapshot.squadStanceName)
        ).joinToString(FIELD_SEP)

        val bSection = snapshot.buildings.joinToString(ITEM_SEP) { b ->
            listOf(
                b.id, b.blueprintName, b.normX, b.normY, b.level, b.hp, b.maxHp, b.buildProgress
            ).joinToString(FIELD_SEP)
        }

        val uSection = snapshot.units.joinToString(ITEM_SEP) { u ->
            listOf(
                u.id, u.unitTypeName, u.normX, u.normY, u.rallyX, u.rallyY, u.hp, u.maxHp, u.controlGroup, u.kills
            ).joinToString(FIELD_SEP)
        }

        val dSection = snapshot.districts.joinToString(ITEM_SEP) { d ->
            listOf(
                clean(d.id), d.liberated, d.hiveHp, d.hiveDestroyed
            ).joinToString(FIELD_SEP)
        }

        val basesSection = snapshot.destroyedBaseIds.joinToString(ITEM_SEP) { clean(it) }
        val techSection = snapshot.completedTechIds.joinToString(ITEM_SEP) { clean(it) }
        val diffSection = clean(snapshot.difficultyName)
        val objSection = snapshot.claimedObjectiveIds.joinToString(ITEM_SEP) { clean(it) }
        return listOf(
            header,
            bSection,
            uSection,
            dSection,
            clean(snapshot.fogExploredMask),
            basesSection,
            techSection,
            diffSection,
            objSection
        ).joinToString(SECTION_SEP)
    }

    fun decode(raw: String): ActiveCampaignSnapshot? {
        if (raw.isBlank()) return null
        return runCatching {
            val sections = raw.split(SECTION_SEP)
            if (sections.size < 4) return null
            val h = sections[0].split(FIELD_SEP)
            if (h.size < 17 || h[0] != "V1") return null

            val buildings = if (sections[1].isBlank()) {
                emptyList()
            } else {
                sections[1].split(ITEM_SEP).mapNotNull { row ->
                    val f = row.split(FIELD_SEP)
                    if (f.size < 8) null else SavedBuildingState(
                        id = f[0].toLong(),
                        blueprintName = f[1],
                        normX = f[2].toFloat(),
                        normY = f[3].toFloat(),
                        level = f[4].toInt(),
                        hp = f[5].toFloat(),
                        maxHp = f[6].toFloat(),
                        buildProgress = f[7].toFloat()
                    )
                }
            }

            val units = if (sections[2].isBlank()) {
                emptyList()
            } else {
                sections[2].split(ITEM_SEP).mapNotNull { row ->
                    val f = row.split(FIELD_SEP)
                    if (f.size < 8) null else SavedUnitState(
                        id = f[0].toLong(),
                        unitTypeName = f[1],
                        normX = f[2].toFloat(),
                        normY = f[3].toFloat(),
                        rallyX = f[4].toFloat(),
                        rallyY = f[5].toFloat(),
                        hp = f[6].toFloat(),
                        maxHp = f[7].toFloat(),
                        controlGroup = f.getOrNull(8)?.toIntOrNull() ?: 0,
                        kills = f.getOrNull(9)?.toIntOrNull() ?: 0
                    )
                }
            }

            val districts = if (sections[3].isBlank()) {
                emptyList()
            } else {
                sections[3].split(ITEM_SEP).mapNotNull { row ->
                    val f = row.split(FIELD_SEP)
                    if (f.size < 4) null else SavedDistrictState(
                        id = f[0],
                        liberated = f[1].toBoolean(),
                        hiveHp = f[2].toFloat(),
                        hiveDestroyed = f[3].toBoolean()
                    )
                }
            }

            ActiveCampaignSnapshot(
                sectorId = h[1],
                sectorName = h[2],
                savedAtMs = h[3].toLong(),
                scrap = h[4].toInt(),
                fuel = h[5].toInt(),
                primaryHqHp = h[6].toFloat(),
                primaryHqMaxHp = h[7].toFloat(),
                waveNumber = h[8].toInt(),
                dayNumber = h[9].toInt(),
                dayNightPhaseName = h[10],
                dayNightElapsedSec = h[11].toFloat(),
                zombiesEliminated = h[12].toInt(),
                runScore = h[13].toInt(),
                gemsEarnedThisRun = h[14].toInt(),
                mapTileStyleName = h[15],
                squadStanceName = h[16],
                buildings = buildings,
                units = units,
                districts = districts,
                fogExploredMask = sections.getOrNull(4).orEmpty(),
                destroyedBaseIds = sections.getOrNull(5)
                    ?.takeIf { it.isNotBlank() }
                    ?.split(ITEM_SEP)
                    ?: emptyList(),
                completedTechIds = sections.getOrNull(6)
                    ?.takeIf { it.isNotBlank() }
                    ?.split(ITEM_SEP)
                    ?: emptyList(),
                difficultyName = sections.getOrNull(7)
                    ?.takeIf { it.isNotBlank() }
                    ?: "STANDARD",
                claimedObjectiveIds = sections.getOrNull(8)
                    ?.takeIf { it.isNotBlank() }
                    ?.split(ITEM_SEP)
                    ?: emptyList()
            )
        }.getOrNull()
    }
}
