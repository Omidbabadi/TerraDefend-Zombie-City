package com.sectorzero.citydefense.data.local

import android.content.Context
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.sectorzero.citydefense.domain.model.ActiveCampaignSnapshot
import com.sectorzero.citydefense.domain.model.CitySearchResult
import com.sectorzero.citydefense.domain.model.CitySector
import com.sectorzero.citydefense.domain.model.CommanderWallet
import com.sectorzero.citydefense.domain.model.GeoPoint
import com.sectorzero.citydefense.domain.model.RealRoadCorridor
import com.sectorzero.citydefense.domain.model.defaultDefenseUpgrades
import com.sectorzero.citydefense.domain.usecase.RoadNetworkPathfinder
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.max

private val Context.commanderDataStore by preferencesDataStore(name = "sector_zero_android_store")

class OfflineSectorDataSource(private val context: Context) {

    private val gemsKey = intPreferencesKey("commander_gems")
    private val bestScoreKey = intPreferencesKey("commander_best_score")
    private val bestWaveKey = intPreferencesKey("commander_best_wave")
    private val conqueredCitiesKey = stringPreferencesKey("conquered_city_ids_csv")
    private val activeCampaignKey = stringPreferencesKey("active_campaign_snapshot_v1")
    private val customSectorsKey = stringPreferencesKey("cached_custom_sectors_json")

    private val nodeGenerator = RoadNetworkPathfinder()
    private val presetSectors: List<CitySector> = loadPresetSatelliteCities().map { s ->
        s.copy(
            zoom = 16.0,
            resourceNodes = nodeGenerator.generateResourceNodesForSector(s.id, s.roads),
            districts = nodeGenerator.generateDistrictsForSector(s.id, s.roads)
        )
    }

    private fun loadBundledCityRoads(): Map<String, List<RealRoadCorridor>> {
        return runCatching {
            val raw = context.assets.open("city_roads.json").bufferedReader().use { it.readText() }
            val root = JSONObject(raw)
            val result = mutableMapOf<String, List<RealRoadCorridor>>()
            val keys = root.keys()
            while (keys.hasNext()) {
                val cityId = keys.next()
                val arr = root.getJSONArray(cityId)
                val corridors = buildList {
                    for (i in 0 until arr.length()) {
                        val obj = arr.getJSONObject(i)
                        val ptsArr = obj.getJSONArray("pts")
                        val wps = buildList {
                            for (j in 0 until ptsArr.length()) {
                                val p = ptsArr.getJSONArray(j)
                                add(
                                    GeoPoint(
                                        x = p.getDouble(0).toFloat(),
                                        y = p.getDouble(1).toFloat(),
                                        latitude = p.optDouble(2).takeIf { !it.isNaN() },
                                        longitude = p.optDouble(3).takeIf { !it.isNaN() }
                                    )
                                )
                            }
                        }
                        if (wps.size >= 2) {
                            add(
                                RealRoadCorridor(
                                    id = obj.optString("id", "osm_$i"),
                                    name = obj.optString("name", "City Street"),
                                    widthPx = 22f,
                                    waypoints = wps
                                )
                            )
                        }
                    }
                }
                if (corridors.isNotEmpty()) {
                    result[cityId] = corridors
                }
            }
            result
        }.getOrDefault(emptyMap())
    }

    private fun loadPresetSatelliteCities(): List<CitySector> {
        val bundled = loadBundledCityRoads()
        return buildPresetSatelliteCities().map { preset ->
            val realRoads = bundled[preset.id]
            if (realRoads != null && realRoads.size >= 4) {
                preset.copy(
                    roads = realRoads,
                    threatRating = "REAL OSM STREET GRAPH · ${realRoads.size} STREETS"
                )
            } else {
                preset
            }
        }
    }

    fun observeCachedSectors(): Flow<List<CitySector>> {
        return context.commanderDataStore.data.map { prefs ->
            val rawJson = prefs[customSectorsKey]
            val customList = if (rawJson.isNullOrBlank()) {
                emptyList()
            } else {
                runCatching { decodeSectorsJson(rawJson) }.getOrDefault(emptyList())
            }
            val customIds = customList.map { it.id }.toSet()
            customList + presetSectors.filterNot { it.id in customIds }
        }
    }

