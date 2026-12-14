package com.sectorzero.citydefense.presentation.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CutCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.abs
import com.sectorzero.citydefense.domain.model.DeployableBlueprint
import com.sectorzero.citydefense.domain.model.TrainableUnitType
import com.sectorzero.citydefense.presentation.ui.GameEntityRenderer.drawBlueprintArt
import com.sectorzero.citydefense.presentation.ui.GameEntityRenderer.drawUnitArt

object TacticalPalette {
    val BgDeep = Color(0xE0070C15)
    val BgPlateTop = Color(0xE6152033)
    val BgPlateBottom = Color(0xEB09101C)
    val BorderSteel = Color(0xFF334763)
    val AccentAmber = Color(0xFFF59E0B)
    val AccentEmerald = Color(0xFF10B981)
    val AccentCyan = Color(0xFF06B6D4)
    val AccentRed = Color(0xFFEF4444)
    val AccentYellow = Color(0xFFFDE047)
    val TextPrimary = Color(0xFFF8FAFC)
    val TextMuted = Color(0xFF94A3B8)
}

/**
 * Custom beveled military-RTS game panel with metallic dark steel gradient.
 */
@Composable
fun MilitaryHudPanel(
    modifier: Modifier = Modifier,
    cutSize: Dp = 6.dp,
    borderColor: Color = TacticalPalette.BorderSteel,
    content: @Composable () -> Unit
) {
    val shape = CutCornerShape(cutSize)
    Box(
        modifier = modifier
            .clip(shape)
            .background(
                Brush.verticalGradient(
                    colors = listOf(TacticalPalette.BgPlateTop, TacticalPalette.BgPlateBottom)
                )
            )
            .border(BorderStroke(1.dp, borderColor), shape)
    ) {
        content()
    }
}

/**
 * Compact chamfered tactical game button sized for unobstructed landscape play.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun TacticalGameButton(
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    onLongClick: (() -> Unit)? = null,
    subLabel: String? = null,
    accentColor: Color = TacticalPalette.AccentAmber,
    selected: Boolean = false,
    enabled: Boolean = true,
    solidFill: Boolean = false,
    compact: Boolean = false
) {
    val shape = CutCornerShape(topStart = 5.dp, bottomEnd = 5.dp, topEnd = 2.dp, bottomStart = 2.dp)
    val bgBrush = when {
        !enabled -> Brush.verticalGradient(listOf(Color(0xB31E293B), Color(0xC20F172A)))
        solidFill -> Brush.verticalGradient(listOf(accentColor, accentColor.copy(alpha = 0.78f)))
        selected -> Brush.verticalGradient(listOf(accentColor.copy(alpha = 0.34f), Color(0xE60C1626)))
        else -> Brush.verticalGradient(listOf(Color(0xE0182438), Color(0xEB0B121F)))
    }
    val borderColor = when {
        !enabled -> Color(0xFF334155)
        selected || solidFill -> accentColor
        else -> Color(0xFF3B4E6B)
    }
    val txtColor = when {
        !enabled -> Color(0xFF64748B)
        solidFill -> Color(0xFF070C15)
        selected -> Color.White
        else -> Color(0xFFE2E8F0)
    }
    val padH = if (compact) 6.dp else 9.dp
    val padV = if (compact) 3.dp else 5.dp

    Box(
        modifier = modifier
            .clip(shape)
            .background(bgBrush)
            .border(BorderStroke(if (selected || solidFill) 1.3.dp else 1.dp, borderColor), shape)
            .then(
                if (onLongClick != null) {
                    Modifier.combinedClickable(enabled = enabled, onClick = onClick, onLongClick = onLongClick)
                } else {
                    Modifier.clickable(enabled = enabled, onClick = onClick)
                }
            )
            .padding(horizontal = padH, vertical = padV),
        contentAlignment = Alignment.Center
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                text = label,
                color = txtColor,
                fontSize = if (compact) 8.5.sp else 9.5.sp,
                fontWeight = FontWeight.ExtraBold,
                fontFamily = FontFamily.Monospace,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                lineHeight = 10.sp
            )
            if (subLabel != null) {
                Text(
                    text = subLabel,
                    color = if (solidFill) Color(0xFF0F172A) else accentColor,
                    fontSize = if (compact) 7.5.sp else 8.5.sp,
                    fontWeight = FontWeight.Bold,
                    fontFamily = FontFamily.Monospace,
                    maxLines = 1,
                    lineHeight = 9.sp
                )
            }
        }
    }
}

enum class ResourceIconKind { SCRAP, FUEL, POWER, SUPPLY, GEMS }

/**
 * Slim single-line resource telemetry chip with custom vector icon.
 */
