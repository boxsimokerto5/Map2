package com.example.map

import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import com.example.data.local.SavedPlaceEntity
import com.squareup.moshi.Json
import com.squareup.moshi.JsonClass
import com.squareup.moshi.Moshi
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import retrofit2.Retrofit
import retrofit2.converter.moshi.MoshiConverterFactory
import retrofit2.http.GET
import retrofit2.http.Header
import retrofit2.http.Query
import java.util.Locale
import java.util.concurrent.TimeUnit
import kotlin.math.hypot

enum class SearchResultSource {
    ONLINE_ADDRESS,
    OFFLINE_STREET
}

data class HybridSearchResult(
    val id: String,
    val title: String,
    val subtitle: String,
    val lat: Double,
    val lon: Double,
    val regionHint: String?,
    val source: SearchResultSource
)

enum class AlongRouteCategory(
    val label: String,
    val poiCategory: PoiCategory?,
    val searchKeywords: List<String>
) {
    ALL("Semua", null, listOf("SPBU Pertamina", "Masjid", "Rumah Makan")),
    FUEL("SPBU", PoiCategory.FUEL, listOf("SPBU Pertamina")),
    MOSQUE("Masjid", PoiCategory.MOSQUE, listOf("Masjid")),
    FOOD("Tempat Makan", PoiCategory.FOOD, listOf("Rumah Makan"))
}

data class AlongRouteCandidate(
    val id: String,
    val title: String,
    val subtitle: String,
    val category: PoiCategory,
    val lat: Double,
    val lon: Double,
    val aheadDistanceMeters: Double,
    val detourMeters: Double,
    val routeProgressMeters: Double,
    val isOnline: Boolean
)

data class ParsedIndonesianAddress(
    val streetQuery: String,
    val houseNumber: String?,
    val cityHint: String?
)

object IndonesianAddressParser {
    private val knownCities = listOf(
        "surabaya" to "surabaya_center",
        "jakarta" to "jakarta_cbd",
        "bandung" to "bandung_dago",
        "semarang" to "semarang_kota",
        "yogyakarta" to "yogyakarta_kota",
        "jogja" to "yogyakarta_kota",
        "malang" to "malang_kota",
        "denpasar" to "bali_denpasar",
        "bali" to "bali_denpasar",
        "kuta" to "bali_denpasar",
        "medan" to "medan_kota",
        "palembang" to "palembang_kota",
        "makassar" to "makassar_kota",
        "balikpapan" to "balikpapan_kota",
        "jayapura" to "jayapura_kota"
    )

    private val houseNumberRegex = Regex("""(?i)(?:no|nomor|#)\s*(\d+[a-z]?)|\b(\d+[a-z]?)\b""")

    fun parse(rawQuery: String): ParsedIndonesianAddress {
        var cleaned = rawQuery.trim()
            .replace(",", " ")
            .replace(".", " ")
            .replace(Regex("""\s+"""), " ")

        var cityHint: String? = null
        val lower = cleaned.lowercase()
        for ((cityKeyword, regionId) in knownCities) {
            if (Regex("""\b$cityKeyword\b""").containsMatchIn(lower)) {
                cityHint = regionId
                cleaned = cleaned.replace(Regex("""(?i)\b$cityKeyword\b"""), "").trim()
                break
            }
        }

        val numMatch = houseNumberRegex.find(cleaned)
        val houseNumber = numMatch?.groups?.get(1)?.value ?: numMatch?.groups?.get(2)?.value
        if (numMatch != null) {
            cleaned = cleaned.removeRange(numMatch.range).trim()
        }

        val normalizedStreet = cleaned
            .lowercase()
            .replace(Regex("""\bjl\b"""), "jalan")
            .replace(Regex("""\bgg\b"""), "gang")
            .replace(Regex("""\s+"""), " ")
            .trim()

        return ParsedIndonesianAddress(
            streetQuery = normalizedStreet,
            houseNumber = houseNumber,
            cityHint = cityHint
        )
    }

    fun normalizeRoadForMatch(roadName: String): String {
        return roadName.lowercase()
            .replace(".", " ")
            .replace(Regex("""\bjl\b"""), "jalan")
            .replace(Regex("""\bgg\b"""), "gang")
            .replace(Regex("""\s+"""), " ")
            .trim()
    }
}

