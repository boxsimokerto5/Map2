package com.example

import android.Manifest
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalView
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.ui.ActiveOverlay
import com.example.ui.MapLayerFilterSheetOverlay
import com.example.ui.MapLibreVectorMap
import com.example.ui.NavPhase
import com.example.ui.NavViewModel
import com.example.ui.NavigationHudOverlay
import com.example.ui.NavigationMenuOverlay
import com.example.ui.OfflineMapsManagerScreen
import com.example.ui.ReportHazardSheetOverlay
import com.example.ui.RouteStepsSheetOverlay
import com.example.ui.SearchDestinationOverlay
import com.example.ui.TripAndHazardHistoryScreen
import com.example.ui.VehiclePickerSheetOverlay
import com.example.ui.theme.VeloWayTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT)
        )
        setContent {
            VeloWayApp()
        }
    }
}

@Composable
fun VeloWayApp(viewModel: NavViewModel = viewModel()) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { results ->
        val granted = results[Manifest.permission.ACCESS_FINE_LOCATION] == true ||
            results[Manifest.permission.ACCESS_COARSE_LOCATION] == true
        viewModel.onLocationPermissionResult(granted)
    }

    LaunchedEffect(Unit) {
        if (!state.hasLocationPermission) {
            permissionLauncher.launch(
                arrayOf(
                    Manifest.permission.ACCESS_FINE_LOCATION,
                    Manifest.permission.ACCESS_COARSE_LOCATION
                )
            )
        }
    }

    val view = LocalView.current
    val shouldKeepScreenOn = state.navPhase == NavPhase.NAVIGATING && state.preferences.keepScreenOn
    DisposableEffect(view, shouldKeepScreenOn) {
        view.keepScreenOn = shouldKeepScreenOn
        onDispose {
            view.keepScreenOn = false
        }
    }

    VeloWayTheme(nightMode = state.preferences.nightMode) {
        Box(modifier = Modifier.fillMaxSize()) {
            // Real OpenStreetMap 3D Vector Map via MapLibre Native (with Offline Fallback)
            MapLibreVectorMap(
                pack = state.activePack,
                camera = state.camera,
                nightMode = state.preferences.nightMode,
                vehiclePosition = state.vehiclePosition,
                vehicleBearingDeg = state.vehicleBearingDeg,
                vehicleAvatar = state.preferences.vehicleAvatar,
                routeOptions = state.routeOptions,
                selectedRouteIndex = state.selectedRouteIndex,
                hazards = state.hazards,
                droppedPin = state.droppedPin,
                waypoints = state.waypoints,
                selectedPoiId = state.selectedPoiPreview?.id,
                hiddenPoiCategories = state.preferences.hiddenPoiCategories,
                hiddenHazardTypes = state.preferences.hiddenHazardTypes,
                showStreetLabels = state.preferences.showStreetLabels,
                show3DBuildings = state.preferences.show3DBuildings,
                onDirectCameraGesture = viewModel::onDirectCameraGesture,
                onPoiTapped = viewModel::selectPoi,
                onHazardTapped = { hz -> viewModel.upvoteHazard(hz.id) },
                onDroppedPinTapped = viewModel::openDroppedPinInfo,
                onVehicleTapped = viewModel::openMyLocationInfo,
                onMapLongPress = viewModel::onMapLongPress,
                onMapTapDismiss = viewModel::onMapTapDismiss
            )

            // Signature Waze-Style HUD Overlay
            NavigationHudOverlay(
                state = state,
                onOpenMenu = { viewModel.openOverlay(ActiveOverlay.MENU) },
                onOpenSearch = { viewModel.openOverlay(ActiveOverlay.SEARCH) },
                onOpenShortcutPicker = viewModel::openShortcutPicker,
                onOpenOfflineMaps = { viewModel.openOverlay(ActiveOverlay.OFFLINE_MAPS) },
                onOpenHistory = { viewModel.openOverlay(ActiveOverlay.HISTORY) },
                onOpenReportHazard = { viewModel.openOverlay(ActiveOverlay.REPORT_HAZARD) },
                onOpenVehiclePicker = { viewModel.openOverlay(ActiveOverlay.VEHICLE_PICKER) },
                onOpenMapLayers = { viewModel.openOverlay(ActiveOverlay.MAP_LAYERS) },
                onGpsStatusClick = {
                    if (!state.hasLocationPermission) {
                        permissionLauncher.launch(
                            arrayOf(
                                Manifest.permission.ACCESS_FINE_LOCATION,
                                Manifest.permission.ACCESS_COARSE_LOCATION
                            )
                        )
                    } else {
                        viewModel.openMyLocationInfo()
                    }
                },
                onToggle3D = viewModel::toggle3DMode,
                onToggleNightMode = viewModel::toggleNightMode,
                onToggleVoice = viewModel::toggleVoiceGuidance,
                onRecenter = viewModel::recenterCamera,
                onCompassClick = viewModel::onCompassClick,
                onSelectQuickPlace = viewModel::selectSavedPlace,
                onSelectRouteOption = viewModel::selectRouteOption,
                onToggleAvoidHazards = viewModel::toggleAvoidHazards,
                onSaveRouteDestination = viewModel::saveCurrentRouteDestination,
                onOpenRouteSteps = { viewModel.openOverlay(ActiveOverlay.ROUTE_STEPS) },
                onOpenRouteDetails = viewModel::openRouteDetailsSheet,
                onToggleRouteOverview = viewModel::toggleRouteOverview,
                onToggleAutoZoom = viewModel::toggleAutoZoom,
                onStartNavigation = viewModel::startNavigation,
                onStopNavigation = viewModel::stopNavigation,
                onRequestLocationPermission = {
                    permissionLauncher.launch(
                        arrayOf(
                            Manifest.permission.ACCESS_FINE_LOCATION,
                            Manifest.permission.ACCESS_COARSE_LOCATION
                        )
                    )
                },
                onDismissPermissionCard = viewModel::dismissPermissionCard,
                onUpvoteHazard = viewModel::upvoteHazard,
                onOpenWaypointPicker = viewModel::openWaypointPicker,
                onRemoveWaypoint = viewModel::removeWaypoint,
                onStartRouteFromPreviewedPoi = viewModel::startRouteFromPreviewedPoi,
                onAddPreviewedPoiAsWaypoint = viewModel::addPreviewedPoiAsWaypoint,
                onToggleSavePreviewedPoi = viewModel::toggleSavePreviewedPoi,
                onDismissPoiPreview = viewModel::dismissPoiPreview,
                onOpenMyLocationInfo = viewModel::openMyLocationInfo,
                onOpenDroppedPinInfo = viewModel::openDroppedPinInfo,
                onDismissInfoCard = viewModel::dismissInfoCard,
                onToggleSaveInfoLocation = viewModel::toggleSaveActiveInfoLocation,
                onStartRouteFromDroppedPin = viewModel::startRouteFromDroppedPin,
                onAddDroppedPinAsWaypoint = viewModel::addDroppedPinAsWaypoint,
                onNotifyMessage = viewModel::notifyMessage
            )

            // Search Destination Screen
            AnimatedVisibility(
                visible = state.activeOverlay == ActiveOverlay.SEARCH,
                enter = fadeIn() + slideInVertically(
                    animationSpec = spring(stiffness = Spring.StiffnessMediumLow)
                ) { it / 6 },
                exit = fadeOut() + slideOutVertically { it / 6 }
            ) {
                SearchDestinationOverlay(
                    state = state,
                    onQueryChange = viewModel::updateSearchQuery,
                    onSubmitSearch = viewModel::triggerImmediateAddressSearch,
                    onCategorySelect = viewModel::selectSearchCategory,
                    onSelectHybridResult = viewModel::selectHybridSearchResult,
                    onSelectSavedPlace = viewModel::selectSavedPlace,
                    onToggleFavorite = viewModel::toggleFavoritePlace,
                    onSaveHybridResult = viewModel::saveHybridResultAsPlace,
                    onAssignPlaceShortcut = viewModel::assignPlaceShortcut,
                    onDeleteCustomPlace = viewModel::deleteSavedCustomPlace,
                    onStartShortcutPicker = viewModel::openShortcutPicker,
                    onCancelShortcutPicker = viewModel::cancelShortcutPicker,
                    onCancelWaypointPicker = viewModel::cancelWaypointPicker,
                    onClose = viewModel::closeOverlay
                )
            }

            // Hazard Reporting Sheet
            AnimatedVisibility(
                visible = state.activeOverlay == ActiveOverlay.REPORT_HAZARD,
                enter = fadeIn(),
                exit = fadeOut()
            ) {
                ReportHazardSheetOverlay(
                    currentRoadName = state.currentRoadName,
                    onSelectHazard = viewModel::reportHazard,
                    onClose = viewModel::closeOverlay
                )
            }

            // Offline Maps Manager
            AnimatedVisibility(
                visible = state.activeOverlay == ActiveOverlay.OFFLINE_MAPS,
                enter = fadeIn() + slideInVertically { it / 6 },
                exit = fadeOut() + slideOutVertically { it / 6 }
            ) {
                OfflineMapsManagerScreen(
                    regions = state.offlineRegions,
                    cachedOsmRegionIds = state.cachedOsmRegionIds,
                    downloadingRegionId = state.downloadingRegionId,
                    downloadProgress = state.downloadProgress,
                    onDownloadRegion = viewModel::downloadOfflineRegion,
                    onActivateRegion = viewModel::activateOfflineRegion,
                    onClose = viewModel::closeOverlay
                )
            }

            // Trip History & Hazard Reports
            AnimatedVisibility(
                visible = state.activeOverlay == ActiveOverlay.HISTORY,
                enter = fadeIn() + slideInVertically { it / 6 },
                exit = fadeOut() + slideOutVertically { it / 6 }
            ) {
                TripAndHazardHistoryScreen(
                    trips = state.tripHistory,
                    hazards = state.hazards,
                    distanceUnit = state.preferences.distanceUnit,
                    onClearTrips = viewModel::clearTripHistory,
                    onUpvoteHazard = viewModel::upvoteHazard,
                    onDeleteHazard = viewModel::deleteHazard,
                    onClose = viewModel::closeHistoryOverlay
                )
            }

            // Burger Menu Slide-Up Bottom Sheet (Google Maps style)
            AnimatedVisibility(
                visible = state.activeOverlay == ActiveOverlay.MENU,
                enter = fadeIn(tween(220)) + slideInVertically(
                    animationSpec = spring(
                        dampingRatio = 0.88f,
                        stiffness = Spring.StiffnessMediumLow
                    )
                ) { it },
                exit = fadeOut(tween(180)) + slideOutVertically(
                    animationSpec = tween(220)
                ) { it }
            ) {
                NavigationMenuOverlay(
                    state = state,
                    onOpenTripHistory = viewModel::openHistoryFromMenu,
                    onSelectSavedPlace = viewModel::selectSavedPlace,
                    onToggleFavoritePlace = viewModel::toggleFavoritePlace,
                    onSelectDistanceUnit = viewModel::setDistanceUnit,
                    onSelectSpeedTolerance = viewModel::setSpeedAlertTolerance,
                    onToggleKeepScreenOn = viewModel::setKeepScreenOn,
                    onToggleNightMode = viewModel::toggleNightMode,
                    onToggle3DMode = viewModel::toggle3DMode,
                    onToggleAvoidHazards = viewModel::toggleAvoidHazards,
                    onSelectVoiceVerbosity = viewModel::setVoiceVerbosity,
                    onSelectVoiceRate = viewModel::setVoiceSpeechRate,
                    onTestVoice = viewModel::testVoiceGuidance,
                    onOpenMapLayers = { viewModel.openOverlay(ActiveOverlay.MAP_LAYERS) },
                    onClose = viewModel::closeOverlay
                )
            }

            // 3D Vehicle Avatar Picker Sheet
            AnimatedVisibility(
                visible = state.activeOverlay == ActiveOverlay.VEHICLE_PICKER,
                enter = fadeIn(),
                exit = fadeOut()
            ) {
                VehiclePickerSheetOverlay(
                    selectedAvatar = state.preferences.vehicleAvatar,
                    onSelectAvatar = viewModel::selectVehicleAvatar,
                    onClose = viewModel::closeOverlay
                )
            }

            // Complete Turn-by-Turn Route Steps Sheet
            AnimatedVisibility(
                visible = state.activeOverlay == ActiveOverlay.ROUTE_STEPS,
                enter = fadeIn(tween(220)) + slideInVertically(
                    animationSpec = spring(
                        dampingRatio = 0.88f,
                        stiffness = Spring.StiffnessMediumLow
                    )
                ) { it },
                exit = fadeOut(tween(180)) + slideOutVertically(
                    animationSpec = tween(220)
                ) { it }
            ) {
                RouteStepsSheetOverlay(
                    state = state,
                    onStepClick = viewModel::focusCameraOnStep,
                    onFocusLocation = viewModel::focusCameraOnLocation,
                    onClose = viewModel::closeOverlay
                )
            }

            // Map Layer Filter Bottom Sheet
            AnimatedVisibility(
                visible = state.activeOverlay == ActiveOverlay.MAP_LAYERS,
                enter = fadeIn(tween(220)) + slideInVertically(
                    animationSpec = spring(
                        dampingRatio = 0.88f,
                        stiffness = Spring.StiffnessMediumLow
                    )
                ) { it },
                exit = fadeOut(tween(180)) + slideOutVertically(
                    animationSpec = tween(220)
                ) { it }
            ) {
                MapLayerFilterSheetOverlay(
                    preferences = state.preferences,
                    activePack = state.activePack,
                    hazards = state.hazards,
                    onTogglePoiCategory = viewModel::togglePoiCategoryLayer,
                    onSetAllPoiVisible = viewModel::setAllPoiLayersVisible,
                    onToggleHazardType = viewModel::toggleHazardTypeLayer,
                    onSetAllHazardsVisible = viewModel::setAllHazardLayersVisible,
                    onToggleStreetLabels = viewModel::toggleStreetLabelsLayer,
                    onToggle3DBuildings = viewModel::toggle3DBuildingsLayer,
                    onResetLayers = viewModel::resetMapLayers,
                    onClose = viewModel::closeOverlay
                )
            }
        }
    }
}
