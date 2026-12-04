package com.example.map

enum class RoadClass(
    val widthMeters: Float,
    val defaultSpeedLimitKmh: Int,
    val allowsBus: Boolean,
    val allowsCar: Boolean,
    val allowsMotor: Boolean
) {
    HIGHWAY(17f, 80, allowsBus = true, allowsCar = true, allowsMotor = true),
    ARTERIAL(12f, 60, allowsBus = true, allowsCar = true, allowsMotor = true),
    LOCAL(8f, 40, allowsBus = false, allowsCar = true, allowsMotor = true),
    ALLEY(4.2f, 35, allowsBus = false, allowsCar = false, allowsMotor = true)
}

enum class LandZoneType {
    PARK,
    WATER
}

enum class PoiCategory(val label: String) {
    LANDMARK("Landmark"),
    FUEL("SPBU"),
    MALL("Belanja"),
    STATION("Stasiun"),
    HOSPITAL("Rumah Sakit"),
    PARKING("Parkir"),
    FOOD("Kuliner"),
    MOSQUE("Masjid"),
    HOME_WORK("Favorit")
}

enum class HazardType(val label: String, val speakPhrase: String) {
    TRAFFIC("Macet", "Kemacetan di depan"),
    POLICE("Polisi", "Ada petugas polisi di depan"),
    ACCIDENT("Kecelakaan", "Hati-hati kecelakaan di depan"),
    ROADWORK("Perbaikan", "Ada perbaikan jalan di depan"),
    POTHOLE("Jalan Rusak", "Waspada jalan berlubang di depan"),
    CAMERA("Kamera ETLE", "Area kamera tilang elektronik")
}

enum class VehicleAvatar(
    val title: String,
    val shortLabel: String,
    val routeNote: String
) {
    BUS("Bus Oranye", "Bus", "Tol & arteri lebar • bebas gang sempit (opsi bebas tol tersedia)"),
    CAR("3D Mobil", "Mobil", "Tol, arteri & jalan kota • tidak masuk gang motor"),
    MOTOR("3D Motor", "Motor", "Otomatis bebas tol & layang mobil • akses gang pintas motor"),
    ARROW("Panah 3D", "Panah", "Panah oranye bersinar • ikuti akses jalur mobil")
}

enum class ManeuverType {
    START,
    STRAIGHT,
    SLIGHT_LEFT,
    LEFT,
    SHARP_LEFT,
    SLIGHT_RIGHT,
    RIGHT,
    SHARP_RIGHT,
    ROUNDABOUT,
    ARRIVE
}

data class MapNode(
    val id: String,
    val lat: Double,
    val lon: Double
)

internal val TOLL_OR_FLYOVER_ROAD_REGEX =
    Regex("""(?i)\b(jalan\s+tol|tol|jlnt|jalan\s+layang|flyover|motorway)\b""")

data class MapEdge(
    val id: String,
    val fromId: String,
    val toId: String,
    val roadName: String,
    val roadClass: RoadClass,
    val speedLimitKmh: Int = roadClass.defaultSpeedLimitKmh,
    val isOneWay: Boolean = false,
    val allowsBus: Boolean = roadClass.allowsBus,
    val allowsCar: Boolean = roadClass.allowsCar,
    val allowsMotor: Boolean = roadClass.allowsMotor,
    val isTollRoad: Boolean = false
) {
    fun isTollOrFlyoverEdge(): Boolean = isTollRoad || TOLL_OR_FLYOVER_ROAD_REGEX.containsMatchIn(roadName)

    fun isPassableBy(avatar: VehicleAvatar, avoidTolls: Boolean = false): Boolean {
        val basePassable = when (avatar) {
            VehicleAvatar.BUS -> allowsBus
            VehicleAvatar.CAR, VehicleAvatar.ARROW -> allowsCar
            VehicleAvatar.MOTOR -> allowsMotor
        }
        if (!basePassable) return false
        if ((avatar == VehicleAvatar.MOTOR || avoidTolls) && isTollOrFlyoverEdge()) {
            return false
        }
        return true
    }
}

data class BuildingFootprint3D(
    val id: String,
    val name: String?,
    val polygon: List<LatLon>,
    val heightMeters: Float,
    val isLandmark: Boolean = false
) {
    val centroid: LatLon by lazy {
        val latAvg = polygon.sumOf { it.lat } / polygon.size.coerceAtLeast(1)
        val lonAvg = polygon.sumOf { it.lon } / polygon.size.coerceAtLeast(1)
        LatLon(latAvg, lonAvg)
    }
}

