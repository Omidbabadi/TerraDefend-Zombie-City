package com.sectorzero.citydefense.data.local

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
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
    private val cityStarsKey = stringPreferencesKey("city_star_ratings_csv")
    private val totalKillsKey = intPreferencesKey("commander_total_kills")
    private val totalDistrictsKey = intPreferencesKey("commander_total_districts")
    private val difficultyKey = stringPreferencesKey("commander_preferred_difficulty")
    private val soundMutedKey = booleanPreferencesKey("commander_sound_muted")
    private val activeCampaignKey = stringPreferencesKey("active_campaign_snapshot_v1")
    private val customSectorsKey = stringPreferencesKey("cached_custom_sectors_json")

    private val nodeGenerator = RoadNetworkPathfinder()
    private val presetSectors: List<CitySector> = loadPresetSatelliteCities().map { s ->
        s.copy(
            zoom = 15.0,
            resourceNodes = nodeGenerator.generateResourceNodesForSector(s.id, s.roads),
            districts = nodeGenerator.generateDistrictsForSector(s.id, s.roads),
            zombieBases = nodeGenerator.generateZombieBasesForSector(s.id, s.roads)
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
            val starMap = prefs[cityStarsKey]
                ?.split(",")
                ?.mapNotNull { entry ->
                    val parts = entry.split(":")
                    val id = parts.getOrNull(0)?.trim().orEmpty()
                    val stars = parts.getOrNull(1)?.trim()?.toIntOrNull()
                    if (id.isNotEmpty() && stars != null) id to stars.coerceIn(1, 3) else null
                }
                ?.toMap()
                ?: emptyMap()
            CommanderWallet(
                gems = prefs[gemsKey] ?: 250,
                bestScore = prefs[bestScoreKey] ?: 0,
                bestWave = prefs[bestWaveKey] ?: 1,
                conqueredCityIds = conquered,
                upgrades = defaultUpgrades,
                cityStarRatings = starMap,
                totalCampaignKills = prefs[totalKillsKey] ?: 0,
                totalDistrictsLiberated = prefs[totalDistrictsKey] ?: 0,
                preferredDifficultyName = prefs[difficultyKey] ?: "STANDARD",
                soundMuted = prefs[soundMutedKey] ?: false
            )
        }
    }

    suspend fun saveWallet(wallet: CommanderWallet) {
        context.commanderDataStore.edit { prefs ->
            prefs[gemsKey] = wallet.gems
            prefs[bestScoreKey] = wallet.bestScore
            prefs[bestWaveKey] = wallet.bestWave
            prefs[conqueredCitiesKey] = wallet.conqueredCityIds.joinToString(",")
            prefs[cityStarsKey] = wallet.cityStarRatings.entries.joinToString(",") { "${it.key}:${it.value}" }
            prefs[totalKillsKey] = wallet.totalCampaignKills
            prefs[totalDistrictsKey] = wallet.totalDistrictsLiberated
            prefs[difficultyKey] = wallet.preferredDifficultyName
            prefs[soundMutedKey] = wallet.soundMuted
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
            name = "$cityName (Whole City)",
            city = countryOrRegion,
            centerLat = centerLat,
            centerLng = centerLng,
            zoom = 15.0,
            halfSpanLat = halfSpanLat,
            cachedTimestampMs = System.currentTimeMillis(),
            tilePackageSizeKb = 5240,
            threatRating = "WHOLE CITY · ${tracedRoads.size} ARTERIAL HIGHWAYS",
            roads = tracedRoads,
            resourceNodes = nodeGenerator.generateResourceNodesForSector(sectorId, tracedRoads),
            districts = nodeGenerator.generateDistrictsForSector(sectorId, tracedRoads),
            zombieBases = nodeGenerator.generateZombieBasesForSector(sectorId, tracedRoads)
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
            """[out:json][timeout:8];way["highway"~"^(motorway|trunk|primary)$"]($south,$west,$north,$east);out geom qt 180;"""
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
            val nx = (0.5 + (lng - centerLng) / (2.0 * halfSpanLng)).coerceIn(0.02, 0.98).toFloat()
            val ny = (0.5 - (lat - centerLat) / (2.0 * halfSpanLat)).coerceIn(0.02, 0.98).toFloat()
            val prev = waypoints.lastOrNull()
            if (prev == null || hypot(nx - prev.x, ny - prev.y) >= 0.0024f) {
                waypoints.add(GeoPoint(nx, ny, lat, lng))
            }
        }

        return RealRoadCorridor(id = id, name = name, widthPx = 22f, waypoints = waypoints)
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
                        districts = nodeGenerator.generateDistrictsForSector(decodedId, roads),
                        zombieBases = nodeGenerator.generateZombieBasesForSector(decodedId, roads)
                    )
                )
            }
        }
    }

    private fun buildPresetSatelliteCities(): List<CitySector> {
        return listOf(
            CitySector(
                id = "tehran_city",
                name = "Tehran (Whole City)",
                city = "Tehran, Iran",
                centerLat = 35.7000,
                centerLng = 51.3900,
                zoom = 13.4,
                halfSpanLat = 0.082,
                cachedTimestampMs = 1730980000000L,
                tilePackageSizeKb = 6840,
                threatRating = "WHOLE CITY · REAL TEHRAN HIGHWAYS",
                roads = listOf(
                    projectGpsPolylineToCorridor(
                        "tehran_nw",
                        "Chamran & Hemmat NW",
                        listOf(35.7680 to 51.3100, 35.7350 to 51.3500, 35.7000 to 51.3900),
                        35.7000,
                        51.3900,
                        0.082
                    ),
                    projectGpsPolylineToCorridor(
                        "tehran_ne",
                        "Resalat & Tehranpars East",
                        listOf(35.7520 to 51.4820, 35.7260 to 51.4360, 35.7000 to 51.3900),
                        35.7000,
                        51.3900,
                        0.082
                    ),
                    projectGpsPolylineToCorridor(
                        "tehran_se",
                        "Basij & Shahr-e-Rey South",
                        listOf(35.6280 to 51.4650, 35.6640 to 51.4280, 35.7000 to 51.3900),
                        35.7000,
                        51.3900,
                        0.082
                    ),
                    projectGpsPolylineToCorridor(
                        "tehran_sw",
                        "Azadi & Karaj Expy West",
                        listOf(35.6650 to 51.2980, 35.6880 to 51.3420, 35.7000 to 51.3900),
                        35.7000,
                        51.3900,
                        0.082
                    )
                )
            ),
            CitySector(
                id = "new_york_city",
                name = "New York (Whole City)",
                city = "New York, USA",
                centerLat = 40.7350,
                centerLng = -73.9650,
                zoom = 13.4,
                halfSpanLat = 0.082,
                cachedTimestampMs = 1730980000000L,
                tilePackageSizeKb = 6520,
                threatRating = "WHOLE CITY · NYC METRO HIGHWAYS",
                roads = listOf(
                    projectGpsPolylineToCorridor(
                        "nyc_nw",
                        "West Side Hwy & I-95",
                        listOf(40.8050 to -74.0350, 40.7700 to -74.0000, 40.7350 to -73.9650),
                        40.7350,
                        -73.9650,
                        0.082
                    ),
                    projectGpsPolylineToCorridor(
                        "nyc_ne",
                        "Queensboro & Grand Central",
                        listOf(40.7980 to -73.8800, 40.7660 to -73.9220, 40.7350 to -73.9650),
                        40.7350,
                        -73.9650,
                        0.082
                    ),
                    projectGpsPolylineToCorridor(
                        "nyc_se",
                        "Brooklyn-Queens Expy",
                        listOf(40.6650 to -73.8880, 40.7000 to -73.9260, 40.7350 to -73.9650),
                        40.7350,
                        -73.9650,
                        0.082
                    ),
                    projectGpsPolylineToCorridor(
                        "nyc_sw",
                        "Holland Tunnel & FDR",
                        listOf(40.6750 to -74.0450, 40.7050 to -74.0050, 40.7350 to -73.9650),
                        40.7350,
                        -73.9650,
                        0.082
                    )
                )
            ),
            CitySector(
                id = "tokyo_city",
                name = "Tokyo (Whole City)",
                city = "Tokyo, Japan",
                centerLat = 35.6812,
                centerLng = 139.7400,
                zoom = 13.4,
                halfSpanLat = 0.082,
                cachedTimestampMs = 1730980000000L,
                tilePackageSizeKb = 6910,
                threatRating = "WHOLE CITY · TOKYO EXPRESSWAYS",
                roads = listOf(
                    projectGpsPolylineToCorridor(
                        "tokyo_nw",
                        "Shuto Expy Ikebukuro",
                        listOf(35.7480 to 139.6650, 35.7140 to 139.7020, 35.6812 to 139.7400),
                        35.6812,
                        139.7400,
                        0.082
                    ),
                    projectGpsPolylineToCorridor(
                        "tokyo_ne",
                        "Asakusa & Sumida Artery",
                        listOf(35.7440 to 139.8200, 35.7120 to 139.7800, 35.6812 to 139.7400),
                        35.6812,
                        139.7400,
                        0.082
                    ),
                    projectGpsPolylineToCorridor(
                        "tokyo_se",
                        "Bayshore & Odaiba Corridor",
                        listOf(35.6180 to 139.8150, 35.6500 to 139.7780, 35.6812 to 139.7400),
                        35.6812,
                        139.7400,
                        0.082
                    ),
                    projectGpsPolylineToCorridor(
                        "tokyo_sw",
                        "Shibuya Route 246",
                        listOf(35.6220 to 139.6620, 35.6520 to 139.7010, 35.6812 to 139.7400),
                        35.6812,
                        139.7400,
                        0.082
                    )
                )
            ),
            CitySector(
                id = "london_city",
                name = "London (Whole City)",
                city = "London, UK",
                centerLat = 51.5074,
                centerLng = -0.1278,
                zoom = 13.4,
                halfSpanLat = 0.078,
                cachedTimestampMs = 1730980000000L,
                tilePackageSizeKb = 6120,
                threatRating = "WHOLE CITY · GREATER LONDON ROADS",
                roads = listOf(
                    projectGpsPolylineToCorridor(
                        "lon_nw",
                        "A40 Westway & Camden",
                        listOf(51.5720 to -0.2280, 51.5400 to -0.1780, 51.5074 to -0.1278),
                        51.5074,
                        -0.1278,
                        0.078
                    ),
                    projectGpsPolylineToCorridor(
                        "lon_ne",
                        "A12 Hackney & Stratford",
                        listOf(51.5680 to -0.0250, 51.5380 to -0.0760, 51.5074 to -0.1278),
                        51.5074,
                        -0.1278,
                        0.078
                    ),
                    projectGpsPolylineToCorridor(
                        "lon_se",
                        "A2 Greenwich & Canary Wharf",
                        listOf(51.4450 to -0.0220, 51.4760 to -0.0750, 51.5074 to -0.1278),
                        51.5074,
                        -0.1278,
                        0.078
                    ),
                    projectGpsPolylineToCorridor(
                        "lon_sw",
                        "A3 Kensington & Brixton",
                        listOf(51.4480 to -0.2250, 51.4780 to -0.1760, 51.5074 to -0.1278),
                        51.5074,
                        -0.1278,
                        0.078
                    )
                )
            ),
            CitySector(
                id = "istanbul_city",
                name = "Istanbul (Whole City)",
                city = "Istanbul, Turkey",
                centerLat = 41.0250,
                centerLng = 28.9850,
                zoom = 13.4,
                halfSpanLat = 0.078,
                cachedTimestampMs = 1730980000000L,
                tilePackageSizeKb = 6280,
                threatRating = "WHOLE CITY · BOSPHORUS METROPOLIS",
                roads = listOf(
                    projectGpsPolylineToCorridor(
                        "ist_nw",
                        "TEM & Levent Corridor",
                        listOf(41.0900 to 28.8980, 41.0580 to 28.9420, 41.0250 to 28.9850),
                        41.0250,
                        28.9850,
                        0.078
                    ),
                    projectGpsPolylineToCorridor(
                        "ist_ne",
                        "Bosphorus Bridge East",
                        listOf(41.0880 to 29.0750, 41.0560 to 29.0300, 41.0250 to 28.9850),
                        41.0250,
                        28.9850,
                        0.078
                    ),
                    projectGpsPolylineToCorridor(
                        "ist_se",
                        "Kadikoy & D-100 Highway",
                        listOf(40.9620 to 29.0720, 40.9940 to 29.0280, 41.0250 to 28.9850),
                        41.0250,
                        28.9850,
                        0.078
                    ),
                    projectGpsPolylineToCorridor(
                        "ist_sw",
                        "E-5 Fatih & Bakirkoy",
                        listOf(40.9640 to 28.8950, 40.9950 to 28.9400, 41.0250 to 28.9850),
                        41.0250,
                        28.9850,
                        0.078
                    )
                )
            ),
            CitySector(
                id = "berlin_city",
                name = "Berlin (Whole City)",
                city = "Berlin, Germany",
                centerLat = 52.5200,
                centerLng = 13.4050,
                zoom = 13.4,
                halfSpanLat = 0.078,
                cachedTimestampMs = 1730980000000L,
                tilePackageSizeKb = 6090,
                threatRating = "WHOLE CITY · BERLIN RING & AUTOBAHN",
                roads = listOf(
                    projectGpsPolylineToCorridor(
                        "ber_nw",
                        "A111 Spandau & Charlottenburg",
                        listOf(52.5820 to 13.2980, 52.5510 to 13.3520, 52.5200 to 13.4050),
                        52.5200,
                        13.4050,
                        0.078
                    ),
                    projectGpsPolylineToCorridor(
                        "ber_ne",
                        "B2 Prenzlauer & Lichtenberg",
                        listOf(52.5800 to 13.5120, 52.5500 to 13.4580, 52.5200 to 13.4050),
                        52.5200,
                        13.4050,
                        0.078
                    ),
                    projectGpsPolylineToCorridor(
                        "ber_se",
                        "A113 Neukolln & Tempelhof",
                        listOf(52.4580 to 13.5080, 52.4890 to 13.4560, 52.5200 to 13.4050),
                        52.5200,
                        13.4050,
                        0.078
                    ),
                    projectGpsPolylineToCorridor(
                        "ber_sw",
                        "A100 West Ring & Kreuzberg",
                        listOf(52.4600 to 13.3020, 52.4900 to 13.3540, 52.5200 to 13.4050),
                        52.5200,
                        13.4050,
                        0.078
                    )
                )
            )
        )
    }
}
