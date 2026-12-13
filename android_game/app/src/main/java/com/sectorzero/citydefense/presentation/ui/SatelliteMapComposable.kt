package com.sectorzero.citydefense.presentation.ui

import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import com.sectorzero.citydefense.data.map.NativeMapTileEngine
import com.sectorzero.citydefense.domain.model.CityScreenBounds
import com.sectorzero.citydefense.domain.model.CitySector
import com.sectorzero.citydefense.domain.model.MapTileStyle
import com.sectorzero.citydefense.domain.model.MercatorProjection
import com.sectorzero.citydefense.domain.model.WorldCamera
import kotlin.math.ceil
import kotlin.math.roundToInt

/**
 * Pure Jetpack Compose Web Mercator Map Renderer (zero OsmDroid / zero AndroidView).
 * Draws real Satellite / Hybrid / Dark Street / OSM tiles directly onto Compose Canvas,
 * with exact mathematical 1:1 lock to CityScreenBounds at 60 FPS during pan & pinch-zoom.
 */
@Composable
fun SatelliteMapComposable(
    sector: CitySector?,
    camera: WorldCamera?,
    mapStyle: MapTileStyle,
    tileEngine: NativeMapTileEngine,
    onBoundsChanged: (CityScreenBounds) -> Unit,
    modifier: Modifier = Modifier
) {
    if (sector == null) return
    val activeCamera = camera ?: WorldCamera.forSector(sector)
    val density = LocalDensity.current
    val baseTileSizePx = remember(density.density) {
        (256f * density.density.coerceIn(1.5f, 2.75f)).toDouble()
    }

    var viewportSize by remember { mutableStateOf(IntSize.Zero) }
    // Re-draw Canvas whenever a newly downloaded/cached tile arrives
    val tileRevision by tileEngine.tileRevision.collectAsState()

    LaunchedEffect(sector.id, activeCamera, viewportSize, baseTileSizePx) {
        if (viewportSize.width > 0 && viewportSize.height > 0) {
            val bounds = MercatorProjection.computeCityScreenBounds(
                sector = sector,
                camera = activeCamera,
                viewportWidthPx = viewportSize.width.toFloat(),
                viewportHeightPx = viewportSize.height.toFloat(),
                baseTileSizePx = baseTileSizePx
            )
            if (bounds.isValid) {
                onBoundsChanged(bounds)
            }
        }
    }

    Canvas(
        modifier = modifier.onSizeChanged { viewportSize = it }
    ) {
        // Touch tileRevision so Compose invalidates this Canvas draw pass when tiles arrive
        val rev = tileRevision
        if (rev < 0) return@Canvas

        val w = size.width
        val h = size.height
        if (w <= 0f || h <= 0f) return@Canvas

        // Deep tactical slate base (never bright grey)
        drawRect(color = Color(0xFF0B1220), size = size)

        val visibleTiles = MercatorProjection.computeVisibleTiles(
            camera = activeCamera,
            viewportWidthPx = w,
            viewportHeightPx = h,
            baseTileSizePx = baseTileSizePx
        )

        for (tile in visibleTiles) {
            val img = tileEngine.getOrRequestTile(mapStyle, tile.z, tile.x, tile.y)
            if (img != null) {
                val dstX = tile.leftPx.roundToInt()
                val dstY = tile.topPx.roundToInt()
                val dstSize = ceil(tile.sizePx).toInt() + 1
                drawImage(
                    image = img,
                    dstOffset = IntOffset(dstX, dstY),
                    dstSize = IntSize(dstSize, dstSize)
                )
            } else {
                // Dark tactical urban blueprint placeholder while tile streams in (or in Offline Grid)
                val ts = tile.sizePx
                drawRect(
                    color = Color(0xFF0D1626),
                    topLeft = Offset(tile.leftPx, tile.topPx),
                    size = Size(ts, ts)
                )
                // Subtle city-block subdivisions
                val step = ts * 0.25f
                for (i in 1..3) {
                    drawLine(
                        color = Color(0xFF17253B),
                        start = Offset(tile.leftPx + step * i, tile.topPx),
                        end = Offset(tile.leftPx + step * i, tile.topPx + ts),
                        strokeWidth = 1.2f
                    )
                    drawLine(
                        color = Color(0xFF17253B),
                        start = Offset(tile.leftPx, tile.topPx + step * i),
                        end = Offset(tile.leftPx + ts, tile.topPx + step * i),
                        strokeWidth = 1.2f
                    )
                }
                // Arterial centerlines
                drawLine(
                    color = Color(0xFF1E324F),
                    start = Offset(tile.leftPx, tile.topPx),
                    end = Offset(tile.leftPx + ts, tile.topPx),
                    strokeWidth = 2f
                )
                drawLine(
                    color = Color(0xFF1E324F),
                    start = Offset(tile.leftPx, tile.topPx),
                    end = Offset(tile.leftPx, tile.topPx + ts),
                    strokeWidth = 2f
                )
            }
        }
    }
}
