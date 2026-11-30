package com.example.map

import com.example.data.local.HazardReportEntity
import java.util.PriorityQueue
import kotlin.math.roundToInt

object OfflineRouter {

    private data class AdjEdge(
        val edge: MapEdge,
        val toNode: MapNode,
        val distanceMeters: Double
    )

    private data class OpenNode(
        val nodeId: String,
        val fScore: Double
    ) : Comparable<OpenNode> {
        override fun compareTo(other: OpenNode): Int = fScore.compareTo(other.fScore)
    }

    fun findNearestNode(
        pack: OfflineCityVectorPack,
        target: LatLon,
        vehicleAvatar: VehicleAvatar = VehicleAvatar.CAR
    ): MapNode? {
        val eligibleIds = pack.edges
            .asSequence()
            .filter { it.isPassableBy(vehicleAvatar) }
            .flatMap { sequenceOf(it.fromId, it.toId) }
            .toHashSet()
        return pack.nodes
            .filter { it.id in eligibleIds }
            .minByOrNull { GeoMath.haversineMeters(target, LatLon(it.lat, it.lon)) }
            ?: pack.nodes.minByOrNull { GeoMath.haversineMeters(target, LatLon(it.lat, it.lon)) }
    }

    fun findRoutes(
        pack: OfflineCityVectorPack,
        origin: LatLon,
        destination: LatLon,
        destinationName: String,
        destinationAddress: String,
        hazards: List<HazardReportEntity>,
        avoidHazards: Boolean,
        vehicleAvatar: VehicleAvatar = VehicleAvatar.CAR
    ): List<ComputedRoute> {
        val adj = buildAdjacency(pack, vehicleAvatar)
        val routableNodes = pack.nodes.filter { adj[it.id]?.isNotEmpty() == true }
        if (routableNodes.isEmpty()) return emptyList()

        val startNode = routableNodes.minByOrNull { GeoMath.haversineMeters(origin, LatLon(it.lat, it.lon)) }
            ?: return emptyList()
        val endNode = routableNodes.minByOrNull { GeoMath.haversineMeters(destination, LatLon(it.lat, it.lon)) }
            ?: return emptyList()

        if (startNode.id == endNode.id) {
            val directDist = GeoMath.haversineMeters(origin, destination)
            if (directDist < 25.0) return emptyList()
            val roadName = pack.edges.firstOrNull {
                it.isPassableBy(vehicleAvatar) && (it.fromId == startNode.id || it.toId == startNode.id)
            }?.roadName ?: "Jalan Utama"
            val duration = (directDist / 8.0).roundToInt().coerceAtLeast(15)
            return listOf(
                ComputedRoute(
                    id = "route_direct",
                    label = "Rute Langsung",
                    destinationName = destinationName,
                    destinationAddress = destinationAddress,
                    polyline = listOf(origin, destination),
                    steps = listOf(
                        RouteStep(0, origin.lat, origin.lon, ManeuverType.START, roadName, directDist, 40, "Menuju $destinationName melalui $roadName"),
                        RouteStep(1, destination.lat, destination.lon, ManeuverType.ARRIVE, roadName, 0.0, 40, "Anda telah tiba di $destinationName")
                    ),
                    totalDistanceMeters = directDist,
                    estimatedDurationSeconds = duration,
                    avoidsHazardCount = 0,
                    accessSummary = accessSummaryFor(vehicleAvatar, usesAlley = false),
                    usesAlleyShortcut = false
                )
            )
        }

        val primary = computeAStarRoute(
            id = "route_primary",
            label = "Rute Tercepat",
            pack = pack,
            adj = adj,
            startNode = startNode,
            endNode = endNode,
            origin = origin,
            destination = destination,
            destinationName = destinationName,
            destinationAddress = destinationAddress,
            hazards = hazards,
            avoidHazards = avoidHazards,
            vehicleAvatar = vehicleAvatar,
            penalizedEdgeIds = emptySet(),
            isAlternate = false
        ) ?: return emptyList()

        // Attempt an alternate route by penalizing the middle edges of primary
        val midEdges = primary.steps
            .drop(1)
            .dropLast(1)
            .mapNotNull { step ->
                pack.edges.firstOrNull { it.roadName == step.roadName }?.id
            }
            .toSet()

        val alternate = if (midEdges.isNotEmpty()) {
            computeAStarRoute(
                id = "route_alt",
                label = "Jalur Alternatif",
                pack = pack,
                adj = adj,
                startNode = startNode,
                endNode = endNode,
                origin = origin,
                destination = destination,
                destinationName = destinationName,
                destinationAddress = destinationAddress,
                hazards = hazards,
                avoidHazards = avoidHazards,
                vehicleAvatar = vehicleAvatar,
                penalizedEdgeIds = midEdges,
                isAlternate = true
            )?.takeIf { candidate ->
                candidate.polyline != primary.polyline
            }
        } else null

        return listOfNotNull(primary, alternate)
    }

