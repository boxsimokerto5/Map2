package com.example.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.local.DistanceUnit
import com.example.data.local.HazardReportEntity
import com.example.data.local.RecentSearchEntity
import com.example.data.local.SavedPlaceEntity
import com.example.data.local.TripHistoryEntity
import com.example.data.local.UserPreferences
import com.example.data.local.UserPreferencesRepository
import com.example.data.local.VeloWayDatabase
import com.example.data.local.VoiceVerbosity
import com.example.location.LiveLocationTracker
import com.example.location.NavigationForegroundService
import com.example.location.NavigationServiceAction
import com.example.location.NavigationServiceEvents
import com.example.location.VoiceGuidanceManager
import com.example.map.AlongRouteCandidate
import com.example.map.AlongRouteCategory
import com.example.map.AlongRouteFinder
import com.example.map.ComputedRoute
import com.example.map.GeoMath
import com.example.map.HazardType
import com.example.map.HybridAddressSearchRepository
import com.example.map.HybridSearchResult
import com.example.map.LatLon
import com.example.map.ManeuverType
import com.example.map.MapCamera3D
import com.example.map.MapLibreOfflineManager
import com.example.map.OfflineCityPackCatalog
import com.example.map.OfflineCityVectorPack
import com.example.map.OfflinePoi
import com.example.map.OfflineRouter
import com.example.map.OsrmRoutingRepository
import com.example.map.PoiCategory
import com.example.map.RouteStep
import com.example.map.SearchResultSource
import com.example.map.VehicleAvatar
import com.example.map.WaypointStop
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.util.Locale
import java.util.UUID
import kotlin.math.roundToInt

enum class NavPhase {
    IDLE,
    ROUTE_PREVIEW,
    NAVIGATING,
    ARRIVED
}

enum class ActiveOverlay {
    NONE,
    MENU,
    SEARCH,
    REPORT_HAZARD,
    HISTORY,
    VEHICLE_PICKER,
    ROUTE_STEPS,
    MAP_LAYERS,
    SHARE_ETA
}

enum class RouteSheetTab {
    STEPS,
    STOPS_ETA,
    HAZARDS
}

data class DroppedMapPin(
    val latLon: LatLon,
    val label: String,
    val address: String
)

sealed interface MapPointInfoCard {
    data object MyLocation : MapPointInfoCard
    data class DroppedPinInfo(val pin: DroppedMapPin) : MapPointInfoCard
}

data class NavUiState(
    val preferences: UserPreferences = UserPreferences(),
    val activePack: OfflineCityVectorPack = OfflineCityPackCatalog.getPack("surabaya_center"),
    val camera: MapCamera3D = MapCamera3D(
        centerLat = -7.2620,
        centerLon = 112.7410,
        bearingDeg = 0f,
        pitchDeg = 58f,
        zoom = 1.05f,
        anchorYFraction = 0.68f
    ),
    val isFollowingVehicle: Boolean = true,
    val isManualBearing: Boolean = false,
    val isRouteOverview: Boolean = false,
    val isAutoZoomEnabled: Boolean = true,
    val isManualZoomOverride: Boolean = false,
    val vehiclePosition: LatLon = LatLon(-7.2674, 112.7410),
    val vehicleBearingDeg: Float = 0f,
    val speedKmh: Int = 0,
    val currentRoadName: String = "Jl. Basuki Rahmat",
    val speedLimitKmh: Int = 60,
    val gpsAccuracyMeters: Float = 8f,
    val hasLocationPermission: Boolean = false,
    val hasRealGpsFix: Boolean = false,
    val permissionDismissed: Boolean = false,
    val navPhase: NavPhase = NavPhase.IDLE,
    val isSimulatingDrive: Boolean = false,
    val routeOptions: List<ComputedRoute> = emptyList(),
    val selectedRouteIndex: Int = 0,
    val activeStepIndex: Int = 0,
    val distanceToNextTurnMeters: Double = 0.0,
    val remainingDistanceMeters: Double = 0.0,
    val remainingDurationSeconds: Int = 0,
    val routeProgress: Float = 0f,
    val upcomingHazardAlert: HazardReportEntity? = null,
    val distanceToUpcomingHazardM: Int = 0,
    val activeOverlay: ActiveOverlay = ActiveOverlay.NONE,
    val sharePreferredMode: ShareMode? = null,
    val routeSheetInitialTab: RouteSheetTab = RouteSheetTab.STEPS,
    val historyReturnToMenu: Boolean = false,
    val droppedPin: DroppedMapPin? = null,
    val activeInfoCard: MapPointInfoCard? = null,
    val selectedPoiPreview: OfflinePoi? = null,
    val waypoints: List<WaypointStop> = emptyList(),
    val isPickingWaypoint: Boolean = false,
    val searchQuery: String = "",
    val selectedSearchCategory: String = "ALL",
    val pickingShortcutTag: String? = null,
    val hybridSearchResults: List<HybridSearchResult> = emptyList(),
    val isSearchingOnline: Boolean = false,
    val isOnlineSearchAvailable: Boolean = true,
    val isAlongRouteSearch: Boolean = false,
    val alongRouteCategory: AlongRouteCategory = AlongRouteCategory.ALL,
    val alongRouteResults: List<AlongRouteCandidate> = emptyList(),
    val isSearchingAlongRoute: Boolean = false,
    val savedPlaces: List<SavedPlaceEntity> = emptyList(),
    val recentSearches: List<RecentSearchEntity> = emptyList(),
    val hazards: List<HazardReportEntity> = emptyList(),
    val tripHistory: List<TripHistoryEntity> = emptyList(),
    val toastMessage: String? = null
) {
    val selectedRoute: ComputedRoute?
        get() = routeOptions.getOrNull(selectedRouteIndex)

    val activeStep: RouteStep?
        get() = selectedRoute?.steps?.getOrNull(activeStepIndex)

    val nextStep: RouteStep?
        get() = selectedRoute?.steps?.getOrNull(activeStepIndex + 1)
}

class NavViewModel(application: Application) : AndroidViewModel(application) {

    private val db = VeloWayDatabase.getInstance(application)
    private val prefsRepo = UserPreferencesRepository(application)
    private val locationTracker = LiveLocationTracker(application)
    private val voiceManager = VoiceGuidanceManager(application)
    private val hybridSearchRepo = HybridAddressSearchRepository(application)
    private val osrmRoutingRepo = OsrmRoutingRepository(application)
    private val mapLibreOfflineManager = MapLibreOfflineManager(application)

    private val _uiState = MutableStateFlow(
        NavUiState(
            hasLocationPermission = locationTracker.hasLocationPermission(),
            isOnlineSearchAvailable = hybridSearchRepo.isNetworkAvailable()
        )
    )
    val uiState: StateFlow<NavUiState> = _uiState.asStateFlow()

    private var gpsJob: Job? = null
    private var compassJob: Job? = null
    private var simJob: Job? = null
    private var searchJob: Job? = null
    private var alongRouteJob: Job? = null
    private var routeCalcJob: Job? = null
    private var lastToastJob: Job? = null
    private var bearingAnimJob: Job? = null
    private var cameraModeAnimJob: Job? = null
    private var tripStartTimeMs: Long = 0L
    private var lastRerouteAttemptMs: Long = 0L
    private var activeRouteRequestId: Long = 0L
    private var lastNotifUpdateMs: Long = 0L
    private var lastNotifStepIdx: Int = -1

    init {
        seedInitialOfflineData()
        observePersistence()
        observeForegroundServiceActions()
        prewarmActiveRegionOsmCache()
        if (locationTracker.hasLocationPermission()) {
            startLocationAndCompassUpdates()
        }
    }

    private fun observeForegroundServiceActions() {
        viewModelScope.launch {
            NavigationServiceEvents.actions.collectLatest { action ->
                when (action) {
                    NavigationServiceAction.STOP_NAVIGATION -> stopNavigation()
                    NavigationServiceAction.TOGGLE_VOICE -> toggleVoiceGuidance()
                }
            }
        }
    }

    private fun prewarmActiveRegionOsmCache() {
        viewModelScope.launch {
            val activeId = _uiState.value.activePack.regionId
            val region = OfflineCityPackCatalog.initialOfflineRegions().firstOrNull { it.regionId == activeId }
                ?: return@launch
            val cached = mapLibreOfflineManager.getCompletedOsmRegionIds()
            if (activeId !in cached) {
                mapLibreOfflineManager.downloadCityOsmTiles(
                    region = region,
                    nightMode = _uiState.value.preferences.nightMode,
                    onProgress = {}
                )
            }
        }
    }

    private fun seedInitialOfflineData() {
        viewModelScope.launch {
            db.offlineRegionDao().deleteById("mountain_view")
            db.savedPlaceDao().deleteByRegion("mountain_view")
            db.hazardReportDao().deleteByRegion("mountain_view")

            db.offlineRegionDao().insertMissing(OfflineCityPackCatalog.initialOfflineRegions())
            db.offlineRegionDao().markAllDownloaded()
            db.savedPlaceDao().insertMissing(OfflineCityPackCatalog.initialSavedPlaces())
            db.hazardReportDao().insertMissing(OfflineCityPackCatalog.initialHazards())
        }
    }

    private fun observePersistence() {
        viewModelScope.launch {
            prefsRepo.preferences.collectLatest { prefs ->
                val currentPack = _uiState.value.activePack
                val targetPack = if (currentPack.regionId != prefs.activeRegionId &&
                    prefs.activeRegionId != "local_grid"
                ) {
                    OfflineCityPackCatalog.getPack(prefs.activeRegionId)
                } else {
                    currentPack
                }

                val regionChanged = targetPack.regionId != currentPack.regionId
                _uiState.update { state ->
                    val startNode = targetPack.nodeMap[targetPack.defaultStartNodeId]
                    val newPos = if (regionChanged && startNode != null) {
                        LatLon(startNode.lat, startNode.lon)
                    } else state.vehiclePosition

                    val isModeAnimating = cameraModeAnimJob?.isActive == true
                    state.copy(
                        preferences = prefs,
                        activePack = targetPack,
                        vehiclePosition = newPos,
                        camera = state.camera.copy(
                            centerLat = if (regionChanged) newPos.lat else state.camera.centerLat,
                            centerLon = if (regionChanged) newPos.lon else state.camera.centerLon,
                            pitchDeg = if (isModeAnimating) {
                                state.camera.pitchDeg
                            } else if (prefs.is3DMode) {
                                when {
                                    state.activeInfoCard is MapPointInfoCard.MyLocation -> 42f
                                    state.navPhase == NavPhase.NAVIGATING -> if (state.isRouteOverview) 0f else 60f
                                    state.navPhase == NavPhase.ROUTE_PREVIEW -> 36f
                                    else -> 54f
                                }
                            } else 0f,
                            anchorYFraction = if (isModeAnimating) {
                                state.camera.anchorYFraction
                            } else if (prefs.is3DMode) {
                                when {
                                    state.activeInfoCard is MapPointInfoCard.MyLocation -> 0.50f
                                    state.navPhase == NavPhase.NAVIGATING -> if (state.isRouteOverview) 0.50f else 0.72f
                                    state.navPhase == NavPhase.ROUTE_PREVIEW -> 0.50f
                                    else -> 0.68f
                                }
                            } else 0.50f
                        )
                    )
                }
            }
        }

        viewModelScope.launch {
            db.savedPlaceDao().observeAll().collectLatest { list ->
                _uiState.update { it.copy(savedPlaces = list) }
            }
        }

        viewModelScope.launch {
            db.hazardReportDao().observeAll().collectLatest { list ->
                _uiState.update { it.copy(hazards = list) }
            }
        }

        viewModelScope.launch {
            db.tripHistoryDao().observeAll().collectLatest { list ->
                _uiState.update { it.copy(tripHistory = list) }
            }
        }

        viewModelScope.launch {
            db.recentSearchDao().observeRecent().collectLatest { list ->
                _uiState.update { it.copy(recentSearches = list) }
            }
        }
    }

    fun onLocationPermissionResult(granted: Boolean) {
        _uiState.update { it.copy(hasLocationPermission = granted) }
        if (granted) {
            startLocationAndCompassUpdates()
            showToast("GPS aktif — mode pelacakan offline berjalan")
        }
    }

    fun dismissPermissionCard() {
        _uiState.update { it.copy(permissionDismissed = true) }
    }

