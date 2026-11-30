package com.example

import com.example.data.local.DistanceUnit
import com.example.data.local.HazardReportEntity
import com.example.map.GeoMath
import com.example.map.LatLon
import com.example.map.ManeuverType
import com.example.map.MapCamera3D
import com.example.map.OfflineCityPackCatalog
import com.example.map.OfflineRouter
import com.example.map.Projection3D
import com.example.map.WaypointStop
import com.example.ui.formatDistanceMeters
import com.example.ui.formatSpeedValue
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ExampleUnitTest {
  @Test
  fun addition_isCorrect() {
    assertEquals(4, 2 + 2)
  }

  @Test
  fun projection3D_unprojectRoundTripsIn2DAndRotated3D() {
    val cameras = listOf(
      MapCamera3D(-7.2620, 112.7410, bearingDeg = 0f, pitchDeg = 0f, zoom = 1.0f, anchorYFraction = 0.50f),
      MapCamera3D(-7.2620, 112.7410, bearingDeg = 42f, pitchDeg = 58f, zoom = 1.25f, anchorYFraction = 0.68f),
      MapCamera3D(-7.2620, 112.7410, bearingDeg = 215f, pitchDeg = 54f, zoom = 0.85f, anchorYFraction = 0.68f)
    )
    val target = LatLon(-7.2598, 112.7435)

    cameras.forEach { cam ->
      val proj = Projection3D(cam, 1080f, 2200f)
      val screen = proj.project(target.lat, target.lon, elevationMeters = 0f)
      assertNotNull(screen)
      val recovered = proj.unprojectScreenToLatLon(screen!!.x, screen.y)
      assertNotNull(recovered)
      val errorMeters = GeoMath.haversineMeters(target, recovered!!)
      assertTrue("Expected < 0.5m round-trip error, got $errorMeters m", errorMeters < 0.5)
    }
  }

  @Test
  fun projection3D_unprojectAboveHorizonReturnsNull() {
    val cam = MapCamera3D(-7.2620, 112.7410, bearingDeg = 0f, pitchDeg = 58f, zoom = 1.0f)
    val proj = Projection3D(cam, 1080f, 2200f)
    assertNull(proj.unprojectScreenToLatLon(540f, 20f))
  }

  @Test
  fun navigationAutoZoom_zoomsOutAtHighSpeedAndInNearTurns() {
    val slowCruising = GeoMath.computeNavigationAutoZoom(
      speedKmh = 20,
      distanceToTurnMeters = 350.0,
      nextManeuver = ManeuverType.STRAIGHT
    )
    val fastHighway = GeoMath.computeNavigationAutoZoom(
      speedKmh = 85,
      distanceToTurnMeters = 450.0,
      nextManeuver = ManeuverType.STRAIGHT
    )
    val approachingTurn = GeoMath.computeNavigationAutoZoom(
      speedKmh = 50,
      distanceToTurnMeters = 35.0,
      nextManeuver = ManeuverType.LEFT
    )

    assertTrue("High speed ($fastHighway) should zoom wider (smaller) than slow ($slowCruising)", fastHighway < slowCruising)
    assertTrue("Approaching turn ($approachingTurn) should zoom closer (larger) than slow cruising ($slowCruising)", approachingTurn > slowCruising)
  }

  @Test
  fun mapScaleBar_scalesMetricStepsProportionallyWithZoom() {
    val zoomedOut = GeoMath.computeMapScaleBar(zoom = 0.3f, maxBarWidthPx = 300f)
    val zoomedIn = GeoMath.computeMapScaleBar(zoom = 2.0f, maxBarWidthPx = 300f)

    assertTrue("Zoomed-out meters (${zoomedOut.meters}) should exceed zoomed-in (${zoomedIn.meters})", zoomedOut.meters > zoomedIn.meters)
    assertTrue(zoomedOut.widthPx in 28f..300f)
    assertTrue(zoomedIn.widthPx in 28f..300f)
  }

  @Test
  fun mapScaleBar_supportsImperialUnits() {
    val zoomedOut = GeoMath.computeMapScaleBar(zoom = 0.25f, maxBarWidthPx = 300f, useImperial = true)
    val zoomedIn = GeoMath.computeMapScaleBar(zoom = 2.0f, maxBarWidthPx = 300f, useImperial = true)

    assertTrue(
      "Expected imperial label ft or mi, got ${zoomedOut.label}",
      zoomedOut.label.endsWith("mi") || zoomedOut.label.endsWith("ft")
    )
    assertTrue(
      "Expected imperial label ft or mi, got ${zoomedIn.label}",
      zoomedIn.label.endsWith("mi") || zoomedIn.label.endsWith("ft")
    )
    assertTrue(zoomedOut.meters >= zoomedIn.meters)
  }

  @Test
  fun unitFormatters_convertMetricAndImperialAccurately() {
    assertEquals("450 m", formatDistanceMeters(450.0, DistanceUnit.KM))
    assertEquals("1.5 km", formatDistanceMeters(1500.0, DistanceUnit.KM))
    assertEquals("328 ft", formatDistanceMeters(100.0, DistanceUnit.MILES))
    assertEquals("1.0 mil", formatDistanceMeters(1609.344, DistanceUnit.MILES))

    assertEquals(60, formatSpeedValue(60, DistanceUnit.KM))
    assertEquals(37, formatSpeedValue(60, DistanceUnit.MILES))
  }

  @Test
  fun multiStopRouter_stitchesLegsWithAlignedStepsAndPolyline() {
    val pack = OfflineCityPackCatalog.getPack("surabaya_center")
    val origin = LatLon(-7.2674, 112.7410)
    val stopPoi = pack.pois.first()
    val destPoi = pack.pois.last()

    val waypoint = WaypointStop(
      id = "wp_test_1",
      name = stopPoi.name,
      address = stopPoi.address,
      latLon = LatLon(stopPoi.lat, stopPoi.lon)
    )

    val routes = OfflineRouter.findMultiStopRoutes(
      pack = pack,
      origin = origin,
      waypoints = listOf(waypoint),
      destination = LatLon(destPoi.lat, destPoi.lon),
      destinationName = destPoi.name,
      destinationAddress = destPoi.address,
      hazards = emptyList(),
      avoidHazards = false
    )

    assertTrue("Expected multi-stop route", routes.isNotEmpty())
    val route = routes.first()
    assertEquals(route.polyline.size, route.steps.size)
    assertEquals(ManeuverType.START, route.steps.first().maneuver)
    assertEquals(ManeuverType.ARRIVE, route.steps.last().maneuver)
    assertTrue(
      "Expected waypoint instruction mentioning ${stopPoi.name}",
      route.steps.any { it.instruction.contains("Singgah 1: ${stopPoi.name}") }
    )
    assertEquals(2, route.stopEtas.size)
    assertFalse(route.stopEtas.first().isFinalDestination)
    assertTrue(route.stopEtas.last().isFinalDestination)
    assertTrue(route.stopEtas.last().cumulativeDurationSeconds >= route.stopEtas.first().cumulativeDurationSeconds)
    assertTrue(route.stopEtas.last().cumulativeDistanceMeters >= route.stopEtas.first().cumulativeDistanceMeters)
    assertEquals(route.estimatedDurationSeconds, route.stopEtas.last().cumulativeDurationSeconds)
    assertEquals(route.totalDistanceMeters, route.stopEtas.last().cumulativeDistanceMeters, 0.01)
  }

  @Test
  fun router_detectsOnRouteHazardsInOrderAndExcludesFarHazards() {
    val pack = OfflineCityPackCatalog.getPack("surabaya_center")
    val origin = LatLon(-7.2674, 112.7410)
    val destPoi = pack.pois.last()
    val destination = LatLon(destPoi.lat, destPoi.lon)

    val baselineRoutes = OfflineRouter.findRoutes(
      pack = pack,
      origin = origin,
      destination = destination,
      destinationName = destPoi.name,
      destinationAddress = destPoi.address,
      hazards = emptyList(),
      avoidHazards = false
    )
    assertTrue("Expected baseline route", baselineRoutes.isNotEmpty())
    val baselinePolyline = baselineRoutes.first().polyline
    assertTrue("Expected at least 3 points in polyline", baselinePolyline.size >= 3)

    val earlyPoint = baselinePolyline[1]
    val latePoint = baselinePolyline[baselinePolyline.size - 2]
    val farOffRoute = LatLon(-7.4500, 112.9500)

    val hazards = listOf(
      HazardReportEntity(
        id = "hz_late",
        type = "POLICE",
        title = "Razia Dekat Tujuan",
        roadName = "Jl. Akhir",
        lat = latePoint.lat,
        lon = latePoint.lon,
        regionId = pack.regionId,
        upvotes = 4
      ),
      HazardReportEntity(
        id = "hz_early",
        type = "TRAFFIC",
        title = "Macet Awal",
        roadName = "Jl. Awal",
        lat = earlyPoint.lat,
        lon = earlyPoint.lon,
        regionId = pack.regionId,
        upvotes = 7
      ),
      HazardReportEntity(
        id = "hz_far",
        type = "POTHOLE",
        title = "Lubang Jauh",
        roadName = "Jl. Luar Kota",
        lat = farOffRoute.lat,
        lon = farOffRoute.lon,
        regionId = pack.regionId,
        upvotes = 2
      )
    )

    val routesWithHazards = OfflineRouter.findRoutes(
      pack = pack,
      origin = origin,
      destination = destination,
      destinationName = destPoi.name,
      destinationAddress = destPoi.address,
      hazards = hazards,
      avoidHazards = false
    )
    assertTrue(routesWithHazards.isNotEmpty())
    val evaluated = routesWithHazards.first()
    val detectedIds = evaluated.routeHazards.map { it.hazardId }

    assertTrue("Expected far hazard to be excluded from routeHazards", "hz_far" !in detectedIds)
    assertTrue("Expected at least 1 avoided hazard", evaluated.avoidsHazardCount >= 1)
    if (evaluated.routeHazards.size >= 2) {
      val distances = evaluated.routeHazards.map { it.distanceAlongRouteMeters }
      assertTrue("Expected hazards sorted along route", distances == distances.sorted())
    }
    assertEquals(1, evaluated.stopEtas.size)
    assertTrue(evaluated.stopEtas.single().isFinalDestination)
  }

  @Test
  fun compassAndCoordinateFormatting_mapsBearingsAndLatLonCorrectly() {
    assertEquals("Utara", GeoMath.compassDirectionLabel(0f))
    assertEquals("Utara", GeoMath.compassDirectionLabel(355f))
    assertEquals("Timur Laut", GeoMath.compassDirectionLabel(45f))
    assertEquals("Timur", GeoMath.compassDirectionLabel(90f))
    assertEquals("Tenggara", GeoMath.compassDirectionLabel(135f))
    assertEquals("Selatan", GeoMath.compassDirectionLabel(180f))
    assertEquals("Barat Daya", GeoMath.compassDirectionLabel(225f))
    assertEquals("Barat", GeoMath.compassDirectionLabel(270f))
    assertEquals("Barat Laut", GeoMath.compassDirectionLabel(315f))

    assertEquals("TL", GeoMath.compassShortCode(45f))
    assertEquals("BD", GeoMath.compassShortCode(225f))

    val sample = LatLon(-7.26740, 112.74100)
    assertEquals("-7.26740, 112.74100", GeoMath.formatCoordinates(sample))
    val hemi = GeoMath.formatLatLonHemisphere(sample)
    assertTrue("Expected LS in $hemi", hemi.contains("LS"))
    assertTrue("Expected BT in $hemi", hemi.contains("BT"))
  }
}