@Composable
fun ResourceTelemetryChip(
    kind: ResourceIconKind,
    valueText: String,
    rateText: String? = null,
    alertRed: Boolean = false
) {
    val accent = when {
        alertRed -> TacticalPalette.AccentRed
        kind == ResourceIconKind.SCRAP -> TacticalPalette.AccentAmber
        kind == ResourceIconKind.FUEL -> TacticalPalette.AccentCyan
        kind == ResourceIconKind.POWER -> TacticalPalette.AccentYellow
        kind == ResourceIconKind.SUPPLY -> TacticalPalette.AccentEmerald
        else -> Color(0xFF38BDF8)
    }

    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(3.dp)
    ) {
        Canvas(modifier = Modifier.size(10.dp)) {
            val cx = size.width * 0.5f
            val cy = size.height * 0.5f
            val r = size.minDimension * 0.44f
            when (kind) {
                ResourceIconKind.SCRAP -> {
                    drawCircle(color = accent, radius = r, center = Offset(cx, cy))
                    drawCircle(color = Color(0xFF0A111D), radius = r * 0.42f, center = Offset(cx, cy))
                }
                ResourceIconKind.FUEL -> {
                    drawCircle(color = accent, radius = r * 0.85f, center = Offset(cx, cy + r * 0.18f))
                    drawLine(color = accent, start = Offset(cx, cy - r), end = Offset(cx, cy), strokeWidth = 2.4f, cap = StrokeCap.Round)
                }
                ResourceIconKind.POWER -> {
                    drawLine(color = accent, start = Offset(cx + 1.5f, cy - r), end = Offset(cx - 2f, cy + 0.5f), strokeWidth = 2f, cap = StrokeCap.Round)
                    drawLine(color = accent, start = Offset(cx - 2f, cy + 0.5f), end = Offset(cx + 2f, cy + 0.5f), strokeWidth = 2f, cap = StrokeCap.Round)
                    drawLine(color = accent, start = Offset(cx + 2f, cy + 0.5f), end = Offset(cx - 1.5f, cy + r), strokeWidth = 2f, cap = StrokeCap.Round)
                }
                ResourceIconKind.SUPPLY -> {
                    drawCircle(color = accent, radius = r * 0.88f, center = Offset(cx, cy))
                    drawLine(color = Color(0xFF0A111D), start = Offset(cx - r * 0.45f, cy + 0.8f), end = Offset(cx + r * 0.45f, cy + 0.8f), strokeWidth = 1.6f)
                }
                ResourceIconKind.GEMS -> {
                    drawCircle(color = accent, radius = r * 0.85f, center = Offset(cx, cy))
                }
            }
        }
        Text(
            text = valueText,
            color = if (alertRed) TacticalPalette.AccentRed else Color.White,
            fontSize = 9.5.sp,
            fontWeight = FontWeight.ExtraBold,
            fontFamily = FontFamily.Monospace
        )
        if (rateText != null) {
            Text(
                text = rateText,
                color = accent,
                fontSize = 8.sp,
                fontWeight = FontWeight.Bold,
                fontFamily = FontFamily.Monospace
            )
        }
    }
}

/**
 * Slim illustrated RTS build card (58dp wide, ~46dp tall) showing miniature building sprite art.
 */