    private fun startLocationAndCompassUpdates() {
        gpsJob?.cancel()
        gpsJob = viewModelScope.launch {
            locationTracker.observeLocation().collectLatest { reading ->
                if (_uiState.value.isSimulatingDrive) return@collectLatest

                val state = _uiState.value
                val gpsLatLon = LatLon(reading.lat, reading.lon)
                val nearestPack = OfflineCityPackCatalog.findNearestPack(reading.lat, reading.lon)

                val resolvedPack = when {
                    nearestPack != null -> nearestPack
                    !state.activePack.isProceduralFallback ||
                        GeoMath.haversineMeters(gpsLatLon, state.activePack.center) >= 1500.0 -> {
                        OfflineCityPackCatalog.buildProceduralPackAround(reading.lat, reading.lon)
                    }
                    else -> state.activePack
                }

                val (roadName, speedLimit) = findNearestRoadInfo(resolvedPack, gpsLatLon)
                val resolvedBearing = if (reading.speedKmh > 4 && reading.bearingDeg > 0f) {
                    reading.bearingDeg
                } else {
                    state.vehicleBearingDeg
                }

                val isNavigatingRealGps = _uiState.value.navPhase == NavPhase.NAVIGATING

                _uiState.update { current ->
                    val chaseBearing = if (current.isManualBearing) {
                        current.camera.bearingDeg
                    } else if (current.preferences.is3DMode) {
                        GeoMath.lerpAngle(current.camera.bearingDeg, resolvedBearing, 0.14f)
                    } else {
                        0f
                    }
                    val updatedCamera = if (!isNavigatingRealGps && current.isFollowingVehicle && !current.isRouteOverview) {
                        val isMyLocationCardOpen = current.activeInfoCard is MapPointInfoCard.MyLocation
                        val target = if (isMyLocationCardOpen) {
                            gpsLatLon
                        } else {
                            computeForwardChaseTarget(
                                vehiclePos = gpsLatLon,
                                bearingDeg = chaseBearing,
                                zoom = current.camera.zoom,
                                is3D = current.preferences.is3DMode,
                                isNavigating = false
                            )
                        }
                        current.camera.copy(
                            centerLat = target.lat,
                            centerLon = target.lon,
                            bearingDeg = chaseBearing
                        )
                    } else {
                        current.camera
                    }
                    current.copy(
                        activePack = resolvedPack,
                        vehiclePosition = gpsLatLon,
                        vehicleBearingDeg = resolvedBearing,
                        speedKmh = reading.speedKmh,
                        gpsAccuracyMeters = reading.accuracyMeters,
                        hasRealGpsFix = true,
                        currentRoadName = roadName,
                        speedLimitKmh = speedLimit,
                        camera = updatedCamera
                    )
                }

                if (isNavigatingRealGps) {
                    evaluateRealGpsNavigationProgress(gpsLatLon)
                } else {
                    checkHazardProximity(gpsLatLon)
                }
            }
        }

        compassJob?.cancel()
        compassJob = viewModelScope.launch {
            locationTracker.observeCompassHeading().collectLatest { azimuth ->
                val state = _uiState.value
                if (!state.isSimulatingDrive && state.speedKmh <= 4 && state.navPhase != NavPhase.NAVIGATING) {
                    _uiState.update { current ->
                        val vehDelta = kotlin.math.abs(GeoMath.shortestAngleDelta(current.vehicleBearingDeg, azimuth))
                        val nextVehicleBearing = if (vehDelta >= 2.5f) {
                            GeoMath.lerpAngle(current.vehicleBearingDeg, azimuth, 0.10f)
                        } else {
                            current.vehicleBearingDeg
                        }
                        val camDelta = kotlin.math.abs(GeoMath.shortestAngleDelta(current.camera.bearingDeg, nextVehicleBearing))
                        val nextCamBearing = if (camDelta >= 5.0f) {
                            GeoMath.lerpAngle(current.camera.bearingDeg, nextVehicleBearing, 0.08f)
                        } else {
                            current.camera.bearingDeg
                        }
                        val cameraChanged = nextCamBearing != current.camera.bearingDeg
                        current.copy(
                            vehicleBearingDeg = nextVehicleBearing,
                            camera = if (cameraChanged && current.isFollowingVehicle && current.preferences.is3DMode && !current.isManualBearing) {
                                val isMyLocationCardOpen = current.activeInfoCard is MapPointInfoCard.MyLocation
                                val target = if (isMyLocationCardOpen) {
                                    current.vehiclePosition
                                } else {
                                    computeForwardChaseTarget(
                                        vehiclePos = current.vehiclePosition,
                                        bearingDeg = nextCamBearing,
                                        zoom = current.camera.zoom,
                                        is3D = true,
                                        isNavigating = false
                                    )
                                }
                                current.camera.copy(
                                    centerLat = target.lat,
                                    centerLon = target.lon,
                                    bearingDeg = nextCamBearing
                                )
                            } else {
                                current.camera
                            }
                        )
                    }
                }
            }
        }
    }

    private fun evaluateRealGpsNavigationProgress(pos: LatLon) {
        val state = _uiState.value
        val route = state.selectedRoute ?: return
        val dest = route.polyline.lastOrNull() ?: return

        val distToDest = GeoMath.haversineMeters(pos, dest)
        if (distToDest < 35.0) {
            completeNavigation(route, simulated = false)
            return
        }

        val closestIdx = route.steps.indices.minByOrNull { idx ->
            val s = route.steps[idx]
            GeoMath.haversineMeters(pos, LatLon(s.lat, s.lon))
        } ?: state.activeStepIndex

        val step = route.steps.getOrNull(closestIdx)
        val nextStep = route.steps.getOrNull(closestIdx + 1)
        val distToTurn = if (nextStep != null) {
            GeoMath.haversineMeters(pos, LatLon(nextStep.lat, nextStep.lon))
        } else distToDest

        var remDist = distToTurn
        for (i in (closestIdx + 1) until route.steps.lastIndex) {
            remDist += route.steps[i].distanceToNextMeters
        }

        val speedMps = (state.speedKmh.coerceAtLeast(28) / 3.6)
        val remSec = (remDist / speedMps).roundToInt()

        val lookaheadRoadBearing = GeoMath.computePolylineLookaheadBearing(
            polyline = route.polyline,
            segmentIndex = closestIdx,
            distanceIntoSegmentM = 0.0,
            lookaheadMeters = 45.0
        )

        _uiState.update { current ->
            val targetZoom = GeoMath.computeNavigationAutoZoom(
                speedKmh = current.speedKmh,
                distanceToTurnMeters = distToTurn,
                nextManeuver = nextStep?.maneuver
            )
            val shouldChase = current.isFollowingVehicle && !current.isRouteOverview
            val shouldAutoZoom = shouldChase &&
                current.isAutoZoomEnabled &&
                !current.isManualZoomOverride
            val nextZoom = if (shouldAutoZoom) {
                (current.camera.zoom + (targetZoom - current.camera.zoom) * 0.22f).coerceIn(0.20f, 4.2f)
            } else {
                current.camera.zoom
            }
            val chaseBearing = when {
                !shouldChase || current.isManualBearing -> current.camera.bearingDeg
                !current.preferences.is3DMode -> 0f
                current.speedKmh <= 6 && lookaheadRoadBearing != null ->
                    GeoMath.lerpAngle(current.camera.bearingDeg, lookaheadRoadBearing, 0.14f)
                else -> GeoMath.lerpAngle(current.camera.bearingDeg, current.vehicleBearingDeg, 0.14f)
            }
            val chaseTarget = computeForwardChaseTarget(
                vehiclePos = pos,
                bearingDeg = chaseBearing,
                zoom = nextZoom,
                is3D = current.preferences.is3DMode,
                isNavigating = true
            )
            current.copy(
                activeStepIndex = closestIdx,
                distanceToNextTurnMeters = distToTurn,
                remainingDistanceMeters = remDist,
                remainingDurationSeconds = remSec,
                routeProgress = (1f - (remDist / route.totalDistanceMeters.coerceAtLeast(1.0)).toFloat()).coerceIn(0f, 1f),
                vehicleBearingDeg = if (current.speedKmh <= 6 && lookaheadRoadBearing != null) chaseBearing else current.vehicleBearingDeg,
                camera = if (shouldChase) {
                    current.camera.copy(
                        centerLat = chaseTarget.lat,
                        centerLon = chaseTarget.lon,
                        bearingDeg = chaseBearing,
                        pitchDeg = if (current.preferences.is3DMode) 58f else 0f,
                        anchorYFraction = if (current.preferences.is3DMode) 0.72f else 0.50f,
                        zoom = nextZoom
                    )
                } else {
                    current.camera
                }
            )
        }

        val guidance = computeLaneGuidance(_uiState.value)
        val turnStep = guidance?.upcomingTurnStep
        val turnDist = guidance?.distanceToTurnMeters ?: distToTurn
        if (turnStep != null && turnDist < 140.0 && turnStep.maneuver != ManeuverType.STRAIGHT && turnStep.maneuver != ManeuverType.START) {
            val prefs = state.preferences
            val distPhrase = if (prefs.distanceUnit == DistanceUnit.MILES) {
                "${(turnDist * 3.28084).roundToInt()} kaki"
            } else {
                "${turnDist.roundToInt()} meter"
            }
            voiceManager.speak(
                text = "Dalam $distPhrase, ${turnStep.instruction}",
                dedupeKey = "step_${turnStep.nodeIndex}",
                enabled = prefs.voiceVerbosity != VoiceVerbosity.MUTED,
                speechRate = prefs.voiceSpeechRate
            )
        }

        syncForegroundNavigationNotification(force = false)

        // Auto-reroute if user strays > 110 meters from route segments (10s cooldown prevents cancellation storms)
        val nowMs = System.currentTimeMillis()
        val minSegDist = route.polyline.zipWithNext().minOfOrNull { (a, b) ->
            GeoMath.pointToSegmentDistanceMeters(pos, a, b)
        } ?: 0.0
        if (minSegDist > 110.0 && routeCalcJob?.isActive != true && nowMs - lastRerouteAttemptMs >= 10_000L) {
            lastRerouteAttemptMs = nowMs
            showToast(
                if (osrmRoutingRepo.isNetworkAvailable()) "Menghitung ulang rute..."
                else "Menghitung ulang rute offline..."
            )
            voiceManager.speak(
                "Menghitung ulang rute",
                dedupeKey = "reroute_${nowMs / 10_000L}",
                enabled = state.preferences.voiceVerbosity != VoiceVerbosity.MUTED,
                speechRate = state.preferences.voiceSpeechRate
            )
            planRouteTo(
                destination = dest,
                destinationName = route.destinationName,
                destinationAddress = route.destinationAddress,
                autoStart = true,
                resetWaypoints = false
            )
        }

        checkHazardProximity(pos)
    }

    fun onMapPan(dxPx: Float, dyPx: Float) {
        bearingAnimJob?.cancel()
        cameraModeAnimJob?.cancel()
        _uiState.update { state ->
            val proj = com.example.map.Projection3D(state.camera, 1080f, 2200f)
            val (dLat, dLon) = proj.screenPanToLatLonDelta(dxPx, dyPx)
            state.copy(
                isFollowingVehicle = false,
                isRouteOverview = false,
                camera = state.camera.copy(
                    centerLat = state.camera.centerLat + dLat,
                    centerLon = state.camera.centerLon + dLon
                )
            )
        }
    }

    fun onMapZoom(zoomFactor: Float) {
        _uiState.update { state ->
            val manualOverride = if (state.navPhase == NavPhase.NAVIGATING && kotlin.math.abs(zoomFactor - 1f) > 0.005f) {
                true
            } else {
                state.isManualZoomOverride
            }
            state.copy(
                isRouteOverview = if (kotlin.math.abs(zoomFactor - 1f) > 0.01f) false else state.isRouteOverview,
                isManualZoomOverride = manualOverride,
                camera = state.camera.copy(
                    zoom = (state.camera.zoom * zoomFactor).coerceIn(0.20f, 4.2f)
                )
            )
        }
    }

    fun onMapRotate(rotationDeltaDeg: Float) {
        if (kotlin.math.abs(rotationDeltaDeg) < 0.05f) return
        bearingAnimJob?.cancel()
        _uiState.update { state ->
            state.copy(
                isManualBearing = true,
                isRouteOverview = false,
                camera = state.camera.copy(
                    bearingDeg = GeoMath.normalizeAngle(state.camera.bearingDeg - rotationDeltaDeg)
                )
            )
        }
    }

    fun onDirectCameraGesture(
        lat: Double,
        lon: Double,
        zoomFactor: Float,
        bearingDeg: Float,
        pitchDeg: Float
    ) {
        bearingAnimJob?.cancel()
        cameraModeAnimJob?.cancel()
        _uiState.update { state ->
            val zoomChanged = kotlin.math.abs(zoomFactor - state.camera.zoom) > 0.03f
            val bearingChanged = kotlin.math.abs(GeoMath.shortestAngleDelta(state.camera.bearingDeg, bearingDeg)) > 1.5f
            state.copy(
                isFollowingVehicle = false,
                isRouteOverview = false,
                isManualBearing = state.isManualBearing || bearingChanged,
                isManualZoomOverride = if (state.navPhase == NavPhase.NAVIGATING && zoomChanged) true else state.isManualZoomOverride,
                camera = state.camera.copy(
                    centerLat = lat,
                    centerLon = lon,
                    zoom = zoomFactor.coerceIn(0.18f, 4.2f),
                    bearingDeg = GeoMath.normalizeAngle(bearingDeg),
                    pitchDeg = pitchDeg.coerceIn(0f, 60f)
                )
            )
        }
    }

    fun onMapTapDismiss() {
        _uiState.update { state ->
            if (state.selectedPoiPreview != null || state.activeInfoCard != null) {
                state.copy(selectedPoiPreview = null, activeInfoCard = null)
            } else state
        }
    }

    fun toggleRouteOverview() {
        val state = _uiState.value
        val route = state.selectedRoute ?: return
        if (state.navPhase != NavPhase.NAVIGATING) return

        if (state.isRouteOverview) {
            recenterCamera()
            return
        }

        val pts = route.polyline + state.vehiclePosition
        val minLat = pts.minOf { it.lat }
        val maxLat = pts.maxOf { it.lat }
        val minLon = pts.minOf { it.lon }
        val maxLon = pts.maxOf { it.lon }
        val midLat = (minLat + maxLat) / 2.0
        val midLon = (minLon + maxLon) / 2.0

        val spanNorthM = GeoMath.haversineMeters(LatLon(minLat, midLon), LatLon(maxLat, midLon)).toFloat()
        val spanEastM = GeoMath.haversineMeters(LatLon(midLat, minLon), LatLon(midLat, maxLon)).toFloat()
        val overviewZoom = minOf(
            240f / spanEastM.coerceAtLeast(120f),
            420f / spanNorthM.coerceAtLeast(180f)
        ).coerceIn(0.20f, 1.25f)

        bearingAnimJob?.cancel()
        _uiState.update { current ->
            current.copy(
                isRouteOverview = true,
                isFollowingVehicle = false,
                isManualBearing = true,
                camera = current.camera.copy(
                    centerLat = midLat,
                    centerLon = midLon,
                    pitchDeg = 0f,
                    anchorYFraction = 0.50f,
                    zoom = overviewZoom,
                    focusNonce = current.camera.focusNonce + 1L
                )
            )
        }
        animateBearingTo(0f)
        showToast("Menampilkan keseluruhan rute")
    }

