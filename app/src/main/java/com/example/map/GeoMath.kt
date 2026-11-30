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
    val anchorYFraction: Float = 0.68f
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
}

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

    private val zoomClamped = camera.zoom.coerceIn(0.35f, 3.2f)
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
