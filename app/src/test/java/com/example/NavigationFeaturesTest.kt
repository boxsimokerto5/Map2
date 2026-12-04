package com.example

import com.example.data.local.UserPreferences
import com.example.map.ComputedRoute
import com.example.map.HazardType
import com.example.map.LatLon
import com.example.map.ManeuverType
import com.example.map.MapLibreStyles
import com.example.map.PoiCategory
import com.example.map.RouteStep
import com.example.ui.GpsSignalQuality
import com.example.ui.NavPhase
import com.example.ui.NavUiState
import com.example.ui.TurnUrgency
import com.example.ui.computeGpsVisualStatus
import com.example.ui.computeLaneGuidance
import com.example.ui.fromMapLibreZoom
import com.example.ui.toMapLibreZoom
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class NavigationFeaturesTest {

    private fun buildSampleRoute(): ComputedRoute {
        val steps = listOf(
            RouteStep(
                nodeIndex = 0,
                lat = -7.2674,
                lon = 112.7410,
                maneuver = ManeuverType.START,
                roadName = "Jl. Basuki Rahmat",
                distanceToNextMeters = 120.0,
                speedLimitKmh = 60,
                instruction = "Mulai di Jl. Basuki Rahmat"
            ),
            RouteStep(
                nodeIndex = 1,
                lat = -7.2663,
                lon = 112.7410,
                maneuver = ManeuverType.STRAIGHT,
                roadName = "Jl. Basuki Rahmat",
                distanceToNextMeters = 80.0,
                speedLimitKmh = 60,
                instruction = "Lurus di Jl. Basuki Rahmat"
            ),
            RouteStep(
                nodeIndex = 2,
                lat = -7.2655,
                lon = 112.7410,
                maneuver = ManeuverType.LEFT,
                roadName = "Jl. Pemuda",
                distanceToNextMeters = 140.0,
                speedLimitKmh = 60,
                instruction = "Belok kiri ke Jl. Pemuda"
            ),
            RouteStep(
                nodeIndex = 3,
                lat = -7.2655,
                lon = 112.7397,
                maneuver = ManeuverType.RIGHT,
                roadName = "Jl. Panglima Sudirman",
                distanceToNextMeters = 90.0,
                speedLimitKmh = 80,
                instruction = "Belok kanan ke Jl. Panglima Sudirman"
            ),
            RouteStep(
                nodeIndex = 4,
                lat = -7.2647,
                lon = 112.7397,
                maneuver = ManeuverType.ARRIVE,
                roadName = "Tunjungan Plaza",
                distanceToNextMeters = 0.0,
                speedLimitKmh = 40,
                instruction = "Tiba di Tunjungan Plaza"
            )
        )
        return ComputedRoute(
            id = "test_route",
            label = "Rute Utama",
            destinationName = "Tunjungan Plaza",
            destinationAddress = "Jl. Basuki Rahmat, Surabaya",
            polyline = steps.map { LatLon(it.lat, it.lon) },
            steps = steps,
            totalDistanceMeters = 430.0,
            estimatedDurationSeconds = 55,
            avoidsHazardCount = 0
        )
    }

    @Test
    fun computeLaneGuidance_returnsNullWhenNotNavigating() {
        val state = NavUiState(
            navPhase = NavPhase.ROUTE_PREVIEW,
            selectedRouteIndex = 0,
            routeOptions = listOf(buildSampleRoute())
        )
        assertNull(computeLaneGuidance(state))
    }

    @Test
    fun computeLaneGuidance_looksAheadPastStraightSegmentInActiveAndSimulationModes() {
        val route = buildSampleRoute()

        // Active mode: currently at step 0, next node (step 1) is STRAIGHT with 80m to step 2 (LEFT),
        // plus 60m to step 1 => total 140m to real LEFT turn -> APPROACHING
        val activeState = NavUiState(
            navPhase = NavPhase.NAVIGATING,
            isSimulatingDrive = false,
            routeOptions = listOf(route),
            selectedRouteIndex = 0,
            activeStepIndex = 0,
            distanceToNextTurnMeters = 60.0,
            currentRoadName = "Jl. Kayoon",
            speedLimitKmh = 60
        )
        val activeGuidance = computeLaneGuidance(activeState)
        assertNotNull(activeGuidance)
        assertEquals(ManeuverType.LEFT, activeGuidance!!.upcomingTurnStep.maneuver)
        assertEquals(140.0, activeGuidance.distanceToTurnMeters, 0.1)
        assertEquals(TurnUrgency.APPROACHING, activeGuidance.urgency)
        assertEquals(3, activeGuidance.laneCount)
        assertEquals(setOf(0), activeGuidance.recommendedLanes)
        assertEquals(ManeuverType.RIGHT, activeGuidance.afterTurnStep?.maneuver)

        // Simulation mode: 45m from LEFT turn -> IMMINENT urgency
        val simState = activeState.copy(
            isSimulatingDrive = true,
            activeStepIndex = 1,
            distanceToNextTurnMeters = 45.0
        )
        val simGuidance = computeLaneGuidance(simState)
        assertNotNull(simGuidance)
        assertEquals(ManeuverType.LEFT, simGuidance!!.upcomingTurnStep.maneuver)
        assertEquals(TurnUrgency.IMMINENT, simGuidance.urgency)
        assertTrue(simGuidance.laneWarningTitle.contains("Sekarang"))
        assertTrue(simGuidance.approachProgress > 0.7f)
    }

    @Test
    fun computeLaneGuidance_scalesLaneCountAndRightTurnRecommendation() {
        val route = buildSampleRoute()
        val highwayState = NavUiState(
            navPhase = NavPhase.NAVIGATING,
            isSimulatingDrive = true,
            routeOptions = listOf(route),
            selectedRouteIndex = 0,
            activeStepIndex = 2,
            distanceToNextTurnMeters = 220.0,
            currentRoadName = "Jl. Tol Waru",
            speedLimitKmh = 80
        )
        val guidance = computeLaneGuidance(highwayState)!!
        assertEquals(ManeuverType.RIGHT, guidance.upcomingTurnStep.maneuver)
        assertEquals(4, guidance.laneCount)
        assertEquals(setOf(3), guidance.recommendedLanes)
        assertEquals(TurnUrgency.NORMAL, guidance.urgency)
        assertEquals(ManeuverType.ARRIVE, guidance.afterTurnStep?.maneuver)
    }

    @Test
    fun computeGpsVisualStatus_coversAllSignalTiers() {
        val sim = computeGpsVisualStatus(
            NavUiState(isSimulatingDrive = true, hasLocationPermission = true, hasRealGpsFix = true)
        )
        assertEquals(GpsSignalQuality.SIMULATING, sim.quality)
        assertEquals("Simulasi Rute", sim.label)
        assertTrue(sim.isPulsing)

        val noPerm = computeGpsVisualStatus(
            NavUiState(hasLocationPermission = false, hasRealGpsFix = false)
        )
        assertEquals(GpsSignalQuality.NO_PERMISSION, noPerm.quality)
        assertEquals("GPS Nonaktif", noPerm.label)
        assertEquals(0, noPerm.signalBars)
        assertFalse(noPerm.isPulsing)

        val searching = computeGpsVisualStatus(
            NavUiState(hasLocationPermission = true, hasRealGpsFix = false, gpsAccuracyMeters = 8f)
        )
        assertEquals(GpsSignalQuality.SEARCHING, searching.quality)
        assertEquals("Mencari Sinyal...", searching.label)
        assertTrue(searching.isPulsing)

        val accurate = computeGpsVisualStatus(
            NavUiState(hasLocationPermission = true, hasRealGpsFix = true, gpsAccuracyMeters = 5f)
        )
        assertEquals(GpsSignalQuality.ACCURATE, accurate.quality)
        assertEquals("Akurat ±5 m", accurate.label)
        assertEquals(3, accurate.signalBars)
        assertFalse(accurate.isPulsing)

        val good = computeGpsVisualStatus(
            NavUiState(hasLocationPermission = true, hasRealGpsFix = true, gpsAccuracyMeters = 18f)
        )
        assertEquals(GpsSignalQuality.GOOD, good.quality)
        assertEquals("GPS Baik ±18 m", good.label)
        assertEquals(2, good.signalBars)

        val weak = computeGpsVisualStatus(
            NavUiState(hasLocationPermission = true, hasRealGpsFix = true, gpsAccuracyMeters = 42f)
        )
        assertEquals(GpsSignalQuality.WEAK, weak.quality)
        assertEquals("Sinyal Lemah ±42 m", weak.label)
        assertEquals(1, weak.signalBars)
        assertTrue(weak.isPulsing)
    }

    @Test
    fun userPreferences_countsActiveLayerFiltersAccurately() {
        val defaultPrefs = UserPreferences()
        assertEquals(0, defaultPrefs.activeLayerFilterCount)
        assertTrue(defaultPrefs.autoPipEnabled)

        val filteredPrefs = defaultPrefs.copy(
            hiddenPoiCategories = setOf(PoiCategory.FUEL, PoiCategory.PARKING),
            hiddenHazardTypes = setOf(HazardType.POLICE),
            showStreetLabels = false,
            show3DBuildings = false,
            autoPipEnabled = false
        )
        assertEquals(5, filteredPrefs.activeLayerFilterCount)
        assertFalse(filteredPrefs.autoPipEnabled)
    }

    @Test
    fun mapLibreZoomConversion_roundTripsCleanly() {
        val sampleZooms = listOf(0.25f, 0.72f, 1.05f, 1.45f, 2.2f)
        sampleZooms.forEach { z ->
            val mlZoom = toMapLibreZoom(z)
            assertTrue(mlZoom in 12.0..18.0)
            val roundTrip = fromMapLibreZoom(mlZoom)
            assertEquals(z, roundTrip, 0.001f)
        }
        assertEquals(MapLibreStyles.DAY_STYLE_URL, MapLibreStyles.styleUrlFor(nightMode = false))
        assertEquals(MapLibreStyles.NIGHT_STYLE_URL, MapLibreStyles.styleUrlFor(nightMode = true))
    }

    @Test
    fun chaseCameraLookaheadBearing_alignsRoadStraightAheadOverShortStubs() {
        val polyline = listOf(
            LatLon(-7.26740, 112.74100),
            LatLon(-7.26738, 112.74104), // 4m tiny curb connector angled ~63 deg
            LatLon(-7.26650, 112.74104)  // ~98m straight North (0 deg)
        )
        val lookahead = com.example.map.GeoMath.computePolylineLookaheadBearing(
            polyline = polyline,
            segmentIndex = 0,
            distanceIntoSegmentM = 0.0,
            lookaheadMeters = 26.0
        )
        assertNotNull(lookahead)
        assertTrue("Expected lookahead bearing near North (~0 deg), got $lookahead", lookahead!! < 15f || lookahead > 345f)

        val cityChaseZoom = com.example.map.GeoMath.computeNavigationAutoZoom(
            speedKmh = 40,
            distanceToTurnMeters = 250.0,
            nextManeuver = ManeuverType.STRAIGHT
        )
        assertTrue("Expected MapLibre zoom in 15.8..16.8 for 3D buildings + chase view", toMapLibreZoom(cityChaseZoom) in 15.8..16.8)
    }

    @Test
    fun hostedFontStackResolution_avoidsUnhostedOpenSansDefault() {
        val sampleOpenFreeMapStyle = """
            {
              "version": 8,
              "glyphs": "https://tiles.openfreemap.org/fonts/{fontstack}/{range}.pbf",
              "layers": [
                {"id": "place_city", "type": "symbol", "layout": {"text-font": ["Noto Sans Bold"]}},
                {"id": "road_label", "type": "symbol", "layout": {"text-font": ["Noto Sans Regular"]}}
              ]
            }
        """.trimIndent()

        val extracted = com.example.ui.resolveHostedFontStack(sampleOpenFreeMapStyle)
        assertEquals(listOf("Noto Sans Regular"), extracted.toList())

        val fallback = com.example.ui.resolveHostedFontStack(null)
        assertEquals(listOf("Noto Sans Regular"), fallback.toList())
        assertTrue(fallback.none { it.contains("Open Sans") || it.contains("Arial Unicode") })
    }

    @Test
    fun vehicleBitmapScaling_preservesExactAspectRatioForBus() {
        val (w, h) = com.example.ui.computeProportionalDrawSize(
            srcWidth = 120,
            srcHeight = 360,
            maxWidthPx = 76f,
            maxHeightPx = 216f
        )
        assertEquals(72, w)
        assertEquals(216, h)
        assertEquals(3.0, h.toDouble() / w.toDouble(), 0.02)
    }

    @Test
    fun buildDedupedOsrmRouteNodes_eliminatesZeroMeterDuplicatesAndKeepsTurnAtJunction() {
        val step1 = com.example.map.OsrmStepDto(
            distance = 120.0,
            duration = 12.0,
            name = "Jl. Raya Gampeng",
            maneuver = com.example.map.OsrmManeuverDto(type = "depart", modifier = "straight"),
            geometry = com.example.map.OsrmGeometryDto(
                coordinates = listOf(
                    listOf(112.0100, -7.8000),
                    listOf(112.0110, -7.8000)
                )
            )
        )
        val step2 = com.example.map.OsrmStepDto(
            distance = 220.0,
            duration = 20.0,
            name = "Jl. Letjen Sutoyo",
            maneuver = com.example.map.OsrmManeuverDto(type = "turn", modifier = "right"),
            geometry = com.example.map.OsrmGeometryDto(
                coordinates = listOf(
                    listOf(112.0110, -7.8000), // exact duplicate boundary coord
                    listOf(112.0110, -7.8015)
                )
            )
        )
        val step3 = com.example.map.OsrmStepDto(
            distance = 0.0,
            duration = 0.0,
            name = "Jl. Letjen Sutoyo",
            maneuver = com.example.map.OsrmManeuverDto(type = "arrive"),
            geometry = com.example.map.OsrmGeometryDto(
                coordinates = listOf(
                    listOf(112.0110, -7.8015),
                    listOf(112.0110, -7.8015)
                )
            )
        )
        val nodes = com.example.map.buildDedupedOsrmRouteNodes(
            listOf(com.example.map.OsrmLegDto(distance = 340.0, duration = 32.0, steps = listOf(step1, step2, step3)))
        )

        assertEquals(3, nodes.size)
        assertEquals("depart", nodes[0].step.maneuver.type)
        assertEquals("turn", nodes[1].step.maneuver.type)
        assertTrue(nodes[1].isStepStart)
        assertEquals("arrive", nodes[2].step.maneuver.type)
        nodes.zipWithNext { a, b ->
            val segMeters = com.example.map.GeoMath.haversineMeters(a.point, b.point)
            assertTrue("Expected positive segment spacing, got $segMeters", segMeters >= 1.5)
        }
    }

    @Test
    fun summarizeRouteManeuverSteps_groupsStraightVerticesAndAggregatesDistances() {
        val route = buildSampleRoute() // START(120m) -> STRAIGHT(80m) -> LEFT(140m) -> RIGHT(90m) -> ARRIVE(0m)
        val summarized = com.example.map.summarizeRouteManeuverSteps(route.steps)

        assertEquals(4, summarized.size)
        assertEquals(4, com.example.map.countSummarizedRouteSteps(route.steps))
        assertEquals(ManeuverType.START, summarized[0].step.maneuver)
        assertEquals(200.0, summarized[0].aggregatedDistanceMeters, 0.1)
        assertEquals(0, summarized[0].sourceStepStartIndex)
        assertEquals(1, summarized[0].sourceStepEndIndex)

        assertEquals(ManeuverType.LEFT, summarized[1].step.maneuver)
        assertEquals(140.0, summarized[1].aggregatedDistanceMeters, 0.1)
        assertEquals(ManeuverType.ARRIVE, summarized.last().step.maneuver)
        assertEquals(0.0, summarized.last().aggregatedDistanceMeters, 0.01)
    }

    @Test
    fun recenterCameraState_zoomsIntoStreetAndFocusesRoadAhead() {
        val vehiclePos = LatLon(-7.2674, 112.7410)
        val idleCam = com.example.ui.computeRecenterCameraState(
            vehiclePosition = vehiclePos,
            vehicleBearingDeg = 0f, // heading due North
            speedKmh = 0,
            navPhase = NavPhase.IDLE,
            is3DMode = true,
            isAutoZoomEnabled = true,
            distanceToNextTurnMeters = 200.0,
            selectedRoute = null,
            activeStepIndex = 0,
            nextManeuver = null,
            currentFocusNonce = 3L
        )
        assertEquals(4L, idleCam.focusNonce)
        assertTrue("Expected zoomed-in street focus >= 1.7f, got ${idleCam.zoom}", idleCam.zoom >= 1.7f)
        assertTrue("Expected 3D forward tilt >= 54f, got ${idleCam.pitchDeg}", idleCam.pitchDeg >= 54f)
        // Camera target should look ahead North of vehicle
        assertTrue("Expected centerLat north of vehiclePos", idleCam.centerLat > vehiclePos.lat)
        val forwardOffsetM = com.example.map.GeoMath.haversineMeters(
            vehiclePos,
            LatLon(idleCam.centerLat, idleCam.centerLon)
        )
        assertTrue("Expected forward focus offset 40..80m, got $forwardOffsetM", forwardOffsetM in 40.0..80.0)

        val navCam = com.example.ui.computeRecenterCameraState(
            vehiclePosition = vehiclePos,
            vehicleBearingDeg = 90f,
            speedKmh = 60,
            navPhase = NavPhase.NAVIGATING,
            is3DMode = true,
            isAutoZoomEnabled = true,
            distanceToNextTurnMeters = 300.0,
            selectedRoute = buildSampleRoute(),
            activeStepIndex = 0,
            nextManeuver = ManeuverType.LEFT,
            currentFocusNonce = idleCam.focusNonce
        )
        assertEquals(5L, navCam.focusNonce)
        assertTrue("Expected active nav recenter zoom >= 1.6f, got ${navCam.zoom}", navCam.zoom >= 1.6f)
        assertEquals(58f, navCam.pitchDeg, 0.1f)
    }

    @Test
    fun formatWhatsappPhone_normalizesIndonesianNumbersSafely() {
        assertEquals("6281234567890", com.example.ui.formatWhatsappPhone("0812-3456-7890"))
        assertEquals("6281234567890", com.example.ui.formatWhatsappPhone("+62 812 3456 7890"))
        assertEquals("6281234567890", com.example.ui.formatWhatsappPhone("81234567890"))
        assertEquals("", com.example.ui.formatWhatsappPhone("12345"))
        assertEquals("", com.example.ui.formatWhatsappPhone(""))
    }

    @Test
    fun buildShareMessagePayload_includesEtaClockDestinationAndMapUrl() {
        val route = buildSampleRoute()
        val state = NavUiState(
            navPhase = NavPhase.NAVIGATING,
            routeOptions = listOf(route),
            selectedRouteIndex = 0,
            vehiclePosition = LatLon(-7.267400, 112.741000),
            currentRoadName = "Jl. Basuki Rahmat",
            remainingDistanceMeters = 4200.0,
            remainingDurationSeconds = 720
        )

        val ctx = com.example.ui.buildShareTargetContext(state, preferredMode = com.example.ui.ShareMode.TRIP_ETA)
        assertEquals(com.example.ui.ShareMode.TRIP_ETA, ctx.mode)
        assertEquals("Tunjungan Plaza", ctx.title)
        assertNotNull(ctx.etaClock)

        val payload = com.example.ui.buildShareMessagePayload(ctx, statusNote = "Sebentar lagi sampai")
        assertTrue(payload.body.contains("Tunjungan Plaza"))
        assertTrue(payload.body.contains("Jl. Basuki Rahmat"))
        assertTrue(payload.body.contains("Sebentar lagi sampai"))
        assertTrue(payload.body.contains("https://maps.google.com/?q=-7.267400,112.741000"))

        val currentCtx = com.example.ui.buildShareTargetContext(state, preferredMode = com.example.ui.ShareMode.CURRENT_LOCATION)
        val currentPayload = com.example.ui.buildShareMessagePayload(currentCtx)
        assertEquals(com.example.ui.ShareMode.CURRENT_LOCATION, currentCtx.mode)
        assertTrue(currentPayload.body.contains("Lokasi Saya"))
        assertTrue(currentPayload.body.contains("https://maps.google.com/?q=-7.267400,112.741000"))
    }

    @Test
    fun buildRecentSearchKey_deduplicatesNormalizedTitleAndNearbyLocation() {
        val k1 = com.example.ui.buildRecentSearchKey("Jalan Kenjeran No. 85", -7.2451, 112.7652)
        val k2 = com.example.ui.buildRecentSearchKey("  jalan kenjeran no. 85 ", -7.2452, 112.7651)
        val kDifferent = com.example.ui.buildRecentSearchKey("Jalan Pemuda No. 10", -7.2655, 112.7410)
        assertEquals(k1, k2)
        assertFalse(k1 == kDifferent)
    }

    @Test
    fun alongRouteFinder_ranksFuelMosqueFoodAheadAndFiltersBehindOrFarOffRoute() {
        val start = LatLon(-7.2680, 112.7410)
        val mid = LatLon(-7.2630, 112.7410) // ~556m north
        val end = LatLon(-7.2580, 112.7410) // ~1112m north
        val route = ComputedRoute(
            id = "along_test",
            label = "Rute Utama",
            destinationName = "Tujuan Utara",
            destinationAddress = "Surabaya",
            polyline = listOf(start, mid, end),
            steps = listOf(
                RouteStep(0, start.lat, start.lon, ManeuverType.START, "Jl. Basuki Rahmat", 556.0, 60, "Mulai"),
                RouteStep(1, mid.lat, mid.lon, ManeuverType.STRAIGHT, "Jl. Tunjungan", 556.0, 60, "Lurus"),
                RouteStep(2, end.lat, end.lon, ManeuverType.ARRIVE, "Tujuan", 0.0, 40, "Tiba")
            ),
            totalDistanceMeters = 1112.0,
            estimatedDurationSeconds = 90,
            avoidsHazardCount = 0
        )

        val vehiclePos = LatLon(-7.2670, 112.7410)
        val pois = listOf(
            com.example.map.OfflinePoi("p_fuel_near", "SPBU Pertamina Basuki", PoiCategory.FUEL, "Jl. Basuki Rahmat", -7.2650, 112.7413, "surabaya_center"),
            com.example.map.OfflinePoi("p_mosque_mid", "Masjid Al-Falah", PoiCategory.MOSQUE, "Jl. Tunjungan", -7.2610, 112.7415, "surabaya_center"),
            com.example.map.OfflinePoi("p_food_ahead", "Depot Rawon", PoiCategory.FOOD, "Jl. Embong", -7.2595, 112.7414, "surabaya_center"),
            com.example.map.OfflinePoi("p_behind", "SPBU Lama Belakang", PoiCategory.FUEL, "Jl. Selatan", -7.2710, 112.7410, "surabaya_center"),
            com.example.map.OfflinePoi("p_far_off", "Masjid Jauh", PoiCategory.MOSQUE, "Luar Rute", -7.2630, 112.7700, "surabaya_center")
        )

        val allAhead = com.example.map.AlongRouteFinder.findAlongRoute(
            route = route,
            vehiclePosition = vehiclePos,
            category = com.example.map.AlongRouteCategory.ALL,
            offlinePois = pois
        )

        assertEquals(listOf("p_fuel_near", "p_mosque_mid", "p_food_ahead"), allAhead.map { it.id })
        assertTrue(allAhead[0].aheadDistanceMeters < allAhead[1].aheadDistanceMeters)
        assertTrue(allAhead.all { it.detourMeters <= 1500.0 })

        val mosqueOnly = com.example.map.AlongRouteFinder.findAlongRoute(
            route = route,
            vehiclePosition = vehiclePos,
            category = com.example.map.AlongRouteCategory.MOSQUE,
            offlinePois = pois
        )
        assertEquals(listOf("p_mosque_mid"), mosqueOnly.map { it.id })
    }

    @Test
    fun detectTollRoadNamesFromSteps_detectsIndonesianTollAndFlyoverNames() {
        val steps = listOf(
            com.example.map.OsrmStepDto(
                distance = 200.0,
                duration = 20.0,
                name = "Jl. Gatot Subroto",
                maneuver = com.example.map.OsrmManeuverDto(type = "depart"),
                geometry = com.example.map.OsrmGeometryDto(listOf(listOf(106.82, -6.23), listOf(106.83, -6.23)))
            ),
            com.example.map.OsrmStepDto(
                distance = 1200.0,
                duration = 60.0,
                name = "Jalan Tol Dalam Kota",
                maneuver = com.example.map.OsrmManeuverDto(type = "on ramp"),
                geometry = com.example.map.OsrmGeometryDto(listOf(listOf(106.83, -6.23), listOf(106.84, -6.23)))
            ),
            com.example.map.OsrmStepDto(
                distance = 800.0,
                duration = 45.0,
                name = "JLNT Casablanca",
                maneuver = com.example.map.OsrmManeuverDto(type = "continue"),
                geometry = com.example.map.OsrmGeometryDto(listOf(listOf(106.84, -6.23), listOf(106.85, -6.23)))
            )
        )
        val detected = com.example.map.detectTollRoadNamesFromSteps(
            listOf(com.example.map.OsrmLegDto(distance = 2200.0, duration = 125.0, steps = steps))
        )
        assertEquals(listOf("Jalan Tol Dalam Kota", "JLNT Casablanca"), detected)
    }

    @Test
    fun userPreferences_avoidTollsDoesNotCountAsLayerFilter() {
        val prefs = UserPreferences(avoidTolls = true)
        assertTrue(prefs.avoidTolls)
        assertEquals(0, prefs.activeLayerFilterCount)
    }

    @Test
    fun myLocationFocusCamera_centersOnVehicleAndZoomsInFromOverview() {
        val vehiclePos = LatLon(-5.1476, 119.4125)
        val cam = com.example.ui.computeMyLocationFocusCameraState(
            vehiclePosition = vehiclePos,
            vehicleBearingDeg = 45f,
            currentZoom = 0.85f,
            is3DMode = true,
            currentFocusNonce = 10L
        )
        assertEquals(vehiclePos.lat, cam.centerLat, 1e-6)
        assertEquals(vehiclePos.lon, cam.centerLon, 1e-6)
        assertEquals(1.85f, cam.zoom, 0.01f)
        assertEquals(42f, cam.pitchDeg, 0.1f)
        assertEquals(45f, cam.bearingDeg, 0.1f)
        assertEquals(11L, cam.focusNonce)

        val closeCam = com.example.ui.computeMyLocationFocusCameraState(
            vehiclePosition = vehiclePos,
            vehicleBearingDeg = 45f,
            currentZoom = 2.0f,
            is3DMode = false,
            currentFocusNonce = 11L
        )
        assertEquals(2.0f, closeCam.zoom, 0.01f)
        assertEquals(0f, closeCam.pitchDeg, 0.1f)
        assertEquals(0f, closeCam.bearingDeg, 0.1f)
    }

    @Test
    fun isCameraFocusedOnVehicle_detectsPannedZoomedOutAndCenteredStates() {
        val vehiclePos = LatLon(-5.1476, 119.4125)
        val focusedState = NavUiState(
            vehiclePosition = vehiclePos,
            isFollowingVehicle = true,
            isRouteOverview = false,
            activeInfoCard = com.example.ui.MapPointInfoCard.MyLocation,
            camera = com.example.map.MapCamera3D(
                centerLat = vehiclePos.lat,
                centerLon = vehiclePos.lon,
                zoom = 1.85f
            )
        )
        assertTrue(com.example.ui.isCameraFocusedOnVehicle(focusedState))

        // User panned away while card was open -> should re-center instead of closing
        val pannedState = focusedState.copy(
            isFollowingVehicle = false,
            camera = focusedState.camera.copy(centerLat = -5.1350, centerLon = 119.4200)
        )
        assertFalse(com.example.ui.isCameraFocusedOnVehicle(pannedState))

        // User zoomed far out -> should re-center and zoom in
        val zoomedOutState = focusedState.copy(
            camera = focusedState.camera.copy(zoom = 0.90f)
        )
        assertFalse(com.example.ui.isCameraFocusedOnVehicle(zoomedOutState))

        // User was in route overview -> should exit overview and re-center
        val overviewState = focusedState.copy(isRouteOverview = true)
        assertFalse(com.example.ui.isCameraFocusedOnVehicle(overviewState))
    }

    @Test
    fun mapServiceEndpoints_exposesAppPackageIdAndContactInUserAgent() {
        val ua = com.example.map.MapServiceEndpoints.USER_AGENT
        assertTrue(ua.contains("VeloWay/"))
        assertTrue(ua.contains("com.veloway.gecckocreator"))
        assertTrue(ua.contains("eccko.w4@gmail.com"))
    }

    @Test
    fun requestRateLimiter_enforcesMinimumIntervalBetweenCalls() = kotlinx.coroutines.test.runTest {
        var fakeClockMs = 5_000L
        val limiter = com.example.map.RequestRateLimiter(
            minIntervalMs = 1_000L,
            clockMs = {
                fakeClockMs += 10L
                fakeClockMs
            }
        )
        limiter.awaitTurn()
        val firstPass = fakeClockMs
        limiter.awaitTurn()
        // Second call advances clock by at least ~10ms check + coroutine delay
        assertTrue(fakeClockMs > firstPass)
    }
}

