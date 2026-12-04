package com.example.ui

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.imageResource
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.local.HazardReportEntity
import com.example.map.BuildingFootprint3D
import com.example.map.ComputedRoute
import com.example.map.GeoMath
import com.example.map.HazardType
import com.example.map.LandZoneType
import com.example.map.LatLon
import com.example.map.MapCamera3D
import com.example.map.OfflineCityVectorPack
import com.example.map.OfflinePoi
import com.example.map.PoiCategory
import com.example.map.ProjectedPoint
import com.example.map.Projection3D
import com.example.map.RoadClass
import com.example.map.VehicleAvatar
import com.example.map.WaypointStop
import com.example.ui.theme.AmberAlert
import com.example.ui.theme.HazardRed
import com.example.ui.theme.NavMapPalette
import com.example.ui.theme.NeonMint
import com.example.ui.theme.PlusJakartaSansFamily
import com.example.ui.theme.PoliceBlue
import com.example.ui.theme.RoadworkOrange
import com.example.ui.theme.SpaceGroteskFamily
import com.example.ui.theme.VeloWayTheme
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.roundToInt
import kotlin.math.sin

@Composable
fun MapCanvas3D(
    pack: OfflineCityVectorPack,
    camera: MapCamera3D,
    vehiclePosition: LatLon,
    vehicleBearingDeg: Float,
    vehicleAvatar: VehicleAvatar,
    routeOptions: List<ComputedRoute>,
    selectedRouteIndex: Int,
    hazards: List<HazardReportEntity>,
    droppedPin: DroppedMapPin? = null,
    waypoints: List<WaypointStop> = emptyList(),
    selectedPoiId: String? = null,
    hiddenPoiCategories: Set<PoiCategory> = emptySet(),
    hiddenHazardTypes: Set<HazardType> = emptySet(),
    showStreetLabels: Boolean = true,
    show3DBuildings: Boolean = true,
    onPan: (Float, Float) -> Unit,
    onZoom: (Float) -> Unit,
    onRotate: (Float) -> Unit,
    onPoiTapped: (OfflinePoi) -> Unit,
    onHazardTapped: (HazardReportEntity) -> Unit,
    onDroppedPinTapped: () -> Unit = {},
    onVehicleTapped: () -> Unit = {},
    onMapLongPress: (LatLon) -> Unit = {},
    onInvalidLongPress: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val palette = VeloWayTheme.mapPalette
    val textMeasurer = rememberTextMeasurer()
    val haptic = LocalHapticFeedback.current
    val busMarkerBitmap = ImageBitmap.imageResource(id = R.drawable.bus_marker_top)
    var canvasSize by remember { mutableStateOf(IntSize(1080, 2200)) }

    val infiniteTransition = rememberInfiniteTransition(label = "map_pulse")
    val pulseProgress by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(1800, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "pulse"
    )
    val chevronPhase by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(1400, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "chevron"
    )

    val visiblePois = remember(pack.pois, hiddenPoiCategories) {
        pack.pois.filterNot { it.category in hiddenPoiCategories }
    }

    val regionalHazards = remember(hazards, pack.regionId, hiddenHazardTypes) {
        hazards.filter { hz ->
            val type = HazardType.entries.firstOrNull { it.name == hz.type }
            hz.regionId == pack.regionId && (type == null || type !in hiddenHazardTypes)
        }
    }

    val sortedBuildings = remember(pack.buildings, camera, show3DBuildings) {
        if (!show3DBuildings) {
            emptyList()
        } else {
            val proj = Projection3D(camera, canvasSize.width.toFloat(), canvasSize.height.toFloat())
            pack.buildings.sortedByDescending { b ->
                proj.distanceToCamera(b.centroid.lat, b.centroid.lon)
            }
        }
    }

    Canvas(
        modifier = modifier
            .fillMaxSize()
            .pointerInput(Unit) {
                detectTransformGestures { _, pan, zoom, rotation ->
                    if (kotlin.math.abs(rotation) > 0.05f) {
                        onRotate(rotation)
                    }
                    if (zoom != 1f) {
                        onZoom(zoom)
                    }
                    if (pan != Offset.Zero) {
                        onPan(pan.x, pan.y)
                    }
                }
            }
            .pointerInput(pack.regionId, camera, visiblePois, regionalHazards, droppedPin, vehiclePosition) {
                detectTapGestures(
                    onLongPress = { tapOffset ->
                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                        val proj = Projection3D(camera, size.width.toFloat(), size.height.toFloat())
                        val picked = proj.unprojectScreenToLatLon(tapOffset.x, tapOffset.y)
                        if (picked != null) {
                            onMapLongPress(picked)
                        } else {
                            onInvalidLongPress()
                        }
                    },
                    onTap = { tapOffset ->
                        val proj = Projection3D(camera, size.width.toFloat(), size.height.toFloat())
                        droppedPin?.let { pin ->
                            val pinScreen = proj.project(pin.latLon.lat, pin.latLon.lon, 10f)
                            if (pinScreen != null &&
                                hypot((pinScreen.x - tapOffset.x).toDouble(), (pinScreen.y - tapOffset.y).toDouble()) < 62.0
                            ) {
                                onDroppedPinTapped()
                                return@detectTapGestures
                            }
                        }

                        val tappedHazard = regionalHazards.firstOrNull { hz ->
                            val p = proj.project(hz.lat, hz.lon, 10f) ?: return@firstOrNull false
                            hypot((p.x - tapOffset.x).toDouble(), (p.y - tapOffset.y).toDouble()) < 54.0
                        }
                        if (tappedHazard != null) {
                            onHazardTapped(tappedHazard)
                            return@detectTapGestures
                        }

                        val tappedPoi = visiblePois.firstOrNull { poi ->
                            val p = proj.project(poi.lat, poi.lon, 6f) ?: return@firstOrNull false
                            hypot((p.x - tapOffset.x).toDouble(), (p.y - tapOffset.y).toDouble()) < 62.0
                        }
                        if (tappedPoi != null) {
                            onPoiTapped(tappedPoi)
                            return@detectTapGestures
                        }

                        val vehScreen = proj.project(vehiclePosition.lat, vehiclePosition.lon, 4f)
                        if (vehScreen != null &&
                            hypot((vehScreen.x - tapOffset.x).toDouble(), (vehScreen.y - tapOffset.y).toDouble()) < 64.0
                        ) {
                            onVehicleTapped()
                        }
                    }
                )
            }
    ) {
        canvasSize = IntSize(size.width.toInt(), size.height.toInt())
        val projection = Projection3D(camera, size.width, size.height)
        val horizonY = projection.horizonY

        // 1. Ground & 3D Atmospheric Sky Horizon
        drawRect(color = palette.ground)
        if (camera.pitchDeg > 8f && horizonY > -40f) {
            val skyBottom = (horizonY + 110f).coerceAtLeast(120f)
            drawRect(
                brush = Brush.verticalGradient(
                    colors = listOf(palette.skyTop, palette.skyHorizon, palette.ground),
                    startY = 0f,
                    endY = skyBottom
                ),
                topLeft = Offset.Zero,
                size = Size(size.width, skyBottom)
            )
        }

        // 2. Subtle Terrain Grid for Spatial Motion Feel
        drawSubtleTerrainGrid(projection, camera, palette)

        // 3. Parks & Water Land Zones
        pack.landZones.forEach { zone ->
            val pts = zone.polygon.mapNotNull { projection.project(it.lat, it.lon, 0f) }
            if (pts.size >= 3) {
                val path = Path().apply {
                    moveTo(pts[0].x, pts[0].y)
                    for (i in 1 until pts.size) lineTo(pts[i].x, pts[i].y)
                    close()
                }
                val fill = if (zone.type == LandZoneType.WATER) palette.waterFill else palette.parkFill
                val border = if (zone.type == LandZoneType.WATER) palette.waterHighlight else palette.parkBorder
                drawPath(path, color = fill)
                drawPath(path, color = border, style = Stroke(width = 2.5f))
            }
        }

        // 4. Multi-Layer Perspective Roads (Casing -> Fill -> Lane Stripes)
        drawRoadsPass(pack, projection, palette)

        // 5. Route Ribbons (Alternates first, then Glowing Active Route)
        routeOptions.forEachIndexed { idx, route ->
            if (idx != selectedRouteIndex) {
                drawRouteRibbon(
                    route = route,
                    projection = projection,
                    palette = palette,
                    isSelected = false,
                    chevronPhase = chevronPhase
                )
            }
        }
        routeOptions.getOrNull(selectedRouteIndex)?.let { activeRoute ->
            drawRouteRibbon(
                route = activeRoute,
                projection = projection,
                palette = palette,
                isSelected = true,
                chevronPhase = chevronPhase
            )
            if (droppedPin == null) {
                activeRoute.polyline.lastOrNull()?.let { dest ->
                    drawDestinationPin(dest, projection, pulseProgress)
                }
            }
        }

        // 5b. Multi-stop Waypoint Markers
        waypoints.forEachIndexed { idx, stop ->
            drawWaypointPin(stop, idx + 1, projection, textMeasurer)
        }

        // 5c. Long-press Dropped Pin Marker
        droppedPin?.let { pin ->
            drawDroppedPin(pin, projection, pulseProgress, textMeasurer)
        }

        // 6. Depth-Sorted 3D Extruded Buildings
        if (show3DBuildings) {
            sortedBuildings.forEach { building ->
                draw3DBuilding(
                    building = building,
                    projection = projection,
                    palette = palette,
                    pitchDeg = camera.pitchDeg,
                    textMeasurer = textMeasurer
                )
            }
        }

        // 7. Street Name Labels
        if (showStreetLabels) {
            drawStreetLabels(pack, projection, palette, textMeasurer)
        }

        // 8. Offline POI Pins
        visiblePois.forEach { poi ->
            drawPoiMarker(
                poi = poi,
                projection = projection,
                palette = palette,
                textMeasurer = textMeasurer,
                isSelected = poi.id == selectedPoiId,
                pulseProgress = pulseProgress
            )
        }

        // 9. Floating 3D Hazard Reports
        regionalHazards.forEach { hazard ->
            drawHazardPin(hazard, projection, pulseProgress, textMeasurer)
        }

        // 10. Signature 3D Vehicle Avatar (Realistic Top-Down Orange Bus / 3D Car / 3D Motorcycle / 3D Arrow)
        drawVehicleAvatar3D(
            position = vehiclePosition,
            vehicleBearingDeg = vehicleBearingDeg,
            camera = camera,
            avatar = vehicleAvatar,
            projection = projection,
            palette = palette,
            pulseProgress = pulseProgress,
            busMarkerBitmap = busMarkerBitmap
        )

        // 11. Horizon Atmospheric Mist Overlay (softens far distance in 3D mode)
        if (camera.pitchDeg > 10f && horizonY > 0f) {
            drawRect(
                brush = Brush.verticalGradient(
                    colors = listOf(palette.skyHorizon.copy(alpha = 0.72f), Color.Transparent),
                    startY = (horizonY - 20f).coerceAtLeast(0f),
                    endY = horizonY + 135f
                ),
                topLeft = Offset(0f, (horizonY - 20f).coerceAtLeast(0f)),
                size = Size(size.width, 155f)
            )
        }
    }
}