    fun toggleAutoZoom() {
        val state = _uiState.value
        if (state.isManualZoomOverride && state.isAutoZoomEnabled) {
            _uiState.update { it.copy(isManualZoomOverride = false) }
            showToast("Auto-Zoom kecepatan diaktifkan kembali")
            return
        }
        val next = !state.isAutoZoomEnabled
        _uiState.update {
            it.copy(
                isAutoZoomEnabled = next,
                isManualZoomOverride = false
            )
        }
        showToast(if (next) "Auto-Zoom kecepatan aktif" else "Auto-Zoom kecepatan dimatikan")
    }

    fun onCompassClick() {
        val state = _uiState.value
        val distFromNorth = kotlin.math.abs(GeoMath.shortestAngleDelta(state.camera.bearingDeg, 0f))
        if (distFromNorth > 1.5f) {
            val lockNorthUp = state.preferences.is3DMode || state.navPhase == NavPhase.NAVIGATING
            _uiState.update { it.copy(isManualBearing = lockNorthUp) }
            animateBearingTo(0f)
            showToast("Peta menghadap Utara")
        } else if (state.preferences.is3DMode &&
            kotlin.math.abs(GeoMath.shortestAngleDelta(state.vehicleBearingDeg, 0f)) > 1.5f
        ) {
            _uiState.update { it.copy(isManualBearing = false) }
            animateBearingTo(state.vehicleBearingDeg)
            showToast("Mengikuti arah kendaraan")
        } else {
            _uiState.update { it.copy(isManualBearing = false) }
            animateBearingTo(0f)
        }
    }

    private fun animateBearingTo(targetDeg: Float) {
        bearingAnimJob?.cancel()
        val startDeg = _uiState.value.camera.bearingDeg
        val delta = GeoMath.shortestAngleDelta(startDeg, targetDeg)
        if (kotlin.math.abs(delta) < 0.4f) {
            _uiState.update {
                it.copy(camera = it.camera.copy(bearingDeg = GeoMath.normalizeAngle(targetDeg)))
            }
            return
        }
        bearingAnimJob = viewModelScope.launch {
            val steps = 14
            for (i in 1..steps) {
                val rawT = i / steps.toFloat()
                val easedT = 1f - (1f - rawT) * (1f - rawT) * (1f - rawT)
                val nextBearing = GeoMath.normalizeAngle(startDeg + delta * easedT)
                _uiState.update { current ->
                    current.copy(camera = current.camera.copy(bearingDeg = nextBearing))
                }
                delay(16L)
            }
        }
    }

    fun recenterCamera() {
        bearingAnimJob?.cancel()
        cameraModeAnimJob?.cancel()
        val state = _uiState.value
        val nextCamera = if (state.activeInfoCard is MapPointInfoCard.MyLocation) {
            computeMyLocationFocusCameraState(
                vehiclePosition = state.vehiclePosition,
                vehicleBearingDeg = state.vehicleBearingDeg,
                currentZoom = state.camera.zoom,
                is3DMode = state.preferences.is3DMode,
                currentFocusNonce = state.camera.focusNonce
            )
        } else {
            computeRecenterCameraState(
                vehiclePosition = state.vehiclePosition,
                vehicleBearingDeg = state.vehicleBearingDeg,
                speedKmh = state.speedKmh,
                navPhase = state.navPhase,
                is3DMode = state.preferences.is3DMode,
                isAutoZoomEnabled = state.isAutoZoomEnabled,
                distanceToNextTurnMeters = state.distanceToNextTurnMeters,
                selectedRoute = state.selectedRoute,
                activeStepIndex = state.activeStepIndex,
                nextManeuver = state.nextStep?.maneuver,
                currentFocusNonce = state.camera.focusNonce
            )
        }

        _uiState.update { current ->
            current.copy(
                isFollowingVehicle = true,
                isManualBearing = false,
                isRouteOverview = false,
                isManualZoomOverride = false,
                vehicleBearingDeg = if (current.preferences.is3DMode) nextCamera.bearingDeg else current.vehicleBearingDeg,
                camera = nextCamera
            )
        }
    }

    fun focusCameraOnStep(step: RouteStep) {
        bearingAnimJob?.cancel()
        _uiState.update { state ->
            state.copy(
                activeOverlay = ActiveOverlay.NONE,
                isFollowingVehicle = false,
                isRouteOverview = false,
                camera = state.camera.copy(
                    centerLat = step.lat,
                    centerLon = step.lon,
                    zoom = 1.60f,
                    focusNonce = state.camera.focusNonce + 1L
                )
            )
        }
        showToast("${step.roadName} • ${step.instruction}")
    }

    fun focusCameraOnLocation(latLon: LatLon, label: String) {
        bearingAnimJob?.cancel()
        _uiState.update { state ->
            state.copy(
                activeOverlay = ActiveOverlay.NONE,
                isFollowingVehicle = false,
                isRouteOverview = false,
                camera = state.camera.copy(
                    centerLat = latLon.lat,
                    centerLon = latLon.lon,
                    zoom = 1.55f,
                    focusNonce = state.camera.focusNonce + 1L
                )
            )
        }
        showToast(label)
    }

    fun openMyLocationInfo() {
        val current = _uiState.value
        val alreadyOpen = current.activeInfoCard is MapPointInfoCard.MyLocation
        if (alreadyOpen && isCameraFocusedOnVehicle(current)) {
            dismissInfoCard()
            return
        }
        bearingAnimJob?.cancel()
        cameraModeAnimJob?.cancel()
        val nextCamera = computeMyLocationFocusCameraState(
            vehiclePosition = current.vehiclePosition,
            vehicleBearingDeg = current.vehicleBearingDeg,
            currentZoom = current.camera.zoom,
            is3DMode = current.preferences.is3DMode,
            currentFocusNonce = current.camera.focusNonce
        )
        _uiState.update { state ->
            state.copy(
                activeOverlay = ActiveOverlay.NONE,
                selectedPoiPreview = null,
                isFollowingVehicle = true,
                isManualBearing = false,
                isRouteOverview = false,
                isManualZoomOverride = false,
                activeInfoCard = MapPointInfoCard.MyLocation,
                camera = nextCamera
            )
        }
    }

    fun openDroppedPinInfo() {
        val pin = _uiState.value.droppedPin ?: return
        bearingAnimJob?.cancel()
        cameraModeAnimJob?.cancel()
        _uiState.update {
            it.copy(
                activeOverlay = ActiveOverlay.NONE,
                selectedPoiPreview = null,
                isFollowingVehicle = false,
                isRouteOverview = false,
                activeInfoCard = MapPointInfoCard.DroppedPinInfo(pin),
                camera = it.camera.copy(
                    centerLat = pin.latLon.lat,
                    centerLon = pin.latLon.lon,
                    zoom = it.camera.zoom.coerceAtLeast(1.18f),
                    focusNonce = it.camera.focusNonce + 1L
                )
            )
        }
    }

    fun dismissInfoCard() {
        val current = _uiState.value
        val wasMyLocation = current.activeInfoCard is MapPointInfoCard.MyLocation
        if (wasMyLocation && current.isFollowingVehicle && current.navPhase != NavPhase.NAVIGATING) {
            val restoredCam = computeRecenterCameraState(
                vehiclePosition = current.vehiclePosition,
                vehicleBearingDeg = current.vehicleBearingDeg,
                speedKmh = current.speedKmh,
                navPhase = current.navPhase,
                is3DMode = current.preferences.is3DMode,
                isAutoZoomEnabled = current.isAutoZoomEnabled,
                distanceToNextTurnMeters = current.distanceToNextTurnMeters,
                selectedRoute = current.selectedRoute,
                activeStepIndex = current.activeStepIndex,
                nextManeuver = current.nextStep?.maneuver,
                currentFocusNonce = current.camera.focusNonce
            )
            _uiState.update { it.copy(activeInfoCard = null, camera = restoredCam) }
        } else {
            _uiState.update { it.copy(activeInfoCard = null) }
        }
    }

    fun startRouteFromDroppedPin() {
        val pin = (_uiState.value.activeInfoCard as? MapPointInfoCard.DroppedPinInfo)?.pin
            ?: _uiState.value.droppedPin
            ?: return
        _uiState.update {
            it.copy(
                activeInfoCard = null,
                selectedPoiPreview = null,
                droppedPin = pin
            )
        }
        planRouteTo(
            destination = pin.latLon,
            destinationName = pin.label,
            destinationAddress = pin.address,
            resetWaypoints = true
        )
    }

    fun addDroppedPinAsWaypoint() {
        val pin = (_uiState.value.activeInfoCard as? MapPointInfoCard.DroppedPinInfo)?.pin
            ?: _uiState.value.droppedPin
            ?: return
        _uiState.update { it.copy(activeInfoCard = null) }
        addWaypoint(
            name = pin.label,
            address = pin.address,
            latLon = pin.latLon
        )
    }

    fun toggleSaveActiveInfoLocation() {
        val state = _uiState.value
        val card = state.activeInfoCard ?: return
        val targetPos: LatLon
        val name: String
        val address: String
        val category: String
        when (card) {
            is MapPointInfoCard.MyLocation -> {
                targetPos = state.vehiclePosition
                name = if (state.currentRoadName.isNotBlank()) "Lokasi • ${state.currentRoadName}" else "Lokasi Saya"
                address = "${GeoMath.formatCoordinates(targetPos)} • ${state.activePack.name}"
                category = PoiCategory.HOME_WORK.name
            }
            is MapPointInfoCard.DroppedPinInfo -> {
                targetPos = card.pin.latLon
                name = card.pin.label
                address = card.pin.address
                category = PoiCategory.LANDMARK.name
            }
        }

        val existing = state.savedPlaces.firstOrNull {
            GeoMath.haversineMeters(LatLon(it.lat, it.lon), targetPos) < 45.0
        }
        val placeId = existing?.id ?: "pin_${(targetPos.lat * 10000).roundToInt()}_${(targetPos.lon * 10000).roundToInt()}"

        viewModelScope.launch {
            if (existing != null) {
                val nextFav = !existing.isFavorite
                db.savedPlaceDao().setFavorite(existing.id, nextFav)
                showToast(
                    if (nextFav) "Disimpan ke favorit: ${existing.name}"
                    else "Dihapus dari favorit: ${existing.name}"
                )
            } else {
                db.savedPlaceDao().upsert(
                    SavedPlaceEntity(
                        id = placeId,
                        name = name,
                        category = category,
                        address = address,
                        lat = targetPos.lat,
                        lon = targetPos.lon,
                        regionId = state.activePack.regionId,
                        isFavorite = true,
                        lastVisitedAt = System.currentTimeMillis()
                    )
                )
                showToast("Lokasi disimpan ke favorit: $name")
            }
        }
    }

    fun notifyMessage(message: String) {
        showToast(message)
    }

    fun onMapLongPress(rawLatLon: LatLon) {
        bearingAnimJob?.cancel()
        cameraModeAnimJob?.cancel()
        simJob?.cancel()
        val state = _uiState.value
        val pack = state.activePack
        val distToCenter = GeoMath.haversineMeters(pack.center, rawLatLon)
        val (nearestRoadName, _) = findNearestRoadInfo(pack, rawLatLon)
        val roadLabel = if (distToCenter <= 5500.0) nearestRoadName else "Lokasi Peta"
        val coordText = GeoMath.formatCoordinates(rawLatLon)
        val pinTitle = if (distToCenter <= 5500.0) "Pin • $roadLabel" else "Pin • $coordText"
        val pinAddress = if (distToCenter <= 5500.0) "$coordText • ${pack.name}" else "$coordText • OpenStreetMap"
        val pin = DroppedMapPin(
            latLon = rawLatLon,
            label = pinTitle,
            address = pinAddress
        )

        _uiState.update {
            it.copy(
                activeOverlay = ActiveOverlay.NONE,
                isSimulatingDrive = false,
                selectedPoiPreview = null,
                isFollowingVehicle = false,
                isRouteOverview = false,
                droppedPin = pin,
                activeInfoCard = MapPointInfoCard.DroppedPinInfo(pin),
                camera = it.camera.copy(
                    centerLat = rawLatLon.lat,
                    centerLon = rawLatLon.lon,
                    zoom = it.camera.zoom.coerceAtLeast(1.15f)
                )
            )
        }
        showToast("Pin dijatuhkan di $roadLabel")
    }

    fun onInvalidMapLongPress() {
        showToast("Tekan dan tahan pada area jalan atau peta")
    }

