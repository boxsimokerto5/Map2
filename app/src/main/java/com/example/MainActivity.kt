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
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.ui.ActiveOverlay
import com.example.ui.MapCanvas3D
import com.example.ui.NavViewModel
import com.example.ui.NavigationHudOverlay
import com.example.ui.OfflineMapsManagerScreen
import com.example.ui.ReportHazardSheetOverlay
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

    VeloWayTheme(nightMode = state.preferences.nightMode) {
        Box(modifier = Modifier.fillMaxSize()) {
            // Core 3D Perspective Offline Vector Map Canvas
            MapCanvas3D(
                pack = state.activePack,
                camera = state.camera,
                vehiclePosition = state.vehiclePosition,
                vehicleBearingDeg = state.vehicleBearingDeg,
                vehicleAvatar = state.preferences.vehicleAvatar,
                routeOptions = state.routeOptions,
                selectedRouteIndex = state.selectedRouteIndex,
                hazards = state.hazards,
                onPan = viewModel::onMapPan,
                onZoom = viewModel::onMapZoom,
                onPoiTapped = viewModel::selectPoi,
                onHazardTapped = { hz -> viewModel.upvoteHazard(hz.id) }
            )

            // Signature Waze-Style HUD Overlay
            NavigationHudOverlay(
                state = state,
                onOpenSearch = { viewModel.openOverlay(ActiveOverlay.SEARCH) },
                onOpenShortcutPicker = viewModel::openShortcutPicker,
                onOpenOfflineMaps = { viewModel.openOverlay(ActiveOverlay.OFFLINE_MAPS) },
                onOpenHistory = { viewModel.openOverlay(ActiveOverlay.HISTORY) },
                onOpenReportHazard = { viewModel.openOverlay(ActiveOverlay.REPORT_HAZARD) },
                onOpenVehiclePicker = { viewModel.openOverlay(ActiveOverlay.VEHICLE_PICKER) },
                onToggle3D = viewModel::toggle3DMode,
                onToggleNightMode = viewModel::toggleNightMode,
                onToggleVoice = viewModel::toggleVoiceGuidance,
                onRecenter = viewModel::recenterCamera,
                onSelectQuickPlace = viewModel::selectSavedPlace,
                onSelectRouteOption = viewModel::selectRouteOption,
                onToggleAvoidHazards = viewModel::toggleAvoidHazards,
                onSaveRouteDestination = viewModel::saveCurrentRouteDestination,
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
                onUpvoteHazard = viewModel::upvoteHazard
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
                    onClearTrips = viewModel::clearTripHistory,
                    onUpvoteHazard = viewModel::upvoteHazard,
                    onDeleteHazard = viewModel::deleteHazard,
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
        }
    }
}
