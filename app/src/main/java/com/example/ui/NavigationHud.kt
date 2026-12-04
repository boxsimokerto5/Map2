package com.example.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.automirrored.rounded.FormatListBulleted
import androidx.compose.material.icons.automirrored.rounded.VolumeOff
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.AddAlert
import androidx.compose.material.icons.rounded.AddLocationAlt
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.BookmarkBorder
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.DirectionsBus
import androidx.compose.material.icons.rounded.DirectionsCar
import androidx.compose.material.icons.rounded.EditLocationAlt
import androidx.compose.material.icons.rounded.Flag
import androidx.compose.material.icons.rounded.GpsFixed
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Layers
import androidx.compose.material.icons.rounded.LightMode
import androidx.compose.material.icons.rounded.LocalGasStation
import androidx.compose.material.icons.rounded.Map
import androidx.compose.material.icons.rounded.Menu
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.Mosque
import androidx.compose.material.icons.rounded.MyLocation
import androidx.compose.material.icons.rounded.Navigation
import androidx.compose.material.icons.rounded.PictureInPictureAlt
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Restaurant
import androidx.compose.material.icons.rounded.Route
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.rounded.Straight
import androidx.compose.material.icons.rounded.Toll
import androidx.compose.material.icons.rounded.TurnLeft
import androidx.compose.material.icons.rounded.TurnRight
import androidx.compose.material.icons.rounded.TurnSharpLeft
import androidx.compose.material.icons.rounded.TurnSharpRight
import androidx.compose.material.icons.rounded.TurnSlightLeft
import androidx.compose.material.icons.rounded.TurnSlightRight
import androidx.compose.material.icons.rounded.TwoWheeler
import androidx.compose.material.icons.rounded.ViewInAr
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material.icons.rounded.Work
import androidx.compose.material.icons.rounded.ZoomOutMap
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.local.DistanceUnit
import com.example.data.local.HazardReportEntity
import com.example.data.local.SavedPlaceEntity
import com.example.map.AlongRouteCategory
import com.example.map.ComputedRoute
import com.example.map.GeoMath
import com.example.map.HazardType
import com.example.map.ManeuverType
import com.example.map.VehicleAvatar
import com.example.map.WaypointStop
import com.example.map.countSummarizedRouteSteps
import com.example.ui.theme.AmberAlert
import com.example.ui.theme.HazardRed
import com.example.ui.theme.NeonMint
import com.example.ui.theme.PoliceBlue
import com.example.ui.theme.RoadworkOrange
import com.example.ui.theme.VeloWayTheme
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToInt

