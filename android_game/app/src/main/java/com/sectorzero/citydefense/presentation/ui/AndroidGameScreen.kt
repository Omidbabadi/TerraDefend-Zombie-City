package com.sectorzero.citydefense.presentation.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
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
import androidx.compose.material3.FilterChipDefaults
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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.sectorzero.citydefense.domain.model.AndroidTouchActionMode
import com.sectorzero.citydefense.domain.model.CityScreenBounds
import com.sectorzero.citydefense.domain.model.DayNightPhase
import com.sectorzero.citydefense.domain.model.DeployableBlueprint
import com.sectorzero.citydefense.domain.model.DockTabCategory
import com.sectorzero.citydefense.domain.model.GameScreenPhase
import com.sectorzero.citydefense.domain.model.SquadStance
import com.sectorzero.citydefense.domain.model.TrainableUnitType
import com.sectorzero.citydefense.presentation.viewmodel.AndroidGameUiState
import com.sectorzero.citydefense.presentation.viewmodel.AndroidGameViewModel
import kotlin.math.roundToInt

private val SectorZeroDarkScheme = darkColorScheme(
    primary = Color(0xFFF59E0B),
    secondary = Color(0xFF10B981),
    tertiary = Color(0xFF38BDF8),
    background = Color(0xFF090D16),
    surface = Color(0xFF0F172A)
)

@Composable
private fun TacticalPillButton(
    text: String,
    textColor: Color,
    backgroundColor: Color = Color(0xEE1E293B),
    borderColor: Color = Color(0xFF334155),
    onClick: () -> Unit
) {
    Surface(
        color = backgroundColor,
        shape = RoundedCornerShape(8.dp),
        border = BorderStroke(1.dp, borderColor),
        modifier = Modifier.clickable(onClick = onClick)
    ) {
        Text(
            text = text,
            color = textColor,
            fontSize = 10.sp,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp)
        )
    }
}