    fun toggle3DMode() {
        bearingAnimJob?.cancel()
        cameraModeAnimJob?.cancel()
        val state = _uiState.value
        val next = !state.preferences.is3DMode
        viewModelScope.launch { prefsRepo.set3DMode(next) }

        val startPitch = state.camera.pitchDeg
        val targetPitch = if (next) {
            if (state.navPhase == NavPhase.NAVIGATING) 60f else 54f
        } else 0f
        val startAnchor = state.camera.anchorYFraction
        val targetAnchor = if (next) {
            if (state.navPhase == NavPhase.NAVIGATING) 0.72f else 0.68f
        } else 0.50f
        val startBearing = state.camera.bearingDeg
        val targetBearing = if (next) state.vehicleBearingDeg else 0f
        val bearingDelta = GeoMath.shortestAngleDelta(startBearing, targetBearing)

        _uiState.update {
            it.copy(
                isManualBearing = false,
                preferences = it.preferences.copy(is3DMode = next)
            )
        }

        cameraModeAnimJob = viewModelScope.launch {
            val steps = 16
            for (i in 1..steps) {
                val rawT = i / steps.toFloat()
                val easedT = 1f - (1f - rawT) * (1f - rawT) * (1f - rawT)
                val nextPitch = startPitch + (targetPitch - startPitch) * easedT
                val nextAnchor = startAnchor + (targetAnchor - startAnchor) * easedT
                val nextBearing = GeoMath.normalizeAngle(startBearing + bearingDelta * easedT)
                _uiState.update { current ->
                    current.copy(
                        camera = current.camera.copy(
                            pitchDeg = nextPitch,
                            anchorYFraction = nextAnchor,
                            bearingDeg = nextBearing
                        )
                    )
                }
                delay(16L)
            }
        }
    }

    fun toggleNightMode() {
        val next = !_uiState.value.preferences.nightMode
        viewModelScope.launch { prefsRepo.setNightMode(next) }
    }

    fun toggleVoiceGuidance() {
        val next = !_uiState.value.preferences.voiceEnabled
        viewModelScope.launch { prefsRepo.setVoiceEnabled(next) }
        _uiState.update {
            it.copy(
                preferences = it.preferences.copy(
                    voiceEnabled = next,
                    voiceVerbosity = if (next) VoiceVerbosity.FULL else VoiceVerbosity.MUTED
                )
            )
        }
        syncForegroundNavigationNotification(force = true)
        showToast(if (next) "Panduan suara aktif" else "Panduan suara dibisukan")
    }

    fun setDistanceUnit(unit: DistanceUnit) {
        viewModelScope.launch { prefsRepo.setDistanceUnit(unit) }
        showToast("Satuan diubah ke ${unit.shortLabel} (${unit.speedUnitLabel})")
    }

    fun setSpeedAlertTolerance(toleranceKmh: Int) {
        viewModelScope.launch { prefsRepo.setSpeedAlertToleranceKmh(toleranceKmh) }
        val unit = _uiState.value.preferences.distanceUnit
        val displayTol = if (unit == DistanceUnit.MILES) (toleranceKmh * 0.621371).roundToInt() else toleranceKmh
        showToast(
            if (toleranceKmh == 0) "Peringatan kecepatan tepat di batas jalan"
            else "Toleransi peringatan kecepatan: +$displayTol ${unit.speedUnitLabel}"
        )
    }

    fun setKeepScreenOn(enabled: Boolean) {
        viewModelScope.launch { prefsRepo.setKeepScreenOn(enabled) }
        showToast(if (enabled) "Layar tetap menyala saat navigasi aktif" else "Layar mengikuti batas waktu sistem")
    }

    fun setAutoPipEnabled(enabled: Boolean) {
        viewModelScope.launch { prefsRepo.setAutoPipEnabled(enabled) }
        showToast(if (enabled) "Jendela mini (PiP) otomatis aktif" else "Jendela mini (PiP) otomatis dinonaktifkan")
    }

    fun saveFamilyShareContact(name: String, phone: String) {
        viewModelScope.launch { prefsRepo.setFamilyShareContact(name, phone) }
        if (phone.isBlank()) {
            showToast("Kontak keluarga dihapus")
        } else {
            showToast("Kontak WhatsApp ${name.ifBlank { "Keluarga" }} disimpan")
        }
    }

    fun setVoiceVerbosity(verbosity: VoiceVerbosity) {
        viewModelScope.launch { prefsRepo.setVoiceVerbosity(verbosity) }
        _uiState.update {
            it.copy(
                preferences = it.preferences.copy(
                    voiceVerbosity = verbosity,
                    voiceEnabled = verbosity != VoiceVerbosity.MUTED
                )
            )
        }
        syncForegroundNavigationNotification(force = true)
        showToast("Panduan suara: ${verbosity.label}")
    }

    fun setVoiceSpeechRate(rate: Float) {
        viewModelScope.launch { prefsRepo.setVoiceSpeechRate(rate) }
    }

    fun testVoiceGuidance() {
        val prefs = _uiState.value.preferences
        if (prefs.voiceVerbosity == VoiceVerbosity.MUTED) {
            showToast("Aktifkan panduan suara terlebih dahulu untuk uji suara")
            return
        }
        val sampleText = if (prefs.distanceUnit == DistanceUnit.MILES) {
            "Contoh panduan suara VeloWay. Dalam 600 kaki, belok kanan ke Jalan Tunjungan."
        } else {
            "Contoh panduan suara VeloWay. Dalam 200 meter, belok kanan ke Jalan Tunjungan."
        }
        voiceManager.speak(
            text = sampleText,
            dedupeKey = "test_voice_${System.currentTimeMillis()}",
            enabled = true,
            speechRate = prefs.voiceSpeechRate
        )
        showToast("Memutar contoh panduan suara...")
    }

    fun toggleAvoidHazards() {
        val next = !_uiState.value.preferences.avoidHazards
        viewModelScope.launch { prefsRepo.setAvoidHazards(next) }
        _uiState.update { it.copy(preferences = it.preferences.copy(avoidHazards = next)) }
        val route = _uiState.value.selectedRoute
        if (route != null && _uiState.value.navPhase == NavPhase.ROUTE_PREVIEW) {
            val dest = route.polyline.last()
            planRouteTo(dest, route.destinationName, route.destinationAddress, resetWaypoints = false)
        }
    }

    fun toggleAvoidTolls() {
        val state = _uiState.value
        val next = !state.preferences.avoidTolls
        viewModelScope.launch { prefsRepo.setAvoidTolls(next) }
        _uiState.update { it.copy(preferences = it.preferences.copy(avoidTolls = next)) }

        val avatar = state.preferences.vehicleAvatar
        if (avatar == VehicleAvatar.MOTOR) {
            showToast(
                if (next) "Preferensi bebas tol disimpan (Motor otomatis bebas tol & layang)"
                else "Preferensi tol Mobil/Bus diubah (Motor tetap otomatis bebas tol)"
            )
        } else {
            showToast(
                if (next) "Menghindari jalan tol untuk ${avatar.title}"
                else "Jalan tol diizinkan untuk ${avatar.title}"
            )
        }

        val route = state.selectedRoute
        val activePhase = state.navPhase
        if (route != null && (activePhase == NavPhase.ROUTE_PREVIEW || activePhase == NavPhase.NAVIGATING)) {
            val dest = route.polyline.last()
            planRouteTo(
                destination = dest,
                destinationName = route.destinationName,
                destinationAddress = route.destinationAddress,
                autoStart = activePhase == NavPhase.NAVIGATING,
                resetWaypoints = false,
                keepSimulationIfActive = activePhase == NavPhase.NAVIGATING && state.isSimulatingDrive
            )
        }
    }

    fun togglePoiCategoryLayer(category: PoiCategory) {
        viewModelScope.launch { prefsRepo.togglePoiCategoryVisibility(category) }
        val preview = _uiState.value.selectedPoiPreview
        val willHide = category !in _uiState.value.preferences.hiddenPoiCategories
        if (willHide && preview?.category == category) {
            _uiState.update { it.copy(selectedPoiPreview = null) }
        }
    }

    fun setAllPoiLayersVisible(visible: Boolean) {
        viewModelScope.launch { prefsRepo.setAllPoiCategoriesVisible(visible) }
        if (!visible) {
            _uiState.update { it.copy(selectedPoiPreview = null) }
        }
        showToast(if (visible) "Semua kategori POI ditampilkan" else "Semua kategori POI disembunyikan")
    }

    fun toggleHazardTypeLayer(type: HazardType) {
        viewModelScope.launch { prefsRepo.toggleHazardTypeVisibility(type) }
    }

    fun setAllHazardLayersVisible(visible: Boolean) {
        viewModelScope.launch { prefsRepo.setAllHazardTypesVisible(visible) }
        showToast(if (visible) "Semua laporan jalan ditampilkan" else "Semua laporan jalan disembunyikan")
    }

    fun toggleStreetLabelsLayer() {
        val next = !_uiState.value.preferences.showStreetLabels
        viewModelScope.launch { prefsRepo.setShowStreetLabels(next) }
    }

    fun toggle3DBuildingsLayer() {
        val next = !_uiState.value.preferences.show3DBuildings
        viewModelScope.launch { prefsRepo.setShow3DBuildings(next) }
    }

    fun resetMapLayers() {
        viewModelScope.launch { prefsRepo.resetMapLayers() }
        showToast("Semua lapisan peta ditampilkan kembali")
    }

    fun selectVehicleAvatar(avatar: VehicleAvatar) {
        viewModelScope.launch { prefsRepo.setVehicleAvatar(avatar) }
        val wasSimulating = _uiState.value.isSimulatingDrive
        val activePhase = _uiState.value.navPhase
        val route = _uiState.value.selectedRoute
        _uiState.update { it.copy(preferences = it.preferences.copy(vehicleAvatar = avatar)) }
        closeOverlay()
        showToast("Rute disesuaikan untuk ${avatar.title}")

        if (route != null && (activePhase == NavPhase.ROUTE_PREVIEW || activePhase == NavPhase.NAVIGATING)) {
            val dest = route.polyline.last()
            planRouteTo(
                destination = dest,
                destinationName = route.destinationName,
                destinationAddress = route.destinationAddress,
                autoStart = activePhase == NavPhase.NAVIGATING,
                resetWaypoints = false,
                keepSimulationIfActive = activePhase == NavPhase.NAVIGATING && wasSimulating
            )
        }
    }

    fun openOverlay(overlay: ActiveOverlay) {
        if (overlay != ActiveOverlay.SEARCH) {
            alongRouteJob?.cancel()
        }
        _uiState.update {
            it.copy(
                activeOverlay = overlay,
                sharePreferredMode = if (overlay == ActiveOverlay.SHARE_ETA) it.sharePreferredMode else null,
                activeInfoCard = if (overlay != ActiveOverlay.NONE) null else it.activeInfoCard,
                routeSheetInitialTab = if (overlay == ActiveOverlay.ROUTE_STEPS) RouteSheetTab.STEPS else it.routeSheetInitialTab,
                historyReturnToMenu = if (overlay == ActiveOverlay.HISTORY) false else it.historyReturnToMenu,
                pickingShortcutTag = if (overlay == ActiveOverlay.SEARCH) it.pickingShortcutTag else null,
                isPickingWaypoint = if (overlay == ActiveOverlay.SEARCH) it.isPickingWaypoint else false,
                isAlongRouteSearch = false,
                isSearchingAlongRoute = false,
                isOnlineSearchAvailable = if (overlay == ActiveOverlay.SEARCH) {
                    hybridSearchRepo.isNetworkAvailable()
                } else it.isOnlineSearchAvailable
            )
        }
    }

    fun openShareEtaSheet(mode: ShareMode? = null) {
        _uiState.update {
            it.copy(
                activeOverlay = ActiveOverlay.SHARE_ETA,
                sharePreferredMode = mode,
                activeInfoCard = null
            )
        }
    }

    fun openRouteDetailsSheet(tab: RouteSheetTab = RouteSheetTab.STEPS) {
        _uiState.update {
            it.copy(
                activeOverlay = ActiveOverlay.ROUTE_STEPS,
                routeSheetInitialTab = tab
            )
        }
    }

    fun openHistoryFromMenu() {
        _uiState.update {
            it.copy(
                activeOverlay = ActiveOverlay.HISTORY,
                historyReturnToMenu = true
            )
        }
    }

    fun closeHistoryOverlay() {
        _uiState.update {
            val nextOverlay = if (it.historyReturnToMenu) ActiveOverlay.MENU else ActiveOverlay.NONE
            it.copy(
                activeOverlay = nextOverlay,
                historyReturnToMenu = false
            )
        }
    }

    fun openShortcutPicker(tag: String) {
        alongRouteJob?.cancel()
        _uiState.update {
            it.copy(
                activeOverlay = ActiveOverlay.SEARCH,
                pickingShortcutTag = tag,
                isPickingWaypoint = false,
                isAlongRouteSearch = false,
                isSearchingAlongRoute = false,
                selectedSearchCategory = "ALL",
                isOnlineSearchAvailable = hybridSearchRepo.isNetworkAvailable()
            )
        }
    }

    fun cancelShortcutPicker() {
        _uiState.update { it.copy(pickingShortcutTag = null) }
    }

    fun openWaypointPicker() {
        if (_uiState.value.waypoints.size >= 3) {
            showToast("Maksimal 3 pemberhentian singgah")
            return
        }
        alongRouteJob?.cancel()
        _uiState.update {
            it.copy(
                activeOverlay = ActiveOverlay.SEARCH,
                pickingShortcutTag = null,
                isPickingWaypoint = true,
                isAlongRouteSearch = false,
                isSearchingAlongRoute = false,
                selectedSearchCategory = "ALL",
                isOnlineSearchAvailable = hybridSearchRepo.isNetworkAvailable()
            )
        }
    }

    fun cancelWaypointPicker() {
        _uiState.update {
            it.copy(
                isPickingWaypoint = false,
                isAlongRouteSearch = false,
                isSearchingAlongRoute = false,
                activeOverlay = ActiveOverlay.NONE
            )
        }
    }