    suspend fun upsertCachedSector(sector: CitySector) {
        val stamped = sector.copy(cachedTimestampMs = System.currentTimeMillis())
        context.commanderDataStore.edit { prefs ->
            val existing = prefs[customSectorsKey]?.let {
                runCatching { decodeSectorsJson(it) }.getOrDefault(emptyList())
            } ?: emptyList()
            val merged = (listOf(stamped) + existing.filterNot { it.id == stamped.id }).take(12)
            prefs[customSectorsKey] = encodeSectorsJson(merged)
        }
    }

    fun observeWallet(): Flow<CommanderWallet> {
        return context.commanderDataStore.data.map { prefs ->
            val defaultUpgrades = defaultDefenseUpgrades().map { upg ->
                val lvl = prefs[intPreferencesKey("upg_${upg.id}")] ?: 1
                upg.copy(level = lvl)
            }
            val conquered = prefs[conqueredCitiesKey]
                ?.split(",")
                ?.map { it.trim() }
                ?.filter { it.isNotEmpty() }
                ?.toSet()
                ?: emptySet()
            CommanderWallet(
                gems = prefs[gemsKey] ?: 250,
                bestScore = prefs[bestScoreKey] ?: 0,
                bestWave = prefs[bestWaveKey] ?: 1,
                conqueredCityIds = conquered,
                upgrades = defaultUpgrades
            )
        }
    }

    suspend fun saveWallet(wallet: CommanderWallet) {
        context.commanderDataStore.edit { prefs ->
            prefs[gemsKey] = wallet.gems
            prefs[bestScoreKey] = wallet.bestScore
            prefs[bestWaveKey] = wallet.bestWave
            prefs[conqueredCitiesKey] = wallet.conqueredCityIds.joinToString(",")
            wallet.upgrades.forEach { upg ->
                prefs[intPreferencesKey("upg_${upg.id}")] = upg.level
            }
        }
    }

    fun observeSavedCampaign(): Flow<ActiveCampaignSnapshot?> {
        return context.commanderDataStore.data.map { prefs ->
            prefs[activeCampaignKey]?.let { CampaignSerializer.decode(it) }
        }
    }

    suspend fun saveCampaignSnapshot(snapshot: ActiveCampaignSnapshot) {
        val encoded = CampaignSerializer.encode(snapshot)
        context.commanderDataStore.edit { prefs ->
            prefs[activeCampaignKey] = encoded
        }
    }

    suspend fun clearCampaignSnapshot() {
        context.commanderDataStore.edit { prefs ->
            prefs.remove(activeCampaignKey)
        }
    }

    /**
     * Searches real-world cities/locations via free OpenStreetMap Nominatim API.
     */
    suspend fun searchPlacesWithNominatim(query: String): List<CitySearchResult> =
        withContext(Dispatchers.IO) {
            val trimmed = query.trim()
            if (trimmed.length < 2) return@withContext emptyList()
            runCatching {
                val encoded = URLEncoder.encode(trimmed, "UTF-8")
                val urlStr =
                    "https://nominatim.openstreetmap.org/search?format=jsonv2&q=$encoded&limit=6&addressdetails=1"
                val conn = (URL(urlStr).openConnection() as HttpURLConnection).apply {
                    connectTimeout = 4000
                    readTimeout = 4000
                    requestMethod = "GET"
                    setRequestProperty("User-Agent", "TerraDefendZombieCity/2.0 (Android)")
                    setRequestProperty("Accept-Language", "en")
                }
                val body = conn.inputStream.bufferedReader().use { it.readText() }
                val arr = JSONArray(body)
                buildList {
                    for (i in 0 until arr.length()) {
                        val obj = arr.getJSONObject(i)
                        val lat = obj.optString("lat").toDoubleOrNull() ?: continue
                        val lng = obj.optString("lon").toDoubleOrNull() ?: continue
                        val displayName = obj.optString("display_name", trimmed)
                        val primary = obj.optString("name").ifBlank {
                            displayName.substringBefore(",").trim().ifBlank { trimmed }
                        }
                        val region = displayName.substringAfter(",", "").trim()
                            .ifBlank { "${"%.4f".format(lat)}, ${"%.4f".format(lng)}" }
                        add(
                            CitySearchResult(
                                placeId = obj.optString("place_id", "osm_$i"),
                                name = primary,
                                region = region,
                                lat = lat,
                                lng = lng
                            )
                        )
                    }
                }
            }.getOrDefault(emptyList())
        }

