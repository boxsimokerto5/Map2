package com.example.map

import androidx.compose.ui.geometry.Offset
import kotlin.math.PI
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt

data class LatLon(val lat: Double, val lon: Double)

data class ProjectedPoint(
    val x: Float,
    val y: Float,
    val zEye: Float,
    val scale: Float
)

data class MapCamera3D(
    val centerLat: Double,
    val centerLon: Double,
    val bearingDeg: Float = 0f,
    val pitchDeg: Float = 56f,
    val zoom: Float = 1.0f,
    val anchorYFraction: Float = 0.68f,
    val focusNonce: Long = 0L
)

object GeoMath {
    private const val EARTH_RADIUS_M = 6371000.0
    private const val METERS_PER_DEG_LAT = 111320.0

    fun metersPerDegLon(lat: Double): Double =
        111320.0 * cos(Math.toRadians(lat)).coerceAtLeast(0.1)

    fun toLocalMeters(target: LatLon, originLat: Double, originLon: Double): Pair<Float, Float> {
        val east = ((target.lon - originLon) * metersPerDegLon(originLat)).toFloat()
        val north = ((target.lat - originLat) * METERS_PER_DEG_LAT).toFloat()
        return east to north
    }

    fun offsetByMeters(originLat: Double, originLon: Double, eastM: Double, northM: Double): LatLon {
        val dLat = northM / METERS_PER_DEG_LAT
        val dLon = eastM / metersPerDegLon(originLat)
        return LatLon(originLat + dLat, originLon + dLon)
    }

    fun haversineMeters(a: LatLon, b: LatLon): Double {
        val dLat = Math.toRadians(b.lat - a.lat)
        val dLon = Math.toRadians(b.lon - a.lon)
        val lat1 = Math.toRadians(a.lat)
        val lat2 = Math.toRadians(b.lat)
        val h = sin(dLat / 2).pow(2) + cos(lat1) * cos(lat2) * sin(dLon / 2).pow(2)
        return 2.0 * EARTH_RADIUS_M * atan2(sqrt(h), sqrt((1.0 - h).coerceAtLeast(0.0)))
    }

    fun bearingDegrees(from: LatLon, to: LatLon): Float {
        val lat1 = Math.toRadians(from.lat)
        val lat2 = Math.toRadians(to.lat)
        val dLon = Math.toRadians(to.lon - from.lon)
        val y = sin(dLon) * cos(lat2)
        val x = cos(lat1) * sin(lat2) - sin(lat1) * cos(lat2) * cos(dLon)
        val deg = Math.toDegrees(atan2(y, x))
        return normalizeAngle(deg.toFloat())
    }

    fun normalizeAngle(deg: Float): Float {
        var d = deg % 360f
        if (d < 0f) d += 360f
        return d
    }

    fun shortestAngleDelta(fromDeg: Float, toDeg: Float): Float {
        var diff = (toDeg - fromDeg + 540f) % 360f - 180f
        if (diff < -180f) diff += 360f
        return diff
    }

    fun lerpAngle(fromDeg: Float, toDeg: Float, t: Float): Float {
        return normalizeAngle(fromDeg + shortestAngleDelta(fromDeg, toDeg) * t.coerceIn(0f, 1f))
    }

    fun compassDirectionLabel(bearingDeg: Float): String {
        val deg = normalizeAngle(bearingDeg)
        return when {
            deg < 22.5f || deg >= 337.5f -> "Utara"
            deg < 67.5f -> "Timur Laut"
            deg < 112.5f -> "Timur"
            deg < 157.5f -> "Tenggara"
            deg < 202.5f -> "Selatan"
            deg < 247.5f -> "Barat Daya"
            deg < 292.5f -> "Barat"
            else -> "Barat Laut"
        }
    }

    fun compassShortCode(bearingDeg: Float): String {
        val deg = normalizeAngle(bearingDeg)
        return when {
            deg < 22.5f || deg >= 337.5f -> "U"
            deg < 67.5f -> "TL"
            deg < 112.5f -> "T"
            deg < 157.5f -> "TG"
            deg < 202.5f -> "S"
            deg < 247.5f -> "BD"
            deg < 292.5f -> "B"
            else -> "BL"
        }
    }