    fun openAlongRouteSearch(initialCategory: AlongRouteCategory = AlongRouteCategory.ALL) {
        val route = _uiState.value.selectedRoute
        if (route == null) {
            showToast("Pilih rute terlebih dahulu untuk mencari di sepanjang rute")
            openOverlay(ActiveOverlay.SEARCH)
            return
        }
        _uiState.update {
            it.copy(
                activeOverlay = ActiveOverlay.SEARCH,
                pickingShortcutTag = null,
                isPickingWaypoint = false,
                isAlongRouteSearch = true,
                alongRouteCategory = initialCategory,
                isOnlineSearchAvailable = hybridSearchRepo.isNetworkAvailable()
            )
        }
        refreshAlongRouteResults()
    }

    fun setAlongRouteSearchMode(enabled: Boolean) {
        if (enabled && _uiState.value.selectedRoute == null) {
            showToast("Belum ada rute aktif untuk pencarian searah")
            return
        }
        if (enabled) {
            _uiState.update {
                it.copy(
                    isAlongRouteSearch = true,
                    isOnlineSearchAvailable = hybridSearchRepo.isNetworkAvailable()
                )
            }
            refreshAlongRouteResults()
        } else {
            alongRouteJob?.cancel()
            _uiState.update {
                it.copy(
                    isAlongRouteSearch = false,
                    isSearchingAlongRoute = false
                )
            }
        }
    }

    fun selectAlongRouteCategory(category: AlongRouteCategory) {
        _uiState.update { it.copy(alongRouteCategory = category) }
        refreshAlongRouteResults()
    }

    private fun refreshAlongRouteResults() {
        alongRouteJob?.cancel()
        val state = _uiState.value
        val route = state.selectedRoute ?: run {
            _uiState.update { it.copy(alongRouteResults = emptyList(), isSearchingAlongRoute = false) }
            return
        }
        val category = state.alongRouteCategory
        val vehiclePos = state.vehiclePosition
        val offlineCandidates = AlongRouteFinder.findAlongRoute(
            route = route,
            vehiclePosition = vehiclePos,
            category = category,
            offlinePois = state.activePack.pois,
            savedPlaces = state.savedPlaces
        )
        val hasNet = hybridSearchRepo.isNetworkAvailable()
        _uiState.update {
            it.copy(
                alongRouteResults = offlineCandidates,
                isSearchingAlongRoute = hasNet,
                isOnlineSearchAvailable = hasNet
            )
        }
        if (!hasNet) return

        alongRouteJob = viewModelScope.launch {
            val onlineCandidates = hybridSearchRepo.searchOnlineAlongRoute(
                route = route,
                vehiclePosition = vehiclePos,
                category = category
            )
            val merged = buildList {
                addAll(offlineCandidates)
                onlineCandidates.forEach { online ->
                    val duplicate = offlineCandidates.any { off ->
                        GeoMath.haversineMeters(
                            LatLon(off.lat, off.lon),
                            LatLon(online.lat, online.lon)
                        ) < 120.0 && off.title.equals(online.title, ignoreCase = true)
                    }
                    if (!duplicate) add(online)
                }
            }.sortedWith(
                compareBy<AlongRouteCandidate> { it.aheadDistanceMeters }
                    .thenBy { it.detourMeters }
            )
            val latest = _uiState.value
            if (latest.isAlongRouteSearch && latest.alongRouteCategory == category) {
                _uiState.update {
                    it.copy(
                        alongRouteResults = merged,
                        isSearchingAlongRoute = false
                    )
                }
            }
        }
    }

    fun selectAlongRouteCandidate(candidate: AlongRouteCandidate) {
        closeOverlay()
        addWaypoint(
            name = candidate.title,
            address = candidate.subtitle,
            latLon = LatLon(candidate.lat, candidate.lon)
        )
    }

    fun onVoiceSearchQuery(spokenText: String) {
        val cleaned = spokenText.trim()
        if (cleaned.isEmpty()) return
        alongRouteJob?.cancel()
        _uiState.update {
            it.copy(
                activeOverlay = ActiveOverlay.SEARCH,
                isAlongRouteSearch = false,
                isSearchingAlongRoute = false,
                selectedSearchCategory = "ALL",
                isOnlineSearchAvailable = hybridSearchRepo.isNetworkAvailable()
            )
        }
        updateSearchQuery(cleaned)
        triggerImmediateAddressSearch()
    }

    fun closeOverlay() {
        alongRouteJob?.cancel()
        _uiState.update {
            it.copy(
                activeOverlay = ActiveOverlay.NONE,
                sharePreferredMode = null,
                historyReturnToMenu = false,
                pickingShortcutTag = null,
                isPickingWaypoint = false,
                isAlongRouteSearch = false,
                isSearchingAlongRoute = false
            )
        }
    }

    fun updateSearchQuery(query: String) {
        val activePack = _uiState.value.activePack
        val offlineHits = if (_uiState.value.selectedSearchCategory == "ALL") {
            hybridSearchRepo.searchOfflineStreets(query, activePack)
        } else {
            emptyList()
        }
        val netAvailable = hybridSearchRepo.isNetworkAvailable()
        _uiState.update {
            it.copy(
                searchQuery = query,
                hybridSearchResults = offlineHits,
                isSearchingOnline = netAvailable && query.trim().length >= 3 && it.selectedSearchCategory == "ALL",
                isOnlineSearchAvailable = netAvailable
            )
        }
        scheduleHybridOnlineSearch(query, debounceMs = 380L)
    }

    fun triggerImmediateAddressSearch() {
        val query = _uiState.value.searchQuery
        if (query.trim().length >= 3) {
            scheduleHybridOnlineSearch(query, debounceMs = 0L)
        }
    }

    private fun scheduleHybridOnlineSearch(query: String, debounceMs: Long) {
        searchJob?.cancel()
        val trimmed = query.trim()
        if (trimmed.length < 3 || _uiState.value.selectedSearchCategory != "ALL") {
            _uiState.update { it.copy(isSearchingOnline = false) }
            return
        }
        val activePack = _uiState.value.activePack
        val offlineHits = hybridSearchRepo.searchOfflineStreets(trimmed, activePack)
        if (!hybridSearchRepo.isNetworkAvailable()) {
            _uiState.update {
                it.copy(
                    hybridSearchResults = offlineHits,
                    isSearchingOnline = false,
                    isOnlineSearchAvailable = false
                )
            }
            return
        }
        searchJob = viewModelScope.launch {
            if (debounceMs > 0L) delay(debounceMs)
            _uiState.update { it.copy(isSearchingOnline = true, isOnlineSearchAvailable = true) }
            val onlineHits = hybridSearchRepo.searchOnlineAddresses(trimmed)
            val merged = buildList {
                addAll(onlineHits)
                offlineHits.forEach { off ->
                    val duplicate = onlineHits.any { on ->
                        GeoMath.haversineMeters(LatLon(on.lat, on.lon), LatLon(off.lat, off.lon)) < 120.0 &&
                            on.title.equals(off.title, ignoreCase = true)
                    }
                    if (!duplicate) add(off)
                }
            }
            if (_uiState.value.searchQuery.trim() == trimmed) {
                _uiState.update {
                    it.copy(
                        hybridSearchResults = merged,
                        isSearchingOnline = false
                    )
                }
            }
        }
    }

    fun selectSearchCategory(category: String) {
        _uiState.update { it.copy(selectedSearchCategory = category) }
        if (category == "ALL" && _uiState.value.searchQuery.trim().length >= 3) {
            scheduleHybridOnlineSearch(_uiState.value.searchQuery, debounceMs = 0L)
        } else if (category != "ALL") {
            searchJob?.cancel()
            _uiState.update { it.copy(hybridSearchResults = emptyList(), isSearchingOnline = false) }
        }
    }

    fun selectHybridSearchResult(result: HybridSearchResult) {
        val currentQuery = _uiState.value.searchQuery.trim()
        recordRecentSearch(
            queryText = currentQuery.ifBlank { result.title },
            title = result.title,
            subtitle = result.subtitle,
            lat = result.lat,
            lon = result.lon,
            regionHint = result.regionHint,
            source = result.source.name
        )
        val shortcutTag = _uiState.value.pickingShortcutTag
        if (shortcutTag != null) {
            saveHybridResultAsPlace(result, shortcutTag = shortcutTag)
            closeOverlay()
            return
        }
        if (_uiState.value.isPickingWaypoint) {
            closeOverlay()
            addWaypoint(
                name = result.title,
                address = result.subtitle,
                latLon = LatLon(result.lat, result.lon)
            )
            return
        }
        closeOverlay()
        viewModelScope.launch {
            val targetPos = LatLon(result.lat, result.lon)
            val state = _uiState.value
            val nearestPack = OfflineCityPackCatalog.findNearestPack(
                lat = result.lat,
                lon = result.lon,
                maxDistanceMeters = 35_000.0
            )

            if (!state.hasRealGpsFix && nearestPack != null && nearestPack.regionId != state.activePack.regionId) {
                val intercityDistKm = (GeoMath.haversineMeters(state.vehiclePosition, targetPos) / 1000.0).roundToInt()
                db.offlineRegionDao().setActiveRegion(nearestPack.regionId)
                prefsRepo.setActiveRegionId(nearestPack.regionId)
                val startPos = nearestPack.nodeMap[nearestPack.defaultStartNodeId]?.let {
                    LatLon(it.lat, it.lon)
                } ?: nearestPack.center

                _uiState.update {
                    it.copy(
                        activePack = nearestPack,
                        vehiclePosition = startPos,
                        isFollowingVehicle = true,
                        camera = it.camera.copy(centerLat = startPos.lat, centerLon = startPos.lon)
                    )
                }
                showToast("Luar Kota ($intercityDistKm km) • Peta ${nearestPack.name} dibuka")
            } else if (!state.hasRealGpsFix && nearestPack == null && GeoMath.haversineMeters(state.vehiclePosition, targetPos) > 25_000.0) {
                val localPack = OfflineCityPackCatalog.buildProceduralPackAround(targetPos.lat, targetPos.lon)
                val startPos = localPack.nodeMap["p_1_1"]?.let { LatLon(it.lat, it.lon) } ?: localPack.center
                _uiState.update {
                    it.copy(
                        activePack = localPack,
                        vehiclePosition = startPos,
                        isFollowingVehicle = true,
                        camera = it.camera.copy(centerLat = startPos.lat, centerLon = startPos.lon)
                    )
                }
                showToast("Alamat ditemukan • Peta lokal offline dibuat di sekitar tujuan")
            }

            _uiState.update { it.copy(droppedPin = null) }
            planRouteTo(
                destination = targetPos,
                destinationName = result.title,
                destinationAddress = result.subtitle
            )
        }
    }

    fun selectRecentSearch(recent: RecentSearchEntity) {
        val resolvedSource = if (recent.source == SearchResultSource.ONLINE_ADDRESS.name) {
            SearchResultSource.ONLINE_ADDRESS
        } else {
            SearchResultSource.OFFLINE_STREET
        }
        selectHybridSearchResult(
            HybridSearchResult(
                id = recent.id,
                title = recent.title,
                subtitle = recent.subtitle,
                lat = recent.lat,
                lon = recent.lon,
                regionHint = recent.regionHint,
                source = resolvedSource
            )
        )
    }

    fun deleteRecentSearch(id: String) {
        viewModelScope.launch {
            db.recentSearchDao().deleteById(id)
        }
    }

    fun clearRecentSearches() {
        viewModelScope.launch {
            db.recentSearchDao().clearAll()
        }
        showToast("Riwayat pencarian dibersihkan")
    }

    private fun recordRecentSearch(
        queryText: String,
        title: String,
        subtitle: String,
        lat: Double,
        lon: Double,
        regionHint: String?,
        source: String
    ) {
        val key = buildRecentSearchKey(title, lat, lon)
        val entry = RecentSearchEntity(
            id = key,
            queryText = queryText.ifBlank { title },
            title = title,
            subtitle = subtitle,
            lat = lat,
            lon = lon,
            regionHint = regionHint,
            source = source,
            searchedAt = System.currentTimeMillis()
        )
        viewModelScope.launch {
            db.recentSearchDao().upsert(entry)
            db.recentSearchDao().pruneOld(keepCount = 12)
        }
    }

    fun saveHybridResultAsPlace(result: HybridSearchResult, shortcutTag: String? = null) {
        viewModelScope.launch {
            if (shortcutTag != null) {
                db.savedPlaceDao().clearShortcutTag(shortcutTag)
            }
            val resolvedRegionId = result.regionHint
                ?: OfflineCityPackCatalog.findNearestPack(result.lat, result.lon, 35_000.0)?.regionId
                ?: "local_grid"
            val entity = SavedPlaceEntity(
                id = "custom_${result.id}",
                name = result.title,
                category = if (shortcutTag != null) PoiCategory.HOME_WORK.name else PoiCategory.LANDMARK.name,
                address = result.subtitle,
                lat = result.lat,
                lon = result.lon,
                regionId = resolvedRegionId,
                isFavorite = true,
                shortcutTag = shortcutTag,
                lastVisitedAt = System.currentTimeMillis()
            )
            db.savedPlaceDao().upsert(entity)
            val msg = when (shortcutTag) {
                "RUMAH" -> "Alamat Rumah diperbarui: ${result.title}"
                "KANTOR" -> "Alamat Kantor diperbarui: ${result.title}"
                else -> "Alamat disimpan ke favorit: ${result.title}"
            }
            showToast(msg)
        }
    }

    fun assignPlaceShortcut(place: SavedPlaceEntity, shortcutTag: String?) {
        viewModelScope.launch {
            if (shortcutTag != null) {
                db.savedPlaceDao().clearShortcutTag(shortcutTag)
                db.savedPlaceDao().assignShortcutTag(place.id, shortcutTag)
                val label = if (shortcutTag == "RUMAH") "Rumah" else "Kantor"
                showToast("Alamat $label diperbarui: ${place.name}")
            } else {
                db.savedPlaceDao().upsert(place.copy(shortcutTag = null))
                showToast("Pintasan alamat dihapus")
            }
        }
    }