private fun DrawScope.drawSubtleTerrainGrid(
    projection: Projection3D,
    camera: MapCamera3D,
    palette: NavMapPalette
) {
    val gridColor = palette.roadLocalCasing.copy(alpha = 0.25f)
    val step = 300f
    for (i in -6..6) {
        val offset = i * step
        val a = projection.projectLocal(offset, -1800f)
        val b = projection.projectLocal(offset, 1800f)
        if (a != null && b != null) {
            drawLine(gridColor, Offset(a.x, a.y), Offset(b.x, b.y), strokeWidth = 1f)
        }
        val c = projection.projectLocal(-1800f, offset)
        val d = projection.projectLocal(1800f, offset)
        if (c != null && d != null) {
            drawLine(gridColor, Offset(c.x, c.y), Offset(d.x, d.y), strokeWidth = 1f)
        }
    }
}

private fun DrawScope.drawRoadsPass(
    pack: OfflineCityVectorPack,
    projection: Projection3D,
    palette: NavMapPalette
) {
    val orderedClasses = listOf(RoadClass.ALLEY, RoadClass.LOCAL, RoadClass.ARTERIAL, RoadClass.HIGHWAY)

    // Pass 1: Casings
    orderedClasses.forEach { rc ->
        val casingColor = when (rc) {
            RoadClass.HIGHWAY -> palette.roadHighwayCasing
            RoadClass.ARTERIAL -> palette.roadArterialCasing
            RoadClass.LOCAL -> palette.roadLocalCasing
            RoadClass.ALLEY -> palette.roadAlleyCasing
        }
        pack.edges.filter { it.roadClass == rc }.forEach { edge ->
            val from = pack.nodeMap[edge.fromId] ?: return@forEach
            val to = pack.nodeMap[edge.toId] ?: return@forEach
            val p1 = projection.project(from.lat, from.lon) ?: return@forEach
            val p2 = projection.project(to.lat, to.lon) ?: return@forEach
            val avgScale = ((p1.scale + p2.scale) * 0.5f).coerceIn(0.25f, 3.2f)
            val widthPx = (rc.widthMeters * avgScale * 0.72f + if (rc == RoadClass.ALLEY) 2.5f else 4.5f).coerceIn(2.5f, 52f)
            drawLine(
                color = casingColor,
                start = Offset(p1.x, p1.y),
                end = Offset(p2.x, p2.y),
                strokeWidth = widthPx,
                cap = StrokeCap.Round
            )
        }
    }

    // Pass 2: Asphalt Inner Fill + Center Stripes
    orderedClasses.forEach { rc ->
        val fillColor = when (rc) {
            RoadClass.HIGHWAY -> palette.roadHighwayFill
            RoadClass.ARTERIAL -> palette.roadArterialFill
            RoadClass.LOCAL -> palette.roadLocalFill
            RoadClass.ALLEY -> palette.roadAlleyFill
        }
        pack.edges.filter { it.roadClass == rc }.forEach { edge ->
            val from = pack.nodeMap[edge.fromId] ?: return@forEach
            val to = pack.nodeMap[edge.toId] ?: return@forEach
            val p1 = projection.project(from.lat, from.lon) ?: return@forEach
            val p2 = projection.project(to.lat, to.lon) ?: return@forEach
            val avgScale = ((p1.scale + p2.scale) * 0.5f).coerceIn(0.25f, 3.2f)
            val widthPx = (rc.widthMeters * avgScale * 0.72f).coerceIn(1.8f, 44f)
            drawLine(
                color = fillColor,
                start = Offset(p1.x, p1.y),
                end = Offset(p2.x, p2.y),
                strokeWidth = widthPx,
                cap = StrokeCap.Round
            )

            if ((rc == RoadClass.HIGHWAY || rc == RoadClass.ARTERIAL) && avgScale > 0.65f) {
                drawDashedCenterLine(p1, p2, palette.roadLaneStripe.copy(alpha = 0.45f))
            }
        }
    }
}