    fun formatCoordinates(latLon: LatLon): String {
        return String.format(java.util.Locale.US, "%.5f, %.5f", latLon.lat, latLon.lon)
    }

    fun formatLatLonHemisphere(latLon: LatLon): String {
        val latDir = if (latLon.lat >= 0) "LU" else "LS"
        val lonDir = if (latLon.lon >= 0) "BT" else "BB"
        return String.format(
            java.util.Locale.US,
            "%.4f° %s • %.4f° %s",
            kotlin.math.abs(latLon.lat),
            latDir,
            kotlin.math.abs(latLon.lon),
            lonDir
        )
    }

    fun pointToSegmentDistanceMeters(p: LatLon, a: LatLon, b: LatLon): Double {
        val (px, py) = toLocalMeters(p, a.lat, a.lon)
        val (bx, by) = toLocalMeters(b, a.lat, a.lon)
        val lenSq = bx * bx + by * by
        if (lenSq <= 0.001f) return hypot(px.toDouble(), py.toDouble())
        val t = ((px * bx + py * by) / lenSq).coerceIn(0f, 1f)
        val projX = t * bx
        val projY = t * by
        return hypot((px - projX).toDouble(), (py - projY).toDouble())
    }

    fun offsetByBearing(origin: LatLon, bearingDeg: Float, distanceMeters: Double): LatLon {
        val rad = Math.toRadians(bearingDeg.toDouble())
        val east = sin(rad) * distanceMeters
        val north = cos(rad) * distanceMeters
        return offsetByMeters(origin.lat, origin.lon, east, north)
    }

    fun computeNavigationAutoZoom(
        speedKmh: Int,
        distanceToTurnMeters: Double,
        nextManeuver: ManeuverType?
    ): Float {
        // Sweet spot for Waze-style 3D chase perspective: shows wide street ahead + 3D buildings on both sides
        val speedRatio = ((speedKmh - 25f) / 55f).coerceIn(0f, 1f)
        val speedZoom = 1.55f - speedRatio * (1.55f - 1.15f)

        val isSignificantTurn = nextManeuver != null &&
            nextManeuver != ManeuverType.STRAIGHT &&
            nextManeuver != ManeuverType.START
        if (!isSignificantTurn || distanceToTurnMeters > 160.0) {
            return speedZoom
        }

        val turnFactor = ((160.0 - distanceToTurnMeters) / 115.0).toFloat().coerceIn(0f, 1f)
        val turnZoom = 1.95f
        return speedZoom + (turnZoom - speedZoom) * turnFactor
    }

    /**
     * Computes a smooth forward-looking bearing along a route polyline (~24–28 m ahead),
     * keeping the upcoming road pointing straight up ahead without micro-segment vertex jitter.
     */
    fun computePolylineLookaheadBearing(
        polyline: List<LatLon>,
        segmentIndex: Int = 0,
        distanceIntoSegmentM: Double = 0.0,
        lookaheadMeters: Double = 26.0
    ): Float? {
        if (polyline.size < 2) return null
        val safeSeg = segmentIndex.coerceIn(0, polyline.lastIndex - 1)
        val segStart = polyline[safeSeg]
        val segEnd = polyline[safeSeg + 1]
        val segLen = haversineMeters(segStart, segEnd).coerceAtLeast(0.5)
        val frac = (distanceIntoSegmentM / segLen).coerceIn(0.0, 1.0)
        val currentPos = LatLon(
            lat = segStart.lat + (segEnd.lat - segStart.lat) * frac,
            lon = segStart.lon + (segEnd.lon - segStart.lon) * frac
        )

        var remaining = lookaheadMeters.coerceAtLeast(4.0)
        val remInCurrent = segLen * (1.0 - frac)
        if (remInCurrent >= remaining) {
            val targetFrac = ((distanceIntoSegmentM + remaining) / segLen).coerceIn(0.0, 1.0)
            val lookPos = LatLon(
                lat = segStart.lat + (segEnd.lat - segStart.lat) * targetFrac,
                lon = segStart.lon + (segEnd.lon - segStart.lon) * targetFrac
            )
            return if (haversineMeters(currentPos, lookPos) > 0.5) bearingDegrees(currentPos, lookPos) else null
        }

        remaining -= remInCurrent
        var idx = safeSeg + 1
        while (idx < polyline.lastIndex) {
            val a = polyline[idx]
            val b = polyline[idx + 1]
            val len = haversineMeters(a, b)
            if (len >= remaining && len > 0.5) {
                val t = (remaining / len).coerceIn(0.0, 1.0)
                val lookPos = LatLon(a.lat + (b.lat - a.lat) * t, a.lon + (b.lon - a.lon) * t)
                return if (haversineMeters(currentPos, lookPos) > 0.5) bearingDegrees(currentPos, lookPos) else null
            }
            remaining -= len
            idx++
        }

        val endPt = polyline.last()
        return if (haversineMeters(currentPos, endPt) > 0.5) {
            bearingDegrees(currentPos, endPt)
        } else {
            bearingDegrees(polyline[polyline.lastIndex - 1], endPt)
        }
    }

