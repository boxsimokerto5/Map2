package com.example.map

import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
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
import java.util.concurrent.TimeUnit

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
        @Header("User-Agent") userAgent: String = "VeloWayIndonesiaNav/1.0",
        @Query("q") query: String,
        @Query("format") format: String = "jsonv2",
        @Query("addressdetails") addressDetails: Int = 1,
        @Query("countrycodes") countryCodes: String = "id",
        @Query("accept-language") acceptLanguage: String = "id",
        @Query("limit") limit: Int = 8
    ): List<NominatimPlaceDto>
}

class HybridAddressSearchRepository(private val context: Context) {

    private val api: NominatimApiService by lazy {
        val okHttp = OkHttpClient.Builder()
            .connectTimeout(6, TimeUnit.SECONDS)
            .readTimeout(7, TimeUnit.SECONDS)
            .build()
        val moshi = Moshi.Builder().build()
        Retrofit.Builder()
            .baseUrl("https://nominatim.openstreetmap.org/")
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

        return@withContext try {
            val dtos = api.searchAddresses(query = normalizedQuery)
            dtos.mapNotNull { dto ->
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
}