private fun DrawScope.drawDashedCenterLine(p1: ProjectedPoint, p2: ProjectedPoint, color: Color) {
    val dx = p2.x - p1.x
    val dy = p2.y - p1.y
    val len = hypot(dx.toDouble(), dy.toDouble()).toFloat()
    if (len < 24f) return
    val ux = dx / len
    val uy = dy / len
    val dash = 14f
    val gap = 14f
    var dist = 8f
    while (dist + dash < len - 8f) {
        drawLine(
            color = color,
            start = Offset(p1.x + ux * dist, p1.y + uy * dist),
            end = Offset(p1.x + ux * (dist + dash), p1.y + uy * (dist + dash)),
            strokeWidth = 1.6f,
            cap = StrokeCap.Round
        )
        dist += dash + gap
    }
}

private fun DrawScope.drawRouteRibbon(
    route: ComputedRoute,
    projection: Projection3D,
    palette: NavMapPalette,
    isSelected: Boolean,
    chevronPhase: Float
) {
    val pts = route.polyline.mapNotNull { projection.project(it.lat, it.lon, 0.5f) }
    if (pts.size < 2) return

    val path = Path().apply {
        moveTo(pts[0].x, pts[0].y)
        for (i in 1 until pts.size) {
            lineTo(pts[i].x, pts[i].y)
        }
    }

    if (!isSelected) {
        drawPath(
            path = path,
            color = palette.routeAlternate.copy(alpha = 0.65f),
            style = Stroke(width = 14f, cap = StrokeCap.Round, join = StrokeJoin.Round)
        )
        return
    }

    // Outer glow
    drawPath(
        path = path,
        color = palette.routeGlow,
        style = Stroke(width = 30f, cap = StrokeCap.Round, join = StrokeJoin.Round)
    )
    // Crisp dark edge casing
    drawPath(
        path = path,
        color = Color(0xFF6E2D00),
        style = Stroke(width = 19f, cap = StrokeCap.Round, join = StrokeJoin.Round)
    )
    // Primary glowing ribbon
    drawPath(
        path = path,
        color = palette.routePrimary,
        style = Stroke(width = 14f, cap = StrokeCap.Round, join = StrokeJoin.Round)
    )

    // Animated directional chevrons along route segments
    for (i in 0 until pts.lastIndex) {
        val a = pts[i]
        val b = pts[i + 1]
        val dx = b.x - a.x
        val dy = b.y - a.y
        val segLen = hypot(dx.toDouble(), dy.toDouble()).toFloat()
        if (segLen < 35f) continue
        val ux = dx / segLen
        val uy = dy / segLen
        val nx = -uy
        val ny = ux

        val spacing = 54f
        var d = (chevronPhase * spacing)
        while (d < segLen - 16f) {
            val cx = a.x + ux * d
            val cy = a.y + uy * d
            val size = 5.5f
            val chev = Path().apply {
                moveTo(cx - ux * size + nx * size, cy - uy * size + ny * size)
                lineTo(cx + ux * size * 0.7f, cy + uy * size * 0.7f)
                lineTo(cx - ux * size - nx * size, cy - uy * size - ny * size)
            }
            drawPath(
                path = chev,
                color = palette.routeChevron.copy(alpha = 0.88f),
                style = Stroke(width = 2.6f, cap = StrokeCap.Round, join = StrokeJoin.Round)
            )
            d += spacing
        }
    }
}