    data class MapScaleInfo(
        val meters: Int,
        val label: String,
        val widthPx: Float
    )

    fun computeMapScaleBar(
        zoom: Float,
        maxBarWidthPx: Float,
        screenHeightPx: Float = 2200f,
        useImperial: Boolean = false
    ): MapScaleInfo {
        val zoomClamped = zoom.coerceIn(0.18f, 3.2f)
        val camDist = 640f / zoomClamped
        val focalPx = screenHeightPx.coerceAtLeast(600f) * 1.15f
        val metersPerPx = (camDist / focalPx).coerceAtLeast(0.05f)
        val maxMeters = (maxBarWidthPx.coerceAtLeast(40f) * metersPerPx)

        if (useImperial) {
            val maxFeet = maxMeters * 3.28084f
            val feetSteps = intArrayOf(50, 100, 200, 500, 1000, 2640, 5280, 10560, 26400)
            val snappedFeet = feetSteps.lastOrNull { it <= maxFeet } ?: feetSteps.first()
            val label = when {
                snappedFeet == 2640 -> "0.5 mi"
                snappedFeet >= 5280 -> "${snappedFeet / 5280} mi"
                else -> "$snappedFeet ft"
            }
            val snappedMetersFloat = snappedFeet / 3.28084f
            val widthPx = (snappedMetersFloat / metersPerPx).coerceIn(28f, maxBarWidthPx.coerceAtLeast(28f))
            return MapScaleInfo(meters = snappedMetersFloat.toInt(), label = label, widthPx = widthPx)
        }

        val steps = intArrayOf(10, 20, 50, 100, 200, 500, 1000, 2000, 5000, 10000)
        val snappedMeters = steps.lastOrNull { it <= maxMeters } ?: steps.first()
        val label = if (snappedMeters >= 1000) {
            "${snappedMeters / 1000} km"
        } else {
            "$snappedMeters m"
        }
        val widthPx = (snappedMeters / metersPerPx).coerceIn(28f, maxBarWidthPx.coerceAtLeast(28f))
        return MapScaleInfo(meters = snappedMeters, label = label, widthPx = widthPx)
    }

    fun classifyGpsStatus(
        hasLocationPermission: Boolean,
        hasRealGpsFix: Boolean,
        gpsAccuracyMeters: Float,
        isSimulatingDrive: Boolean
    ): GpsSignalStatus = when {
        isSimulatingDrive -> GpsSignalStatus.SIMULATING
        !hasLocationPermission -> GpsSignalStatus.NO_PERMISSION
        !hasRealGpsFix -> GpsSignalStatus.SEARCHING
        gpsAccuracyMeters <= 15f -> GpsSignalStatus.ACCURATE
        gpsAccuracyMeters <= 40f -> GpsSignalStatus.MODERATE
        else -> GpsSignalStatus.WEAK
    }

