package com.sectorzero.citydefense.presentation.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CutCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.sectorzero.citydefense.domain.model.AndroidTouchActionMode
import com.sectorzero.citydefense.domain.model.CampaignDifficulty
import com.sectorzero.citydefense.domain.model.CityScreenBounds
import com.sectorzero.citydefense.domain.model.CommanderRank
import com.sectorzero.citydefense.domain.model.DayNightPhase
import com.sectorzero.citydefense.domain.model.DeployableBlueprint
import com.sectorzero.citydefense.domain.model.DockTabCategory
import com.sectorzero.citydefense.domain.model.GameScreenPhase
import com.sectorzero.citydefense.domain.model.MapEventType
import com.sectorzero.citydefense.domain.model.SquadStance
import com.sectorzero.citydefense.domain.model.TechResearchId
import com.sectorzero.citydefense.domain.model.TrainableUnitType
import com.sectorzero.citydefense.domain.model.UnitOrderType
import com.sectorzero.citydefense.domain.model.ZombieArchetype
import com.sectorzero.citydefense.domain.usecase.FogOfWarEngine
import com.sectorzero.citydefense.presentation.ui.GameEntityRenderer.drawBlueprintArt
import com.sectorzero.citydefense.presentation.ui.GameEntityRenderer.drawUnitArt
import com.sectorzero.citydefense.presentation.viewmodel.AndroidGameUiState
import com.sectorzero.citydefense.presentation.viewmodel.AndroidGameViewModel
import com.sectorzero.citydefense.presentation.viewmodel.DragPlacementPreview
import kotlin.math.roundToInt

private val SectorZeroDarkScheme = darkColorScheme(
    primary = TacticalPalette.AccentAmber,
    secondary = TacticalPalette.AccentEmerald,
    tertiary = TacticalPalette.AccentCyan,
    background = Color(0xFF070C15),
    surface = Color(0xFF0F172A)
)