private fun DrawScope.draw3DBuilding(
    building: BuildingFootprint3D,
    projection: Projection3D,
    palette: NavMapPalette,
    pitchDeg: Float,
    textMeasurer: TextMeasurer
) {
    val basePts = building.polygon.mapNotNull { projection.project(it.lat, it.lon, 0f) }
    if (basePts.size < 3) return

    // Skip if completely off-screen
    if (basePts.all { it.x < -120f || it.x > size.width + 120f || it.y < -120f || it.y > size.height + 120f }) {
        return
    }

    val roofColor = if (building.isLandmark) palette.landmarkRoof else palette.buildingRoof
    val sidePrimary = if (building.isLandmark) palette.landmarkSide else palette.buildingSideFront
    val sideShaded = palette.buildingSideShade

    if (pitchDeg <= 5f) {
        val path = Path().apply {
            moveTo(basePts[0].x, basePts[0].y)
            for (i in 1 until basePts.size) lineTo(basePts[i].x, basePts[i].y)
            close()
        }
        drawPath(path, color = roofColor.copy(alpha = 0.88f))
        drawPath(path, color = palette.buildingOutline, style = Stroke(width = 1.5f))
        return
    }

    val roofPts = building.polygon.mapNotNull { projection.project(it.lat, it.lon, building.heightMeters) }
    if (roofPts.size != basePts.size) return

    // Draw side walls
    for (i in basePts.indices) {
        val next = (i + 1) % basePts.size
        val b1 = basePts[i]
        val b2 = basePts[next]
        val r1 = roofPts[i]
        val r2 = roofPts[next]

        val faceCross = (b2.x - b1.x) * (r1.y - b1.y) - (b2.y - b1.y) * (r1.x - b1.x)
        val wallColor = if (i % 2 == 0) sidePrimary else sideShaded
        val wallPath = Path().apply {
            moveTo(b1.x, b1.y)
            lineTo(b2.x, b2.y)
            lineTo(r2.x, r2.y)
            lineTo(r1.x, r1.y)
            close()
        }
        drawPath(wallPath, color = wallColor.copy(alpha = 0.94f))
        drawPath(wallPath, color = palette.buildingOutline.copy(alpha = 0.45f), style = Stroke(width = 1f))
        if (faceCross == 0f) continue
    }

    // Draw roof
    val roofPath = Path().apply {
        moveTo(roofPts[0].x, roofPts[0].y)
        for (i in 1 until roofPts.size) lineTo(roofPts[i].x, roofPts[i].y)
        close()
    }
    drawPath(roofPath, color = roofColor.copy(alpha = 0.96f))
    drawPath(roofPath, color = palette.buildingOutline, style = Stroke(width = 1.6f))

    // Landmark roof label
    if (building.isLandmark && !building.name.isNullOrBlank()) {
        val avgScale = roofPts.map { it.scale }.average().toFloat()
        if (avgScale > 0.55f) {
            val rx = roofPts.map { it.x }.average().toFloat()
            val ry = roofPts.map { it.y }.average().toFloat()
            val labelResult = textMeasurer.measure(
                text = building.name,
                style = TextStyle(
                    fontFamily = PlusJakartaSansFamily,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = palette.streetLabelText
                )
            )
            if (rx > 40f && rx < size.width - 40f && ry > 80f && ry < size.height - 80f) {
                drawText(
                    textLayoutResult = labelResult,
                    topLeft = Offset(rx - labelResult.size.width / 2f, ry - labelResult.size.height / 2f)
                )
            }
        }
    }
}

private fun DrawScope.drawStreetLabels(
    pack: OfflineCityVectorPack,
    projection: Projection3D,
    palette: NavMapPalette,
    textMeasurer: TextMeasurer
) {
    val drawnNames = mutableSetOf<String>()
    pack.edges
        .filter { it.roadClass == RoadClass.HIGHWAY || it.roadClass == RoadClass.ARTERIAL }
        .forEach { edge ->
            if (!drawnNames.add(edge.roadName)) return@forEach
            val a = pack.nodeMap[edge.fromId] ?: return@forEach
            val b = pack.nodeMap[edge.toId] ?: return@forEach
            val midLat = (a.lat + b.lat) / 2.0
            val midLon = (a.lon + b.lon) / 2.0
            val p = projection.project(midLat, midLon, 0f) ?: return@forEach
            if (p.scale < 0.72f || p.x < 80f || p.x > size.width - 80f || p.y < 140f || p.y > size.height - 200f) {
                return@forEach
            }
            val layout = textMeasurer.measure(
                text = edge.roadName,
                style = TextStyle(
                    fontFamily = PlusJakartaSansFamily,
                    fontSize = 10.5.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = palette.streetLabelText
                )
            )
            val padH = 8f
            val padV = 4f
            val w = layout.size.width + padH * 2
            val h = layout.size.height + padV * 2
            drawRoundRect(
                color = palette.streetLabelBg,
                topLeft = Offset(p.x - w / 2f, p.y - h / 2f),
                size = Size(w, h),
                cornerRadius = androidx.compose.ui.geometry.CornerRadius(10f, 10f)
            )
            drawText(
                textLayoutResult = layout,
                topLeft = Offset(p.x - layout.size.width / 2f, p.y - layout.size.height / 2f)
            )
        }
}

private fun DrawScope.drawPoiMarker(
    poi: OfflinePoi,
    projection: Projection3D,
    palette: NavMapPalette,
    textMeasurer: TextMeasurer,
    isSelected: Boolean = false,
    pulseProgress: Float = 0f
) {
    val p = projection.project(poi.lat, poi.lon, 6f) ?: return
    if (!isSelected && (p.scale < 0.42f || p.x < 30f || p.x > size.width - 30f || p.y < 90f || p.y > size.height - 150f)) {
        return
    }
    val badgeColor = when (poi.category) {
        com.example.map.PoiCategory.FUEL -> AmberAlert
        com.example.map.PoiCategory.HOSPITAL -> HazardRed
        com.example.map.PoiCategory.MALL -> Color(0xFFA855F7)
        com.example.map.PoiCategory.STATION -> PoliceBlue
        com.example.map.PoiCategory.MOSQUE -> Color(0xFF14B8A6)
        else -> NeonMint
    }
    if (isSelected) {
        drawCircle(
            color = badgeColor.copy(alpha = (1f - pulseProgress) * 0.52f),
            radius = 18f + pulseProgress * 22f,
            center = Offset(p.x, p.y)
        )
        drawCircle(
            color = badgeColor,
            radius = 16.5f,
            center = Offset(p.x, p.y)
        )
    }
    drawCircle(
        color = Color.Black.copy(alpha = 0.3f),
        radius = if (isSelected) 15f else 13f,
        center = Offset(p.x, p.y + 4f)
    )
    drawCircle(
        color = Color.White,
        radius = if (isSelected) 14.5f else 12f,
        center = Offset(p.x, p.y)
    )
    drawCircle(
        color = badgeColor,
        radius = if (isSelected) 10.5f else 8.5f,
        center = Offset(p.x, p.y)
    )

    if (p.scale > 0.78f || isSelected) {
        val layout = textMeasurer.measure(
            text = poi.name,
            style = TextStyle(
                fontFamily = PlusJakartaSansFamily,
                fontSize = if (isSelected) 11.sp else 10.sp,
                fontWeight = FontWeight.Bold,
                color = palette.streetLabelText
            )
        )
        val bx = p.x - layout.size.width / 2f - 6f
        val by = p.y - (if (isSelected) 40f else 34f)
        drawRoundRect(
            color = palette.streetLabelBg,
            topLeft = Offset(bx, by),
            size = Size(layout.size.width + 12f, layout.size.height + 6f),
            cornerRadius = androidx.compose.ui.geometry.CornerRadius(8f, 8f)
        )
        drawText(layout, topLeft = Offset(bx + 6f, by + 3f))
    }
}