    fun deleteSavedCustomPlace(placeId: String) {
        viewModelScope.launch {
            db.savedPlaceDao().deleteById(placeId)
            showToast("Alamat tersimpan dihapus")
        }
    }

    fun saveCurrentRouteDestination(shortcutTag: String? = null) {
        val route = _uiState.value.selectedRoute ?: return
        val dest = route.polyline.lastOrNull() ?: return
        val nearest = OfflineCityPackCatalog.findNearestPack(dest.lat, dest.lon, 35_000.0)
        val regionId = nearest?.regionId ?: _uiState.value.activePack.regionId
        val customId = "custom_${route.destinationName.lowercase().hashCode()}_${(dest.lat * 1000).roundToInt()}"
        viewModelScope.launch {
            if (shortcutTag != null) {
                db.savedPlaceDao().clearShortcutTag(shortcutTag)
            }
            db.savedPlaceDao().upsert(
                SavedPlaceEntity(
                    id = customId,
                    name = route.destinationName,
                    category = if (shortcutTag != null) PoiCategory.HOME_WORK.name else PoiCategory.LANDMARK.name,
                    address = route.destinationAddress,
                    lat = dest.lat,
                    lon = dest.lon,
                    regionId = regionId,
                    isFavorite = true,
                    shortcutTag = shortcutTag,
                    lastVisitedAt = System.currentTimeMillis()
                )
            )
            val msg = when (shortcutTag) {
                "RUMAH" -> "Alamat Rumah diperbarui: ${route.destinationName}"
                "KANTOR" -> "Alamat Kantor diperbarui: ${route.destinationName}"
                else -> "Tujuan disimpan ke daftar favorit"
            }
            showToast(msg)
        }
    }

    fun selectPoi(poi: OfflinePoi) {
        closeOverlay()
        cameraModeAnimJob?.cancel()
        bearingAnimJob?.cancel()
        _uiState.update {
            it.copy(
                selectedPoiPreview = poi,
                activeInfoCard = null,
                isFollowingVehicle = false,
                isRouteOverview = false,
                camera = it.camera.copy(
                    centerLat = poi.lat,
                    centerLon = poi.lon,
                    zoom = it.camera.zoom.coerceAtLeast(1.18f),
                    focusNonce = it.camera.focusNonce + 1L
                )
            )
        }
    }

    fun dismissPoiPreview() {
        _uiState.update { it.copy(selectedPoiPreview = null) }
    }

    fun startRouteFromPreviewedPoi() {
        val poi = _uiState.value.selectedPoiPreview ?: return
        _uiState.update {
            it.copy(
                selectedPoiPreview = null,
                droppedPin = null
            )
        }
        planRouteTo(
            destination = LatLon(poi.lat, poi.lon),
            destinationName = poi.name,
            destinationAddress = poi.address,
            resetWaypoints = true
        )
    }

    fun addPreviewedPoiAsWaypoint() {
        val poi = _uiState.value.selectedPoiPreview ?: return
        _uiState.update { it.copy(selectedPoiPreview = null) }
        addWaypoint(
            name = poi.name,
            address = poi.address,
            latLon = LatLon(poi.lat, poi.lon)
        )
    }

    fun toggleSavePreviewedPoi() {
        val poi = _uiState.value.selectedPoiPreview ?: return
        val placeId = "custom_poi_${poi.id}"
        val existing = _uiState.value.savedPlaces.firstOrNull {
            it.id == placeId || it.name.equals(poi.name, ignoreCase = true)
        }
        viewModelScope.launch {
            if (existing != null) {
                db.savedPlaceDao().setFavorite(existing.id, !existing.isFavorite)
                showToast(
                    if (!existing.isFavorite) "Disimpan ke favorit: ${poi.name}"
                    else "Dihapus dari favorit: ${poi.name}"
                )
            } else {
                db.savedPlaceDao().upsert(
                    SavedPlaceEntity(
                        id = placeId,
                        name = poi.name,
                        category = poi.category.name,
                        address = poi.address,
                        lat = poi.lat,
                        lon = poi.lon,
                        regionId = poi.regionId,
                        isFavorite = true,
                        lastVisitedAt = System.currentTimeMillis()
                    )
                )
                showToast("Disimpan ke favorit: ${poi.name}")
            }
        }
    }

    fun addWaypoint(name: String, address: String, latLon: LatLon) {
        val state = _uiState.value
        val activeRoute = state.selectedRoute
        if (activeRoute == null) {
            planRouteTo(latLon, name, address, resetWaypoints = true)
            return
        }
        if (state.waypoints.size >= 3) {
            showToast("Maksimal 3 pemberhentian singgah")
            return
        }
        val dest = activeRoute.polyline.lastOrNull() ?: return
        val newStop = WaypointStop(
            id = "wp_${UUID.randomUUID().toString().take(8)}",
            name = name,
            address = address,
            latLon = latLon
        )
        val updatedWaypoints = state.waypoints + newStop
        _uiState.update {
            it.copy(
                waypoints = updatedWaypoints,
                isPickingWaypoint = false,
                selectedPoiPreview = null
            )
        }
        planRouteTo(
            destination = dest,
            destinationName = activeRoute.destinationName,
            destinationAddress = activeRoute.destinationAddress,
            resetWaypoints = false
        )
        showToast("Singgah ditambahkan: $name")
    }

    fun removeWaypoint(waypointId: String) {
        val state = _uiState.value
        val activeRoute = state.selectedRoute ?: return
        val dest = activeRoute.polyline.lastOrNull() ?: return
        val updatedWaypoints = state.waypoints.filterNot { it.id == waypointId }
        _uiState.update { it.copy(waypoints = updatedWaypoints) }
        planRouteTo(
            destination = dest,
            destinationName = activeRoute.destinationName,
            destinationAddress = activeRoute.destinationAddress,
            resetWaypoints = false
        )
        showToast("Pemberhentian dihapus")
    }

    fun selectSavedPlace(place: SavedPlaceEntity) {
        val fromSearch = _uiState.value.activeOverlay == ActiveOverlay.SEARCH
        val searchText = _uiState.value.searchQuery.trim()
        val shortcutTag = _uiState.value.pickingShortcutTag
        if (shortcutTag != null) {
            assignPlaceShortcut(place, shortcutTag)
            closeOverlay()
            return
        }
        if (_uiState.value.isPickingWaypoint) {
            closeOverlay()
            addWaypoint(
                name = place.name,
                address = place.address,
                latLon = LatLon(place.lat, place.lon)
            )
            return
        }
        if (fromSearch) {
            recordRecentSearch(
                queryText = searchText.ifBlank { place.name },
                title = place.name,
                subtitle = place.address,
                lat = place.lat,
                lon = place.lon,
                regionHint = place.regionId,
                source = "SAVED_PLACE"
            )
        }
        closeOverlay()
        _uiState.update { it.copy(droppedPin = null, selectedPoiPreview = null) }
        viewModelScope.launch {
            db.savedPlaceDao().markVisited(place.id, System.currentTimeMillis())
            val state = _uiState.value
            val targetPos = LatLon(place.lat, place.lon)
            val knownPack = OfflineCityPackCatalog.allPacks.firstOrNull { it.regionId == place.regionId }

            if (!state.hasRealGpsFix && knownPack != null && knownPack.regionId != state.activePack.regionId) {
                val intercityDistKm = (GeoMath.haversineMeters(state.vehiclePosition, targetPos) / 1000.0).roundToInt()
                db.offlineRegionDao().setActiveRegion(knownPack.regionId)
                prefsRepo.setActiveRegionId(knownPack.regionId)
                val startPos = knownPack.nodeMap[knownPack.defaultStartNodeId]?.let { LatLon(it.lat, it.lon) } ?: knownPack.center

                _uiState.update {
                    it.copy(
                        activePack = knownPack,
                        vehiclePosition = startPos,
                        isFollowingVehicle = true,
                        camera = it.camera.copy(centerLat = startPos.lat, centerLon = startPos.lon)
                    )
                }
                showToast("Luar Kota ($intercityDistKm km) • Peta ${knownPack.name} dibuka")
            } else if (!state.hasRealGpsFix && knownPack == null && GeoMath.haversineMeters(state.vehiclePosition, targetPos) > 25_000.0) {
                val localPack = OfflineCityPackCatalog.buildProceduralPackAround(targetPos.lat, targetPos.lon)
                val startPos = localPack.nodeMap["p_1_1"]?.let { LatLon(it.lat, it.lon) } ?: localPack.center
                _uiState.update {
                    it.copy(
                        activePack = localPack,
                        vehiclePosition = startPos,
                        isFollowingVehicle = true,
                        camera = it.camera.copy(centerLat = startPos.lat, centerLon = startPos.lon)
                    )
                }
                showToast("Peta lokal offline dibuka untuk ${place.name}")
            }

            planRouteTo(
                destination = targetPos,
                destinationName = place.name,
                destinationAddress = place.address,
                resetWaypoints = true
            )
        }
    }

    fun toggleFavoritePlace(place: SavedPlaceEntity) {
        viewModelScope.launch {
            db.savedPlaceDao().setFavorite(place.id, !place.isFavorite)
        }
    }

    fun planRouteTo(
        destination: LatLon,
        destinationName: String,
        destinationAddress: String,
        autoStart: Boolean = false,
        resetWaypoints: Boolean = true,
        keepSimulationIfActive: Boolean = false
    ) {
        val state = _uiState.value
        val origin = state.vehiclePosition
        val activeWaypoints = if (resetWaypoints) emptyList() else state.waypoints
        val hasInternet = osrmRoutingRepo.isNetworkAvailable()
        val requestId = ++activeRouteRequestId
        routeCalcJob?.cancel()

        fun computeOfflineFallback(): List<com.example.map.ComputedRoute> {
            val latestState = _uiState.value
            val pack = if (latestState.activePack.isProceduralFallback &&
                GeoMath.haversineMeters(origin, latestState.activePack.center) >= 1500.0
            ) {
                OfflineCityPackCatalog.buildProceduralPackAround(origin.lat, origin.lon)
            } else {
                latestState.activePack
            }
            val regionalHazards = latestState.hazards.filter { it.regionId == pack.regionId }
            return OfflineRouter.findMultiStopRoutes(
                pack = pack,
                origin = origin,
                waypoints = activeWaypoints,
                destination = destination,
                destinationName = destinationName,
                destinationAddress = destinationAddress,
                hazards = regionalHazards,
                avoidHazards = latestState.preferences.avoidHazards,
                vehicleAvatar = latestState.preferences.vehicleAvatar,
                avoidTolls = latestState.preferences.avoidTolls
            )
        }

        if (!hasInternet) {
            val offlineRoutes = computeOfflineFallback()
            if (offlineRoutes.isNotEmpty()) {
                val wasNavigating = state.navPhase == NavPhase.NAVIGATING
                val shouldNavigate = autoStart || wasNavigating
                val shouldSimulate = keepSimulationIfActive || (shouldNavigate && state.isSimulatingDrive)
                applyComputedRoutes(
                    routes = offlineRoutes,
                    destination = destination,
                    destinationName = destinationName,
                    activeWaypoints = activeWaypoints,
                    autoStart = shouldNavigate,
                    speakStart = autoStart && !wasNavigating
                )
                if (shouldSimulate) {
                    _uiState.update { it.copy(isSimulatingDrive = true) }
                    runDriveSimulation(offlineRoutes.first())
                }
            } else {
                showToast("Tujuan sangat dekat dari posisi Anda")
            }
            return
        }

        if (state.navPhase == NavPhase.IDLE || state.routeOptions.isEmpty()) {
            showToast("Menghitung rute jalan OpenStreetMap...")
        }

        // Prioritize real OpenStreetMap road routing (OSRM primary + backup mirror) when online,
        // and only fall back to offline vector graph if all online routers fail.
        routeCalcJob = viewModelScope.launch {
            val latestPrefs = _uiState.value.preferences
            val osrmRoutes = osrmRoutingRepo.findMultiStopRoutes(
                origin = origin,
                waypoints = activeWaypoints,
                destination = destination,
                destinationName = destinationName,
                destinationAddress = destinationAddress,
                hazards = _uiState.value.hazards,
                vehicleAvatar = latestPrefs.vehicleAvatar,
                avoidTolls = latestPrefs.avoidTolls
            )
            if (requestId != activeRouteRequestId) return@launch

            val resolvedRoutes = osrmRoutes.ifEmpty { computeOfflineFallback() }
            if (resolvedRoutes.isNotEmpty()) {
                val latestState = _uiState.value
                val wasNavigating = latestState.navPhase == NavPhase.NAVIGATING
                val shouldNavigate = autoStart || wasNavigating
                val shouldSimulate = keepSimulationIfActive || (shouldNavigate && latestState.isSimulatingDrive)
                applyComputedRoutes(
                    routes = resolvedRoutes,
                    destination = destination,
                    destinationName = destinationName,
                    activeWaypoints = activeWaypoints,
                    autoStart = shouldNavigate,
                    speakStart = autoStart && !wasNavigating
                )
                if (shouldSimulate) {
                    _uiState.update { it.copy(isSimulatingDrive = true) }
                    runDriveSimulation(resolvedRoutes.first())
                }
            } else {
                showToast("Tujuan sangat dekat dari posisi Anda")
            }
        }
    }

