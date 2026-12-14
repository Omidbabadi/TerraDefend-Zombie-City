package com.sectorzero.citydefense.presentation.ui

import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import com.sectorzero.citydefense.domain.model.DefenseBuilding
import com.sectorzero.citydefense.domain.model.DeployableBlueprint
import com.sectorzero.citydefense.domain.model.MapEventEntity
import com.sectorzero.citydefense.domain.model.MapEventType
import com.sectorzero.citydefense.domain.model.MapResourceNode
import com.sectorzero.citydefense.domain.model.MilitaryUnit
import com.sectorzero.citydefense.domain.model.ResourceNodeType
import com.sectorzero.citydefense.domain.model.TrainableUnitType
import com.sectorzero.citydefense.domain.model.UnitOrderType
import com.sectorzero.citydefense.domain.model.ZombieArchetype
import com.sectorzero.citydefense.domain.model.ZombieHive
import com.sectorzero.citydefense.domain.model.ZombieHostile
import com.sectorzero.citydefense.domain.model.ZombieOutpostBase
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/**
 * Realistic top-down modern military RTS vector renderer:
 * - Layered concrete pads, sandbags, beveled metallic armor gradients, helipads & spinning radars
 * - Detailed Kevlar Rifle Fireteams, armored HMMWV Recon Humvees, Heavy Pyro Teams, M1-style MBTs
 * - Fortified Infected Zombie Outpost Bases, Organic District Hives & 5 Zombie Archetypes
 */
object GameEntityRenderer {

    private fun radToDeg(rad: Float): Float = (rad * 180.0 / PI).toFloat()

    // ==================== PRIMARY HQ COMMAND CITADEL ====================