private fun DrawScope.drawHazardPin(
    hazard: HazardReportEntity,
    projection: Projection3D,
    pulseProgress: Float,
    textMeasurer: TextMeasurer
) {
    val base = projection.project(hazard.lat, hazard.lon, 0f) ?: return
    val top = projection.project(hazard.lat, hazard.lon, 16f) ?: return
    if (top.x < 20f || top.x > size.width - 20f || top.y < 80f || top.y > size.height - 140f) {
        return
    }

    val type = HazardType.entries.firstOrNull { it.name == hazard.type } ?: HazardType.TRAFFIC
    val pinColor = when (type) {
        HazardType.TRAFFIC -> AmberAlert
        HazardType.POLICE -> PoliceBlue
        HazardType.ACCIDENT -> HazardRed
        HazardType.ROADWORK -> RoadworkOrange
        HazardType.POTHOLE -> Color(0xFFFB7185)
        HazardType.CAMERA -> Color(0xFF06B6D4)
    }

    // Pulsing ground alert ring
    drawCircle(
        color = pinColor.copy(alpha = (1f - pulseProgress) * 0.45f),
        radius = 16f + pulseProgress * 22f,
        center = Offset(base.x, base.y)
    )
    // Stem
    drawLine(
        color = Color.White,
        start = Offset(base.x, base.y),
        end = Offset(top.x, top.y),
        strokeWidth = 3.5f,
        cap = StrokeCap.Round
    )
    // Badge
    drawCircle(color = Color.White, radius = 17f, center = Offset(top.x, top.y))
    drawCircle(color = pinColor, radius = 13.5f, center = Offset(top.x, top.y))

    val glyph = when (type) {
        HazardType.TRAFFIC -> "!"
        HazardType.POLICE -> "P"
        HazardType.ACCIDENT -> "X"
        HazardType.ROADWORK -> "!"
        HazardType.POTHOLE -> "!"
        HazardType.CAMERA -> "C"
    }
    val layout = textMeasurer.measure(
        text = glyph,
        style = TextStyle(
            fontFamily = SpaceGroteskFamily,
            fontSize = 13.sp,
            fontWeight = FontWeight.Bold,
            color = Color.White
        )
    )
    drawText(
        layout,
        topLeft = Offset(top.x - layout.size.width / 2f, top.y - layout.size.height / 2f)
    )
}

private fun DrawScope.drawDestinationPin(
    dest: LatLon,
    projection: Projection3D,
    pulseProgress: Float
) {
    val base = projection.project(dest.lat, dest.lon, 0f) ?: return
    val top = projection.project(dest.lat, dest.lon, 28f) ?: return

    drawCircle(
        color = NeonMint.copy(alpha = (1f - pulseProgress) * 0.48f),
        radius = 18f + pulseProgress * 30f,
        center = Offset(base.x, base.y)
    )
    drawCircle(color = NeonMint, radius = 9f, center = Offset(base.x, base.y))
    drawLine(
        color = Color.White,
        start = Offset(base.x, base.y),
        end = Offset(top.x, top.y),
        strokeWidth = 4.5f,
        cap = StrokeCap.Round
    )
    drawCircle(color = Color.White, radius = 18f, center = Offset(top.x, top.y))
    drawCircle(color = NeonMint, radius = 13f, center = Offset(top.x, top.y))
    drawCircle(color = Color.White, radius = 5f, center = Offset(top.x, top.y))
}

private fun DrawScope.drawWaypointPin(
    stop: WaypointStop,
    number: Int,
    projection: Projection3D,
    textMeasurer: TextMeasurer
) {
    val base = projection.project(stop.latLon.lat, stop.latLon.lon, 0f) ?: return
    val top = projection.project(stop.latLon.lat, stop.latLon.lon, 24f) ?: return

    drawCircle(color = AmberAlert, radius = 7.5f, center = Offset(base.x, base.y))
    drawLine(
        color = Color.White,
        start = Offset(base.x, base.y),
        end = Offset(top.x, top.y),
        strokeWidth = 3.8f,
        cap = StrokeCap.Round
    )
    drawCircle(color = Color.White, radius = 16.5f, center = Offset(top.x, top.y))
    drawCircle(color = AmberAlert, radius = 13f, center = Offset(top.x, top.y))

    val numLayout = textMeasurer.measure(
        text = "$number",
        style = TextStyle(
            fontFamily = SpaceGroteskFamily,
            fontSize = 12.sp,
            fontWeight = FontWeight.Bold,
            color = Color.Black
        )
    )
    drawText(
        numLayout,
        topLeft = Offset(top.x - numLayout.size.width / 2f, top.y - numLayout.size.height / 2f)
    )
}

private fun DrawScope.drawDroppedPin(
    pin: DroppedMapPin,
    projection: Projection3D,
    pulseProgress: Float,
    textMeasurer: TextMeasurer
) {
    val base = projection.project(pin.latLon.lat, pin.latLon.lon, 0f) ?: return
    val top = projection.project(pin.latLon.lat, pin.latLon.lon, 34f) ?: return

    // Expanding ground target ring
    drawCircle(
        color = HazardRed.copy(alpha = (1f - pulseProgress) * 0.45f),
        radius = 18f + pulseProgress * 32f,
        center = Offset(base.x, base.y)
    )
    drawCircle(
        color = HazardRed.copy(alpha = 0.85f),
        radius = 8.5f,
        center = Offset(base.x, base.y)
    )
    drawLine(
        color = Color.White,
        start = Offset(base.x, base.y),
        end = Offset(top.x, top.y),
        strokeWidth = 4.5f,
        cap = StrokeCap.Round
    )
    drawCircle(color = Color.White, radius = 20f, center = Offset(top.x, top.y))
    drawCircle(color = HazardRed, radius = 15f, center = Offset(top.x, top.y))
    drawCircle(color = Color.White, radius = 5.5f, center = Offset(top.x, top.y))

    // Label pill above the pin
    val layout = textMeasurer.measure(
        text = pin.label,
        style = TextStyle(
            fontFamily = PlusJakartaSansFamily,
            fontSize = 11.sp,
            fontWeight = FontWeight.Bold,
            color = Color.White
        )
    )
    val pillW = layout.size.width + 20f
    val pillH = layout.size.height + 10f
    val pillLeft = (top.x - pillW / 2f).coerceIn(12f, (size.width - pillW - 12f).coerceAtLeast(12f))
    val pillTop = (top.y - 26f - pillH).coerceAtLeast(12f)
    drawRoundRect(
        color = Color(0xE6111827),
        topLeft = Offset(pillLeft, pillTop),
        size = Size(pillW, pillH),
        cornerRadius = CornerRadius(14f, 14f)
    )
    drawRoundRect(
        color = HazardRed.copy(alpha = 0.85f),
        topLeft = Offset(pillLeft, pillTop),
        size = Size(pillW, pillH),
        cornerRadius = CornerRadius(14f, 14f),
        style = Stroke(width = 1.8f)
    )
    drawText(
        textLayoutResult = layout,
        topLeft = Offset(pillLeft + 10f, pillTop + 5f)
    )
}

