package com.sectorzero.citydefense.presentation.ui

import android.graphics.Bitmap
import android.graphics.Paint
import android.graphics.Typeface
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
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
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import com.sectorzero.citydefense.domain.model.AndroidTouchActionMode
import com.sectorzero.citydefense.domain.model.CityScreenBounds
import com.sectorzero.citydefense.domain.model.DeployableBlueprint
import com.sectorzero.citydefense.domain.model.GameScreenPhase
import com.sectorzero.citydefense.domain.model.MapTileStyle
import com.sectorzero.citydefense.domain.model.ProjectileStyle
import com.sectorzero.citydefense.domain.model.UnitOrderType
import com.sectorzero.citydefense.domain.usecase.FogOfWarEngine
import com.sectorzero.citydefense.presentation.ui.GameEntityRenderer.drawBuildingEntity
import com.sectorzero.citydefense.presentation.ui.GameEntityRenderer.drawMapEvent
import com.sectorzero.citydefense.presentation.ui.GameEntityRenderer.drawMilitaryUnit
import com.sectorzero.citydefense.presentation.ui.GameEntityRenderer.drawPlacementGhost
import com.sectorzero.citydefense.presentation.ui.GameEntityRenderer.drawPrimaryHqCitadel
import com.sectorzero.citydefense.presentation.ui.GameEntityRenderer.drawResourceNode
import com.sectorzero.citydefense.presentation.ui.GameEntityRenderer.drawZombieBase
import com.sectorzero.citydefense.presentation.ui.GameEntityRenderer.drawZombieEntity
import com.sectorzero.citydefense.presentation.ui.GameEntityRenderer.drawZombieHive
import com.sectorzero.citydefense.presentation.viewmodel.AndroidGameUiState
import com.sectorzero.citydefense.presentation.viewmodel.DragPlacementPreview
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sin

fun buildFogOverlayBitmap(fogGrid: ByteArray): ImageBitmap {
    val size = FogOfWarEngine.GRID_SIZE
    val pixels = IntArray(FogOfWarEngine.CELL_COUNT)
    val hasValid = fogGrid.size == FogOfWarEngine.CELL_COUNT
    for (i in 0 until FogOfWarEngine.CELL_COUNT) {
        val state = if (hasValid) fogGrid[i] else FogOfWarEngine.VISIBLE
        pixels[i] = when (state) {
            FogOfWarEngine.UNEXPLORED -> 0xEA040812.toInt() // Deep dark tactical shroud
            FogOfWarEngine.EXPLORED -> 0x6E040812.toInt()   // Dimmed explored intel memory
            else -> 0x00000000                               // Crystal clear live vision
        }
    }
    val bmp = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
    bmp.setPixels(pixels, 0, size, 0, 0, size, size)
    return bmp.asImageBitmap()
}

/**
 * Hardware-accelerated Jetpack Compose Tactical Battlefield Canvas locked 1:1 to CityScreenBounds.
 * Uses GameEntityRenderer for detailed animated buildings, 3-man squads, tanks, zombies & hives.
 */