    fun DrawScope.drawPrimaryHqCitadel(
        cx: Float,
        cy: Float,
        scale: Float,
        cannonAngleRad: Float,
        hpRatio: Float,
        animTimeSec: Float
    ) {
        val r = 20f * scale

        // Ground ambient occlusion shadow
        drawCircle(
            color = Color(0x99020617),
            radius = r * 1.28f,
            center = Offset(cx + 3f * scale, cy + 4f * scale)
        )

        // Concrete fortified compound foundation
        val oct = buildRegularPolygon(cx, cy, r * 1.18f, 8, PI.toFloat() / 8f)
        drawPath(
            oct,
            brush = Brush.linearGradient(
                colors = listOf(Color(0xFF475569), Color(0xFF1E293B)),
                start = Offset(cx - r, cy - r),
                end = Offset(cx + r, cy + r)
            )
        )
        drawPath(oct, color = Color(0xFF64748B), style = Stroke(width = 1.8f * scale))

        // Corner armored bastion sandbag pods
        val corners = arrayOf(-1f to -1f, 1f to -1f, 1f to 1f, -1f to 1f)
        for ((dx, dy) in corners) {
            val px = cx + dx * r * 0.74f
            val py = cy + dy * r * 0.74f
            drawCircle(color = Color(0xFF78716C), radius = 4.6f * scale, center = Offset(px, py))
            drawCircle(color = Color(0xFF1E293B), radius = 3.2f * scale, center = Offset(px, py))
            drawCircle(color = Color(0xFF22C55E), radius = 1.6f * scale, center = Offset(px, py))
        }

        // Helipad marking ring + armored bunker roof
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(Color(0xFF334155), Color(0xFF0F172A)),
                center = Offset(cx - 2f * scale, cy - 2f * scale),
                radius = r * 0.78f
            ),
            radius = r * 0.76f,
            center = Offset(cx, cy)
        )
        drawCircle(
            color = Color(0xFFFACC15).copy(alpha = 0.65f),
            radius = r * 0.68f,
            center = Offset(cx, cy),
            style = Stroke(width = 1.4f * scale)
        )

        // Spinning command radar dish on rear deck
        rotate(degrees = (animTimeSec * 80f) % 360f, pivot = Offset(cx - 6f * scale, cy - 5f * scale)) {
            drawLine(
                color = Color(0xFF34D399),
                start = Offset(cx - 10f * scale, cy - 5f * scale),
                end = Offset(cx - 2f * scale, cy - 5f * scale),
                strokeWidth = 1.8f * scale,
                cap = StrokeCap.Round
            )
        }

        // Twin-barrel armored CIWS turret
        rotate(degrees = radToDeg(cannonAngleRad), pivot = Offset(cx, cy)) {
            drawRoundRect(
                brush = Brush.linearGradient(
                    colors = listOf(Color(0xFF64748B), Color(0xFF1E293B)),
                    start = Offset(cx - 7f * scale, cy - 7f * scale),
                    end = Offset(cx + 7f * scale, cy + 7f * scale)
                ),
                topLeft = Offset(cx - 6.8f * scale, cy - 6.8f * scale),
                size = Size(13.6f * scale, 13.6f * scale),
                cornerRadius = CornerRadius(3f * scale, 3f * scale)
            )
            // Armored gun mantlet + dual barrels
            drawRect(
                color = Color(0xFF0F172A),
                topLeft = Offset(cx + 3f * scale, cy - 4.8f * scale),
                size = Size(4.5f * scale, 9.6f * scale)
            )
            drawLine(
                color = Color(0xFFE2E8F0),
                start = Offset(cx + 5f * scale, cy - 2.8f * scale),
                end = Offset(cx + 21f * scale, cy - 2.8f * scale),
                strokeWidth = 2.6f * scale,
                cap = StrokeCap.Round
            )
            drawLine(
                color = Color(0xFFE2E8F0),
                start = Offset(cx + 5f * scale, cy + 2.8f * scale),
                end = Offset(cx + 21f * scale, cy + 2.8f * scale),
                strokeWidth = 2.6f * scale,
                cap = StrokeCap.Round
            )
            // Brass muzzle brakes
            drawCircle(color = Color(0xFFF59E0B), radius = 1.5f * scale, center = Offset(cx + 21f * scale, cy - 2.8f * scale))
            drawCircle(color = Color(0xFFF59E0B), radius = 1.5f * scale, center = Offset(cx + 21f * scale, cy + 2.8f * scale))
            // Commander green hatch
            drawCircle(color = Color(0xFF22C55E), radius = 2.8f * scale, center = Offset(cx - 1.5f * scale, cy))
        }

        // Segmented HQ health bar
        drawTacticalHealthBar(
            cx = cx,
            topY = cy - r * 1.48f,
            width = 48f * scale,
            height = 5f * scale,
            ratio = hpRatio,
            fillColor = if (hpRatio > 0.45f) Color(0xFF22C55E) else Color(0xFFEF4444)
        )
    }

    // ==================== DEPLOYABLE BUILDINGS ====================

    fun DrawScope.drawBuildingEntity(
        b: DefenseBuilding,
        bx: Float,
        by: Float,
        scale: Float,
        isSelected: Boolean,
        isLowPower: Boolean,
        animTimeSec: Float
    ) {
        val baseRadius = buildingRadius(b.blueprint) * scale

        // Selection glow ring
        if (isSelected) {
            drawCircle(color = Color(0x3338BDF8), radius = baseRadius * 1.48f, center = Offset(bx, by))
            drawCircle(color = Color(0xFF38BDF8), radius = baseRadius * 1.48f, center = Offset(bx, by), style = Stroke(width = 2f * scale))
        }

        // Ground shadow
        drawCircle(
            color = Color(0x80020617),
            radius = baseRadius * 1.12f,
            center = Offset(bx + 2.2f * scale, by + 3f * scale)
        )

        drawBlueprintArt(
            blueprint = b.blueprint,
            cx = bx,
            cy = by,
            radius = baseRadius,
            turretAngleRad = b.turretAngleRad,
            roadAngleRad = if (b.blueprint.requiresRoadPlacement) b.roadAngleRad else null,
            animTimeSec = animTimeSec,
            isOperational = b.buildProgress >= 1f
        )

        // Construction progress ring
        if (b.buildProgress < 1f) {
            drawArc(
                color = Color(0xFF38BDF8),
                startAngle = -90f,
                sweepAngle = 360f * b.buildProgress.coerceIn(0f, 1f),
                useCenter = false,
                topLeft = Offset(bx - baseRadius * 1.25f, by - baseRadius * 1.25f),
                size = Size(baseRadius * 2.5f, baseRadius * 2.5f),
                style = Stroke(width = 2.8f * scale, cap = StrokeCap.Round)
            )
        }

        // Low-power flashing red bolt dot
        if (isLowPower && b.effectivePowerDelta() < 0) {
            val blink = if ((animTimeSec * 4f).toInt() % 2 == 0) 1f else 0.35f
            drawCircle(
                color = Color(0xFFEF4444).copy(alpha = blink),
                radius = 3.8f * scale,
                center = Offset(bx + baseRadius * 0.85f, by - baseRadius * 0.85f)
            )
        }

        // Upgrade level golden pips
        if (b.level > 1) {
            val count = b.level.coerceAtMost(5)
            val spacing = 5f * scale
            val startX = bx - ((count - 1) * spacing) * 0.5f
            for (i in 0 until count) {
                drawCircle(
                    color = Color(0xFFFBBF24),
                    radius = 2f * scale,
                    center = Offset(startX + i * spacing, by + baseRadius + 4.8f * scale)
                )
            }
        }

        // HP bar when damaged
        if (b.buildProgress >= 1f && b.hp < b.maxHp) {
            val ratio = (b.hp / b.maxHp.coerceAtLeast(1f)).coerceIn(0f, 1f)
            drawTacticalHealthBar(
                cx = bx,
                topY = by - baseRadius - 8f * scale,
                width = baseRadius * 2.1f,
                height = 3.8f * scale,
                ratio = ratio,
                fillColor = if (ratio > 0.45f) Color(0xFF22C55E) else Color(0xFFEF4444)
            )
        }
    }

    private fun buildingRadius(blueprint: DeployableBlueprint): Float = when (blueprint) {
        DeployableBlueprint.ROAD_MINEFIELD -> 10f
        DeployableBlueprint.ROAD_BARRICADE -> 11f
        DeployableBlueprint.ROAD_CHECKPOINT -> 12.5f
        DeployableBlueprint.FORWARD_HQ_BASE, DeployableBlueprint.HEAVY_FORTRESS -> 16f
        DeployableBlueprint.VEHICLE_FACTORY, DeployableBlueprint.INFANTRY_BARRACKS -> 14.5f
        else -> 12.5f
    }

    /**
     * Detailed top-down military structure renderer shared by battlefield & build dock cards.
     */
    fun DrawScope.drawBlueprintArt(
        blueprint: DeployableBlueprint,
        cx: Float,
        cy: Float,
        radius: Float,
        turretAngleRad: Float = -0.6f,
        roadAngleRad: Float? = null,
        animTimeSec: Float = 0f,
        isOperational: Boolean = true
    ) {
        val s = radius / 14f
        val roadBarrierDeg = if (roadAngleRad != null) radToDeg(roadAngleRad) + 90f else 0f
        when (blueprint) {
            DeployableBlueprint.ROAD_BARRICADE -> {
                // Concrete Jersey barriers + hazard chevrons + coiled razor-wire + tan sandbags
                rotate(degrees = roadBarrierDeg, pivot = Offset(cx, cy)) {
                    val w = radius * 2.3f
                    val h = radius * 1.05f
                    // Sandbag flank stacks
                    for (sx in arrayOf(-w * 0.48f, w * 0.48f)) {
                        drawCircle(color = Color(0xFFA8A29E), radius = 3.6f * s, center = Offset(cx + sx, cy - 2f * s))
                        drawCircle(color = Color(0xFF78716C), radius = 3.6f * s, center = Offset(cx + sx, cy + 2f * s))
                    }
                    // Heavy concrete Jersey barrier beam
                    drawRoundRect(
                        brush = Brush.verticalGradient(
                            colors = listOf(Color(0xFF64748B), Color(0xFF334155)),
                            startY = cy - h * 0.5f,
                            endY = cy + h * 0.5f
                        ),
                        topLeft = Offset(cx - w * 0.46f, cy - h * 0.46f),
                        size = Size(w * 0.92f, h * 0.92f),
                        cornerRadius = CornerRadius(2.5f * s, 2.5f * s)
                    )
                    // Reflective yellow/black hazard stripes
                    for (i in -2..2) {
                        val ox = cx + i * (w * 0.17f)
                        drawLine(
                            color = if (i % 2 == 0) Color(0xFFFACC15) else Color(0xFF0F172A),
                            start = Offset(ox - 2.4f * s, cy - h * 0.40f),
                            end = Offset(ox + 2.4f * s, cy + h * 0.40f),
                            strokeWidth = 2.8f * s
                        )
                    }
                    // Coiled razor-wire crest
                    for (i in -2..2) {
                        drawCircle(
                            color = Color(0xFFCBD5E1),
                            radius = 2.6f * s,
                            center = Offset(cx + i * 4.5f * s, cy - h * 0.42f),
                            style = Stroke(width = 0.9f * s)
                        )
                    }
                }
            }

            DeployableBlueprint.ROAD_MINEFIELD -> {
                // Olive-steel anti-tank pressure mines linked by detonator wire + blinking red LEDs
                rotate(degrees = roadBarrierDeg, pivot = Offset(cx, cy)) {
                    val w = radius * 2.15f
                    drawLine(
                        color = Color(0xFFEA580C),
                        start = Offset(cx - w * 0.36f, cy),
                        end = Offset(cx + w * 0.36f, cy),
                        strokeWidth = 1.4f * s
                    )
                    val ledAlpha = if (isOperational) 0.35f + 0.65f * ((sin(animTimeSec * 8f) + 1f) * 0.5f) else 0.25f
                    for (i in -1..1) {
                        val mx = cx + i * (w * 0.32f)
                        drawCircle(color = Color(0xFF3F6212), radius = 4.6f * s, center = Offset(mx, cy))
                        drawCircle(color = Color(0xFF65A30D), radius = 4.6f * s, center = Offset(mx, cy), style = Stroke(width = 1f * s))
                        drawCircle(color = Color(0xFF1E293B), radius = 2.7f * s, center = Offset(mx, cy))
                        drawCircle(color = Color(0xFFEF4444).copy(alpha = ledAlpha), radius = 1.6f * s, center = Offset(mx, cy))
                    }
                }
            }

            DeployableBlueprint.ROAD_CHECKPOINT -> {
                // Guardhouse concrete bunker + striped boom gate + rotating armored .50-cal MG nest
                rotate(degrees = roadBarrierDeg, pivot = Offset(cx, cy)) {
                    val w = radius * 2.35f
                    val h = radius * 1.22f
                    // Concrete base + guardhouse roof
                    drawRoundRect(
                        brush = Brush.linearGradient(
                            colors = listOf(Color(0xFF475569), Color(0xFF1E293B)),
                            start = Offset(cx - w * 0.5f, cy - h * 0.5f),
                            end = Offset(cx + w * 0.5f, cy + h * 0.5f)
                        ),
                        topLeft = Offset(cx - w * 0.5f, cy - h * 0.5f),
                        size = Size(w, h),
                        cornerRadius = CornerRadius(3f * s, 3f * s)
                    )
                    drawRoundRect(
                        color = Color(0xFF94A3B8),
                        topLeft = Offset(cx - w * 0.5f, cy - h * 0.5f),
                        size = Size(w, h),
                        cornerRadius = CornerRadius(3f * s, 3f * s),
                        style = Stroke(width = 1.5f * s)
                    )
                    // Striped checkpoint lift-gate arm on front edge
                    drawLine(
                        color = Color(0xFFEF4444),
                        start = Offset(cx - w * 0.45f, cy - h * 0.45f),
                        end = Offset(cx + w * 0.45f, cy - h * 0.45f),
                        strokeWidth = 2.4f * s
                    )
                    for (i in -2..2 step 2) {
                        val gx = cx + i * (w * 0.16f)
                        drawLine(
                            color = Color.White,
                            start = Offset(gx - 2f * s, cy - h * 0.45f),
                            end = Offset(gx + 2f * s, cy - h * 0.45f),
                            strokeWidth = 2.4f * s
                        )
                    }
                }
                // Roof sandbag ring + swiveling twin MG turret
                drawCircle(color = Color(0xFF78716C), radius = 6.2f * s, center = Offset(cx, cy))
                drawCircle(color = Color(0xFF0F172A), radius = 4.6f * s, center = Offset(cx, cy))
                rotate(degrees = radToDeg(turretAngleRad), pivot = Offset(cx, cy)) {
                    drawLine(color = Color(0xFF38BDF8), start = Offset(cx + 1f * s, cy - 1.8f * s), end = Offset(cx + 14.5f * s, cy - 1.8f * s), strokeWidth = 2f * s, cap = StrokeCap.Round)
                    drawLine(color = Color(0xFF38BDF8), start = Offset(cx + 1f * s, cy + 1.8f * s), end = Offset(cx + 14.5f * s, cy + 1.8f * s), strokeWidth = 2f * s, cap = StrokeCap.Round)
                    drawCircle(color = Color(0xFF94A3B8), radius = 2.6f * s, center = Offset(cx, cy))
                }
            }

            DeployableBlueprint.ROTARY_TURRET -> {
                // Concrete octagon pad + sandbag perimeter + metallic Gatling turret w/ side ammo drum
                val oct = buildRegularPolygon(cx, cy, radius * 1.04f, 8, PI.toFloat() / 8f)
                drawPath(oct, color = Color(0xFF334155))
                drawPath(oct, color = Color(0xFF64748B), style = Stroke(width = 1.6f * s))
                // Sandbag ring around base
                for (i in 0 until 8) {
                    val a = i * (PI / 4.0)
                    drawCircle(
                        color = Color(0xFFA8A29E),
                        radius = 2.3f * s,
                        center = Offset(cx + cos(a).toFloat() * radius * 0.85f, cy + sin(a).toFloat() * radius * 0.85f)
                    )
                }
                drawCircle(color = Color(0xFF0F172A), radius = radius * 0.62f, center = Offset(cx, cy))
                rotate(degrees = radToDeg(turretAngleRad), pivot = Offset(cx, cy)) {
                    // Side olive ammo drum box
                    drawRoundRect(
                        color = Color(0xFF4D7C0F),
                        topLeft = Offset(cx - 4f * s, cy - 8.2f * s),
                        size = Size(6.5f * s, 3.2f * s),
                        cornerRadius = CornerRadius(1f * s, 1f * s)
                    )
                    // Metallic turret housing
                    drawRoundRect(
                        brush = Brush.linearGradient(
                            colors = listOf(Color(0xFF64748B), Color(0xFF1E293B)),
                            start = Offset(cx - 6f * s, cy - 5.5f * s),
                            end = Offset(cx + 6f * s, cy + 5.5f * s)
                        ),
                        topLeft = Offset(cx - 6f * s, cy - 5.5f * s),
                        size = Size(12f * s, 11f * s),
                        cornerRadius = CornerRadius(2.5f * s, 2.5f * s)
                    )
                    // Triple Gatling barrels + cooling clamp
                    for (off in arrayOf(-2.6f, 0f, 2.6f)) {
                        drawLine(color = Color(0xFFCBD5E1), start = Offset(cx + 4f * s, cy + off * s), end = Offset(cx + 16.5f * s, cy + off * s), strokeWidth = 1.7f * s, cap = StrokeCap.Round)
                    }
                    drawLine(color = Color(0xFF38BDF8), start = Offset(cx + 12f * s, cy - 3.2f * s), end = Offset(cx + 12f * s, cy + 3.2f * s), strokeWidth = 2f * s)
                    drawCircle(color = Color(0xFF38BDF8), radius = 2.4f * s, center = Offset(cx - 1.5f * s, cy))
                }
            }

            DeployableBlueprint.RAIL_SNIPER_TOWER -> {
                // Reinforced concrete diamond base + stealth beveled housing + twin EM plasma rails
                val diamond = buildRegularPolygon(cx, cy, radius * 1.08f, 4, 0f)
                drawPath(diamond, color = Color(0xFF334155))
                drawPath(diamond, color = Color(0xFFF59E0B), style = Stroke(width = 1.6f * s))
                drawCircle(color = Color(0xFF0F172A), radius = radius * 0.56f, center = Offset(cx, cy))
                rotate(degrees = radToDeg(turretAngleRad), pivot = Offset(cx, cy)) {
                    drawRoundRect(
                        brush = Brush.linearGradient(
                            colors = listOf(Color(0xFF475569), Color(0xFF0F172A)),
                            start = Offset(cx - 7f * s, cy - 4.8f * s),
                            end = Offset(cx + 7f * s, cy + 4.8f * s)
                        ),
                        topLeft = Offset(cx - 7f * s, cy - 4.8f * s),
                        size = Size(14f * s, 9.6f * s),
                        cornerRadius = CornerRadius(2f * s, 2f * s)
                    )
                    drawLine(color = Color(0xFFE2E8F0), start = Offset(cx + 2f * s, cy - 2.3f * s), end = Offset(cx + 20f * s, cy - 1.5f * s), strokeWidth = 2.1f * s, cap = StrokeCap.Round)
                    drawLine(color = Color(0xFFE2E8F0), start = Offset(cx + 2f * s, cy + 2.3f * s), end = Offset(cx + 20f * s, cy + 1.5f * s), strokeWidth = 2.1f * s, cap = StrokeCap.Round)
                    drawLine(color = Color(0xFFFEF08A), start = Offset(cx + 3f * s, cy), end = Offset(cx + 16.5f * s, cy), strokeWidth = 1.5f * s)
                }
            }

            DeployableBlueprint.CRYO_EMP_PYLON -> {
                // Armored hex containment base + 3 rotating Tesla spires + glowing cryo core
                val hex = buildRegularPolygon(cx, cy, radius * 1.05f, 6, 0f)
                drawPath(hex, color = Color(0xFF1E1B4B))
                drawPath(hex, color = Color(0xFF818CF8), style = Stroke(width = 1.8f * s))
                val pulse = if (isOperational) 0.65f + 0.35f * sin(animTimeSec * 4.5f) else 0.4f
                drawCircle(color = Color(0xFF38BDF8).copy(alpha = 0.25f * pulse), radius = radius * 0.78f, center = Offset(cx, cy))
                for (i in 0 until 3) {
                    val ang = (i * 120.0 + animTimeSec * 36.0) * PI / 180.0
                    drawLine(
                        color = Color(0xFFC084FC),
                        start = Offset(cx, cy),
                        end = Offset(cx + cos(ang).toFloat() * radius * 0.85f, cy + sin(ang).toFloat() * radius * 0.85f),
                        strokeWidth = 2.4f * s,
                        cap = StrokeCap.Round
                    )
                }
                drawCircle(color = Color(0xFF38BDF8), radius = 4.4f * s * pulse, center = Offset(cx, cy))
                drawCircle(color = Color.White, radius = 1.8f * s, center = Offset(cx, cy))
            }

            DeployableBlueprint.MORTAR_BATTERY -> {
                // Full sandbag artillery pit + olive ammo crate + heavy recoilless mortar tube
                drawCircle(color = Color(0xFF292524), radius = radius * 0.92f, center = Offset(cx, cy))
                for (i in 0 until 10) {
                    val a = i * (2.0 * PI / 10.0)
                    drawCircle(
                        color = if (i % 2 == 0) Color(0xFFA8A29E) else Color(0xFF78716C),
                        radius = 3.2f * s,
                        center = Offset(cx + cos(a).toFloat() * radius * 0.88f, cy + sin(a).toFloat() * radius * 0.88f)
                    )
                }
                // Ammo crate inside pit
                drawRect(color = Color(0xFF4D7C0F), topLeft = Offset(cx - 7.5f * s, cy + 2f * s), size = Size(4.8f * s, 3.6f * s))
                rotate(degrees = radToDeg(turretAngleRad), pivot = Offset(cx, cy)) {
                    drawCircle(color = Color(0xFF475569), radius = 4.8f * s, center = Offset(cx - 2f * s, cy))
                    drawLine(color = Color(0xFF64748B), start = Offset(cx - 2f * s, cy), end = Offset(cx + 14f * s, cy), strokeWidth = 6f * s, cap = StrokeCap.Round)
                    drawLine(color = Color(0xFFFB7185), start = Offset(cx + 7f * s, cy - 2.6f * s), end = Offset(cx + 7f * s, cy + 2.6f * s), strokeWidth = 1.6f * s)
                    drawCircle(color = Color(0xFF090D16), radius = 2.4f * s, center = Offset(cx + 14f * s, cy))
                }
            }

            DeployableBlueprint.HEAVY_FORTRESS -> {
                // Concrete armored bastion + 4 corner watch-bunkers + dual heavy battle-cannons
                drawRoundRect(
                    brush = Brush.linearGradient(
                        colors = listOf(Color(0xFF475569), Color(0xFF1E293B)),
                        start = Offset(cx - radius, cy - radius),
                        end = Offset(cx + radius, cy + radius)
                    ),
                    topLeft = Offset(cx - radius, cy - radius),
                    size = Size(radius * 2f, radius * 2f),
                    cornerRadius = CornerRadius(3f * s, 3f * s)
                )
                drawRoundRect(
                    color = Color(0xFFFB923C),
                    topLeft = Offset(cx - radius, cy - radius),
                    size = Size(radius * 2f, radius * 2f),
                    cornerRadius = CornerRadius(3f * s, 3f * s),
                    style = Stroke(width = 2f * s)
                )
                for ((dx, dy) in arrayOf(-1f to -1f, 1f to -1f, 1f to 1f, -1f to 1f)) {
                    drawCircle(color = Color(0xFF78716C), radius = 3.8f * s, center = Offset(cx + dx * radius * 0.78f, cy + dy * radius * 0.78f))
                    drawCircle(color = Color(0xFF0F172A), radius = 2.2f * s, center = Offset(cx + dx * radius * 0.78f, cy + dy * radius * 0.78f))
                }
                rotate(degrees = radToDeg(turretAngleRad), pivot = Offset(cx, cy)) {
                    drawRoundRect(
                        color = Color(0xFF334155),
                        topLeft = Offset(cx - 7f * s, cy - 6.5f * s),
                        size = Size(14f * s, 13f * s),
                        cornerRadius = CornerRadius(2.8f * s, 2.8f * s)
                    )
                    drawLine(color = Color(0xFFE2E8F0), start = Offset(cx + 4f * s, cy - 2.8f * s), end = Offset(cx + 17.5f * s, cy - 2.8f * s), strokeWidth = 2.8f * s, cap = StrokeCap.Round)
                    drawLine(color = Color(0xFFE2E8F0), start = Offset(cx + 4f * s, cy + 2.8f * s), end = Offset(cx + 17.5f * s, cy + 2.8f * s), strokeWidth = 2.8f * s, cap = StrokeCap.Round)
                    drawCircle(color = Color(0xFFFB923C), radius = 2.6f * s, center = Offset(cx - 1.5f * s, cy))
                }
            }

            DeployableBlueprint.POWER_PLANT -> {
                // Industrial generator building + twin spinning cooling turbines + yellow transformers
                drawRoundRect(
                    brush = Brush.linearGradient(
                        colors = listOf(Color(0xFF475569), Color(0xFF1E293B)),
                        start = Offset(cx - radius, cy - radius * 0.85f),
                        end = Offset(cx + radius, cy + radius * 0.85f)
                    ),
                    topLeft = Offset(cx - radius, cy - radius * 0.85f),
                    size = Size(radius * 2f, radius * 1.7f),
                    cornerRadius = CornerRadius(2.8f * s, 2.8f * s)
                )
                drawRoundRect(
                    color = Color(0xFFFDE047),
                    topLeft = Offset(cx - radius, cy - radius * 0.85f),
                    size = Size(radius * 2f, radius * 1.7f),
                    cornerRadius = CornerRadius(2.8f * s, 2.8f * s),
                    style = Stroke(width = 1.6f * s)
                )
                val fanDeg = if (isOperational) (animTimeSec * 140f) % 360f else 0f
                for (fx in arrayOf(-5.2f * s, 5.2f * s)) {
                    drawCircle(color = Color(0xFF0F172A), radius = 4.4f * s, center = Offset(cx + fx, cy))
                    rotate(degrees = fanDeg, pivot = Offset(cx + fx, cy)) {
                        drawLine(color = Color(0xFFFDE047), start = Offset(cx + fx - 3.4f * s, cy), end = Offset(cx + fx + 3.4f * s, cy), strokeWidth = 1.5f * s)
                        drawLine(color = Color(0xFFFDE047), start = Offset(cx + fx, cy - 3.4f * s), end = Offset(cx + fx, cy + 3.4f * s), strokeWidth = 1.5f * s)
                    }
                }
            }

            DeployableBlueprint.SCRAP_REFINERY -> {
                // Corrugated steel salvage warehouse + rotating crane arm + molten furnace glow
                drawRoundRect(
                    color = Color(0xFF44403C),
                    topLeft = Offset(cx - radius, cy - radius * 0.92f),
                    size = Size(radius * 2f, radius * 1.84f),
                    cornerRadius = CornerRadius(2.5f * s, 2.5f * s)
                )
                drawRoundRect(
                    color = Color(0xFFEAB308),
                    topLeft = Offset(cx - radius, cy - radius * 0.92f),
                    size = Size(radius * 2f, radius * 1.84f),
                    cornerRadius = CornerRadius(2.5f * s, 2.5f * s),
                    style = Stroke(width = 1.6f * s)
                )
                // Furnace vent
                drawCircle(color = Color(0xFFF97316), radius = 3.5f * s, center = Offset(cx - 5f * s, cy - 4f * s))
                // Rotating salvage crane
                val rotDeg = if (isOperational) (animTimeSec * 55f) % 360f else 0f
                rotate(degrees = rotDeg, pivot = Offset(cx + 2f * s, cy + 1f * s)) {
                    drawLine(color = Color(0xFFFACC15), start = Offset(cx - 5f * s, cy + 1f * s), end = Offset(cx + 9.5f * s, cy + 1f * s), strokeWidth = 2.6f * s, cap = StrokeCap.Round)
                    drawCircle(color = Color(0xFF0F172A), radius = 2.6f * s, center = Offset(cx + 2f * s, cy + 1f * s))
                }
            }

            DeployableBlueprint.FORWARD_HQ_BASE -> {
                // Armored forward command compound + emerald helipad + spinning radar + defense cannon
                val oct = buildRegularPolygon(cx, cy, radius * 1.05f, 8, PI.toFloat() / 8f)
                drawPath(oct, color = Color(0xFF1E293B))
                drawPath(oct, color = Color(0xFF22C55E), style = Stroke(width = 2f * s))
                drawCircle(color = Color(0x3322C55E), radius = radius * 0.65f, center = Offset(cx, cy))
                if (isOperational) {
                    rotate(degrees = (animTimeSec * 90f) % 360f, pivot = Offset(cx, cy)) {
                        drawLine(color = Color(0xAA34D399), start = Offset(cx, cy), end = Offset(cx + radius * 0.85f, cy), strokeWidth = 1.8f * s, cap = StrokeCap.Round)
                    }
                }
                rotate(degrees = radToDeg(turretAngleRad), pivot = Offset(cx, cy)) {
                    drawLine(color = Color(0xFFE2E8F0), start = Offset(cx, cy), end = Offset(cx + 14.5f * s, cy), strokeWidth = 2.8f * s, cap = StrokeCap.Round)
                }
                drawCircle(color = Color(0xFF22C55E), radius = 3.5f * s, center = Offset(cx, cy))
            }

            DeployableBlueprint.INFANTRY_BARRACKS -> {
                // Military olive camo Quonset barracks roof + sandbag entrance + supply crates
                drawRoundRect(
                    brush = Brush.linearGradient(
                        colors = listOf(Color(0xFF3F6212), Color(0xFF1A2E05)),
                        start = Offset(cx - radius, cy - radius * 0.85f),
                        end = Offset(cx + radius, cy + radius * 0.85f)
                    ),
                    topLeft = Offset(cx - radius, cy - radius * 0.85f),
                    size = Size(radius * 2f, radius * 1.7f),
                    cornerRadius = CornerRadius(3.5f * s, 3.5f * s)
                )
                drawRoundRect(
                    color = Color(0xFF84CC16),
                    topLeft = Offset(cx - radius, cy - radius * 0.85f),
                    size = Size(radius * 2f, radius * 1.7f),
                    cornerRadius = CornerRadius(3.5f * s, 3.5f * s),
                    style = Stroke(width = 1.6f * s)
                )
                // Corrugated Quonset roof ribs
                for (dx in arrayOf(-6.5f, -2.2f, 2.2f, 6.5f)) {
                    drawLine(color = Color(0xFF14532D), start = Offset(cx + dx * s, cy - radius * 0.76f), end = Offset(cx + dx * s, cy + radius * 0.76f), strokeWidth = 1.5f * s)
                }
                // Supply crates & crisp infantry chevron
                drawRect(color = Color(0xFFA8A29E), topLeft = Offset(cx - radius * 0.85f, cy + radius * 0.45f), size = Size(4.2f * s, 3.2f * s))
                drawLine(color = Color(0xFFECFCCB), start = Offset(cx - 4.5f * s, cy + 2f * s), end = Offset(cx, cy - 3.2f * s), strokeWidth = 2f * s, cap = StrokeCap.Round)
                drawLine(color = Color(0xFFECFCCB), start = Offset(cx, cy - 3.2f * s), end = Offset(cx + 4.5f * s, cy + 2f * s), strokeWidth = 2f * s, cap = StrokeCap.Round)
            }

            DeployableBlueprint.VEHICLE_FACTORY -> {
                // Heavy steel tank assembly hangar with roof trusses, bay ramp & caution stripes
                drawRoundRect(
                    brush = Brush.linearGradient(
                        colors = listOf(Color(0xFF334155), Color(0xFF0F172A)),
                        start = Offset(cx - radius, cy - radius),
                        end = Offset(cx + radius, cy + radius)
                    ),
                    topLeft = Offset(cx - radius * 1.06f, cy - radius * 0.90f),
                    size = Size(radius * 2.12f, radius * 1.80f),
                    cornerRadius = CornerRadius(2.6f * s, 2.6f * s)
                )
                drawRoundRect(
                    color = Color(0xFF06B6D4),
                    topLeft = Offset(cx - radius * 1.06f, cy - radius * 0.90f),
                    size = Size(radius * 2.12f, radius * 1.80f),
                    cornerRadius = CornerRadius(2.6f * s, 2.6f * s),
                    style = Stroke(width = 1.8f * s)
                )
                // Roof steel trusses
                drawLine(color = Color(0xFF475569), start = Offset(cx - radius * 0.9f, cy - 4.5f * s), end = Offset(cx + radius * 0.9f, cy - 4.5f * s), strokeWidth = 1.8f * s)
                // Armored exit bay ramp
                drawRect(color = Color(0xFF020617), topLeft = Offset(cx - 6.5f * s, cy + 1.5f * s), size = Size(13f * s, 9.5f * s))
                drawLine(color = Color(0xFFFACC15), start = Offset(cx - 7.5f * s, cy + 1f * s), end = Offset(cx + 7.5f * s, cy + 1f * s), strokeWidth = 2f * s)
                drawCircle(color = Color(0xFF22D3EE), radius = 2.6f * s, center = Offset(cx, cy - 6f * s))
            }

            DeployableBlueprint.TECH_LAB -> {
                // Concrete radar compound + white/indigo geodesic dome + rotating radar dish
                drawCircle(color = Color(0xFF334155), radius = radius * 1.05f, center = Offset(cx, cy))
                drawCircle(color = Color(0xFF818CF8), radius = radius * 1.05f, center = Offset(cx, cy), style = Stroke(width = 1.8f * s))
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(Color(0xFF4F46E5), Color(0xFF1E1B4B)),
                        center = Offset(cx - 2f * s, cy - 2f * s),
                        radius = radius * 0.72f
                    ),
                    radius = radius * 0.70f,
                    center = Offset(cx, cy)
                )
                val rot = if (isOperational) (animTimeSec * 65f) % 360f else 0f
                rotate(degrees = rot, pivot = Offset(cx, cy)) {
                    drawArc(
                        color = Color(0xFFE0F2FE),
                        startAngle = -55f,
                        sweepAngle = 110f,
                        useCenter = false,
                        topLeft = Offset(cx - 7.5f * s, cy - 7.5f * s),
                        size = Size(15f * s, 15f * s),
                        style = Stroke(width = 2.4f * s, cap = StrokeCap.Round)
                    )
                    drawLine(color = Color(0xFF38BDF8), start = Offset(cx, cy), end = Offset(cx + 9.5f * s, cy), strokeWidth = 1.8f * s)
                }
                drawCircle(color = Color(0xFF38BDF8), radius = 2.6f * s, center = Offset(cx, cy))
            }

            DeployableBlueprint.ORBITAL_AIRSTRIKE -> {
                drawCircle(color = Color(0x44EF4444), radius = radius, center = Offset(cx, cy))
                drawCircle(color = Color(0xFFEF4444), radius = radius, center = Offset(cx, cy), style = Stroke(width = 2f * s))
                drawCircle(color = Color(0xFFF97316), radius = radius * 0.45f, center = Offset(cx, cy), style = Stroke(width = 1.6f * s))
                drawLine(color = Color(0xFFEF4444), start = Offset(cx - radius * 1.15f, cy), end = Offset(cx + radius * 1.15f, cy), strokeWidth = 1.8f * s)
                drawLine(color = Color(0xFFEF4444), start = Offset(cx, cy - radius * 1.15f), end = Offset(cx, cy + radius * 1.15f), strokeWidth = 1.8f * s)
            }
        }
    }

    // ==================== REALISTIC FRIENDLY MILITARY UNITS ====================

    fun DrawScope.drawMilitaryUnit(
        u: MilitaryUnit,
        ux: Float,
        uy: Float,
        scale: Float,
        animTimeSec: Float
    ) {
        val unitScale = scale * 1.05f
        if (u.selected) {
            val selR = when (u.unitType) {
                TrainableUnitType.HEAVY_SIEGE_TANK -> 16.5f
                TrainableUnitType.RECON_HUMVEE -> 14f
                else -> 13f
            }
            val ringColor = when (u.orderType) {
                UnitOrderType.HOLD -> Color(0xFFF59E0B)
                UnitOrderType.PATROL -> Color(0xFF22D3EE)
                UnitOrderType.FOCUS_TARGET -> Color(0xFFF97316)
                UnitOrderType.MOVE, UnitOrderType.ATTACK_MOVE -> Color(0xFF34D399)
            }
            drawCircle(color = ringColor.copy(alpha = 0.22f), radius = selR * unitScale, center = Offset(ux, uy))
            drawCircle(color = ringColor.copy(alpha = 0.88f), radius = selR * unitScale, center = Offset(ux, uy), style = Stroke(width = 1.7f * unitScale))
        }

        drawUnitArt(
            unitType = u.unitType,
            cx = ux,
            cy = uy,
            scale = unitScale,
            headingRad = u.headingRad,
            animTimeSec = animTimeSec + (u.id % 7) * 0.5f
        )

        // Persistent RTS Control Group badge [1]/[2]/[3]
        if (u.controlGroup in 1..3) {
            val bx = ux - 11.5f * unitScale
            val by = uy - 10.5f * unitScale
            val bs = 8.2f * unitScale
            drawRoundRect(
                color = Color(0xEE0B1220),
                topLeft = Offset(bx - bs * 0.5f, by - bs * 0.5f),
                size = Size(bs, bs),
                cornerRadius = CornerRadius(2f * unitScale, 2f * unitScale)
            )
            drawRoundRect(
                color = Color(0xFFFACC15),
                topLeft = Offset(bx - bs * 0.5f, by - bs * 0.5f),
                size = Size(bs, bs),
                cornerRadius = CornerRadius(2f * unitScale, 2f * unitScale),
                style = Stroke(width = 1.1f * unitScale)
            )
            val pipCount = u.controlGroup
            val pipSpan = 2.0f * unitScale
            val startPipX = bx - ((pipCount - 1) * pipSpan) * 0.5f
            for (p in 0 until pipCount) {
                drawLine(
                    color = Color(0xFFFDE047),
                    start = Offset(startPipX + p * pipSpan, by - 2.2f * unitScale),
                    end = Offset(startPipX + p * pipSpan, by + 2.2f * unitScale),
                    strokeWidth = 1.3f * unitScale,
                    cap = StrokeCap.Round
                )
            }
        }

        // Golden veterancy chevrons (★ to ★★★)
        val vetRank = u.veteranRank
        if (vetRank > 0) {
            val starSpacing = 6f * unitScale
            val startX = ux - ((vetRank - 1) * starSpacing) * 0.5f
            val starY = uy + (if (u.unitType == TrainableUnitType.HEAVY_SIEGE_TANK) 14f else 12f) * unitScale
            for (i in 0 until vetRank) {
                val sx = startX + i * starSpacing
                val starPoly = buildRegularPolygon(sx, starY, 3f * unitScale, 4, 0f)
                drawPath(starPoly, color = Color(0xFFFACC15))
                drawPath(starPoly, color = Color(0xFF78350F), style = Stroke(width = 0.8f * unitScale))
            }
        }

        if (u.hp < u.maxHp) {
            val ratio = (u.hp / u.maxHp.coerceAtLeast(1f)).coerceIn(0f, 1f)
            val barW = when (u.unitType) {
                TrainableUnitType.HEAVY_SIEGE_TANK -> 25f
                TrainableUnitType.RECON_HUMVEE -> 21f
                else -> 19f
            } * unitScale
            val topOff = when (u.unitType) {
                TrainableUnitType.HEAVY_SIEGE_TANK -> 16.5f
                TrainableUnitType.RECON_HUMVEE -> 14.5f
                else -> 13.5f
            } * unitScale
            drawTacticalHealthBar(
                cx = ux,
                topY = uy - topOff,
                width = barW,
                height = 3.6f * unitScale,
                ratio = ratio,
                fillColor = Color(0xFF22C55E)
            )
        }
    }

    fun DrawScope.drawUnitArt(
        unitType: TrainableUnitType,
        cx: Float,
        cy: Float,
        scale: Float,
        headingRad: Float = -0.5f,
        animTimeSec: Float = 0f
    ) {
        rotate(degrees = radToDeg(headingRad), pivot = Offset(cx, cy)) {
            when (unitType) {
                TrainableUnitType.RIFLE_SOLDIER -> {
                    // 3-man Realistic Special Ops Fireteam (olive BDU, tan plate carrier, backpack, Kevlar helmet, M4 rifle)
                    val bob = sin(animTimeSec * 8f) * 0.9f * scale
                    val offsets = arrayOf(
                        Offset(4.5f * scale, bob),
                        Offset(-4.5f * scale, -4.8f * scale - bob),
                        Offset(-4.5f * scale, 4.8f * scale - bob)
                    )
                    for (off in offsets) {
                        val sx = cx + off.x
                        val sy = cy + off.y
                        // Soft ground shadow
                        drawCircle(color = Color(0x77020617), radius = 4.4f * scale, center = Offset(sx + 1.2f * scale, sy + 1.6f * scale))
                        // Tactical rucksack backpack
                        drawRoundRect(
                            color = Color(0xFF57534E),
                            topLeft = Offset(sx - 4.4f * scale, sy - 2.6f * scale),
                            size = Size(2.4f * scale, 5.2f * scale),
                            cornerRadius = CornerRadius(1f * scale, 1f * scale)
                        )
                        // Olive combat shoulders
                        drawRoundRect(
                            color = Color(0xFF365314),
                            topLeft = Offset(sx - 2.6f * scale, sy - 4.5f * scale),
                            size = Size(5.4f * scale, 9f * scale),
                            cornerRadius = CornerRadius(2.4f * scale, 2.4f * scale)
                        )
                        // Tan tactical plate carrier vest
                        drawRoundRect(
                            color = Color(0xFFA8A29E),
                            topLeft = Offset(sx - 1.6f * scale, sy - 3.0f * scale),
                            size = Size(3.6f * scale, 6.0f * scale),
                            cornerRadius = CornerRadius(1.2f * scale, 1.2f * scale)
                        )
                        // Two-handed black steel assault rifle (stock + receiver + barrel)
                        drawLine(color = Color(0xFF0F172A), start = Offset(sx - 1f * scale, sy + 1.6f * scale), end = Offset(sx + 8.8f * scale, sy + 1.4f * scale), strokeWidth = 1.9f * scale, cap = StrokeCap.Round)
                        drawLine(color = Color(0xFF94A3B8), start = Offset(sx + 4.5f * scale, sy + 1.4f * scale), end = Offset(sx + 8.8f * scale, sy + 1.4f * scale), strokeWidth = 1.1f * scale, cap = StrokeCap.Round)
                        // Kevlar combat helmet + dark goggle strap
                        drawCircle(color = Color(0xFF4D7C0F), radius = 2.8f * scale, center = Offset(sx + 0.3f * scale, sy))
                        drawLine(color = Color(0xFF1E293B), start = Offset(sx + 1.8f * scale, sy - 1.8f * scale), end = Offset(sx + 1.8f * scale, sy + 1.8f * scale), strokeWidth = 1.1f * scale)
                    }
                }

                TrainableUnitType.COMBAT_ENGINEER -> {
                    // 2-man Field Combat Engineers (utility toolpack, blue/yellow safety helmet, cyan plasma arc-welder)
                    val bob = sin(animTimeSec * 8f) * 0.8f * scale
                    val offsets = arrayOf(Offset(2.5f * scale, -4.2f * scale + bob), Offset(-2.5f * scale, 4.2f * scale - bob))
                    for (off in offsets) {
                        val sx = cx + off.x
                        val sy = cy + off.y
                        drawCircle(color = Color(0x77020617), radius = 4.4f * scale, center = Offset(sx + 1f * scale, sy + 1.5f * scale))
                        // Heavy yellow utility repair pack
                        drawRoundRect(color = Color(0xFFCA8A04), topLeft = Offset(sx - 4.8f * scale, sy - 2.6f * scale), size = Size(3f * scale, 5.2f * scale), cornerRadius = CornerRadius(1f * scale, 1f * scale))
                        // Steel-blue engineer armor
                        drawRoundRect(color = Color(0xFF1E3A8A), topLeft = Offset(sx - 2.4f * scale, sy - 4.2f * scale), size = Size(5.6f * scale, 8.4f * scale), cornerRadius = CornerRadius(2.2f * scale, 2.2f * scale))
                        // Welding torch + glowing cyan arc tip
                        drawLine(color = Color(0xFF94A3B8), start = Offset(sx + 1.5f * scale, sy + 1.5f * scale), end = Offset(sx + 9.2f * scale, sy + 1.5f * scale), strokeWidth = 2f * scale, cap = StrokeCap.Round)
                        drawCircle(color = Color(0xFF38BDF8), radius = 1.9f * scale, center = Offset(sx + 9.8f * scale, sy + 1.5f * scale))
                        // Yellow tactical hard-helmet
                        drawCircle(color = Color(0xFFFACC15), radius = 2.8f * scale, center = Offset(sx + 0.4f * scale, sy))
                    }
                }

                TrainableUnitType.ROCKET_SQUAD -> {
                    // 2-man Anti-Armor Demolition Team (over-shoulder Javelin/RPG launcher + loader)
                    val bob = sin(animTimeSec * 7f) * 0.8f * scale
                    val offsets = arrayOf(Offset(2.5f * scale, -4.2f * scale + bob), Offset(-3f * scale, 4.4f * scale - bob))
                    offsets.forEachIndexed { idx, off ->
                        val sx = cx + off.x
                        val sy = cy + off.y
                        drawCircle(color = Color(0x77020617), radius = 4.5f * scale, center = Offset(sx + 1f * scale, sy + 1.5f * scale))
                        drawRoundRect(color = Color(0xFF334155), topLeft = Offset(sx - 2.6f * scale, sy - 4.4f * scale), size = Size(5.8f * scale, 8.8f * scale), cornerRadius = CornerRadius(2.2f * scale, 2.2f * scale))
                        if (idx == 0) {
                            // Heavy shoulder-mounted rocket tube + crimson warhead nose
                            drawLine(color = Color(0xFF475569), start = Offset(sx - 6f * scale, sy + 2f * scale), end = Offset(sx + 10.5f * scale, sy + 2f * scale), strokeWidth = 3.2f * scale, cap = StrokeCap.Round)
                            drawCircle(color = Color(0xFFEF4444), radius = 1.9f * scale, center = Offset(sx + 11.2f * scale, sy + 2f * scale))
                        } else {
                            // Spotter / ammo loader with spare missile pack
                            drawRoundRect(color = Color(0xFF7F1D1D), topLeft = Offset(sx - 4.8f * scale, sy - 2.4f * scale), size = Size(2.8f * scale, 4.8f * scale), cornerRadius = CornerRadius(1f * scale, 1f * scale))
                            drawLine(color = Color(0xFFCBD5E1), start = Offset(sx + 1f * scale, sy + 1.5f * scale), end = Offset(sx + 7.5f * scale, sy + 1.5f * scale), strokeWidth = 1.6f * scale)
                        }
                        drawCircle(color = Color(0xFFF43F5E), radius = 2.8f * scale, center = Offset(sx + 0.4f * scale, sy))
                    }
                }

                TrainableUnitType.SNIPER_TEAM -> {
                    // 2-man Ghillie-Camo Long-Range Sniper & Spotter with long silenced rifle & scope glint
                    val offsets = arrayOf(Offset(2.5f * scale, -3.8f * scale), Offset(-3.5f * scale, 4.2f * scale))
                    offsets.forEachIndexed { idx, off ->
                        val sx = cx + off.x
                        val sy = cy + off.y
                        drawCircle(color = Color(0x66020617), radius = 4.2f * scale, center = Offset(sx + 1f * scale, sy + 1.4f * scale))
                        // Woodland ghillie cloak shoulders
                        drawRoundRect(color = Color(0xFF14532D), topLeft = Offset(sx - 3.2f * scale, sy - 4.2f * scale), size = Size(6.4f * scale, 8.4f * scale), cornerRadius = CornerRadius(3f * scale, 3f * scale))
                        if (idx == 0) {
                            // Extra-long suppressed sniper rifle + golden optic glint
                            drawLine(color = Color(0xFF0F172A), start = Offset(sx - 2f * scale, sy + 1.4f * scale), end = Offset(sx + 13.5f * scale, sy + 1.4f * scale), strokeWidth = 1.9f * scale, cap = StrokeCap.Round)
                            drawCircle(color = Color(0xFFFEF08A), radius = 1.5f * scale, center = Offset(sx + 4.5f * scale, sy + 1.2f * scale))
                        } else {
                            // Spotter binoculars
                            drawCircle(color = Color(0xFF38BDF8), radius = 1.4f * scale, center = Offset(sx + 3.2f * scale, sy - 1f * scale))
                            drawCircle(color = Color(0xFF38BDF8), radius = 1.4f * scale, center = Offset(sx + 3.2f * scale, sy + 1f * scale))
                        }
                        drawCircle(color = Color(0xFF16A34A), radius = 2.6f * scale, center = Offset(sx + 0.3f * scale, sy))
                    }
                }

                TrainableUnitType.RECON_HUMVEE -> {
                    // Realistic Top-Down Armored Military HMMWV (desert-olive hull, radiator hood, split windshield, spare tire, gunner turret)
                    drawRoundRect(
                        color = Color(0x88020617),
                        topLeft = Offset(cx - 10.5f * scale + 1.8f, cy - 7.5f * scale + 2.6f),
                        size = Size(21f * scale, 15f * scale),
                        cornerRadius = CornerRadius(3f * scale, 3f * scale)
                    )
                    // 4 wide knobby off-road tires
                    val wheelPos = arrayOf(
                        Offset(-6.6f * scale, -8.2f * scale),
                        Offset(5.4f * scale, -8.2f * scale),
                        Offset(-6.6f * scale, 5.4f * scale),
                        Offset(5.4f * scale, 5.4f * scale)
                    )
                    for (wp in wheelPos) {
                        drawRoundRect(
                            color = Color(0xFF090D16),
                            topLeft = Offset(cx + wp.x - 2.6f * scale, cy + wp.y),
                            size = Size(5.2f * scale, 2.8f * scale),
                            cornerRadius = CornerRadius(1f * scale, 1f * scale)
                        )
                    }
                    // Armored military tan/olive HMMWV body
                    drawRoundRect(
                        brush = Brush.linearGradient(
                            colors = listOf(Color(0xFF849B54), Color(0xFF4A5D23)),
                            start = Offset(cx - 10f * scale, cy - 6.2f * scale),
                            end = Offset(cx + 10f * scale, cy + 6.2f * scale)
                        ),
                        topLeft = Offset(cx - 10f * scale, cy - 6.2f * scale),
                        size = Size(20f * scale, 12.4f * scale),
                        cornerRadius = CornerRadius(2.2f * scale, 2.2f * scale)
                    )
                    drawRoundRect(
                        color = Color(0xFFBEF264).copy(alpha = 0.7f),
                        topLeft = Offset(cx - 10f * scale, cy - 6.2f * scale),
                        size = Size(20f * scale, 12.4f * scale),
                        cornerRadius = CornerRadius(2.2f * scale, 2.2f * scale),
                        style = Stroke(width = 1.1f * scale)
                    )
                    // Hood radiator grille louvers
                    for (gy in arrayOf(-2.8f, 0f, 2.8f)) {
                        drawLine(color = Color(0xFF1E293B), start = Offset(cx + 5.6f * scale, cy + gy * scale), end = Offset(cx + 8.6f * scale, cy + gy * scale), strokeWidth = 1.1f * scale)
                    }
                    // Split armored windshield with glass glint
                    drawRoundRect(color = Color(0xFF0C4A6E), topLeft = Offset(cx + 1.8f * scale, cy - 4.6f * scale), size = Size(2.8f * scale, 4.1f * scale), cornerRadius = CornerRadius(0.8f * scale, 0.8f * scale))
                    drawRoundRect(color = Color(0xFF0C4A6E), topLeft = Offset(cx + 1.8f * scale, cy + 0.5f * scale), size = Size(2.8f * scale, 4.1f * scale), cornerRadius = CornerRadius(0.8f * scale, 0.8f * scale))
                    // Rear mounted spare tire
                    drawRoundRect(color = Color(0xFF1E293B), topLeft = Offset(cx - 11.4f * scale, cy - 2.6f * scale), size = Size(2.2f * scale, 5.2f * scale), cornerRadius = CornerRadius(0.8f * scale, 0.8f * scale))
                    // Bright headlights
                    drawCircle(color = Color(0xFFFEF08A), radius = 1.3f * scale, center = Offset(cx + 9.6f * scale, cy - 3.8f * scale))
                    drawCircle(color = Color(0xFFFEF08A), radius = 1.3f * scale, center = Offset(cx + 9.6f * scale, cy + 3.8f * scale))
                    // Roof armored gunner ring & .50-cal MG
                    drawCircle(color = Color(0xFF334155), radius = 3.5f * scale, center = Offset(cx - 2.2f * scale, cy))
                    drawLine(color = Color(0xFFCBD5E1), start = Offset(cx - 1f * scale, cy), end = Offset(cx + 12.2f * scale, cy), strokeWidth = 2f * scale, cap = StrokeCap.Round)
                    drawCircle(color = Color(0xFF64748B), radius = 1.8f * scale, center = Offset(cx - 2.2f * scale, cy))
                }

                TrainableUnitType.FLAME_SQUAD -> {
                    // 2-man Heavy Incendiary Specialists (twin napalm cylinders, fireproof armor, respirator helmet, brass flame lance)
                    val bob = sin(animTimeSec * 7.5f) * 0.9f * scale
                    val offsets = arrayOf(
                        Offset(2f * scale, -4.4f * scale + bob),
                        Offset(-2f * scale, 4.4f * scale - bob)
                    )
                    for (off in offsets) {
                        val sx = cx + off.x
                        val sy = cy + off.y
                        drawCircle(color = Color(0x77020617), radius = 4.8f * scale, center = Offset(sx + 1.2f * scale, sy + 1.6f * scale))
                        // Twin pressurized napalm tanks on back
                        drawRoundRect(color = Color(0xFFEA580C), topLeft = Offset(sx - 5.4f * scale, sy - 3.2f * scale), size = Size(3.8f * scale, 2.8f * scale), cornerRadius = CornerRadius(1.2f * scale, 1.2f * scale))
                        drawRoundRect(color = Color(0xFFEA580C), topLeft = Offset(sx - 5.4f * scale, sy + 0.4f * scale), size = Size(3.8f * scale, 2.8f * scale), cornerRadius = CornerRadius(1.2f * scale, 1.2f * scale))
                        // Heavy charcoal fireproof shoulders
                        drawRoundRect(color = Color(0xFF44403C), topLeft = Offset(sx - 2.4f * scale, sy - 4.4f * scale), size = Size(6.2f * scale, 8.8f * scale), cornerRadius = CornerRadius(2.4f * scale, 2.4f * scale))
                        // Steel flamethrower lance + glowing yellow/blue pilot spark
                        drawLine(color = Color(0xFF94A3B8), start = Offset(sx + 2f * scale, sy + 1.6f * scale), end = Offset(sx + 10.5f * scale, sy + 1.6f * scale), strokeWidth = 2.2f * scale, cap = StrokeCap.Round)
                        drawCircle(color = Color(0xFFFDE047), radius = 1.8f * scale, center = Offset(sx + 11.2f * scale, sy + 1.6f * scale))
                        // Respirator visor helmet
                        drawCircle(color = Color(0xFF78716C), radius = 3.1f * scale, center = Offset(sx + 0.5f * scale, sy))
                        drawCircle(color = Color(0xFFF97316), radius = 1.5f * scale, center = Offset(sx + 2.2f * scale, sy))
                    }
                }

                TrainableUnitType.HEAVY_SIEGE_TANK -> {
                    // Realistic Top-Down M1 Abrams / Leopard Main Battle Tank
                    drawRoundRect(
                        color = Color(0x88020617),
                        topLeft = Offset(cx - 13f * scale + 2.2f, cy - 10.5f * scale + 3f),
                        size = Size(26f * scale, 21f * scale),
                        cornerRadius = CornerRadius(3.5f * scale, 3.5f * scale)
                    )
                    // Segmented steel caterpillar treads
                    drawRoundRect(color = Color(0xFF0F172A), topLeft = Offset(cx - 13.5f * scale, cy - 10.6f * scale), size = Size(27f * scale, 4.4f * scale), cornerRadius = CornerRadius(1.2f * scale, 1.2f * scale))
                    drawRoundRect(color = Color(0xFF0F172A), topLeft = Offset(cx - 13.5f * scale, cy + 6.2f * scale), size = Size(27f * scale, 4.4f * scale), cornerRadius = CornerRadius(1.2f * scale, 1.2f * scale))
                    for (t in -11..11 step 4) {
                        drawLine(color = Color(0xFF334155), start = Offset(cx + t * scale, cy - 10.2f * scale), end = Offset(cx + t * scale, cy - 6.6f * scale), strokeWidth = 1.1f * scale)
                        drawLine(color = Color(0xFF334155), start = Offset(cx + t * scale, cy + 6.6f * scale), end = Offset(cx + t * scale, cy + 10.2f * scale), strokeWidth = 1.1f * scale)
                    }
                    // Sloped composite armored hull + reactive side skirts
                    drawRoundRect(
                        brush = Brush.linearGradient(
                            colors = listOf(Color(0xFF64748B), Color(0xFF334155)),
                            start = Offset(cx - 11.5f * scale, cy - 7f * scale),
                            end = Offset(cx + 11.5f * scale, cy + 7f * scale)
                        ),
                        topLeft = Offset(cx - 11.5f * scale, cy - 7f * scale),
                        size = Size(23f * scale, 14f * scale),
                        cornerRadius = CornerRadius(2.4f * scale, 2.4f * scale)
                    )
                    drawRoundRect(
                        color = Color(0xFF22D3EE).copy(alpha = 0.7f),
                        topLeft = Offset(cx - 11.5f * scale, cy - 7f * scale),
                        size = Size(23f * scale, 14f * scale),
                        cornerRadius = CornerRadius(2.4f * scale, 2.4f * scale),
                        style = Stroke(width = 1.2f * scale)
                    )
                    // Rear engine exhaust grilles
                    for (ey in arrayOf(-4.2f, -1.4f, 1.4f, 4.2f)) {
                        drawLine(color = Color(0xFF0F172A), start = Offset(cx - 10.2f * scale, cy + ey * scale), end = Offset(cx - 6.5f * scale, cy + ey * scale), strokeWidth = 1.3f * scale)
                    }
                    // Angular beveled MBT turret + commander hatch + mantlet
                    val turretPath = Path().apply {
                        moveTo(cx - 7f * scale, cy - 4.8f * scale)
                        lineTo(cx + 4.5f * scale, cy - 5.4f * scale)
                        lineTo(cx + 7f * scale, cy - 2.6f * scale)
                        lineTo(cx + 7f * scale, cy + 2.6f * scale)
                        lineTo(cx + 4.5f * scale, cy + 5.4f * scale)
                        lineTo(cx - 7f * scale, cy + 4.8f * scale)
                        close()
                    }
                    drawPath(
                        turretPath,
                        brush = Brush.linearGradient(
                            colors = listOf(Color(0xFF475569), Color(0xFF1E293B)),
                            start = Offset(cx - 7f * scale, cy - 5f * scale),
                            end = Offset(cx + 7f * scale, cy + 5f * scale)
                        )
                    )
                    drawPath(turretPath, color = Color(0xFF94A3B8), style = Stroke(width = 1.1f * scale))
                    // 120mm smoothbore barrel + mid-barrel bore evacuator + muzzle brake
                    drawLine(color = Color(0xFFCBD5E1), start = Offset(cx + 5f * scale, cy), end = Offset(cx + 20.5f * scale, cy), strokeWidth = 3f * scale, cap = StrokeCap.Round)
                    drawLine(color = Color(0xFF475569), start = Offset(cx + 11.5f * scale, cy), end = Offset(cx + 14.8f * scale, cy), strokeWidth = 4.4f * scale, cap = StrokeCap.Round)
                    drawCircle(color = Color(0xFF06B6D4), radius = 2.4f * scale, center = Offset(cx - 1.8f * scale, cy - 1.6f * scale))
                }
            }
        }
    }

    // ==================== ANIMATED ZOMBIE ARCHETYPES ====================

    fun DrawScope.drawZombieEntity(
        z: ZombieHostile,
        zx: Float,
        zy: Float,
        facingRad: Float,
        scale: Float,
        animTimeSec: Float
    ) {
        val phase = animTimeSec * (if (z.archetype == ZombieArchetype.RUNNER) 11f else 6.5f) + (z.id % 11)
        val sway = sin(phase) * 2.0f * scale
        val sizeMult = when (z.archetype) {
            ZombieArchetype.WALKER -> 0.96f
            ZombieArchetype.RUNNER -> 0.86f
            ZombieArchetype.SPITTER -> 1.02f
            ZombieArchetype.JUGGERNAUT -> 1.60f
            ZombieArchetype.SIEGE_TITAN -> 2.25f
        } * scale

        if (z.archetype == ZombieArchetype.SIEGE_TITAN) {
            val bossPulse = 0.85f + 0.15f * sin(animTimeSec * 5f)
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(Color(0x99F97316), Color(0x44DC2626), Color.Transparent),
                    center = Offset(zx, zy),
                    radius = 16f * sizeMult * bossPulse
                ),
                radius = 16f * sizeMult * bossPulse,
                center = Offset(zx, zy)
            )
            drawCircle(color = Color(0xCCF97316), radius = 11.5f * sizeMult, center = Offset(zx, zy), style = Stroke(width = 2.2f * scale))
        }

        drawCircle(color = Color(0x66020617), radius = 7f * sizeMult, center = Offset(zx + 1.5f * scale, zy + 2.2f * scale))

        if (z.slowTimer > 0f) {
            drawCircle(color = Color(0x5538BDF8), radius = 9.5f * sizeMult, center = Offset(zx, zy))
            drawCircle(color = Color(0xFF38BDF8), radius = 9.5f * sizeMult, center = Offset(zx, zy), style = Stroke(width = 1.6f * scale))
        }

        val (bodyColor, headColor, eyeColor) = when (z.archetype) {
            ZombieArchetype.WALKER -> Triple(Color(0xFF7F1D1D), Color(0xFF84A98C), Color(0xFFEF4444))
            ZombieArchetype.RUNNER -> Triple(Color(0xFF9A3412), Color(0xFFF97316), Color(0xFFFEF08A))
            ZombieArchetype.SPITTER -> Triple(Color(0xFF365314), Color(0xFF84CC16), Color(0xFFD9F99D))
            ZombieArchetype.JUGGERNAUT -> Triple(Color(0xFF450A0A), Color(0xFFDC2626), Color(0xFFFBBF24))
            ZombieArchetype.SIEGE_TITAN -> Triple(Color(0xFF1F070A), Color(0xFFEF4444), Color(0xFFFEF08A))
        }

        rotate(degrees = radToDeg(facingRad), pivot = Offset(zx, zy)) {
            drawLine(color = headColor, start = Offset(zx + 1f * sizeMult, zy - 4.5f * sizeMult), end = Offset(zx + 8.5f * sizeMult, zy - 3.5f * sizeMult + sway * 0.6f), strokeWidth = 2.4f * sizeMult, cap = StrokeCap.Round)
            drawLine(color = headColor, start = Offset(zx + 1f * sizeMult, zy + 4.5f * sizeMult), end = Offset(zx + 8.5f * sizeMult, zy + 3.5f * sizeMult - sway * 0.6f), strokeWidth = 2.4f * sizeMult, cap = StrokeCap.Round)

            drawRoundRect(
                color = bodyColor,
                topLeft = Offset(zx - 4.2f * sizeMult, zy - 6.2f * sizeMult),
                size = Size(8.4f * sizeMult, 12.4f * sizeMult),
                cornerRadius = CornerRadius(3.5f * sizeMult, 3.5f * sizeMult)
            )

            if (z.archetype == ZombieArchetype.SPITTER) {
                drawCircle(color = Color(0xFFA3E635), radius = 3.2f * sizeMult, center = Offset(zx - 3.5f * sizeMult, zy - 3f * sizeMult))
                drawCircle(color = Color(0xFFA3E635), radius = 3.2f * sizeMult, center = Offset(zx - 3.5f * sizeMult, zy + 3f * sizeMult))
            } else if (z.archetype == ZombieArchetype.JUGGERNAUT) {
                drawRoundRect(color = Color(0xFF991B1B), topLeft = Offset(zx - 5.5f * sizeMult, zy - 7.5f * sizeMult), size = Size(11f * sizeMult, 15f * sizeMult), cornerRadius = CornerRadius(3f * sizeMult, 3f * sizeMult), style = Stroke(width = 2f * scale))
            } else if (z.archetype == ZombieArchetype.SIEGE_TITAN) {
                drawRoundRect(color = Color(0xFFF97316), topLeft = Offset(zx - 6.2f * sizeMult, zy - 8.4f * sizeMult), size = Size(12.4f * sizeMult, 16.8f * sizeMult), cornerRadius = CornerRadius(3.5f * sizeMult, 3.5f * sizeMult), style = Stroke(width = 2.6f * scale))
                drawCircle(color = Color(0xFFFACC15), radius = 3.6f * sizeMult, center = Offset(zx - 2.2f * sizeMult, zy))
                drawCircle(color = Color(0xFFEF4444), radius = 1.9f * sizeMult, center = Offset(zx - 2.2f * sizeMult, zy))
            }

            drawCircle(color = headColor, radius = 4.2f * sizeMult, center = Offset(zx + 1.5f * sizeMult, zy))
            drawCircle(color = eyeColor, radius = 1.1f * sizeMult, center = Offset(zx + 4.2f * sizeMult, zy - 1.5f * sizeMult))
            drawCircle(color = eyeColor, radius = 1.1f * sizeMult, center = Offset(zx + 4.2f * sizeMult, zy + 1.5f * sizeMult))
        }

        if (z.hp < z.maxHp || z.archetype == ZombieArchetype.SIEGE_TITAN) {
            val hpRatio = (z.hp / z.maxHp.coerceAtLeast(1f)).coerceIn(0f, 1f)
            val isBoss = z.archetype == ZombieArchetype.SIEGE_TITAN
            drawTacticalHealthBar(
                cx = zx,
                topY = zy - (if (isBoss) 12.5f else 10f) * sizeMult,
                width = (if (isBoss) 22f else 16f) * sizeMult,
                height = (if (isBoss) 5.2f else 3.2f) * scale,
                ratio = hpRatio,
                fillColor = if (isBoss) Color(0xFFF97316) else Color(0xFFEF4444)
            )
        }
    }

    // ==================== FORTIFIED ZOMBIE OUTPOST BASES ====================

    fun DrawScope.drawZombieBase(
        base: ZombieOutpostBase,
        bx: Float,
        by: Float,
        scale: Float,
        animTimeSec: Float
    ) {
        val pulse = 0.90f + 0.10f * sin(animTimeSec * 3.4f)
        val r = (14f + base.tier * 2f) * scale

        // Corrupted hazard aura
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(Color(0x77B91C1C), Color(0x28450A0A), Color.Transparent),
                center = Offset(bx, by),
                radius = r * 1.95f * pulse
            ),
            radius = r * 1.95f * pulse,
            center = Offset(bx, by)
        )

        // Ruined dark-concrete compound slab with jagged spikes
        drawRoundRect(
            color = Color(0xFF1C1917),
            topLeft = Offset(bx - r, by - r * 0.9f),
            size = Size(r * 2f, r * 1.8f),
            cornerRadius = CornerRadius(3f * scale, 3f * scale)
        )
        drawRoundRect(
            color = Color(0xFF991B1B),
            topLeft = Offset(bx - r, by - r * 0.9f),
            size = Size(r * 2f, r * 1.8f),
            cornerRadius = CornerRadius(3f * scale, 3f * scale),
            style = Stroke(width = 2.2f * scale)
        )

        // Bio-mass veins crawling across shattered bunker walls
        for (i in 0 until 6) {
            val ang = (i * 60.0 + 18.0) * PI / 180.0
            drawLine(
                color = Color(0xFFDC2626),
                start = Offset(bx, by),
                end = Offset(bx + cos(ang).toFloat() * r * 1.25f, by + sin(ang).toFloat() * r * 1.25f),
                strokeWidth = 2.6f * scale,
                cap = StrokeCap.Round
            )
        }

        // Ruined bunker dome + pulsing infected core & egg sacs
        drawCircle(color = Color(0xFF450A0A), radius = r * 0.68f, center = Offset(bx, by))
        drawCircle(color = Color(0xFFEF4444), radius = r * 0.42f * pulse, center = Offset(bx, by))
        drawCircle(color = Color(0xFFF97316), radius = r * 0.20f * pulse, center = Offset(bx - 2f * scale, by - 1.5f * scale))
        drawCircle(color = Color(0xFF84CC16), radius = 2.6f * scale, center = Offset(bx + r * 0.55f, by + r * 0.45f))
        drawCircle(color = Color(0xFF84CC16), radius = 2.2f * scale, center = Offset(bx - r * 0.55f, by - r * 0.40f))

        // Outpost Base Health Bar
        val hpRatio = (base.hp / base.maxHp.coerceAtLeast(1f)).coerceIn(0f, 1f)
        drawTacticalHealthBar(
            cx = bx,
            topY = by - r * 1.38f,
            width = r * 2.4f,
            height = 4.6f * scale,
            ratio = hpRatio,
            fillColor = Color(0xFFEF4444)
        )
    }

    // ==================== PULSING ORGANIC DISTRICT ZOMBIE HIVES ====================

    fun DrawScope.drawZombieHive(
        hive: ZombieHive,
        hx: Float,
        hy: Float,
        scale: Float,
        animTimeSec: Float
    ) {
        val pulse = 0.88f + 0.12f * sin(animTimeSec * 3.8f)
        val r = (15f + hive.tier * 3f) * scale

        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(Color(0x88DC2626), Color(0x337F1D1D), Color.Transparent),
                center = Offset(hx, hy),
                radius = r * 2.1f * pulse
            ),
            radius = r * 2.1f * pulse,
            center = Offset(hx, hy)
        )

        for (i in 0 until 8) {
            val ang = (i * 45.0 + sin(animTimeSec * 2f + i) * 6.0) * PI / 180.0
            drawLine(
                color = Color(0xFF991B1B),
                start = Offset(hx, hy),
                end = Offset(hx + cos(ang).toFloat() * r * 1.45f, hy + sin(ang).toFloat() * r * 1.45f),
                strokeWidth = 3.2f * scale,
                cap = StrokeCap.Round
            )
        }

        val poly = buildRegularPolygon(hx, hy, r * pulse, 7, animTimeSec * 0.15f)
        drawPath(poly, color = Color(0xFF450A0A))
        drawPath(poly, color = Color(0xFFFF3B30), style = Stroke(width = 2.6f * scale))

        drawCircle(color = Color(0xFFEF4444), radius = r * 0.48f * pulse, center = Offset(hx, hy))
        drawCircle(color = Color(0xFFFCA5A5), radius = r * 0.22f * pulse, center = Offset(hx - 2f * scale, hy - 2f * scale))

        val hpRatio = (hive.hp / hive.maxHp.coerceAtLeast(1f)).coerceIn(0f, 1f)
        drawTacticalHealthBar(
            cx = hx,
            topY = hy - r * 1.55f,
            width = r * 2.6f,
            height = 5.5f * scale,
            ratio = hpRatio,
            fillColor = Color(0xFFFF3B30)
        )
    }

    // ==================== MAP RESOURCE NODES ====================

    fun DrawScope.drawResourceNode(
        node: MapResourceNode,
        nx: Float,
        ny: Float,
        scale: Float,
        animTimeSec: Float
    ) {
        val r = 12f * scale
        val ringColor = if (node.captured) Color(0xFF22C55E) else Color(0xFF94A3B8)
        val pulse = if (node.captured) 0.85f + 0.15f * sin(animTimeSec * 3.5f) else 1f

        drawCircle(color = ringColor.copy(alpha = if (node.captured) 0.22f else 0.12f), radius = (r + 5.5f * scale) * pulse, center = Offset(nx, ny))
        drawCircle(color = ringColor, radius = r + 5f * scale, center = Offset(nx, ny), style = Stroke(width = if (node.boostedByRefinery) 2.8f * scale else 1.6f * scale))
        drawCircle(color = Color(0xEE0B1220), radius = r, center = Offset(nx, ny))

        when (node.type) {
            ResourceNodeType.SCRAPYARD -> {
                drawCircle(color = Color(0xFFF59E0B), radius = r * 0.72f, center = Offset(nx, ny), style = Stroke(width = 2.2f * scale))
                drawRect(color = Color(0xFFF59E0B), topLeft = Offset(nx - 4f * scale, ny - 4f * scale), size = Size(8f * scale, 8f * scale))
                drawCircle(color = Color(0xFF0B1220), radius = 2.2f * scale, center = Offset(nx, ny))
            }
            ResourceNodeType.FUEL_DEPOT -> {
                drawRoundRect(color = Color(0xFF06B6D4), topLeft = Offset(nx - 6f * scale, ny - 5f * scale), size = Size(5f * scale, 10f * scale), cornerRadius = CornerRadius(2.2f * scale, 2.2f * scale))
                drawRoundRect(color = Color(0xFF22D3EE), topLeft = Offset(nx + 1f * scale, ny - 5f * scale), size = Size(5f * scale, 10f * scale), cornerRadius = CornerRadius(2.2f * scale, 2.2f * scale))
            }
            ResourceNodeType.SUBSTATION -> {
                drawLine(color = Color(0xFFFDE047), start = Offset(nx + 2f * scale, ny - 6.5f * scale), end = Offset(nx - 3f * scale, ny + 0.5f * scale), strokeWidth = 2.5f * scale, cap = StrokeCap.Round)
                drawLine(color = Color(0xFFFDE047), start = Offset(nx - 3f * scale, ny + 0.5f * scale), end = Offset(nx + 3f * scale, ny + 0.5f * scale), strokeWidth = 2.5f * scale, cap = StrokeCap.Round)
                drawLine(color = Color(0xFFFDE047), start = Offset(nx + 3f * scale, ny + 0.5f * scale), end = Offset(nx - 2f * scale, ny + 6.5f * scale), strokeWidth = 2.5f * scale, cap = StrokeCap.Round)
            }
        }
    }

    // ==================== DYNAMIC MAP EVENTS (SUPPLY DROPS & SURVIVOR SOS) ====================

    fun DrawScope.drawMapEvent(
        event: MapEventEntity,
        ex: Float,
        ey: Float,
        scale: Float,
        animTimeSec: Float
    ) {
        val isDrop = event.type == MapEventType.HELICOPTER_SUPPLY_DROP
        val primary = if (isDrop) Color(0xFFFACC15) else Color(0xFF22D3EE)
        val pulse = (animTimeSec * 1.4f) % 1f
        val r = 15f * scale

        drawCircle(color = primary.copy(alpha = (1f - pulse) * 0.65f), radius = r * (1.1f + pulse * 1.6f), center = Offset(ex, ey), style = Stroke(width = 2.2f * scale))
        drawCircle(color = primary.copy(alpha = 0.22f), radius = r * 1.25f, center = Offset(ex, ey))
        drawCircle(color = Color(0xEE0B1220), radius = r, center = Offset(ex, ey))

        val timeFrac = (event.secondsRemaining / event.maxSeconds.coerceAtLeast(1f)).coerceIn(0f, 1f)
        drawArc(
            color = primary,
            startAngle = -90f,
            sweepAngle = 360f * timeFrac,
            useCenter = false,
            topLeft = Offset(ex - r * 1.18f, ey - r * 1.18f),
            size = Size(r * 2.36f, r * 2.36f),
            style = Stroke(width = 2.6f * scale, cap = StrokeCap.Round)
        )

        if (isDrop) {
            drawRoundRect(color = Color(0xFFD97706), topLeft = Offset(ex - 6.5f * scale, ey - 4.5f * scale), size = Size(13f * scale, 10f * scale), cornerRadius = CornerRadius(2f * scale, 2f * scale))
            drawRoundRect(color = Color(0xFFFEF08A), topLeft = Offset(ex - 6.5f * scale, ey - 4.5f * scale), size = Size(13f * scale, 10f * scale), cornerRadius = CornerRadius(2f * scale, 2f * scale), style = Stroke(width = 1.5f * scale))
            drawLine(color = Color(0xFF0F172A), start = Offset(ex - 6f * scale, ey + 0.5f * scale), end = Offset(ex + 6f * scale, ey + 0.5f * scale), strokeWidth = 2f * scale)
            drawArc(color = Color(0xFFFDE047), startAngle = 190f, sweepAngle = 160f, useCenter = false, topLeft = Offset(ex - 7.5f * scale, ey - 13f * scale), size = Size(15f * scale, 9.5f * scale), style = Stroke(width = 2.2f * scale, cap = StrokeCap.Round))
        } else {
            drawCircle(color = Color(0xFF0891B2), radius = 8f * scale, center = Offset(ex, ey))
            drawLine(color = Color.White, start = Offset(ex - 4.8f * scale, ey), end = Offset(ex + 4.8f * scale, ey), strokeWidth = 2.8f * scale, cap = StrokeCap.Round)
            drawLine(color = Color.White, start = Offset(ex, ey - 4.8f * scale), end = Offset(ex, ey + 4.8f * scale), strokeWidth = 2.8f * scale, cap = StrokeCap.Round)
        }
    }

    // ==================== LIVE DRAG-TO-PLACE GHOST PREVIEW ====================

    fun DrawScope.drawPlacementGhost(
        blueprint: DeployableBlueprint,
        gx: Float,
        gy: Float,
        scale: Float,
        roadAngleRad: Float,
        valid: Boolean,
        rangePx: Float,
        animTimeSec: Float
    ) {
        val baseRadius = buildingRadius(blueprint) * scale
        val tint = if (valid) Color(0xFF22C55E) else Color(0xFFEF4444)
        val pulse = 0.85f + 0.15f * sin(animTimeSec * 6f)

        if (rangePx > 8f) {
            drawCircle(color = tint.copy(alpha = 0.14f), radius = rangePx, center = Offset(gx, gy))
            drawCircle(color = tint.copy(alpha = 0.72f), radius = rangePx, center = Offset(gx, gy), style = Stroke(width = 1.8f))
        }

        drawCircle(color = tint.copy(alpha = 0.28f), radius = baseRadius * 1.48f * pulse, center = Offset(gx, gy))
        drawCircle(color = tint, radius = baseRadius * 1.48f, center = Offset(gx, gy), style = Stroke(width = 2.4f * scale))

        drawBlueprintArt(
            blueprint = blueprint,
            cx = gx,
            cy = gy,
            radius = baseRadius,
            turretAngleRad = -0.55f,
            roadAngleRad = if (blueprint.requiresRoadPlacement) roadAngleRad else null,
            animTimeSec = animTimeSec,
            isOperational = valid
        )
    }

    // ==================== HELPERS ====================

    private fun DrawScope.drawTacticalHealthBar(
        cx: Float,
        topY: Float,
        width: Float,
        height: Float,
        ratio: Float,
        fillColor: Color
    ) {
        drawRoundRect(
            color = Color(0xDD020617),
            topLeft = Offset(cx - width * 0.5f - 1f, topY - 1f),
            size = Size(width + 2f, height + 2f),
            cornerRadius = CornerRadius(2f, 2f)
        )
        drawRoundRect(
            color = fillColor,
            topLeft = Offset(cx - width * 0.5f, topY),
            size = Size(width * ratio.coerceIn(0f, 1f), height),
            cornerRadius = CornerRadius(1.5f, 1.5f)
        )
    }

    private fun buildRegularPolygon(
        cx: Float,
        cy: Float,
        radius: Float,
        sides: Int,
        rotationOffsetRad: Float
    ): Path {
        return Path().apply {
            for (i in 0 until sides) {
                val angle = rotationOffsetRad + (2.0 * PI * i / sides)
                val x = cx + cos(angle).toFloat() * radius
                val y = cy + sin(angle).toFloat() * radius
                if (i == 0) moveTo(x, y) else lineTo(x, y)
            }
            close()
        }
    }
}