@JsonClass(generateAdapter = true)
data class NominatimAddressDto(
    @Json(name = "house_number") val houseNumber: String? = null,
    @Json(name = "road") val road: String? = null,
    @Json(name = "suburb") val suburb: String? = null,
    @Json(name = "village") val village: String? = null,
    @Json(name = "city") val city: String? = null,
    @Json(name = "town") val town: String? = null,
    @Json(name = "municipality") val municipality: String? = null,
    @Json(name = "county") val county: String? = null,
    @Json(name = "state") val state: String? = null
)

@JsonClass(generateAdapter = true)
data class NominatimPlaceDto(
    @Json(name = "place_id") val placeId: Long,
    @Json(name = "lat") val lat: String,
    @Json(name = "lon") val lon: String,
    @Json(name = "name") val name: String? = null,
    @Json(name = "display_name") val displayName: String,
    @Json(name = "address") val address: NominatimAddressDto? = null
)

private interface NominatimApiService {
    @GET("search")
    suspend fun searchAddresses(
        @Query("q") query: String,
        @Query("format") format: String = "jsonv2",
        @Query("addressdetails") addressDetails: Int = 1,
        @Query("countrycodes") countryCodes: String = "id",
        @Query("accept-language") acceptLanguage: String = "id",
        @Query("limit") limit: Int = 8,
        @Query("viewbox") viewbox: String? = null,
        @Query("bounded") bounded: Int? = null
    ): List<NominatimPlaceDto>
}

class HybridAddressSearchRepository(private val context: Context) {