    private fun applyComputedRoutes(
        routes: List<ComputedRoute>,
        destination: LatLon,
        destinationName: String,
        activeWaypoints: List<WaypointStop>,
        autoStart: Boolean,
        speakStart: Boolean
    ) {
        val state = _uiState.value
        val primary = routes.first()
        val initialBearing = GeoMath.computePolylineLookaheadBearing(
            polyline = primary.polyline,
            segmentIndex = 0,
            distanceIntoSegmentM = 0.0,
            lookaheadMeters = 42.0
        ) ?: state.vehicleBearingDeg

        val firstTurnStep = primary.steps.drop(1).firstOrNull {
            it.maneuver != ManeuverType.STRAIGHT && it.maneuver != ManeuverType.START
        }
        val firstTurnDist = primary.steps.firstOrNull()?.distanceToNextMeters ?: 200.0
        val startChaseZoom = GeoMath.computeNavigationAutoZoom(
            speedKmh = 42,
            distanceToTurnMeters = firstTurnDist,
            nextManeuver = firstTurnStep?.maneuver
        )

        if (autoStart && !state.preferences.is3DMode) {
            viewModelScope.launch { prefsRepo.set3DMode(true) }
        }

        _uiState.update {
            val use3DChase = autoStart || it.preferences.is3DMode
            val chaseTarget = if (autoStart) {
                computeForwardChaseTarget(
                    vehiclePos = it.vehiclePosition,
                    bearingDeg = initialBearing,
                    zoom = startChaseZoom,
                    is3D = true,
                    isNavigating = true
                )
            } else {
                LatLon((it.vehiclePosition.lat + destination.lat) / 2.0, (it.vehiclePosition.lon + destination.lon) / 2.0)
            }
            it.copy(
                preferences = if (autoStart) it.preferences.copy(is3DMode = true) else it.preferences,
                routeOptions = routes,
                selectedRouteIndex = 0,
                waypoints = activeWaypoints,
                selectedPoiPreview = null,
                activeInfoCard = null,
                navPhase = if (autoStart) NavPhase.NAVIGATING else NavPhase.ROUTE_PREVIEW,
                activeStepIndex = 0,
                distanceToNextTurnMeters = primary.steps.firstOrNull()?.distanceToNextMeters ?: 0.0,
                remainingDistanceMeters = primary.totalDistanceMeters,
                remainingDurationSeconds = primary.estimatedDurationSeconds,
                routeProgress = 0f,
                vehicleBearingDeg = initialBearing,
                isFollowingVehicle = autoStart,
                isManualBearing = false,
                isRouteOverview = false,
                isManualZoomOverride = false,
                camera = it.camera.copy(
                    centerLat = chaseTarget.lat,
                    centerLon = chaseTarget.lon,
                    bearingDeg = if (autoStart) initialBearing else 0f,
                    zoom = if (autoStart) startChaseZoom else 0.72f,
                    pitchDeg = if (autoStart) 58f else if (use3DChase) 36f else 0f,
                    anchorYFraction = if (autoStart) 0.72f else 0.50f,
                    focusNonce = if (it.navPhase != NavPhase.NAVIGATING || autoStart) {
                        it.camera.focusNonce + 1L
                    } else {
                        it.camera.focusNonce
                    }
                )
            )
        }

        if (autoStart && speakStart) {
            tripStartTimeMs = System.currentTimeMillis()
            voiceManager.speak(
                "Navigasi dimulai menuju $destinationName",
                dedupeKey = "nav_start",
                enabled = state.preferences.voiceVerbosity != VoiceVerbosity.MUTED,
                speechRate = state.preferences.voiceSpeechRate
            )
        }
    }

    fun selectRouteOption(index: Int) {
        val route = _uiState.value.routeOptions.getOrNull(index) ?: return
        _uiState.update {
            it.copy(
                selectedRouteIndex = index,
                remainingDistanceMeters = route.totalDistanceMeters,
                remainingDurationSeconds = route.estimatedDurationSeconds,
                distanceToNextTurnMeters = route.steps.firstOrNull()?.distanceToNextMeters ?: 0.0
            )
        }
    }

    fun startNavigation(simulateDrive: Boolean) {
        bearingAnimJob?.cancel()
        cameraModeAnimJob?.cancel()
        val state = _uiState.value
        val route = state.selectedRoute ?: return
        val startPos = if (simulateDrive) {
            route.polyline.firstOrNull() ?: state.vehiclePosition
        } else {
            state.vehiclePosition
        }
        val startBearing = GeoMath.computePolylineLookaheadBearing(
            polyline = route.polyline,
            segmentIndex = 0,
            distanceIntoSegmentM = 0.0,
            lookaheadMeters = 42.0
        ) ?: if (route.polyline.size >= 2) {
            GeoMath.bearingDegrees(route.polyline[0], route.polyline[1])
        } else state.vehicleBearingDeg

        val firstTurn = route.steps.drop(1).firstOrNull {
            it.maneuver != ManeuverType.STRAIGHT && it.maneuver != ManeuverType.START
        }
        val firstTurnDist = route.steps.firstOrNull()?.distanceToNextMeters ?: 200.0
        val chaseZoom = GeoMath.computeNavigationAutoZoom(
            speedKmh = 42,
            distanceToTurnMeters = firstTurnDist,
            nextManeuver = firstTurn?.maneuver
        )
        val chaseTarget = computeForwardChaseTarget(
            vehiclePos = startPos,
            bearingDeg = startBearing,
            zoom = chaseZoom,
            is3D = true,
            isNavigating = true
        )

        if (!state.preferences.is3DMode) {
            viewModelScope.launch { prefsRepo.set3DMode(true) }
        }

        lastRerouteAttemptMs = 0L
        tripStartTimeMs = System.currentTimeMillis()
        _uiState.update {
            it.copy(
                preferences = it.preferences.copy(is3DMode = true),
                navPhase = NavPhase.NAVIGATING,
                isSimulatingDrive = simulateDrive,
                activeStepIndex = 0,
                routeProgress = 0f,
                isFollowingVehicle = true,
                isManualBearing = false,
                isRouteOverview = false,
                isManualZoomOverride = false,
                vehiclePosition = startPos,
                vehicleBearingDeg = startBearing,
                camera = it.camera.copy(
                    centerLat = chaseTarget.lat,
                    centerLon = chaseTarget.lon,
                    bearingDeg = startBearing,
                    pitchDeg = 58f,
                    zoom = chaseZoom,
                    anchorYFraction = 0.72f,
                    focusNonce = it.camera.focusNonce + 1L
                )
            )
        }

        val firstInst = route.steps.getOrNull(1)?.instruction ?: route.steps.firstOrNull()?.instruction ?: "Ikuti jalur"
        voiceManager.speak(
            if (simulateDrive) "Mode simulasi dimulai. $firstInst" else "Navigasi dimulai. $firstInst",
            dedupeKey = "start_nav_${route.destinationName}",
            enabled = state.preferences.voiceVerbosity != VoiceVerbosity.MUTED,
            speechRate = state.preferences.voiceSpeechRate
        )

        syncForegroundNavigationNotification(force = true)

        if (simulateDrive) {
            runDriveSimulation(route)
        }
    }

    private fun runDriveSimulation(route: ComputedRoute) {
        simJob?.cancel()
        simJob = viewModelScope.launch {
            val points = route.polyline
            if (points.size < 2) return@launch

            // Allow MapLibre's 420ms Waze chase-cam swoop-in to land smoothly behind the vehicle
            delay(460L)

            val segmentLengths = points.zipWithNext { a, b -> GeoMath.haversineMeters(a, b) }
            val totalDist = segmentLengths.sum().coerceAtLeast(1.0)
            var traveledDist = 0.0
            var currentSeg = 0
            var segProgressM = 0.0
            val tickMs = 33L
            val simSpeedMps = 14.5 // ~52 km/h silky-smooth 30 FPS visual drive speed

            while (traveledDist < totalDist && _uiState.value.isSimulatingDrive && _uiState.value.navPhase == NavPhase.NAVIGATING) {
                val stepDist = simSpeedMps * (tickMs / 1000.0)
                traveledDist += stepDist
                segProgressM += stepDist

                while (currentSeg < segmentLengths.lastIndex && segProgressM > segmentLengths[currentSeg]) {
                    segProgressM -= segmentLengths[currentSeg]
                    currentSeg++
                }

                val segLen = segmentLengths.getOrNull(currentSeg)?.coerceAtLeast(1.0) ?: 1.0
                val t = (segProgressM / segLen).coerceIn(0.0, 1.0)
                val a = points[currentSeg]
                val b = points[(currentSeg + 1).coerceAtMost(points.lastIndex)]

                val lat = a.lat + (b.lat - a.lat) * t
                val lon = a.lon + (b.lon - a.lon) * t
                val currentPos = LatLon(lat, lon)
                val vehicleTargetBearing = GeoMath.computePolylineLookaheadBearing(
                    polyline = points,
                    segmentIndex = currentSeg,
                    distanceIntoSegmentM = segProgressM,
                    lookaheadMeters = 20.0
                ) ?: GeoMath.bearingDegrees(a, b)
                val cameraTargetBearing = GeoMath.computePolylineLookaheadBearing(
                    polyline = points,
                    segmentIndex = currentSeg,
                    distanceIntoSegmentM = segProgressM,
                    lookaheadMeters = 48.0
                ) ?: vehicleTargetBearing

                val step = route.steps.getOrNull(currentSeg)
                val nextStep = route.steps.getOrNull(currentSeg + 1)
                val distToTurn = (segLen - segProgressM).coerceAtLeast(0.0)
                val remDist = (totalDist - traveledDist).coerceAtLeast(0.0)
                val speedKmh = ((step?.speedLimitKmh ?: 50) * 0.88).roundToInt()
                val remSec = (remDist / (speedKmh / 3.6).coerceAtLeast(6.0)).roundToInt()

                _uiState.update { current ->
                    val smoothVehicleBearing = GeoMath.lerpAngle(current.vehicleBearingDeg, vehicleTargetBearing, 0.22f)
                    val camBearingDelta = kotlin.math.abs(GeoMath.shortestAngleDelta(current.camera.bearingDeg, cameraTargetBearing))
                    val smoothCamBearing = when {
                        current.isManualBearing -> current.camera.bearingDeg
                        !current.preferences.is3DMode -> 0f
                        camBearingDelta < 1.2f -> current.camera.bearingDeg
                        else -> GeoMath.lerpAngle(current.camera.bearingDeg, cameraTargetBearing, 0.085f)
                    }
                    val targetAutoZoom = GeoMath.computeNavigationAutoZoom(
                        speedKmh = speedKmh,
                        distanceToTurnMeters = distToTurn,
                        nextManeuver = nextStep?.maneuver
                    )
                    val shouldAutoZoom = current.isFollowingVehicle &&
                        !current.isRouteOverview &&
                        current.isAutoZoomEnabled &&
                        !current.isManualZoomOverride
                    val nextZoom = if (shouldAutoZoom) {
                        (current.camera.zoom + (targetAutoZoom - current.camera.zoom) * 0.09f).coerceIn(0.20f, 4.2f)
                    } else {
                        current.camera.zoom
                    }
                    val chaseTarget = computeForwardChaseTarget(
                        vehiclePos = currentPos,
                        bearingDeg = smoothCamBearing,
                        zoom = nextZoom,
                        is3D = current.preferences.is3DMode,
                        isNavigating = true
                    )

                    current.copy(
                        vehiclePosition = currentPos,
                        vehicleBearingDeg = smoothVehicleBearing,
                        speedKmh = speedKmh,
                        currentRoadName = step?.roadName ?: current.currentRoadName,
                        speedLimitKmh = step?.speedLimitKmh ?: 50,
                        activeStepIndex = currentSeg,
                        distanceToNextTurnMeters = distToTurn,
                        remainingDistanceMeters = remDist,
                        remainingDurationSeconds = remSec,
                        routeProgress = (traveledDist / totalDist).toFloat().coerceIn(0f, 1f),
                        camera = if (current.isFollowingVehicle && !current.isRouteOverview) {
                            current.camera.copy(
                                centerLat = chaseTarget.lat,
                                centerLon = chaseTarget.lon,
                                pitchDeg = if (current.preferences.is3DMode) 58f else 0f,
                                anchorYFraction = if (current.preferences.is3DMode) 0.72f else 0.50f,
                                bearingDeg = smoothCamBearing,
                                zoom = nextZoom
                            )
                        } else current.camera
                    )
                }

                val simGuidance = computeLaneGuidance(_uiState.value)
                val simTurnStep = simGuidance?.upcomingTurnStep
                val simTurnDist = simGuidance?.distanceToTurnMeters ?: distToTurn
                if (simTurnStep != null && simTurnDist in 35.0..125.0 &&
                    simTurnStep.maneuver != ManeuverType.STRAIGHT &&
                    simTurnStep.maneuver != ManeuverType.START
                ) {
                    val prefs = _uiState.value.preferences
                    val distPhrase = if (prefs.distanceUnit == DistanceUnit.MILES) {
                        "${(simTurnDist * 3.28084).roundToInt()} kaki"
                    } else {
                        "${simTurnDist.roundToInt()} meter"
                    }
                    voiceManager.speak(
                        text = "Dalam $distPhrase, ${simTurnStep.instruction}",
                        dedupeKey = "sim_step_${simTurnStep.nodeIndex}",
                        enabled = prefs.voiceVerbosity != VoiceVerbosity.MUTED,
                        speechRate = prefs.voiceSpeechRate
                    )
                }

                checkHazardProximity(currentPos)
                syncForegroundNavigationNotification(force = false)
                delay(tickMs)
            }

            if (_uiState.value.isSimulatingDrive && _uiState.value.navPhase == NavPhase.NAVIGATING) {
                completeNavigation(route, simulated = true)
            }
        }
    }

