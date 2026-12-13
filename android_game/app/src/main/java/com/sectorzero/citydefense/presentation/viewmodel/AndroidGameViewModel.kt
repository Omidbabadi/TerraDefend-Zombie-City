package com.sectorzero.citydefense.presentation.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.sectorzero.citydefense.data.audio.SfxCue
import com.sectorzero.citydefense.data.map.NativeMapTileEngine
import com.sectorzero.citydefense.di.AppContainer
import com.sectorzero.citydefense.domain.model.ActiveCampaignSnapshot
import com.sectorzero.citydefense.domain.model.AndroidTouchActionMode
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
import com.sectorzero.citydefense.domain.model.GameScreenPhase
import com.sectorzero.citydefense.domain.model.MapResourceNode
import com.sectorzero.citydefense.domain.model.MapTileStyle
import com.sectorzero.citydefense.domain.model.MilitaryUnit
import com.sectorzero.citydefense.domain.model.PowerGridStatus
import com.sectorzero.citydefense.domain.model.ProjectileStyle
import com.sectorzero.citydefense.domain.model.ResourceNodeType
import com.sectorzero.citydefense.domain.model.SavedBuildingState
import com.sectorzero.citydefense.domain.model.SavedDistrictState
import com.sectorzero.citydefense.domain.model.SavedUnitState
import com.sectorzero.citydefense.domain.model.SquadStance
import com.sectorzero.citydefense.domain.model.SquareTerritoryZone
import com.sectorzero.citydefense.domain.model.StoreSupplyPack
import com.sectorzero.citydefense.domain.model.TrainableUnitType
import com.sectorzero.citydefense.domain.model.VisualExplosion
import com.sectorzero.citydefense.domain.model.VisualProjectile
import com.sectorzero.citydefense.domain.model.WorldCamera
import com.sectorzero.citydefense.domain.model.ZombieArchetype
import com.sectorzero.citydefense.domain.model.ZombieHostile
import com.sectorzero.citydefense.domain.model.defaultStoreSupplyPacks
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

data class AndroidGameUiState(
    val phase: GameScreenPhase = GameScreenPhase.TITLE,
    val cachedSectors: List<CitySector> = emptyList(),
    val activeSector: CitySector? = null,
    val camera: WorldCamera? = null,
    val mapTileStyle: MapTileStyle = MapTileStyle.SATELLITE_ESRI,
    val isSoundMuted: Boolean = false,
    val showMinimap: Boolean = true,
    val touchActionMode: AndroidTouchActionMode = AndroidTouchActionMode.BUILD_OR_INSPECT,
    val squadStance: SquadStance = SquadStance.ATTACK_MOVE,
    val dayNight: DayNightState = DayNightState(),
    val activeDockTab: DockTabCategory = DockTabCategory.DEFENSIVE,
    val selectedBlueprint: DeployableBlueprint = DeployableBlueprint.ROTARY_TURRET,
    val selectedBuildingId: Long? = null,
    val scrap: Int = 450,
    val scrapPerSec: Float = 0f,
    val fuel: Int = 65,
    val fuelPerSec: Float = 1.5f,
    val powerGrid: PowerGridStatus = PowerGridStatus(),
    val unitSupplyUsed: Int = 0,
    val unitSupplyCap: Int = 6,
    val hasTechLab: Boolean = false,
    val wallet: CommanderWallet = CommanderWallet(),
    val savedCampaign: ActiveCampaignSnapshot? = null,
    val firstTimeConquestBonusAwarded: Boolean = false,
    val supplyPacks: List<StoreSupplyPack> = defaultStoreSupplyPacks(),
    val primaryHqHp: Float = 1000f,
    val primaryHqMaxHp: Float = 1000f,
    val primaryHqCannonAngleRad: Float = 0f,
    val waveNumber: Int = 1,
    val breathingSecondsRemaining: Int = 12,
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

    val liberatedDistrictCount: Int
        get() = districts.count { it.liberated }

    val totalDistrictCount: Int
        get() = districts.size
}

