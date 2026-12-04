package com.example

import android.Manifest
import android.app.PendingIntent
import android.app.PictureInPictureParams
import android.app.RemoteAction
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.content.res.Configuration
import android.graphics.drawable.Icon
import android.os.Build
import android.os.Bundle
import android.util.Rational
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.annotation.RequiresApi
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
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.ui.ActiveOverlay
import com.example.ui.MapLayerFilterSheetOverlay
import com.example.ui.MapLibreVectorMap
import com.example.ui.NavPhase
import com.example.ui.NavViewModel
import com.example.ui.NavigationHudOverlay
import com.example.ui.NavigationMenuOverlay
import com.example.ui.ReportHazardSheetOverlay
import com.example.ui.RouteStepsSheetOverlay
import com.example.ui.SearchDestinationOverlay
import com.example.ui.ShareEtaSheetOverlay
import com.example.ui.TripAndHazardHistoryScreen
import com.example.ui.VehiclePickerSheetOverlay
import com.example.ui.rememberVoiceSearchLauncher
import com.example.ui.theme.VeloWayTheme

class MainActivity : ComponentActivity() {

    private val viewModel: NavViewModel by viewModels()
    private var isInPipModeState by mutableStateOf(false)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            isInPipModeState = isInPictureInPictureMode
        }
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT)
        )
        setContent {
            VeloWayApp(
                viewModel = viewModel,
                isInPipMode = isInPipModeState,
                onSyncPipParams = { autoEnter, voiceEnabled ->
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                        runCatching {
                            setPictureInPictureParams(buildPipParams(autoEnter, voiceEnabled))
                        }
                    }
                },
                onEnterPip = { enterNavigationPipMode() }
            )
        }
    }

    override fun onUserLeaveHint() {
        super.onUserLeaveHint()
        if (Build.VERSION.SDK_INT in Build.VERSION_CODES.O until Build.VERSION_CODES.S) {
            val state = viewModel.uiState.value
            val shouldAutoPip = state.navPhase == NavPhase.NAVIGATING &&
                state.activeOverlay == ActiveOverlay.NONE &&
                state.preferences.autoPipEnabled
            if (shouldAutoPip) {
                enterNavigationPipMode()
            }
        }
    }

    override fun onPictureInPictureModeChanged(
        isInPictureInPictureMode: Boolean,
        newConfig: Configuration
    ) {
        super.onPictureInPictureModeChanged(isInPictureInPictureMode, newConfig)
        isInPipModeState = isInPictureInPictureMode
    }

    private fun enterNavigationPipMode() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        if (!packageManager.hasSystemFeature(PackageManager.FEATURE_PICTURE_IN_PICTURE)) return
        val state = viewModel.uiState.value
        val autoEnter = state.navPhase == NavPhase.NAVIGATING &&
            state.activeOverlay == ActiveOverlay.NONE &&
            state.preferences.autoPipEnabled
        runCatching {
            enterPictureInPictureMode(
                buildPipParams(autoEnter = autoEnter, voiceEnabled = state.preferences.voiceEnabled)
            )
        }
    }

    @RequiresApi(Build.VERSION_CODES.O)
    private fun buildPipParams(autoEnter: Boolean, voiceEnabled: Boolean): PictureInPictureParams {
        val voiceIntent = Intent(ACTION_PIP_TOGGLE_VOICE).setPackage(packageName)
        val voicePending = PendingIntent.getBroadcast(
            this,
            REQ_PIP_VOICE,
            voiceIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val voiceIcon = Icon.createWithResource(
            this,
            if (voiceEnabled) R.drawable.ic_pip_volume_on else R.drawable.ic_pip_volume_off
        )
        val voiceLabel = if (voiceEnabled) "Bisukan Suara" else "Aktifkan Suara"
        val voiceAction = RemoteAction(voiceIcon, voiceLabel, voiceLabel, voicePending)

        val builder = PictureInPictureParams.Builder()
            .setAspectRatio(Rational(10, 9))
            .setActions(listOf(voiceAction))
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            builder.setAutoEnterEnabled(autoEnter)
            builder.setSeamlessResizeEnabled(true)
        }
        return builder.build()
    }

    companion object {
        const val ACTION_PIP_TOGGLE_VOICE = "${BuildConfig.APPLICATION_ID}.action.PIP_TOGGLE_VOICE"
        private const val REQ_PIP_VOICE = 301
    }
}

