package com.sectorzero.citydefense.presentation.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.unit.IntSize
import com.sectorzero.citydefense.domain.model.CityScreenBounds
import com.sectorzero.citydefense.domain.model.DeployableBlueprint
import com.sectorzero.citydefense.domain.model.TrainableUnitType
import com.sectorzero.citydefense.domain.model.ZombieArchetype
import com.sectorzero.citydefense.presentation.viewmodel.AndroidGameUiState
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin

/**
 * Hardware-accelerated Jetpack Compose Canvas locked 1:1 to OsmDroid's CityScreenBounds:
 * - 1-finger drag pans the city satellite map; 2-finger pinch zooms smoothly
 * - 1-finger tap builds/inspects off-road structures or commands road squads
 * - Long-press quick-orders squads along real OSRM streets
 */
@Composable
fun TacticalBattleCanvas(
    state: AndroidGameUiState,
    cityBounds: CityScreenBounds?,
    onSingleTap: (normX: Float, normY: Float, worldWidthPx: Float, worldHeightPx: Float) -> Unit,
    onLongPressMoveUnits: (normX: Float, normY: Float) -> Unit,
    onPanCamera: (dxPx: Float, dyPx: Float, bounds: CityScreenBounds) -> Unit,
    onZoomCamera: (zoomFactor: Float) -> Unit,
    modifier: Modifier = Modifier
) {
    var canvasSize by remember { mutableStateOf(IntSize.Zero) }
    val resolvedBounds = remember(cityBounds, canvasSize) {
        if (cityBounds != null && cityBounds.isValid) {
            cityBounds
        } else {
            CityScreenBounds.fallback(
                canvasSize.width.toFloat().coerceAtLeast(1f),
                canvasSize.height.toFloat().coerceAtLeast(1f)
            )
        }
    }

    val latestBounds by rememberUpdatedState(resolvedBounds)
    val latestOnTap by rememberUpdatedState(onSingleTap)
    val latestOnLongPress by rememberUpdatedState(onLongPressMoveUnits)
    val latestOnPan by rememberUpdatedState(onPanCamera)
    val latestOnZoom by rememberUpdatedState(onZoomCamera)

    Canvas(
        modifier = modifier
            .onSizeChanged { canvasSize = it }
            .pointerInput(state.activeSector?.id) {
                detectTransformGestures { _, pan, zoom, _ ->
                    val b = latestBounds
                    if (abs(zoom - 1f) > 0.002f) {
                        latestOnZoom(zoom)
                    }
                    if (pan != Offset.Zero) {
                        latestOnPan(pan.x, pan.y, b)
                    }
                }
            }
            .pointerInput(state.activeSector?.id) {
                detectTapGestures(
                    onTap = { pos ->
                        val b = latestBounds
                        if (b.isValid) {
                            val (nx, ny) = b.screenToWorld(pos.x, pos.y)
                            latestOnTap(nx, ny, b.widthPx, b.heightPx)
                        }
                    },
                    onLongPress = { pos ->
                        val b = latestBounds
                        if (b.isValid) {
                            val (nx, ny) = b.screenToWorld(pos.x, pos.y)
                            latestOnLongPress(nx, ny)
                        }
                    }
                )
            }
    ) {
        val w = size.width
        val h = size.height
        if (w <= 0f || h <= 0f) return@Canvas

        val bounds = if (cityBounds != null && cityBounds.isValid) {
            cityBounds
        } else {
            CityScreenBounds.fallback(w, h)
        }
        val bw = bounds.widthPx
        val bh = bounds.heightPx
        val scaleRef = ((bw + bh) * 0.5f / 800f).coerceIn(0.65f, 2.2f)

        // 1. Subtle Hostile City Tint inside Sector Perimeter + Border Frame
        drawRect(
            color = Color(0x337F1D1D),
            topLeft = Offset(bounds.leftPx, bounds.topPx),
            size = Size(bw, bh)
        )
        drawRect(
            color = Color(0x88EF4444),
            topLeft = Offset(bounds.leftPx, bounds.topPx),
            size = Size(bw, bh),
            style = Stroke(width = 2.5f)
        )

        // Player-Controlled Square HQ Territory Zones
        state.squareHqZones.forEach { sq ->
            val (left, top) = bounds.worldToScreen(sq.centerX - sq.halfSpan, sq.centerY - sq.halfSpan)
            val boxW = sq.halfSpan * 2f * bw
            val boxH = sq.halfSpan * 2f * bh
            drawRect(
                color = Color(0x2810B981),
                topLeft = Offset(left, top),
                size = Size(boxW, boxH)
            )
            drawRect(
                color = Color(0xCC22C55E),
                topLeft = Offset(left, top),
                size = Size(boxW, boxH),
                style = Stroke(width = 3f)
            )
        }

        // 2. Real City Road Network Corridors (geo-aligned)
        state.activeSector?.roads?.forEach { road ->
            if (road.waypoints.size >= 2) {
                val path = Path().apply {
                    val (sx0, sy0) = bounds.worldToScreen(road.waypoints[0].x, road.waypoints[0].y)
                    moveTo(sx0, sy0)
                    for (i in 1 until road.waypoints.size) {
                        val (sxi, syi) = bounds.worldToScreen(road.waypoints[i].x, road.waypoints[i].y)
                        lineTo(sxi, syi)
                    }
                }
                drawPath(
                    path = path,
                    color = Color(0x700F172A),
                    style = Stroke(width = 16f * scaleRef, cap = StrokeCap.Round)
                )
                drawPath(
                    path = path,
                    color = Color(0xDDF59E0B),
                    style = Stroke(width = 2.5f * scaleRef, cap = StrokeCap.Round)
                )
            }
        }

        // Rally Point Marker (when player has military units)
        if (state.units.isNotEmpty()) {
            val (rx, ry) = bounds.worldToScreen(state.rallyPointNormX, state.rallyPointNormY)
            drawCircle(
                color = Color(0xAA34D399),
                radius = 11f * scaleRef,
                center = Offset(rx, ry),
                style = Stroke(width = 2f)
            )
            drawLine(
                color = Color(0xFF34D399),
                start = Offset(rx - 7f * scaleRef, ry),
                end = Offset(rx + 7f * scaleRef, ry),
                strokeWidth = 2f
            )
            drawLine(
                color = Color(0xFF34D399),
                start = Offset(rx, ry - 7f * scaleRef),
                end = Offset(rx, ry + 7f * scaleRef),
                strokeWidth = 2f
            )
        }

        // 3. Central Primary HQ Bunker & Automated CIWS Cannon at (0.5, 0.5)
        val (hqX, hqY) = bounds.worldToScreen(0.5f, 0.5f)
        val hqCenter = Offset(hqX, hqY)
        val hqHalf = 22f * scaleRef
        drawRect(
            color = Color(0xFF0F172A),
            topLeft = Offset(hqX - hqHalf, hqY - hqHalf),
            size = Size(hqHalf * 2f, hqHalf * 2f)
        )
        drawRect(
            color = Color(0xFF22C55E),
            topLeft = Offset(hqX - hqHalf, hqY - hqHalf),
            size = Size(hqHalf * 2f, hqHalf * 2f),
            style = Stroke(width = 3f)
        )
        drawLine(
            color = Color(0xFFFBBF24),
            start = hqCenter,
            end = Offset(
                hqX + cos(state.primaryHqCannonAngleRad) * (26f * scaleRef),
                hqY + sin(state.primaryHqCannonAngleRad) * (26f * scaleRef)
            ),
            strokeWidth = 5f * scaleRef,
            cap = StrokeCap.Round
        )
        // HQ HP bar
        val hqHpRatio = (state.primaryHqHp / state.primaryHqMaxHp.coerceAtLeast(1f)).coerceIn(0f, 1f)
        val hqBarW = 48f * scaleRef
        drawRect(
            color = Color(0xCC090D16),
            topLeft = Offset(hqX - hqBarW * 0.5f, hqY - hqHalf - 10f),
            size = Size(hqBarW, 5f)
        )
        drawRect(
            color = if (hqHpRatio > 0.45f) Color(0xFF22C55E) else Color(0xFFEF4444),
            topLeft = Offset(hqX - hqBarW * 0.5f, hqY - hqHalf - 10f),
            size = Size(hqBarW * hqHpRatio, 5f)
        )

        // 4. Off-Road Static Buildings (Towers, Fortresses, Refineries, Barracks, Forward HQs)
        state.buildings.forEach { b ->
            val (bx, by) = bounds.worldToScreen(b.normX, b.normY)
            val isSelected = b.id == state.selectedBuildingId

            if (b.blueprint == DeployableBlueprint.HEAVY_FORTRESS) {
                val span = b.blueprint.squareZoneHalfSpan ?: 0.16f
                val (fl, ft) = bounds.worldToScreen(b.normX - span, b.normY - span)
                drawRect(
                    color = Color(0x55FB923C),
                    topLeft = Offset(fl, ft),
                    size = Size(span * 2f * bw, span * 2f * bh),
                    style = Stroke(width = 2f)
                )
            }

            if (isSelected && b.blueprint.baseRangePx > 0f) {
                val rangePx = bounds.worldDistanceToPx(b.blueprint.baseRangePx / 1000f)
                drawCircle(
                    color = Color(0x2238BDF8),
                    radius = rangePx,
                    center = Offset(bx, by)
                )
                drawCircle(
                    color = Color(0xAA38BDF8),
                    radius = rangePx,
                    center = Offset(bx, by),
                    style = Stroke(width = 2f)
                )
            }

            val bColor = when (b.blueprint) {
                DeployableBlueprint.ROTARY_TURRET -> Color(0xFF38BDF8)
                DeployableBlueprint.RAIL_SNIPER_TOWER -> Color(0xFFF59E0B)
                DeployableBlueprint.CRYO_EMP_PYLON -> Color(0xFFA855F7)
                DeployableBlueprint.HEAVY_FORTRESS -> Color(0xFFFB923C)
                DeployableBlueprint.SCRAP_REFINERY -> Color(0xFFEAB308)
                DeployableBlueprint.FORWARD_HQ_BASE -> Color(0xFF22C55E)
                DeployableBlueprint.INFANTRY_BARRACKS -> Color(0xFF10B981)
                DeployableBlueprint.VEHICLE_FACTORY -> Color(0xFF06B6D4)
                DeployableBlueprint.ORBITAL_AIRSTRIKE -> Color(0xFFEF4444)
            }

            val bHalf = (if (b.blueprint == DeployableBlueprint.FORWARD_HQ_BASE || b.blueprint == DeployableBlueprint.HEAVY_FORTRESS) 16f else 13f) * scaleRef
            drawRect(
                color = Color(0xEE090D16),
                topLeft = Offset(bx - bHalf, by - bHalf),
                size = Size(bHalf * 2f, bHalf * 2f)
            )
            drawRect(
                color = bColor,
                topLeft = Offset(bx - bHalf, by - bHalf),
                size = Size(bHalf * 2f, bHalf * 2f),
                style = Stroke(width = if (isSelected) 4f else 2.2f)
            )

            // Turret barrel for combat structures once constructed
            if (b.buildProgress >= 1f && b.blueprint.fireRatePerSec > 0f) {
                drawLine(
                    color = bColor,
                    start = Offset(bx, by),
                    end = Offset(
                        bx + cos(b.turretAngleRad) * (bHalf + 7f * scaleRef),
                        by + sin(b.turretAngleRad) * (bHalf + 7f * scaleRef)
                    ),
                    strokeWidth = 3.5f * scaleRef,
                    cap = StrokeCap.Round
                )
            }

            // Level indicator pips
            for (lvl in 0 until b.level.coerceAtMost(5)) {
                drawCircle(
                    color = Color(0xFFFBBF24),
                    radius = 2.2f * scaleRef,
                    center = Offset(bx - bHalf + 4f + lvl * (5.5f * scaleRef), by + bHalf + 5f)
                )
            }

            // Build progress or HP bar
            val barW = bHalf * 2f
            if (b.buildProgress < 1f) {
                drawRect(
                    color = Color(0xCC090D16),
                    topLeft = Offset(bx - bHalf, by - bHalf - 8f),
                    size = Size(barW, 4f)
                )
                drawRect(
                    color = Color(0xFF38BDF8),
                    topLeft = Offset(bx - bHalf, by - bHalf - 8f),
                    size = Size(barW * b.buildProgress.coerceIn(0f, 1f), 4f)
                )
            } else if (b.hp < b.maxHp) {
                val hpRatio = (b.hp / b.maxHp.coerceAtLeast(1f)).coerceIn(0f, 1f)
                drawRect(
                    color = Color(0xCC090D16),
                    topLeft = Offset(bx - bHalf, by - bHalf - 8f),
                    size = Size(barW, 4f)
                )
                drawRect(
                    color = if (hpRatio > 0.45f) Color(0xFF22C55E) else Color(0xFFEF4444),
                    topLeft = Offset(bx - bHalf, by - bHalf - 8f),
                    size = Size(barW * hpRatio, 4f)
                )
            }
        }

        // 5. Controllable Soldiers & Heavy Siege Tanks along Real Roads
        state.units.forEach { u ->
            val (ux, uy) = bounds.worldToScreen(u.normX, u.normY)
            val isTank = u.unitType == TrainableUnitType.HEAVY_SIEGE_TANK
            val uColor = if (isTank) Color(0xFF06B6D4) else Color(0xFF10B981)
            val radius = (if (isTank) 10.5f else 7.5f) * scaleRef

            if (u.selected && u.roadPath.isNotEmpty()) {
                val p = Path().apply {
                    moveTo(ux, uy)
                    for (idx in u.roadPathIndex until u.roadPath.size) {
                        val (px, py) = bounds.worldToScreen(u.roadPath[idx].x, u.roadPath[idx].y)
                        lineTo(px, py)
                    }
                }
                drawPath(p, color = Color(0x8834D399), style = Stroke(width = 2.2f))
            }

            if (u.selected) {
                drawCircle(
                    color = Color(0xAAFFFFFF),
                    radius = radius + 3.5f,
                    center = Offset(ux, uy),
                    style = Stroke(width = 1.6f)
                )
            }

            drawCircle(
                color = uColor,
                radius = radius,
                center = Offset(ux, uy)
            )
            drawLine(
                color = Color(0xFF090D16),
                start = Offset(ux, uy),
                end = Offset(
                    ux + cos(u.headingRad) * (radius + 4f),
                    uy + sin(u.headingRad) * (radius + 4f)
                ),
                strokeWidth = 2.5f,
                cap = StrokeCap.Round
            )
        }

        // 6. Road-Marching Zombies (archetype color/size + HP bar)
        state.zombies.forEach { z ->
            val (zx, zy) = bounds.worldToScreen(z.normX, z.normY)
            val zRadius = when (z.archetype) {
                ZombieArchetype.WALKER -> 7.5f
                ZombieArchetype.RUNNER -> 6f
                ZombieArchetype.SPITTER -> 7f
                ZombieArchetype.JUGGERNAUT -> 12f
            } * scaleRef
            val zColor = when {
                z.slowTimer > 0f -> Color(0xFF38BDF8)
                z.archetype == ZombieArchetype.WALKER -> Color(0xFFEF4444)
                z.archetype == ZombieArchetype.RUNNER -> Color(0xFFF97316)
                z.archetype == ZombieArchetype.SPITTER -> Color(0xFF84CC16)
                else -> Color(0xFF991B1B)
            }
            drawCircle(
                color = zColor,
                radius = zRadius,
                center = Offset(zx, zy)
            )
            if (z.hp < z.maxHp) {
                val hpRatio = (z.hp / z.maxHp.coerceAtLeast(1f)).coerceIn(0f, 1f)
                val zBarW = zRadius * 2.2f
                drawRect(
                    color = Color(0xCC090D16),
                    topLeft = Offset(zx - zBarW * 0.5f, zy - zRadius - 6f),
                    size = Size(zBarW, 3.5f)
                )
                drawRect(
                    color = Color(0xFFEF4444),
                    topLeft = Offset(zx - zBarW * 0.5f, zy - zRadius - 6f),
                    size = Size(zBarW * hpRatio, 3.5f)
                )
            }
        }
    }
}