    /**
     * Queries live OpenStreetMap Overpass mirrors for the real street graph around (centerLat, centerLng),
     * falling back to an 8-direction real OSRM street mesh if Overpass is busy.
     */
    suspend fun fetchOsrmCitySector(
        cityName: String,
        countryOrRegion: String,
        centerLat: Double,
        centerLng: Double
    ): CitySector = withContext(Dispatchers.IO) {
        val halfSpanLat = CitySector.DEFAULT_HALF_SPAN_LAT
        val cosLat = max(0.2, cos(Math.toRadians(centerLat)))
        val halfSpanLng = halfSpanLat / cosLat

        val overpassRoads = fetchOverpassStreetNetwork(centerLat, centerLng, halfSpanLat, halfSpanLng)
        val tracedRoads = if (overpassRoads.size >= 6) {
            overpassRoads
        } else {
            val origins = listOf(
                Triple("road_n", "North Avenue", Pair(centerLat + halfSpanLat * 0.90, centerLng)),
                Triple("road_ne", "NE Arterial", Pair(centerLat + halfSpanLat * 0.72, centerLng + halfSpanLng * 0.78)),
                Triple("road_e", "East Boulevard", Pair(centerLat, centerLng + halfSpanLng * 0.90)),
                Triple("road_se", "SE Arterial", Pair(centerLat - halfSpanLat * 0.72, centerLng + halfSpanLng * 0.78)),
                Triple("road_s", "South Avenue", Pair(centerLat - halfSpanLat * 0.90, centerLng)),
                Triple("road_sw", "SW Arterial", Pair(centerLat - halfSpanLat * 0.72, centerLng - halfSpanLng * 0.78)),
                Triple("road_w", "West Boulevard", Pair(centerLat, centerLng - halfSpanLng * 0.90)),
                Triple("road_nw", "NW Arterial", Pair(centerLat + halfSpanLat * 0.72, centerLng - halfSpanLng * 0.78))
            )

            origins.map { (id, label, origin) ->
                val coords = runCatching {
                    val urlStr =
                        "https://router.project-osrm.org/route/v1/driving/${origin.second},${origin.first};$centerLng,$centerLat?overview=full&geometries=geojson"
                    val conn = (URL(urlStr).openConnection() as HttpURLConnection).apply {
                        connectTimeout = 4000
                        readTimeout = 4000
                        requestMethod = "GET"
                        setRequestProperty("User-Agent", "TerraDefendZombieCity/3.0 (Android)")
                    }
                    val body = conn.inputStream.bufferedReader().use { it.readText() }
                    val json = JSONObject(body)
                    val coordArr = json.getJSONArray("routes")
                        .getJSONObject(0)
                        .getJSONObject("geometry")
                        .getJSONArray("coordinates")
                    buildList {
                        for (i in 0 until coordArr.length()) {
                            val pt = coordArr.getJSONArray(i)
                            add(Pair(pt.getDouble(1), pt.getDouble(0)))
                        }
                    }
                }.getOrElse {
                    listOf(
                        origin,
                        Pair((origin.first + centerLat) * 0.5, (origin.second + centerLng) * 0.5),
                        Pair(centerLat, centerLng)
                    )
                }
                projectGpsPolylineToCorridor(id, label, coords, centerLat, centerLng, halfSpanLat)
            }
        }

        val sectorId = "city_${cityName.lowercase().replace(Regex("[^a-z0-9]+"), "_")}_${(centerLat * 100).toInt()}"
        CitySector(
            id = sectorId,
            name = "$cityName (Satellite Grid)",
            city = countryOrRegion,
            centerLat = centerLat,
            centerLng = centerLng,
            zoom = 16.0,
            halfSpanLat = halfSpanLat,
            cachedTimestampMs = System.currentTimeMillis(),
            tilePackageSizeKb = 5240,
            threatRating = "REAL OSM STREETS · ${tracedRoads.size} CORRIDORS",
            roads = tracedRoads,
            resourceNodes = nodeGenerator.generateResourceNodesForSector(sectorId, tracedRoads),
            districts = nodeGenerator.generateDistrictsForSector(sectorId, tracedRoads)
        )
    }