@Composable
fun VeloWayApp(
    viewModel: NavViewModel,
    isInPipMode: Boolean = false,
    onSyncPipParams: (autoEnter: Boolean, voiceEnabled: Boolean) -> Unit = { _, _ -> },
    onEnterPip: () -> Unit = {}
) {
    val context = LocalContext.current
    val state by viewModel.uiState.collectAsStateWithLifecycle()

    var pendingFocusMyLocationAfterPermission by remember { mutableStateOf(false) }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { results ->
        val granted = results[Manifest.permission.ACCESS_FINE_LOCATION] == true ||
            results[Manifest.permission.ACCESS_COARSE_LOCATION] == true
        viewModel.onLocationPermissionResult(granted)
        if (granted && pendingFocusMyLocationAfterPermission) {
            pendingFocusMyLocationAfterPermission = false
            viewModel.openMyLocationInfo()
        } else {
            pendingFocusMyLocationAfterPermission = false
        }
    }

    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { _ -> }
    var askedNotificationOnce by remember { mutableStateOf(false) }

    val voiceSearchLauncher = rememberVoiceSearchLauncher(
        onResult = viewModel::onVoiceSearchQuery,
        onUnavailable = {
            viewModel.notifyMessage("Pengenalan suara tidak tersedia di perangkat ini")
        }
    )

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

    LaunchedEffect(state.navPhase) {
        if (state.navPhase == NavPhase.NAVIGATING &&
            !askedNotificationOnce &&
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU
        ) {
            val granted = ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
            if (!granted) {
                askedNotificationOnce = true
                notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            }
        }
    }

    LaunchedEffect(
        state.navPhase,
        state.activeOverlay,
        state.preferences.autoPipEnabled,
        state.preferences.voiceEnabled
    ) {
        val autoEnter = state.navPhase == NavPhase.NAVIGATING &&
            state.activeOverlay == ActiveOverlay.NONE &&
            state.preferences.autoPipEnabled
        onSyncPipParams(autoEnter, state.preferences.voiceEnabled)
    }

    DisposableEffect(context) {
        val receiver = object : BroadcastReceiver() {
            override fun onReceive(ctx: Context?, intent: Intent?) {
                if (intent?.action == MainActivity.ACTION_PIP_TOGGLE_VOICE) {
                    viewModel.toggleVoiceGuidance()
                }
            }
        }
        ContextCompat.registerReceiver(
            context,
            receiver,
            IntentFilter(MainActivity.ACTION_PIP_TOGGLE_VOICE),
            ContextCompat.RECEIVER_NOT_EXPORTED
        )
        onDispose {
            runCatching { context.unregisterReceiver(receiver) }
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
            val topMapOverlayPaddingDp = when {
                isInPipMode -> 0f
                state.navPhase == NavPhase.NAVIGATING -> 136f
                else -> 112f
            }
            val bottomMapOverlayPaddingDp = when {
                isInPipMode -> 0f
                state.activeInfoCard != null -> 256f
                state.selectedPoiPreview != null && state.navPhase != NavPhase.NAVIGATING -> 180f
                state.navPhase == NavPhase.ROUTE_PREVIEW && state.waypoints.isNotEmpty() -> 332f
                state.navPhase == NavPhase.ROUTE_PREVIEW -> 280f
                state.navPhase == NavPhase.NAVIGATING -> 156f
                else -> 164f
            }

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
                isInPipMode = isInPipMode,
                topOverlayPaddingDp = topMapOverlayPaddingDp,
                bottomOverlayPaddingDp = bottomMapOverlayPaddingDp,
                onDirectCameraGesture = viewModel::onDirectCameraGesture,
                onPoiTapped = viewModel::selectPoi,
                onHazardTapped = { hz -> viewModel.upvoteHazard(hz.id) },
                onDroppedPinTapped = viewModel::openDroppedPinInfo,
                onVehicleTapped = viewModel::openMyLocationInfo,
                onMapLongPress = viewModel::onMapLongPress,
                onMapTapDismiss = viewModel::onMapTapDismiss
            )

            // Signature Waze-Style HUD Overlay (automatically switches to PipMiniNavigationOverlay in PiP)
            NavigationHudOverlay(
                state = state,
                onOpenMenu = { viewModel.openOverlay(ActiveOverlay.MENU) },
                onOpenSearch = { viewModel.openOverlay(ActiveOverlay.SEARCH) },
                onOpenShortcutPicker = viewModel::openShortcutPicker,
                onOpenHistory = { viewModel.openOverlay(ActiveOverlay.HISTORY) },
                onOpenReportHazard = { viewModel.openOverlay(ActiveOverlay.REPORT_HAZARD) },
                onOpenVehiclePicker = { viewModel.openOverlay(ActiveOverlay.VEHICLE_PICKER) },
                onOpenMapLayers = { viewModel.openOverlay(ActiveOverlay.MAP_LAYERS) },
                onGpsStatusClick = {
                    if (!state.hasLocationPermission) {
                        pendingFocusMyLocationAfterPermission = true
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
                onToggleAvoidTolls = viewModel::toggleAvoidTolls,
                onVoiceSearchClick = voiceSearchLauncher,
                onOpenAlongRouteSearch = viewModel::openAlongRouteSearch,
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
                onNotifyMessage = viewModel::notifyMessage,
                onShareEta = viewModel::openShareEtaSheet,
                isInPipMode = isInPipMode,
                onEnterPip = onEnterPip
            )

            if (!isInPipMode) {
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
                        onSelectRecentSearch = viewModel::selectRecentSearch,
                        onDeleteRecentSearch = viewModel::deleteRecentSearch,
                        onClearRecentSearches = viewModel::clearRecentSearches,
                        onVoiceSearchClick = voiceSearchLauncher,
                        onToggleAlongRouteMode = viewModel::setAlongRouteSearchMode,
                        onSelectAlongRouteCategory = viewModel::selectAlongRouteCategory,
                        onSelectAlongRouteCandidate = viewModel::selectAlongRouteCandidate,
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
                        onToggleAutoPip = viewModel::setAutoPipEnabled,
                        onToggleNightMode = viewModel::toggleNightMode,
                        onToggle3DMode = viewModel::toggle3DMode,
                        onToggleAvoidHazards = viewModel::toggleAvoidHazards,
                        onToggleAvoidTolls = viewModel::toggleAvoidTolls,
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
                        onShareEta = { viewModel.openShareEtaSheet(com.example.ui.ShareMode.TRIP_ETA) },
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

                // Share Location & ETA Sheet
                AnimatedVisibility(
                    visible = state.activeOverlay == ActiveOverlay.SHARE_ETA,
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
                    ShareEtaSheetOverlay(
                        state = state,
                        onSaveFamilyContact = viewModel::saveFamilyShareContact,
                        onNotifyMessage = viewModel::notifyMessage,
                        onClose = viewModel::closeOverlay
                    )
                }
            }
        }
    }
}