private fun DrawScope.drawVehicleAvatar3D(
    position: LatLon,
    vehicleBearingDeg: Float,
    camera: MapCamera3D,
    avatar: VehicleAvatar,
    projection: Projection3D,
    palette: NavMapPalette,
    pulseProgress: Float,
    busMarkerBitmap: ImageBitmap
) {
    val p = projection.project(position.lat, position.lon, 1.5f) ?: return
    val center = Offset(p.x, p.y)

    // Pulsing GPS accuracy halo on ground
    drawCircle(
        color = palette.vehicleBody.copy(alpha = (1f - pulseProgress) * 0.30f),
        radius = 30f + pulseProgress * 30f,
        center = center
    )

    val unitScale = (1.15f / camera.zoom.coerceIn(0.65f, 1.85f)).coerceIn(0.65f, 1.55f)

    if (avatar == VehicleAvatar.ARROW) {
        drawVehicleArrowPuck(
            center = center,
            projectedScale = p.scale,
            unitScale = unitScale,
            vehicleBearingDeg = vehicleBearingDeg,
            camera = camera,
            pulseProgress = pulseProgress
        )
        return
    }

    val (vehEast, vehNorth) = GeoMath.toLocalMeters(position, camera.centerLat, camera.centerLon)
    val vbRad = Math.toRadians(vehicleBearingDeg.toDouble())
    val cosV = cos(vbRad).toFloat()
    val sinV = sin(vbRad).toFloat()

    fun projLocal(vr: Float, vf: Float, vh: Float): ProjectedPoint? {
        val r = vr * unitScale
        val f = vf * unitScale
        val h = vh * unitScale
        val east = vehEast + r * cosV + f * sinV
        val north = vehNorth - r * sinV + f * cosV
        return projection.projectLocal(east, north, h)
    }

    // Headlight beam cone projected on asphalt ahead
    val beamStartF = if (avatar == VehicleAvatar.BUS) 21f else 14f
    val beamOrigin = projLocal(0f, beamStartF, 0.5f)
    val beamLeft = projLocal(-21f, beamStartF + 64f, 0.5f)
    val beamRight = projLocal(21f, beamStartF + 64f, 0.5f)
    if (beamOrigin != null && beamLeft != null && beamRight != null) {
        val beamPath = Path().apply {
            moveTo(beamOrigin.x, beamOrigin.y)
            lineTo(beamLeft.x, beamLeft.y)
            lineTo(beamRight.x, beamRight.y)
            close()
        }
        drawPath(
            path = beamPath,
            brush = Brush.radialGradient(
                colors = listOf(Color(0x4DFFF7C2), Color.Transparent),
                center = Offset(beamOrigin.x, beamOrigin.y),
                radius = 105f
            )
        )
    }

    when (avatar) {
        VehicleAvatar.CAR -> draw3DCar(::projLocal, palette)
        VehicleAvatar.MOTOR -> draw3DMotorcycle(::projLocal, palette)
        VehicleAvatar.BUS -> drawRealisticBusMarker(
            busBitmap = busMarkerBitmap,
            center = center,
            projectedScale = p.scale,
            unitScale = unitScale,
            vehicleBearingDeg = vehicleBearingDeg,
            camera = camera
        )
        VehicleAvatar.ARROW -> Unit
    }
}

private fun DrawScope.drawRealisticBusMarker(
    busBitmap: ImageBitmap,
    center: Offset,
    projectedScale: Float,
    unitScale: Float,
    vehicleBearingDeg: Float,
    camera: MapCamera3D
) {
    val relAngleDeg = vehicleBearingDeg - camera.bearingDeg
    val tiltScaleY = if (camera.pitchDeg > 5f) {
        cos(Math.toRadians(camera.pitchDeg.toDouble())).toFloat().coerceIn(0.72f, 0.94f)
    } else {
        1f
    }

    val dstHeightPx = (48f * unitScale * projectedScale).coerceIn(112f, 216f).roundToInt()
    val aspect = busBitmap.width.toFloat() / busBitmap.height.toFloat().coerceAtLeast(1f)
    val dstWidthPx = (dstHeightPx * aspect).roundToInt().coerceAtLeast(28)

    val topLeftX = (center.x - dstWidthPx * 0.5f).roundToInt()
    val topLeftY = (center.y - dstHeightPx * 0.5f).roundToInt()

    // Soft ground shadow slightly below center in screen space for 3D depth
    val shadowCenter = Offset(center.x, center.y + 7f * tiltScaleY)
    withTransform({
        scale(scaleX = 1f, scaleY = tiltScaleY, pivot = shadowCenter)
        rotate(degrees = relAngleDeg, pivot = shadowCenter)
    }) {
        drawRoundRect(
            color = Color.Black.copy(alpha = 0.24f),
            topLeft = Offset(
                shadowCenter.x - dstWidthPx * 0.56f,
                shadowCenter.y - dstHeightPx * 0.49f
            ),
            size = Size(dstWidthPx * 1.12f, dstHeightPx * 0.98f),
            cornerRadius = CornerRadius(dstWidthPx * 0.34f, dstWidthPx * 0.34f)
        )
        drawRoundRect(
            color = Color.Black.copy(alpha = 0.28f),
            topLeft = Offset(
                shadowCenter.x - dstWidthPx * 0.48f,
                shadowCenter.y - dstHeightPx * 0.46f
            ),
            size = Size(dstWidthPx * 0.96f, dstHeightPx * 0.92f),
            cornerRadius = CornerRadius(dstWidthPx * 0.28f, dstWidthPx * 0.28f)
        )
    }

    // Realistic top-down orange tour bus sprite aligned to vehicle bearing and pitched ground plane
    withTransform({
        scale(scaleX = 1f, scaleY = tiltScaleY, pivot = center)
        rotate(degrees = relAngleDeg, pivot = center)
    }) {
        drawImage(
            image = busBitmap,
            dstOffset = IntOffset(topLeftX, topLeftY),
            dstSize = IntSize(dstWidthPx, dstHeightPx),
            filterQuality = FilterQuality.High
        )
    }
}