    private val rateLimiter = RequestRateLimiter(MapServiceEndpoints.NOMINATIM_MIN_INTERVAL_MS)
    private val addressCache = object : LinkedHashMap<String, Pair<Long, List<HybridSearchResult>>>(24, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, Pair<Long, List<HybridSearchResult>>>?): Boolean = size > 24
    }
    private val alongRouteCache = object : LinkedHashMap<String, Pair<Long, List<OfflinePoi>>>(12, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, Pair<Long, List<OfflinePoi>>>?): Boolean = size > 12
    }

    private val api: NominatimApiService by lazy {
        val okHttp = OkHttpClient.Builder()
            .addInterceptor { chain ->
                val req = chain.request().newBuilder()
                    .header("User-Agent", MapServiceEndpoints.USER_AGENT)
                    .header("Accept", "application/json")
                    .header("Accept-Language", "id")
                    .build()
                chain.proceed(req)
            }
            .connectTimeout(6, TimeUnit.SECONDS)
            .readTimeout(7, TimeUnit.SECONDS)
            .build()
        val moshi = Moshi.Builder().build()
        Retrofit.Builder()
            .baseUrl(MapServiceEndpoints.GEOCODER_BASE_URL)
            .client(okHttp)
            .addConverterFactory(MoshiConverterFactory.create(moshi))
            .build()
            .create(NominatimApiService::class.java)
    }

    fun isNetworkAvailable(): Boolean {
        val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
            ?: return false
        val network = cm.activeNetwork ?: return false
        val caps = cm.getNetworkCapabilities(network) ?: return false
        return caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
    }

    fun searchOfflineStreets(
        rawQuery: String,
        activePack: OfflineCityVectorPack
    ): List<HybridSearchResult> {
        val parsed = IndonesianAddressParser.parse(rawQuery)
        if (parsed.streetQuery.length < 3) return emptyList()

        val packsToSearch = buildList {
            add(activePack)
            OfflineCityPackCatalog.allPacks.forEach { pack ->
                if (pack.regionId != activePack.regionId) add(pack)
            }
        }

        val results = mutableListOf<HybridSearchResult>()
        val seenKeys = mutableSetOf<String>()
        val numFraction = parsed.houseNumber
            ?.filter { it.isDigit() }
            ?.toIntOrNull()
            ?.let { ((it % 100).coerceIn(5, 95)) / 100.0 }
            ?: 0.5

        for (pack in packsToSearch) {
            if (parsed.cityHint != null && pack.regionId != parsed.cityHint) continue

            val groupedByRoad = pack.edges.groupBy { it.roadName }
            for ((roadName, edges) in groupedByRoad) {
                val normalizedRoad = IndonesianAddressParser.normalizeRoadForMatch(roadName)
                if (!normalizedRoad.contains(parsed.streetQuery)) continue

                val key = "${pack.regionId}:$roadName"
                if (!seenKeys.add(key)) continue

                val chosenEdge = edges[edges.size / 2]
                val a = pack.nodeMap[chosenEdge.fromId] ?: continue
                val b = pack.nodeMap[chosenEdge.toId] ?: continue
                val lat = a.lat + (b.lat - a.lat) * numFraction
                val lon = a.lon + (b.lon - a.lon) * numFraction

                val title = if (parsed.houseNumber != null) {
                    "$roadName No. ${parsed.houseNumber.uppercase()}"
                } else {
                    roadName
                }
                val roadBadge = when (chosenEdge.roadClass) {
                    RoadClass.HIGHWAY -> "Jalan Utama / Tol"
                    RoadClass.ARTERIAL -> "Jalan Arteri"
                    RoadClass.LOCAL -> "Jalan Kota"
                    RoadClass.ALLEY -> "Gang Motor"
                }

                results += HybridSearchResult(
                    id = "off_street_${pack.regionId}_${roadName.hashCode()}_${parsed.houseNumber ?: "0"}",
                    title = title,
                    subtitle = "$roadBadge • ${pack.name}",
                    lat = lat,
                    lon = lon,
                    regionHint = pack.regionId,
                    source = SearchResultSource.OFFLINE_STREET
                )
            }
        }

        return results.take(8)
    }

    suspend fun searchOnlineAddresses(rawQuery: String): List<HybridSearchResult> = withContext(Dispatchers.IO) {
        val trimmed = rawQuery.trim()
        if (trimmed.length < 3 || !isNetworkAvailable()) return@withContext emptyList()

        val parsed = IndonesianAddressParser.parse(trimmed)
        val normalizedQuery = trimmed
            .replace(Regex("""(?i)\bjl\.?\b"""), "Jalan")
            .replace(Regex("""(?i)\bgg\.?\b"""), "Gang")
        val cacheKey = normalizedQuery.lowercase(Locale.ROOT)
        val now = System.currentTimeMillis()
        synchronized(addressCache) {
            val cached = addressCache[cacheKey]
            if (cached != null && now - cached.first < 5 * 60_000L) {
                return@withContext cached.second
            }
        }

        return@withContext try {
            rateLimiter.awaitTurn()
            val dtos = api.searchAddresses(query = normalizedQuery)
            val mapped = dtos.mapNotNull { dto ->
                val lat = dto.lat.toDoubleOrNull() ?: return@mapNotNull null
                val lon = dto.lon.toDoubleOrNull() ?: return@mapNotNull null
                val (title, subtitle) = formatNominatimPlace(dto, parsed.houseNumber)
                val nearest = OfflineCityPackCatalog.findNearestPack(lat, lon)
                HybridSearchResult(
                    id = "osm_${dto.placeId}",
                    title = title,
                    subtitle = subtitle,
                    lat = lat,
                    lon = lon,
                    regionHint = nearest?.regionId,
                    source = SearchResultSource.ONLINE_ADDRESS
                )
            }
            if (mapped.isNotEmpty()) {
                synchronized(addressCache) {
                    addressCache[cacheKey] = System.currentTimeMillis() to mapped
                }
            }
            mapped
        } catch (_: Exception) {
            emptyList()
        }
    }

    private fun formatNominatimPlace(
        dto: NominatimPlaceDto,
        requestedHouseNumber: String?
    ): Pair<String, String> {
        val addr = dto.address
        val road = addr?.road
        val number = addr?.houseNumber ?: requestedHouseNumber
        val title = when {
            !road.isNullOrBlank() && !number.isNullOrBlank() -> "$road No. $number"
            !dto.name.isNullOrBlank() && !road.isNullOrBlank() && !dto.name.equals(road, ignoreCase = true) ->
                "${dto.name} • $road"
            !road.isNullOrBlank() -> road
            !dto.name.isNullOrBlank() -> dto.name
            else -> dto.displayName.substringBefore(",").trim()
        }

        val areaParts = listOfNotNull(
            addr?.suburb ?: addr?.village,
            addr?.city ?: addr?.town ?: addr?.municipality ?: addr?.county,
            addr?.state
        ).distinct()

        val subtitle = if (areaParts.isNotEmpty()) {
            areaParts.joinToString(", ")
        } else {
            dto.displayName.split(",").drop(1).take(3).joinToString(",") { it.trim() }
        }
        return title to subtitle
    }

    suspend fun searchOnlineAlongRoute(
        route: ComputedRoute,
        vehiclePosition: LatLon,
        category: AlongRouteCategory
    ): List<AlongRouteCandidate> = withContext(Dispatchers.IO) {
        if (!isNetworkAvailable() || route.polyline.size < 2) return@withContext emptyList()

        val lats = route.polyline.map { it.lat } + vehiclePosition.lat
        val lons = route.polyline.map { it.lon } + vehiclePosition.lon
        val padDeg = 0.018 // ~2 km koridor kiri/kanan rute
        val minLon = (lons.minOrNull() ?: vehiclePosition.lon) - padDeg
        val maxLon = (lons.maxOrNull() ?: vehiclePosition.lon) + padDeg
        val minLat = (lats.minOrNull() ?: vehiclePosition.lat) - padDeg
        val maxLat = (lats.maxOrNull() ?: vehiclePosition.lat) + padDeg
        val viewbox = String.format(Locale.US, "%.5f,%.5f,%.5f,%.5f", minLon, maxLat, maxLon, minLat)

        val collected = mutableListOf<OfflinePoi>()
        val now = System.currentTimeMillis()
        for (keyword in category.searchKeywords) {
            val mappedCategory = when {
                keyword.contains("SPBU", ignoreCase = true) -> PoiCategory.FUEL
                keyword.contains("Masjid", ignoreCase = true) -> PoiCategory.MOSQUE
                else -> PoiCategory.FOOD
            }
            val cacheKey = "${keyword}|$viewbox"
            val cachedPois = synchronized(alongRouteCache) {
                alongRouteCache[cacheKey]?.takeIf { now - it.first < 3 * 60_000L }?.second
            }
            if (cachedPois != null) {
                collected += cachedPois
                continue
            }

            val places = runCatching {
                rateLimiter.awaitTurn()
                api.searchAddresses(
                    query = keyword,
                    limit = 6,
                    viewbox = viewbox,
                    bounded = 1
                )
            }.getOrDefault(emptyList())

            val mappedPois = places.mapNotNull { dto ->
                val lat = dto.lat.toDoubleOrNull() ?: return@mapNotNull null
                val lon = dto.lon.toDoubleOrNull() ?: return@mapNotNull null
                val (title, subtitle) = formatNominatimPlace(dto, requestedHouseNumber = null)
                OfflinePoi(
                    id = "osm_along_${mappedCategory.name}_${dto.placeId}",
                    name = title,
                    category = mappedCategory,
                    address = subtitle.ifBlank { "Sepanjang Rute Aktif (OSM)" },
                    lat = lat,
                    lon = lon,
                    regionId = "online"
                )
            }
            if (mappedPois.isNotEmpty()) {
                synchronized(alongRouteCache) {
                    alongRouteCache[cacheKey] = System.currentTimeMillis() to mappedPois
                }
            }
            collected += mappedPois
        }

        AlongRouteFinder.findAlongRoute(
            route = route,
            vehiclePosition = vehiclePosition,
            category = category,
            offlinePois = collected,
            savedPlaces = emptyList(),
            isOnlineSource = true
        )
    }
}