@Composable
private fun TacticalMinimap(
    state: AndroidGameUiState,
    cityBounds: CityScreenBounds?,
    onJumpToWorld: (Float, Float) -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        color = Color(0xE6090D16),
        shape = RoundedCornerShape(10.dp),
        border = BorderStroke(1.5.dp, Color(0xFF334155)),
        modifier = modifier.size(88.dp)
    ) {
        Canvas(
            modifier = Modifier
                .fillMaxSize()
                .padding(4.dp)
                .pointerInput(Unit) {
                    detectTapGestures { offset ->
                        if (size.width > 0 && size.height > 0) {
                            onJumpToWorld(
                                (offset.x / size.width.toFloat()).coerceIn(0.05f, 0.95f),
                                (offset.y / size.height.toFloat()).coerceIn(0.05f, 0.95f)
                            )
                        }
                    }
                }
        ) {
            val mw = size.width
            val mh = size.height

            // Districts on minimap
            state.districts.forEach { d ->
                val left = (d.centerX - d.halfSpanX).coerceIn(0f, 1f) * mw
                val top = (d.centerY - d.halfSpanY).coerceIn(0f, 1f) * mh
                val dw = (d.halfSpanX * 2f * mw).coerceAtMost(mw - left)
                val dh = (d.halfSpanY * 2f * mh).coerceAtMost(mh - top)
                drawRect(
                    color = if (d.liberated) Color(0x5522C55E) else Color(0x55EF4444),
                    topLeft = Offset(left, top),
                    size = Size(dw, dh)
                )
                if (!d.liberated && !d.hive.destroyed) {
                    drawCircle(
                        color = Color(0xFFFF3B30),
                        radius = 3.2f,
                        center = Offset(d.hive.normX * mw, d.hive.normY * mh)
                    )
                }
            }

            // Primary HQ
            drawRect(
                color = Color(0xFF22C55E),
                topLeft = Offset(0.5f * mw - 3f, 0.5f * mh - 3f),
                size = Size(6f, 6f)
            )

            // Buildings
            state.buildings.forEach { b ->
                drawCircle(
                    color = Color(0xFFF59E0B),
                    radius = 1.8f,
                    center = Offset(b.normX * mw, b.normY * mh)
                )
            }

            // Units
            state.units.forEach { u ->
                drawCircle(
                    color = Color(0xFF38BDF8),
                    radius = 2.2f,
                    center = Offset(u.normX * mw, u.normY * mh)
                )
            }

            // Camera viewport indicator
            if (cityBounds != null && cityBounds.isValid) {
                val (vLeft, vTop) = cityBounds.screenToWorld(0f, 0f)
                val (vRight, vBottom) = cityBounds.screenToWorld(
                    cityBounds.widthPx.coerceAtLeast(1f),
                    cityBounds.heightPx.coerceAtLeast(1f)
                )
                val cl = vLeft.coerceIn(0f, 1f) * mw
                val ct = vTop.coerceIn(0f, 1f) * mh
                val cr = vRight.coerceIn(0f, 1f) * mw
                val cb = vBottom.coerceIn(0f, 1f) * mh
                if (cr > cl + 4f && cb > ct + 4f) {
                    drawRect(
                        color = Color(0xCCFFFFFF),
                        topLeft = Offset(cl, ct),
                        size = Size(cr - cl, cb - ct),
                        style = Stroke(width = 1.2f)
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AndroidGameScreen(viewModel: AndroidGameViewModel) {
    val state by viewModel.uiState.collectAsState()
    val tileDiagnostics by viewModel.mapTileEngine.diagnostics.collectAsState()
    val haptics = LocalHapticFeedback.current
    var cityBounds by remember { mutableStateOf<CityScreenBounds?>(null) }
    var armoryTabIndex by remember { mutableIntStateOf(0) }

    val tacticalChipColors = FilterChipDefaults.filterChipColors(
        containerColor = Color(0xEE0F172A),
        labelColor = Color(0xFFE2E8F0),
        selectedContainerColor = Color(0xFF2563EB),
        selectedLabelColor = Color.White
    )

    MaterialTheme(colorScheme = SectorZeroDarkScheme) {
        Box(modifier = Modifier.fillMaxSize().background(Color(0xFF090D16))) {
            // 1. Live Whole-City Native Compose Tile Layer (Satellite / Hybrid / Dark / OSM / Offline)
            SatelliteMapComposable(
                sector = state.activeSector,
                camera = state.camera,
                mapStyle = state.mapTileStyle,
                tileEngine = viewModel.mapTileEngine,
                onBoundsChanged = { cityBounds = it },
                modifier = Modifier.fillMaxSize()
            )

            // 2. 60 FPS Geo-Aligned Tactical Canvas Overlay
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
                        .background(Color(0xD6090D16))
                        .padding(24.dp),
                    verticalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "SECTOR · ${state.activeSector?.name ?: "LOADING"}",
                            color = Color(0xFFF59E0B),
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "CONQUERED ${state.wallet.conqueredCityIds.size}/6 · BEST W${state.wallet.bestWave} · ${state.wallet.gems} GEMS",
                            color = Color(0xFF38BDF8),
                            fontSize = 11.sp,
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
                            text = "Build your off-road base on real cities, survive Blood Moon nights, raid 6 Zombie Hives along real streets, and liberate the whole city.",
                            color = Color(0xFFCBD5E1),
                            fontSize = 14.sp
                        )
                        Spacer(modifier = Modifier.height(16.dp))
                        state.savedCampaign?.let { snap ->
                            Button(
                                onClick = {
                                    haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                    viewModel.resumeSavedCampaign()
                                },
                                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF10B981)),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(
                                    text = "RESUME CAMPAIGN · ${snap.sectorName.substringBefore("(").trim()} (D${snap.dayNumber} · ${snap.liberatedCount}/${snap.totalDistricts} DIST)",
                                    color = Color(0xFF090D16),
                                    fontWeight = FontWeight.ExtraBold,
                                    fontSize = 12.sp
                                )
                            }
                            Spacer(modifier = Modifier.height(10.dp))
                        }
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
                                Text(
                                    if (state.savedCampaign != null) "NEW CAMPAIGN" else "DEPLOY TO CITY",
                                    color = Color(0xFF090D16),
                                    fontWeight = FontWeight.Bold
                                )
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
                        text = "Drag to Pan · Pinch to Zoom · Raid Zombie Hives · Tap MAP to switch Satellite/Dark Streets",
                        color = Color(0xFF94A3B8),
                        fontSize = 12.sp
                    )
                }
            } else {
                // 4. Active Tactical HUD (Top Bar + Minimap + Alert + Inspector + Bottom Controls)
                Column(
                    modifier = Modifier.fillMaxSize().padding(10.dp),
                    verticalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        // Top Tactical Status Bar (Zero clipping, crisp pills)
                        Surface(
                            color = Color(0xF0090D16),
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(1.dp, Color(0xFF1E293B)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
                                verticalArrangement = Arrangement.spacedBy(5.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Row(
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            text = "HQ ${state.primaryHqHp.roundToInt()}",
                                            color = Color(0xFF10B981),
                                            fontSize = 12.sp,
                                            fontWeight = FontWeight.Bold
                                        )
                                        Text(
                                            text = "${state.liberatedDistrictCount}/${state.totalDistrictCount} DIST · ${state.playerControlPercent}%",
                                            color = Color(0xFF34D399),
                                            fontSize = 11.sp,
                                            fontWeight = FontWeight.Bold
                                        )
                                    }

                                    Row(
                                        horizontalArrangement = Arrangement.spacedBy(5.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        TacticalPillButton(
                                            text = state.mapTileStyle.shortLabel,
                                            textColor = Color(0xFF38BDF8),
                                            onClick = { viewModel.cycleMapTileStyle() }
                                        )
                                        TacticalPillButton(
                                            text = if (state.isSoundMuted) "MUTE" else "SFX",
                                            textColor = if (state.isSoundMuted) Color(0xFF94A3B8) else Color(0xFF22C55E),
                                            onClick = { viewModel.toggleSoundMuted() }
                                        )
                                        IconButton(
                                            onClick = { viewModel.recenterCameraOnHq() },
                                            modifier = Modifier.size(28.dp)
                                        ) {
                                            Icon(
                                                imageVector = Icons.Default.Home,
                                                contentDescription = "Recenter HQ",
                                                tint = Color(0xFF38BDF8),
                                                modifier = Modifier.size(18.dp)
                                            )
                                        }
                                        IconButton(
                                            onClick = { viewModel.togglePause() },
                                            modifier = Modifier.size(28.dp)
                                        ) {
                                            Icon(
                                                imageVector = Icons.Default.Menu,
                                                contentDescription = "Pause Menu",
                                                tint = Color.White,
                                                modifier = Modifier.size(18.dp)
                                            )
                                        }
                                    }
                                }

                                // Row 2: Day/Night + Wave + 3-Resource Strip
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .horizontalScroll(rememberScrollState()),
                                    horizontalArrangement = Arrangement.spacedBy(9.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    val isNight = state.dayNight.phase == DayNightPhase.NIGHT
                                    Text(
                                        text = "${state.dayNight.phase.label} D${state.dayNight.dayNumber} (${state.dayNight.secondsRemaining}s)",
                                        color = if (isNight) Color(0xFFFB7185) else Color(0xFFFDE047),
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.ExtraBold
                                    )
                                    Text(
                                        text = if (state.breathingSecondsRemaining > 0) {
                                            "W${state.waveNumber} (${state.breathingSecondsRemaining}s)"
                                        } else {
                                            "W${state.waveNumber} · ${state.zombies.size}Z"
                                        },
                                        color = Color.White,
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Text(
                                        text = "SCRAP ${state.scrap} (+${state.scrapPerSec.roundToInt()}/s)",
                                        color = Color(0xFFF59E0B),
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Text(
                                        text = "FUEL ${state.fuel} (+${"%.1f".format(state.fuelPerSec)}/s)",
                                        color = Color(0xFF06B6D4),
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Text(
                                        text = if (state.powerGrid.isLowPower) {
                                            "LOW PWR ${state.powerGrid.consumed}/${state.powerGrid.produced}"
                                        } else {
                                            "PWR ${state.powerGrid.consumed}/${state.powerGrid.produced}"
                                        },
                                        color = if (state.powerGrid.isLowPower) Color(0xFFEF4444) else Color(0xFFFDE047),
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Text(
                                        text = "SUP ${state.unitSupplyUsed}/${state.unitSupplyCap}",
                                        color = Color(0xFF34D399),
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }
                        }

                        // Sub-top row: Banner Alert (left) + Interactive Tactical Minimap (right)
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.Top
                        ) {
                            Box(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                                state.bannerAlert?.let { alert ->
                                    Surface(
                                        color = Color(0xEE0F172A),
                                        shape = RoundedCornerShape(8.dp),
                                        border = BorderStroke(1.dp, Color(0xFF334155))
                                    ) {
                                        Text(
                                            text = alert,
                                            color = Color(0xFFFBBF24),
                                            fontSize = 11.sp,
                                            fontWeight = FontWeight.Bold,
                                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                                        )
                                    }
                                }
                            }

                            Column(
                                horizontalAlignment = Alignment.End,
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                TacticalPillButton(
                                    text = if (state.showMinimap) "RADAR ON" else "RADAR OFF",
                                    textColor = Color(0xFFCBD5E1),
                                    onClick = { viewModel.toggleMinimap() }
                                )
                                if (state.showMinimap) {
                                    TacticalMinimap(
                                        state = state,
                                        cityBounds = cityBounds,
                                        onJumpToWorld = { nx, ny -> viewModel.jumpCameraToWorldPoint(nx, ny) }
                                    )
                                }
                            }
                        }
                    }

                    // Bottom Stack: Building Inspector + High-Contrast Action Strip + 4-Tab Dock
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        state.selectedBuilding?.let { b ->
                            val repairCost = viewModel.getSelectedBuildingRepairCost()
                            val salvageRefund = (b.blueprint.flatCostScrap * 0.6f * b.level).roundToInt()
                            val pwrDelta = b.effectivePowerDelta()
                            val pwrText = when {
                                pwrDelta > 0 -> "+$pwrDelta PWR"
                                pwrDelta < 0 -> "$pwrDelta PWR"
                                else -> "0 PWR"
                            }
                            Surface(
                                color = Color(0xF50F172A),
                                shape = RoundedCornerShape(12.dp),
                                border = BorderStroke(1.dp, Color(0xFF334155)),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(modifier = Modifier.padding(10.dp)) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            text = "${b.blueprint.displayName} · LV.${b.level}/5 · HP ${b.hp.roundToInt()}/${b.maxHp.roundToInt()} · $pwrText",
                                            color = Color.White,
                                            fontSize = 11.sp,
                                            fontWeight = FontWeight.Bold
                                        )
                                        IconButton(
                                            onClick = { viewModel.deselectBuilding() },
                                            modifier = Modifier.size(26.dp)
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
                                                if (b.level < 5) "UPGRADE (${b.upgradeCostScrap}S)" else "MAX LVL",
                                                fontSize = 11.sp
                                            )
                                        }
                                        if (repairCost > 0) {
                                            OutlinedButton(
                                                enabled = state.scrap >= repairCost,
                                                onClick = { viewModel.repairSelectedBuilding() }
                                            ) {
                                                Text("REPAIR (${repairCost}S)", fontSize = 11.sp, color = Color(0xFF38BDF8))
                                            }
                                        }
                                        OutlinedButton(
                                            onClick = { viewModel.salvageSelectedBuilding() }
                                        ) {
                                            Text("SALVAGE (+${salvageRefund}S)", fontSize = 11.sp, color = Color(0xFFEF4444))
                                        }
                                    }
                                }
                            }
                        }

                        // High-Contrast Action Controls Strip (dark solid pills over any map brightness)
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            val baseBuildingsCount = state.buildings.count { !it.blueprint.requiresRoadPlacement }
                            FilterChip(
                                selected = state.touchActionMode == AndroidTouchActionMode.BUILD_OR_INSPECT,
                                onClick = { viewModel.setTouchActionMode(AndroidTouchActionMode.BUILD_OR_INSPECT) },
                                colors = tacticalChipColors,
                                label = { Text("BUILD ($baseBuildingsCount/${state.maxBuildingSlots})", fontSize = 11.sp, fontWeight = FontWeight.Bold) }
                            )
                            FilterChip(
                                selected = state.touchActionMode == AndroidTouchActionMode.MOVE_ARMY_ON_ROADS,
                                onClick = { viewModel.setTouchActionMode(AndroidTouchActionMode.MOVE_ARMY_ON_ROADS) },
                                colors = tacticalChipColors,
                                label = { Text("MOVE (${state.units.size})", fontSize = 11.sp, fontWeight = FontWeight.Bold) }
                            )
                            TacticalPillButton(
                                text = state.squadStance.shortLabel,
                                textColor = if (state.squadStance == SquadStance.ATTACK_MOVE) Color(0xFF22C55E) else Color(0xFFF59E0B),
                                backgroundColor = Color(0xEE0F172A),
                                borderColor = if (state.squadStance == SquadStance.ATTACK_MOVE) Color(0xFF22C55E) else Color(0xFFF59E0B),
                                onClick = { viewModel.toggleSquadStance() }
                            )
                            if (state.liberatedDistrictCount < state.totalDistrictCount) {
                                TacticalPillButton(
                                    text = "RAID HIVE",
                                    textColor = Color(0xFF090D16),
                                    backgroundColor = if (state.units.isNotEmpty()) Color(0xFFEF4444) else Color(0xAA475569),
                                    borderColor = Color(0xFFFB7185),
                                    onClick = {
                                        if (viewModel.raidNearestHive()) {
                                            haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                        }
                                    }
                                )
                            }
                            TacticalPillButton(
                                text = "WAVE +25S",
                                textColor = Color(0xFFF59E0B),
                                backgroundColor = Color(0xEE0F172A),
                                borderColor = Color(0xFFF59E0B),
                                onClick = { viewModel.callWaveEarly() }
                            )
                        }

                        // 4-Tab Command Dock
                        Surface(
                            color = Color(0xF5090D16),
                            shape = RoundedCornerShape(14.dp),
                            border = BorderStroke(1.dp, Color(0xFF1E293B)),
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
                                            colors = tacticalChipColors,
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
                                            val hasProducer = state.buildings.any {
                                                it.blueprint == unitType.requiredBuilding && it.buildProgress >= 1f
                                            }
                                            val techOk = !unitType.requiresTechLab || state.hasTechLab
                                            val unlocked = hasProducer && techOk
                                            val hasSupply = state.unitSupplyUsed + unitType.supplyCost <= state.unitSupplyCap
                                            val canAfford = state.scrap >= unitType.costScrap && state.fuel >= unitType.costFuel
                                            val costTag = if (unitType.costFuel > 0) {
                                                "${unitType.costScrap}S ${unitType.costFuel}F"
                                            } else {
                                                "${unitType.costScrap}S"
                                            }
                                            Button(
                                                enabled = unlocked && hasSupply && canAfford,
                                                onClick = {
                                                    if (viewModel.trainUnit(unitType)) {
                                                        haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                                    }
                                                }
                                            ) {
                                                Text(
                                                    when {
                                                        !hasProducer -> "NEED ${unitType.requiredBuilding.displayName}"
                                                        !techOk -> "NEED TECH LAB"
                                                        else -> "${unitType.displayName} ($costTag · ${unitType.supplyCost}SUP)"
                                                    },
                                                    fontSize = 11.sp
                                                )
                                            }
                                        }
                                    } else {
                                        DeployableBlueprint.entries
                                            .filter { it.tab == state.activeDockTab }
                                            .forEach { bp ->
                                                val costLabel = if (bp.costFuel > 0) {
                                                    "${bp.flatCostScrap}S ${bp.costFuel}F"
                                                } else {
                                                    "${bp.flatCostScrap}S"
                                                }
                                                FilterChip(
                                                    selected = state.selectedBlueprint == bp,
                                                    onClick = { viewModel.selectBlueprint(bp) },
                                                    colors = tacticalChipColors,
                                                    label = {
                                                        Text("${bp.displayName} · $costLabel", fontSize = 11.sp)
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

            // 5. Pause Overlay (includes Map Style & District Status)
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
                        modifier = Modifier.fillMaxWidth(0.88f)
                    ) {
                        Column(
                            modifier = Modifier
                                .padding(20.dp)
                                .verticalScroll(rememberScrollState()),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Text(
                                text = "COMMAND PAUSED",
                                color = Color.White,
                                fontSize = 22.sp,
                                fontWeight = FontWeight.ExtraBold
                            )
                            Text(
                                text = "${state.activeSector?.name ?: ""} · Day ${state.dayNight.dayNumber} · ${state.liberatedDistrictCount}/${state.totalDistrictCount} Districts Liberated",
                                color = Color(0xFF94A3B8),
                                fontSize = 12.sp
                            )
                            Text(
                                text = if (tileDiagnostics.lastError != null) {
                                    "Map Tiles: ${tileDiagnostics.loadedTiles} loaded · Err: ${tileDiagnostics.lastError}"
                                } else {
                                    "Map Tiles: ${tileDiagnostics.loadedTiles} loaded (${tileDiagnostics.activeHost.ifBlank { "ready" }})"
                                },
                                color = if (tileDiagnostics.lastError != null) Color(0xFFF59E0B) else Color(0xFF10B981),
                                fontSize = 11.sp
                            )
                            Button(
                                onClick = { viewModel.togglePause() },
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text("RESUME BATTLE", fontWeight = FontWeight.Bold)
                            }
                            OutlinedButton(
                                onClick = { viewModel.cycleMapTileStyle() },
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text("MAP STYLE: ${state.mapTileStyle.displayName}", color = Color(0xFF38BDF8))
                            }
                            OutlinedButton(
                                onClick = { viewModel.prefetchActiveSectorOffline() },
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text("CACHE MAP FOR OFFLINE PLAY", color = Color(0xFF10B981))
                            }
                            OutlinedButton(
                                onClick = { viewModel.saveCurrentCampaign(showBanner = true) },
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text("SAVE CAMPAIGN PROGRESS", color = Color(0xFFF59E0B))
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
                                onClick = { viewModel.saveAndQuitToTitle() },
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text("SAVE & QUIT TO TITLE", color = Color(0xFFEF4444))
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
                            Text("Districts Liberated: ${state.liberatedDistrictCount}/${state.totalDistrictCount} (${state.playerControlPercent}%)", color = Color(0xFF10B981), fontSize = 13.sp)
                            Text("Survived: Day ${state.dayNight.dayNumber} · Wave ${state.waveNumber} (Best: W${state.wallet.bestWave})", color = Color.White, fontSize = 13.sp)
                            Text("Zombies Eliminated: ${state.zombiesEliminated}", color = Color.White, fontSize = 13.sp)
                            Text("Score: ${state.runScore} · Gems Earned: +${state.gemsEarnedThisRun}", color = Color(0xFFF59E0B), fontSize = 13.sp)
                            if (state.firstTimeConquestBonusAwarded) {
                                Text(
                                    text = "★ FIRST-TIME CITY CONQUEST MEDAL (+100 BONUS GEMS)",
                                    color = Color(0xFF22C55E),
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.ExtraBold
                                )
                            }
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

                        Text("CAMPAIGN & CACHED CITIES (${state.wallet.conqueredCityIds.size} CONQUERED)", color = Color(0xFF10B981), fontSize = 12.sp, fontWeight = FontWeight.Bold)
                        state.cachedSectors.forEach { city ->
                            val isConquered = city.id in state.wallet.conqueredCityIds
                            Button(
                                enabled = !state.isTracingCityRoads,
                                onClick = { viewModel.selectCitySector(city) },
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = if (isConquered) Color(0xFF065F46) else Color(0xFF1E293B)
                                ),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(modifier = Modifier.fillMaxWidth()) {
                                    Text(
                                        text = if (isConquered) "★ ${city.name} [CONQUERED]" else city.name,
                                        color = Color.White,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 13.sp
                                    )
                                    Text(
                                        text = "${city.city} · ${city.roads.size} Roads · ${city.districts.size} Districts",
                                        color = Color(0xFFCBD5E1),
                                        fontSize = 11.sp
                                    )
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
