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
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/**
 * High-craft top-down tactical RTS vector artwork renderer for:
 * - Primary HQ Citadel & all 13 deployable military structures
 * - 3-man Rifle Fireteams, 2-man Pyro Teams, and Heavy Siege Tanks
 * - 4 animated Zombie archetypes (Walker, Runner, Spitter, Juggernaut)
 * - Pulsing organic Zombie Hives & illustrated Map Resource Nodes
 */
object GameEntityRenderer {

    private fun radToDeg(rad: Float): Float = (rad * 180.0 / PI).toFloat()

    // ==================== PRIMARY HQ CITADEL ====================

    fun DrawScope.drawPrimaryHqCitadel(
        cx: Float,
        cy: Float,
        scale: Float,
        cannonAngleRad: Float,
        hpRatio: Float,
        animTimeSec: Float
    ) {
        val r = 20f * scale
        // Ground shadow
        drawCircle(
            color = Color(0x88020617),
            radius = r * 1.24f,
            center = Offset(cx + 3.5f * scale, cy + 4.5f * scale)
        )

        // Octagonal concrete bastion base
        val oct = buildRegularPolygon(cx, cy, r * 1.12f, 8, PI.toFloat() / 8f)
        drawPath(oct, color = Color(0xFF1E293B))
        drawPath(oct, color = Color(0xFF475569), style = Stroke(width = 2.4f * scale))

        // Corner armored bastion pads
        val corners = arrayOf(-1f to -1f, 1f to -1f, 1f to 1f, -1f to 1f)
        for ((dx, dy) in corners) {
            drawCircle(
                color = Color(0xFF0F172A),
                radius = 5.5f * scale,
                center = Offset(cx + dx * r * 0.72f, cy + dy * r * 0.72f)
            )
            drawCircle(
                color = Color(0xFF22C55E),
                radius = 2.4f * scale,
                center = Offset(cx + dx * r * 0.72f, cy + dy * r * 0.72f)
            )
        }

        // Inner reinforced deck + glowing emerald reactor pulse
        val pulse = 0.72f + 0.28f * sin(animTimeSec * 3.2f)
        drawCircle(color = Color(0xFF0B1220), radius = r * 0.72f, center = Offset(cx, cy))
        drawCircle(
            color = Color(0xFF22C55E).copy(alpha = 0.28f * pulse),
            radius = r * 0.66f,
            center = Offset(cx, cy)
        )
        drawCircle(
            color = Color(0xFF22C55E),
            radius = r * 0.72f,
            center = Offset(cx, cy),
            style = Stroke(width = 2.2f * scale)
        )

        // Rotating twin-barrel CIWS auto-cannon
        rotate(degrees = radToDeg(cannonAngleRad), pivot = Offset(cx, cy)) {
            drawRoundRect(
                color = Color(0xFF334155),
                topLeft = Offset(cx - 8f * scale, cy - 8f * scale),
                size = Size(16f * scale, 16f * scale),
                cornerRadius = CornerRadius(4f * scale, 4f * scale)
            )
            // Dual heavy barrels
            drawLine(
                color = Color(0xFFFBBF24),
                start = Offset(cx + 4f * scale, cy - 3.5f * scale),
                end = Offset(cx + 25f * scale, cy - 3.5f * scale),
                strokeWidth = 3.2f * scale,
                cap = StrokeCap.Round
            )
            drawLine(
                color = Color(0xFFFBBF24),
                start = Offset(cx + 4f * scale, cy + 3.5f * scale),
                end = Offset(cx + 25f * scale, cy + 3.5f * scale),
                strokeWidth = 3.2f * scale,
                cap = StrokeCap.Round
            )
            drawCircle(color = Color(0xFF22C55E), radius = 3.5f * scale, center = Offset(cx - 1f * scale, cy))
        }

        // Segmented HQ health bar
        drawTacticalHealthBar(
            cx = cx,
            topY = cy - r * 1.48f,
            width = 52f * scale,
            height = 5.5f * scale,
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
        val baseRadius = when (b.blueprint) {
            DeployableBlueprint.ROAD_MINEFIELD -> 10f
            DeployableBlueprint.ROAD_BARRICADE -> 11f
            DeployableBlueprint.ROAD_CHECKPOINT -> 12.5f
            DeployableBlueprint.FORWARD_HQ_BASE, DeployableBlueprint.HEAVY_FORTRESS -> 16f
            DeployableBlueprint.VEHICLE_FACTORY, DeployableBlueprint.INFANTRY_BARRACKS -> 14.5f
            else -> 12.5f
        } * scale

        // Selection glow ring
        if (isSelected) {
            drawCircle(
                color = Color(0x3338BDF8),
                radius = baseRadius * 1.48f,
                center = Offset(bx, by)
            )
            drawCircle(
                color = Color(0xFF38BDF8),
                radius = baseRadius * 1.48f,
                center = Offset(bx, by),
                style = Stroke(width = 2.2f * scale)
            )
        }

        // Ground shadow
        drawCircle(
            color = Color(0x75020617),
            radius = baseRadius * 1.08f,
            center = Offset(bx + 2.5f * scale, by + 3.5f * scale)
        )

        // Detailed blueprint silhouette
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

        // Construction scaffolding overlay if building is still constructing
        if (b.buildProgress < 1f) {
            drawArc(
                color = Color(0xFF38BDF8),
                startAngle = -90f,
                sweepAngle = 360f * b.buildProgress.coerceIn(0f, 1f),
                useCenter = false,
                topLeft = Offset(bx - baseRadius * 1.25f, by - baseRadius * 1.25f),
                size = Size(baseRadius * 2.5f, baseRadius * 2.5f),
                style = Stroke(width = 3f * scale, cap = StrokeCap.Round)
            )
        }

        // Low-power flashing red bolt dot
        if (isLowPower && b.effectivePowerDelta() < 0) {
            val blink = if ((animTimeSec * 4f).toInt() % 2 == 0) 1f else 0.35f
            drawCircle(
                color = Color(0xFFEF4444).copy(alpha = blink),
                radius = 4.2f * scale,
                center = Offset(bx + baseRadius * 0.85f, by - baseRadius * 0.85f)
            )
        }

        // Upgrade level chevron pips below building
        if (b.level > 1) {
            val count = b.level.coerceAtMost(5)
            val spacing = 5.5f * scale
            val startX = bx - ((count - 1) * spacing) * 0.5f
            for (i in 0 until count) {
                drawCircle(
                    color = Color(0xFFFBBF24),
                    radius = 2.2f * scale,
                    center = Offset(startX + i * spacing, by + baseRadius + 5.5f * scale)
                )
            }
        }

        // HP bar when damaged
        if (b.buildProgress >= 1f && b.hp < b.maxHp) {
            val ratio = (b.hp / b.maxHp.coerceAtLeast(1f)).coerceIn(0f, 1f)
            drawTacticalHealthBar(
                cx = bx,
                topY = by - baseRadius - 9f * scale,
                width = baseRadius * 2.1f,
                height = 4.2f * scale,
                ratio = ratio,
                fillColor = if (ratio > 0.45f) Color(0xFF22C55E) else Color(0xFFEF4444)
            )
        }
    }

    /**
     * Reusable crisp vector artwork for both live battlefield buildings AND HUD build cards!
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
        val s = radius / 15f
        val roadBarrierDeg = if (roadAngleRad != null) radToDeg(roadAngleRad) + 90f else 0f
        when (blueprint) {
            DeployableBlueprint.ROAD_BARRICADE -> {
                // Heavy steel roadblock aligned across the real street with diagonal hazard chevrons
                rotate(degrees = roadBarrierDeg, pivot = Offset(cx, cy)) {
                    val w = radius * 2.2f
                    val h = radius * 1.15f
                    drawRoundRect(
                        color = Color(0xFF1E293B),
                        topLeft = Offset(cx - w * 0.5f, cy - h * 0.5f),
                        size = Size(w, h),
                        cornerRadius = CornerRadius(3f * s, 3f * s)
                    )
                    drawRoundRect(
                        color = Color(0xFFFACC15),
                        topLeft = Offset(cx - w * 0.5f, cy - h * 0.5f),
                        size = Size(w, h),
                        cornerRadius = CornerRadius(3f * s, 3f * s),
                        style = Stroke(width = 2.2f * s)
                    )
                    for (i in -1..1) {
                        val ox = cx + i * (w * 0.26f)
                        drawLine(
                            color = Color(0xFFFACC15),
                            start = Offset(ox - 3.5f * s, cy - h * 0.42f),
                            end = Offset(ox + 3.5f * s, cy + h * 0.42f),
                            strokeWidth = 3f * s
                        )
                    }
                    drawCircle(color = Color(0xFF78716C), radius = 3.5f * s, center = Offset(cx - w * 0.48f, cy))
                    drawCircle(color = Color(0xFF78716C), radius = 3.5f * s, center = Offset(cx + w * 0.48f, cy))
                }
            }

            DeployableBlueprint.ROAD_MINEFIELD -> {
                // Buried C4 ambush mine strip aligned across the road with blinking armed LEDs
                rotate(degrees = roadBarrierDeg, pivot = Offset(cx, cy)) {
                    val w = radius * 2.1f
                    val h = radius * 1.05f
                    drawRoundRect(
                        color = Color(0xAA292524),
                        topLeft = Offset(cx - w * 0.5f, cy - h * 0.5f),
                        size = Size(w, h),
                        cornerRadius = CornerRadius(3f * s, 3f * s)
                    )
                    drawRoundRect(
                        color = Color(0xFFF97316),
                        topLeft = Offset(cx - w * 0.5f, cy - h * 0.5f),
                        size = Size(w, h),
                        cornerRadius = CornerRadius(3f * s, 3f * s),
                        style = Stroke(width = 1.6f * s)
                    )
                    val ledAlpha = if (isOperational) 0.45f + 0.55f * ((sin(animTimeSec * 7.5f) + 1f) * 0.5f) else 0.25f
                    for (i in -1..1) {
                        val mx = cx + i * (w * 0.30f)
                        drawCircle(color = Color(0xFF475569), radius = 4.2f * s, center = Offset(mx, cy))
                        drawCircle(color = Color(0xFF0F172A), radius = 2.6f * s, center = Offset(mx, cy))
                        drawCircle(color = Color(0xFFEF4444).copy(alpha = ledAlpha), radius = 1.8f * s, center = Offset(mx, cy))
                    }
                }
            }

            DeployableBlueprint.ROAD_CHECKPOINT -> {
                // Armored roadblock bunker across the street + rotating roof MG turret
                rotate(degrees = roadBarrierDeg, pivot = Offset(cx, cy)) {
                    val w = radius * 2.25f
                    val h = radius * 1.35f
                    drawRoundRect(
                        color = Color(0xFF1E293B),
                        topLeft = Offset(cx - w * 0.5f, cy - h * 0.5f),
                        size = Size(w, h),
                        cornerRadius = CornerRadius(3.5f * s, 3.5f * s)
                    )
                    drawRoundRect(
                        color = Color(0xFF38BDF8),
                        topLeft = Offset(cx - w * 0.5f, cy - h * 0.5f),
                        size = Size(w, h),
                        cornerRadius = CornerRadius(3.5f * s, 3.5f * s),
                        style = Stroke(width = 2.2f * s)
                    )
                    // Wing caution bars
                    drawLine(
                        color = Color(0xFFFACC15),
                        start = Offset(cx - w * 0.42f, cy - h * 0.35f),
                        end = Offset(cx - w * 0.42f, cy + h * 0.35f),
                        strokeWidth = 2.4f * s
                    )
                    drawLine(
                        color = Color(0xFFFACC15),
                        start = Offset(cx + w * 0.42f, cy - h * 0.35f),
                        end = Offset(cx + w * 0.42f, cy + h * 0.35f),
                        strokeWidth = 2.4f * s
                    )
                }
                // Roof MG cupola rotating toward incoming zombies
                drawCircle(color = Color(0xFF0F172A), radius = 6.2f * s, center = Offset(cx, cy))
                rotate(degrees = radToDeg(turretAngleRad), pivot = Offset(cx, cy)) {
                    drawLine(
                        color = Color(0xFF38BDF8),
                        start = Offset(cx + 2f * s, cy - 2f * s),
                        end = Offset(cx + 15.5f * s, cy - 2f * s),
                        strokeWidth = 2.2f * s,
                        cap = StrokeCap.Round
                    )
                    drawLine(
                        color = Color(0xFF38BDF8),
                        start = Offset(cx + 2f * s, cy + 2f * s),
                        end = Offset(cx + 15.5f * s, cy + 2f * s),
                        strokeWidth = 2.2f * s,
                        cap = StrokeCap.Round
                    )
                    drawCircle(color = Color(0xFF7DD3FC), radius = 2.6f * s, center = Offset(cx, cy))
                }
            }

            DeployableBlueprint.ROTARY_TURRET -> {
                // Circular concrete bunker pad + triple-barrel Gatling rotary turret
                drawCircle(color = Color(0xFF1E293B), radius = radius, center = Offset(cx, cy))
                drawCircle(color = Color(0xFF475569), radius = radius, center = Offset(cx, cy), style = Stroke(width = 2f * s))
                drawCircle(color = Color(0xFF0F172A), radius = radius * 0.65f, center = Offset(cx, cy))
                rotate(degrees = radToDeg(turretAngleRad), pivot = Offset(cx, cy)) {
                    drawRoundRect(
                        color = Color(0xFF334155),
                        topLeft = Offset(cx - 6.5f * s, cy - 6.5f * s),
                        size = Size(13f * s, 13f * s),
                        cornerRadius = CornerRadius(3f * s, 3f * s)
                    )
                    // Triple Gatling barrels
                    for (off in arrayOf(-3.2f, 0f, 3.2f)) {
                        drawLine(
                            color = Color(0xFF38BDF8),
                            start = Offset(cx + 4f * s, cy + off * s),
                            end = Offset(cx + 17.5f * s, cy + off * s),
                            strokeWidth = 2f * s,
                            cap = StrokeCap.Round
                        )
                    }
                    drawCircle(color = Color(0xFF38BDF8), radius = 3f * s, center = Offset(cx - 1.5f * s, cy))
                }
            }

            DeployableBlueprint.RAIL_SNIPER_TOWER -> {
                // Diamond stealth housing + twin glowing magnetic rail barrels
                val diamond = buildRegularPolygon(cx, cy, radius * 1.05f, 4, 0f)
                drawPath(diamond, color = Color(0xFF1E293B))
                drawPath(diamond, color = Color(0xFFF59E0B), style = Stroke(width = 2f * s))
                rotate(degrees = radToDeg(turretAngleRad), pivot = Offset(cx, cy)) {
                    drawRoundRect(
                        color = Color(0xFF0F172A),
                        topLeft = Offset(cx - 7f * s, cy - 5f * s),
                        size = Size(14f * s, 10f * s),
                        cornerRadius = CornerRadius(2.5f * s, 2.5f * s)
                    )
                    drawLine(
                        color = Color(0xFFFBBF24),
                        start = Offset(cx + 2f * s, cy - 2.4f * s),
                        end = Offset(cx + 21f * s, cy - 1.6f * s),
                        strokeWidth = 2.2f * s,
                        cap = StrokeCap.Round
                    )
                    drawLine(
                        color = Color(0xFFFBBF24),
                        start = Offset(cx + 2f * s, cy + 2.4f * s),
                        end = Offset(cx + 21f * s, cy + 1.6f * s),
                        strokeWidth = 2.2f * s,
                        cap = StrokeCap.Round
                    )
                    // Energy core rail glow
                    drawLine(
                        color = Color(0xFFFEF08A),
                        start = Offset(cx + 3f * s, cy),
                        end = Offset(cx + 16f * s, cy),
                        strokeWidth = 1.4f * s
                    )
                }
            }

            DeployableBlueprint.CRYO_EMP_PYLON -> {
                // Triple-fin Tesla spire with pulsing cryo energy rings
                val hex = buildRegularPolygon(cx, cy, radius, 6, 0f)
                drawPath(hex, color = Color(0xFF1E1B4B))
                drawPath(hex, color = Color(0xFFA855F7), style = Stroke(width = 2f * s))
                val pulse = if (isOperational) 0.65f + 0.35f * sin(animTimeSec * 4.5f) else 0.4f
                drawCircle(color = Color(0xFF38BDF8).copy(alpha = 0.25f * pulse), radius = radius * 0.8f, center = Offset(cx, cy))
                // 3 Tesla emitter fins
                for (i in 0 until 3) {
                    val ang = (i * 120.0 + animTimeSec * 30.0) * PI / 180.0
                    drawLine(
                        color = Color(0xFFC084FC),
                        start = Offset(cx, cy),
                        end = Offset(cx + cos(ang).toFloat() * radius * 0.85f, cy + sin(ang).toFloat() * radius * 0.85f),
                        strokeWidth = 2.6f * s,
                        cap = StrokeCap.Round
                    )
                }
                drawCircle(color = Color(0xFF38BDF8), radius = 4.6f * s * pulse, center = Offset(cx, cy))
            }

            DeployableBlueprint.MORTAR_BATTERY -> {
                // Reinforced sandbag pit + heavy thick-bore artillery tube
                drawCircle(color = Color(0xFF44403C), radius = radius * 1.05f, center = Offset(cx, cy))
                drawCircle(color = Color(0xFF78716C), radius = radius * 1.05f, center = Offset(cx, cy), style = Stroke(width = 3.2f * s))
                drawCircle(color = Color(0xFF1C1917), radius = radius * 0.72f, center = Offset(cx, cy))
                rotate(degrees = radToDeg(turretAngleRad), pivot = Offset(cx, cy)) {
                    drawRoundRect(
                        color = Color(0xFF334155),
                        topLeft = Offset(cx - 5f * s, cy - 6f * s),
                        size = Size(12f * s, 12f * s),
                        cornerRadius = CornerRadius(3f * s, 3f * s)
                    )
                    drawLine(
                        color = Color(0xFFFB7185),
                        start = Offset(cx - 1f * s, cy),
                        end = Offset(cx + 15f * s, cy),
                        strokeWidth = 6.5f * s,
                        cap = StrokeCap.Round
                    )
                    drawCircle(color = Color(0xFF090D16), radius = 2.5f * s, center = Offset(cx + 15f * s, cy))
                }
            }

            DeployableBlueprint.HEAVY_FORTRESS -> {
                // Armored square citadel with 4 corner bastions + dual heavy cannons
                drawRoundRect(
                    color = Color(0xFF1E293B),
                    topLeft = Offset(cx - radius, cy - radius),
                    size = Size(radius * 2f, radius * 2f),
                    cornerRadius = CornerRadius(3.5f * s, 3.5f * s)
                )
                drawRoundRect(
                    color = Color(0xFFFB923C),
                    topLeft = Offset(cx - radius, cy - radius),
                    size = Size(radius * 2f, radius * 2f),
                    cornerRadius = CornerRadius(3.5f * s, 3.5f * s),
                    style = Stroke(width = 2.6f * s)
                )
                for ((dx, dy) in arrayOf(-1f to -1f, 1f to -1f, 1f to 1f, -1f to 1f)) {
                    drawRect(
                        color = Color(0xFF475569),
                        topLeft = Offset(cx + dx * radius * 0.75f - 3.5f * s, cy + dy * radius * 0.75f - 3.5f * s),
                        size = Size(7f * s, 7f * s)
                    )
                }
                rotate(degrees = radToDeg(turretAngleRad), pivot = Offset(cx, cy)) {
                    drawCircle(color = Color(0xFF0F172A), radius = 7.5f * s, center = Offset(cx, cy))
                    drawLine(color = Color(0xFFFB923C), start = Offset(cx + 3f * s, cy - 3f * s), end = Offset(cx + 18f * s, cy - 3f * s), strokeWidth = 3f * s, cap = StrokeCap.Round)
                    drawLine(color = Color(0xFFFB923C), start = Offset(cx + 3f * s, cy + 3f * s), end = Offset(cx + 18f * s, cy + 3f * s), strokeWidth = 3f * s, cap = StrokeCap.Round)
                }
            }

            DeployableBlueprint.POWER_PLANT -> {
                // Turbine generator hall with glowing yellow power coils
                drawRoundRect(
                    color = Color(0xFF1E293B),
                    topLeft = Offset(cx - radius, cy - radius * 0.82f),
                    size = Size(radius * 2f, radius * 1.64f),
                    cornerRadius = CornerRadius(3f * s, 3f * s)
                )
                drawRoundRect(
                    color = Color(0xFFFDE047),
                    topLeft = Offset(cx - radius, cy - radius * 0.82f),
                    size = Size(radius * 2f, radius * 1.64f),
                    cornerRadius = CornerRadius(3f * s, 3f * s),
                    style = Stroke(width = 2.2f * s)
                )
                val glow = if (isOperational) 0.7f + 0.3f * sin(animTimeSec * 5f) else 0.35f
                drawCircle(color = Color(0xFFFDE047).copy(alpha = glow), radius = 4.2f * s, center = Offset(cx - 5.5f * s, cy))
                drawCircle(color = Color(0xFFFDE047).copy(alpha = glow), radius = 4.2f * s, center = Offset(cx + 5.5f * s, cy))
                // Lightning bolt emblem
                drawLine(color = Color(0xFF090D16), start = Offset(cx + 1f * s, cy - 4f * s), end = Offset(cx - 2f * s, cy), strokeWidth = 2f * s)
                drawLine(color = Color(0xFF090D16), start = Offset(cx - 2f * s, cy), end = Offset(cx + 2f * s, cy), strokeWidth = 2f * s)
                drawLine(color = Color(0xFF090D16), start = Offset(cx + 2f * s, cy), end = Offset(cx - 1f * s, cy + 4f * s), strokeWidth = 2f * s)
            }

            DeployableBlueprint.SCRAP_REFINERY -> {
                // Industrial smelter + animated rotating salvage extractor rotor
                drawRoundRect(
                    color = Color(0xFF292524),
                    topLeft = Offset(cx - radius, cy - radius),
                    size = Size(radius * 2f, radius * 2f),
                    cornerRadius = CornerRadius(3f * s, 3f * s)
                )
                drawRoundRect(
                    color = Color(0xFFEAB308),
                    topLeft = Offset(cx - radius, cy - radius),
                    size = Size(radius * 2f, radius * 2f),
                    cornerRadius = CornerRadius(3f * s, 3f * s),
                    style = Stroke(width = 2.2f * s)
                )
                val rotDeg = if (isOperational) (animTimeSec * 70f) % 360f else 0f
                rotate(degrees = rotDeg, pivot = Offset(cx, cy)) {
                    drawLine(color = Color(0xFFF59E0B), start = Offset(cx - 8f * s, cy), end = Offset(cx + 8f * s, cy), strokeWidth = 3f * s, cap = StrokeCap.Round)
                    drawLine(color = Color(0xFFF59E0B), start = Offset(cx, cy - 8f * s), end = Offset(cx, cy + 8f * s), strokeWidth = 3f * s, cap = StrokeCap.Round)
                }
                drawCircle(color = Color(0xFF0F172A), radius = 3.6f * s, center = Offset(cx, cy))
                drawCircle(color = Color(0xFFFDE047), radius = 1.8f * s, center = Offset(cx, cy))
            }

            DeployableBlueprint.FORWARD_HQ_BASE -> {
                // Forward Command Post with rotating emerald radar sweep + autocannon
                val oct = buildRegularPolygon(cx, cy, radius, 8, PI.toFloat() / 8f)
                drawPath(oct, color = Color(0xFF0F172A))
                drawPath(oct, color = Color(0xFF22C55E), style = Stroke(width = 2.4f * s))
                // Rotating radar sweep
                if (isOperational) {
                    rotate(degrees = (animTimeSec * 90f) % 360f, pivot = Offset(cx, cy)) {
                        drawLine(
                            color = Color(0xAA34D399),
                            start = Offset(cx, cy),
                            end = Offset(cx + radius * 0.85f, cy),
                            strokeWidth = 2f * s,
                            cap = StrokeCap.Round
                        )
                    }
                }
                rotate(degrees = radToDeg(turretAngleRad), pivot = Offset(cx, cy)) {
                    drawLine(
                        color = Color(0xFF4ADE80),
                        start = Offset(cx, cy),
                        end = Offset(cx + 15f * s, cy),
                        strokeWidth = 3.2f * s,
                        cap = StrokeCap.Round
                    )
                }
                drawCircle(color = Color(0xFF22C55E), radius = 4f * s, center = Offset(cx, cy))
            }

            DeployableBlueprint.INFANTRY_BARRACKS -> {
                // Military bunker roof with olive-green tactical stripes & entrance bay
                drawRoundRect(
                    color = Color(0xFF14532D),
                    topLeft = Offset(cx - radius, cy - radius * 0.85f),
                    size = Size(radius * 2f, radius * 1.7f),
                    cornerRadius = CornerRadius(4f * s, 4f * s)
                )
                drawRoundRect(
                    color = Color(0xFF10B981),
                    topLeft = Offset(cx - radius, cy - radius * 0.85f),
                    size = Size(radius * 2f, radius * 1.7f),
                    cornerRadius = CornerRadius(4f * s, 4f * s),
                    style = Stroke(width = 2.2f * s)
                )
                // Roof ribs
                for (dx in arrayOf(-6f, 0f, 6f)) {
                    drawLine(color = Color(0xFF064E3B), start = Offset(cx + dx * s, cy - radius * 0.72f), end = Offset(cx + dx * s, cy + radius * 0.72f), strokeWidth = 2f * s)
                }
                // White infantry chevron
                drawLine(color = Color(0xFFD1FAE5), start = Offset(cx - 5f * s, cy + 2f * s), end = Offset(cx, cy - 3.5f * s), strokeWidth = 2.2f * s, cap = StrokeCap.Round)
                drawLine(color = Color(0xFFD1FAE5), start = Offset(cx, cy - 3.5f * s), end = Offset(cx + 5f * s, cy + 2f * s), strokeWidth = 2.2f * s, cap = StrokeCap.Round)
            }

            DeployableBlueprint.VEHICLE_FACTORY -> {
                // Armored tank hangar with steel bay doors & caution stripes
                drawRoundRect(
                    color = Color(0xFF164E63),
                    topLeft = Offset(cx - radius * 1.05f, cy - radius * 0.9f),
                    size = Size(radius * 2.1f, radius * 1.8f),
                    cornerRadius = CornerRadius(3f * s, 3f * s)
                )
                drawRoundRect(
                    color = Color(0xFF06B6D4),
                    topLeft = Offset(cx - radius * 1.05f, cy - radius * 0.9f),
                    size = Size(radius * 2.1f, radius * 1.8f),
                    cornerRadius = CornerRadius(3f * s, 3f * s),
                    style = Stroke(width = 2.2f * s)
                )
                // Garage exit ramp
                drawRect(
                    color = Color(0xFF0F172A),
                    topLeft = Offset(cx - 6f * s, cy + 2f * s),
                    size = Size(12f * s, 9f * s)
                )
                drawLine(color = Color(0xFFFACC15), start = Offset(cx - 7f * s, cy + 1f * s), end = Offset(cx + 7f * s, cy + 1f * s), strokeWidth = 2f * s)
                drawCircle(color = Color(0xFF22D3EE), radius = 3.2f * s, center = Offset(cx, cy - 5f * s))
            }

            DeployableBlueprint.TECH_LAB -> {
                // Sci-fi geodesic dome + rotating indigo-cyan radar dish
                drawCircle(color = Color(0xFF1E1B4B), radius = radius, center = Offset(cx, cy))
                drawCircle(color = Color(0xFF818CF8), radius = radius, center = Offset(cx, cy), style = Stroke(width = 2.4f * s))
                drawCircle(color = Color(0xFF312E81), radius = radius * 0.6f, center = Offset(cx, cy))
                val rot = if (isOperational) (animTimeSec * 55f) % 360f else 0f
                rotate(degrees = rot, pivot = Offset(cx, cy)) {
                    drawArc(
                        color = Color(0xFF38BDF8),
                        startAngle = -55f,
                        sweepAngle = 110f,
                        useCenter = false,
                        topLeft = Offset(cx - 8f * s, cy - 8f * s),
                        size = Size(16f * s, 16f * s),
                        style = Stroke(width = 2.6f * s, cap = StrokeCap.Round)
                    )
                    drawLine(color = Color(0xFFC7D2FE), start = Offset(cx, cy), end = Offset(cx + 9f * s, cy), strokeWidth = 2f * s)
                }
                drawCircle(color = Color(0xFF38BDF8), radius = 3f * s, center = Offset(cx, cy))
            }

            DeployableBlueprint.ORBITAL_AIRSTRIKE -> {
                // Target reticle crosshair
                drawCircle(color = Color(0x44EF4444), radius = radius, center = Offset(cx, cy))
                drawCircle(color = Color(0xFFEF4444), radius = radius, center = Offset(cx, cy), style = Stroke(width = 2.2f * s))
                drawCircle(color = Color(0xFFF97316), radius = radius * 0.45f, center = Offset(cx, cy), style = Stroke(width = 1.8f * s))
                drawLine(color = Color(0xFFEF4444), start = Offset(cx - radius * 1.15f, cy), end = Offset(cx + radius * 1.15f, cy), strokeWidth = 2f * s)
                drawLine(color = Color(0xFFEF4444), start = Offset(cx, cy - radius * 1.15f), end = Offset(cx, cy + radius * 1.15f), strokeWidth = 2f * s)
            }
        }
    }

    // ==================== FRIENDLY MILITARY UNITS ====================

    fun DrawScope.drawMilitaryUnit(
        u: MilitaryUnit,
        ux: Float,
        uy: Float,
        scale: Float,
        animTimeSec: Float
    ) {
        val unitScale = scale * 1.05f
        // Selection aura ring (color-coded by active RTS order: Emerald=A-Move/Move, Cyan=Patrol, Amber=Hold, Orange=Focus)
        if (u.selected) {
            val selR = when (u.unitType) {
                TrainableUnitType.HEAVY_SIEGE_TANK -> 17f
                TrainableUnitType.RECON_HUMVEE -> 14.5f
                else -> 13.5f
            }
            val ringColor = when (u.orderType) {
                UnitOrderType.HOLD -> Color(0xFFF59E0B)
                UnitOrderType.PATROL -> Color(0xFF22D3EE)
                UnitOrderType.FOCUS_TARGET -> Color(0xFFF97316)
                UnitOrderType.MOVE, UnitOrderType.ATTACK_MOVE -> Color(0xFF34D399)
            }
            drawCircle(
                color = ringColor.copy(alpha = 0.22f),
                radius = selR * unitScale,
                center = Offset(ux, uy)
            )
            drawCircle(
                color = ringColor.copy(alpha = 0.88f),
                radius = selR * unitScale,
                center = Offset(ux, uy),
                style = Stroke(width = 1.8f * unitScale)
            )
        }

        drawUnitArt(
            unitType = u.unitType,
            cx = ux,
            cy = uy,
            scale = unitScale,
            headingRad = u.headingRad,
            animTimeSec = animTimeSec + (u.id % 7) * 0.5f
        )

        // Persistent RTS Control Group badge [1]/[2]/[3] at top-left of unit
        if (u.controlGroup in 1..3) {
            val bx = ux - 11.5f * unitScale
            val by = uy - 10.5f * unitScale
            val bs = 8.5f * unitScale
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
            // Crisp vector pips (1, 2, or 3 golden bars inside badge)
            val pipCount = u.controlGroup
            val pipSpan = 2.1f * unitScale
            val startPipX = bx - ((pipCount - 1) * pipSpan) * 0.5f
            for (p in 0 until pipCount) {
                drawLine(
                    color = Color(0xFFFDE047),
                    start = Offset(startPipX + p * pipSpan, by - 2.3f * unitScale),
                    end = Offset(startPipX + p * pipSpan, by + 2.3f * unitScale),
                    strokeWidth = 1.3f * unitScale,
                    cap = StrokeCap.Round
                )
            }
        }

        // Golden veterancy rank chevrons/stars above veteran units (★ to ★★★)
        val vetRank = u.veteranRank
        if (vetRank > 0) {
            val starSpacing = 6.2f * unitScale
            val startX = ux - ((vetRank - 1) * starSpacing) * 0.5f
            val starY = uy + (if (u.unitType == TrainableUnitType.HEAVY_SIEGE_TANK) 14.5f else 12.5f) * unitScale
            for (i in 0 until vetRank) {
                val sx = startX + i * starSpacing
                val starPoly = buildRegularPolygon(sx, starY, 3.1f * unitScale, 4, 0f)
                drawPath(starPoly, color = Color(0xFFFACC15))
                drawPath(starPoly, color = Color(0xFF78350F), style = Stroke(width = 0.8f * unitScale))
            }
        }

        if (u.hp < u.maxHp) {
            val ratio = (u.hp / u.maxHp.coerceAtLeast(1f)).coerceIn(0f, 1f)
            val barW = when (u.unitType) {
                TrainableUnitType.HEAVY_SIEGE_TANK -> 26f
                TrainableUnitType.RECON_HUMVEE -> 22f
                else -> 20f
            } * unitScale
            val topOff = when (u.unitType) {
                TrainableUnitType.HEAVY_SIEGE_TANK -> 17f
                TrainableUnitType.RECON_HUMVEE -> 15f
                else -> 14f
            } * unitScale
            drawTacticalHealthBar(
                cx = ux,
                topY = uy - topOff,
                width = barW,
                height = 3.8f * unitScale,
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
                    // 3-man tactical fireteam in wedge formation
                    val bob = sin(animTimeSec * 9f) * 1.1f * scale
                    val offsets = arrayOf(
                        Offset(4.5f * scale, bob),
                        Offset(-4.5f * scale, -4.8f * scale - bob),
                        Offset(-4.5f * scale, 4.8f * scale - bob)
                    )
                    for (off in offsets) {
                        val sx = cx + off.x
                        val sy = cy + off.y
                        // Shadow
                        drawCircle(color = Color(0x66020617), radius = 4.2f * scale, center = Offset(sx + 1f, sy + 1.5f))
                        // Tactical shoulder armor
                        drawRoundRect(
                            color = Color(0xFF065F46),
                            topLeft = Offset(sx - 3.2f * scale, sy - 4.4f * scale),
                            size = Size(6.4f * scale, 8.8f * scale),
                            cornerRadius = CornerRadius(2.5f * scale, 2.5f * scale)
                        )
                        // Rifle barrel
                        drawLine(
                            color = Color(0xFFCBD5E1),
                            start = Offset(sx + 1f * scale, sy + 1.4f * scale),
                            end = Offset(sx + 8.5f * scale, sy + 1.4f * scale),
                            strokeWidth = 1.8f * scale,
                            cap = StrokeCap.Round
                        )
                        // Helmet
                        drawCircle(color = Color(0xFF34D399), radius = 2.9f * scale, center = Offset(sx, sy))
                    }
                }

                TrainableUnitType.RECON_HUMVEE -> {
                    // Fast 4x4 Armored Recon Humvee with tires, headlights & roof machine gun
                    drawRoundRect(
                        color = Color(0x70020617),
                        topLeft = Offset(cx - 10f * scale + 1.5f, cy - 7f * scale + 2.5f),
                        size = Size(20f * scale, 14f * scale),
                        cornerRadius = CornerRadius(3f * scale, 3f * scale)
                    )
                    // 4 heavy tires
                    val wheelPos = arrayOf(
                        Offset(-6.5f * scale, -7.8f * scale),
                        Offset(5.5f * scale, -7.8f * scale),
                        Offset(-6.5f * scale, 5.2f * scale),
                        Offset(5.5f * scale, 5.2f * scale)
                    )
                    for (wp in wheelPos) {
                        drawRoundRect(
                            color = Color(0xFF0F172A),
                            topLeft = Offset(cx + wp.x - 2.4f * scale, cy + wp.y),
                            size = Size(4.8f * scale, 2.6f * scale),
                            cornerRadius = CornerRadius(1f * scale, 1f * scale)
                        )
                    }
                    // Armored tactical olive-lime chassis
                    drawRoundRect(
                        color = Color(0xFF3F6212),
                        topLeft = Offset(cx - 9.5f * scale, cy - 5.8f * scale),
                        size = Size(19f * scale, 11.6f * scale),
                        cornerRadius = CornerRadius(2.5f * scale, 2.5f * scale)
                    )
                    drawRoundRect(
                        color = Color(0xFF84CC16),
                        topLeft = Offset(cx - 9.5f * scale, cy - 5.8f * scale),
                        size = Size(19f * scale, 11.6f * scale),
                        cornerRadius = CornerRadius(2.5f * scale, 2.5f * scale),
                        style = Stroke(width = 1.4f * scale)
                    )
                    // Tinted windshield
                    drawRoundRect(
                        color = Color(0xFF0EA5E9),
                        topLeft = Offset(cx + 2.2f * scale, cy - 4.2f * scale),
                        size = Size(3.2f * scale, 8.4f * scale),
                        cornerRadius = CornerRadius(1f * scale, 1f * scale)
                    )
                    // Bright headlights
                    drawCircle(color = Color(0xFFFEF08A), radius = 1.4f * scale, center = Offset(cx + 9.2f * scale, cy - 3.6f * scale))
                    drawCircle(color = Color(0xFFFEF08A), radius = 1.4f * scale, center = Offset(cx + 9.2f * scale, cy + 3.6f * scale))
                    // Roof turret & MG barrel
                    drawCircle(color = Color(0xFF1E293B), radius = 3.2f * scale, center = Offset(cx - 2f * scale, cy))
                    drawLine(
                        color = Color(0xFFD9F99D),
                        start = Offset(cx - 1f * scale, cy),
                        end = Offset(cx + 12.5f * scale, cy),
                        strokeWidth = 2.2f * scale,
                        cap = StrokeCap.Round
                    )
                }

                TrainableUnitType.FLAME_SQUAD -> {
                    // 2-man heavy Pyro team with pressurized orange tanks & flamethrowers
                    val bob = sin(animTimeSec * 8f) * 1.0f * scale
                    val offsets = arrayOf(
                        Offset(2f * scale, -4.4f * scale + bob),
                        Offset(-2f * scale, 4.4f * scale - bob)
                    )
                    for (off in offsets) {
                        val sx = cx + off.x
                        val sy = cy + off.y
                        drawCircle(color = Color(0x66020617), radius = 4.8f * scale, center = Offset(sx + 1f, sy + 1.5f))
                        // Pressurized fuel tank on back
                        drawRoundRect(
                            color = Color(0xFFEA580C),
                            topLeft = Offset(sx - 5.2f * scale, sy - 3.2f * scale),
                            size = Size(4.2f * scale, 6.4f * scale),
                            cornerRadius = CornerRadius(1.8f * scale, 1.8f * scale)
                        )
                        // Heavy hazmat shoulders
                        drawRoundRect(
                            color = Color(0xFF7C2D12),
                            topLeft = Offset(sx - 2.5f * scale, sy - 4.5f * scale),
                            size = Size(6.5f * scale, 9f * scale),
                            cornerRadius = CornerRadius(2.5f * scale, 2.5f * scale)
                        )
                        // Flamethrower nozzle + pilot spark
                        drawLine(
                            color = Color(0xFFFDBA74),
                            start = Offset(sx + 2f * scale, sy + 1.5f * scale),
                            end = Offset(sx + 10.5f * scale, sy + 1.5f * scale),
                            strokeWidth = 2.4f * scale,
                            cap = StrokeCap.Round
                        )
                        drawCircle(color = Color(0xFFFDE047), radius = 1.8f * scale, center = Offset(sx + 11f * scale, sy + 1.5f * scale))
                        // Visor helmet
                        drawCircle(color = Color(0xFFF97316), radius = 3.2f * scale, center = Offset(sx + 0.5f * scale, sy))
                    }
                }

                TrainableUnitType.HEAVY_SIEGE_TANK -> {
                    // Top-down Main Battle Tank: dual caterpillar treads + armored hull + turret + cannon
                    drawRoundRect(
                        color = Color(0x77020617),
                        topLeft = Offset(cx - 12f * scale + 2f, cy - 10f * scale + 3f),
                        size = Size(24f * scale, 20f * scale),
                        cornerRadius = CornerRadius(4f * scale, 4f * scale)
                    )
                    // Left & right steel tracks
                    drawRoundRect(
                        color = Color(0xFF0F172A),
                        topLeft = Offset(cx - 12.5f * scale, cy - 10.2f * scale),
                        size = Size(25f * scale, 4.4f * scale),
                        cornerRadius = CornerRadius(1.5f * scale, 1.5f * scale)
                    )
                    drawRoundRect(
                        color = Color(0xFF0F172A),
                        topLeft = Offset(cx - 12.5f * scale, cy + 5.8f * scale),
                        size = Size(25f * scale, 4.4f * scale),
                        cornerRadius = CornerRadius(1.5f * scale, 1.5f * scale)
                    )
                    // Sloped armored hull
                    drawRoundRect(
                        color = Color(0xFF0E7490),
                        topLeft = Offset(cx - 10.5f * scale, cy - 6.8f * scale),
                        size = Size(21f * scale, 13.6f * scale),
                        cornerRadius = CornerRadius(3f * scale, 3f * scale)
                    )
                    drawRoundRect(
                        color = Color(0xFF22D3EE),
                        topLeft = Offset(cx - 10.5f * scale, cy - 6.8f * scale),
                        size = Size(21f * scale, 13.6f * scale),
                        cornerRadius = CornerRadius(3f * scale, 3f * scale),
                        style = Stroke(width = 1.6f * scale)
                    )
                    // Heavy turret cupola + main gun barrel
                    drawRoundRect(
                        color = Color(0xFF164E63),
                        topLeft = Offset(cx - 5.5f * scale, cy - 5f * scale),
                        size = Size(11f * scale, 10f * scale),
                        cornerRadius = CornerRadius(3f * scale, 3f * scale)
                    )
                    drawLine(
                        color = Color(0xFF67E8F9),
                        start = Offset(cx + 3f * scale, cy),
                        end = Offset(cx + 18.5f * scale, cy),
                        strokeWidth = 3.5f * scale,
                        cap = StrokeCap.Round
                    )
                    drawCircle(color = Color(0xFF06B6D4), radius = 2.6f * scale, center = Offset(cx - 1f * scale, cy))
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
        val phase = animTimeSec * (if (z.archetype == ZombieArchetype.RUNNER) 13f else 7.5f) + (z.id % 11)
        val sway = sin(phase) * 2.2f * scale
        val sizeMult = when (z.archetype) {
            ZombieArchetype.WALKER -> 1.0f
            ZombieArchetype.RUNNER -> 0.88f
            ZombieArchetype.SPITTER -> 1.05f
            ZombieArchetype.JUGGERNAUT -> 1.65f
            ZombieArchetype.SIEGE_TITAN -> 2.30f
        } * scale

        // Boss Siege Titan pulsing magma shock-aura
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
            drawCircle(
                color = Color(0xCCF97316),
                radius = 11.5f * sizeMult,
                center = Offset(zx, zy),
                style = Stroke(width = 2.2f * scale)
            )
        }

        // Shadow
        drawCircle(
            color = Color(0x66020617),
            radius = 7f * sizeMult,
            center = Offset(zx + 1.5f * scale, zy + 2.2f * scale)
        )

        // Cryo frost ring if slowed
        if (z.slowTimer > 0f) {
            drawCircle(
                color = Color(0x5538BDF8),
                radius = 9.5f * sizeMult,
                center = Offset(zx, zy)
            )
            drawCircle(
                color = Color(0xFF38BDF8),
                radius = 9.5f * sizeMult,
                center = Offset(zx, zy),
                style = Stroke(width = 1.6f * scale)
            )
        }

        val (bodyColor, headColor, eyeColor) = when (z.archetype) {
            ZombieArchetype.WALKER -> Triple(Color(0xFF7F1D1D), Color(0xFF84A98C), Color(0xFFEF4444))
            ZombieArchetype.RUNNER -> Triple(Color(0xFF9A3412), Color(0xFFF97316), Color(0xFFFEF08A))
            ZombieArchetype.SPITTER -> Triple(Color(0xFF365314), Color(0xFF84CC16), Color(0xFFD9F99D))
            ZombieArchetype.JUGGERNAUT -> Triple(Color(0xFF450A0A), Color(0xFFDC2626), Color(0xFFFBBF24))
            ZombieArchetype.SIEGE_TITAN -> Triple(Color(0xFF1F070A), Color(0xFFEF4444), Color(0xFFFEF08A))
        }

        rotate(degrees = radToDeg(facingRad), pivot = Offset(zx, zy)) {
            // Outstretched shambling/clawing arms
            drawLine(
                color = headColor,
                start = Offset(zx + 1f * sizeMult, cyOffset(zy, -4.5f * sizeMult)),
                end = Offset(zx + 8.5f * sizeMult, cyOffset(zy, -3.5f * sizeMult) + sway * 0.6f),
                strokeWidth = 2.4f * sizeMult,
                cap = StrokeCap.Round
            )
            drawLine(
                color = headColor,
                start = Offset(zx + 1f * sizeMult, cyOffset(zy, 4.5f * sizeMult)),
                end = Offset(zx + 8.5f * sizeMult, cyOffset(zy, 3.5f * sizeMult) - sway * 0.6f),
                strokeWidth = 2.4f * sizeMult,
                cap = StrokeCap.Round
            )

            // Hunched shoulders / torso
            drawRoundRect(
                color = bodyColor,
                topLeft = Offset(zx - 4.2f * sizeMult, zy - 6.2f * sizeMult),
                size = Size(8.4f * sizeMult, 12.4f * sizeMult),
                cornerRadius = CornerRadius(3.5f * sizeMult, 3.5f * sizeMult)
            )

            // Spitter glowing acid pods or Juggernaut spiked armor
            if (z.archetype == ZombieArchetype.SPITTER) {
                drawCircle(color = Color(0xFFA3E635), radius = 3.2f * sizeMult, center = Offset(zx - 3.5f * sizeMult, zy - 3f * sizeMult))
                drawCircle(color = Color(0xFFA3E635), radius = 3.2f * sizeMult, center = Offset(zx - 3.5f * sizeMult, zy + 3f * sizeMult))
            } else if (z.archetype == ZombieArchetype.JUGGERNAUT) {
                drawRoundRect(
                    color = Color(0xFF991B1B),
                    topLeft = Offset(zx - 5.5f * sizeMult, zy - 7.5f * sizeMult),
                    size = Size(11f * sizeMult, 15f * sizeMult),
                    cornerRadius = CornerRadius(3f * sizeMult, 3f * sizeMult),
                    style = Stroke(width = 2f * scale)
                )
            } else if (z.archetype == ZombieArchetype.SIEGE_TITAN) {
                // Massive obsidian-magma boss armor & glowing reactor spine
                drawRoundRect(
                    color = Color(0xFFF97316),
                    topLeft = Offset(zx - 6.2f * sizeMult, zy - 8.4f * sizeMult),
                    size = Size(12.4f * sizeMult, 16.8f * sizeMult),
                    cornerRadius = CornerRadius(3.5f * sizeMult, 3.5f * sizeMult),
                    style = Stroke(width = 2.6f * scale)
                )
                drawCircle(
                    color = Color(0xFFFACC15),
                    radius = 3.6f * sizeMult,
                    center = Offset(zx - 2.2f * sizeMult, zy)
                )
                drawCircle(
                    color = Color(0xFFEF4444),
                    radius = 1.9f * sizeMult,
                    center = Offset(zx - 2.2f * sizeMult, zy)
                )
            }

            // Undead head + glowing feral eyes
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

    private fun cyOffset(y: Float, delta: Float): Float = y + delta

    // ==================== PULSING ORGANIC ZOMBIE HIVES ====================

    fun DrawScope.drawZombieHive(
        hive: ZombieHive,
        hx: Float,
        hy: Float,
        scale: Float,
        animTimeSec: Float
    ) {
        val pulse = 0.88f + 0.12f * sin(animTimeSec * 3.8f)
        val r = (15f + hive.tier * 3f) * scale

        // Corrupted radial glow aura
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(Color(0x88DC2626), Color(0x337F1D1D), Color.Transparent),
                center = Offset(hx, hy),
                radius = r * 2.1f * pulse
            ),
            radius = r * 2.1f * pulse,
            center = Offset(hx, hy)
        )

        // Radiating fleshy bio-tendrils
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

        // Armored organic carapace crater
        val poly = buildRegularPolygon(hx, hy, r * pulse, 7, animTimeSec * 0.15f)
        drawPath(poly, color = Color(0xFF450A0A))
        drawPath(poly, color = Color(0xFFFF3B30), style = Stroke(width = 2.6f * scale))

        // Pulsing glowing spore sacs
        drawCircle(color = Color(0xFFEF4444), radius = r * 0.48f * pulse, center = Offset(hx, hy))
        drawCircle(color = Color(0xFFFCA5A5), radius = r * 0.22f * pulse, center = Offset(hx - 2f * scale, hy - 2f * scale))

        // Boss Hive Health Bar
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
        val r = 13f * scale
        val ringColor = if (node.captured) Color(0xFF22C55E) else Color(0xFF94A3B8)
        val pulse = if (node.captured) 0.85f + 0.15f * sin(animTimeSec * 3.5f) else 1f

        drawCircle(
            color = ringColor.copy(alpha = if (node.captured) 0.22f else 0.12f),
            radius = (r + 6f * scale) * pulse,
            center = Offset(nx, ny)
        )
        drawCircle(
            color = ringColor,
            radius = r + 5.5f * scale,
            center = Offset(nx, ny),
            style = Stroke(width = if (node.boostedByRefinery) 3f * scale else 1.8f * scale)
        )

        drawCircle(color = Color(0xEE0B1220), radius = r, center = Offset(nx, ny))

        when (node.type) {
            ResourceNodeType.SCRAPYARD -> {
                // Amber scrap ingots / gear silhouette
                drawCircle(color = Color(0xFFF59E0B), radius = r * 0.72f, center = Offset(nx, ny), style = Stroke(width = 2.4f * scale))
                drawRect(color = Color(0xFFF59E0B), topLeft = Offset(nx - 4.5f * scale, ny - 4.5f * scale), size = Size(9f * scale, 9f * scale))
                drawCircle(color = Color(0xFF0B1220), radius = 2.4f * scale, center = Offset(nx, ny))
            }
            ResourceNodeType.FUEL_DEPOT -> {
                // Twin cyan cylindrical fuel tanks
                drawRoundRect(
                    color = Color(0xFF06B6D4),
                    topLeft = Offset(nx - 6.5f * scale, ny - 5.5f * scale),
                    size = Size(5.5f * scale, 11f * scale),
                    cornerRadius = CornerRadius(2.5f * scale, 2.5f * scale)
                )
                drawRoundRect(
                    color = Color(0xFF22D3EE),
                    topLeft = Offset(nx + 1f * scale, ny - 5.5f * scale),
                    size = Size(5.5f * scale, 11f * scale),
                    cornerRadius = CornerRadius(2.5f * scale, 2.5f * scale)
                )
            }
            ResourceNodeType.SUBSTATION -> {
                // Electric yellow transformer lightning symbol
                drawLine(color = Color(0xFFFDE047), start = Offset(nx + 2f * scale, ny - 7f * scale), end = Offset(nx - 3.5f * scale, ny + 0.5f * scale), strokeWidth = 2.8f * scale, cap = StrokeCap.Round)
                drawLine(color = Color(0xFFFDE047), start = Offset(nx - 3.5f * scale, ny + 0.5f * scale), end = Offset(nx + 3.5f * scale, ny + 0.5f * scale), strokeWidth = 2.8f * scale, cap = StrokeCap.Round)
                drawLine(color = Color(0xFFFDE047), start = Offset(nx + 3.5f * scale, ny + 0.5f * scale), end = Offset(nx - 2f * scale, ny + 7f * scale), strokeWidth = 2.8f * scale, cap = StrokeCap.Round)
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
        val r = 16f * scale

        // Expanding radar ping ring
        drawCircle(
            color = primary.copy(alpha = (1f - pulse) * 0.65f),
            radius = r * (1.1f + pulse * 1.6f),
            center = Offset(ex, ey),
            style = Stroke(width = 2.2f * scale)
        )

        // Glowing backdrop
        drawCircle(
            color = primary.copy(alpha = 0.22f),
            radius = r * 1.25f,
            center = Offset(ex, ey)
        )
        drawCircle(
            color = Color(0xEE0B1220),
            radius = r,
            center = Offset(ex, ey)
        )

        // Remaining time countdown ring
        val timeFrac = (event.secondsRemaining / event.maxSeconds.coerceAtLeast(1f)).coerceIn(0f, 1f)
        drawArc(
            color = primary,
            startAngle = -90f,
            sweepAngle = 360f * timeFrac,
            useCenter = false,
            topLeft = Offset(ex - r * 1.18f, ey - r * 1.18f),
            size = Size(r * 2.36f, r * 2.36f),
            style = Stroke(width = 2.8f * scale, cap = StrokeCap.Round)
        )

        if (isDrop) {
            // Armored supply crate + parachute canopy lines
            drawRoundRect(
                color = Color(0xFFD97706),
                topLeft = Offset(ex - 7f * scale, ey - 5f * scale),
                size = Size(14f * scale, 11f * scale),
                cornerRadius = CornerRadius(2.2f * scale, 2.2f * scale)
            )
            drawRoundRect(
                color = Color(0xFFFEF08A),
                topLeft = Offset(ex - 7f * scale, ey - 5f * scale),
                size = Size(14f * scale, 11f * scale),
                cornerRadius = CornerRadius(2.2f * scale, 2.2f * scale),
                style = Stroke(width = 1.6f * scale)
            )
            drawLine(
                color = Color(0xFF0F172A),
                start = Offset(ex - 6.5f * scale, ey + 0.5f * scale),
                end = Offset(ex + 6.5f * scale, ey + 0.5f * scale),
                strokeWidth = 2.2f * scale
            )
            // Small parachute canopy arc above crate
            drawArc(
                color = Color(0xFFFDE047),
                startAngle = 190f,
                sweepAngle = 160f,
                useCenter = false,
                topLeft = Offset(ex - 8f * scale, ey - 13.5f * scale),
                size = Size(16f * scale, 10f * scale),
                style = Stroke(width = 2.4f * scale, cap = StrokeCap.Round)
            )
        } else {
            // Cyan SOS beacon + crisp white medical/rescue cross
            drawCircle(
                color = Color(0xFF0891B2),
                radius = 8.5f * scale,
                center = Offset(ex, ey)
            )
            drawLine(
                color = Color.White,
                start = Offset(ex - 5f * scale, ey),
                end = Offset(ex + 5f * scale, ey),
                strokeWidth = 3f * scale,
                cap = StrokeCap.Round
            )
            drawLine(
                color = Color.White,
                start = Offset(ex, ey - 5f * scale),
                end = Offset(ex, ey + 5f * scale),
                strokeWidth = 3f * scale,
                cap = StrokeCap.Round
            )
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
        val baseRadius = when (blueprint) {
            DeployableBlueprint.ROAD_MINEFIELD -> 10f
            DeployableBlueprint.ROAD_BARRICADE -> 11f
            DeployableBlueprint.ROAD_CHECKPOINT -> 12.5f
            DeployableBlueprint.FORWARD_HQ_BASE, DeployableBlueprint.HEAVY_FORTRESS -> 16f
            DeployableBlueprint.VEHICLE_FACTORY, DeployableBlueprint.INFANTRY_BARRACKS -> 14.5f
            else -> 12.5f
        } * scale
        val tint = if (valid) Color(0xFF22C55E) else Color(0xFFEF4444)
        val pulse = 0.85f + 0.15f * sin(animTimeSec * 6f)

        // Show weapon / airstrike / zone reach ring while dragging
        if (rangePx > 8f) {
            drawCircle(color = tint.copy(alpha = 0.14f), radius = rangePx, center = Offset(gx, gy))
            drawCircle(color = tint.copy(alpha = 0.72f), radius = rangePx, center = Offset(gx, gy), style = Stroke(width = 1.8f))
        }

        // Footprint validity halo
        drawCircle(color = tint.copy(alpha = 0.28f), radius = baseRadius * 1.48f * pulse, center = Offset(gx, gy))
        drawCircle(color = tint, radius = baseRadius * 1.48f, center = Offset(gx, gy), style = Stroke(width = 2.4f * scale))

        // Crisp ghost structure preview aligned to road if blockage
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
