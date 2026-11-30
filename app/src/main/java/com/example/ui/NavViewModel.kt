package com.example.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.local.HazardReportEntity
import com.example.data.local.OfflineRegionEntity
import com.example.data.local.SavedPlaceEntity
import com.example.data.local.TripHistoryEntity
import com.example.data.local.UserPreferences
import com.example.data.local.UserPreferencesRepository
import com.example.data.local.VeloWayDatabase
import com.example.location.LiveLocationTracker
import com.example.location.VoiceGuidanceManager
import com.example.map.ComputedRoute
import com.example.map.GeoMath
import com.example.map.HazardType
import com.example.map.HybridAddressSearchRepository
import com.example.map.HybridSearchResult
import com.example.map.LatLon
import com.example.map.ManeuverType
import com.example.map.MapCamera3D
import com.example.map.OfflineCityPackCatalog
import com.example.map.OfflineCityVectorPack
import com.example.map.OfflinePoi
import com.example.map.OfflineRouter
import com.example.map.PoiCategory
import com.example.map.RouteStep
import com.example.map.VehicleAvatar
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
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
    SEARCH,
    REPORT_HAZARD,
    OFFLINE_MAPS,
    HISTORY,
    VEHICLE_PICKER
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
    val searchQuery: String = "",
    val selectedSearchCategory: String = "ALL",
    val pickingShortcutTag: String? = null,
    val hybridSearchResults: List<HybridSearchResult> = emptyList(),
    val isSearchingOnline: Boolean = false,
    val isOnlineSearchAvailable: Boolean = true,
    val savedPlaces: List<SavedPlaceEntity> = emptyList(),
    val hazards: List<HazardReportEntity> = emptyList(),
    val offlineRegions: List<OfflineRegionEntity> = emptyList(),
    val tripHistory: List<TripHistoryEntity> = emptyList(),
    val downloadingRegionId: String? = null,
    val downloadProgress: Float = 0f,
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
    private var lastToastJob: Job? = null
    private var tripStartTimeMs: Long = 0L

    init {
        seedInitialOfflineData()
        observePersistence()
        if (locationTracker.hasLocationPermission()) {
            startLocationAndCompassUpdates()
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

                    state.copy(
                        preferences = prefs,
                        activePack = targetPack,
                        vehiclePosition = newPos,
                        camera = state.camera.copy(
                            centerLat = if (regionChanged) newPos.lat else state.camera.centerLat,
                            centerLon = if (regionChanged) newPos.lon else state.camera.centerLon,
                            pitchDeg = if (prefs.is3DMode) {
                                if (state.navPhase == NavPhase.IDLE) 54f else 58f
                            } else 0f,
                            anchorYFraction = if (prefs.is3DMode) 0.68f else 0.50f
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
            db.offlineRegionDao().observeAll().collectLatest { list ->
                _uiState.update { it.copy(offlineRegions = list) }
            }
        }

        viewModelScope.launch {
            db.tripHistoryDao().observeAll().collectLatest { list ->
                _uiState.update { it.copy(tripHistory = list) }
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
                    GeoMath.haversineMeters(gpsLatLon, state.activePack.center) > 25000.0 -> {
                        if (state.activePack.isProceduralFallback &&
                            GeoMath.haversineMeters(gpsLatLon, state.activePack.center) < 1500.0
                        ) {
                            state.activePack
                        } else {
                            OfflineCityPackCatalog.buildProceduralPackAround(reading.lat, reading.lon)
                        }
                    }
                    else -> state.activePack
                }

                val (roadName, speedLimit) = findNearestRoadInfo(resolvedPack, gpsLatLon)
                val resolvedBearing = if (reading.speedKmh > 4 && reading.bearingDeg > 0f) {
                    reading.bearingDeg
                } else {
                    state.vehicleBearingDeg
                }

                _uiState.update { current ->
                    current.copy(
                        activePack = resolvedPack,
                        vehiclePosition = gpsLatLon,
                        vehicleBearingDeg = resolvedBearing,
                        speedKmh = reading.speedKmh,
                        gpsAccuracyMeters = reading.accuracyMeters,
                        hasRealGpsFix = true,
                        currentRoadName = roadName,
                        speedLimitKmh = speedLimit,
                        camera = if (current.isFollowingVehicle) {
                            current.camera.copy(
                                centerLat = gpsLatLon.lat,
                                centerLon = gpsLatLon.lon,
                                bearingDeg = if (current.preferences.is3DMode) resolvedBearing else 0f
                            )
                        } else current.camera
                    )
                }

                if (_uiState.value.navPhase == NavPhase.NAVIGATING) {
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
                if (!state.isSimulatingDrive && state.speedKmh <= 4) {
                    _uiState.update { current ->
                        val smoothed = GeoMath.lerpAngle(current.vehicleBearingDeg, azimuth, 0.22f)
                        current.copy(
                            vehicleBearingDeg = smoothed,
                            camera = if (current.isFollowingVehicle && current.preferences.is3DMode) {
                                current.camera.copy(bearingDeg = smoothed)
                            } else current.camera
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

        _uiState.update {
            it.copy(
                activeStepIndex = closestIdx,
                distanceToNextTurnMeters = distToTurn,
                remainingDistanceMeters = remDist,
                remainingDurationSeconds = remSec,
                routeProgress = (1f - (remDist / route.totalDistanceMeters.coerceAtLeast(1.0)).toFloat()).coerceIn(0f, 1f)
            )
        }

        if (nextStep != null && distToTurn < 140.0 && nextStep.maneuver != ManeuverType.STRAIGHT) {
            voiceManager.speak(
                text = "Dalam ${distToTurn.roundToInt()} meter, ${nextStep.instruction}",
                dedupeKey = "step_${closestIdx + 1}",
                enabled = state.preferences.voiceEnabled
            )
        }

        // Auto-reroute if user strays > 110 meters from route segments
        val minSegDist = route.polyline.zipWithNext().minOfOrNull { (a, b) ->
            GeoMath.pointToSegmentDistanceMeters(pos, a, b)
        } ?: 0.0
        if (minSegDist > 110.0) {
            showToast("Menghitung ulang rute offline...")
            voiceManager.speak("Menghitung ulang rute", dedupeKey = "reroute", enabled = state.preferences.voiceEnabled)
            planRouteTo(dest, route.destinationName, route.destinationAddress, autoStart = true)
        }

        checkHazardProximity(pos)
    }

    fun onMapPan(dxPx: Float, dyPx: Float) {
        _uiState.update { state ->
            val proj = com.example.map.Projection3D(state.camera, 1080f, 2200f)
            val (dLat, dLon) = proj.screenPanToLatLonDelta(dxPx, dyPx)
            state.copy(
                isFollowingVehicle = false,
                camera = state.camera.copy(
                    centerLat = state.camera.centerLat + dLat,
                    centerLon = state.camera.centerLon + dLon
                )
            )
        }
    }

    fun onMapZoom(zoomFactor: Float) {
        _uiState.update { state ->
            state.copy(
                camera = state.camera.copy(
                    zoom = (state.camera.zoom * zoomFactor).coerceIn(0.42f, 2.8f)
                )
            )
        }
    }

    fun recenterCamera() {
        _uiState.update { state ->
            state.copy(
                isFollowingVehicle = true,
                camera = state.camera.copy(
                    centerLat = state.vehiclePosition.lat,
                    centerLon = state.vehiclePosition.lon,
                    bearingDeg = if (state.preferences.is3DMode) state.vehicleBearingDeg else 0f,
                    zoom = if (state.navPhase == NavPhase.NAVIGATING) 1.18f else 1.05f
                )
            )
        }
    }

    fun toggle3DMode() {
        val next = !_uiState.value.preferences.is3DMode
        viewModelScope.launch { prefsRepo.set3DMode(next) }
        _uiState.update { state ->
            state.copy(
                camera = state.camera.copy(
                    pitchDeg = if (next) 58f else 0f,
                    bearingDeg = if (next) state.vehicleBearingDeg else 0f,
                    anchorYFraction = if (next) 0.68f else 0.50f
                )
            )
        }
    }

    fun toggleNightMode() {
        val next = !_uiState.value.preferences.nightMode
        viewModelScope.launch { prefsRepo.setNightMode(next) }
    }

    fun toggleVoiceGuidance() {
        val next = !_uiState.value.preferences.voiceEnabled
        viewModelScope.launch { prefsRepo.setVoiceEnabled(next) }
        showToast(if (next) "Panduan suara aktif" else "Panduan suara dibisukan")
    }

    fun toggleAvoidHazards() {
        val next = !_uiState.value.preferences.avoidHazards
        viewModelScope.launch { prefsRepo.setAvoidHazards(next) }
        val route = _uiState.value.selectedRoute
        if (route != null && _uiState.value.navPhase == NavPhase.ROUTE_PREVIEW) {
            val dest = route.polyline.last()
            planRouteTo(dest, route.destinationName, route.destinationAddress)
        }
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
                autoStart = activePhase == NavPhase.NAVIGATING
            )
            if (activePhase == NavPhase.NAVIGATING && wasSimulating) {
                _uiState.value.selectedRoute?.let { recalculated ->
                    _uiState.update { it.copy(isSimulatingDrive = true) }
                    runDriveSimulation(recalculated)
                }
            }
        }
    }

    fun openOverlay(overlay: ActiveOverlay) {
        _uiState.update {
            it.copy(
                activeOverlay = overlay,
                pickingShortcutTag = if (overlay == ActiveOverlay.SEARCH) it.pickingShortcutTag else null,
                isOnlineSearchAvailable = if (overlay == ActiveOverlay.SEARCH) {
                    hybridSearchRepo.isNetworkAvailable()
                } else it.isOnlineSearchAvailable
            )
        }
    }

    fun openShortcutPicker(tag: String) {
        _uiState.update {
            it.copy(
                activeOverlay = ActiveOverlay.SEARCH,
                pickingShortcutTag = tag,
                selectedSearchCategory = "ALL",
                isOnlineSearchAvailable = hybridSearchRepo.isNetworkAvailable()
            )
        }
    }

    fun cancelShortcutPicker() {
        _uiState.update { it.copy(pickingShortcutTag = null) }
    }

    fun closeOverlay() {
        _uiState.update { it.copy(activeOverlay = ActiveOverlay.NONE, pickingShortcutTag = null) }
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
        val shortcutTag = _uiState.value.pickingShortcutTag
        if (shortcutTag != null) {
            saveHybridResultAsPlace(result, shortcutTag = shortcutTag)
            closeOverlay()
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

            if (nearestPack != null && nearestPack.regionId != state.activePack.regionId) {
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
            } else if (nearestPack == null && GeoMath.haversineMeters(state.vehiclePosition, targetPos) > 25_000.0) {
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

            planRouteTo(
                destination = targetPos,
                destinationName = result.title,
                destinationAddress = result.subtitle
            )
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
        planRouteTo(
            destination = LatLon(poi.lat, poi.lon),
            destinationName = poi.name,
            destinationAddress = poi.address
        )
    }

    fun selectSavedPlace(place: SavedPlaceEntity) {
        val shortcutTag = _uiState.value.pickingShortcutTag
        if (shortcutTag != null) {
            assignPlaceShortcut(place, shortcutTag)
            closeOverlay()
            return
        }
        closeOverlay()
        viewModelScope.launch {
            db.savedPlaceDao().markVisited(place.id, System.currentTimeMillis())
            val state = _uiState.value
            val targetPos = LatLon(place.lat, place.lon)
            val knownPack = OfflineCityPackCatalog.allPacks.firstOrNull { it.regionId == place.regionId }

            if (knownPack != null && knownPack.regionId != state.activePack.regionId) {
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
            } else if (knownPack == null && GeoMath.haversineMeters(state.vehiclePosition, targetPos) > 25_000.0) {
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
                destinationAddress = place.address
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
        autoStart: Boolean = false
    ) {
        val state = _uiState.value
        val pack = state.activePack
        val regionalHazards = state.hazards.filter { it.regionId == pack.regionId }

        val routes = OfflineRouter.findRoutes(
            pack = pack,
            origin = state.vehiclePosition,
            destination = destination,
            destinationName = destinationName,
            destinationAddress = destinationAddress,
            hazards = regionalHazards,
            avoidHazards = state.preferences.avoidHazards,
            vehicleAvatar = state.preferences.vehicleAvatar
        )

        if (routes.isEmpty()) {
            showToast("Tujuan sangat dekat dari posisi Anda")
            return
        }

        val primary = routes.first()
        val initialBearing = if (primary.polyline.size >= 2) {
            GeoMath.bearingDegrees(primary.polyline[0], primary.polyline[1])
        } else state.vehicleBearingDeg

        _uiState.update {
            it.copy(
                routeOptions = routes,
                selectedRouteIndex = 0,
                navPhase = if (autoStart) NavPhase.NAVIGATING else NavPhase.ROUTE_PREVIEW,
                activeStepIndex = 0,
                distanceToNextTurnMeters = primary.steps.firstOrNull()?.distanceToNextMeters ?: 0.0,
                remainingDistanceMeters = primary.totalDistanceMeters,
                remainingDurationSeconds = primary.estimatedDurationSeconds,
                routeProgress = 0f,
                vehicleBearingDeg = initialBearing,
                isFollowingVehicle = true,
                camera = it.camera.copy(
                    centerLat = if (autoStart) it.vehiclePosition.lat else (it.vehiclePosition.lat + destination.lat) / 2.0,
                    centerLon = if (autoStart) it.vehiclePosition.lon else (it.vehiclePosition.lon + destination.lon) / 2.0,
                    bearingDeg = if (autoStart && it.preferences.is3DMode) initialBearing else 0f,
                    zoom = if (autoStart) 1.2f else 0.72f,
                    pitchDeg = if (autoStart && it.preferences.is3DMode) 58f else if (it.preferences.is3DMode) 42f else 0f
                )
            )
        }

        if (autoStart) {
            tripStartTimeMs = System.currentTimeMillis()
            voiceManager.speak(
                "Navigasi dimulai menuju $destinationName",
                dedupeKey = "nav_start",
                enabled = state.preferences.voiceEnabled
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
        val state = _uiState.value
        val route = state.selectedRoute ?: return
        val startBearing = if (route.polyline.size >= 2) {
            GeoMath.bearingDegrees(route.polyline[0], route.polyline[1])
        } else state.vehicleBearingDeg

        tripStartTimeMs = System.currentTimeMillis()
        _uiState.update {
            it.copy(
                navPhase = NavPhase.NAVIGATING,
                isSimulatingDrive = simulateDrive,
                activeStepIndex = 0,
                routeProgress = 0f,
                isFollowingVehicle = true,
                vehicleBearingDeg = startBearing,
                camera = it.camera.copy(
                    centerLat = it.vehiclePosition.lat,
                    centerLon = it.vehiclePosition.lon,
                    bearingDeg = if (it.preferences.is3DMode) startBearing else 0f,
                    pitchDeg = if (it.preferences.is3DMode) 60f else 0f,
                    zoom = 1.22f,
                    anchorYFraction = if (it.preferences.is3DMode) 0.69f else 0.50f
                )
            )
        }

        val firstInst = route.steps.getOrNull(1)?.instruction ?: route.steps.firstOrNull()?.instruction ?: "Ikuti jalur"
        voiceManager.speak(
            if (simulateDrive) "Mode simulasi dimulai. $firstInst" else "Navigasi dimulai. $firstInst",
            dedupeKey = "start_nav_${route.destinationName}",
            enabled = state.preferences.voiceEnabled
        )

        if (simulateDrive) {
            runDriveSimulation(route)
        }
    }

    private fun runDriveSimulation(route: ComputedRoute) {
        simJob?.cancel()
        simJob = viewModelScope.launch {
            val points = route.polyline
            if (points.size < 2) return@launch

            val segmentLengths = points.zipWithNext { a, b -> GeoMath.haversineMeters(a, b) }
            val totalDist = segmentLengths.sum().coerceAtLeast(1.0)
            var traveledDist = 0.0
            var currentSeg = 0
            var segProgressM = 0.0
            val tickMs = 50L
            val simSpeedMps = 14.5 // ~52 km/h crisp visual drive speed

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
                val targetBearing = GeoMath.bearingDegrees(a, b)

                val step = route.steps.getOrNull(currentSeg)
                val nextStep = route.steps.getOrNull(currentSeg + 1)
                val distToTurn = (segLen - segProgressM).coerceAtLeast(0.0)
                val remDist = (totalDist - traveledDist).coerceAtLeast(0.0)
                val speedKmh = ((step?.speedLimitKmh ?: 50) * 0.88).roundToInt()
                val remSec = (remDist / (speedKmh / 3.6).coerceAtLeast(6.0)).roundToInt()

                _uiState.update { current ->
                    val smoothBearing = GeoMath.lerpAngle(current.vehicleBearingDeg, targetBearing, 0.25f)
                    current.copy(
                        vehiclePosition = currentPos,
                        vehicleBearingDeg = smoothBearing,
                        speedKmh = speedKmh,
                        currentRoadName = step?.roadName ?: current.currentRoadName,
                        speedLimitKmh = step?.speedLimitKmh ?: 50,
                        activeStepIndex = currentSeg,
                        distanceToNextTurnMeters = distToTurn,
                        remainingDistanceMeters = remDist,
                        remainingDurationSeconds = remSec,
                        routeProgress = (traveledDist / totalDist).toFloat().coerceIn(0f, 1f),
                        camera = if (current.isFollowingVehicle) {
                            current.camera.copy(
                                centerLat = lat,
                                centerLon = lon,
                                bearingDeg = if (current.preferences.is3DMode) smoothBearing else 0f
                            )
                        } else current.camera
                    )
                }

                if (nextStep != null && distToTurn in 40.0..120.0 && nextStep.maneuver != ManeuverType.STRAIGHT) {
                    voiceManager.speak(
                        text = "Dalam ${distToTurn.roundToInt()} meter, ${nextStep.instruction}",
                        dedupeKey = "sim_step_${currentSeg + 1}",
                        enabled = _uiState.value.preferences.voiceEnabled
                    )
                }

                checkHazardProximity(currentPos)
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
            enabled = _uiState.value.preferences.voiceEnabled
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
    }

    fun stopNavigation() {
        simJob?.cancel()
        _uiState.update { state ->
            state.copy(
                navPhase = NavPhase.IDLE,
                isSimulatingDrive = false,
                routeOptions = emptyList(),
                selectedRouteIndex = 0,
                activeStepIndex = 0,
                speedKmh = if (state.hasRealGpsFix) state.speedKmh else 0,
                upcomingHazardAlert = null,
                routeProgress = 0f,
                isFollowingVehicle = true,
                camera = state.camera.copy(
                    centerLat = state.vehiclePosition.lat,
                    centerLon = state.vehiclePosition.lon,
                    zoom = 1.05f,
                    pitchDeg = if (state.preferences.is3DMode) 54f else 0f,
                    bearingDeg = if (state.preferences.is3DMode) state.vehicleBearingDeg else 0f
                )
            )
        }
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
            enabled = state.preferences.voiceEnabled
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

    fun downloadOfflineRegion(regionId: String) {
        if (_uiState.value.downloadingRegionId != null) return
        viewModelScope.launch {
            _uiState.update { it.copy(downloadingRegionId = regionId, downloadProgress = 0.05f) }
            for (step in 1..10) {
                delay(110L)
                _uiState.update { it.copy(downloadProgress = step / 10f) }
            }
            db.offlineRegionDao().setDownloaded(regionId, true, System.currentTimeMillis())
            _uiState.update { it.copy(downloadingRegionId = null, downloadProgress = 0f) }
            showToast("Peta offline siap digunakan tanpa internet")
        }
    }

    fun activateOfflineRegion(regionId: String) {
        simJob?.cancel()
        viewModelScope.launch {
            db.offlineRegionDao().setActiveRegion(regionId)
            prefsRepo.setActiveRegionId(regionId)
            val pack = OfflineCityPackCatalog.getPack(regionId)
            val startNode = pack.nodeMap[pack.defaultStartNodeId]
            val startPos = startNode?.let { LatLon(it.lat, it.lon) } ?: pack.center
            _uiState.update {
                it.copy(
                    activePack = pack,
                    vehiclePosition = startPos,
                    navPhase = NavPhase.IDLE,
                    isSimulatingDrive = false,
                    routeOptions = emptyList(),
                    isFollowingVehicle = true,
                    activeOverlay = ActiveOverlay.NONE,
                    camera = it.camera.copy(
                        centerLat = startPos.lat,
                        centerLon = startPos.lon,
                        zoom = 1.05f,
                        bearingDeg = 0f
                    )
                )
            }
            showToast("Peta aktif: ${pack.name}")
        }
    }

    private fun checkHazardProximity(pos: LatLon) {
        val state = _uiState.value
        val nearby = state.hazards
            .filter { it.regionId == state.activePack.regionId }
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
                        enabled = state.preferences.voiceEnabled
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
        voiceManager.shutdown()
    }
}
