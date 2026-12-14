package com.sectorzero.citydefense.domain.model

data class SavedBuildingState(
    val id: Long,
    val blueprintName: String,
    val normX: Float,
    val normY: Float,
    val level: Int,
    val hp: Float,
    val maxHp: Float,
    val buildProgress: Float
)

data class SavedUnitState(
    val id: Long,
    val unitTypeName: String,
    val normX: Float,
    val normY: Float,
    val rallyX: Float,
    val rallyY: Float,
    val hp: Float,
    val maxHp: Float,
    val controlGroup: Int = 0,
    val kills: Int = 0
)

data class SavedDistrictState(
    val id: String,
    val liberated: Boolean,
    val hiveHp: Float,
    val hiveDestroyed: Boolean
)

data class ActiveCampaignSnapshot(
    val sectorId: String,
    val sectorName: String,
    val savedAtMs: Long,
    val scrap: Int,
    val fuel: Int,
    val primaryHqHp: Float,
    val primaryHqMaxHp: Float,
    val waveNumber: Int,
    val dayNumber: Int,
    val dayNightPhaseName: String,
    val dayNightElapsedSec: Float,
    val zombiesEliminated: Int,
    val runScore: Int,
    val gemsEarnedThisRun: Int,
    val mapTileStyleName: String,
    val squadStanceName: String,
    val buildings: List<SavedBuildingState>,
    val units: List<SavedUnitState>,
    val districts: List<SavedDistrictState>,
    val fogExploredMask: String = "",
    val destroyedBaseIds: List<String> = emptyList(),
    val completedTechIds: List<String> = emptyList(),
    val difficultyName: String = CampaignDifficulty.STANDARD.name,
    val claimedObjectiveIds: List<String> = emptyList()
) {
    val liberatedCount: Int get() = districts.count { it.liberated }
    val totalDistricts: Int get() = districts.size
}