    private fun completeNavigation(route: ComputedRoute, simulated: Boolean) {
        simJob?.cancel()
        val elapsedSec = ((System.currentTimeMillis() - tripStartTimeMs) / 1000L).toInt().coerceAtLeast(10)
        val finalPos = route.polyline.lastOrNull() ?: _uiState.value.vehiclePosition
        val avgKmh = ((route.totalDistanceMeters / elapsedSec) * 3.6).roundToInt().coerceIn(22, 75)

        viewModelScope.launch {
            db.tripHistoryDao().insert(
                TripHistoryEntity(
                    originName = _uiState.value.activePack.name,
                    destinationName = route.destinationName,
                    regionId = _uiState.value.activePack.regionId,
                    distanceMeters = route.totalDistanceMeters,
                    durationSeconds = route.estimatedDurationSeconds,
                    avgSpeedKmh = avgKmh,
                    wasSimulated = simulated
                )
            )
        }

        voiceManager.speak(
            "Anda telah tiba di ${route.destinationName}",
            dedupeKey = "arrived_${route.destinationName}",
            enabled = _uiState.value.preferences.voiceVerbosity != VoiceVerbosity.MUTED,
            speechRate = _uiState.value.preferences.voiceSpeechRate
        )

        _uiState.update {
            it.copy(
                navPhase = NavPhase.ARRIVED,
                isSimulatingDrive = false,
                speedKmh = 0,
                routeProgress = 1f,
                remainingDistanceMeters = 0.0,
                remainingDurationSeconds = 0,
                vehiclePosition = finalPos,
                upcomingHazardAlert = null
            )
        }
        NavigationForegroundService.stop(getApplication())
    }

    fun stopNavigation() {
        activeRouteRequestId++
        routeCalcJob?.cancel()
        lastRerouteAttemptMs = 0L
        simJob?.cancel()
        cameraModeAnimJob?.cancel()
        NavigationForegroundService.stop(getApplication())
        lastNotifStepIdx = -1
        lastNotifUpdateMs = 0L
        _uiState.update { state ->
            state.copy(
                navPhase = NavPhase.IDLE,
                isSimulatingDrive = false,
                routeOptions = emptyList(),
                selectedRouteIndex = 0,
                activeStepIndex = 0,
                waypoints = emptyList(),
                isPickingWaypoint = false,
                selectedPoiPreview = null,
                activeInfoCard = null,
                speedKmh = if (state.hasRealGpsFix) state.speedKmh else 0,
                upcomingHazardAlert = null,
                droppedPin = null,
                routeProgress = 0f,
                isFollowingVehicle = true,
                isManualBearing = false,
                isRouteOverview = false,
                isManualZoomOverride = false,
                camera = state.camera.copy(
                    centerLat = state.vehiclePosition.lat,
                    centerLon = state.vehiclePosition.lon,
                    zoom = 1.05f,
                    pitchDeg = if (state.preferences.is3DMode) 54f else 0f,
                    bearingDeg = if (state.preferences.is3DMode) state.vehicleBearingDeg else 0f,
                    anchorYFraction = if (state.preferences.is3DMode) 0.68f else 0.50f,
                    focusNonce = state.camera.focusNonce + 1L
                )
            )
        }
    }

    private fun syncForegroundNavigationNotification(force: Boolean) {
        val state = _uiState.value
        if (state.navPhase != NavPhase.NAVIGATING || !state.hasLocationPermission) return
        val route = state.selectedRoute ?: return
        val now = System.currentTimeMillis()
        if (!force && state.activeStepIndex == lastNotifStepIdx && (now - lastNotifUpdateMs) < 2000L) {
            return
        }
        lastNotifStepIdx = state.activeStepIndex
        lastNotifUpdateMs = now

        val guidance = computeLaneGuidance(state)
        val turnStep = guidance?.upcomingTurnStep ?: state.nextStep ?: state.activeStep
        val turnDistM = guidance?.distanceToTurnMeters ?: state.distanceToNextTurnMeters
        val distLabel = formatDistanceMeters(turnDistM, state.preferences.distanceUnit)
        val title = if (turnStep != null) {
            "${turnStep.instruction} • $distLabel"
        } else {
            "Menuju ${route.destinationName}"
        }
        val remDistLabel = formatDistanceMeters(state.remainingDistanceMeters, state.preferences.distanceUnit)
        val remDurLabel = formatDurationSeconds(state.remainingDurationSeconds)
        val etaLabel = formatEtaClock(state.remainingDurationSeconds)
        val subtitle = "${state.currentRoadName} • Sisa $remDistLabel ($remDurLabel) • Tiba $etaLabel"

        NavigationForegroundService.startOrUpdate(
            context = getApplication(),
            title = title,
            subtitle = subtitle,
            destination = route.destinationName,
            voiceEnabled = state.preferences.voiceEnabled
        )
    }

    fun reportHazard(type: HazardType) {
        val state = _uiState.value
        val targetPos = if (state.isFollowingVehicle) state.vehiclePosition else LatLon(state.camera.centerLat, state.camera.centerLon)
        val (roadName, _) = findNearestRoadInfo(state.activePack, targetPos)

        val report = HazardReportEntity(
            id = "hz_${UUID.randomUUID().toString().take(8)}",
            type = type.name,
            title = type.label,
            roadName = roadName,
            lat = targetPos.lat,
            lon = targetPos.lon,
            regionId = state.activePack.regionId,
            upvotes = 1,
            createdAt = System.currentTimeMillis(),
            isUserCreated = true
        )

        viewModelScope.launch {
            db.hazardReportDao().insert(report)
        }
        closeOverlay()
        showToast("Laporan ${type.label} disimpan di $roadName")
        voiceManager.speak(
            "Terima kasih, laporan ${type.label} telah ditambahkan",
            dedupeKey = "rep_${report.id}",
            enabled = state.preferences.voiceVerbosity == VoiceVerbosity.FULL,
            speechRate = state.preferences.voiceSpeechRate
        )
    }

    fun upvoteHazard(reportId: String) {
        viewModelScope.launch {
            db.hazardReportDao().upvote(reportId)
        }
        showToast("Laporan dikonfirmasi masih aktif")
    }

    fun deleteHazard(reportId: String) {
        viewModelScope.launch {
            db.hazardReportDao().deleteById(reportId)
        }
        showToast("Laporan dihapus")
    }

    fun clearTripHistory() {
        viewModelScope.launch {
            db.tripHistoryDao().clearAll()
        }
        showToast("Riwayat perjalanan dibersihkan")
    }

    private fun checkHazardProximity(pos: LatLon) {
        val state = _uiState.value
        val hiddenHazards = state.preferences.hiddenHazardTypes
        val nearby = state.hazards
            .filter { hz ->
                val hzType = HazardType.entries.firstOrNull { it.name == hz.type }
                hz.regionId == state.activePack.regionId && (hzType == null || hzType !in hiddenHazards)
            }
            .map { it to GeoMath.haversineMeters(pos, LatLon(it.lat, it.lon)) }
            .filter { it.second <= 220.0 }
            .minByOrNull { it.second }

        if (nearby != null) {
            val (hazard, dist) = nearby
            if (state.upcomingHazardAlert?.id != hazard.id) {
                val hazardType = HazardType.entries.firstOrNull { it.name == hazard.type }
                if (hazardType != null && state.navPhase == NavPhase.NAVIGATING) {
                    voiceManager.speak(
                        "${hazardType.speakPhrase} di ${hazard.roadName}",
                        dedupeKey = "hz_alert_${hazard.id}",
                        enabled = state.preferences.voiceVerbosity == VoiceVerbosity.FULL,
                        speechRate = state.preferences.voiceSpeechRate
                    )
                }
            }
            _uiState.update {
                it.copy(upcomingHazardAlert = hazard, distanceToUpcomingHazardM = dist.roundToInt())
            }
        } else if (state.upcomingHazardAlert != null) {
            _uiState.update { it.copy(upcomingHazardAlert = null, distanceToUpcomingHazardM = 0) }
        }
    }

    private fun findNearestRoadInfo(pack: OfflineCityVectorPack, pos: LatLon): Pair<String, Int> {
        var bestDist = Double.MAX_VALUE
        var bestName = "Jalan Lokal"
        var bestLimit = 40
        for (edge in pack.edges) {
            val a = pack.nodeMap[edge.fromId] ?: continue
            val b = pack.nodeMap[edge.toId] ?: continue
            val d = GeoMath.pointToSegmentDistanceMeters(pos, LatLon(a.lat, a.lon), LatLon(b.lat, b.lon))
            if (d < bestDist) {
                bestDist = d
                bestName = edge.roadName
                bestLimit = edge.speedLimitKmh
            }
        }
        return bestName to bestLimit
    }

    private fun showToast(message: String) {
        lastToastJob?.cancel()
        _uiState.update { it.copy(toastMessage = message) }
        lastToastJob = viewModelScope.launch {
            delay(2800L)
            _uiState.update { it.copy(toastMessage = null) }
        }
    }

    override fun onCleared() {
        super.onCleared()
        NavigationForegroundService.stop(getApplication())
        voiceManager.shutdown()
    }
}

internal fun computeForwardChaseTarget(
    vehiclePos: LatLon,
    bearingDeg: Float,
    zoom: Float,
    is3D: Boolean,
    isNavigating: Boolean
): LatLon {
    if (!is3D) return vehiclePos
    val forwardM = if (isNavigating) {
        (102.0 / zoom.coerceIn(0.8f, 2.4f)).coerceIn(45.0, 110.0)
    } else {
        (96.0 / zoom.coerceIn(0.8f, 2.4f)).coerceIn(38.0, 82.0)
    }
    return GeoMath.offsetByBearing(vehiclePos, bearingDeg, forwardM)
}

internal fun computeRecenterCameraState(
    vehiclePosition: LatLon,
    vehicleBearingDeg: Float,
    speedKmh: Int,
    navPhase: NavPhase,
    is3DMode: Boolean,
    isAutoZoomEnabled: Boolean,
    distanceToNextTurnMeters: Double,
    selectedRoute: ComputedRoute?,
    activeStepIndex: Int,
    nextManeuver: ManeuverType?,
    currentFocusNonce: Long
): MapCamera3D {
    val isNavigating = navPhase == NavPhase.NAVIGATING
    val routeLookahead = if (selectedRoute != null) {
        val segIdx = if (isNavigating) activeStepIndex else 0
        GeoMath.computePolylineLookaheadBearing(selectedRoute.polyline, segIdx, 0.0, 28.0)
    } else null

    val targetHeading = if (speedKmh <= 6 && routeLookahead != null) {
        routeLookahead
    } else {
        vehicleBearingDeg
    }

    val targetBearing = if (is3DMode) GeoMath.normalizeAngle(targetHeading) else 0f
    val targetPitch = if (is3DMode) {
        if (isNavigating) 58f else 56f
    } else 0f
    val targetAnchor = if (is3DMode) {
        if (isNavigating) 0.72f else 0.68f
    } else 0.50f

    // Google Maps-style street-level focus zoom when pressing Pusatkan
    val targetZoom = when {
        isNavigating && isAutoZoomEnabled -> GeoMath.computeNavigationAutoZoom(
            speedKmh = speedKmh.coerceAtLeast(35),
            distanceToTurnMeters = distanceToNextTurnMeters,
            nextManeuver = nextManeuver
        ).coerceAtLeast(1.62f)
        isNavigating -> 1.72f
        else -> 1.75f
    }

    val chaseTarget = computeForwardChaseTarget(
        vehiclePos = vehiclePosition,
        bearingDeg = targetBearing,
        zoom = targetZoom,
        is3D = is3DMode,
        isNavigating = isNavigating
    )

    return MapCamera3D(
        centerLat = chaseTarget.lat,
        centerLon = chaseTarget.lon,
        bearingDeg = targetBearing,
        pitchDeg = targetPitch,
        zoom = targetZoom,
        anchorYFraction = targetAnchor,
        focusNonce = currentFocusNonce + 1L
    )
}

internal fun computeMyLocationFocusCameraState(
    vehiclePosition: LatLon,
    vehicleBearingDeg: Float,
    currentZoom: Float,
    is3DMode: Boolean,
    currentFocusNonce: Long
): MapCamera3D {
    val targetBearing = if (is3DMode) GeoMath.normalizeAngle(vehicleBearingDeg) else 0f
    val targetPitch = if (is3DMode) 42f else 0f
    val targetZoom = when {
        currentZoom < 1.85f -> 1.85f
        currentZoom <= 2.15f -> currentZoom
        else -> 2.05f
    }
    return MapCamera3D(
        centerLat = vehiclePosition.lat,
        centerLon = vehiclePosition.lon,
        bearingDeg = targetBearing,
        pitchDeg = targetPitch,
        zoom = targetZoom,
        anchorYFraction = 0.50f,
        focusNonce = currentFocusNonce + 1L
    )
}

internal fun isCameraFocusedOnVehicle(state: NavUiState): Boolean {
    if (!state.isFollowingVehicle || state.isRouteOverview) return false
    val expectedMinZoom = if (state.activeInfoCard is MapPointInfoCard.MyLocation) 1.65f else 1.48f
    if (state.camera.zoom < expectedMinZoom) return false
    val distFromVehicleM = GeoMath.haversineMeters(
        LatLon(state.camera.centerLat, state.camera.centerLon),
        state.vehiclePosition
    )
    return distFromVehicleM <= 95.0
}

internal fun buildRecentSearchKey(title: String, lat: Double, lon: Double): String {
    val normTitle = title.trim().lowercase(Locale.ROOT)
    val latKey = (lat * 1000.0).roundToInt()
    val lonKey = (lon * 1000.0).roundToInt()
    return "rs_${normTitle.hashCode()}_${latKey}_${lonKey}"
}
