package com.example.map

import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import com.example.data.local.HazardReportEntity
import com.squareup.moshi.Json
import com.squareup.moshi.JsonClass
import com.squareup.moshi.Moshi
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import retrofit2.Retrofit
import retrofit2.converter.moshi.MoshiConverterFactory
import retrofit2.http.GET
import retrofit2.http.Path
import retrofit2.http.Query
import java.util.Locale
import java.util.concurrent.TimeUnit
import kotlin.math.roundToInt

@JsonClass(generateAdapter = true)
data class OsrmRouteResponse(
    @Json(name = "code") val code: String,
    @Json(name = "routes") val routes: List<OsrmRouteDto> = emptyList()
)

@JsonClass(generateAdapter = true)
data class OsrmRouteDto(
    @Json(name = "distance") val distance: Double,
    @Json(name = "duration") val duration: Double,
    @Json(name = "geometry") val geometry: OsrmGeometryDto? = null,
    @Json(name = "legs") val legs: List<OsrmLegDto> = emptyList()
)

@JsonClass(generateAdapter = true)
data class OsrmGeometryDto(
    @Json(name = "coordinates") val coordinates: List<List<Double>> = emptyList()
)

@JsonClass(generateAdapter = true)
data class OsrmLegDto(
    @Json(name = "distance") val distance: Double,
    @Json(name = "duration") val duration: Double,
    @Json(name = "steps") val steps: List<OsrmStepDto> = emptyList()
)

@JsonClass(generateAdapter = true)
data class OsrmStepDto(
    @Json(name = "distance") val distance: Double,
    @Json(name = "duration") val duration: Double,
    @Json(name = "name") val name: String = "",
    @Json(name = "ref") val ref: String? = null,
    @Json(name = "maneuver") val maneuver: OsrmManeuverDto,
    @Json(name = "geometry") val geometry: OsrmGeometryDto? = null
)

@JsonClass(generateAdapter = true)
data class OsrmManeuverDto(
    @Json(name = "type") val type: String = "turn",
    @Json(name = "modifier") val modifier: String? = null,
    @Json(name = "location") val location: List<Double> = emptyList(),
    @Json(name = "exit") val exit: Int? = null
)

private interface OsrmApiService {
    @GET("route/v1/{profile}/{coordinates}")
    suspend fun getRoutes(
        @Path("profile") profile: String,
        @Path("coordinates") coordinates: String,
        @Query("steps") steps: Boolean = true,
        @Query("geometries") geometries: String = "geojson",
        @Query("overview") overview: String = "full",
        @Query("alternatives") alternatives: Boolean = true,
        @Query("exclude") exclude: String? = null
    ): OsrmRouteResponse
}

internal fun detectTollRoadNamesFromSteps(legs: List<OsrmLegDto>): List<String> = legs
    .asSequence()
    .flatMap { it.steps.asSequence() }
    .mapNotNull { step ->
        val candidate = listOfNotNull(
            step.name.trim().takeIf { it.isNotEmpty() },
            step.ref?.trim()?.takeIf { it.isNotEmpty() }
        ).joinToString(" ")
        candidate.takeIf { it.isNotEmpty() && TOLL_OR_FLYOVER_ROAD_REGEX.containsMatchIn(it) }
    }
    .distinct()
    .toList()

internal data class OsrmRawNode(
    val point: LatLon,
    val step: OsrmStepDto,
    val isStepStart: Boolean
)

internal fun buildDedupedOsrmRouteNodes(
    legs: List<OsrmLegDto>,
    minSpacingMeters: Double = 1.5
): List<OsrmRawNode> {
    val rawNodes = mutableListOf<OsrmRawNode>()

    fun pushNode(pt: LatLon, step: OsrmStepDto, isStepStart: Boolean) {
        val last = rawNodes.lastOrNull()
        if (last == null || GeoMath.haversineMeters(last.point, pt) >= minSpacingMeters) {
            rawNodes.add(OsrmRawNode(pt, step, isStepStart))
        } else if (isStepStart && rawNodes.size > 1) {
            // Replace the previous step's terminal vertex with this step's maneuver vertex
            // so turns land directly on the intersection without creating a 0m duplicate segment.
            rawNodes[rawNodes.lastIndex] = OsrmRawNode(last.point, step, isStepStart = true)
        }
    }

    legs.forEach { leg ->
        leg.steps.forEach { step ->
            val coords = step.geometry?.coordinates.orEmpty()
            if (coords.isEmpty()) {
                val loc = step.maneuver.location
                if (loc.size >= 2) {
                    pushNode(LatLon(loc[1], loc[0]), step, isStepStart = true)
                }
            } else {
                coords.forEachIndexed { cIdx, pair ->
                    if (pair.size >= 2) {
                        val pt = LatLon(pair[1], pair[0])
                        pushNode(pt, step, isStepStart = cIdx == 0)
                    }
                }
            }
        }
    }
    return rawNodes
}

