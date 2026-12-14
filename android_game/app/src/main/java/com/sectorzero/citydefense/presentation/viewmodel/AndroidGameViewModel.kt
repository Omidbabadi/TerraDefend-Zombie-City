package com.sectorzero.citydefense.presentation.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.sectorzero.citydefense.data.audio.SfxCue
import com.sectorzero.citydefense.data.map.NativeMapTileEngine
import com.sectorzero.citydefense.di.AppContainer
import com.sectorzero.citydefense.domain.model.ActiveCampaignSnapshot
import com.sectorzero.citydefense.domain.model.ActiveTechResearch
import com.sectorzero.citydefense.domain.model.AndroidTouchActionMode
import com.sectorzero.citydefense.domain.model.CampaignDifficulty
import com.sectorzero.citydefense.domain.model.CampaignObjectiveId
import com.sectorzero.citydefense.domain.model.CampaignObjectiveProgress
import com.sectorzero.citydefense.domain.model.CampaignStarEvaluator
import com.sectorzero.citydefense.domain.model.CityDistrict
import com.sectorzero.citydefense.domain.model.CityScreenBounds
import com.sectorzero.citydefense.domain.model.CitySearchResult
import com.sectorzero.citydefense.domain.model.CitySector
import com.sectorzero.citydefense.domain.model.CommanderWallet
import com.sectorzero.citydefense.domain.model.DayNightPhase
import com.sectorzero.citydefense.domain.model.DayNightState
import com.sectorzero.citydefense.domain.model.DefenseBuilding
import com.sectorzero.citydefense.domain.model.DeployableBlueprint
import com.sectorzero.citydefense.domain.model.DistrictBonusType
import com.sectorzero.citydefense.domain.model.DockTabCategory
import com.sectorzero.citydefense.domain.model.FloatingPopup
import com.sectorzero.citydefense.domain.model.GameScreenPhase
import com.sectorzero.citydefense.domain.model.MapEventEntity
import com.sectorzero.citydefense.domain.model.MapEventType
import com.sectorzero.citydefense.domain.model.MapResourceNode
import com.sectorzero.citydefense.domain.model.MapTileStyle
import com.sectorzero.citydefense.domain.model.MilitaryUnit
import com.sectorzero.citydefense.domain.model.PowerGridStatus
import com.sectorzero.citydefense.domain.model.ProductionQueueItem
import com.sectorzero.citydefense.domain.model.ProjectileStyle
import com.sectorzero.citydefense.domain.model.RadarSweepPulse
import com.sectorzero.citydefense.domain.model.ResourceNodeType
import com.sectorzero.citydefense.domain.model.SavedBuildingState
import com.sectorzero.citydefense.domain.model.SavedDistrictState
import com.sectorzero.citydefense.domain.model.SavedUnitState
import com.sectorzero.citydefense.domain.model.SquadStance
import com.sectorzero.citydefense.domain.model.SquareTerritoryZone
import com.sectorzero.citydefense.domain.model.StoreSupplyPack
import com.sectorzero.citydefense.domain.model.TechResearchId
import com.sectorzero.citydefense.domain.model.TrainableUnitType
import com.sectorzero.citydefense.domain.model.UnderAttackAlert
import com.sectorzero.citydefense.domain.model.UnitOrderType
import com.sectorzero.citydefense.domain.model.VisualExplosion
import com.sectorzero.citydefense.domain.model.VisualProjectile
import com.sectorzero.citydefense.domain.model.WorldCamera
import com.sectorzero.citydefense.domain.model.ZombieArchetype
import com.sectorzero.citydefense.domain.model.ZombieHostile
import com.sectorzero.citydefense.domain.model.ZombieOutpostBase
import com.sectorzero.citydefense.domain.model.defaultStoreSupplyPacks
import com.sectorzero.citydefense.domain.usecase.FogOfWarEngine
import com.sectorzero.citydefense.domain.usecase.StreetGraph
import com.sectorzero.citydefense.domain.usecase.StreetGraphPathfinder
import com.sectorzero.citydefense.domain.usecase.VisionSource
import com.sectorzero.citydefense.domain.usecase.WaveScalingEngine
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.random.Random

data class DragPlacementPreview(
    val blueprint: DeployableBlueprint,
    val normX: Float,
    val normY: Float,
    val roadAngleRad: Float = 0f,
    val valid: Boolean = false,
    val reason: String = ""
)

data class AndroidGameUiState(
    val phase: GameScreenPhase = GameScreenPhase.TITLE,
    val cachedSectors: List<CitySector> = emptyList(),
    val activeSector: CitySector? = null,
    val camera: WorldCamera? = null,
    val mapTileStyle: MapTileStyle = MapTileStyle.SATELLITE_ESRI,
    val isSoundMuted: Boolean = false,
    val showMinimap: Boolean = true,
    val gameSpeed: Int = 1,
    val screenShake: Float = 0f,
    val touchActionMode: AndroidTouchActionMode = AndroidTouchActionMode.BUILD_OR_INSPECT,
    val activeUnitOrderMode: UnitOrderType = UnitOrderType.ATTACK_MOVE,
    val squadStance: SquadStance = SquadStance.ATTACK_MOVE,
    val fogGrid: ByteArray = FogOfWarEngine.createEmptyGrid(),
    val fogRevision: Int = 0,
    val exploredPercent: Int = 0,
    val dayNight: DayNightState = DayNightState(),
    val activeDockTab: DockTabCategory = DockTabCategory.DEFENSIVE,
    val selectedBlueprint: DeployableBlueprint = DeployableBlueprint.ROTARY_TURRET,
    val selectedBuildingId: Long? = null,
    val scrap: Int = 460,
    val scrapPerSec: Float = 0f,
    val fuel: Int = 75,
    val fuelPerSec: Float = 1.5f,
    val powerGrid: PowerGridStatus = PowerGridStatus(),
    val unitSupplyUsed: Int = 0,
    val unitSupplyCap: Int = 6,
    val hasTechLab: Boolean = false,
    val productionQueue: List<ProductionQueueItem> = emptyList(),
    val completedTechs: Set<TechResearchId> = emptySet(),
    val activeResearch: ActiveTechResearch? = null,
    val radarSweeps: List<RadarSweepPulse> = emptyList(),
    val radarScanCooldownSec: Float = 0f,
    val empPulseCooldownSec: Float = 0f,
    val awaitingRadarScanTarget: Boolean = false,
    val awaitingEmpTarget: Boolean = false,
    val awaitingRallyBuildingId: Long? = null,
    val underAttackAlert: UnderAttackAlert? = null,
    val showTechTreeSheet: Boolean = false,
    val showOpsSheet: Boolean = false,
    val difficulty: CampaignDifficulty = CampaignDifficulty.STANDARD,
    val objectives: List<CampaignObjectiveProgress> = emptyList(),
    val claimedObjectiveIds: Set<CampaignObjectiveId> = emptySet(),
    val earnedStarsThisRun: Int = 0,
    val wallet: CommanderWallet = CommanderWallet(),
    val savedCampaign: ActiveCampaignSnapshot? = null,
    val firstTimeConquestBonusAwarded: Boolean = false,
    val supplyPacks: List<StoreSupplyPack> = defaultStoreSupplyPacks(),
    val primaryHqHp: Float = 1000f,
    val primaryHqMaxHp: Float = 1000f,
    val primaryHqCannonAngleRad: Float = 0f,
    val waveNumber: Int = 1,
    val breathingSecondsRemaining: Int = 7,
    val playerControlPercent: Int = 14,
    val zombieControlPercent: Int = 86,
    val hqCount: Int = 1,
    val maxBuildingSlots: Int = 8,
    val zombiesEliminated: Int = 0,
    val runScore: Int = 0,
    val gemsEarnedThisRun: Int = 0,
    val squareHqZones: List<SquareTerritoryZone> = emptyList(),
    val resourceNodes: List<MapResourceNode> = emptyList(),
    val districts: List<CityDistrict> = emptyList(),
    val zombieBases: List<ZombieOutpostBase> = emptyList(),
    val mapEvents: List<MapEventEntity> = emptyList(),
    val floatingPopups: List<FloatingPopup> = emptyList(),
    val buildings: List<DefenseBuilding> = emptyList(),
    val units: List<MilitaryUnit> = emptyList(),
    val zombies: List<ZombieHostile> = emptyList(),
    val projectiles: List<VisualProjectile> = emptyList(),
    val explosions: List<VisualExplosion> = emptyList(),
    val rallyPointNormX: Float = 0.5f,
    val rallyPointNormY: Float = 0.36f,
    val bannerAlert: String? = null,
    val victoryAchieved: Boolean = false,
    val showCityPickerSheet: Boolean = false,
    val showArmoryStoreSheet: Boolean = false,
    val citySearchQuery: String = "",
    val citySearchResults: List<CitySearchResult> = emptyList(),
    val isSearchingCities: Boolean = false,
    val isTracingCityRoads: Boolean = false
) {
    val selectedBuilding: DefenseBuilding?
        get() = buildings.firstOrNull { it.id == selectedBuildingId }

    val selectedUnitCount: Int
        get() = units.count { it.selected && it.hp > 0f }

    val primarySelectedUnit: MilitaryUnit?
        get() = units.firstOrNull { it.selected && it.hp > 0f }

    fun controlGroupCount(groupNum: Int): Int = units.count { it.controlGroup == groupNum && it.hp > 0f }

    fun queuedCountFor(type: TrainableUnitType): Int = productionQueue.count { it.unitType == type }

    fun activeProgressFor(type: TrainableUnitType): Float? = productionQueue.firstOrNull { it.unitType == type }?.progress

    val queuedSupplyTotal: Int
        get() = productionQueue.sumOf { it.unitType.supplyCost }

    val liberatedDistrictCount: Int
        get() = districts.count { it.liberated }

    val totalDistrictCount: Int
        get() = districts.size

    val destroyedBasesCount: Int
        get() = zombieBases.count { it.destroyed }

    val totalBasesCount: Int
        get() = zombieBases.size

    val activeObjective: CampaignObjectiveProgress?
        get() = objectives.firstOrNull { !it.claimed }
}