    private fun buildAdjacency(
        pack: OfflineCityVectorPack,
        vehicleAvatar: VehicleAvatar
    ): Map<String, List<AdjEdge>> {
        val map = mutableMapOf<String, MutableList<AdjEdge>>()
        val nodeMap = pack.nodeMap
        for (edge in pack.edges) {
            if (!edge.isPassableBy(vehicleAvatar)) continue
            val a = nodeMap[edge.fromId] ?: continue
            val b = nodeMap[edge.toId] ?: continue
            val dist = GeoMath.haversineMeters(LatLon(a.lat, a.lon), LatLon(b.lat, b.lon))
            map.getOrPut(a.id) { mutableListOf() }.add(AdjEdge(edge, b, dist))
            if (!edge.isOneWay) {
                map.getOrPut(b.id) { mutableListOf() }.add(AdjEdge(edge, a, dist))
            }
        }
        return map
    }

    private fun computeAStarRoute(
        id: String,
        label: String,
        pack: OfflineCityVectorPack,
        adj: Map<String, List<AdjEdge>>,
        startNode: MapNode,
        endNode: MapNode,
        origin: LatLon,
        destination: LatLon,
        destinationName: String,
        destinationAddress: String,
        hazards: List<HazardReportEntity>,
        avoidHazards: Boolean,
        vehicleAvatar: VehicleAvatar,
        penalizedEdgeIds: Set<String>,
        isAlternate: Boolean
    ): ComputedRoute? {
        val gScore = mutableMapOf(startNode.id to 0.0)
        val cameFromNode = mutableMapOf<String, String>()
        val cameFromEdge = mutableMapOf<String, MapEdge>()
        val openSet = PriorityQueue<OpenNode>()
        val closed = mutableSetOf<String>()

        val endLatLon = LatLon(endNode.lat, endNode.lon)
        openSet.add(OpenNode(startNode.id, GeoMath.haversineMeters(LatLon(startNode.lat, startNode.lon), endLatLon) / 22.0))

        while (openSet.isNotEmpty()) {
            val current = openSet.poll() ?: break
            if (current.nodeId == endNode.id) {
                return reconstructRoute(
                    id = id,
                    label = label,
                    pack = pack,
                    cameFromNode = cameFromNode,
                    cameFromEdge = cameFromEdge,
                    startNode = startNode,
                    endNode = endNode,
                    origin = origin,
                    destination = destination,
                    destinationName = destinationName,
                    destinationAddress = destinationAddress,
                    hazards = hazards,
                    vehicleAvatar = vehicleAvatar,
                    isAlternate = isAlternate
                )
            }
            if (!closed.add(current.nodeId)) continue

            val neighbors = adj[current.nodeId].orEmpty()
            for (next in neighbors) {
                if (next.toNode.id in closed) continue
                if (!next.edge.isPassableBy(vehicleAvatar)) continue
                val speedMps = (next.edge.speedLimitKmh * 0.72) / 3.6
                var travelSeconds = next.distanceMeters / speedMps.coerceAtLeast(4.0)

                travelSeconds *= when (vehicleAvatar) {
                    VehicleAvatar.BUS -> when (next.edge.roadClass) {
                        RoadClass.HIGHWAY -> 0.88
                        RoadClass.ARTERIAL -> 1.0
                        else -> 999.0
                    }
                    VehicleAvatar.MOTOR -> when (next.edge.roadClass) {
                        RoadClass.ALLEY -> 0.55
                        RoadClass.LOCAL -> 0.80
                        RoadClass.ARTERIAL, RoadClass.HIGHWAY -> 1.15
                    }
                    VehicleAvatar.CAR, VehicleAvatar.ARROW -> when (next.edge.roadClass) {
                        RoadClass.HIGHWAY -> 0.94
                        RoadClass.ARTERIAL -> 1.0
                        RoadClass.LOCAL -> 1.08
                        RoadClass.ALLEY -> 999.0
                    }
                }

                if (next.edge.id in penalizedEdgeIds) {
                    travelSeconds *= 2.4
                }

                if (avoidHazards) {
                    val fromNode = pack.nodeMap[current.nodeId]
                    if (fromNode != null) {
                        val nearbyHazard = hazards.any { hz ->
                            GeoMath.pointToSegmentDistanceMeters(
                                LatLon(hz.lat, hz.lon),
                                LatLon(fromNode.lat, fromNode.lon),
                                LatLon(next.toNode.lat, next.toNode.lon)
                            ) < 120.0
                        }
                        if (nearbyHazard) {
                            travelSeconds += 75.0
                        }
                    }
                }

                val tentativeG = (gScore[current.nodeId] ?: Double.MAX_VALUE) + travelSeconds
                if (tentativeG < (gScore[next.toNode.id] ?: Double.MAX_VALUE)) {
                    cameFromNode[next.toNode.id] = current.nodeId
                    cameFromEdge[next.toNode.id] = next.edge
                    gScore[next.toNode.id] = tentativeG
                    val h = GeoMath.haversineMeters(LatLon(next.toNode.lat, next.toNode.lon), endLatLon) / 22.0
                    openSet.add(OpenNode(next.toNode.id, tentativeG + h))
                }
            }
        }
        return null
    }