data class LandZone(
    val id: String,
    val name: String,
    val type: LandZoneType,
    val polygon: List<LatLon>
)

data class OfflinePoi(
    val id: String,
    val name: String,
    val category: PoiCategory,
    val address: String,
    val lat: Double,
    val lon: Double,
    val regionId: String
)

data class OfflineCityVectorPack(
    val regionId: String,
    val name: String,
    val subtitle: String,
    val center: LatLon,
    val sizeMb: Int,
    val nodes: List<MapNode>,
    val edges: List<MapEdge>,
    val buildings: List<BuildingFootprint3D>,
    val landZones: List<LandZone>,
    val pois: List<OfflinePoi>,
    val defaultStartNodeId: String,
    val isProceduralFallback: Boolean = false
) {
    val nodeMap: Map<String, MapNode> by lazy { nodes.associateBy { it.id } }
}

data class RouteStep(
    val nodeIndex: Int,
    val lat: Double,
    val lon: Double,
    val maneuver: ManeuverType,
    val roadName: String,
    val distanceToNextMeters: Double,
    val speedLimitKmh: Int,
    val instruction: String
)

data class RouteStopEta(
    val stopOrder: Int,
    val name: String,
    val address: String,
    val latLon: LatLon,
    val isFinalDestination: Boolean,
    val legDistanceMeters: Double,
    val legDurationSeconds: Int,
    val cumulativeDistanceMeters: Double,
    val cumulativeDurationSeconds: Int
)

data class RouteHazardSummary(
    val hazardId: String,
    val type: HazardType,
    val title: String,
    val roadName: String,
    val lat: Double,
    val lon: Double,
    val distanceAlongRouteMeters: Double,
    val distanceFromRouteMeters: Double,
    val upvotes: Int
)

data class ComputedRoute(
    val id: String,
    val label: String,
    val destinationName: String,
    val destinationAddress: String,
    val polyline: List<LatLon>,
    val steps: List<RouteStep>,
    val totalDistanceMeters: Double,
    val estimatedDurationSeconds: Int,
    val avoidsHazardCount: Int,
    val isAlternate: Boolean = false,
    val accessSummary: String = "Jalur Mobil",
    val usesAlleyShortcut: Boolean = false,
    val usesTollRoad: Boolean = false,
    val tollRoadNames: List<String> = emptyList(),
    val stopEtas: List<RouteStopEta> = emptyList(),
    val routeHazards: List<RouteHazardSummary> = emptyList()
)

data class WaypointStop(
    val id: String,
    val name: String,
    val address: String,
    val latLon: LatLon
)

data class SummarizedRouteStep(
    val step: RouteStep,
    val sourceStepStartIndex: Int,
    val sourceStepEndIndex: Int,
    val aggregatedDistanceMeters: Double
)

fun summarizeRouteManeuverSteps(steps: List<RouteStep>): List<SummarizedRouteStep> {
    if (steps.isEmpty()) return emptyList()
    val anchors = mutableListOf<Int>()
    for (i in steps.indices) {
        val m = steps[i].maneuver
        if (i == 0 || i == steps.lastIndex || m != ManeuverType.STRAIGHT) {
            anchors.add(i)
        }
    }
    return anchors.mapIndexed { pos, anchorIdx ->
        val nextAnchorIdx = anchors.getOrNull(pos + 1) ?: steps.lastIndex
        val endIdx = if (pos == anchors.lastIndex) anchorIdx else (nextAnchorIdx - 1).coerceAtLeast(anchorIdx)
        val aggDist = if (pos == anchors.lastIndex) {
            0.0
        } else {
            var sum = 0.0
            for (j in anchorIdx until nextAnchorIdx) {
                sum += steps[j].distanceToNextMeters
            }
            sum
        }
        SummarizedRouteStep(
            step = steps[anchorIdx],
            sourceStepStartIndex = anchorIdx,
            sourceStepEndIndex = endIdx,
            aggregatedDistanceMeters = aggDist
        )
    }
}

fun countSummarizedRouteSteps(steps: List<RouteStep>): Int {
    if (steps.isEmpty()) return 0
    var count = 0
    for (i in steps.indices) {
        if (i == 0 || i == steps.lastIndex || steps[i].maneuver != ManeuverType.STRAIGHT) {
            count++
        }
    }
    return count
}
