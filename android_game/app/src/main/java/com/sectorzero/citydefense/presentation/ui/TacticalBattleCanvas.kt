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
import com.sectorzero.citydefense.domain.model.MapTileStyle
import com.sectorzero.citydefense.domain.model.ProjectileStyle
import com.sectorzero.citydefense.domain.model.ResourceNodeType
import com.sectorzero.citydefense.domain.model.TrainableUnitType
import com.sectorzero.citydefense.domain.model.ZombieArchetype
import com.sectorzero.citydefense.presentation.viewmodel.AndroidGameUiState
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin

/**
 * Hardware-accelerated Jetpack Compose Canvas locked 1:1 to OsmDroid's CityScreenBounds:
 * - Renders 6 City Districts (Fog of War vs Liberated), pulsing Zombie Hives,
 *   Square HQ territory, real OSRM roads, captureable resource nodes,
 *   road barricades, off-road structures, squads, zombies, projectiles, explosions,
 *   and Day/Blood Moon Night atmospheric lighting.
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

        // Optional clean dark blueprint grid in Offline Tactical Grid mode
        if (state.mapTileStyle == MapTileStyle.OFFLINE_GRID) {
            drawRect(color = Color(0xFF090F1A), size = size)
            val steps = 12
            for (i in 0..steps) {
                val frac = i.toFloat() / steps
                val (gx, _) = bounds.worldToScreen(frac, 0f)
                val (_, gy) = bounds.worldToScreen(0f, frac)
                drawLine(
                    color = Color(0xFF1E293B),
                    start = Offset(gx, bounds.topPx),
                    end = Offset(gx, bounds.bottomPx),
                    strokeWidth = 1f
                )
                drawLine(
                    color = Color(0xFF1E293B),
                    start = Offset(bounds.leftPx, gy),
                    end = Offset(bounds.rightPx, gy),
                    strokeWidth = 1f
                )
            }
        }

        // 1. City Perimeter Frame & 6 Named District Zones (Fog of War vs Liberated)
        drawRect(
            color = Color(0x88EF4444),
            topLeft = Offset(bounds.leftPx, bounds.topPx),
            size = Size(bw, bh),
            style = Stroke(width = 2.5f)
        )

        state.districts.forEach { d ->
            val (dl, dtTop) = bounds.worldToScreen(d.centerX - d.halfSpanX, d.centerY - d.halfSpanY)
            val dW = d.halfSpanX * 2f * bw
            val dH = d.halfSpanY * 2f * bh
            if (d.liberated) {
                drawRect(
                    color = Color(0x1E10B981),
                    topLeft = Offset(dl, dtTop),
                    size = Size(dW, dH)
                )
                drawRect(
                    color = Color(0x9922C55E),
                    topLeft = Offset(dl, dtTop),
                    size = Size(dW, dH),
                    style = Stroke(width = 1.8f)
                )
            } else {
                // Hostile district Fog-of-War tint
                drawRect(
                    color = Color(0x467F1D1D),
                    topLeft = Offset(dl, dtTop),
                    size = Size(dW, dH)
                )
                drawRect(
                    color = Color(0x88EF4444),
                    topLeft = Offset(dl, dtTop),
                    size = Size(dW, dH),
                    style = Stroke(width = 1.5f)
                )
            }
        }

        // Player Square HQ Territory Zones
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

        // 2. Real City Road Network Corridors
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

        // 2.2. Surviving Zombie Hives (Destroyable District Cores)
        state.districts.forEach { d ->
            val hive = d.hive
            if (!d.liberated && !hive.destroyed) {
                val (hx, hy) = bounds.worldToScreen(hive.normX, hive.normY)
                val hr = (14f + hive.tier * 2.5f) * scaleRef
                // Crimson danger aura
                drawCircle(
                    color = Color(0x38EF4444),
                    radius = hr + 10f * scaleRef,
                    center = Offset(hx, hy)
                )
                drawCircle(
                    color = Color(0xCCEF4444),
                    radius = hr + 5f * scaleRef,
                    center = Offset(hx, hy),
                    style = Stroke(width = 2f)
                )
                // Hexagonal Hive Core
                val hex = Path().apply {
                    for (i in 0 until 6) {
                        val ang = (i * 60.0) * PI / 180.0
                        val px = hx + cos(ang).toFloat() * hr
                        val py = hy + sin(ang).toFloat() * hr
                        if (i == 0) moveTo(px, py) else lineTo(px, py)
                    }
                    close()
                }
                drawPath(hex, color = Color(0xEE450A0A))
                drawPath(hex, color = Color(0xFFFF3B30), style = Stroke(width = 2.8f))
                drawCircle(
                    color = Color(0xFFFB7185),
                    radius = hr * 0.36f,
                    center = Offset(hx, hy)
                )
                // Hive HP Bar
                val hpRatio = (hive.hp / hive.maxHp.coerceAtLeast(1f)).coerceIn(0f, 1f)
                val barW = hr * 2.4f
                drawRect(
                    color = Color(0xDD090D16),
                    topLeft = Offset(hx - barW * 0.5f, hy - hr - 10f),
                    size = Size(barW, 5f)
                )
                drawRect(
                    color = Color(0xFFEF4444),
                    topLeft = Offset(hx - barW * 0.5f, hy - hr - 10f),
                    size = Size(barW * hpRatio, 5f)
                )
            }
        }

        // 2.5. Captureable Map Resource Nodes (Scrapyards, Fuel Depots, Power Substations)
        state.resourceNodes.forEach { node ->
            val (nx, ny) = bounds.worldToScreen(node.normX, node.normY)
            val nodeColor = when (node.type) {
                ResourceNodeType.SCRAPYARD -> Color(0xFFF59E0B)
                ResourceNodeType.FUEL_DEPOT -> Color(0xFF06B6D4)
                ResourceNodeType.SUBSTATION -> Color(0xFFEAB308)
            }
            val r = 12f * scaleRef
            drawCircle(
                color = if (node.captured) Color(0x3822C55E) else Color(0x2864748B),
                radius = r + 5.5f * scaleRef,
                center = Offset(nx, ny)
            )
            drawCircle(
                color = if (node.captured) Color(0xDD22C55E) else Color(0x9994A3B8),
                radius = r + 5.5f * scaleRef,
                center = Offset(nx, ny),
                style = Stroke(width = if (node.boostedByRefinery) 3.2f else 1.8f)
            )
            val diamond = Path().apply {
                moveTo(nx, ny - r)
                lineTo(nx + r, ny)
                lineTo(nx, ny + r)
                lineTo(nx - r, ny)
                close()
            }
            drawPath(diamond, color = Color(0xEE090D16))
            drawPath(diamond, color = nodeColor, style = Stroke(width = 2.5f))
            drawCircle(
                color = nodeColor,
                radius = 4f * scaleRef,
                center = Offset(nx, ny)
            )
        }

        // Rally Point Marker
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

        // 4. Road Barricades & Off-Road Base Structures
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
                drawCircle(color = Color(0x2238BDF8), radius = rangePx, center = Offset(bx, by))
                drawCircle(color = Color(0xAA38BDF8), radius = rangePx, center = Offset(bx, by), style = Stroke(width = 2f))
            }

            val bColor = when (b.blueprint) {
                DeployableBlueprint.ROAD_BARRICADE -> Color(0xFFFACC15)
                DeployableBlueprint.ROTARY_TURRET -> Color(0xFF38BDF8)
                DeployableBlueprint.RAIL_SNIPER_TOWER -> Color(0xFFF59E0B)
                DeployableBlueprint.CRYO_EMP_PYLON -> Color(0xFFA855F7)
                DeployableBlueprint.MORTAR_BATTERY -> Color(0xFFFB7185)
                DeployableBlueprint.HEAVY_FORTRESS -> Color(0xFFFB923C)
                DeployableBlueprint.POWER_PLANT -> Color(0xFFFDE047)
                DeployableBlueprint.SCRAP_REFINERY -> Color(0xFFEAB308)
                DeployableBlueprint.FORWARD_HQ_BASE -> Color(0xFF22C55E)
                DeployableBlueprint.INFANTRY_BARRACKS -> Color(0xFF10B981)
                DeployableBlueprint.VEHICLE_FACTORY -> Color(0xFF06B6D4)
                DeployableBlueprint.TECH_LAB -> Color(0xFF818CF8)
                DeployableBlueprint.ORBITAL_AIRSTRIKE -> Color(0xFFEF4444)
            }

            val bHalf = when (b.blueprint) {
                DeployableBlueprint.ROAD_BARRICADE -> 11f
                DeployableBlueprint.FORWARD_HQ_BASE, DeployableBlueprint.HEAVY_FORTRESS -> 16f
                else -> 13f
            } * scaleRef

            if (b.blueprint == DeployableBlueprint.ROAD_BARRICADE) {
                drawRect(
                    color = Color(0xFF1E293B),
                    topLeft = Offset(bx - bHalf * 1.25f, by - bHalf * 0.7f),
                    size = Size(bHalf * 2.5f, bHalf * 1.4f)
                )
                drawRect(
                    color = bColor,
                    topLeft = Offset(bx - bHalf * 1.25f, by - bHalf * 0.7f),
                    size = Size(bHalf * 2.5f, bHalf * 1.4f),
                    style = Stroke(width = if (isSelected) 3.8f else 2.5f)
                )
                drawLine(color = bColor, start = Offset(bx - bHalf * 0.8f, by - bHalf * 0.6f), end = Offset(bx - bHalf * 0.2f, by + bHalf * 0.6f), strokeWidth = 2.5f)
                drawLine(color = bColor, start = Offset(bx + bHalf * 0.2f, by - bHalf * 0.6f), end = Offset(bx + bHalf * 0.8f, by + bHalf * 0.6f), strokeWidth = 2.5f)
            } else {
                drawRect(color = Color(0xEE090D16), topLeft = Offset(bx - bHalf, by - bHalf), size = Size(bHalf * 2f, bHalf * 2f))
                drawRect(color = bColor, topLeft = Offset(bx - bHalf, by - bHalf), size = Size(bHalf * 2f, bHalf * 2f), style = Stroke(width = if (isSelected) 4f else 2.2f))
            }

            if (b.buildProgress >= 1f && b.blueprint.fireRatePerSec > 0f) {
                drawLine(
                    color = bColor,
                    start = Offset(bx, by),
                    end = Offset(
                        bx + cos(b.turretAngleRad) * (bHalf + 7.5f * scaleRef),
                        by + sin(b.turretAngleRad) * (bHalf + 7.5f * scaleRef)
                    ),
                    strokeWidth = (if (b.blueprint == DeployableBlueprint.MORTAR_BATTERY) 5f else 3.5f) * scaleRef,
                    cap = StrokeCap.Round
                )
            }

            if (state.powerGrid.isLowPower && b.effectivePowerDelta() < 0) {
                drawCircle(color = Color(0xFFEF4444), radius = 3.5f * scaleRef, center = Offset(bx + bHalf - 3f, by - bHalf + 3f))
            }

            for (lvl in 0 until b.level.coerceAtMost(5)) {
                drawCircle(color = Color(0xFFFBBF24), radius = 2.2f * scaleRef, center = Offset(bx - bHalf + 4f + lvl * (5.5f * scaleRef), by + bHalf + 5f))
            }

            val barW = bHalf * 2f
            if (b.buildProgress < 1f) {
                drawRect(color = Color(0xCC090D16), topLeft = Offset(bx - bHalf, by - bHalf - 8f), size = Size(barW, 4f))
                drawRect(color = Color(0xFF38BDF8), topLeft = Offset(bx - bHalf, by - bHalf - 8f), size = Size(barW * b.buildProgress.coerceIn(0f, 1f), 4f))
            } else if (b.hp < b.maxHp) {
                val hpRatio = (b.hp / b.maxHp.coerceAtLeast(1f)).coerceIn(0f, 1f)
                drawRect(color = Color(0xCC090D16), topLeft = Offset(bx - bHalf, by - bHalf - 8f), size = Size(barW, 4f))
                drawRect(color = if (hpRatio > 0.45f) Color(0xFF22C55E) else Color(0xFFEF4444), topLeft = Offset(bx - bHalf, by - bHalf - 8f), size = Size(barW * hpRatio, 4f))
            }
        }

        // 5. Controllable Military Units
        state.units.forEach { u ->
            val (ux, uy) = bounds.worldToScreen(u.normX, u.normY)
            val uColor = when (u.unitType) {
                TrainableUnitType.RIFLE_SOLDIER -> Color(0xFF10B981)
                TrainableUnitType.FLAME_SQUAD -> Color(0xFFF97316)
                TrainableUnitType.HEAVY_SIEGE_TANK -> Color(0xFF06B6D4)
            }
            val radius = when (u.unitType) {
                TrainableUnitType.HEAVY_SIEGE_TANK -> 11f
                TrainableUnitType.FLAME_SQUAD -> 8.5f
                TrainableUnitType.RIFLE_SOLDIER -> 7.5f
            } * scaleRef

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
                drawCircle(color = Color(0xAAFFFFFF), radius = radius + 3.5f, center = Offset(ux, uy), style = Stroke(width = 1.6f))
            }

            drawCircle(color = uColor, radius = radius, center = Offset(ux, uy))
            drawLine(
                color = Color(0xFF090D16),
                start = Offset(ux, uy),
                end = Offset(ux + cos(u.headingRad) * (radius + 4.5f), uy + sin(u.headingRad) * (radius + 4.5f)),
                strokeWidth = 2.6f,
                cap = StrokeCap.Round
            )

            if (u.hp < u.maxHp) {
                val hpRatio = (u.hp / u.maxHp.coerceAtLeast(1f)).coerceIn(0f, 1f)
                val uBarW = radius * 2.4f
                drawRect(color = Color(0xCC090D16), topLeft = Offset(ux - uBarW * 0.5f, uy - radius - 7f), size = Size(uBarW, 3.5f))
                drawRect(color = Color(0xFF22C55E), topLeft = Offset(ux - uBarW * 0.5f, uy - radius - 7f), size = Size(uBarW * hpRatio, 3.5f))
            }
        }

        // 6. Road-Marching Zombies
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
            drawCircle(color = zColor, radius = zRadius, center = Offset(zx, zy))
            if (z.hp < z.maxHp) {
                val hpRatio = (z.hp / z.maxHp.coerceAtLeast(1f)).coerceIn(0f, 1f)
                val zBarW = zRadius * 2.2f
                drawRect(color = Color(0xCC090D16), topLeft = Offset(zx - zBarW * 0.5f, zy - zRadius - 6f), size = Size(zBarW, 3.5f))
                drawRect(color = Color(0xFFEF4444), topLeft = Offset(zx - zBarW * 0.5f, zy - zRadius - 6f), size = Size(zBarW * hpRatio, 3.5f))
            }
        }

        // 6.5. Blood Moon Night Atmospheric Lighting (under projectiles & explosions so fire glows!)
        val nightAlpha = state.dayNight.nightIntensity * 0.34f
        if (nightAlpha > 0.01f) {
            drawRect(color = Color(0xFF0A0E24).copy(alpha = nightAlpha), size = size)
        }

        // 7. Live Projectiles, Railgun Beams, Mortar Arcs & Acid Spit
        state.projectiles.forEach { p ->
            val (sx, sy) = bounds.worldToScreen(p.startX, p.startY)
            val (ex, ey) = bounds.worldToScreen(p.endX, p.endY)
            val t = p.progress.coerceIn(0f, 1f)
            val curX = sx + (ex - sx) * t
            val curY = sy + (ey - sy) * t

            when (p.style) {
                ProjectileStyle.RAIL_BEAM -> {
                    val alpha = (1f - t).coerceIn(0f, 1f)
                    drawLine(color = Color(0xFFFBBF24).copy(alpha = alpha), start = Offset(sx, sy), end = Offset(ex, ey), strokeWidth = 3.5f * scaleRef, cap = StrokeCap.Round)
                }
                ProjectileStyle.MORTAR_SHELL -> {
                    val arcLift = sin(t * PI).toFloat() * 34f * scaleRef
                    drawCircle(color = Color(0xFFF97316), radius = 5f * scaleRef, center = Offset(curX, curY - arcLift))
                }
                ProjectileStyle.FLAME_STREAM -> {
                    drawLine(color = Color(0xDDF97316), start = Offset(sx, sy), end = Offset(curX, curY), strokeWidth = 6f * scaleRef, cap = StrokeCap.Round)
                }
                ProjectileStyle.CRYO_PULSE -> {
                    drawLine(color = Color(0xEE38BDF8), start = Offset(sx, sy), end = Offset(curX, curY), strokeWidth = 3f * scaleRef, cap = StrokeCap.Round)
                }
                ProjectileStyle.ZOMBIE_ACID -> {
                    drawCircle(color = Color(0xFF84CC16), radius = 4.2f * scaleRef, center = Offset(curX, curY))
                }
                ProjectileStyle.BULLET -> {
                    val tailT = (t - 0.28f).coerceAtLeast(0f)
                    val tx = sx + (ex - sx) * tailT
                    val ty = sy + (ey - sy) * tailT
                    drawLine(color = Color(0xFFFDE68A), start = Offset(tx, ty), end = Offset(curX, curY), strokeWidth = 2.4f * scaleRef, cap = StrokeCap.Round)
                }
            }
        }

        // 8. Expanding Shockwave Explosions
        state.explosions.forEach { ex ->
            val (cx, cy) = bounds.worldToScreen(ex.normX, ex.normY)
            val t = ex.progress.coerceIn(0f, 1f)
            val radiusPx = bounds.worldDistanceToPx(ex.maxRadiusNorm * (0.25f + 0.75f * t))
            val alpha = (1f - t).coerceIn(0f, 1f)
            val baseColor = Color(ex.colorArgb)
            drawCircle(color = baseColor.copy(alpha = alpha * 0.30f), radius = radiusPx, center = Offset(cx, cy))
            drawCircle(color = baseColor.copy(alpha = alpha * 0.88f), radius = radiusPx, center = Offset(cx, cy), style = Stroke(width = 3f * scaleRef))
        }
    }
}