    private fun fetchOverpassStreetNetwork(
        centerLat: Double,
        centerLng: Double,
        halfSpanLat: Double,
        halfSpanLng: Double
    ): List<RealRoadCorridor> {
        val south = centerLat - halfSpanLat
        val west = centerLng - halfSpanLng
        val north = centerLat + halfSpanLat
        val east = centerLng + halfSpanLng
        val query =
            """[out:json][timeout:6];way["highway"~"^(motorway|trunk|primary|secondary|tertiary)$"]($south,$west,$north,$east);out geom;"""
        val encoded = URLEncoder.encode(query, "UTF-8")
        val mirrors = listOf(
            "https://maps.mail.ru/osm/tools/overpass/api/interpreter?data=$encoded",
            "https://overpass-api.de/api/interpreter?data=$encoded"
        )

        for (urlStr in mirrors) {
            val roads = runCatching {
                val conn = (URL(urlStr).openConnection() as HttpURLConnection).apply {
                    connectTimeout = 4500
                    readTimeout = 5500
                    requestMethod = "GET"
                    setRequestProperty("User-Agent", "TerraDefendZombieCity/3.0 (Android)")
                }
                if (conn.responseCode !in 200..299) return@runCatching emptyList()
                val body = conn.inputStream.bufferedReader().use { it.readText() }
                val elems = JSONObject(body).optJSONArray("elements") ?: return@runCatching emptyList()
                buildList {
                    val limit = minOf(elems.length(), 42)
                    for (i in 0 until limit) {
                        val el = elems.getJSONObject(i)
                        val geom = el.optJSONArray("geometry") ?: continue
                        val gpsPts = buildList {
                            for (j in 0 until geom.length()) {
                                val g = geom.getJSONObject(j)
                                add(Pair(g.getDouble("lat"), g.getDouble("lon")))
                            }
                        }
                        if (gpsPts.size >= 2) {
                            val tags = el.optJSONObject("tags")
                            val name = tags?.optString("name:en")?.takeIf { it.isNotBlank() }
                                ?: tags?.optString("name")?.takeIf { it.isNotBlank() }
                                ?: tags?.optString("highway")
                                ?: "City Street"
                            val wps = mutableListOf<GeoPoint>()
                            for ((lat, lng) in gpsPts) {
                                val nx = (0.5 + (lng - centerLng) / (2.0 * halfSpanLng)).toFloat()
                                val ny = (0.5 - (lat - centerLat) / (2.0 * halfSpanLat)).toFloat()
                                if (nx in 0.02f..0.98f && ny in 0.02f..0.98f) {
                                    val prev = wps.lastOrNull()
                                    if (prev == null || hypot(nx - prev.x, ny - prev.y) >= 0.016f) {
                                        wps.add(GeoPoint(nx, ny, lat, lng))
                                    }
                                }
                            }
                            if (wps.size >= 2) {
                                add(
                                    RealRoadCorridor(
                                        id = "osm_${el.optLong("id", i.toLong())}",
                                        name = name.take(28),
                                        widthPx = 22f,
                                        waypoints = wps
                                    )
                                )
                            }
                        }
                    }
                }
            }.getOrDefault(emptyList())
            if (roads.size >= 6) return roads
        }
        return emptyList()
    }

