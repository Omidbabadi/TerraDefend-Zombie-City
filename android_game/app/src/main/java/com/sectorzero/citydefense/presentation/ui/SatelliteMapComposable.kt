package com.sectorzero.citydefense.presentation.ui

import android.graphics.Color
import android.graphics.Point
import android.view.View
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import com.sectorzero.citydefense.domain.model.CityScreenBounds
import com.sectorzero.citydefense.domain.model.CitySector
import com.sectorzero.citydefense.domain.model.MapTileStyle
import com.sectorzero.citydefense.domain.model.WorldCamera
import org.osmdroid.tileprovider.tilesource.OnlineTileSourceBase
import org.osmdroid.tileprovider.tilesource.TileSourceFactory
import org.osmdroid.util.GeoPoint
import org.osmdroid.util.MapTileIndex
import org.osmdroid.views.CustomZoomButtonsController
import org.osmdroid.views.MapView
import org.osmdroid.views.overlay.Polyline
import kotlin.math.abs

/**
 * Esri World Imagery tile source using Esri's required /tile/{z}/{y}/{x} order.
 */
private val EsriWorldImagerySatelliteSource = object : OnlineTileSourceBase(
    "EsriWorldImagery",
    1,
    19,
    256,
    "",
    arrayOf("https://server.arcgisonline.com/ArcGIS/rest/services/World_Imagery/MapServer/tile/")
) {
    override fun getTileURLString(pMapTileIndex: Long): String {
        val z = MapTileIndex.getZoom(pMapTileIndex)
        val x = MapTileIndex.getX(pMapTileIndex)
        val y = MapTileIndex.getY(pMapTileIndex)
        return WorldCamera.formatEsriSatelliteTileUrl(z, x, y)
    }
}

/**
 * CartoDB Dark Matter tactical street tile source (crisp dark city map fallback).
 */
private val CartoDarkTacticalSource = object : OnlineTileSourceBase(
    "CartoDarkMatter",
    1,
    19,
    256,
    ".png",
    arrayOf("https://a.basemaps.cartocdn.com/dark_all/")
) {
    override fun getTileURLString(pMapTileIndex: Long): String {
        val z = MapTileIndex.getZoom(pMapTileIndex)
        val x = MapTileIndex.getX(pMapTileIndex)
        val y = MapTileIndex.getY(pMapTileIndex)
        return WorldCamera.formatDarkTacticalTileUrl(z, x, y)
    }
}

private fun applyMapStyle(mapView: MapView, style: MapTileStyle) {
    // Always use dark tactical loading tiles instead of OsmDroid's bright light-grey default grid
    mapView.overlayManager.tilesOverlay.loadingBackgroundColor = Color.parseColor("#0B1220")
    mapView.overlayManager.tilesOverlay.loadingLineColor = Color.parseColor("#1E293B")
    when (style) {
        MapTileStyle.SATELLITE_ESRI -> {
            mapView.setUseDataConnection(true)
            mapView.setTileSource(EsriWorldImagerySatelliteSource)
        }
        MapTileStyle.DARK_TACTICAL -> {
            mapView.setUseDataConnection(true)
            mapView.setTileSource(CartoDarkTacticalSource)
        }
        MapTileStyle.OSM_STREETS -> {
            mapView.setUseDataConnection(true)
            mapView.setTileSource(TileSourceFactory.MAPNIK)
        }
        MapTileStyle.OFFLINE_GRID -> {
            mapView.setUseDataConnection(false)
            mapView.setTileSource(CartoDarkTacticalSource)
        }
    }
}

private fun emitCityBounds(
    mapView: MapView,
    sector: CitySector,
    onBoundsChanged: (CityScreenBounds) -> Unit
) {
    if (mapView.width <= 0 || mapView.height <= 0) return
    val topLeftPt = Point()
    val bottomRightPt = Point()
    mapView.projection.toPixels(GeoPoint(sector.topLat(), sector.leftLng()), topLeftPt)
    mapView.projection.toPixels(GeoPoint(sector.bottomLat(), sector.rightLng()), bottomRightPt)
    val bounds = CityScreenBounds(
        leftPx = topLeftPt.x.toFloat(),
        topPx = topLeftPt.y.toFloat(),
        rightPx = bottomRightPt.x.toFloat(),
        bottomPx = bottomRightPt.y.toFloat()
    )
    if (bounds.isValid) {
        onBoundsChanged(bounds)
    }
}

