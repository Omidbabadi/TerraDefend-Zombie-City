package com.sectorzero.citydefense.data.map

import android.content.Context
import android.graphics.BitmapFactory
import android.util.LruCache
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import com.sectorzero.citydefense.domain.model.CitySector
import com.sectorzero.citydefense.domain.model.MapTileStyle
import com.sectorzero.citydefense.domain.model.MercatorProjection
import com.sectorzero.citydefense.domain.model.WorldCamera
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.util.Collections

data class TileEngineDiagnostics(
    val loadedTiles: Int = 0,
    val activeHost: String = "",
    val lastError: String? = null
)

/**
 * Pure-Kotlin Android Compose Map Tile Engine (replaces OsmDroid completely).
 * - Downloads HTTPS map tiles in parallel on Dispatchers.IO
 * - Automatically falls back across providers (Esri -> Google -> Carto -> OSM) if a host is blocked
 * - Persists tiles into app-private cacheDir (zero Android 10-15 storage permission issues)
 * - Exposes live diagnostics if all hosts fail (never silently hangs on a blank grid)
 */
class NativeMapTileEngine(context: Context) {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val tileDir = File(context.cacheDir, "map_tiles_v1").apply { mkdirs() }

    private val memoryCache = object : LruCache<String, ImageBitmap>(96) {}
    private val inFlightKeys = Collections.synchronizedSet(mutableSetOf<String>())
    private val failedTimestamps = Collections.synchronizedMap(mutableMapOf<String, Long>())

    private val _tileRevision = MutableStateFlow(0)
    val tileRevision: StateFlow<Int> = _tileRevision.asStateFlow()

    private val _diagnostics = MutableStateFlow(TileEngineDiagnostics())
    val diagnostics: StateFlow<TileEngineDiagnostics> = _diagnostics.asStateFlow()

    fun getOrRequestTile(style: MapTileStyle, z: Int, x: Int, y: Int): ImageBitmap? {
        if (style == MapTileStyle.OFFLINE_GRID) return null
        val key = "${style.name}_${z}_${x}_${y}"

        synchronized(memoryCache) {
            memoryCache.get(key)
        }?.let { return it }

        val lastFail = failedTimestamps[key]
        if (lastFail != null && System.currentTimeMillis() - lastFail < 10_000L) {
            return null
        }

        if (!inFlightKeys.add(key)) {
            return null
        }

        scope.launch {
            try {
                val diskFile = File(tileDir, "$key.tile")
                if (diskFile.exists() && diskFile.length() > 128L) {
                    val bytes = runCatching { diskFile.readBytes() }.getOrNull()
                    val bmp = bytes?.let { BitmapFactory.decodeByteArray(it, 0, it.size) }
                    if (bmp != null) {
                        cacheDecodedTile(key, bmp.asImageBitmap(), "CACHE")
                        return@launch
                    } else {
                        runCatching { diskFile.delete() }
                    }
                }

                val urls = WorldCamera.tileUrlsForStyle(style, z, x, y)
                var lastErr: String? = null
                var loaded = false

                for (urlStr in urls) {
                    val attempt = downloadTileBytes(urlStr)
                    if (attempt.bytes != null) {
                        val bmp = BitmapFactory.decodeByteArray(attempt.bytes, 0, attempt.bytes.size)
                        if (bmp != null) {
                            runCatching { diskFile.writeBytes(attempt.bytes) }
                            val host = runCatching { URL(urlStr).host }.getOrDefault("TILE")
                            cacheDecodedTile(key, bmp.asImageBitmap(), host)
                            failedTimestamps.remove(key)
                            loaded = true
                            break
                        } else {
                            lastErr = "DecodeErr"
                        }
                    } else {
                        lastErr = attempt.error
                    }
                }

                if (!loaded) {
                    failedTimestamps[key] = System.currentTimeMillis()
                    _diagnostics.update { it.copy(lastError = lastErr ?: "Offline") }
                }
            } finally {
                inFlightKeys.remove(key)
            }
        }
        return null
    }

    fun clearFailedRetryBackoff() {
        failedTimestamps.clear()
        _diagnostics.update { it.copy(lastError = null) }
        _tileRevision.update { it + 1 }
    }

    /**
     * Background pre-caches zoom 15 & 16 tiles covering the entire city sector onto disk
     * so the player can play smoothly even when switching to offline/airplane mode.
     */
    fun prefetchCitySectorTiles(sector: CitySector, style: MapTileStyle) {
        if (style == MapTileStyle.OFFLINE_GRID) return
        scope.launch {
            val zooms = listOf(15.0, 16.0)
            for (z in zooms) {
                val cam = WorldCamera(sector.centerLat, sector.centerLng, z)
                val tiles = MercatorProjection.computeVisibleTiles(
                    camera = cam,
                    viewportWidthPx = 1440f,
                    viewportHeightPx = 1440f,
                    baseTileSizePx = 512.0
                ).take(16)
                for (tile in tiles) {
                    getOrRequestTile(style, tile.z, tile.x, tile.y)
                }
            }
        }
    }

    private fun cacheDecodedTile(key: String, img: ImageBitmap, host: String) {
        synchronized(memoryCache) {
            memoryCache.put(key, img)
        }
        _diagnostics.update { curr ->
            curr.copy(
                loadedTiles = curr.loadedTiles + 1,
                activeHost = host,
                lastError = null
            )
        }
        _tileRevision.update { it + 1 }
    }

    private data class DownloadAttempt(val bytes: ByteArray?, val error: String?)

    private fun downloadTileBytes(urlStr: String): DownloadAttempt {
        var conn: HttpURLConnection? = null
        return try {
            conn = (URL(urlStr).openConnection() as HttpURLConnection).apply {
                connectTimeout = 4500
                readTimeout = 4500
                instanceFollowRedirects = true
                requestMethod = "GET"
                setRequestProperty(
                    "User-Agent",
                    "Mozilla/5.0 (Linux; Android 14) TerraDefendZombieCity/2.0"
                )
                setRequestProperty("Accept", "image/webp,image/png,image/jpeg,*/*")
            }
            val code = conn.responseCode
            if (code in 200..299) {
                val bytes = conn.inputStream.use { it.readBytes() }
                if (bytes.size > 128) DownloadAttempt(bytes, null) else DownloadAttempt(null, "EmptyTile")
            } else {
                DownloadAttempt(null, "HTTP $code")
            }
        } catch (e: Exception) {
            DownloadAttempt(null, e.javaClass.simpleName.take(18))
        } finally {
            conn?.disconnect()
        }
    }
}