    private fun projectGpsPolylineToCorridor(
        id: String,
        name: String,
        gpsPoints: List<Pair<Double, Double>>,
        centerLat: Double,
        centerLng: Double,
        halfSpanLat: Double = CitySector.DEFAULT_HALF_SPAN_LAT
    ): RealRoadCorridor {
        val cosLat = max(0.2, cos(Math.toRadians(centerLat)))
        val halfSpanLng = halfSpanLat / cosLat
        val waypoints = mutableListOf<GeoPoint>()

        for ((lat, lng) in gpsPoints) {
            val nx = (0.5 + (lng - centerLng) / (2.0 * halfSpanLng)).coerceIn(0.03, 0.97).toFloat()
            val ny = (0.5 - (lat - centerLat) / (2.0 * halfSpanLat)).coerceIn(0.03, 0.97).toFloat()
            val prev = waypoints.lastOrNull()
            if (prev == null || hypot(nx - prev.x, ny - prev.y) >= 0.016f) {
                waypoints.add(GeoPoint(nx, ny, lat, lng))
            }
        }

        val last = waypoints.lastOrNull()
        if (last == null || hypot(last.x - 0.5f, last.y - 0.5f) > 0.015f) {
            waypoints.add(GeoPoint(0.5f, 0.5f, centerLat, centerLng))
        }

        return RealRoadCorridor(id = id, name = name, widthPx = 24f, waypoints = waypoints)
    }

    private fun encodeSectorsJson(sectors: List<CitySector>): String {
        val arr = JSONArray()
        for (s in sectors) {
            val obj = JSONObject()
            obj.put("id", s.id)
            obj.put("name", s.name)
            obj.put("city", s.city)
            obj.put("centerLat", s.centerLat)
            obj.put("centerLng", s.centerLng)
            obj.put("zoom", s.zoom)
            obj.put("halfSpanLat", s.halfSpanLat)
            obj.put("cachedTimestampMs", s.cachedTimestampMs ?: 0L)
            obj.put("tilePackageSizeKb", s.tilePackageSizeKb)
            obj.put("threatRating", s.threatRating)
            val roadsArr = JSONArray()
            for (r in s.roads) {
                val rObj = JSONObject()
                rObj.put("id", r.id)
                rObj.put("name", r.name)
                rObj.put("widthPx", r.widthPx.toDouble())
                val wpArr = JSONArray()
                for (wp in r.waypoints) {
                    val wpObj = JSONObject()
                    wpObj.put("x", wp.x.toDouble())
                    wpObj.put("y", wp.y.toDouble())
                    wp.latitude?.let { wpObj.put("lat", it) }
                    wp.longitude?.let { wpObj.put("lng", it) }
                    wpArr.put(wpObj)
                }
                rObj.put("waypoints", wpArr)
                roadsArr.put(rObj)
            }
            obj.put("roads", roadsArr)
            arr.put(obj)
        }
        return arr.toString()
    }

    private fun decodeSectorsJson(raw: String): List<CitySector> {
        val arr = JSONArray(raw)
        return buildList {
            for (i in 0 until arr.length()) {
                val obj = arr.getJSONObject(i)
                val roadsArr = obj.optJSONArray("roads") ?: JSONArray()
                val roads = buildList {
                    for (rIdx in 0 until roadsArr.length()) {
                        val rObj = roadsArr.getJSONObject(rIdx)
                        val wpArr = rObj.optJSONArray("waypoints") ?: JSONArray()
                        val wps = buildList {
                            for (wIdx in 0 until wpArr.length()) {
                                val wObj = wpArr.getJSONObject(wIdx)
                                add(
                                    GeoPoint(
                                        x = wObj.getDouble("x").toFloat(),
                                        y = wObj.getDouble("y").toFloat(),
                                        latitude = if (wObj.has("lat")) wObj.getDouble("lat") else null,
                                        longitude = if (wObj.has("lng")) wObj.getDouble("lng") else null
                                    )
                                )
                            }
                        }
                        add(
                            RealRoadCorridor(
                                id = rObj.getString("id"),
                                name = rObj.getString("name"),
                                widthPx = rObj.optDouble("widthPx", 24.0).toFloat(),
                                waypoints = wps
                            )
                        )
                    }
                }
                val decodedId = obj.getString("id")
                add(
                    CitySector(
                        id = decodedId,
                        name = obj.getString("name"),
                        city = obj.getString("city"),
                        centerLat = obj.getDouble("centerLat"),
                        centerLng = obj.getDouble("centerLng"),
                        zoom = obj.optDouble("zoom", 16.0),
                        halfSpanLat = obj.optDouble("halfSpanLat", CitySector.DEFAULT_HALF_SPAN_LAT),
                        cachedTimestampMs = obj.optLong("cachedTimestampMs", 0L).takeIf { it > 0L },
                        tilePackageSizeKb = obj.optInt("tilePackageSizeKb", 5240),
                        threatRating = obj.optString("threatRating", "CACHED SECTOR"),
                        roads = roads,
                        resourceNodes = nodeGenerator.generateResourceNodesForSector(decodedId, roads),
                        districts = nodeGenerator.generateDistrictsForSector(decodedId, roads)
                    )
                )
            }
        }
    }