    fun computeUpcomingTurnGuidance(
        steps: List<RouteStep>,
        activeStepIndex: Int,
        distanceToNextVertexMeters: Double
    ): LaneGuidanceInfo {
        if (steps.isEmpty()) {
            return LaneGuidanceInfo(
                upcomingStep = null,
                distanceToUpcomingTurnMeters = distanceToNextVertexMeters.coerceAtLeast(0.0),
                afterTurnStep = null,
                distanceAfterTurnMeters = 0.0,
                highlightedLanes = setOf(1),
                laneInstruction = "Tetap di jalur lurus",
                isApproachingTurn = false
            )
        }

        val safeActive = activeStepIndex.coerceIn(0, steps.lastIndex)
        if (safeActive >= steps.lastIndex) {
            val last = steps.last()
            return LaneGuidanceInfo(
                upcomingStep = last,
                distanceToUpcomingTurnMeters = 0.0,
                afterTurnStep = null,
                distanceAfterTurnMeters = 0.0,
                highlightedLanes = setOf(2),
                laneInstruction = "Siap menepi di tujuan",
                isApproachingTurn = true
            )
        }

        var distAccum = distanceToNextVertexMeters.coerceAtLeast(0.0)
        var turnIdx = safeActive + 1
        while (turnIdx < steps.lastIndex &&
            (steps[turnIdx].maneuver == ManeuverType.STRAIGHT || steps[turnIdx].maneuver == ManeuverType.START)
        ) {
            distAccum += steps[turnIdx].distanceToNextMeters.coerceAtLeast(0.0)
            turnIdx++
        }

        val upcoming = steps[turnIdx]
        var afterDist = 0.0
        var afterIdx: Int? = null
        if (turnIdx < steps.lastIndex) {
            var cursor = turnIdx + 1
            afterDist += upcoming.distanceToNextMeters.coerceAtLeast(0.0)
            while (cursor < steps.lastIndex &&
                (steps[cursor].maneuver == ManeuverType.STRAIGHT || steps[cursor].maneuver == ManeuverType.START)
            ) {
                afterDist += steps[cursor].distanceToNextMeters.coerceAtLeast(0.0)
                cursor++
            }
            afterIdx = cursor
        }
        val afterStep = afterIdx?.let { steps.getOrNull(it) }

        val (lanes, laneText) = when (upcoming.maneuver) {
            ManeuverType.LEFT, ManeuverType.SHARP_LEFT -> setOf(0) to "Gunakan lajur kiri"
            ManeuverType.SLIGHT_LEFT -> setOf(0, 1) to "Ambil lajur kiri / tengah"
            ManeuverType.RIGHT, ManeuverType.SHARP_RIGHT -> setOf(2) to "Gunakan lajur kanan"
            ManeuverType.SLIGHT_RIGHT -> setOf(1, 2) to "Ambil lajur tengah / kanan"
            ManeuverType.ROUNDABOUT -> setOf(0, 1) to "Masuk lajur bundaran"
            ManeuverType.ARRIVE -> setOf(2) to "Siap menepi di tujuan"
            ManeuverType.STRAIGHT, ManeuverType.START -> setOf(1) to "Tetap di lajur lurus"
        }

        val isSignificantTurn = upcoming.maneuver != ManeuverType.STRAIGHT &&
            upcoming.maneuver != ManeuverType.START
        val approaching = isSignificantTurn && distAccum <= 180.0

        return LaneGuidanceInfo(
            upcomingStep = upcoming,
            distanceToUpcomingTurnMeters = distAccum,
            afterTurnStep = afterStep,
            distanceAfterTurnMeters = afterDist,
            highlightedLanes = lanes,
            laneInstruction = laneText,
            isApproachingTurn = approaching
        )
    }
}

enum class GpsSignalStatus {
    NO_PERMISSION,
    SEARCHING,
    ACCURATE,
    MODERATE,
    WEAK,
    SIMULATING
}

data class LaneGuidanceInfo(
    val upcomingStep: RouteStep?,
    val distanceToUpcomingTurnMeters: Double,
    val afterTurnStep: RouteStep?,
    val distanceAfterTurnMeters: Double,
    val highlightedLanes: Set<Int>,
    val laneInstruction: String,
    val isApproachingTurn: Boolean
)