@Composable
fun NavigationHudOverlay(
    state: NavUiState,
    onOpenMenu: () -> Unit,
    onOpenSearch: () -> Unit,
    onOpenShortcutPicker: (String) -> Unit,
    onOpenHistory: () -> Unit,
    onOpenReportHazard: () -> Unit,
    onOpenVehiclePicker: () -> Unit,
    onToggle3D: () -> Unit,
    onToggleNightMode: () -> Unit,
    onToggleVoice: () -> Unit,
    onRecenter: () -> Unit,
    onCompassClick: () -> Unit,
    onSelectQuickPlace: (SavedPlaceEntity) -> Unit,
    onSelectRouteOption: (Int) -> Unit,
    onToggleAvoidHazards: () -> Unit,
    onToggleAvoidTolls: () -> Unit = {},
    onVoiceSearchClick: () -> Unit = {},
    onOpenAlongRouteSearch: (AlongRouteCategory) -> Unit = {},
    onSaveRouteDestination: (String?) -> Unit,
    onOpenRouteSteps: () -> Unit,
    onOpenRouteDetails: (RouteSheetTab) -> Unit = { onOpenRouteSteps() },
    onToggleRouteOverview: () -> Unit,
    onToggleAutoZoom: () -> Unit,
    onStartNavigation: (simulate: Boolean) -> Unit,
    onStopNavigation: () -> Unit,
    onRequestLocationPermission: () -> Unit,
    onDismissPermissionCard: () -> Unit,
    onUpvoteHazard: (String) -> Unit,
    onOpenWaypointPicker: () -> Unit = {},
    onRemoveWaypoint: (String) -> Unit = {},
    onStartRouteFromPreviewedPoi: () -> Unit = {},
    onAddPreviewedPoiAsWaypoint: () -> Unit = {},
    onToggleSavePreviewedPoi: () -> Unit = {},
    onDismissPoiPreview: () -> Unit = {},
    onOpenMyLocationInfo: () -> Unit = {},
    onOpenDroppedPinInfo: () -> Unit = {},
    onDismissInfoCard: () -> Unit = {},
    onToggleSaveInfoLocation: () -> Unit = {},
    onStartRouteFromDroppedPin: () -> Unit = {},
    onAddDroppedPinAsWaypoint: () -> Unit = {},
    onOpenMapLayers: () -> Unit = {},
    onGpsStatusClick: () -> Unit = onOpenMyLocationInfo,
    onNotifyMessage: (String) -> Unit = {},
    onShareEta: (ShareMode?) -> Unit = {},
    isInPipMode: Boolean = false,
    onEnterPip: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    if (isInPipMode) {
        PipMiniNavigationOverlay(
            state = state,
            modifier = modifier
        )
        return
    }

    val palette = VeloWayTheme.mapPalette
    val gpsStatus = computeGpsVisualStatus(state)
    val laneGuidance = computeLaneGuidance(state)

    Box(
        modifier = modifier
            .fillMaxSize()
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(horizontal = 14.dp, vertical = 10.dp)
    ) {
        // TOP HUD SECTION
        Column(
            modifier = Modifier
                .align(Alignment.TopCenter)
                .widthIn(max = 560.dp)
                .fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            when {
                state.navPhase == NavPhase.NAVIGATING -> {
                    ActiveManeuverBanner(
                        state = state,
                        onOpenRouteSteps = onOpenRouteSteps,
                        onStopNavigation = onStopNavigation
                    )
                }
                state.navPhase == NavPhase.ROUTE_PREVIEW && state.selectedRoute != null -> {
                    RoutePreviewManeuverBanner(
                        state = state,
                        onOpenRouteSteps = onOpenRouteSteps,
                        onOpenSearch = onOpenSearch
                    )
                }
                else -> {
                    IdleTopSearchBar(
                        regionName = state.activePack.name,
                        nightMode = state.preferences.nightMode,
                        voiceEnabled = state.preferences.voiceEnabled,
                        gpsStatus = gpsStatus,
                        onMenuClick = onOpenMenu,
                        onSearchClick = onOpenSearch,
                        onVoiceSearchClick = onVoiceSearchClick,
                        onGpsStatusClick = onGpsStatusClick,
                        onToggleNightMode = onToggleNightMode,
                        onToggleVoice = onToggleVoice
                    )
                }
            }

            // Row below top bar: dynamic status pills on start, Google Maps-style Mini Compass on end
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.Top
            ) {
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    // Real-time GPS Status + Mode Pill row during Route Preview & Active/Simulated Navigation
                    if (state.navPhase != NavPhase.IDLE) {
                        Row(
                            modifier = Modifier.horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            GpsRealtimeStatusChip(
                                gpsStatus = gpsStatus,
                                onClick = onGpsStatusClick
                            )

                            if (state.isSimulatingDrive) {
                                Surface(
                                    color = AmberAlert.copy(alpha = 0.94f),
                                    shape = RoundedCornerShape(50),
                                    shadowElevation = 6.dp,
                                    modifier = Modifier.testTag("simulation_mode_banner")
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.DirectionsCar,
                                            contentDescription = null,
                                            tint = Color.Black,
                                            modifier = Modifier.size(15.dp)
                                        )
                                        Text(
                                            text = stringResource(R.string.simulation_mode_badge),
                                            style = MaterialTheme.typography.labelMedium,
                                            fontWeight = FontWeight.Bold,
                                            color = Color.Black
                                        )
                                    }
                                }
                            }
                        }
                    }

                    // Next Turn / Lane Proximity Warning Pill (Simulation & Active Mode)
                    AnimatedVisibility(
                        visible = state.navPhase == NavPhase.NAVIGATING &&
                            laneGuidance != null &&
                            laneGuidance.urgency != TurnUrgency.NORMAL,
                        enter = fadeIn() + slideInVertically { -it / 2 },
                        exit = fadeOut() + slideOutVertically { -it / 2 }
                    ) {
                        laneGuidance?.let { guidance ->
                            NextTurnWarningBanner(
                                guidance = guidance,
                                distanceUnit = state.preferences.distanceUnit,
                                isSimulating = state.isSimulatingDrive,
                                onClick = onOpenRouteSteps
                            )
                        }
                    }

                    // Upcoming Hazard Alert Toast
                    AnimatedVisibility(
                        visible = state.upcomingHazardAlert != null && state.navPhase != NavPhase.ROUTE_PREVIEW,
                        enter = fadeIn() + slideInVertically { -it / 2 },
                        exit = fadeOut() + slideOutVertically { -it / 2 }
                    ) {
                        state.upcomingHazardAlert?.let { hazard ->
                            UpcomingHazardBanner(
                                hazard = hazard,
                                distanceMeters = state.distanceToUpcomingHazardM,
                                distanceUnit = state.preferences.distanceUnit,
                                onUpvote = { onUpvoteHazard(hazard.id) }
                            )
                        }
                    }

                    // Toast Feedback Pill
                    AnimatedVisibility(
                        visible = state.toastMessage != null,
                        enter = fadeIn(),
                        exit = fadeOut()
                    ) {
                        state.toastMessage?.let { msg ->
                            Surface(
                                color = MaterialTheme.colorScheme.primaryContainer,
                                shape = RoundedCornerShape(16.dp),
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.5f)),
                                shadowElevation = 6.dp
                            ) {
                                Text(
                                    text = msg,
                                    style = MaterialTheme.typography.labelLarge,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)
                                )
                            }
                        }
                    }
                }

                MiniCompassButton(
                    bearingDeg = state.camera.bearingDeg,
                    nightMode = state.preferences.nightMode,
                    onClick = onCompassClick
                )
            }

            // Non-intrusive GPS permission prompt when not granted yet
            AnimatedVisibility(
                visible = !state.hasLocationPermission && !state.permissionDismissed && state.navPhase == NavPhase.IDLE
            ) {
                LocationPermissionCard(
                    onGrantClick = onRequestLocationPermission,
                    onDismiss = onDismissPermissionCard
                )
            }
        }

        // MIDDLE-RIGHT WAZE-STYLE FLOATING CONTROLS
        val showInfoCard = state.activeInfoCard != null
        val rightBottomPadding = when {
            showInfoCard -> 266.dp
            state.selectedPoiPreview != null && state.navPhase != NavPhase.NAVIGATING -> 186.dp
            state.navPhase == NavPhase.ROUTE_PREVIEW && state.waypoints.isNotEmpty() -> 352.dp
            state.navPhase == NavPhase.ROUTE_PREVIEW -> 298.dp
            state.navPhase == NavPhase.NAVIGATING -> 178.dp
            else -> 152.dp
        }
        Column(
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(bottom = rightBottomPadding),
            horizontalAlignment = Alignment.End,
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            val showRecenterButton = !state.isRouteOverview && when (state.navPhase) {
                NavPhase.NAVIGATING -> !state.isFollowingVehicle || state.isManualZoomOverride
                NavPhase.ARRIVED -> !state.isFollowingVehicle
                NavPhase.IDLE, NavPhase.ROUTE_PREVIEW -> !state.isFollowingVehicle || state.camera.zoom < 1.48f
            }
            if (showRecenterButton) {
                Surface(
                    onClick = onRecenter,
                    color = palette.hudGlass,
                    shape = RoundedCornerShape(50),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary),
                    shadowElevation = 8.dp,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("recenter_button")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.MyLocation,
                            contentDescription = stringResource(R.string.recenter_button),
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = stringResource(R.string.recenter_button),
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
            }

            // GPS / My Location Info Button (always reachable in IDLE / ROUTE_PREVIEW / ARRIVED; during NAVIGATING top status chip handles this)
            val showGpsInfoButton = state.navPhase != NavPhase.NAVIGATING
            if (showGpsInfoButton) {
                val isLocationCardActive = state.activeInfoCard is MapPointInfoCard.MyLocation
                val gpsAccent = gpsStatusAccentColor(gpsStatus.quality)
                Surface(
                    onClick = onGpsStatusClick,
                    color = if (isLocationCardActive) gpsAccent.copy(alpha = 0.22f) else palette.hudGlass,
                    shape = CircleShape,
                    border = BorderStroke(
                        if (isLocationCardActive) 1.5.dp else 1.dp,
                        if (isLocationCardActive) gpsAccent else gpsAccent.copy(alpha = 0.65f)
                    ),
                    shadowElevation = 8.dp,
                    modifier = Modifier
                        .size(50.dp)
                        .testTag("gps_info_button")
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Icon(
                                imageVector = Icons.Rounded.GpsFixed,
                                contentDescription = "Status GPS: ${gpsStatus.label}",
                                tint = gpsAccent,
                                modifier = Modifier.size(19.dp)
                            )
                            Text(
                                text = gpsStatus.shortLabel,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurface,
                                fontSize = 8.5.sp,
                                maxLines = 1
                            )
                        }
                    }
                }
            }

            // Route Overview Toggle Button during active navigation
            if (state.navPhase == NavPhase.NAVIGATING && state.selectedRoute != null) {
                val overviewActive = state.isRouteOverview
                Surface(
                    onClick = onToggleRouteOverview,
                    color = if (overviewActive) MaterialTheme.colorScheme.primaryContainer else palette.hudGlass,
                    shape = CircleShape,
                    border = BorderStroke(
                        if (overviewActive) 1.5.dp else 1.dp,
                        if (overviewActive) MaterialTheme.colorScheme.primary else palette.hudBorder
                    ),
                    shadowElevation = 8.dp,
                    modifier = Modifier
                        .size(50.dp)
                        .testTag("route_overview_button")
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Icon(
                                imageVector = if (overviewActive) Icons.Rounded.Navigation else Icons.Rounded.ZoomOutMap,
                                contentDescription = if (overviewActive) "Kembali ke fokus navigasi" else "Lihat keseluruhan rute",
                                tint = if (overviewActive) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.size(20.dp)
                            )
                            Text(
                                text = if (overviewActive) "Fokus" else "Rute",
                                style = MaterialTheme.typography.labelSmall,
                                color = if (overviewActive) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                                fontSize = 9.5.sp
                            )
                        }
                    }
                }
            }

            // Map Layers Filter Button (POI Categories, Road Reports, 3D Buildings, Street Labels)
            val activeFilterCount = state.preferences.activeLayerFilterCount
            val hasActiveFilters = activeFilterCount > 0
            Box {
                Surface(
                    onClick = onOpenMapLayers,
                    color = if (hasActiveFilters) MaterialTheme.colorScheme.primaryContainer else palette.hudGlass,
                    shape = CircleShape,
                    border = BorderStroke(
                        if (hasActiveFilters) 1.5.dp else 1.dp,
                        if (hasActiveFilters) MaterialTheme.colorScheme.primary else palette.hudBorder
                    ),
                    shadowElevation = 8.dp,
                    modifier = Modifier
                        .size(50.dp)
                        .testTag("map_layers_filter_button")
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Icon(
                                imageVector = Icons.Rounded.Layers,
                                contentDescription = "Filter lapisan peta",
                                tint = if (hasActiveFilters) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.size(20.dp)
                            )
                            Text(
                                text = "Lapisan",
                                style = MaterialTheme.typography.labelSmall,
                                color = if (hasActiveFilters) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                                fontSize = 9.sp
                            )
                        }
                    }
                }
                if (hasActiveFilters) {
                    Surface(
                        color = AmberAlert,
                        shape = CircleShape,
                        border = BorderStroke(1.dp, Color.White),
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .size(18.dp)
                            .testTag("map_layers_badge_count")
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Text(
                                text = if (activeFilterCount > 9) "9+" else "$activeFilterCount",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = Color.Black,
                                fontSize = 9.sp
                            )
                        }
                    }
                }
            }

            // 3D / 2D Toggle Button
            Surface(
                onClick = onToggle3D,
                color = palette.hudGlass,
                shape = CircleShape,
                border = BorderStroke(1.dp, palette.hudBorder),
                shadowElevation = 8.dp,
                modifier = Modifier
                    .size(50.dp)
                    .testTag("toggle_3d_button")
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Icon(
                            imageVector = if (state.preferences.is3DMode) Icons.Rounded.ViewInAr else Icons.Rounded.Map,
                            contentDescription = stringResource(R.string.toggle_camera_desc),
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(20.dp)
                        )
                        Text(
                            text = if (state.preferences.is3DMode) "3D" else "2D",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurface,
                            fontSize = 10.sp
                        )
                    }
                }
            }

            // 3D Vehicle Avatar Switcher (Mobil / Motor / Bis / Panah)
            Surface(
                onClick = onOpenVehiclePicker,
                color = palette.hudGlass,
                shape = CircleShape,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.65f)),
                shadowElevation = 8.dp,
                modifier = Modifier
                    .size(50.dp)
                    .testTag("vehicle_picker_button")
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Icon(
                            imageVector = vehicleAvatarIcon(state.preferences.vehicleAvatar),
                            contentDescription = "Pilih penanda 3D kendaraan",
                            tint = vehicleAvatarTint(state.preferences.vehicleAvatar),
                            modifier = Modifier.size(20.dp)
                        )
                        Text(
                            text = state.preferences.vehicleAvatar.shortLabel,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurface,
                            fontSize = 9.5.sp
                        )
                    }
                }
            }

            // History outside active navigation; Mini PiP button during active navigation
            if (state.navPhase != NavPhase.NAVIGATING) {
                Surface(
                    onClick = onOpenHistory,
                    color = palette.hudGlass,
                    shape = CircleShape,
                    border = BorderStroke(1.dp, palette.hudBorder),
                    shadowElevation = 8.dp,
                    modifier = Modifier
                        .size(50.dp)
                        .testTag("open_history_button")
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Rounded.History,
                            contentDescription = "Riwayat perjalanan dan laporan",
                            tint = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                }
            } else {
                Surface(
                    onClick = onEnterPip,
                    color = palette.hudGlass,
                    shape = CircleShape,
                    border = BorderStroke(1.dp, NeonMint.copy(alpha = 0.65f)),
                    shadowElevation = 8.dp,
                    modifier = Modifier
                        .size(50.dp)
                        .testTag("enter_pip_button")
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Icon(
                                imageVector = Icons.Rounded.PictureInPictureAlt,
                                contentDescription = "Mode jendela mini Picture-in-Picture",
                                tint = NeonMint,
                                modifier = Modifier.size(19.dp)
                            )
                            Text(
                                text = "Mini",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurface,
                                fontSize = 9.5.sp
                            )
                        }
                    }
                }
            }

            // Signature Waze Orange/Coral Report Hazard FAB
            Surface(
                onClick = onOpenReportHazard,
                color = RoadworkOrange,
                shape = CircleShape,
                border = BorderStroke(2.dp, Color.White.copy(alpha = 0.85f)),
                shadowElevation = 10.dp,
                modifier = Modifier
                    .size(58.dp)
                    .testTag("report_hazard_fab")
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.Rounded.AddAlert,
                        contentDescription = stringResource(R.string.report_hazard_desc),
                        tint = Color.White,
                        modifier = Modifier.size(28.dp)
                    )
                }
            }
        }

        // BOTTOM-LEFT MAP SCALE BAR + SPEEDOMETER & SPEED LIMIT PILL
        val showPoiCard = state.selectedPoiPreview != null && state.navPhase != NavPhase.NAVIGATING && !showInfoCard
        val bottomStartPadding = when {
            showInfoCard -> 266.dp
            showPoiCard -> 184.dp
            state.navPhase == NavPhase.ROUTE_PREVIEW && state.waypoints.isNotEmpty() -> 358.dp
            state.navPhase == NavPhase.ROUTE_PREVIEW -> 302.dp
            state.navPhase == NavPhase.ARRIVED -> 124.dp
            state.navPhase == NavPhase.IDLE -> 152.dp
            else -> 178.dp
        }
        Column(
            modifier = Modifier
                .align(Alignment.BottomStart)
                .padding(bottom = bottomStartPadding),
            verticalArrangement = Arrangement.spacedBy(8.dp),
            horizontalAlignment = Alignment.Start
        ) {
            MapScaleBar(
                camera = state.camera,
                distanceUnit = state.preferences.distanceUnit
            )

            if (state.navPhase != NavPhase.ROUTE_PREVIEW && !showPoiCard && !showInfoCard && state.navPhase != NavPhase.ARRIVED) {
                SpeedometerCluster(
                    speedKmh = state.speedKmh,
                    speedLimitKmh = state.speedLimitKmh,
                    speedAlertToleranceKmh = state.preferences.speedAlertToleranceKmh,
                    distanceUnit = state.preferences.distanceUnit,
                    roadName = state.currentRoadName,
                    gpsStatus = gpsStatus,
                    onStreetPillClick = onGpsStatusClick
                )
            }
        }

        // BOTTOM HUD SHEET (PIN/LOCATION INFO / POI PREVIEW / IDLE / PREVIEW / NAVIGATING / ARRIVED)
        Box(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .widthIn(max = 560.dp)
                .fillMaxWidth()
        ) {
            val activeCard = state.activeInfoCard
            val previewPoi = state.selectedPoiPreview
            if (activeCard != null) {
                MapPointInfoBottomCard(
                    card = activeCard,
                    state = state,
                    onToggleSave = onToggleSaveInfoLocation,
                    onStartRouteFromPin = onStartRouteFromDroppedPin,
                    onAddPinAsWaypoint = onAddDroppedPinAsWaypoint,
                    onRecenter = onRecenter,
                    onCoordinatesCopied = { coords ->
                        onNotifyMessage("Koordinat disalin: $coords")
                    },
                    onShareLocation = {
                        val mode = if (activeCard is MapPointInfoCard.DroppedPinInfo) {
                            ShareMode.DROPPED_PIN
                        } else {
                            ShareMode.CURRENT_LOCATION
                        }
                        onShareEta(mode)
                    },
                    onDismiss = onDismissInfoCard
                )
            } else if (previewPoi != null && state.navPhase != NavPhase.NAVIGATING) {
                PoiPreviewBottomCard(
                    poi = previewPoi,
                    vehiclePosition = state.vehiclePosition,
                    distanceUnit = state.preferences.distanceUnit,
                    canAddAsWaypoint = state.navPhase == NavPhase.ROUTE_PREVIEW &&
                        state.selectedRoute != null &&
                        state.waypoints.size < 3,
                    savedPlaces = state.savedPlaces,
                    onStartRoute = onStartRouteFromPreviewedPoi,
                    onAddAsWaypoint = onAddPreviewedPoiAsWaypoint,
                    onToggleSave = onToggleSavePreviewedPoi,
                    onSharePoi = { onShareEta(ShareMode.POI_PREVIEW) },
                    onDismiss = onDismissPoiPreview
                )
            } else {
                when (state.navPhase) {
                    NavPhase.IDLE -> IdleQuickBottomBar(
                        state = state,
                        onSearchClick = onOpenSearch,
                        onQuickPlaceClick = onSelectQuickPlace,
                        onOpenShortcutPicker = onOpenShortcutPicker,
                        onShareLocation = { onShareEta(ShareMode.CURRENT_LOCATION) }
                    )
                    NavPhase.ROUTE_PREVIEW -> RoutePreviewBottomSheet(
                        routes = state.routeOptions,
                        selectedIndex = state.selectedRouteIndex,
                        vehicleAvatar = state.preferences.vehicleAvatar,
                        distanceUnit = state.preferences.distanceUnit,
                        avoidHazards = state.preferences.avoidHazards,
                        avoidTolls = state.preferences.avoidTolls,
                        savedPlaces = state.savedPlaces,
                        waypoints = state.waypoints,
                        hasDroppedPin = state.droppedPin != null,
                        onOpenDroppedPinInfo = onOpenDroppedPinInfo,
                        onSelectRoute = onSelectRouteOption,
                        onToggleAvoidHazards = onToggleAvoidHazards,
                        onToggleAvoidTolls = onToggleAvoidTolls,
                        onOpenAlongRouteSearch = { onOpenAlongRouteSearch(AlongRouteCategory.ALL) },
                        onSaveDestination = onSaveRouteDestination,
                        onOpenRouteSteps = onOpenRouteSteps,
                        onOpenRouteDetails = onOpenRouteDetails,
                        onOpenWaypointPicker = onOpenWaypointPicker,
                        onRemoveWaypoint = onRemoveWaypoint,
                        onShareEta = { onShareEta(ShareMode.TRIP_ETA) },
                        onStartDrive = { onStartNavigation(false) },
                        onStartSimulation = { onStartNavigation(true) },
                        onCancel = onStopNavigation
                    )
                    NavPhase.NAVIGATING -> ActiveNavigationBottomSheet(
                        state = state,
                        onStopNavigation = onStopNavigation,
                        onToggleVoice = onToggleVoice,
                        onToggleAutoZoom = onToggleAutoZoom,
                        onShareEta = { onShareEta(ShareMode.TRIP_ETA) },
                        onVoiceSearchClick = onVoiceSearchClick,
                        onOpenAlongRouteSearch = onOpenAlongRouteSearch
                    )
                    NavPhase.ARRIVED -> ArrivedBottomCard(
                        destinationName = state.selectedRoute?.destinationName ?: "Tujuan",
                        onDone = onStopNavigation
                    )
                }
            }
        }
    }
}