    private fun buildPresetSatelliteCities(): List<CitySector> {
        return listOf(
            CitySector(
                id = "tehran_azadi",
                name = "Tehran Central (Azadi & Valiasr)",
                city = "Tehran, Iran",
                centerLat = 35.6997,
                centerLng = 51.3380,
                zoom = 15.2,
                cachedTimestampMs = 1730980000000L,
                tilePackageSizeKb = 4680,
                threatRating = "STARTER CAMPAIGN · 4 ARTERIAL CORRIDORS",
                roads = listOf(
                    projectGpsPolylineToCorridor(
                        "tehran_nw",
                        "Jinnah Expy North",
                        listOf(
                            35.7052 to 51.3315,
                            35.7034 to 51.3342,
                            35.7016 to 51.3364,
                            35.6997 to 51.3380
                        ),
                        35.6997,
                        51.3380
                    ),
                    projectGpsPolylineToCorridor(
                        "tehran_ne",
                        "Azadi St East",
                        listOf(
                            35.7024 to 51.3452,
                            35.7013 to 51.3426,
                            35.7004 to 51.3401,
                            35.6997 to 51.3380
                        ),
                        35.6997,
                        51.3380
                    ),
                    projectGpsPolylineToCorridor(
                        "tehran_se",
                        "Saeedi Expy South",
                        listOf(
                            35.6942 to 51.3428,
                            35.6962 to 51.3408,
                            35.6980 to 51.3392,
                            35.6997 to 51.3380
                        ),
                        35.6997,
                        51.3380
                    ),
                    projectGpsPolylineToCorridor(
                        "tehran_sw",
                        "Makhsous Karaj Hwy",
                        listOf(
                            35.6966 to 51.3304,
                            35.6978 to 51.3332,
                            35.6989 to 51.3358,
                            35.6997 to 51.3380
                        ),
                        35.6997,
                        51.3380
                    )
                )
            ),
            CitySector(
                id = "manhattan_midtown",
                name = "New York City (Midtown Grid)",
                city = "New York, USA",
                centerLat = 40.7580,
                centerLng = -73.9855,
                zoom = 15.2,
                cachedTimestampMs = 1730980000000L,
                tilePackageSizeKb = 4280,
                threatRating = "STARTER CAMPAIGN · REAL NYC ARTERIALS",
                roads = listOf(
                    projectGpsPolylineToCorridor(
                        "broadway_nw",
                        "Broadway & West Side Hwy",
                        listOf(
                            40.7634 to -73.9928,
                            40.7614 to -73.9898,
                            40.7598 to -73.9875,
                            40.7589 to -73.9855,
                            40.7580 to -73.9855
                        ),
                        40.7580,
                        -73.9855
                    ),
                    projectGpsPolylineToCorridor(
                        "fdr_ne",
                        "FDR Drive & Lexington Ave",
                        listOf(
                            40.7632 to -73.9780,
                            40.7610 to -73.9806,
                            40.7592 to -73.9828,
                            40.7584 to -73.9842,
                            40.7580 to -73.9855
                        ),
                        40.7580,
                        -73.9855
                    ),
                    projectGpsPolylineToCorridor(
                        "queens_se",
                        "3rd Ave & E 34th St",
                        listOf(
                            40.7528 to -73.9782,
                            40.7550 to -73.9806,
                            40.7570 to -73.9822,
                            40.7578 to -73.9838,
                            40.7580 to -73.9855
                        ),
                        40.7580,
                        -73.9855
                    ),
                    projectGpsPolylineToCorridor(
                        "lincoln_sw",
                        "9th Ave & W 34th St",
                        listOf(
                            40.7528 to -73.9928,
                            40.7548 to -73.9900,
                            40.7566 to -73.9882,
                            40.7574 to -73.9866,
                            40.7580 to -73.9855
                        ),
                        40.7580,
                        -73.9855
                    )
                )
            ),
            CitySector(
                id = "shibuya_crossing",
                name = "Tokyo Metropolis (Shibuya)",
                city = "Tokyo, Japan",
                centerLat = 35.6595,
                centerLng = 139.7004,
                zoom = 15.2,
                cachedTimestampMs = 1730980000000L,
                tilePackageSizeKb = 5120,
                threatRating = "STARTER CAMPAIGN · REAL TOKYO ROADS",
                roads = listOf(
                    projectGpsPolylineToCorridor(
                        "dogenzaka",
                        "Dogenzaka Real Corridor",
                        listOf(
                            35.6578 to 139.6938,
                            35.6585 to 139.6966,
                            35.6591 to 139.6989,
                            35.6595 to 139.7004
                        ),
                        35.6595,
                        139.7004
                    ),
                    projectGpsPolylineToCorridor(
                        "koen_dori",
                        "Koen-Dori & Jinnan Street",
                        listOf(
                            35.6650 to 139.6988,
                            35.6626 to 139.6996,
                            35.6608 to 139.7001,
                            35.6595 to 139.7004
                        ),
                        35.6595,
                        139.7004
                    ),
                    projectGpsPolylineToCorridor(
                        "meiji_dori",
                        "Meiji-Dori & Miyamasuzaka",
                        listOf(
                            35.6618 to 139.7072,
                            35.6606 to 139.7042,
                            35.6599 to 139.7019,
                            35.6595 to 139.7004
                        ),
                        35.6595,
                        139.7004
                    ),
                    projectGpsPolylineToCorridor(
                        "route_246",
                        "Route 246 Aoyama-Dori",
                        listOf(
                            35.6540 to 139.7032,
                            35.6562 to 139.7019,
                            35.6582 to 139.7009,
                            35.6595 to 139.7004
                        ),
                        35.6595,
                        139.7004
                    )
                )
            ),
            CitySector(
                id = "london_soho",
                name = "London City (West End)",
                city = "London, UK",
                centerLat = 51.5101,
                centerLng = -0.1340,
                zoom = 15.2,
                cachedTimestampMs = null,
                tilePackageSizeKb = 3890,
                threatRating = "STARTER CAMPAIGN · REAL LONDON ROADS",
                roads = listOf(
                    projectGpsPolylineToCorridor(
                        "regent_st",
                        "Regent Street Quadrant",
                        listOf(
                            51.5152 to -0.1412,
                            51.5130 to -0.1380,
                            51.5112 to -0.1355,
                            51.5101 to -0.1340
                        ),
                        51.5101,
                        -0.1340
                    ),
                    projectGpsPolylineToCorridor(
                        "shaftesbury",
                        "Shaftesbury Ave",
                        listOf(
                            51.5132 to -0.1258,
                            51.5118 to -0.1296,
                            51.5108 to -0.1322,
                            51.5101 to -0.1340
                        ),
                        51.5101,
                        -0.1340
                    ),
                    projectGpsPolylineToCorridor(
                        "piccadilly",
                        "Piccadilly Thoroughfare",
                        listOf(
                            51.5064 to -0.1426,
                            51.5080 to -0.1390,
                            51.5093 to -0.1360,
                            51.5101 to -0.1340
                        ),
                        51.5101,
                        -0.1340
                    ),
                    projectGpsPolylineToCorridor(
                        "haymarket",
                        "Haymarket & Coventry St",
                        listOf(
                            51.5048 to -0.1306,
                            51.5072 to -0.1318,
                            51.5094 to -0.1327,
                            51.5101 to -0.1340
                        ),
                        51.5101,
                        -0.1340
                    )
                )
            ),
            CitySector(
                id = "istanbul_taksim",
                name = "Istanbul Citadel (Taksim & Istiklal)",
                city = "Istanbul, Turkey",
                centerLat = 41.0370,
                centerLng = 28.9850,
                zoom = 16.0,
                cachedTimestampMs = 1730980000000L,
                tilePackageSizeKb = 4420,
                threatRating = "CAMPAIGN · BOSPHORUS CHOKEPOINTS",
                roads = listOf(
                    projectGpsPolylineToCorridor(
                        "ist_nw",
                        "Cumhuriyet Cd North",
                        listOf(
                            41.0425 to 28.9790,
                            41.0402 to 28.9818,
                            41.0384 to 28.9836,
                            41.0370 to 28.9850
                        ),
                        41.0370,
                        28.9850
                    ),
                    projectGpsPolylineToCorridor(
                        "ist_ne",
                        "Inonu Cd Bosphorus",
                        listOf(
                            41.0405 to 28.9922,
                            41.0390 to 28.9896,
                            41.0379 to 28.9872,
                            41.0370 to 28.9850
                        ),
                        41.0370,
                        28.9850
                    ),
                    projectGpsPolylineToCorridor(
                        "ist_se",
                        "Siraselviler South",
                        listOf(
                            41.0316 to 28.9892,
                            41.0338 to 28.9876,
                            41.0356 to 28.9862,
                            41.0370 to 28.9850
                        ),
                        41.0370,
                        28.9850
                    ),
                    projectGpsPolylineToCorridor(
                        "ist_sw",
                        "Istiklal Ave West",
                        listOf(
                            41.0322 to 28.9776,
                            41.0342 to 28.9804,
                            41.0358 to 28.9829,
                            41.0370 to 28.9850
                        ),
                        41.0370,
                        28.9850
                    )
                )
            ),
            CitySector(
                id = "berlin_alexanderplatz",
                name = "Berlin Fortress (Alexanderplatz)",
                city = "Berlin, Germany",
                centerLat = 52.5219,
                centerLng = 13.4132,
                zoom = 16.0,
                cachedTimestampMs = 1730980000000L,
                tilePackageSizeKb = 4310,
                threatRating = "CAMPAIGN · CENTRAL TRANSIT HUB",
                roads = listOf(
                    projectGpsPolylineToCorridor(
                        "ber_nw",
                        "Torstrasse NW",
                        listOf(
                            52.5272 to 13.4045,
                            52.5250 to 13.4080,
                            52.5232 to 13.4108,
                            52.5219 to 13.4132
                        ),
                        52.5219,
                        13.4132
                    ),
                    projectGpsPolylineToCorridor(
                        "ber_ne",
                        "Karl-Marx-Allee East",
                        listOf(
                            52.5245 to 13.4228,
                            52.5235 to 13.4192,
                            52.5226 to 13.4160,
                            52.5219 to 13.4132
                        ),
                        52.5219,
                        13.4132
                    ),
                    projectGpsPolylineToCorridor(
                        "ber_se",
                        "Alexanderstrasse South",
                        listOf(
                            52.5165 to 13.4196,
                            52.5186 to 13.4172,
                            52.5204 to 13.4150,
                            52.5219 to 13.4132
                        ),
                        52.5219,
                        13.4132
                    ),
                    projectGpsPolylineToCorridor(
                        "ber_sw",
                        "Karl-Liebknecht-Str SW",
                        listOf(
                            52.5174 to 13.4038,
                            52.5192 to 13.4072,
                            52.5207 to 13.4104,
                            52.5219 to 13.4132
                        ),
                        52.5219,
                        13.4132
                    )
                )
            )
        )
    }
}