@Composable
private fun TacticalMinimap(
    state: AndroidGameUiState,
    cityBounds: CityScreenBounds?,
    viewportSize: IntSize,
    onJumpToWorld: (Float, Float) -> Unit,
    modifier: Modifier = Modifier
) {
    val shape = CutCornerShape(6.dp)
    val minimapFog = remember(state.fogRevision) { buildFogOverlayBitmap(state.fogGrid) }
    Box(
        modifier = modifier
            .size(64.dp)
            .clip(shape)
            .background(Color(0xE0070C15))
            .border(BorderStroke(1.2.dp, Color(0xFF3B4E6B)), shape)
            .padding(3.dp)
    ) {
        Canvas(
            modifier = Modifier
                .fillMaxSize()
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

            // Subtle radar crosshairs
            drawLine(color = Color(0xFF1E293B), start = Offset(mw * 0.5f, 0f), end = Offset(mw * 0.5f, mh), strokeWidth = 1f)
            drawLine(color = Color(0xFF1E293B), start = Offset(0f, mh * 0.5f), end = Offset(mw, mh * 0.5f), strokeWidth = 1f)

            state.districts.forEach { d ->
                if (d.liberated || FogOfWarEngine.isExplored(state.fogGrid, d.hive.normX, d.hive.normY)) {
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
                        drawCircle(color = Color(0xFFFF3B30), radius = 3.0f, center = Offset(d.hive.normX * mw, d.hive.normY * mh))
                    }
                }
            }
            state.zombieBases.forEach { zb ->
                if (!zb.destroyed && FogOfWarEngine.isExplored(state.fogGrid, zb.normX, zb.normY)) {
                    drawRect(
                        color = Color(0xFFEF4444),
                        topLeft = Offset(zb.normX * mw - 2.2f, zb.normY * mh - 2.2f),
                        size = Size(4.4f, 4.4f)
                    )
                }
            }

            // Fog of War overlay directly on Minimap so unexplored sectors stay hidden until scouted!
            drawImage(
                image = minimapFog,
                dstOffset = IntOffset.Zero,
                dstSize = IntSize(mw.roundToInt().coerceAtLeast(1), mh.roundToInt().coerceAtLeast(1)),
                filterQuality = FilterQuality.Low
            )

            drawRect(color = Color(0xFF22C55E), topLeft = Offset(0.5f * mw - 2.5f, 0.5f * mh - 2.5f), size = Size(5f, 5f))
            state.buildings.forEach { b ->
                drawCircle(color = Color(0xFFF59E0B), radius = 1.6f, center = Offset(b.normX * mw, b.normY * mh))
            }
            state.units.forEach { u ->
                drawCircle(
                    color = if (u.selected) Color(0xFF34D399) else Color(0xFF38BDF8),
                    radius = if (u.selected) 2.5f else 1.9f,
                    center = Offset(u.normX * mw, u.normY * mh)
                )
            }
            state.mapEvents.forEach { ev ->
                val evColor = if (ev.type == MapEventType.HELICOPTER_SUPPLY_DROP) Color(0xFFFACC15) else Color(0xFF22D3EE)
                drawCircle(color = evColor, radius = 3.2f, center = Offset(ev.normX * mw, ev.normY * mh))
            }
            state.zombies.forEach { z ->
                if (z.archetype == ZombieArchetype.SIEGE_TITAN && FogOfWarEngine.isVisible(state.fogGrid, z.normX, z.normY)) {
                    drawCircle(color = Color(0xFFF97316), radius = 3.5f, center = Offset(z.normX * mw, z.normY * mh))
                }
            }

            if (cityBounds != null && cityBounds.isValid && viewportSize.width > 0 && viewportSize.height > 0) {
                val (vLeft, vTop) = cityBounds.screenToWorld(0f, 0f)
                val (vRight, vBottom) = cityBounds.screenToWorld(
                    viewportSize.width.toFloat(),
                    viewportSize.height.toFloat()
                )
                val cl = vLeft.coerceIn(0f, 1f) * mw
                val ct = vTop.coerceIn(0f, 1f) * mh
                val cr = vRight.coerceIn(0f, 1f) * mw
                val cb = vBottom.coerceIn(0f, 1f) * mh
                if (cr > cl + 2f && cb > ct + 2f) {
                    drawRect(color = Color(0xCCFFFFFF), topLeft = Offset(cl, ct), size = Size(cr - cl, cb - ct), style = Stroke(width = 1.2f))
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
    val density = LocalDensity.current
    val dragFingerLiftPx = remember(density) { with(density) { 46.dp.toPx() } }
    val dockCancelMarginPx = remember(density) { with(density) { 64.dp.toPx() } }
    var rootSize by remember { mutableStateOf(IntSize.Zero) }
    var cityBounds by remember { mutableStateOf<CityScreenBounds?>(null) }
    var draggingBlueprint by remember { mutableStateOf<DeployableBlueprint?>(null) }
    var dragPreview by remember { mutableStateOf<DragPlacementPreview?>(null) }
    var lastDragScreenPos by remember { mutableStateOf<Offset?>(null) }
    var armoryTabIndex by remember { mutableIntStateOf(0) }
    var isDockExpanded by remember { mutableStateOf(true) }

    fun updateDragGhost(bp: DeployableBlueprint, rawScreenPos: Offset) {
        val liftedPos = Offset(rawScreenPos.x, rawScreenPos.y - dragFingerLiftPx)
        lastDragScreenPos = liftedPos
        val bounds = cityBounds
        if (bounds != null && bounds.isValid) {
            val (nx, ny) = bounds.screenToWorld(liftedPos.x, liftedPos.y)
            dragPreview = viewModel.previewBlueprintPlacement(bp, nx, ny)
        }
    }

    MaterialTheme(colorScheme = SectorZeroDarkScheme) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color(0xFF070C15))
                .onSizeChanged { rootSize = it }
        ) {
            // 1. Live Whole-City Native Compose Map Layer
            SatelliteMapComposable(
                sector = state.activeSector,
                camera = state.camera,
                mapStyle = state.mapTileStyle,
                tileEngine = viewModel.mapTileEngine,
                onBoundsChanged = { cityBounds = it },
                modifier = Modifier.fillMaxSize()
            )

            // 2. 60 FPS Animated Tactical Battlefield Canvas
            TacticalBattleCanvas(
                state = state,
                cityBounds = cityBounds,
                dragPreview = dragPreview,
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
                onBoxSelectUnits = { minX, minY, maxX, maxY ->
                    if (state.phase == GameScreenPhase.PLAYING) {
                        if (viewModel.selectUnitsInWorldRect(minX, minY, maxX, maxY)) {
                            haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                        }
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

            // 3. Cinematic Landscape Title Screen
            if (state.phase == GameScreenPhase.TITLE) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.horizontalGradient(
                                colors = listOf(
                                    Color(0xE8060B14),
                                    Color(0xB8070E1A),
                                    Color(0xD8060B14)
                                )
                            )
                        )
                        .padding(horizontal = 24.dp, vertical = 18.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxSize(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        // Left Hero Column
                        Column(
                            modifier = Modifier.weight(1.25f).padding(end = 20.dp),
                            verticalArrangement = Arrangement.Center
                        ) {
                            Text(
                                text = "TACTICAL SATELLITE RTS // ${state.activeSector?.city?.uppercase() ?: "GLOBAL"}",
                                color = TacticalPalette.AccentAmber,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.ExtraBold,
                                fontFamily = FontFamily.Monospace
                            )
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                text = "TERRADEFEND",
                                color = Color.White,
                                fontSize = 36.sp,
                                fontWeight = FontWeight.Black,
                                letterSpacing = 2.sp
                            )
                            Text(
                                text = "ZOMBIE CITY CONQUEST",
                                color = TacticalPalette.AccentEmerald,
                                fontSize = 16.sp,
                                fontWeight = FontWeight.ExtraBold,
                                fontFamily = FontFamily.Monospace,
                                letterSpacing = 1.5.sp
                            )
                            Spacer(modifier = Modifier.height(10.dp))
                            Text(
                                text = "Explore shrouded whole-city satellite maps through Fog of War, command numbered squads (G1-G3) with box-select & patrol orders, fortify real city highways, and liberate every district.",
                                color = Color(0xFFCBD5E1),
                                fontSize = 12.sp,
                                lineHeight = 17.sp
                            )
                            Spacer(modifier = Modifier.height(14.dp))
                            MilitaryHudPanel(cutSize = 6.dp) {
                                Row(
                                    modifier = Modifier
                                        .horizontalScroll(rememberScrollState())
                                        .padding(horizontal = 12.dp, vertical = 7.dp),
                                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = "${state.wallet.rank.insignia} ${state.wallet.rank.title.uppercase()}",
                                        color = TacticalPalette.AccentAmber,
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Black,
                                        fontFamily = FontFamily.Monospace
                                    )
                                    Text(
                                        text = "${state.wallet.conqueredCityIds.size}/6 CITIES · ${state.wallet.totalStars}★",
                                        color = TacticalPalette.AccentEmerald,
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.ExtraBold,
                                        fontFamily = FontFamily.Monospace
                                    )
                                    Text(
                                        text = "W${state.wallet.bestWave}",
                                        color = Color.White,
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Bold,
                                        fontFamily = FontFamily.Monospace
                                    )
                                    Text(
                                        text = "${state.wallet.gems}G",
                                        color = Color(0xFF38BDF8),
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Bold,
                                        fontFamily = FontFamily.Monospace
                                    )
                                }
                            }
                        }

                        // Right Command Console
                        MilitaryHudPanel(
                            cutSize = 12.dp,
                            borderColor = TacticalPalette.AccentAmber.copy(alpha = 0.65f),
                            modifier = Modifier.weight(0.85f)
                        ) {
                            Column(
                                modifier = Modifier.padding(16.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Text(
                                    text = "COMMAND DEPLOYMENT",
                                    color = TacticalPalette.TextMuted,
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Bold,
                                    fontFamily = FontFamily.Monospace
                                )
                                Text(
                                    text = state.activeSector?.name ?: "Loading Sector...",
                                    color = Color.White,
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )

                                // Tactical Difficulty Tier Selector
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                                ) {
                                    CampaignDifficulty.entries.forEach { diff ->
                                        val active = state.difficulty == diff
                                        val accent = when (diff) {
                                            CampaignDifficulty.STANDARD -> TacticalPalette.AccentEmerald
                                            CampaignDifficulty.VETERAN -> TacticalPalette.AccentAmber
                                            CampaignDifficulty.APOCALYPSE -> TacticalPalette.AccentRed
                                        }
                                        TacticalGameButton(
                                            label = diff.shortLabel,
                                            accentColor = accent,
                                            selected = active,
                                            compact = true,
                                            onClick = { viewModel.selectDifficulty(diff) },
                                            modifier = Modifier.weight(1f)
                                        )
                                    }
                                }

                                state.savedCampaign?.let { snap ->
                                    TacticalGameButton(
                                        label = "RESUME CAMPAIGN",
                                        subLabel = "${snap.sectorName.substringBefore("(").trim()} · D${snap.dayNumber} · ${snap.liberatedCount}/${snap.totalDistricts} DIST",
                                        accentColor = TacticalPalette.AccentEmerald,
                                        solidFill = true,
                                        onClick = {
                                            haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                            viewModel.resumeSavedCampaign()
                                        },
                                        modifier = Modifier.fillMaxWidth()
                                    )
                                }

                                TacticalGameButton(
                                    label = if (state.savedCampaign != null) "START NEW CAMPAIGN" else "DEPLOY TO CITY",
                                    subLabel = "6 DISTRICTS · REAL ROADS",
                                    accentColor = TacticalPalette.AccentAmber,
                                    solidFill = state.savedCampaign == null,
                                    onClick = {
                                        haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                        viewModel.startOrRestartGame()
                                    },
                                    modifier = Modifier.fillMaxWidth()
                                )

                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    TacticalGameButton(
                                        label = "CITY MAP",
                                        accentColor = Color.White,
                                        onClick = { viewModel.setCityPickerVisible(true) },
                                        modifier = Modifier.weight(1f)
                                    )
                                    TacticalGameButton(
                                        label = "ARMORY",
                                        accentColor = Color(0xFF38BDF8),
                                        onClick = { viewModel.setArmoryStoreVisible(true) },
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                            }
                        }
                    }
                }
            } else {
                // ==================== 4. SLIM ZERO-OVERLAP LANDSCAPE RTS HUD ====================
                Box(modifier = Modifier.fillMaxSize().padding(horizontal = 8.dp, vertical = 5.dp)) {

                    // TOP-LEFT: Single-Row Ultra-Slim Telemetry Bar (~26dp tall — leaves battlefield open!)
                    MilitaryHudPanel(
                        cutSize = 5.dp,
                        borderColor = if (state.powerGrid.isLowPower) TacticalPalette.AccentRed else TacticalPalette.BorderSteel,
                        modifier = Modifier.align(Alignment.TopStart)
                    ) {
                        Row(
                            modifier = Modifier
                                .horizontalScroll(rememberScrollState())
                                .padding(horizontal = 8.dp, vertical = 4.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "HQ ${state.primaryHqHp.roundToInt()}",
                                color = TacticalPalette.AccentEmerald,
                                fontSize = 9.5.sp,
                                fontWeight = FontWeight.ExtraBold,
                                fontFamily = FontFamily.Monospace
                            )
                            Text(
                                text = "${state.liberatedDistrictCount}/${state.totalDistrictCount}D",
                                color = Color(0xFF34D399),
                                fontSize = 9.5.sp,
                                fontWeight = FontWeight.ExtraBold,
                                fontFamily = FontFamily.Monospace,
                                modifier = Modifier.clickable { viewModel.setOpsSheetVisible(true) }
                            )
                            Text(
                                text = "FOG ${state.exploredPercent}%",
                                color = Color(0xFF38BDF8),
                                fontSize = 9.sp,
                                fontWeight = FontWeight.ExtraBold,
                                fontFamily = FontFamily.Monospace
                            )
                            val isNight = state.dayNight.phase == DayNightPhase.NIGHT
                            Text(
                                text = "${if (isNight) "NIGHT" else "DAY"}${state.dayNight.dayNumber} ${state.dayNight.secondsRemaining}s",
                                color = if (isNight) Color(0xFFFB7185) else TacticalPalette.AccentYellow,
                                fontSize = 9.sp,
                                fontWeight = FontWeight.ExtraBold,
                                fontFamily = FontFamily.Monospace
                            )
                            val hasBoss = state.zombies.any { it.archetype == ZombieArchetype.SIEGE_TITAN }
                            Text(
                                text = when {
                                    state.breathingSecondsRemaining > 0 -> "W${state.waveNumber} ${state.breathingSecondsRemaining}s"
                                    hasBoss -> "W${state.waveNumber}·BOSS!"
                                    else -> "W${state.waveNumber}·${state.zombies.size}Z"
                                },
                                color = if (hasBoss) Color(0xFFF97316) else Color.White,
                                fontSize = 9.sp,
                                fontWeight = FontWeight.ExtraBold,
                                fontFamily = FontFamily.Monospace
                            )
                            ResourceTelemetryChip(
                                kind = ResourceIconKind.SCRAP,
                                valueText = "${state.scrap}",
                                rateText = "+${state.scrapPerSec.roundToInt()}"
                            )
                            ResourceTelemetryChip(
                                kind = ResourceIconKind.FUEL,
                                valueText = "${state.fuel}"
                            )
                            ResourceTelemetryChip(
                                kind = ResourceIconKind.POWER,
                                valueText = "${state.powerGrid.consumed}/${state.powerGrid.produced}",
                                alertRed = state.powerGrid.isLowPower
                            )
                            ResourceTelemetryChip(
                                kind = ResourceIconKind.SUPPLY,
                                valueText = "${state.unitSupplyUsed + state.queuedSupplyTotal}/${state.unitSupplyCap}"
                            )
                            state.activeResearch?.let { res ->
                                Text(
                                    text = "TECH ${res.remainingSec.roundToInt()}s",
                                    color = Color(0xFFA5B4FC),
                                    fontSize = 8.5.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    fontFamily = FontFamily.Monospace
                                )
                            }
                        }
                    }

                    // TOP-CENTER: Compact Under-Attack Jump Alert + Toast Banner (strictly below 26dp top strip)
                    Row(
                        modifier = Modifier
                            .align(Alignment.TopCenter)
                            .padding(top = 30.dp),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        state.underAttackAlert?.let { ua ->
                            TacticalGameButton(
                                label = "⚠ ${ua.label} · JUMP",
                                accentColor = TacticalPalette.AccentRed,
                                solidFill = true,
                                compact = true,
                                onClick = {
                                    haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                    viewModel.jumpToUnderAttack()
                                }
                            )
                        }
                        state.bannerAlert?.let { alert ->
                            MilitaryHudPanel(
                                cutSize = 5.dp,
                                borderColor = TacticalPalette.AccentAmber
                            ) {
                                Text(
                                    text = alert,
                                    color = Color(0xFFFDE68A),
                                    fontSize = 9.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    fontFamily = FontFamily.Monospace,
                                    modifier = Modifier.padding(horizontal = 9.dp, vertical = 3.dp)
                                )
                            }
                        }
                    }

                    // TOP-RIGHT: Slim Utility Strip + 64dp Minimap + Compact Right Inspector
                    Column(
                        modifier = Modifier.align(Alignment.TopEnd),
                        horizontalAlignment = Alignment.End,
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            TacticalGameButton(
                                label = "OPS",
                                accentColor = TacticalPalette.AccentEmerald,
                                selected = state.showOpsSheet,
                                compact = true,
                                onClick = { viewModel.setOpsSheetVisible(true) }
                            )
                            TacticalGameButton(
                                label = "TECH",
                                accentColor = Color(0xFF818CF8),
                                selected = state.activeResearch != null || state.completedTechs.isNotEmpty(),
                                compact = true,
                                onClick = { viewModel.setTechTreeVisible(true) }
                            )
                            TacticalGameButton(
                                label = "${state.gameSpeed}X",
                                accentColor = if (state.gameSpeed > 1) TacticalPalette.AccentAmber else Color(0xFF94A3B8),
                                selected = state.gameSpeed > 1,
                                compact = true,
                                onClick = { viewModel.toggleGameSpeed() }
                            )
                            TacticalGameButton(
                                label = state.mapTileStyle.shortLabel,
                                accentColor = Color(0xFF38BDF8),
                                compact = true,
                                onClick = { viewModel.cycleMapTileStyle() }
                            )
                            TacticalGameButton(
                                label = if (state.isSoundMuted) "MUTE" else "SFX",
                                accentColor = if (state.isSoundMuted) Color(0xFF94A3B8) else TacticalPalette.AccentEmerald,
                                compact = true,
                                onClick = { viewModel.toggleSoundMuted() }
                            )
                            TacticalGameButton(
                                label = "HQ",
                                accentColor = TacticalPalette.AccentEmerald,
                                compact = true,
                                onClick = { viewModel.recenterCameraOnHq() }
                            )
                            TacticalGameButton(
                                label = if (state.showMinimap) "MAP" else "MAP+",
                                accentColor = Color(0xFFCBD5E1),
                                selected = state.showMinimap,
                                compact = true,
                                onClick = { viewModel.toggleMinimap() }
                            )
                            TacticalGameButton(
                                label = "MENU",
                                accentColor = TacticalPalette.AccentAmber,
                                compact = true,
                                onClick = { viewModel.togglePause() }
                            )
                        }

                        if (state.showMinimap) {
                            TacticalMinimap(
                                state = state,
                                cityBounds = cityBounds,
                                viewportSize = rootSize,
                                onJumpToWorld = { nx, ny -> viewModel.jumpCameraToWorldPoint(nx, ny) }
                            )
                        }

                        // Compact Right-Edge Building Inspector (150dp wide)
                        state.selectedBuilding?.let { b ->
                            val repairCost = viewModel.getSelectedBuildingRepairCost()
                            val salvageRefund = (b.blueprint.flatCostScrap * 0.6f * b.level).roundToInt()
                            MilitaryHudPanel(
                                cutSize = 6.dp,
                                borderColor = Color(0xFF38BDF8),
                                modifier = Modifier.width(152.dp)
                            ) {
                                Column(
                                    modifier = Modifier.padding(6.dp),
                                    verticalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                                        ) {
                                            Canvas(modifier = Modifier.size(18.dp)) {
                                                drawBlueprintArt(b.blueprint, size.width * 0.5f, size.height * 0.5f, size.minDimension * 0.36f)
                                            }
                                            Column {
                                                Text(
                                                    text = b.blueprint.displayName,
                                                    color = Color.White,
                                                    fontSize = 9.sp,
                                                    fontWeight = FontWeight.ExtraBold,
                                                    maxLines = 1
                                                )
                                                Text(
                                                    text = "LV.${b.level} · HP ${b.hp.roundToInt()}/${b.maxHp.roundToInt()}",
                                                    color = TacticalPalette.TextMuted,
                                                    fontSize = 8.sp,
                                                    fontFamily = FontFamily.Monospace
                                                )
                                            }
                                        }
                                        IconButton(
                                            onClick = { viewModel.deselectBuilding() },
                                            modifier = Modifier.size(18.dp)
                                        ) {
                                            Icon(Icons.Default.Close, contentDescription = "Close", tint = Color(0xFF94A3B8))
                                        }
                                    }

                                    TacticalGameButton(
                                        label = if (b.level < 5) "UPG ${b.upgradeCostScrap}S" else "MAX LVL",
                                        accentColor = TacticalPalette.AccentAmber,
                                        solidFill = b.level < 5 && state.scrap >= b.upgradeCostScrap,
                                        enabled = b.level < 5 && state.scrap >= b.upgradeCostScrap,
                                        compact = true,
                                        onClick = {
                                            haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                            viewModel.upgradeSelectedBuilding()
                                        },
                                        modifier = Modifier.fillMaxWidth()
                                    )
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        if (b.blueprint == DeployableBlueprint.INFANTRY_BARRACKS || b.blueprint == DeployableBlueprint.VEHICLE_FACTORY) {
                                            TacticalGameButton(
                                                label = "RALLY",
                                                accentColor = TacticalPalette.AccentEmerald,
                                                selected = state.awaitingRallyBuildingId == b.id,
                                                compact = true,
                                                onClick = { viewModel.beginSettingBuildingRally(b.id) },
                                                modifier = Modifier.weight(1f)
                                            )
                                        }
                                        if (b.blueprint == DeployableBlueprint.TECH_LAB) {
                                            TacticalGameButton(
                                                label = "RESEARCH",
                                                accentColor = Color(0xFF818CF8),
                                                solidFill = true,
                                                compact = true,
                                                onClick = { viewModel.setTechTreeVisible(true) },
                                                modifier = Modifier.weight(1f)
                                            )
                                        }
                                        if (repairCost > 0) {
                                            TacticalGameButton(
                                                label = "FIX ${repairCost}S",
                                                accentColor = Color(0xFF38BDF8),
                                                enabled = state.scrap >= repairCost,
                                                compact = true,
                                                onClick = { viewModel.repairSelectedBuilding() },
                                                modifier = Modifier.weight(1f)
                                            )
                                        }
                                        TacticalGameButton(
                                            label = "SELL +${salvageRefund}S",
                                            accentColor = TacticalPalette.AccentRed,
                                            compact = true,
                                            onClick = { viewModel.salvageSelectedBuilding() },
                                            modifier = Modifier.weight(1f)
                                        )
                                    }
                                }
                            }
                        } ?: state.primarySelectedUnit?.let { unit ->
                            // Compact Right-Edge Selected Unit / Squad Status Card (152dp wide)
                            val selCount = state.selectedUnitCount
                            MilitaryHudPanel(
                                cutSize = 6.dp,
                                borderColor = TacticalPalette.AccentEmerald,
                                modifier = Modifier.width(152.dp)
                            ) {
                                Column(
                                    modifier = Modifier.padding(6.dp),
                                    verticalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                                        ) {
                                            Canvas(modifier = Modifier.size(18.dp)) {
                                                drawUnitArt(unit.unitType, size.width * 0.5f, size.height * 0.5f, size.minDimension / 28f, -0.35f)
                                            }
                                            Column {
                                                Text(
                                                    text = if (selCount > 1) "SQUAD ($selCount UNITS)" else unit.unitType.displayName,
                                                    color = Color.White,
                                                    fontSize = 9.sp,
                                                    fontWeight = FontWeight.ExtraBold,
                                                    maxLines = 1
                                                )
                                                val stars = if (unit.veteranRank > 0) " · ${"★".repeat(unit.veteranRank)}" else ""
                                                Text(
                                                    text = "HP ${unit.hp.roundToInt()}/${unit.maxHp.roundToInt()}$stars",
                                                    color = TacticalPalette.TextMuted,
                                                    fontSize = 8.sp,
                                                    fontFamily = FontFamily.Monospace
                                                )
                                            }
                                        }
                                        IconButton(
                                            onClick = { viewModel.deselectAllUnits() },
                                            modifier = Modifier.size(18.dp)
                                        ) {
                                            Icon(Icons.Default.Close, contentDescription = "Deselect", tint = Color(0xFF94A3B8))
                                        }
                                    }
                                    Text(
                                        text = "ORD:${unit.orderType.shortLabel} · KILLS:${unit.kills}${if (unit.controlGroup > 0) " · G${unit.controlGroup}" else ""}",
                                        color = Color(0xFF6EE7B7),
                                        fontSize = 7.5.sp,
                                        fontWeight = FontWeight.Bold,
                                        fontFamily = FontFamily.Monospace,
                                        maxLines = 1
                                    )
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        TacticalGameButton(
                                            label = "FIND",
                                            accentColor = Color(0xFF38BDF8),
                                            compact = true,
                                            onClick = { viewModel.centerOnSelectedUnits() },
                                            modifier = Modifier.weight(1f)
                                        )
                                        TacticalGameButton(
                                            label = "HOLD",
                                            accentColor = TacticalPalette.AccentAmber,
                                            selected = unit.orderType == UnitOrderType.HOLD,
                                            compact = true,
                                            onClick = { viewModel.orderSelectedUnitsHold() },
                                            modifier = Modifier.weight(1f)
                                        )
                                    }
                                }
                            }
                        }
                    }

                    // LEFT-EDGE COMPACT RAIL: Strictly bounded between top bar (32dp) & bottom dock (56dp) -> ZERO OVERLAP!
                    Column(
                        modifier = Modifier
                            .align(Alignment.CenterStart)
                            .padding(top = 32.dp, bottom = 56.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        val baseBuildingsCount = state.buildings.count { !it.blueprint.requiresRoadPlacement }
                        TacticalGameButton(
                            label = "BUILD",
                            subLabel = "$baseBuildingsCount/${state.maxBuildingSlots}",
                            accentColor = Color(0xFF38BDF8),
                            selected = state.touchActionMode == AndroidTouchActionMode.BUILD_OR_INSPECT,
                            compact = true,
                            onClick = { viewModel.setTouchActionMode(AndroidTouchActionMode.BUILD_OR_INSPECT) },
                            modifier = Modifier.width(56.dp)
                        )
                        TacticalGameButton(
                            label = "CMD",
                            subLabel = "${state.selectedUnitCount}/${state.units.size}",
                            accentColor = TacticalPalette.AccentEmerald,
                            selected = state.touchActionMode == AndroidTouchActionMode.MOVE_ARMY_ON_ROADS,
                            compact = true,
                            onClick = { viewModel.setTouchActionMode(AndroidTouchActionMode.MOVE_ARMY_ON_ROADS) },
                            modifier = Modifier.width(56.dp)
                        )
                        TacticalGameButton(
                            label = if (state.radarScanCooldownSec > 0f) "SC ${state.radarScanCooldownSec.roundToInt()}s" else "SCAN",
                            accentColor = Color(0xFF22D3EE),
                            selected = state.awaitingRadarScanTarget,
                            enabled = state.radarScanCooldownSec <= 0f,
                            compact = true,
                            onClick = { viewModel.toggleRadarScanMode() },
                            modifier = Modifier.width(56.dp)
                        )
                        TacticalGameButton(
                            label = if (state.empPulseCooldownSec > 0f) "EM ${state.empPulseCooldownSec.roundToInt()}s" else "EMP",
                            accentColor = Color(0xFF818CF8),
                            selected = state.awaitingEmpTarget,
                            enabled = state.empPulseCooldownSec <= 0f,
                            compact = true,
                            onClick = { viewModel.toggleEmpPulseMode() },
                            modifier = Modifier.width(56.dp)
                        )
                        if (state.liberatedDistrictCount < state.totalDistrictCount) {
                            TacticalGameButton(
                                label = "RAID",
                                accentColor = TacticalPalette.AccentRed,
                                solidFill = state.units.isNotEmpty(),
                                enabled = state.units.isNotEmpty(),
                                compact = true,
                                onClick = {
                                    if (viewModel.raidNearestHive()) {
                                        haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                    }
                                },
                                modifier = Modifier.width(56.dp)
                            )
                        }
                        TacticalGameButton(
                            label = "W+25",
                            accentColor = TacticalPalette.AccentAmber,
                            compact = true,
                            onClick = { viewModel.callWaveEarly() },
                            modifier = Modifier.width(56.dp)
                        )
                    }

                    // BOTTOM-CENTER: Slim Floating RTS Control Groups (G1/G2/G3 + Orders) + Collapsible Command Dock
                    Column(
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .padding(start = 62.dp, end = 6.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(3.dp)
                    ) {
                        // Compact RTS Unit Control Strip (Control Groups G1-G3 + Per-Unit Orders)
                        if (state.units.isNotEmpty()) {
                            MilitaryHudPanel(
                                cutSize = 5.dp,
                                borderColor = Color(0xFF2D4360)
                            ) {
                                Row(
                                    modifier = Modifier
                                        .horizontalScroll(rememberScrollState())
                                        .padding(horizontal = 5.dp, vertical = 3.dp),
                                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    // Persistent Control Groups G1 / G2 / G3 (tap=recall, 2x tap=focus, long-press=bind!)
                                    for (g in 1..3) {
                                        val gCount = state.controlGroupCount(g)
                                        TacticalGameButton(
                                            label = if (gCount > 0) "G$g:$gCount" else "G$g",
                                            accentColor = if (gCount > 0) TacticalPalette.AccentYellow else Color(0xFF64748B),
                                            selected = gCount > 0 && state.units.any { it.controlGroup == g && it.selected },
                                            compact = true,
                                            onClick = { viewModel.recallControlGroup(g) },
                                            onLongClick = {
                                                haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                                viewModel.assignSelectedToControlGroup(g)
                                            }
                                        )
                                    }
                                    TacticalGameButton(
                                        label = "ALL",
                                        accentColor = TacticalPalette.AccentEmerald,
                                        selected = state.selectedUnitCount == state.units.size && state.units.isNotEmpty(),
                                        compact = true,
                                        onClick = { viewModel.selectAllUnits() }
                                    )
                                    TacticalGameButton(
                                        label = "MV",
                                        accentColor = Color(0xFF38BDF8),
                                        selected = state.activeUnitOrderMode == UnitOrderType.MOVE,
                                        compact = true,
                                        onClick = { viewModel.setActiveUnitOrderMode(UnitOrderType.MOVE) }
                                    )
                                    TacticalGameButton(
                                        label = "A-MV",
                                        accentColor = TacticalPalette.AccentEmerald,
                                        selected = state.activeUnitOrderMode == UnitOrderType.ATTACK_MOVE,
                                        compact = true,
                                        onClick = { viewModel.setActiveUnitOrderMode(UnitOrderType.ATTACK_MOVE) }
                                    )
                                    TacticalGameButton(
                                        label = "PTRL",
                                        accentColor = Color(0xFF22D3EE),
                                        selected = state.activeUnitOrderMode == UnitOrderType.PATROL,
                                        compact = true,
                                        onClick = { viewModel.setActiveUnitOrderMode(UnitOrderType.PATROL) }
                                    )
                                    TacticalGameButton(
                                        label = "HOLD",
                                        accentColor = TacticalPalette.AccentAmber,
                                        selected = state.primarySelectedUnit?.orderType == UnitOrderType.HOLD,
                                        compact = true,
                                        onClick = { viewModel.orderSelectedUnitsHold() }
                                    )
                                    TacticalGameButton(
                                        label = "STOP",
                                        accentColor = TacticalPalette.AccentRed,
                                        compact = true,
                                        onClick = { viewModel.orderSelectedUnitsStop() }
                                    )
                                }
                            }
                        }

                        if (!isDockExpanded) {
                            TacticalGameButton(
                                label = "▲ BUILD / ARMY DOCK",
                                accentColor = TacticalPalette.AccentAmber,
                                compact = true,
                                onClick = { isDockExpanded = true }
                            )
                        } else {
                            MilitaryHudPanel(
                                cutSize = 7.dp,
                                borderColor = TacticalPalette.BorderSteel
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 4.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                                ) {
                                    // Compact 2x2 Category Tabs
                                    Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                        Row(horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                                            TacticalGameButton(
                                                label = "DEF",
                                                accentColor = Color(0xFF38BDF8),
                                                selected = state.activeDockTab == DockTabCategory.DEFENSIVE,
                                                compact = true,
                                                onClick = { viewModel.selectDockTab(DockTabCategory.DEFENSIVE) },
                                                modifier = Modifier.width(42.dp)
                                            )
                                            TacticalGameButton(
                                                label = "BASE",
                                                accentColor = TacticalPalette.AccentAmber,
                                                selected = state.activeDockTab == DockTabCategory.ECONOMY,
                                                compact = true,
                                                onClick = { viewModel.selectDockTab(DockTabCategory.ECONOMY) },
                                                modifier = Modifier.width(42.dp)
                                            )
                                        }
                                        Row(horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                                            TacticalGameButton(
                                                label = "MIL",
                                                accentColor = Color(0xFF818CF8),
                                                selected = state.activeDockTab == DockTabCategory.MILITARY,
                                                compact = true,
                                                onClick = { viewModel.selectDockTab(DockTabCategory.MILITARY) },
                                                modifier = Modifier.width(42.dp)
                                            )
                                            TacticalGameButton(
                                                label = "ARMY",
                                                accentColor = TacticalPalette.AccentEmerald,
                                                selected = state.activeDockTab == DockTabCategory.UNITS,
                                                compact = true,
                                                onClick = { viewModel.selectDockTab(DockTabCategory.UNITS) },
                                                modifier = Modifier.width(42.dp)
                                            )
                                        }
                                    }

                                    // Scrollable Slim Illustrated Sprite Cards
                                    Row(
                                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        if (state.activeDockTab == DockTabCategory.UNITS) {
                                            TrainableUnitType.entries.forEach { unitType ->
                                                val hasProducer = state.buildings.any {
                                                    it.blueprint == unitType.requiredBuilding && it.buildProgress >= 1f
                                                }
                                                val techOk = !unitType.requiresTechLab || state.hasTechLab
                                                val unlocked = hasProducer && techOk
                                                val usedSup = state.unitSupplyUsed + state.queuedSupplyTotal
                                                val hasSupply = usedSup + unitType.supplyCost <= state.unitSupplyCap
                                                val canAfford = state.scrap >= unitType.costScrap && state.fuel >= unitType.costFuel
                                                val lockReason = when {
                                                    !hasProducer -> "NEED ${unitType.requiredBuilding.displayName.substringBefore(" ").uppercase()}"
                                                    !techOk -> "TECH LAB"
                                                    !hasSupply -> "SUP FULL"
                                                    else -> null
                                                }
                                                UnitTrainCard(
                                                    unitType = unitType,
                                                    unlocked = unlocked,
                                                    lockReason = lockReason,
                                                    canTrain = unlocked && hasSupply && canAfford && state.productionQueue.size < 6,
                                                    queuedCount = state.queuedCountFor(unitType),
                                                    trainProgress = state.activeProgressFor(unitType),
                                                    onClick = {
                                                        if (viewModel.trainUnit(unitType)) {
                                                            haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                                        }
                                                    },
                                                    onCancelQueued = {
                                                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                                        viewModel.cancelQueuedUnit(unitType)
                                                    }
                                                )
                                            }
                                        } else {
                                            DeployableBlueprint.entries
                                                .filter { it.tab == state.activeDockTab }
                                                .forEach { bp ->
                                                    val canAfford = state.scrap >= bp.flatCostScrap && state.fuel >= bp.costFuel
                                                    BlueprintBuildCard(
                                                        blueprint = bp,
                                                        selected = state.selectedBlueprint == bp,
                                                        canAfford = canAfford,
                                                        onClick = { viewModel.selectBlueprint(bp) },
                                                        onDragStart = { draggedBp, screenPos ->
                                                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                                            draggingBlueprint = draggedBp
                                                            updateDragGhost(draggedBp, screenPos)
                                                        },
                                                        onDragMove = { screenPos ->
                                                            val activeBp = draggingBlueprint ?: bp
                                                            updateDragGhost(activeBp, screenPos)
                                                        },
                                                        onDragEnd = {
                                                            val activeBp = draggingBlueprint
                                                            val preview = dragPreview
                                                            val dropPos = lastDragScreenPos
                                                            val droppedAboveDock = dropPos != null &&
                                                                (rootSize.height <= 0 || dropPos.y < rootSize.height - dockCancelMarginPx)
                                                            if (activeBp != null && preview != null && droppedAboveDock) {
                                                                val placed = viewModel.tryPlaceBlueprintAt(activeBp, preview.normX, preview.normY)
                                                                if (placed) {
                                                                    haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                                                }
                                                            }
                                                            draggingBlueprint = null
                                                            dragPreview = null
                                                            lastDragScreenPos = null
                                                        },
                                                        onDragCancel = {
                                                            draggingBlueprint = null
                                                            dragPreview = null
                                                            lastDragScreenPos = null
                                                        }
                                                    )
                                                }
                                        }
                                    }

                                    // 1-tap Dock Hide button for full-screen battle view
                                    TacticalGameButton(
                                        label = "▾",
                                        accentColor = Color(0xFF94A3B8),
                                        compact = true,
                                        onClick = { isDockExpanded = false },
                                        modifier = Modifier.width(26.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // 5. Landscape Pause Overlay
            if (state.phase == GameScreenPhase.PAUSED) {
                Box(
                    modifier = Modifier.fillMaxSize().background(Color(0xCC050A12)),
                    contentAlignment = Alignment.Center
                ) {
                    MilitaryHudPanel(
                        cutSize = 12.dp,
                        borderColor = TacticalPalette.AccentAmber,
                        modifier = Modifier.fillMaxWidth(0.68f).fillMaxHeight(0.86f)
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(18.dp)
                                .verticalScroll(rememberScrollState()),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = "TACTICAL COMMAND PAUSED",
                                color = Color.White,
                                fontSize = 19.sp,
                                fontWeight = FontWeight.Black,
                                fontFamily = FontFamily.Monospace
                            )
                            Text(
                                text = "${state.activeSector?.name ?: ""} · Day ${state.dayNight.dayNumber} · ${state.liberatedDistrictCount}/${state.totalDistrictCount} Districts",
                                color = TacticalPalette.TextMuted,
                                fontSize = 11.sp,
                                fontFamily = FontFamily.Monospace
                            )
                            Text(
                                text = if (tileDiagnostics.lastError != null) {
                                    "Map Tiles: ${tileDiagnostics.loadedTiles} loaded · Err: ${tileDiagnostics.lastError}"
                                } else {
                                    "Map Tiles: ${tileDiagnostics.loadedTiles} loaded (${tileDiagnostics.activeHost.ifBlank { "ready" }})"
                                },
                                color = if (tileDiagnostics.lastError != null) TacticalPalette.AccentAmber else TacticalPalette.AccentEmerald,
                                fontSize = 10.sp,
                                fontFamily = FontFamily.Monospace
                            )
                            HorizontalDivider(color = Color(0xFF1E293B))

                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                                TacticalGameButton(
                                    label = "RESUME BATTLE",
                                    accentColor = TacticalPalette.AccentEmerald,
                                    solidFill = true,
                                    onClick = { viewModel.togglePause() },
                                    modifier = Modifier.weight(1f)
                                )
                                TacticalGameButton(
                                    label = "SAVE PROGRESS",
                                    accentColor = TacticalPalette.AccentAmber,
                                    onClick = { viewModel.saveCurrentCampaign(showBanner = true) },
                                    modifier = Modifier.weight(1f)
                                )
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                                TacticalGameButton(
                                    label = "MAP: ${state.mapTileStyle.shortLabel}",
                                    subLabel = state.mapTileStyle.displayName,
                                    accentColor = Color(0xFF38BDF8),
                                    onClick = { viewModel.cycleMapTileStyle() },
                                    modifier = Modifier.weight(1f)
                                )
                                TacticalGameButton(
                                    label = "OFFLINE CACHE",
                                    subLabel = "PRE-FETCH TILES",
                                    accentColor = TacticalPalette.AccentEmerald,
                                    onClick = { viewModel.prefetchActiveSectorOffline() },
                                    modifier = Modifier.weight(1f)
                                )
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                                TacticalGameButton(
                                    label = "ARMORY",
                                    accentColor = Color(0xFF38BDF8),
                                    onClick = { viewModel.setArmoryStoreVisible(true) },
                                    modifier = Modifier.weight(1f)
                                )
                                TacticalGameButton(
                                    label = "SWITCH CITY",
                                    accentColor = Color.White,
                                    onClick = { viewModel.setCityPickerVisible(true) },
                                    modifier = Modifier.weight(1f)
                                )
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                                TacticalGameButton(
                                    label = "RESTART SECTOR",
                                    accentColor = TacticalPalette.AccentAmber,
                                    onClick = { viewModel.startOrRestartGame() },
                                    modifier = Modifier.weight(1f)
                                )
                                TacticalGameButton(
                                    label = "SAVE & QUIT",
                                    accentColor = TacticalPalette.AccentRed,
                                    onClick = { viewModel.saveAndQuitToTitle() },
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }
                    }
                }
            }

            // 6. Victory / Defeat Post-Battle Debrief Overlay
            if (state.phase == GameScreenPhase.GAME_OVER) {
                Box(
                    modifier = Modifier.fillMaxSize().background(Color(0xD9050A12)),
                    contentAlignment = Alignment.Center
                ) {
                    MilitaryHudPanel(
                        cutSize = 14.dp,
                        borderColor = if (state.victoryAchieved) TacticalPalette.AccentEmerald else TacticalPalette.AccentRed,
                        modifier = Modifier.fillMaxWidth(0.70f)
                    ) {
                        Column(
                            modifier = Modifier
                                .verticalScroll(rememberScrollState())
                                .padding(18.dp),
                            verticalArrangement = Arrangement.spacedBy(7.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = if (state.victoryAchieved) "CITY LIBERATED!" else "HQ OVERRUN",
                                    color = if (state.victoryAchieved) TacticalPalette.AccentEmerald else TacticalPalette.AccentRed,
                                    fontSize = 24.sp,
                                    fontWeight = FontWeight.Black,
                                    fontFamily = FontFamily.Monospace
                                )
                                Text(
                                    text = "[${state.difficulty.displayName.uppercase()}]",
                                    color = TacticalPalette.AccentAmber,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    fontFamily = FontFamily.Monospace
                                )
                            }
                            if (state.victoryAchieved) {
                                val stars = state.earnedStarsThisRun.coerceIn(1, 3)
                                val starLine = "★".repeat(stars) + "☆".repeat(3 - stars)
                                Text(
                                    text = "$starLine  CAMPAIGN RATING ($stars/3 STARS)",
                                    color = TacticalPalette.AccentYellow,
                                    fontSize = 15.sp,
                                    fontWeight = FontWeight.Black,
                                    fontFamily = FontFamily.Monospace
                                )
                            }
                            Text(
                                text = "${state.activeSector?.name ?: "City Sector"} · ${state.wallet.rank.insignia} ${state.wallet.rank.title.uppercase()}",
                                color = Color(0xFFCBD5E1),
                                fontSize = 12.sp
                            )
                            HorizontalDivider(color = Color(0xFF1E293B))
                            Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                                Text("DISTRICTS ${state.liberatedDistrictCount}/${state.totalDistrictCount}", color = TacticalPalette.AccentEmerald, fontSize = 11.sp, fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Bold)
                                Text("BASES ${state.destroyedBasesCount}/${state.totalBasesCount}", color = Color(0xFFF97316), fontSize = 11.sp, fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Bold)
                                Text("TECH ${state.completedTechs.size}/4", color = Color(0xFFA5B4FC), fontSize = 11.sp, fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Bold)
                                Text("OBJ ${state.claimedObjectiveIds.size}/6", color = Color(0xFF38BDF8), fontSize = 11.sp, fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Bold)
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                                Text("DAY ${state.dayNight.dayNumber} · WAVE ${state.waveNumber}", color = Color.White, fontSize = 11.sp, fontFamily = FontFamily.Monospace)
                                Text("KILLS ${state.zombiesEliminated}", color = Color.White, fontSize = 11.sp, fontFamily = FontFamily.Monospace)
                                Text("SCORE ${state.runScore} · +${state.gemsEarnedThisRun}G", color = TacticalPalette.AccentAmber, fontSize = 11.sp, fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Bold)
                            }
                            if (state.firstTimeConquestBonusAwarded) {
                                Text(
                                    text = "★ FIRST-TIME CITY CONQUEST MEDAL (+${(100 * state.difficulty.rewardMult).roundToInt()} BONUS GEMS)",
                                    color = TacticalPalette.AccentEmerald,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    fontFamily = FontFamily.Monospace
                                )
                            }
                            Spacer(modifier = Modifier.height(4.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                                TacticalGameButton(
                                    label = "DEPLOY AGAIN",
                                    accentColor = TacticalPalette.AccentAmber,
                                    solidFill = !state.victoryAchieved,
                                    onClick = { viewModel.startOrRestartGame() },
                                    modifier = Modifier.weight(1f)
                                )
                                TacticalGameButton(
                                    label = "ARMORY",
                                    accentColor = Color(0xFF38BDF8),
                                    onClick = { viewModel.setArmoryStoreVisible(true) },
                                    modifier = Modifier.weight(1f)
                                )
                                TacticalGameButton(
                                    label = "NEXT CITY",
                                    accentColor = TacticalPalette.AccentEmerald,
                                    solidFill = state.victoryAchieved,
                                    onClick = { viewModel.deployNextUnconqueredCity() },
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }
                    }
                }
            }

            // 7. City Picker & Global Search Sheet
            if (state.showCityPickerSheet) {
                ModalBottomSheet(onDismissRequest = { viewModel.setCityPickerVisible(false) }) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .verticalScroll(rememberScrollState())
                            .padding(horizontal = 18.dp, vertical = 8.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text(
                            text = "SELECT OR SEARCH ANY CITY ON EARTH",
                            fontWeight = FontWeight.ExtraBold,
                            fontFamily = FontFamily.Monospace,
                            fontSize = 16.sp,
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
                                placeholder = { Text("Search city (e.g. Paris, Isfahan, Shiraz, Dubai)") },
                                singleLine = true,
                                modifier = Modifier.weight(1f)
                            )
                            TacticalGameButton(
                                label = "SEARCH",
                                accentColor = TacticalPalette.AccentAmber,
                                solidFill = true,
                                enabled = !state.isSearchingCities && !state.isTracingCityRoads,
                                onClick = { viewModel.submitCitySearch() }
                            )
                        }

                        if (state.isSearchingCities || state.isTracingCityRoads) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                                Text(
                                    text = if (state.isTracingCityRoads) "Tracing real OSRM roads..." else "Searching OpenStreetMap...",
                                    color = Color(0xFF38BDF8),
                                    fontSize = 12.sp
                                )
                            }
                        }

                        if (state.citySearchResults.isNotEmpty()) {
                            Text("SEARCH RESULTS", color = TacticalPalette.AccentAmber, fontSize = 11.sp, fontWeight = FontWeight.Bold, fontFamily = FontFamily.Monospace)
                            state.citySearchResults.forEach { res ->
                                TacticalGameButton(
                                    label = res.name,
                                    subLabel = res.region.take(48),
                                    accentColor = Color(0xFF38BDF8),
                                    enabled = !state.isTracingCityRoads,
                                    onClick = { viewModel.selectSearchedCity(res) },
                                    modifier = Modifier.fillMaxWidth()
                                )
                            }
                            HorizontalDivider(color = Color(0xFF1E293B))
                        }

                        val nextRank = CommanderRank.nextRankOrNull(state.wallet.rank)
                        Text(
                            text = "CAMPAIGN CITIES (${state.wallet.conqueredCityIds.size}/${state.cachedSectors.size} LIBERATED · ${state.wallet.totalStars}★ · ${state.wallet.rank.title.uppercase()}${if (nextRank != null) " → ${nextRank.title.uppercase()}" else ""})",
                            color = TacticalPalette.AccentEmerald,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            fontFamily = FontFamily.Monospace
                        )
                        state.cachedSectors.forEach { city ->
                            val isConquered = city.id in state.wallet.conqueredCityIds
                            val stars = state.wallet.cityStarRatings[city.id] ?: if (isConquered) 1 else 0
                            val starBadge = if (stars > 0) " " + "★".repeat(stars) + "☆".repeat(3 - stars) else ""
                            TacticalGameButton(
                                label = if (isConquered) "${city.name}$starBadge [LIBERATED]" else city.name,
                                subLabel = "${city.city} · ${city.roads.size} Real Roads · ${city.districts.size} Districts",
                                accentColor = if (isConquered) TacticalPalette.AccentEmerald else TacticalPalette.AccentAmber,
                                selected = state.activeSector?.id == city.id,
                                enabled = !state.isTracingCityRoads,
                                onClick = { viewModel.selectCitySector(city) },
                                modifier = Modifier.fillMaxWidth()
                            )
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
                            .padding(horizontal = 18.dp, vertical = 8.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("DEFENSE ARMORY", fontWeight = FontWeight.Black, fontFamily = FontFamily.Monospace, fontSize = 17.sp, color = Color.White)
                            Text(
                                text = "${state.scrap} SCRAP · ${state.wallet.gems} GEMS",
                                color = TacticalPalette.AccentAmber,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                                fontFamily = FontFamily.Monospace
                            )
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            TacticalGameButton(
                                label = "PERMANENT UPGRADES",
                                accentColor = Color(0xFF38BDF8),
                                selected = armoryTabIndex == 0,
                                onClick = { armoryTabIndex = 0 }
                            )
                            TacticalGameButton(
                                label = "SUPPLY CRATES",
                                accentColor = TacticalPalette.AccentAmber,
                                selected = armoryTabIndex == 1,
                                onClick = { armoryTabIndex = 1 }
                            )
                        }

                        if (armoryTabIndex == 0) {
                            state.wallet.upgrades.forEach { upg ->
                                val scrapCost = upg.nextScrapCost()
                                val gemsCost = upg.nextGemsCost()
                                val canBuy = upg.level < upg.maxLevel &&
                                    state.scrap >= scrapCost &&
                                    state.wallet.gems >= gemsCost
                                MilitaryHudPanel(cutSize = 8.dp, modifier = Modifier.fillMaxWidth()) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth().padding(12.dp),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Column(modifier = Modifier.weight(1f).padding(end = 10.dp)) {
                                            Text(
                                                text = "${upg.name} (LV.${upg.level}/${upg.maxLevel})",
                                                color = Color.White,
                                                fontWeight = FontWeight.Bold,
                                                fontSize = 13.sp
                                            )
                                            Text(upg.description, color = Color(0xFFCBD5E1), fontSize = 11.sp)
                                        }
                                        TacticalGameButton(
                                            label = if (upg.level >= upg.maxLevel) "MAXED" else "UPGRADE",
                                            subLabel = if (upg.level >= upg.maxLevel) null else "${scrapCost}S + ${gemsCost}G",
                                            accentColor = TacticalPalette.AccentEmerald,
                                            solidFill = canBuy,
                                            enabled = canBuy,
                                            onClick = { viewModel.purchasePermanentUpgrade(upg.id) }
                                        )
                                    }
                                }
                            }
                        } else {
                            state.supplyPacks.forEach { pack ->
                                TacticalGameButton(
                                    label = pack.name,
                                    subLabel = "+${pack.scrapReward} SCRAP · +${pack.gemsReward} GEMS",
                                    accentColor = TacticalPalette.AccentAmber,
                                    onClick = { viewModel.claimSupplyPack(pack) },
                                    modifier = Modifier.fillMaxWidth()
                                )
                            }
                        }
                        Spacer(modifier = Modifier.height(16.dp))
                    }
                }
            }
            // 9. Live In-Match Tech Lab Research Tree Sheet
            if (state.showTechTreeSheet) {
                ModalBottomSheet(onDismissRequest = { viewModel.setTechTreeVisible(false) }) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .verticalScroll(rememberScrollState())
                            .padding(horizontal = 18.dp, vertical = 8.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("TECH LAB RESEARCH", fontWeight = FontWeight.Black, fontFamily = FontFamily.Monospace, fontSize = 17.sp, color = Color.White)
                            Text(
                                text = "${state.scrap} SCRAP · ${state.fuel} FUEL",
                                color = TacticalPalette.AccentAmber,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                                fontFamily = FontFamily.Monospace
                            )
                        }
                        if (!state.hasTechLab) {
                            Text(
                                text = "Build a Tech Lab (MIL tab) to unlock live battlefield research upgrades.",
                                color = TacticalPalette.AccentAmber,
                                fontSize = 12.sp
                            )
                        }
                        TechResearchId.entries.forEach { tech ->
                            val isDone = tech in state.completedTechs
                            val isRunning = state.activeResearch?.tech == tech
                            val canStart = state.hasTechLab && !isDone && state.activeResearch == null &&
                                state.scrap >= tech.costScrap && state.fuel >= tech.costFuel
                            MilitaryHudPanel(
                                cutSize = 8.dp,
                                borderColor = when {
                                    isDone -> TacticalPalette.AccentEmerald
                                    isRunning -> Color(0xFF818CF8)
                                    else -> TacticalPalette.BorderSteel
                                },
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth().padding(12.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f).padding(end = 10.dp)) {
                                        Text(
                                            text = "${tech.title} [${tech.shortLabel}]",
                                            color = Color.White,
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 13.sp
                                        )
                                        Text(tech.description, color = Color(0xFFCBD5E1), fontSize = 11.sp)
                                    }
                                    TacticalGameButton(
                                        label = when {
                                            isDone -> "DONE"
                                            isRunning -> "${state.activeResearch?.remainingSec?.roundToInt() ?: 0}s"
                                            else -> "RESEARCH"
                                        },
                                        subLabel = if (isDone || isRunning) null else "${tech.costScrap}S/${tech.costFuel}F",
                                        accentColor = if (isDone) TacticalPalette.AccentEmerald else Color(0xFF818CF8),
                                        solidFill = canStart,
                                        enabled = canStart,
                                        onClick = { viewModel.startTechResearch(tech) }
                                    )
                                }
                            }
                        }
                        Spacer(modifier = Modifier.height(16.dp))
                    }
                }
            }

            // 10. City Liberation & Campaign Operations (OPS) Sheet
            if (state.showOpsSheet) {
                ModalBottomSheet(onDismissRequest = { viewModel.setOpsSheetVisible(false) }) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .verticalScroll(rememberScrollState())
                            .padding(horizontal = 18.dp, vertical = 8.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "CITY LIBERATION OPS",
                                fontWeight = FontWeight.Black,
                                fontFamily = FontFamily.Monospace,
                                fontSize = 17.sp,
                                color = Color.White
                            )
                            Text(
                                text = "${state.playerControlPercent}% · ${state.difficulty.shortLabel}",
                                color = TacticalPalette.AccentEmerald,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.ExtraBold,
                                fontFamily = FontFamily.Monospace
                            )
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                            Text("DISTRICTS ${state.liberatedDistrictCount}/${state.totalDistrictCount}", color = TacticalPalette.AccentEmerald, fontSize = 11.sp, fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Bold)
                            Text("BASES ${state.destroyedBasesCount}/${state.totalBasesCount}", color = Color(0xFFF97316), fontSize = 11.sp, fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Bold)
                            Text("FOG ${state.exploredPercent}%", color = Color(0xFF38BDF8), fontSize = 11.sp, fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Bold)
                        }
                        HorizontalDivider(color = Color(0xFF1E293B))
                        Text(
                            text = "CAMPAIGN OBJECTIVES (${state.claimedObjectiveIds.size}/${state.objectives.size})",
                            color = TacticalPalette.AccentAmber,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.ExtraBold,
                            fontFamily = FontFamily.Monospace
                        )
                        state.objectives.forEach { obj ->
                            MilitaryHudPanel(
                                cutSize = 6.dp,
                                borderColor = if (obj.claimed) TacticalPalette.AccentEmerald else TacticalPalette.BorderSteel,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                                        Text(
                                            text = "${if (obj.claimed) "✓ " else ""}${obj.id.title}",
                                            color = if (obj.claimed) TacticalPalette.AccentEmerald else Color.White,
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 12.sp
                                        )
                                        Text(obj.id.description, color = Color(0xFFCBD5E1), fontSize = 10.sp)
                                    }
                                    Column(horizontalAlignment = Alignment.End) {
                                        Text(
                                            text = if (obj.claimed) "CLAIMED" else "${obj.current}/${obj.target}",
                                            color = if (obj.claimed) TacticalPalette.AccentEmerald else TacticalPalette.AccentYellow,
                                            fontWeight = FontWeight.ExtraBold,
                                            fontFamily = FontFamily.Monospace,
                                            fontSize = 11.sp
                                        )
                                        Text(
                                            text = buildString {
                                                if (obj.id.scrapReward > 0) append("+${obj.id.scrapReward}S ")
                                                if (obj.id.fuelReward > 0) append("+${obj.id.fuelReward}F ")
                                                append("+${obj.id.gemsReward}G")
                                            },
                                            color = Color(0xFF38BDF8),
                                            fontFamily = FontFamily.Monospace,
                                            fontSize = 9.5.sp
                                        )
                                    }
                                }
                            }
                        }
                        HorizontalDivider(color = Color(0xFF1E293B))
                        Text(
                            text = "CITY DISTRICTS & LIBERATION BONUSES",
                            color = TacticalPalette.AccentEmerald,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.ExtraBold,
                            fontFamily = FontFamily.Monospace
                        )
                        state.districts.forEach { d ->
                            val explored = d.liberated || FogOfWarEngine.isExplored(state.fogGrid, d.hive.normX, d.hive.normY)
                            val hpPct = ((d.hive.hp / d.hive.maxHp.coerceAtLeast(1f)) * 100f).roundToInt().coerceIn(0, 100)
                            MilitaryHudPanel(
                                cutSize = 6.dp,
                                borderColor = when {
                                    d.liberated -> TacticalPalette.AccentEmerald
                                    explored -> TacticalPalette.AccentRed
                                    else -> TacticalPalette.BorderSteel
                                },
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 9.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                                        Text(
                                            text = "${if (d.liberated) "★ " else ""}${d.name} [${d.bonusType.shortBadge}]",
                                            color = if (d.liberated) TacticalPalette.AccentEmerald else Color.White,
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 12.sp
                                        )
                                        Text(
                                            text = when {
                                                d.liberated -> "LIBERATED · ${d.bonusType.description}"
                                                explored -> "HIVE ACTIVE (${hpPct}% HP) · Liberate for ${d.bonusType.shortBadge}"
                                                else -> "SHROUDED IN FOG · Scout with Recon Humvee or Radar Scan"
                                            },
                                            color = Color(0xFFCBD5E1),
                                            fontSize = 10.sp
                                        )
                                    }
                                    if (d.liberated) {
                                        TacticalGameButton(
                                            label = "VIEW",
                                            accentColor = TacticalPalette.AccentEmerald,
                                            compact = true,
                                            onClick = { viewModel.jumpToDistrict(d.id) }
                                        )
                                    } else if (explored) {
                                        TacticalGameButton(
                                            label = if (state.units.isNotEmpty()) "RAID" else "VIEW",
                                            accentColor = TacticalPalette.AccentRed,
                                            solidFill = state.units.isNotEmpty(),
                                            compact = true,
                                            onClick = {
                                                if (state.units.isNotEmpty()) viewModel.raidDistrict(d.id)
                                                else viewModel.jumpToDistrict(d.id)
                                            }
                                        )
                                    } else {
                                        Text(
                                            text = "IN FOG",
                                            color = TacticalPalette.TextMuted,
                                            fontFamily = FontFamily.Monospace,
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 10.sp
                                        )
                                    }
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