@Composable
private fun IdleTopSearchBar(
    regionName: String,
    nightMode: Boolean,
    voiceEnabled: Boolean,
    gpsStatus: GpsVisualStatus,
    onMenuClick: () -> Unit,
    onSearchClick: () -> Unit,
    onVoiceSearchClick: () -> Unit,
    onGpsStatusClick: () -> Unit,
    onToggleNightMode: () -> Unit,
    onToggleVoice: () -> Unit
) {
    val palette = VeloWayTheme.mapPalette

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Surface(
            color = palette.hudGlass,
            shape = RoundedCornerShape(24.dp),
            border = BorderStroke(1.dp, palette.hudBorder),
            shadowElevation = 10.dp,
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 6.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(
                    onClick = onMenuClick,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("burger_menu_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Menu,
                        contentDescription = stringResource(R.string.open_menu_desc),
                        tint = MaterialTheme.colorScheme.onSurface
                    )
                }

                Row(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(18.dp))
                        .clickable(onClick = onSearchClick)
                        .padding(horizontal = 8.dp, vertical = 10.dp)
                        .testTag("search_destination_bar"),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Search,
                        contentDescription = "Cari tujuan offline",
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(22.dp)
                    )
                    Text(
                        text = stringResource(R.string.search_destination_hint),
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                IconButton(
                    onClick = onVoiceSearchClick,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("idle_voice_search_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Mic,
                        contentDescription = "Cari alamat dengan suara",
                        tint = MaterialTheme.colorScheme.primary
                    )
                }

                IconButton(
                    onClick = onToggleNightMode,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("toggle_theme_button")
                ) {
                    Icon(
                        imageVector = if (nightMode) Icons.Rounded.LightMode else Icons.Rounded.DarkMode,
                        contentDescription = stringResource(R.string.toggle_theme_desc),
                        tint = MaterialTheme.colorScheme.onSurface
                    )
                }

                IconButton(
                    onClick = onToggleVoice,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("toggle_voice_button")
                ) {
                    Icon(
                        imageVector = if (voiceEnabled) Icons.AutoMirrored.Rounded.VolumeUp else Icons.AutoMirrored.Rounded.VolumeOff,
                        contentDescription = stringResource(R.string.toggle_voice_desc),
                        tint = if (voiceEnabled) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

        // Offline Region + Real-Time GPS Status Chips
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Surface(
                color = palette.hudGlass,
                shape = RoundedCornerShape(50),
                border = BorderStroke(1.dp, NeonMint.copy(alpha = 0.6f)),
                shadowElevation = 4.dp,
                modifier = Modifier.testTag("active_region_chip")
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(8.dp)
                            .background(NeonMint, CircleShape)
                    )
                    Text(
                        text = "${stringResource(R.string.offline_ready_badge)} • $regionName",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            GpsRealtimeStatusChip(
                gpsStatus = gpsStatus,
                onClick = onGpsStatusClick
            )
        }
    }
}

@Composable
private fun GpsRealtimeStatusChip(
    gpsStatus: GpsVisualStatus,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = VeloWayTheme.mapPalette
    val accent = gpsStatusAccentColor(gpsStatus.quality)
    val pulseTransition = rememberInfiniteTransition(label = "gps_signal_pulse")
    val pulseAlpha by pulseTransition.animateFloat(
        initialValue = 1f,
        targetValue = 0.32f,
        animationSpec = infiniteRepeatable(
            animation = tween(750, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "gps_dot_alpha"
    )
    val dotAlpha = if (gpsStatus.isPulsing) pulseAlpha else 1f

    Surface(
        onClick = onClick,
        color = palette.hudGlass,
        shape = RoundedCornerShape(50),
        border = BorderStroke(1.dp, accent.copy(alpha = 0.72f)),
        shadowElevation = 5.dp,
        modifier = modifier.testTag("gps_realtime_status_chip")
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 11.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(8.dp)
                    .background(accent.copy(alpha = dotAlpha), CircleShape)
            )
            // 3-bar signal strength indicator
            Row(
                verticalAlignment = Alignment.Bottom,
                horizontalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                val barHeights = listOf(6.dp, 9.dp, 12.dp)
                barHeights.forEachIndexed { idx, barH ->
                    val active = idx < gpsStatus.signalBars
                    Box(
                        modifier = Modifier
                            .width(3.dp)
                            .height(barH)
                            .background(
                                if (active) accent else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.25f),
                                RoundedCornerShape(1.5.dp)
                            )
                    )
                }
            }
            Text(
                text = gpsStatus.label,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

private fun gpsStatusAccentColor(quality: GpsSignalQuality): Color = when (quality) {
    GpsSignalQuality.ACCURATE -> NeonMint
    GpsSignalQuality.GOOD -> PoliceBlue
    GpsSignalQuality.SEARCHING, GpsSignalQuality.SIMULATING -> AmberAlert
    GpsSignalQuality.WEAK, GpsSignalQuality.NO_PERMISSION -> HazardRed
}

@Composable
private fun PipMiniNavigationOverlay(
    state: NavUiState,
    modifier: Modifier = Modifier
) {
    val palette = VeloWayTheme.mapPalette
    val guidance = computeLaneGuidance(state)
    val turnStep = guidance?.upcomingTurnStep ?: state.nextStep ?: state.activeStep
    val turnDistM = guidance?.distanceToTurnMeters ?: state.distanceToNextTurnMeters
    val isImminent = guidance?.urgency == TurnUrgency.IMMINENT

    Box(
        modifier = modifier
            .fillMaxSize()
            .padding(6.dp)
            .testTag("pip_mini_nav_overlay")
    ) {
        if (state.navPhase == NavPhase.NAVIGATING && turnStep != null) {
            Surface(
                color = if (isImminent) Color(0xFF431608) else Color(0xFF331806),
                shape = RoundedCornerShape(12.dp),
                border = BorderStroke(
                    1.dp,
                    if (isImminent) HazardRed else AmberAlert.copy(alpha = 0.7f)
                ),
                shadowElevation = 6.dp,
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(26.dp)
                            .background(
                                if (isImminent) HazardRed else AmberAlert,
                                RoundedCornerShape(7.dp)
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = maneuverIcon(turnStep.maneuver),
                            contentDescription = turnStep.instruction,
                            tint = if (isImminent) Color.White else Color.Black,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = formatDistanceMeters(turnDistM, state.preferences.distanceUnit),
                            style = MaterialTheme.typography.titleSmall.copy(
                                fontSize = 13.5.sp,
                                fontWeight = FontWeight.ExtraBold
                            ),
                            color = Color.White,
                            maxLines = 1,
                            softWrap = false
                        )
                        Text(
                            text = turnStep.roadName.ifBlank { turnStep.instruction },
                            style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                            color = Color.White.copy(alpha = 0.85f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }

        Surface(
            color = palette.hudGlass,
            shape = RoundedCornerShape(50),
            border = BorderStroke(1.dp, palette.hudBorder),
            shadowElevation = 6.dp,
            modifier = Modifier.align(Alignment.BottomCenter)
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(6.dp)
                        .background(
                            if (state.isSimulatingDrive) AmberAlert else NeonMint,
                            CircleShape
                        )
                )
                Text(
                    text = if (state.navPhase == NavPhase.ARRIVED) {
                        "Tiba di Tujuan"
                    } else {
                        "${formatDurationSeconds(state.remainingDurationSeconds)} • ${formatDistanceMeters(state.remainingDistanceMeters, state.preferences.distanceUnit)}"
                    },
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontSize = 10.5.sp,
                        fontWeight = FontWeight.Bold
                    ),
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    softWrap = false
                )
            }
        }
    }
}

@Composable
private fun ActiveManeuverBanner(
    state: NavUiState,
    onOpenRouteSteps: () -> Unit,
    onStopNavigation: () -> Unit
) {
    val guidance = computeLaneGuidance(state)
    val upcomingStep = guidance?.upcomingTurnStep ?: state.nextStep ?: state.activeStep
    val maneuver = upcomingStep?.maneuver ?: ManeuverType.STRAIGHT
    val instruction = upcomingStep?.instruction ?: state.currentRoadName
    val distMeters = guidance?.distanceToTurnMeters ?: state.distanceToNextTurnMeters
    val distText = formatDistanceMeters(distMeters, state.preferences.distanceUnit)
    val totalSteps = state.selectedRoute?.let { countSummarizedRouteSteps(it.steps) } ?: 0
    val urgency = guidance?.urgency ?: TurnUrgency.NORMAL

    val bannerBg = when (urgency) {
        TurnUrgency.IMMINENT -> Color(0xFF431608)
        TurnUrgency.APPROACHING -> Color(0xFF391A06)
        TurnUrgency.NORMAL -> Color(0xFF331806)
    }
    val bannerBorderColor = when (urgency) {
        TurnUrgency.IMMINENT -> AmberAlert
        TurnUrgency.APPROACHING -> MaterialTheme.colorScheme.primary
        TurnUrgency.NORMAL -> MaterialTheme.colorScheme.primary.copy(alpha = 0.85f)
    }
    val maneuverBoxColor = when (urgency) {
        TurnUrgency.IMMINENT -> AmberAlert
        TurnUrgency.APPROACHING -> MaterialTheme.colorScheme.primary
        TurnUrgency.NORMAL -> MaterialTheme.colorScheme.primary
    }

    Surface(
        onClick = onOpenRouteSteps,
        color = bannerBg,
        shape = RoundedCornerShape(24.dp),
        border = BorderStroke(if (urgency == TurnUrgency.IMMINENT) 2.dp else 1.5.dp, bannerBorderColor),
        shadowElevation = 12.dp,
        modifier = Modifier
            .fillMaxWidth()
            .testTag("turn_by_turn_banner")
    ) {
        Column {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(56.dp)
                        .background(maneuverBoxColor, RoundedCornerShape(16.dp)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = maneuverIcon(maneuver),
                        contentDescription = upcomingStep?.instruction ?: "Arah belokan",
                        tint = if (urgency == TurnUrgency.IMMINENT) Color.Black else Color.White,
                        modifier = Modifier.size(34.dp)
                    )
                }

                Column(modifier = Modifier.weight(1f)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = distText,
                            style = MaterialTheme.typography.displaySmall,
                            color = Color.White
                        )
                        Surface(
                            color = if (state.isSimulatingDrive) AmberAlert.copy(alpha = 0.22f) else NeonMint.copy(alpha = 0.22f),
                            shape = RoundedCornerShape(50),
                            border = BorderStroke(
                                1.dp,
                                if (state.isSimulatingDrive) AmberAlert.copy(alpha = 0.7f) else NeonMint.copy(alpha = 0.7f)
                            )
                        ) {
                            Text(
                                text = if (state.isSimulatingDrive) "SIMULASI" else "AKTIF",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = if (state.isSimulatingDrive) AmberAlert else NeonMint,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                            )
                        }
                    }
                    Text(
                        text = instruction,
                        style = MaterialTheme.typography.titleMedium,
                        color = Color(0xFFFFDCC4),
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                IconButton(
                    onClick = onStopNavigation,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("banner_close_nav")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = "Batalkan navigasi",
                        tint = Color.White.copy(alpha = 0.85f)
                    )
                }
            }

            // Approach progress bar when nearing a turn
            if (guidance != null && guidance.approachProgress > 0f) {
                LinearProgressIndicator(
                    progress = { guidance.approachProgress },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(3.dp),
                    color = if (urgency == TurnUrgency.IMMINENT) AmberAlert else NeonMint,
                    trackColor = Color(0xFF210F03)
                )
            }

            // Visual Lane Guidance Strip (Simulation & Active Mode)
            if (guidance != null) {
                LaneGuidanceStrip(guidance = guidance)
            }

            // Secondary Next Street Bar + Tap hint for full steps list
            val afterStep = guidance?.afterTurnStep
                ?: state.selectedRoute?.steps?.getOrNull(state.activeStepIndex + 2)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(Color(0xFF210F03))
                    .padding(horizontal = 16.dp, vertical = 7.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                if (afterStep != null) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Text(
                            text = "Berikutnya:",
                            style = MaterialTheme.typography.labelMedium,
                            color = Color(0xFFD6B5A0)
                        )
                        Icon(
                            imageVector = maneuverIcon(afterStep.maneuver),
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = afterStep.roadName,
                            style = MaterialTheme.typography.labelMedium,
                            color = Color.White,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                } else {
                    Text(
                        text = "Menuju tujuan akhir",
                        style = MaterialTheme.typography.labelMedium,
                        color = Color(0xFFD6B5A0),
                        modifier = Modifier.weight(1f)
                    )
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.FormatListBulleted,
                        contentDescription = "Lihat daftar langkah belokan",
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(15.dp)
                    )
                    Text(
                        text = "$totalSteps langkah",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.primary,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
        }
    }
}

@Composable
private fun LaneGuidanceStrip(guidance: LaneGuidanceInfo) {
    val activeAccent = when (guidance.urgency) {
        TurnUrgency.IMMINENT -> AmberAlert
        TurnUrgency.APPROACHING -> AmberAlert
        TurnUrgency.NORMAL -> NeonMint
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(Color(0xFF1A0D04))
            .padding(horizontal = 14.dp, vertical = 7.dp)
            .testTag("lane_guidance_strip"),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        // Visual lane slots
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            guidance.laneManeuvers.forEachIndexed { idx, laneManeuver ->
                val isRecommended = idx in guidance.recommendedLanes
                Surface(
                    color = if (isRecommended) activeAccent.copy(alpha = 0.24f) else Color.White.copy(alpha = 0.06f),
                    shape = RoundedCornerShape(8.dp),
                    border = BorderStroke(
                        if (isRecommended) 1.5.dp else 1.dp,
                        if (isRecommended) activeAccent else Color.White.copy(alpha = 0.16f)
                    ),
                    modifier = Modifier.size(width = 30.dp, height = 28.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = maneuverIcon(laneManeuver),
                            contentDescription = "Lajur ${idx + 1}",
                            tint = if (isRecommended) activeAccent else Color.White.copy(alpha = 0.35f),
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }
        }

        Text(
            text = guidance.laneWarningTitle,
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.Bold,
            color = if (guidance.urgency == TurnUrgency.NORMAL) Color(0xFFE2E8F0) else activeAccent,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f)
        )
    }
}

@Composable
private fun NextTurnWarningBanner(
    guidance: LaneGuidanceInfo,
    distanceUnit: DistanceUnit,
    isSimulating: Boolean,
    onClick: () -> Unit
) {
    val isImminent = guidance.urgency == TurnUrgency.IMMINENT
    val accent = if (isImminent) HazardRed else AmberAlert
    val pulseTransition = rememberInfiniteTransition(label = "turn_warning_pulse")
    val pulseScale by pulseTransition.animateFloat(
        initialValue = 1f,
        targetValue = 1.03f,
        animationSpec = infiniteRepeatable(
            animation = tween(480, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "turn_warn_scale"
    )
    val distText = formatDistanceMeters(guidance.distanceToTurnMeters, distanceUnit)

    Surface(
        onClick = onClick,
        color = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(18.dp),
        border = BorderStroke(1.5.dp, accent),
        shadowElevation = 8.dp,
        modifier = Modifier
            .fillMaxWidth()
            .scale(if (isImminent) pulseScale else 1f)
            .testTag("next_turn_warning_banner")
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(36.dp)
                    .background(accent, CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = maneuverIcon(guidance.upcomingTurnStep.maneuver),
                    contentDescription = guidance.laneWarningTitle,
                    tint = Color.White,
                    modifier = Modifier.size(21.dp)
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = if (isImminent) "BELOK SEKARANG • $distText" else "PERINGATAN BELOKAN • $distText",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        color = accent
                    )
                    if (isSimulating) {
                        Text(
                            text = "• Simulasi",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                Text(
                    text = guidance.laneWarningTitle,
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
private fun RoutePreviewManeuverBanner(
    state: NavUiState,
    onOpenRouteSteps: () -> Unit,
    onOpenSearch: () -> Unit
) {
    val route = state.selectedRoute ?: return
    val unit = state.preferences.distanceUnit
    val firstTurn = route.steps.getOrNull(1) ?: route.steps.firstOrNull()
    val maneuver = firstTurn?.maneuver ?: ManeuverType.STRAIGHT
    val headline = firstTurn?.instruction ?: "Menuju ${route.destinationName}"
    val firstDist = firstTurn?.let {
        if (it == route.steps.firstOrNull()) formatDistanceMeters(it.distanceToNextMeters, unit)
        else formatDistanceMeters(route.steps.firstOrNull()?.distanceToNextMeters ?: 0.0, unit)
    } ?: formatDistanceMeters(route.totalDistanceMeters, unit)

    Surface(
        onClick = onOpenRouteSteps,
        color = Color(0xFF331806),
        shape = RoundedCornerShape(24.dp),
        border = BorderStroke(1.5.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.85f)),
        shadowElevation = 12.dp,
        modifier = Modifier
            .fillMaxWidth()
            .testTag("route_preview_top_banner")
    ) {
        Column {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(48.dp)
                        .background(MaterialTheme.colorScheme.primary, RoundedCornerShape(14.dp)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = maneuverIcon(maneuver),
                        contentDescription = headline,
                        tint = Color.White,
                        modifier = Modifier.size(28.dp)
                    )
                }

                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "${route.label} • $firstDist ke belokan pertama",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.primary,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = headline,
                        style = MaterialTheme.typography.titleMedium,
                        color = Color.White,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                IconButton(
                    onClick = onOpenSearch,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("preview_banner_search")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Search,
                        contentDescription = "Cari tujuan lain",
                        tint = Color.White.copy(alpha = 0.9f)
                    )
                }
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(Color(0xFF210F03))
                    .padding(horizontal = 14.dp, vertical = 7.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = "Ketuk banner ini untuk daftar belokan lengkap",
                    style = MaterialTheme.typography.labelMedium,
                    color = Color(0xFFD6B5A0),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                Spacer(Modifier.width(8.dp))
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.FormatListBulleted,
                        contentDescription = "Lihat daftar langkah belokan",
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(15.dp)
                    )
                    Text(
                        text = "${countSummarizedRouteSteps(route.steps)} langkah",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.primary,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
        }
    }
}

@Composable
private fun UpcomingHazardBanner(
    hazard: HazardReportEntity,
    distanceMeters: Int,
    distanceUnit: DistanceUnit = DistanceUnit.KM,
    onUpvote: () -> Unit
) {
    val type = HazardType.entries.firstOrNull { it.name == hazard.type } ?: HazardType.TRAFFIC
    val accent = hazardAccentColor(type)

    Surface(
        color = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(18.dp),
        border = BorderStroke(1.5.dp, accent),
        shadowElevation = 8.dp,
        modifier = Modifier
            .fillMaxWidth()
            .testTag("upcoming_hazard_alert")
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(38.dp)
                    .background(accent, CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Rounded.WarningAmber,
                    contentDescription = type.label,
                    tint = Color.White,
                    modifier = Modifier.size(22.dp)
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "${type.label} dalam ${formatDistanceMeters(distanceMeters.toDouble(), distanceUnit)}",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = "${hazard.roadName} • ${hazard.upvotes} konfirmasi",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Surface(
                onClick = onUpvote,
                color = accent.copy(alpha = 0.16f),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.minimumInteractiveComponentSize()
            ) {
                Text(
                    text = "Masih Ada",
                    style = MaterialTheme.typography.labelMedium,
                    color = accent,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp)
                )
            }
        }
    }
}

@Composable
private fun LocationPermissionCard(
    onGrantClick: () -> Unit,
    onDismiss: () -> Unit
) {
    val palette = VeloWayTheme.mapPalette
    Surface(
        color = palette.hudGlass,
        shape = RoundedCornerShape(20.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.5f)),
        shadowElevation = 8.dp,
        modifier = Modifier
            .fillMaxWidth()
            .testTag("location_permission_card")
    ) {
        Row(
            modifier = Modifier.padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(42.dp)
                    .background(MaterialTheme.colorScheme.primaryContainer, CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Rounded.GpsFixed,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = stringResource(R.string.permission_location_title),
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = stringResource(R.string.permission_location_desc),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(
                        onClick = onGrantClick,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.testTag("grant_gps_button")
                    ) {
                        Text(stringResource(R.string.grant_location))
                    }
                    OutlinedButton(
                        onClick = onDismiss,
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Text("Nanti")
                    }
                }
            }
        }
    }
}

@Composable
private fun SpeedometerCluster(
    speedKmh: Int,
    speedLimitKmh: Int,
    speedAlertToleranceKmh: Int = 5,
    distanceUnit: DistanceUnit = DistanceUnit.KM,
    roadName: String,
    gpsStatus: GpsVisualStatus,
    onStreetPillClick: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val palette = VeloWayTheme.mapPalette
    val isOverLimit = speedKmh > (speedLimitKmh + speedAlertToleranceKmh) && speedKmh > 0
    val displaySpeed = formatSpeedValue(speedKmh, distanceUnit)
    val displayLimit = formatSpeedValue(speedLimitKmh, distanceUnit)
    val speedUnitLabel = distanceUnit.speedUnitLabel
    val pulseTransition = rememberInfiniteTransition(label = "speed_limit_alert")
    val pulseScale by pulseTransition.animateFloat(
        initialValue = 1f,
        targetValue = 1.08f,
        animationSpec = infiniteRepeatable(
            animation = tween(520, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "speed_pulse_scale"
    )

    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        AnimatedVisibility(
            visible = isOverLimit,
            enter = fadeIn() + slideInVertically { it / 2 },
            exit = fadeOut() + slideOutVertically { it / 2 }
        ) {
            Surface(
                color = HazardRed,
                shape = RoundedCornerShape(50),
                border = BorderStroke(1.dp, Color.White.copy(alpha = 0.85f)),
                shadowElevation = 6.dp,
                modifier = Modifier.testTag("speed_limit_warning_badge")
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 9.dp, vertical = 3.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.WarningAmber,
                        contentDescription = "Melebihi batas kecepatan",
                        tint = Color.White,
                        modifier = Modifier.size(13.dp)
                    )
                    Text(
                        text = "Batas $displayLimit $speedUnitLabel!",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = Color.White
                    )
                }
            }
        }

        Row(
            verticalAlignment = Alignment.Bottom,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            // Speedometer Pill
            Surface(
                color = if (isOverLimit) HazardRed else palette.hudGlass,
                shape = CircleShape,
                border = BorderStroke(
                    if (isOverLimit) 2.5.dp else 2.dp,
                    if (isOverLimit) Color.White else palette.hudBorder
                ),
                shadowElevation = 10.dp,
                modifier = Modifier
                    .size(72.dp)
                    .scale(if (isOverLimit) pulseScale else 1f)
                    .testTag("speedometer_pill")
            ) {
                Column(
                    modifier = Modifier.fillMaxSize(),
                    verticalArrangement = Arrangement.Center,
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        text = "$displaySpeed",
                        style = MaterialTheme.typography.headlineMedium,
                        color = if (isOverLimit) Color.White else MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = speedUnitLabel,
                        style = MaterialTheme.typography.labelSmall,
                        color = if (isOverLimit) Color.White.copy(alpha = 0.85f) else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            // Road Speed Limit Sign
            Surface(
                color = Color.White,
                shape = CircleShape,
                border = BorderStroke(if (isOverLimit) 4.dp else 3.dp, HazardRed),
                shadowElevation = 6.dp,
                modifier = Modifier
                    .size(44.dp)
                    .scale(if (isOverLimit) pulseScale else 1f)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Text(
                        text = "$displayLimit",
                        style = MaterialTheme.typography.labelLarge,
                        color = Color.Black
                    )
                }
            }
        }

        // Current Street & Real-Time GPS Status Pill (tappable for My Location coordinates/compass)
        Surface(
            onClick = onStreetPillClick,
            color = palette.hudGlass,
            shape = RoundedCornerShape(12.dp),
            border = BorderStroke(1.dp, palette.hudBorder),
            shadowElevation = 4.dp,
            modifier = Modifier.testTag("gps_status_pill")
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                val statusDot = gpsStatusAccentColor(gpsStatus.quality)
                Box(
                    modifier = Modifier
                        .size(7.dp)
                        .background(statusDot, CircleShape)
                )
                Text(
                    text = roadName,
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.widthIn(max = 140.dp)
                )
                Text(
                    text = "• ${gpsStatus.shortLabel}",
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Bold,
                    color = statusDot,
                    maxLines = 1
                )
            }
        }
    }
}

@Composable
private fun IdleQuickBottomBar(
    state: NavUiState,
    onSearchClick: () -> Unit,
    onQuickPlaceClick: (SavedPlaceEntity) -> Unit,
    onOpenShortcutPicker: (String) -> Unit,
    onShareLocation: () -> Unit = {}
) {
    val palette = VeloWayTheme.mapPalette
    val regionPlaces = state.savedPlaces.filter { it.regionId == state.activePack.regionId }
    val homePlace = regionPlaces.firstOrNull { it.shortcutTag == "RUMAH" }
        ?: state.savedPlaces.firstOrNull { it.shortcutTag == "RUMAH" }
    val workPlace = regionPlaces.firstOrNull { it.shortcutTag == "KANTOR" }
        ?: state.savedPlaces.firstOrNull { it.shortcutTag == "KANTOR" }
    val fuelPlace = regionPlaces.firstOrNull { it.category == "FUEL" }
        ?: state.savedPlaces.firstOrNull { it.category == "FUEL" }

    Surface(
        color = palette.hudGlass,
        shape = RoundedCornerShape(26.dp),
        border = BorderStroke(1.dp, palette.hudBorder),
        shadowElevation = 14.dp,
        modifier = Modifier
            .fillMaxWidth()
            .testTag("idle_bottom_sheet")
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        text = "Peta Indonesia • Siap Offline",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = "${state.activePack.edges.size} ruas jalan • ${state.activePack.pois.size} lokasi tersimpan",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Surface(
                    onClick = onSearchClick,
                    color = MaterialTheme.colorScheme.primary,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("quick_go_button")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Navigation,
                            contentDescription = "Pilih tujuan",
                            tint = MaterialTheme.colorScheme.onPrimary,
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = "Tujuan",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onPrimary
                        )
                    }
                }
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (homePlace != null) {
                    QuickShortcutChip(
                        icon = Icons.Rounded.Home,
                        label = "Rumah",
                        accent = MaterialTheme.colorScheme.primary,
                        tag = "quick_home_chip",
                        onClick = { onQuickPlaceClick(homePlace) }
                    )
                } else {
                    QuickShortcutChip(
                        icon = Icons.Rounded.Home,
                        label = "Set Rumah",
                        accent = MaterialTheme.colorScheme.primary,
                        tag = "quick_set_home_chip",
                        onClick = { onOpenShortcutPicker("RUMAH") }
                    )
                }
                if (workPlace != null) {
                    QuickShortcutChip(
                        icon = Icons.Rounded.Work,
                        label = "Kantor",
                        accent = NeonMint,
                        tag = "quick_work_chip",
                        onClick = { onQuickPlaceClick(workPlace) }
                    )
                } else {
                    QuickShortcutChip(
                        icon = Icons.Rounded.Work,
                        label = "Set Kantor",
                        accent = NeonMint,
                        tag = "quick_set_work_chip",
                        onClick = { onOpenShortcutPicker("KANTOR") }
                    )
                }
                fuelPlace?.let {
                    QuickShortcutChip(
                        icon = Icons.Rounded.LocalGasStation,
                        label = "SPBU",
                        accent = AmberAlert,
                        tag = "quick_fuel_chip",
                        onClick = { onQuickPlaceClick(it) }
                    )
                }
                QuickShortcutChip(
                    icon = Icons.Rounded.Share,
                    label = "Bagikan Lokasi",
                    accent = NeonMint,
                    tag = "quick_share_location_chip",
                    onClick = onShareLocation
                )
                QuickShortcutChip(
                    icon = Icons.Rounded.EditLocationAlt,
                    label = "Ubah Rumah",
                    accent = MaterialTheme.colorScheme.primary,
                    tag = "quick_edit_home_chip",
                    onClick = { onOpenShortcutPicker("RUMAH") }
                )
                QuickShortcutChip(
                    icon = Icons.Rounded.EditLocationAlt,
                    label = "Ubah Kantor",
                    accent = NeonMint,
                    tag = "quick_edit_work_chip",
                    onClick = { onOpenShortcutPicker("KANTOR") }
                )
            }
        }
    }
}

@Composable
private fun QuickShortcutChip(
    icon: ImageVector,
    label: String,
    accent: Color,
    tag: String,
    onClick: () -> Unit
) {
    Surface(
        onClick = onClick,
        color = MaterialTheme.colorScheme.surfaceVariant,
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
        modifier = Modifier
            .minimumInteractiveComponentSize()
            .testTag(tag)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(7.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = accent,
                modifier = Modifier.size(18.dp)
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurface
            )
        }
    }
}