private fun DrawScope.draw3DBox(
    proj: (Float, Float, Float) -> ProjectedPoint?,
    minR: Float,
    maxR: Float,
    minF: Float,
    maxF: Float,
    minH: Float,
    maxH: Float,
    topColor: Color,
    frontColor: Color,
    rearColor: Color,
    leftColor: Color,
    rightColor: Color,
    outlineColor: Color? = null
) {
    val bFL = proj(minR, maxF, minH) ?: return
    val bFR = proj(maxR, maxF, minH) ?: return
    val bRL = proj(minR, minF, minH) ?: return
    val bRR = proj(maxR, minF, minH) ?: return

    val tFL = proj(minR, maxF, maxH) ?: return
    val tFR = proj(maxR, maxF, maxH) ?: return
    val tRL = proj(minR, minF, maxH) ?: return
    val tRR = proj(maxR, minF, maxH) ?: return

    data class Face(val pts: List<ProjectedPoint>, val color: Color, val avgZ: Float)

    val faces = listOf(
        Face(listOf(bFL, bFR, tFR, tFL), frontColor, (bFL.zEye + bFR.zEye + tFR.zEye + tFL.zEye) * 0.25f),
        Face(listOf(bRR, bRL, tRL, tRR), rearColor, (bRR.zEye + bRL.zEye + tRL.zEye + tRR.zEye) * 0.25f),
        Face(listOf(bRL, bFL, tFL, tRL), leftColor, (bRL.zEye + bFL.zEye + tFL.zEye + tRL.zEye) * 0.25f),
        Face(listOf(bFR, bRR, tRR, tFR), rightColor, (bFR.zEye + bRR.zEye + tRR.zEye + tFR.zEye) * 0.25f),
        Face(listOf(tFL, tFR, tRR, tRL), topColor, (tFL.zEye + tFR.zEye + tRR.zEye + tRL.zEye) * 0.25f)
    ).sortedByDescending { it.avgZ }

    faces.forEach { face ->
        val path = Path().apply {
            moveTo(face.pts[0].x, face.pts[0].y)
            lineTo(face.pts[1].x, face.pts[1].y)
            lineTo(face.pts[2].x, face.pts[2].y)
            lineTo(face.pts[3].x, face.pts[3].y)
            close()
        }
        drawPath(path, color = face.color)
        if (outlineColor != null) {
            drawPath(path, color = outlineColor, style = Stroke(width = 1.4f, join = StrokeJoin.Round))
        }
    }
}

private fun DrawScope.draw3DCar(
    proj: (Float, Float, Float) -> ProjectedPoint?,
    palette: NavMapPalette
) {
    // Ground drop shadow
    draw3DBox(
        proj = proj,
        minR = -11.5f, maxR = 11.5f, minF = -20f, maxF = 20f, minH = 0.2f, maxH = 0.6f,
        topColor = Color.Black.copy(alpha = 0.42f),
        frontColor = Color.Transparent, rearColor = Color.Transparent,
        leftColor = Color.Transparent, rightColor = Color.Transparent
    )

    val bodyTop = palette.vehicleBody
    val bodySide = Color(0xFFC75404)
    val bodyFront = Color(0xFFFF9345)
    val bodyRear = Color(0xFF9A3E00)

    // Wheels (4 dark tires)
    val wheelColor = Color(0xFF111827)
    draw3DBox(proj, -11.2f, -8.5f, 8f, 15f, 0.5f, 4.8f, wheelColor, wheelColor, wheelColor, wheelColor, wheelColor)
    draw3DBox(proj, 8.5f, 11.2f, 8f, 15f, 0.5f, 4.8f, wheelColor, wheelColor, wheelColor, wheelColor, wheelColor)
    draw3DBox(proj, -11.2f, -8.5f, -15f, -8f, 0.5f, 4.8f, wheelColor, wheelColor, wheelColor, wheelColor, wheelColor)
    draw3DBox(proj, 8.5f, 11.2f, -15f, -8f, 0.5f, 4.8f, wheelColor, wheelColor, wheelColor, wheelColor, wheelColor)

    // Lower sedan chassis
    draw3DBox(
        proj = proj,
        minR = -10f, maxR = 10f, minF = -18.5f, maxF = 18.5f, minH = 1.8f, maxH = 8.2f,
        topColor = bodyTop,
        frontColor = bodyFront,
        rearColor = bodyRear,
        leftColor = bodySide,
        rightColor = bodySide,
        outlineColor = Color.White.copy(alpha = 0.45f)
    )

    // Upper tinted cabin / greenhouse
    draw3DBox(
        proj = proj,
        minR = -7.6f, maxR = 7.6f, minF = -12f, maxF = 5.5f, minH = 8.2f, maxH = 14.2f,
        topColor = Color.White.copy(alpha = 0.94f),
        frontColor = Color(0xFF0F172A),
        rearColor = Color(0xFF1E293B),
        leftColor = Color(0xFF1E293B),
        rightColor = Color(0xFF1E293B),
        outlineColor = bodyTop.copy(alpha = 0.7f)
    )

    // Headlights & Taillights
    listOf(-6.8f, 6.8f).forEach { rx ->
        proj(rx, 18.8f, 5.2f)?.let { hl ->
            drawCircle(Color(0xFFFFF8C5), radius = 3.5f, center = Offset(hl.x, hl.y))
        }
        proj(rx, -18.8f, 5.4f)?.let { tl ->
            drawCircle(HazardRed, radius = 3.6f, center = Offset(tl.x, tl.y))
        }
    }
}

private fun DrawScope.draw3DMotorcycle(
    proj: (Float, Float, Float) -> ProjectedPoint?,
    palette: NavMapPalette
) {
    // Ground shadow
    draw3DBox(
        proj = proj,
        minR = -6.5f, maxR = 6.5f, minF = -18f, maxF = 18f, minH = 0.2f, maxH = 0.5f,
        topColor = Color.Black.copy(alpha = 0.4f),
        frontColor = Color.Transparent, rearColor = Color.Transparent,
        leftColor = Color.Transparent, rightColor = Color.Transparent
    )

    val tireColor = Color(0xFF0F172A)
    // Front & rear tires
    draw3DBox(proj, -2.6f, 2.6f, 9f, 17f, 0.5f, 6.5f, tireColor, tireColor, tireColor, tireColor, tireColor)
    draw3DBox(proj, -2.8f, 2.8f, -17f, -9f, 0.5f, 6.5f, tireColor, tireColor, tireColor, tireColor, tireColor)

    // Sport fairing & tank
    val bikeAccent = NeonMint
    draw3DBox(
        proj = proj,
        minR = -4.5f, maxR = 4.5f, minF = -13f, maxF = 13f, minH = 4f, maxH = 10.5f,
        topColor = bikeAccent,
        frontColor = Color(0xFF00B865),
        rearColor = Color(0xFF00874A),
        leftColor = Color(0xFF009E57),
        rightColor = Color(0xFF009E57),
        outlineColor = Color.White.copy(alpha = 0.55f)
    )

    // Handlebars
    draw3DBox(
        proj = proj,
        minR = -9.5f, maxR = 9.5f, minF = 7.5f, maxF = 9.8f, minH = 10.5f, maxH = 12.2f,
        topColor = Color(0xFFE2E8F0),
        frontColor = Color(0xFF94A3B8), rearColor = Color(0xFF64748B),
        leftColor = Color(0xFF475569), rightColor = Color(0xFF475569)
    )

    // Rider jacket torso
    draw3DBox(
        proj = proj,
        minR = -4.8f, maxR = 4.8f, minF = -6f, maxF = 2.5f, minH = 10.5f, maxH = 16.5f,
        topColor = Color(0xFF1E293B),
        frontColor = Color(0xFF334155), rearColor = Color(0xFF0F172A),
        leftColor = Color(0xFF1E293B), rightColor = Color(0xFF1E293B),
        outlineColor = palette.vehicleBody.copy(alpha = 0.6f)
    )

    // Rider 3D helmet dome
    proj(0f, -1.2f, 19.2f)?.let { helmet ->
        drawCircle(Color.Black.copy(alpha = 0.3f), radius = 9.5f, center = Offset(helmet.x, helmet.y + 2f))
        drawCircle(Color.White, radius = 9.2f, center = Offset(helmet.x, helmet.y))
        drawCircle(palette.vehicleBody, radius = 6.5f, center = Offset(helmet.x, helmet.y - 1f))
    }

    // Bright center headlight & rear tail LED
    proj(0f, 13.5f, 8.2f)?.let { hl ->
        drawCircle(Color(0xFFFFF8C5), radius = 4.2f, center = Offset(hl.x, hl.y))
    }
    proj(0f, -13.5f, 8.2f)?.let { tl ->
        drawCircle(HazardRed, radius = 3.5f, center = Offset(tl.x, tl.y))
    }
}