object AlongRouteFinder {

    private data class RouteProjection(
        val progressMeters: Double,
        val detourMeters: Double
    )

    private val defaultAllowedCategories = setOf(
        PoiCategory.FUEL,
        PoiCategory.MOSQUE,
        PoiCategory.FOOD
    )

    fun findAlongRoute(
        route: ComputedRoute,
        vehiclePosition: LatLon,
        category: AlongRouteCategory,
        offlinePois: List<OfflinePoi>,
        savedPlaces: List<SavedPlaceEntity> = emptyList(),
        maxDetourMeters: Double = 1500.0,
        minAheadMeters: Double = -150.0,
        isOnlineSource: Boolean = false
    ): List<AlongRouteCandidate> {
        val polyline = route.polyline
        if (polyline.size < 2) return emptyList()

        val cumDist = DoubleArray(polyline.size)
        for (i in 1 until polyline.size) {
            cumDist[i] = cumDist[i - 1] + GeoMath.haversineMeters(polyline[i - 1], polyline[i])
        }

        val vehicleProj = projectOntoPolyline(vehiclePosition, polyline, cumDist)
        val allowedCategories = category.poiCategory?.let { setOf(it) } ?: defaultAllowedCategories

        val rawItems = buildList {
            offlinePois.forEach { poi ->
                if (poi.category in allowedCategories) {
                    add(
                        AlongRouteCandidate(
                            id = poi.id,
                            title = poi.name,
                            subtitle = poi.address,
                            category = poi.category,
                            lat = poi.lat,
                            lon = poi.lon,
                            aheadDistanceMeters = 0.0,
                            detourMeters = 0.0,
                            routeProgressMeters = 0.0,
                            isOnline = isOnlineSource || poi.id.startsWith("osm_along_")
                        )
                    )
                }
            }
            savedPlaces.forEach { saved ->
                val cat = PoiCategory.entries.firstOrNull { it.name == saved.category }
                if (cat != null && cat in allowedCategories) {
                    add(
                        AlongRouteCandidate(
                            id = "saved_${saved.id}",
                            title = saved.name,
                            subtitle = saved.address,
                            category = cat,
                            lat = saved.lat,
                            lon = saved.lon,
                            aheadDistanceMeters = 0.0,
                            detourMeters = 0.0,
                            routeProgressMeters = 0.0,
                            isOnline = false
                        )
                    )
                }
            }
        }

        val projected = rawItems.mapNotNull { item ->
            val proj = projectOntoPolyline(LatLon(item.lat, item.lon), polyline, cumDist)
            val ahead = proj.progressMeters - vehicleProj.progressMeters
            if (proj.detourMeters <= maxDetourMeters && ahead >= minAheadMeters) {
                item.copy(
                    aheadDistanceMeters = ahead,
                    detourMeters = proj.detourMeters,
                    routeProgressMeters = proj.progressMeters
                )
            } else {
                null
            }
        }.sortedWith(
            compareBy<AlongRouteCandidate> { it.aheadDistanceMeters.coerceAtLeast(0.0) }
                .thenBy { it.detourMeters }
        )

        val deduped = mutableListOf<AlongRouteCandidate>()
        for (candidate in projected) {
            val duplicate = deduped.any { existing ->
                existing.title.equals(candidate.title, ignoreCase = true) ||
                    (existing.category == candidate.category &&
                        GeoMath.haversineMeters(
                            LatLon(existing.lat, existing.lon),
                            LatLon(candidate.lat, candidate.lon)
                        ) < 90.0)
            }
            if (!duplicate) {
                deduped += candidate
            }
        }
        return deduped
    }

    private fun projectOntoPolyline(
        point: LatLon,
        polyline: List<LatLon>,
        cumDist: DoubleArray
    ): RouteProjection {
        var bestDetour = Double.MAX_VALUE
        var bestProgress = 0.0

        for (i in 0 until polyline.lastIndex) {
            val a = polyline[i]
            val b = polyline[i + 1]
            val (px, py) = GeoMath.toLocalMeters(point, a.lat, a.lon)
            val (bx, by) = GeoMath.toLocalMeters(b, a.lat, a.lon)
            val lenSq = bx * bx + by * by
            val rawT = if (lenSq <= 0.001f) 0f else (px * bx + py * by) / lenSq
            val clampedT = rawT.coerceIn(0f, 1f)
            val projX = clampedT * bx
            val projY = clampedT * by
            val detour = hypot((px - projX).toDouble(), (py - projY).toDouble())
            if (detour < bestDetour) {
                bestDetour = detour
                val segLen = cumDist[i + 1] - cumDist[i]
                bestProgress = if (i == 0 && rawT < 0f) {
                    rawT * segLen
                } else {
                    cumDist[i] + clampedT * segLen
                }
            }
        }
        return RouteProjection(progressMeters = bestProgress, detourMeters = bestDetour)
    }
}
