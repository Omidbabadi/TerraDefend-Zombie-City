package com.sectorzero.citydefense.presentation.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.sectorzero.citydefense.domain.model.AndroidTouchActionMode
import com.sectorzero.citydefense.domain.model.CityScreenBounds
import com.sectorzero.citydefense.domain.model.DeployableBlueprint
import com.sectorzero.citydefense.domain.model.DockTabCategory
import com.sectorzero.citydefense.domain.model.GameScreenPhase
import com.sectorzero.citydefense.domain.model.TrainableUnitType
import com.sectorzero.citydefense.presentation.viewmodel.AndroidGameViewModel
import kotlin.math.roundToInt

private val SectorZeroDarkScheme = darkColorScheme(
    primary = Color(0xFFF59E0B),
    secondary = Color(0xFF10B981),
    tertiary = Color(0xFF38BDF8),
    background = Color(0xFF090D16),
    surface = Color(0xFF0F172A)
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AndroidGameScreen(viewModel: AndroidGameViewModel) {
    val state by viewModel.uiState.collectAsState()
    val haptics = LocalHapticFeedback.current
    var cityBounds by remember { mutableStateOf<CityScreenBounds?>(null) }
    var armoryTabIndex by remember { mutableIntStateOf(0) }

    MaterialTheme(colorScheme = SectorZeroDarkScheme) {
        Box(modifier = Modifier.fillMaxSize().background(Color(0xFF090D16))) {
            // 1. Live Whole-City Satellite Map Layer (Esri World Imagery {z}/{y}/{x})
            SatelliteMapComposable(
                sector = state.activeSector,
                camera = state.camera,
                onBoundsChanged = { cityBounds = it },
                modifier = Modifier.fillMaxSize()
            )

            // 2. 60 FPS Geo-Aligned Tactical Canvas Overlay (Pan, Pinch-Zoom, Tap Build, Long-Press Command)
            TacticalBattleCanvas(
                state = state,
                cityBounds = cityBounds,
                onSingleTap = { nx, ny, bw, bh ->
                    if (state.phase == GameScreenPhase.PLAYING) {
                        val acted = viewModel.onCanvasSingleTap(nx, ny, bw, bh)
                        if (acted) haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    }
                },
                onLongPressMoveUnits = { nx, ny ->
                    if (state.phase == GameScreenPhase.PLAYING) {
                        val ordered = viewModel.orderUnitsAlongRealRoads(nx, ny)
                        if (ordered) haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                    }
                },
                onPanCamera = { dx, dy, bounds ->
                    if (state.phase == GameScreenPhase.PLAYING) {
                        viewModel.panCamera(dx, dy, bounds)
                    }
                },
                onZoomCamera = { scale ->
                    if (state.phase == GameScreenPhase.PLAYING) {
                        viewModel.zoomCamera(scale)
                    }
                },
                modifier = Modifier.fillMaxSize()
            )

            // 3. Launch Title Screen Overlay
            if (state.phase == GameScreenPhase.TITLE) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Color(0xCC090D16))
                        .padding(24.dp),
                    verticalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "SATELLITE SECTOR · ${state.activeSector?.name ?: "LOADING"}",
                            color = Color(0xFFF59E0B),
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "BEST W${state.wallet.bestWave} · ${state.wallet.gems} GEMS",
                            color = Color(0xFF38BDF8),
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }

                    Column {
                        Text(
                            text = "TERRADEFEND: ZOMBIE CITY",
                            color = Color.White,
                            fontSize = 32.sp,
                            fontWeight = FontWeight.ExtraBold
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = "Build your off-road base on real satellite cities, gather Scrap, train real-road squads, and conquer 100% of the city.",
                            color = Color(0xFFCBD5E1),
                            fontSize = 14.sp
                        )
                        Spacer(modifier = Modifier.height(20.dp))
                        Row(
                            modifier = Modifier.horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Button(
                                onClick = {
                                    haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                    viewModel.startOrRestartGame()
                                },
                                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFF59E0B))
                            ) {
                                Text("DEPLOY TO CITY", color = Color(0xFF090D16), fontWeight = FontWeight.Bold)
                            }
                            OutlinedButton(onClick = { viewModel.setCityPickerVisible(true) }) {
                                Text("CHOOSE CITY", color = Color.White)
                            }
                            OutlinedButton(onClick = { viewModel.setArmoryStoreVisible(true) }) {
                                Text("ARMORY", color = Color(0xFF38BDF8))
                            }
                        }
                    }

                    Text(
                        text = "Drag to Pan · Pinch to Zoom · Tap Off-Road to Build · Long-Press to Command Squads",
                        color = Color(0xFF94A3B8),
                        fontSize = 12.sp
                    )
                }
            } else {
                // 4. Active Tactical HUD (Top Bar + Inspector + Bottom 4-Tab Dock)
                Column(
                    modifier = Modifier.fillMaxSize().padding(10.dp),
                    verticalArrangement = Arrangement.SpaceBetween
                ) {
                    // Top Tactical Status Bar
                    Surface(
                        color = Color(0xE6090D16),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column {
                                Text(
                                    text = "HQ ${state.primaryHqHp.roundToInt()} · ${state.playerControlPercent}% CITY",
                                    color = Color(0xFF10B981),
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = "${state.scrap} SCRAP (+${state.scrapPerSec.roundToInt()}/s) · ${state.wallet.gems} GEMS",
                                    color = Color(0xFFF59E0B),
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }

                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Text(
                                    text = if (state.breathingSecondsRemaining > 0) {
                                        "W${state.waveNumber} · ${state.breathingSecondsRemaining}s"
                                    } else {
                                        "W${state.waveNumber} · ${state.zombies.size} ZOM"
                                    },
                                    color = Color.White,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold
                                )
                                IconButton(
                                    onClick = { viewModel.recenterCameraOnHq() },
                                    modifier = Modifier.size(34.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Home,
                                        contentDescription = "Recenter HQ",
                                        tint = Color(0xFF38BDF8)
                                    )
                                }
                                IconButton(
                                    onClick = { viewModel.togglePause() },
                                    modifier = Modifier.size(34.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Menu,
                                        contentDescription = "Pause Menu",
                                        tint = Color.White
                                    )
                                }
                            }
                        }
                    }

                    state.bannerAlert?.let { alert ->
                        Surface(
                            color = Color(0xEE0F172A),
                            shape = RoundedCornerShape(8.dp),
                            modifier = Modifier.align(Alignment.CenterHorizontally)
                        ) {
                            Text(
                                text = alert,
                                color = Color(0xFFFBBF24),
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                            )
                        }
                    }

                    // Bottom Stack: Selected Building Inspector + Mode Switcher + 4-Tab Dock
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        // Selected Building Inspector Card
                        state.selectedBuilding?.let { b ->
                            val repairCost = viewModel.getSelectedBuildingRepairCost()
                            val salvageRefund = (b.blueprint.flatCostScrap * 0.6f * b.level).roundToInt()
                            Surface(
                                color = Color(0xF20F172A),
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(modifier = Modifier.padding(10.dp)) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            text = "${b.blueprint.displayName} · LV.${b.level}/5 · HP ${b.hp.roundToInt()}/${b.maxHp.roundToInt()}",
                                            color = Color.White,
                                            fontSize = 12.sp,
                                            fontWeight = FontWeight.Bold
                                        )
                                        IconButton(
                                            onClick = { viewModel.deselectBuilding() },
                                            modifier = Modifier.size(28.dp)
                                        ) {
                                            Icon(
                                                imageVector = Icons.Default.Close,
                                                contentDescription = "Close Inspector",
                                                tint = Color(0xFF94A3B8)
                                            )
                                        }
                                    }
                                    Spacer(modifier = Modifier.height(6.dp))
                                    Row(
                                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Button(
                                            enabled = b.level < 5 && state.scrap >= b.upgradeCostScrap,
                                            onClick = {
                                                haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                                viewModel.upgradeSelectedBuilding()
                                            }
                                        ) {
                                            Text(
                                                if (b.level < 5) "UPGRADE (${b.upgradeCostScrap})" else "MAX LVL",
                                                fontSize = 11.sp
                                            )
                                        }
                                        if (repairCost > 0) {
                                            OutlinedButton(
                                                enabled = state.scrap >= repairCost,
                                                onClick = { viewModel.repairSelectedBuilding() }
                                            ) {
                                                Text("REPAIR ($repairCost)", fontSize = 11.sp, color = Color(0xFF38BDF8))
                                            }
                                        }
                                        OutlinedButton(
                                            onClick = { viewModel.salvageSelectedBuilding() }
                                        ) {
                                            Text("SALVAGE (+$salvageRefund)", fontSize = 11.sp, color = Color(0xFFEF4444))
                                        }
                                    }
                                }
                            }
                        }

                        // Touch Action Switcher + Call Wave
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                FilterChip(
                                    selected = state.touchActionMode == AndroidTouchActionMode.BUILD_OR_INSPECT,
                                    onClick = { viewModel.setTouchActionMode(AndroidTouchActionMode.BUILD_OR_INSPECT) },
                                    label = { Text("BUILD (${state.buildings.size}/${state.maxBuildingSlots})", fontSize = 11.sp) }
                                )
                                FilterChip(
                                    selected = state.touchActionMode == AndroidTouchActionMode.MOVE_ARMY_ON_ROADS,
                                    onClick = { viewModel.setTouchActionMode(AndroidTouchActionMode.MOVE_ARMY_ON_ROADS) },
                                    label = { Text("MOVE (${state.units.size})", fontSize = 11.sp) }
                                )
                            }
                            OutlinedButton(onClick = { viewModel.callWaveEarly() }) {
                                Text("WAVE +25", fontSize = 11.sp)
                            }
                        }

                        // 4-Tab Command Dock
                        Surface(
                            color = Color(0xF2090D16),
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.padding(8.dp)) {
                                Row(
                                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    DockTabCategory.entries.forEach { tab ->
                                        FilterChip(
                                            selected = state.activeDockTab == tab,
                                            onClick = { viewModel.selectDockTab(tab) },
                                            label = { Text(tab.title, fontSize = 11.sp) }
                                        )
                                    }
                                }

                                Spacer(modifier = Modifier.height(6.dp))

                                Row(
                                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    if (state.activeDockTab == DockTabCategory.UNITS) {
                                        TrainableUnitType.entries.forEach { unitType ->
                                            val unlocked = state.buildings.any {
                                                it.blueprint == unitType.requiredBuilding && it.buildProgress >= 1f
                                            }
                                            Button(
                                                enabled = unlocked && state.scrap >= unitType.costScrap,
                                                onClick = {
                                                    if (viewModel.trainUnit(unitType)) {
                                                        haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                                    }
                                                }
                                            ) {
                                                Text(
                                                    if (unlocked) {
                                                        "TRAIN ${unitType.displayName} (${unitType.costScrap})"
                                                    } else {
                                                        "NEED ${unitType.requiredBuilding.displayName}"
                                                    },
                                                    fontSize = 11.sp
                                                )
                                            }
                                        }
                                    } else {
                                        DeployableBlueprint.entries
                                            .filter { it.tab == state.activeDockTab }
                                            .forEach { bp ->
                                                FilterChip(
                                                    selected = state.selectedBlueprint == bp,
                                                    onClick = { viewModel.selectBlueprint(bp) },
                                                    label = {
                                                        Text("${bp.displayName} · ${bp.flatCostScrap}", fontSize = 11.sp)
                                                    }
                                                )
                                            }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // 5. Pause Overlay
            if (state.phase == GameScreenPhase.PAUSED) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Color(0xCC090D16)),
                    contentAlignment = Alignment.Center
                ) {
                    Surface(
                        color = Color(0xFF0F172A),
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier.fillMaxWidth(0.86f)
                    ) {
                        Column(
                            modifier = Modifier.padding(20.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Text(
                                text = "COMMAND PAUSED",
                                color = Color.White,
                                fontSize = 22.sp,
                                fontWeight = FontWeight.ExtraBold
                            )
                            Text(
                                text = "${state.activeSector?.name ?: ""} · Wave ${state.waveNumber} · ${state.playerControlPercent}% Controlled",
                                color = Color(0xFF94A3B8),
                                fontSize = 13.sp
                            )
                            Button(
                                onClick = { viewModel.togglePause() },
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text("RESUME BATTLE", fontWeight = FontWeight.Bold)
                            }
                            OutlinedButton(
                                onClick = { viewModel.setArmoryStoreVisible(true) },
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text("ARMORY & UPGRADES", color = Color(0xFF38BDF8))
                            }
                            OutlinedButton(
                                onClick = { viewModel.setCityPickerVisible(true) },
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text("SWITCH CITY MAP", color = Color.White)
                            }
                            OutlinedButton(
                                onClick = { viewModel.startOrRestartGame() },
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text("RESTART SECTOR", color = Color(0xFFF59E0B))
                            }
                            OutlinedButton(
                                onClick = { viewModel.returnToTitle() },
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text("QUIT TO TITLE", color = Color(0xFFEF4444))
                            }
                        }
                    }
                }
            }

            // 6. Victory / Defeat Overlay
            if (state.phase == GameScreenPhase.GAME_OVER) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Color(0xD9090D16)),
                    contentAlignment = Alignment.Center
                ) {
                    Surface(
                        color = Color(0xFF0F172A),
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier.fillMaxWidth(0.88f)
                    ) {
                        Column(
                            modifier = Modifier.padding(22.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Text(
                                text = if (state.victoryAchieved) "CITY LIBERATED!" else "HQ OVERRUN",
                                color = if (state.victoryAchieved) Color(0xFF22C55E) else Color(0xFFEF4444),
                                fontSize = 26.sp,
                                fontWeight = FontWeight.ExtraBold
                            )
                            Text(
                                text = state.activeSector?.name ?: "City Sector",
                                color = Color(0xFFCBD5E1),
                                fontSize = 14.sp
                            )
                            HorizontalDivider(color = Color(0xFF1E293B))
                            Text("Wave Reached: ${state.waveNumber} (Best: ${state.wallet.bestWave})", color = Color.White, fontSize = 13.sp)
                            Text("City Control: ${state.playerControlPercent}%", color = Color(0xFF10B981), fontSize = 13.sp)
                            Text("Zombies Eliminated: ${state.zombiesEliminated}", color = Color.White, fontSize = 13.sp)
                            Text("Score: ${state.runScore} · Gems Earned: +${state.gemsEarnedThisRun}", color = Color(0xFFF59E0B), fontSize = 13.sp)
                            Spacer(modifier = Modifier.height(6.dp))
                            Button(
                                onClick = { viewModel.startOrRestartGame() },
                                modifier = Modifier.fillMaxWidth(),
                                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFF59E0B))
                            ) {
                                Text("DEPLOY AGAIN", color = Color(0xFF090D16), fontWeight = FontWeight.Bold)
                            }
                            OutlinedButton(
                                onClick = { viewModel.setArmoryStoreVisible(true) },
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text("ARMORY UPGRADES (${state.wallet.gems} GEMS)", color = Color(0xFF38BDF8))
                            }
                            OutlinedButton(
                                onClick = { viewModel.setCityPickerVisible(true) },
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text("CHOOSE NEXT CITY", color = Color.White)
                            }
                        }
                    }
                }
            }

            // 7. City Picker & Global Search Bottom Sheet
            if (state.showCityPickerSheet) {
                ModalBottomSheet(onDismissRequest = { viewModel.setCityPickerVisible(false) }) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .verticalScroll(rememberScrollState())
                            .padding(horizontal = 16.dp, vertical = 8.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text(
                            text = "CHOOSE OR SEARCH ANY CITY",
                            fontWeight = FontWeight.Bold,
                            fontSize = 18.sp,
                            color = Color.White
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            OutlinedTextField(
                                value = state.citySearchQuery,
                                onValueChange = { viewModel.onCitySearchQueryChange(it) },
                                placeholder = { Text("Search city (e.g. Paris, Isfahan, Berlin)") },
                                singleLine = true,
                                modifier = Modifier.weight(1f)
                            )
                            Button(
                                enabled = !state.isSearchingCities && !state.isTracingCityRoads,
                                onClick = { viewModel.submitCitySearch() }
                            ) {
                                Icon(Icons.Default.Search, contentDescription = "Search")
                            }
                        }

                        if (state.isSearchingCities || state.isTracingCityRoads) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
                                Text(
                                    text = if (state.isTracingCityRoads) "Tracing real OSRM roads..." else "Searching OpenStreetMap...",
                                    color = Color(0xFF38BDF8),
                                    fontSize = 13.sp
                                )
                            }
                        }

                        if (state.citySearchResults.isNotEmpty()) {
                            Text("SEARCH RESULTS", color = Color(0xFFF59E0B), fontSize = 12.sp, fontWeight = FontWeight.Bold)
                            state.citySearchResults.forEach { res ->
                                OutlinedButton(
                                    enabled = !state.isTracingCityRoads,
                                    onClick = { viewModel.selectSearchedCity(res) },
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Column(modifier = Modifier.fillMaxWidth()) {
                                        Text(res.name, color = Color.White, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                                        Text(res.region, color = Color(0xFF94A3B8), fontSize = 11.sp, maxLines = 1)
                                    }
                                }
                            }
                            HorizontalDivider(color = Color(0xFF1E293B))
                        }

                        Text("STARTER & CACHED CITIES", color = Color(0xFF10B981), fontSize = 12.sp, fontWeight = FontWeight.Bold)
                        state.cachedSectors.forEach { city ->
                            Button(
                                enabled = !state.isTracingCityRoads,
                                onClick = { viewModel.selectCitySector(city) },
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(modifier = Modifier.fillMaxWidth()) {
                                    Text(city.name, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                                    Text("${city.city} · ${city.roads.size} Real Roads", fontSize = 11.sp)
                                }
                            }
                        }
                        Spacer(modifier = Modifier.height(16.dp))
                    }
                }
            }

            // 8. Armory Permanent Upgrades & Supply Crates Sheet
            if (state.showArmoryStoreSheet) {
                ModalBottomSheet(onDismissRequest = { viewModel.setArmoryStoreVisible(false) }) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .verticalScroll(rememberScrollState())
                            .padding(horizontal = 16.dp, vertical = 8.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("DEFENSE ARMORY", fontWeight = FontWeight.Bold, fontSize = 18.sp, color = Color.White)
                            Text(
                                text = "${state.scrap} SCRAP · ${state.wallet.gems} GEMS",
                                color = Color(0xFFF59E0B),
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            FilterChip(
                                selected = armoryTabIndex == 0,
                                onClick = { armoryTabIndex = 0 },
                                label = { Text("Permanent Upgrades") }
                            )
                            FilterChip(
                                selected = armoryTabIndex == 1,
                                onClick = { armoryTabIndex = 1 },
                                label = { Text("Supply Crates") }
                            )
                        }

                        if (armoryTabIndex == 0) {
                            state.wallet.upgrades.forEach { upg ->
                                val scrapCost = upg.nextScrapCost()
                                val gemsCost = upg.nextGemsCost()
                                val canBuy = upg.level < upg.maxLevel &&
                                    state.scrap >= scrapCost &&
                                    state.wallet.gems >= gemsCost
                                Surface(
                                    color = Color(0xFF1E293B),
                                    shape = RoundedCornerShape(10.dp),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Column(modifier = Modifier.padding(12.dp)) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween
                                        ) {
                                            Text(upg.name, color = Color.White, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                                            Text("LV.${upg.level}/${upg.maxLevel}", color = Color(0xFF38BDF8), fontWeight = FontWeight.Bold, fontSize = 12.sp)
                                        }
                                        Text(upg.description, color = Color(0xFFCBD5E1), fontSize = 12.sp)
                                        Spacer(modifier = Modifier.height(6.dp))
                                        Button(
                                            enabled = canBuy,
                                            onClick = { viewModel.purchasePermanentUpgrade(upg.id) },
                                            modifier = Modifier.fillMaxWidth()
                                        ) {
                                            Text(
                                                if (upg.level >= upg.maxLevel) {
                                                    "MAXED OUT"
                                                } else {
                                                    "UPGRADE (${upg.unitLabel}) · $scrapCost Scrap + $gemsCost Gems"
                                                },
                                                fontSize = 11.sp
                                            )
                                        }
                                    }
                                }
                            }
                        } else {
                            state.supplyPacks.forEach { pack ->
                                Button(
                                    onClick = { viewModel.claimSupplyPack(pack) },
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Text("${pack.name} (+${pack.scrapReward} Scrap / +${pack.gemsReward} Gems)")
                                }
                            }
                        }
                        Spacer(modifier = Modifier.height(16.dp))
                    }
                }
            }
        }
    }
}