class AndroidGameViewModel(
    private val container: AppContainer
) : ViewModel() {

    private val _uiState = MutableStateFlow(AndroidGameUiState())
    val uiState: StateFlow<AndroidGameUiState> = _uiState.asStateFlow()
    val mapTileEngine: NativeMapTileEngine get() = container.mapTileEngine

    private var nextEntityId = 1L
    private var activeStreetGraph: StreetGraph = StreetGraph(emptyList(), emptyList())
    private var activeStreetGraphSectorId: String? = null
    private var waveSpawnQueue = ArrayDeque<ZombieArchetype>()
    private var spawnedInWave = 0
    private var spawnTimerSec = WaveScalingEngine.INITIAL_PREP_BREATHING_SEC
    private var interWaveTimerSec = 0f
    private var hqCannonCooldownSec = 0f
    private var alertTimerSec = 0f
    private var resourcePulseTimerSec = 0f
    private var eventSpawnTimerSec = 14f
    private var fogRecomputeTimerSec = 0f
    private var fogAmbushCooldownSec = 8f
    private val scoutedDistrictIds = mutableSetOf<String>()
    private var lastTappedUnitId: Long? = null
    private var lastUnitTapMs: Long = 0L
    private var lastRecalledGroup: Int = 0
    private var lastGroupRecallMs: Long = 0L
    private var scrapFracCarry = 0f
    private var fuelFracCarry = 0f

    init {
        viewModelScope.launch {
            container.mapSectorRepository.observeCachedCitySectors().collectLatest { sectors ->
                _uiState.update { curr ->
                    val active = curr.activeSector ?: sectors.firstOrNull()
                    if (active != null) ensureStreetGraph(active)
                    val cam = curr.camera ?: active?.let { WorldCamera.forSector(it) }
                    val ctrl = container.roadPathfinder.calculateMapControlPercentage(curr.buildings, true)
                    val baseNodes = if (curr.resourceNodes.isNotEmpty()) {
                        curr.resourceNodes
                    } else {
                        active?.resourceNodes ?: emptyList()
                    }
                    val baseDistricts = if (curr.districts.isNotEmpty()) {
                        curr.districts
                    } else {
                        active?.districts ?: emptyList()
                    }
                    val baseZombiesOutposts = if (curr.zombieBases.isNotEmpty()) {
                        curr.zombieBases
                    } else {
                        active?.zombieBases ?: emptyList()
                    }
                    val evalNodes = container.roadPathfinder.evaluateResourceNodes(baseNodes, ctrl.squareHqZones, curr.buildings)
                    val power = container.roadPathfinder.computePowerGrid(curr.buildings, evalNodes, baseDistricts)
                    val (supUsed, supCap) = container.roadPathfinder.computeUnitSupply(curr.buildings, curr.units, baseDistricts)
                    val blendedPct = computeCityConquestPercent(ctrl.playerPercent, baseDistricts)
                    curr.copy(
                        cachedSectors = sectors,
                        activeSector = active,
                        camera = cam,
                        resourceNodes = evalNodes,
                        districts = baseDistricts,
                        zombieBases = baseZombiesOutposts,
                        powerGrid = power,
                        unitSupplyUsed = supUsed,
                        unitSupplyCap = supCap,
                        playerControlPercent = blendedPct,
                        zombieControlPercent = max(0, 100 - blendedPct),
                        hqCount = ctrl.hqCount,
                        squareHqZones = ctrl.squareHqZones
                    )
                }
            }
        }

        viewModelScope.launch {
            container.economyRepository.observeCommanderWallet().collectLatest { wallet ->
                container.soundEngine.isMuted = wallet.soundMuted
                _uiState.update { curr ->
                    curr.copy(
                        wallet = wallet,
                        isSoundMuted = wallet.soundMuted,
                        difficulty = if (curr.phase == GameScreenPhase.TITLE) wallet.preferredDifficulty else curr.difficulty
                    )
                }
            }
        }

        viewModelScope.launch {
            container.economyRepository.observeSavedCampaign().collectLatest { saved ->
                _uiState.update { it.copy(savedCampaign = saved) }
            }
        }

        // 60 FPS Android Game Simulation Loop (respects 1x / 2x Game Speed)
        viewModelScope.launch {
            val baseDt = 1f / 60f
            while (isActive) {
                delay(16L)
                val curr = _uiState.value
                if (curr.phase == GameScreenPhase.PLAYING) {
                    stepSimulationTick(baseDt * curr.gameSpeed.coerceIn(1, 2))
                }
            }
        }
    }

    private fun ensureStreetGraph(sector: CitySector): StreetGraph {
        if (activeStreetGraphSectorId != sector.id) {
            activeStreetGraph = StreetGraphPathfinder.buildGraph(sector.roads)
            activeStreetGraphSectorId = sector.id
        }
        return activeStreetGraph
    }

    private fun buildVisionSources(
        hqAlive: Boolean,
        buildings: List<DefenseBuilding>,
        units: List<MilitaryUnit>,
        radarSweeps: List<RadarSweepPulse> = emptyList(),
        completedTechs: Set<TechResearchId> = emptySet()
    ): List<VisionSource> {
        val visMult = if (TechResearchId.ORBITAL_SAT_LINK in completedTechs) 1.30f else 1.0f
        val list = ArrayList<VisionSource>(buildings.size + units.size + radarSweeps.size + 1)
        if (hqAlive) {
            list.add(VisionSource(0.5f, 0.5f, 0.145f * visMult))
        }
        for (b in buildings) {
            if (b.hp > 0f && b.buildProgress >= 0.35f) {
                list.add(VisionSource(b.normX, b.normY, b.visionRadiusNorm() * visMult))
            }
        }
        for (u in units) {
            if (u.hp > 0f) {
                list.add(VisionSource(u.normX, u.normY, u.unitType.visionRadiusNorm * visMult))
            }
        }
        for (rs in radarSweeps) {
            if (rs.secondsRemaining > 0f) {
                list.add(VisionSource(rs.normX, rs.normY, rs.radiusNorm))
            }
        }
        return list
    }

    private fun computeCityConquestPercent(hqControlPct: Int, districts: List<CityDistrict>): Int {
        if (districts.isEmpty()) return hqControlPct
        val liberated = districts.count { it.liberated }
        if (liberated == districts.size) return 100
        val districtPct = (liberated * 100f) / districts.size.toFloat()
        return min(99, (hqControlPct * 0.42f + districtPct * 0.58f).roundToInt())
    }

    private fun upgradeLevel(wallet: CommanderWallet, id: String): Int {
        return wallet.upgrades.find { it.id == id }?.level ?: 1
    }

    private fun damageMultiplier(
        wallet: CommanderWallet,
        districts: List<CityDistrict>,
        completedTechs: Set<TechResearchId> = _uiState.value.completedTechs
    ): Float {
        val base = 1f + (upgradeLevel(wallet, "turret_damage") - 1) * 0.15f
        val armoryBonus = if (districts.any { it.liberated && it.bonusType == DistrictBonusType.ARMORY_BUFF }) 1.20f else 1.0f
        val techBonus = if (TechResearchId.INCENDIARY_ROUNDS in completedTechs) 1.25f else 1.0f
        return base * armoryBonus * techBonus
    }

    private fun troopHpMultiplier(
        wallet: CommanderWallet,
        completedTechs: Set<TechResearchId> = _uiState.value.completedTechs
    ): Float {
        val base = 1f + (upgradeLevel(wallet, "troop_training") - 1) * 0.18f
        val armorBonus = if (TechResearchId.REACTIVE_ARMOR in completedTechs) 1.30f else 1.0f
        return base * armorBonus
    }

    private fun troopSpeedMultiplier(wallet: CommanderWallet, districts: List<CityDistrict>): Float {
        val base = 1f + (upgradeLevel(wallet, "troop_training") - 1) * 0.06f
        val transitBonus = if (districts.any { it.liberated && it.bonusType == DistrictBonusType.RAPID_SUPPLY }) 1.15f else 1.0f
        return base * transitBonus
    }

    private fun salvageMultiplier(wallet: CommanderWallet, districts: List<CityDistrict>): Float {
        val base = 1f + (upgradeLevel(wallet, "salvage_scanner") - 1) * 0.20f
        val indBonus = if (districts.any { it.liberated && it.bonusType == DistrictBonusType.SCRAP_SURGE }) 1.30f else 1.0f
        return base * indBonus
    }

    private fun computeMaxSlots(wallet: CommanderWallet, hqCount: Int): Int {
        val fortLvl = upgradeLevel(wallet, "base_fortification")
        return 8 + (fortLvl - 1) / 2 + max(0, hqCount - 1) * 3
    }

    fun toggleSoundMuted() {
        val curr = _uiState.value
        val next = !curr.isSoundMuted
        container.soundEngine.isMuted = next
        val updatedWallet = curr.wallet.copy(soundMuted = next)
        _uiState.update { it.copy(isSoundMuted = next, wallet = updatedWallet) }
        persistWalletSnapshot(updatedWallet)
    }

    fun selectDifficulty(difficulty: CampaignDifficulty) {
        val curr = _uiState.value
        val updatedWallet = curr.wallet.copy(preferredDifficultyName = difficulty.name)
        _uiState.update { it.copy(difficulty = difficulty, wallet = updatedWallet) }
        persistWalletSnapshot(updatedWallet)
        container.soundEngine.play(SfxCue.UNIT_ORDER, 0.35f)
    }

    fun setOpsSheetVisible(visible: Boolean) {
        _uiState.update { it.copy(showOpsSheet = visible) }
    }

    fun jumpToDistrict(districtId: String) {
        val d = _uiState.value.districts.firstOrNull { it.id == districtId } ?: return
        jumpCameraToWorldPoint(d.hive.normX, d.hive.normY)
        _uiState.update { it.copy(showOpsSheet = false) }
        container.soundEngine.play(SfxCue.UNIT_ORDER, 0.4f)
    }

    fun raidDistrict(districtId: String) {
        val state = _uiState.value
        val d = state.districts.firstOrNull { it.id == districtId } ?: return
        jumpCameraToWorldPoint(d.hive.normX, d.hive.normY)
        _uiState.update { it.copy(showOpsSheet = false) }
        if (!d.liberated && !d.hive.destroyed && state.units.isNotEmpty()) {
            if (state.selectedUnitCount == 0) {
                selectAllUnits()
            }
            orderUnitsWithOrder(d.hive.normX, d.hive.normY, UnitOrderType.FOCUS_TARGET, focusHiveId = d.hive.id)
            postAlert("ASSAULTING ${d.name.uppercase()} HIVE!")
        }
    }

    fun deployNextUnconqueredCity() {
        val state = _uiState.value
        val conquered = state.wallet.conqueredCityIds
        val currentId = state.activeSector?.id
        val nextCity = state.cachedSectors.firstOrNull { it.id !in conquered && it.id != currentId }
            ?: state.cachedSectors.firstOrNull { it.id != currentId }
            ?: state.activeSector
            ?: return
        selectCitySector(nextCity)
        startOrRestartGame()
    }

    fun toggleGameSpeed() {
        val next = if (_uiState.value.gameSpeed == 1) 2 else 1
        _uiState.update {
            it.copy(
                gameSpeed = next,
                bannerAlert = "GAME SPEED: ${next}X"
            )
        }
        alertTimerSec = 1.6f
    }

    fun cycleMapTileStyle() {
        val next = _uiState.value.mapTileStyle.next()
        container.mapTileEngine.clearFailedRetryBackoff()
        alertTimerSec = 2.2f
        _uiState.update {
            it.copy(
                mapTileStyle = next,
                bannerAlert = "MAP LAYER: ${next.displayName.uppercase()}"
            )
        }
    }

    fun toggleSquadStance() {
        val next = if (_uiState.value.squadStance == SquadStance.ATTACK_MOVE) {
            SquadStance.HOLD_LINE
        } else {
            SquadStance.ATTACK_MOVE
        }
        container.soundEngine.play(SfxCue.UNIT_ORDER, 0.4f)
        alertTimerSec = 2.0f
        _uiState.update {
            it.copy(
                squadStance = next,
                bannerAlert = if (next == SquadStance.HOLD_LINE) {
                    "STANCE: HOLD ROAD CHOKEPOINTS"
                } else {
                    "STANCE: ADVANCE & ASSAULT HIVES"
                }
            )
        }
    }

    fun toggleMinimap() {
        _uiState.update { it.copy(showMinimap = !it.showMinimap) }
    }

    fun jumpCameraToWorldPoint(normX: Float, normY: Float) {
        val state = _uiState.value
        val sector = state.activeSector ?: return
        val currCam = state.camera ?: WorldCamera.forSector(sector)
        _uiState.update { it.copy(camera = currCam.focusOnWorldPoint(normX, normY, sector)) }
    }

    fun raidNearestHive(): Boolean {
        val state = _uiState.value
        val sector = state.activeSector ?: return false
        if (state.units.isEmpty()) {
            postAlert("TRAIN SQUADS OR HUMVEE FIRST TO RAID HIVES")
            container.soundEngine.play(SfxCue.ALERT_WARN, 0.4f)
            return false
        }
        // Prefer nearest scouted Zombie Base or District Hive first!
        val liveBases = state.zombieBases.filter { !it.destroyed }
        val scoutedBase = liveBases
            .filter { FogOfWarEngine.isExplored(state.fogGrid, it.normX, it.normY) }
            .minByOrNull { hypot(it.normX - 0.5f, it.normY - 0.5f) }
        val unliberated = state.districts.filter { !it.liberated && !it.hive.destroyed }
        val scoutedDistrict = unliberated
            .filter { FogOfWarEngine.isExplored(state.fogGrid, it.hive.normX, it.hive.normY) }
            .minByOrNull { hypot(it.hive.normX - 0.5f, it.hive.normY - 0.5f) }

        val targetBase = scoutedBase ?: if (scoutedDistrict == null) liveBases.minByOrNull { hypot(it.normX - 0.5f, it.normY - 0.5f) } else null
        if (targetBase != null && (scoutedDistrict == null || hypot(targetBase.normX - 0.5f, targetBase.normY - 0.5f) <= hypot(scoutedDistrict.hive.normX - 0.5f, scoutedDistrict.hive.normY - 0.5f))) {
            _uiState.update { it.copy(squadStance = SquadStance.ATTACK_MOVE) }
            val ordered = orderUnitsWithOrder(
                normX = targetBase.normX,
                normY = targetBase.normY,
                orderType = UnitOrderType.FOCUS_TARGET,
                focusHiveId = targetBase.id,
                fallbackToAllIfNoneSelected = true
            )
            if (ordered) {
                alertTimerSec = 3.2f
                _uiState.update { it.copy(bannerAlert = "RAIDING ZOMBIE BASE: ${targetBase.name.uppercase()}") }
            }
            return ordered
        }

        val targetDistrict = scoutedDistrict
            ?: unliberated.minByOrNull { hypot(it.hive.normX - 0.5f, it.hive.normY - 0.5f) }
            ?: return false

        _uiState.update { it.copy(squadStance = SquadStance.ATTACK_MOVE) }
        val ordered = orderUnitsWithOrder(
            normX = targetDistrict.hive.normX,
            normY = targetDistrict.hive.normY,
            orderType = UnitOrderType.FOCUS_TARGET,
            focusHiveId = targetDistrict.hive.id,
            fallbackToAllIfNoneSelected = true
        )
        if (ordered) {
            alertTimerSec = 3.2f
            _uiState.update {
                it.copy(
                    bannerAlert = "ASSAULTING ${targetDistrict.name.uppercase()} HIVE (${targetDistrict.bonusType.shortBadge})"
                )
            }
        }
        return ordered
    }

    fun setActiveUnitOrderMode(order: UnitOrderType) {
        _uiState.update {
            it.copy(
                activeUnitOrderMode = order,
                touchActionMode = AndroidTouchActionMode.MOVE_ARMY_ON_ROADS,
                bannerAlert = "ORDER MODE: ${order.shortLabel} · TAP MAP TO DISPATCH SELECTED"
            )
        }
        alertTimerSec = 2.0f
    }

    fun selectAllUnits() {
        val state = _uiState.value
        if (state.units.isEmpty()) {
            postAlert("NO ACTIVE UNITS")
            return
        }
        container.soundEngine.play(SfxCue.UNIT_ORDER, 0.35f)
        _uiState.update { curr ->
            curr.copy(
                units = curr.units.map { it.copy(selected = true) },
                selectedBuildingId = null,
                touchActionMode = AndroidTouchActionMode.MOVE_ARMY_ON_ROADS,
                bannerAlert = "ALL ${curr.units.size} UNITS SELECTED"
            )
        }
        alertTimerSec = 1.8f
    }

    fun selectUnitsInWorldRect(minX: Float, minY: Float, maxX: Float, maxY: Float): Boolean {
        val state = _uiState.value
        val loX = min(minX, maxX)
        val hiX = max(minX, maxX)
        val loY = min(minY, maxY)
        val hiY = max(minY, maxY)
        var count = 0
        val updated = state.units.map { u ->
            val inside = u.normX in loX..hiX && u.normY in loY..hiY
            if (inside) count++
            u.copy(selected = inside)
        }
        if (count == 0) {
            _uiState.update { it.copy(touchActionMode = AndroidTouchActionMode.MOVE_ARMY_ON_ROADS) }
            postAlert("NO UNITS IN SELECTION BOX")
            return false
        }
        container.soundEngine.play(SfxCue.UNIT_ORDER, 0.4f)
        _uiState.update {
            it.copy(
                units = updated,
                selectedBuildingId = null,
                touchActionMode = AndroidTouchActionMode.MOVE_ARMY_ON_ROADS,
                bannerAlert = "BOX SELECTED $count UNIT${if (count == 1) "" else "S"}"
            )
        }
        alertTimerSec = 2.0f
        return true
    }

    fun assignSelectedToControlGroup(groupNum: Int) {
        if (groupNum !in 1..3) return
        val state = _uiState.value
        val selCount = state.units.count { it.selected }
        if (selCount == 0) {
            postAlert("SELECT UNITS FIRST TO ASSIGN G$groupNum")
            return
        }
        val updated = state.units.map { u ->
            when {
                u.selected -> u.copy(controlGroup = groupNum)
                u.controlGroup == groupNum -> u.copy(controlGroup = 0)
                else -> u
            }
        }
        container.soundEngine.play(SfxCue.BUILD_PLACE, 0.45f)
        _uiState.update {
            it.copy(
                units = updated,
                bannerAlert = "GROUP G$groupNum BOUND ($selCount UNIT${if (selCount == 1) "" else "S"})"
            )
        }
        alertTimerSec = 2.2f
    }

    fun recallControlGroup(groupNum: Int) {
        if (groupNum !in 1..3) return
        val state = _uiState.value
        val members = state.units.filter { it.controlGroup == groupNum && it.hp > 0f }
        if (members.isEmpty()) {
            // Convenience: if group is empty and units are selected, assign them!
            if (state.units.any { it.selected }) {
                assignSelectedToControlGroup(groupNum)
            } else {
                postAlert("G$groupNum EMPTY — SELECT UNITS & LONG-PRESS G$groupNum")
            }
            return
        }
        val now = System.currentTimeMillis()
        val isDoubleTap = lastRecalledGroup == groupNum && (now - lastGroupRecallMs) <= 480L
        lastRecalledGroup = groupNum
        lastGroupRecallMs = now

        val updated = state.units.map { it.copy(selected = it.controlGroup == groupNum) }
        val nextCam = if (isDoubleTap && state.activeSector != null) {
            val avgX = members.map { it.normX }.average().toFloat()
            val avgY = members.map { it.normY }.average().toFloat()
            (state.camera ?: WorldCamera.forSector(state.activeSector)).focusOnWorldPoint(avgX, avgY, state.activeSector)
        } else {
            state.camera
        }
        container.soundEngine.play(SfxCue.UNIT_ORDER, 0.4f)
        _uiState.update {
            it.copy(
                units = updated,
                camera = nextCam,
                selectedBuildingId = null,
                touchActionMode = AndroidTouchActionMode.MOVE_ARMY_ON_ROADS,
                bannerAlert = "GROUP G$groupNum SELECTED (${members.size})${if (isDoubleTap) " · CENTERED" else ""}"
            )
        }
        alertTimerSec = 1.9f
    }

    fun orderSelectedUnitsHold() {
        val state = _uiState.value
        if (state.units.none { it.selected }) {
            postAlert("SELECT UNITS FIRST")
            return
        }
        val updated = state.units.map { u ->
            if (u.selected) {
                u.copy(
                    orderType = UnitOrderType.HOLD,
                    roadPath = emptyList(),
                    roadPathIndex = 0,
                    focusHiveId = null,
                    focusZombieId = null
                )
            } else u
        }
        container.soundEngine.play(SfxCue.UNIT_ORDER, 0.4f)
        _uiState.update {
            it.copy(
                units = updated,
                bannerAlert = "HOLD POSITION (${updated.count { u -> u.selected }} UNITS)"
            )
        }
        alertTimerSec = 2.0f
    }

    fun orderSelectedUnitsStop() {
        val state = _uiState.value
        if (state.units.none { it.selected }) return
        val updated = state.units.map { u ->
            if (u.selected) {
                u.copy(
                    orderType = UnitOrderType.ATTACK_MOVE,
                    roadPath = emptyList(),
                    roadPathIndex = 0,
                    patrolOriginX = null,
                    patrolOriginY = null,
                    focusHiveId = null,
                    focusZombieId = null
                )
            } else u
        }
        _uiState.update {
            it.copy(
                units = updated,
                bannerAlert = "ORDERS CLEARED"
            )
        }
        alertTimerSec = 1.6f
    }

    fun startOrRestartGame() {
        val curr = _uiState.value
        val wallet = curr.wallet
        val fortLvl = upgradeLevel(wallet, "base_fortification")
        val maxHp = 1000f + (fortLvl - 1) * 250f
        waveSpawnQueue.clear()
        waveSpawnQueue.addAll(container.waveScalingEngine.buildWaveComposition(1))
        spawnedInWave = 0
        spawnTimerSec = WaveScalingEngine.INITIAL_PREP_BREATHING_SEC
        interWaveTimerSec = 0f
        hqCannonCooldownSec = 0f
        resourcePulseTimerSec = 0f
        eventSpawnTimerSec = 14f
        fogRecomputeTimerSec = 0f
        fogAmbushCooldownSec = 8f
        scoutedDistrictIds.clear()
        scrapFracCarry = 0f
        fuelFracCarry = 0f
        alertTimerSec = 4.8f

        val ctrl = container.roadPathfinder.calculateMapControlPercentage(emptyList(), true)
        val sector = curr.activeSector
        if (sector != null) ensureStreetGraph(sector)
        val rawNodes = sector?.resourceNodes?.ifEmpty {
            container.roadPathfinder.generateResourceNodesForSector(sector.id, sector.roads)
        } ?: emptyList()
        val diff = curr.difficulty
        val freshDistricts = sector?.let {
            container.roadPathfinder.generateDistrictsForSector(it.id, it.roads).map { d ->
                val scaledHp = d.hive.maxHp * diff.enemyHpMult
                d.copy(hive = d.hive.copy(hp = scaledHp, maxHp = scaledHp))
            }
        } ?: emptyList()
        val freshZombieBases = sector?.let {
            container.roadPathfinder.generateZombieBasesForSector(it.id, it.roads).map { zb ->
                val scaledHp = zb.maxHp * diff.enemyHpMult
                zb.copy(hp = scaledHp, maxHp = scaledHp)
            }
        } ?: emptyList()
        val evalNodes = container.roadPathfinder.evaluateResourceNodes(rawNodes, ctrl.squareHqZones, emptyList())
        val power = container.roadPathfinder.computePowerGrid(emptyList(), evalNodes, freshDistricts)
        val blendedPct = computeCityConquestPercent(ctrl.playerPercent, freshDistricts)
        val resetCamera = sector?.let { WorldCamera.forSector(it) }

        // Deploy 1 FREE Starter Recon Humvee (Group G1) so player can immediately explore Fog of War!
        val starterUnits = if (sector != null) {
            val roadExit = container.roadPathfinder.projectPointToNearestRoad(0.50f, 0.45f, sector.roads)
            val (hpBase, dmgBase, rangePx, fireRate, spd) = unitBaseStats(TrainableUnitType.RECON_HUMVEE)
            val hp = hpBase * troopHpMultiplier(wallet)
            listOf(
                MilitaryUnit(
                    id = nextEntityId++,
                    unitType = TrainableUnitType.RECON_HUMVEE,
                    ownerBuildingId = null,
                    selected = true,
                    normX = roadExit.x,
                    normY = roadExit.y,
                    rallyX = roadExit.x,
                    rallyY = roadExit.y,
                    roadPath = emptyList(),
                    hp = hp,
                    maxHp = hp,
                    rangePx = rangePx,
                    damage = dmgBase * damageMultiplier(wallet, freshDistricts),
                    fireRatePerSec = fireRate,
                    speedNormPerSec = spd * troopSpeedMultiplier(wallet, freshDistricts),
                    controlGroup = 1,
                    orderType = UnitOrderType.ATTACK_MOVE
                )
            )
        } else emptyList()
        val (supUsed, supCap) = container.roadPathfinder.computeUnitSupply(emptyList(), starterUnits, freshDistricts)

        val initialFog = FogOfWarEngine.recomputeVisibility(
            previousGrid = FogOfWarEngine.createEmptyGrid(),
            sources = buildVisionSources(true, emptyList(), starterUnits)
        )

        container.soundEngine.play(SfxCue.BUILD_PLACE, 0.5f)
        if (sector != null) {
            container.mapTileEngine.prefetchCitySectorTiles(sector, curr.mapTileStyle)
        }
        viewModelScope.launch { container.economyRepository.clearSavedCampaign() }
        _uiState.update {
            it.copy(
                phase = GameScreenPhase.PLAYING,
                camera = resetCamera ?: it.camera,
                gameSpeed = 1,
                screenShake = 0f,
                touchActionMode = AndroidTouchActionMode.BUILD_OR_INSPECT,
                activeUnitOrderMode = UnitOrderType.ATTACK_MOVE,
                squadStance = SquadStance.ATTACK_MOVE,
                fogGrid = initialFog.grid,
                fogRevision = it.fogRevision + 1,
                exploredPercent = initialFog.exploredPercent,
                dayNight = DayNightState(),
                scrap = 460,
                scrapPerSec = 0f,
                fuel = 75,
                fuelPerSec = 1.5f,
                powerGrid = power,
                unitSupplyUsed = supUsed,
                unitSupplyCap = supCap,
                hasTechLab = false,
                productionQueue = emptyList(),
                completedTechs = emptySet(),
                activeResearch = null,
                radarSweeps = emptyList(),
                radarScanCooldownSec = 0f,
                empPulseCooldownSec = 0f,
                awaitingRadarScanTarget = false,
                awaitingEmpTarget = false,
                awaitingRallyBuildingId = null,
                underAttackAlert = null,
                showTechTreeSheet = false,
                showOpsSheet = false,
                earnedStarsThisRun = 0,
                claimedObjectiveIds = emptySet(),
                objectives = CampaignStarEvaluator.evaluateObjectives(
                    operationalBuildingsCount = 0,
                    activeUnitsCount = starterUnits.size,
                    exploredPercent = initialFog.exploredPercent,
                    basesDestroyed = 0,
                    completedTechCount = 0,
                    liberatedDistricts = 0,
                    claimedIds = emptySet()
                ),
                primaryHqHp = maxHp,
                primaryHqMaxHp = maxHp,
                waveNumber = 1,
                breathingSecondsRemaining = 7,
                playerControlPercent = blendedPct,
                zombieControlPercent = max(0, 100 - blendedPct),
                hqCount = ctrl.hqCount,
                maxBuildingSlots = computeMaxSlots(wallet, ctrl.hqCount),
                zombiesEliminated = 0,
                runScore = 0,
                gemsEarnedThisRun = 0,
                firstTimeConquestBonusAwarded = false,
                squareHqZones = ctrl.squareHqZones,
                resourceNodes = evalNodes,
                districts = freshDistricts,
                zombieBases = freshZombieBases,
                mapEvents = emptyList(),
                floatingPopups = emptyList(),
                buildings = emptyList(),
                units = starterUnits,
                zombies = emptyList(),
                projectiles = emptyList(),
                explosions = emptyList(),
                selectedBuildingId = null,
                victoryAchieved = false,
                bannerAlert = "WHOLE CITY FOG ACTIVE · SEND G1 RECON HUMVEE TO EXPLORE!"
            )
        }
    }

    fun saveCurrentCampaign(showBanner: Boolean = false) {
        val state = _uiState.value
        val sector = state.activeSector ?: return
        if (state.phase != GameScreenPhase.PLAYING && state.phase != GameScreenPhase.PAUSED) return
        val snapshot = buildCampaignSnapshot(state, sector)
        viewModelScope.launch {
            container.economyRepository.saveActiveCampaign(snapshot)
        }
        if (showBanner) {
            postAlert("CAMPAIGN SAVED (${state.liberatedDistrictCount}/${state.totalDistrictCount} DISTRICTS)")
        }
    }

    private fun buildCampaignSnapshot(state: AndroidGameUiState, sector: CitySector): ActiveCampaignSnapshot {
        return ActiveCampaignSnapshot(
            sectorId = sector.id,
            sectorName = sector.name,
            savedAtMs = System.currentTimeMillis(),
            scrap = state.scrap,
            fuel = state.fuel,
            primaryHqHp = state.primaryHqHp,
            primaryHqMaxHp = state.primaryHqMaxHp,
            waveNumber = state.waveNumber,
            dayNumber = state.dayNight.dayNumber,
            dayNightPhaseName = state.dayNight.phase.name,
            dayNightElapsedSec = state.dayNight.phaseElapsedSec,
            zombiesEliminated = state.zombiesEliminated,
            runScore = state.runScore,
            gemsEarnedThisRun = state.gemsEarnedThisRun,
            mapTileStyleName = state.mapTileStyle.name,
            squadStanceName = state.squadStance.name,
            buildings = state.buildings.map { b ->
                SavedBuildingState(
                    id = b.id,
                    blueprintName = b.blueprint.name,
                    normX = b.normX,
                    normY = b.normY,
                    level = b.level,
                    hp = b.hp,
                    maxHp = b.maxHp,
                    buildProgress = b.buildProgress
                )
            },
            units = state.units.map { u ->
                SavedUnitState(
                    id = u.id,
                    unitTypeName = u.unitType.name,
                    normX = u.normX,
                    normY = u.normY,
                    rallyX = u.rallyX,
                    rallyY = u.rallyY,
                    hp = u.hp,
                    maxHp = u.maxHp,
                    controlGroup = u.controlGroup,
                    kills = u.kills
                )
            },
            districts = state.districts.map { d ->
                SavedDistrictState(
                    id = d.id,
                    liberated = d.liberated,
                    hiveHp = d.hive.hp,
                    hiveDestroyed = d.hive.destroyed
                )
            },
            fogExploredMask = FogOfWarEngine.encodeExploredMask(state.fogGrid),
            destroyedBaseIds = state.zombieBases.filter { it.destroyed }.map { it.id },
            completedTechIds = state.completedTechs.map { it.name },
            difficultyName = state.difficulty.name,
            claimedObjectiveIds = state.claimedObjectiveIds.map { it.name }
        )
    }

    fun resumeSavedCampaign(): Boolean {
        val state = _uiState.value
        val snap = state.savedCampaign ?: return false
        val sector = state.cachedSectors.firstOrNull { it.id == snap.sectorId }
            ?: state.activeSector
            ?: return false
        val graph = ensureStreetGraph(sector)

        val restoredBuildings = snap.buildings.mapNotNull { sb ->
            val bp = runCatching { DeployableBlueprint.valueOf(sb.blueprintName) }.getOrNull() ?: return@mapNotNull null
            val roadAngle = if (bp.requiresRoadPlacement) {
                container.roadPathfinder.projectPointToNearestRoad(sb.normX, sb.normY, sector.roads).roadAngleRad
            } else 0f
            DefenseBuilding(
                id = sb.id,
                blueprint = bp,
                normX = sb.normX,
                normY = sb.normY,
                roadAngleRad = roadAngle,
                level = sb.level.coerceIn(1, 5),
                hp = sb.hp.coerceAtLeast(1f),
                maxHp = sb.maxHp.coerceAtLeast(1f),
                buildProgress = sb.buildProgress.coerceIn(0f, 1f)
            )
        }

        val restoredDistrictsBase = sector.districts.ifEmpty {
            container.roadPathfinder.generateDistrictsForSector(sector.id, sector.roads)
        }
        val savedDistMap = snap.districts.associateBy { it.id }
        val restoredDistricts = restoredDistrictsBase.map { d ->
            val sd = savedDistMap[d.id]
            if (sd != null) {
                d.copy(
                    liberated = sd.liberated,
                    hive = d.hive.copy(hp = sd.hiveHp, destroyed = sd.hiveDestroyed)
                )
            } else d
        }

        val dmgMult = damageMultiplier(state.wallet, restoredDistricts)
        val spdMult = troopSpeedMultiplier(state.wallet, restoredDistricts)
        val restoredUnits = snap.units.mapNotNull { su ->
            val ut = runCatching { TrainableUnitType.valueOf(su.unitTypeName) }.getOrNull() ?: return@mapNotNull null
            val (_, baseDmg, rangePx, fireRate, speed) = unitBaseStats(ut)
            val path = StreetGraphPathfinder.findStreetPath(graph, su.normX, su.normY, su.rallyX, su.rallyY)
            MilitaryUnit(
                id = su.id,
                unitType = ut,
                ownerBuildingId = null,
                selected = true,
                normX = su.normX,
                normY = su.normY,
                rallyX = su.rallyX,
                rallyY = su.rallyY,
                roadPath = path,
                roadPathIndex = 0,
                hp = su.hp.coerceAtLeast(1f),
                maxHp = su.maxHp.coerceAtLeast(1f),
                rangePx = rangePx,
                damage = baseDmg * if (ut == TrainableUnitType.RIFLE_SOLDIER) 1f else dmgMult,
                fireRatePerSec = fireRate,
                speedNormPerSec = speed * spdMult,
                kills = su.kills,
                controlGroup = su.controlGroup.coerceIn(0, 3)
            )
        }

        val maxId = max(
            restoredBuildings.maxOfOrNull { it.id } ?: 0L,
            restoredUnits.maxOfOrNull { it.id } ?: 0L
        )
        nextEntityId = max(nextEntityId, maxId + 1L)

        val ctrl = container.roadPathfinder.calculateMapControlPercentage(restoredBuildings, snap.primaryHqHp > 0f)
        val rawNodes = sector.resourceNodes.ifEmpty {
            container.roadPathfinder.generateResourceNodesForSector(sector.id, sector.roads)
        }
        val evalNodes = container.roadPathfinder.evaluateResourceNodes(rawNodes, ctrl.squareHqZones, restoredBuildings)
        val power = container.roadPathfinder.computePowerGrid(restoredBuildings, evalNodes, restoredDistricts)
        val (supUsed, supCap) = container.roadPathfinder.computeUnitSupply(restoredBuildings, restoredUnits, restoredDistricts)
        val blendedPct = computeCityConquestPercent(ctrl.playerPercent, restoredDistricts)
        val dnPhase = runCatching { DayNightPhase.valueOf(snap.dayNightPhaseName) }.getOrDefault(DayNightPhase.DAY)
        val dnDur = if (dnPhase == DayNightPhase.NIGHT) DayNightState.NIGHT_DURATION_SEC else DayNightState.DAY_DURATION_SEC
        val tileStyle = runCatching { MapTileStyle.valueOf(snap.mapTileStyleName) }.getOrDefault(state.mapTileStyle)
        val stance = runCatching { SquadStance.valueOf(snap.squadStanceName) }.getOrDefault(SquadStance.ATTACK_MOVE)

        waveSpawnQueue.clear()
        waveSpawnQueue.addAll(container.waveScalingEngine.buildWaveComposition(snap.waveNumber))
        spawnedInWave = 0
        spawnTimerSec = 5f
        interWaveTimerSec = 0f
        eventSpawnTimerSec = 14f
        alertTimerSec = 3.5f

        container.mapTileEngine.prefetchCitySectorTiles(sector, tileStyle)
        container.soundEngine.play(SfxCue.BUILD_PLACE, 0.55f)

        val restoredTechs = snap.completedTechIds.mapNotNull { runCatching { TechResearchId.valueOf(it) }.getOrNull() }.toSet()
        val restoredDifficulty = CampaignDifficulty.fromNameOrDefault(snap.difficultyName)
        val restoredClaimedObjs = snap.claimedObjectiveIds.mapNotNull {
            runCatching { CampaignObjectiveId.valueOf(it) }.getOrNull()
        }.toSet()
        val decodedFog = FogOfWarEngine.decodeExploredMask(snap.fogExploredMask)
        val restoredFog = FogOfWarEngine.recomputeVisibility(
            previousGrid = decodedFog,
            sources = buildVisionSources(snap.primaryHqHp > 0f, restoredBuildings, restoredUnits, emptyList(), restoredTechs)
        )
        scoutedDistrictIds.clear()
        restoredDistricts.forEach { d ->
            if (d.liberated || FogOfWarEngine.isExplored(restoredFog.grid, d.hive.normX, d.hive.normY)) {
                scoutedDistrictIds.add(d.id)
            }
        }

        val destroyedSet = snap.destroyedBaseIds.toSet()
        val restoredZombieBases = (sector.zombieBases.ifEmpty {
            container.roadPathfinder.generateZombieBasesForSector(sector.id, sector.roads)
        }).map { zb ->
            if (zb.id in destroyedSet) zb.copy(hp = 0f, destroyed = true) else zb
        }
        restoredZombieBases.forEach { zb ->
            if (zb.destroyed || FogOfWarEngine.isExplored(restoredFog.grid, zb.normX, zb.normY)) {
                scoutedDistrictIds.add(zb.id)
            }
        }

        _uiState.update {
            it.copy(
                phase = GameScreenPhase.PLAYING,
                activeSector = sector,
                camera = WorldCamera.forSector(sector),
                mapTileStyle = tileStyle,
                squadStance = stance,
                fogGrid = restoredFog.grid,
                fogRevision = it.fogRevision + 1,
                exploredPercent = restoredFog.exploredPercent,
                dayNight = DayNightState(
                    dayNumber = snap.dayNumber,
                    phase = dnPhase,
                    phaseElapsedSec = snap.dayNightElapsedSec.coerceIn(0f, dnDur - 1f),
                    phaseDurationSec = dnDur
                ),
                scrap = snap.scrap,
                fuel = snap.fuel,
                powerGrid = power,
                unitSupplyUsed = supUsed,
                unitSupplyCap = supCap,
                hasTechLab = restoredBuildings.any { b -> b.blueprint == DeployableBlueprint.TECH_LAB && b.buildProgress >= 1f },
                productionQueue = emptyList(),
                completedTechs = restoredTechs,
                activeResearch = null,
                radarSweeps = emptyList(),
                radarScanCooldownSec = 0f,
                empPulseCooldownSec = 0f,
                awaitingRadarScanTarget = false,
                awaitingEmpTarget = false,
                awaitingRallyBuildingId = null,
                underAttackAlert = null,
                showTechTreeSheet = false,
                showOpsSheet = false,
                difficulty = restoredDifficulty,
                earnedStarsThisRun = 0,
                claimedObjectiveIds = restoredClaimedObjs,
                objectives = CampaignStarEvaluator.evaluateObjectives(
                    operationalBuildingsCount = restoredBuildings.count { b -> b.buildProgress >= 1f },
                    activeUnitsCount = restoredUnits.size,
                    exploredPercent = restoredFog.exploredPercent,
                    basesDestroyed = restoredZombieBases.count { zb -> zb.destroyed },
                    completedTechCount = restoredTechs.size,
                    liberatedDistricts = restoredDistricts.count { d -> d.liberated },
                    claimedIds = restoredClaimedObjs
                ),
                primaryHqHp = snap.primaryHqHp,
                primaryHqMaxHp = snap.primaryHqMaxHp,
                waveNumber = snap.waveNumber,
                breathingSecondsRemaining = 5,
                playerControlPercent = blendedPct,
                zombieControlPercent = max(0, 100 - blendedPct),
                hqCount = ctrl.hqCount,
                maxBuildingSlots = computeMaxSlots(state.wallet, ctrl.hqCount),
                zombiesEliminated = snap.zombiesEliminated,
                runScore = snap.runScore,
                gemsEarnedThisRun = snap.gemsEarnedThisRun,
                firstTimeConquestBonusAwarded = false,
                squareHqZones = ctrl.squareHqZones,
                resourceNodes = evalNodes,
                districts = restoredDistricts,
                zombieBases = restoredZombieBases,
                mapEvents = emptyList(),
                floatingPopups = emptyList(),
                buildings = restoredBuildings,
                units = restoredUnits,
                zombies = emptyList(),
                projectiles = emptyList(),
                explosions = emptyList(),
                selectedBuildingId = null,
                victoryAchieved = false,
                bannerAlert = "RESUMED ${sector.name.uppercase()} · DAY ${snap.dayNumber} · ${restoredDistricts.count { d -> d.liberated }}/${restoredDistricts.size} DISTRICTS"
            )
        }
        return true
    }

    // Whole-city realistic street movement speeds + specialist unit roles!
    private fun unitBaseStats(ut: TrainableUnitType): Array<Float> = when (ut) {
        TrainableUnitType.RIFLE_SOLDIER -> arrayOf(190f, 18f, 128f, 2.6f, 0.034f)
        TrainableUnitType.COMBAT_ENGINEER -> arrayOf(155f, 10f, 105f, 2.0f, 0.036f)
        TrainableUnitType.RECON_HUMVEE -> arrayOf(175f, 16f, 138f, 3.2f, 0.062f)
        TrainableUnitType.ROCKET_SQUAD -> arrayOf(185f, 38f, 158f, 0.85f, 0.030f)
        TrainableUnitType.SNIPER_TEAM -> arrayOf(135f, 68f, 245f, 0.68f, 0.032f)
        TrainableUnitType.FLAME_SQUAD -> arrayOf(245f, 26f, 102f, 2.2f, 0.031f)
        TrainableUnitType.HEAVY_SIEGE_TANK -> arrayOf(495f, 58f, 168f, 1.25f, 0.026f)
    }

    fun prefetchActiveSectorOffline() {
        val state = _uiState.value
        val sector = state.activeSector ?: return
        container.mapTileEngine.prefetchCitySectorTiles(sector, state.mapTileStyle)
        postAlert("CACHING ${sector.name.uppercase()} MAP TILES FOR OFFLINE PLAY")
    }

    fun saveAndQuitToTitle() {
        saveCurrentCampaign(showBanner = false)
        returnToTitle()
    }

    fun returnToTitle() {
        _uiState.update {
            it.copy(
                phase = GameScreenPhase.TITLE,
                selectedBuildingId = null,
                bannerAlert = null
            )
        }
    }

    fun togglePause() {
        val current = _uiState.value.phase
        if (current == GameScreenPhase.PLAYING) {
            saveCurrentCampaign(showBanner = false)
        }
        _uiState.update { curr ->
            val nextPhase = when (curr.phase) {
                GameScreenPhase.PLAYING -> GameScreenPhase.PAUSED
                GameScreenPhase.PAUSED -> GameScreenPhase.PLAYING
                else -> curr.phase
            }
            curr.copy(phase = nextPhase)
        }
    }

    fun panCamera(dxPx: Float, dyPx: Float, bounds: CityScreenBounds) {
        val state = _uiState.value
        val sector = state.activeSector ?: return
        val currCam = state.camera ?: WorldCamera.forSector(sector)
        val nextCam = currCam.panByScreenDelta(dxPx, dyPx, bounds, sector)
        _uiState.update { it.copy(camera = nextCam) }
    }

    fun zoomCamera(scaleFactor: Float) {
        val state = _uiState.value
        val sector = state.activeSector ?: return
        val currCam = state.camera ?: WorldCamera.forSector(sector)
        val nextCam = currCam.zoomByScale(scaleFactor)
        _uiState.update { it.copy(camera = nextCam) }
    }

    fun recenterCameraOnHq() {
        val sector = _uiState.value.activeSector ?: return
        _uiState.update { it.copy(camera = WorldCamera.forSector(sector)) }
    }

    fun setTechTreeVisible(visible: Boolean) {
        _uiState.update { it.copy(showTechTreeSheet = visible) }
    }

    fun startTechResearch(tech: TechResearchId): Boolean {
        val state = _uiState.value
        if (!state.hasTechLab) {
            postAlert("BUILD A TECH LAB FIRST TO RESEARCH TECHS")
            return false
        }
        if (tech in state.completedTechs) {
            postAlert("${tech.title.uppercase()} ALREADY RESEARCHED")
            return false
        }
        if (state.activeResearch != null) {
            postAlert("RESEARCH IN PROGRESS: ${state.activeResearch.tech.title.uppercase()}")
            return false
        }
        if (state.scrap < tech.costScrap || state.fuel < tech.costFuel) {
            postAlert("NEED ${tech.costScrap} SCRAP & ${tech.costFuel} FUEL")
            container.soundEngine.play(SfxCue.ALERT_WARN, 0.4f)
            return false
        }
        container.soundEngine.play(SfxCue.BUILD_PLACE, 0.55f)
        _uiState.update {
            it.copy(
                scrap = it.scrap - tech.costScrap,
                fuel = it.fuel - tech.costFuel,
                activeResearch = ActiveTechResearch(tech, tech.researchTimeSec, tech.researchTimeSec),
                showTechTreeSheet = false,
                bannerAlert = "RESEARCHING ${tech.title.uppercase()} (${tech.researchTimeSec.toInt()}s)"
            )
        }
        alertTimerSec = 3.0f
        return true
    }

    fun toggleRadarScanMode() {
        val state = _uiState.value
        if (state.radarScanCooldownSec > 0f) {
            postAlert("RADAR SCAN RECHARGING (${state.radarScanCooldownSec.roundToInt()}s)")
            return
        }
        val arm = !state.awaitingRadarScanTarget
        _uiState.update {
            it.copy(
                awaitingRadarScanTarget = arm,
                awaitingEmpTarget = false,
                awaitingRallyBuildingId = null,
                bannerAlert = if (arm) "RADAR SWEEP ARMED · TAP ANYWHERE ON MAP TO REVEAL FOG" else null
            )
        }
        alertTimerSec = if (arm) 4.0f else 0f
    }

    fun toggleEmpPulseMode() {
        val state = _uiState.value
        if (state.empPulseCooldownSec > 0f) {
            postAlert("EMP SHOCKWAVE RECHARGING (${state.empPulseCooldownSec.roundToInt()}s)")
            return
        }
        val arm = !state.awaitingEmpTarget
        _uiState.update {
            it.copy(
                awaitingEmpTarget = arm,
                awaitingRadarScanTarget = false,
                awaitingRallyBuildingId = null,
                bannerAlert = if (arm) "TACTICAL EMP ARMED · TAP HORDE TO STUN & DAMAGE" else null
            )
        }
        alertTimerSec = if (arm) 4.0f else 0f
    }

    fun beginSettingBuildingRally(buildingId: Long) {
        _uiState.update {
            it.copy(
                awaitingRallyBuildingId = buildingId,
                awaitingRadarScanTarget = false,
                awaitingEmpTarget = false,
                bannerAlert = "TAP MAP TO SET BUILDING RALLY FLAG"
            )
        }
        alertTimerSec = 4.0f
    }

    fun jumpToUnderAttack() {
        val alert = _uiState.value.underAttackAlert ?: return
        jumpCameraToWorldPoint(alert.normX, alert.normY)
    }

    fun centerOnSelectedUnits() {
        val state = _uiState.value
        val sector = state.activeSector ?: return
        val sel = state.units.filter { it.selected && it.hp > 0f }
        if (sel.isEmpty()) return
        val ax = sel.map { it.normX }.average().toFloat()
        val ay = sel.map { it.normY }.average().toFloat()
        val nextCam = (state.camera ?: WorldCamera.forSector(sector)).focusOnWorldPoint(ax, ay, sector)
        _uiState.update { it.copy(camera = nextCam) }
    }

    fun deselectAllUnits() {
        _uiState.update { curr ->
            curr.copy(units = curr.units.map { it.copy(selected = false) })
        }
    }

    fun cancelQueuedUnit(unitType: TrainableUnitType): Boolean {
        val state = _uiState.value
        val idx = state.productionQueue.indexOfLast { it.unitType == unitType }
        if (idx < 0) return false
        val removed = state.productionQueue[idx]
        val nextQueue = state.productionQueue.toMutableList().apply { removeAt(idx) }
        _uiState.update {
            it.copy(
                scrap = it.scrap + removed.unitType.costScrap,
                fuel = it.fuel + removed.unitType.costFuel,
                productionQueue = nextQueue,
                bannerAlert = "CANCELED ${removed.unitType.displayName.uppercase()} (REFUNDED)"
            )
        }
        alertTimerSec = 1.8f
        return true
    }

    fun setTouchActionMode(mode: AndroidTouchActionMode) {
        _uiState.update { it.copy(touchActionMode = mode) }
    }

    fun selectDockTab(tab: DockTabCategory) {
        val defaultBp = when (tab) {
            DockTabCategory.DEFENSIVE -> DeployableBlueprint.ROTARY_TURRET
            DockTabCategory.ECONOMY -> DeployableBlueprint.POWER_PLANT
            DockTabCategory.MILITARY -> DeployableBlueprint.INFANTRY_BARRACKS
            DockTabCategory.UNITS -> _uiState.value.selectedBlueprint
        }
        _uiState.update {
            it.copy(
                activeDockTab = tab,
                selectedBlueprint = defaultBp,
                touchActionMode = if (tab == DockTabCategory.UNITS) {
                    AndroidTouchActionMode.MOVE_ARMY_ON_ROADS
                } else {
                    AndroidTouchActionMode.BUILD_OR_INSPECT
                }
            )
        }
    }

    fun selectBlueprint(blueprint: DeployableBlueprint) {
        alertTimerSec = 2.4f
        _uiState.update {
            it.copy(
                selectedBlueprint = blueprint,
                selectedBuildingId = null,
                touchActionMode = AndroidTouchActionMode.BUILD_OR_INSPECT,
                bannerAlert = "DRAG ${blueprint.displayName.uppercase()} CARD ONTO MAP TO PLACE"
            )
        }
    }

    fun deselectBuilding() {
        _uiState.update { it.copy(selectedBuildingId = null) }
    }

    fun setCityPickerVisible(visible: Boolean) {
        _uiState.update { it.copy(showCityPickerSheet = visible) }
    }

    fun setArmoryStoreVisible(visible: Boolean) {
        _uiState.update { it.copy(showArmoryStoreSheet = visible) }
    }

    fun onCitySearchQueryChange(query: String) {
        _uiState.update { it.copy(citySearchQuery = query) }
    }

    fun submitCitySearch() {
        val query = _uiState.value.citySearchQuery.trim()
        if (query.length < 2) {
            postAlert("ENTER AT LEAST 2 CHARACTERS TO SEARCH")
            return
        }
        viewModelScope.launch {
            _uiState.update { it.copy(isSearchingCities = true) }
            val results = container.mapSectorRepository.searchCityPlaces(query)
            _uiState.update {
                it.copy(
                    citySearchResults = results,
                    isSearchingCities = false,
                    bannerAlert = if (results.isEmpty()) "NO CITIES FOUND FOR '$query'" else it.bannerAlert
                )
            }
        }
    }

    fun selectSearchedCity(result: CitySearchResult) {
        viewModelScope.launch {
            _uiState.update { it.copy(isTracingCityRoads = true) }
            val traced = container.mapSectorRepository.traceRealRoadsWithOsrm(
                cityName = result.name,
                countryOrRegion = result.region,
                centerLat = result.lat,
                centerLng = result.lng
            )
            ensureStreetGraph(traced)
            _uiState.update {
                it.copy(
                    activeSector = traced,
                    camera = WorldCamera.forSector(traced),
                    isTracingCityRoads = false,
                    showCityPickerSheet = false
                )
            }
            startOrRestartGame()
        }
    }

    fun selectCitySector(sector: CitySector) {
        ensureStreetGraph(sector)
        _uiState.update {
            it.copy(
                activeSector = sector,
                camera = WorldCamera.forSector(sector),
                showCityPickerSheet = false
            )
        }
        startOrRestartGame()
    }

    fun traceCustomCity(cityName: String, country: String, lat: Double, lng: Double) {
        viewModelScope.launch {
            _uiState.update { it.copy(isTracingCityRoads = true) }
            val traced = container.mapSectorRepository.traceRealRoadsWithOsrm(cityName, country, lat, lng)
            _uiState.update { it.copy(isTracingCityRoads = false) }
            selectCitySector(traced)
        }
    }

    fun callWaveEarly() {
        if (waveSpawnQueue.isNotEmpty() && spawnTimerSec > 0.25f) {
            spawnTimerSec = 0.15f
            _uiState.update { it.copy(scrap = it.scrap + 25, fuel = it.fuel + 8) }
        } else if (waveSpawnQueue.isEmpty() && _uiState.value.zombies.isEmpty()) {
            interWaveTimerSec = WaveScalingEngine.INTER_WAVE_BREATHING_SEC
            _uiState.update { it.copy(scrap = it.scrap + 25, fuel = it.fuel + 8) }
        }
    }

    fun onCanvasSingleTap(
        normX: Float,
        normY: Float,
        worldWidthPx: Float,
        worldHeightPx: Float
    ): Boolean {
        val state = _uiState.value
        val sector = state.activeSector ?: return false

        // 0A. Armed Satellite Radar Sweep Ability (reveals huge Fog circle for 12s!)
        if (state.awaitingRadarScanTarget) {
            val cd = if (TechResearchId.ORBITAL_SAT_LINK in state.completedTechs) 17f else 28f
            val sweep = RadarSweepPulse(
                id = nextEntityId++,
                normX = normX.coerceIn(0.05f, 0.95f),
                normY = normY.coerceIn(0.05f, 0.95f),
                radiusNorm = 0.22f,
                secondsRemaining = 12f,
                maxSeconds = 12f
            )
            val nextSweeps = state.radarSweeps + sweep
            val fogRes = FogOfWarEngine.recomputeVisibility(
                previousGrid = state.fogGrid,
                sources = buildVisionSources(state.primaryHqHp > 0f, state.buildings, state.units, nextSweeps, state.completedTechs)
            )
            container.soundEngine.play(SfxCue.RADAR_PING, 0.78f)
            _uiState.update {
                it.copy(
                    awaitingRadarScanTarget = false,
                    radarScanCooldownSec = cd,
                    radarSweeps = nextSweeps,
                    fogGrid = fogRes.grid,
                    fogRevision = it.fogRevision + 1,
                    exploredPercent = fogRes.exploredPercent,
                    explosions = (it.explosions + VisualExplosion(nextEntityId++, sweep.normX, sweep.normY, 0.20f, durationSec = 0.65f, colorArgb = 0xFF22D3EEL)).takeLast(45),
                    bannerAlert = "SATELLITE RADAR SWEEP ACTIVE (12s)"
                )
            }
            alertTimerSec = 2.8f
            return true
        }

        // 0B. Armed Tactical EMP Shockwave Ability (AoE freeze + shock damage!)
        if (state.awaitingEmpTarget) {
            val empRadius = 0.075f
            val empDmg = 95f * damageMultiplier(state.wallet, state.districts, state.completedTechs)
            val salvageBoost = salvageMultiplier(state.wallet, state.districts)
            var kills = 0
            var stunCount = 0
            var killScrap = 0
            val surviving = state.zombies.mapNotNull { z ->
                if (hypot(z.normX - normX, z.normY - normY) <= empRadius) {
                    stunCount++
                    val rem = z.hp - empDmg
                    if (rem <= 0f) {
                        kills++
                        killScrap += (z.scrapReward * salvageBoost).roundToInt()
                        null
                    } else z.copy(hp = rem, slowTimer = max(z.slowTimer, 6.5f))
                } else z
            }
            container.soundEngine.play(SfxCue.EMP_BLAST, 0.82f)
            _uiState.update {
                it.copy(
                    awaitingEmpTarget = false,
                    empPulseCooldownSec = 45f,
                    scrap = it.scrap + killScrap,
                    screenShake = 0.55f,
                    zombies = surviving,
                    zombiesEliminated = it.zombiesEliminated + kills,
                    explosions = (it.explosions + VisualExplosion(nextEntityId++, normX, normY, empRadius, durationSec = 0.55f, colorArgb = 0xFF38BDF8L)).takeLast(45),
                    floatingPopups = (it.floatingPopups + FloatingPopup(nextEntityId++, normX, normY, "EMP STUN!", 0xFF38BDF8L)).takeLast(24),
                    bannerAlert = "TACTICAL EMP: $stunCount STUNNED · $kills ELIMINATED"
                )
            }
            alertTimerSec = 2.8f
            return true
        }

        // 0C. Armed Per-Building Rally Flag Placement
        val rallyBldId = state.awaitingRallyBuildingId
        if (rallyBldId != null) {
            val snap = container.roadPathfinder.projectPointToNearestRoad(normX, normY, sector.roads)
            val (rx, ry) = destPoint(snap.x, snap.y, normX, normY, snap.distance)
            val updatedBuildings = state.buildings.map { b ->
                if (b.id == rallyBldId) b.copy(customRallyX = rx, customRallyY = ry) else b
            }
            container.soundEngine.play(SfxCue.UNIT_ORDER, 0.5f)
            _uiState.update {
                it.copy(
                    buildings = updatedBuildings,
                    awaitingRallyBuildingId = null,
                    bannerAlert = "BUILDING RALLY FLAG SET"
                )
            }
            alertTimerSec = 2.2f
            return true
        }

        // 1. Tapping a live Supply Drop or Survivor SOS beacon dispatches selected squads (or all if none selected)
        val tappedEvent = state.mapEvents.firstOrNull { ev ->
            hypot((ev.normX - normX) * worldWidthPx, (ev.normY - normY) * worldHeightPx) <= 38f
        }
        if (tappedEvent != null && state.units.isNotEmpty()) {
            val dispatched = orderUnitsWithOrder(
                normX = tappedEvent.normX,
                normY = tappedEvent.normY,
                orderType = UnitOrderType.ATTACK_MOVE,
                fallbackToAllIfNoneSelected = true
            )
            if (dispatched) {
                postAlert("SQUADS EN ROUTE TO ${tappedEvent.type.shortLabel}!")
            }
            return dispatched
        }

        // 2. Tap a friendly military unit to select it (double-tap selects all units of that same type!)
        val tappedUnit = state.units.firstOrNull { u ->
            u.hp > 0f && hypot((u.normX - normX) * worldWidthPx, (u.normY - normY) * worldHeightPx) <= 34f
        }
        if (tappedUnit != null) {
            val now = System.currentTimeMillis()
            val isDoubleTap = lastTappedUnitId == tappedUnit.id && (now - lastUnitTapMs) <= 440L
            lastTappedUnitId = tappedUnit.id
            lastUnitTapMs = now
            val nextUnits = if (isDoubleTap) {
                state.units.map { it.copy(selected = it.unitType == tappedUnit.unitType) }
            } else {
                state.units.map { it.copy(selected = it.id == tappedUnit.id) }
            }
            val selCount = nextUnits.count { it.selected }
            container.soundEngine.play(SfxCue.UNIT_ORDER, 0.35f)
            _uiState.update {
                it.copy(
                    units = nextUnits,
                    selectedBuildingId = null,
                    touchActionMode = AndroidTouchActionMode.MOVE_ARMY_ON_ROADS,
                    bannerAlert = if (isDoubleTap) {
                        "SELECTED ALL $selCount ${tappedUnit.unitType.displayName.uppercase()}S"
                    } else {
                        val grpTag = if (tappedUnit.controlGroup > 0) " [G${tappedUnit.controlGroup}]" else ""
                        "${tappedUnit.unitType.displayName.uppercase()}$grpTag SELECTED · TAP TO ORDER"
                    }
                )
            }
            alertTimerSec = 2.0f
            return true
        }

        // 3. In Unit Command mode, tap a discovered Zombie Base, Hive, or visible Zombie to FOCUS FIRE
        if (state.touchActionMode == AndroidTouchActionMode.MOVE_ARMY_ON_ROADS) {
            val tappedZombieBase = state.zombieBases.firstOrNull { zb ->
                !zb.destroyed &&
                    FogOfWarEngine.isExplored(state.fogGrid, zb.normX, zb.normY) &&
                    hypot((zb.normX - normX) * worldWidthPx, (zb.normY - normY) * worldHeightPx) <= 42f
            }
            if (tappedZombieBase != null) {
                return orderUnitsWithOrder(
                    normX = tappedZombieBase.normX,
                    normY = tappedZombieBase.normY,
                    orderType = UnitOrderType.FOCUS_TARGET,
                    focusHiveId = tappedZombieBase.id,
                    fallbackToAllIfNoneSelected = true
                )
            }
            val tappedHiveDistrict = state.districts.firstOrNull { d ->
                !d.liberated && !d.hive.destroyed &&
                    FogOfWarEngine.isExplored(state.fogGrid, d.hive.normX, d.hive.normY) &&
                    hypot((d.hive.normX - normX) * worldWidthPx, (d.hive.normY - normY) * worldHeightPx) <= 42f
            }
            if (tappedHiveDistrict != null) {
                return orderUnitsWithOrder(
                    normX = tappedHiveDistrict.hive.normX,
                    normY = tappedHiveDistrict.hive.normY,
                    orderType = UnitOrderType.FOCUS_TARGET,
                    focusHiveId = tappedHiveDistrict.hive.id,
                    fallbackToAllIfNoneSelected = true
                )
            }
            val tappedZombie = state.zombies.firstOrNull { z ->
                FogOfWarEngine.isVisible(state.fogGrid, z.normX, z.normY) &&
                    hypot((z.normX - normX) * worldWidthPx, (z.normY - normY) * worldHeightPx) <= 36f
            }
            if (tappedZombie != null) {
                return orderUnitsWithOrder(
                    normX = tappedZombie.normX,
                    normY = tappedZombie.normY,
                    orderType = UnitOrderType.FOCUS_TARGET,
                    focusZombieId = tappedZombie.id,
                    fallbackToAllIfNoneSelected = true
                )
            }
            return orderUnitsWithOrder(
                normX = normX,
                normY = normY,
                orderType = state.activeUnitOrderMode,
                fallbackToAllIfNoneSelected = true
            )
        }

        // 4. Tap existing building to inspect/upgrade/repair/salvage
        val hitBuilding = state.buildings.firstOrNull { b ->
            hypot((b.normX - normX) * worldWidthPx, (b.normY - normY) * worldHeightPx) <= 34f
        }
        if (hitBuilding != null) {
            _uiState.update { it.copy(selectedBuildingId = hitBuilding.id) }
            return true
        }

        // Building placement now uses Tap-and-Drag from the build dock (no accidental single-tap placement!)
        if (state.selectedBuildingId != null) {
            _uiState.update { it.copy(selectedBuildingId = null) }
            return true
        }
        postAlert("DRAG A BUILD CARD ONTO THE MAP TO PLACE BUILDINGS")
        return false
    }

    /**
     * Live validation & road-snapping preview while the player drags a build card over the satellite map.
     */
    fun previewBlueprintPlacement(
        blueprint: DeployableBlueprint,
        normX: Float,
        normY: Float
    ): DragPlacementPreview {
        val state = _uiState.value
        val sector = state.activeSector ?: return DragPlacementPreview(blueprint, normX, normY, 0f, false, "NO SECTOR")

        if (blueprint == DeployableBlueprint.ORBITAL_AIRSTRIKE) {
            val inBounds = normX in 0.04f..0.96f && normY in 0.06f..0.92f
            val canAfford = state.scrap >= blueprint.flatCostScrap && state.fuel >= blueprint.costFuel
            val reason = when {
                !inBounds -> "OUTSIDE CITY"
                !canAfford -> "NEED ${blueprint.flatCostScrap}S / ${blueprint.costFuel}F"
                else -> "RELEASE TO STRIKE"
            }
            return DragPlacementPreview(blueprint, normX, normY, 0f, inBounds && canAfford, reason)
        }

        val check = container.roadPathfinder.validateOffRoadBuildingPlacement(
            normX = normX,
            normY = normY,
            blueprint = blueprint,
            sector = sector,
            buildings = state.buildings,
            units = state.units,
            maxBuildingSlots = state.maxBuildingSlots
        )
        val sx = check.snappedX ?: normX
        val sy = check.snappedY ?: normY

        if (!FogOfWarEngine.isExplored(state.fogGrid, sx, sy)) {
            return DragPlacementPreview(blueprint, sx, sy, check.snappedAngleRad, false, "UNEXPLORED FOG")
        }
        if (!check.valid) {
            return DragPlacementPreview(blueprint, sx, sy, check.snappedAngleRad, false, check.reason)
        }
        if (state.scrap < blueprint.flatCostScrap) {
            return DragPlacementPreview(blueprint, sx, sy, check.snappedAngleRad, false, "NEED ${blueprint.flatCostScrap} SCRAP")
        }
        if (state.fuel < blueprint.costFuel) {
            return DragPlacementPreview(blueprint, sx, sy, check.snappedAngleRad, false, "NEED ${blueprint.costFuel} FUEL")
        }
        return DragPlacementPreview(blueprint, sx, sy, check.snappedAngleRad, true, "DROP TO BUILD")
    }

    /**
     * Places a dragged blueprint at (normX, normY) when released onto a valid map location.
     */
    fun tryPlaceBlueprintAt(
        bp: DeployableBlueprint,
        normX: Float,
        normY: Float
    ): Boolean {
        val state = _uiState.value
        val sector = state.activeSector ?: return false
        _uiState.update { it.copy(selectedBlueprint = bp, touchActionMode = AndroidTouchActionMode.BUILD_OR_INSPECT) }
        if (bp == DeployableBlueprint.ORBITAL_AIRSTRIKE) {
            if (state.scrap < bp.flatCostScrap || state.fuel < bp.costFuel) {
                postAlert("NEED ${bp.flatCostScrap} SCRAP & ${bp.costFuel} FUEL FOR AIRSTRIKE")
                container.soundEngine.play(SfxCue.ALERT_WARN, 0.45f)
                return false
            }
            val blastNormRadius = bp.splashRadiusNorm.takeIf { it > 0f } ?: bp.rangeNorm()
            val dmgBoost = damageMultiplier(state.wallet, state.districts)
            val salvageBoost = salvageMultiplier(state.wallet, state.districts)
            var kills = 0
            var killScrap = 0
            var bonusFuel = 0
            var bonusGems = 0
            var liberatedBanner: String? = null
            val fxList = mutableListOf(
                VisualExplosion(
                    id = nextEntityId++,
                    normX = normX,
                    normY = normY,
                    maxRadiusNorm = blastNormRadius,
                    durationSec = 0.55f,
                    colorArgb = 0xFFF97316L
                )
            )
            val popList = mutableListOf<FloatingPopup>()
            val surviving = state.zombies.mapNotNull { z ->
                val dNorm = hypot(z.normX - normX, z.normY - normY)
                if (dNorm <= blastNormRadius) {
                    val rem = z.hp - bp.baseDamage * dmgBoost
                    if (rem <= 0f) {
                        kills++
                        killScrap += (z.scrapReward * salvageBoost).roundToInt()
                        null
                    } else z.copy(hp = rem)
                } else z
            }
            val updatedDistricts = state.districts.map { d ->
                if (!d.liberated && !d.hive.destroyed && hypot(d.hive.normX - normX, d.hive.normY - normY) <= blastNormRadius) {
                    val remHp = d.hive.hp - bp.baseDamage * dmgBoost
                    if (remHp <= 0f) {
                        killScrap += 150
                        bonusFuel += 35
                        bonusGems += 25
                        liberatedBanner = "LIBERATED ${d.name.uppercase()}! (${d.bonusType.shortBadge})"
                        fxList.add(VisualExplosion(nextEntityId++, d.hive.normX, d.hive.normY, 0.16f, durationSec = 0.72f, colorArgb = 0xFF22C55EL))
                        popList.add(FloatingPopup(nextEntityId++, d.hive.normX, d.hive.normY, "★ LIBERATED!", 0xFF22C55EL))
                        container.soundEngine.play(SfxCue.DISTRICT_LIBERATED, 0.9f)
                        d.copy(liberated = true, hive = d.hive.copy(hp = 0f, destroyed = true))
                    } else {
                        d.copy(hive = d.hive.copy(hp = remHp))
                    }
                } else d
            }
            val updatedZombieBases = state.zombieBases.map { zb ->
                if (!zb.destroyed && hypot(zb.normX - normX, zb.normY - normY) <= blastNormRadius) {
                    val remHp = zb.hp - bp.baseDamage * dmgBoost
                    if (remHp <= 0f) {
                        killScrap += 130
                        bonusFuel += 30
                        bonusGems += 10
                        liberatedBanner = liberatedBanner ?: "ZOMBIE BASE CLEARED: ${zb.name.uppercase()} (+130S)"
                        fxList.add(VisualExplosion(nextEntityId++, zb.normX, zb.normY, 0.06f, durationSec = 0.55f, colorArgb = 0xFF22C55EL))
                        popList.add(FloatingPopup(nextEntityId++, zb.normX, zb.normY, "BASE CLEARED!", 0xFF22C55EL))
                        zb.copy(hp = 0f, destroyed = true)
                    } else {
                        zb.copy(hp = remHp)
                    }
                } else zb
            }
            if (killScrap > 0) {
                popList.add(FloatingPopup(nextEntityId++, normX, normY, "+${killScrap}S", 0xFFF59E0BL))
            }
            container.soundEngine.play(SfxCue.MORTAR_BOOM, 0.85f)
            val nextWallet = if (bonusGems > 0) state.wallet.copy(gems = state.wallet.gems + bonusGems) else state.wallet
            if (bonusGems > 0) persistWalletSnapshot(nextWallet)
            _uiState.update {
                it.copy(
                    scrap = it.scrap - bp.flatCostScrap + killScrap,
                    fuel = it.fuel - bp.costFuel + bonusFuel,
                    wallet = nextWallet,
                    gemsEarnedThisRun = it.gemsEarnedThisRun + bonusGems,
                    screenShake = 1.0f,
                    zombies = surviving,
                    districts = updatedDistricts,
                    zombieBases = updatedZombieBases,
                    explosions = (it.explosions + fxList).takeLast(45),
                    floatingPopups = (it.floatingPopups + popList).takeLast(24),
                    zombiesEliminated = it.zombiesEliminated + kills,
                    runScore = it.runScore + kills * 25 + (if (liberatedBanner != null) 350 else 0),
                    bannerAlert = liberatedBanner ?: "ORBITAL NAPALM STRIKE · $kills ELIMINATED"
                )
            }
            alertTimerSec = 2.8f
            return true
        }

        val check = container.roadPathfinder.validateOffRoadBuildingPlacement(
            normX = normX,
            normY = normY,
            blueprint = bp,
            sector = sector,
            buildings = state.buildings,
            units = state.units,
            maxBuildingSlots = state.maxBuildingSlots
        )
        if (!FogOfWarEngine.isExplored(state.fogGrid, normX, normY)) {
            postAlert("SCOUT THIS AREA FIRST — UNEXPLORED FOG!")
            container.soundEngine.play(SfxCue.ALERT_WARN, 0.35f)
            return false
        }
        if (!check.valid) {
            postAlert(check.reason)
            container.soundEngine.play(SfxCue.ALERT_WARN, 0.35f)
            return false
        }

        if (state.scrap < bp.flatCostScrap) {
            postAlert("NEED ${bp.flatCostScrap} SCRAP")
            container.soundEngine.play(SfxCue.ALERT_WARN, 0.35f)
            return false
        }
        if (state.fuel < bp.costFuel) {
            postAlert("NEED ${bp.costFuel} FUEL")
            container.soundEngine.play(SfxCue.ALERT_WARN, 0.35f)
            return false
        }

        val placeX = check.snappedX ?: normX
        val placeY = check.snappedY ?: normY
        val armorHpMult = if (TechResearchId.REACTIVE_ARMOR in state.completedTechs) 1.30f else 1.0f
        val newBuilding = DefenseBuilding(
            id = nextEntityId++,
            blueprint = bp,
            normX = placeX,
            normY = placeY,
            roadAngleRad = check.snappedAngleRad,
            hp = bp.baseHp * armorHpMult,
            maxHp = bp.baseHp * armorHpMult
        )
        val updatedBuildings = state.buildings + newBuilding
        val ctrl = container.roadPathfinder.calculateMapControlPercentage(updatedBuildings, state.primaryHqHp > 0f)
        val evalNodes = container.roadPathfinder.evaluateResourceNodes(state.resourceNodes, ctrl.squareHqZones, updatedBuildings)
        val power = container.roadPathfinder.computePowerGrid(updatedBuildings, evalNodes, state.districts)
        val (supUsed, supCap) = container.roadPathfinder.computeUnitSupply(updatedBuildings, state.units, state.districts)
        val blendedPct = computeCityConquestPercent(ctrl.playerPercent, state.districts)

        // Dynamically reroute living zombies along real streets when a Barricade/Checkpoint is placed!
        val graph = ensureStreetGraph(sector)
        val reroutedZombies = if (bp == DeployableBlueprint.ROAD_BARRICADE || bp == DeployableBlueprint.ROAD_CHECKPOINT) {
            state.zombies.map { z ->
                val newPath = StreetGraphPathfinder.findStreetPath(
                    graph = graph,
                    startX = z.normX,
                    startY = z.normY,
                    targetX = 0.5f,
                    targetY = 0.5f,
                    barricades = updatedBuildings,
                    avoidBarricades = true
                )
                z.copy(streetPath = newPath, streetPathIndex = 0)
            }
        } else {
            state.zombies
        }

        container.soundEngine.play(SfxCue.BUILD_PLACE, 0.55f)
        _uiState.update {
            it.copy(
                scrap = it.scrap - bp.flatCostScrap,
                fuel = it.fuel - bp.costFuel,
                buildings = updatedBuildings,
                zombies = reroutedZombies,
                resourceNodes = evalNodes,
                powerGrid = power,
                unitSupplyUsed = supUsed,
                unitSupplyCap = supCap,
                selectedBuildingId = newBuilding.id,
                playerControlPercent = blendedPct,
                zombieControlPercent = max(0, 100 - blendedPct),
                hqCount = ctrl.hqCount,
                squareHqZones = ctrl.squareHqZones,
                maxBuildingSlots = computeMaxSlots(state.wallet, ctrl.hqCount),
                bannerAlert = if (power.isLowPower) "LOW POWER (${power.consumed}/${power.produced}) · BUILD GENERATOR" else it.bannerAlert
            )
        }
        if (power.isLowPower) {
            alertTimerSec = 3.0f
            container.soundEngine.play(SfxCue.ALERT_WARN, 0.45f)
        }
        return true
    }

    fun orderUnitsAlongRealRoads(normX: Float, normY: Float): Boolean {
        return orderUnitsWithOrder(
            normX = normX,
            normY = normY,
            orderType = _uiState.value.activeUnitOrderMode,
            fallbackToAllIfNoneSelected = true
        )
    }

    fun orderUnitsWithOrder(
        normX: Float,
        normY: Float,
        orderType: UnitOrderType,
        focusHiveId: String? = null,
        focusZombieId: Long? = null,
        fallbackToAllIfNoneSelected: Boolean = false
    ): Boolean {
        val state = _uiState.value
        val sector = state.activeSector ?: return false
        if (state.units.isEmpty()) {
            postAlert("NO ACTIVE UNITS — BUILD BARRACKS OR TANK PLANT FIRST")
            return false
        }

        val hasSelection = state.units.any { it.selected }
        if (!hasSelection && !fallbackToAllIfNoneSelected) {
            postAlert("SELECT A UNIT OR GROUP FIRST")
            return false
        }

        val graph = ensureStreetGraph(sector)
        val snapped = container.roadPathfinder.projectPointToNearestRoad(normX, normY, sector.roads)
        val orderedCount = if (hasSelection) state.units.count { it.selected } else state.units.size
        var selIdx = 0
        val updatedUnits = state.units.map { u ->
            val shouldCommand = if (hasSelection) u.selected else true
            if (!shouldCommand) {
                u
            } else {
                val angle = (selIdx.toDouble() / max(1, orderedCount)) * Math.PI * 2.0
                selIdx++
                val spread = if (orderedCount > 1) 0.014f else 0f
                // Allow scouts/units to explore slightly off-highway into fog if player tapped far from a highway
                val destBaseX = if (snapped.distance <= 0.09f) snapped.x else normX.coerceIn(0.04f, 0.96f)
                val destBaseY = if (snapped.distance <= 0.09f) snapped.y else normY.coerceIn(0.04f, 0.96f)
                val destX = (destBaseX + (cos(angle) * spread).toFloat()).coerceIn(0.03f, 0.97f)
                val destY = (destBaseY + (sin(angle) * spread).toFloat()).coerceIn(0.03f, 0.97f)
                val basePath = StreetGraphPathfinder.findStreetPath(
                    graph = graph,
                    startX = u.normX,
                    startY = u.normY,
                    targetX = destX,
                    targetY = destY
                )
                val streetPath = if (hypot((basePath.lastOrNull()?.x ?: destX) - destX, (basePath.lastOrNull()?.y ?: destY) - destY) > 0.025f) {
                    basePath + com.sectorzero.citydefense.domain.model.GeoPoint(destX, destY)
                } else {
                    basePath
                }
                val finalPt = streetPath.lastOrNull()
                u.copy(
                    selected = true,
                    orderType = orderType,
                    roadPath = streetPath,
                    roadPathIndex = 0,
                    rallyX = finalPt?.x ?: destX,
                    rallyY = finalPt?.y ?: destY,
                    patrolOriginX = if (orderType == UnitOrderType.PATROL) u.normX else null,
                    patrolOriginY = if (orderType == UnitOrderType.PATROL) u.normY else null,
                    patrolHeadingToTarget = true,
                    focusHiveId = focusHiveId,
                    focusZombieId = focusZombieId
                )
            }
        }

        container.soundEngine.play(SfxCue.UNIT_ORDER, 0.55f)
        alertTimerSec = 2.3f
        val orderLabel = when (orderType) {
            UnitOrderType.PATROL -> "PATROLLING"
            UnitOrderType.FOCUS_TARGET -> "FOCUS FIRE"
            UnitOrderType.MOVE -> "MOVING"
            UnitOrderType.HOLD -> "HOLDING"
            UnitOrderType.ATTACK_MOVE -> "ATTACK-MOVE"
        }
        _uiState.update {
            it.copy(
                units = updatedUnits,
                rallyPointNormX = destPoint(snapped.x, snapped.y, normX, normY, snapped.distance).first,
                rallyPointNormY = destPoint(snapped.x, snapped.y, normX, normY, snapped.distance).second,
                bannerAlert = "$orderLabel: $orderedCount UNIT${if (orderedCount == 1) "" else "S"}"
            )
        }
        return true
    }

    private fun destPoint(sx: Float, sy: Float, nx: Float, ny: Float, dist: Float): Pair<Float, Float> {
        return if (dist <= 0.09f) Pair(sx, sy) else Pair(nx.coerceIn(0.04f, 0.96f), ny.coerceIn(0.04f, 0.96f))
    }

    fun trainUnit(unitType: TrainableUnitType): Boolean {
        val state = _uiState.value
        val producers = state.buildings.filter {
            it.blueprint == unitType.requiredBuilding && it.buildProgress >= 1f && it.hp > 0f
        }
        if (producers.isEmpty()) {
            postAlert("LOCKED — BUILD ${unitType.requiredBuilding.displayName.uppercase()} FIRST")
            return false
        }
        if (unitType.requiresTechLab && !state.hasTechLab) {
            postAlert("LOCKED — BUILD TECH LAB TO UNLOCK ${unitType.displayName.uppercase()}")
            return false
        }
        if (state.productionQueue.size >= 6) {
            postAlert("PRODUCTION QUEUE FULL (MAX 6)")
            container.soundEngine.play(SfxCue.ALERT_WARN, 0.35f)
            return false
        }
        val effectiveUsedSupply = state.unitSupplyUsed + state.queuedSupplyTotal
        if (effectiveUsedSupply + unitType.supplyCost > state.unitSupplyCap) {
            postAlert("SUPPLY CAP FULL ($effectiveUsedSupply/${state.unitSupplyCap}) · BUILD BARRACKS / HQ")
            container.soundEngine.play(SfxCue.ALERT_WARN, 0.4f)
            return false
        }
        if (state.scrap < unitType.costScrap) {
            postAlert("NEED ${unitType.costScrap} SCRAP")
            return false
        }
        if (state.fuel < unitType.costFuel) {
            postAlert("NEED ${unitType.costFuel} FUEL")
            return false
        }

        // Load-balance across operational Barracks / Tank Plants
        val producer = producers.minByOrNull { p -> state.productionQueue.count { it.producerBuildingId == p.id } }
            ?: producers.first()
        val item = ProductionQueueItem(
            id = nextEntityId++,
            unitType = unitType,
            producerBuildingId = producer.id,
            remainingSec = unitType.buildTimeSec,
            totalSec = unitType.buildTimeSec
        )
        container.soundEngine.play(SfxCue.UNIT_ORDER, 0.45f)
        alertTimerSec = 2.0f
        _uiState.update {
            it.copy(
                scrap = it.scrap - unitType.costScrap,
                fuel = it.fuel - unitType.costFuel,
                productionQueue = it.productionQueue + item,
                bannerAlert = "TRAINING ${unitType.displayName.uppercase()} (${unitType.buildTimeSec}s)"
            )
        }
        return true
    }

    fun getSelectedBuildingRepairCost(): Int {
        val target = _uiState.value.selectedBuilding ?: return 0
        if (target.hp >= target.maxHp) return 0
        val missingRatio = ((target.maxHp - target.hp) / target.maxHp.coerceAtLeast(1f)).coerceIn(0f, 1f)
        return max(15, (missingRatio * target.blueprint.flatCostScrap * 0.45f).roundToInt())
    }

    fun repairSelectedBuilding() {
        val state = _uiState.value
        val target = state.selectedBuilding ?: return
        val cost = getSelectedBuildingRepairCost()
        if (cost <= 0) return
        if (state.scrap < cost) {
            postAlert("NEED $cost SCRAP TO REPAIR")
            return
        }
        val updated = state.buildings.map {
            if (it.id == target.id) it.copy(hp = it.maxHp) else it
        }
        container.soundEngine.play(SfxCue.BUILD_PLACE, 0.45f)
        _uiState.update {
            it.copy(
                scrap = it.scrap - cost,
                buildings = updated,
                bannerAlert = "${target.blueprint.displayName.uppercase()} REPAIRED"
            )
        }
        alertTimerSec = 2.0f
    }

    fun upgradeSelectedBuilding() {
        val state = _uiState.value
        val target = state.selectedBuilding ?: return
        if (target.level >= 5) {
            postAlert("MAX LEVEL REACHED")
            return
        }
        if (state.scrap < target.upgradeCostScrap) {
            postAlert("NEED ${target.upgradeCostScrap} SCRAP TO UPGRADE")
            return
        }

        val nextLevel = target.level + 1
        val nextMaxHp = target.blueprint.baseHp * (1f + (nextLevel - 1) * 0.35f)
        val updated = state.buildings.map {
            if (it.id == target.id) {
                it.copy(level = nextLevel, maxHp = nextMaxHp, hp = nextMaxHp, heat = 0f, overheated = false)
            } else it
        }
        val ctrl = container.roadPathfinder.calculateMapControlPercentage(updated, state.primaryHqHp > 0f)
        val evalNodes = container.roadPathfinder.evaluateResourceNodes(state.resourceNodes, ctrl.squareHqZones, updated)
        val power = container.roadPathfinder.computePowerGrid(updated, evalNodes, state.districts)
        val blendedPct = computeCityConquestPercent(ctrl.playerPercent, state.districts)
        container.soundEngine.play(SfxCue.BUILD_PLACE, 0.55f)
        _uiState.update {
            it.copy(
                scrap = it.scrap - target.upgradeCostScrap,
                buildings = updated,
                resourceNodes = evalNodes,
                powerGrid = power,
                playerControlPercent = blendedPct,
                zombieControlPercent = max(0, 100 - blendedPct),
                hqCount = ctrl.hqCount,
                squareHqZones = ctrl.squareHqZones,
                maxBuildingSlots = computeMaxSlots(state.wallet, ctrl.hqCount)
            )
        }
    }

    fun salvageSelectedBuilding() {
        val state = _uiState.value
        val target = state.selectedBuilding ?: return
        val refund = (target.blueprint.flatCostScrap * 0.6f * target.level).roundToInt()
        val updated = state.buildings.filterNot { it.id == target.id }
        val ctrl = container.roadPathfinder.calculateMapControlPercentage(updated, state.primaryHqHp > 0f)
        val evalNodes = container.roadPathfinder.evaluateResourceNodes(state.resourceNodes, ctrl.squareHqZones, updated)
        val power = container.roadPathfinder.computePowerGrid(updated, evalNodes, state.districts)
        val (supUsed, supCap) = container.roadPathfinder.computeUnitSupply(updated, state.units, state.districts)
        val blendedPct = computeCityConquestPercent(ctrl.playerPercent, state.districts)
        _uiState.update {
            it.copy(
                scrap = it.scrap + refund,
                buildings = updated,
                resourceNodes = evalNodes,
                powerGrid = power,
                unitSupplyUsed = supUsed,
                unitSupplyCap = supCap,
                selectedBuildingId = null,
                playerControlPercent = blendedPct,
                zombieControlPercent = max(0, 100 - blendedPct),
                hqCount = ctrl.hqCount,
                squareHqZones = ctrl.squareHqZones,
                maxBuildingSlots = computeMaxSlots(state.wallet, ctrl.hqCount)
            )
        }
    }

    fun claimSupplyPack(pack: StoreSupplyPack) {
        viewModelScope.launch {
            val nextWallet = _uiState.value.wallet.copy(gems = _uiState.value.wallet.gems + pack.gemsReward)
            container.economyRepository.saveCommanderWallet(nextWallet)
            _uiState.update {
                it.copy(
                    scrap = it.scrap + pack.scrapReward,
                    fuel = it.fuel + (pack.scrapReward / 8),
                    wallet = nextWallet,
                    bannerAlert = "+${pack.scrapReward} SCRAP · +${pack.gemsReward} GEMS"
                )
            }
            alertTimerSec = 2.4f
        }
    }

    fun purchasePermanentUpgrade(upgradeId: String) {
        val state = _uiState.value
        val target = state.wallet.upgrades.firstOrNull { it.id == upgradeId } ?: return
        val scrapCost = target.nextScrapCost()
        val gemsCost = target.nextGemsCost()
        if (target.level >= target.maxLevel) {
            postAlert("UPGRADE MAXED OUT")
            return
        }
        if (state.scrap < scrapCost || state.wallet.gems < gemsCost) {
            postAlert("NEED $scrapCost SCRAP & $gemsCost GEMS")
            return
        }

        viewModelScope.launch {
            val updatedUpgrades = state.wallet.upgrades.map {
                if (it.id == upgradeId) it.copy(level = it.level + 1) else it
            }
            val nextWallet = state.wallet.copy(
                gems = state.wallet.gems - gemsCost,
                upgrades = updatedUpgrades
            )
            container.economyRepository.saveCommanderWallet(nextWallet)
            _uiState.update {
                it.copy(
                    scrap = it.scrap - scrapCost,
                    wallet = nextWallet,
                    maxBuildingSlots = computeMaxSlots(nextWallet, it.hqCount),
                    bannerAlert = "${target.name.uppercase()} LV.${target.level + 1}"
                )
            }
            alertTimerSec = 2.5f
        }
    }

    private fun persistWalletSnapshot(wallet: CommanderWallet) {
        viewModelScope.launch {
            container.economyRepository.saveCommanderWallet(wallet)
        }
    }

    private fun postAlert(message: String) {
        alertTimerSec = 2.8f
        _uiState.update { it.copy(bannerAlert = message) }
    }

    private fun stepSimulationTick(dt: Float) {
        val state = _uiState.value
        val sector = state.activeSector ?: return
        val graph = ensureStreetGraph(sector)

        var nextAlert = state.bannerAlert
        if (alertTimerSec > 0f) {
            alertTimerSec = max(0f, alertTimerSec - dt)
            if (alertTimerSec == 0f) nextAlert = null
        }

        var scrapEarned = 0
        var fuelEarned = 0
        var gemsEarned = 0
        var killsThisTick = 0
        var bonusScoreThisTick = 0
        var nextShake = max(0f, state.screenShake - dt * 2.4f)
        var baseHp = state.primaryHqHp
        var wave = state.waveNumber

        val zombiesMutable = state.zombies.toMutableList()
        val buildingsMutable = state.buildings.toMutableList()
        val unitsMutable = state.units.toMutableList()
        val districtsMutable = state.districts.toMutableList()
        val zombieBasesMutable = state.zombieBases.toMutableList()
        val nextRadarSweeps = state.radarSweeps.mapNotNull { rs ->
            val rem = rs.secondsRemaining - dt
            if (rem <= 0f) null else rs.copy(secondsRemaining = rem)
        }
        val nextRadarCd = max(0f, state.radarScanCooldownSec - dt)
        val nextEmpCd = max(0f, state.empPulseCooldownSec - dt)
        var nextUnderAttack = state.underAttackAlert?.let { ua ->
            val rem = ua.secondsRemaining - dt
            if (rem <= 0f) null else ua.copy(secondsRemaining = rem)
        }
        fun reportUnderAttack(x: Float, y: Float, label: String) {
            if (nextUnderAttack == null || nextUnderAttack!!.secondsRemaining < 5.2f) {
                nextUnderAttack = UnderAttackAlert(x, y, label, 7f)
            }
        }
        var nextCompletedTechs = state.completedTechs
        var nextActiveResearch = state.activeResearch
        if (nextActiveResearch != null) {
            val rem = nextActiveResearch.remainingSec - dt
            if (rem <= 0f) {
                val finished = nextActiveResearch.tech
                nextCompletedTechs = nextCompletedTechs + finished
                nextActiveResearch = null
                nextAlert = "RESEARCH COMPLETE: ${finished.title.uppercase()} (${finished.shortLabel})!"
                alertTimerSec = 3.8f
                container.soundEngine.play(SfxCue.TECH_COMPLETE, 0.85f)
                if (finished == TechResearchId.REACTIVE_ARMOR) {
                    for (i in buildingsMutable.indices) {
                        val b = buildingsMutable[i]
                        buildingsMutable[i] = b.copy(maxHp = b.maxHp * 1.30f, hp = min(b.maxHp * 1.30f, b.hp * 1.30f))
                    }
                    for (i in unitsMutable.indices) {
                        val u = unitsMutable[i]
                        unitsMutable[i] = u.copy(maxHp = u.maxHp * 1.30f, hp = min(u.maxHp * 1.30f, u.hp * 1.30f))
                    }
                }
            } else {
                nextActiveResearch = nextActiveResearch.copy(remainingSec = rem)
            }
        }
        val eventsMutable = state.mapEvents.mapNotNull { ev ->
            val rem = ev.secondsRemaining - dt
            if (rem <= 0f) null else ev.copy(secondsRemaining = rem)
        }.toMutableList()
        val newProjectiles = state.projectiles.mapNotNull { p ->
            val nextP = p.progress + dt / p.durationSec.coerceAtLeast(0.04f)
            if (nextP >= 1f) null else p.copy(progress = nextP)
        }.toMutableList()
        val newExplosions = state.explosions.mapNotNull { e ->
            val nextE = e.progress + dt / e.durationSec.coerceAtLeast(0.08f)
            if (nextE >= 1f) null else e.copy(progress = nextE)
        }.toMutableList()
        val newPopups = state.floatingPopups.mapNotNull { fp ->
            val nextP = fp.progress + dt / fp.durationSec.coerceAtLeast(0.3f)
            if (nextP >= 1f) null else fp.copy(progress = nextP)
        }.toMutableList()

        fun addPopup(x: Float, y: Float, text: String, color: Long) {
            if (newPopups.size < 28) {
                newPopups.add(FloatingPopup(nextEntityId++, x, y, text, color))
            }
        }

        // 0A. Advance Day / Night Cycle
        var nextDayNight = state.dayNight.copy(phaseElapsedSec = state.dayNight.phaseElapsedSec + dt)
        if (nextDayNight.phaseElapsedSec >= nextDayNight.phaseDurationSec) {
            if (nextDayNight.phase == DayNightPhase.DAY) {
                nextDayNight = DayNightState(
                    dayNumber = nextDayNight.dayNumber,
                    phase = DayNightPhase.NIGHT,
                    phaseElapsedSec = 0f,
                    phaseDurationSec = DayNightState.NIGHT_DURATION_SEC
                )
                nextAlert = "BLOOD MOON NIGHT ${nextDayNight.dayNumber}: HORDE SURGE!"
                alertTimerSec = 3.5f
                nextShake = max(nextShake, 0.45f)
                container.soundEngine.play(SfxCue.BOSS_HORN, 0.78f)
            } else {
                val nextDay = nextDayNight.dayNumber + 1
                nextDayNight = DayNightState(
                    dayNumber = nextDay,
                    phase = DayNightPhase.DAY,
                    phaseElapsedSec = 0f,
                    phaseDurationSec = DayNightState.DAY_DURATION_SEC
                )
                scrapEarned += 100
                fuelEarned += 22
                gemsEarned += 12
                nextAlert = "DAWN OF DAY $nextDay · +100 SCRAP · +22 FUEL"
                alertTimerSec = 3.5f
                container.soundEngine.play(SfxCue.BUILD_PLACE, 0.6f)
            }
        }
        val isNight = nextDayNight.phase == DayNightPhase.NIGHT

        val dmgMult = damageMultiplier(state.wallet, districtsMutable, nextCompletedTechs)
        val salvageMult = salvageMultiplier(state.wallet, districtsMutable)
        val fortLvl = upgradeLevel(state.wallet, "base_fortification")
        val hasFieldMedic = districtsMutable.any { it.liberated && it.bonusType == DistrictBonusType.FIELD_MEDIC }
        val hasFuelSurge = districtsMutable.any { it.liberated && it.bonusType == DistrictBonusType.FUEL_SURGE }

        if (hasFieldMedic) {
            val heal = 8f * dt
            for (i in unitsMutable.indices) {
                val u = unitsMutable[i]
                if (u.hp > 0f && u.hp < u.maxHp) unitsMutable[i] = u.copy(hp = min(u.maxHp, u.hp + heal))
            }
            for (i in buildingsMutable.indices) {
                val b = buildingsMutable[i]
                if (b.hp > 0f && b.buildProgress >= 1f && b.hp < b.maxHp) buildingsMutable[i] = b.copy(hp = min(b.maxHp, b.hp + heal))
            }
        }

        // 0B. Dynamic Map Events (Helicopter Supply Drops & Survivor SOS Rescues on Real Streets!)
        eventSpawnTimerSec -= dt
        if (eventSpawnTimerSec <= 0f && eventsMutable.size < 2 && graph.nodes.isNotEmpty()) {
            eventSpawnTimerSec = 26f
            val candidateNodes = graph.nodes.filter {
                val d = hypot(it.x - 0.5f, it.y - 0.5f)
                d in 0.22f..0.44f
            }
            val chosen = (if (candidateNodes.isNotEmpty()) candidateNodes else graph.nodes).random(Random)
            val evType = if (Random.nextFloat() < 0.58f) MapEventType.HELICOPTER_SUPPLY_DROP else MapEventType.SURVIVOR_SOS
            eventsMutable.add(
                MapEventEntity(
                    id = nextEntityId++,
                    type = evType,
                    normX = chosen.x,
                    normY = chosen.y,
                    secondsRemaining = 32f,
                    maxSeconds = 32f
                )
            )
            nextAlert = if (evType == MapEventType.HELICOPTER_SUPPLY_DROP) {
                "SUPPLY DROP LANDED! TAP CRATE TO SEND SQUADS (+240S +45F)"
            } else {
                "SURVIVOR SOS DETECTED! TAP BLUE BEACON TO RESCUE FREE SQUAD!"
            }
            alertTimerSec = 3.8f
            container.soundEngine.play(SfxCue.UNIT_ORDER, 0.65f)
        }

        // Check if any player unit reached a Supply Drop or Survivor SOS event!
        for (evIdx in eventsMutable.indices.reversed()) {
            val ev = eventsMutable[evIdx]
            val claimed = unitsMutable.any { u -> u.hp > 0f && hypot(u.normX - ev.normX, u.normY - ev.normY) <= 0.065f }
            if (claimed) {
                eventsMutable.removeAt(evIdx)
                if (ev.type == MapEventType.HELICOPTER_SUPPLY_DROP) {
                    scrapEarned += 240
                    fuelEarned += 45
                    gemsEarned += 15
                    bonusScoreThisTick += 200
                    addPopup(ev.normX, ev.normY, "+240S +45F!", 0xFFF59E0BL)
                    newExplosions.add(VisualExplosion(nextEntityId++, ev.normX, ev.normY, 0.08f, durationSec = 0.45f, colorArgb = 0xFFF59E0BL))
                    nextAlert = "SUPPLY DROP SECURED: +240 SCRAP · +45 FUEL · +15 GEMS!"
                } else {
                    scrapEarned += 80
                    bonusScoreThisTick += 180
                    val hp = 190f * troopHpMultiplier(state.wallet)
                    val path = StreetGraphPathfinder.findStreetPath(graph, ev.normX, ev.normY, state.rallyPointNormX, state.rallyPointNormY)
                    unitsMutable.add(
                        MilitaryUnit(
                            id = nextEntityId++,
                            unitType = TrainableUnitType.RIFLE_SOLDIER,
                            ownerBuildingId = null,
                            selected = true,
                            normX = ev.normX,
                            normY = ev.normY,
                            rallyX = state.rallyPointNormX,
                            rallyY = state.rallyPointNormY,
                            roadPath = path,
                            hp = hp,
                            maxHp = hp,
                            rangePx = 128f,
                            damage = 18f,
                            fireRatePerSec = 2.6f,
                            speedNormPerSec = 0.034f * troopSpeedMultiplier(state.wallet, districtsMutable)
                        )
                    )
                    addPopup(ev.normX, ev.normY, "SQUAD RESCUED!", 0xFF38BDF8L)
                    newExplosions.add(VisualExplosion(nextEntityId++, ev.normX, ev.normY, 0.08f, durationSec = 0.45f, colorArgb = 0xFF38BDF8L))
                    nextAlert = "SURVIVORS RESCUED! +1 FREE RIFLE SQUAD · +80 SCRAP"
                }
                alertTimerSec = 3.5f
                container.soundEngine.play(SfxCue.BUILD_PLACE, 0.7f)
            }
        }

        val prevNodes = state.resourceNodes
        val currCtrlPre = container.roadPathfinder.calculateMapControlPercentage(buildingsMutable, baseHp > 0f)
        val evalNodes = container.roadPathfinder.evaluateResourceNodes(prevNodes, currCtrlPre.squareHqZones, buildingsMutable)
        val newlyCaptured = evalNodes.firstOrNull { n ->
            n.captured && prevNodes.none { it.id == n.id && it.captured }
        }
        if (newlyCaptured != null) {
            nextAlert = "CAPTURED ${newlyCaptured.label.uppercase()} (${newlyCaptured.type.shortLabel})"
            alertTimerSec = 3.2f
            container.soundEngine.play(SfxCue.BUILD_PLACE, 0.65f)
        }

        val powerGrid = container.roadPathfinder.computePowerGrid(buildingsMutable, evalNodes, districtsMutable)
        val hasTechLab = buildingsMutable.any {
            it.blueprint == DeployableBlueprint.TECH_LAB && it.buildProgress >= 1f && it.hp > 0f
        }
        val techFireBoost = (if (hasTechLab) 1.15f else 1.0f) *
            (if (TechResearchId.AUTO_RELOADERS in nextCompletedTechs) 1.22f else 1.0f)
        val effectiveFireMult = powerGrid.efficiencyMultiplier * techFireBoost
        val trainSpeedMult = (if (powerGrid.isLowPower) 0.65f else 1.0f) *
            (if (TechResearchId.AUTO_RELOADERS in nextCompletedTechs) 1.35f else 1.0f)

        // 0B-2. Advance RTS Unit Production Queue (per producer building + auto-refund if producer lost!)
        val nextQueue = mutableListOf<ProductionQueueItem>()
        val activeProducerProgressed = mutableSetOf<Long>()
        val hpMultNow = troopHpMultiplier(state.wallet, nextCompletedTechs)
        val spdMultNow = troopSpeedMultiplier(state.wallet, districtsMutable)
        for (qItem in state.productionQueue) {
            val producer = buildingsMutable.firstOrNull { it.id == qItem.producerBuildingId && it.hp > 0f }
            if (producer == null) {
                scrapEarned += qItem.unitType.costScrap
                fuelEarned += qItem.unitType.costFuel
                continue
            }
            if (producer.id !in activeProducerProgressed) {
                activeProducerProgressed.add(producer.id)
                val rem = qItem.remainingSec - dt * trainSpeedMult
                if (rem <= 0f) {
                    val roadExit = container.roadPathfinder.projectPointToNearestRoad(producer.normX, producer.normY, sector.roads)
                    val targetRallyX = producer.customRallyX ?: state.rallyPointNormX
                    val targetRallyY = producer.customRallyY ?: state.rallyPointNormY
                    val streetPath = StreetGraphPathfinder.findStreetPath(graph, roadExit.x, roadExit.y, targetRallyX, targetRallyY)
                    val dest = streetPath.lastOrNull()
                    val (baseHp, baseDmg, rangePx, fireRate, speed) = unitBaseStats(qItem.unitType)
                    val uHp = baseHp * hpMultNow
                    val uDmg = baseDmg * dmgMult
                    unitsMutable.add(
                        MilitaryUnit(
                            id = nextEntityId++,
                            unitType = qItem.unitType,
                            ownerBuildingId = producer.id,
                            selected = unitsMutable.none { it.selected },
                            normX = roadExit.x,
                            normY = roadExit.y,
                            rallyX = dest?.x ?: targetRallyX,
                            rallyY = dest?.y ?: targetRallyY,
                            roadPath = streetPath,
                            roadPathIndex = 0,
                            hp = uHp,
                            maxHp = uHp,
                            rangePx = rangePx,
                            damage = uDmg,
                            fireRatePerSec = fireRate,
                            speedNormPerSec = speed * spdMultNow,
                            headingRad = atan2(roadExit.y - producer.normY, roadExit.x - producer.normX)
                        )
                    )
                    addPopup(roadExit.x, roadExit.y, "${qItem.unitType.displayName.uppercase()} READY!", 0xFF34D399L)
                    container.soundEngine.play(SfxCue.UNIT_ORDER, 0.55f)
                } else {
                    nextQueue.add(qItem.copy(remainingSec = rem))
                }
            } else {
                nextQueue.add(qItem)
            }
        }

        // 0C. Passive Income
        var nodeScrapRate = 0f
        var fuelRate = 1.5f + if (hasFuelSurge) 3.5f else 0f
        for (node in evalNodes) {
            if (!node.captured) continue
            val mult = if (node.boostedByRefinery) 2.0f else 1.0f
            when (node.type) {
                ResourceNodeType.SCRAPYARD -> nodeScrapRate += node.type.baseYieldPerSec * mult * salvageMult
                ResourceNodeType.FUEL_DEPOT -> fuelRate += node.type.baseYieldPerSec * mult
                ResourceNodeType.SUBSTATION -> Unit
            }
        }
        resourcePulseTimerSec += dt
        if (resourcePulseTimerSec >= 1f) {
            resourcePulseTimerSec -= 1f
            scrapFracCarry += nodeScrapRate
            fuelFracCarry += fuelRate
            val wholeScrap = scrapFracCarry.toInt()
            val wholeFuel = fuelFracCarry.toInt()
            if (wholeScrap > 0) {
                scrapEarned += wholeScrap
                scrapFracCarry -= wholeScrap
            }
            if (wholeFuel > 0) {
                fuelEarned += wholeFuel
                fuelFracCarry -= wholeFuel
            }
        }

        fun createGraphZombie(arch: ZombieArchetype, spawnX: Float, spawnY: Float, roadIdx: Int, waveProf: com.sectorzero.citydefense.domain.usecase.WaveScalingProfile, speedBoost: Float): ZombieHostile {
            val zHp = when (arch) {
                ZombieArchetype.WALKER -> 74f
                ZombieArchetype.RUNNER -> 48f
                ZombieArchetype.SPITTER -> 64f
                ZombieArchetype.JUGGERNAUT -> 280f
                ZombieArchetype.SIEGE_TITAN -> 740f
            } * waveProf.hpMultiplier * state.difficulty.enemyHpMult
            // Calibrated whole-city zombie movement speeds (menacing & tactical, not supersonic!)
            val zSpd = when (arch) {
                ZombieArchetype.WALKER -> 0.014f
                ZombieArchetype.RUNNER -> 0.025f
                ZombieArchetype.SPITTER -> 0.013f
                ZombieArchetype.JUGGERNAUT -> 0.0095f
                ZombieArchetype.SIEGE_TITAN -> 0.0080f
            } * waveProf.speedMultiplier * speedBoost
            val zDmg = when (arch) {
                ZombieArchetype.SIEGE_TITAN -> 52f
                ZombieArchetype.JUGGERNAUT -> 32f
                else -> 18f
            } * waveProf.damageMultiplier * state.difficulty.enemyDamageMult
            val reward = when (arch) {
                ZombieArchetype.SIEGE_TITAN -> 130
                ZombieArchetype.JUGGERNAUT -> 44
                else -> 15
            }
            val streetPath = StreetGraphPathfinder.findStreetPath(
                graph = graph,
                startX = spawnX,
                startY = spawnY,
                targetX = 0.5f,
                targetY = 0.5f,
                barricades = buildingsMutable,
                avoidBarricades = true
            )
            return ZombieHostile(
                id = nextEntityId++,
                archetype = arch,
                normX = spawnX,
                normY = spawnY,
                hp = zHp,
                maxHp = zHp,
                speedNormPerSec = zSpd,
                damage = zDmg,
                scrapReward = reward,
                roadIndex = roadIdx,
                waypointIndex = 1,
                streetPath = streetPath,
                streetPathIndex = 0
            )
        }

        // 1A. Outer Wave Spawning (with Siege Titan Bosses every 3rd wave!)
        val waveProfile = container.waveScalingEngine.getWaveScaling(wave)
        val nightSpeedBoost = if (isNight) 1.18f else 1.0f
        val nightSpawnRate = if (isNight) 1.45f else 1.0f
        if (waveSpawnQueue.isNotEmpty()) {
            spawnTimerSec -= dt * nightSpawnRate
            if (spawnTimerSec <= 0f) {
                val arch = waveSpawnQueue.removeFirst()
                val origin = container.waveScalingEngine.createOuterRoadZombieSpawn(spawnedInWave++, sector)
                zombiesMutable.add(createGraphZombie(arch, origin.x, origin.y, origin.roadIndex, waveProfile, nightSpeedBoost))
                if (arch == ZombieArchetype.SIEGE_TITAN) {
                    nextAlert = "⚠ SIEGE TITAN BOSS INCOMING ON STREET!"
                    alertTimerSec = 4.0f
                    nextShake = max(nextShake, 0.7f)
                    container.soundEngine.play(SfxCue.BOSS_HORN, 0.9f)
                }
                spawnTimerSec = waveProfile.spawnIntervalSec
            }
        } else if (zombiesMutable.isEmpty()) {
            if (interWaveTimerSec == 0f) {
                scrapEarned += (waveProfile.waveClearScrapBonus * salvageMult).roundToInt()
                fuelEarned += 20 + wave * 3
                gemsEarned += waveProfile.waveClearGemsBonus
            }
            interWaveTimerSec += dt
            if (interWaveTimerSec >= WaveScalingEngine.INTER_WAVE_BREATHING_SEC) {
                wave += 1
                waveSpawnQueue.addAll(container.waveScalingEngine.buildWaveComposition(wave))
                spawnedInWave = 0
                spawnTimerSec = 1.0f
                interWaveTimerSec = 0f
            }
        }

        // 1B. Zombie Hives Spawn Real-Street Patrols
        for (dIdx in districtsMutable.indices) {
            val d = districtsMutable[dIdx]
            if (d.liberated || d.hive.destroyed) continue
            val nextCd = d.hive.spawnCooldownSec - dt * (if (isNight) 1.9f else 0.85f)
            if (nextCd <= 0f && zombiesMutable.size < 44 && sector.roads.isNotEmpty()) {
                val proj = container.roadPathfinder.projectPointToNearestRoad(d.hive.normX, d.hive.normY, sector.roads)
                val arch = when {
                    d.hive.tier >= 3 && isNight -> ZombieArchetype.SPITTER
                    d.hive.tier >= 2 -> ZombieArchetype.RUNNER
                    else -> ZombieArchetype.WALKER
                }
                zombiesMutable.add(createGraphZombie(arch, proj.x, proj.y, proj.roadIndex, waveProfile, nightSpeedBoost))
                districtsMutable[dIdx] = d.copy(hive = d.hive.copy(spawnCooldownSec = max(6f, 14f - d.hive.tier * 2f)))
            } else {
                districtsMutable[dIdx] = d.copy(hive = d.hive.copy(spawnCooldownSec = nextCd))
            }
        }

        // 1C. Mid-Ring Zombie Outpost Bases Spawn Raiding Parties on Nearby Streets
        for (zbIdx in zombieBasesMutable.indices) {
            val zb = zombieBasesMutable[zbIdx]
            if (zb.destroyed) continue
            val nextCd = zb.spawnCooldownSec - dt * (if (isNight) 1.6f else 0.9f)
            if (nextCd <= 0f && zombiesMutable.size < 44 && sector.roads.isNotEmpty()) {
                val proj = container.roadPathfinder.projectPointToNearestRoad(zb.normX, zb.normY, sector.roads)
                val arch = if (zb.tier >= 2 && isNight) ZombieArchetype.RUNNER else ZombieArchetype.WALKER
                zombiesMutable.add(createGraphZombie(arch, proj.x, proj.y, proj.roadIndex, waveProfile, nightSpeedBoost))
                zombieBasesMutable[zbIdx] = zb.copy(spawnCooldownSec = max(12f, 24f - zb.tier * 3f))
            } else {
                zombieBasesMutable[zbIdx] = zb.copy(spawnCooldownSec = nextCd)
            }
        }

        fun damageZombieBaseAtIndex(zbIdx: Int, amount: Float) {
            val zb = zombieBasesMutable[zbIdx]
            if (zb.destroyed) return
            val remHp = zb.hp - amount
            if (remHp <= 0f) {
                zombieBasesMutable[zbIdx] = zb.copy(hp = 0f, destroyed = true)
                scrapEarned += 130
                fuelEarned += 30
                gemsEarned += 10
                bonusScoreThisTick += 250
                nextShake = max(nextShake, 0.72f)
                nextAlert = "ZOMBIE BASE DESTROYED: ${zb.name.uppercase()} (+130S +30F)"
                alertTimerSec = 3.8f
                addPopup(zb.normX, zb.normY, "BASE CLEARED! +130S", 0xFF22C55EL)
                newExplosions.add(VisualExplosion(nextEntityId++, zb.normX, zb.normY, 0.065f, durationSec = 0.55f, colorArgb = 0xFF22C55EL))
                container.soundEngine.play(SfxCue.MORTAR_BOOM, 0.8f)
            } else {
                zombieBasesMutable[zbIdx] = zb.copy(hp = remHp)
            }
        }

        fun onZombieKilled(z: ZombieHostile) {
            val gain = (z.scrapReward * salvageMult).roundToInt()
            scrapEarned += gain
            killsThisTick++
            if (z.archetype == ZombieArchetype.SIEGE_TITAN) {
                fuelEarned += 25
                gemsEarned += 20
                bonusScoreThisTick += 400
                nextShake = max(nextShake, 0.85f)
                addPopup(z.normX, z.normY, "BOSS +${gain}S +20G!", 0xFFFDE047L)
                newExplosions.add(VisualExplosion(nextEntityId++, z.normX, z.normY, 0.11f, durationSec = 0.55f, colorArgb = 0xFFF97316L))
                container.soundEngine.play(SfxCue.MORTAR_BOOM, 0.85f)
            } else {
                addPopup(z.normX, z.normY, "+${gain}S", 0xFFF59E0BL)
            }
        }

        fun damageHiveAtIndex(dIdx: Int, amount: Float) {
            val d = districtsMutable[dIdx]
            if (d.liberated || d.hive.destroyed) return
            val remHp = d.hive.hp - amount
            if (remHp <= 0f) {
                districtsMutable[dIdx] = d.copy(liberated = true, hive = d.hive.copy(hp = 0f, destroyed = true))
                scrapEarned += 150
                fuelEarned += 35
                gemsEarned += 25
                bonusScoreThisTick += 350
                nextShake = max(nextShake, 0.9f)
                nextAlert = "LIBERATED ${d.name.uppercase()}! (${d.bonusType.shortBadge})"
                alertTimerSec = 4.0f
                addPopup(d.hive.normX, d.hive.normY, "★ LIBERATED!", 0xFF22C55EL)
                newExplosions.add(VisualExplosion(nextEntityId++, d.hive.normX, d.hive.normY, 0.16f, durationSec = 0.75f, colorArgb = 0xFF22C55EL))
                container.soundEngine.play(SfxCue.DISTRICT_LIBERATED, 0.9f)
            } else {
                districtsMutable[dIdx] = d.copy(hive = d.hive.copy(hp = remHp))
            }
        }

        // 2. Advance Buildings (Construction, Refineries, C4 Road Minefields, Turrets & Checkpoints)
        var refineryScrapRate = 0f
        for (bIdx in buildingsMutable.indices) {
            val b = buildingsMutable[bIdx]
            if (b.hp <= 0f) continue
            if (b.buildProgress < 1f) {
                val buildSpeed = if (powerGrid.isLowPower) 0.7f else 1.0f
                buildingsMutable[bIdx] = b.copy(buildProgress = min(1f, b.buildProgress + (dt * buildSpeed) / 1.9f))
                continue
            }

            // C4 Road Minefield ambush detonation!
            if (b.blueprint == DeployableBlueprint.ROAD_MINEFIELD) {
                val triggered = zombiesMutable.any { z -> hypot(z.normX - b.normX, z.normY - b.normY) <= 0.015f }
                if (triggered) {
                    val blastR = b.blueprint.splashRadiusNorm
                    val dealt = b.blueprint.baseDamage * (1f + (b.level - 1) * 0.25f) * dmgMult
                    for (zIdx in zombiesMutable.indices.reversed()) {
                        val z = zombiesMutable[zIdx]
                        if (hypot(z.normX - b.normX, z.normY - b.normY) <= blastR) {
                            val rem = z.hp - dealt
                            if (rem <= 0f) {
                                onZombieKilled(z)
                                zombiesMutable.removeAt(zIdx)
                            } else {
                                zombiesMutable[zIdx] = z.copy(hp = rem)
                            }
                        }
                    }
                    buildingsMutable[bIdx] = b.copy(hp = 0f)
                    nextShake = max(nextShake, 0.75f)
                    addPopup(b.normX, b.normY, "C4 BOOM!", 0xFFF97316L)
                    newExplosions.add(VisualExplosion(nextEntityId++, b.normX, b.normY, blastR, durationSec = 0.48f, colorArgb = 0xFFF97316L))
                    container.soundEngine.play(SfxCue.MORTAR_BOOM, 0.85f)
                }
                continue
            }

            if (b.blueprint == DeployableBlueprint.SCRAP_REFINERY) {
                val rate = (5f + (b.level - 1) * 2.5f) * salvageMult * powerGrid.efficiencyMultiplier
                refineryScrapRate += rate
                val nextTimer = b.economyTimer + dt
                buildingsMutable[bIdx] = if (nextTimer >= 2f) {
                    scrapEarned += (rate * 2f).roundToInt()
                    b.copy(economyTimer = nextTimer - 2f)
                } else {
                    b.copy(economyTimer = nextTimer)
                }
                continue
            }

            if (b.blueprint.fireRatePerSec <= 0f) continue

            val cd = max(0f, b.cooldown - dt)
            val rangeNorm = b.blueprint.rangeNorm()
            val targetIdx = zombiesMutable.indexOfFirst { z ->
                hypot(z.normX - b.normX, z.normY - b.normY) <= rangeNorm
            }
            val hiveIdx = if (targetIdx < 0) {
                districtsMutable.indexOfFirst { d ->
                    !d.liberated && !d.hive.destroyed && hypot(d.hive.normX - b.normX, d.hive.normY - b.normY) <= rangeNorm
                }
            } else -1
            val zBaseIdx = if (targetIdx < 0 && hiveIdx < 0) {
                zombieBasesMutable.indexOfFirst { zb ->
                    !zb.destroyed && hypot(zb.normX - b.normX, zb.normY - b.normY) <= rangeNorm
                }
            } else -1

            if ((targetIdx >= 0 || hiveIdx >= 0 || zBaseIdx >= 0) && cd <= 0f) {
                val dealt = b.blueprint.baseDamage * (1f + (b.level - 1) * 0.25f) * dmgMult
                val style = when (b.blueprint) {
                    DeployableBlueprint.RAIL_SNIPER_TOWER -> ProjectileStyle.RAIL_BEAM
                    DeployableBlueprint.CRYO_EMP_PYLON -> ProjectileStyle.CRYO_PULSE
                    DeployableBlueprint.MORTAR_BATTERY -> ProjectileStyle.MORTAR_SHELL
                    else -> ProjectileStyle.BULLET
                }

                if (targetIdx >= 0) {
                    val target = zombiesMutable[targetIdx]
                    val splashR = b.blueprint.splashRadiusNorm
                    newProjectiles.add(
                        VisualProjectile(nextEntityId++, b.normX, b.normY, target.normX, target.normY, durationSec = if (style == ProjectileStyle.MORTAR_SHELL) 0.28f else 0.14f, style = style)
                    )
                    if (splashR > 0f) {
                        val isCryo = b.blueprint == DeployableBlueprint.CRYO_EMP_PYLON
                        if (!isCryo) nextShake = max(nextShake, 0.28f)
                        newExplosions.add(VisualExplosion(nextEntityId++, target.normX, target.normY, splashR, durationSec = if (isCryo) 0.30f else 0.40f, colorArgb = if (isCryo) 0xFF38BDF8L else 0xFFF97316L))
                        container.soundEngine.play(if (isCryo) SfxCue.TURRET_SHOT else SfxCue.MORTAR_BOOM, 0.55f)
                        for (zIdx in zombiesMutable.indices.reversed()) {
                            val z = zombiesMutable[zIdx]
                            if (hypot(z.normX - target.normX, z.normY - target.normY) <= splashR) {
                                val remHp = z.hp - dealt
                                if (remHp <= 0f) {
                                    onZombieKilled(z)
                                    zombiesMutable.removeAt(zIdx)
                                } else {
                                    zombiesMutable[zIdx] = z.copy(hp = remHp, slowTimer = if (isCryo) 2.5f else z.slowTimer)
                                }
                            }
                        }
                    } else {
                        container.soundEngine.play(
                            if (b.blueprint == DeployableBlueprint.RAIL_SNIPER_TOWER) SfxCue.SNIPER_CRACK else SfxCue.TURRET_SHOT,
                            if (b.blueprint == DeployableBlueprint.RAIL_SNIPER_TOWER) 0.55f else 0.35f
                        )
                        val remHp = target.hp - dealt
                        if (remHp <= 0f) {
                            onZombieKilled(target)
                            newExplosions.add(VisualExplosion(nextEntityId++, target.normX, target.normY, 0.024f, durationSec = 0.22f, colorArgb = 0xFFEF4444L))
                            container.soundEngine.play(SfxCue.ZOMBIE_POP, 0.3f)
                            zombiesMutable.removeAt(targetIdx)
                        } else {
                            zombiesMutable[targetIdx] = target.copy(hp = remHp)
                        }
                    }
                    buildingsMutable[bIdx] = b.copy(
                        cooldown = 1f / (b.blueprint.fireRatePerSec * effectiveFireMult),
                        turretAngleRad = atan2(target.normY - b.normY, target.normX - b.normX)
                    )
                } else if (hiveIdx >= 0) {
                    val hive = districtsMutable[hiveIdx].hive
                    newProjectiles.add(VisualProjectile(nextEntityId++, b.normX, b.normY, hive.normX, hive.normY, durationSec = 0.16f, style = style))
                    container.soundEngine.play(SfxCue.TURRET_SHOT, 0.35f)
                    damageHiveAtIndex(hiveIdx, dealt)
                    buildingsMutable[bIdx] = b.copy(
                        cooldown = 1f / (b.blueprint.fireRatePerSec * effectiveFireMult),
                        turretAngleRad = atan2(hive.normY - b.normY, hive.normX - b.normX)
                    )
                } else {
                    val zb = zombieBasesMutable[zBaseIdx]
                    newProjectiles.add(VisualProjectile(nextEntityId++, b.normX, b.normY, zb.normX, zb.normY, durationSec = 0.16f, style = style))
                    container.soundEngine.play(SfxCue.TURRET_SHOT, 0.35f)
                    damageZombieBaseAtIndex(zBaseIdx, dealt)
                    buildingsMutable[bIdx] = b.copy(
                        cooldown = 1f / (b.blueprint.fireRatePerSec * effectiveFireMult),
                        turretAngleRad = atan2(zb.normY - b.normY, zb.normX - b.normX)
                    )
                }
            } else {
                buildingsMutable[bIdx] = b.copy(cooldown = cd)
            }
        }

        // 3. Primary HQ Auto-Cannon
        hqCannonCooldownSec = max(0f, hqCannonCooldownSec - dt)
        var hqAngle = state.primaryHqCannonAngleRad
        val hqTargetIdx = zombiesMutable.indexOfFirst { z -> hypot(z.normX - 0.5f, z.normY - 0.5f) <= 0.042f }
        if (hqTargetIdx >= 0) {
            val z = zombiesMutable[hqTargetIdx]
            hqAngle = atan2(z.normY - 0.5f, z.normX - 0.5f)
            if (hqCannonCooldownSec <= 0f) {
                hqCannonCooldownSec = max(0.22f, 0.42f - (fortLvl - 1) * 0.03f) / techFireBoost
                newProjectiles.add(VisualProjectile(nextEntityId++, 0.5f, 0.5f, z.normX, z.normY, durationSec = 0.12f, style = ProjectileStyle.BULLET))
                container.soundEngine.play(SfxCue.TURRET_SHOT, 0.35f)
                val rem = z.hp - (24f + (fortLvl - 1) * 4f) * dmgMult
                if (rem <= 0f) {
                    onZombieKilled(z)
                    zombiesMutable.removeAt(hqTargetIdx)
                } else {
                    zombiesMutable[hqTargetIdx] = z.copy(hp = rem)
                }
            }
        }

        // 4. Advance Friendly Military Units (Per-Unit RTS Orders: MOVE, A-MOVE, PATROL, HOLD, FOCUS_TARGET!)
        val globalHold = state.squadStance == SquadStance.HOLD_LINE
        for (uIdx in unitsMutable.indices) {
            val u = unitsMutable[uIdx]
            if (u.hp <= 0f) continue
            var nx = u.normX
            var ny = u.normY
            var curPath = u.roadPath
            var nextIdx = u.roadPathIndex
            var curPatrolToTarget = u.patrolHeadingToTarget
            var curFocusHive = u.focusHiveId
            var curFocusZombie = u.focusZombieId
            var heading = u.headingRad
            var curKills = u.kills
            var curHp = u.hp
            var curMaxHp = u.maxHp

            var cd = max(0f, u.cooldown - dt)
            val unitRangeNorm = u.rangeNorm()

            // Acquire target: honor explicit FOCUS_TARGET first, else nearest zombie/hive/base in weapon range
            var zIdx = -1
            var hiveIdx = -1
            var zBaseIdx = -1
            if (curFocusZombie != null) {
                val fz = zombiesMutable.indexOfFirst { it.id == curFocusZombie }
                if (fz < 0) {
                    curFocusZombie = null
                } else if (hypot(zombiesMutable[fz].normX - nx, zombiesMutable[fz].normY - ny) <= unitRangeNorm) {
                    zIdx = fz
                }
            }
            if (zIdx < 0 && curFocusHive != null) {
                val fh = districtsMutable.indexOfFirst { it.hive.id == curFocusHive && !it.liberated && !it.hive.destroyed }
                val fb = if (fh < 0) zombieBasesMutable.indexOfFirst { it.id == curFocusHive && !it.destroyed } else -1
                if (fh < 0 && fb < 0) {
                    curFocusHive = null
                } else if (fh >= 0 && hypot(districtsMutable[fh].hive.normX - nx, districtsMutable[fh].hive.normY - ny) <= unitRangeNorm) {
                    hiveIdx = fh
                } else if (fb >= 0 && hypot(zombieBasesMutable[fb].normX - nx, zombieBasesMutable[fb].normY - ny) <= unitRangeNorm) {
                    zBaseIdx = fb
                }
            }
            if (zIdx < 0 && hiveIdx < 0 && zBaseIdx < 0) {
                zIdx = zombiesMutable.indexOfFirst { z -> hypot(z.normX - nx, z.normY - ny) <= unitRangeNorm }
                if (zIdx < 0) {
                    zBaseIdx = zombieBasesMutable.indexOfFirst { zb ->
                        !zb.destroyed && hypot(zb.normX - nx, zb.normY - ny) <= unitRangeNorm
                    }
                }
                if (zIdx < 0 && zBaseIdx < 0) {
                    hiveIdx = districtsMutable.indexOfFirst { d ->
                        !d.liberated && !d.hive.destroyed && hypot(d.hive.normX - nx, d.hive.normY - ny) <= unitRangeNorm
                    }
                }
            }

            val inCombat = zIdx >= 0 || hiveIdx >= 0 || zBaseIdx >= 0
            val shouldMarch = when (u.orderType) {
                UnitOrderType.HOLD -> false
                UnitOrderType.MOVE -> true
                UnitOrderType.ATTACK_MOVE -> !globalHold && !inCombat
                UnitOrderType.PATROL -> !inCombat
                UnitOrderType.FOCUS_TARGET -> !inCombat
            }

            val wp = curPath.getOrNull(nextIdx)
            if (shouldMarch && wp != null) {
                val dx = wp.x - nx
                val dy = wp.y - ny
                val dist = hypot(dx, dy)
                if (dist > 0.006f) {
                    val step = min(dist, u.speedNormPerSec * dt)
                    nx += (dx / dist) * step
                    ny += (dy / dist) * step
                    heading = atan2(dy, dx)
                } else if (nextIdx < curPath.size - 1) {
                    nextIdx += 1
                } else if (u.orderType == UnitOrderType.PATROL && u.patrolOriginX != null && u.patrolOriginY != null) {
                    // Reverse patrol loop endlessly between patrolOrigin and rally point!
                    curPatrolToTarget = !curPatrolToTarget
                    val destX = if (curPatrolToTarget) u.rallyX else u.patrolOriginX
                    val destY = if (curPatrolToTarget) u.rallyY else u.patrolOriginY
                    curPath = StreetGraphPathfinder.findStreetPath(graph, nx, ny, destX, destY)
                    nextIdx = 0
                }
            }

            // Combat Engineer Field Auto-Repair (repairs nearby damaged buildings, barricades, tanks & squads!)
            if (u.unitType == TrainableUnitType.COMBAT_ENGINEER) {
                val repairRange = 0.036f
                val damagedBldIdx = buildingsMutable.indexOfFirst { b ->
                    b.hp > 0f && b.buildProgress >= 1f && b.hp < b.maxHp && hypot(b.normX - nx, b.normY - ny) <= repairRange
                }
                if (damagedBldIdx >= 0) {
                    val tb = buildingsMutable[damagedBldIdx]
                    buildingsMutable[damagedBldIdx] = tb.copy(hp = min(tb.maxHp, tb.hp + 26f * dt))
                    heading = atan2(tb.normY - ny, tb.normX - nx)
                    if (cd <= 0f) {
                        cd = 0.25f
                        newProjectiles.add(VisualProjectile(nextEntityId++, nx, ny, tb.normX, tb.normY, durationSec = 0.22f, style = ProjectileStyle.REPAIR_BEAM))
                    }
                } else {
                    val damagedAllyIdx = unitsMutable.indexOfFirst { ally ->
                        ally.id != u.id && ally.hp > 0f && ally.hp < ally.maxHp && hypot(ally.normX - nx, ally.normY - ny) <= repairRange
                    }
                    if (damagedAllyIdx >= 0) {
                        val ally = unitsMutable[damagedAllyIdx]
                        unitsMutable[damagedAllyIdx] = ally.copy(hp = min(ally.maxHp, ally.hp + 24f * dt))
                        heading = atan2(ally.normY - ny, ally.normX - nx)
                        if (cd <= 0f) {
                            cd = 0.25f
                            newProjectiles.add(VisualProjectile(nextEntityId++, nx, ny, ally.normX, ally.normY, durationSec = 0.22f, style = ProjectileStyle.REPAIR_BEAM))
                        }
                    }
                }
            }

            if ((zIdx >= 0 || hiveIdx >= 0 || zBaseIdx >= 0) && cd <= 0f) {
                val prevVet = u.veteranRank
                val unitDmg = u.effectiveDamage()
                cd = 1f / (u.fireRatePerSec * techFireBoost)
                val style = when (u.unitType) {
                    TrainableUnitType.FLAME_SQUAD -> ProjectileStyle.FLAME_STREAM
                    TrainableUnitType.HEAVY_SIEGE_TANK, TrainableUnitType.ROCKET_SQUAD -> ProjectileStyle.MORTAR_SHELL
                    TrainableUnitType.SNIPER_TEAM -> ProjectileStyle.RAIL_BEAM
                    TrainableUnitType.RIFLE_SOLDIER, TrainableUnitType.RECON_HUMVEE, TrainableUnitType.COMBAT_ENGINEER -> ProjectileStyle.BULLET
                }

                if (zIdx >= 0) {
                    val target = zombiesMutable[zIdx]
                    val counterMult = when {
                        u.unitType == TrainableUnitType.SNIPER_TEAM &&
                            (target.archetype == ZombieArchetype.SPITTER || target.archetype == ZombieArchetype.JUGGERNAUT || target.archetype == ZombieArchetype.SIEGE_TITAN) -> 2.0f
                        u.unitType == TrainableUnitType.ROCKET_SQUAD &&
                            (target.archetype == ZombieArchetype.JUGGERNAUT || target.archetype == ZombieArchetype.SIEGE_TITAN) -> 1.8f
                        else -> 1.0f
                    }
                    val finalDmg = unitDmg * counterMult
                    heading = atan2(target.normY - ny, target.normX - nx)
                    newProjectiles.add(VisualProjectile(nextEntityId++, nx, ny, target.normX, target.normY, durationSec = if (style == ProjectileStyle.MORTAR_SHELL) 0.20f else 0.14f, style = style))
                    val unitSplash = when (u.unitType) {
                        TrainableUnitType.FLAME_SQUAD -> 0.018f
                        TrainableUnitType.ROCKET_SQUAD -> 0.016f
                        TrainableUnitType.HEAVY_SIEGE_TANK -> 0.012f
                        else -> 0f
                    }
                    if (unitSplash > 0f) {
                        newExplosions.add(VisualExplosion(nextEntityId++, target.normX, target.normY, unitSplash, durationSec = 0.28f, colorArgb = 0xFFF97316L))
                        container.soundEngine.play(if (u.unitType == TrainableUnitType.HEAVY_SIEGE_TANK || u.unitType == TrainableUnitType.ROCKET_SQUAD) SfxCue.MORTAR_BOOM else SfxCue.TURRET_SHOT, 0.45f)
                        for (kIdx in zombiesMutable.indices.reversed()) {
                            val zk = zombiesMutable[kIdx]
                            if (hypot(zk.normX - target.normX, zk.normY - target.normY) <= unitSplash) {
                                val rem = zk.hp - finalDmg
                                if (rem <= 0f) {
                                    onZombieKilled(zk)
                                    curKills++
                                    zombiesMutable.removeAt(kIdx)
                                } else {
                                    zombiesMutable[kIdx] = zk.copy(hp = rem)
                                }
                            }
                        }
                    } else {
                        if (u.unitType == TrainableUnitType.SNIPER_TEAM) {
                            container.soundEngine.play(SfxCue.SNIPER_CRACK, 0.52f)
                        }
                        val rem = target.hp - finalDmg
                        if (rem <= 0f) {
                            onZombieKilled(target)
                            curKills++
                            zombiesMutable.removeAt(zIdx)
                        } else {
                            zombiesMutable[zIdx] = target.copy(hp = rem)
                        }
                    }
                } else if (hiveIdx >= 0) {
                    val hive = districtsMutable[hiveIdx].hive
                    val siegeMult = if (u.unitType == TrainableUnitType.ROCKET_SQUAD) 1.85f else 1.15f
                    heading = atan2(hive.normY - ny, hive.normX - nx)
                    newProjectiles.add(VisualProjectile(nextEntityId++, nx, ny, hive.normX, hive.normY, durationSec = 0.16f, style = style))
                    newExplosions.add(VisualExplosion(nextEntityId++, hive.normX, hive.normY, 0.025f, durationSec = 0.24f, colorArgb = 0xFFF97316L))
                    container.soundEngine.play(if (u.unitType == TrainableUnitType.HEAVY_SIEGE_TANK || u.unitType == TrainableUnitType.ROCKET_SQUAD) SfxCue.MORTAR_BOOM else SfxCue.TURRET_SHOT, 0.45f)
                    damageHiveAtIndex(hiveIdx, unitDmg * siegeMult)
                } else {
                    val zb = zombieBasesMutable[zBaseIdx]
                    val siegeMult = if (u.unitType == TrainableUnitType.ROCKET_SQUAD) 1.85f else 1.15f
                    heading = atan2(zb.normY - ny, zb.normX - nx)
                    newProjectiles.add(VisualProjectile(nextEntityId++, nx, ny, zb.normX, zb.normY, durationSec = 0.16f, style = style))
                    newExplosions.add(VisualExplosion(nextEntityId++, zb.normX, zb.normY, 0.022f, durationSec = 0.24f, colorArgb = 0xFFF97316L))
                    container.soundEngine.play(if (u.unitType == TrainableUnitType.HEAVY_SIEGE_TANK || u.unitType == TrainableUnitType.ROCKET_SQUAD) SfxCue.MORTAR_BOOM else SfxCue.TURRET_SHOT, 0.45f)
                    damageZombieBaseAtIndex(zBaseIdx, unitDmg * siegeMult)
                }

                val updatedUnitCheck = u.copy(kills = curKills)
                if (updatedUnitCheck.veteranRank > prevVet) {
                    curMaxHp *= 1.15f
                    curHp = min(curMaxHp, curHp + curMaxHp * 0.35f)
                    addPopup(nx, ny, "★ VET ${updatedUnitCheck.veteranRank}!", 0xFFFDE047L)
                }
            }

            unitsMutable[uIdx] = u.copy(
                normX = nx,
                normY = ny,
                roadPath = curPath,
                roadPathIndex = nextIdx,
                patrolHeadingToTarget = curPatrolToTarget,
                focusHiveId = curFocusHive,
                focusZombieId = curFocusZombie,
                cooldown = cd,
                headingRad = heading,
                kills = curKills,
                hp = curHp,
                maxHp = curMaxHp
            )
        }

        // 5. Advance Zombies Along Real A* Street Graph & Two-Way Combat
        val marchedZombies = zombiesMutable.mapNotNull { z ->
            val slowFactor = if (z.slowTimer > 0f) 0.45f else 1f
            val nextSlow = max(0f, z.slowTimer - dt)
            var atkCd = max(0f, z.attackCooldown - dt)

            // Priority 1: Blocking Road Barricade or Armored Road Checkpoint
            val barIdx = buildingsMutable.indexOfFirst { b ->
                b.hp > 0f && (b.blueprint == DeployableBlueprint.ROAD_BARRICADE || b.blueprint == DeployableBlueprint.ROAD_CHECKPOINT) &&
                    hypot(b.normX - z.normX, b.normY - z.normY) <= 0.014f
            }
            if (barIdx >= 0) {
                if (atkCd <= 0f) {
                    val bar = buildingsMutable[barIdx]
                    val nextHp = bar.hp - z.damage
                    buildingsMutable[barIdx] = bar.copy(hp = nextHp)
                    reportUnderAttack(bar.normX, bar.normY, "ROADBLOCK HIT")
                    atkCd = 0.85f
                    if (z.archetype == ZombieArchetype.SIEGE_TITAN) nextShake = max(nextShake, 0.35f)
                    if (nextHp <= 0f) {
                        newExplosions.add(VisualExplosion(nextEntityId++, bar.normX, bar.normY, 0.045f, colorArgb = 0xFFEF4444L))
                        container.soundEngine.play(SfxCue.MORTAR_BOOM, 0.5f)
                    }
                }
                return@mapNotNull z.copy(slowTimer = nextSlow, attackCooldown = atkCd)
            }

            // Priority 2: Blocking Friendly Squad / Humvee / Tank
            val uIdx = unitsMutable.indexOfFirst { u ->
                u.hp > 0f && hypot(u.normX - z.normX, u.normY - z.normY) <= 0.016f
            }
            if (uIdx >= 0) {
                if (atkCd <= 0f) {
                    val u = unitsMutable[uIdx]
                    val nextHp = u.hp - z.damage * 0.72f
                    unitsMutable[uIdx] = u.copy(hp = nextHp)
                    reportUnderAttack(u.normX, u.normY, "SQUAD HIT")
                    atkCd = 0.85f
                    if (nextHp <= 0f) {
                        newExplosions.add(VisualExplosion(nextEntityId++, u.normX, u.normY, 0.035f, colorArgb = 0xFFEF4444L))
                    }
                }
                return@mapNotNull z.copy(slowTimer = nextSlow, attackCooldown = atkCd)
            }

            // Priority 3: Spitter Ranged Acid
            if (z.archetype == ZombieArchetype.SPITTER && atkCd <= 0f) {
                val rangedUnitIdx = unitsMutable.indexOfFirst { u -> u.hp > 0f && hypot(u.normX - z.normX, u.normY - z.normY) <= 0.030f }
                if (rangedUnitIdx >= 0) {
                    val u = unitsMutable[rangedUnitIdx]
                    unitsMutable[rangedUnitIdx] = u.copy(hp = u.hp - z.damage * 0.55f)
                    newProjectiles.add(VisualProjectile(nextEntityId++, z.normX, z.normY, u.normX, u.normY, durationSec = 0.22f, style = ProjectileStyle.ZOMBIE_ACID))
                    atkCd = 1.65f
                } else {
                    val rangedBldIdx = buildingsMutable.indexOfFirst { b -> b.hp > 0f && hypot(b.normX - z.normX, b.normY - z.normY) <= 0.028f }
                    if (rangedBldIdx >= 0) {
                        val b = buildingsMutable[rangedBldIdx]
                        buildingsMutable[rangedBldIdx] = b.copy(hp = b.hp - z.damage * 0.55f)
                        newProjectiles.add(VisualProjectile(nextEntityId++, z.normX, z.normY, b.normX, b.normY, durationSec = 0.22f, style = ProjectileStyle.ZOMBIE_ACID))
                        atkCd = 1.65f
                    }
                }
            }

            // Priority 4: Adjacent Off-Road Structure
            val nearBldIdx = buildingsMutable.indexOfFirst { b ->
                b.hp > 0f && !b.blueprint.requiresRoadPlacement && hypot(b.normX - z.normX, b.normY - z.normY) <= 0.015f
            }
            if (nearBldIdx >= 0) {
                if (atkCd <= 0f) {
                    val b = buildingsMutable[nearBldIdx]
                    val nextHp = b.hp - z.damage * 0.7f
                    buildingsMutable[nearBldIdx] = b.copy(hp = nextHp)
                    reportUnderAttack(b.normX, b.normY, "BASE HIT")
                    atkCd = 0.9f
                    if (nextHp <= 0f) {
                        newExplosions.add(VisualExplosion(nextEntityId++, b.normX, b.normY, 0.055f, colorArgb = 0xFFEF4444L))
                        container.soundEngine.play(SfxCue.MORTAR_BOOM, 0.6f)
                    }
                }
                return@mapNotNull z.copy(slowTimer = nextSlow, attackCooldown = atkCd)
            }

            // March along real A* streetPath toward Primary HQ (0.5, 0.5)
            val wp = z.streetPath.getOrNull(z.streetPathIndex)
            val targetX = wp?.x ?: 0.5f
            val targetY = wp?.y ?: 0.5f
            val dx = targetX - z.normX
            val dy = targetY - z.normY
            val dist = hypot(dx, dy)
            val step = min(dist, z.speedNormPerSec * slowFactor * dt)
            val nx = if (dist > 0.001f) z.normX + (dx / dist) * step else targetX
            val ny = if (dist > 0.001f) z.normY + (dy / dist) * step else targetY
            val reached = dist <= 0.010f
            val nextSpIdx = if (reached && wp != null) z.streetPathIndex + 1 else z.streetPathIndex

            if (hypot(nx - 0.5f, ny - 0.5f) <= 0.014f) {
                baseHp = max(0f, baseHp - z.damage)
                reportUnderAttack(0.5f, 0.5f, "HQ HIT!")
                nextShake = max(nextShake, 0.55f)
                newExplosions.add(VisualExplosion(nextEntityId++, 0.5f, 0.5f, 0.045f, colorArgb = 0xFFEF4444L))
                null
            } else {
                z.copy(normX = nx, normY = ny, streetPathIndex = nextSpIdx, slowTimer = nextSlow, attackCooldown = atkCd)
            }
        }

        val survivingBuildings = buildingsMutable.filter { it.hp > 0f }
        val survivingUnits = unitsMutable.filter { it.hp > 0f }
        val finalZombiesList = marchedZombies.toMutableList()

        // 5B. Recompute 3-State Fog of War & Trigger Exploration Bonuses + Fog Ambushes!
        fogRecomputeTimerSec -= dt
        fogAmbushCooldownSec = max(0f, fogAmbushCooldownSec - dt)
        var nextFogGrid = state.fogGrid
        var nextFogRev = state.fogRevision
        var nextExploredPct = state.exploredPercent
        if (fogRecomputeTimerSec <= 0f) {
            fogRecomputeTimerSec = 0.20f
            val fogRes = FogOfWarEngine.recomputeVisibility(
                previousGrid = state.fogGrid,
                sources = buildVisionSources(baseHp > 0f, survivingBuildings, survivingUnits, nextRadarSweeps, nextCompletedTechs)
            )
            nextFogGrid = fogRes.grid
            nextFogRev = state.fogRevision + 1
            nextExploredPct = fogRes.exploredPercent

            if (fogRes.newlyExploredCells >= 8) {
                val scoutReward = min(35, (fogRes.newlyExploredCells / 4) * 5)
                if (scoutReward > 0) {
                    scrapEarned += scoutReward
                    val leadScout = survivingUnits.maxByOrNull { hypot(it.normX - 0.5f, it.normY - 0.5f) }
                    if (leadScout != null) {
                        addPopup(leadScout.normX, leadScout.normY, "INTEL +${scoutReward}S", 0xFF38BDF8L)
                    }
                }
            }

            val waveProf = container.waveScalingEngine.getWaveScaling(wave)

            // Zombie Outpost Base discovery + 2-zombie defense ambush!
            for (zb in zombieBasesMutable) {
                if (!zb.destroyed && zb.id !in scoutedDistrictIds && FogOfWarEngine.isVisible(nextFogGrid, zb.normX, zb.normY)) {
                    scoutedDistrictIds.add(zb.id)
                    val snapZb = container.roadPathfinder.projectPointToNearestRoad(zb.normX, zb.normY, sector.roads)
                    finalZombiesList.add(createGraphZombie(ZombieArchetype.RUNNER, snapZb.x, snapZb.y, snapZb.roadIndex, waveProf, 1.05f))
                    finalZombiesList.add(createGraphZombie(ZombieArchetype.WALKER, snapZb.x, snapZb.y, snapZb.roadIndex, waveProf, 1.0f))
                    nextAlert = "SPOTTED ZOMBIE BASE: ${zb.name.uppercase()}! TAP TO RAID!"
                    alertTimerSec = 3.4f
                    addPopup(zb.normX, zb.normY, "ZOMBIE BASE!", 0xFFEF4444L)
                    container.soundEngine.play(SfxCue.ALERT_WARN, 0.6f)
                }
            }

            // District Hive discovery + Fog Ambush!
            for (d in districtsMutable) {
                if (!d.liberated && !d.hive.destroyed &&
                    d.id !in scoutedDistrictIds &&
                    FogOfWarEngine.isVisible(nextFogGrid, d.hive.normX, d.hive.normY)
                ) {
                    scoutedDistrictIds.add(d.id)
                    val ambushTypes = if (d.hive.tier >= 2) {
                        listOf(ZombieArchetype.RUNNER, ZombieArchetype.SPITTER, ZombieArchetype.WALKER)
                    } else {
                        listOf(ZombieArchetype.RUNNER, ZombieArchetype.RUNNER, ZombieArchetype.WALKER)
                    }
                    ambushTypes.forEachIndexed { aIdx, arch ->
                        val offX = (d.hive.normX + (aIdx - 1) * 0.014f).coerceIn(0.05f, 0.95f)
                        val offY = (d.hive.normY + 0.012f).coerceIn(0.05f, 0.95f)
                        finalZombiesList.add(createGraphZombie(arch, offX, offY, 0, waveProf, 1.08f))
                    }
                    nextAlert = "SCOUTED ${d.name.uppercase()} HIVE! FOG AMBUSH DETECTED!"
                    alertTimerSec = 3.6f
                    nextShake = max(nextShake, 0.35f)
                    addPopup(d.hive.normX, d.hive.normY, "AMBUSH!", 0xFFEF4444L)
                    container.soundEngine.play(SfxCue.ALERT_WARN, 0.65f)
                }
            }

            // Deep-Fog Street Ambush when scouting far from HQ
            if (fogRes.newlyExploredCells >= 14 && fogAmbushCooldownSec <= 0f) {
                val farScout = survivingUnits.firstOrNull { hypot(it.normX - 0.5f, it.normY - 0.5f) >= 0.24f }
                if (farScout != null && Random.nextFloat() < 0.38f) {
                    fogAmbushCooldownSec = 20f
                    val ambX = (farScout.normX + cos(farScout.headingRad) * 0.085f).coerceIn(0.06f, 0.94f)
                    val ambY = (farScout.normY + sin(farScout.headingRad) * 0.085f).coerceIn(0.06f, 0.94f)
                    val snapAmb = container.roadPathfinder.projectPointToNearestRoad(ambX, ambY, sector.roads)
                    finalZombiesList.add(createGraphZombie(ZombieArchetype.RUNNER, snapAmb.x, snapAmb.y, snapAmb.roadIndex, waveProf, 1.12f))
                    finalZombiesList.add(createGraphZombie(ZombieArchetype.WALKER, snapAmb.x, snapAmb.y, snapAmb.roadIndex, waveProf, 1.05f))
                    addPopup(snapAmb.x, snapAmb.y, "FOG AMBUSH!", 0xFFF97316L)
                    nextAlert = "FOG AMBUSH! HOSTILES EMERGING AHEAD OF SCOUTS!"
                    alertTimerSec = 3.0f
                    container.soundEngine.play(SfxCue.ALERT_WARN, 0.55f)
                }
            }
        }

        val ctrl = container.roadPathfinder.calculateMapControlPercentage(survivingBuildings, baseHp > 0f)
        val finalNodes = container.roadPathfinder.evaluateResourceNodes(evalNodes, ctrl.squareHqZones, survivingBuildings)
        val finalPower = container.roadPathfinder.computePowerGrid(survivingBuildings, finalNodes, districtsMutable)
        val (supUsed, supCap) = container.roadPathfinder.computeUnitSupply(survivingBuildings, survivingUnits, districtsMutable)
        val finalHasTechLab = survivingBuildings.any {
            it.blueprint == DeployableBlueprint.TECH_LAB && it.buildProgress >= 1f
        }

        val breathing = when {
            wave == 1 && spawnedInWave == 0 && marchedZombies.isEmpty() -> spawnTimerSec.roundToInt()
            waveSpawnQueue.isEmpty() && marchedZombies.isEmpty() ->
                max(0, (WaveScalingEngine.INTER_WAVE_BREATHING_SEC - interWaveTimerSec).roundToInt())
            else -> 0
        }

        val allDistrictsLiberated = districtsMutable.isNotEmpty() && districtsMutable.all { it.liberated }
        val blendedPct = computeCityConquestPercent(ctrl.playerPercent, districtsMutable)
        val victory = allDistrictsLiberated || ctrl.playerPercent >= 100
        val nextPhase = when {
            baseHp <= 0f -> GameScreenPhase.GAME_OVER
            victory -> GameScreenPhase.GAME_OVER
            else -> state.phase
        }

        // Evaluate live 6-stage Campaign Mission Objectives & claim milestone bounties automatically!
        val liberatedNow = districtsMutable.count { it.liberated }
        val basesDestroyedNow = zombieBasesMutable.count { it.destroyed }
        val nextClaimedObjs = state.claimedObjectiveIds.toMutableSet()
        val rawObjectives = CampaignStarEvaluator.evaluateObjectives(
            operationalBuildingsCount = survivingBuildings.count { it.buildProgress >= 1f },
            activeUnitsCount = survivingUnits.size,
            exploredPercent = nextExploredPct,
            basesDestroyed = basesDestroyedNow,
            completedTechCount = nextCompletedTechs.size,
            liberatedDistricts = liberatedNow,
            claimedIds = nextClaimedObjs
        )
        var objectiveNewlyClaimed = false
        val finalObjectives = rawObjectives.map { obj ->
            if (!obj.claimed && obj.current >= obj.target) {
                nextClaimedObjs.add(obj.id)
                scrapEarned += obj.id.scrapReward
                fuelEarned += obj.id.fuelReward
                gemsEarned += obj.id.gemsReward
                bonusScoreThisTick += 220
                objectiveNewlyClaimed = true
                nextAlert = "OBJECTIVE COMPLETE: ${obj.id.title.uppercase()} (+${obj.id.gemsReward}G)"
                alertTimerSec = 3.8f
                addPopup(0.5f, 0.48f, "★ ${obj.id.title.uppercase()}!", 0xFFFDE047L)
                container.soundEngine.play(SfxCue.OBJECTIVE_DONE, 0.85f)
                obj.copy(claimed = true)
            } else {
                obj
            }
        }

        val rewardMult = state.difficulty.rewardMult
        val scaledGemsEarned = (gemsEarned * rewardMult).roundToInt()
        val rawTickScore = killsThisTick * 25 + bonusScoreThisTick +
            (if (gemsEarned > 0) wave * 120 else 0) + (if (victory) 1000 else 0)
        val nextScore = state.runScore + (rawTickScore * rewardMult).roundToInt()
        val isFirstConquest = victory && sector.id !in state.wallet.conqueredCityIds
        val conquestGemsBonus = if (isFirstConquest) (100 * rewardMult).roundToInt() else 0
        val totalGemsThisTick = scaledGemsEarned + conquestGemsBonus
        val nextConqueredSet = if (victory) state.wallet.conqueredCityIds + sector.id else state.wallet.conqueredCityIds

        val earnedStars = if (victory) {
            CampaignStarEvaluator.computeVictoryStars(
                hqHpRatio = (baseHp / state.primaryHqMaxHp.coerceAtLeast(1f)).coerceIn(0f, 1f),
                dayNumber = nextDayNight.dayNumber,
                basesDestroyed = basesDestroyedNow,
                difficulty = state.difficulty
            )
        } else 0
        val nextStarRatings = if (victory) {
            val prevStars = state.wallet.cityStarRatings[sector.id] ?: 0
            state.wallet.cityStarRatings + (sector.id to max(prevStars, earnedStars))
        } else {
            state.wallet.cityStarRatings
        }
        val newlyLiberatedDistricts = max(0, liberatedNow - state.liberatedDistrictCount)
        val updatedWallet = if (
            totalGemsThisTick > 0 ||
            killsThisTick > 0 ||
            newlyLiberatedDistricts > 0 ||
            nextPhase == GameScreenPhase.GAME_OVER ||
            wave > state.wallet.bestWave ||
            nextScore > state.wallet.bestScore
        ) {
            state.wallet.copy(
                gems = state.wallet.gems + totalGemsThisTick,
                bestWave = max(state.wallet.bestWave, wave),
                bestScore = max(state.wallet.bestScore, nextScore),
                conqueredCityIds = nextConqueredSet,
                cityStarRatings = nextStarRatings,
                totalCampaignKills = state.wallet.totalCampaignKills + killsThisTick,
                totalDistrictsLiberated = state.wallet.totalDistrictsLiberated + newlyLiberatedDistricts
            )
        } else {
            state.wallet
        }

        if (nextPhase == GameScreenPhase.GAME_OVER) {
            container.soundEngine.play(
                if (victory) SfxCue.VICTORY_FANFARE else SfxCue.DEFEAT_TONE,
                0.92f
            )
        }

        if (totalGemsThisTick > 0 || newlyLiberatedDistricts > 0 || objectiveNewlyClaimed || nextPhase == GameScreenPhase.GAME_OVER) {
            persistWalletSnapshot(updatedWallet)
        }

        val selectedStillAlive = state.selectedBuildingId?.takeIf { id -> survivingBuildings.any { it.id == id } }
        val shouldAutoSave = nextPhase == GameScreenPhase.PLAYING && (bonusScoreThisTick > 0 || gemsEarned > 0 || objectiveNewlyClaimed)

        _uiState.update {
            it.copy(
                phase = nextPhase,
                victoryAchieved = victory,
                earnedStarsThisRun = if (victory) earnedStars else it.earnedStarsThisRun,
                objectives = finalObjectives,
                claimedObjectiveIds = nextClaimedObjs,
                firstTimeConquestBonusAwarded = it.firstTimeConquestBonusAwarded || isFirstConquest,
                screenShake = nextShake,
                dayNight = nextDayNight,
                fogGrid = nextFogGrid,
                fogRevision = nextFogRev,
                exploredPercent = nextExploredPct,
                scrap = it.scrap + scrapEarned,
                scrapPerSec = refineryScrapRate + nodeScrapRate,
                fuel = it.fuel + fuelEarned,
                fuelPerSec = fuelRate,
                powerGrid = finalPower,
                unitSupplyUsed = supUsed,
                unitSupplyCap = supCap,
                hasTechLab = finalHasTechLab,
                productionQueue = nextQueue,
                completedTechs = nextCompletedTechs,
                activeResearch = nextActiveResearch,
                radarSweeps = nextRadarSweeps,
                radarScanCooldownSec = nextRadarCd,
                empPulseCooldownSec = nextEmpCd,
                underAttackAlert = nextUnderAttack,
                wallet = updatedWallet,
                primaryHqHp = baseHp,
                primaryHqCannonAngleRad = hqAngle,
                waveNumber = wave,
                breathingSecondsRemaining = breathing,
                playerControlPercent = if (victory) 100 else blendedPct,
                zombieControlPercent = if (victory) 0 else max(0, 100 - blendedPct),
                hqCount = ctrl.hqCount,
                maxBuildingSlots = computeMaxSlots(updatedWallet, ctrl.hqCount),
                zombiesEliminated = it.zombiesEliminated + killsThisTick,
                runScore = nextScore,
                gemsEarnedThisRun = it.gemsEarnedThisRun + totalGemsThisTick,
                squareHqZones = ctrl.squareHqZones,
                resourceNodes = finalNodes,
                districts = districtsMutable,
                zombieBases = zombieBasesMutable,
                mapEvents = eventsMutable,
                floatingPopups = newPopups.takeLast(24),
                buildings = survivingBuildings,
                selectedBuildingId = selectedStillAlive,
                units = survivingUnits,
                zombies = finalZombiesList,
                projectiles = newProjectiles.takeLast(90),
                explosions = newExplosions.takeLast(45),
                bannerAlert = nextAlert
            )
        }

        if (nextPhase == GameScreenPhase.GAME_OVER) {
            viewModelScope.launch { container.economyRepository.clearSavedCampaign() }
        } else if (shouldAutoSave) {
            saveCurrentCampaign(showBanner = false)
        }
    }
}

class AndroidGameViewModelFactory(
    private val container: AppContainer
) : ViewModelProvider.Factory {
    @Suppress("UNCHECKED_CAST")
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
        return AndroidGameViewModel(container) as T
    }
}