    private fun reconstructRoute(
        id: String,
        label: String,
        pack: OfflineCityVectorPack,
        cameFromNode: Map<String, String>,
        cameFromEdge: Map<String, MapEdge>,
        startNode: MapNode,
        endNode: MapNode,
        origin: LatLon,
        destination: LatLon,
        destinationName: String,
        destinationAddress: String,
        hazards: List<HazardReportEntity>,
        vehicleAvatar: VehicleAvatar,
        isAlternate: Boolean
    ): ComputedRoute {
        val nodeChain = mutableListOf<MapNode>()
        val edgeChain = mutableListOf<MapEdge>()
        var cursor: String? = endNode.id
        while (cursor != null) {
            pack.nodeMap[cursor]?.let { nodeChain.add(it) }
            val prev = cameFromNode[cursor]
            if (prev != null) {
                cameFromEdge[cursor]?.let { edgeChain.add(it) }
            }
            cursor = prev
        }
        nodeChain.reverse()
        edgeChain.reverse()

        val polyline = buildList {
            if (GeoMath.haversineMeters(origin, LatLon(startNode.lat, startNode.lon)) > 20.0) {
                add(origin)
            }
            nodeChain.forEach { add(LatLon(it.lat, it.lon)) }
            if (GeoMath.haversineMeters(LatLon(endNode.lat, endNode.lon), destination) > 20.0) {
                add(destination)
            }
        }

        var totalDistance = 0.0
        var totalDurationSec = 0.0
        var avoidedHazards = 0

        for (i in 0 until polyline.size - 1) {
            val segDist = GeoMath.haversineMeters(polyline[i], polyline[i + 1])
            totalDistance += segDist
            val edge = edgeChain.getOrNull(i)
            val speedKmh = (edge?.speedLimitKmh ?: 40) * 0.72
            totalDurationSec += segDist / (speedKmh / 3.6).coerceAtLeast(5.0)
        }

        hazards.forEach { hz ->
            val nearRoute = polyline.zipWithNext().any { (a, b) ->
                GeoMath.pointToSegmentDistanceMeters(LatLon(hz.lat, hz.lon), a, b) < 110.0
            }
            if (!nearRoute) avoidedHazards++
        }

        val steps = mutableListOf<RouteStep>()
        for (i in polyline.indices) {
            val pt = polyline[i]
            val edge = edgeChain.getOrNull(i) ?: edgeChain.lastOrNull()
            val roadName = edge?.roadName ?: "Jalan Lokal"
            val speedLimit = edge?.speedLimitKmh ?: 40
            val distToNext = if (i < polyline.size - 1) GeoMath.haversineMeters(pt, polyline[i + 1]) else 0.0

            val maneuver = when {
                i == 0 -> ManeuverType.START
                i == polyline.lastIndex -> ManeuverType.ARRIVE
                else -> {
                    val prevBearing = GeoMath.bearingDegrees(polyline[i - 1], pt)
                    val nextBearing = GeoMath.bearingDegrees(pt, polyline[i + 1])
                    val delta = GeoMath.shortestAngleDelta(prevBearing, nextBearing)
                    classifyTurn(delta)
                }
            }

            val instruction = when (maneuver) {
                ManeuverType.START -> "Mulai perjalanan menuju $roadName"
                ManeuverType.ARRIVE -> "Anda telah tiba di $destinationName"
                ManeuverType.STRAIGHT -> "Lurus terus ikuti $roadName"
                ManeuverType.SLIGHT_LEFT -> "Ambil kiri menuju $roadName"
                ManeuverType.LEFT -> "Belok kiri ke $roadName"
                ManeuverType.SHARP_LEFT -> "Belok tajam ke kiri ke $roadName"
                ManeuverType.SLIGHT_RIGHT -> "Ambil kanan menuju $roadName"
                ManeuverType.RIGHT -> "Belok kanan ke $roadName"
                ManeuverType.SHARP_RIGHT -> "Belok tajam ke kanan ke $roadName"
                ManeuverType.ROUNDABOUT -> "Masuk bundaran menuju $roadName"
            }

            steps += RouteStep(
                nodeIndex = i,
                lat = pt.lat,
                lon = pt.lon,
                maneuver = maneuver,
                roadName = roadName,
                distanceToNextMeters = distToNext,
                speedLimitKmh = speedLimit,
                instruction = instruction
            )
        }

        val usesAlleyShortcut = edgeChain.any { it.roadClass == RoadClass.ALLEY }
        return ComputedRoute(
            id = id,
            label = label,
            destinationName = destinationName,
            destinationAddress = destinationAddress,
            polyline = polyline,
            steps = steps,
            totalDistanceMeters = totalDistance,
            estimatedDurationSeconds = totalDurationSec.roundToInt().coerceAtLeast(30),
            avoidsHazardCount = avoidedHazards,
            isAlternate = isAlternate,
            accessSummary = accessSummaryFor(vehicleAvatar, usesAlleyShortcut),
            usesAlleyShortcut = usesAlleyShortcut
        )
    }

    private fun accessSummaryFor(avatar: VehicleAvatar, usesAlley: Boolean): String = when (avatar) {
        VehicleAvatar.BUS -> "Khusus Jalur Bus • Tol & Jalan Utama"
        VehicleAvatar.CAR, VehicleAvatar.ARROW -> "Jalur Mobil • Bebas Gang Sempit"
        VehicleAvatar.MOTOR -> if (usesAlley) {
            "Jalur Motor • Lewat Pintasan Gang"
        } else {
            "Jalur Motor • Semua Akses Jalan"
        }
    }

    private fun classifyTurn(deltaDeg: Float): ManeuverType = when {
        deltaDeg in -22f..22f -> ManeuverType.STRAIGHT
        deltaDeg in 22f..55f -> ManeuverType.SLIGHT_RIGHT
        deltaDeg in 55f..125f -> ManeuverType.RIGHT
        deltaDeg > 125f -> ManeuverType.SHARP_RIGHT
        deltaDeg in -55f..-22f -> ManeuverType.SLIGHT_LEFT
        deltaDeg in -125f..-55f -> ManeuverType.LEFT
        else -> ManeuverType.SHARP_LEFT
    }
}
