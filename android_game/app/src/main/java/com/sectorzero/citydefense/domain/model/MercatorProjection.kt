package com.sectorzero.citydefense.domain.model

import kotlin.math.PI
import kotlin.math.floor
import kotlin.math.ln
import kotlin.math.pow
import kotlin.math.tan

data class VisibleTileSpec(
    val z: Int,
    val x: Int,
    val y: Int,
    val leftPx: Float,
    val topPx: Float,
    val sizePx: Float
)

/**
 * Pure Spherical Web Mercator (EPSG:3857) projection shared by both the native Compose tile canvas
 * and CityScreenBounds — guarantees 0.0px drift between satellite tiles, roads, buildings, and units.
 */
object MercatorProjection {

    fun latLngToWorldPx(
        lat: Double,
        lng: Double,
        zoom: Double,
        baseTileSizePx: Double
    ): Pair<Double, Double> {
        val clampedLat = lat.coerceIn(-85.05112878, 85.05112878)
        val worldSize = baseTileSizePx * 2.0.pow(zoom)
        val wx = ((lng + 180.0) / 360.0) * worldSize
        val latRad = Math.toRadians(clampedLat)
        val mercY = ln(tan(PI / 4.0 + latRad / 2.0))
        val wy = (0.5 - mercY / (2.0 * PI)) * worldSize
        return Pair(wx, wy)
    }

    fun computeCityScreenBounds(
        sector: CitySector,
        camera: WorldCamera,
        viewportWidthPx: Float,
        viewportHeightPx: Float,
        baseTileSizePx: Double
    ): CityScreenBounds {
        val (camWX, camWY) = latLngToWorldPx(camera.centerLat, camera.centerLng, camera.zoom, baseTileSizePx)
        val (secWX, secWY) = latLngToWorldPx(sector.centerLat, sector.centerLng, camera.zoom, baseTileSizePx)
        val (tlWX, tlWY) = latLngToWorldPx(sector.topLat(), sector.leftLng(), camera.zoom, baseTileSizePx)
        val (brWX, brWY) = latLngToWorldPx(sector.bottomLat(), sector.rightLng(), camera.zoom, baseTileSizePx)

        val spanW = brWX - tlWX
        val spanH = brWY - tlWY
        val halfW = viewportWidthPx * 0.5
        val halfH = viewportHeightPx * 0.5
        return CityScreenBounds(
            leftPx = (halfW + (secWX - spanW * 0.5 - camWX)).toFloat(),
            topPx = (halfH + (secWY - spanH * 0.5 - camWY)).toFloat(),
            rightPx = (halfW + (secWX + spanW * 0.5 - camWX)).toFloat(),
            bottomPx = (halfH + (secWY + spanH * 0.5 - camWY)).toFloat()
        )
    }

    fun computeVisibleTiles(
        camera: WorldCamera,
        viewportWidthPx: Float,
        viewportHeightPx: Float,
        baseTileSizePx: Double
    ): List<VisibleTileSpec> {
        if (viewportWidthPx <= 0f || viewportHeightPx <= 0f) return emptyList()

        val zInt = floor(camera.zoom).toInt().coerceIn(1, 19)
        val zoomScale = 2.0.pow(camera.zoom - zInt.toDouble())
        val drawTilePx = baseTileSizePx * zoomScale
        val maxTileIdx = (1 shl zInt) - 1

        val (camWX, camWY) = latLngToWorldPx(camera.centerLat, camera.centerLng, camera.zoom, baseTileSizePx)
        val halfW = viewportWidthPx * 0.5
        val halfH = viewportHeightPx * 0.5

        val minWorldX = camWX - halfW
        val maxWorldX = camWX + halfW
        val minWorldY = camWY - halfH
        val maxWorldY = camWY + halfH

        val minTileX = floor(minWorldX / drawTilePx).toInt().coerceIn(0, maxTileIdx)
        val maxTileX = floor(maxWorldX / drawTilePx).toInt().coerceIn(0, maxTileIdx)
        val minTileY = floor(minWorldY / drawTilePx).toInt().coerceIn(0, maxTileIdx)
        val maxTileY = floor(maxWorldY / drawTilePx).toInt().coerceIn(0, maxTileIdx)

        val result = ArrayList<VisibleTileSpec>((maxTileX - minTileX + 1) * (maxTileY - minTileY + 1))
        for (ty in minTileY..maxTileY) {
            for (tx in minTileX..maxTileX) {
                val left = (halfW + (tx * drawTilePx - camWX)).toFloat()
                val top = (halfH + (ty * drawTilePx - camWY)).toFloat()
                result.add(
                    VisibleTileSpec(
                        z = zInt,
                        x = tx,
                        y = ty,
                        leftPx = left,
                        topPx = top,
                        sizePx = drawTilePx.toFloat()
                    )
                )
            }
        }
        return result
    }
}
