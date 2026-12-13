package com.sectorzero.citydefense.presentation.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CutCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.sectorzero.citydefense.domain.model.DeployableBlueprint
import com.sectorzero.citydefense.domain.model.TrainableUnitType
import com.sectorzero.citydefense.presentation.ui.GameEntityRenderer.drawBlueprintArt
import com.sectorzero.citydefense.presentation.ui.GameEntityRenderer.drawUnitArt

object TacticalPalette {
    val BgDeep = Color(0xEB070C15)
    val BgPlateTop = Color(0xF0172336)
    val BgPlateBottom = Color(0xF50A111D)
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
    cutSize: Dp = 8.dp,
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
            .border(BorderStroke(1.2.dp, borderColor), shape)
    ) {
        content()
    }
}

/**
 * Custom chamfered tactical game button (replaces generic Material chips & outlined buttons).
 */
@Composable
fun TacticalGameButton(
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    subLabel: String? = null,
    accentColor: Color = TacticalPalette.AccentAmber,
    selected: Boolean = false,
    enabled: Boolean = true,
    solidFill: Boolean = false
) {
    val shape = CutCornerShape(topStart = 7.dp, bottomEnd = 7.dp, topEnd = 2.dp, bottomStart = 2.dp)
    val bgBrush = when {
        !enabled -> Brush.verticalGradient(listOf(Color(0xBB1E293B), Color(0xCC0F172A)))
        solidFill -> Brush.verticalGradient(listOf(accentColor, accentColor.copy(alpha = 0.78f)))
        selected -> Brush.verticalGradient(listOf(accentColor.copy(alpha = 0.34f), Color(0xEE0C1626)))
        else -> Brush.verticalGradient(listOf(Color(0xEE182438), Color(0xF20B121F)))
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

    Box(
        modifier = modifier
            .clip(shape)
            .background(bgBrush)
            .border(BorderStroke(if (selected || solidFill) 1.5.dp else 1.dp, borderColor), shape)
            .clickable(enabled = enabled, onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 6.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                text = label,
                color = txtColor,
                fontSize = 10.sp,
                fontWeight = FontWeight.ExtraBold,
                fontFamily = FontFamily.Monospace,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            if (subLabel != null) {
                Text(
                    text = subLabel,
                    color = if (solidFill) Color(0xFF0F172A) else accentColor,
                    fontSize = 9.sp,
                    fontWeight = FontWeight.Bold,
                    fontFamily = FontFamily.Monospace,
                    maxLines = 1
                )
            }
        }
    }
}

enum class ResourceIconKind { SCRAP, FUEL, POWER, SUPPLY, GEMS }

/**
 * Crisp military telemetry chip with custom drawn vector resource icon.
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
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Canvas(modifier = Modifier.size(13.dp)) {
            val cx = size.width * 0.5f
            val cy = size.height * 0.5f
            val r = size.minDimension * 0.42f
            when (kind) {
                ResourceIconKind.SCRAP -> {
                    drawCircle(color = accent, radius = r, center = Offset(cx, cy))
                    drawCircle(color = Color(0xFF0A111D), radius = r * 0.42f, center = Offset(cx, cy))
                }
                ResourceIconKind.FUEL -> {
                    drawCircle(color = accent, radius = r * 0.85f, center = Offset(cx, cy + r * 0.2f))
                    drawLine(color = accent, start = Offset(cx, cy - r), end = Offset(cx, cy), strokeWidth = 3f, cap = StrokeCap.Round)
                }
                ResourceIconKind.POWER -> {
                    drawLine(color = accent, start = Offset(cx + 2f, cy - r), end = Offset(cx - 2.5f, cy + 0.5f), strokeWidth = 2.4f, cap = StrokeCap.Round)
                    drawLine(color = accent, start = Offset(cx - 2.5f, cy + 0.5f), end = Offset(cx + 2.5f, cy + 0.5f), strokeWidth = 2.4f, cap = StrokeCap.Round)
                    drawLine(color = accent, start = Offset(cx + 2.5f, cy + 0.5f), end = Offset(cx - 2f, cy + r), strokeWidth = 2.4f, cap = StrokeCap.Round)
                }
                ResourceIconKind.SUPPLY -> {
                    drawCircle(color = accent, radius = r * 0.9f, center = Offset(cx, cy))
                    drawLine(color = Color(0xFF0A111D), start = Offset(cx - r * 0.5f, cy + 1f), end = Offset(cx + r * 0.5f, cy + 1f), strokeWidth = 2f)
                }
                ResourceIconKind.GEMS -> {
                    drawCircle(color = accent, radius = r * 0.85f, center = Offset(cx, cy))
                }
            }
        }
        Text(
            text = valueText,
            color = if (alertRed) TacticalPalette.AccentRed else Color.White,
            fontSize = 11.sp,
            fontWeight = FontWeight.ExtraBold,
            fontFamily = FontFamily.Monospace
        )
        if (rateText != null) {
            Text(
                text = rateText,
                color = accent,
                fontSize = 9.sp,
                fontWeight = FontWeight.Bold,
                fontFamily = FontFamily.Monospace
            )
        }
    }
}

/**
 * Illustrated RTS build card showing the actual top-down structure art inside a beveled game card.
 */
@Composable
fun BlueprintBuildCard(
    blueprint: DeployableBlueprint,
    selected: Boolean,
    canAfford: Boolean,
    onClick: () -> Unit
) {
    val shape = CutCornerShape(topStart = 8.dp, bottomEnd = 8.dp, topEnd = 2.dp, bottomStart = 2.dp)
    val accent = when (blueprint) {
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

    val costText = if (blueprint.costFuel > 0) {
        "${blueprint.flatCostScrap}S ${blueprint.costFuel}F"
    } else {
        "${blueprint.flatCostScrap}S"
    }

    Column(
        modifier = Modifier
            .width(78.dp)
            .clip(shape)
            .background(
                if (selected) {
                    Brush.verticalGradient(listOf(accent.copy(alpha = 0.30f), Color(0xF50B1322)))
                } else {
                    Brush.verticalGradient(listOf(Color(0xEE141F32), Color(0xF509101C)))
                }
            )
            .border(
                BorderStroke(if (selected) 1.8.dp else 1.dp, if (selected) accent else Color(0xFF2C3E58)),
                shape
            )
            .alpha(if (canAfford || selected) 1f else 0.55f)
            .clickable(onClick = onClick)
            .padding(horizontal = 4.dp, vertical = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Canvas(modifier = Modifier.size(32.dp)) {
            drawBlueprintArt(
                blueprint = blueprint,
                cx = size.width * 0.5f,
                cy = size.height * 0.5f,
                radius = size.minDimension * 0.34f,
                turretAngleRad = -0.55f
            )
        }
        Text(
            text = blueprint.displayName.substringBefore(" "),
            color = Color.White,
            fontSize = 9.sp,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Text(
            text = costText,
            color = if (canAfford) TacticalPalette.AccentAmber else TacticalPalette.AccentRed,
            fontSize = 9.sp,
            fontWeight = FontWeight.ExtraBold,
            fontFamily = FontFamily.Monospace,
            maxLines = 1
        )
    }
}

/**
 * Illustrated RTS unit training card showing real fireteam / Pyro / Tank sprite art.
 */
@Composable
fun UnitTrainCard(
    unitType: TrainableUnitType,
    unlocked: Boolean,
    lockReason: String?,
    canTrain: Boolean,
    onClick: () -> Unit
) {
    val shape = CutCornerShape(topStart = 8.dp, bottomEnd = 8.dp, topEnd = 2.dp, bottomStart = 2.dp)
    val accent = when (unitType) {
        TrainableUnitType.RIFLE_SOLDIER -> TacticalPalette.AccentEmerald
        TrainableUnitType.FLAME_SQUAD -> Color(0xFFF97316)
        TrainableUnitType.HEAVY_SIEGE_TANK -> TacticalPalette.AccentCyan
    }
    val costText = if (unitType.costFuel > 0) {
        "${unitType.costScrap}S ${unitType.costFuel}F"
    } else {
        "${unitType.costScrap}S"
    }

    Column(
        modifier = Modifier
            .width(96.dp)
            .clip(shape)
            .background(
                Brush.verticalGradient(
                    if (canTrain) listOf(accent.copy(alpha = 0.25f), Color(0xF50B1322))
                    else listOf(Color(0xEE141F32), Color(0xF509101C))
                )
            )
            .border(
                BorderStroke(if (canTrain) 1.5.dp else 1.dp, if (canTrain) accent else Color(0xFF334155)),
                shape
            )
            .alpha(if (canTrain) 1f else 0.55f)
            .clickable(enabled = canTrain, onClick = onClick)
            .padding(horizontal = 5.dp, vertical = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Canvas(modifier = Modifier.size(32.dp)) {
            drawUnitArt(
                unitType = unitType,
                cx = size.width * 0.5f,
                cy = size.height * 0.5f,
                scale = size.minDimension / 34f,
                headingRad = -0.35f
            )
        }
        Text(
            text = unitType.displayName,
            color = Color.White,
            fontSize = 9.sp,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Text(
            text = if (!unlocked && lockReason != null) lockReason else "$costText · ${unitType.supplyCost}P",
            color = if (!unlocked) TacticalPalette.AccentRed else TacticalPalette.AccentAmber,
            fontSize = 8.5.sp,
            fontWeight = FontWeight.ExtraBold,
            fontFamily = FontFamily.Monospace,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}
