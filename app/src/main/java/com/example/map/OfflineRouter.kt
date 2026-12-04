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
        vehicleAvatar: VehicleAvatar = VehicleAvatar.CAR,
        avoidTolls: Boolean = false
    ): MapNode? {
        val effectiveAvoidTolls = avoidTolls || vehicleAvatar == VehicleAvatar.MOTOR
        val eligibleIds = pack.edges
            .asSequence()
            .filter { it.isPassableBy(vehicleAvatar, effectiveAvoidTolls) }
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
        vehicleAvatar: VehicleAvatar = VehicleAvatar.CAR,
        avoidTolls: Boolean = false
    ): List<ComputedRoute> {
        val effectiveAvoidTolls = avoidTolls || vehicleAvatar == VehicleAvatar.MOTOR
        var appliedAvoidTolls = effectiveAvoidTolls
        var adj = buildAdjacency(pack, vehicleAvatar, appliedAvoidTolls)
        var routableNodes = pack.nodes.filter { adj[it.id]?.isNotEmpty() == true }
        if (routableNodes.isEmpty() && appliedAvoidTolls) {
            appliedAvoidTolls = false
            adj = buildAdjacency(pack, vehicleAvatar, false)
            routableNodes = pack.nodes.filter { adj[it.id]?.isNotEmpty() == true }
        }
        if (routableNodes.isEmpty()) return emptyList()

        val startNode = routableNodes.minByOrNull { GeoMath.haversineMeters(origin, LatLon(it.lat, it.lon)) }
            ?: return emptyList()
        val endNode = routableNodes.minByOrNull { GeoMath.haversineMeters(destination, LatLon(it.lat, it.lon)) }
            ?: return emptyList()

        if (startNode.id == endNode.id) {
            val directDist = GeoMath.haversineMeters(origin, destination)
            if (directDist < 25.0) return emptyList()
            val roadName = pack.edges.firstOrNull {
                it.isPassableBy(vehicleAvatar, appliedAvoidTolls) && (it.fromId == startNode.id || it.toId == startNode.id)
            }?.roadName ?: "Jalan Utama"
            val duration = (directDist / 8.0).roundToInt().coerceAtLeast(15)
            val directPolyline = listOf(origin, destination)
            val directHazards = detectHazardsAlongPolyline(directPolyline, hazards)
            val avoidedDirect = (hazards.size - directHazards.size).coerceAtLeast(0)
            return listOf(
                ComputedRoute(
                    id = "route_direct",
                    label = "Rute Langsung",
                    destinationName = destinationName,
                    destinationAddress = destinationAddress,
                    polyline = directPolyline,
                    steps = listOf(
                        RouteStep(0, origin.lat, origin.lon, ManeuverType.START, roadName, directDist, 40, "Menuju $destinationName melalui $roadName"),
                        RouteStep(1, destination.lat, destination.lon, ManeuverType.ARRIVE, roadName, 0.0, 40, "Anda telah tiba di $destinationName")
                    ),
                    totalDistanceMeters = directDist,
                    estimatedDurationSeconds = duration,
                    avoidsHazardCount = avoidedDirect,
                    accessSummary = accessSummaryFor(vehicleAvatar, usesAlley = false, avoidTolls = appliedAvoidTolls, usesTollRoad = false),
                    usesAlleyShortcut = false,
                    usesTollRoad = false,
                    tollRoadNames = emptyList(),
                    stopEtas = listOf(
                        RouteStopEta(
                            stopOrder = 1,
                            name = destinationName,
                            address = destinationAddress,
                            latLon = destination,
                            isFinalDestination = true,
                            legDistanceMeters = directDist,
                            legDurationSeconds = duration,
                            cumulativeDistanceMeters = directDist,
                            cumulativeDurationSeconds = duration
                        )
                    ),
                    routeHazards = directHazards
                )
            )
        }

        var primary = computeAStarRoute(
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
            avoidTolls = appliedAvoidTolls,
            penalizedEdgeIds = emptySet(),
            isAlternate = false
        )
        if (primary == null && appliedAvoidTolls) {
            appliedAvoidTolls = false
            adj = buildAdjacency(pack, vehicleAvatar, false)
            val fallbackNodes = pack.nodes.filter { adj[it.id]?.isNotEmpty() == true }
            val fbStart = fallbackNodes.minByOrNull { GeoMath.haversineMeters(origin, LatLon(it.lat, it.lon)) } ?: startNode
            val fbEnd = fallbackNodes.minByOrNull { GeoMath.haversineMeters(destination, LatLon(it.lat, it.lon)) } ?: endNode
            primary = computeAStarRoute(
                id = "route_primary",
                label = "Rute Tercepat",
                pack = pack,
                adj = adj,
                startNode = fbStart,
                endNode = fbEnd,
                origin = origin,
                destination = destination,
                destinationName = destinationName,
                destinationAddress = destinationAddress,
                hazards = hazards,
                avoidHazards = avoidHazards,
                vehicleAvatar = vehicleAvatar,
                avoidTolls = false,
                penalizedEdgeIds = emptySet(),
                isAlternate = false
            )
        }
        val resolvedPrimary = primary ?: return emptyList()

        // Attempt an alternate route by penalizing the middle edges of primary
        val midEdges = resolvedPrimary.steps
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
                avoidTolls = appliedAvoidTolls,
                penalizedEdgeIds = midEdges,
                isAlternate = true
            )?.takeIf { candidate ->
                candidate.polyline != resolvedPrimary.polyline
            }
        } else null

        return listOfNotNull(resolvedPrimary, alternate)
    }

    fun findMultiStopRoutes(
        pack: OfflineCityVectorPack,
        origin: LatLon,
        waypoints: List<WaypointStop>,
        destination: LatLon,
        destinationName: String,
        destinationAddress: String,
        hazards: List<HazardReportEntity>,
        avoidHazards: Boolean,
        vehicleAvatar: VehicleAvatar = VehicleAvatar.CAR,
        avoidTolls: Boolean = false
    ): List<ComputedRoute> {
        if (waypoints.isEmpty()) {
            return findRoutes(
                pack = pack,
                origin = origin,
                destination = destination,
                destinationName = destinationName,
                destinationAddress = destinationAddress,
                hazards = hazards,
                avoidHazards = avoidHazards,
                vehicleAvatar = vehicleAvatar,
                avoidTolls = avoidTolls
            )
        }

        val points = listOf(origin) + waypoints.map { it.latLon } + listOf(destination)
        val targetNames = waypoints.map { it.name } + listOf(destinationName)
        val targetAddresses = waypoints.map { it.address } + listOf(destinationAddress)

        val legOptions = mutableListOf<List<ComputedRoute>>()
        for (i in 0 until points.lastIndex) {
            val legRoutes = findRoutes(
                pack = pack,
                origin = points[i],
                destination = points[i + 1],
                destinationName = targetNames[i],
                destinationAddress = targetAddresses[i],
                hazards = hazards,
                avoidHazards = avoidHazards,
                vehicleAvatar = vehicleAvatar,
                avoidTolls = avoidTolls
            )
            if (legRoutes.isEmpty()) return emptyList()
            legOptions += legRoutes
        }

        val primaryLegs = legOptions.map { it.first() }
        val primaryStitched = stitchRouteLegs(
            id = "route_multistop_primary",
            label = "Rute ${waypoints.size + 1} Pemberhentian",
            legRoutes = primaryLegs,
            waypoints = waypoints,
            destination = destination,
            destinationName = destinationName,
            destinationAddress = destinationAddress,
            hazards = hazards,
            isAlternate = false
        ) ?: return emptyList()

        // Build an alternate route if any leg offers an alternate path
        val altLegIdx = legOptions.indexOfFirst { it.size > 1 }
        val altStitched = if (altLegIdx >= 0) {
            val altLegs = legOptions.mapIndexed { idx, opts ->
                if (idx == altLegIdx) opts[1] else opts.first()
            }
            stitchRouteLegs(
                id = "route_multistop_alt",
                label = "Alternatif Singgah",
                legRoutes = altLegs,
                waypoints = waypoints,
                destination = destination,
                destinationName = destinationName,
                destinationAddress = destinationAddress,
                hazards = hazards,
                isAlternate = true
            )?.takeIf { it.polyline != primaryStitched.polyline }
        } else null

        return listOfNotNull(primaryStitched, altStitched)
    }

    private fun stitchRouteLegs(
        id: String,
        label: String,
        legRoutes: List<ComputedRoute>,
        waypoints: List<WaypointStop>,
        destination: LatLon,
        destinationName: String,
        destinationAddress: String,
        hazards: List<HazardReportEntity>,
        isAlternate: Boolean
    ): ComputedRoute? {
        if (legRoutes.isEmpty()) return null
        val combinedPolyline = mutableListOf<LatLon>()
        val combinedSteps = mutableListOf<RouteStep>()

        legRoutes.forEachIndexed { legIdx, leg ->
            if (leg.polyline.isEmpty() || leg.steps.isEmpty()) return null
            val legStepCount = minOf(leg.polyline.size, leg.steps.size)
            val stopAfterLeg = waypoints.getOrNull(legIdx)
            val nextLegFirstRoad = legRoutes.getOrNull(legIdx + 1)?.steps?.firstOrNull()?.roadName

            val isLastLeg = legIdx == legRoutes.lastIndex
            val joinWithNextOverlap = !isLastLeg &&
                GeoMath.haversineMeters(
                    leg.polyline[legStepCount - 1],
                    legRoutes[legIdx + 1].polyline.first()
                ) < 1.5

            for (ptIdx in 0 until legStepCount) {
                val isLastPointOfLeg = ptIdx == legStepCount - 1
                // Skip overlapping end point of non-final leg; next leg's first point represents the waypoint junction
                if (isLastPointOfLeg && joinWithNextOverlap) continue

                val pt = leg.polyline[ptIdx]
                val rawStep = leg.steps[ptIdx]
                val newIdx = combinedSteps.size

                val updatedStep = when {
                    legIdx > 0 && ptIdx == 0 -> {
                        val prevStop = waypoints.getOrNull(legIdx - 1)
                        val wpTitle = prevStop?.name ?: "Pemberhentian $legIdx"
                        rawStep.copy(
                            nodeIndex = newIdx,
                            maneuver = ManeuverType.STRAIGHT,
                            instruction = "Singgah $legIdx: $wpTitle • Lanjut ke ${rawStep.roadName}"
                        )
                    }
                    !isLastLeg && isLastPointOfLeg -> {
                        val nextPt = legRoutes[legIdx + 1].polyline.first()
                        val gapDist = GeoMath.haversineMeters(pt, nextPt)
                        val wpTitle = stopAfterLeg?.name ?: "Pemberhentian ${legIdx + 1}"
                        rawStep.copy(
                            nodeIndex = newIdx,
                            maneuver = ManeuverType.STRAIGHT,
                            distanceToNextMeters = gapDist,
                            instruction = "Singgah ${legIdx + 1}: $wpTitle • Lanjut ke ${nextLegFirstRoad ?: rawStep.roadName}"
                        )
                    }
                    else -> rawStep.copy(nodeIndex = newIdx)
                }

                combinedPolyline.add(pt)
                combinedSteps.add(updatedStep)
            }
        }

        if (combinedPolyline.size < 2 || combinedSteps.size != combinedPolyline.size) return null

        val totalDist = combinedPolyline.zipWithNext().sumOf { (a, b) -> GeoMath.haversineMeters(a, b) }
        val totalDur = legRoutes.sumOf { it.estimatedDurationSeconds }
        val routeHazards = detectHazardsAlongPolyline(combinedPolyline, hazards)
        val avoided = (hazards.size - routeHazards.size).coerceAtLeast(0)
        val usesAlley = legRoutes.any { it.usesAlleyShortcut }
        val usesToll = legRoutes.any { it.usesTollRoad }
        val tollNames = legRoutes.flatMap { it.tollRoadNames }.distinct()

        var cumDist = 0.0
        var cumDur = 0
        val stopEtas = legRoutes.mapIndexed { idx, leg ->
            val isLast = idx == legRoutes.lastIndex
            cumDist += leg.totalDistanceMeters
            cumDur += leg.estimatedDurationSeconds
            val stop = waypoints.getOrNull(idx)
            RouteStopEta(
                stopOrder = idx + 1,
                name = if (isLast) destinationName else stop?.name ?: leg.destinationName,
                address = if (isLast) destinationAddress else stop?.address ?: leg.destinationAddress,
                latLon = if (isLast) destination else stop?.latLon ?: leg.polyline.last(),
                isFinalDestination = isLast,
                legDistanceMeters = leg.totalDistanceMeters,
                legDurationSeconds = leg.estimatedDurationSeconds,
                cumulativeDistanceMeters = if (isLast) totalDist else cumDist,
                cumulativeDurationSeconds = cumDur
            )
        }

        return ComputedRoute(
            id = id,
            label = label,
            destinationName = destinationName,
            destinationAddress = destinationAddress,
            polyline = combinedPolyline,
            steps = combinedSteps,
            totalDistanceMeters = totalDist,
            estimatedDurationSeconds = totalDur,
            avoidsHazardCount = avoided,
            isAlternate = isAlternate,
            accessSummary = "${legRoutes.first().accessSummary} • ${waypoints.size} singgah",
            usesAlleyShortcut = usesAlley,
            usesTollRoad = usesToll,
            tollRoadNames = tollNames,
            stopEtas = stopEtas,
            routeHazards = routeHazards
        )
    }

    private fun buildAdjacency(
        pack: OfflineCityVectorPack,
        vehicleAvatar: VehicleAvatar,
        avoidTolls: Boolean
    ): Map<String, List<AdjEdge>> {
        val map = mutableMapOf<String, MutableList<AdjEdge>>()
        val nodeMap = pack.nodeMap
        for (edge in pack.edges) {
            if (!edge.isPassableBy(vehicleAvatar, avoidTolls)) continue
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
        avoidTolls: Boolean,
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
                    avoidTolls = avoidTolls,
                    isAlternate = isAlternate
                )
            }
            if (!closed.add(current.nodeId)) continue

            val neighbors = adj[current.nodeId].orEmpty()
            for (next in neighbors) {
                if (next.toNode.id in closed) continue
                if (!next.edge.isPassableBy(vehicleAvatar, avoidTolls)) continue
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
        avoidTolls: Boolean,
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

        val prependedOrigin = GeoMath.haversineMeters(origin, LatLon(startNode.lat, startNode.lon)) > 20.0
        val appendedDestination = GeoMath.haversineMeters(LatLon(endNode.lat, endNode.lon), destination) > 20.0
        val polyline = buildList {
            if (prependedOrigin) add(origin)
            nodeChain.forEach { add(LatLon(it.lat, it.lon)) }
            if (appendedDestination) add(destination)
        }

        val alignedEdges = buildList {
            if (prependedOrigin) add(edgeChain.firstOrNull())
            addAll(edgeChain)
            if (appendedDestination) add(edgeChain.lastOrNull())
        }

        var totalDistance = 0.0
        var totalDurationSec = 0.0

        for (i in 0 until polyline.size - 1) {
            val segDist = GeoMath.haversineMeters(polyline[i], polyline[i + 1])
            totalDistance += segDist
            val edge = alignedEdges.getOrNull(i)
            val speedKmh = (edge?.speedLimitKmh ?: 40) * 0.72
            totalDurationSec += segDist / (speedKmh / 3.6).coerceAtLeast(5.0)
        }

        val routeHazards = detectHazardsAlongPolyline(polyline, hazards)
        val avoidedHazards = (hazards.size - routeHazards.size).coerceAtLeast(0)

        val steps = mutableListOf<RouteStep>()
        for (i in polyline.indices) {
            val pt = polyline[i]
            val edge = alignedEdges.getOrNull(i) ?: alignedEdges.lastOrNull()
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

        val outsidePackCoverage = pack.isProceduralFallback ||
            GeoMath.haversineMeters(origin, LatLon(startNode.lat, startNode.lon)) > 600.0 ||
            GeoMath.haversineMeters(LatLon(endNode.lat, endNode.lon), destination) > 600.0
        val resolvedLabel = if (!isAlternate && outsidePackCoverage) {
            "Jalur Offline (Arah Langsung)"
        } else {
            label
        }

        val usesAlleyShortcut = edgeChain.any { it.roadClass == RoadClass.ALLEY }
        val tollNames = edgeChain.filter { it.isTollOrFlyoverEdge() }.map { it.roadName }.distinct()
        val usesTollRoad = tollNames.isNotEmpty()
        val durationSec = totalDurationSec.roundToInt().coerceAtLeast(30)
        val finalTarget = polyline.lastOrNull() ?: destination
        return ComputedRoute(
            id = id,
            label = resolvedLabel,
            destinationName = destinationName,
            destinationAddress = destinationAddress,
            polyline = polyline,
            steps = steps,
            totalDistanceMeters = totalDistance,
            estimatedDurationSeconds = durationSec,
            avoidsHazardCount = avoidedHazards,
            isAlternate = isAlternate,
            accessSummary = accessSummaryFor(vehicleAvatar, usesAlleyShortcut, avoidTolls, usesTollRoad),
            usesAlleyShortcut = usesAlleyShortcut,
            usesTollRoad = usesTollRoad,
            tollRoadNames = tollNames,
            stopEtas = listOf(
                RouteStopEta(
                    stopOrder = 1,
                    name = destinationName,
                    address = destinationAddress,
                    latLon = finalTarget,
                    isFinalDestination = true,
                    legDistanceMeters = totalDistance,
                    legDurationSeconds = durationSec,
                    cumulativeDistanceMeters = totalDistance,
                    cumulativeDurationSeconds = durationSec
                )
            ),
            routeHazards = routeHazards
        )
    }

    private fun detectHazardsAlongPolyline(
        polyline: List<LatLon>,
        hazards: List<HazardReportEntity>,
        thresholdMeters: Double = 110.0
    ): List<RouteHazardSummary> {
        if (polyline.size < 2 || hazards.isEmpty()) return emptyList()
        val segments = polyline.zipWithNext()
        val segmentStartDist = DoubleArray(segments.size)
        var running = 0.0
        for (i in segments.indices) {
            segmentStartDist[i] = running
            running += GeoMath.haversineMeters(segments[i].first, segments[i].second)
        }

        val detected = mutableListOf<RouteHazardSummary>()
        for (hz in hazards) {
            val hzPos = LatLon(hz.lat, hz.lon)
            var bestDist = Double.MAX_VALUE
            var bestAlongDist = 0.0
            for (i in segments.indices) {
                val (a, b) = segments[i]
                val d = GeoMath.pointToSegmentDistanceMeters(hzPos, a, b)
                if (d < bestDist) {
                    bestDist = d
                    val segLen = GeoMath.haversineMeters(a, b)
                    val distFromA = GeoMath.haversineMeters(a, hzPos).coerceAtMost(segLen)
                    bestAlongDist = segmentStartDist[i] + distFromA
                }
            }
            if (bestDist <= thresholdMeters) {
                val type = HazardType.entries.firstOrNull { it.name == hz.type } ?: HazardType.TRAFFIC
                detected += RouteHazardSummary(
                    hazardId = hz.id,
                    type = type,
                    title = hz.title,
                    roadName = hz.roadName,
                    lat = hz.lat,
                    lon = hz.lon,
                    distanceAlongRouteMeters = bestAlongDist,
                    distanceFromRouteMeters = bestDist,
                    upvotes = hz.upvotes
                )
            }
        }
        return detected.sortedBy { it.distanceAlongRouteMeters }
    }

    internal fun accessSummaryFor(
        avatar: VehicleAvatar,
        usesAlley: Boolean,
        avoidTolls: Boolean = false,
        usesTollRoad: Boolean = false
    ): String = when (avatar) {
        VehicleAvatar.BUS -> when {
            usesTollRoad -> "Jalur Bus • Via Jalan Tol"
            avoidTolls -> "Jalur Bus • Bebas Tol"
            else -> "Khusus Jalur Bus • Jalan Utama"
        }
        VehicleAvatar.CAR, VehicleAvatar.ARROW -> when {
            usesTollRoad -> "Jalur Mobil • Via Jalan Tol"
            avoidTolls -> "Jalur Mobil • Bebas Tol"
            else -> "Jalur Mobil • Bebas Gang Sempit"
        }
        VehicleAvatar.MOTOR -> if (usesAlley) {
            "Rute Motor • Bebas Tol & Pintas Gang"
        } else {
            "Rute Motor • Bebas Tol & Layang"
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