private fun DrawScope.drawVehicleArrowPuck(
    center: Offset,
    projectedScale: Float,
    unitScale: Float,
    vehicleBearingDeg: Float,
    camera: MapCamera3D,
    pulseProgress: Float
) {
    val relAngleDeg = vehicleBearingDeg - camera.bearingDeg
    val tiltScaleY = if (camera.pitchDeg > 5f) {
        cos(Math.toRadians(camera.pitchDeg.toDouble())).toFloat().coerceIn(0.70f, 0.94f)
    } else {
        1f
    }
    val arrowScale = (unitScale * projectedScale * 0.28f).coerceIn(1.05f, 1.65f)
    val glowPulse = 0.5f - 0.5f * cos(pulseProgress * 2.0 * Math.PI).toFloat()

    val tip = Offset(center.x, center.y - 46f * arrowScale)
    val rightWing = Offset(center.x + 35f * arrowScale, center.y + 34f * arrowScale)
    val tailNotch = Offset(center.x, center.y + 18f * arrowScale)
    val leftWing = Offset(center.x - 35f * arrowScale, center.y + 34f * arrowScale)

    val arrowPath = Path().apply {
        moveTo(tip.x, tip.y)
        lineTo(rightWing.x, rightWing.y)
        lineTo(tailNotch.x, tailNotch.y)
        lineTo(leftWing.x, leftWing.y)
        close()
    }
    val leftFacetPath = Path().apply {
        moveTo(tip.x, tip.y)
        lineTo(tailNotch.x, tailNotch.y)
        lineTo(leftWing.x, leftWing.y)
        close()
    }
    val rightFacetPath = Path().apply {
        moveTo(tip.x, tip.y)
        lineTo(rightWing.x, rightWing.y)
        lineTo(tailNotch.x, tailNotch.y)
        close()
    }

    // Soft elevated 3D ground shadow
    val shadowCenter = Offset(center.x, center.y + 9f * tiltScaleY)
    withTransform({
        scale(scaleX = 1f, scaleY = tiltScaleY, pivot = shadowCenter)
        rotate(degrees = relAngleDeg, pivot = shadowCenter)
        translate(top = shadowCenter.y - center.y)
    }) {
        drawPath(
            path = arrowPath,
            color = Color.Black.copy(alpha = 0.34f)
        )
        drawPath(
            path = arrowPath,
            color = Color.Black.copy(alpha = 0.20f),
            style = Stroke(width = 10f * arrowScale, join = StrokeJoin.Round, cap = StrokeCap.Round)
        )
    }

    withTransform({
        scale(scaleX = 1f, scaleY = tiltScaleY, pivot = center)
        rotate(degrees = relAngleDeg, pivot = center)
    }) {
        // Ambient radiant orange aura behind the arrow
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(
                    Color(0xFFFF8F36).copy(alpha = 0.48f + glowPulse * 0.14f),
                    Color(0xFFFD7C20).copy(alpha = 0.22f + glowPulse * 0.08f),
                    Color.Transparent
                ),
                center = center,
                radius = (72f + glowPulse * 12f) * arrowScale
            ),
            radius = (72f + glowPulse * 12f) * arrowScale,
            center = center
        )

        // Multi-layered outer neon orange edge glow
        drawPath(
            path = arrowPath,
            color = Color(0xFFFD7C20).copy(alpha = 0.25f + glowPulse * 0.10f),
            style = Stroke(width = 22f * arrowScale, join = StrokeJoin.Round, cap = StrokeCap.Round)
        )
        drawPath(
            path = arrowPath,
            color = Color(0xFFFF9B42).copy(alpha = 0.54f + glowPulse * 0.14f),
            style = Stroke(width = 12f * arrowScale, join = StrokeJoin.Round, cap = StrokeCap.Round)
        )
        drawPath(
            path = arrowPath,
            color = Color(0xFFFFCC80).copy(alpha = 0.88f),
            style = Stroke(width = 5.5f * arrowScale, join = StrokeJoin.Round, cap = StrokeCap.Round)
        )

        // Rich sculpted orange gradient arrow fill
        drawPath(
            path = arrowPath,
            brush = Brush.linearGradient(
                colors = listOf(
                    Color(0xFFFFAA44),
                    Color(0xFFFD7C20),
                    Color(0xFFD64E00)
                ),
                start = tip,
                end = Offset(center.x, center.y + 36f * arrowScale)
            )
        )

        // 3D bevel facets + luminous central ridge
        drawPath(leftFacetPath, color = Color.White.copy(alpha = 0.16f))
        drawPath(rightFacetPath, color = Color(0xFF7C2700).copy(alpha = 0.18f))
        drawLine(
            color = Color(0xAAFFE9C7),
            start = tip,
            end = tailNotch,
            strokeWidth = 1.8f * arrowScale,
            cap = StrokeCap.Round
        )

        // Crisp glowing inner rim
        drawPath(
            path = arrowPath,
            color = Color(0xFFFFF4E2),
            style = Stroke(width = 2.4f * arrowScale, join = StrokeJoin.Round, cap = StrokeCap.Round)
        )
    }
}