class Projection3D(
    val camera: MapCamera3D,
    val width: Float,
    val height: Float
) {
    private val bearingRad = Math.toRadians(camera.bearingDeg.toDouble())
    private val cosB = cos(bearingRad).toFloat()
    private val sinB = sin(bearingRad).toFloat()

    private val pitchRad = Math.toRadians(camera.pitchDeg.coerceIn(0f, 64f).toDouble())
    private val cosP = cos(pitchRad).toFloat()
    private val sinP = sin(pitchRad).toFloat()

    private val zoomClamped = camera.zoom.coerceIn(0.18f, 3.2f)
    private val camDist = 640f / zoomClamped
    private val focalPx = (height.coerceAtLeast(600f)) * 1.15f
    private val centerX = width * 0.5f
    private val anchorY = height * camera.anchorYFraction

    val horizonY: Float
        get() {
            if (camera.pitchDeg < 8f) return -height
            val raw = anchorY - (cosP / sinP.coerceAtLeast(0.05f)) * focalPx
            return raw.coerceIn(-height * 0.3f, height * 0.34f)
        }

    fun project(lat: Double, lon: Double, elevationMeters: Float = 0f): ProjectedPoint? {
        val (east, north) = GeoMath.toLocalMeters(
            LatLon(lat, lon),
            camera.centerLat,
            camera.centerLon
        )
        return projectLocal(east, north, elevationMeters)
    }

    fun projectLocal(eastM: Float, northM: Float, elevationMeters: Float = 0f): ProjectedPoint? {
        val camRight = eastM * cosB - northM * sinB
        val camForward = eastM * sinB + northM * cosB

        val zEye = camDist + camForward * sinP - elevationMeters * cosP
        if (zEye < 38f) return null

        val yUp = camForward * cosP + elevationMeters * sinP
        val scale = focalPx / zEye
        val sx = centerX + camRight * scale
        val sy = anchorY - yUp * scale
        return ProjectedPoint(sx, sy, zEye, scale)
    }

    /**
     * Converts a 2D screen drag delta (dx, dy) into world (dLat, dLon) pan movement
     * accounting for camera bearing and 3D tilt scale.
     */
    fun screenPanToLatLonDelta(dxPx: Float, dyPx: Float): Pair<Double, Double> {
        val metersPerPx = camDist / focalPx
        val rightDelta = -dxPx * metersPerPx
        val forwardDelta = (dyPx * metersPerPx) / cosP.coerceAtLeast(0.35f)

        val eastM = rightDelta * cosB + forwardDelta * sinB
        val northM = -rightDelta * sinB + forwardDelta * cosB

        val dLat = northM / 111320.0
        val dLon = eastM / GeoMath.metersPerDegLon(camera.centerLat)
        return dLat to dLon
    }

    /**
     * Converts a 2D screen tap/long-press coordinate (sx, sy) back to a ground-plane LatLon,
     * accounting for 3D perspective pitch, camera bearing, and zoom.
     */
    fun unprojectScreenToLatLon(sx: Float, sy: Float): LatLon? {
        val dy = anchorY - sy
        val denom = focalPx * cosP - dy * sinP
        if (denom <= focalPx * 0.08f) return null

        val camForward = (dy * camDist) / denom
        val zEye = camDist + camForward * sinP
        if (zEye < 38f) return null

        val scale = focalPx / zEye
        val camRight = (sx - centerX) / scale

        val eastM = camRight * cosB + camForward * sinB
        val northM = -camRight * sinB + camForward * cosB
        if (hypot(eastM.toDouble(), northM.toDouble()) > 30_000.0) return null

        return GeoMath.offsetByMeters(
            camera.centerLat,
            camera.centerLon,
            eastM.toDouble(),
            northM.toDouble()
        )
    }

    fun distanceToCamera(lat: Double, lon: Double): Float {
        val (east, north) = GeoMath.toLocalMeters(
            LatLon(lat, lon),
            camera.centerLat,
            camera.centerLon
        )
        val camForward = east * sinB + north * cosB
        val camRight = east * cosB - north * sinB
        return (camDist + camForward * sinP) + kotlin.math.abs(camRight) * 0.05f
    }

    fun toOffset(p: ProjectedPoint): Offset = Offset(p.x, p.y)
}