/**
 * Renders the whole city via OsmDroid MapView (Esri Satellite, Carto Dark Tactical, OSM, or Offline Dark),
 * synchronized 1:1 with the Compose WorldCamera and emitting exact CityScreenBounds.
 */
@Composable
fun SatelliteMapComposable(
    sector: CitySector?,
    camera: WorldCamera?,
    mapStyle: MapTileStyle,
    onBoundsChanged: (CityScreenBounds) -> Unit,
    modifier: Modifier = Modifier
) {
    if (sector == null) return
    val activeCamera = camera ?: WorldCamera.forSector(sector)
    val latestSector by rememberUpdatedState(sector)
    val latestOnBounds by rememberUpdatedState(onBoundsChanged)
    val lifecycleOwner = LocalLifecycleOwner.current

    var mapViewInstance by remember { mutableStateOf<MapView?>(null) }
    var lastOverlaySectorId by remember { mutableStateOf<String?>(null) }
    var lastAppliedStyle by remember { mutableStateOf<MapTileStyle?>(null) }

    DisposableEffect(lifecycleOwner, mapViewInstance) {
        val mv = mapViewInstance
        if (mv == null) {
            onDispose { }
        } else {
            val observer = LifecycleEventObserver { _, event ->
                when (event) {
                    Lifecycle.Event.ON_RESUME -> mv.onResume()
                    Lifecycle.Event.ON_PAUSE -> mv.onPause()
                    else -> Unit
                }
            }
            lifecycleOwner.lifecycle.addObserver(observer)
            onDispose {
                lifecycleOwner.lifecycle.removeObserver(observer)
                mv.onDetach()
            }
        }
    }

    AndroidView(
        modifier = modifier,
        factory = { context ->
            MapView(context).apply {
                setBackgroundColor(Color.parseColor("#090D16"))
                applyMapStyle(this, mapStyle)
                lastAppliedStyle = mapStyle
                isTilesScaledToDpi = true
                setMultiTouchControls(false)
                zoomController.setVisibility(CustomZoomButtonsController.Visibility.NEVER)
                minZoomLevel = WorldCamera.MIN_ZOOM
                maxZoomLevel = WorldCamera.MAX_ZOOM
                controller.setZoom(activeCamera.zoom)
                controller.setCenter(GeoPoint(activeCamera.centerLat, activeCamera.centerLng))
                // Explicitly start tile downloading immediately on initial mount
                onResume()

                addOnLayoutChangeListener { v: View, _, _, _, _, _, _, _, _ ->
                    if (v.width > 0 && v.height > 0) {
                        emitCityBounds(this, latestSector, latestOnBounds)
                    }
                }
                mapViewInstance = this
            }
        },
        update = { mapView ->
            if (lastAppliedStyle != mapStyle) {
                lastAppliedStyle = mapStyle
                applyMapStyle(mapView, mapStyle)
            }
            if (abs(mapView.zoomLevelDouble - activeCamera.zoom) > 0.005) {
                mapView.controller.setZoom(activeCamera.zoom)
            }
            val currentCenter = mapView.mapCenter
            if (
                abs(currentCenter.latitude - activeCamera.centerLat) > 0.000005 ||
                abs(currentCenter.longitude - activeCamera.centerLng) > 0.000005
            ) {
                mapView.setExpectedCenter(GeoPoint(activeCamera.centerLat, activeCamera.centerLng))
            }

            if (lastOverlaySectorId != sector.id) {
                lastOverlaySectorId = sector.id
                mapView.overlays.clear()
                sector.roads.forEach { corridor ->
                    val gpsPts = corridor.waypoints.map { wp ->
                        val lat = wp.latitude
                        val lng = wp.longitude
                        if (lat != null && lng != null) {
                            GeoPoint(lat, lng)
                        } else {
                            val (uLat, uLng) = sector.worldToGeo(wp.x, wp.y)
                            GeoPoint(uLat, uLng)
                        }
                    }
                    if (gpsPts.size >= 2) {
                        val poly = Polyline().apply {
                            setPoints(gpsPts)
                            outlinePaint.color = Color.argb(145, 245, 158, 11)
                            outlinePaint.strokeWidth = 6f
                        }
                        mapView.overlays.add(poly)
                    }
                }
            }

            mapView.invalidate()
            emitCityBounds(mapView, sector, latestOnBounds)
        }
    )
}