@Composable
private fun RoutePreviewBottomSheet(
    routes: List<ComputedRoute>,
    selectedIndex: Int,
    vehicleAvatar: VehicleAvatar,
    distanceUnit: DistanceUnit,
    avoidHazards: Boolean,
    avoidTolls: Boolean,
    savedPlaces: List<SavedPlaceEntity>,
    waypoints: List<WaypointStop>,
    hasDroppedPin: Boolean,
    onOpenDroppedPinInfo: () -> Unit,
    onSelectRoute: (Int) -> Unit,
    onToggleAvoidHazards: () -> Unit,
    onToggleAvoidTolls: () -> Unit,
    onOpenAlongRouteSearch: () -> Unit,
    onSaveDestination: (String?) -> Unit,
    onOpenRouteSteps: () -> Unit,
    onOpenRouteDetails: (RouteSheetTab) -> Unit,
    onOpenWaypointPicker: () -> Unit,
    onRemoveWaypoint: (String) -> Unit,
    onShareEta: () -> Unit = {},
    onStartDrive: () -> Unit,
    onStartSimulation: () -> Unit,
    onCancel: () -> Unit
) {
    val palette = VeloWayTheme.mapPalette
    val selected = routes.getOrNull(selectedIndex) ?: return
    val vehicleAccent = vehicleAvatarTint(vehicleAvatar)
    val dest = selected.polyline.lastOrNull()
    val matchingSaved = dest?.let { target ->
        savedPlaces.firstOrNull {
            it.name.equals(selected.destinationName, ignoreCase = true) &&
                com.example.map.GeoMath.haversineMeters(
                    com.example.map.LatLon(it.lat, it.lon),
                    target
                ) < 80.0
        }
    }
    val isSaved = matchingSaved != null
    val isHome = matchingSaved?.shortcutTag == "RUMAH"
    val isWork = matchingSaved?.shortcutTag == "KANTOR"

    Surface(
        color = palette.hudGlass,
        shape = RoundedCornerShape(28.dp),
        border = BorderStroke(1.dp, palette.hudBorder),
        shadowElevation = 16.dp,
        modifier = Modifier
            .fillMaxWidth()
            .testTag("route_preview_sheet")
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = selected.destinationName,
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = selected.destinationAddress,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                IconButton(
                    onClick = onCancel,
                    modifier = Modifier.minimumInteractiveComponentSize()
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = "Tutup pratinjau rute",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            // Vehicle Route Access Profile Pill + Hindari Jalan Tol Toggle
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    color = vehicleAccent.copy(alpha = 0.14f),
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, vehicleAccent.copy(alpha = 0.55f)),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("route_access_badge")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(7.dp)
                    ) {
                        Icon(
                            imageVector = vehicleAvatarIcon(vehicleAvatar),
                            contentDescription = vehicleAvatar.title,
                            tint = vehicleAccent,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = selected.accessSummary,
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                val isMotor = vehicleAvatar == VehicleAvatar.MOTOR
                val tollPillActive = isMotor || avoidTolls
                val tollAccent = if (isMotor) NeonMint else AmberAlert
                Surface(
                    onClick = onToggleAvoidTolls,
                    color = if (tollPillActive) tollAccent.copy(alpha = 0.16f) else MaterialTheme.colorScheme.surfaceVariant,
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, if (tollPillActive) tollAccent else MaterialTheme.colorScheme.outline),
                    modifier = Modifier.testTag("avoid_tolls_toggle")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Toll,
                            contentDescription = "Hindari Jalan Tol",
                            tint = if (tollPillActive) tollAccent else MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(15.dp)
                        )
                        Text(
                            text = when {
                                isMotor -> "Bebas Tol"
                                avoidTolls -> "Hindari Tol ✓"
                                else -> "Hindari Tol"
                            },
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = if (tollPillActive) tollAccent else MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            softWrap = false
                        )
                    }
                }
            }

            if (selected.usesTollRoad) {
                Surface(
                    color = AmberAlert.copy(alpha = 0.14f),
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(1.dp, AmberAlert.copy(alpha = 0.55f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("route_toll_warning")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Toll,
                            contentDescription = null,
                            tint = AmberAlert,
                            modifier = Modifier.size(14.dp)
                        )
                        Text(
                            text = "Berbayar Tol: ${selected.tollRoadNames.take(2).joinToString(", ")}",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }

            // Multi-stop waypoints strip with per-stop ETA clock (when stops are added)
            if (waypoints.isNotEmpty()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    waypoints.forEachIndexed { idx, stop ->
                        val stopEta = selected.stopEtas.getOrNull(idx)
                        Surface(
                            onClick = { onOpenRouteDetails(RouteSheetTab.STOPS_ETA) },
                            color = AmberAlert.copy(alpha = 0.16f),
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(1.dp, AmberAlert.copy(alpha = 0.7f)),
                            modifier = Modifier.testTag("waypoint_chip_${idx + 1}")
                        ) {
                            Row(
                                modifier = Modifier.padding(start = 10.dp, end = 4.dp, top = 5.dp, bottom = 5.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Column {
                                    Text(
                                        text = "${idx + 1}. ${stop.name}",
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.SemiBold,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.widthIn(max = 160.dp)
                                    )
                                    if (stopEta != null) {
                                        Text(
                                            text = "Tiba ${formatEtaClock(stopEta.cumulativeDurationSeconds)} • +${formatDurationSeconds(stopEta.legDurationSeconds)}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = AmberAlert,
                                            fontWeight = FontWeight.Bold,
                                            maxLines = 1
                                        )
                                    }
                                }
                                Surface(
                                    onClick = { onRemoveWaypoint(stop.id) },
                                    color = AmberAlert.copy(alpha = 0.24f),
                                    shape = CircleShape,
                                    modifier = Modifier
                                        .minimumInteractiveComponentSize()
                                        .size(32.dp)
                                        .testTag("remove_waypoint_${idx + 1}")
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Icon(
                                            imageVector = Icons.Rounded.Close,
                                            contentDescription = "Hapus pemberhentian ${stop.name}",
                                            tint = MaterialTheme.colorScheme.onSurface,
                                            modifier = Modifier.size(15.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Save Destination, Multi-Stop, ETA & Hazards, Set Rumah / Kantor & Route Steps Row
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (hasDroppedPin) {
                    RouteSaveActionPill(
                        icon = Icons.Rounded.GpsFixed,
                        label = "Info Pin",
                        active = true,
                        accent = HazardRed,
                        tag = "route_pin_info_button",
                        onClick = onOpenDroppedPinInfo
                    )
                }
                RouteSaveActionPill(
                    icon = Icons.Rounded.AddLocationAlt,
                    label = if (waypoints.isEmpty()) "Tambah Singgah" else "Singgah (${waypoints.size}/3)",
                    active = waypoints.isNotEmpty(),
                    accent = AmberAlert,
                    tag = "add_waypoint_button",
                    onClick = onOpenWaypointPicker
                )
                RouteSaveActionPill(
                    icon = Icons.Rounded.LocalGasStation,
                    label = "Cari di Rute",
                    active = true,
                    accent = MaterialTheme.colorScheme.primary,
                    tag = "preview_along_route_button",
                    onClick = onOpenAlongRouteSearch
                )
                RouteSaveActionPill(
                    icon = Icons.AutoMirrored.Rounded.FormatListBulleted,
                    label = "Langkah (${countSummarizedRouteSteps(selected.steps)})",
                    active = true,
                    accent = PoliceBlue,
                    tag = "route_steps_button",
                    onClick = onOpenRouteSteps
                )
                RouteSaveActionPill(
                    icon = Icons.Rounded.Share,
                    label = "Bagikan ETA",
                    active = true,
                    accent = NeonMint,
                    tag = "route_share_eta_button",
                    onClick = onShareEta
                )
                RouteSaveActionPill(
                    icon = Icons.Rounded.History,
                    label = if (waypoints.isNotEmpty()) "ETA (${selected.stopEtas.size})" else "ETA Tiba",
                    active = waypoints.isNotEmpty(),
                    accent = NeonMint,
                    tag = "route_eta_button",
                    onClick = { onOpenRouteDetails(RouteSheetTab.STOPS_ETA) }
                )
                RouteSaveActionPill(
                    icon = Icons.Rounded.WarningAmber,
                    label = "Hambatan (${selected.routeHazards.size})",
                    active = selected.routeHazards.isNotEmpty(),
                    accent = if (selected.routeHazards.isNotEmpty()) HazardRed else NeonMint,
                    tag = "route_hazards_button",
                    onClick = { onOpenRouteDetails(RouteSheetTab.HAZARDS) }
                )
                RouteSaveActionPill(
                    icon = if (isSaved) Icons.Rounded.Bookmark else Icons.Rounded.BookmarkBorder,
                    label = if (isSaved) "Tersimpan" else "Simpan Alamat",
                    active = isSaved,
                    accent = AmberAlert,
                    tag = "route_save_place_button",
                    onClick = { onSaveDestination(null) }
                )
                RouteSaveActionPill(
                    icon = Icons.Rounded.Home,
                    label = if (isHome) "Rumah ✓" else "Set Rumah",
                    active = isHome,
                    accent = MaterialTheme.colorScheme.primary,
                    tag = "route_set_home_button",
                    onClick = { onSaveDestination("RUMAH") }
                )
                RouteSaveActionPill(
                    icon = Icons.Rounded.Work,
                    label = if (isWork) "Kantor ✓" else "Set Kantor",
                    active = isWork,
                    accent = NeonMint,
                    tag = "route_set_work_button",
                    onClick = { onSaveDestination("KANTOR") }
                )
            }

            // Route Options Selector
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                routes.forEachIndexed { idx, route ->
                    val isSelected = idx == selectedIndex
                    Surface(
                        onClick = { onSelectRoute(idx) },
                        color = if (isSelected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceVariant,
                        shape = RoundedCornerShape(16.dp),
                        border = BorderStroke(
                            1.5.dp,
                            if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("route_option_$idx")
                    ) {
                        Column(modifier = Modifier.padding(12.dp)) {
                            Text(
                                text = route.label,
                                style = MaterialTheme.typography.labelMedium,
                                color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Spacer(Modifier.height(2.dp))
                            Text(
                                text = "${formatDurationSeconds(route.estimatedDurationSeconds)} • ${formatDistanceMeters(route.totalDistanceMeters, distanceUnit)}",
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                }
            }

            // Avoid Hazards Toggle + Quick On-Route Hazards Inspector Pill
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    onClick = onToggleAvoidHazards,
                    color = if (avoidHazards) NeonMint.copy(alpha = 0.14f) else MaterialTheme.colorScheme.surfaceVariant,
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, if (avoidHazards) NeonMint else MaterialTheme.colorScheme.outline),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("avoid_hazards_toggle")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Shield,
                            contentDescription = null,
                            tint = if (avoidHazards) NeonMint else MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = if (avoidHazards) {
                                "Hindari hambatan (${selected.avoidsHazardCount} dilewati)"
                            } else {
                                "Jalur terpendek langsung"
                            },
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                val hasRouteHazards = selected.routeHazards.isNotEmpty()
                val hazardBadgeColor = if (hasRouteHazards) AmberAlert else NeonMint
                Surface(
                    onClick = { onOpenRouteDetails(RouteSheetTab.HAZARDS) },
                    color = hazardBadgeColor.copy(alpha = 0.16f),
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, hazardBadgeColor.copy(alpha = 0.7f)),
                    modifier = Modifier.testTag("route_hazards_summary_pill")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Icon(
                            imageVector = if (hasRouteHazards) Icons.Rounded.WarningAmber else Icons.Rounded.CheckCircle,
                            contentDescription = "Lihat daftar hambatan rute",
                            tint = hazardBadgeColor,
                            modifier = Modifier.size(15.dp)
                        )
                        Text(
                            text = if (hasRouteHazards) "${selected.routeHazards.size} di jalur" else "Jalur aman",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = hazardBadgeColor,
                            maxLines = 1
                        )
                    }
                }
            }

            // Start Navigation & Simulation CTA Buttons
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedButton(
                    onClick = onStartSimulation,
                    shape = RoundedCornerShape(16.dp),
                    border = BorderStroke(1.5.dp, MaterialTheme.colorScheme.primary),
                    modifier = Modifier
                        .weight(0.95f)
                        .height(52.dp)
                        .testTag("start_simulation_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.PlayArrow,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(stringResource(R.string.simulate_route))
                }

                Button(
                    onClick = onStartDrive,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = NeonMint,
                        contentColor = Color(0xFF002412)
                    ),
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier
                        .weight(1.35f)
                        .height(52.dp)
                        .testTag("start_navigation_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Navigation,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = stringResource(R.string.start_navigation),
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }
    }
}

@Composable
private fun RouteSaveActionPill(
    icon: ImageVector,
    label: String,
    active: Boolean,
    accent: Color,
    tag: String,
    onClick: () -> Unit
) {
    Surface(
        onClick = onClick,
        color = if (active) accent.copy(alpha = 0.18f) else MaterialTheme.colorScheme.surfaceVariant,
        shape = RoundedCornerShape(12.dp),
        border = BorderStroke(1.dp, if (active) accent else MaterialTheme.colorScheme.outline),
        modifier = Modifier
            .minimumInteractiveComponentSize()
            .testTag(tag)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = if (active) accent else MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(16.dp)
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                color = if (active) accent else MaterialTheme.colorScheme.onSurface
            )
        }
    }
}

@Composable
private fun ActiveNavigationBottomSheet(
    state: NavUiState,
    onStopNavigation: () -> Unit,
    onToggleVoice: () -> Unit,
    onToggleAutoZoom: () -> Unit,
    onShareEta: () -> Unit = {},
    onVoiceSearchClick: () -> Unit = {},
    onOpenAlongRouteSearch: (AlongRouteCategory) -> Unit = {}
) {
    val palette = VeloWayTheme.mapPalette
    val autoZoomActive = state.isAutoZoomEnabled && !state.isManualZoomOverride

    Surface(
        color = palette.hudGlass,
        shape = RoundedCornerShape(24.dp),
        border = BorderStroke(1.dp, palette.hudBorder),
        shadowElevation = 14.dp,
        modifier = Modifier
            .fillMaxWidth()
            .testTag("active_nav_bottom_sheet")
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 11.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            LinearProgressIndicator(
                progress = { state.routeProgress },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(4.dp)
                    .clip(RoundedCornerShape(50)),
                color = MaterialTheme.colorScheme.secondary,
                trackColor = MaterialTheme.colorScheme.surfaceVariant
            )

            // Row 1: Full-width Duration, Distance, and Arrival Clock Pill (no truncation)
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    modifier = Modifier.weight(1f),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = formatDurationSeconds(state.remainingDurationSeconds),
                        style = MaterialTheme.typography.titleLarge.copy(
                            fontSize = 20.sp,
                            fontWeight = FontWeight.ExtraBold
                        ),
                        color = MaterialTheme.colorScheme.secondary,
                        maxLines = 1,
                        softWrap = false
                    )
                    Text(
                        text = "•",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        softWrap = false
                    )
                    Text(
                        text = formatDistanceMeters(state.remainingDistanceMeters, state.preferences.distanceUnit),
                        style = MaterialTheme.typography.titleMedium.copy(
                            fontSize = 15.5.sp,
                            fontWeight = FontWeight.SemiBold
                        ),
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        softWrap = false,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Surface(
                    color = MaterialTheme.colorScheme.secondary.copy(alpha = 0.14f),
                    shape = RoundedCornerShape(50),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.secondary.copy(alpha = 0.45f))
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Schedule,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.secondary,
                            modifier = Modifier.size(13.dp)
                        )
                        Text(
                            text = "Tiba ${formatEtaClock(state.remainingDurationSeconds)}",
                            style = MaterialTheme.typography.labelMedium.copy(
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold
                            ),
                            color = MaterialTheme.colorScheme.secondary,
                            maxLines = 1,
                            softWrap = false
                        )
                    }
                }
            }

            // Row 2: Balanced Action Strip — Auto-Zoom, Share ETA, Voice Toggle, Stop
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Surface(
                    onClick = onToggleAutoZoom,
                    color = if (autoZoomActive) {
                        MaterialTheme.colorScheme.secondary.copy(alpha = 0.14f)
                    } else {
                        MaterialTheme.colorScheme.surfaceVariant
                    },
                    shape = RoundedCornerShape(13.dp),
                    border = BorderStroke(
                        1.dp,
                        if (autoZoomActive) {
                            MaterialTheme.colorScheme.secondary.copy(alpha = 0.6f)
                        } else {
                            MaterialTheme.colorScheme.outline
                        }
                    ),
                    modifier = Modifier
                        .weight(1f)
                        .height(42.dp)
                        .testTag("auto_zoom_pill")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Speed,
                            contentDescription = "Status Auto-Zoom",
                            tint = if (autoZoomActive) {
                                MaterialTheme.colorScheme.secondary
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            },
                            modifier = Modifier.size(14.dp)
                        )
                        Spacer(Modifier.width(4.dp))
                        Text(
                            text = when {
                                !state.isAutoZoomEnabled -> "Tetap"
                                state.isManualZoomOverride -> "Manual"
                                else -> "Auto-Zoom"
                            },
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontSize = 11.5.sp,
                                fontWeight = FontWeight.SemiBold
                            ),
                            color = if (autoZoomActive) {
                                MaterialTheme.colorScheme.secondary
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            },
                            maxLines = 1,
                            softWrap = false,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                Surface(
                    onClick = onShareEta,
                    color = NeonMint.copy(alpha = 0.16f),
                    shape = RoundedCornerShape(13.dp),
                    border = BorderStroke(1.dp, NeonMint.copy(alpha = 0.65f)),
                    modifier = Modifier
                        .height(42.dp)
                        .testTag("share_eta_button")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 11.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Share,
                            contentDescription = "Bagikan lokasi dan estimasi tiba",
                            tint = NeonMint,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = "Bagikan",
                            style = MaterialTheme.typography.labelLarge.copy(
                                fontSize = 12.5.sp,
                                fontWeight = FontWeight.Bold
                            ),
                            color = NeonMint,
                            maxLines = 1,
                            softWrap = false
                        )
                    }
                }

                IconButton(
                    onClick = onToggleVoice,
                    modifier = Modifier
                        .size(42.dp)
                        .background(MaterialTheme.colorScheme.surfaceVariant, CircleShape)
                ) {
                    Icon(
                        imageVector = if (state.preferences.voiceEnabled) {
                            Icons.AutoMirrored.Rounded.VolumeUp
                        } else {
                            Icons.AutoMirrored.Rounded.VolumeOff
                        },
                        contentDescription = stringResource(R.string.toggle_voice_desc),
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(20.dp)
                    )
                }

                Button(
                    onClick = onStopNavigation,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = HazardRed,
                        contentColor = Color.White
                    ),
                    shape = RoundedCornerShape(13.dp),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 0.dp),
                    modifier = Modifier
                        .height(42.dp)
                        .testTag("stop_navigation_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Stop,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(Modifier.width(4.dp))
                    Text(
                        text = stringResource(R.string.stop_navigation),
                        style = MaterialTheme.typography.labelLarge.copy(
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold
                        ),
                        maxLines = 1,
                        softWrap = false
                    )
                }
            }

            // Row 3: Quick Along-Route Stops (SPBU / Masjid / Makan) + Voice Search
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Surface(
                    onClick = onVoiceSearchClick,
                    color = MaterialTheme.colorScheme.primaryContainer,
                    shape = RoundedCornerShape(11.dp),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.6f)),
                    modifier = Modifier
                        .height(34.dp)
                        .testTag("nav_voice_search_button")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Mic,
                            contentDescription = "Cari alamat dengan suara",
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(15.dp)
                        )
                        Text(
                            text = "Suara",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.primary,
                            maxLines = 1,
                            softWrap = false
                        )
                    }
                }

                val quickAlongCategories = listOf(
                    Triple(AlongRouteCategory.FUEL, Icons.Rounded.LocalGasStation, AmberAlert),
                    Triple(AlongRouteCategory.MOSQUE, Icons.Rounded.Mosque, Color(0xFF14B8A6)),
                    Triple(AlongRouteCategory.FOOD, Icons.Rounded.Restaurant, Color(0xFFFB7185))
                )
                quickAlongCategories.forEach { (cat, icon, accent) ->
                    Surface(
                        onClick = { onOpenAlongRouteSearch(cat) },
                        color = accent.copy(alpha = 0.14f),
                        shape = RoundedCornerShape(11.dp),
                        border = BorderStroke(1.dp, accent.copy(alpha = 0.55f)),
                        modifier = Modifier
                            .height(34.dp)
                            .testTag("nav_along_${cat.name.lowercase()}_button")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            Icon(
                                imageVector = icon,
                                contentDescription = "Cari ${cat.label} di sepanjang rute",
                                tint = accent,
                                modifier = Modifier.size(14.dp)
                            )
                            Text(
                                text = cat.label,
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                softWrap = false
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ArrivedBottomCard(
    destinationName: String,
    onDone: () -> Unit
) {
    val palette = VeloWayTheme.mapPalette

    Surface(
        color = palette.hudGlass,
        shape = RoundedCornerShape(28.dp),
        border = BorderStroke(1.5.dp, NeonMint),
        shadowElevation = 16.dp,
        modifier = Modifier
            .fillMaxWidth()
            .testTag("arrived_bottom_card")
    ) {
        Row(
            modifier = Modifier.padding(18.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(50.dp)
                    .background(NeonMint, CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Rounded.Flag,
                    contentDescription = "Tiba di tujuan",
                    tint = Color(0xFF002412),
                    modifier = Modifier.size(28.dp)
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Anda Telah Tiba!",
                    style = MaterialTheme.typography.titleLarge,
                    color = NeonMint
                )
                Text(
                    text = destinationName,
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Button(
                onClick = onDone,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.height(48.dp)
            ) {
                Text("Selesai")
            }
        }
    }
}

fun maneuverIcon(maneuver: ManeuverType): ImageVector = when (maneuver) {
    ManeuverType.START -> Icons.Rounded.Navigation
    ManeuverType.STRAIGHT -> Icons.Rounded.Straight
    ManeuverType.SLIGHT_LEFT -> Icons.Rounded.TurnSlightLeft
    ManeuverType.LEFT -> Icons.Rounded.TurnLeft
    ManeuverType.SHARP_LEFT -> Icons.Rounded.TurnSharpLeft
    ManeuverType.SLIGHT_RIGHT -> Icons.Rounded.TurnSlightRight
    ManeuverType.RIGHT -> Icons.Rounded.TurnRight
    ManeuverType.SHARP_RIGHT -> Icons.Rounded.TurnSharpRight
    ManeuverType.ROUNDABOUT -> Icons.Rounded.Route
    ManeuverType.ARRIVE -> Icons.Rounded.Flag
}

fun hazardAccentColor(type: HazardType): Color = when (type) {
    HazardType.TRAFFIC -> AmberAlert
    HazardType.POLICE -> PoliceBlue
    HazardType.ACCIDENT -> HazardRed
    HazardType.ROADWORK -> RoadworkOrange
    HazardType.POTHOLE -> Color(0xFFFB7185)
    HazardType.CAMERA -> Color(0xFF06B6D4)
}

fun vehicleAvatarIcon(avatar: VehicleAvatar): ImageVector = when (avatar) {
    VehicleAvatar.CAR -> Icons.Rounded.DirectionsCar
    VehicleAvatar.MOTOR -> Icons.Rounded.TwoWheeler
    VehicleAvatar.BUS -> Icons.Rounded.DirectionsBus
    VehicleAvatar.ARROW -> Icons.Rounded.Navigation
}

@Composable
fun vehicleAvatarTint(avatar: VehicleAvatar): Color = when (avatar) {
    VehicleAvatar.CAR -> MaterialTheme.colorScheme.primary
    VehicleAvatar.MOTOR -> NeonMint
    VehicleAvatar.BUS -> MaterialTheme.colorScheme.primary
    VehicleAvatar.ARROW -> MaterialTheme.colorScheme.primary
}

fun formatDistanceMeters(meters: Double, unit: DistanceUnit = DistanceUnit.KM): String {
    val safeMeters = meters.coerceAtLeast(0.0)
    if (unit == DistanceUnit.MILES) {
        val miles = safeMeters / 1609.344
        return if (miles >= 0.15) {
            String.format(Locale.US, "%.1f mil", miles)
        } else {
            val feet = (safeMeters * 3.28084).roundToInt()
            "$feet ft"
        }
    }
    val m = safeMeters.roundToInt()
    return if (m >= 1000) {
        String.format(Locale.US, "%.1f km", m / 1000.0)
    } else {
        "$m m"
    }
}

fun formatSpeedValue(speedKmh: Int, unit: DistanceUnit = DistanceUnit.KM): Int {
    return if (unit == DistanceUnit.MILES) {
        (speedKmh * 0.621371).roundToInt().coerceAtLeast(0)
    } else {
        speedKmh.coerceAtLeast(0)
    }
}

fun formatDurationSeconds(seconds: Int): String {
    val mins = (seconds / 60).coerceAtLeast(1)
    val hrs = mins / 60
    val remMins = mins % 60
    return if (hrs > 0) "${hrs} j ${remMins} mnt" else "$mins mnt"
}

fun formatEtaClock(remainingSeconds: Int): String {
    val arrival = Date(System.currentTimeMillis() + remainingSeconds * 1000L)
    return SimpleDateFormat("HH:mm", Locale.getDefault()).format(arrival)
}

@Composable
private fun MiniCompassButton(
    bearingDeg: Float,
    nightMode: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = VeloWayTheme.mapPalette
    val isRotatedFromNorth = abs(GeoMath.shortestAngleDelta(bearingDeg, 0f)) > 1.5f
    val borderColor = if (isRotatedFromNorth) {
        MaterialTheme.colorScheme.primary.copy(alpha = 0.78f)
    } else {
        palette.hudBorder
    }
    val southNeedleColor = if (nightMode) Color(0xFFCBD5E1) else Color(0xFF64748B)
    val tickColor = if (nightMode) Color(0xFF94A3B8) else Color(0xFF64748B)
    val centerDotColor = if (nightMode) Color(0xFF0F172A) else Color.White
    val desc = stringResource(R.string.compass_reset_desc)

    Surface(
        onClick = onClick,
        color = palette.hudGlass,
        shape = CircleShape,
        border = BorderStroke(if (isRotatedFromNorth) 1.5.dp else 1.dp, borderColor),
        shadowElevation = 8.dp,
        modifier = modifier
            .size(48.dp)
            .minimumInteractiveComponentSize()
            .semantics { contentDescription = desc }
            .testTag("compass_button")
    ) {
        Box(contentAlignment = Alignment.Center) {
            Canvas(modifier = Modifier.size(34.dp)) {
                val cx = size.width / 2f
                val cy = size.height / 2f
                val radius = size.minDimension / 2f

                // Fixed subtle outer cardinal ring
                drawCircle(
                    color = tickColor.copy(alpha = 0.25f),
                    radius = radius - 1.5f,
                    center = Offset(cx, cy),
                    style = Stroke(width = 1.2f)
                )

                // Rotate the compass dial & needle to match map's true North direction
                rotate(degrees = -bearingDeg, pivot = Offset(cx, cy)) {
                    // Subtle E/S/W ticks on the rotating dial
                    val tickOuter = radius - 2f
                    val tickInner = radius - 5.2f
                    drawLine(
                        color = tickColor.copy(alpha = 0.65f),
                        start = Offset(cx + tickInner, cy),
                        end = Offset(cx + tickOuter, cy),
                        strokeWidth = 1.6f,
                        cap = StrokeCap.Round
                    )
                    drawLine(
                        color = tickColor.copy(alpha = 0.65f),
                        start = Offset(cx - tickOuter, cy),
                        end = Offset(cx - tickInner, cy),
                        strokeWidth = 1.6f,
                        cap = StrokeCap.Round
                    )
                    drawLine(
                        color = tickColor.copy(alpha = 0.65f),
                        start = Offset(cx, cy + tickInner),
                        end = Offset(cx, cy + tickOuter),
                        strokeWidth = 1.6f,
                        cap = StrokeCap.Round
                    )

                    // North indicator dot on the rim
                    drawCircle(
                        color = HazardRed,
                        radius = 2.1f,
                        center = Offset(cx, cy - radius + 3.2f)
                    )

                    val tipLen = radius * 0.64f
                    val halfWidth = radius * 0.23f

                    // Red North needle triangle
                    val northPath = Path().apply {
                        moveTo(cx, cy - tipLen)
                        lineTo(cx + halfWidth, cy)
                        lineTo(cx - halfWidth, cy)
                        close()
                    }
                    drawPath(northPath, color = HazardRed)
                    drawPath(
                        northPath,
                        color = HazardRed,
                        style = Stroke(width = 1.2f, join = StrokeJoin.Round)
                    )

                    // Cool slate South needle triangle
                    val southPath = Path().apply {
                        moveTo(cx, cy + tipLen)
                        lineTo(cx + halfWidth, cy)
                        lineTo(cx - halfWidth, cy)
                        close()
                    }
                    drawPath(southPath, color = southNeedleColor)
                    drawPath(
                        southPath,
                        color = southNeedleColor,
                        style = Stroke(width = 1.2f, join = StrokeJoin.Round)
                    )
                }

                // Crisp center pivot
                drawCircle(
                    color = centerDotColor,
                    radius = 2.8f,
                    center = Offset(cx, cy)
                )
            }
        }
    }
}