class OsrmRoutingRepository(private val context: Context) {

    private val rateLimiter = RequestRateLimiter(MapServiceEndpoints.OSRM_MIN_INTERVAL_MS)
    private val routeCache = object : LinkedHashMap<String, Pair<Long, List<ComputedRoute>>>(16, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, Pair<Long, List<ComputedRoute>>>?): Boolean = size > 16
    }

    private val okHttpClient: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .addInterceptor { chain ->
                val req = chain.request().newBuilder()
                    .header("User-Agent", MapServiceEndpoints.USER_AGENT)
                    .header("Accept", "application/json")
                    .build()
                chain.proceed(req)
            }
            .connectTimeout(8, TimeUnit.SECONDS)
            .readTimeout(10, TimeUnit.SECONDS)
            .build()
    }

    private val moshi: Moshi by lazy { Moshi.Builder().build() }

    private val primaryApi: OsrmApiService by lazy {
        Retrofit.Builder()
            .baseUrl(MapServiceEndpoints.ROUTING_PRIMARY_BASE_URL)
            .client(okHttpClient)
            .addConverterFactory(MoshiConverterFactory.create(moshi))
            .build()
            .create(OsrmApiService::class.java)
    }

    private val backupApi: OsrmApiService by lazy {
        Retrofit.Builder()
            .baseUrl(MapServiceEndpoints.ROUTING_BACKUP_BASE_URL)
            .client(okHttpClient)
            .addConverterFactory(MoshiConverterFactory.create(moshi))
            .build()
            .create(OsrmApiService::class.java)
    }

    fun isNetworkAvailable(): Boolean {
        val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
            ?: return false
        val network = cm.activeNetwork ?: return false
        val caps = cm.getNetworkCapabilities(network) ?: return false
        return caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
    }

    suspend fun findMultiStopRoutes(
        origin: LatLon,
        waypoints: List<WaypointStop>,
        destination: LatLon,
        destinationName: String,
        destinationAddress: String,
        hazards: List<HazardReportEntity>,
        vehicleAvatar: VehicleAvatar,
        avoidTolls: Boolean = false
    ): List<ComputedRoute> = withContext(Dispatchers.IO) {
        if (!isNetworkAvailable()) return@withContext emptyList()

        val allStops = buildList {
            add(origin)
            waypoints.forEach { add(it.latLon) }
            add(destination)
        }
        val coordsParam = allStops.joinToString(";") { pt ->
            String.format(Locale.US, "%.6f,%.6f", pt.lon, pt.lat)
        }
        val requestAlternatives = waypoints.isEmpty()
        val effectiveAvoidTolls = avoidTolls || vehicleAvatar == VehicleAvatar.MOTOR
        val cacheKey = "$coordsParam|$effectiveAvoidTolls|${vehicleAvatar.name}"
        val now = System.currentTimeMillis()
        synchronized(routeCache) {
            val cached = routeCache[cacheKey]
            if (cached != null && now - cached.first < 90_000L) {
                return@withContext cached.second
            }
        }

        suspend fun queryOsrmWithExclude(excludeParam: String?): OsrmRouteResponse? {
            rateLimiter.awaitTurn()
            val primaryResp = runCatching {
                primaryApi.getRoutes(
                    profile = "driving",
                    coordinates = coordsParam,
                    alternatives = requestAlternatives,
                    exclude = excludeParam
                )
            }.getOrNull()?.takeIf { it.code.equals("Ok", ignoreCase = true) && it.routes.isNotEmpty() }

            return primaryResp ?: runCatching {
                rateLimiter.awaitTurn()
                backupApi.getRoutes(
                    profile = "driving",
                    coordinates = coordsParam,
                    alternatives = requestAlternatives,
                    exclude = excludeParam
                )
            }.getOrNull()?.takeIf { it.code.equals("Ok", ignoreCase = true) && it.routes.isNotEmpty() }
        }

        val response = if (effectiveAvoidTolls) {
            queryOsrmWithExclude("toll")
                ?: queryOsrmWithExclude("motorway")
                ?: queryOsrmWithExclude(null)
        } else {
            queryOsrmWithExclude(null)
        } ?: return@withContext emptyList()

        val converted = response.routes.take(3).mapIndexedNotNull { idx, dto ->
            convertOsrmRoute(
                dto = dto,
                index = idx,
                waypoints = waypoints,
                destinationName = destinationName,
                destinationAddress = destinationAddress,
                hazards = hazards,
                vehicleAvatar = vehicleAvatar,
                effectiveAvoidTolls = effectiveAvoidTolls
            )
        }

        val finalRoutes = if (effectiveAvoidTolls) {
            converted.sortedBy { it.usesTollRoad }.take(2)
        } else {
            converted.take(2)
        }
        if (finalRoutes.isNotEmpty()) {
            synchronized(routeCache) {
                routeCache[cacheKey] = System.currentTimeMillis() to finalRoutes
            }
        }
        finalRoutes
    }

    private fun convertOsrmRoute(
        dto: OsrmRouteDto,
        index: Int,
        waypoints: List<WaypointStop>,
        destinationName: String,
        destinationAddress: String,
        hazards: List<HazardReportEntity>,
        vehicleAvatar: VehicleAvatar,
        effectiveAvoidTolls: Boolean
    ): ComputedRoute? {
        val legs = dto.legs
        val rawNodes = buildDedupedOsrmRouteNodes(legs)

        if (rawNodes.size < 2) {
            val fallbackCoords = dto.geometry?.coordinates.orEmpty()
                .filter { it.size >= 2 }
                .map { LatLon(it[1], it[0]) }
            if (fallbackCoords.size < 2) return null
            val totalDist = fallbackCoords.zipWithNext { a, b -> GeoMath.haversineMeters(a, b) }.sum()
            val steps = fallbackCoords.mapIndexed { i, pt ->
                val distNext = if (i < fallbackCoords.lastIndex) GeoMath.haversineMeters(pt, fallbackCoords[i + 1]) else 0.0
                RouteStep(
                    nodeIndex = i,
                    lat = pt.lat,
                    lon = pt.lon,
                    maneuver = when (i) {
                        0 -> ManeuverType.START
                        fallbackCoords.lastIndex -> ManeuverType.ARRIVE
                        else -> ManeuverType.STRAIGHT
                    },
                    roadName = destinationName,
                    distanceToNextMeters = distNext,
                    speedLimitKmh = 50,
                    instruction = if (i == fallbackCoords.lastIndex) "Tiba di $destinationName" else "Ikuti rute OSM"
                )
            }
            val tollNames = detectTollRoadNamesFromSteps(legs)
            val usesToll = tollNames.isNotEmpty()
            return ComputedRoute(
                id = "osrm_$index",
                label = if (index == 0) "Rute OSM Terbaik" else "Alternatif OSM",
                destinationName = destinationName,
                destinationAddress = destinationAddress,
                polyline = fallbackCoords,
                steps = steps,
                totalDistanceMeters = totalDist,
                estimatedDurationSeconds = dto.duration.roundToInt().coerceAtLeast(30),
                avoidsHazardCount = 0,
                isAlternate = index > 0,
                accessSummary = buildOsrmAccessSummary(vehicleAvatar, effectiveAvoidTolls, usesToll),
                usesTollRoad = usesToll,
                tollRoadNames = tollNames
            )
        }

        val polyline = rawNodes.map { it.point }
        val steps = rawNodes.mapIndexed { i, (pt, osrmStep, isStepStart) ->
            val distNext = if (i < polyline.lastIndex) {
                GeoMath.haversineMeters(pt, polyline[i + 1])
            } else 0.0

            val roadName = formatRoadName(osrmStep.name, osrmStep.ref, destinationName)
            val isLast = i == rawNodes.lastIndex
            val maneuver = when {
                i == 0 -> ManeuverType.START
                isLast -> ManeuverType.ARRIVE
                isStepStart -> mapOsrmManeuver(osrmStep.maneuver)
                else -> ManeuverType.STRAIGHT
            }
            val estSpeed = if (osrmStep.duration > 1.0) {
                ((osrmStep.distance / osrmStep.duration) * 3.6).roundToInt().coerceIn(30, 90)
            } else 50
            val instruction = buildIndonesianInstruction(
                maneuver = maneuver,
                roadName = roadName,
                destinationName = destinationName,
                exitNumber = osrmStep.maneuver.exit
            )
            RouteStep(
                nodeIndex = i,
                lat = pt.lat,
                lon = pt.lon,
                maneuver = maneuver,
                roadName = roadName,
                distanceToNextMeters = distNext,
                speedLimitKmh = estSpeed,
                instruction = instruction
            )
        }

        val totalDist = polyline.zipWithNext { a, b -> GeoMath.haversineMeters(a, b) }.sum()
        val durationFactor = when (vehicleAvatar) {
            VehicleAvatar.BUS -> 1.18
            VehicleAvatar.MOTOR -> 0.88
            VehicleAvatar.CAR, VehicleAvatar.ARROW -> 1.0
        }
        val totalDurationSec = (dto.duration * durationFactor).roundToInt().coerceAtLeast(30)

        var cumDist = 0.0
        var cumDur = 0
        val stopEtas = legs.mapIndexed { legIdx, leg ->
            val isFinal = legIdx == legs.lastIndex
            val legDur = (leg.duration * durationFactor).roundToInt().coerceAtLeast(15)
            cumDist += leg.distance
            cumDur += legDur
            val wp = waypoints.getOrNull(legIdx)
            val endPt = leg.steps.lastOrNull()?.maneuver?.location
                ?.takeIf { it.size >= 2 }
                ?.let { LatLon(it[1], it[0]) }
                ?: polyline.last()
            RouteStopEta(
                stopOrder = legIdx + 1,
                name = if (isFinal) destinationName else (wp?.name ?: "Singgah ${legIdx + 1}"),
                address = if (isFinal) destinationAddress else (wp?.address ?: ""),
                latLon = if (isFinal) polyline.last() else (wp?.latLon ?: endPt),
                isFinalDestination = isFinal,
                legDistanceMeters = leg.distance,
                legDurationSeconds = legDur,
                cumulativeDistanceMeters = cumDist,
                cumulativeDurationSeconds = cumDur
            )
        }

        val routeHazards = collectHazardsAlongPolyline(polyline, hazards)
        val tollNames = detectTollRoadNamesFromSteps(legs)
        val usesToll = tollNames.isNotEmpty()
        val label = when {
            index > 0 -> "Alternatif OSM"
            waypoints.isNotEmpty() -> "Rute OSM (${waypoints.size} Singgah)"
            else -> "Rute OSM Tercepat"
        }

        return ComputedRoute(
            id = "osrm_${index}_${polyline.size}",
            label = label,
            destinationName = destinationName,
            destinationAddress = destinationAddress,
            polyline = polyline,
            steps = steps,
            totalDistanceMeters = totalDist,
            estimatedDurationSeconds = totalDurationSec,
            avoidsHazardCount = 0,
            isAlternate = index > 0,
            accessSummary = buildOsrmAccessSummary(vehicleAvatar, effectiveAvoidTolls, usesToll),
            usesAlleyShortcut = false,
            usesTollRoad = usesToll,
            tollRoadNames = tollNames,
            stopEtas = stopEtas,
            routeHazards = routeHazards
        )
    }

    private fun buildOsrmAccessSummary(
        vehicleAvatar: VehicleAvatar,
        effectiveAvoidTolls: Boolean,
        usesToll: Boolean
    ): String = when {
        vehicleAvatar == VehicleAvatar.MOTOR && !usesToll -> "Bebas Tol (Motor) • OSM"
        vehicleAvatar == VehicleAvatar.MOTOR && usesToll -> "Melalui Tol (Alternatif) • OSM"
        usesToll -> "${vehicleAvatar.shortLabel} • Via Jalan Tol • OSM"
        effectiveAvoidTolls -> "${vehicleAvatar.shortLabel} • Bebas Tol • OSM"
        else -> "${vehicleAvatar.shortLabel} • OpenStreetMap"
    }

    private fun collectHazardsAlongPolyline(
        polyline: List<LatLon>,
        hazards: List<HazardReportEntity>
    ): List<RouteHazardSummary> {
        if (polyline.size < 2 || hazards.isEmpty()) return emptyList()
        val cumDists = DoubleArray(polyline.size)
        for (i in 1 until polyline.size) {
            cumDists[i] = cumDists[i - 1] + GeoMath.haversineMeters(polyline[i - 1], polyline[i])
        }
        return hazards.mapNotNull { hz ->
            val hzType = HazardType.entries.firstOrNull { it.name == hz.type } ?: return@mapNotNull null
            val pt = LatLon(hz.lat, hz.lon)
            var bestDistFromRoute = Double.MAX_VALUE
            var bestAlong = 0.0
            for (i in 0 until polyline.lastIndex) {
                val d = GeoMath.pointToSegmentDistanceMeters(pt, polyline[i], polyline[i + 1])
                if (d < bestDistFromRoute) {
                    bestDistFromRoute = d
                    bestAlong = cumDists[i] + GeoMath.haversineMeters(polyline[i], pt)
                }
            }
            if (bestDistFromRoute <= 95.0) {
                RouteHazardSummary(
                    hazardId = hz.id,
                    type = hzType,
                    title = hz.title,
                    roadName = hz.roadName,
                    lat = hz.lat,
                    lon = hz.lon,
                    distanceAlongRouteMeters = bestAlong,
                    distanceFromRouteMeters = bestDistFromRoute,
                    upvotes = hz.upvotes
                )
            } else null
        }.sortedBy { it.distanceAlongRouteMeters }
    }

    private fun formatRoadName(rawName: String, ref: String?, fallback: String): String {
        val cleaned = rawName.trim()
        return when {
            cleaned.isNotEmpty() && !ref.isNullOrBlank() -> "$cleaned ($ref)"
            cleaned.isNotEmpty() -> cleaned
            !ref.isNullOrBlank() -> ref
            else -> "Jalan Lokal"
        }
    }

    private fun mapOsrmManeuver(maneuver: OsrmManeuverDto): ManeuverType {
        val type = maneuver.type.lowercase(Locale.ROOT)
        val mod = maneuver.modifier?.lowercase(Locale.ROOT).orEmpty()
        return when (type) {
            "depart" -> ManeuverType.START
            "arrive" -> ManeuverType.ARRIVE
            "roundabout", "rotary", "roundabout turn", "exit roundabout", "exit rotary" -> ManeuverType.ROUNDABOUT
            else -> when (mod) {
                "sharp left" -> ManeuverType.SHARP_LEFT
                "left", "uturn" -> ManeuverType.LEFT
                "slight left" -> ManeuverType.SLIGHT_LEFT
                "sharp right" -> ManeuverType.SHARP_RIGHT
                "right" -> ManeuverType.RIGHT
                "slight right" -> ManeuverType.SLIGHT_RIGHT
                else -> ManeuverType.STRAIGHT
            }
        }
    }

    private fun buildIndonesianInstruction(
        maneuver: ManeuverType,
        roadName: String,
        destinationName: String,
        exitNumber: Int?
    ): String = when (maneuver) {
        ManeuverType.START -> "Mulai perjalanan di $roadName"
        ManeuverType.STRAIGHT -> "Lurus terus ikuti $roadName"
        ManeuverType.SLIGHT_LEFT -> "Ambil lajur kiri ke $roadName"
        ManeuverType.LEFT -> "Belok kiri ke $roadName"
        ManeuverType.SHARP_LEFT -> "Belok tajam kiri ke $roadName"
        ManeuverType.SLIGHT_RIGHT -> "Ambil lajur kanan ke $roadName"
        ManeuverType.RIGHT -> "Belok kanan ke $roadName"
        ManeuverType.SHARP_RIGHT -> "Belok tajam kanan ke $roadName"
        ManeuverType.ROUNDABOUT -> if (exitNumber != null) {
            "Masuk bundaran, keluar pintu ke-$exitNumber menuju $roadName"
        } else {
            "Masuk bundaran menuju $roadName"
        }
        ManeuverType.ARRIVE -> "Tiba di $destinationName"
    }
}