@Composable
fun TacticalBattleCanvas(
    state: AndroidGameUiState,
    cityBounds: CityScreenBounds?,
    dragPreview: DragPlacementPreview? = null,
    onSingleTap: (normX: Float, normY: Float, worldWidthPx: Float, worldHeightPx: Float) -> Unit,
    onLongPressMoveUnits: (normX: Float, normY: Float) -> Unit,
    onBoxSelectUnits: (minX: Float, minY: Float, maxX: Float, maxY: Float) -> Unit,
    onPanCamera: (dxPx: Float, dyPx: Float, bounds: CityScreenBounds) -> Unit,
    onZoomCamera: (zoomFactor: Float) -> Unit,
    modifier: Modifier = Modifier
) {
    var canvasSize by remember { mutableStateOf(IntSize.Zero) }
    var boxDragStart by remember { mutableStateOf<Offset?>(null) }
    var boxDragEnd by remember { mutableStateOf<Offset?>(null) }
    val fogBitmap = remember(state.fogRevision) { buildFogOverlayBitmap(state.fogGrid) }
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
    val latestOnBoxSelect by rememberUpdatedState(onBoxSelectUnits)
    val latestOnPan by rememberUpdatedState(onPanCamera)
    val latestOnZoom by rememberUpdatedState(onZoomCamera)
    val haptics = LocalHapticFeedback.current
    val startNano = remember { System.nanoTime() }
    val popupPaint = remember {
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
            textAlign = Paint.Align.CENTER
            typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
            setShadowLayer(4f, 0f, 1.5f, android.graphics.Color.BLACK)
        }
    }

    Canvas(
        modifier = modifier
            .onSizeChanged { canvasSize = it }
            .pointerInput(state.activeSector?.id) {
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    val downPos = down.position
                    val downTimeMs = System.currentTimeMillis()
                    var curPos = downPos
                    var boxArmed = false
                    var panMode = false
                    var multiTouch = false
                    var prevCentroid = downPos
                    var prevSpan = 0f

                    val holdTriggerMs = 260L
                    val slopPx = 14f

                    // Phase 1: Wait up to 260ms to distinguish Tap vs Quick Pan vs Hold-to-Box-Select vs Pinch-Zoom
                    while (!boxArmed && !panMode && !multiTouch) {
                        val remaining = holdTriggerMs - (System.currentTimeMillis() - downTimeMs)
                        if (remaining <= 0L) {
                            boxArmed = true
                            haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                            boxDragStart = downPos
                            boxDragEnd = curPos
                            break
                        }
                        val event = withTimeoutOrNull(remaining) { awaitPointerEvent() }
                        if (event == null) {
                            // Finger held steady for 260ms -> arm RTS Box-Select immediately!
                            boxArmed = true
                            haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                            boxDragStart = downPos
                            boxDragEnd = curPos
                            break
                        }
                        val pressed = event.changes.filter { it.pressed }
                        if (pressed.isEmpty()) {
                            // Crisp single tap!
                            val b = latestBounds
                            if (b.isValid) {
                                val (nx, ny) = b.screenToWorld(curPos.x, curPos.y)
                                latestOnTap(nx, ny, b.widthPx, b.heightPx)
                            }
                            return@awaitEachGesture
                        }
                        if (pressed.size >= 2) {
                            multiTouch = true
                            val p0 = pressed[0].position
                            val p1 = pressed[1].position
                            prevCentroid = Offset((p0.x + p1.x) * 0.5f, (p0.y + p1.y) * 0.5f)
                            prevSpan = hypot(p1.x - p0.x, p1.y - p0.y)
                            pressed.forEach { it.consume() }
                            break
                        }
                        val p = pressed[0]
                        curPos = p.position
                        if (hypot(curPos.x - downPos.x, curPos.y - downPos.y) >= slopPx) {
                            panMode = true
                            val b = latestBounds
                            latestOnPan(curPos.x - prevCentroid.x, curPos.y - prevCentroid.y, b)
                            prevCentroid = curPos
                            p.consume()
                            break
                        }
                    }

                    // Phase 2A: Tap-and-Hold-and-Drag RTS Unit Box Selection!
                    if (boxArmed) {
                        while (true) {
                            val event = awaitPointerEvent()
                            val pressed = event.changes.filter { it.pressed }
                            if (pressed.isEmpty()) {
                                val s = boxDragStart
                                val e = boxDragEnd
                                val b = latestBounds
                                if (s != null && e != null && b.isValid && hypot(e.x - s.x, e.y - s.y) >= 14f) {
                                    val (wx1, wy1) = b.screenToWorld(s.x, s.y)
                                    val (wx2, wy2) = b.screenToWorld(e.x, e.y)
                                    latestOnBoxSelect(min(wx1, wx2), min(wy1, wy2), max(wx1, wx2), max(wy1, wy2))
                                }
                                boxDragStart = null
                                boxDragEnd = null
                                return@awaitEachGesture
                            }
                            if (pressed.size >= 2) {
                                // Second finger cancels box-select and hands off to pinch-zoom
                                boxDragStart = null
                                boxDragEnd = null
                                multiTouch = true
                                val p0 = pressed[0].position
                                val p1 = pressed[1].position
                                prevCentroid = Offset((p0.x + p1.x) * 0.5f, (p0.y + p1.y) * 0.5f)
                                prevSpan = hypot(p1.x - p0.x, p1.y - p0.y)
                                pressed.forEach { it.consume() }
                                break
                            }
                            val p = pressed[0]
                            p.consume()
                            boxDragEnd = p.position
                        }
                    }

                    // Phase 2B: Smooth 1-Finger Map Pan & 2-Finger Pinch Zoom
                    while (true) {
                        val event = awaitPointerEvent()
                        val pressed = event.changes.filter { it.pressed }
                        if (pressed.isEmpty()) break

                        var sumX = 0f
                        var sumY = 0f
                        for (c in pressed) {
                            sumX += c.position.x
                            sumY += c.position.y
                            c.consume()
                        }
                        val centroid = Offset(sumX / pressed.size, sumY / pressed.size)
                        val b = latestBounds

                        if (pressed.size >= 2) {
                            val span = hypot(
                                pressed[1].position.x - pressed[0].position.x,
                                pressed[1].position.y - pressed[0].position.y
                            )
                            if (multiTouch && prevSpan > 12f && span > 12f) {
                                val zoomFactor = span / prevSpan
                                if (abs(zoomFactor - 1f) > 0.002f) {
                                    latestOnZoom(zoomFactor)
                                }
                                latestOnPan(centroid.x - prevCentroid.x, centroid.y - prevCentroid.y, b)
                            }
                            multiTouch = true
                            prevSpan = span
                            prevCentroid = centroid
                        } else {
                            if (!multiTouch) {
                                latestOnPan(centroid.x - prevCentroid.x, centroid.y - prevCentroid.y, b)
                            }
                            multiTouch = false
                            prevSpan = 0f
                            prevCentroid = centroid
                        }
                    }
                }
            }
    ) {
        val w = size.width
        val h = size.height
        if (w <= 0f || h <= 0f) return@Canvas

        val animTimeSec = ((System.nanoTime() - startNano) / 1_000_000_000.0).toFloat()
        val bounds = if (cityBounds != null && cityBounds.isValid) {
            cityBounds
        } else {
            CityScreenBounds.fallback(w, h)
        }
        val bw = bounds.widthPx
        val bh = bounds.heightPx
        val camZoom = (state.camera?.zoom ?: 15.0).toFloat()
        val scaleRef = (0.58f + (camZoom - 10.6f) * 0.115f).coerceIn(0.58f, 1.48f)
        val fogEnabled = state.phase != GameScreenPhase.TITLE

        val shakeMag = state.screenShake.coerceIn(0f, 1f) * 9f * scaleRef
        val shakeX = if (shakeMag > 0.2f) sin(animTimeSec * 58f) * shakeMag else 0f
        val shakeY = if (shakeMag > 0.2f) cos(animTimeSec * 67f) * shakeMag else 0f

        translate(left = shakeX, top = shakeY) {
        // Optional clean dark tactical grid in Offline Grid mode
        if (state.mapTileStyle == MapTileStyle.OFFLINE_GRID) {
            drawRect(color = Color(0xFF090F1A), size = size)
            val steps = 12
            for (i in 0..steps) {
                val frac = i.toFloat() / steps
                val (gx, _) = bounds.worldToScreen(frac, 0f)
                val (_, gy) = bounds.worldToScreen(0f, frac)
                drawLine(color = Color(0xFF1E293B), start = Offset(gx, bounds.topPx), end = Offset(gx, bounds.bottomPx), strokeWidth = 1f)
                drawLine(color = Color(0xFF1E293B), start = Offset(bounds.leftPx, gy), end = Offset(bounds.rightPx, gy), strokeWidth = 1f)
            }
        }

        // 1. City Perimeter & 6 Named District Zones (Fog of War vs Liberated)
        drawRect(
            color = Color(0x77EF4444),
            topLeft = Offset(bounds.leftPx, bounds.topPx),
            size = Size(bw, bh),
            style = Stroke(width = 2.2f)
        )

        val dashEffect = PathEffect.dashPathEffect(floatArrayOf(12f, 8f), 0f)
        state.districts.forEach { d ->
            val (dl, dtTop) = bounds.worldToScreen(d.centerX - d.halfSpanX, d.centerY - d.halfSpanY)
            val dW = d.halfSpanX * 2f * bw
            val dH = d.halfSpanY * 2f * bh
            if (d.liberated) {
                drawRect(color = Color(0x2010B981), topLeft = Offset(dl, dtTop), size = Size(dW, dH))
                drawRect(color = Color(0x9922C55E), topLeft = Offset(dl, dtTop), size = Size(dW, dH), style = Stroke(width = 1.8f, pathEffect = dashEffect))
                // Liberated district tactical beacon at former hive coordinates
                val (lx, ly) = bounds.worldToScreen(d.hive.normX, d.hive.normY)
                val beaconR = (9f + sin(animTimeSec * 3.2f) * 2.2f) * scaleRef
                drawCircle(color = Color(0x2A10B981), radius = beaconR * 1.9f, center = Offset(lx, ly))
                drawCircle(color = Color(0xCC34D399), radius = beaconR, center = Offset(lx, ly), style = Stroke(width = 1.8f * scaleRef))
                drawCircle(color = Color(0xFF10B981), radius = 3.5f * scaleRef, center = Offset(lx, ly))
            } else {
                drawRect(color = Color(0x3D7F1D1D), topLeft = Offset(dl, dtTop), size = Size(dW, dH))
                drawRect(color = Color(0x77EF4444), topLeft = Offset(dl, dtTop), size = Size(dW, dH), style = Stroke(width = 1.4f, pathEffect = dashEffect))
            }
        }

        // Player Square HQ Territory Zones
        state.squareHqZones.forEach { sq ->
            val (left, top) = bounds.worldToScreen(sq.centerX - sq.halfSpan, sq.centerY - sq.halfSpan)
            val boxW = sq.halfSpan * 2f * bw
            val boxH = sq.halfSpan * 2f * bh
            drawRect(color = Color(0x1F10B981), topLeft = Offset(left, top), size = Size(boxW, boxH))
            drawRect(color = Color(0xBB22C55E), topLeft = Offset(left, top), size = Size(boxW, boxH), style = Stroke(width = 2.4f))
        }

        // 2. Real Interconnected OSM City Streets (sleek translucent road casing + crisp dashed centerline)
        val roadDash = PathEffect.dashPathEffect(floatArrayOf(9f * scaleRef, 7f * scaleRef), 0f)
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
                    color = Color(0x44090D16),
                    style = Stroke(width = 7.5f * scaleRef, cap = StrokeCap.Round, join = StrokeJoin.Round)
                )
                drawPath(
                    path = path,
                    color = Color(0xB0F59E0B),
                    style = Stroke(width = 1.5f * scaleRef, cap = StrokeCap.Round, join = StrokeJoin.Round, pathEffect = roadDash)
                )
            }
        }

        // 2.2. Pulsing Organic District Zombie Hives (revealed once explored in Fog of War!)
        state.districts.forEach { d ->
            if (!d.liberated && !d.hive.destroyed &&
                (!fogEnabled || FogOfWarEngine.isExplored(state.fogGrid, d.hive.normX, d.hive.normY))
            ) {
                val (hx, hy) = bounds.worldToScreen(d.hive.normX, d.hive.normY)
                drawZombieHive(hive = d.hive, hx = hx, hy = hy, scale = scaleRef, animTimeSec = animTimeSec)
            }
        }

        // 2.3. Fortified Mid-Ring Zombie Outpost Bases (revealed once explored in Fog of War!)
        state.zombieBases.forEach { zb ->
            if (!zb.destroyed && (!fogEnabled || FogOfWarEngine.isExplored(state.fogGrid, zb.normX, zb.normY))) {
                val (zbx, zby) = bounds.worldToScreen(zb.normX, zb.normY)
                drawZombieBase(base = zb, bx = zbx, by = zby, scale = scaleRef, animTimeSec = animTimeSec)
            }
        }

        // 2.5. Illustrated Map Resource Nodes (revealed once explored in Fog of War!)
        state.resourceNodes.forEach { node ->
            if (!fogEnabled || node.captured || FogOfWarEngine.isExplored(state.fogGrid, node.normX, node.normY)) {
                val (nx, ny) = bounds.worldToScreen(node.normX, node.normY)
                drawResourceNode(node = node, nx = nx, ny = ny, scale = scaleRef, animTimeSec = animTimeSec)
            }
        }

        // 2.6. (Map events rendered above Fog layer in section 6.2)

        // Rally Point Tactical Crosshair
        if (state.units.isNotEmpty()) {
            val (rx, ry) = bounds.worldToScreen(state.rallyPointNormX, state.rallyPointNormY)
            val rPulse = 10f * scaleRef + sin(animTimeSec * 4.5f) * 2f * scaleRef
            drawCircle(color = Color(0xBB34D399), radius = rPulse, center = Offset(rx, ry), style = Stroke(width = 1.8f))
            drawLine(color = Color(0xFF34D399), start = Offset(rx - 7f * scaleRef, ry), end = Offset(rx + 7f * scaleRef, ry), strokeWidth = 1.8f)
            drawLine(color = Color(0xFF34D399), start = Offset(rx, ry - 7f * scaleRef), end = Offset(rx, ry + 7f * scaleRef), strokeWidth = 1.8f)
        }

        // 3. Central Primary HQ Citadel
        val (hqX, hqY) = bounds.worldToScreen(0.5f, 0.5f)
        val hqHpRatio = (state.primaryHqHp / state.primaryHqMaxHp.coerceAtLeast(1f)).coerceIn(0f, 1f)
        drawPrimaryHqCitadel(
            cx = hqX,
            cy = hqY,
            scale = scaleRef,
            cannonAngleRad = state.primaryHqCannonAngleRad,
            hpRatio = hqHpRatio,
            animTimeSec = animTimeSec
        )

        // 4. All Deployed Buildings (Fortress perimeters, selected range ring, detailed building art)
        state.buildings.forEach { b ->
            val (bx, by) = bounds.worldToScreen(b.normX, b.normY)
            val isSelected = b.id == state.selectedBuildingId

            if (b.blueprint == DeployableBlueprint.HEAVY_FORTRESS) {
                val span = b.blueprint.squareZoneHalfSpan ?: 0.16f
                val (fl, ft) = bounds.worldToScreen(b.normX - span, b.normY - span)
                drawRect(
                    color = Color(0x44FB923C),
                    topLeft = Offset(fl, ft),
                    size = Size(span * 2f * bw, span * 2f * bh),
                    style = Stroke(width = 1.8f, pathEffect = dashEffect)
                )
            }

            if (isSelected && b.blueprint.baseRangePx > 0f) {
                val rangePx = bounds.worldDistanceToPx(b.blueprint.rangeNorm())
                drawCircle(color = Color(0x1E38BDF8), radius = rangePx, center = Offset(bx, by))
                drawCircle(color = Color(0xAA38BDF8), radius = rangePx, center = Offset(bx, by), style = Stroke(width = 1.8f))
            }

            drawBuildingEntity(
                b = b,
                bx = bx,
                by = by,
                scale = scaleRef,
                isSelected = isSelected,
                isLowPower = state.powerGrid.isLowPower,
                animTimeSec = animTimeSec
            )

            // Active unit training progress arc around Barracks / Tank Plant
            val activeTrain = state.productionQueue.firstOrNull { it.producerBuildingId == b.id }
            if (activeTrain != null) {
                val pr = 19f * scaleRef
                drawArc(
                    color = Color(0xFF34D399),
                    startAngle = -90f,
                    sweepAngle = 360f * activeTrain.progress,
                    useCenter = false,
                    topLeft = Offset(bx - pr, by - pr),
                    size = Size(pr * 2f, pr * 2f),
                    style = Stroke(width = 2.6f * scaleRef, cap = StrokeCap.Round)
                )
            }

            // Custom Per-Building Rally Flag when selected
            if (isSelected && b.customRallyX != null && b.customRallyY != null) {
                val (frx, fry) = bounds.worldToScreen(b.customRallyX, b.customRallyY)
                drawLine(
                    color = Color(0xBB34D399),
                    start = Offset(bx, by),
                    end = Offset(frx, fry),
                    strokeWidth = 2f,
                    pathEffect = dashEffect
                )
                drawLine(color = Color(0xFF34D399), start = Offset(frx, fry), end = Offset(frx, fry - 14f * scaleRef), strokeWidth = 2f)
                drawRect(color = Color(0xFF34D399), topLeft = Offset(frx, fry - 14f * scaleRef), size = Size(8f * scaleRef, 5f * scaleRef))
            }
        }

        // 5. Animated Zombies (visible ONLY inside active Fog of War vision!)
        state.zombies.forEach { z ->
            if (!fogEnabled || FogOfWarEngine.isVisible(state.fogGrid, z.normX, z.normY)) {
                val (zx, zy) = bounds.worldToScreen(z.normX, z.normY)
                val wp = z.streetPath.getOrNull(z.streetPathIndex)
                    ?: state.activeSector?.roads?.getOrNull(z.roadIndex)?.waypoints?.getOrNull(z.waypointIndex)
                val targetX = wp?.x ?: 0.5f
                val targetY = wp?.y ?: 0.5f
                val facing = atan2(targetY - z.normY, targetX - z.normX)
                drawZombieEntity(
                    z = z,
                    zx = zx,
                    zy = zy,
                    facingRad = facing,
                    scale = scaleRef,
                    animTimeSec = animTimeSec
                )
            }
        }

        // 5.5. Smooth Bilinear 3-State Fog of War Shroud across the Whole City
        if (fogEnabled) {
            drawImage(
                image = fogBitmap,
                dstOffset = IntOffset(bounds.leftPx.roundToInt(), bounds.topPx.roundToInt()),
                dstSize = IntSize(bw.roundToInt().coerceAtLeast(1), bh.roundToInt().coerceAtLeast(1)),
                filterQuality = FilterQuality.Medium
            )
        }

        // 6. Friendly Military Squads, Recon Humvees & Siege Tanks (drawn crisp above fog edge + order lines!)
        state.units.forEach { u ->
            val (ux, uy) = bounds.worldToScreen(u.normX, u.normY)
            if (u.selected && u.roadPath.isNotEmpty()) {
                val routeColor = when (u.orderType) {
                    UnitOrderType.PATROL -> Color(0xAA22D3EE)
                    UnitOrderType.FOCUS_TARGET -> Color(0xBBF97316)
                    UnitOrderType.HOLD -> Color(0xAAF59E0B)
                    else -> Color(0x9934D399)
                }
                val p = Path().apply {
                    moveTo(ux, uy)
                    for (idx in u.roadPathIndex until u.roadPath.size) {
                        val (px, py) = bounds.worldToScreen(u.roadPath[idx].x, u.roadPath[idx].y)
                        lineTo(px, py)
                    }
                }
                drawPath(p, color = routeColor, style = Stroke(width = 2.4f, pathEffect = dashEffect))
            }
            if (u.selected && u.orderType == UnitOrderType.PATROL && u.patrolOriginX != null && u.patrolOriginY != null) {
                val (ox, oy) = bounds.worldToScreen(u.patrolOriginX, u.patrolOriginY)
                val (tx, ty) = bounds.worldToScreen(u.rallyX, u.rallyY)
                drawCircle(color = Color(0xCC22D3EE), radius = 5.5f * scaleRef, center = Offset(ox, oy), style = Stroke(width = 1.6f))
                drawCircle(color = Color(0xCC22D3EE), radius = 5.5f * scaleRef, center = Offset(tx, ty), style = Stroke(width = 1.6f))
            }
            drawMilitaryUnit(u = u, ux = ux, uy = uy, scale = scaleRef, animTimeSec = animTimeSec)
        }

        // 6.2. Dynamic Map Events (Radio Beacons pulse clearly even through fog!)
        state.mapEvents.forEach { ev ->
            val (ex, ey) = bounds.worldToScreen(ev.normX, ev.normY)
            drawMapEvent(event = ev, ex = ex, ey = ey, scale = scaleRef, animTimeSec = animTimeSec)
        }

        // 6.3. Active Satellite Radar Sweep Pulses (expanding cyan sonar circles!)
        state.radarSweeps.forEach { rs ->
            val (rx, ry) = bounds.worldToScreen(rs.normX, rs.normY)
            val radPx = bounds.worldDistanceToPx(rs.radiusNorm)
            val sweepPulse = (animTimeSec * 0.9f) % 1f
            drawCircle(color = Color(0x1622D3EE), radius = radPx, center = Offset(rx, ry))
            drawCircle(color = Color(0xAA22D3EE), radius = radPx, center = Offset(rx, ry), style = Stroke(width = 1.8f, pathEffect = dashEffect))
            drawCircle(color = Color(0xFF22D3EE).copy(alpha = (1f - sweepPulse) * 0.65f), radius = radPx * sweepPulse, center = Offset(rx, ry), style = Stroke(width = 2.2f))
        }

        // 6.5. Blood Moon Night Atmospheric Lighting
        val nightAlpha = state.dayNight.nightIntensity * 0.34f
        if (nightAlpha > 0.01f) {
            drawRect(color = Color(0xFF0A0E24).copy(alpha = nightAlpha), size = size)
        }

        // 7. Glowing Projectiles, Railgun Beams, Mortar Arcs & Acid Globs
        state.projectiles.forEach { p ->
            val (sx, sy) = bounds.worldToScreen(p.startX, p.startY)
            val (ex, ey) = bounds.worldToScreen(p.endX, p.endY)
            val t = p.progress.coerceIn(0f, 1f)
            val curX = sx + (ex - sx) * t
            val curY = sy + (ey - sy) * t

            when (p.style) {
                ProjectileStyle.RAIL_BEAM -> {
                    val alpha = (1f - t).coerceIn(0f, 1f)
                    drawLine(color = Color(0xFFF59E0B).copy(alpha = alpha * 0.45f), start = Offset(sx, sy), end = Offset(ex, ey), strokeWidth = 8f * scaleRef, cap = StrokeCap.Round)
                    drawLine(color = Color(0xFFFEF08A).copy(alpha = alpha), start = Offset(sx, sy), end = Offset(ex, ey), strokeWidth = 2.8f * scaleRef, cap = StrokeCap.Round)
                }
                ProjectileStyle.MORTAR_SHELL -> {
                    val arcLift = sin(t * PI).toFloat() * 38f * scaleRef
                    drawCircle(color = Color(0x66F97316), radius = 8f * scaleRef, center = Offset(curX, curY - arcLift))
                    drawCircle(color = Color(0xFFFEF08A), radius = 3.8f * scaleRef, center = Offset(curX, curY - arcLift))
                }
                ProjectileStyle.FLAME_STREAM -> {
                    drawLine(color = Color(0x88EA580C), start = Offset(sx, sy), end = Offset(curX, curY), strokeWidth = 9f * scaleRef, cap = StrokeCap.Round)
                    drawLine(color = Color(0xEEFDE047), start = Offset(sx, sy), end = Offset(curX, curY), strokeWidth = 3.5f * scaleRef, cap = StrokeCap.Round)
                }
                ProjectileStyle.CRYO_PULSE -> {
                    drawLine(color = Color(0x8838BDF8), start = Offset(sx, sy), end = Offset(curX, curY), strokeWidth = 6f * scaleRef, cap = StrokeCap.Round)
                    drawLine(color = Color(0xFFE0F2FE), start = Offset(sx, sy), end = Offset(curX, curY), strokeWidth = 2f * scaleRef, cap = StrokeCap.Round)
                }
                ProjectileStyle.ZOMBIE_ACID -> {
                    drawCircle(color = Color(0x8884CC16), radius = 6.5f * scaleRef, center = Offset(curX, curY))
                    drawCircle(color = Color(0xFFD9F99D), radius = 3f * scaleRef, center = Offset(curX, curY))
                }
                ProjectileStyle.REPAIR_BEAM -> {
                    val alpha = (1f - t * 0.7f).coerceIn(0f, 1f)
                    drawLine(color = Color(0xFF38BDF8).copy(alpha = alpha * 0.55f), start = Offset(sx, sy), end = Offset(ex, ey), strokeWidth = 5.5f * scaleRef, cap = StrokeCap.Round)
                    drawLine(color = Color(0xFFE0F2FE).copy(alpha = alpha), start = Offset(sx, sy), end = Offset(ex, ey), strokeWidth = 2f * scaleRef, cap = StrokeCap.Round)
                    drawCircle(color = Color(0xFF7DD3FC).copy(alpha = alpha), radius = 4f * scaleRef, center = Offset(ex, ey))
                }
                ProjectileStyle.BULLET -> {
                    val tailT = (t - 0.30f).coerceAtLeast(0f)
                    val tx = sx + (ex - sx) * tailT
                    val ty = sy + (ey - sy) * tailT
                    drawLine(color = Color(0xFFF59E0B), start = Offset(tx, ty), end = Offset(curX, curY), strokeWidth = 3.4f * scaleRef, cap = StrokeCap.Round)
                    drawLine(color = Color(0xFFFFFFFF), start = Offset(tx + (curX - tx) * 0.5f, ty + (curY - ty) * 0.5f), end = Offset(curX, curY), strokeWidth = 1.6f * scaleRef, cap = StrokeCap.Round)
                }
            }
        }

        // 8. Layered Shockwave Explosions (white-hot core + blast ring)
        state.explosions.forEach { ex ->
            val (cx, cy) = bounds.worldToScreen(ex.normX, ex.normY)
            val t = ex.progress.coerceIn(0f, 1f)
            val radiusPx = bounds.worldDistanceToPx(ex.maxRadiusNorm * (0.25f + 0.75f * t))
            val alpha = (1f - t).coerceIn(0f, 1f)
            val baseColor = Color(ex.colorArgb)
            drawCircle(color = baseColor.copy(alpha = alpha * 0.34f), radius = radiusPx, center = Offset(cx, cy))
            if (t < 0.45f) {
                drawCircle(
                    color = Color(0xFFFFFFFF).copy(alpha = (1f - t / 0.45f) * 0.75f),
                    radius = radiusPx * 0.42f,
                    center = Offset(cx, cy)
                )
            }
            drawCircle(color = baseColor.copy(alpha = alpha * 0.92f), radius = radiusPx, center = Offset(cx, cy), style = Stroke(width = 3.2f * scaleRef))
        }

        // 9. Floating Combat / Loot / Rank-Up Popups
        if (state.floatingPopups.isNotEmpty()) {
            val nativeCanvas = drawContext.canvas.nativeCanvas
            state.floatingPopups.forEach { pop ->
                val (px, py) = bounds.worldToScreen(pop.normX, pop.normY)
                val t = pop.progress.coerceIn(0f, 1f)
                val alpha = (1f - t * t).coerceIn(0f, 1f)
                popupPaint.textSize = 11.5f * scaleRef * density
                popupPaint.color = Color(pop.colorArgb).copy(alpha = alpha).toArgb()
                nativeCanvas.drawText(pop.text, px, py - 14f * scaleRef - 24f * scaleRef * t, popupPaint)
            }
        }
        // 9.5. Live Drag-to-Place Blueprint Ghost Preview (green=valid, red=blocked + status label)
        if (dragPreview != null) {
            val (gx, gy) = bounds.worldToScreen(dragPreview.normX, dragPreview.normY)
            val rangeNorm = when {
                dragPreview.blueprint == DeployableBlueprint.ORBITAL_AIRSTRIKE -> dragPreview.blueprint.splashRadiusNorm
                dragPreview.blueprint.baseRangePx > 0f -> dragPreview.blueprint.rangeNorm()
                else -> 0f
            }
            val rangePx = if (rangeNorm > 0f) bounds.worldDistanceToPx(rangeNorm) else 0f
            drawPlacementGhost(
                blueprint = dragPreview.blueprint,
                gx = gx,
                gy = gy,
                scale = scaleRef,
                roadAngleRad = dragPreview.roadAngleRad,
                valid = dragPreview.valid,
                rangePx = rangePx,
                animTimeSec = animTimeSec
            )
            val nativeCanvas = drawContext.canvas.nativeCanvas
            popupPaint.textSize = 11f * density
            popupPaint.color = (if (dragPreview.valid) Color(0xFF4ADE80) else Color(0xFFF87171)).toArgb()
            nativeCanvas.drawText(dragPreview.reason, gx, gy - 26f * scaleRef, popupPaint)
        }
        }

        // 10. Active Tap-Hold-Drag RTS Box-Select Rectangle & Live Unit Highlighting
        val bStart = boxDragStart
        val bEnd = boxDragEnd
        if (bStart != null && bEnd != null) {
            val dragLen = hypot(bEnd.x - bStart.x, bEnd.y - bStart.y)
            val nativeCanvas = drawContext.canvas.nativeCanvas
            if (dragLen < 14f) {
                // Armed visual feedback right under finger before dragging
                drawCircle(color = Color(0x4434D399), radius = 22f, center = bStart)
                drawCircle(color = Color(0xFF34D399), radius = 22f, center = bStart, style = Stroke(width = 2.4f))
                popupPaint.textSize = 10.5f * density
                popupPaint.color = Color(0xFF6EE7B7).toArgb()
                nativeCanvas.drawText("DRAG TO SELECT UNITS", bStart.x, bStart.y - 30f, popupPaint)
            } else {
                val left = min(bStart.x, bEnd.x)
                val top = min(bStart.y, bEnd.y)
                val right = max(bStart.x, bEnd.x)
                val bottom = max(bStart.y, bEnd.y)
                val rectW = right - left
                val rectH = bottom - top

                // Live highlight every unit inside the selection box
                var insideCount = 0
                state.units.forEach { u ->
                    if (u.hp > 0f) {
                        val (ux, uy) = bounds.worldToScreen(u.normX, u.normY)
                        if (ux in left..right && uy in top..bottom) {
                            insideCount++
                            drawCircle(color = Color(0x5534D399), radius = 17f * scaleRef, center = Offset(ux, uy))
                            drawCircle(color = Color(0xFF6EE7B7), radius = 17f * scaleRef, center = Offset(ux, uy), style = Stroke(width = 2.2f))
                        }
                    }
                }

                // Translucent emerald RTS selection marquee + corner L-brackets
                drawRect(color = Color(0x2834D399), topLeft = Offset(left, top), size = Size(rectW, rectH))
                drawRect(color = Color(0xFF34D399), topLeft = Offset(left, top), size = Size(rectW, rectH), style = Stroke(width = 2f))
                val brk = min(14f, min(rectW, rectH) * 0.35f)
                val brkColor = Color(0xFFA7F3D0)
                drawLine(brkColor, Offset(left, top), Offset(left + brk, top), strokeWidth = 3.2f)
                drawLine(brkColor, Offset(left, top), Offset(left, top + brk), strokeWidth = 3.2f)
                drawLine(brkColor, Offset(right, top), Offset(right - brk, top), strokeWidth = 3.2f)
                drawLine(brkColor, Offset(right, top), Offset(right, top + brk), strokeWidth = 3.2f)
                drawLine(brkColor, Offset(left, bottom), Offset(left + brk, bottom), strokeWidth = 3.2f)
                drawLine(brkColor, Offset(left, bottom), Offset(left, bottom - brk), strokeWidth = 3.2f)
                drawLine(brkColor, Offset(right, bottom), Offset(right - brk, bottom), strokeWidth = 3.2f)
                drawLine(brkColor, Offset(right, bottom), Offset(right, bottom - brk), strokeWidth = 3.2f)

                popupPaint.textSize = 11f * density
                popupPaint.color = Color(0xFF6EE7B7).toArgb()
                nativeCanvas.drawText(
                    if (insideCount > 0) "SELECT $insideCount UNIT${if (insideCount == 1) "" else "S"}" else "BOX SELECT",
                    (left + right) * 0.5f,
                    top - 10f,
                    popupPaint
                )
            }
        }
    }
}