class AndroidGameViewModel(
    private val container: AppContainer
) : ViewModel() {

    private val _uiState = MutableStateFlow(AndroidGameUiState())
    val uiState: StateFlow<AndroidGameUiState> = _uiState.asStateFlow()
    val mapTileEngine: NativeMapTileEngine get() = container.mapTileEngine

    private var nextEntityId = 1L
    private var waveSpawnQueue = ArrayDeque<ZombieArchetype>()
    private var spawnedInWave = 0
    private var spawnTimerSec = WaveScalingEngine.INITIAL_PREP_BREATHING_SEC
    private var interWaveTimerSec = 0f
    private var hqCannonCooldownSec = 0f
    private var alertTimerSec = 0f
    private var resourcePulseTimerSec = 0f
    private var scrapFracCarry = 0f
    private var fuelFracCarry = 0f

    init {
        viewModelScope.launch {
            container.mapSectorRepository.observeCachedCitySectors().collectLatest { sectors ->
                _uiState.update { curr ->
                    val active = curr.activeSector ?: sectors.firstOrNull()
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
                _uiState.update { it.copy(wallet = wallet) }
            }
        }

        viewModelScope.launch {
            container.economyRepository.observeSavedCampaign().collectLatest { saved ->
                _uiState.update { it.copy(savedCampaign = saved) }
            }
        }

        // 60 FPS Android Game Simulation Loop
        viewModelScope.launch {
            val dt = 1f / 60f
            while (isActive) {
                delay(16L)
                if (_uiState.value.phase == GameScreenPhase.PLAYING) {
                    stepSimulationTick(dt)
                }
            }
        }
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

    private fun damageMultiplier(wallet: CommanderWallet, districts: List<CityDistrict>): Float {
        val base = 1f + (upgradeLevel(wallet, "turret_damage") - 1) * 0.15f
        val armoryBonus = if (districts.any { it.liberated && it.bonusType == DistrictBonusType.ARMORY_BUFF }) 1.20f else 1.0f
        return base * armoryBonus
    }

    private fun troopHpMultiplier(wallet: CommanderWallet): Float {
        return 1f + (upgradeLevel(wallet, "troop_training") - 1) * 0.18f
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
        val next = !_uiState.value.isSoundMuted
        container.soundEngine.isMuted = next
        _uiState.update { it.copy(isSoundMuted = next) }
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
                    "SQUAD STANCE: HOLD DEFENSIVE LINE"
                } else {
                    "SQUAD STANCE: ADVANCE & ASSAULT HIVES"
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
            postAlert("TRAIN SQUADS FIRST TO RAID ZOMBIE HIVES")
            container.soundEngine.play(SfxCue.ALERT_WARN, 0.4f)
            return false
        }
        val targetDistrict = state.districts
            .filter { !it.liberated && !it.hive.destroyed }
            .minByOrNull { hypot(it.hive.normX - 0.5f, it.hive.normY - 0.5f) }
            ?: return false

        _uiState.update { it.copy(squadStance = SquadStance.ATTACK_MOVE) }
        val ordered = orderUnitsAlongRealRoads(targetDistrict.hive.normX, targetDistrict.hive.normY)
        if (ordered) {
            alertTimerSec = 3.2f
            _uiState.update {
                it.copy(
                    bannerAlert = "RAIDING ${targetDistrict.name.uppercase()} HIVE (${targetDistrict.bonusType.shortBadge})"
                )
            }
        }
        return ordered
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
        scrapFracCarry = 0f
        fuelFracCarry = 0f
        alertTimerSec = 4.5f

        val ctrl = container.roadPathfinder.calculateMapControlPercentage(emptyList(), true)
        val sector = curr.activeSector
        val rawNodes = sector?.resourceNodes?.ifEmpty {
            container.roadPathfinder.generateResourceNodesForSector(sector.id, sector.roads)
        } ?: emptyList()
        val freshDistricts = sector?.let {
            container.roadPathfinder.generateDistrictsForSector(it.id, it.roads)
        } ?: emptyList()
        val evalNodes = container.roadPathfinder.evaluateResourceNodes(rawNodes, ctrl.squareHqZones, emptyList())
        val power = container.roadPathfinder.computePowerGrid(emptyList(), evalNodes, freshDistricts)
        val blendedPct = computeCityConquestPercent(ctrl.playerPercent, freshDistricts)
        val resetCamera = sector?.let { WorldCamera.forSector(it) }

        container.soundEngine.play(SfxCue.BUILD_PLACE, 0.5f)
        if (sector != null) {
            container.mapTileEngine.prefetchCitySectorTiles(sector, curr.mapTileStyle)
        }
        viewModelScope.launch { container.economyRepository.clearSavedCampaign() }
        _uiState.update {
            it.copy(
                phase = GameScreenPhase.PLAYING,
                camera = resetCamera ?: it.camera,
                touchActionMode = AndroidTouchActionMode.BUILD_OR_INSPECT,
                squadStance = SquadStance.ATTACK_MOVE,
                dayNight = DayNightState(),
                scrap = 450,
                scrapPerSec = 0f,
                fuel = 65,
                fuelPerSec = 1.5f,
                powerGrid = power,
                unitSupplyUsed = 0,
                unitSupplyCap = 6,
                hasTechLab = false,
                primaryHqHp = maxHp,
                primaryHqMaxHp = maxHp,
                waveNumber = 1,
                breathingSecondsRemaining = 12,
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
                buildings = emptyList(),
                units = emptyList(),
                zombies = emptyList(),
                projectiles = emptyList(),
                explosions = emptyList(),
                selectedBuildingId = null,
                victoryAchieved = false,
                bannerAlert = "DAY 1: BUILD DEFENSES, TRAIN SQUADS & LIBERATE ALL 6 CITY DISTRICTS!"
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
                    maxHp = u.maxHp
                )
            },
            districts = state.districts.map { d ->
                SavedDistrictState(
                    id = d.id,
                    liberated = d.liberated,
                    hiveHp = d.hive.hp,
                    hiveDestroyed = d.hive.destroyed
                )
            }
        )
    }

    fun resumeSavedCampaign(): Boolean {
        val state = _uiState.value
        val snap = state.savedCampaign ?: return false
        val sector = state.cachedSectors.firstOrNull { it.id == snap.sectorId }
            ?: state.activeSector
            ?: return false

        val restoredBuildings = snap.buildings.mapNotNull { sb ->
            val bp = runCatching { DeployableBlueprint.valueOf(sb.blueprintName) }.getOrNull() ?: return@mapNotNull null
            DefenseBuilding(
                id = sb.id,
                blueprint = bp,
                normX = sb.normX,
                normY = sb.normY,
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
            val (_, baseDmg, rangePx, fireRate, speed) = when (ut) {
                TrainableUnitType.RIFLE_SOLDIER -> arrayOf(190f, 18f, 128f, 2.6f, 0.082f)
                TrainableUnitType.FLAME_SQUAD -> arrayOf(245f, 26f, 102f, 2.2f, 0.076f)
                TrainableUnitType.HEAVY_SIEGE_TANK -> arrayOf(490f, 58f, 165f, 1.25f, 0.062f)
            }
            val path = container.roadPathfinder.computeRoadNetworkPath(su.normX, su.normY, su.rallyX, su.rallyY, sector.roads)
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
                speedNormPerSec = speed * spdMult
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
        spawnTimerSec = 6f
        interWaveTimerSec = 0f
        alertTimerSec = 3.5f

        container.mapTileEngine.prefetchCitySectorTiles(sector, tileStyle)
        container.soundEngine.play(SfxCue.BUILD_PLACE, 0.55f)

        _uiState.update {
            it.copy(
                phase = GameScreenPhase.PLAYING,
                activeSector = sector,
                camera = WorldCamera.forSector(sector),
                mapTileStyle = tileStyle,
                squadStance = stance,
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
                primaryHqHp = snap.primaryHqHp,
                primaryHqMaxHp = snap.primaryHqMaxHp,
                waveNumber = snap.waveNumber,
                breathingSecondsRemaining = 6,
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
        _uiState.update {
            it.copy(
                selectedBlueprint = blueprint,
                selectedBuildingId = null,
                touchActionMode = AndroidTouchActionMode.BUILD_OR_INSPECT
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

        if (state.touchActionMode == AndroidTouchActionMode.MOVE_ARMY_ON_ROADS) {
            return orderUnitsAlongRealRoads(normX, normY)
        }

        // Tap existing building to inspect/upgrade/repair/salvage
        val hitBuilding = state.buildings.firstOrNull { b ->
            hypot((b.normX - normX) * worldWidthPx, (b.normY - normY) * worldHeightPx) <= 34f
        }
        if (hitBuilding != null) {
            _uiState.update { it.copy(selectedBuildingId = hitBuilding.id) }
            return true
        }

        val bp = state.selectedBlueprint
        if (bp == DeployableBlueprint.ORBITAL_AIRSTRIKE) {
            if (state.scrap < bp.flatCostScrap || state.fuel < bp.costFuel) {
                postAlert("NEED ${bp.flatCostScrap} SCRAP & ${bp.costFuel} FUEL FOR ORBITAL STRIKE")
                container.soundEngine.play(SfxCue.ALERT_WARN, 0.45f)
                return false
            }
            val blastNormRadius = bp.splashRadiusNorm.takeIf { it > 0f } ?: (bp.baseRangePx / 1000f)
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
            // Orbital strike also damages Zombie Hives in blast radius!
            val updatedDistricts = state.districts.map { d ->
                if (!d.liberated && !d.hive.destroyed && hypot(d.hive.normX - normX, d.hive.normY - normY) <= blastNormRadius) {
                    val remHp = d.hive.hp - bp.baseDamage * dmgBoost
                    if (remHp <= 0f) {
                        killScrap += 150
                        bonusFuel += 35
                        bonusGems += 25
                        liberatedBanner = "LIBERATED ${d.name.uppercase()}! (${d.bonusType.shortBadge})"
                        fxList.add(VisualExplosion(nextEntityId++, d.hive.normX, d.hive.normY, 0.14f, durationSec = 0.65f, colorArgb = 0xFF22C55EL))
                        d.copy(liberated = true, hive = d.hive.copy(hp = 0f, destroyed = true))
                    } else {
                        d.copy(hive = d.hive.copy(hp = remHp))
                    }
                } else d
            }
            container.soundEngine.play(SfxCue.MORTAR_BOOM, 0.8f)
            val nextWallet = if (bonusGems > 0) state.wallet.copy(gems = state.wallet.gems + bonusGems) else state.wallet
            if (bonusGems > 0) persistWalletSnapshot(nextWallet)
            _uiState.update {
                it.copy(
                    scrap = it.scrap - bp.flatCostScrap + killScrap,
                    fuel = it.fuel - bp.costFuel + bonusFuel,
                    wallet = nextWallet,
                    gemsEarnedThisRun = it.gemsEarnedThisRun + bonusGems,
                    zombies = surviving,
                    districts = updatedDistricts,
                    explosions = (it.explosions + fxList).takeLast(45),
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
        val newBuilding = DefenseBuilding(
            id = nextEntityId++,
            blueprint = bp,
            normX = placeX,
            normY = placeY
        )
        val updatedBuildings = state.buildings + newBuilding
        val ctrl = container.roadPathfinder.calculateMapControlPercentage(updatedBuildings, state.primaryHqHp > 0f)
        val evalNodes = container.roadPathfinder.evaluateResourceNodes(state.resourceNodes, ctrl.squareHqZones, updatedBuildings)
        val power = container.roadPathfinder.computePowerGrid(updatedBuildings, evalNodes, state.districts)
        val (supUsed, supCap) = container.roadPathfinder.computeUnitSupply(updatedBuildings, state.units, state.districts)
        val blendedPct = computeCityConquestPercent(ctrl.playerPercent, state.districts)

        container.soundEngine.play(SfxCue.BUILD_PLACE, 0.55f)
        _uiState.update {
            it.copy(
                scrap = it.scrap - bp.flatCostScrap,
                fuel = it.fuel - bp.costFuel,
                buildings = updatedBuildings,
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
                bannerAlert = if (power.isLowPower) "LOW POWER (${power.consumed}/${power.produced}) · BUILD POWER GENERATOR" else it.bannerAlert
            )
        }
        if (power.isLowPower) {
            alertTimerSec = 3.0f
            container.soundEngine.play(SfxCue.ALERT_WARN, 0.45f)
        }
        return true
    }

    fun orderUnitsAlongRealRoads(normX: Float, normY: Float): Boolean {
        val state = _uiState.value
        val sector = state.activeSector ?: return false
        if (state.units.isEmpty()) {
            postAlert("NO ACTIVE UNITS — BUILD BARRACKS OR VEHICLE FACTORY FIRST")
            return false
        }

        val snapped = container.roadPathfinder.projectPointToNearestRoad(normX, normY, sector.roads)
        val updatedUnits = state.units.mapIndexed { idx, u ->
            val angle = (idx.toDouble() / max(1, state.units.size)) * Math.PI * 2.0
            val spread = if (state.units.size > 1) 0.014f else 0f
            val destX = snapped.x + (cos(angle) * spread).toFloat()
            val destY = snapped.y + (sin(angle) * spread).toFloat()
            val roadPath = container.roadPathfinder.computeRoadNetworkPath(
                startX = u.normX,
                startY = u.normY,
                targetX = destX,
                targetY = destY,
                roads = sector.roads
            )
            val finalPt = roadPath.lastOrNull()
            u.copy(
                selected = true,
                roadPath = roadPath,
                roadPathIndex = 0,
                rallyX = finalPt?.x ?: snapped.x,
                rallyY = finalPt?.y ?: snapped.y
            )
        }

        container.soundEngine.play(SfxCue.UNIT_ORDER, 0.55f)
        alertTimerSec = 2.8f
        _uiState.update {
            it.copy(
                units = updatedUnits,
                rallyPointNormX = snapped.x,
                rallyPointNormY = snapped.y,
                bannerAlert = "ORDERED ${updatedUnits.size} UNITS ALONG REAL CITY ROADS"
            )
        }
        return true
    }

    fun trainUnit(unitType: TrainableUnitType): Boolean {
        val state = _uiState.value
        val sector = state.activeSector ?: return false
        val producer = state.buildings.firstOrNull {
            it.blueprint == unitType.requiredBuilding && it.buildProgress >= 1f && it.hp > 0f
        }
        if (producer == null) {
            postAlert("LOCKED — BUILD ${unitType.requiredBuilding.displayName.uppercase()} FIRST")
            return false
        }
        if (unitType.requiresTechLab && !state.hasTechLab) {
            postAlert("LOCKED — BUILD TECH LAB TO UNLOCK ${unitType.displayName.uppercase()}")
            return false
        }
        if (state.unitSupplyUsed + unitType.supplyCost > state.unitSupplyCap) {
            postAlert("SUPPLY CAP FULL (${state.unitSupplyUsed}/${state.unitSupplyCap}) · BUILD BARRACKS / HQ")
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

        val roadExit = container.roadPathfinder.projectPointToNearestRoad(
            px = producer.normX,
            py = producer.normY,
            roads = sector.roads
        )
        val roadPath = container.roadPathfinder.computeRoadNetworkPath(
            startX = producer.normX,
            startY = producer.normY,
            targetX = state.rallyPointNormX,
            targetY = state.rallyPointNormY,
            roads = sector.roads
        )
        val dest = roadPath.lastOrNull()
        val hpMult = troopHpMultiplier(state.wallet)
        val dmgMult = damageMultiplier(state.wallet, state.districts)
        val spdMult = troopSpeedMultiplier(state.wallet, state.districts)

        val (baseHp, baseDmg, rangePx, fireRate, speed) = when (unitType) {
            TrainableUnitType.RIFLE_SOLDIER -> arrayOf(190f, 18f, 128f, 2.6f, 0.082f)
            TrainableUnitType.FLAME_SQUAD -> arrayOf(245f, 26f, 102f, 2.2f, 0.076f)
            TrainableUnitType.HEAVY_SIEGE_TANK -> arrayOf(490f, 58f, 165f, 1.25f, 0.062f)
        }
        val hp = baseHp * hpMult
        val dmg = baseDmg * if (unitType == TrainableUnitType.RIFLE_SOLDIER) 1f else dmgMult

        val created = MilitaryUnit(
            id = nextEntityId++,
            unitType = unitType,
            ownerBuildingId = producer.id,
            selected = true,
            normX = producer.normX,
            normY = producer.normY,
            rallyX = dest?.x ?: roadExit.x,
            rallyY = dest?.y ?: roadExit.y,
            roadPath = roadPath,
            roadPathIndex = 0,
            hp = hp,
            maxHp = hp,
            rangePx = rangePx,
            damage = dmg,
            fireRatePerSec = fireRate,
            speedNormPerSec = speed * spdMult,
            headingRad = atan2(roadExit.y - producer.normY, roadExit.x - producer.normX)
        )

        val nextUnits = state.units + created
        val (supUsed, supCap) = container.roadPathfinder.computeUnitSupply(state.buildings, nextUnits, state.districts)
        container.soundEngine.play(SfxCue.UNIT_ORDER, 0.5f)
        alertTimerSec = 3.0f
        _uiState.update {
            it.copy(
                scrap = it.scrap - unitType.costScrap,
                fuel = it.fuel - unitType.costFuel,
                units = nextUnits,
                unitSupplyUsed = supUsed,
                unitSupplyCap = supCap,
                bannerAlert = "${unitType.displayName.uppercase()} DEPLOYED ONTO REAL ROAD"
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

        var nextAlert = state.bannerAlert
        if (alertTimerSec > 0f) {
            alertTimerSec = max(0f, alertTimerSec - dt)
            if (alertTimerSec == 0f) {
                nextAlert = null
            }
        }

        var scrapEarned = 0
        var fuelEarned = 0
        var gemsEarned = 0
        var killsThisTick = 0
        var bonusScoreThisTick = 0
        var baseHp = state.primaryHqHp
        var wave = state.waveNumber

        val zombiesMutable = state.zombies.toMutableList()
        val buildingsMutable = state.buildings.toMutableList()
        val unitsMutable = state.units.toMutableList()
        val districtsMutable = state.districts.toMutableList()
        val newProjectiles = state.projectiles.mapNotNull { p ->
            val nextP = p.progress + dt / p.durationSec.coerceAtLeast(0.04f)
            if (nextP >= 1f) null else p.copy(progress = nextP)
        }.toMutableList()
        val newExplosions = state.explosions.mapNotNull { e ->
            val nextE = e.progress + dt / e.durationSec.coerceAtLeast(0.08f)
            if (nextE >= 1f) null else e.copy(progress = nextE)
        }.toMutableList()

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
                nextAlert = "BLOOD MOON NIGHT ${nextDayNight.dayNumber}: HIVES SURGING!"
                alertTimerSec = 3.5f
                container.soundEngine.play(SfxCue.ALERT_WARN, 0.65f)
            } else {
                val nextDay = nextDayNight.dayNumber + 1
                nextDayNight = DayNightState(
                    dayNumber = nextDay,
                    phase = DayNightPhase.DAY,
                    phaseElapsedSec = 0f,
                    phaseDurationSec = DayNightState.DAY_DURATION_SEC
                )
                scrapEarned += 90
                fuelEarned += 20
                gemsEarned += 12
                nextAlert = "DAWN OF DAY $nextDay · +90 SCRAP · +20 FUEL · +12 GEMS"
                alertTimerSec = 3.5f
                container.soundEngine.play(SfxCue.BUILD_PLACE, 0.6f)
            }
        }
        val isNight = nextDayNight.phase == DayNightPhase.NIGHT

        val dmgMult = damageMultiplier(state.wallet, districtsMutable)
        val salvageMult = salvageMultiplier(state.wallet, districtsMutable)
        val fortLvl = upgradeLevel(state.wallet, "base_fortification")
        val hasFieldMedic = districtsMutable.any { it.liberated && it.bonusType == DistrictBonusType.FIELD_MEDIC }
        val hasFuelSurge = districtsMutable.any { it.liberated && it.bonusType == DistrictBonusType.FUEL_SURGE }

        // Field Medic district bonus: passively heal units & buildings
        if (hasFieldMedic) {
            val heal = 8f * dt
            for (i in unitsMutable.indices) {
                val u = unitsMutable[i]
                if (u.hp > 0f && u.hp < u.maxHp) {
                    unitsMutable[i] = u.copy(hp = min(u.maxHp, u.hp + heal))
                }
            }
            for (i in buildingsMutable.indices) {
                val b = buildingsMutable[i]
                if (b.hp > 0f && b.buildProgress >= 1f && b.hp < b.maxHp) {
                    buildingsMutable[i] = b.copy(hp = min(b.maxHp, b.hp + heal))
                }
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
        val techFireBoost = if (hasTechLab) 1.15f else 1.0f
        val effectiveFireMult = powerGrid.efficiencyMultiplier * techFireBoost

        // 0B. Passive Resource Node, Base & District Fuel Income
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

        // 1A. Outer Wave Spawning (faster during Blood Moon Night!)
        val waveProfile = container.waveScalingEngine.getWaveScaling(wave)
        val nightSpeedBoost = if (isNight) 1.18f else 1.0f
        val nightSpawnRate = if (isNight) 1.45f else 1.0f
        if (waveSpawnQueue.isNotEmpty()) {
            spawnTimerSec -= dt * nightSpawnRate
            if (spawnTimerSec <= 0f) {
                val arch = waveSpawnQueue.removeFirst()
                val origin = container.waveScalingEngine.createOuterRoadZombieSpawn(spawnedInWave++, sector)
                val baseZombieHp = when (arch) {
                    ZombieArchetype.WALKER -> 74f
                    ZombieArchetype.RUNNER -> 48f
                    ZombieArchetype.SPITTER -> 64f
                    ZombieArchetype.JUGGERNAUT -> 275f
                } * waveProfile.hpMultiplier
                val baseSpeed = when (arch) {
                    ZombieArchetype.WALKER -> 0.052f
                    ZombieArchetype.RUNNER -> 0.092f
                    ZombieArchetype.SPITTER -> 0.048f
                    ZombieArchetype.JUGGERNAUT -> 0.032f
                } * waveProfile.speedMultiplier * nightSpeedBoost

                zombiesMutable.add(
                    ZombieHostile(
                        id = nextEntityId++,
                        archetype = arch,
                        normX = origin.x,
                        normY = origin.y,
                        hp = baseZombieHp,
                        maxHp = baseZombieHp,
                        speedNormPerSec = baseSpeed,
                        damage = 18f * waveProfile.damageMultiplier,
                        scrapReward = if (arch == ZombieArchetype.JUGGERNAUT) 42 else 14,
                        roadIndex = origin.roadIndex,
                        waypointIndex = 1
                    )
                )
                spawnTimerSec = waveProfile.spawnIntervalSec
            }
        } else if (zombiesMutable.isEmpty()) {
            if (interWaveTimerSec == 0f) {
                scrapEarned += (waveProfile.waveClearScrapBonus * salvageMult).roundToInt()
                fuelEarned += 18 + wave * 3
                gemsEarned += waveProfile.waveClearGemsBonus
            }
            interWaveTimerSec += dt
            if (interWaveTimerSec >= WaveScalingEngine.INTER_WAVE_BREATHING_SEC) {
                wave += 1
                waveSpawnQueue.addAll(container.waveScalingEngine.buildWaveComposition(wave))
                spawnedInWave = 0
                spawnTimerSec = 1.2f
                interWaveTimerSec = 0f
            }
        }

        // 1B. Surviving Zombie Hives Spawn Local Street Patrols (surging at Night!)
        for (dIdx in districtsMutable.indices) {
            val d = districtsMutable[dIdx]
            if (d.liberated || d.hive.destroyed) continue
            val nextCd = d.hive.spawnCooldownSec - dt * (if (isNight) 1.85f else 0.75f)
            if (nextCd <= 0f && zombiesMutable.size < 42 && sector.roads.isNotEmpty()) {
                val proj = container.roadPathfinder.projectPointToNearestRoad(d.hive.normX, d.hive.normY, sector.roads)
                val arch = when {
                    d.hive.tier >= 3 && isNight -> ZombieArchetype.SPITTER
                    d.hive.tier >= 2 -> ZombieArchetype.RUNNER
                    else -> ZombieArchetype.WALKER
                }
                val zHp = (if (arch == ZombieArchetype.RUNNER) 50f else 72f) * waveProfile.hpMultiplier
                val zSpd = (if (arch == ZombieArchetype.RUNNER) 0.088f else 0.050f) * nightSpeedBoost
                zombiesMutable.add(
                    ZombieHostile(
                        id = nextEntityId++,
                        archetype = arch,
                        normX = proj.x,
                        normY = proj.y,
                        hp = zHp,
                        maxHp = zHp,
                        speedNormPerSec = zSpd,
                        damage = 16f * waveProfile.damageMultiplier,
                        scrapReward = 12,
                        roadIndex = proj.roadIndex,
                        waypointIndex = min(proj.segmentIndex + 1, sector.roads[proj.roadIndex].waypoints.size - 1)
                    )
                )
                districtsMutable[dIdx] = d.copy(
                    hive = d.hive.copy(spawnCooldownSec = max(6.5f, 15f - d.hive.tier * 2f))
                )
            } else {
                districtsMutable[dIdx] = d.copy(hive = d.hive.copy(spawnCooldownSec = nextCd))
            }
        }

        fun damageHiveAtIndex(dIdx: Int, amount: Float) {
            val d = districtsMutable[dIdx]
            if (d.liberated || d.hive.destroyed) return
            val remHp = d.hive.hp - amount
            if (remHp <= 0f) {
                districtsMutable[dIdx] = d.copy(
                    liberated = true,
                    hive = d.hive.copy(hp = 0f, destroyed = true)
                )
                scrapEarned += 150
                fuelEarned += 35
                gemsEarned += 25
                bonusScoreThisTick += 350
                nextAlert = "LIBERATED ${d.name.uppercase()}! (${d.bonusType.shortBadge})"
                alertTimerSec = 4.0f
                newExplosions.add(
                    VisualExplosion(nextEntityId++, d.hive.normX, d.hive.normY, 0.14f, durationSec = 0.65f, colorArgb = 0xFF22C55EL)
                )
                container.soundEngine.play(SfxCue.MORTAR_BOOM, 0.85f)
            } else {
                districtsMutable[dIdx] = d.copy(hive = d.hive.copy(hp = remHp))
            }
        }

        // 2. Advance Buildings (Construction, Refineries, Turrets attacking Zombies & Hives)
        var refineryScrapRate = 0f
        for (bIdx in buildingsMutable.indices) {
            val b = buildingsMutable[bIdx]
            if (b.hp <= 0f) continue
            if (b.buildProgress < 1f) {
                val buildSpeed = if (powerGrid.isLowPower) 0.7f else 1.0f
                buildingsMutable[bIdx] = b.copy(buildProgress = min(1f, b.buildProgress + (dt * buildSpeed) / 2.2f))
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
            val rangeNorm = b.blueprint.baseRangePx / 1000f
            val targetIdx = zombiesMutable.indexOfFirst { z ->
                hypot(z.normX - b.normX, z.normY - b.normY) <= rangeNorm
            }
            val hiveIdx = if (targetIdx < 0) {
                districtsMutable.indexOfFirst { d ->
                    !d.liberated && !d.hive.destroyed && hypot(d.hive.normX - b.normX, d.hive.normY - b.normY) <= rangeNorm
                }
            } else -1

            if ((targetIdx >= 0 || hiveIdx >= 0) && cd <= 0f) {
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
                        VisualProjectile(
                            id = nextEntityId++,
                            startX = b.normX,
                            startY = b.normY,
                            endX = target.normX,
                            endY = target.normY,
                            durationSec = if (style == ProjectileStyle.MORTAR_SHELL) 0.28f else 0.14f,
                            style = style
                        )
                    )
                    if (splashR > 0f) {
                        val isCryo = b.blueprint == DeployableBlueprint.CRYO_EMP_PYLON
                        newExplosions.add(
                            VisualExplosion(
                                id = nextEntityId++,
                                normX = target.normX,
                                normY = target.normY,
                                maxRadiusNorm = splashR,
                                durationSec = if (isCryo) 0.30f else 0.40f,
                                colorArgb = if (isCryo) 0xFF38BDF8L else 0xFFF97316L
                            )
                        )
                        container.soundEngine.play(if (isCryo) SfxCue.TURRET_SHOT else SfxCue.MORTAR_BOOM, 0.55f)
                        for (zIdx in zombiesMutable.indices.reversed()) {
                            val z = zombiesMutable[zIdx]
                            if (hypot(z.normX - target.normX, z.normY - target.normY) <= splashR) {
                                val remHp = z.hp - dealt
                                if (remHp <= 0f) {
                                    scrapEarned += (z.scrapReward * salvageMult).roundToInt()
                                    killsThisTick++
                                    zombiesMutable.removeAt(zIdx)
                                } else {
                                    zombiesMutable[zIdx] = z.copy(
                                        hp = remHp,
                                        slowTimer = if (isCryo) 2.5f else z.slowTimer
                                    )
                                }
                            }
                        }
                    } else {
                        container.soundEngine.play(SfxCue.TURRET_SHOT, 0.35f)
                        val remHp = target.hp - dealt
                        if (remHp <= 0f) {
                            scrapEarned += (target.scrapReward * salvageMult).roundToInt()
                            killsThisTick++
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
                } else {
                    val hive = districtsMutable[hiveIdx].hive
                    newProjectiles.add(
                        VisualProjectile(nextEntityId++, b.normX, b.normY, hive.normX, hive.normY, durationSec = 0.16f, style = style)
                    )
                    container.soundEngine.play(SfxCue.TURRET_SHOT, 0.35f)
                    damageHiveAtIndex(hiveIdx, dealt)
                    buildingsMutable[bIdx] = b.copy(
                        cooldown = 1f / (b.blueprint.fireRatePerSec * effectiveFireMult),
                        turretAngleRad = atan2(hive.normY - b.normY, hive.normX - b.normX)
                    )
                }
            } else {
                buildingsMutable[bIdx] = b.copy(cooldown = cd)
            }
        }

        // 3. Primary HQ Auto-Cannon at (0.5, 0.5)
        hqCannonCooldownSec = max(0f, hqCannonCooldownSec - dt)
        var hqAngle = state.primaryHqCannonAngleRad
        val hqRangeNorm = 0.18f
        val hqTargetIdx = zombiesMutable.indexOfFirst { z ->
            hypot(z.normX - 0.5f, z.normY - 0.5f) <= hqRangeNorm
        }
        if (hqTargetIdx >= 0) {
            val z = zombiesMutable[hqTargetIdx]
            hqAngle = atan2(z.normY - 0.5f, z.normX - 0.5f)
            if (hqCannonCooldownSec <= 0f) {
                hqCannonCooldownSec = max(0.22f, 0.42f - (fortLvl - 1) * 0.03f) / techFireBoost
                newProjectiles.add(VisualProjectile(nextEntityId++, 0.5f, 0.5f, z.normX, z.normY, durationSec = 0.12f, style = ProjectileStyle.BULLET))
                container.soundEngine.play(SfxCue.TURRET_SHOT, 0.35f)
                val rem = z.hp - (24f + (fortLvl - 1) * 4f) * dmgMult
                if (rem <= 0f) {
                    scrapEarned += (z.scrapReward * salvageMult).roundToInt()
                    killsThisTick++
                    zombiesMutable.removeAt(hqTargetIdx)
                } else {
                    zombiesMutable[hqTargetIdx] = z.copy(hp = rem)
                }
            }
        }

        // 4. Advance Friendly Military Units (respects SquadStance & assaults Zombies + Zombie Hives!)
        val allowMarch = state.squadStance == SquadStance.ATTACK_MOVE
        for (uIdx in unitsMutable.indices) {
            val u = unitsMutable[uIdx]
            if (u.hp <= 0f) continue
            val wp = u.roadPath.getOrNull(u.roadPathIndex)
            var nx = u.normX
            var ny = u.normY
            var nextIdx = u.roadPathIndex
            var heading = u.headingRad

            if (allowMarch && wp != null) {
                val dx = wp.x - nx
                val dy = wp.y - ny
                val dist = hypot(dx, dy)
                if (dist > 0.005f) {
                    val step = min(dist, u.speedNormPerSec * dt)
                    nx += (dx / dist) * step
                    ny += (dy / dist) * step
                    heading = atan2(dy, dx)
                } else if (nextIdx < u.roadPath.size - 1) {
                    nextIdx += 1
                }
            }

            var cd = max(0f, u.cooldown - dt)
            val unitRangeNorm = u.rangePx / 1000f
            val zIdx = zombiesMutable.indexOfFirst { z ->
                hypot(z.normX - nx, z.normY - ny) <= unitRangeNorm
            }
            val hiveIdx = if (zIdx < 0) {
                districtsMutable.indexOfFirst { d ->
                    !d.liberated && !d.hive.destroyed && hypot(d.hive.normX - nx, d.hive.normY - ny) <= unitRangeNorm
                }
            } else -1

            if ((zIdx >= 0 || hiveIdx >= 0) && cd <= 0f) {
                cd = 1f / (u.fireRatePerSec * techFireBoost)
                val style = when (u.unitType) {
                    TrainableUnitType.FLAME_SQUAD -> ProjectileStyle.FLAME_STREAM
                    TrainableUnitType.HEAVY_SIEGE_TANK -> ProjectileStyle.MORTAR_SHELL
                    TrainableUnitType.RIFLE_SOLDIER -> ProjectileStyle.BULLET
                }

                if (zIdx >= 0) {
                    val target = zombiesMutable[zIdx]
                    heading = atan2(target.normY - ny, target.normX - nx)
                    newProjectiles.add(VisualProjectile(nextEntityId++, nx, ny, target.normX, target.normY, durationSec = 0.14f, style = style))
                    val unitSplash = when (u.unitType) {
                        TrainableUnitType.FLAME_SQUAD -> 0.052f
                        TrainableUnitType.HEAVY_SIEGE_TANK -> 0.032f
                        TrainableUnitType.RIFLE_SOLDIER -> 0f
                    }
                    if (unitSplash > 0f) {
                        newExplosions.add(VisualExplosion(nextEntityId++, target.normX, target.normY, unitSplash, durationSec = 0.28f, colorArgb = 0xFFF97316L))
                        container.soundEngine.play(if (u.unitType == TrainableUnitType.HEAVY_SIEGE_TANK) SfxCue.MORTAR_BOOM else SfxCue.TURRET_SHOT, 0.45f)
                        for (kIdx in zombiesMutable.indices.reversed()) {
                            val zk = zombiesMutable[kIdx]
                            if (hypot(zk.normX - target.normX, zk.normY - target.normY) <= unitSplash) {
                                val rem = zk.hp - u.damage
                                if (rem <= 0f) {
                                    scrapEarned += (zk.scrapReward * salvageMult).roundToInt()
                                    killsThisTick++
                                    zombiesMutable.removeAt(kIdx)
                                } else {
                                    zombiesMutable[kIdx] = zk.copy(hp = rem)
                                }
                            }
                        }
                    } else {
                        val rem = target.hp - u.damage
                        if (rem <= 0f) {
                            scrapEarned += (target.scrapReward * salvageMult).roundToInt()
                            killsThisTick++
                            zombiesMutable.removeAt(zIdx)
                        } else {
                            zombiesMutable[zIdx] = target.copy(hp = rem)
                        }
                    }
                } else {
                    val hive = districtsMutable[hiveIdx].hive
                    heading = atan2(hive.normY - ny, hive.normX - nx)
                    newProjectiles.add(VisualProjectile(nextEntityId++, nx, ny, hive.normX, hive.normY, durationSec = 0.16f, style = style))
                    newExplosions.add(VisualExplosion(nextEntityId++, hive.normX, hive.normY, 0.035f, durationSec = 0.24f, colorArgb = 0xFFF97316L))
                    container.soundEngine.play(if (u.unitType == TrainableUnitType.HEAVY_SIEGE_TANK) SfxCue.MORTAR_BOOM else SfxCue.TURRET_SHOT, 0.45f)
                    damageHiveAtIndex(hiveIdx, u.damage * 1.15f)
                }
            }

            unitsMutable[uIdx] = u.copy(
                normX = nx,
                normY = ny,
                roadPathIndex = nextIdx,
                cooldown = cd,
                headingRad = heading
            )
        }

        // 5. Advance Zombies & Two-Way Combat
        val marchedZombies = zombiesMutable.mapNotNull { z ->
            val slowFactor = if (z.slowTimer > 0f) 0.45f else 1f
            val nextSlow = max(0f, z.slowTimer - dt)
            var atkCd = max(0f, z.attackCooldown - dt)

            val barIdx = buildingsMutable.indexOfFirst { b ->
                b.hp > 0f && b.blueprint == DeployableBlueprint.ROAD_BARRICADE &&
                    hypot(b.normX - z.normX, b.normY - z.normY) <= 0.036f
            }
            if (barIdx >= 0) {
                if (atkCd <= 0f) {
                    val bar = buildingsMutable[barIdx]
                    val nextHp = bar.hp - z.damage
                    buildingsMutable[barIdx] = bar.copy(hp = nextHp)
                    atkCd = 0.85f
                    if (nextHp <= 0f) {
                        newExplosions.add(VisualExplosion(nextEntityId++, bar.normX, bar.normY, 0.045f, colorArgb = 0xFFEF4444L))
                        container.soundEngine.play(SfxCue.MORTAR_BOOM, 0.5f)
                    }
                }
                return@mapNotNull z.copy(slowTimer = nextSlow, attackCooldown = atkCd)
            }

            val uIdx = unitsMutable.indexOfFirst { u ->
                u.hp > 0f && hypot(u.normX - z.normX, u.normY - z.normY) <= 0.044f
            }
            if (uIdx >= 0) {
                if (atkCd <= 0f) {
                    val u = unitsMutable[uIdx]
                    val nextHp = u.hp - z.damage * 0.72f
                    unitsMutable[uIdx] = u.copy(hp = nextHp)
                    atkCd = 0.85f
                    if (nextHp <= 0f) {
                        newExplosions.add(VisualExplosion(nextEntityId++, u.normX, u.normY, 0.035f, colorArgb = 0xFFEF4444L))
                    }
                }
                return@mapNotNull z.copy(slowTimer = nextSlow, attackCooldown = atkCd)
            }

            if (z.archetype == ZombieArchetype.SPITTER && atkCd <= 0f) {
                val rangedUnitIdx = unitsMutable.indexOfFirst { u ->
                    u.hp > 0f && hypot(u.normX - z.normX, u.normY - z.normY) <= 0.115f
                }
                if (rangedUnitIdx >= 0) {
                    val u = unitsMutable[rangedUnitIdx]
                    unitsMutable[rangedUnitIdx] = u.copy(hp = u.hp - z.damage * 0.55f)
                    newProjectiles.add(VisualProjectile(nextEntityId++, z.normX, z.normY, u.normX, u.normY, durationSec = 0.22f, style = ProjectileStyle.ZOMBIE_ACID))
                    atkCd = 1.65f
                } else {
                    val rangedBldIdx = buildingsMutable.indexOfFirst { b ->
                        b.hp > 0f && hypot(b.normX - z.normX, b.normY - z.normY) <= 0.11f
                    }
                    if (rangedBldIdx >= 0) {
                        val b = buildingsMutable[rangedBldIdx]
                        buildingsMutable[rangedBldIdx] = b.copy(hp = b.hp - z.damage * 0.55f)
                        newProjectiles.add(VisualProjectile(nextEntityId++, z.normX, z.normY, b.normX, b.normY, durationSec = 0.22f, style = ProjectileStyle.ZOMBIE_ACID))
                        atkCd = 1.65f
                    }
                }
            }

            val nearBldIdx = buildingsMutable.indexOfFirst { b ->
                b.hp > 0f && !b.blueprint.requiresRoadPlacement &&
                    hypot(b.normX - z.normX, b.normY - z.normY) <= 0.048f
            }
            if (nearBldIdx >= 0) {
                if (atkCd <= 0f) {
                    val b = buildingsMutable[nearBldIdx]
                    val nextHp = b.hp - z.damage * 0.7f
                    buildingsMutable[nearBldIdx] = b.copy(hp = nextHp)
                    atkCd = 0.9f
                    if (nextHp <= 0f) {
                        newExplosions.add(VisualExplosion(nextEntityId++, b.normX, b.normY, 0.055f, colorArgb = 0xFFEF4444L))
                        container.soundEngine.play(SfxCue.MORTAR_BOOM, 0.6f)
                    }
                }
                return@mapNotNull z.copy(slowTimer = nextSlow, attackCooldown = atkCd)
            }

            val road = sector.roads.getOrNull(z.roadIndex)
            val wp = road?.waypoints?.getOrNull(z.waypointIndex)
            if (wp == null) {
                baseHp = max(0f, baseHp - z.damage)
                newExplosions.add(VisualExplosion(nextEntityId++, 0.5f, 0.5f, 0.04f, colorArgb = 0xFFEF4444L))
                null
            } else {
                val dx = wp.x - z.normX
                val dy = wp.y - z.normY
                val dist = hypot(dx, dy)
                val step = min(dist, z.speedNormPerSec * slowFactor * dt)
                val nx = if (dist > 0.001f) z.normX + (dx / dist) * step else wp.x
                val ny = if (dist > 0.001f) z.normY + (dy / dist) * step else wp.y
                val reached = dist <= 0.008f
                val nextWpIdx = if (reached) z.waypointIndex + 1 else z.waypointIndex

                if (hypot(nx - 0.5f, ny - 0.5f) <= 0.032f) {
                    baseHp = max(0f, baseHp - z.damage)
                    newExplosions.add(VisualExplosion(nextEntityId++, 0.5f, 0.5f, 0.04f, colorArgb = 0xFFEF4444L))
                    null
                } else {
                    z.copy(normX = nx, normY = ny, waypointIndex = nextWpIdx, slowTimer = nextSlow, attackCooldown = atkCd)
                }
            }
        }

        val survivingBuildings = buildingsMutable.filter { it.hp > 0f }
        val survivingUnits = unitsMutable.filter { it.hp > 0f }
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

        val nextScore = state.runScore + killsThisTick * 25 + bonusScoreThisTick +
            (if (gemsEarned > 0) wave * 120 else 0) + (if (victory) 1000 else 0)
        val isFirstConquest = victory && sector.id !in state.wallet.conqueredCityIds
        val conquestGemsBonus = if (isFirstConquest) 100 else 0
        val totalGemsThisTick = gemsEarned + conquestGemsBonus
        val nextConqueredSet = if (victory) {
            state.wallet.conqueredCityIds + sector.id
        } else {
            state.wallet.conqueredCityIds
        }
        val updatedWallet = if (
            totalGemsThisTick > 0 ||
            nextPhase == GameScreenPhase.GAME_OVER ||
            wave > state.wallet.bestWave ||
            nextScore > state.wallet.bestScore
        ) {
            state.wallet.copy(
                gems = state.wallet.gems + totalGemsThisTick,
                bestWave = max(state.wallet.bestWave, wave),
                bestScore = max(state.wallet.bestScore, nextScore),
                conqueredCityIds = nextConqueredSet
            )
        } else {
            state.wallet
        }

        if (totalGemsThisTick > 0 || nextPhase == GameScreenPhase.GAME_OVER) {
            persistWalletSnapshot(updatedWallet)
        }

        val selectedStillAlive = state.selectedBuildingId?.takeIf { id -> survivingBuildings.any { it.id == id } }
        val shouldAutoSave = nextPhase == GameScreenPhase.PLAYING && (bonusScoreThisTick > 0 || gemsEarned > 0)

        _uiState.update {
            it.copy(
                phase = nextPhase,
                victoryAchieved = victory,
                firstTimeConquestBonusAwarded = it.firstTimeConquestBonusAwarded || isFirstConquest,
                dayNight = nextDayNight,
                scrap = it.scrap + scrapEarned,
                scrapPerSec = refineryScrapRate + nodeScrapRate,
                fuel = it.fuel + fuelEarned,
                fuelPerSec = fuelRate,
                powerGrid = finalPower,
                unitSupplyUsed = supUsed,
                unitSupplyCap = supCap,
                hasTechLab = finalHasTechLab,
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
                buildings = survivingBuildings,
                selectedBuildingId = selectedStillAlive,
                units = survivingUnits,
                zombies = marchedZombies,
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