@Composable
fun BlueprintBuildCard(
    blueprint: DeployableBlueprint,
    selected: Boolean,
    canAfford: Boolean,
    onClick: () -> Unit,
    onDragStart: ((DeployableBlueprint, Offset) -> Unit)? = null,
    onDragMove: ((Offset) -> Unit)? = null,
    onDragEnd: (() -> Unit)? = null,
    onDragCancel: (() -> Unit)? = null
) {
    val shape = CutCornerShape(topStart = 6.dp, bottomEnd = 6.dp, topEnd = 2.dp, bottomStart = 2.dp)
    var cardRootPos by remember { mutableStateOf(Offset.Zero) }
    val latestOnClick by rememberUpdatedState(onClick)
    val latestOnDragStart by rememberUpdatedState(onDragStart)
    val latestOnDragMove by rememberUpdatedState(onDragMove)
    val latestOnDragEnd by rememberUpdatedState(onDragEnd)
    val latestOnDragCancel by rememberUpdatedState(onDragCancel)
    val accent = when (blueprint) {
        DeployableBlueprint.ROAD_BARRICADE -> Color(0xFFFACC15)
        DeployableBlueprint.ROAD_MINEFIELD -> Color(0xFFF97316)
        DeployableBlueprint.ROAD_CHECKPOINT -> Color(0xFF38BDF8)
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

    val costText = if (blueprint.costFuel > 0) {
        "${blueprint.flatCostScrap}S/${blueprint.costFuel}F"
    } else {
        "${blueprint.flatCostScrap}S"
    }

    Column(
        modifier = Modifier
            .width(58.dp)
            .clip(shape)
            .background(
                if (selected) {
                    Brush.verticalGradient(listOf(accent.copy(alpha = 0.30f), Color(0xEB0B1322)))
                } else {
                    Brush.verticalGradient(listOf(Color(0xE0141F32), Color(0xEB09101C)))
                }
            )
            .border(
                BorderStroke(if (selected) 1.5.dp else 1.dp, if (selected) accent else Color(0xFF2C3E58)),
                shape
            )
            .alpha(if (canAfford || selected) 1f else 0.52f)
            .onGloballyPositioned { coords ->
                cardRootPos = coords.positionInRoot()
            }
            .pointerInput(blueprint) {
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    val downPos = down.position
                    val downTime = System.currentTimeMillis()
                    var dragging = false
                    var yieldedToScroll = false

                    while (true) {
                        val event = awaitPointerEvent()
                        val change = event.changes.firstOrNull { it.id == down.id } ?: event.changes.firstOrNull()
                        if (change == null || !change.pressed) {
                            if (dragging) {
                                latestOnDragEnd?.invoke()
                            } else if (!yieldedToScroll) {
                                latestOnClick()
                            }
                            break
                        }

                        val dx = change.position.x - downPos.x
                        val dy = change.position.y - downPos.y
                        val heldMs = System.currentTimeMillis() - downTime

                        if (!dragging && !yieldedToScroll) {
                            if (abs(dx) > 14f && abs(dx) > abs(dy) * 1.15f && heldMs < 180L) {
                                yieldedToScroll = true
                            } else if ((dy < -10f && abs(dy) >= abs(dx) * 0.75f) || (heldMs >= 180L && (abs(dx) > 8f || abs(dy) > 8f))) {
                                dragging = true
                                change.consume()
                                latestOnDragStart?.invoke(blueprint, cardRootPos + change.position)
                            }
                        } else if (dragging) {
                            change.consume()
                            latestOnDragMove?.invoke(cardRootPos + change.position)
                        }
                    }
                    if (dragging) {
                        // Ensure cleanup if coroutine cancels
                    }
                }
            }
            .padding(horizontal = 3.dp, vertical = 3.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Canvas(modifier = Modifier.size(22.dp)) {
            drawBlueprintArt(
                blueprint = blueprint,
                cx = size.width * 0.5f,
                cy = size.height * 0.5f,
                radius = size.minDimension * 0.36f,
                turretAngleRad = -0.55f
            )
        }
        Text(
            text = blueprint.displayName.substringBefore(" "),
            color = Color.White,
            fontSize = 8.sp,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            lineHeight = 9.sp
        )
        Text(
            text = costText,
            color = if (canAfford) TacticalPalette.AccentAmber else TacticalPalette.AccentRed,
            fontSize = 7.5.sp,
            fontWeight = FontWeight.ExtraBold,
            fontFamily = FontFamily.Monospace,
            maxLines = 1,
            lineHeight = 9.sp
        )
    }
}

/**
 * Slim illustrated RTS unit training card (~78dp wide, ~46dp tall).
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun UnitTrainCard(
    unitType: TrainableUnitType,
    unlocked: Boolean,
    lockReason: String?,
    canTrain: Boolean,
    queuedCount: Int = 0,
    trainProgress: Float? = null,
    onClick: () -> Unit,
    onCancelQueued: (() -> Unit)? = null
) {
    val shape = CutCornerShape(topStart = 6.dp, bottomEnd = 6.dp, topEnd = 2.dp, bottomStart = 2.dp)
    val accent = when (unitType) {
        TrainableUnitType.RIFLE_SOLDIER -> TacticalPalette.AccentEmerald
        TrainableUnitType.COMBAT_ENGINEER -> Color(0xFFFACC15)
        TrainableUnitType.RECON_HUMVEE -> Color(0xFF84CC16)
        TrainableUnitType.ROCKET_SQUAD -> Color(0xFFF43F5E)
        TrainableUnitType.SNIPER_TEAM -> Color(0xFFF59E0B)
        TrainableUnitType.FLAME_SQUAD -> Color(0xFFF97316)
        TrainableUnitType.HEAVY_SIEGE_TANK -> TacticalPalette.AccentCyan
    }
    val costText = if (unitType.costFuel > 0) {
        "${unitType.costScrap}S/${unitType.costFuel}F"
    } else {
        "${unitType.costScrap}S"
    }

    Column(
        modifier = Modifier
            .width(78.dp)
            .clip(shape)
            .background(
                Brush.verticalGradient(
                    if (canTrain || queuedCount > 0) listOf(accent.copy(alpha = 0.25f), Color(0xEB0B1322))
                    else listOf(Color(0xE0141F32), Color(0xEB09101C))
                )
            )
            .border(
                BorderStroke(if (canTrain || queuedCount > 0) 1.4.dp else 1.dp, if (canTrain || queuedCount > 0) accent else Color(0xFF334155)),
                shape
            )
            .alpha(if (canTrain || queuedCount > 0) 1f else 0.52f)
            .combinedClickable(
                enabled = canTrain || queuedCount > 0,
                onClick = { if (canTrain) onClick() },
                onLongClick = { if (queuedCount > 0) onCancelQueued?.invoke() }
            )
            .padding(horizontal = 4.dp, vertical = 3.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(contentAlignment = Alignment.TopEnd) {
            Canvas(modifier = Modifier.size(22.dp)) {
                drawUnitArt(
                    unitType = unitType,
                    cx = size.width * 0.5f,
                    cy = size.height * 0.5f,
                    scale = size.minDimension / 32f,
                    headingRad = -0.35f
                )
            }
            if (queuedCount > 0) {
                Text(
                    text = "x$queuedCount",
                    color = TacticalPalette.AccentYellow,
                    fontSize = 7.5.sp,
                    fontWeight = FontWeight.Black,
                    fontFamily = FontFamily.Monospace
                )
            }
        }
        Text(
            text = unitType.displayName.substringBefore(" "),
            color = Color.White,
            fontSize = 8.sp,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            lineHeight = 9.sp
        )
        Text(
            text = if (!unlocked && lockReason != null) lockReason else "$costText·${unitType.supplyCost}P",
            color = if (!unlocked) TacticalPalette.AccentRed else TacticalPalette.AccentAmber,
            fontSize = 7.5.sp,
            fontWeight = FontWeight.ExtraBold,
            fontFamily = FontFamily.Monospace,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            lineHeight = 9.sp
        )
        if (trainProgress != null) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(2.5.dp)
                    .background(Color(0xFF0F172A))
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth(trainProgress.coerceIn(0f, 1f))
                        .height(2.5.dp)
                        .background(accent)
                )
            }
        }
    }
}
